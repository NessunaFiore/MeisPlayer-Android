package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.link.LinkCrypto
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Everything comes from the group secret, exactly as sync/keys.rs and sync/pack.rs on the desktop.
 * [vault] names the store on the server, [token] allows using it; the cipher key never leaves the device.
 */
class SyncKeys private constructor(val vault: String, val token: String, private val cipherKey: ByteArray) {

    /** Compressed, then encrypted. [device] is the slot: a copy cannot be passed off as another's. */
    fun seal(device: String, state: String): String {
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(state.toByteArray()) } }
        val nonce = LinkCrypto.random(NONCE)
        return LinkCrypto.encode(nonce + cipher(Cipher.ENCRYPT_MODE, device, nonce).doFinal(packed.toByteArray()))
    }

    /** Null if it is not for this group and slot, is damaged, or inflates beyond reason. */
    fun open(device: String, sealed: String): String? = runCatching {
        val raw = LinkCrypto.decode(sealed)
        val packed = cipher(Cipher.DECRYPT_MODE, device, raw.copyOf(NONCE)).doFinal(raw, NONCE, raw.size - NONCE)
        GZIPInputStream(packed.inputStream()).use { input ->
            val plain = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                plain.write(buffer, 0, read)
                require(plain.size() <= LARGEST) { "too large" }
            }
            plain.toString(Charsets.UTF_8.name())
        }
    }.getOrNull()

    private fun cipher(mode: Int, device: String, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(cipherKey, "AES"), GCMParameterSpec(128, nonce))
            updateAAD(device.toByteArray())
        }

    companion object {
        private const val PREFIX = "meisplayer-sync:1:"
        private const val SECRET = 32
        private const val CHECK = 4
        private const val NONCE = 12
        private const val LARGEST = 32 shl 20

        fun of(secret: ByteArray): SyncKeys = SyncKeys(
            derive(secret, "vault").copyOf(16).toByteString().hex(),
            derive(secret, "token").toByteString().hex(),
            derive(secret, "cipher"),
        )

        private fun derive(secret: ByteArray, label: String): ByteArray =
            Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret, "HmacSHA256")) }.doFinal(label.toByteArray())

        private fun checksum(secret: ByteArray) = MessageDigest.getInstance("SHA-256").digest(secret).copyOf(CHECK)

        /** Whoever has this text is in the group. */
        fun toLink(secret: ByteArray): String = PREFIX + (secret + checksum(secret)).toByteString().base64Url().trimEnd('=')

        /** Null if the text is cut or mistyped. */
        fun fromLink(text: String): ByteArray? {
            val body = text.trim().takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return null
            val bytes = body.decodeBase64()?.toByteArray()?.takeIf { it.size == SECRET + CHECK } ?: return null
            val secret = bytes.copyOf(SECRET)
            return secret.takeIf { checksum(it).contentEquals(bytes.copyOfRange(SECRET, bytes.size)) }
        }
    }
}
