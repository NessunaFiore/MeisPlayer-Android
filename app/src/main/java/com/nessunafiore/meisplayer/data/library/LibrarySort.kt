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

fun List<Track>.groupByAlbum(): List<Group> =
    filter { it.album.isNotBlank() }.groupBy { it.album.lowercase() to it.artist.lowercase() }.map { (_, ts) ->
        Group("album:${ts[0].album}:${ts[0].artist}", ts[0].album, ts[0].artist, ts[0].coverUrl, ts)
    }.sortedBy { it.title.lowercase() }

fun List<Track>.groupByArtist(): List<Group> =
    filter { it.artist.isNotBlank() }.groupBy { it.artist.lowercase() }.map { (_, ts) ->
        Group("artist:${ts[0].artist}", ts[0].artist, "${ts.size}", ts[0].coverUrl, ts)
    }.sortedBy { it.title.lowercase() }

fun List<Track>.groupByFolder(): List<Group> =
    groupBy { it.folder }.map { (folder, ts) ->
        Group("folder:$folder", folder.trimEnd('/').substringAfterLast('/').ifBlank { folder }, folder, ts[0].coverUrl, ts)
    }.sortedBy { it.title.lowercase() }
