package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.core.util.findAll
import com.nessunafiore.meisplayer.core.util.objects
import com.nessunafiore.meisplayer.core.util.pathString
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.ArtistAbout
import org.json.JSONArray
import org.json.JSONObject

/** Una tarjeta del Inicio: o una canción que suena, o una colección (álbum, lista, mix) que se abre. */
data class Card(val title: String, val subtitle: String, val cover: String?, val track: Track?, val browseId: String?, val radioOf: String?)
data class Shelf(val title: String, val cards: List<Card>)

object InnerTubeParser {
    private val timeRe = Regex("^\\d+(:\\d{2}){1,2}$")

    private fun runs(o: JSONObject?): JSONArray? = o?.optJSONObject("text")?.optJSONArray("runs") ?: o?.optJSONArray("runs")

    private fun bigCover(url: String?): String? = url?.replace(Regex("=w\\d+-h\\d+.*$"), "=w544-h544")

    private fun lastThumb(o: JSONObject): String? = bigCover(rawThumb(o))

    /** Con el tamaño y el recorte que le puso YouTube. */
    private fun rawThumb(o: JSONObject): String? {
        var best: String? = null
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    v.optJSONArray("thumbnails")?.objects()?.lastOrNull()?.optString("url")?.let { best = it }
                    v.keys().forEach { walk(v.opt(it)) }
                }
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
            }
        }
        walk(o)
        return best
    }

    private fun parseDuration(s: String): Long {
        val p = s.split(':').map { it.toLongOrNull() ?: 0 }
        return p.fold(0L) { acc, n -> acc * 60 + n } * 1000
    }

    /** Divide un subtítulo en artistas, álbum y duración usando los identificadores de navegación. */
    private fun byline(runs: JSONArray?): Triple<String, String, Long> {
        val artists = ArrayList<String>(); var album = ""; var dur = 0L
        for (r in runs?.objects().orEmpty()) {
            val text = r.optString("text")
            val id = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            when {
                id.startsWith("UC") -> artists.add(text)
                id.startsWith("MPRE") -> album = text
                timeRe.matches(text) -> dur = parseDuration(text)
            }
        }
        return Triple(artists.joinToString(", "), album, dur)
    }

    fun songFromListItem(item: JSONObject, fallbackArtist: String = "", fallbackCover: String? = null): Track? {
        val videoId = item.pathString("playlistItemData.videoId")
            ?: item.findAll("watchEndpoint").firstOrNull()?.optString("videoId")?.takeIf { it.isNotEmpty() } ?: return null
        val cols = item.optJSONArray("flexColumns")?.objects().orEmpty()
            .map { it.optJSONObject("musicResponsiveListItemFlexColumnRenderer") }
        val title = runs(cols.getOrNull(0))?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { return null }
        val (artist, album, dur0) = byline(runs(cols.getOrNull(1)))
        var dur = dur0
        if (dur == 0L) item.optJSONArray("fixedColumns")?.objects()?.firstOrNull()
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.let { dur = parseDuration(runs(it)?.optJSONObject(0)?.optString("text").orEmpty()) }
        return Track.stream(videoId, title, artist.ifBlank { fallbackArtist }, album, dur, lastThumb(item) ?: fallbackCover)
    }

    fun songsFrom(root: JSONObject, fallbackArtist: String = "", fallbackCover: String? = null): List<Track> =
        root.findAll("musicResponsiveListItemRenderer").mapNotNull { songFromListItem(it, fallbackArtist, fallbackCover) }
            .distinctBy { it.id }

    fun artists(root: JSONObject): List<ArtistResult> = root.findAll("musicResponsiveListItemRenderer").mapNotNull { item ->
        val id = item.pathString("navigationEndpoint.browseEndpoint.browseId").orEmpty()
        if (!id.startsWith("UC")) return@mapNotNull null
        val cols = item.optJSONArray("flexColumns")?.objects().orEmpty().map { it.optJSONObject("musicResponsiveListItemFlexColumnRenderer") }
        val name = runs(cols.getOrNull(0))?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { return@mapNotNull null }
        ArtistResult(name, runs(cols.getOrNull(1))?.objects()?.lastOrNull()?.optString("text").orEmpty(), item.optJSONObject("thumbnail")?.let(::lastThumb), id)
    }

    /** Resultado de /next (radio): paneles de la cola de reproducción. */
    fun radioTracks(root: JSONObject): List<Track> = root.findAll("playlistPanelVideoRenderer").mapNotNull { p ->
        val id = p.optString("videoId").ifBlank { return@mapNotNull null }
        val title = runs(p.optJSONObject("title")?.let { JSONObject().put("runs", it.optJSONArray("runs")) })?.optJSONObject(0)?.optString("text").orEmpty()
        val (artist, album, _) = byline(p.optJSONObject("longBylineText")?.optJSONArray("runs"))
        val dur = parseDuration(p.optJSONObject("lengthText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty())
        Track.stream(id, title, artist, album, dur, lastThumb(p))
    }.distinctBy { it.id }

    fun shelves(root: JSONObject): List<Shelf> = root.findAll("musicCarouselShelfRenderer").mapNotNull { shelf ->
        val title = shelf.pathString("header.musicCarouselShelfBasicHeaderRenderer.title.runs.0.text") ?: return@mapNotNull null
        val cards = shelf.optJSONArray("contents")?.objects().orEmpty().mapNotNull { c ->
            c.optJSONObject("musicTwoRowItemRenderer")?.let(::cardFromTwoRow)
                ?: c.optJSONObject("musicResponsiveListItemRenderer")?.let { songFromListItem(it) }?.let { t ->
                    Card(t.title, t.artist, t.coverUrl, t, null, null)
                }
        }
        if (cards.isEmpty()) null else Shelf(title, cards)
    }

    /** Señal para pedir la página siguiente, si la hay. */
    fun continuation(root: JSONObject): String? =
        root.findAll("nextContinuationData").firstOrNull()?.optString("continuation")?.ifEmpty { null }

    /** Nombres con los que YouTube Music empieza a veces el subtítulo, en los cuatro idiomas. */
    private val kindRe = Regex("álbum|album|single|sencillo|singolo|ep|playlist|lista|lista de reproducción|mix|artista|artist|audiolibro|audiobook|canción|song|música|brano|video|vídeo", RegexOption.IGNORE_CASE)

    /** El subtítulo sin el tipo que a veces pone delante YouTube Music. */
    fun withoutKind(subtitle: String): String =
        if (kindRe.matches(subtitle.substringBefore(" • ").trim())) subtitle.substringAfter(" • ", "") else subtitle

    private fun cardFromTwoRow(o: JSONObject): Card? {
        val title = o.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { return null }
        val subtitle = o.optJSONObject("subtitle")?.optJSONArray("runs")?.objects()?.joinToString("") { it.optString("text") }.orEmpty()
        val nav = o.optJSONObject("navigationEndpoint")
        val cover = lastThumb(o)
        nav?.optJSONObject("watchEndpoint")?.let { w ->
            val vid = w.optString("videoId")
            // Detrás del artista vienen las visualizaciones.
            val artist = withoutKind(subtitle).substringBefore(" • ")
            if (vid.isNotEmpty()) return Card(title, artist, cover, Track.stream(vid, title, artist, "", 0, cover), null, null)
            val pl = w.optString("playlistId")
            if (pl.isNotEmpty()) return Card(title, subtitle, cover, null, "VL$pl", null)
        }
        val browse = nav?.optJSONObject("browseEndpoint")?.optString("browseId")?.takeIf { it.isNotEmpty() }
        return browse?.let { Card(title, subtitle, cover, null, it, null) }
    }

    /** Listas de la cuenta; "Nueva lista" y los accesos sin lista detrás se descartan. */
    fun playlists(root: JSONObject): List<Card> =
        root.findAll("musicTwoRowItemRenderer").mapNotNull(::cardFromTwoRow).filter { it.browseId?.startsWith("VL") == true }.distinctBy { it.browseId }

    /** Artistas, álbumes o listas de una búsqueda: los que se abren con un identificador que empieza por [prefix]. */
    fun found(root: JSONObject, prefix: String): List<Card> = root.findAll("musicResponsiveListItemRenderer").mapNotNull { item ->
        val id = item.pathString("navigationEndpoint.browseEndpoint.browseId")?.takeIf { it.startsWith(prefix) } ?: return@mapNotNull null
        val cols = item.optJSONArray("flexColumns")?.objects().orEmpty().map { it.optJSONObject("musicResponsiveListItemFlexColumnRenderer") }
        val title = runs(cols.getOrNull(0))?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { return@mapNotNull null }
        val subtitle = runs(cols.getOrNull(1))?.objects()?.joinToString("") { it.optString("text") }.orEmpty()
        Card(title, subtitle, item.optJSONObject("thumbnail")?.let(::lastThumb), null, id, null)
    }.distinctBy { it.browseId }

    /** Álbumes y sencillos de la página de un artista, con el título que les da YouTube Music. */
    fun discography(artistPage: JSONObject): List<Shelf> =
        shelves(artistPage).filter { shelf -> shelf.cards.all { it.browseId?.startsWith("MPRE") == true } }

    /** La página de un artista solo trae cinco canciones; aquí está la lista larga. */
    fun allSongsOf(artistPage: JSONObject): String? =
        artistPage.findAll("musicShelfRenderer").firstNotNullOfOrNull { it.pathString("bottomEndpoint.browseEndpoint.browseId") }?.takeIf { it.startsWith("VL") }

    /** Portada, sin pasar del ancho de un teléfono, y biografía de la página de un artista. */
    fun about(artistPage: JSONObject): ArtistAbout {
        val h = listOf("musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer").firstNotNullOfOrNull { artistPage.findAll(it).firstOrNull() } ?: return ArtistAbout()
        val bio = h.optJSONObject("description")?.optJSONArray("runs")?.objects()?.joinToString("") { it.optString("text") }
        return ArtistAbout(
            h.optJSONObject("thumbnail")?.let(::rawThumb)?.replace(Regex("=w\\d+-h\\d+"), "=w1080-h450"),
            bio?.replace("\u200b", "")?.trim()?.ifEmpty { null },
        )
    }

    /** Título y primer subtítulo de la cabecera de una página de colección. */
    fun header(root: JSONObject): Triple<String, String, String?> {
        val h = root.findAll("musicResponsiveHeaderRenderer").firstOrNull() ?: root.findAll("musicDetailHeaderRenderer").firstOrNull()
            ?: root.findAll("musicImmersiveHeaderRenderer").firstOrNull() ?: root.findAll("musicVisualHeaderRenderer").firstOrNull()
        val title = h?.pathString("title.runs.0.text").orEmpty()
        val sub = h?.optJSONObject("straplineTextOne")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
            ?: h?.optJSONObject("subtitle")?.optJSONArray("runs")?.objects()?.firstOrNull { it.optJSONObject("navigationEndpoint") != null }?.optString("text").orEmpty()
        // La cabecera de un álbum trae también la foto del artista: manda la portada.
        return Triple(title, sub, h?.optJSONObject("thumbnail")?.let(::lastThumb) ?: h?.let(::lastThumb))
    }
}
