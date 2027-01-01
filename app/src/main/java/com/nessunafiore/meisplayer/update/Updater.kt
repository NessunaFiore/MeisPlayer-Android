package com.nessunafiore.meisplayer.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nessunafiore.meisplayer.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data object Failed : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data object Installing : UpdateState
}

/** Actualiza desde la última publicación de GitHub. Android comprueba además que la firma sea la misma. */
class Updater(private val app: Context, private val scope: CoroutineScope, private val http: OkHttpClient) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun check(): Job = launchOnce {
        _state.value = UpdateState.Checking
        val found = withContext(Dispatchers.IO) { latest() }
        _state.value = if (found == null) UpdateState.Latest else UpdateState.Available(found)
    }

    /** Búsqueda callada al abrir la app, una vez al día. Sin conexión no molesta y se repite al volver a abrirla. */
    fun checkDaily() {
        val busy = state.value.let { it is UpdateState.Available || it is UpdateState.Downloading || it == UpdateState.Installing }
        if (busy || job?.isActive == true || !isDue(prefs.getLong(LAST, 0), System.currentTimeMillis())) return
        job = scope.launch {
            val found = try { withContext(Dispatchers.IO) { latest() } } catch (e: CancellationException) { throw e } catch (_: Exception) { return@launch }
            prefs.edit().putLong(LAST, System.currentTimeMillis()).apply()
            if (found != null) { _state.value = UpdateState.Available(found); UpdateNotice(app).available(found.version) }
        }
    }

    /** Al abrir Configuración: mira una vez si hay versión nueva, sin notificación ni aviso si falla. */
    fun checkQuietly() {
        if (state.value != UpdateState.Idle || job?.isActive == true) return
        job = scope.launch {
            val found = try { withContext(Dispatchers.IO) { latest() } } catch (e: CancellationException) { throw e } catch (_: Exception) { return@launch }
            _state.value = if (found == null) UpdateState.Latest else UpdateState.Available(found)
        }
    }

    fun canInstall() = Build.VERSION.SDK_INT < 26 || app.packageManager.canRequestPackageInstalls()

    /** Pantalla donde se permite instalar desde MeisPlayer; Android lo exige una vez. */
    fun permissionIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))

    fun install(release: Release): Job = launchOnce {
        val file = withContext(Dispatchers.IO) { download(release) }
        _state.value = UpdateState.Installing
        withContext(Dispatchers.IO) { commit(file) }
    }

    /** El instalador del sistema no terminó, o la persona lo canceló. */
    fun failed() { _state.value = UpdateState.Failed }

    private fun launchOnce(block: suspend () -> Unit): Job {
        job?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) { _state.value = UpdateState.Failed }
        }.also { job = it }
    }

    private fun latest(): Release? {
        // Lo publicado es la versión normal: la beta no debe instalarla.
        if (BuildConfig.BETA) return null
        val request = Request.Builder().url(LATEST).header("User-Agent", "MeisPlayer").header("Accept", "application/vnd.github+json").build()
        http.newCall(request).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            return Release.pick(JSONObject(r.body!!.string()), BuildConfig.VERSION_NAME)
        }
    }

    private fun download(release: Release): File {
        val file = File(app.cacheDir, "update.apk")
        val hash = java.security.MessageDigest.getInstance("SHA-256")
        var done = 0L
        http.newCall(Request.Builder().url(release.url).header("User-Agent", "MeisPlayer").build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            file.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                val input = r.body!!.byteStream()
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n); hash.update(buffer, 0, n); done += n
                    _state.value = UpdateState.Downloading((done * 100 / release.size.coerceAtLeast(1)).toInt().coerceAtMost(100))
                }
            }
        }
        val hex = hash.digest().joinToString("") { "%02x".format(it) }
        if (done != release.size || (release.digest != null && release.digest != "sha256:$hex")) { file.delete(); throw IOException("descarga dañada") }
        return file
    }

    private fun commit(file: File) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            // Desde Android 12, una app puede actualizarse a sí misma sin preguntar.
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(app, id, Intent(app, UpdateReceiver::class.java).setAction(UpdateReceiver.RESULT), mutable or PendingIntent.FLAG_UPDATE_CURRENT)
            session.commit(result.intentSender)
        }
        file.delete()
    }

    companion object {
        private const val LATEST = "https://api.github.com/repos/NessunaFiore/MeisPlayer-Android/releases/latest"
        private const val LAST = "lastCheck"
        private const val DAY = 24 * 60 * 60 * 1000L

        /** Toca buscar si pasó un día, o si el reloj del teléfono se atrasó. */
        fun isDue(last: Long, now: Long) = now - last !in 0 until DAY
    }
}
