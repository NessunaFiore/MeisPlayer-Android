package com.nessunafiore.meisplayer.link

import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Cifrado de la vinculación, idéntico a link/crypto.rs del escritorio: AES-256-GCM con el sentido como dato autenticado. */
object LinkCrypto {
    const val PC = "pc"
    const val PHONE = "phone"
    private const val ROUNDS = 100_000
    private const val NONCE = 12

    fun random(size: Int) = ByteArray(size).also { SecureRandom().nextBytes(it) }
    fun encode(bytes: ByteArray): String = bytes.toByteString().base64()
    fun decode(text: String): ByteArray = requireNotNull(text.trim().decodeBase64()) { "base64" }.toByteArray()

    /** Canal de emparejamiento (32 hex). Se deriva despacio, como la clave, para que no se pueda adivinar el código a partir de él. */
    fun pairChannelId(code: String): String =
        fromCode(code, "meis-pair-channel".toByteArray()).take(16).joinToString("") { "%02x".format(it) }

    /** Par efímero ECDH P-256 (SEC1 sin comprimir de 65 bytes) compatible con ring::agreement::ECDH_P256. */
    class EcdhPair {
        private val pair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        }.generateKeyPair()

        fun publicB64(): String {
            val pub = pair.public as ECPublicKey
            val out = ByteArray(65)
            out[0] = 0x04
            copyUnsigned32(pub.w.affineX, out, 1)
            copyUnsigned32(pub.w.affineY, out, 33)
            return encode(out)
        }

        fun agree(peerPubB64: String): ByteArray {
            val raw = decode(peerPubB64)
            require(raw.size == 65 && raw[0] == 0x04.toByte()) { "ecdh" }
            val x = BigInteger(1, raw.copyOfRange(1, 33))
            val y = BigInteger(1, raw.copyOfRange(33, 65))
            val params = (pair.public as ECPublicKey).params
            val peer = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), params))
            return KeyAgreement.getInstance("ECDH").apply {
                init(pair.private)
                doPhase(peer, true)
            }.generateSecret()
        }

        private fun copyUnsigned32(v: BigInteger, dst: ByteArray, offset: Int) {
            val src = v.toByteArray()
            val start = if (src.size > 32) src.size - 32 else 0
            val len = src.size - start
            System.arraycopy(src, start, dst, offset + (32 - len), len)
        }
    }

    /** PBKDF2-HMAC-SHA256 de un bloque. SecretKeyFactory solo lo trae desde Android 8. */
    fun fromCode(code: String, salt: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(code.toByteArray(), "HmacSHA256")) }
        var u = mac.doFinal(salt + byteArrayOf(0, 0, 0, 1))
        val out = u.copyOf()
        repeat(ROUNDS - 1) {
            u = mac.doFinal(u)
            for (i in out.indices) out[i] = (out[i].toInt() xor u[i].toInt()).toByte()
        }
        return out
    }

    fun seal(key: ByteArray, side: String, message: String): String {
        val nonce = random(NONCE)
        return encode(nonce + cipher(Cipher.ENCRYPT_MODE, key, side, nonce).doFinal(message.toByteArray()))
    }

    /** Lanza una excepción si la clave o el sentido no coinciden. */
    fun open(key: ByteArray, side: String, sealed: String): String {
        val raw = decode(sealed)
        require(raw.size > NONCE) { "mensaje corto" }
        return String(cipher(Cipher.DECRYPT_MODE, key, side, raw.copyOf(NONCE)).doFinal(raw, NONCE, raw.size - NONCE))
    }

    fun openJson(key: ByteArray, side: String, sealed: String) = JSONObject(open(key, side, sealed))

    private fun cipher(mode: Int, key: ByteArray, side: String, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            updateAAD(side.toByteArray())
        }
}
