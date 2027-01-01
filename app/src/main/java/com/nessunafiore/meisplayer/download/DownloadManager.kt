package com.nessunafiore.meisplayer.download

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.core.content.ContextCompat
import com.nessunafiore.meisplayer.data.db.DownloadDao
import com.nessunafiore.meisplayer.data.db.DownloadRow
import com.nessunafiore.meisplayer.data.db.DownloadStatus
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.library.cleanArtist
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.lyrics.LyricsRepository
import com.nessunafiore.meisplayer.core.util.Rerun
import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.PythonBridge
import com.nessunafiore.meisplayer.streaming.VideoMusic
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * Cola de descargas persistente (tabla downloads). Una canción cada vez: yt-dlp (Python) -> etiquetas con
 * mutagen -> Música/MeisPlayer. Pausar significa "parar tras esta", como en el escritorio.
 */
class DownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dao: DownloadDao,
    private val saved: SavedFiles,
    private val python: PythonBridge,
    private val downloader: StreamDownloader,
    private val http: OkHttpClient,
    private val lyrics: LyricsRepository,
    private val settings: SettingsStore,
    private val library: LibraryRepository,
    private val yt: YtMusic,
) {
    private val _rows = MutableStateFlow<List<DownloadRow>>(emptyList())
    val rows: StateFlow<List<DownloadRow>> = _rows.asStateFlow()
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()
    private val _needsStorage = MutableStateFlow(false)
    /** Hay algo por descargar y falta el permiso para guardarlo. */
    val needsStorage: StateFlow<Boolean> = _needsStorage.asStateFlow()
    private val identifier = SongIdentifier(yt::searchSongs, VideoMusic(http)::of)
    private val worker = Rerun(scope, ::work)

    init {
        scope.launch(Dispatchers.IO) { dao.resetRunning(); reload() }
    }

    private fun reload() { _rows.value = dao.all() }

    fun add(tracks: List<Track>) {
        scope.launch(Dispatchers.IO) {
            for (t in tracks) {
                val vid = t.videoId ?: continue
                if (known(vid) && (waiting(vid) || onPhone(t, vid))) continue
                dao.insert(vid, t.title, t.artist, t.album, t.coverUrl, t.durationMs)
            }
            reload(); _paused.value = false; kick()
        }
    }

    private fun waiting(videoId: String) = _rows.value.any { it.videoId == videoId && (it.status == DownloadStatus.PENDING || it.status == DownloadStatus.RUNNING) }
    private fun onPhone(track: Track, videoId: String) = saved.get(videoId) != null || alreadyInLibrary(track.title, track.artist)

    /** Se pidió antes y no falló; no asegura que el archivo siga ahí. */
    fun known(videoId: String) = _rows.value.any { it.videoId == videoId && it.status != DownloadStatus.FAILED }

    /** Ya está en el teléfono o en camino, así que no hace falta ofrecer su descarga. */
    suspend fun has(track: Track): Boolean = withContext(Dispatchers.IO) { track.videoId?.let { waiting(it) || onPhone(track, it) } ?: true }

    fun pause() { _paused.value = true }
    fun resume() { _paused.value = false; kick() }
    /** Sigue solo si quedó algo a medias. */
    fun resumeIfNeeded() { if (hasWork()) resume() else _paused.value = false }
    fun retry(ids: List<Long>) {
        scope.launch(Dispatchers.IO) {
            ids.forEach { dao.update(it, DownloadStatus.PENDING) }
            reload(); _paused.value = false; kick()
        }
    }
    fun remove(id: Long) { scope.launch(Dispatchers.IO) { dao.delete(id); reload() } }
    fun clearFinished() { scope.launch(Dispatchers.IO) { dao.clearFinished(); reload() } }

    /** Registra en el reporte/historial de descargas una canción que no se encontró al importar. */
    fun recordMissing(title: String, artist: String, album: String = "", cover: String? = null, durationMs: Long = 0L) {
        scope.launch(Dispatchers.IO) {
            dao.recordNotFound(title, artist, album, cover, durationMs)
            reload()
        }
    }

    fun hasWork() = _rows.value.any { it.status == DownloadStatus.PENDING || it.status == DownloadStatus.RUNNING }

    /** Sin permiso, lo pendiente espera en pausa. */
    fun storageAnswered(ok: Boolean) {
        _needsStorage.value = false
        if (ok) { library.rescan(); resume() } else _paused.value = true
    }

    private fun kick() {
        if (!StorageAccess.granted(context)) { _needsStorage.value = true; return }
        ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
        worker.ask()
    }

    private suspend fun work() {
        try {
            // Lo que no se pudo anotar la última vez vuelve a estar pendiente.
            dao.resetRunning()
            while (!_paused.value) {
                val job = dao.all().filter { it.status == DownloadStatus.PENDING }.minByOrNull { it.id } ?: break
                runOne(job)
            }
            reload()
        } catch (e: SQLiteException) {
            // Por ejemplo, sin espacio: se para aquí y se puede reanudar después.
            Log.w("MeisDownloads", "no se pudo guardar el avance", e)
            _paused.value = true
            _rows.value = _rows.value.map { if (it.status == DownloadStatus.RUNNING) it.copy(status = DownloadStatus.FAILED) else it }
        }
    }

    private suspend fun runOne(pending: DownloadRow) {
        val tmp = File(context.cacheDir, "dl").apply { mkdirs() }
        dao.update(pending.id, DownloadStatus.RUNNING, 0); reload()
        try {
            // Primero se sabe qué canción es: de eso dependen el nombre, la letra y si ya está en la biblioteca.
            val row = identified(pending)
            if (alreadyInLibrary(row.title, row.artist)) { dao.update(row.id, DownloadStatus.SKIPPED, 100); return }
            val file = downloader.download(row.videoId, tmp) { p ->
                dao.update(row.id, DownloadStatus.RUNNING, p); _rows.value = _rows.value.map { if (it.id == row.id) it.copy(progress = p) else it }
            }
            val clean = cleanArtist(row.artist).ifBlank { row.artist }
            val track = Track.stream(row.videoId, row.title, clean, row.album, row.durationMs, row.cover)
            // Si la portada oficial no se pudo bajar, vale la que ya traía.
            val cover = row.cover?.let { fetchBytes(it) } ?: pending.cover?.let { fetchBytes(it) }
            val text = if (settings.value.lyricsOnline) lyrics.textFor(track) else null
            // Sin álbum, Android agrupa los archivos por carpeta y todos compartirían portada.
            val album = row.album.ifBlank { row.title }
            runCatching { python.tag(file, row.title, clean, album, cover, text) }
            val uri = MediaStoreSaver.save(context, file, MediaStoreSaver.safeName(clean, row.title))
            file.delete()
            if (uri == null) throw IllegalStateException("save")
            dao.update(row.id, DownloadStatus.DONE, 100, null, uri.toString())
            library.rescan()
        } catch (e: Exception) {
            dao.update(pending.id, DownloadStatus.FAILED, 0, e.javaClass.simpleName)
        } finally {
            reload()
        }
    }

    /** Datos oficiales de un video de YouTube. Un fallo de red o una duda no detienen la descarga. */
    private suspend fun identified(row: DownloadRow): DownloadRow {
        // Audius ya trae datos propios, y con álbum la canción ya es la oficial de YouTube Music.
        if (row.videoId.startsWith(Track.AUDIUS_PREFIX)) return row
        if (row.album.isNotBlank()) return row.copy(cover = row.cover?.let(SongIdentifier::largeCover))
        val info = try { identifier.identify(row.videoId, row.title, row.artist, row.durationMs) }
            catch (e: CancellationException) { throw e } catch (e: Exception) { null } ?: return row
        val known = row.copy(title = info.title, artist = info.artist, album = info.album, cover = info.cover ?: row.cover)
        dao.describe(known); reload()
        return known
    }

    private fun alreadyInLibrary(title: String, artist: String): Boolean {
        // Lo que va entre paréntesis también cuenta: "(Cover)" o "(En Vivo)" es otra grabación.
        fun key(t: String, a: String) = normalize("$t $a".replace(Regex("[()\\[\\]]"), " "))
        val wanted = key(title, artist)
        return library.songs.value.any { key(it.title, it.artist) == wanted }
    }

    private suspend fun fetchBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { http.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body?.bytes() else null } }.getOrNull()
    }
}
