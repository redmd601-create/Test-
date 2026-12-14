package com.example

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.model.DownloadBannerState
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.ui.MainViewModel
import com.example.ui.components.AppLogoView
import com.example.ui.components.GradientButton
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AnimeDetailScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoryGridScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchHistoryScreen
import com.example.ui.theme.AnimeGalaxyTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MidnightBgElevated
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.DownloadNotificationHelper
import com.example.util.NetworkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class MainTab {
    HOME, MY_LIST, DOWNLOADS, PROFILE
}

private sealed interface AppScreen {
    data class Tabs(val tab: MainTab) : AppScreen
    data object Search : AppScreen
    data class SearchResults(val query: String) : AppScreen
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

private fun safeResumeSeconds(historyItem: WatchHistoryItem?): Long {
    if (historyItem == null) return 0L
    val progress = historyItem.progressSec.coerceAtLeast(0L)
    val duration = historyItem.durationSec
    return if (duration > 0L && progress >= duration - 5L) 0L else progress
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val isInPipModeState = mutableStateOf(false)
    private val openDownloadsTriggerState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkIntentForDownloads(intent)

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
                .bitmapFactoryMaxParallelism(if (isLowEnd) 1 else 2)
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(if (isLowEnd) 0.22 else 0.28)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(applicationContext.cacheDir.resolve("image_cache"))
                        .maxSizeBytes(if (isLowEnd) 80L * 1024 * 1024 else 150L * 1024 * 1024)
                        .build()
                }
                .build()
        }

        setContent {
            val isInPip by isInPipModeState
            val openDownloadsTrigger by openDownloadsTriggerState
            AnimeGalaxyTheme {
                AnimeGalaxyRoot(
                    viewModel = viewModel,
                    isInPipMode = isInPip,
                    openDownloadsTrigger = openDownloadsTrigger
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        checkIntentForDownloads(intent)
    }

    private fun checkIntentForDownloads(intent: Intent?) {
        if (intent?.getBooleanExtra(DownloadNotificationHelper.EXTRA_OPEN_DOWNLOADS, false) == true) {
            intent.removeExtra(DownloadNotificationHelper.EXTRA_OPEN_DOWNLOADS)
            openDownloadsTriggerState.intValue += 1
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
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
    isInPipMode: Boolean,
    openDownloadsTrigger: Int = 0
) {
    // Only shell-level flows are collected at the root so scrolling or episode/download updates
    // never recompose the entire navigation chrome and sibling tabs.
    val splashFinished by viewModel.splashFinished.collectAsStateWithLifecycle()
    val strings by viewModel.strings.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val fatalErrorMessage by viewModel.fatalErrorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val backStack = remember { mutableStateListOf<AppScreen>(AppScreen.Tabs(MainTab.HOME)) }
    @OptIn(ExperimentalFoundationApi::class)
    val homePrefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 5) }
    @OptIn(ExperimentalFoundationApi::class)
    val homeListState = rememberLazyListState(prefetchStrategy = homePrefetchStrategy)
    val myListGridState = rememberLazyGridState()
    val saveableStateHolder = rememberSaveableStateHolder()
    var showLoginPromptDialog by remember { mutableStateOf(false) }
    var pendingResumeHistory by remember { mutableStateOf<WatchHistoryItem?>(null) }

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

    LaunchedEffect(openDownloadsTrigger) {
        if (openDownloadsTrigger > 0) {
            backStack.clear()
            backStack.add(AppScreen.Tabs(MainTab.DOWNLOADS))
        }
    }

    LaunchedEffect(splashFinished, networkStatus.isOnline) {
        if (splashFinished && !networkStatus.isOnline) {
            val top = backStack.lastOrNull()
            if (top !is AppScreen.Player && top != AppScreen.Tabs(MainTab.DOWNLOADS)) {
                backStack.clear()
                backStack.add(AppScreen.Tabs(MainTab.DOWNLOADS))
            }
        }
    }

    if (pendingResumeHistory != null) {
        PendingResumeResolver(
            viewModel = viewModel,
            target = pendingResumeHistory!!,
            onResolved = { anime, ep, resumeSec ->
                pendingResumeHistory = null
                backStack.add(AppScreen.Player(anime = anime, episode = ep, resumeSec = resumeSec))
            }
        )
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

    val adaptivePetalCount = if (viewModel.deviceCapability.isLowEndDevice) 10 else 16

    Crossfade(
        targetState = splashFinished,
        animationSpec = tween(180),
        label = "splash_crossfade"
    ) { ready ->
        if (!ready) {
            SplashScreen(
                tagline = strings.tagline,
                petalCount = adaptivePetalCount
            )
        } else {
            val currentScreen = backStack.lastOrNull() ?: AppScreen.Tabs(MainTab.HOME)
            val isPlayerActive = currentScreen is AppScreen.Player
            val showNavChrome = currentScreen is AppScreen.Tabs && !isInPipMode

            fun popScreen() {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                } else {
                    backStack[0] = AppScreen.Tabs(MainTab.HOME)
                }
            }

            fun navigateToTab(tab: MainTab) {
                if (backStack.size == 1 && backStack[0] == AppScreen.Tabs(tab)) return
                backStack.clear()
                backStack.add(AppScreen.Tabs(tab))
            }

            val navLabels = remember(strings) {
                listOf(
                    strings.navHome,
                    strings.navMyList,
                    strings.navDownloads,
                    strings.navProfile
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MidnightBg,
                    contentWindowInsets = if (isPlayerActive) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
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
                                labels = navLabels,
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
                                labels = navLabels,
                                onSelectTab = ::navigateToTab
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentModifier = if (isPlayerActive) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 900.dp)
                            }

                            Box(modifier = contentModifier) {
                                val nonPlayerScreen = if (isPlayerActive) {
                                    backStack.lastOrNull { it !is AppScreen.Player } ?: AppScreen.Tabs(MainTab.HOME)
                                } else {
                                    currentScreen
                                }

                                val screenIndex = backStack.indexOf(nonPlayerScreen).coerceAtLeast(0)
                                val transitionKey = "screen_${screenIndex}_" + when (nonPlayerScreen) {
                                    is AppScreen.Tabs -> "tabs_${nonPlayerScreen.tab.name}"
                                    AppScreen.Search -> "search"
                                    is AppScreen.SearchResults -> "search_results_${nonPlayerScreen.query}"
                                    is AppScreen.CategoryGrid -> "cat_${nonPlayerScreen.title}_${nonPlayerScreen.categoryId}_${nonPlayerScreen.genreFilter}"
                                    is AppScreen.AnimeDetail -> "detail_${nonPlayerScreen.animeId}"
                                    is AppScreen.Auth -> "auth_${nonPlayerScreen.initialTab}"
                                    AppScreen.WatchHistory -> "history"
                                    AppScreen.AdminPanel -> "admin"
                                    is AppScreen.Player -> "tabs"
                                }

                                // Instant screen switching prevents dual-screen composition/animation frame drops on low-end devices.
                                when (nonPlayerScreen) {
                                    is AppScreen.Tabs -> {
                                        val tab = nonPlayerScreen.tab
                                        saveableStateHolder.SaveableStateProvider(key = "tab_${tab.name}") {
                                            when (tab) {
                                                MainTab.HOME -> HomeTabHost(
                                                    viewModel = viewModel,
                                                    strings = strings,
                                                    networkStatus = networkStatus,
                                                    isTabActive = !isPlayerActive,
                                                    homeListState = homeListState,
                                                    onOpenSearch = {
                                                        backStack.add(AppScreen.Search)
                                                    },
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

                                                MainTab.MY_LIST -> MyListTabHost(
                                                    viewModel = viewModel,
                                                    strings = strings,
                                                    gridState = myListGridState,
                                                    onOpenLogin = { backStack.add(AppScreen.Auth(0)) },
                                                    onOpenAnime = { animeId ->
                                                        viewModel.selectAnimeForDetail(animeId)
                                                        viewModel.prefetchAnimeEpisodes(animeId)
                                                        backStack.add(AppScreen.AnimeDetail(animeId))
                                                    }
                                                )

                                                MainTab.DOWNLOADS -> DownloadsTabHost(
                                                    viewModel = viewModel,
                                                    strings = strings,
                                                    networkStatus = networkStatus,
                                                    onPlayOffline = { anime, episode ->
                                                        backStack.add(
                                                            AppScreen.Player(
                                                                anime = anime,
                                                                episode = episode,
                                                                resumeSec = 0L
                                                            )
                                                        )
                                                    }
                                                )

                                                MainTab.PROFILE -> ProfileTabHost(
                                                    viewModel = viewModel,
                                                    strings = strings,
                                                    onOpenLogin = { initialAuthTab ->
                                                        backStack.add(AppScreen.Auth(initialAuthTab))
                                                    },
                                                    onOpenAdminPanel = {
                                                        backStack.add(AppScreen.AdminPanel)
                                                    },
                                                    onOpenMyList = { navigateToTab(MainTab.MY_LIST) },
                                                    onOpenHistory = { backStack.add(AppScreen.WatchHistory) },
                                                    onOpenDownloads = { navigateToTab(MainTab.DOWNLOADS) }
                                                )
                                            }
                                        }
                                    }

                                    AppScreen.Search -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        SearchHost(
                                            viewModel = viewModel,
                                            strings = strings,
                                            onBack = ::popScreen,
                                            onSubmitSearch = { q ->
                                                viewModel.recordRecentSearch(q)
                                                backStack.add(AppScreen.SearchResults(q))
                                            },
                                            onOpenAnimeFromSearch = { anime, typedQuery ->
                                                viewModel.recordAnimeOpenedFromSearch(anime, typedQuery)
                                                viewModel.selectAnimeForDetail(anime.id)
                                                viewModel.prefetchAnimeEpisodes(anime.id)
                                                backStack.add(AppScreen.AnimeDetail(anime.id))
                                            }
                                        )
                                    }

                                    is AppScreen.SearchResults -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        SearchResultsHost(
                                            query = nonPlayerScreen.query,
                                            viewModel = viewModel,
                                            strings = strings,
                                            onBack = ::popScreen,
                                            onOpenAnimeFromSearch = { anime, typedQuery ->
                                                viewModel.recordAnimeOpenedFromSearch(anime, typedQuery)
                                                viewModel.selectAnimeForDetail(anime.id)
                                                viewModel.prefetchAnimeEpisodes(anime.id)
                                                backStack.add(AppScreen.AnimeDetail(anime.id))
                                            },
                                            onSearchNewTerm = { newTerm ->
                                                viewModel.recordRecentSearch(newTerm)
                                                backStack[backStack.lastIndex] = AppScreen.SearchResults(newTerm)
                                            }
                                        )
                                    }

                                    is AppScreen.CategoryGrid -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        CategoryGridHost(
                                            screen = nonPlayerScreen,
                                            viewModel = viewModel,
                                            strings = strings,
                                            onBack = ::popScreen,
                                            onOpenAnime = { animeId ->
                                                viewModel.selectAnimeForDetail(animeId)
                                                viewModel.prefetchAnimeEpisodes(animeId)
                                                backStack.add(AppScreen.AnimeDetail(animeId))
                                            }
                                        )
                                    }

                                    is AppScreen.AnimeDetail -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        AnimeDetailHost(
                                            animeId = nonPlayerScreen.animeId,
                                            viewModel = viewModel,
                                            strings = strings,
                                            onBack = ::popScreen,
                                            onRequireLogin = { showLoginPromptDialog = true },
                                            onPlayEpisode = { anime, ep, resume ->
                                                backStack.add(
                                                    AppScreen.Player(
                                                        anime = anime,
                                                        episode = ep,
                                                        resumeSec = resume
                                                    )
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
                                            }
                                        )
                                    }

                                    is AppScreen.Auth -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        AuthHost(
                                            initialTab = nonPlayerScreen.initialTab,
                                            viewModel = viewModel,
                                            strings = strings,
                                            petalCount = adaptivePetalCount,
                                            onBack = ::popScreen
                                        )
                                    }

                                    AppScreen.WatchHistory -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        WatchHistoryHost(
                                            viewModel = viewModel,
                                            strings = strings,
                                            onBack = ::popScreen,
                                            onResumeEpisode = { item ->
                                                viewModel.selectAnimeForDetail(item.animeId)
                                                pendingResumeHistory = item
                                            }
                                        )
                                    }

                                    AppScreen.AdminPanel -> saveableStateHolder.SaveableStateProvider(key = transitionKey) {
                                        AdminHost(
                                            viewModel = viewModel,
                                            strings = strings,
                                            onExit = ::popScreen
                                        )
                                    }

                                    is AppScreen.Player -> Unit
                                }

                                if (currentScreen is AppScreen.Player) {
                                    PlayerHost(
                                        screen = currentScreen,
                                        viewModel = viewModel,
                                        strings = strings,
                                        networkStatus = networkStatus,
                                        isInPipMode = isInPipMode,
                                        onBack = ::popScreen,
                                        onUpdateEpisode = { nextEp, resume ->
                                            if (backStack.isNotEmpty() && backStack.last() is AppScreen.Player) {
                                                backStack[backStack.lastIndex] = currentScreen.copy(
                                                    episode = nextEp,
                                                    resumeSec = resume
                                                )
                                            }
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
                                        onGoToDownloads = {
                                            navigateToTab(MainTab.DOWNLOADS)
                                        }
                                    )
                                }

                                if (!isPlayerActive && !isInPipMode) {
                                    DownloadStatusTopPillHost(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onOpenDownloads = { navigateToTab(MainTab.DOWNLOADS) },
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )

                                    if (currentScreen == AppScreen.Tabs(MainTab.HOME)) {
                                        NotificationPermissionPromptHost(
                                            viewModel = viewModel,
                                            strings = strings,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
private fun PendingResumeResolver(
    viewModel: MainViewModel,
    target: WatchHistoryItem,
    onResolved: (AnimeItem, Episode, Long) -> Unit
) {
    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val selectedAnimeEpisodes by viewModel.selectedAnimeEpisodes.collectAsStateWithLifecycle()

    LaunchedEffect(target, selectedAnimeEpisodes, animeList) {
        val anime = animeList.firstOrNull { it.id == target.animeId } ?: return@LaunchedEffect
        val eps = selectedAnimeEpisodes[target.seasonId]
            ?: selectedAnimeEpisodes.values.flatten()
        val ep = eps.firstOrNull { it.id == target.episodeId } ?: return@LaunchedEffect
        onResolved(anime, ep, safeResumeSeconds(target))
    }
}

@Composable
private fun HomeTabHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    networkStatus: NetworkStatus,
    isTabActive: Boolean,
    homeListState: LazyListState,
    onOpenSearch: () -> Unit,
    onOpenAnime: (String) -> Unit,
    onResumeEpisode: (WatchHistoryItem) -> Unit,
    onOpenCategoryGrid: (title: String, categoryId: String?) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val trendingAnime by viewModel.trendingAnime.collectAsStateWithLifecycle()
    val recentAnime by viewModel.recentAnime.collectAsStateWithLifecycle()
    val categoryAnimeMap by viewModel.categoryAnimeMap.collectAsStateWithLifecycle()
    val newAnimeIds by viewModel.newAnimeIds.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val isInitialLoading by viewModel.isInitialCatalogLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    HomeScreen(
        strings = strings,
        currentUser = currentUser,
        banners = banners,
        categories = categories,
        animeList = animeList,
        trendingAnime = trendingAnime,
        recentAnime = recentAnime,
        categoryAnimeMap = categoryAnimeMap,
        newAnimeIds = newAnimeIds,
        watchHistory = watchHistory,
        networkStatus = networkStatus,
        isInitialLoading = isInitialLoading,
        isRefreshing = isRefreshing,
        isTabActive = isTabActive,
        homeListState = homeListState,
        onRefresh = viewModel::refreshFeed,
        onPrefetchAnime = viewModel::prefetchAnimeEpisodes,
        onOpenSearch = onOpenSearch,
        onOpenAnime = onOpenAnime,
        onResumeEpisode = onResumeEpisode,
        onOpenCategoryGrid = onOpenCategoryGrid,
        onOpenLogin = onOpenLogin,
        onOpenDownloads = onOpenDownloads
    )
}

@Composable
private fun SearchHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onOpenAnimeFromSearch: (AnimeItem, String) -> Unit
) {
    val trendingTerms by viewModel.trendingSearchTerms.collectAsStateWithLifecycle()
    val recentAnime by viewModel.recentAnime.collectAsStateWithLifecycle()
    val mostSearchedAnime by viewModel.mostSearchedAnime.collectAsStateWithLifecycle()
    val searchIndex by viewModel.searchIndex.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val newAnimeIds by viewModel.newAnimeIds.collectAsStateWithLifecycle()

    SearchScreen(
        strings = strings,
        trendingTerms = trendingTerms,
        recentAnime = recentAnime,
        mostSearchedAnime = mostSearchedAnime,
        popularGenres = searchIndex.popularGenres,
        recentSearches = recentSearches,
        newAnimeIds = newAnimeIds,
        liveSuggestionsProvider = viewModel::buildLiveSearchSuggestions,
        onBack = onBack,
        onSubmitSearch = onSubmitSearch,
        onOpenAnimeFromSearch = onOpenAnimeFromSearch,
        onClearRecentSearches = viewModel::clearRecentSearches
    )
}

@Composable
private fun SearchResultsHost(
    query: String,
    viewModel: MainViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onOpenAnimeFromSearch: (AnimeItem, String) -> Unit,
    onSearchNewTerm: (String) -> Unit
) {
    val newAnimeIds by viewModel.newAnimeIds.collectAsStateWithLifecycle()
    val trendingTerms by viewModel.trendingSearchTerms.collectAsStateWithLifecycle()
    val searchIndex by viewModel.searchIndex.collectAsStateWithLifecycle()

    SearchResultsScreen(
        query = query,
        strings = strings,
        newAnimeIds = newAnimeIds,
        trendingTerms = trendingTerms,
        popularGenres = searchIndex.popularGenres,
        searchCatalogProvider = viewModel::searchCatalog,
        onLoadMoreFromNetwork = viewModel::loadMoreAnimeIfAvailable,
        onBack = onBack,
        onOpenAnimeFromSearch = onOpenAnimeFromSearch,
        onSearchNewTerm = onSearchNewTerm
    )
}

@Composable
private fun MyListTabHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onOpenLogin: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val myListAnime by viewModel.myListAnime.collectAsStateWithLifecycle()
    val newAnimeIds by viewModel.newAnimeIds.collectAsStateWithLifecycle()

    MyListScreen(
        currentUser = currentUser,
        myListAnime = myListAnime,
        newAnimeIds = newAnimeIds,
        strings = strings,
        gridState = gridState,
        onOpenLogin = onOpenLogin,
        onOpenAnime = onOpenAnime
    )
}

@Composable
private fun DownloadsTabHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    networkStatus: NetworkStatus,
    onPlayOffline: (AnimeItem, Episode) -> Unit
) {
    val downloadedEpisodes by viewModel.downloadedEpisodes.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()

    DownloadsScreen(
        downloadedEpisodes = downloadedEpisodes,
        activeDownloads = activeDownloads,
        networkStatus = networkStatus,
        strings = strings,
        onPlayOffline = { dl ->
            val dummyAnime = viewModel.animeList.value.firstOrNull { it.id == dl.animeId }
                ?: AnimeItem(id = dl.animeId, title = dl.animeTitle, posterUrl = dl.posterUrl)
            val offlineEp = Episode(
                id = dl.episodeId,
                animeId = dl.animeId,
                seasonId = dl.seasonId,
                title = dl.episodeTitle,
                thumbnailUrl = dl.thumbnailUrl,
                sources = listOf(VideoSource(dl.quality, dl.filePath, "direct"))
            )
            onPlayOffline(dummyAnime, offlineEp)
        },
        onDeleteDownloaded = viewModel::deleteDownloadedEpisode,
        onPauseDownload = viewModel.downloadManager::pauseDownload,
        onResumeDownload = { epId -> viewModel.downloadManager.resumeDownload(epId) },
        onCancelDownload = viewModel.downloadManager::cancelDownload
    )
}

@Composable
private fun ProfileTabHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    onOpenLogin: (Int) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenMyList: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    ProfileScreen(
        currentUser = currentUser,
        settings = settings,
        strings = strings,
        onOpenLogin = onOpenLogin,
        onOpenAdminPanel = {
            if (currentUser?.isAdmin == true) {
                onOpenAdminPanel()
            }
        },
        onOpenMyList = onOpenMyList,
        onOpenHistory = onOpenHistory,
        onOpenDownloads = onOpenDownloads,
        onSetLanguage = viewModel::setLanguage,
        onSetAutoDownload = viewModel::setAutoDownload,
        onSetWifiOnly = viewModel::setWifiOnlyDownload,
        onSetMaxStorageMb = viewModel::setMaxStorageMb,
        onClearCache = viewModel::clearAppCache,
        onLogout = {
            viewModel.signOut()
            viewModel.emitToast(strings.logout)
        }
    )
}

@Composable
private fun CategoryGridHost(
    screen: AppScreen.CategoryGrid,
    viewModel: MainViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val newAnimeIds by viewModel.newAnimeIds.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    val filteredItems by produceState<List<AnimeItem>?>(
        initialValue = null,
        animeList,
        screen.genreFilter,
        screen.categoryId
    ) {
        value = withContext(Dispatchers.Default) {
            when {
                screen.genreFilter != null -> {
                    val key = ContentSanitizer.normalizeGenreKey(screen.genreFilter)
                    animeList.filter { a ->
                        a.genres.any { ContentSanitizer.normalizeGenreKey(it) == key }
                    }
                }
                screen.categoryId == "__trending__" -> animeList.sortedByDescending { it.rating }
                screen.categoryId == "__recent__" -> animeList.sortedByDescending { it.createdAt }
                screen.categoryId == null -> animeList
                else -> animeList.filter { it.categoryIds.contains(screen.categoryId) }
            }
        }
    }

    val resolvedItems = filteredItems
    if (resolvedItems == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NeonMagenta)
        }
    } else {
        CategoryGridScreen(
            title = screen.title,
            items = resolvedItems,
            newAnimeIds = newAnimeIds,
            strings = strings,
            gridState = gridState,
            onLoadMoreFromNetwork = viewModel::loadMoreAnimeIfAvailable,
            onBack = onBack,
            onOpenAnime = onOpenAnime
        )
    }
}

@Composable
private fun AnimeDetailHost(
    animeId: String,
    viewModel: MainViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit,
    onPlayEpisode: (AnimeItem, Episode, Long) -> Unit,
    onSelectGenre: (String) -> Unit
) {
    LaunchedEffect(animeId) {
        viewModel.selectAnimeForDetail(animeId)
    }

    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val selectedAnimeEpisodes by viewModel.selectedAnimeEpisodes.collectAsStateWithLifecycle()
    val myListIds by viewModel.myListIds.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val downloadedEpisodes by viewModel.downloadedEpisodes.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()

    val anime = remember(animeList, animeId) {
        animeList.firstOrNull { it.id == animeId }
    }

    AnimeDetailScreen(
        anime = anime,
        episodesBySeason = selectedAnimeEpisodes,
        isInMyList = myListIds.contains(animeId),
        watchHistory = watchHistory,
        downloadedEpisodes = downloadedEpisodes,
        activeDownloads = activeDownloads,
        strings = strings,
        onBack = onBack,
        onToggleMyList = { id ->
            viewModel.toggleMyList(id, onRequireLogin = onRequireLogin)
        },
        onPlayEpisode = { _, ep, _ ->
            if (anime != null) {
                val resume = safeResumeSeconds(watchHistory.firstOrNull { it.episodeId == ep.id })
                onPlayEpisode(anime, ep, resume)
            }
        },
        onDownloadEpisode = { seasonName, ep, src ->
            if (anime != null) {
                viewModel.startEpisodeDownload(anime, seasonName, ep, src)
            }
        },
        onCancelDownload = viewModel.downloadManager::cancelDownload,
        onSelectGenre = onSelectGenre
    )
}

@Composable
private fun AuthHost(
    initialTab: Int,
    viewModel: MainViewModel,
    strings: AppStrings,
    petalCount: Int,
    onBack: () -> Unit
) {
    val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
    AuthScreen(
        initialTab = initialTab,
        isLoading = authLoading,
        strings = strings,
        petalCount = petalCount,
        onBack = onBack,
        onSignIn = viewModel::signIn,
        onSignUp = viewModel::signUp,
        onSendReset = viewModel::sendPasswordReset
    )
}

@Composable
private fun WatchHistoryHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onResumeEpisode: (WatchHistoryItem) -> Unit
) {
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    WatchHistoryScreen(
        history = watchHistory,
        strings = strings,
        onBack = onBack,
        onResumeEpisode = onResumeEpisode
    )
}

@Composable
private fun AdminHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    onExit: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val animeList by viewModel.animeList.collectAsStateWithLifecycle()
    val allKnownGenres by viewModel.allKnownGenres.collectAsStateWithLifecycle()
    val totalEpisodesCount by viewModel.totalEpisodesCount.collectAsStateWithLifecycle()
    val selectedAnimeEpisodes by viewModel.selectedAnimeEpisodes.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()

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
        onExit = onExit
    )
}

@Composable
private fun PlayerHost(
    screen: AppScreen.Player,
    viewModel: MainViewModel,
    strings: AppStrings,
    networkStatus: NetworkStatus,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onUpdateEpisode: (Episode, Long) -> Unit,
    onSelectGenre: (String) -> Unit,
    onOpenRelatedAnime: (String) -> Unit,
    onGoToDownloads: () -> Unit
) {
    LaunchedEffect(screen.anime.id) {
        viewModel.selectAnimeForDetail(screen.anime.id)
    }

    val selectedAnimeEpisodes by viewModel.selectedAnimeEpisodes.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val downloadedEpisodes by viewModel.downloadedEpisodes.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()

    val related by produceState(initialValue = emptyList<AnimeItem>(), screen.anime.id) {
        value = withContext(Dispatchers.Default) {
            viewModel.computeRelatedAnime(screen.anime, 10)
        }
    }

    VideoPlayerScreen(
        anime = screen.anime,
        episode = screen.episode,
        allEpisodesBySeason = selectedAnimeEpisodes,
        watchHistory = watchHistory,
        downloadedEpisodes = downloadedEpisodes,
        activeDownloads = activeDownloads,
        relatedAnime = related,
        initialResumeSec = screen.resumeSec,
        networkStatus = networkStatus,
        isInPipMode = isInPipMode,
        strings = strings,
        onBack = onBack,
        onSelectEpisode = { nextEp ->
            val resume = safeResumeSeconds(watchHistory.firstOrNull { it.episodeId == nextEp.id })
            onUpdateEpisode(nextEp, resume)
        },
        onSelectGenre = onSelectGenre,
        onOpenRelatedAnime = onOpenRelatedAnime,
        onDownloadEpisode = { seasonName, ep, src ->
            viewModel.startEpisodeDownload(screen.anime, seasonName, ep, src)
        },
        onCancelDownload = viewModel.downloadManager::cancelDownload,
        onInspectOfflineFile = viewModel::inspectDownloadedFile,
        onRemoveDamagedDownload = viewModel::removeDamagedDownload,
        onOpenInBrowser = viewModel.downloadManager::openInBrowser,
        onShowToast = viewModel::emitToast,
        onSaveProgress = { ep, pos, dur ->
            viewModel.saveWatchProgress(
                anime = screen.anime,
                episode = ep,
                progressSec = pos,
                durationSec = dur
            )
        },
        onAutoDownloadNext = { nextEp ->
            val sName = screen.anime.seasons
                .firstOrNull { it.id == screen.episode.seasonId }?.name
                ?: "Season 1"
            viewModel.maybeAutoDownloadNextEpisode(screen.anime, sName, nextEp)
        },
        onReportBrokenLink = { url, reason ->
            viewModel.submitBrokenLinkReport(
                anime = screen.anime,
                episode = screen.episode,
                sourceUrl = url,
                reason = reason
            )
        },
        onProbeReachability = viewModel::probeNetworkReachability,
        onExitOfflineToDownloads = { message ->
            viewModel.emitToast(message)
            onGoToDownloads()
        },
        onGoToDownloads = onGoToDownloads
    )
}

/**
 * Isolated download status top pill host so download progress percentage ticks never recompose Home/Search/Player chrome.
 */
@Composable
private fun DownloadStatusTopPillHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bannerState by viewModel.downloadBannerState.collectAsStateWithLifecycle()
    DownloadStatusTopPillCard(
        bannerState = bannerState,
        strings = strings,
        onOpenDownloads = onOpenDownloads,
        modifier = modifier
    )
}

@Composable
internal fun DownloadStatusTopPillCard(
    bannerState: DownloadBannerState?,
    strings: AppStrings,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = bannerState != null,
        enter = slideInVertically(animationSpec = tween(200)) { -it } + fadeIn(tween(180)),
        exit = slideOutVertically(animationSpec = tween(180)) { -it } + fadeOut(tween(150)),
        modifier = modifier
    ) {
        val banner = bannerState ?: return@AnimatedVisibility
        val isComplete = banner.isCompleted
        val borderColor = if (isComplete) EmeraldSuccess else NeonPurple
        val bgColor = if (isComplete) EmeraldSuccess.copy(alpha = 0.22f) else GalaxySurface.copy(alpha = 0.96f)
        val queueSuffix = if (!isComplete && banner.queuedCount > 0) " (+${banner.queuedCount})" else ""
        val pillLabel = when {
            isComplete -> "${strings.downloadCompleteStatus} • ${banner.title}"
            banner.progressPercent > 0 -> "${banner.title} • ${banner.progressPercent}%$queueSuffix"
            else -> "${strings.queuedStatus} • ${banner.title}$queueSuffix"
        }

        Surface(
            shape = RoundedCornerShape(99.dp),
            color = GalaxySurface,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onOpenDownloads)
                .testTag("download_top_pill")
        ) {
            Row(
                modifier = Modifier
                    .background(bgColor)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isComplete) Icons.Filled.CheckCircle else Icons.Filled.Download,
                    contentDescription = null,
                    tint = if (isComplete) EmeraldSuccess else SakuraPink,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = StarlightWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 260.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionPromptHost(
    viewModel: MainViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifPromptState by viewModel.notifPromptState.collectAsStateWithLifecycle()
    val hasSystemPerm = remember(notifPromptState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    var dismissedThisSession by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        dismissedThisSession = true
        viewModel.saveNotificationPromptDecision(
            decision = if (granted) "allowed" else "later",
            dismissedAtMs = System.currentTimeMillis()
        )
    }

    val shouldShow = !dismissedThisSession && DownloadNotificationHelper.shouldShowPermissionPrompt(
        sdkInt = Build.VERSION.SDK_INT,
        hasPermission = hasSystemPerm,
        decision = notifPromptState.first,
        dismissedAtMs = notifPromptState.second
    )

    NotificationPermissionPromptCard(
        visible = shouldShow,
        strings = strings,
        onNotNow = {
            dismissedThisSession = true
            viewModel.saveNotificationPromptDecision(
                decision = "later",
                dismissedAtMs = System.currentTimeMillis()
            )
        },
        onAllow = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                dismissedThisSession = true
                viewModel.saveNotificationPromptDecision("allowed", System.currentTimeMillis())
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun NotificationPermissionPromptCard(
    visible: Boolean,
    strings: AppStrings,
    onNotNow: () -> Unit,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(animationSpec = tween(220)) { it } + fadeIn(tween(180)),
        exit = slideOutVertically(animationSpec = tween(180)) { it } + fadeOut(tween(150)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GalaxySurface,
            border = BorderStroke(1.dp, NeonPurple),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("notif_permission_prompt")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = SakuraPink,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.notifPromptMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = StarlightWhite,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onNotNow,
                        modifier = Modifier.testTag("notif_not_now_button")
                    ) {
                        Text(strings.notifNotNow, color = LavenderMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = onAllow,
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = NeonPurple.copy(alpha = 0.28f),
                            contentColor = SakuraPink
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("notif_allow_button")
                    ) {
                        Text(strings.notifAllow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
    val items = remember(labels) {
        listOf(
            NavItemSpec(MainTab.HOME, labels[0], Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavItemSpec(MainTab.MY_LIST, labels[1], Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_mylist"),
            NavItemSpec(MainTab.DOWNLOADS, labels[2], Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
            NavItemSpec(MainTab.PROFILE, labels[3], Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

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
    val items = remember(labels) {
        listOf(
            NavItemSpec(MainTab.HOME, labels[0], Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavItemSpec(MainTab.MY_LIST, labels[1], Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_mylist"),
            NavItemSpec(MainTab.DOWNLOADS, labels[2], Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
            NavItemSpec(MainTab.PROFILE, labels[3], Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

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
