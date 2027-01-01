package com.example.share

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.core.UrlTypeDetector

/**
 * Contenido recibido desde otras apps mediante intents ACTION_SEND, ACTION_SEND_MULTIPLE o ACTION_VIEW.
 */
sealed interface SharedPayload {
    data class SharedUrl(val url: String, val title: String?, val mimeType: String?) : SharedPayload
    data class SharedLocalFiles(val uris: List<Uri>, val mimeType: String?) : SharedPayload
}

object ShareIntentParser {

    fun parse(intent: Intent?): SharedPayload? {
        if (intent == null) return null
        val action = intent.action ?: return null
        val mime = intent.type

        return when (action) {
            Intent.ACTION_SEND -> {
                val streamUri = intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM)
                if (streamUri != null) {
                    SharedPayload.SharedLocalFiles(listOf(streamUri), mime)
                } else {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    val extracted = UrlTypeDetector.extractFirstUrl(text)
                        ?: UrlTypeDetector.normalizeUrl(text)
                    extracted?.let { SharedPayload.SharedUrl(it, subject, mime) }
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = intent.getParcelableArrayListExtraCompat<Uri>(Intent.EXTRA_STREAM)
                    .orEmpty()
                if (uris.isNotEmpty()) {
                    SharedPayload.SharedLocalFiles(uris, mime)
                } else null
            }

            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return null
                when (data.scheme?.lowercase()) {
                    "http", "https" -> SharedPayload.SharedUrl(data.toString(), null, mime)
                    "content", "file" -> SharedPayload.SharedLocalFiles(listOf(data), mime)
                    else -> null
                }
            }

            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> Intent.getParcelableExtraCompat(key: String): T? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(key, T::class.java)
        } else {
            getParcelableExtra(key) as? T
        }
    }

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> Intent.getParcelableArrayListExtraCompat(key: String): ArrayList<T>? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(key, T::class.java)
        } else {
            getParcelableArrayListExtra(key)
        }
    }
}
