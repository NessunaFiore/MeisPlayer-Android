package com.nessunafiore.meisplayer.update

import com.nessunafiore.meisplayer.core.util.objects
import org.json.JSONObject

/** Publicación instalable. [digest] es "sha256:…", lo calcula GitHub al subir el archivo. */
data class Release(val version: String, val url: String, val size: Long, val digest: String?) {
    companion object {
        /** Solo se instala lo que venga de las publicaciones de este repositorio. */
        private const val DOWNLOADS = "https://github.com/NessunaFiore/MeisPlayer-Android/releases/download/"

        fun parts(version: String): List<Int>? {
            val found = version.trim().trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: return null }
            return if (found.size > 3) null else found + List(3 - found.size) { 0 }
        }

        /** La APK publicada, solo si es más nueva que [current]. */
        fun pick(release: JSONObject, current: String): Release? {
            val tag = release.optString("tag_name")
            val new = parts(tag) ?: return null
            val old = parts(current) ?: return null
            val at = new.indices.firstOrNull { new[it] != old[it] } ?: return null
            if (new[at] < old[at]) return null
            val asset = release.optJSONArray("assets")?.objects()?.firstOrNull {
                it.optString("name").endsWith(".apk", ignoreCase = true) && it.optString("browser_download_url").startsWith(DOWNLOADS)
            } ?: return null
            return Release(tag.trimStart('v', 'V'), asset.getString("browser_download_url"), asset.getLong("size"), asset.optString("digest").takeIf { it.startsWith("sha256:") })
        }
    }
}
