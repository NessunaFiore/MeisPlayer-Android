package com.example.meisplayerandroid.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import com.chaquo.python.Python
import com.example.meisplayerandroid.model.Cancion
import com.example.meisplayerandroid.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

private const val SEGUNDOS_ESPERA_AUTORIZACION = 120

class PythonRepository(private val context: Context) {

    private fun getPuente() = Python.getInstance().getModule("puente")

    suspend fun consultarSpotifyAutorizado(): Boolean = withContext(Dispatchers.IO) {
        try {
            JSONObject(getPuente().callAttr("estado_spotify").toString()).optBoolean("autorizado", false)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun autorizarSpotify(): String? {
        val inicio: JSONObject = withContext(Dispatchers.IO) {
            try {
                JSONObject(getPuente().callAttr("iniciar_autorizacion").toString())
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("error", e.message ?: "No se pudo iniciar la autorización")
            }
        }
        if (!inicio.optBoolean("ok")) {
            return inicio.optString("error", "No se pudo iniciar la autorización")
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(inicio.getString("url")))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            withContext(Dispatchers.IO) {
                runCatching { getPuente().callAttr("cancelar_autorizacion") }
            }
            return "No se pudo abrir el navegador: ${e.message}"
        }

        val fin: JSONObject = withContext(Dispatchers.IO) {
            try {
                JSONObject(
                    getPuente().callAttr("esperar_autorizacion", SEGUNDOS_ESPERA_AUTORIZACION).toString()
                )
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("error", e.message ?: "Error al autorizar")
            }
        }
        return if (fin.optBoolean("ok")) null else fin.optString("error", "No se pudo autorizar en Spotify")
    }

    suspend fun obtenerConfiguracionActual(): String = withContext(Dispatchers.IO) {
        getPuente().callAttr("obtener_configuracion_actual").toString()
    }

    suspend fun guardarConfiguracion(modo: String, clientId: String, clientSecret: String): String? = withContext(Dispatchers.IO) {
        try {
            val r = JSONObject(
                getPuente().callAttr("guardar_configuracion", modo, clientId.trim(), clientSecret.trim()).toString()
            )
            if (r.optBoolean("ok")) null else r.optString("error", "Error desconocido")
        } catch (e: Exception) {
            e.message ?: "Error desconocido"
        }
    }

    suspend fun cerrarSesionSpotify() = withContext(Dispatchers.IO) {
        runCatching { getPuente().callAttr("cerrar_sesion") }
    }

    suspend fun buscar(url: String, modo: String): String = withContext(Dispatchers.IO) {
        try {
            getPuente().callAttr("buscar", url, modo).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "Error").toString()
        }
    }

    suspend fun prepararCancion(rawJson: String, completo: Boolean): String = withContext(Dispatchers.IO) {
        getPuente().callAttr("preparar_cancion", rawJson, completo).toString()
    }

    suspend fun descargarCancion(cancion: Cancion, onPaso: (String) -> Unit): String? {
        val temporales = mutableListOf<File>()
        try {
            onPaso("Buscando metadatos")
            val datos: JSONObject = withContext(Dispatchers.IO) {
                try {
                    val respuesta = JSONObject(
                        getPuente().callAttr("preparar_cancion", cancion.rawJson, true).toString()
                    )
                    if (respuesta.optBoolean("ok")) respuesta.getJSONObject("cancion")
                    else JSONObject(cancion.rawJson)
                } catch (e: Exception) {
                    JSONObject(cancion.rawJson)
                }
            }

            val titulo = datos.optString("name", cancion.name)
            val artista = datos.optString("artist", cancion.artist)
            val album = datos.optString("album", "Desconocido")
            val anio = datos.optString("year", "Desconocido")
            val duracionMs = datos.optLong("duration_ms", 0L)

            val portadas = mutableListOf<String>()
            datos.optJSONArray("cover_candidatos")?.let { lista ->
                for (i in 0 until lista.length()) portadas.add(lista.getString(i))
            }
            if (portadas.isEmpty() && !datos.isNull("cover_url")) {
                val unica = datos.optString("cover_url", "")
                if (valorUtil(unica)) portadas.add(unica)
            }

            val base = nombreSeguro(titulo)
            var nombreMp3 = "$base.mp3"
            if (existeEnDescargas(context, nombreMp3)) {
                val conArtista = "$base - ${nombreSeguro(artista)}.mp3"
                if (existeEnDescargas(context, conArtista)) return null
                nombreMp3 = conArtista
            }
            val nombreLrc = nombreMp3.removeSuffix(".mp3") + ".lrc"

            onPaso("Descargando audio y letra")
            val carpetaTemp = File(context.filesDir, "temp_audio")
            if (!carpetaTemp.exists()) carpetaTemp.mkdirs()

            val (audioRes, letra) = coroutineScope {
                val letraDeferred = async(Dispatchers.IO) {
                    try {
                        getPuente().callAttr("buscar_letra", artista, titulo, duracionMs).toString()
                    } catch (e: Exception) {
                        ""
                    }
                }
                val audioDeferred = async(Dispatchers.IO) {
                    try {
                        JSONObject(
                            getPuente().callAttr("descargar_audio", datos.toString(), carpetaTemp.absolutePath).toString()
                        )
                    } catch (e: Exception) {
                        JSONObject().put("ok", false).put("error", e.message ?: "Error al descargar")
                    }
                }
                Pair(audioDeferred.await(), letraDeferred.await())
            }

            if (!audioRes.optBoolean("ok")) {
                return audioRes.optString("error", "No se pudo descargar el audio")
            }
            val rutaCruda = audioRes.getString("ruta_cruda")
            val archivoCrudo = File(rutaCruda)
            temporales.add(archivoCrudo)
            if (!archivoCrudo.exists()) return "El audio descargado no se encontró en el dispositivo"

            onPaso("Preparando portada")
            val archivoPortada = File(context.cacheDir, "temp_cover.jpg")
            temporales.add(archivoPortada)
            val rutaPortada: String? = if (portadas.isEmpty()) null else
                withContext(Dispatchers.IO) { prepararPortada(portadas, archivoPortada) }

            onPaso("Convirtiendo a MP3 e incrustando metadatos")
            val salidaTemp = File(context.cacheDir, "temp_convert.mp3")
            temporales.add(salidaTemp)

            fun construirArgumentos(conPortada: Boolean): Array<String> {
                val args = mutableListOf("-y", "-i", rutaCruda)
                if (conPortada && rutaPortada != null) args.addAll(listOf("-i", rutaPortada))
                args.addAll(listOf("-map", "0:a"))
                if (conPortada && rutaPortada != null) {
                    args.addAll(
                        listOf(
                            "-map", "1:v", "-c:v", "copy",
                            "-metadata:s:v", "title=Album cover",
                            "-metadata:s:v", "comment=Cover (front)"
                        )
                    )
                }
                args.addAll(listOf("-map_metadata", "-1", "-id3v2_version", "3"))
                args.addAll(listOf("-metadata", "title=$titulo"))
                if (valorUtil(artista)) args.addAll(listOf("-metadata", "artist=$artista"))
                if (valorUtil(album)) args.addAll(listOf("-metadata", "album=$album"))
                if (valorUtil(anio)) args.addAll(listOf("-metadata", "date=$anio"))
                args.addAll(listOf("-codec:a", "libmp3lame", "-q:a", "2", salidaTemp.absolutePath))
                return args.toTypedArray()
            }

            val errorConversion: String? = withContext(Dispatchers.IO) {
                var error: String? = "La conversión no se ejecutó"
                for (conPortada in listOf(true, false)) {
                    if (conPortada && rutaPortada == null) continue
                    if (salidaTemp.exists()) salidaTemp.delete()
                    val sesion = FFmpegKit.executeWithArguments(construirArgumentos(conPortada))
                    if (ReturnCode.isSuccess(sesion.returnCode)) {
                        error = null
                        break
                    }
                    error = "FFmpeg falló (${sesion.returnCode})"
                }
                error
            }
            if (errorConversion != null) return errorConversion

            onPaso("Guardando en Descargas/$CARPETA_APP")
            val guardadoMp3 = withContext(Dispatchers.IO) {
                guardarEnDescargas(context, salidaTemp, nombreMp3, "audio/mpeg")
            }
            if (!guardadoMp3) return "No se pudo guardar el MP3 en Descargas"

            if (letra.isNotBlank()) {
                val archivoLrc = File(context.cacheDir, "temp_letra.lrc")
                temporales.add(archivoLrc)
                withContext(Dispatchers.IO) {
                    archivoLrc.writeText(letra, Charsets.UTF_8)
                    guardarEnDescargas(context, archivoLrc, nombreLrc, "application/octet-stream")
                }
            }
            return null
        } finally {
            temporales.forEach { runCatching { it.delete() } }
        }
    }
}
