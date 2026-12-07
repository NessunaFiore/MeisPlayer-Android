package com.example.meisplayerandroid.ui

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.meisplayerandroid.data.PythonRepository
import com.example.meisplayerandroid.model.Cancion
import com.example.meisplayerandroid.model.HistorialItem
import com.example.meisplayerandroid.utils.CARPETA_APP
import com.example.meisplayerandroid.utils.valorUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PythonRepository(application)
    private val historialFile = File(application.filesDir, "historial.json")
    private val listaFile = File(application.filesDir, "ultima_lista.json")

    var pantallaActual by mutableStateOf("inicio")
    var url by mutableStateOf("")
    var cargando by mutableStateOf(false)
    var mensajeError by mutableStateOf("")
    var mensajeEstado by mutableStateOf("Listo para buscar")
    var tituloLista by mutableStateOf("")

    var modoSeleccionado by mutableStateOf("scraping")
    var clientId by mutableStateOf("")
    var clientSecret by mutableStateOf("")
    var spotifyAutorizado by mutableStateOf(false)
    var autorizando by mutableStateOf(false)
    var mensajeAjustes by mutableStateOf("")

    var modoTema by mutableStateOf("oscuro")

    val cancionesState = mutableStateListOf<Cancion>()
    var historialJson by mutableStateOf("[]")
    var mostrarDialogoBorrar by mutableStateOf(false)

    var descargandoGlobal by mutableStateOf(false)
    var pausado by mutableStateOf(false)
    var progresoActual by mutableIntStateOf(0)
    var progresoTotal by mutableIntStateOf(0)
    var textoDescarga by mutableStateOf("")
    var cancionActual by mutableStateOf("")
    var animacionPuntos by mutableIntStateOf(0)

    var exitos by mutableIntStateOf(0)
    var fallos by mutableIntStateOf(0)

    private var busquedaActual = 0
    private var animacionJob: Job? = null

    init {
        val prefs = application.getSharedPreferences("meis_player_prefs", Context.MODE_PRIVATE)
        modoTema = prefs.getString("modo_tema", "oscuro") ?: "oscuro"
        cargarDatosIniciales()
    }

    fun cambiarTema(nuevoTema: String) {
        modoTema = nuevoTema
        val prefs = getApplication<Application>().getSharedPreferences("meis_player_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("modo_tema", nuevoTema).apply()
    }

    private fun cargarDatosIniciales() {
        if (cancionesState.isEmpty() && historialJson == "[]") {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    if (historialFile.exists()) historialJson = historialFile.readText()
                    if (listaFile.exists()) {
                        val json = JSONObject(listaFile.readText())
                        tituloLista = json.optString("titulo", "")
                        val array = json.getJSONArray("canciones")
                        val lista = mutableListOf<Cancion>()
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            lista.add(
                                Cancion(
                                    i,
                                    obj.getString("name"),
                                    obj.getString("artist"),
                                    obj.getString("url"),
                                    obj.getString("durationStr"),
                                    if (obj.isNull("coverUrl")) null else obj.getString("coverUrl"),
                                    obj.getString("rawJson")
                                )
                            )
                        }
                        withContext(Dispatchers.Main) {
                            cancionesState.clear()
                            cancionesState.addAll(lista)
                        }
                    }
                    val configJson = repository.obtenerConfiguracionActual()
                    val configObj = JSONObject(configJson)
                    modoSeleccionado = configObj.optString("modo", "scraping")
                    clientId = configObj.optString("client_id", "")
                    clientSecret = configObj.optString("client_secret", "")
                    spotifyAutorizado = repository.consultarSpotifyAutorizado()
                } catch (e: Exception) {
                }
            }
        }
    }

    fun iniciarAnimacionPuntos() {
        animacionJob?.cancel()
        animacionJob = viewModelScope.launch {
            while (descargandoGlobal) {
                animacionPuntos = (animacionPuntos + 1) % 4
                delay(500)
            }
        }
    }

    fun obtenerHistorial(): List<HistorialItem> {
        return try {
            val array = JSONArray(historialJson)
            val lista = mutableListOf<HistorialItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                lista.add(
                    HistorialItem(
                        tipo = obj.getString("tipo"),
                        url = obj.getString("url"),
                        nombre = obj.getString("nombre"),
                        portada = obj.optString("portada", "").takeIf { valorUtil(it) }
                    )
                )
            }
            lista
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun guardarListaEnArchivo() {
        val array = JSONArray()
        cancionesState.forEach {
            val obj = JSONObject()
            obj.put("name", it.name)
            obj.put("artist", it.artist)
            obj.put("url", it.url)
            obj.put("durationStr", it.durationStr)
            obj.put("coverUrl", it.coverUrl ?: JSONObject.NULL)
            obj.put("rawJson", it.rawJson)
            array.put(obj)
        }
        val jsonGuardar = JSONObject().apply {
            put("titulo", tituloLista)
            put("canciones", array)
        }
        try {
            listaFile.writeText(jsonGuardar.toString())
        } catch (e: Exception) {
        }
    }

    fun guardarHistorialEnMemoria(lista: List<HistorialItem>) {
        val array = JSONArray()
        lista.forEach {
            val obj = JSONObject()
            obj.put("tipo", it.tipo)
            obj.put("url", it.url)
            obj.put("nombre", it.nombre)
            obj.put("portada", it.portada ?: JSONObject.NULL)
            array.put(obj)
        }
        historialJson = array.toString()
        try {
            historialFile.writeText(historialJson)
        } catch (e: Exception) {
        }
    }

    fun ejecutarBusqueda(esDesdeHistorial: Boolean = false) {
        if (url.isBlank()) return
        cargando = true
        mensajeError = ""
        mensajeEstado = "Buscando canciones..."
        if (!esDesdeHistorial) cancionesState.clear()

        busquedaActual++
        val miBusqueda = busquedaActual

        viewModelScope.launch {
            var resultado = repository.buscar(url, modoSeleccionado)

            val primerJson = try {
                JSONObject(resultado)
            } catch (e: Exception) {
                null
            }
            if (primerJson != null && !primerJson.optBoolean("ok") && primerJson.optBoolean("requiere_autorizacion")) {
                mensajeEstado = "Autorizando con Spotify..."
                val errorAuth = repository.autorizarSpotify()
                if (errorAuth != null) {
                    mensajeError = errorAuth
                    mensajeEstado = "Error."
                    cargando = false
                    return@launch
                }
                spotifyAutorizado = true
                mensajeEstado = "Buscando canciones..."
                resultado = repository.buscar(url, modoSeleccionado)
            }

            try {
                val json = JSONObject(resultado)
                if (json.getBoolean("ok")) {
                    val dataObj = json.getJSONObject("data")
                    val tipo = dataObj.optString("type", "playlist")
                    tituloLista = dataObj.optString("title", "Lista")
                    val portadaLista: String? =
                        if (dataObj.isNull("cover_url")) null
                        else dataObj.optString("cover_url", "").takeIf { valorUtil(it) }
                    val dataArray = dataObj.getJSONArray("songs")
                    val lista = mutableListOf<Cancion>()
                    for (i in 0 until dataArray.length()) {
                        val obj = dataArray.getJSONObject(i)
                        lista.add(
                            Cancion(
                                i,
                                obj.optString("name", "Desconocido"),
                                obj.optString("artist", "Desconocido"),
                                obj.optString("url", ""),
                                obj.optString("duration_str", "--:--"),
                                if (obj.isNull("cover_url")) null else obj.getString("cover_url"),
                                obj.toString()
                            )
                        )
                    }
                    cancionesState.clear()
                    cancionesState.addAll(lista)

                    if (!esDesdeHistorial) {
                        val nuevoItem = HistorialItem(tipo, url, tituloLista, portadaLista)
                        val nuevoHistorial = listOf(nuevoItem) + obtenerHistorial().filter { it.url != url }
                        guardarHistorialEnMemoria(nuevoHistorial)
                    } else if (portadaLista != null) {
                        val historialActual = obtenerHistorial()
                        val actualizado = historialActual.map {
                            if (it.url == url && it.portada == null) it.copy(portada = portadaLista) else it
                        }
                        if (actualizado != historialActual) guardarHistorialEnMemoria(actualizado)
                    }
                    guardarListaEnArchivo()
                    mensajeEstado = "Se encontraron ${lista.size} canciones."

                    val limite = Semaphore(3)
                    for (c in lista) {
                        if (c.coverUrl != null && c.artist != "Desconocido" && c.durationStr != "--:--") continue
                        launch(Dispatchers.IO) {
                            limite.withPermit {
                                if (miBusqueda == busquedaActual) {
                                    try {
                                        val r = JSONObject(
                                            repository.prepararCancion(c.rawJson, false)
                                        )
                                        if (r.optBoolean("ok")) {
                                            val s = r.getJSONObject("cancion")
                                            withContext(Dispatchers.Main) {
                                                if (miBusqueda == busquedaActual) {
                                                    val idx = cancionesState.indexOfFirst { it.id == c.id }
                                                    if (idx >= 0) {
                                                        val actual = cancionesState[idx]
                                                        val nuevaPortada =
                                                            if (s.isNull("cover_url")) null else s.getString("cover_url")
                                                        cancionesState[idx] = actual.copy(
                                                            artist = s.optString("artist", actual.artist),
                                                            durationStr = s.optString("duration_str", actual.durationStr),
                                                            coverUrl = nuevaPortada ?: actual.coverUrl,
                                                            rawJson = s.toString()
                                                        )
                                                        guardarListaEnArchivo()
                                                    }
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                    }
                                }
                            }
                        }
                    }
                } else {
                    mensajeError = json.getString("error")
                    mensajeEstado = "Error."
                }
            } catch (e: Exception) {
                mensajeError = "Error: ${e.message}"
                mensajeEstado = "Error."
            }
            cargando = false
        }
    }

    fun guardarConfig() {
        viewModelScope.launch {
            val error = repository.guardarConfiguracion(modoSeleccionado, clientId, clientSecret)
            pantallaActual = "inicio"
            if (error != null) {
                mensajeError = "No se pudo guardar la configuración: $error"
                return@launch
            }
            mensajeEstado = "Configuración guardada"
            spotifyAutorizado = repository.consultarSpotifyAutorizado()

            if (modoSeleccionado == "api" && clientId.isNotBlank() && !spotifyAutorizado && !autorizando) {
                autorizando = true
                mensajeEstado = "Configuración guardada. Autorizando con Spotify..."
                val errorAuth = repository.autorizarSpotify()
                autorizando = false
                if (errorAuth == null) {
                    spotifyAutorizado = true
                    mensajeEstado = "Spotify autorizado correctamente."
                } else {
                    mensajeError = errorAuth
                    mensajeEstado = "Configuración guardada, pero falta autorizar en Spotify."
                }
            }
        }
    }

    fun autorizarDesdeAjustes() {
        if (autorizando) return
        viewModelScope.launch {
            autorizando = true
            mensajeAjustes = "Guardando configuración..."
            val errorGuardar = repository.guardarConfiguracion(modoSeleccionado, clientId, clientSecret)
            if (errorGuardar != null) {
                mensajeAjustes = "No se pudo guardar la configuración: $errorGuardar"
                autorizando = false
                return@launch
            }
            mensajeAjustes = "Abriendo Spotify para autorizar..."
            val errorAuth = repository.autorizarSpotify()
            if (errorAuth == null) {
                spotifyAutorizado = true
                mensajeAjustes = "Spotify autorizado correctamente."
            } else {
                mensajeAjustes = errorAuth
            }
            autorizando = false
        }
    }

    fun cerrarSesionSpotify() {
        viewModelScope.launch {
            repository.cerrarSesionSpotify()
            spotifyAutorizado = false
            mensajeAjustes = "Sesión de Spotify cerrada."
        }
    }

    fun iniciarDescargaMasiva() {
        val seleccionadas = cancionesState.filter { it.isSelected }
        if (seleccionadas.isEmpty()) {
            mensajeError = "No has seleccionado ninguna canción."
            return
        }

        descargandoGlobal = true
        pausado = false
        progresoTotal = seleccionadas.size
        progresoActual = 0
        exitos = 0
        fallos = 0
        mensajeError = ""
        mensajeEstado = ""
        cancionActual = ""

        iniciarAnimacionPuntos()

        val notificationManager = ContextCompat.getSystemService(getApplication(), NotificationManager::class.java)
        val notifIdProgreso = 1
        val idsExitosos = mutableSetOf<Int>()
        val detalleFallos = mutableListOf<String>()

        fun puedeNotificar(): Boolean =
            Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        fun notificarProgreso(texto: String) {
            if (!puedeNotificar()) return
            val builder = NotificationCompat.Builder(getApplication(), "descargas_channel")
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Descargando música ($progresoActual/$progresoTotal)")
                .setContentText(texto)
                .setProgress(progresoTotal, progresoActual, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
            notificationManager?.notify(notifIdProgreso, builder.build())
        }

        viewModelScope.launch {
            for (cancion in seleccionadas) {
                if (!descargandoGlobal) break
                while (pausado && descargandoGlobal) {
                    delay(500)
                }
                if (!descargandoGlobal) break

                cancionActual = cancion.name
                textoDescarga = "Preparando"
                notificarProgreso(cancion.name)

                val error: String? = try {
                    repository.descargarCancion(cancion) { paso ->
                        textoDescarga = paso
                        notificarProgreso("${cancion.name} · $paso")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: "Error desconocido"
                }

                if (error == null) {
                    exitos++
                    idsExitosos.add(cancion.id)
                } else {
                    fallos++
                    detalleFallos.add("${cancion.name}: ${error.take(150)}")
                }
                progresoActual = exitos + fallos
            }

            descargandoGlobal = false
            pausado = false
            textoDescarga = ""
            cancionActual = ""
            mensajeEstado = "Descargadas: $exitos de $progresoTotal. Fallos: $fallos. " +
                    "Los archivos están en Descargas/$CARPETA_APP."
            if (detalleFallos.isNotEmpty()) {
                mensajeError = detalleFallos.take(3).joinToString("\n") +
                        if (detalleFallos.size > 3) "\n(y ${detalleFallos.size - 3} más)" else ""
            }

            val nuevasCanciones = cancionesState.map { c ->
                if (idsExitosos.contains(c.id)) c.copy(isSelected = false) else c
            }
            cancionesState.clear()
            cancionesState.addAll(nuevasCanciones)
            guardarListaEnArchivo()

            notificationManager?.cancel(notifIdProgreso)
            if (puedeNotificar()) {
                val builderFinal = NotificationCompat.Builder(getApplication(), "descargas_channel")
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Descarga completada")
                    .setContentText("Éxitos: $exitos. Fallos: $fallos.")
                    .setAutoCancel(true)
                notificationManager?.notify(2, builderFinal.build())
            }
        }
    }
}
