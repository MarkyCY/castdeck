package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CastContentType
import com.example.core.CastSessionState
import com.example.core.RemotePlayerStatus
import com.example.core.SlideshowState
import com.example.ui.theme.CastTeal
import com.example.ui.theme.CastTealContainer
import com.example.ui.theme.FavoriteGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer

@Composable
fun contentTypeIcon(type: CastContentType): ImageVector = when (type) {
    CastContentType.VIDEO -> Icons.Rounded.Movie
    CastContentType.HLS -> Icons.Rounded.LiveTv
    CastContentType.AUDIO -> Icons.Rounded.MusicNote
    CastContentType.PHOTO -> Icons.Rounded.Photo
    CastContentType.WEB -> Icons.Rounded.Language
    CastContentType.LOCAL -> Icons.Rounded.PhoneAndroid
}

@Composable
fun contentTypeAccent(type: CastContentType): Color = when (type) {
    CastContentType.VIDEO -> SignalAmber
    CastContentType.HLS -> LiveRed
    CastContentType.AUDIO -> FavoriteGold
    CastContentType.PHOTO -> CastTeal
    CastContentType.WEB -> CastTeal
    CastContentType.LOCAL -> SignalAmber
}

@Composable
fun ContentTypeBadge(
    type: CastContentType,
    modifier: Modifier = Modifier,
    isLocal: Boolean = false
) {
    val accent = contentTypeAccent(type)
    val bg = when (type) {
        CastContentType.WEB, CastContentType.PHOTO -> CastTealContainer
        else -> SignalAmberContainer.copy(alpha = 0.7f)
    }
    val text = if (isLocal) "${type.displayLabel} · Local" else type.displayLabel

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = contentTypeIcon(type),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    session: CastSessionState,
    slideshow: SlideshowState,
    onOpenRemote: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = slideshow.isActive ||
        session.dashCastActiveUrl != null ||
        session.playerStatus == RemotePlayerStatus.PLAYING ||
        session.playerStatus == RemotePlayerStatus.PAUSED ||
        session.playerStatus == RemotePlayerStatus.BUFFERING

    if (!isActive) return

    val title = when {
        slideshow.isActive -> slideshow.currentTitle.ifBlank { stringResource(R.string.remote_slideshow_title) }
        session.dashCastActiveUrl != null -> session.mediaTitle ?: session.dashCastActiveUrl
        else -> session.mediaTitle ?: stringResource(R.string.remote_playing)
    }
    val subtitle = when {
        slideshow.isActive -> stringResource(R.string.remote_slideshow_progress, slideshow.currentIndex + 1, slideshow.totalCount)
        session.dashCastActiveUrl != null -> "DashCast · ${session.connectedDeviceName ?: "TV"}"
        session.isLiveStream -> stringResource(R.string.remote_live)
        else -> session.connectedDeviceName ?: "Chromecast"
    }
    val activeType = when {
        slideshow.isActive -> CastContentType.PHOTO
        session.dashCastActiveUrl != null -> CastContentType.WEB
        else -> session.mediaContentType ?: CastContentType.VIDEO
    }
    val isPlaying = if (slideshow.isActive) slideshow.isAutoPlaying
    else session.playerStatus == RemotePlayerStatus.PLAYING

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenRemote)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = contentTypeAccent(activeType).copy(alpha = 0.16f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = contentTypeIcon(activeType),
                            contentDescription = null,
                            tint = contentTypeAccent(activeType),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (session.dashCastActiveUrl == null) {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("mini_player_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.remote_pause else R.string.remote_play),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.testTag("mini_player_stop")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.remote_stop),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!session.isLiveStream && session.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { (session.positionMs.toFloat() / session.durationMs.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }
        }
    }
}

fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
