package com.nessunafiore.meisplayer.artists

import com.nessunafiore.meisplayer.data.db.ArtistPhoto
import com.nessunafiore.meisplayer.data.db.ArtistPhotoDao
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Fotos de artista: se buscan una vez en YouTube Music (sin cuenta), se recuerdan y se renuevan de vez en cuando. */
class ArtistPhotos(private val scope: CoroutineScope, private val dao: ArtistPhotoDao, private val yt: YtMusic) {
    private val _photos = MutableStateFlow<Map<String, ArtistPhoto>>(emptyMap())
    /** Clave: [key] del nombre. */
    val photos: StateFlow<Map<String, ArtistPhoto>> = _photos.asStateFlow()
    private val ready = scope.launch(Dispatchers.IO) { val saved = dao.all().associateBy { it.name }; _photos.update { saved + it } }
    private var job: Job? = null

    /** Busca las que falten, de una en una. Un fallo de red corta la pasada sin marcar nada. */
    @Synchronized
    fun ensure(names: List<String>) {
        job?.cancel()
        job = scope.launch(Dispatchers.IO) {
            ready.join()
            for (name in names.distinctBy(::key)) {
                if (!due(_photos.value[key(name)])) continue
                val url = try { find(name) } catch (e: CancellationException) { throw e } catch (e: Exception) { return@launch }
                save(name, url ?: _photos.value[key(name)]?.url.orEmpty(), manual = false)
                delay(PAUSE_MS)
            }
        }
    }

    private suspend fun find(name: String): String? {
        ArtistNames.pick(name, yt.searchArtists(name))?.let { return it }
        val first = ArtistNames.main(name)
        return if (first == name) null else ArtistNames.pick(name, yt.searchArtists(first))
    }

    /** Foto elegida a mano: ya no se renueva sola. */
    fun choose(name: String, url: String) { scope.launch(Dispatchers.IO) { save(name, url, manual = true) } }

    private fun save(name: String, url: String, manual: Boolean) {
        // Una búsqueda en curso no pisa lo que la persona acaba de elegir.
        if (!manual && _photos.value[key(name)]?.manual == true) return
        val photo = ArtistPhoto(key(name), url, System.currentTimeMillis(), manual)
        dao.save(photo)
        _photos.update { it + (photo.name to photo) }
    }

    private fun due(photo: ArtistPhoto?): Boolean {
        if (photo == null) return true
        if (photo.manual) return false
        val life = if (photo.url.isEmpty()) RETRY_MS else REFRESH_MS
        return System.currentTimeMillis() - photo.checkedAt > life
    }

    companion object {
        private const val DAY = 24 * 3600_000L
        private const val REFRESH_MS = 90 * DAY
        private const val RETRY_MS = 30 * DAY
        private const val PAUSE_MS = 600L
        fun key(name: String) = name.trim().lowercase()
    }
}

/** Foto guardada del artista, o null si no hay. */
fun Map<String, ArtistPhoto>.of(name: String): String? = this[ArtistPhotos.key(name)]?.url?.ifEmpty { null }
