package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CastConnectionStatus
import com.example.core.CastContentType
import com.example.core.QueueItemUi
import com.example.core.RemotePlayerStatus
import com.example.ui.CastDeckUiState
import com.example.ui.components.ContentTypeBadge
import com.example.ui.components.contentTypeAccent
import com.example.ui.components.contentTypeIcon
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.CastTeal
import com.example.ui.theme.LiveRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SignalAmber

@Composable
fun RemoteScreen(
    uiState: CastDeckUiState,
    onOpenDevicePicker: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onReloadDashCast: () -> Unit,
    onJumpToQueueItem: (QueueItemUi) -> Unit,
    onRemoveQueueItem: (QueueItemUi) -> Unit,
    onClearQueue: () -> Unit,
    onToggleSlideshowAutoPlay: () -> Unit,
    onSetSlideshowInterval: (Int) -> Unit,
    onStopSlideshow: () -> Unit,
    onSetSeekStepSeconds: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val session = uiState.session
    val slideshow = uiState.slideshow
    val isDashCastActive = session.dashCastActiveUrl != null
    val isPlaying = if (slideshow.isActive) slideshow.isAutoPlaying
    else session.playerStatus == RemotePlayerStatus.PLAYING

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Escenario "Now Playing" con arte generado o miniatura de foto
            item {
                NowPlayingStageCard(
                    uiState = uiState,
                    onOpenDevicePicker = onOpenDevicePicker
                )
            }

            // Controles específicos de pase de diapositivas si está activo
            if (slideshow.isActive) {
                item {
                    SlideshowControlCard(
                        slideshow = slideshow,
                        onPrevious = onSkipPrevious,
                        onNext = onSkipNext,
                        onToggleAutoPlay = onToggleSlideshowAutoPlay,
                        onSetInterval = onSetSlideshowInterval,
                        onStop = onStopSlideshow
                    )
                }
            }

            // Controles principales de transporte / mando
            item {
                TransportConsoleCard(
                    uiState = uiState,
                    isDashCastActive = isDashCastActive,
                    isPlaying = isPlaying,
                    onTogglePlayPause = onTogglePlayPause,
                    onStop = onStop,
                    onRewind = onRewind,
                    onForward = onForward,
                    onSeekTo = onSeekTo,
                    onSkipPrevious = onSkipPrevious,
                    onSkipNext = onSkipNext,
                    onReloadDashCast = onReloadDashCast
                )
            }

            // Control de volumen y silencio
            item {
                VolumeControlCard(
                    volume = session.volume,
                    isMuted = session.isMuted,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute
                )
            }

            // Ajustes rápidos del salto de avance/retroceso
            item {
                SeekStepSelectorCard(
                    selectedSeconds = uiState.settings.seekStepSeconds,
                    onSelectSeconds = onSetSeekStepSeconds
                )
            }

            // Cola de reproducción
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.remote_queue_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (session.queueItems.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${session.queueItems.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (session.queueItems.isNotEmpty()) {
                        TextButton(
                            onClick = onClearQueue,
                            modifier = Modifier.testTag("clear_queue_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.remote_queue_clear))
                        }
                    }
                }
            }

            if (session.queueItems.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = stringResource(R.string.remote_queue_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(session.queueItems, key = { it.localId }) { qItem ->
                    QueueRowItem(
                        item = qItem,
                        onPlay = { onJumpToQueueItem(qItem) },
                        onRemove = { onRemoveQueueItem(qItem) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingStageCard(
    uiState: CastDeckUiState,
    onOpenDevicePicker: () -> Unit
) {
    val session = uiState.session
    val slideshow = uiState.slideshow
    val isPreview = LocalInspectionMode.current
    val previewPainter = if (isPreview) painterResource(R.drawable.img_cast_stage) else null

    val hasActiveContent = slideshow.isActive ||
        session.dashCastActiveUrl != null ||
        session.mediaTitle != null ||
        session.playerStatus != RemotePlayerStatus.IDLE

    val activeTitle = when {
        slideshow.isActive -> slideshow.currentTitle.ifBlank { stringResource(R.string.remote_slideshow_title) }
        session.dashCastActiveUrl != null -> session.mediaTitle ?: session.dashCastActiveUrl
        hasActiveContent -> session.mediaTitle ?: stringResource(R.string.remote_playing)
        else -> stringResource(R.string.remote_nothing_playing)
    }

    val activeSubtitle = when {
        slideshow.isActive -> stringResource(R.string.remote_slideshow_progress, slideshow.currentIndex + 1, slideshow.totalCount)
        session.dashCastActiveUrl != null -> session.dashCastActiveUrl
        hasActiveContent -> session.mediaSubtitle ?: session.mediaUrl.orEmpty()
        else -> stringResource(R.string.remote_nothing_playing_hint)
    }

    val imageModel: Any = when {
        slideshow.isActive && slideshow.currentUrl.isNotBlank() -> slideshow.currentUrl
        session.mediaContentType == CastContentType.PHOTO && !session.mediaUrl.isNullOrBlank() -> session.mediaUrl
        else -> R.drawable.img_cast_stage
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = activeTitle,
                    placeholder = previewPainter,
                    error = if (isPreview) previewPainter else painterResource(R.drawable.img_cast_stage),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Degradado inferior para legibilidad perfecta del título
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    ObsidianBg.copy(alpha = 0.9f)
                                )
                            )
                        )
                )

                // Etiquetas superiores
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusBadgeText = when {
                        session.dashCastActiveUrl != null -> stringResource(R.string.cast_receiver_dashcast)
                        session.isLiveStream -> stringResource(R.string.remote_live)
                        session.playerStatus == RemotePlayerStatus.PLAYING -> stringResource(R.string.remote_playing)
                        session.playerStatus == RemotePlayerStatus.PAUSED -> stringResource(R.string.remote_paused)
                        session.playerStatus == RemotePlayerStatus.BUFFERING -> stringResource(R.string.remote_buffering)
                        else -> stringResource(R.string.remote_idle)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (session.isLiveStream) LiveRed.copy(alpha = 0.9f)
                        else Color.Black.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (session.playerStatus == RemotePlayerStatus.BUFFERING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = SignalAmber
                                )
                            }
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    if (session.mediaContentType != null && hasActiveContent) {
                        ContentTypeBadge(type = session.mediaContentType)
                    }
                }

                // Título superpuesto abajo
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = activeTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (session.connectionStatus != CastConnectionStatus.CONNECTED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.cast_select_device_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenDevicePicker,
                        modifier = Modifier.testTag("remote_connect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Conectar")
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportConsoleCard(
    uiState: CastDeckUiState,
    isDashCastActive: Boolean,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onReloadDashCast: () -> Unit
) {
    val session = uiState.session
    val seekStep = uiState.settings.seekStepSeconds
    val canSeek = !isDashCastActive && !session.isLiveStream && session.durationMs > 0L

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val displayProgress = if (isScrubbing) {
        scrubValue
    } else if (session.durationMs > 0L) {
        (session.positionMs.toFloat() / session.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val displayPositionMs = if (isScrubbing && session.durationMs > 0L) {
        (scrubValue * session.durationMs).toLong()
    } else {
        session.positionMs
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isDashCastActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onReloadDashCast,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashcast_reload_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CastTeal,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.remote_dashcast_reload))
                    }
                    FilledIconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("remote_stop_button"),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.remote_stop)
                        )
                    }
                }
            } else {
                // Barra de progreso
                Column {
                    Slider(
                        value = displayProgress,
                        onValueChange = { value ->
                            isScrubbing = true
                            scrubValue = value
                        },
                        onValueChangeFinished = {
                            if (canSeek) {
                                onSeekTo((scrubValue * session.durationMs).toLong())
                            }
                            isScrubbing = false
                        },
                        enabled = canSeek,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remote_seek_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = SignalAmber,
                            activeTrackColor = SignalAmber,
                            inactiveTrackColor = ObsidianSurfaceHigh
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (session.isLiveStream) stringResource(R.string.remote_live)
                            else formatTimeMs(displayPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (session.isLiveStream) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (session.durationMs > 0L) formatTimeMs(session.durationMs) else "--:--",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Fila principal de transporte
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.testTag("remote_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.remote_prev),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onRewind,
                        modifier = Modifier.testTag("remote_rewind_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.remote_rewind, seekStep),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(66.dp)
                            .testTag("remote_play_pause_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = SignalAmber,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.remote_pause else R.string.remote_play),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = onForward,
                        modifier = Modifier.testTag("remote_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.remote_forward, seekStep),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.testTag("remote_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.remote_next),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("remote_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.remote_stop),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideshowControlCard(
    slideshow: com.example.core.SlideshowState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    onSetInterval: (Int) -> Unit,
    onStop: () -> Unit
) {
    val intervals = listOf(3, 6, 10, 15)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, CastTeal.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Collections,
                        contentDescription = null,
                        tint = CastTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.remote_slideshow_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.remote_slideshow_progress,
                                slideshow.currentIndex + 1,
                                slideshow.totalCount
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = CastTeal
                        )
                    }
                }
                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.remote_stop),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                intervals.forEach { sec ->
                    FilterChip(
                        selected = slideshow.intervalSeconds == sec,
                        onClick = { onSetInterval(sec) },
                        label = { Text("${sec}s") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CastTeal.copy(alpha = 0.22f),
                            selectedLabelColor = CastTeal
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.remote_prev))
                }
                Button(
                    onClick = onToggleAutoPlay,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("slideshow_toggle_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CastTeal,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(
                        imageVector = if (slideshow.isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (slideshow.isAutoPlaying) R.string.remote_slideshow_auto_pause
                            else R.string.remote_slideshow_auto_play
                        )
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.remote_next))
                }
            }
        }
    }
}

@Composable
private fun VolumeControlCard(
    volume: Float,
    isMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("remote_mute_button")
            ) {
                Icon(
                    imageVector = when {
                        isMuted || volume <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                        volume < 0.4f -> Icons.AutoMirrored.Rounded.VolumeMute
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = stringResource(if (isMuted) R.string.remote_unmute else R.string.remote_mute),
                    tint = if (isMuted) MaterialTheme.colorScheme.error else CastTeal
                )
            }
            Slider(
                value = if (isMuted) 0f else volume,
                onValueChange = onVolumeChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("remote_volume_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = CastTeal,
                    activeTrackColor = CastTeal,
                    inactiveTrackColor = ObsidianSurfaceHigh
                )
            )
            Text(
                text = if (isMuted) "MUTE" else "${(volume * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(42.dp)
            )
        }
    }
}

@Composable
private fun SeekStepSelectorCard(
    selectedSeconds: Int,
    onSelectSeconds: (Int) -> Unit
) {
    val steps = listOf(10, 15, 30)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.remote_seek_step),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEach { sec ->
                    FilterChip(
                        selected = selectedSeconds == sec,
                        onClick = { onSelectSeconds(sec) },
                        label = { Text("${sec}s") }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRowItem(
    item: QueueItemUi,
    onPlay: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .testTag("queue_item_${item.localId}"),
        shape = RoundedCornerShape(16.dp),
        color = if (item.isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (item.isCurrent) SignalAmber.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = contentTypeIcon(item.contentType),
                contentDescription = null,
                tint = if (item.isCurrent) SignalAmber else contentTypeAccent(item.contentType),
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.isCurrent) SignalAmber else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isLocal) "Local · ${item.contentType.displayLabel}" else item.contentType.displayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_queue_${item.localId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.library_action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
