package com.example

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Choreographer
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AnimeItem
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.ui.MainViewModel
import com.example.ui.components.AppLogoView
import com.example.ui.components.DeveloperPerfOverlay
import com.example.ui.components.GradientButton
import com.example.ui.components.PerfCheckReportDialog
import com.example.ui.components.PerfMetricsTracker
import com.example.ui.components.PerfStepResult
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AnimeDetailScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoryGridScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchHistoryScreen
import com.example.ui.theme.AnimeGalaxyTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MidnightBgElevated
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class MainTab {
    HOME, MY_LIST, DOWNLOADS, PROFILE
}

private sealed interface AppScreen {
    data class Tabs(val tab: MainTab) : AppScreen
    data class CategoryGrid(val title: String, val categoryId: String?, val genreFilter: String? = null) : AppScreen
    data class AnimeDetail(val animeId: String) : AppScreen
    data class Player(
        val anime: AnimeItem,
        val episode: Episode,
        val resumeSec: Long
    ) : AppScreen
    data class Auth(val initialTab: Int) : AppScreen
    data object WatchHistory : AppScreen
    data object AdminPanel : AppScreen
}

private fun safeResumeSeconds(historyItem: com.example.model.WatchHistoryItem?): Long {
    if (historyItem == null) return 0L
    val progress = historyItem.progressSec.coerceAtLeast(0L)
    val duration = historyItem.durationSec
    return if (duration > 0L && progress >= duration - 5L) 0L else progress
}

private fun screenLabel(screen: AppScreen): String = when (screen) {
    is AppScreen.Tabs -> screen.tab.name
    is AppScreen.CategoryGrid -> "CATEGORY_GRID"
    is AppScreen.AnimeDetail -> "ANIME_DETAIL"
    is AppScreen.Player -> "PLAYER"
    is AppScreen.Auth -> "AUTH"
    AppScreen.WatchHistory -> "HISTORY"
    AppScreen.AdminPanel -> "ADMIN"
}

private suspend fun measurePerfWindow(
    actionName: String,
    durationMs: Long = 950L,
    stepAction: suspend () -> Unit = {}
): PerfStepResult {
    val tracker = PerfMetricsTracker()
    var lastNs = 0L
    val fpsSamples = mutableListOf<Int>()
    var framesInInterval = 0
    var intervalStartNs = 0L

    val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (lastNs > 0L) {
                tracker.recordFrameDeltaMs((frameTimeNanos - lastNs) / 1_000_000f)
            }
            lastNs = frameTimeNanos
            if (intervalStartNs == 0L) intervalStartNs = frameTimeNanos
            framesInInterval++
            val elapsed = frameTimeNanos - intervalStartNs
            if (elapsed >= 250_000_000L) {
                fpsSamples.add(PerfMetricsTracker.computeFps(framesInInterval, elapsed))
                framesInInterval = 0
                intervalStartNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    Choreographer.getInstance().postFrameCallback(callback)
    return try {
        stepAction()
        delay(durationMs)
        val minFps = (fpsSamples.minOrNull() ?: 60).coerceIn(1, 144)
        val avgFps = if (fpsSamples.isEmpty()) 60 else fpsSamples.average().roundToInt().coerceIn(1, 144)
        PerfStepResult(
            actionName = actionName,
            minFps = minFps,
            avgFps = avgFps,
            maxFrameMs = tracker.maxFrameMs,
            longTaskCount = tracker.longTaskCount
        )
    } finally {
        Choreographer.getInstance().removeFrameCallback(callback)
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val isInPipModeState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (thread.id != mainLooper.thread.id && throwable !is Error) {
                viewModel.reportFatalError(throwable)
            } else {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }

        val isLowEnd = viewModel.deviceCapability.isLowEndDevice
        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .allowRgb565(true)
                .crossfade(false)
                .respectCacheHeaders(false)
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(if (isLowEnd) 0.08 else 0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(applicationContext.cacheDir.resolve("image_cache"))
                        .maxSizeBytes(if (isLowEnd) 25L * 1024 * 1024 else 75L * 1024 * 1024)
                        .build()
                }
                .build()
        }
        setContent {
            val isInPip by isInPipModeState
            AnimeGalaxyTheme {
                AnimeGalaxyRoot(
                    viewModel = viewModel,
                    isInPipMode = isInPip
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { Coil.imageLoader(applicationContext).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Coil.imageLoader(applicationContext).memoryCache?.clear() }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        }
        isInPipModeState.value = isInPictureInPictureMode
    }
}

@Composable
private fun AnimeGalaxyRoot(
    viewModel: MainViewModel,
    isInPipMode: Boolean
) {
    val splashFinished by viewModel.splashFinished.collectAsStateWithLifecycle()
    val strings by viewModel.strings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val myListIds by viewModel.myListIds.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val downloadedEpisodes by viewModel.downloadedEpisodes.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val isInitialLoading by viewModel.isInitialCatalogLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val selectedAnimeEpisodes by viewModel.selectedAnimeEpisodes.collectAsStateWithLifecycle()
    val fatalErrorMessage by viewModel.fatalErrorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val backStack = remember { mutableStateListOf<AppScreen>(AppScreen.Tabs(MainTab.HOME)) }
    val visitedTabs = remember { mutableStateListOf(MainTab.HOME) }
    val homeListState = rememberLazyListState()
    val categoryGridState = rememberLazyGridState()
    val myListGridState = rememberLazyGridState()
    val saveableStateHolder = rememberSaveableStateHolder()
    var showLoginPromptDialog by remember { mutableStateOf(false) }

    // Developer Mode FPS & automated performance walkthrough state
    val screenRenderCounts = remember { mutableMapOf<String, Int>() }
    var perfCheckTrigger by remember { mutableIntStateOf(0) }
    var isPerfCheckRunning by remember { mutableStateOf(false) }
    var perfCheckStepLabel by remember { mutableStateOf<String?>(null) }
    var perfCheckResults by remember { mutableStateOf<List<PerfStepResult>?>(null) }

    // Pending resume from Watch History / Continue Watching
    var pendingResumeHistory by remember { mutableStateOf<com.example.model.WatchHistoryItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.browserFallbackEvents.collect { url ->
            viewModel.downloadManager.openInBrowser(url)
        }
    }

    // Automatically switch to Downloads restricted view when offline
    LaunchedEffect(splashFinished, networkStatus.isOnline) {
        if (splashFinished && !networkStatus.isOnline) {
            val top = backStack.lastOrNull()
            if (top !is AppScreen.Player && top != AppScreen.Tabs(MainTab.DOWNLOADS)) {
                backStack.clear()
                backStack.add(AppScreen.Tabs(MainTab.DOWNLOADS))
                if (!visitedTabs.contains(MainTab.DOWNLOADS)) visitedTabs.add(MainTab.DOWNLOADS)
            }
        }
    }

    // Resolve Continue Watching / Watch History tap once episodes load
    LaunchedEffect(pendingResumeHistory, selectedAnimeEpisodes, animeList) {
        val target = pendingResumeHistory ?: return@LaunchedEffect
        val anime = animeList.firstOrNull { it.id == target.animeId } ?: return@LaunchedEffect
        val eps = selectedAnimeEpisodes[target.seasonId]
            ?: selectedAnimeEpisodes.values.flatten()
        val ep = eps.firstOrNull { it.id == target.episodeId } ?: return@LaunchedEffect
        pendingResumeHistory = null
        backStack.add(
            AppScreen.Player(
                anime = anime,
                episode = ep,
                resumeSec = safeResumeSeconds(target)
            )
        )
    }

    // Automated Performance Check walkthrough
    LaunchedEffect(perfCheckTrigger) {
        if (perfCheckTrigger <= 0) return@LaunchedEffect
        isPerfCheckRunning = true
        val results = mutableListOf<PerfStepResult>()
        val originalStack = backStack.toList()
        try {
            perfCheckStepLabel = "1/5 Home scroll"
            backStack.clear()
            backStack.add(AppScreen.Tabs(MainTab.HOME))
            delay(250L)
            results += measurePerfWindow("Home Feed Scroll", durationMs = 700L) {
                val targetIndex = (animeList.size.coerceAtMost(4) + 1).coerceAtLeast(1)
                runCatching { homeListState.animateScrollToItem(targetIndex) }
                delay(250L)
                runCatching { homeListState.animateScrollToItem(0) }
            }

            perfCheckStepLabel = "2/5 Tabs switch"
            results += measurePerfWindow("Bottom Tabs Switch", durationMs = 300L) {
                listOf(MainTab.MY_LIST, MainTab.DOWNLOADS, MainTab.PROFILE, MainTab.HOME).forEach { tab ->
                    if (!visitedTabs.contains(tab)) visitedTabs.add(tab)
                    backStack.clear()
                    backStack.add(AppScreen.Tabs(tab))
                    delay(220L)
                }
            }

            perfCheckStepLabel = "3/5 Category grid"
            backStack.add(AppScreen.CategoryGrid(strings.trendingTopRated, "__trending__"))
            delay(250L)
            results += measurePerfWindow("Category Grid Scroll", durationMs = 500L) {
                runCatching { categoryGridState.animateScrollToItem(4) }
                delay(200L)
                runCatching { categoryGridState.animateScrollToItem(0) }
            }

            val sampleAnime = animeList.firstOrNull()
            if (sampleAnime != null) {
                perfCheckStepLabel = "4/5 Anime detail"
                viewModel.selectAnimeForDetail(sampleAnime.id)
                backStack.add(AppScreen.AnimeDetail(sampleAnime.id))
                results += measurePerfWindow("Anime Detail Page", durationMs = 850L)
            }

            perfCheckStepLabel = "5/5 Auth & Petals"
            backStack.add(AppScreen.Auth(0))
            results += measurePerfWindow("Auth Screen + Petals", durationMs = 900L)
        } finally {
            backStack.clear()
            if (originalStack.isNotEmpty()) {
                backStack.addAll(originalStack)
            } else {
                backStack.add(AppScreen.Tabs(MainTab.PROFILE))
            }
            perfCheckStepLabel = null
            isPerfCheckRunning = false
            perfCheckResults = results
        }
    }

    if (fatalErrorMessage != null) {
        AppErrorFallbackScreen(
            title = strings.appFailedTitle,
            subtitle = strings.appFailedSubtitle,
            reloadLabel = strings.reloadApp,
            clearCacheLabel = strings.clearCache,
            onReload = {
                viewModel.clearFatalError()
                backStack.clear()
                backStack.add(AppScreen.Tabs(MainTab.HOME))
            },
            onClearCacheAndReload = {
                viewModel.clearAppCache()
                viewModel.clearFatalError()
                backStack.clear()
                backStack.add(AppScreen.Tabs(MainTab.HOME))
            }
        )
        return
    }

    val adaptivePetalCount = if (viewModel.deviceCapability.isLowEndDevice) 14 else 22

    Crossfade(
        targetState = splashFinished,
        animationSpec = tween(220),
        label = "splash_crossfade"
    ) { ready ->
        if (!ready) {
            SplashScreen(
                tagline = strings.tagline,
                petalCount = adaptivePetalCount
            )
        } else {
            val currentScreen = backStack.lastOrNull() ?: AppScreen.Tabs(MainTab.HOME)
            val currentScreenName = screenLabel(currentScreen)
            SideEffect {
                screenRenderCounts[currentScreenName] = (screenRenderCounts[currentScreenName] ?: 0) + 1
            }

            val showNavChrome = currentScreen is AppScreen.Tabs && !isInPipMode

            fun popScreen() {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                } else {
                    backStack[0] = AppScreen.Tabs(MainTab.HOME)
                }
            }

            fun navigateToTab(tab: MainTab) {
                if (!visitedTabs.contains(tab)) {
                    visitedTabs.add(tab)
                }
                backStack.clear()
                backStack.add(AppScreen.Tabs(tab))
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightBg)
            ) {
                val isWideScreen = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MidnightBg,
                    contentWindowInsets = if (currentScreen is AppScreen.Player) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = GalaxySurface,
                                contentColor = StarlightWhite,
                                actionColor = SakuraPink
                            )
                        }
                    },
                    bottomBar = {
                        if (showNavChrome && !isWideScreen) {
                            GalaxyBottomBar(
                                activeTab = (currentScreen as AppScreen.Tabs).tab,
                                isOnline = networkStatus.isOnline,
                                labels = listOf(
                                    strings.navHome,
                                    strings.navMyList,
                                    strings.navDownloads,
                                    strings.navProfile
                                ),
                                onSelectTab = ::navigateToTab
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showNavChrome && isWideScreen) {
                            GalaxyNavigationRail(
                                activeTab = (currentScreen as AppScreen.Tabs).tab,
                                isOnline = networkStatus.isOnline,
                                labels = listOf(
                                    strings.navHome,
                                    strings.navMyList,
                                    strings.navDownloads,
                                    strings.navProfile
                                ),
                                onSelectTab = ::navigateToTab
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val isPlayerActive = currentScreen is AppScreen.Player
                            val contentModifier = if (isPlayerActive) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 900.dp)
                            }

                            Box(modifier = contentModifier) {
                                // Smooth compositor fade+slide transitions for Tabs vs pushed screens,
                                // while VideoPlayerScreen renders un-clipped above to avoid SurfaceView flicker.
                                val nonPlayerScreen = if (currentScreen is AppScreen.Player) {
                                    backStack.lastOrNull { it !is AppScreen.Player } ?: AppScreen.Tabs(MainTab.HOME)
                                } else {
                                    currentScreen
                                }

                                val screenIndex = backStack.indexOf(nonPlayerScreen).coerceAtLeast(0)
                                val transitionKey = "screen_${screenIndex}_" + when (nonPlayerScreen) {
                                    is AppScreen.Tabs -> "tabs_${nonPlayerScreen.tab.name}"
                                    is AppScreen.CategoryGrid -> "cat_${nonPlayerScreen.title}_${nonPlayerScreen.categoryId}_${nonPlayerScreen.genreFilter}"
                                    is AppScreen.AnimeDetail -> "detail_${nonPlayerScreen.animeId}"
                                    is AppScreen.Auth -> "auth_${nonPlayerScreen.initialTab}"
                                    AppScreen.WatchHistory -> "history"
                                    AppScreen.AdminPanel -> "admin"
                                    is AppScreen.Player -> "tabs"
                                }

                                AnimatedContent(
                                    targetState = nonPlayerScreen,
                                    contentKey = { screen ->
                                        val idx = backStack.indexOf(screen).coerceAtLeast(0)
                                        "screen_${idx}_" + when (screen) {
                                            is AppScreen.Tabs -> "tabs_${screen.tab.name}"
                                            is AppScreen.CategoryGrid -> "cat_${screen.title}_${screen.categoryId}_${screen.genreFilter}"
                                            is AppScreen.AnimeDetail -> "detail_${screen.animeId}"
                                            is AppScreen.Auth -> "auth_${screen.initialTab}"
                                            AppScreen.WatchHistory -> "history"
                                            AppScreen.AdminPanel -> "admin"
                                            is AppScreen.Player -> "tabs"
                                        }
                                    },
                                    transitionSpec = {
                                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 16 })
                                            .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 24 })
                                    },
                                    label = "screen_transition"
                                ) { targetNonPlayer ->
                                    when (targetNonPlayer) {
                                        is AppScreen.Tabs -> {
                                            val tab = targetNonPlayer.tab
                                            val isActiveTab = !isPlayerActive
                                            saveableStateHolder.SaveableStateProvider(key = "tab_${tab.name}") {
                                                when (tab) {
                                                    MainTab.HOME -> HomeScreen(
                                                        strings = strings,
                                                        currentUser = currentUser,
                                                        banners = banners,
                                                        categories = categories,
                                                        animeList = animeList,
                                                        watchHistory = watchHistory,
                                                        recentSearches = recentSearches,
                                                        networkStatus = networkStatus,
                                                        isInitialLoading = isInitialLoading,
                                                        isRefreshing = isRefreshing,
                                                        isTabActive = isActiveTab,
                                                        homeListState = homeListState,
                                                        searchResultsProvider = viewModel::searchAnime,
                                                        onRefresh = viewModel::refreshFeed,
                                                        onPrefetchAnime = viewModel::prefetchAnimeEpisodes,
                                                        onRecordSearch = viewModel::recordRecentSearch,
                                                        onClearRecentSearches = viewModel::clearRecentSearches,
                                                        onOpenAnime = { animeId ->
                                                            viewModel.selectAnimeForDetail(animeId)
                                                            viewModel.prefetchAnimeEpisodes(animeId)
                                                            backStack.add(AppScreen.AnimeDetail(animeId))
                                                        },
                                                        onResumeEpisode = { historyItem ->
                                                            viewModel.selectAnimeForDetail(historyItem.animeId)
                                                            pendingResumeHistory = historyItem
                                                        },
                                                        onOpenCategoryGrid = { title, catId ->
                                                            backStack.add(AppScreen.CategoryGrid(title, catId))
                                                        },
                                                        onOpenLogin = {
                                                            backStack.add(AppScreen.Auth(0))
                                                        },
                                                        onOpenDownloads = {
                                                            navigateToTab(MainTab.DOWNLOADS)
                                                        }
                                                    )

                                                    MainTab.MY_LIST -> MyListScreen(
                                                        currentUser = currentUser,
                                                        myListAnime = animeList.filter { myListIds.contains(it.id) },
                                                        strings = strings,
                                                        gridState = myListGridState,
                                                        onOpenLogin = { backStack.add(AppScreen.Auth(0)) },
                                                        onOpenAnime = { animeId ->
                                                            viewModel.selectAnimeForDetail(animeId)
                                                            viewModel.prefetchAnimeEpisodes(animeId)
                                                            backStack.add(AppScreen.AnimeDetail(animeId))
                                                        }
                                                    )

                                                    MainTab.DOWNLOADS -> DownloadsScreen(
                                                        downloadedEpisodes = downloadedEpisodes,
                                                        activeDownloads = activeDownloads,
                                                        networkStatus = networkStatus,
                                                        strings = strings,
                                                        onPlayOffline = { dl ->
                                                            val dummyAnime = animeList.firstOrNull { it.id == dl.animeId }
                                                                ?: AnimeItem(id = dl.animeId, title = dl.animeTitle, posterUrl = dl.posterUrl)
                                                            val offlineEp = Episode(
                                                                id = dl.episodeId,
                                                                animeId = dl.animeId,
                                                                seasonId = dl.seasonId,
                                                                title = dl.episodeTitle,
                                                                thumbnailUrl = dl.thumbnailUrl,
                                                                sources = listOf(VideoSource(dl.quality, dl.filePath, "direct"))
                                                            )
                                                            backStack.add(
                                                                AppScreen.Player(
                                                                    anime = dummyAnime,
                                                                    episode = offlineEp,
                                                                    resumeSec = 0L
                                                                )
                                                            )
                                                        },
                                                        onDeleteDownloaded = viewModel::deleteDownloadedEpisode,
                                                        onPauseDownload = viewModel.downloadManager::pauseDownload,
                                                        onResumeDownload = { epId -> viewModel.downloadManager.resumeDownload(epId) },
                                                        onCancelDownload = viewModel.downloadManager::cancelDownload
                                                    )

                                                    MainTab.PROFILE -> ProfileScreen(
                                                        currentUser = currentUser,
                                                        settings = settings,
                                                        strings = strings,
                                                        onOpenLogin = { initialAuthTab -> backStack.add(AppScreen.Auth(initialAuthTab)) },
                                                        onOpenAdminPanel = {
                                                            if (currentUser?.isAdmin == true) {
                                                                backStack.add(AppScreen.AdminPanel)
                                                            }
                                                        },
                                                        onOpenMyList = { navigateToTab(MainTab.MY_LIST) },
                                                        onOpenHistory = { backStack.add(AppScreen.WatchHistory) },
                                                        onOpenDownloads = { navigateToTab(MainTab.DOWNLOADS) },
                                                        onSetLanguage = viewModel::setLanguage,
                                                        onSetAutoDownload = viewModel::setAutoDownload,
                                                        onSetWifiOnly = viewModel::setWifiOnlyDownload,
                                                        onSetMaxStorageMb = viewModel::setMaxStorageMb,
                                                        onSetDeveloperDebugMode = viewModel::setDeveloperDebugMode,
                                                        onRunPerfCheck = { perfCheckTrigger += 1 },
                                                        onShowToast = viewModel::emitToast,
                                                        onClearCache = viewModel::clearAppCache,
                                                        onLogout = {
                                                            viewModel.signOut()
                                                            viewModel.emitToast(strings.logout)
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        is AppScreen.CategoryGrid -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                            val items = remember(
                                                animeList,
                                                targetNonPlayer.genreFilter,
                                                targetNonPlayer.categoryId
                                            ) {
                                                when {
                                                    targetNonPlayer.genreFilter != null -> {
                                                        val key = com.example.model.ContentSanitizer.normalizeGenreKey(targetNonPlayer.genreFilter)
                                                        animeList.filter { a ->
                                                            a.genres.any { com.example.model.ContentSanitizer.normalizeGenreKey(it) == key }
                                                        }
                                                    }
                                                    targetNonPlayer.categoryId == "__trending__" -> animeList.sortedByDescending { it.rating }
                                                    targetNonPlayer.categoryId == "__recent__" -> animeList.sortedByDescending { it.createdAt }
                                                    targetNonPlayer.categoryId == null -> animeList
                                                    else -> animeList.filter { it.categoryIds.contains(targetNonPlayer.categoryId) }
                                                }
                                            }
                                            CategoryGridScreen(
                                                title = targetNonPlayer.title,
                                                items = items,
                                                strings = strings,
                                                gridState = categoryGridState,
                                                onLoadMoreFromNetwork = viewModel::loadMoreAnimeIfAvailable,
                                                onBack = ::popScreen,
                                                onOpenAnime = { animeId ->
                                                    viewModel.selectAnimeForDetail(animeId)
                                                    viewModel.prefetchAnimeEpisodes(animeId)
                                                    backStack.add(AppScreen.AnimeDetail(animeId))
                                                }
                                            )
                                        }

                                        is AppScreen.AnimeDetail -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                            LaunchedEffect(targetNonPlayer.animeId) {
                                                viewModel.selectAnimeForDetail(targetNonPlayer.animeId)
                                            }
                                            val anime = animeList.firstOrNull { it.id == targetNonPlayer.animeId }
                                            AnimeDetailScreen(
                                                anime = anime,
                                                episodesBySeason = selectedAnimeEpisodes,
                                                isInMyList = myListIds.contains(targetNonPlayer.animeId),
                                                watchHistory = watchHistory,
                                                downloadedEpisodes = downloadedEpisodes,
                                                activeDownloads = activeDownloads,
                                                strings = strings,
                                                onBack = ::popScreen,
                                                onToggleMyList = { id ->
                                                    viewModel.toggleMyList(id) {
                                                        showLoginPromptDialog = true
                                                    }
                                                },
                                                onPlayEpisode = { _, ep, _ ->
                                                    if (anime != null) {
                                                        val resume = safeResumeSeconds(watchHistory.firstOrNull { it.episodeId == ep.id })
                                                        backStack.add(
                                                            AppScreen.Player(
                                                                anime = anime,
                                                                episode = ep,
                                                                resumeSec = resume
                                                            )
                                                        )
                                                    }
                                                },
                                                onDownloadEpisode = { seasonName, ep, src ->
                                                    if (anime != null) {
                                                        viewModel.startEpisodeDownload(anime, seasonName, ep, src)
                                                    }
                                                },
                                                onCancelDownload = viewModel.downloadManager::cancelDownload,
                                                onSelectGenre = { genre ->
                                                    backStack.add(
                                                        AppScreen.CategoryGrid(
                                                            title = genre,
                                                            categoryId = null,
                                                            genreFilter = genre
                                                        )
                                                    )
                                                }
                                            )
                                        }

                                        is AppScreen.Auth -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                            AuthScreen(
                                                initialTab = targetNonPlayer.initialTab,
                                                isLoading = authLoading,
                                                strings = strings,
                                                petalCount = adaptivePetalCount,
                                                onBack = ::popScreen,
                                                onSignIn = viewModel::signIn,
                                                onSignUp = viewModel::signUp,
                                                onSendReset = viewModel::sendPasswordReset
                                            )
                                        }

                                        AppScreen.WatchHistory -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                            WatchHistoryScreen(
                                                history = watchHistory,
                                                strings = strings,
                                                onBack = ::popScreen,
                                                onResumeEpisode = { item ->
                                                    viewModel.selectAnimeForDetail(item.animeId)
                                                    pendingResumeHistory = item
                                                }
                                            )
                                        }

                                        AppScreen.AdminPanel -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                            // Collect admin Firebase streams strictly while inside AdminPanel
                                            val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
                                            val totalEpisodesCount by viewModel.totalEpisodesCount.collectAsStateWithLifecycle()
                                            val reports by viewModel.reports.collectAsStateWithLifecycle()
                                            val allKnownGenres by viewModel.allKnownGenres.collectAsStateWithLifecycle()
                                            AdminPanelScreen(
                                                currentUser = currentUser,
                                                users = allUsers,
                                                banners = banners,
                                                categories = categories,
                                                animeList = animeList,
                                                allKnownGenres = allKnownGenres,
                                                totalEpisodesCount = totalEpisodesCount,
                                                selectedAnimeEpisodes = selectedAnimeEpisodes,
                                                reports = reports,
                                                strings = strings,
                                                onRefreshDashboardStats = viewModel::refreshAdminDashboardStats,
                                                onSelectAnimeForEpisodes = viewModel::selectAnimeForDetail,
                                                onSaveBanner = viewModel::adminSaveBanner,
                                                onDeleteBanner = viewModel::adminDeleteBanner,
                                                onReorderBanners = viewModel::adminReorderBanners,
                                                onSaveCategory = viewModel::adminSaveCategory,
                                                onDeleteCategory = viewModel::adminDeleteCategory,
                                                onReorderCategories = viewModel::adminReorderCategories,
                                                onSaveAnime = viewModel::adminSaveAnime,
                                                onDeleteAnime = viewModel::adminDeleteAnime,
                                                onSaveSeason = viewModel::adminSaveSeason,
                                                onDeleteSeason = viewModel::adminDeleteSeason,
                                                onSaveEpisode = viewModel::adminSaveEpisode,
                                                onBulkAddEpisodes = viewModel::adminBulkAddEpisodes,
                                                onDeleteEpisode = viewModel::adminDeleteEpisode,
                                                onReorderEpisodes = viewModel::adminReorderEpisodes,
                                                onToggleUserRole = viewModel::adminToggleUserRole,
                                                onToggleBanUser = viewModel::adminToggleBanUser,
                                                onDeleteReport = viewModel::adminDeleteReport,
                                                onExit = ::popScreen
                                            )
                                        }

                                        is AppScreen.Player -> Unit
                                    }
                                }

                                if (currentScreen is AppScreen.Player) {
                                    LaunchedEffect(currentScreen.anime.id) {
                                        viewModel.selectAnimeForDetail(currentScreen.anime.id)
                                    }
                                    val related = remember(currentScreen.anime.id, animeList) {
                                        viewModel.computeRelatedAnime(currentScreen.anime, 10)
                                    }
                                    VideoPlayerScreen(
                                        anime = currentScreen.anime,
                                        episode = currentScreen.episode,
                                        allEpisodesBySeason = selectedAnimeEpisodes,
                                        watchHistory = watchHistory,
                                        downloadedEpisodes = downloadedEpisodes,
                                        activeDownloads = activeDownloads,
                                        relatedAnime = related,
                                        initialResumeSec = currentScreen.resumeSec,
                                        networkStatus = networkStatus,
                                        isInPipMode = isInPipMode,
                                        developerDebugMode = settings.developerDebugMode,
                                        strings = strings,
                                        onBack = ::popScreen,
                                        onSelectEpisode = { nextEp ->
                                            val resume = safeResumeSeconds(watchHistory.firstOrNull { it.episodeId == nextEp.id })
                                            backStack[backStack.lastIndex] = currentScreen.copy(
                                                episode = nextEp,
                                                resumeSec = resume
                                            )
                                        },
                                        onSelectGenre = { genre ->
                                            backStack.add(
                                                AppScreen.CategoryGrid(
                                                    title = genre,
                                                    categoryId = null,
                                                    genreFilter = genre
                                                )
                                            )
                                        },
                                        onOpenRelatedAnime = { relatedId ->
                                            viewModel.selectAnimeForDetail(relatedId)
                                            viewModel.prefetchAnimeEpisodes(relatedId)
                                            backStack.add(AppScreen.AnimeDetail(relatedId))
                                        },
                                        onDownloadEpisode = { seasonName, ep, src ->
                                            viewModel.startEpisodeDownload(currentScreen.anime, seasonName, ep, src)
                                        },
                                        onCancelDownload = viewModel.downloadManager::cancelDownload,
                                        onInspectOfflineFile = viewModel::inspectDownloadedFile,
                                        onRemoveDamagedDownload = viewModel::removeDamagedDownload,
                                        onOpenInBrowser = viewModel.downloadManager::openInBrowser,
                                        onShowToast = viewModel::emitToast,
                                        onSaveProgress = { ep, pos, dur ->
                                            viewModel.saveWatchProgress(
                                                anime = currentScreen.anime,
                                                episode = ep,
                                                progressSec = pos,
                                                durationSec = dur
                                            )
                                        },
                                        onAutoDownloadNext = { nextEp ->
                                            val sName = currentScreen.anime.seasons
                                                .firstOrNull { it.id == currentScreen.episode.seasonId }?.name
                                                ?: "Season 1"
                                            viewModel.maybeAutoDownloadNextEpisode(currentScreen.anime, sName, nextEp)
                                        },
                                        onReportBrokenLink = { url, reason ->
                                            viewModel.submitBrokenLinkReport(
                                                anime = currentScreen.anime,
                                                episode = currentScreen.episode,
                                                sourceUrl = url,
                                                reason = reason
                                            )
                                        }
                                    )
                                }
                            }

                            if (settings.developerDebugMode && !isInPipMode) {
                                DeveloperPerfOverlay(
                                    currentScreenName = currentScreenName,
                                    screenRenderCount = screenRenderCounts[currentScreenName] ?: 1,
                                    isPerfCheckRunning = isPerfCheckRunning,
                                    perfCheckStepLabel = perfCheckStepLabel,
                                    runPerfCheckLabel = strings.runPerformanceCheck,
                                    onRunPerfCheck = { perfCheckTrigger += 1 },
                                    onClose = { viewModel.setDeveloperDebugMode(false) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .statusBarsPadding()
                                        .padding(top = 8.dp, end = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    perfCheckResults?.let { report ->
        PerfCheckReportDialog(
            title = strings.performanceCheckTitle,
            results = report,
            closeLabel = strings.ok,
            onDismiss = { perfCheckResults = null }
        )
    }

    if (showLoginPromptDialog) {
        AlertDialog(
            onDismissRequest = { showLoginPromptDialog = false },
            containerColor = GalaxySurface,
            title = { Text(strings.loginRequiredTitle, color = StarlightWhite) },
            text = { Text(strings.loginRequiredMessage, color = LavenderMuted) },
            confirmButton = {
                TextButton(onClick = {
                    showLoginPromptDialog = false
                    backStack.add(AppScreen.Auth(0))
                }) {
                    Text(strings.login, color = NeonMagenta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoginPromptDialog = false }) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}

@Composable
private fun AppErrorFallbackScreen(
    title: String,
    subtitle: String,
    reloadLabel: String,
    clearCacheLabel: String,
    onReload: () -> Unit,
    onClearCacheAndReload: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = CrimsonError,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = StarlightWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LavenderMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            GradientButton(
                text = reloadLabel,
                onClick = onReload,
                modifier = Modifier.testTag("error_reload_button")
            )
            OutlinedButton(
                onClick = onClearCacheAndReload,
                border = BorderStroke(1.dp, GalaxyBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(clearCacheLabel, color = SakuraPink)
            }
        }
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun GalaxyBottomBar(
    activeTab: MainTab,
    isOnline: Boolean,
    labels: List<String>,
    onSelectTab: (MainTab) -> Unit
) {
    val items = listOf(
        NavItemSpec(MainTab.HOME, labels[0], Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavItemSpec(MainTab.MY_LIST, labels[1], Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_mylist"),
        NavItemSpec(MainTab.DOWNLOADS, labels[2], Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
        NavItemSpec(MainTab.PROFILE, labels[3], Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
    )

    NavigationBar(
        containerColor = MidnightBgElevated,
        tonalElevation = 0.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        items.forEach { spec ->
            val selected = activeTab == spec.tab
            val enabled = isOnline || spec.tab == MainTab.DOWNLOADS || spec.tab == MainTab.PROFILE
            NavigationBarItem(
                selected = selected,
                enabled = enabled,
                onClick = { onSelectTab(spec.tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                        contentDescription = spec.label
                    )
                },
                label = { Text(spec.label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = StarlightWhite,
                    selectedTextColor = SakuraPink,
                    indicatorColor = NeonPurple.copy(alpha = 0.55f),
                    unselectedIconColor = LavenderMuted,
                    unselectedTextColor = LavenderMuted,
                    disabledIconColor = GalaxyBorder,
                    disabledTextColor = GalaxyBorder
                ),
                modifier = Modifier.testTag(spec.testTag)
            )
        }
    }
}

@Composable
private fun GalaxyNavigationRail(
    activeTab: MainTab,
    isOnline: Boolean,
    labels: List<String>,
    onSelectTab: (MainTab) -> Unit
) {
    val items = listOf(
        NavItemSpec(MainTab.HOME, labels[0], Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavItemSpec(MainTab.MY_LIST, labels[1], Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_mylist"),
        NavItemSpec(MainTab.DOWNLOADS, labels[2], Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
        NavItemSpec(MainTab.PROFILE, labels[3], Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
    )

    NavigationRail(
        containerColor = MidnightBgElevated,
        header = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 12.dp)) {
                AppLogoView(size = 42.dp, cornerRadius = 12.dp)
                Spacer(Modifier.height(12.dp))
            }
        }
    ) {
        items.forEach { spec ->
            val selected = activeTab == spec.tab
            val enabled = isOnline || spec.tab == MainTab.DOWNLOADS || spec.tab == MainTab.PROFILE
            NavigationRailItem(
                selected = selected,
                enabled = enabled,
                onClick = { onSelectTab(spec.tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                        contentDescription = spec.label
                    )
                },
                label = { Text(spec.label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = StarlightWhite,
                    selectedTextColor = SakuraPink,
                    indicatorColor = NeonPurple.copy(alpha = 0.55f),
                    unselectedIconColor = LavenderMuted,
                    unselectedTextColor = LavenderMuted
                ),
                modifier = Modifier.testTag(spec.testTag)
            )
        }
    }
}
