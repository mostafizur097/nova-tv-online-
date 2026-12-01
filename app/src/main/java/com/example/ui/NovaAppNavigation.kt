package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.firebase.AuthManager
import com.example.model.AppLanguage
import com.example.model.Channel
import com.example.model.ThemeMode
import com.example.repository.ChannelRepository
import com.example.repository.ChannelSourceManager
import com.example.repository.PreferencesRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashOverlay
import com.example.ui.theme.NovaTvTheme
import com.example.utils.LocaleHelper
import com.example.utils.NetworkMonitor
import com.example.viewmodel.NovaMainViewModel
import com.example.viewmodel.PlayerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

object NovaRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val SEARCH = "search"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(NovaRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(NovaRoutes.EXPLORE, R.string.nav_browse, Icons.Filled.Explore, Icons.Outlined.Explore),
    NavTab(NovaRoutes.SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search),
    NavTab(NovaRoutes.FAVORITES, R.string.nav_favorites, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    NavTab(NovaRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun NovaTvAppRoot(
    isInPictureInPicture: Boolean,
    auth: FirebaseAuth = Firebase.auth
) {
    val baseContext = LocalContext.current
    val prefsRepo = remember(baseContext) { PreferencesRepository(baseContext) }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(baseContext) { CredentialManager.create(baseContext) }

    var showSplash by remember { mutableStateOf(true) }
    var guestModeChosen by remember { mutableStateOf(prefsRepo.isGuestModeChosen()) }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    // Reactive auth observer + silent auto sign-in on startup
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(
            context = baseContext,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { currentUser = auth.currentUser },
            onUnauthenticated = {}
        )
        delay(950L)
        showSplash = false
    }

    val activeUid = currentUser?.uid
    var appLanguage by remember { mutableStateOf(prefsRepo.getLanguage()) }
    var appTheme by remember { mutableStateOf(prefsRepo.getThemeMode()) }
    val localizedContext = remember(baseContext, appLanguage) {
        LocaleHelper.wrapContext(baseContext, appLanguage)
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        NovaTvTheme(themeMode = appTheme) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (activeUid == null && !guestModeChosen) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = auth.currentUser
                        },
                        onContinueAsGuest = {
                            prefsRepo.setGuestModeChosen(true)
                            guestModeChosen = true
                        }
                    )
                } else {
                    val sessionKey = activeUid ?: "guest"
                    key(sessionKey) {
                        NovaAuthenticatedShell(
                            sessionKey = sessionKey,
                            userUid = activeUid,
                            userDisplayName = currentUser?.displayName,
                            userEmail = currentUser?.email,
                            userPhotoUrl = currentUser?.photoUrl?.toString(),
                            isInPictureInPicture = isInPictureInPicture,
                            onThemeChanged = { appTheme = it },
                            onLanguageChanged = { appLanguage = it },
                            onSignOut = {
                                AuthManager.signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = {
                                        prefsRepo.setGuestModeChosen(false)
                                        guestModeChosen = false
                                        currentUser = null
                                    }
                                )
                            }
                        )
                    }
                }

                SplashOverlay(visible = showSplash && !isInPictureInPicture)
            }
        }
    }
}

@Composable
private fun NovaAuthenticatedShell(
    sessionKey: String,
    userUid: String?,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    isInPictureInPicture: Boolean,
    onThemeChanged: (ThemeMode) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onSignOut: () -> Unit
) {
    val mainViewModel: NovaMainViewModel = viewModel(
        key = "main_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val prefs = PreferencesRepository(app)
                val sourceMgr = ChannelSourceManager(app)
                val repo = ChannelRepository(db, prefs)
                val netMonitor = NetworkMonitor(app)
                NovaMainViewModel(repo, prefs, sourceMgr, netMonitor, userUid)
            }
        }
    )

    val playerViewModel: PlayerViewModel = viewModel(
        key = "player_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                PlayerViewModel(app)
            }
        }
    )

    LaunchedEffect(userUid, userDisplayName) {
        if (!userUid.isNullOrBlank()) {
            mainViewModel.syncUserProfile(userDisplayName ?: "NOVA Viewer", userPhotoUrl)
        }
    }

    val sectionsState by mainViewModel.dashboardSectionsState.collectAsStateWithLifecycle()
    val allChannels by mainViewModel.allChannels.collectAsStateWithLifecycle()
    val favoriteIds by mainViewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteChannels by mainViewModel.favoriteChannels.collectAsStateWithLifecycle()
    val historyChannels by mainViewModel.historyChannels.collectAsStateWithLifecycle()
    val filteredSearchResults by mainViewModel.filteredSearchResults.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val recentSearches by mainViewModel.recentSearches.collectAsStateWithLifecycle()
    val importState by mainViewModel.importState.collectAsStateWithLifecycle()
    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
    val language by mainViewModel.language.collectAsStateWithLifecycle()
    val autoPlay by mainViewModel.autoPlay.collectAsStateWithLifecycle()
    val preferHttpsOnly by mainViewModel.preferHttpsOnly.collectAsStateWithLifecycle()
    val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()

    val currentChannel by playerViewModel.currentChannel.collectAsStateWithLifecycle()
    val playlist by playerViewModel.playlist.collectAsStateWithLifecycle()
    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val isFullscreen by playerViewModel.isFullscreen.collectAsStateWithLifecycle()

    LaunchedEffect(themeMode) { onThemeChanged(themeMode) }
    LaunchedEffect(language) { onLanguageChanged(language) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NovaRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusMessage()
        }
    }

    val openPlayer: (Channel, List<Channel>) -> Unit = { ch, list ->
        mainViewModel.recordWatched(ch)
        playerViewModel.startChannel(
            channel = ch,
            channelList = list,
            allowHttpException = !preferHttpsOnly,
            autoPlay = autoPlay
        )
        if (currentRoute != NovaRoutes.PLAYER) {
            navController.navigate(NovaRoutes.PLAYER) {
                launchSingleTop = true
            }
        }
    }

    val isPlayerRoute = currentRoute == NovaRoutes.PLAYER

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && !isPlayerRoute && !isInPictureInPicture

        Scaffold(
            contentWindowInsets = if (isPlayerRoute) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !isPlayerRoute && !isInPictureInPicture) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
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
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NovaRoutes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(NovaRoutes.HOME) {
                        HomeScreen(
                            sectionsState = sectionsState,
                            favoriteIds = favoriteIds,
                            isOnline = isOnline,
                            isAuthenticated = !userUid.isNullOrBlank(),
                            onPlayChannel = openPlayer,
                            onToggleFavorite = mainViewModel::toggleFavorite,
                            onNavigateToSearch = { navController.navigate(NovaRoutes.SEARCH) },
                            onNavigateToExplore = { navController.navigate(NovaRoutes.EXPLORE) },
                            onOpenPlaylistImport = { navController.navigate(NovaRoutes.EXPLORE) }
                        )
                    }
                    composable(NovaRoutes.EXPLORE) {
                        ExploreScreen(
                            channels = allChannels,
                            favoriteIds = favoriteIds,
                            importState = importState,
                            preferHttpsOnly = preferHttpsOnly,
                            onPlayChannel = openPlayer,
                            onToggleFavorite = mainViewModel::toggleFavorite,
                            onImportFromUrl = mainViewModel::importPlaylistFromUrl,
                            onImportFromUri = mainViewModel::importPlaylistFromUri,
                            onImportFromText = mainViewModel::importPlaylistFromText,
                            onClearImported = mainViewModel::clearImportedChannels,
                            onResetImportState = mainViewModel::resetImportState
                        )
                    }
                    composable(NovaRoutes.SEARCH) {
                        SearchScreen(
                            allChannels = allChannels,
                            filteredResults = filteredSearchResults,
                            favoriteIds = favoriteIds,
                            searchQuery = searchQuery,
                            recentSearches = recentSearches,
                            onSearchTextChange = mainViewModel::updateSearchText,
                            onCommitSearch = mainViewModel::commitSearchToRecent,
                            onSetFilters = mainViewModel::setSearchFilters,
                            onClearFilters = mainViewModel::clearSearchFilters,
                            onClearRecentSearches = mainViewModel::clearRecentSearches,
                            onPlayChannel = openPlayer,
                            onToggleFavorite = mainViewModel::toggleFavorite
                        )
                    }
                    composable(NovaRoutes.FAVORITES) {
                        FavoritesScreen(
                            favoriteChannels = favoriteChannels,
                            historyChannels = historyChannels,
                            favoriteIds = favoriteIds,
                            onPlayChannel = openPlayer,
                            onToggleFavorite = mainViewModel::toggleFavorite,
                            onClearHistory = mainViewModel::clearHistory,
                            onBrowseAll = { navController.navigate(NovaRoutes.EXPLORE) }
                        )
                    }
                    composable(NovaRoutes.SETTINGS) {
                        SettingsScreen(
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            themeMode = themeMode,
                            language = language,
                            autoPlay = autoPlay,
                            preferHttpsOnly = preferHttpsOnly,
                            onSetThemeMode = mainViewModel::setThemeMode,
                            onSetLanguage = mainViewModel::setLanguage,
                            onSetAutoPlay = mainViewModel::setAutoPlay,
                            onSetPreferHttpsOnly = mainViewModel::setPreferHttpsOnly,
                            onClearHistory = mainViewModel::clearHistory,
                            onClearImported = mainViewModel::clearImportedChannels,
                            onClearRecentSearches = mainViewModel::clearRecentSearches,
                            onSignOut = onSignOut,
                            onAuthSuccess = {}
                        )
                    }
                    composable(NovaRoutes.PLAYER) {
                        val active = currentChannel ?: allChannels.firstOrNull()
                        if (active != null) {
                            PlayerScreen(
                                channel = active,
                                playlist = playlist.ifEmpty { allChannels },
                                playerState = playerState,
                                exoPlayer = playerViewModel.playerController.exoPlayer,
                                isFavorite = active.id in favoriteIds,
                                isOnline = isOnline,
                                isFullscreen = isFullscreen,
                                isInPictureInPicture = isInPictureInPicture,
                                onToggleFullscreen = { playerViewModel.setFullscreen(!isFullscreen) },
                                onTogglePlayPause = playerViewModel::togglePlayPause,
                                onNextChannel = {
                                    val next = playerViewModel.playNextChannel(!preferHttpsOnly, autoPlay)
                                    if (next != null) mainViewModel.recordWatched(next)
                                },
                                onPrevChannel = {
                                    val prev = playerViewModel.playPreviousChannel(!preferHttpsOnly, autoPlay)
                                    if (prev != null) mainViewModel.recordWatched(prev)
                                },
                                onSelectChannel = { ch ->
                                    mainViewModel.recordWatched(ch)
                                    playerViewModel.startChannel(ch, playlist, !preferHttpsOnly, autoPlay)
                                },
                                onToggleFavorite = { mainViewModel.toggleFavorite(active) },
                                onRetry = playerViewModel::retry,
                                onVolumeChange = playerViewModel::setVolume,
                                onToggleMute = playerViewModel::toggleMute,
                                onSelectAutoQuality = playerViewModel::selectAutoQuality,
                                onSelectVideoQuality = playerViewModel::selectVideoQuality,
                                onSelectAudioTrack = playerViewModel::selectAudioTrack,
                                onDisableSubtitles = playerViewModel::disableSubtitles,
                                onSelectSubtitleTrack = playerViewModel::selectSubtitleTrack,
                                onNetworkRestored = playerViewModel::onNetworkRestored,
                                onBack = {
                                    playerViewModel.pauseForBackground()
                                    playerViewModel.setFullscreen(false)
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
