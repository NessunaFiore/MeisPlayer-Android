package com.example.meisplayerandroid.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import kotlin.math.min

const val CARPETA_APP = "MeiPlayer"

/** Quita solo lo que Android no permite en un nombre de archivo (conserva tildes y ñ). */
fun nombreSeguro(texto: String): String {
    val limpio = texto
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "")
        .trim()
        .trimEnd('.')
    return limpio.ifBlank { "cancion" }.take(100)
}

fun valorUtil(valor: String?): Boolean =
    !valor.isNullOrBlank() && !valor.equals("Desconocido", ignoreCase = true) && valor != "null"

fun esEnlaceYoutube(url: String): Boolean = url.contains("youtube.com") || url.contains("youtu.be")

/** Comprueba si ya existe el archivo en Descargas/MeiPlayer. */
fun existeEnDescargas(context: Context, nombre: String): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val seleccion = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val argumentos = arrayOf(nombre, "${Environment.DIRECTORY_DOWNLOADS}/$CARPETA_APP%")
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                seleccion,
                argumentos,
                null
            )?.use { it.moveToFirst() } ?: false
        } else {
            File(
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), CARPETA_APP),
                nombre
            ).exists()
        }
    } catch (e: Exception) {
        false
    }
}

/**
 * Guarda el archivo en Descargas/MeiPlayer.
 */
fun guardarEnDescargas(context: Context, origen: File, nombre: String, mime: String): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val valores = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nombre)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$CARPETA_APP")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores) ?: return false
            try {
                val salida = resolver.openOutputStream(uri) ?: throw IllegalStateException("Sin flujo de salida")
                salida.use { flujo -> origen.inputStream().use { entrada -> entrada.copyTo(flujo) } }
                val listo = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, listo, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            true
        } else {
            val directorio = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                CARPETA_APP
            )
            if (!directorio.exists()) directorio.mkdirs()
            val destino = File(directorio, nombre)
            origen.copyTo(destino, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(destino.absolutePath), arrayOf(mime), null)
            true
        }
    } catch (e: Exception) {
        false
    }
}

/**
 * Descarga la portada, la recorta a cuadrado y la guarda como JPEG 500x500.
 */
fun prepararPortada(urls: List<String>, destino: File): String? {
    for (direccion in urls) {
        try {
            val conexion = URL(direccion).openConnection().apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val bytes = conexion.getInputStream().use { it.readBytes() }
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            val lado = min(original.width, original.height)
            val recortada = Bitmap.createBitmap(
                original,
                (original.width - lado) / 2,
                (original.height - lado) / 2,
                lado,
                lado
            )
            val escalada = Bitmap.createScaledBitmap(recortada, 500, 500, true)
            FileOutputStream(destino).use { escalada.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            return destino.absolutePath
        } catch (e: Exception) {
            // se prueba con la siguiente URL
        }
    }
    return null
}
