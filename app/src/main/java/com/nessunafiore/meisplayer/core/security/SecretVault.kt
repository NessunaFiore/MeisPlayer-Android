package com.nessunafiore.meisplayer.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda secretos (cookies, Client ID de Spotify, tokens) cifrados con AES-GCM.
 * La clave vive en el Android Keystore y nunca sale de él. Los valores nunca se registran en logs.
 */
class SecretVault(context: Context) {
    private val dir = File(context.filesDir, "vault").apply { mkdirs() }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build(),
        )
        return gen.generateKey()
    }

    private fun file(name: String) = File(dir, "$name.bin")

    @Synchronized
    fun put(name: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val tmp = File(dir, "$name.tmp")
        tmp.writeBytes(data)
        tmp.renameTo(file(name))
    }

    @Synchronized
    fun get(name: String): String? {
        val f = file(name)
        if (!f.exists()) return null
        return runCatching {
            val raw = f.readBytes()
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, IV_LEN))
            String(cipher.doFinal(raw, IV_LEN, raw.size - IV_LEN), Charsets.UTF_8)
        }.getOrNull()
    }

    fun has(name: String) = file(name).exists()

    @Synchronized
    fun remove(name: String) { file(name).delete() }

    companion object {
        private const val ALIAS = "meisplayer_vault"
        private const val TRANSFORM = "AES/GCM/NoPadding"
        private const val IV_LEN = 12
        const val COOKIES = "yt_cookies"
        const val VISITOR = "yt_visitor"
        const val PROFILE = "yt_profile"
        const val LINK = "link"
        const val SPOTIFY_CLIENT = "spotify_client_id"
        const val SPOTIFY_TOKEN = "spotify_token"
        const val SYNC = "sync"
    }
}
