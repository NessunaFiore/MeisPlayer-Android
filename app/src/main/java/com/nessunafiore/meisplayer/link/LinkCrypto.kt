package com.nessunafiore.meisplayer.link

import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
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
