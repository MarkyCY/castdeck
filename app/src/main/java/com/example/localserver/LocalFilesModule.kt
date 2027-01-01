package com.example.localserver

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import com.example.cast.CastPlaybackController
import com.example.core.CastContentModule
import com.example.core.CastContentType
import com.example.core.CastDispatchResult
import com.example.core.CastRequest
import com.example.core.ModuleDescriptor
import com.example.core.UrlTypeDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Módulo enchufable: Archivos locales del teléfono.
 * Registra la URI local en [LocalMediaRegistry], levanta [LocalMediaHttpServer],
 * obtiene la URL HTTP de la LAN Wi-Fi y la envía al Chromecast (individual, cola o pase de fotos).
 */
class LocalFilesModule(
    private val httpServer: LocalMediaHttpServer,
    private val registry: LocalMediaRegistry,
    private val controller: CastPlaybackController
) : CastContentModule {

    override val descriptor = ModuleDescriptor(
        id = "local_files",
        contentType = CastContentType.LOCAL,
        label = "Local",
        description = "Servidor HTTP",
        icon = Icons.Rounded.PhoneAndroid,
        supportsLocalPicker = true
    )

    override val detectionPriority: Int = 110

    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        url.startsWith("content://", ignoreCase = true) || url.startsWith("file://", ignoreCase = true)

    override fun canExecute(request: CastRequest): Boolean =
        request.isLocal || request.localUri != null || request.contentType == CastContentType.LOCAL

    override suspend fun execute(request: CastRequest, addToQueue: Boolean): CastDispatchResult {
        val uri = request.localUri ?: runCatching { Uri.parse(request.target) }.getOrNull()
            ?: return CastDispatchResult.Error("No se encontró la ruta del archivo local.")

        return withContext(Dispatchers.IO) {
            val registered = registry.register(
                uri = uri,
                preferredType = if (request.contentType == CastContentType.LOCAL) null else request.contentType
            )
            val servedUrl = httpServer.serveFile(registered).getOrElse { err ->
                return@withContext CastDispatchResult.Error(
                    err.message ?: "No se pudo servir el archivo local por HTTP."
                )
            }
            val title = request.title.ifBlank { UrlTypeDetector.deriveTitle(registered.fileName, registered.fileName) }
            val castRequest = CastRequest(
                target = servedUrl,
                title = title,
                contentType = registered.contentType,
                mimeType = registered.mimeType,
                isLocal = true,
                localUri = uri,
                isLive = registered.contentType == CastContentType.HLS
            )
            controller.loadMedia(castRequest, addToQueue = addToQueue)
        }
    }

    /**
     * Prepara y lanza un pase de diapositivas con múltiples fotos locales servidas por HTTP.
     */
    suspend fun startLocalSlideshow(
        uris: List<Uri>,
        intervalSeconds: Int
    ): CastDispatchResult {
        if (uris.isEmpty()) {
            return CastDispatchResult.Error("Selecciona al menos una foto para el pase de diapositivas.")
        }
        val slides = withContext(Dispatchers.IO) {
            val prepared = mutableListOf<Pair<String, String>>()
            for (uri in uris) {
                val registered = registry.register(uri, preferredType = CastContentType.PHOTO)
                val servedUrl = httpServer.serveFile(registered).getOrNull() ?: continue
                val title = UrlTypeDetector.deriveTitle(registered.fileName, "Foto")
                prepared.add(servedUrl to title)
            }
            prepared
        }
        if (slides.isEmpty()) {
            return CastDispatchResult.Error(
                httpServer.status.value.error ?: "Conéctate a una red Wi-Fi para iniciar el pase de fotos."
            )
        }
        return controller.startPhotoSlideshow(slides, intervalSeconds)
    }
}
