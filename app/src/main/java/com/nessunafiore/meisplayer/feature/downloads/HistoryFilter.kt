package com.nessunafiore.meisplayer.feature.downloads

import androidx.annotation.StringRes
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.data.db.DownloadRow
import com.nessunafiore.meisplayer.data.db.DownloadStatus

enum class HistoryFilter(@StringRes val label: Int) {
    ALL(R.string.downloads_all), DONE(R.string.status_completed), FAILED(R.string.status_error)
}

fun List<DownloadRow>.matching(text: String, filter: HistoryFilter): List<DownloadRow> {
    val wanted = normalize(text)
    return filter { row ->
        val failed = row.status == DownloadStatus.FAILED
        val status = filter == HistoryFilter.ALL || failed == (filter == HistoryFilter.FAILED)
        status && normalize("${row.title} ${row.album} ${row.artist}").contains(wanted)
    }
}
