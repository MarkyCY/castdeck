package com.example.media

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import com.example.cast.CastPlaybackController
import com.example.core.CastContentType
import com.example.core.ModuleDescriptor
import com.example.core.UrlTypeDetector

/** Módulo enchufable: Vídeo por enlace directo (MP4, WebM, MKV, MOV...). */
class VideoModule(controller: CastPlaybackController) : BaseDefaultMediaModule(controller) {
    override val descriptor = ModuleDescriptor(
        id = "video",
        contentType = CastContentType.VIDEO,
        label = "Vídeo",
        description = "MP4, WebM, MKV",
        icon = Icons.Rounded.Movie
    )
    override val detectionPriority: Int = 80
    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        UrlTypeDetector.isVideo(url, mimeType)
}

/** Módulo enchufable: Streams HLS (.m3u8) en directo o VOD. */
class HlsModule(controller: CastPlaybackController) : BaseDefaultMediaModule(controller) {
    override val descriptor = ModuleDescriptor(
        id = "hls",
        contentType = CastContentType.HLS,
        label = "HLS",
        description = "Streams .m3u8",
        icon = Icons.Rounded.LiveTv
    )
    override val detectionPriority: Int = 100
    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        UrlTypeDetector.isHls(url, mimeType)
}

/** Módulo enchufable: Audio por enlace directo o streaming. */
class AudioModule(controller: CastPlaybackController) : BaseDefaultMediaModule(controller) {
    override val descriptor = ModuleDescriptor(
        id = "audio",
        contentType = CastContentType.AUDIO,
        label = "Audio",
        description = "MP3, AAC, FLAC",
        icon = Icons.Rounded.MusicNote
    )
    override val detectionPriority: Int = 70
    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        UrlTypeDetector.isAudio(url, mimeType)
}

/** Módulo enchufable: Fotos por enlace directo. */
class PhotoModule(controller: CastPlaybackController) : BaseDefaultMediaModule(controller) {
    override val descriptor = ModuleDescriptor(
        id = "photo",
        contentType = CastContentType.PHOTO,
        label = "Foto",
        description = "JPG, PNG, WebP",
        icon = Icons.Rounded.Photo
    )
    override val detectionPriority: Int = 75
    override fun canHandleUrl(url: String, mimeType: String?): Boolean =
        UrlTypeDetector.isPhoto(url, mimeType)
}
