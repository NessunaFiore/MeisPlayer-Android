package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.data.db.DownloadRow
import com.nessunafiore.meisplayer.data.db.DownloadStatus
import com.nessunafiore.meisplayer.feature.downloads.HistoryFilter
import com.nessunafiore.meisplayer.feature.downloads.matching
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryFilterTest {
    private fun row(id: Long, title: String, status: String) = DownloadRow(id, "v$id", title, "Artista", "", null, 0, status, 0, null, null)

    private val rows = listOf(row(1, "Canción", DownloadStatus.DONE), row(2, "Otra", DownloadStatus.SKIPPED), row(3, "Mala", DownloadStatus.FAILED))

    @Test
    fun filtersByTextAndStatus() {
        fun ids(text: String, filter: HistoryFilter) = rows.matching(text, filter).map { it.id }
        assertEquals(listOf(1L, 2L, 3L), ids("", HistoryFilter.ALL))
        assertEquals(listOf(1L), ids("cancion", HistoryFilter.ALL))
        assertEquals(listOf(1L, 2L), ids("artista", HistoryFilter.DONE))
        assertEquals(listOf(3L), ids("", HistoryFilter.FAILED))
    }
}
