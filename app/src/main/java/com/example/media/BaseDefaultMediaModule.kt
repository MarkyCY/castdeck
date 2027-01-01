package com.example.media

import com.example.cast.CastPlaybackController
import com.example.core.CastContentModule
import com.example.core.CastContentType
import com.example.core.CastDispatchResult
import com.example.core.CastRequest
import com.example.core.UrlTypeDetector

/**
 * Base reutilizable para módulos que usan el receptor multimedia por defecto (CC1AD845).
 */
abstract class BaseDefaultMediaModule(
    protected val controller: CastPlaybackController
) : CastContentModule {

    override suspend fun execute(request: CastRequest, addToQueue: Boolean): CastDispatchResult {
        val normalized = UrlTypeDetector.normalizeUrl(request.target)
            ?: return CastDispatchResult.Error("El enlace no es una URL válida.")
        val mime = request.mimeType ?: UrlTypeDetector.guessMimeType(normalized, descriptor.contentType)
        val enriched = request.copy(
            target = normalized,
            contentType = descriptor.contentType,
            mimeType = mime,
            isLive = request.isLive || descriptor.contentType == CastContentType.HLS
        )
        return controller.loadMedia(enriched, addToQueue = addToQueue)
    }
}
