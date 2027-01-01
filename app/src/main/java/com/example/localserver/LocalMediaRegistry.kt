package com.example.localserver

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.CastContentType
import com.example.core.UrlTypeDetector
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class RegisteredLocalFile(
    val token: String,
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val contentType: CastContentType,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Registro en memoria de archivos locales expuestos temporalmente por el servidor HTTP.
 * Usa tokens aleatorios en la ruta para evitar exponer URIs internas del sistema.
 */
class LocalMediaRegistry(private val context: Context) {

    private val entries = ConcurrentHashMap<String, RegisteredLocalFile>()

    fun register(uri: Uri, preferredType: CastContentType? = null): RegisteredLocalFile {
        // Reutilizar si la misma URI ya está registrada
        entries.values.firstOrNull { it.uri == uri }?.let { return it }

        val resolver = context.contentResolver
        var fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "archivo"
        var sizeBytes = -1L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            fileName = cursor.getString(nameIdx)
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
        }

        val resolvedMime = resolver.getType(uri)?.takeIf { it.isNotBlank() }
            ?: when {
                UrlTypeDetector.isHls(fileName) -> "application/x-mpegurl"
                UrlTypeDetector.isVideo(fileName) -> UrlTypeDetector.guessMimeType(fileName, CastContentType.VIDEO)
                UrlTypeDetector.isAudio(fileName) -> UrlTypeDetector.guessMimeType(fileName, CastContentType.AUDIO)
                UrlTypeDetector.isPhoto(fileName) -> UrlTypeDetector.guessMimeType(fileName, CastContentType.PHOTO)
                preferredType != null -> UrlTypeDetector.guessMimeType(fileName, preferredType)
                else -> "application/octet-stream"
            }

        val detectedType = preferredType ?: when {
            UrlTypeDetector.isHls(fileName, resolvedMime) -> CastContentType.HLS
            UrlTypeDetector.isVideo(fileName, resolvedMime) -> CastContentType.VIDEO
            UrlTypeDetector.isAudio(fileName, resolvedMime) -> CastContentType.AUDIO
            UrlTypeDetector.isPhoto(fileName, resolvedMime) -> CastContentType.PHOTO
            else -> CastContentType.VIDEO
        }

        val token = UUID.randomUUID().toString().replace("-", "").take(16)
        val item = RegisteredLocalFile(
            token = token,
            uri = uri,
            fileName = fileName,
            mimeType = resolvedMime,
            sizeBytes = sizeBytes,
            contentType = detectedType
        )
        entries[token] = item
        return item
    }

    fun get(token: String): RegisteredLocalFile? = entries[token]

    fun count(): Int = entries.size

    fun clear() {
        entries.clear()
    }
}
