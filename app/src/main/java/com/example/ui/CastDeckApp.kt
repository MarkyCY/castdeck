package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.CastStatusPill
import com.example.ui.components.DevicePickerSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SystemCastRouteButton
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RemoteScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import kotlinx.coroutines.launch

object CastDeckRoutes {
    const val HOME = "home"
    const val REMOTE = "remote"
    const val LIBRARY = "library"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainDestinations = listOf(
    NavDestination(
        route = CastDeckRoutes.HOME,
        labelRes = R.string.nav_send,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    NavDestination(
        route = CastDeckRoutes.REMOTE,
        labelRes = R.string.nav_remote,
        selectedIcon = Icons.Rounded.SettingsRemote,
        unselectedIcon = Icons.Outlined.SettingsRemote
    ),
    NavDestination(
        route = CastDeckRoutes.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks
    )
)

@Composable
fun CastDeckApp(
    viewModel: CastDeckViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: CastDeckRoutes.HOME

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                UiEvent.OpenRemote -> {
                    navigateTo(CastDeckRoutes.REMOTE)
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        if (currentRoute != CastDeckRoutes.REMOTE) {
                            MiniPlayerBar(
                                session = uiState.session,
                                slideshow = uiState.slideshow,
                                onOpenRemote = { navigateTo(CastDeckRoutes.REMOTE) },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onStop = viewModel::stopPlayback
                            )
                        }
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            tonalElevation = 0.dp
                        ) {
                            mainDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ObsidianBg,
                                        selectedTextColor = SignalAmber,
                                        indicatorColor = SignalAmber,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                        containerColor = ObsidianSurface
                    ) {
                        Spacer(modifier = Modifier.padding(top = 8.dp))
                        mainDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    // Cabecera superior con marca, botón Cast oficial y selector rápido
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (uiState.session.sdkAvailable) {
                                SystemCastRouteButton()
                                Spacer(modifier = Modifier.width(2.dp))
                            }
                            CastStatusPill(
                                session = uiState.session,
                                onClick = { viewModel.setDeviceSheetVisible(true) }
                            )
                        }
                    }

                    // Destinos de navegación
                    NavHost(
                        navController = navController,
                        startDestination = CastDeckRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(CastDeckRoutes.HOME) {
                            HomeScreen(
                                uiState = uiState,
                                onUrlChanged = viewModel::onInputUrlChanged,
                                onTitleChanged = viewModel::onInputTitleChanged,
                                onClearInput = viewModel::onClearInput,
                                onSelectType = viewModel::onSelectContentType,
                                onSendNow = { viewModel.sendCurrentInput(addToQueue = false) },
                                onAddToQueue = { viewModel.sendCurrentInput(addToQueue = true) },
                                onToggleFavoriteInput = viewModel::toggleFavoriteCurrentInput,
                                onCastLocalUris = { uris, preferSlideshow ->
                                    viewModel.castLocalUris(uris, preferSlideshow = preferSlideshow)
                                },
                                onStopLocalServer = viewModel::stopLocalServer,
                                onRefreshLocalServer = viewModel::refreshLocalServer,
                                onCastLibraryItem = { item -> viewModel.castLibraryItem(item) },
                                onOpenLibrary = { showFavorites ->
                                    viewModel.setLibraryTab(
                                        if (showFavorites) LibraryTab.FAVORITES else LibraryTab.HISTORY
                                    )
                                    navigateTo(CastDeckRoutes.LIBRARY)
                                },
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(CastDeckRoutes.REMOTE) {
                            RemoteScreen(
                                uiState = uiState,
                                onOpenDevicePicker = { viewModel.setDeviceSheetVisible(true) },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onStop = viewModel::stopPlayback,
                                onRewind = viewModel::rewind,
                                onForward = viewModel::forward,
                                onSeekTo = viewModel::seekTo,
                                onSkipPrevious = viewModel::skipPrevious,
                                onSkipNext = viewModel::skipNext,
                                onVolumeChange = viewModel::setVolume,
                                onToggleMute = viewModel::toggleMute,
                                onReloadDashCast = viewModel::reloadDashCast,
                                onJumpToQueueItem = viewModel::jumpToQueueItem,
                                onRemoveQueueItem = viewModel::removeQueueItem,
                                onClearQueue = viewModel::clearQueue,
                                onToggleSlideshowAutoPlay = viewModel::toggleSlideshowAutoPlay,
                                onSetSlideshowInterval = viewModel::setSlideshowInterval,
                                onStopSlideshow = viewModel::stopSlideshow,
                                onSetSeekStepSeconds = viewModel::setSeekStepSeconds
                            )
                        }

                        composable(CastDeckRoutes.LIBRARY) {
                            LibraryScreen(
                                uiState = uiState,
                                onSelectTab = viewModel::setLibraryTab,
                                onQueryChange = viewModel::setLibraryQuery,
                                onFilterTypeChange = viewModel::setLibraryTypeFilter,
                                onCastItem = { item -> viewModel.castLibraryItem(item) },
                                onQueueItem = { item -> viewModel.castLibraryItem(item, addToQueue = true) },
                                onToggleFavorite = viewModel::toggleFavoriteItem,
                                onDeleteItem = viewModel::deleteLibraryItem,
                                onClearHistory = viewModel::clearHistory
                            )
                        }
                    }

                    if (useRail && currentRoute != CastDeckRoutes.REMOTE) {
                        MiniPlayerBar(
                            session = uiState.session,
                            slideshow = uiState.slideshow,
                            onOpenRemote = { navigateTo(CastDeckRoutes.REMOTE) },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onStop = viewModel::stopPlayback,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        )
                    }
                }
            }
        }

        if (uiState.showDeviceSheet) {
            DevicePickerSheet(
                session = uiState.session,
                onSelectDevice = viewModel::selectDevice,
                onDisconnect = viewModel::disconnectDevice,
                onRescan = viewModel::rescanDevices,
                onDismiss = { viewModel.setDeviceSheetVisible(false) }
            )
        }
    }
}
