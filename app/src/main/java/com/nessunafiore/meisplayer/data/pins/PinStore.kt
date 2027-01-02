package com.nessunafiore.meisplayer.data.pins

import android.content.Context
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class PinKind { SONG, ALBUM, PLAYLIST, ARTIST }

/**
 * Algo fijado en la pantalla de inicio. [ref] dice qué abrir: el id de la canción, "list:<id>" de una playlist guardada,
 * "yt:<id>" de algo de YouTube Music o "group:<clave>" de un álbum o artista de la biblioteca.
 */
data class Pin(
    val kind: PinKind, val ref: String, val title: String, val subtitle: String = "", val cover: String? = null, val track: Track? = null,
) {
    fun same(other: Pin) = kind == other.kind && ref == other.ref

    companion object {
        const val LIST = "list:"
        const val YOUTUBE = "yt:"
        const val GROUP = "group:"

        fun of(track: Track) = Pin(PinKind.SONG, track.id, track.title, track.artist, track.coverUrl, track)

        fun encode(pins: List<Pin>): String = JSONArray(pins.map { pin ->
            JSONObject().put("kind", pin.kind.name).put("ref", pin.ref).put("title", pin.title).put("subtitle", pin.subtitle)
                .put("cover", pin.cover).put("track", pin.track?.toJson())
        }).toString()

        /** Lo que no se entienda se salta: una versión futura puede fijar otras cosas. */
        fun decode(text: String?): List<Pin> = runCatching {
            val all = JSONArray(text ?: "[]")
            (0 until all.length()).mapNotNull { i ->
                val o = all.optJSONObject(i) ?: return@mapNotNull null
                val kind = PinKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return@mapNotNull null
                val track = o.optString("track").ifEmpty { null }?.let(Track::fromJson)
                if (kind == PinKind.SONG && track == null) return@mapNotNull null
                Pin(kind, o.getString("ref"), o.optString("title"), o.optString("subtitle"), o.optString("cover").ifEmpty { null }, track)
            }
        }.getOrDefault(emptyList())
    }
}

/** Lo que el usuario fijó, de lo último a lo primero. Solo en el teléfono. */
class PinStore(context: Context) {
    private val prefs = context.getSharedPreferences("pins", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(Pin.decode(prefs.getString(KEY, null)))
    val items: StateFlow<List<Pin>> = _items.asStateFlow()

    /** Fija o deja de fijar; devuelve verdadero si queda fijado. */
    @Synchronized
    fun toggle(pin: Pin): Boolean {
        val known = _items.value.any { it.same(pin) }
        val next = _items.value.filterNot { it.same(pin) }.let { if (known) it else listOf(pin) + it }
        _items.value = next
        prefs.edit().putString(KEY, Pin.encode(next)).apply()
        return !known
    }

    private companion object { const val KEY = "items" }
}
