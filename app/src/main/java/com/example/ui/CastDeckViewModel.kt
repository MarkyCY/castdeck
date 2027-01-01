package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.CastContentType
import com.example.core.CastDispatchResult
import com.example.core.CastRequest
import com.example.core.CastSessionState
import com.example.core.LocalServerStatus
import com.example.core.ModuleDescriptor
import com.example.core.QueueItemUi
import com.example.core.SlideshowState
import com.example.core.UrlTypeDetector
import com.example.data.CastItemEntity
import com.example.data.UserSettings
import com.example.di.AppContainer
import com.example.share.SharedPayload
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab {
    FAVORITES,
    HISTORY
}

data class CastDeckUiState(
    val inputUrl: String = "",
    val inputTitle: String = "",
    val detectedType: CastContentType = CastContentType.WEB,
    val selectedTypeOverride: CastContentType? = null,
    val isInputValid: Boolean = false,
    val shareBannerText: String? = null,
    val modules: List<ModuleDescriptor> = emptyList(),
    val session: CastSessionState = CastSessionState(),
    val slideshow: SlideshowState = SlideshowState(),
    val localServer: LocalServerStatus = LocalServerStatus(),
    val settings: UserSettings = UserSettings(),
    val favorites: List<CastItemEntity> = emptyList(),
    val history: List<CastItemEntity> = emptyList(),
    val libraryTab: LibraryTab = LibraryTab.FAVORITES,
    val libraryQuery: String = "",
    val libraryTypeFilter: CastContentType? = null,
    val showDeviceSheet: Boolean = false,
    val isCurrentInputFavorite: Boolean = false
) {
    val activeContentType: CastContentType
        get() = selectedTypeOverride ?: detectedType
}

sealed interface UiEvent {
    data class ShowMessage(val text: String, val isError: Boolean = false) : UiEvent
    data object OpenRemote : UiEvent
}

private data class InputDraft(
    val inputUrl: String = "",
    val inputTitle: String = "",
    val detectedType: CastContentType = CastContentType.WEB,
    val selectedTypeOverride: CastContentType? = null,
    val shareBannerText: String? = null,
    val libraryTab: LibraryTab = LibraryTab.FAVORITES,
    val libraryQuery: String = "",
    val libraryTypeFilter: CastContentType? = null,
    val showDeviceSheet: Boolean = false
)

class CastDeckViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val registry = container.moduleRegistry
    private val controller = container.playbackController
    private val libraryRepo = container.libraryRepository
    private val settingsRepo = container.settingsRepository
    private val localFilesModule = container.localFilesModule

    private val draft = MutableStateFlow(InputDraft())

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<CastDeckUiState> = combine(
        draft,
        controller.sessionState,
        controller.slideshowState,
        controller.getServedServerStatus(),
        combine(
            libraryRepo.favorites,
            libraryRepo.history,
            settingsRepo.settings
        ) { favs, hist, settings -> Triple(favs, hist, settings) }
    ) { d, session, slideshow, server, libData ->
        val (favs, hist, settings) = libData
        val normalized = UrlTypeDetector.normalizeUrl(d.inputUrl)
        val isFav = normalized != null && favs.any { it.url == normalized }
        CastDeckUiState(
            inputUrl = d.inputUrl,
            inputTitle = d.inputTitle,
            detectedType = d.detectedType,
            selectedTypeOverride = d.selectedTypeOverride,
            isInputValid = normalized != null,
            shareBannerText = d.shareBannerText,
            modules = registry.descriptors(),
            session = session,
            slideshow = slideshow,
            localServer = server,
            settings = settings,
            favorites = favs,
            history = hist,
            libraryTab = d.libraryTab,
            libraryQuery = d.libraryQuery,
            libraryTypeFilter = d.libraryTypeFilter,
            showDeviceSheet = d.showDeviceSheet,
            isCurrentInputFavorite = isFav
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CastDeckUiState(modules = registry.descriptors())
    )

    // --- Entrada universal ---

    fun onInputUrlChanged(value: String) {
        val detected = if (value.isBlank()) {
            CastContentType.WEB
        } else {
            registry.detectModule(value).descriptor.contentType
        }
        draft.update {
            it.copy(
                inputUrl = value,
                detectedType = detected,
                selectedTypeOverride = null,
                shareBannerText = if (value.isBlank()) null else it.shareBannerText
            )
        }
    }

    fun onInputTitleChanged(value: String) {
        draft.update { it.copy(inputTitle = value) }
    }

    fun onClearInput() {
        draft.update {
            it.copy(
                inputUrl = "",
                inputTitle = "",
                detectedType = CastContentType.WEB,
                selectedTypeOverride = null,
                shareBannerText = null
            )
        }
    }

    fun onSelectContentType(type: CastContentType) {
        draft.update { current ->
            val next = if (current.selectedTypeOverride == type) null else type
            current.copy(selectedTypeOverride = next)
        }
    }

    fun sendCurrentInput(addToQueue: Boolean = false) {
        val state = uiState.value
        val normalized = UrlTypeDetector.normalizeUrl(state.inputUrl)
        if (normalized == null) {
            emitMessage("Introduce una URL válida (http:// o https://)", isError = true)
            return
        }
        val activeType = state.activeContentType
        val isLocal = normalized.startsWith("content://", true) || normalized.startsWith("file://", true)
        val title = state.inputTitle.trim().ifBlank {
            UrlTypeDetector.deriveTitle(normalized, activeType.displayLabel)
        }
        val request = CastRequest(
            target = normalized,
            title = title,
            contentType = if (isLocal) CastContentType.LOCAL else activeType,
            mimeType = UrlTypeDetector.guessMimeType(normalized, activeType),
            isLocal = isLocal,
            localUri = if (isLocal) Uri.parse(normalized) else null,
            isLive = activeType == CastContentType.HLS
        )
        dispatchRequest(request, addToQueue = addToQueue, openRemoteOnSuccess = !addToQueue)
        draft.update { it.copy(shareBannerText = null) }
    }

    fun toggleFavoriteCurrentInput() {
        val state = uiState.value
        val normalized = UrlTypeDetector.normalizeUrl(state.inputUrl)
        if (normalized == null) {
            emitMessage("Introduce una URL válida para guardar en favoritos", isError = true)
            return
        }
        val activeType = state.activeContentType
        val title = state.inputTitle.trim().ifBlank {
            UrlTypeDetector.deriveTitle(normalized, activeType.displayLabel)
        }
        val isLocal = normalized.startsWith("content://", true) || normalized.startsWith("file://", true)
        viewModelScope.launch {
            val saved = libraryRepo.toggleFavorite(
                url = normalized,
                title = title,
                contentType = activeType,
                isLocal = isLocal,
                mimeType = UrlTypeDetector.guessMimeType(normalized, activeType)
            )
            emitMessage(if (saved) "Guardado en favoritos" else "Quitado de favoritos")
        }
    }

    // --- Archivos locales & pase de fotos ---

    fun castLocalUris(uris: List<Uri>, preferSlideshow: Boolean = false, addToQueue: Boolean = false) {
        if (uris.isEmpty()) return
        if (preferSlideshow || uris.size > 1 && areAllPhotos(uris)) {
            startLocalSlideshow(uris)
            return
        }
        viewModelScope.launch {
            uris.forEachIndexed { index, uri ->
                val queueThis = addToQueue || index > 0
                val registered = container.localMediaRegistry.register(uri)
                val title = UrlTypeDetector.deriveTitle(registered.fileName, registered.fileName)
                val req = CastRequest(
                    target = uri.toString(),
                    title = title,
                    contentType = CastContentType.LOCAL,
                    mimeType = registered.mimeType,
                    isLocal = true,
                    localUri = uri
                )
                val result = localFilesModule.execute(req, addToQueue = queueThis)
                handleDispatchResult(result, req, openRemoteOnSuccess = index == 0 && !addToQueue)
            }
        }
    }

    fun startLocalSlideshow(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val interval = uiState.value.settings.slideshowIntervalSeconds
        viewModelScope.launch {
            val result = localFilesModule.startLocalSlideshow(uris, interval)
            when (result) {
                is CastDispatchResult.Success -> {
                    emitMessage(result.message)
                    _events.emit(UiEvent.OpenRemote)
                    libraryRepo.recordCast(
                        url = uris.first().toString(),
                        title = "Pase de fotos (${uris.size})",
                        contentType = CastContentType.PHOTO,
                        isLocal = true,
                        mimeType = "image/*"
                    )
                }
                is CastDispatchResult.QueuedLocally -> {
                    emitMessage(result.message)
                    _events.emit(UiEvent.OpenRemote)
                }
                is CastDispatchResult.Error -> {
                    emitMessage(result.message, isError = true)
                }
            }
        }
    }

    private fun areAllPhotos(uris: List<Uri>): Boolean {
        return uris.all { uri ->
            val info = container.localMediaRegistry.register(uri)
            info.contentType == CastContentType.PHOTO
        }
    }

    fun stopLocalServer() {
        controller.stopLocalServer()
        emitMessage("Servidor HTTP local detenido")
    }

    fun refreshLocalServer() {
        controller.refreshLocalServerStatus()
    }

    // --- Intents de compartir recibidos desde otras apps ---

    fun handleSharedPayload(payload: SharedPayload) {
        when (payload) {
            is SharedPayload.SharedUrl -> {
                val detected = registry.detectModule(payload.url, payload.mimeType).descriptor.contentType
                draft.update {
                    it.copy(
                        inputUrl = payload.url,
                        inputTitle = payload.title?.takeIf { t -> t.isNotBlank() }
                            ?: UrlTypeDetector.deriveTitle(payload.url, detected.displayLabel),
                        detectedType = detected,
                        selectedTypeOverride = null,
                        shareBannerText = "Enlace recibido (${detected.displayLabel})"
                    )
                }
                emitMessage("Enlace recibido desde otra app")
            }

            is SharedPayload.SharedLocalFiles -> {
                if (payload.uris.size > 1 && payload.mimeType?.startsWith("image/") == true) {
                    draft.update {
                        it.copy(shareBannerText = "${payload.uris.size} fotos recibidas · iniciando pase")
                    }
                    startLocalSlideshow(payload.uris)
                } else {
                    draft.update {
                        it.copy(shareBannerText = "${payload.uris.size} archivo(s) local(es) recibidos")
                    }
                    castLocalUris(payload.uris, preferSlideshow = false)
                }
            }
        }
    }

    // --- Biblioteca (Favoritos & Historial) ---

    fun setLibraryTab(tab: LibraryTab) {
        draft.update { it.copy(libraryTab = tab) }
    }

    fun setLibraryQuery(query: String) {
        draft.update { it.copy(libraryQuery = query) }
    }

    fun setLibraryTypeFilter(type: CastContentType?) {
        draft.update { it.copy(libraryTypeFilter = type) }
    }

    fun castLibraryItem(item: CastItemEntity, addToQueue: Boolean = false) {
        val type = CastContentType.fromId(item.contentType)
        val req = CastRequest(
            target = item.url,
            title = item.title,
            contentType = if (item.isLocal) CastContentType.LOCAL else type,
            mimeType = item.mimeType ?: UrlTypeDetector.guessMimeType(item.url, type),
            isLocal = item.isLocal,
            localUri = if (item.isLocal) Uri.parse(item.url) else null,
            isLive = type == CastContentType.HLS
        )
        dispatchRequest(req, addToQueue = addToQueue, openRemoteOnSuccess = !addToQueue)
    }

    fun toggleFavoriteItem(item: CastItemEntity) {
        viewModelScope.launch {
            val fav = libraryRepo.toggleFavoriteById(item)
            emitMessage(if (fav) "Guardado en favoritos" else "Quitado de favoritos")
        }
    }

    fun deleteLibraryItem(item: CastItemEntity) {
        viewModelScope.launch {
            libraryRepo.deleteById(item.id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepo.clearHistory()
            emitMessage("Historial borrado")
        }
    }

    // --- Dispositivos & Controles remotos ---

    fun setDeviceSheetVisible(visible: Boolean) {
        if (visible) controller.rescanDevices()
        draft.update { it.copy(showDeviceSheet = visible) }
    }

    fun rescanDevices() = controller.rescanDevices()

    fun selectDevice(routeId: String) {
        controller.selectDevice(routeId)
        draft.update { it.copy(showDeviceSheet = false) }
    }

    fun disconnectDevice() {
        controller.disconnect()
        draft.update { it.copy(showDeviceSheet = false) }
    }

    fun togglePlayPause() = controller.togglePlayPause()
    fun stopPlayback() = controller.stop()
    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
    fun rewind() = controller.seekRelative(-uiState.value.settings.seekStepSeconds * 1000L)
    fun forward() = controller.seekRelative(uiState.value.settings.seekStepSeconds * 1000L)
    fun setVolume(volume: Float) = controller.setVolume(volume)
    fun toggleMute() = controller.toggleMute()
    fun skipNext() = controller.skipNext()
    fun skipPrevious() = controller.skipPrevious()
    fun reloadDashCast() = controller.reloadDashCast()
    fun jumpToQueueItem(item: QueueItemUi) = controller.jumpToQueueItem(item)
    fun removeQueueItem(item: QueueItemUi) = controller.removeQueueItem(item)
    fun clearQueue() = controller.clearQueue()

    fun toggleSlideshowAutoPlay() = controller.toggleSlideshowAutoPlay()
    fun stopSlideshow() = controller.stopSlideshow()
    fun setSlideshowInterval(seconds: Int) {
        controller.setSlideshowInterval(seconds)
        viewModelScope.launch { settingsRepo.setSlideshowIntervalSeconds(seconds) }
    }
    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.setSeekStepSeconds(seconds) }
    }

    // --- Helpers internos ---

    private fun dispatchRequest(
        request: CastRequest,
        addToQueue: Boolean,
        openRemoteOnSuccess: Boolean
    ) {
        viewModelScope.launch {
            val result = registry.dispatch(request, addToQueue = addToQueue)
            handleDispatchResult(result, request, openRemoteOnSuccess)
        }
    }

    private suspend fun handleDispatchResult(
        result: CastDispatchResult,
        request: CastRequest,
        openRemoteOnSuccess: Boolean
    ) {
        when (result) {
            is CastDispatchResult.Success -> {
                libraryRepo.recordCast(
                    url = request.localUri?.toString() ?: request.target,
                    title = request.title,
                    contentType = request.contentType,
                    isLocal = request.isLocal,
                    mimeType = request.mimeType
                )
                emitMessage(result.message)
                if (openRemoteOnSuccess) {
                    _events.emit(UiEvent.OpenRemote)
                }
            }

            is CastDispatchResult.QueuedLocally -> {
                libraryRepo.recordCast(
                    url = request.localUri?.toString() ?: request.target,
                    title = request.title,
                    contentType = request.contentType,
                    isLocal = request.isLocal,
                    mimeType = request.mimeType
                )
                emitMessage(result.message)
                if (openRemoteOnSuccess) {
                    _events.emit(UiEvent.OpenRemote)
                }
            }

            is CastDispatchResult.Error -> {
                emitMessage(result.message, isError = true)
            }
        }
    }

    private fun emitMessage(text: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(text, isError))
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CastDeckViewModel(container) as T
        }
    }
}
