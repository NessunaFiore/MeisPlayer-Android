package com.nessunafiore.meisplayer.download

import com.nessunafiore.meisplayer.artists.ArtistNames
import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.DetectedSong
import kotlinx.coroutines.CancellationException
import kotlin.math.abs

/**
 * Averigua qué canción es un video de YouTube: oficial, con letra, resubido con otro título o cover.
 * Manda lo que YouTube reconoció por el audio ([detect]); si no hay nada, se busca por título, canal y duración.
 * Como en el escritorio, el audio sigue siendo el del video pedido: de aquí solo salen los datos. Ante la duda, null.
 */
class SongIdentifier(private val search: suspend (String) -> List<Track>, private val detect: suspend (String) -> List<DetectedSong> = { emptyList() }) {
    data class Info(val title: String, val artist: String, val album: String, val cover: String?, val isCover: Boolean)

    suspend fun identify(videoId: String, title: String, channel: String, durationMs: Long): Info? {
        val detected = try { detect(videoId) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
        // Varias canciones: es una recopilación y no le corresponde ninguna en particular.
        if (detected.size > 1) return null
        detected.firstOrNull()?.let { song ->
            // La duración del catálogo descarta videos largos (bucles, vlogs) que solo contienen la canción.
            val listed = try { search("${song.title} ${song.artist}") } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
            return fromDetected(title, channel, durationMs, song, listed)
        }
        val clean = cleanTitle(title)
        // Primero el título solo: en los videos con letra el canal no es el artista y estropea la búsqueda.
        for (query in listOf(clean, "$clean $channel").map(String::trim).filter(String::isNotEmpty).distinct()) {
            pick(title, channel, durationMs, search(query))?.let { return it }
        }
        return null
    }

    companion object {
        private const val COVER_MS = 6_000L
        private const val LIVE_MS = 4_000L
        /** Un video oficial puede llevar introducción o cierre que la canción no tiene. */
        private const val VIDEO_MS = 90_000L

        private val noise = setOf(
            "official", "oficial", "video", "videoclip", "clip", "audio", "lyrics", "lyric", "letra", "letras", "hd", "4k", "hq", "mv", "visualizer",
            "music", "topic", "vevo", "feat", "ft", "con", "with", "y", "and", "the", "de", "sub", "subs", "subtitulado", "subtitulada", "subtitulos", "traducida", "traduccion",
        )
        private val lyricMarks = setOf("lyrics", "lyric", "letra", "letras", "sub", "subs", "subtitulado", "subtitulada", "subtitulos", "traducida", "traduccion")
        private val languages = setOf("espanol", "ingles", "english", "spanish", "en")
        private val coverMarks = setOf("cover", "covers", "covered")
        /** Otras grabaciones: solo valen si el video también lo dice. */
        private val otherTakes = setOf("remix", "karaoke", "instrumental", "cover", "acoustic", "acustico", "acustica", "slowed", "sped", "nightcore", "demo", "tribute", "edit")
        private val altered = linkedMapOf("slowed" to "Slowed", "sped" to "Sped Up", "nightcore" to "Nightcore", "remix" to "Remix", "karaoke" to "Karaoke", "instrumental" to "Instrumental")
        private val liveMarks = setOf("live", "vivo", "directo")

        private fun words(text: String): Set<String> =
            normalize(text.replace(Regex("[^\\p{L}\\p{N}]+"), " ")).split(' ').filter { it.isNotEmpty() }.toSet()

        /** Título sin etiquetas de video ni signos, para buscar. */
        fun cleanTitle(title: String): String = title.replace(Regex("[^\\p{L}\\p{N}'’]+"), " ").split(' ')
            .filter { w -> w.isNotEmpty() && words(w).none { it in noise - setOf("con", "with", "y", "and", "the", "de") || it in coverMarks } }.joinToString(" ")

        private fun base(title: String) = title.replace(Regex("\\(.*?\\)|\\[.*?]"), " ")

        fun pick(title: String, channel: String, durationMs: Long, found: List<Track>): Info? {
            val songs = found.filter { it.album.isNotBlank() && it.title.isNotBlank() }
            return if (words(title).any { it in coverMarks }) coverOf(title, channel, durationMs, songs) else original(title, channel, durationMs, songs)
        }

        fun fromDetected(title: String, channel: String, durationMs: Long, song: DetectedSong, listed: List<Track>): Info? {
            val same = listed.filter { words(it.title) == words(song.title) && words(ArtistNames.main(it.artist)).any { w -> w in words(song.artist) } && it.durationMs > 0 }
            if (durationMs > 0 && same.isNotEmpty() && same.none { abs(durationMs - it.durationMs) <= maxOf(VIDEO_MS, it.durationMs * 2 / 5) }) return null
            val given = words(title); val cover = song.cover?.let(::largeCover)
            val byOriginal = words(song.artist).let { it.isNotEmpty() && given.containsAll(it) && !words(channel).containsAll(it) }
            if (given.any { it in coverMarks } && byOriginal && words(song.title).none { it in coverMarks }) {
                val name = "${base(song.title).trim()} (Cover)"
                return Info(name, channel.ifBlank { song.artist }, name, cover, true)
            }
            // Un audio alterado conserva la marca, para no hacerse pasar por la grabación original.
            val mark = altered.entries.firstOrNull { it.key in given && it.key !in words(song.title) }?.value
            return Info(if (mark == null) song.title else "${song.title} ($mark)", song.artist, song.album, cover, false)
        }

        private fun gap(durationMs: Long, c: Track): Long = if (durationMs <= 0 || c.durationMs <= 0) 0 else abs(durationMs - c.durationMs)

        private fun original(title: String, channel: String, durationMs: Long, songs: List<Track>): Info? {
            val given = words("$title $channel")
            val ignored = noise + words(channel) + if (given.any { it in lyricMarks }) languages else emptySet()
            return songs.filter { c ->
                val name = words(base(c.title)); val whole = words(c.title); val singer = words(ArtistNames.main(c.artist))
                val hidden = whole - given
                name.isNotEmpty() && singer.isNotEmpty() && given.containsAll(singer) && given.containsAll(name) &&
                    // Lo que sobra en el título del video tiene que estar en el candidato: "remix" no vale por la original.
                    (words(title) - ignored - whole - words(c.artist)).isEmpty() && hidden.none { it in otherTakes } &&
                    gap(durationMs, c) <= if (hidden.any { it in liveMarks }) LIVE_MS else VIDEO_MS
            }.minWithOrNull(compareBy({ (words(it.title) - given - noise).size }, { gap(durationMs, it) }))?.let { info(it) }
        }

        private fun coverOf(title: String, channel: String, durationMs: Long, songs: List<Track>): Info? {
            val given = words(title)
            val named = songs.filter { c -> words(base(c.title)).let { it.isNotEmpty() && given.containsAll(it) } }
            // Quien hace el cover lo tiene publicado: esos son sus datos exactos.
            named.filter { c -> words(ArtistNames.main(c.artist)).let { it.isNotEmpty() && words(channel).containsAll(it) } && gap(durationMs, c) <= COVER_MS }
                .minByOrNull { gap(durationMs, it) }?.let { return info(it).copy(isCover = true) }
            // Si no, nombre y portada de la original, pero firmado por quien canta y marcado como cover.
            val source = named.filter { c ->
                val singer = words(ArtistNames.main(c.artist))
                singer.isNotEmpty() && given.containsAll(singer) && (singer - words(base(c.title))).isNotEmpty() && words(c.title).none { it in otherTakes }
            }.maxByOrNull { words(base(it.title)).size } ?: return null
            val name = "${base(source.title).trim()} (Cover)"
            return Info(name, channel.ifBlank { source.artist }, name, source.coverUrl?.let(::largeCover), true)
        }

        private fun info(t: Track) = Info(t.title, t.artist, t.album, t.coverUrl?.let(::largeCover), false)

        /** Portada grande y siempre en JPEG, que es lo que se escribe en las etiquetas. */
        fun largeCover(url: String): String {
            if ("googleusercontent.com" !in url && "ggpht.com" !in url) return url
            return url.replace(Regex("=[wsh]\\d+.*$"), "") + "=w1000-h1000-l90-rj"
        }
    }
}
