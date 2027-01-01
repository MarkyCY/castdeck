package com.example.core

import android.net.Uri
import android.webkit.MimeTypeMap
import java.util.Locale

/**
 * Utilidades de normalización y detección de tipo por extensión, patrón HLS o MIME.
 */
object UrlTypeDetector {

    val hlsExtensions = setOf("m3u8", "m3u")
    val videoExtensions = setOf("mp4", "m4v", "webm", "mkv", "mov", "avi", "ts", "3gp", "ogv")
    val audioExtensions = setOf("mp3", "aac", "m4a", "flac", "ogg", "oga", "wav", "opus", "weba")
    val photoExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "avif")

    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /** Extrae la primera URL HTTP/HTTPS dentro de un texto compartido. */
    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return urlRegex.find(text.trim())?.value?.trimEnd('.', ',', ';', ')', ']')
    }

    /**
     * Normaliza un enlace pegado manualmente (añade https:// si falta el esquema en un dominio).
     * Devuelve null si no parece una URL válida.
     */
    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (trimmed.startsWith("content://", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true)
        ) {
            return trimmed
        }
        // Si parece un dominio (p. ej. example.com/video.mp4) añadimos https://
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            trimmed.substringBefore('/').length >= 4
        return if (looksLikeDomain) "https://$trimmed" else null
    }

    fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    fun extractExtension(urlOrName: String): String {
        val clean = urlOrName
            .substringBefore('#')
            .substringBefore('?')
            .substringAfterLast('/')
        return clean.substringAfterLast('.', missingDelimiterValue = "").lowercase(Locale.ROOT)
    }

    fun isHls(url: String, mimeType: String? = null): Boolean {
        val ext = extractExtension(url)
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val lowerUrl = url.lowercase(Locale.ROOT)
        return ext in hlsExtensions ||
            lowerMime.contains("mpegurl") ||
            lowerMime.contains("x-mpegurl") ||
            lowerUrl.contains(".m3u8")
    }

    fun isVideo(url: String, mimeType: String? = null): Boolean {
        val ext = extractExtension(url)
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return !isHls(url, mimeType) && (ext in videoExtensions || lowerMime.startsWith("video/"))
    }

    fun isAudio(url: String, mimeType: String? = null): Boolean {
        val ext = extractExtension(url)
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return ext in audioExtensions || lowerMime.startsWith("audio/")
    }

    fun isPhoto(url: String, mimeType: String? = null): Boolean {
        val ext = extractExtension(url)
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return ext in photoExtensions || lowerMime.startsWith("image/")
    }

    fun guessMimeType(urlOrName: String, contentType: CastContentType): String {
        val ext = extractExtension(urlOrName)
        if (ext.isNotEmpty()) {
            when (ext) {
                "m3u8" -> return "application/x-mpegurl"
                "mp4", "m4v" -> return "video/mp4"
                "webm" -> return "video/webm"
                "mkv" -> return "video/x-matroska"
                "mov" -> return "video/quicktime"
                "mp3" -> return "audio/mpeg"
                "aac" -> return "audio/aac"
                "m4a" -> return "audio/mp4"
                "flac" -> return "audio/flac"
                "ogg", "oga" -> return "audio/ogg"
                "opus" -> return "audio/opus"
                "wav" -> return "audio/wav"
                "jpg", "jpeg" -> return "image/jpeg"
                "png" -> return "image/png"
                "webp" -> return "image/webp"
                "gif" -> return "image/gif"
            }
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return when (contentType) {
            CastContentType.HLS -> "application/x-mpegurl"
            CastContentType.VIDEO -> "video/mp4"
            CastContentType.AUDIO -> "audio/mpeg"
            CastContentType.PHOTO -> "image/jpeg"
            CastContentType.WEB -> "text/html"
            CastContentType.LOCAL -> "application/octet-stream"
        }
    }

    fun deriveTitle(urlOrName: String, fallback: String = "Multimedia"): String {
        return runCatching {
            val uri = Uri.parse(urlOrName)
            val segment = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.replace('-', ' ')
                ?.trim()
            when {
                !segment.isNullOrBlank() -> segment.replaceFirstChar { it.uppercaseChar() }
                !uri.host.isNullOrBlank() -> uri.host!!.removePrefix("www.")
                else -> fallback
            }
        }.getOrDefault(fallback)
    }
}
