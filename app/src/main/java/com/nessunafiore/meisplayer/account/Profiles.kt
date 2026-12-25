package com.nessunafiore.meisplayer.account

import com.nessunafiore.meisplayer.core.util.findAll
import com.nessunafiore.meisplayer.core.util.objects
import org.json.JSONObject

/** Canal de YouTube de la cuenta. [id] vacío es el canal principal; si no, el pageId del canal de marca. */
data class Profile(val id: String, val name: String, val byline: String, val photo: String?, val selected: Boolean = false) {
    fun toJson(): String = JSONObject().put("id", id).put("name", name).put("byline", byline).put("photo", photo).toString()

    companion object {
        fun fromJson(text: String): Profile? = runCatching {
            val o = JSONObject(text)
            Profile(o.getString("id"), o.getString("name"), o.optString("byline"), o.optString("photo").ifEmpty { null })
        }.getOrNull()

        /** Lee los accountItem de accounts_list o del selector de cuentas (como innertube/profiles.rs). */
        fun parse(root: JSONObject): List<Profile> = root.findAll("accountItem").mapNotNull { item ->
            val name = label(item.optJSONObject("accountName")).ifEmpty { return@mapNotNull null }
            val photo = item.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")?.objects()?.lastOrNull()?.optString("url")
            Profile(
                item.findAll("pageIdToken").firstOrNull()?.optString("pageId").orEmpty(), name, label(item.optJSONObject("accountByline")),
                photo?.ifEmpty { null }?.let { if (it.startsWith("//")) "https:$it" else it }, item.optBoolean("isSelected"),
            )
        }.distinctBy { it.id }

        private fun label(o: JSONObject?): String =
            o?.optString("simpleText").orEmpty().ifEmpty { o?.optJSONArray("runs")?.objects()?.joinToString("") { it.optString("text") }.orEmpty() }
    }
}
