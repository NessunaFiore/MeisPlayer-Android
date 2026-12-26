package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.core.security.SecretVault
import org.json.JSONObject

/** PC vinculado: su clave, cómo se llama este teléfono para él y dónde estaba la última vez. */
data class LinkedPc(val id: String, val name: String, val key: ByteArray, val device: String, val host: String, val port: Int) {
    fun save(vault: SecretVault) = vault.put(
        SecretVault.LINK,
        JSONObject().put("id", id).put("name", name).put("key", LinkCrypto.encode(key)).put("device", device).put("host", host).put("port", port).toString(),
    )

    companion object {
        fun load(vault: SecretVault): LinkedPc? = runCatching {
            val o = JSONObject(vault.get(SecretVault.LINK) ?: return null)
            LinkedPc(o.getString("id"), o.getString("name"), LinkCrypto.decode(o.getString("key")), o.getString("device"), o.getString("host"), o.getInt("port"))
        }.getOrNull()

        /** Escribir el código correcto entrega la clave definitiva, cifrada con la que sale del código. */
        fun pair(pc: FoundPc, code: String, phone: String): LinkedPc {
            val device = LinkCrypto.random(12).joinToString("") { "%02x".format(it) }
            val salt = LinkCrypto.random(16)
            val temporary = LinkCrypto.fromCode(code.uppercase().filter(Char::isLetterOrDigit), salt)
            val body = JSONObject().put("device", device).put("salt", LinkCrypto.encode(salt))
                .put("box", LinkCrypto.seal(temporary, LinkCrypto.PHONE, JSONObject().put("name", phone).toString()))
            val answer = LinkCrypto.openJson(temporary, LinkCrypto.PC, LinkHttp.request(pc.host, pc.port, "/meis/pair", body.toString()))
            return LinkedPc(answer.getString("id"), answer.getString("name"), LinkCrypto.decode(answer.getString("key")), device, pc.host, pc.port)
        }
    }
}
