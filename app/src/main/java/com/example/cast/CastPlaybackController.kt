package com.example.cast

import com.example.core.CastDispatchResult
import com.example.core.CastRequest
import com.example.core.CastSessionState
import com.example.core.QueueItemUi
import com.example.core.SlideshowState
import com.example.localserver.LocalMediaHttpServer
import com.example.localserver.LocalMediaRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Fachada de alto nivel que coordina la sesión Cast y el pase de diapositivas de fotos locales/remotas.
 */
class CastPlaybackController(
    private val castSession: CastSessionModule,
    private val localServer: LocalMediaHttpServer,
    private val localRegistry: LocalMediaRegistry
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val sessionState: StateFlow<CastSessionState> = castSession.state

    private val _slideshowState = MutableStateFlow(SlideshowState())
    val slideshowState: StateFlow<SlideshowState> = _slideshowState.asStateFlow()

    private var slideshowItems: List<Pair<String, String>> = emptyList() // url to title
    private var slideshowJob: Job? = null

    fun loadMedia(request: CastRequest, addToQueue: Boolean = false): CastDispatchResult {
        if (!addToQueue) stopSlideshow()
        return castSession.loadMedia(request, addToQueue)
    }

    fun sendDashCastUrl(url: String, title: String): CastDispatchResult {
        stopSlideshow()
        return castSession.sendDashCastUrl(url, title)
    }

    fun reloadDashCast() = castSession.reloadDashCast()

    fun startPhotoSlideshow(
        slides: List<Pair<String, String>>,
        intervalSeconds: Int
    ): CastDispatchResult {
        if (slides.isEmpty()) {
            return CastDispatchResult.Error("No se seleccionaron fotos para el pase de diapositivas.")
        }
        slideshowJob?.cancel()
        slideshowItems = slides
        val safeInterval = intervalSeconds.coerceIn(2, 60)
        val first = slides.first()

        _slideshowState.value = SlideshowState(
            isActive = true,
            isAutoPlaying = true,
            currentIndex = 0,
            totalCount = slides.size,
            intervalSeconds = safeInterval,
            currentTitle = first.second,
            currentUrl = first.first
        )

        val result = castSession.loadPhotoDirect(first.first, first.second)
        startSlideshowTicker()
        return if (result is CastDispatchResult.Error) {
            result
        } else {
            CastDispatchResult.Success("Pase de fotos iniciado (${slides.size} fotos, ${safeInterval}s)")
        }
    }

    fun toggleSlideshowAutoPlay() {
        val current = _slideshowState.value
        if (!current.isActive || slideshowItems.isEmpty()) return
        val nextAuto = !current.isAutoPlaying
        _slideshowState.update { it.copy(isAutoPlaying = nextAuto) }
        if (nextAuto) {
            startSlideshowTicker()
        } else {
            slideshowJob?.cancel()
        }
    }

    fun setSlideshowInterval(seconds: Int) {
        val safe = seconds.coerceIn(2, 60)
        _slideshowState.update { it.copy(intervalSeconds = safe) }
        if (_slideshowState.value.isActive && _slideshowState.value.isAutoPlaying) {
            startSlideshowTicker()
        }
    }

    fun nextSlide() {
        if (slideshowItems.isEmpty()) return
        val nextIndex = (_slideshowState.value.currentIndex + 1) % slideshowItems.size
        showSlide(nextIndex)
    }

    fun previousSlide() {
        if (slideshowItems.isEmpty()) return
        val prevIndex = if (_slideshowState.value.currentIndex - 1 < 0) {
            slideshowItems.size - 1
        } else {
            _slideshowState.value.currentIndex - 1
        }
        showSlide(prevIndex)
    }

    fun stopSlideshow() {
        slideshowJob?.cancel()
        slideshowJob = null
        slideshowItems = emptyList()
        _slideshowState.value = SlideshowState()
    }

    private fun showSlide(index: Int) {
        val slide = slideshowItems.getOrNull(index) ?: return
        _slideshowState.update {
            it.copy(
                currentIndex = index,
                currentTitle = slide.second,
                currentUrl = slide.first
            )
        }
        castSession.loadPhotoDirect(slide.first, slide.second)
    }

    private fun startSlideshowTicker() {
        slideshowJob?.cancel()
        slideshowJob = scope.launch {
            while (isActive && _slideshowState.value.isActive && _slideshowState.value.isAutoPlaying) {
                val intervalMs = _slideshowState.value.intervalSeconds * 1000L
                delay(intervalMs)
                if (_slideshowState.value.isActive && _slideshowState.value.isAutoPlaying) {
                    nextSlide()
                }
            }
        }
    }

    // Delegación de controles Cast
    fun initialize() = castSession.initialize()
    fun release() {
        stopSlideshow()
        castSession.release()
    }
    fun rescanDevices() = castSession.rescanDevices()
    fun selectDevice(routeId: String) = castSession.selectDevice(routeId)
    fun disconnect() {
        stopSlideshow()
        castSession.disconnect()
    }
    fun togglePlayPause() = castSession.togglePlayPause()
    fun stop() {
        stopSlideshow()
        castSession.stop()
    }
    fun seekTo(positionMs: Long) = castSession.seekTo(positionMs)
    fun seekRelative(deltaMs: Long) = castSession.seekRelative(deltaMs)
    fun setVolume(volume: Float) = castSession.setVolume(volume)
    fun toggleMute() = castSession.toggleMute()
    fun skipNext() {
        if (_slideshowState.value.isActive) nextSlide() else castSession.skipNext()
    }
    fun skipPrevious() {
        if (_slideshowState.value.isActive) previousSlide() else castSession.skipPrevious()
    }
    fun jumpToQueueItem(item: QueueItemUi) = castSession.jumpToQueueItem(item)
    fun removeQueueItem(item: QueueItemUi) = castSession.removeQueueItem(item)
    fun clearQueue() = castSession.clearQueue()
    fun stopLocalServer() = localServer.stop()
    fun refreshLocalServerStatus() = localServer.refreshStats()
    fun getServedServerStatus() = localServer.status
    fun hasRegisteredLocalFiles() = localRegistry.count() > 0
}
