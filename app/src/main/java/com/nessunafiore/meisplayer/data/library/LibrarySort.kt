package com.nessunafiore.meisplayer.data.library

import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.model.Track

/** Claves iguales a las de library.sort.* del escritorio. */
enum class SortMode(val key: String) {
    TITLE_ASC("titleAsc"), TITLE_DESC("titleDesc"), ARTIST("artist"), ALBUM("album"),
    LONGEST("longest"), SHORTEST("shortest");

    companion object { fun fromKey(k: String) = entries.firstOrNull { it.key == k } ?: TITLE_ASC }
}

fun List<Track>.sortedBy(mode: SortMode): List<Track> = when (mode) {
    SortMode.TITLE_ASC -> sortedBy { it.title.lowercase() }
    SortMode.TITLE_DESC -> sortedByDescending { it.title.lowercase() }
    SortMode.ARTIST -> sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
    SortMode.ALBUM -> sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
    SortMode.LONGEST -> sortedByDescending { it.durationMs }
    SortMode.SHORTEST -> sortedBy { it.durationMs }
}

fun List<Track>.filterQuery(query: String): List<Track> {
    val q = normalize(query)
    if (q.isEmpty()) return this
    return filter { normalize("${it.title} ${it.artist} ${it.album}").contains(q) }
}

data class Group(val key: String, val title: String, val subtitle: String, val cover: String?, val tracks: List<Track>)

private val TOPIC_SUFFIX = Regex("\\s*-\\s*(topic|tema|argomento|thema|thème|theme|トピック|주제|тема|主题|主題)\\s*$", RegexOption.IGNORE_CASE)
private val COLLAB_SPLIT = Regex("\\s*(?:,|;|\\bfeat\\.?|\\bft\\.?|\\bfeaturing\\b)\\s*", RegexOption.IGNORE_CASE)

/** Quita el sufijo de canal temático de YouTube (`- Tema`, `- Topic`, etc.). */
fun cleanArtist(raw: String): String = raw.trim().replace(TOPIC_SUFFIX, "").trim()

/** Primer artista acreditado, ignorando colaboradores tras coma o feat. */
fun primaryArtist(raw: String): String {
    val clean = cleanArtist(raw)
    return clean.split(COLLAB_SPLIT).firstOrNull()?.trim().orEmpty().ifEmpty { clean }
}

/** Agrupa el mismo álbum aunque algunas pistas incluyan colaboradores o sufijos `- Tema`. */
fun List<Track>.groupByAlbum(): List<Group> =
    filter { it.album.isNotBlank() }
        .groupBy { normalize(it.album) to normalize(primaryArtist(it.artist)) }
        .map { (pair, ts) ->
            val subtitle = ts.map { cleanArtist(it.artist) }.filter { it.isNotBlank() }.minByOrNull { it.length } ?: cleanArtist(ts[0].artist)
            val cover = ts.firstNotNullOfOrNull { it.coverUrl }
            Group("album:${pair.first}:${pair.second}", ts[0].album.trim(), subtitle, cover, ts)
        }
        .sortedBy { it.title.lowercase() }

fun List<Track>.groupByArtist(): List<Group> =
    filter { primaryArtist(it.artist).isNotBlank() }
        .groupBy { normalize(primaryArtist(it.artist)) }
        .map { (key, ts) ->
            val name = ts.map { primaryArtist(it.artist) }.filter { it.isNotBlank() }.minByOrNull { it.length } ?: primaryArtist(ts[0].artist)
            val cover = ts.firstNotNullOfOrNull { it.coverUrl }
            Group("artist:$key", name, "${ts.size}", cover, ts)
        }
        .sortedBy { it.title.lowercase() }

fun List<Track>.groupByFolder(): List<Group> =
    groupBy { it.folder }.map { (folder, ts) ->
        Group("folder:$folder", folder.trimEnd('/').substringAfterLast('/').ifBlank { folder }, folder, ts[0].coverUrl, ts)
    }.sortedBy { it.title.lowercase() }
