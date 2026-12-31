package com.example

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.FullScreenNavigationOverlay
import com.example.ui.components.OnStreamBottomBar
import com.example.ui.components.OnStreamSidebar
import com.example.ui.navigation.DetailRoute
import com.example.ui.navigation.GenresRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.MoviesRoute
import com.example.ui.navigation.MyListRoute
import com.example.ui.navigation.NavTab
import com.example.ui.navigation.PlayerRoute
import com.example.ui.navigation.SearchRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.TvSeriesRoute
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.GenresScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite
import com.example.ui.theme.OnStreamTheme
import com.example.ui.theme.calculateAdaptiveLayout
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

private val SidebarBackdropScrim = Brush.horizontalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.80f),
    0.34f to OnStreamBg.copy(alpha = 0.46f),
    0.68f to OnStreamBg.copy(alpha = 0.14f),
    1.0f to Color.Transparent
)

private fun topLevelOrder(destination: NavDestination?): Int? = when {
    destination == null -> null
    destination.hasRoute<HomeRoute>() -> NavTab.HOME.ordinal
    destination.hasRoute<SearchRoute>() -> NavTab.SEARCH.ordinal
    destination.hasRoute<MoviesRoute>() -> NavTab.MOVIES.ordinal
    destination.hasRoute<TvSeriesRoute>() -> NavTab.TV_SERIES.ordinal
    destination.hasRoute<GenresRoute>() -> NavTab.GENRES.ordinal
    destination.hasRoute<MyListRoute>() -> NavTab.MY_LIST.ordinal
    destination.hasRoute<SettingsRoute>() -> NavTab.SETTINGS.ordinal
    else -> null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        hideSystemNavigationBar()
        setContent {
            OnStreamTheme {
                OnStreamApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemNavigationBar()
        }
    }

    private fun hideSystemNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}

@Composable
fun OnStreamApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val playerStreamState by viewModel.playerStreamState.collectAsStateWithLifecycle()
    val subtitleState by viewModel.subtitleState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    var showSplash by remember { mutableStateOf(true) }
    var showFullScreenNav by remember { mutableStateOf(false) }
    var showExitScreen by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var isSidebarExpanded by remember { mutableStateOf(false) }
    var contentFocusTick by remember { mutableIntStateOf(0) }
    var pendingTabFocusTick by remember { mutableIntStateOf(0) }
    val contentFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val activity = LocalContext.current as? Activity
    LaunchedEffect(Unit) {
        delay(if (uiState.lowSpecMode) 300L else 750L)
        showSplash = false
    }

    LaunchedEffect(contentFocusTick) {
        if (contentFocusTick > 0) {
            // Try direct handover first (no clearFocus gap) so the sidebar collapses smoothly.
            val requestSucceeded = runCatching { contentFocusRequester.requestFocus() }.isSuccess
            withFrameNanos { }
            if (!requestSucceeded || isSidebarExpanded) {
                runCatching { focusManager.moveFocus(FocusDirection.Right) }
                withFrameNanos { }
                // Guarantee collapse on loading/empty screens where content has no focusable child yet.
                if (isSidebarExpanded) {
                    runCatching { focusManager.clearFocus() }
                }
            }
        }
    }

    LaunchedEffect(isExiting) {
        if (isExiting) {
            delay(220L)
            activity?.let { act ->
                act.finish()
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    act.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                } else {
                    act.overridePendingTransition(0, 0)
                }
            }
        }
    }

    val selectedTab = when {
        currentDestination?.hasRoute<SearchRoute>() == true -> NavTab.SEARCH
        currentDestination?.hasRoute<MoviesRoute>() == true -> NavTab.MOVIES
        currentDestination?.hasRoute<TvSeriesRoute>() == true -> NavTab.TV_SERIES
        currentDestination?.hasRoute<GenresRoute>() == true -> NavTab.GENRES
        currentDestination?.hasRoute<MyListRoute>() == true -> NavTab.MY_LIST
        currentDestination?.hasRoute<SettingsRoute>() == true -> NavTab.SETTINGS
        else -> NavTab.HOME
    }

    val isTopLevelScreen = currentDestination?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<SearchRoute>() ||
            dest.hasRoute<MoviesRoute>() ||
            dest.hasRoute<TvSeriesRoute>() ||
            dest.hasRoute<GenresRoute>() ||
            dest.hasRoute<MyListRoute>() ||
            dest.hasRoute<SettingsRoute>()
    } ?: true

    LaunchedEffect(pendingTabFocusTick) {
        if (pendingTabFocusTick > 0) {
            // Collapse rail once immediately, wait past the 130ms exit transition so the old
            // destination cannot drop focus back onto the sidebar, then focus the new screen.
            runCatching { focusManager.clearFocus() }
            delay(190L)
            if (!isSidebarExpanded && isTopLevelScreen) {
                runCatching { contentFocusRequester.requestFocus() }
            }
        }
    }

    val navigateToTab: (NavTab) -> Unit = { tab ->
        val route: Any = when (tab) {
            NavTab.HOME -> HomeRoute
            NavTab.SEARCH -> SearchRoute
            NavTab.MOVIES -> MoviesRoute
            NavTab.TV_SERIES -> TvSeriesRoute
            NavTab.GENRES -> GenresRoute
            NavTab.MY_LIST -> MyListRoute
            NavTab.SETTINGS -> SettingsRoute
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isOnHomeScreen = currentDestination?.hasRoute<HomeRoute>() == true || currentDestination == null

    BackHandler(enabled = !showSplash && !showFullScreenNav && !isSidebarExpanded && !showExitScreen && isOnHomeScreen) {
        showExitScreen = true
    }

    BackHandler(enabled = showExitScreen && !isExiting) {
        isExiting = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OnStreamBg)
            .onPreviewKeyEvent { keyEvent ->
                if (
                    keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MENU &&
                    isTopLevelScreen &&
                    !showSplash
                ) {
                    showFullScreenNav = !showFullScreenNav
                    true
                } else {
                    false
                }
            }
    ) {
        val adaptiveLayout = remember(maxWidth, maxHeight) {
            calculateAdaptiveLayout(maxWidth = maxWidth, maxHeight = maxHeight)
        }
        val isCompact = adaptiveLayout.isCompactWidth

        CompositionLocalProvider(LocalAdaptiveLayout provides adaptiveLayout) {
        Scaffold(
            containerColor = OnStreamBg,
            bottomBar = {
                if (isCompact && isTopLevelScreen) {
                    OnStreamBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = navigateToTab
                    )
                }
            }
        ) { innerPadding ->
            val showSideRail = !isCompact && isTopLevelScreen

            LaunchedEffect(showSideRail) {
                if (!showSideRail) {
                    isSidebarExpanded = false
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (isCompact && isTopLevelScreen) innerPadding.calculateBottomPadding() else 0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(contentFocusRequester)
                        .focusGroup()
                ) {
                    val lowSpec = uiState.lowSpecMode
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = {
                            if (lowSpec) {
                                fadeIn(animationSpec = tween(120))
                            } else {
                                val fromOrder = topLevelOrder(initialState.destination)
                                val toOrder = topLevelOrder(targetState.destination)
                                when {
                                    targetState.destination.hasRoute<PlayerRoute>() ->
                                        fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing))
                                    targetState.destination.hasRoute<DetailRoute>() ->
                                        fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                            slideInVertically(
                                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                                initialOffsetY = { (it * 0.03f).toInt() }
                                            )
                                    fromOrder != null && toOrder != null && fromOrder != toOrder -> {
                                        val dir = if (toOrder > fromOrder) 1 else -1
                                        fadeIn(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                                            slideInVertically(
                                                animationSpec = tween(160, easing = FastOutSlowInEasing),
                                                initialOffsetY = { (it * 0.025f * dir).toInt() }
                                            )
                                    }
                                    else ->
                                        fadeIn(animationSpec = tween(160, easing = FastOutSlowInEasing))
                                }
                            }
                        },
                        exitTransition = {
                            if (lowSpec) {
                                fadeOut(animationSpec = tween(100))
                            } else {
                                fadeOut(animationSpec = tween(130, easing = FastOutSlowInEasing))
                            }
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(if (lowSpec) 120 else 160, easing = FastOutSlowInEasing))
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(if (lowSpec) 100 else 130, easing = FastOutSlowInEasing))
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                featuredHero = uiState.featuredHero,
                                continueWatching = uiState.continueWatching,
                                rails = uiState.rails,
                                myListIds = uiState.myListIds,
                                isCompact = isCompact,
                                isSyncingCatalogs = uiState.isSyncingCatalogs,
                                syncStatusMessage = uiState.syncStatusMessage,
                                onWatchNow = { media ->
                                    navController.navigate(
                                        PlayerRoute(
                                            mediaId = media.id,
                                            streamUrl = media.directStreamUrl,
                                            streamLabel = if (!media.directStreamUrl.isNullOrBlank()) media.sourceLabel else null
                                        )
                                    )
                                },
                                onResumeContinueWatching = { item ->
                                    navController.navigate(
                                        PlayerRoute(
                                            mediaId = item.mediaId,
                                            episodeId = item.episodeId,
                                            episodeTitle = item.episodeTitle
                                        )
                                    )
                                },
                                onRemoveContinueWatching = viewModel::removeFromContinueWatching,
                                onClearContinueWatching = viewModel::clearContinueWatching,
                                onToggleMyList = { media ->
                                    viewModel.toggleMyList(media.id)
                                },
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                },
                                onCardFocused = { media ->
                                    viewModel.setFeaturedHero(media)
                                },
                                onOpenMyList = {
                                    navController.navigate(MyListRoute)
                                },
                                onSyncCatalogs = viewModel::syncCatalogs,
                                onOpenSettings = { navigateToTab(NavTab.SETTINGS) }
                            )
                        }

                        composable<SearchRoute> {
                            SearchScreen(
                                query = uiState.searchQuery,
                                selectedGenre = uiState.searchSelectedGenre,
                                genres = uiState.genres,
                                results = uiState.searchResults,
                                isCompact = isCompact,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSelectGenre = viewModel::selectSearchGenre,
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                }
                            )
                        }

                        composable<MoviesRoute> {
                            CatalogScreen(
                                title = stringResource(id = R.string.tab_movies),
                                items = uiState.movies,
                                genres = uiState.genres,
                                selectedGenre = uiState.selectedMoviesGenre,
                                myListIds = uiState.myListIds,
                                isCompact = isCompact,
                                onSelectGenre = viewModel::selectMoviesGenre,
                                onWatchNow = { media ->
                                    navController.navigate(PlayerRoute(mediaId = media.id))
                                },
                                onToggleMyList = { media ->
                                    viewModel.toggleMyList(media.id)
                                },
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                }
                            )
                        }

                        composable<TvSeriesRoute> {
                            CatalogScreen(
                                title = stringResource(id = R.string.tab_tv_series),
                                items = uiState.tvSeries,
                                genres = uiState.genres,
                                selectedGenre = uiState.selectedSeriesGenre,
                                myListIds = uiState.myListIds,
                                isCompact = isCompact,
                                onSelectGenre = viewModel::selectSeriesGenre,
                                onWatchNow = { media ->
                                    navController.navigate(PlayerRoute(mediaId = media.id))
                                },
                                onToggleMyList = { media ->
                                    viewModel.toggleMyList(media.id)
                                },
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                }
                            )
                        }

                        composable<GenresRoute> {
                            GenresScreen(
                                genres = uiState.genres,
                                selectedGenre = uiState.selectedExploreGenre,
                                allMedia = uiState.allMedia,
                                isCompact = isCompact,
                                onSelectGenre = viewModel::selectExploreGenre,
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                }
                            )
                        }

                        composable<MyListRoute> {
                            MyListScreen(
                                items = uiState.myListItems,
                                isCompact = isCompact,
                                showBackButton = isCompact,
                                onBack = { navController.popBackStack() },
                                onOpenDetails = { media ->
                                    navController.navigate(DetailRoute(mediaId = media.id))
                                }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                isCompact = isCompact,
                                isTmdbConfigured = uiState.isTmdbConfigured,
                                isSyncing = uiState.isSyncingCatalogs,
                                syncStatusMessage = uiState.syncStatusMessage,
                                catalogCount = uiState.allMedia.size,
                                streamLanguage = uiState.streamLanguage,
                                vixsrcBaseUrl = uiState.vixsrcBaseUrl,
                                streamFlixState = uiState.streamFlixState,
                                onSelectStreamLanguage = viewModel::setStreamLanguage,
                                onSaveVixsrcBaseUrl = viewModel::updateVixsrcBaseUrl,
                                onSaveRemoteServerUrl = viewModel::updateStreamFlixBaseUrl,
                                onToggleRemoteServer = viewModel::toggleStreamFlixEnabled,
                                onTestRemoteServer = viewModel::checkStreamFlixHealth,
                                onSyncTmdb = viewModel::syncCatalogs
                            )
                        }

                        composable<DetailRoute> { entry ->
                            val route = entry.toRoute<DetailRoute>()
                            LaunchedEffect(route.mediaId) {
                                viewModel.loadDetailsAndStreams(route.mediaId)
                            }
                            val activeDetail = detailState?.takeIf { it.media.id == route.mediaId }
                            val media = activeDetail?.media
                                ?: viewModel.getMediaById(route.mediaId)
                                ?: viewModel.placeholderMedia(route.mediaId)
                            val savedProgress = uiState.continueWatching.firstOrNull { it.mediaId == media.id }
                            DetailScreen(
                                media = media,
                                isInMyList = uiState.myListIds.contains(media.id),
                                isCompact = isCompact,
                                isLoadingMeta = activeDetail?.isLoadingMeta ?: false,
                                isLoadingStreams = activeDetail?.isLoadingStreams ?: false,
                                lowSpecMode = uiState.lowSpecMode,
                                streams = activeDetail?.streams ?: emptyList(),
                                selectedEpisodeId = activeDetail?.selectedEpisodeId,
                                selectedEpisodeLabel = activeDetail?.selectedEpisodeLabel,
                                continueWatchingItem = savedProgress,
                                onBack = { navController.popBackStack() },
                                onPlay = { episodeId, episodeTitle, streamUrl, streamLabel ->
                                    navController.navigate(
                                        PlayerRoute(
                                            mediaId = media.id,
                                            episodeId = episodeId,
                                            episodeTitle = episodeTitle,
                                            streamUrl = streamUrl,
                                            streamLabel = streamLabel
                                        )
                                    )
                                },
                                onSelectSeason = { seasonNum ->
                                    viewModel.loadSeasonEpisodes(media, seasonNum)
                                },
                                onSelectEpisode = { episodeId, episodeLabel ->
                                    viewModel.loadEpisodeStreams(media, episodeId, episodeLabel)
                                },
                                onToggleMyList = {
                                    viewModel.toggleMyList(media.id)
                                },
                                onRemoveContinueWatching = {
                                    viewModel.removeFromContinueWatching(media.id)
                                }
                            )
                        }

                        composable<PlayerRoute> { entry ->
                            val route = entry.toRoute<PlayerRoute>()
                            LaunchedEffect(route.mediaId, route.episodeId) {
                                viewModel.loadPlayerStreams(route.mediaId, route.episodeId)
                            }
                            val media = detailState?.takeIf { it.media.id == route.mediaId }?.media
                                ?: viewModel.getMediaById(route.mediaId)
                                ?: viewModel.placeholderMedia(route.mediaId)
                            LaunchedEffect(media.id, route.episodeId) {
                                viewModel.prepareSubtitlesForMedia(media, route.episodeId)
                            }
                            val activePlayerStreams = playerStreamState.takeIf {
                                it.mediaId == route.mediaId && (route.episodeId == null || it.episodeId == route.episodeId)
                            }
                            val fallbackDetailStreams = detailState?.takeIf {
                                it.media.id == route.mediaId && (route.episodeId == null || it.selectedEpisodeId == route.episodeId)
                            }
                            val resolvedStreams = activePlayerStreams?.streams
                                ?: fallbackDetailStreams?.streams
                                ?: emptyList()
                            val isStreamsLoading = activePlayerStreams?.isLoading
                                ?: fallbackDetailStreams?.isLoadingStreams
                                ?: true
                            val activeSubState = if (subtitleState.mediaId == media.id && subtitleState.episodeId == route.episodeId) {
                                subtitleState
                            } else {
                                subtitleState.copy(activeSubtitle = null, results = emptyList())
                            }
                            val initialResumeMs = remember(route.mediaId, route.episodeId) {
                                viewModel.getResumePositionMs(route.mediaId, route.episodeId)
                            }
                            PlayerScreen(
                                media = media,
                                episodeTitle = route.episodeTitle,
                                streamUrl = route.streamUrl,
                                streamLabel = route.streamLabel,
                                streams = resolvedStreams,
                                isLoadingStreams = isStreamsLoading,
                                preferredAudioLanguage = uiState.streamLanguage,
                                lowSpecMode = uiState.lowSpecMode,
                                initialPositionMs = initialResumeMs,
                                subtitleState = activeSubState,
                                onSaveProgress = { posMs, durMs ->
                                    viewModel.saveWatchProgress(
                                        media = media,
                                        episodeId = route.episodeId,
                                        episodeTitle = route.episodeTitle,
                                        positionMs = posMs,
                                        durationMs = durMs
                                    )
                                },
                                onSearchSubtitles = { lang, forceRefresh ->
                                    viewModel.searchSubtitles(media, route.episodeId, lang, forceRefresh)
                                },
                                onSelectSubtitle = { item, onReady ->
                                    viewModel.selectSubtitle(item, onReady)
                                },
                                onDisableSubtitles = viewModel::clearActiveSubtitle,
                                onRefreshStreams = {
                                    viewModel.loadPlayerStreams(
                                        mediaId = route.mediaId,
                                        episodeId = route.episodeId,
                                        forceRefresh = true
                                    )
                                },
                                onOpenSettings = { navigateToTab(NavTab.SETTINGS) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSideRail && isSidebarExpanded,
                    enter = fadeIn(animationSpec = tween(160)),
                    exit = fadeOut(animationSpec = tween(140)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SidebarBackdropScrim)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    contentFocusTick++
                                }
                            }
                    )
                }

                if (showSideRail) {
                    OnStreamSidebar(
                        selectedTab = selectedTab,
                        onSelectTab = { tab ->
                            if (tab == selectedTab) {
                                contentFocusTick++
                            } else {
                                navigateToTab(tab)
                                pendingTabFocusTick++
                            }
                        },
                        onOpenFullMenu = { showFullScreenNav = true },
                        onExpandedChange = { isSidebarExpanded = it },
                        onFocusContent = { contentFocusTick++ },
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showFullScreenNav && !showSplash,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            FullScreenNavigationOverlay(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    showFullScreenNav = false
                    navigateToTab(tab)
                },
                onDismiss = { showFullScreenNav = false }
            )
        }

        AnimatedVisibility(
            visible = showExitScreen && !showSplash,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            SilentExitOverlay(
                isExiting = isExiting,
                onStay = { if (!isExiting) showExitScreen = false },
                onConfirmExit = { isExiting = true }
            )
        }

        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            SplashOverlay()
        }
        }
    }
}

@Composable
private fun SilentExitOverlay(
    isExiting: Boolean,
    onStay: () -> Unit,
    onConfirmExit: () -> Unit
) {
    val stayFocusRequester = remember { FocusRequester() }
    var stayFocused by remember { mutableStateOf(false) }
    var exitFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { stayFocusRequester.requestFocus() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(OnStreamBg.copy(alpha = if (isExiting) 1f else 0.96f))
            .pointerInput(isExiting) {
                detectTapGestures { if (!isExiting) onStay() }
            }
            .testTag("silent_exit_screen")
    ) {
        if (isExiting) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_logo),
                    contentDescription = stringResource(id = R.string.app_name),
                    alpha = 0.7f,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = stringResource(id = R.string.exit_screen_closing),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnStreamTextGray
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = OnStreamSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, OnStreamStroke),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 24.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { /* Consume taps inside the card */ }
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 28.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_logo),
                        contentDescription = stringResource(id = R.string.app_name),
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = stringResource(
                            id = R.string.exit_screen_title,
                            stringResource(id = R.string.app_name)
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = OnStreamTextWhite,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(id = R.string.exit_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnStreamTextGray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onStay,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (stayFocused) 2.dp else 1.dp,
                                color = if (stayFocused) OnStreamAccent else OnStreamStroke
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (stayFocused) OnStreamAccent else OnStreamTextWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .focusRequester(stayFocusRequester)
                                .onFocusChanged { stayFocused = it.isFocused }
                                .testTag("exit_stay_button")
                        ) {
                            Text(
                                text = stringResource(id = R.string.exit_screen_stay),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Button(
                            onClick = onConfirmExit,
                            shape = RoundedCornerShape(12.dp),
                            border = if (exitFocused) BorderStroke(2.dp, Color.White) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OnStreamAccent,
                                contentColor = OnStreamBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .onFocusChanged { exitFocused = it.isFocused }
                                .testTag("exit_confirm_button")
                        ) {
                            Text(
                                text = stringResource(id = R.string.exit_screen_confirm),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashOverlay() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(OnStreamBg)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_background_splash),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.25f,
            modifier = Modifier.fillMaxSize()
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.ic_logo),
                contentDescription = stringResource(id = R.string.app_name),
                modifier = Modifier.size(88.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = OnStreamTextWhite
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "TMDB • VIXSRC",
                style = MaterialTheme.typography.labelSmall,
                color = OnStreamAccent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "HD Streaming Experience",
                style = MaterialTheme.typography.bodyMedium,
                color = OnStreamTextGray
            )
        }
    }
}
