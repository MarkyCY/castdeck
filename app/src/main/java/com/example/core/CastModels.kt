package com.example.core

import android.net.Uri
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Tipos de contenido soportados por el núcleo.
 * Los módulos enchufables declaran el tipo que gestionan y se registran en [ModuleRegistry].
 */
enum class CastContentType(
    val id: String,
    val displayLabel: String,
    val supportsQueue: Boolean,
    val receiverAppId: String
) {
    VIDEO("video", "Vídeo", true, CastReceiverIds.DEFAULT_MEDIA),
    HLS("hls", "HLS", true, CastReceiverIds.DEFAULT_MEDIA),
    AUDIO("audio", "Audio", true, CastReceiverIds.DEFAULT_MEDIA),
    PHOTO("photo", "Foto", true, CastReceiverIds.DEFAULT_MEDIA),
    WEB("web", "Web", false, CastReceiverIds.DASH_CAST),
    LOCAL("local", "Local", true, CastReceiverIds.DEFAULT_MEDIA);

    companion object {
        fun fromId(id: String): CastContentType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WEB
    }
}

object CastReceiverIds {
    const val DEFAULT_MEDIA = "CC1AD845"
    const val DASH_CAST = "84912283"
    const val DASH_CAST_NAMESPACE = "urn:x-cast:com.madmod.dashcast"
}

/**
 * Petición unificada de envío que pasa desde la entrada universal, intents de compartir
 * o biblioteca hacia el módulo correspondiente.
 */
data class CastRequest(
    val id: String = java.util.UUID.randomUUID().toString(),
    val target: String,
    val title: String,
    val contentType: CastContentType,
    val mimeType: String? = null,
    val isLocal: Boolean = false,
    val localUri: Uri? = null,
    val thumbnailUrl: String? = null,
    val isLive: Boolean = false
)

/**
 * Resultado al ejecutar un módulo de envío.
 */
sealed interface CastDispatchResult {
    data class Success(val message: String, val resolvedUrl: String? = null) : CastDispatchResult
    data class QueuedLocally(val message: String) : CastDispatchResult
    data class Error(val message: String) : CastDispatchResult
}

/**
 * Estado de conexión de la sesión Cast.
 */
enum class CastConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

/**
 * Estado de reproducción remota en Chromecast.
 */
enum class RemotePlayerStatus {
    IDLE,
    BUFFERING,
    PLAYING,
    PAUSED
}

data class CastDeviceInfo(
    val routeId: String,
    val name: String,
    val description: String,
    val isSelected: Boolean
)

data class QueueItemUi(
    val queueItemId: Int,
    val localId: String,
    val title: String,
    val url: String,
    val contentType: CastContentType,
    val mimeType: String,
    val isLocal: Boolean = false,
    val isCurrent: Boolean = false
)

data class SlideshowState(
    val isActive: Boolean = false,
    val isAutoPlaying: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val intervalSeconds: Int = 6,
    val currentTitle: String = "",
    val currentUrl: String = ""
)

data class LocalServerStatus(
    val isRunning: Boolean = false,
    val baseUrl: String? = null,
    val port: Int = 0,
    val ipAddress: String? = null,
    val servedFilesCount: Int = 0,
    val error: String? = null
)

data class CastSessionState(
    val sdkAvailable: Boolean = true,
    val connectionStatus: CastConnectionStatus = CastConnectionStatus.DISCONNECTED,
    val connectedDeviceName: String? = null,
    val connectedRouteId: String? = null,
    val activeReceiverAppId: String? = null,
    val discoveredDevices: List<CastDeviceInfo> = emptyList(),
    val playerStatus: RemotePlayerStatus = RemotePlayerStatus.IDLE,
    val mediaTitle: String? = null,
    val mediaSubtitle: String? = null,
    val mediaUrl: String? = null,
    val mediaContentType: CastContentType? = null,
    val isLiveStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.5f,
    val isMuted: Boolean = false,
    val dashCastActiveUrl: String? = null,
    val queueItems: List<QueueItemUi> = emptyList()
)

data class ModuleDescriptor(
    val id: String,
    val contentType: CastContentType,
    val label: String,
    val description: String,
    val icon: ImageVector,
    val supportsLocalPicker: Boolean = false,
    val receiverAppId: String = contentType.receiverAppId
)
