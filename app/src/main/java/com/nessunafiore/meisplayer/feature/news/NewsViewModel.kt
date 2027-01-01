package com.nessunafiore.meisplayer.feature.news

import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.news.News

class NewsViewModel(private val news: News) : ViewModel() {
    val open = news.open
    fun seen() = news.seen()
}
