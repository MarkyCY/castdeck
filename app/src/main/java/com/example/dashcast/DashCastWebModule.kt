package com.example.dashcast

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import com.example.cast.CastPlaybackController
import com.example.core.CastContentModule
import com.example.core.CastContentType
import com.example.core.CastDispatchResult
import com.example.core.CastRequest
import com.example.core.ModuleDescriptor
import com.example.core.UrlTypeDetector

/**
 * Módulo enchufable: Envío de páginas web mediante DashCast (App ID 84912283)
 * y el namespace personalizado urn:x-cast:com.madmod.dashcast.
 */
class DashCastWebModule(
    private val controller: CastPlaybackController
) : CastContentModule {

    override val descriptor = ModuleDescriptor(
        id = "dashcast_web",
        contentType = CastContentType.WEB,
        label = "Web",
        description = "DashCast 84912283",
        icon = Icons.Rounded.Language,
        receiverAppId = DashCastProtocol.APP_ID
    )

    // Prioridad mínima: actúa como módulo por defecto para cualquier URL HTTP(S)
    override val detectionPriority: Int = 1

    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        UrlTypeDetector.isHttpUrl(url)

    override suspend fun execute(request: CastRequest, addToQueue: Boolean): CastDispatchResult {
        val normalized = UrlTypeDetector.normalizeUrl(request.target)
            ?: return CastDispatchResult.Error("Introduce una URL web válida (http:// o https://).")
        val title = request.title.ifBlank { UrlTypeDetector.deriveTitle(normalized, "Web") }
        return controller.sendDashCastUrl(normalized, title)
    }
}
