package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.download.DownloadManager

/** Las descargas en marcha, las terminadas y las que fallaron. */
class DownloadsViewModel(private val downloads: DownloadManager) : ViewModel() {
    val rows = downloads.rows
    val paused = downloads.paused
    val needsStorage = downloads.needsStorage

    fun storageAnswered(ok: Boolean) = downloads.storageAnswered(ok)
    fun pause() = downloads.pause()
    fun resume() = downloads.resume()
    fun retry(ids: List<Long>) = downloads.retry(ids)
    fun remove(id: Long) = downloads.remove(id)
    fun clearFinished() = downloads.clearFinished()
}

@Composable
fun downloadsViewModel() = graphViewModel { DownloadsViewModel(downloads) }
