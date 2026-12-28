package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.artists.ArtistNames
import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Encuentra la página de un artista del que solo se sabe el nombre. */
class ArtistViewModel(private val yt: YtMusic) : ViewModel() {
    /** Por nombre: al volver a él ya no se busca otra vez. Dentro, null si no tiene página. */
    private val _pages = MutableStateFlow<Map<String, Load<ArtistResult?>>>(emptyMap())
    val pages: StateFlow<Map<String, Load<ArtistResult?>>> = _pages.asStateFlow()

    fun open(name: String) {
        val known = _pages.value[name]
        if (known == Load.Loading || known is Load.Done) return
        _pages.update { it + (name to Load.Loading) }
        viewModelScope.launch { val page = load { find(name) }; _pages.update { it + (name to page) } }
    }

    private suspend fun find(name: String): ArtistResult? {
        ArtistNames.page(name, yt.searchArtists(name))?.let { return it }
        val first = ArtistNames.main(name)
        return if (first == name) null else ArtistNames.page(name, yt.searchArtists(first))
    }
}
