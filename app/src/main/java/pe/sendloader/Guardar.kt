package pe.sendloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Dónde se guarda. En Galería y Música los archivos van en una carpeta "Sendloader". */
enum class Coleccion(val titulo: String) {
    DESCARGAS("Descargas"), GALERIA("Galería"), MUSICA("Música")
}

/** Copia el archivo a una carpeta pública del teléfono, sin pisar otro con el mismo nombre. */
fun guardar(contexto: Context, archivo: File, coleccion: Coleccion) {
    val carpeta = when (coleccion) {
        Coleccion.DESCARGAS -> Environment.DIRECTORY_DOWNLOADS
        Coleccion.GALERIA -> "${Environment.DIRECTORY_MOVIES}/Sendloader"
        Coleccion.MUSICA -> "${Environment.DIRECTORY_MUSIC}/Sendloader"
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        @Suppress("DEPRECATION")
        val destino = File(Environment.getExternalStorageDirectory(), carpeta).apply { mkdirs() }
        val libre = generateSequence(0) { it + 1 }
            .map { File(destino, if (it == 0) archivo.name else "${archivo.nameWithoutExtension} ($it).${archivo.extension}") }
            .first { !it.exists() }
        try {
            archivo.copyTo(libre)
        } catch (e: Exception) {
            libre.delete()
            throw e
        }
        MediaScannerConnection.scanFile(contexto, arrayOf(libre.path), null, null)
        return
    }
    val tabla = when (coleccion) {
        Coleccion.DESCARGAS -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
        Coleccion.GALERIA -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        Coleccion.MUSICA -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
    val datos = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, archivo.name)
        put(MediaStore.MediaColumns.MIME_TYPE, tipoMime(archivo.extension))
        put(MediaStore.MediaColumns.RELATIVE_PATH, carpeta)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val resolver = contexto.contentResolver
    val uri = resolver.insert(tabla, datos) ?: error("Android no permitió crear el archivo.")
    try {
        (resolver.openOutputStream(uri) ?: error("Android no permitió escribir el archivo."))
            .use { salida -> archivo.inputStream().use { it.copyTo(salida) } }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
}
