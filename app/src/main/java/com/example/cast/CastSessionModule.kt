package com.example.cast

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.net.toUri
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.example.core.CastConnectionStatus
import com.example.core.CastContentType
import com.example.core.CastDeviceInfo
import com.example.core.CastDispatchResult
import com.example.core.CastReceiverIds
import com.example.core.CastRequest
import com.example.core.CastSessionState
import com.example.core.QueueItemUi
import com.example.core.RemotePlayerStatus
import com.example.core.UrlTypeDetector
import com.example.dashcast.DashCastProtocol
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Módulo de sesión Cast:
 * - Descubrimiento de dispositivos Chromecast con Google Cast SDK + MediaRouter.
 * - Gestión de sesión, reconexión y cambio de receptor (CC1AD845 <-> 84912283 DashCast).
 * - Controles remotos completos: play, pausa, parar, seek, barra de progreso, volumen, silencio y cola.
 */
class CastSessionModule(
    private val context: Context
) {
    private val tag = "CastSessionModule"
    private val mainHandler = Handler(Looper.getMainLooper())

    private var castContext: CastContext? = null
    private var mediaRouter: MediaRouter? = null
    private var routeSelector: MediaRouteSelector? = null
    private var currentSession: CastSession? = null
    private var currentRemoteClient: RemoteMediaClient? = null
    private var lastRouteId: String? = null

    private var pendingDashCastUrl: String? = null
    private var pendingDashCastTitle: String? = null
    private var pendingMediaLoad: Pair<CastRequest, Boolean>? = null
    private var pendingReceiverSwitchRouteId: String? = null

    private val localStagingQueue = mutableListOf<QueueItemUi>()
    private val _state = MutableStateFlow(CastSessionState())
    val state: StateFlow<CastSessionState> = _state.asStateFlow()

    private val castListener = object : Cast.Listener() {
        override fun onVolumeChanged() {
            mainHandler.post { syncVolumeFromSession() }
        }

        override fun onApplicationDisconnected(statusCode: Int) {
            Log.d(tag, "Application disconnected: $statusCode")
        }
    }

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            syncMediaState()
        }

        override fun onMetadataUpdated() {
            syncMediaState()
        }

        override fun onQueueStatusUpdated() {
            syncMediaState()
        }

        override fun onPreloadStatusUpdated() {
            syncMediaState()
        }
    }

    private val progressListener = RemoteMediaClient.ProgressListener { positionMs, durationMs ->
        _state.update { current ->
            current.copy(
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = if (durationMs > 0L) durationMs else current.durationMs
            )
        }
    }

    private val routerCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredDevices()
        }

        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredDevices()
        }

        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updateDiscoveredDevices()
        }

        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) {
            lastRouteId = route.id
            updateDiscoveredDevices()
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _state.update { it.copy(connectionStatus = CastConnectionStatus.CONNECTING) }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            attachSession(session)
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            Log.w(tag, "Cast session start failed: $error")
            clearSessionState()
        }

        override fun onSessionEnding(session: CastSession) {
            detachRemoteClient()
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            val routeToReconnect = pendingReceiverSwitchRouteId
            pendingReceiverSwitchRouteId = null
            detachSessionOnly()
            if (routeToReconnect != null) {
                mainHandler.postDelayed({
                    selectDevice(routeToReconnect)
                }, 450L)
            } else {
                clearSessionState()
            }
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            _state.update { it.copy(connectionStatus = CastConnectionStatus.CONNECTING) }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            attachSession(session)
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            clearSessionState()
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            _state.update { it.copy(connectionStatus = CastConnectionStatus.CONNECTING) }
        }
    }

    fun initialize() {
        mainHandler.post {
            try {
                val ctx = CastContext.getSharedInstance(context)
                castContext = ctx
                ctx.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)

                val router = MediaRouter.getInstance(context)
                mediaRouter = router
                val selector = MediaRouteSelector.Builder()
                    .addControlCategory(
                        CastMediaControlIntent.categoryForCast(CastReceiverIds.DEFAULT_MEDIA)
                    )
                    .build()
                routeSelector = selector
                router.addCallback(
                    selector,
                    routerCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or
                        MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )

                val active = ctx.sessionManager.currentCastSession
                if (active != null && active.isConnected) {
                    attachSession(active)
                }
                updateDiscoveredDevices()
                _state.update { it.copy(sdkAvailable = true) }
            } catch (t: Throwable) {
                Log.w(tag, "Cast SDK unavailable on this device: ${t.message}")
                _state.update { it.copy(sdkAvailable = false) }
            }
        }
    }

    fun release() {
        mainHandler.post {
            detachRemoteClient()
            runCatching {
                castContext?.sessionManager?.removeSessionManagerListener(
                    sessionListener,
                    CastSession::class.java
                )
            }
            runCatching { mediaRouter?.removeCallback(routerCallback) }
        }
    }

    fun rescanDevices() {
        mainHandler.post {
            val router = mediaRouter ?: return@post
            val selector = routeSelector ?: return@post
            runCatching {
                router.removeCallback(routerCallback)
                router.addCallback(
                    selector,
                    routerCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or
                        MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )
            }
            updateDiscoveredDevices()
        }
    }

    fun selectDevice(routeId: String) {
        mainHandler.post {
            val router = mediaRouter ?: return@post
            val targetRoute = router.routes.firstOrNull { it.id == routeId } ?: return@post
            lastRouteId = targetRoute.id
            _state.update {
                it.copy(
                    connectionStatus = CastConnectionStatus.CONNECTING,
                    connectedDeviceName = targetRoute.name,
                    connectedRouteId = targetRoute.id
                )
            }
            runCatching {
                router.selectRoute(targetRoute)
            }.onFailure { err ->
                Log.e(tag, "Failed to select route", err)
                clearSessionState()
            }
        }
    }

    fun disconnect() {
        mainHandler.post {
            pendingDashCastUrl = null
            pendingMediaLoad = null
            pendingReceiverSwitchRouteId = null
            runCatching {
                castContext?.sessionManager?.endCurrentSession(true)
            }
            runCatching {
                castContext?.setReceiverApplicationId(CastReceiverIds.DEFAULT_MEDIA)
            }
            clearSessionState()
        }
    }

    /**
     * Carga o añade a la cola un archivo multimedia (vídeo, HLS, audio, foto o local HTTP)
     * usando el receptor por defecto (CC1AD845).
     */
    fun loadMedia(request: CastRequest, addToQueue: Boolean = false): CastDispatchResult {
        val url = request.target.trim()
        if (!UrlTypeDetector.isHttpUrl(url)) {
            return CastDispatchResult.Error("URL multimedia no válida.")
        }

        val session = currentSession
        if (session == null || !session.isConnected) {
            return stageLocally(request)
        }

        // Si estaba activo DashCast, cambiar al receptor multimedia por defecto
        val currentAppId = session.applicationMetadata?.applicationId ?: _state.value.activeReceiverAppId
        if (currentAppId != null && currentAppId != CastReceiverIds.DEFAULT_MEDIA) {
            pendingMediaLoad = request to addToQueue
            switchReceiverApp(CastReceiverIds.DEFAULT_MEDIA)
            return CastDispatchResult.Success(
                message = "Cambiando al receptor multimedia para reproducir ${request.title}…",
                resolvedUrl = url
            )
        }

        val remote = session.remoteMediaClient
            ?: return CastDispatchResult.Error("El cliente multimedia de Chromecast no está listo.")

        val mediaInfo = buildMediaInfo(request)
        mainHandler.post {
            try {
                if (addToQueue) {
                    val queueItem = MediaQueueItem.Builder(mediaInfo)
                        .setAutoplay(true)
                        .setPreloadTime(5.0)
                        .build()
                    val existingQueue = remote.mediaQueue
                    if (existingQueue.itemCount > 0 && remote.mediaStatus != null) {
                        remote.queueAppendItem(queueItem, null)
                    } else {
                        remote.queueLoad(
                            arrayOf(queueItem),
                            0,
                            MediaStatus.REPEAT_MODE_REPEAT_OFF,
                            0L,
                            null
                        )
                    }
                } else {
                    val loadRequest = MediaLoadRequestData.Builder()
                        .setMediaInfo(mediaInfo)
                        .setAutoplay(true)
                        .setCurrentTime(0L)
                        .build()
                    remote.load(loadRequest)
                    _state.update {
                        it.copy(
                            dashCastActiveUrl = null,
                            mediaTitle = request.title,
                            mediaUrl = url,
                            mediaContentType = request.contentType,
                            isLiveStream = request.isLive,
                            playerStatus = RemotePlayerStatus.BUFFERING
                        )
                    }
                }
            } catch (t: Throwable) {
                Log.e(tag, "Error loading media on Cast", t)
            }
        }

        val actionLabel = if (addToQueue) "Añadido a la cola" else "Enviando a ${_state.value.connectedDeviceName ?: "Chromecast"}"
        return CastDispatchResult.Success(
            message = "$actionLabel: ${request.title}",
            resolvedUrl = url
        )
    }

    /**
     * Lanza una foto específica en el Chromecast (usado también por el pase de diapositivas).
     */
    fun loadPhotoDirect(url: String, title: String, mimeType: String = "image/jpeg"): CastDispatchResult {
        val req = CastRequest(
            target = url,
            title = title,
            contentType = CastContentType.PHOTO,
            mimeType = mimeType
        )
        return loadMedia(req, addToQueue = false)
    }

    /**
     * Envía una URL web al receptor DashCast (App ID 84912283) por namespace urn:x-cast:com.madmod.dashcast.
     */
    fun sendDashCastUrl(url: String, title: String): CastDispatchResult {
        val cleanUrl = url.trim()
        if (!UrlTypeDetector.isHttpUrl(cleanUrl)) {
            return CastDispatchResult.Error("Introduce una URL web válida (http:// o https://).")
        }

        val session = currentSession
        if (session == null || !session.isConnected) {
            pendingDashCastUrl = cleanUrl
            pendingDashCastTitle = title
            runCatching { castContext?.setReceiverApplicationId(DashCastProtocol.APP_ID) }
            return CastDispatchResult.QueuedLocally(
                "Web lista para DashCast (84912283). Conecta un Chromecast para abrirla."
            )
        }

        val activeAppId = session.applicationMetadata?.applicationId ?: _state.value.activeReceiverAppId
        if (activeAppId != DashCastProtocol.APP_ID) {
            pendingDashCastUrl = cleanUrl
            pendingDashCastTitle = title
            switchReceiverApp(DashCastProtocol.APP_ID)
            return CastDispatchResult.Success(
                message = "Abriendo DashCast (84912283)…",
                resolvedUrl = cleanUrl
            )
        }

        dispatchDashCastMessage(session, cleanUrl, title)
        return CastDispatchResult.Success(
            message = "Web enviada a DashCast",
            resolvedUrl = cleanUrl
        )
    }

    fun reloadDashCast() {
        val url = _state.value.dashCastActiveUrl ?: return
        val title = _state.value.mediaTitle ?: url
        val session = currentSession ?: return
        if (session.isConnected && _state.value.activeReceiverAppId == DashCastProtocol.APP_ID) {
            dispatchDashCastMessage(session, url, title)
        }
    }

    private fun switchReceiverApp(targetAppId: String) {
        mainHandler.post {
            val ctx = castContext ?: return@post
            val routeIdToReopen = _state.value.connectedRouteId ?: lastRouteId
            pendingReceiverSwitchRouteId = routeIdToReopen
            runCatching {
                ctx.setReceiverApplicationId(targetAppId)
                ctx.sessionManager.endCurrentSession(false)
            }.onFailure { err ->
                Log.w(tag, "Failed to switch receiver appId: ${err.message}")
                pendingReceiverSwitchRouteId = null
            }
        }
    }

    private fun dispatchDashCastMessage(session: CastSession, url: String, title: String) {
        mainHandler.post {
            val payload = DashCastProtocol.buildLoadUrlPayload(url = url, force = true)
            runCatching {
                session.setMessageReceivedCallbacks(DashCastProtocol.NAMESPACE) { _, _, message ->
                    Log.d(tag, "DashCast message received: $message")
                }
            }
            session.sendMessage(DashCastProtocol.NAMESPACE, payload)
                .setResultCallback { status ->
                    if (status.isSuccess) {
                        _state.update {
                            it.copy(
                                activeReceiverAppId = DashCastProtocol.APP_ID,
                                dashCastActiveUrl = url,
                                mediaTitle = title,
                                mediaSubtitle = "DashCast · 84912283",
                                mediaUrl = url,
                                mediaContentType = CastContentType.WEB,
                                playerStatus = RemotePlayerStatus.PLAYING,
                                positionMs = 0L,
                                durationMs = 0L,
                                isLiveStream = false
                            )
                        }
                    } else {
                        Log.w(tag, "DashCast sendMessage failed: ${status.statusMessage}")
                    }
                }
        }
    }

    // --- Controles remotos ---

    fun togglePlayPause() {
        mainHandler.post {
            val remote = currentRemoteClient ?: return@post
            when (_state.value.playerStatus) {
                RemotePlayerStatus.PLAYING -> remote.pause()
                RemotePlayerStatus.PAUSED -> remote.play()
                else -> remote.play()
            }
        }
    }

    fun play() {
        mainHandler.post { currentRemoteClient?.play() }
    }

    fun pause() {
        mainHandler.post { currentRemoteClient?.pause() }
    }

    fun stop() {
        mainHandler.post {
            currentRemoteClient?.stop()
            _state.update {
                it.copy(
                    playerStatus = RemotePlayerStatus.IDLE,
                    positionMs = 0L,
                    dashCastActiveUrl = null
                )
            }
        }
    }

    fun seekTo(positionMs: Long) {
        mainHandler.post {
            val clamped = positionMs.coerceAtLeast(0L)
            currentRemoteClient?.seek(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun seekRelative(deltaMs: Long) {
        val current = _state.value
        val max = if (current.durationMs > 0L) current.durationMs else Long.MAX_VALUE
        val target = (current.positionMs + deltaMs).coerceIn(0L, max)
        seekTo(target)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mainHandler.post {
            _state.update { it.copy(volume = clamped, isMuted = clamped <= 0.001f) }
            runCatching {
                currentSession?.volume = clamped.toDouble()
            }
        }
    }

    fun toggleMute() {
        mainHandler.post {
            val session = currentSession ?: return@post
            val nextMute = !_state.value.isMuted
            _state.update { it.copy(isMuted = nextMute) }
            runCatching {
                session.isMute = nextMute
            }
        }
    }

    fun skipNext() {
        mainHandler.post { currentRemoteClient?.queueNext(null) }
    }

    fun skipPrevious() {
        mainHandler.post { currentRemoteClient?.queuePrev(null) }
    }

    fun jumpToQueueItem(item: QueueItemUi) {
        mainHandler.post {
            val remote = currentRemoteClient
            if (remote != null && item.queueItemId != MediaQueueItem.INVALID_ITEM_ID) {
                remote.queueJumpToItem(item.queueItemId, null)
            } else {
                loadMedia(
                    CastRequest(
                        target = item.url,
                        title = item.title,
                        contentType = item.contentType,
                        mimeType = item.mimeType,
                        isLocal = item.isLocal
                    ),
                    addToQueue = false
                )
            }
        }
    }

    fun removeQueueItem(item: QueueItemUi) {
        mainHandler.post {
            val remote = currentRemoteClient
            if (remote != null && item.queueItemId != MediaQueueItem.INVALID_ITEM_ID) {
                remote.queueRemoveItem(item.queueItemId, null)
            } else {
                localStagingQueue.removeAll { it.localId == item.localId }
                _state.update { it.copy(queueItems = localStagingQueue.toList()) }
            }
        }
    }

    fun clearQueue() {
        mainHandler.post {
            localStagingQueue.clear()
            val remote = currentRemoteClient
            if (remote != null) {
                val ids = _state.value.queueItems
                    .map { it.queueItemId }
                    .filter { it != MediaQueueItem.INVALID_ITEM_ID }
                    .toIntArray()
                if (ids.isNotEmpty()) {
                    remote.queueRemoveItems(ids, null)
                }
            }
            _state.update { it.copy(queueItems = emptyList()) }
        }
    }

    // --- Sincronización interna ---

    private fun stageLocally(request: CastRequest): CastDispatchResult {
        val mime = request.mimeType ?: UrlTypeDetector.guessMimeType(request.target, request.contentType)
        val item = QueueItemUi(
            queueItemId = MediaQueueItem.INVALID_ITEM_ID,
            localId = UUID.randomUUID().toString(),
            title = request.title,
            url = request.target,
            contentType = request.contentType,
            mimeType = mime,
            isLocal = request.isLocal,
            isCurrent = localStagingQueue.isEmpty()
        )
        localStagingQueue.add(item)
        _state.update { it.copy(queueItems = localStagingQueue.toList()) }
        return CastDispatchResult.QueuedLocally(
            "Añadido a cola local. Conecta un Chromecast para reproducir."
        )
    }

    private fun attachSession(session: CastSession) {
        detachRemoteClient()
        currentSession = session
        session.addCastListener(castListener)

        val appId = session.applicationMetadata?.applicationId
        val deviceName = session.castDevice?.friendlyName ?: "Chromecast"
        val routeId = mediaRouter?.selectedRoute?.id ?: lastRouteId

        _state.update {
            it.copy(
                connectionStatus = CastConnectionStatus.CONNECTED,
                connectedDeviceName = deviceName,
                connectedRouteId = routeId,
                activeReceiverAppId = appId,
                volume = session.volume.toFloat().coerceIn(0f, 1f),
                isMuted = session.isMute
            )
        }

        val remote = session.remoteMediaClient
        if (remote != null) {
            currentRemoteClient = remote
            remote.registerCallback(mediaCallback)
            remote.addProgressListener(progressListener, 1_000L)
            syncMediaState()
        }

        // Despachar cualquier petición pendiente tras cambio de receptor o conexión inicial
        val dashUrl = pendingDashCastUrl
        if (dashUrl != null && appId == DashCastProtocol.APP_ID) {
            val dashTitle = pendingDashCastTitle ?: UrlTypeDetector.deriveTitle(dashUrl, "Web")
            pendingDashCastUrl = null
            pendingDashCastTitle = null
            dispatchDashCastMessage(session, dashUrl, dashTitle)
            return
        }

        val mediaPending = pendingMediaLoad
        if (mediaPending != null && (appId == null || appId == CastReceiverIds.DEFAULT_MEDIA)) {
            pendingMediaLoad = null
            loadMedia(mediaPending.first, mediaPending.second)
            return
        }

        // Si había elementos preparados en la cola local antes de conectar, cargarlos en Cast
        if (localStagingQueue.isNotEmpty() && remote != null && (appId == null || appId == CastReceiverIds.DEFAULT_MEDIA)) {
            val staged = localStagingQueue.toList()
            localStagingQueue.clear()
            val queueItems = staged.map {
                MediaQueueItem.Builder(
                    buildMediaInfo(
                        CastRequest(
                            target = it.url,
                            title = it.title,
                            contentType = it.contentType,
                            mimeType = it.mimeType,
                            isLocal = it.isLocal
                        )
                    )
                ).setAutoplay(true).build()
            }.toTypedArray()
            remote.queueLoad(queueItems, 0, MediaStatus.REPEAT_MODE_REPEAT_OFF, 0L, null)
        }

        updateDiscoveredDevices()
    }

    private fun detachRemoteClient() {
        currentRemoteClient?.let { remote ->
            remote.unregisterCallback(mediaCallback)
            remote.removeProgressListener(progressListener)
        }
        currentRemoteClient = null
    }

    private fun detachSessionOnly() {
        detachRemoteClient()
        currentSession?.removeCastListener(castListener)
        currentSession = null
    }

    private fun clearSessionState() {
        detachSessionOnly()
        _state.update {
            it.copy(
                connectionStatus = CastConnectionStatus.DISCONNECTED,
                connectedDeviceName = null,
                connectedRouteId = null,
                activeReceiverAppId = null,
                playerStatus = RemotePlayerStatus.IDLE,
                dashCastActiveUrl = null,
                positionMs = 0L,
                durationMs = 0L,
                queueItems = localStagingQueue.toList()
            )
        }
        updateDiscoveredDevices()
    }

    private fun syncVolumeFromSession() {
        val session = currentSession ?: return
        _state.update {
            it.copy(
                volume = session.volume.toFloat().coerceIn(0f, 1f),
                isMuted = session.isMute
            )
        }
    }

    private fun syncMediaState() {
        val remote = currentRemoteClient ?: return
        val status = remote.mediaStatus ?: return
        val info = status.mediaInfo
        val metadata = info?.metadata

        val playerStatus = when (status.playerState) {
            MediaStatus.PLAYER_STATE_PLAYING -> RemotePlayerStatus.PLAYING
            MediaStatus.PLAYER_STATE_PAUSED -> RemotePlayerStatus.PAUSED
            MediaStatus.PLAYER_STATE_BUFFERING, MediaStatus.PLAYER_STATE_LOADING -> RemotePlayerStatus.BUFFERING
            else -> RemotePlayerStatus.IDLE
        }

        val queueItems = mutableListOf<QueueItemUi>()
        val currentQueueItemId = status.currentItemId
        for (i in 0 until status.queueItemCount) {
            val qItem = status.getQueueItem(i) ?: continue
            val qMedia = qItem.media ?: continue
            val qTitle = qMedia.metadata?.getString(MediaMetadata.KEY_TITLE)
                ?: UrlTypeDetector.deriveTitle(qMedia.contentId, "Elemento ${i + 1}")
            val qMime = qMedia.contentType.orEmpty()
            val qType = when {
                UrlTypeDetector.isHls(qMedia.contentId, qMime) -> CastContentType.HLS
                qMime.startsWith("audio/") -> CastContentType.AUDIO
                qMime.startsWith("image/") -> CastContentType.PHOTO
                else -> CastContentType.VIDEO
            }
            queueItems.add(
                QueueItemUi(
                    queueItemId = qItem.itemId,
                    localId = "cast_${qItem.itemId}",
                    title = qTitle,
                    url = qMedia.contentId,
                    contentType = qType,
                    mimeType = qMime.ifBlank { UrlTypeDetector.guessMimeType(qMedia.contentId, qType) },
                    isCurrent = qItem.itemId == currentQueueItemId
                )
            )
        }

        val isLive = info?.streamType == MediaInfo.STREAM_TYPE_LIVE
        val inferredType = info?.let {
            val mime = it.contentType.orEmpty()
            when {
                UrlTypeDetector.isHls(it.contentId, mime) -> CastContentType.HLS
                mime.startsWith("audio/") -> CastContentType.AUDIO
                mime.startsWith("image/") -> CastContentType.PHOTO
                else -> CastContentType.VIDEO
            }
        }

        _state.update { current ->
            current.copy(
                playerStatus = playerStatus,
                mediaTitle = metadata?.getString(MediaMetadata.KEY_TITLE) ?: current.mediaTitle,
                mediaSubtitle = metadata?.getString(MediaMetadata.KEY_SUBTITLE) ?: info?.contentType,
                mediaUrl = info?.contentId ?: current.mediaUrl,
                mediaContentType = inferredType ?: current.mediaContentType,
                isLiveStream = isLive,
                positionMs = remote.approximateStreamPosition.coerceAtLeast(0L),
                durationMs = if (info != null && info.streamDuration > 0L) info.streamDuration else 0L,
                queueItems = if (queueItems.isNotEmpty()) queueItems else current.queueItems
            )
        }
    }

    private fun updateDiscoveredDevices() {
        val router = mediaRouter ?: return
        val selector = routeSelector ?: return
        val selectedId = router.selectedRoute.id
        val devices = router.routes
            .filter { !it.isDefault && it.matchesSelector(selector) }
            .map { route ->
                CastDeviceInfo(
                    routeId = route.id,
                    name = route.name,
                    description = route.description?.takeIf { it.isNotBlank() } ?: "Chromecast en red local",
                    isSelected = route.id == selectedId
                )
            }
        _state.update { it.copy(discoveredDevices = devices) }
    }

    private fun buildMediaInfo(request: CastRequest): MediaInfo {
        val mime = request.mimeType ?: UrlTypeDetector.guessMimeType(request.target, request.contentType)
        val metadataType = when (request.contentType) {
            CastContentType.AUDIO -> MediaMetadata.MEDIA_TYPE_MUSIC_TRACK
            CastContentType.PHOTO -> MediaMetadata.MEDIA_TYPE_PHOTO
            else -> MediaMetadata.MEDIA_TYPE_MOVIE
        }
        val metadata = MediaMetadata(metadataType).apply {
            putString(MediaMetadata.KEY_TITLE, request.title)
            putString(
                MediaMetadata.KEY_SUBTITLE,
                if (request.isLocal) "Archivo local · CastDeck" else request.contentType.displayLabel
            )
            val thumb = request.thumbnailUrl ?: if (request.contentType == CastContentType.PHOTO) request.target else null
            if (!thumb.isNullOrBlank()) {
                addImage(WebImage(thumb.toUri()))
            }
        }

        val streamType = when {
            request.isLive -> MediaInfo.STREAM_TYPE_LIVE
            request.contentType == CastContentType.PHOTO -> MediaInfo.STREAM_TYPE_NONE
            else -> MediaInfo.STREAM_TYPE_BUFFERED
        }

        return MediaInfo.Builder(request.target)
            .setStreamType(streamType)
            .setContentType(mime)
            .setMetadata(metadata)
            .apply {
                if (request.contentType == CastContentType.HLS) {
                    setHlsSegmentFormat(HlsSegmentFormat.TS)
                }
            }
            .build()
    }
}
