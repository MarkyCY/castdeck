package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CastContentType
import com.example.core.ModuleDescriptor
import com.example.core.UrlTypeDetector
import com.example.data.CastItemEntity
import com.example.ui.CastDeckUiState
import com.example.ui.components.ContentTypeBadge
import com.example.ui.components.contentTypeAccent
import com.example.ui.components.contentTypeIcon
import com.example.ui.theme.CastTeal
import com.example.ui.theme.CastTealContainer
import com.example.ui.theme.FavoriteGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer

@Composable
fun HomeScreen(
    uiState: CastDeckUiState,
    onUrlChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onSelectType: (CastContentType) -> Unit,
    onSendNow: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavoriteInput: () -> Unit,
    onCastLocalUris: (List<android.net.Uri>, Boolean) -> Unit,
    onStopLocalServer: () -> Unit,
    onRefreshLocalServer: () -> Unit,
    onCastLibraryItem: (CastItemEntity) -> Unit,
    onOpenLibrary: (Boolean) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        onRefreshLocalServer()
    }

    // Selector zero-permission de Android Photo Picker (foto o vídeo)
    val singleVisualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onCastLocalUris(listOf(uri), false)
        }
    }

    // Selector múltiple de fotos para pase de diapositivas
    val slideshowPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onCastLocalUris(uris, true)
        }
    }

    // SAF OpenDocument para audio u otros archivos locales (sin permisos de almacenamiento)
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onCastLocalUris(listOf(uri), false)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Aviso si se recibió un enlace o archivo desde otra app
            item {
                AnimatedVisibility(visible = !uiState.shareBannerText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CastTealContainer,
                        border = BorderStroke(1.dp, CastTeal.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lan,
                                contentDescription = null,
                                tint = CastTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.shareBannerText.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Tarjeta principal: Entrada universal
            item {
                UniversalInputCard(
                    uiState = uiState,
                    onUrlChanged = onUrlChanged,
                    onTitleChanged = onTitleChanged,
                    onClearInput = onClearInput,
                    onPaste = {
                        val pasted = readClipboardText(context)
                        if (pasted.isNullOrBlank()) {
                            onNotify(context.getString(R.string.msg_clipboard_empty))
                        } else {
                            val extracted = UrlTypeDetector.extractFirstUrl(pasted) ?: pasted
                            onUrlChanged(extracted)
                        }
                    },
                    onSendNow = onSendNow,
                    onAddToQueue = onAddToQueue,
                    onToggleFavoriteInput = onToggleFavoriteInput
                )
            }

            // Grid dinámico de módulos enchufables por tipo de contenido
            item {
                PluggableModulesSection(
                    modules = uiState.modules,
                    activeType = uiState.activeContentType,
                    selectedOverride = uiState.selectedTypeOverride,
                    onModuleTap = { descriptor ->
                        if (descriptor.supportsLocalPicker) {
                            singleVisualPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        } else {
                            onSelectType(descriptor.contentType)
                        }
                    }
                )
            }

            // Sección de archivos locales y estado del servidor HTTP embebido
            item {
                LocalFilesCard(
                    uiState = uiState,
                    onPickPhotoOrVideo = {
                        singleVisualPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onPickSlideshow = {
                        slideshowPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickAudioOrDoc = {
                        documentPicker.launch(arrayOf("audio/*", "video/*", "image/*"))
                    },
                    onStopServer = onStopLocalServer
                )
            }

            // Favoritos rápidos
            if (uiState.favorites.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = stringResource(R.string.home_favorites_title),
                        actionLabel = stringResource(R.string.home_see_all),
                        onAction = { onOpenLibrary(true) }
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(uiState.favorites.take(8), key = { "fav_${it.id}" }) { item ->
                            QuickFavoriteCard(
                                item = item,
                                onClick = { onCastLibraryItem(item) }
                            )
                        }
                    }
                }
            }

            // Recientes
            if (uiState.history.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = stringResource(R.string.home_recent_title),
                        actionLabel = stringResource(R.string.home_see_all),
                        onAction = { onOpenLibrary(false) }
                    )
                }
                items(uiState.history.take(5), key = { "hist_${it.id}" }) { item ->
                    RecentItemRow(
                        item = item,
                        onCast = { onCastLibraryItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun UniversalInputCard(
    uiState: CastDeckUiState,
    onUrlChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onPaste: () -> Unit,
    onSendNow: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavoriteInput: () -> Unit
) {
    val activeType = uiState.activeContentType
    val supportsQueue = activeType.supportsQueue && activeType != CastContentType.WEB

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SignalAmberContainer.copy(alpha = 0.28f),
                            ObsidianSurface
                        )
                    )
                )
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
                    Text(
                        text = stringResource(R.string.universal_input_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (uiState.inputUrl.isNotBlank()) {
                        ContentTypeBadge(type = activeType)
                    }
                }

                OutlinedTextField(
                    value = uiState.inputUrl,
                    onValueChange = onUrlChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("universal_url_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.universal_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = com.example.ui.theme.JetBrainsMonoFamily
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = ObsidianSurfaceHigh,
                        unfocusedContainerColor = ObsidianSurfaceHigh
                    ),
                    trailingIcon = {
                        Row {
                            if (uiState.inputUrl.isNotBlank()) {
                                IconButton(
                                    onClick = onClearInput,
                                    modifier = Modifier.testTag("clear_url_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.universal_input_clear)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = onPaste,
                                    modifier = Modifier.testTag("paste_url_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = stringResource(R.string.universal_input_paste),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                )

                AnimatedVisibility(visible = uiState.inputUrl.isNotBlank()) {
                    OutlinedTextField(
                        value = uiState.inputTitle,
                        onValueChange = onTitleChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("universal_title_input"),
                        placeholder = { Text(stringResource(R.string.universal_title_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.outline,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = ObsidianSurfaceHigh.copy(alpha = 0.7f),
                            unfocusedContainerColor = ObsidianSurfaceHigh.copy(alpha = 0.7f)
                        )
                    )
                }

                // Acciones principales
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onSendNow,
                        enabled = uiState.isInputValid,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("send_now_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (activeType == CastContentType.WEB) {
                                "Abrir web"
                            } else {
                                stringResource(R.string.universal_send_now)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (supportsQueue) {
                        FilledTonalButton(
                            onClick = onAddToQueue,
                            enabled = uiState.isInputValid,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_queue_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = stringResource(R.string.universal_add_queue),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianSurfaceHigh,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isCurrentInputFavorite) FavoriteGold.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        IconButton(
                            onClick = onToggleFavoriteInput,
                            enabled = uiState.isInputValid,
                            modifier = Modifier.testTag("favorite_input_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isCurrentInputFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(R.string.universal_save_favorite),
                                tint = if (uiState.isCurrentInputFavorite) FavoriteGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluggableModulesSection(
    modules: List<ModuleDescriptor>,
    activeType: CastContentType,
    selectedOverride: CastContentType?,
    onModuleTap: (ModuleDescriptor) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.modules_section_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.modules_section_subtitle, modules.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
        }

        // Cuadrícula flexible de 3 columnas generada desde ModuleRegistry
        val rows = modules.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowModules ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowModules.forEach { module ->
                        val isSelected = selectedOverride == module.contentType ||
                            (selectedOverride == null && activeType == module.contentType)
                        val accent = contentTypeAccent(module.contentType)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onModuleTap(module) }
                                .testTag("module_button_${module.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) accent.copy(alpha = 0.14f) else ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Surface(
                                    modifier = Modifier.size(32.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = accent.copy(alpha = 0.18f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = module.icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = module.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = module.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(3 - rowModules.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFilesCard(
    uiState: CastDeckUiState,
    onPickPhotoOrVideo: () -> Unit,
    onPickSlideshow: () -> Unit,
    onPickAudioOrDoc: () -> Unit,
    onStopServer: () -> Unit
) {
    val server = uiState.localServer
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.local_files_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (server.isRunning) {
                    TextButton(
                        onClick = onStopServer,
                        modifier = Modifier.testTag("stop_http_server_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.local_server_stop),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Tres acciones zero-permission claras
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocalPickerActionTile(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = stringResource(R.string.local_pick_photo_video),
                    accent = SignalAmber,
                    onClick = onPickPhotoOrVideo,
                    testTag = "pick_photo_video_button",
                    modifier = Modifier.weight(1f)
                )
                LocalPickerActionTile(
                    icon = Icons.Rounded.Collections,
                    label = stringResource(R.string.local_pick_slideshow),
                    accent = CastTeal,
                    onClick = onPickSlideshow,
                    testTag = "pick_slideshow_button",
                    modifier = Modifier.weight(1f)
                )
                LocalPickerActionTile(
                    icon = Icons.Rounded.AudioFile,
                    label = stringResource(R.string.local_pick_audio),
                    accent = FavoriteGold,
                    onClick = onPickAudioOrDoc,
                    testTag = "pick_audio_button",
                    modifier = Modifier.weight(1f)
                )
            }

            // Estado del servidor HTTP embebido
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    server.isRunning && server.baseUrl != null -> CastTeal
                                    server.error != null -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (server.isRunning) {
                                stringResource(R.string.local_server_running)
                            } else {
                                stringResource(R.string.local_server_stopped)
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                        val detail = when {
                            server.baseUrl != null -> "${server.baseUrl} · ${stringResource(R.string.local_server_files_count, server.servedFilesCount)}"
                            server.ipAddress != null -> "LAN lista: ${server.ipAddress}"
                            else -> stringResource(R.string.local_server_no_wifi)
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (server.ipAddress == null) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalPickerActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onAction) {
            Text(text = actionLabel, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun QuickFavoriteCard(
    item: CastItemEntity,
    onClick: () -> Unit
) {
    val type = CastContentType.fromId(item.contentType)
    Surface(
        modifier = Modifier
            .width(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("quick_fav_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = contentTypeIcon(type),
                    contentDescription = null,
                    tint = contentTypeAccent(type),
                    modifier = Modifier.size(20.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = FavoriteGold,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentItemRow(
    item: CastItemEntity,
    onCast: () -> Unit
) {
    val type = CastContentType.fromId(item.contentType)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onCast)
            .testTag("recent_item_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = contentTypeAccent(type).copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = contentTypeIcon(type),
                        contentDescription = null,
                        tint = contentTypeAccent(type),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isLocal) "Archivo local · ${type.displayLabel}" else item.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.library_action_cast),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
