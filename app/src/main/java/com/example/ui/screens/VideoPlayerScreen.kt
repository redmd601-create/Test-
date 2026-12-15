package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Rational
import android.view.LayoutInflater
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.OfflineFileDiagnostics
import com.example.i18n.AppStrings
import com.example.model.ActiveDownload
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.model.DownloadStatus
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.ui.components.GradientButton
import com.example.ui.components.PosterCard
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.DeviceCapabilityDetector
import com.example.util.LinkTestResult
import com.example.util.NetworkRangeChecker
import com.example.util.NetworkStatus
import com.example.util.OkHttpMediaDataSource
import com.example.util.ResolvedMediaKind
import com.example.util.ResolvedStreamInfo
import com.example.util.SharedHttpClients
import com.example.util.StreamProgressMonitor
import com.example.util.VideoSourceResolver
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

internal enum class PlayerUiState {
    IDLE, LOADING, READY, PLAYING, PAUSED, BUFFERING, ERROR
}

private val EpisodeChipShape = RoundedCornerShape(12.dp)
private val WatchedEpisodeChipBg = GalaxySurfaceVariant.copy(alpha = 0.45f)
private val PlayerGradientScrim = Brush.verticalGradient(
    listOf(
        MidnightBg.copy(alpha = 0.72f),
        Color.Transparent,
        MidnightBg.copy(alpha = 0.84f)
    )
)
private val PosterFallbackRadial = Brush.radialGradient(
    listOf(NeonPurple.copy(alpha = 0.45f), MidnightBg)
)

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    anime: AnimeItem,
    episode: Episode,
    allEpisodesBySeason: Map<String, List<Episode>>,
    watchHistory: List<WatchHistoryItem>,
    downloadedEpisodes: List<DownloadedEpisode>,
    activeDownloads: Map<String, ActiveDownload>,
    relatedAnime: List<AnimeItem>,
    initialResumeSec: Long,
    networkStatus: NetworkStatus,
    isInPipMode: Boolean,
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectEpisode: (Episode) -> Unit,
    onSelectGenre: (String) -> Unit,
    onOpenRelatedAnime: (String) -> Unit,
    onDownloadEpisode: (seasonName: String, episode: Episode, source: VideoSource) -> Unit,
    onCancelDownload: (episodeId: String) -> Unit,
    onInspectOfflineFile: (DownloadedEpisode?) -> OfflineFileDiagnostics,
    onRemoveDamagedDownload: (DownloadedEpisode) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onShowToast: (String) -> Unit,
    onSaveProgress: (episode: Episode, progressSec: Long, durationSec: Long) -> Unit,
    onAutoDownloadNext: (nextEpisode: Episode?) -> Unit,
    onReportBrokenLink: (sourceUrl: String, reason: String) -> Unit,
    onProbeReachability: (String) -> Unit = {},
    onExitOfflineToDownloads: (String) -> Unit = {},
    onGoToDownloads: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current

    val defaultSource = remember(episode.id, networkStatus.isSlowConnection) {
        pickInitialSource(episode.sources, networkStatus.isSlowConnection)
    }

    var selectedSource by remember(episode.id) { mutableStateOf(defaultSource) }
    val triedSourceUrls = remember(episode.id) { mutableStateListOf<String>() }
    LaunchedEffect(selectedSource.url) {
        val normalized = selectedSource.url.trim()
        if (normalized.isNotBlank() && !triedSourceUrls.contains(normalized)) {
            triedSourceUrls.add(normalized)
        }
    }
    var forceEmbedFallback by remember(episode.id, selectedSource.url) { mutableStateOf(false) }
    var bypassOfflineForEpisode by remember(episode.id) { mutableStateOf(false) }
    var damagedDownloadNotice by remember(episode.id) { mutableStateOf(false) }
    var playerRecreateNonce by remember(episode.id, selectedSource.url) { mutableIntStateOf(0) }
    var recreateRetryAttempt by remember(episode.id, selectedSource.url) { mutableIntStateOf(0) }
    var overrideResumeMs by remember(episode.id) { mutableLongStateOf(-1L) }
    var overrideAutoPlay by remember(episode.id) { mutableStateOf(true) }

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var expandDescription by rememberSaveable(anime.id) { mutableStateOf(false) }
    var showDownloadQualityDialog by remember { mutableStateOf(false) }

    var linkCheckResult by remember(episode.id, selectedSource.url) { mutableStateOf<LinkTestResult?>(null) }
    var confirmedNonSeekable by remember(episode.id, selectedSource.url) { mutableStateOf(false) }

    val sortedSeasons = remember(anime.seasons) { anime.seasons.sortedBy { it.order } }
    var activeSeasonId by remember(episode.id, sortedSeasons) {
        mutableStateOf(
            episode.seasonId.ifBlank { sortedSeasons.firstOrNull()?.id.orEmpty() }
        )
    }
    val displayedSeasonEpisodes = remember(allEpisodesBySeason, activeSeasonId) {
        allEpisodesBySeason[activeSeasonId].orEmpty()
            .sortedWith(compareBy<Episode> { it.order }.thenBy { it.createdAt })
    }
    val playingSeasonEpisodes = remember(allEpisodesBySeason, episode.seasonId) {
        allEpisodesBySeason[episode.seasonId].orEmpty()
            .sortedWith(compareBy<Episode> { it.order }.thenBy { it.createdAt })
    }

    val currentIndex = remember(episode.id, playingSeasonEpisodes) {
        playingSeasonEpisodes.indexOfFirst { it.id == episode.id }
    }
    val prevEpisode = if (currentIndex > 0) playingSeasonEpisodes[currentIndex - 1] else null
    val nextEpisode = if (currentIndex in 0 until playingSeasonEpisodes.lastIndex) playingSeasonEpisodes[currentIndex + 1] else null

    val historyByEpisode = remember(watchHistory) { watchHistory.associateBy { it.episodeId } }
    val verifiedDownloadedIds = remember(downloadedEpisodes) {
        resolveVerifiedDownloadedIds(downloadedEpisodes)
    }
    val downloadedEntry = remember(downloadedEpisodes, episode.id) {
        downloadedEpisodes.firstOrNull { it.episodeId == episode.id }
    }
    val currentActiveDownload = activeDownloads[episode.id]
    val activeSeasonName = sortedSeasons.firstOrNull { it.id == episode.seasonId }?.name ?: "Season 1"
    val canGoPrev = prevEpisode != null && canSelectEpisodeForPlayback(
        episodeId = prevEpisode.id,
        isOnline = networkStatus.isOnline,
        verifiedDownloadedIds = verifiedDownloadedIds
    )
    val isNextDownloaded = nextEpisode != null && verifiedDownloadedIds.contains(nextEpisode.id)
    val canGoNext = nextEpisode != null && canSelectEpisodeForPlayback(
        episodeId = nextEpisode.id,
        isOnline = networkStatus.isOnline,
        verifiedDownloadedIds = verifiedDownloadedIds
    )

    // Resolve offline local file first; verify integrity with MediaMetadataRetriever before using
    val offlineFileDiag = remember(downloadedEntry?.filePath, bypassOfflineForEpisode) {
        if (!bypassOfflineForEpisode && downloadedEntry != null) {
            onInspectOfflineFile(downloadedEntry)
        } else {
            null
        }
    }

    LaunchedEffect(downloadedEntry?.episodeId, offlineFileDiag) {
        if (downloadedEntry != null && offlineFileDiag != null && !offlineFileDiag.isPlayable) {
            damagedDownloadNotice = true
            onRemoveDamagedDownload(downloadedEntry)
        }
    }

    val isUsingOfflineFile = !bypassOfflineForEpisode &&
        downloadedEntry != null &&
        offlineFileDiag?.isPlayable == true &&
        File(downloadedEntry.filePath).exists()

    val rawCandidateUrl = when {
        isUsingOfflineFile -> Uri.fromFile(File(downloadedEntry!!.filePath)).toString()
        else -> VideoSourceResolver.normalizeDirectUrl(selectedSource.url)
    }
    val initialDetectedType = when {
        isUsingOfflineFile -> "direct"
        forceEmbedFallback -> "embed"
        else -> ContentSanitizer.detectSourceType(rawCandidateUrl, selectedSource.type)
    }
    val needsExtensionlessResolve = !isUsingOfflineFile &&
        initialDetectedType == "direct" &&
        ContentSanitizer.isValidHttpUrl(rawCandidateUrl) &&
        !VideoSourceResolver.hasExplicitMediaExtension(rawCandidateUrl)

    var resolvedStreamInfo by remember(episode.id, rawCandidateUrl, bypassOfflineForEpisode) {
        mutableStateOf<ResolvedStreamInfo?>(null)
    }
    var isResolvingStream by remember(episode.id, rawCandidateUrl, bypassOfflineForEpisode) {
        mutableStateOf(needsExtensionlessResolve)
    }

    LaunchedEffect(episode.id, rawCandidateUrl, needsExtensionlessResolve) {
        if (!needsExtensionlessResolve) {
            isResolvingStream = false
            resolvedStreamInfo = null
            return@LaunchedEffect
        }
        isResolvingStream = true
        val probed = withTimeoutOrNull(3_500L) {
            VideoSourceResolver.inspectStream(rawCandidateUrl)
        }
        resolvedStreamInfo = probed
        if (probed?.kind == ResolvedMediaKind.EMBED_PAGE) {
            forceEmbedFallback = true
        }
        isResolvingStream = false
    }

    val effectiveUrl = when {
        isUsingOfflineFile -> rawCandidateUrl
        resolvedStreamInfo?.resolvedUrl?.isNotBlank() == true -> resolvedStreamInfo!!.resolvedUrl
        else -> rawCandidateUrl
    }
    val effectiveMimeType = when {
        isUsingOfflineFile -> downloadedEntry!!.mimeType
        resolvedStreamInfo?.mimeType?.isNotBlank() == true -> resolvedStreamInfo!!.mimeType
        else -> ContentSanitizer.detectMimeType(effectiveUrl)
    }
    val effectiveType = when {
        isUsingOfflineFile -> "direct"
        forceEmbedFallback || resolvedStreamInfo?.kind == ResolvedMediaKind.EMBED_PAGE -> "embed"
        else -> ContentSanitizer.detectSourceType(effectiveUrl, selectedSource.type)
    }

    val currentPartsList: List<String> = remember(
        isUsingOfflineFile,
        downloadedEntry?.partPaths,
        selectedSource.parts,
        selectedSource.url
    ) {
        if (isUsingOfflineFile && downloadedEntry != null) {
            downloadedEntry.allFilePaths.map { Uri.fromFile(File(it)).toString() }
        } else {
            val list = selectedSource.allUrls
            if (list.isNotEmpty()) {
                list.map { VideoSourceResolver.normalizeDirectUrl(it) }
            } else {
                listOf(VideoSourceResolver.normalizeDirectUrl(selectedSource.url))
            }
        }
    }
    var currentPartIndex by remember(episode.id, selectedSource.url) { mutableIntStateOf(0) }

    // Check Range/206 headers well after ExoPlayer starts initial playback so startup bandwidth stays completely unobstructed
    LaunchedEffect(effectiveUrl, effectiveType, isUsingOfflineFile, isResolvingStream) {
        if (isResolvingStream || isUsingOfflineFile || effectiveType == "embed" || !ContentSanitizer.isValidHttpUrl(effectiveUrl)) {
            linkCheckResult = null
        } else {
            delay(6000L)
            linkCheckResult = NetworkRangeChecker.checkLink(
                url = effectiveUrl,
                explicitType = effectiveType,
                fetchDuration = false
            )
        }
    }

    val isSourceSeekable = isUsingOfflineFile || !confirmedNonSeekable

    // Manage fullscreen landscape auto-rotate and system bars
    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, view)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val sanitizedGenres = remember(anime.genres) {
        ContentSanitizer.sanitizeGenresList(anime.genres)
    }
    val onlineStreamCandidate = remember(episode.sources) {
        episode.sources.firstOrNull { !it.url.startsWith("/") && ContentSanitizer.isValidHttpUrl(it.url) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .then(if (!isFullscreen && !isInPipMode) Modifier.statusBarsPadding() else Modifier)
    ) {
        // 1. PINNED / STICKY 16:9 PLAYER BOX (or fullscreen landscape)
        Box(
            modifier = if (isFullscreen || isInPipMode) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }
        ) {
            if (effectiveUrl.isBlank()) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(strings.playbackErrorTitle, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                }
            } else if (isResolvingStream) {
                Box(modifier = Modifier.fillMaxSize()) {
                    VideoPosterFallback(
                        episodeThumbnailUrl = episode.thumbnailUrl,
                        animePosterUrl = anime.posterUrl,
                        episodeTitle = episode.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
                    CircularProgressIndicator(
                        color = SakuraPink,
                        trackColor = StarlightWhite.copy(alpha = 0.25f),
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(46.dp)
                            .testTag("player_loading_spinner")
                    )
                }
            } else if (effectiveType == "embed") {
                key(episode.id, effectiveUrl) {
                    EmbedFramePlayer(
                        url = effectiveUrl,
                        episodeTitle = episode.title,
                        isFullscreen = isFullscreen,
                        isInPipMode = isInPipMode,
                        strings = strings,
                        onBack = { if (isFullscreen) isFullscreen = false else onBack() },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onOpenReport = { showReportDialog = true },
                        onOpenInBrowser = { onOpenInBrowser(selectedSource.url) }
                    )
                }
            } else {
                val effectiveResumeSec = if (overrideResumeMs >= 0L) {
                    overrideResumeMs / 1000L
                } else {
                    initialResumeSec
                }
                val startPositionMs = if (overrideResumeMs >= 0L) overrideResumeMs else (initialResumeSec.coerceAtLeast(0L) * 1000L)
                // Keying by (episode.id, effectiveUrl, playerRecreateNonce) guarantees a brand-new
                // ExoPlayer + TextureView Surface on EVERY episode/source switch, preventing stale
                // hardware decoder or black/frozen thumbnail states on low-end Android phones.
                key(episode.id, effectiveUrl, playerRecreateNonce) {
                    StableExoPlayerBox(
                        episode = episode,
                        mediaUrl = effectiveUrl,
                        partsList = currentPartsList,
                        currentPartIndex = currentPartIndex,
                        onPartChanged = { currentPartIndex = it },
                        mimeType = effectiveMimeType,
                        isOfflineFile = isUsingOfflineFile,
                        episodeThumbnailUrl = episode.thumbnailUrl,
                        animePosterUrl = anime.posterUrl,
                        animeTitle = anime.title,
                        episodeTitle = episode.title,
                        fallbackDurationSec = episode.durationSec,
                        sources = episode.sources,
                        selectedSource = selectedSource,
                        initialResumeMs = startPositionMs,
                        initialAutoPlay = overrideAutoPlay,
                        recreateAttempt = recreateRetryAttempt,
                        hasPrev = prevEpisode != null,
                        canGoPrev = canGoPrev,
                        hasNext = nextEpisode != null,
                        canGoNext = canGoNext,
                        isNextDownloaded = isNextDownloaded,
                        nextEpisodeTitle = nextEpisode?.title,
                        nextEpisodeUrl = nextEpisode?.sources?.firstOrNull()?.url,
                        isFullscreen = isFullscreen,
                        isInPipMode = isInPipMode,
                        linkCheckResult = linkCheckResult,
                        downloadedEntry = downloadedEntry,
                        isNetworkOnline = networkStatus.isOnline,
                        canStreamOnlineFallback = onlineStreamCandidate != null,
                        hasFallbackSource = !isUsingOfflineFile && findNextFallbackSource(
                            sources = episode.sources,
                            current = selectedSource,
                            triedUrls = triedSourceUrls.toSet()
                        ) != null,
                        strings = strings,
                        onSeekabilityEvaluated = { readyOrEnded, seekable ->
                            confirmedNonSeekable = !isUsingOfflineFile && readyOrEnded && !seekable
                        },
                        onBack = { if (isFullscreen) isFullscreen = false else onBack() },
                        onSelectSource = { newSrc, resumePosMs, keepPlaying ->
                            val nextUrl = newSrc.url.trim()
                            triedSourceUrls.remove(nextUrl)
                            if (nextUrl.isNotBlank()) triedSourceUrls.add(nextUrl)
                            overrideResumeMs = resumePosMs
                            overrideAutoPlay = keepPlaying
                            forceEmbedFallback = false
                            selectedSource = newSrc
                        },
                        onFallbackToLowerQuality = { resumePosMs, keepPlaying ->
                            val curUrl = selectedSource.url.trim()
                            if (curUrl.isNotBlank() && !triedSourceUrls.contains(curUrl)) {
                                triedSourceUrls.add(curUrl)
                            }
                            val nextFallback = findNextFallbackSource(
                                sources = episode.sources,
                                current = selectedSource,
                                triedUrls = triedSourceUrls.toSet()
                            )
                            if (nextFallback != null) {
                                val nextUrl = nextFallback.url.trim()
                                if (nextUrl.isNotBlank() && !triedSourceUrls.contains(nextUrl)) {
                                    triedSourceUrls.add(nextUrl)
                                }
                                overrideResumeMs = resumePosMs
                                overrideAutoPlay = keepPlaying
                                forceEmbedFallback = false
                                selectedSource = nextFallback
                                onShowToast("${strings.switchingLowerQuality} (${nextFallback.quality})")
                                true
                            } else {
                                false
                            }
                        },
                        onResetFallbackHistory = {
                            triedSourceUrls.clear()
                            val curUrl = selectedSource.url.trim()
                            if (curUrl.isNotBlank()) triedSourceUrls.add(curUrl)
                        },
                        onRequestRecreatePlayer = { resumePosMs ->
                            overrideResumeMs = resumePosMs
                            overrideAutoPlay = true
                            recreateRetryAttempt += 1
                            playerRecreateNonce += 1
                        },
                        onPrevEpisode = {
                            if (prevEpisode != null && canGoPrev) {
                                overrideResumeMs = -1L
                                overrideAutoPlay = true
                                onSelectEpisode(prevEpisode)
                            } else if (prevEpisode != null && !networkStatus.isOnline) {
                                onShowToast(strings.nextEpisodeNotDownloaded)
                            }
                        },
                        onNextEpisode = {
                            if (nextEpisode != null && canGoNext) {
                                overrideResumeMs = -1L
                                overrideAutoPlay = true
                                onSelectEpisode(nextEpisode)
                            } else if (nextEpisode != null && !networkStatus.isOnline) {
                                onShowToast(strings.nextEpisodeNotDownloaded)
                            }
                        },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onEnterPip = {
                            if (activity != null && DeviceCapabilityDetector.hasPictureInPictureSupport(context)) {
                                runCatching {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                }
                            }
                        },
                        onSaveProgress = { ep, pos, dur -> onSaveProgress(ep, pos, dur) },
                        onOpenReport = { showReportDialog = true },
                        onOpenInBrowser = { onOpenInBrowser(selectedSource.url) },
                        onSwitchToEmbed = { forceEmbedFallback = true },
                        onDamagedLocalFile = { dl ->
                            damagedDownloadNotice = true
                            onRemoveDamagedDownload(dl)
                            if (networkStatus.isOnline && onlineStreamCandidate != null) {
                                overrideResumeMs = effectiveResumeSec * 1000L
                                overrideAutoPlay = true
                                selectedSource = onlineStreamCandidate
                                bypassOfflineForEpisode = true
                            }
                        },
                        onInspectOfflineFile = onInspectOfflineFile,
                        onProbeReachability = onProbeReachability,
                        onExitOfflineToDownloads = onExitOfflineToDownloads,
                        onGoToDownloads = onGoToDownloads,
                        onShowToast = onShowToast
                    )
                }
            }
        }

        // 2. SCROLLABLE PORTRAIT WATCH CONTENT BELOW THE STICKY 16:9 PLAYER
        if (!isFullscreen && !isInPipMode) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (damagedDownloadNotice) {
                    item(key = "damaged_download_notice") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonError.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.downloadDamaged,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StarlightWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                if (networkStatus.isOnline && onlineStreamCandidate != null) {
                                    TextButton(onClick = {
                                        damagedDownloadNotice = false
                                        onDownloadEpisode(activeSeasonName, episode, onlineStreamCandidate)
                                    }) {
                                        Text(strings.downloadAgain, color = SakuraPink)
                                    }
                                }
                            }
                        }
                    }
                }

                // Non-blocking notice if direct MP4 host doesn't support HTTP Range requests
                if (!isSourceSeekable) {
                    item(key = "non_seekable_notice") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonError.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Info, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.notSeekableNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StarlightWhite
                                )
                            }
                        }
                    }
                }

                // a. Anime/Series TITLE + Episode Name
                item(key = "watch_title") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_title_header")
                    ) {
                        Text(
                            text = anime.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = StarlightWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${strings.episodePrefix} ${episode.order} • ${episode.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = SakuraPink
                        )
                    }
                }

                // b. SEASON Selector (ONLY if > 1 season exists)
                if (sortedSeasons.size > 1) {
                    item(key = "watch_seasons") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sortedSeasons, key = { it.id }) { s ->
                                val selected = s.id == activeSeasonId
                                FilterChip(
                                    selected = selected,
                                    onClick = { activeSeasonId = s.id },
                                    label = { Text(s.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonPurple,
                                        selectedLabelColor = StarlightWhite,
                                        containerColor = GalaxySurface,
                                        labelColor = LavenderMuted
                                    )
                                )
                            }
                        }
                    }
                }

                // Video Parts Selector (when source or download has > 1 part)
                if (currentPartsList.size > 1) {
                    item(key = "watch_parts_selector") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Video Parts (${currentPartIndex + 1}/${currentPartsList.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = SakuraPink
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(currentPartsList.size) { pIdx ->
                                    val isSelected = pIdx == currentPartIndex
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { currentPartIndex = pIdx },
                                        label = { Text("Part ${pIdx + 1}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonMagenta,
                                            selectedLabelColor = StarlightWhite,
                                            containerColor = GalaxySurface,
                                            labelColor = LavenderMuted
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // c. EPISODE NUMBER Buttons (1, 2, 3...)
                if (displayedSeasonEpisodes.isNotEmpty()) {
                    item(key = "watch_episode_numbers") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.episodes,
                                style = MaterialTheme.typography.titleSmall,
                                color = StarlightWhite
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(displayedSeasonEpisodes, key = { it.id }, contentType = { "ep_chip" }) { ep ->
                                    val isCurrent = ep.id == episode.id
                                    val isWatched = (historyByEpisode[ep.id]?.progressSec ?: 0L) > 5L
                                    val isEpDownloaded = verifiedDownloadedIds.contains(ep.id)
                                    val isOfflineLocked = !canSelectEpisodeForPlayback(
                                        episodeId = ep.id,
                                        isOnline = networkStatus.isOnline,
                                        verifiedDownloadedIds = verifiedDownloadedIds
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(width = 54.dp, height = 42.dp)
                                            .graphicsLayer { alpha = if (isOfflineLocked) 0.45f else 1f }
                                            .clip(EpisodeChipShape)
                                            .then(
                                                if (isCurrent) {
                                                    Modifier.background(BrandGradientBrush)
                                                } else {
                                                    Modifier.background(if (isWatched) WatchedEpisodeChipBg else GalaxySurface)
                                                }
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (isCurrent) NeonMagenta else GalaxyBorder,
                                                shape = EpisodeChipShape
                                            )
                                            .clickable {
                                                if (isOfflineLocked) {
                                                    onShowToast(strings.nextEpisodeNotDownloaded)
                                                } else {
                                                    overrideResumeMs = -1L
                                                    overrideAutoPlay = true
                                                    onSelectEpisode(ep)
                                                }
                                            }
                                            .testTag("watch_ep_btn_${ep.order}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = ep.order.toString(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    isCurrent -> StarlightWhite
                                                    isWatched -> LavenderMuted.copy(alpha = 0.6f)
                                                    else -> StarlightWhite
                                                }
                                            )
                                            if (isOfflineLocked) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = strings.nextEpisodeNotDownloaded,
                                                    tint = LavenderMuted,
                                                    modifier = Modifier
                                                        .size(11.dp)
                                                        .testTag("watch_ep_locked_${ep.order}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // d. Clickable Genre Chips (strictly sanitized tags only)
                if (sanitizedGenres.isNotEmpty()) {
                    item(key = "watch_genres") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sanitizedGenres.forEach { genre ->
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = GalaxySurfaceVariant,
                                    border = BorderStroke(1.dp, GalaxyBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { onSelectGenre(genre) }
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SakuraPink,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // e. Description (ONE paragraph of text, 3 lines with Read more)
                if (anime.description.isNotBlank()) {
                    item(key = "watch_description") {
                        Column {
                            Text(
                                text = anime.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LavenderMuted,
                                maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (anime.description.length > 100) {
                                Text(
                                    text = if (expandDescription) strings.showLess else strings.readMore,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SakuraPink,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clickable { expandDescription = !expandDescription }
                                )
                            }
                        }
                    }
                }

                // f. Download Button for current episode
                if (episode.sources.isNotEmpty()) {
                    item(key = "watch_download") {
                        val downloadableSources = remember(episode.sources) {
                            episode.sources.filter {
                                !it.url.lowercase().contains(".m3u8") &&
                                    ContentSanitizer.detectSourceType(it.url, it.type) == "direct" &&
                                    ContentSanitizer.isValidHttpUrl(it.url)
                            }
                        }
                        when {
                            isUsingOfflineFile -> {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = false,
                                    border = BorderStroke(1.dp, EmeraldSuccess),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.downloadedLabel, color = EmeraldSuccess)
                                }
                            }
                            currentActiveDownload != null &&
                                (currentActiveDownload.status == DownloadStatus.DOWNLOADING ||
                                    currentActiveDownload.status == DownloadStatus.QUEUED) -> {
                                val isQueued = currentActiveDownload.status == DownloadStatus.QUEUED
                                OutlinedButton(
                                    onClick = { onCancelDownload(episode.id) },
                                    border = BorderStroke(1.dp, NeonMagenta),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("watch_cancel_download_button")
                                ) {
                                    if (isQueued) {
                                        CircularProgressIndicator(
                                            color = NeonMagenta,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("${strings.queuedStatus} • ${strings.cancel}", color = StarlightWhite)
                                    } else {
                                        CircularProgressIndicator(
                                            progress = { currentActiveDownload.progressPercent / 100f },
                                            color = NeonMagenta,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("${currentActiveDownload.progressPercent}% • ${strings.cancel}", color = StarlightWhite)
                                    }
                                }
                            }
                            downloadableSources.isEmpty() && networkStatus.isOnline -> {
                                OutlinedButton(
                                    onClick = { onShowToast(strings.offlineHlsUnavailable) },
                                    border = BorderStroke(1.dp, GalaxyBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = LavenderMuted)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.offlineHlsUnavailable, color = LavenderMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            downloadableSources.isNotEmpty() -> {
                                OutlinedButton(
                                    onClick = {
                                        if (downloadableSources.size == 1) {
                                            onDownloadEpisode(activeSeasonName, episode, downloadableSources.first())
                                        } else {
                                            showDownloadQualityDialog = true
                                        }
                                    },
                                    border = BorderStroke(1.dp, NeonPurple),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, tint = SakuraPink)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.downloadEpisode, color = StarlightWhite)
                                }
                            }
                        }
                    }
                }

                // g. "More like this" section (6–10 related anime)
                if (relatedAnime.isNotEmpty()) {
                    item(key = "watch_more_like_this") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = strings.moreLikeThis,
                                style = MaterialTheme.typography.titleLarge,
                                color = StarlightWhite
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(relatedAnime, key = { it.id }, contentType = { "poster_card" }) { related ->
                                    PosterCard(
                                        anime = related,
                                        newBadgeText = strings.newBadge,
                                        onAnimeClick = onOpenRelatedAnime
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadQualityDialog) {
        val downloadableSources = episode.sources.filter {
            !it.url.lowercase().contains(".m3u8") && ContentSanitizer.isValidHttpUrl(it.url)
        }
        AlertDialog(
            onDismissRequest = { showDownloadQualityDialog = false },
            containerColor = GalaxySurface,
            title = { Text(strings.selectQuality, color = StarlightWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    downloadableSources.forEach { src ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GalaxySurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showDownloadQualityDialog = false
                                    onDownloadEpisode(activeSeasonName, episode, src)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(src.quality, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                                Text(src.type.uppercase(), style = MaterialTheme.typography.labelSmall, color = SakuraPink)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDownloadQualityDialog = false }) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = GalaxySurface,
            title = { Text(strings.reportBrokenLink, color = StarlightWhite) },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    placeholder = { Text(strings.reportReasonHint, color = LavenderMuted) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onReportBrokenLink(effectiveUrl, reportReason)
                    reportReason = ""
                    showReportDialog = false
                }) {
                    Text(strings.ok, color = NeonMagenta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun StableExoPlayerBox(
    episode: Episode,
    mediaUrl: String,
    partsList: List<String> = emptyList(),
    currentPartIndex: Int = 0,
    onPartChanged: (Int) -> Unit = {},
    mimeType: String,
    isOfflineFile: Boolean,
    episodeThumbnailUrl: String,
    animePosterUrl: String,
    animeTitle: String,
    episodeTitle: String,
    fallbackDurationSec: Int,
    sources: List<VideoSource>,
    selectedSource: VideoSource,
    initialResumeMs: Long,
    initialAutoPlay: Boolean,
    recreateAttempt: Int,
    hasPrev: Boolean,
    canGoPrev: Boolean,
    hasNext: Boolean,
    canGoNext: Boolean,
    isNextDownloaded: Boolean,
    nextEpisodeTitle: String?,
    nextEpisodeUrl: String?,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    linkCheckResult: LinkTestResult?,
    downloadedEntry: DownloadedEpisode?,
    isNetworkOnline: Boolean,
    canStreamOnlineFallback: Boolean,
    hasFallbackSource: Boolean,
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectSource: (source: VideoSource, resumePosMs: Long, keepPlaying: Boolean) -> Unit,
    onFallbackToLowerQuality: (resumePosMs: Long, keepPlaying: Boolean) -> Boolean,
    onResetFallbackHistory: () -> Unit,
    onRequestRecreatePlayer: (resumePosMs: Long) -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onSaveProgress: (episode: Episode, progressSec: Long, durationSec: Long) -> Unit,
    onOpenReport: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onSwitchToEmbed: () -> Unit,
    onDamagedLocalFile: (DownloadedEpisode) -> Unit,
    onInspectOfflineFile: (DownloadedEpisode?) -> OfflineFileDiagnostics,
    onProbeReachability: (String) -> Unit,
    onExitOfflineToDownloads: (String) -> Unit,
    onGoToDownloads: () -> Unit,
    onShowToast: (String) -> Unit,
    onSeekabilityEvaluated: (readyOrEnded: Boolean, seekable: Boolean) -> Unit = { _, _ -> }
) {
    val episodeId = episode.id
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }



    // Brand-new ExoPlayer + StreamProgressMonitor per mounted (episodeId, mediaUrl, recreateNonce) instance
    val isLowEndDevice = remember { DeviceCapabilityDetector.detect(context).isLowEndDevice }
    val progressMonitor = remember(episodeId, mediaUrl, recreateAttempt) {
        StreamProgressMonitor()
    }
    val exoPlayer = remember(episodeId, mediaUrl, recreateAttempt) {
        val httpFactory = OkHttpMediaDataSource.Factory(
            callFactory = SharedHttpClients.videoClient,
            userAgent = NetworkRangeChecker.USER_AGENT,
            progressMonitor = progressMonitor
        )
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, 32 * 1024))
            .setBufferDurationsMs(
                /* minBufferMs = */ if (isLowEndDevice) 2_500 else 4_000,
                /* maxBufferMs = */ if (isLowEndDevice) 12_000 else 18_000,
                /* bufferForPlaybackMs = */ 100,
                /* bufferForPlaybackAfterRebufferMs = */ 400
            )
            .setBackBuffer(0, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val trackSelector = DefaultTrackSelector(
            context,
            AdaptiveTrackSelection.Factory(1_500, 6_000, 10_000, 0.7f)
        ).apply {
            parameters = buildUponParameters()
                .apply {
                    if (isLowEndDevice) {
                        setMaxVideoSize(1920, 1080)
                    } else {
                        setMaxVideoSize(3840, 2160)
                    }
                }
                .build()
        }
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context, extractorsFactory)
                    .setDataSourceFactory(dataSourceFactory)
            )
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .build()
    }

    LaunchedEffect(currentPartIndex) {
        if (exoPlayer.mediaItemCount > 0 && currentPartIndex in 0 until exoPlayer.mediaItemCount) {
            if (exoPlayer.currentMediaItemIndex != currentPartIndex) {
                val wasPlaying = exoPlayer.playWhenReady || exoPlayer.isPlaying
                exoPlayer.seekToDefaultPosition(currentPartIndex)
                if (wasPlaying) exoPlayer.play()
            }
        }
    }

    val episodeToken = remember(episodeId, mediaUrl, recreateAttempt) {
        "${episodeId}_${System.nanoTime()}"
    }

    // Fresh State Machine (completely reset on every mount/episode switch)
    var playerState by remember { mutableStateOf(PlayerUiState.LOADING) }
    var exoPlaybackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var isPlaying by remember { mutableStateOf(false) }
    var autoplayWhenReady by remember { mutableStateOf(initialAutoPlay) }
    var retryCount by remember { mutableIntStateOf(0) }
    var internalPrepareNonce by remember { mutableIntStateOf(0) }
    var pendingRedirectOverride by remember { mutableStateOf<ResolvedStreamInfo?>(null) }
    var pendingRecoverError by remember { mutableStateOf<PlaybackException?>(null) }
    var recoverErrorNonce by remember { mutableIntStateOf(0) }
    var inspectedOnError by remember { mutableStateOf(false) }
    var firstFrameRendered by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var hasActiveAudioTrack by remember { mutableStateOf(false) }
    var hasUnsupportedVideoTrack by remember { mutableStateOf(false) }
    var isSlowLoadingNotice by remember { mutableStateOf(false) }
    var isUnsupportedCodecFailure by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(fallbackDurationSec.coerceAtLeast(0) * 1000L) }
    var isMediaSeekable by remember { mutableStateOf(true) }
    var isSeeking by remember { mutableStateOf(false) }

    var errorCodeName by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastKnownPositionMs by remember { mutableLongStateOf(0L) }
    var lastPlayToggleClickMs by remember { mutableLongStateOf(0L) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    var doubleTapSide by remember { mutableIntStateOf(0) }
    var doubleTapAccumSec by remember { mutableIntStateOf(0) }
    var doubleTapNonce by remember { mutableIntStateOf(0) }
    var isDoubleTapSeeking by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableLongStateOf(-1L) }
    var prevOnlineState by remember { mutableStateOf(isNetworkOnline) }
    var bufferingStallSeconds by remember { mutableIntStateOf(0) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var autoPlayCountdown by remember { mutableIntStateOf(-1) }
    var showLowQualityHint by remember { mutableStateOf(false) }
    var appliedInitialResume by remember { mutableStateOf(false) }

    @Suppress("UNUSED_PARAMETER")
    fun pushDebugEvent(evt: String) = Unit

    val latestEpisode by rememberUpdatedState(episode)
    val latestHasNext by rememberUpdatedState(hasNext)
    val latestCanGoNext by rememberUpdatedState(canGoNext)
    val latestIsNextDownloaded by rememberUpdatedState(isNextDownloaded)
    val latestIsNetworkOnline by rememberUpdatedState(isNetworkOnline)
    val latestIsOfflineFile by rememberUpdatedState(isOfflineFile)
    val latestDownloadedEntry by rememberUpdatedState(downloadedEntry)
    val latestStrings by rememberUpdatedState(strings)
    val latestOnDamagedLocalFile by rememberUpdatedState(onDamagedLocalFile)
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestLinkCheckResult by rememberUpdatedState(linkCheckResult)
    val latestOnProbeReachability by rememberUpdatedState(onProbeReachability)
    val latestOnExitOfflineToDownloads by rememberUpdatedState(onExitOfflineToDownloads)
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestExoPlaybackState by rememberUpdatedState(exoPlaybackState)
    val latestOnShowToast by rememberUpdatedState(onShowToast)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestIsSpinning by rememberUpdatedState(
        (playerState == PlayerUiState.LOADING || playerState == PlayerUiState.BUFFERING) && errorMessage == null
    )
    val latestHasFallbackSource by rememberUpdatedState(hasFallbackSource)
    val latestOnFallbackToLowerQuality by rememberUpdatedState(onFallbackToLowerQuality)

    val effectiveSeekable = computeEffectiveSeekable(
        isOfflineFile = isOfflineFile,
        isMediaSeekable = isMediaSeekable,
        exoPlaybackState = exoPlaybackState,
        linkCheckResult = linkCheckResult
    )
    LaunchedEffect(exoPlaybackState, effectiveSeekable, isOfflineFile) {
        val readyOrEnded = exoPlaybackState == Player.STATE_READY || exoPlaybackState == Player.STATE_ENDED
        onSeekabilityEvaluated(readyOrEnded, if (isOfflineFile) true else effectiveSeekable)
    }
    val latestEffectiveSeekable by rememberUpdatedState(effectiveSeekable)
    val isSpinning = (playerState == PlayerUiState.LOADING || playerState == PlayerUiState.BUFFERING) && errorMessage == null
    val revealVideoLayer = shouldRevealVideoSurface(
        firstFrameRendered = firstFrameRendered,
        isPlaying = isPlaying,
        playbackStateReady = exoPlaybackState == Player.STATE_READY,
        videoWidth = videoWidth,
        videoHeight = videoHeight
    )

    fun resolveLiveDurationMs(): Long {
        val playerDur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        return if (playerDur > 0L) playerDur else latestDurationMs
    }

    fun resolveLiveSeekable(): Boolean {
        if (latestIsOfflineFile) return true
        val state = latestExoPlaybackState
        if (state == Player.STATE_READY || state == Player.STATE_ENDED) {
            return exoPlayer.isCurrentMediaItemSeekable || latestEffectiveSeekable
        }
        return latestEffectiveSeekable
    }

    fun performSeek(targetMs: Long) {
        val dur = resolveLiveDurationMs()
        if (dur <= 0L) {
            if ((latestExoPlaybackState == Player.STATE_READY || latestExoPlaybackState == Player.STATE_ENDED) &&
                !resolveLiveSeekable()
            ) {
                latestOnShowToast(latestStrings.seekDisabledToast)
            }
            return
        }
        if (!resolveLiveSeekable()) {
            latestOnShowToast(latestStrings.seekDisabledToast)
            return
        }
        val wasPlaying = exoPlayer.playWhenReady || exoPlayer.isPlaying
        val clamped = clampSeekTargetMs(targetMs, dur, edgeGuardMs = 250L)
        isSeeking = true
        pushDebugEvent("seekTo(${clamped / 1000}s)")
        exoPlayer.seekTo(clamped)
        exoPlayer.playWhenReady = wasPlaying
        if (wasPlaying) exoPlayer.play()
    }

    fun skipByDelta(deltaMs: Long, isFromDoubleTap: Boolean = false) {
        val dur = resolveLiveDurationMs()
        if (dur <= 0L) {
            if ((latestExoPlaybackState == Player.STATE_READY || latestExoPlaybackState == Player.STATE_ENDED) &&
                !resolveLiveSeekable()
            ) {
                latestOnShowToast(latestStrings.seekDisabledToast)
            }
            return
        }
        if (!resolveLiveSeekable()) {
            latestOnShowToast(latestStrings.seekDisabledToast)
            return
        }
        val basePos = if (isFromDoubleTap && isDoubleTapSeeking && pendingSeekTargetMs >= 0L) {
            pendingSeekTargetMs
        } else {
            exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        val target = clampSeekTargetMs(basePos + deltaMs, dur, edgeGuardMs = 250L)
        pendingSeekTargetMs = target
        performSeek(target)
    }

    fun handlePlayPauseClick() {
        val now = System.currentTimeMillis()
        if (now - lastPlayToggleClickMs < 200L) return
        if (isSeeking) return
        lastPlayToggleClickMs = now
        controlsVisible = true

        when {
            playerState == PlayerUiState.ERROR || exoPlayer.playbackState == Player.STATE_IDLE -> {
                errorCodeName = null
                errorMessage = null
                isSlowLoadingNotice = false
                isUnsupportedCodecFailure = false
                autoplayWhenReady = true
                playerState = PlayerUiState.LOADING
                pushDebugEvent("manualRetryPrepare")
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
            exoPlayer.playbackState == Player.STATE_ENDED -> {
                autoplayWhenReady = true
                autoPlayCountdown = -1
                pushDebugEvent("replayFromEnd")
                exoPlayer.seekTo(0L)
                exoPlayer.playWhenReady = true
                exoPlayer.play()
            }
            playerState == PlayerUiState.LOADING || playerState == PlayerUiState.BUFFERING -> {
                val nextIntent = !autoplayWhenReady
                autoplayWhenReady = nextIntent
                exoPlayer.playWhenReady = nextIntent
                pushDebugEvent(if (nextIntent) "loadingIntentPlay" else "loadingIntentPause")
            }
            exoPlayer.isPlaying -> {
                autoplayWhenReady = false
                pushDebugEvent("userPause")
                exoPlayer.pause()
            }
            else -> {
                autoplayWhenReady = true
                pushDebugEvent("userPlay")
                exoPlayer.playWhenReady = true
                exoPlayer.play()
            }
        }
    }

    // Prepare media item on mount / internal retry / stream-resolved override
    LaunchedEffect(episodeToken, internalPrepareNonce, pendingRedirectOverride) {
        controlsVisible = true
        firstFrameRendered = false
        videoWidth = 0
        videoHeight = 0
        hasActiveAudioTrack = false
        hasUnsupportedVideoTrack = false
        isSlowLoadingNotice = false
        isUnsupportedCodecFailure = false
        autoPlayCountdown = -1
        isSeeking = false
        isPlaying = false
        errorCodeName = null
        errorMessage = null
        playerState = PlayerUiState.LOADING
        progressMonitor.reset()
        pushDebugEvent("setMediaItem")

        if (internalPrepareNonce > 0 || exoPlayer.mediaItemCount > 0) {
            exoPlayer.playWhenReady = false
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }

        val effectiveParts = if (partsList.isNotEmpty()) partsList else listOf(mediaUrl)
        val activeMime = pendingRedirectOverride?.mimeType?.takeIf { it.isNotBlank() } ?: mimeType
        val mediaItems = effectiveParts.mapIndexed { pIdx, partUrl ->
            val activeUrl = if (pIdx == 0 && pendingRedirectOverride?.resolvedUrl?.isNotBlank() == true) {
                pendingRedirectOverride!!.resolvedUrl
            } else {
                partUrl
            }
            val uri = Uri.parse(activeUrl)
            val builder = MediaItem.Builder().setUri(uri)
            when {
                activeUrl.lowercase().contains(".m3u8") || (pIdx == 0 && activeMime == MimeTypes.APPLICATION_M3U8) ->
                    builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                activeUrl.lowercase().contains(".mpd") || (pIdx == 0 && activeMime == MimeTypes.APPLICATION_MPD) ->
                    builder.setMimeType(MimeTypes.APPLICATION_MPD)
                activeMime.isNotBlank() && isOfflineFile ->
                    builder.setMimeType(activeMime)
            }
            builder.build()
        }
        val targetPart = currentPartIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
        val resumePosition = if (lastKnownPositionMs > 1000L && retryCount > 0) lastKnownPositionMs else 0L
        if (mediaItems.isNotEmpty()) {
            exoPlayer.setMediaItems(mediaItems, targetPart, resumePosition)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = autoplayWhenReady
        }
    }

    LaunchedEffect(linkCheckResult?.durationSec, episodeToken) {
        val probedSec = linkCheckResult?.durationSec ?: 0
        if (probedSec > 0 && durationMs <= 0L) {
            durationMs = probedSec * 1000L
        }
    }

    // Monitor actual incoming bytes via StreamProgressMonitor:
    // - Never kill an active stream while bytes are still arriving
    // - Show "Slow connection... still loading" only when sluggish or delayed
    // - Auto-fallback or timeout only after 25s of zero incoming bytes
    LaunchedEffect(episodeToken, playerState) {
        if (playerState == PlayerUiState.LOADING && !isOfflineFile) {
            val loadStartMs = SystemClock.elapsedRealtime()
            var autoFallbackTried = false
            while (playerState == PlayerUiState.LOADING) {
                delay(1_000L)
                if (playerState != PlayerUiState.LOADING || exoPlaybackState == Player.STATE_READY) {
                    break
                }
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - loadStartMs
                val totalBytes = progressMonitor.snapshotTotalBytes()
                val msSinceBytes = progressMonitor.msSinceLastBytes(now)
                val activeFlow = totalBytes > 0L && msSinceBytes < 6_000L

                if ((elapsed >= 6_000L && !activeFlow) || elapsed >= 10_000L) {
                    isSlowLoadingNotice = true
                    pushDebugEvent("slowConnection")
                }

                if (!autoFallbackTried && elapsed >= 12_000L && totalBytes == 0L && latestHasFallbackSource) {
                    autoFallbackTried = true
                    val pos = exoPlayer.currentPosition.coerceAtLeast(lastKnownPositionMs)
                    if (latestOnFallbackToLowerQuality(pos, autoplayWhenReady)) {
                        pushDebugEvent("stall12sAutoFallback")
                        return@LaunchedEffect
                    }
                }

                val streamDead = (totalBytes == 0L && elapsed >= 25_000L) ||
                    (totalBytes > 0L && msSinceBytes >= 25_000L)
                if (streamDead) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(lastKnownPositionMs)
                    if (!latestOnFallbackToLowerQuality(pos, autoplayWhenReady)) {
                        errorCodeName = if (totalBytes == 0L) "CONNECT_TIMEOUT" else "STREAM_STALLED"
                        errorMessage = strings.playbackErrorTitle
                        playerState = PlayerUiState.ERROR
                        pushDebugEvent("loadingTimeout25s")
                    }
                    return@LaunchedEffect
                }
            }
        } else if (playerState != PlayerUiState.LOADING) {
            isSlowLoadingNotice = false
        }
    }

    // Safeguard: If playing/audio runs for 5s without picture (videoWidth == 0 or no frame rendered),
    // automatically recreate the player once from the same position; if it still fails, auto-fallback or surface error.
    LaunchedEffect(
        episodeToken,
        isPlaying,
        exoPlaybackState,
        videoWidth,
        videoHeight,
        firstFrameRendered,
        hasActiveAudioTrack,
        hasUnsupportedVideoTrack
    ) {
        if (hasUnsupportedVideoTrack) {
            if (recreateAttempt == 0) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                onRequestRecreatePlayer(pos)
            } else {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (!latestOnFallbackToLowerQuality(pos, true)) {
                    errorCodeName = "UNSUPPORTED_CODEC"
                    isUnsupportedCodecFailure = true
                    errorMessage = strings.videoMayNotBeSupported
                    playerState = PlayerUiState.ERROR
                    exoPlayer.pause()
                    pushDebugEvent("unsupportedVideoCodec")
                }
            }
            return@LaunchedEffect
        }

        val playingWithoutPicture = (isPlaying || isZeroVideoDimensionsWithAudio(isPlaying, videoWidth, videoHeight, hasActiveAudioTrack)) &&
            exoPlaybackState == Player.STATE_READY &&
            (!firstFrameRendered || videoWidth <= 0 || videoHeight <= 0)

        if (playingWithoutPicture) {
            delay(5000L)
            val currentSize = exoPlayer.videoSize
            val stillMissingPicture = exoPlayer.isPlaying &&
                exoPlayer.playbackState == Player.STATE_READY &&
                (!firstFrameRendered || currentSize.width <= 0 || currentSize.height <= 0)
            if (stillMissingPicture) {
                if (recreateAttempt == 0) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    pushDebugEvent("safeguardRecreate5s")
                    onRequestRecreatePlayer(pos)
                } else {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    if (!latestOnFallbackToLowerQuality(pos, true)) {
                        errorCodeName = "NO_PICTURE_5S"
                        isUnsupportedCodecFailure = true
                        errorMessage = strings.videoMayNotBeSupported
                        playerState = PlayerUiState.ERROR
                        exoPlayer.pause()
                        pushDebugEvent("noPictureAfterRecreate")
                    }
                }
            }
        }
    }

    DisposableEffect(exoPlayer, episodeToken) {
        var activeToken = episodeToken
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                if (activeToken != episodeToken) return
                isPlaying = playing
                if (playing) {
                    if (exoPlayer.videoSize.width > 0 && exoPlayer.videoSize.height > 0) {
                        firstFrameRendered = true
                    }
                    playerState = PlayerUiState.PLAYING
                    pushDebugEvent("onIsPlaying(true)")
                } else if (exoPlayer.playbackState == Player.STATE_READY) {
                    playerState = PlayerUiState.PAUSED
                    pushDebugEvent("onIsPlaying(false)")
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (activeToken != episodeToken) return
                autoplayWhenReady = playWhenReady
            }

            override fun onRenderedFirstFrame() {
                if (activeToken != episodeToken) return
                firstFrameRendered = true
                pushDebugEvent("onRenderedFirstFrame")
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (activeToken != episodeToken) return
                videoWidth = size.width
                videoHeight = size.height
                if (size.width > 0 && size.height > 0) {
                    if (exoPlayer.isPlaying) firstFrameRendered = true
                    pushDebugEvent("videoSize(${size.width}x${size.height})")
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (activeToken != episodeToken) return
                var hasVideoGroup = false
                var supportedVideo = false
                var audioSelected = false
                for (group in tracks.groups) {
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> {
                            hasVideoGroup = true
                            if (group.isSupported) supportedVideo = true
                        }
                        C.TRACK_TYPE_AUDIO -> {
                            if (group.isSelected || group.isSupported) audioSelected = true
                        }
                    }
                }
                hasActiveAudioTrack = audioSelected
                if (hasVideoGroup && !supportedVideo) {
                    hasUnsupportedVideoTrack = true
                }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (activeToken != episodeToken) return
                val realDur = exoPlayer.duration
                if (realDur != C.TIME_UNSET && realDur > 0L) {
                    durationMs = realDur
                }
                if (latestIsOfflineFile ||
                    exoPlayer.playbackState == Player.STATE_READY ||
                    exoPlayer.playbackState == Player.STATE_ENDED ||
                    realDur > 0L
                ) {
                    isMediaSeekable = latestIsOfflineFile || exoPlayer.isCurrentMediaItemSeekable
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (activeToken != episodeToken) return
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    isSeeking = false
                    lastKnownPositionMs = newPosition.positionMs.coerceAtLeast(0L)
                    pushDebugEvent("onSeeked(${lastKnownPositionMs / 1000}s)")
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (activeToken != episodeToken) return
                val idx = exoPlayer.currentMediaItemIndex
                if (idx != currentPartIndex) {
                    onPartChanged(idx)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (activeToken != episodeToken) return
                exoPlaybackState = playbackState
                when (playbackState) {
                    Player.STATE_IDLE -> {
                        if (errorMessage == null) playerState = PlayerUiState.IDLE
                        pushDebugEvent("state(IDLE)")
                    }
                    Player.STATE_BUFFERING -> {
                        playerState = if (firstFrameRendered) PlayerUiState.BUFFERING else PlayerUiState.LOADING
                        pushDebugEvent("state(BUFFERING)")
                    }
                    Player.STATE_READY -> {
                        isMediaSeekable = latestIsOfflineFile || exoPlayer.isCurrentMediaItemSeekable
                        val realDur = exoPlayer.duration
                        if (realDur != C.TIME_UNSET && realDur > 0L) {
                            durationMs = realDur
                        }
                        val vSize = exoPlayer.videoSize
                        if (vSize.width > 0 && vSize.height > 0) {
                            videoWidth = vSize.width
                            videoHeight = vSize.height
                            if (exoPlayer.isPlaying) firstFrameRendered = true
                        }
                        if (!appliedInitialResume) {
                            appliedInitialResume = true
                            if (initialResumeMs > 1000L) {
                                exoPlayer.seekTo(initialResumeMs)
                            }
                        } else if (lastKnownPositionMs > 1000L && retryCount > 0) {
                            exoPlayer.seekTo(lastKnownPositionMs)
                        }
                        isSeeking = false
                        if (autoplayWhenReady && !exoPlayer.playWhenReady) {
                            exoPlayer.playWhenReady = true
                            exoPlayer.play()
                        }
                        playerState = if (exoPlayer.isPlaying) PlayerUiState.PLAYING else PlayerUiState.READY
                        pushDebugEvent("state(READY ${videoWidth}x${videoHeight})")
                    }
                    Player.STATE_ENDED -> {
                        isSeeking = false
                        playerState = PlayerUiState.PAUSED
                        pushDebugEvent("state(ENDED)")
                        val isLastPart = exoPlayer.currentMediaItemIndex >= (exoPlayer.mediaItemCount - 1).coerceAtLeast(0)
                        if (isLastPart) {
                            when (resolveNextEpisodeAction(
                                hasNextEpisode = latestHasNext,
                                isOnline = latestIsNetworkOnline,
                                isNextDownloaded = latestIsNextDownloaded
                            )) {
                                NextEpisodeAction.PLAY_NEXT -> autoPlayCountdown = 3
                                NextEpisodeAction.OFFLINE_EXIT_TO_DOWNLOADS -> {
                                    latestOnExitOfflineToDownloads(latestStrings.nextEpisodeNotDownloaded)
                                }
                                NextEpisodeAction.NONE -> Unit
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (activeToken != episodeToken) return
                isSeeking = false
                errorCodeName = error.errorCodeName
                pushDebugEvent("error(${error.errorCodeName})")

                val dlEntry = latestDownloadedEntry
                if (latestIsOfflineFile && dlEntry != null) {
                    errorMessage = latestStrings.downloadDamaged
                    playerState = PlayerUiState.ERROR
                    latestOnDamagedLocalFile(dlEntry)
                    return
                }

                if (!latestIsOfflineFile) {
                    latestOnProbeReachability(mediaUrl)
                }

                if (!latestIsOfflineFile && !latestIsNetworkOnline) {
                    // Stay ready to resume cleanly from lastKnownPositionMs once internet returns
                    lastKnownPositionMs = exoPlayer.currentPosition.coerceAtLeast(lastKnownPositionMs)
                    playerState = PlayerUiState.BUFFERING
                    return
                }

                val resumeAt = exoPlayer.currentPosition.coerceAtLeast(lastKnownPositionMs)
                lastKnownPositionMs = resumeAt
                pendingRecoverError = error
                recoverErrorNonce += 1
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            activeToken = ""
            val posSec = (exoPlayer.currentPosition / 1000L).coerceAtLeast(0L)
            val durSec = (exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs) / 1000L
            if (posSec > 0L) latestOnSaveProgress(latestEpisode, posSec, durSec.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.clearVideoSurface()
            exoPlayer.release()
        }
    }

    LaunchedEffect(recoverErrorNonce) {
        val error = pendingRecoverError ?: return@LaunchedEffect
        if (recoverErrorNonce <= 0) return@LaunchedEffect
        val resumeAt = lastKnownPositionMs.coerceAtLeast(exoPlayer.currentPosition)
        val activeUrl = pendingRedirectOverride?.resolvedUrl?.takeIf { it.isNotBlank() } ?: mediaUrl

        val needsStreamInspection = !isOfflineFile && !inspectedOnError && (
            error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
            )

        if (needsStreamInspection) {
            inspectedOnError = true
            val probed = withTimeoutOrNull(3_500L) {
                VideoSourceResolver.inspectStream(activeUrl)
            }
            if (probed != null) {
                if (probed.kind == ResolvedMediaKind.EMBED_PAGE) {
                    onSwitchToEmbed()
                    return@LaunchedEffect
                }
                val sameUrlAndMime = probed.resolvedUrl == activeUrl && probed.mimeType == mimeType
                if (!sameUrlAndMime) {
                    pendingRedirectOverride = probed
                    return@LaunchedEffect
                }
            }
        }

        if (retryCount < 2 &&
            error.errorCode != PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE
        ) {
            retryCount += 1
            playerState = PlayerUiState.BUFFERING
            delay(800L * retryCount)
            internalPrepareNonce += 1
            return@LaunchedEffect
        }

        if (!isOfflineFile && onFallbackToLowerQuality(resumeAt, autoplayWhenReady)) {
            pushDebugEvent("autoFallbackOnError")
            return@LaunchedEffect
        }

        errorMessage = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE -> strings.notDirectVideoError
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> strings.videoMayNotBeSupported
            else -> strings.playbackErrorTitle
        }
        playerState = PlayerUiState.ERROR
    }

    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            delay(1200L)
            isSeeking = false
        }
    }

    LaunchedEffect(exoPlayer, episodeToken) {
        var lastSaveTick = System.currentTimeMillis()
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (pos > 0L) lastKnownPositionMs = pos
            val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs

            val now = System.currentTimeMillis()
            if (isPlaying && now - lastSaveTick >= 10_000L) {
                lastSaveTick = now
                if (pos >= 1000L) latestOnSaveProgress(latestEpisode, pos / 1000L, (dur / 1000L).coerceAtLeast(0L))
            }
            if (!isOfflineFile && exoPlayer.playbackState == Player.STATE_BUFFERING && !isDoubleTapSeeking) {
                bufferingStallSeconds += 1
                if (bufferingStallSeconds == 4) {
                    latestOnProbeReachability(mediaUrl)
                }
            } else {
                bufferingStallSeconds = 0
            }
            delay(1000L)
        }
    }

    // Auto-resume streaming from lastKnownPositionMs if connection returns after dropping mid-stream
    LaunchedEffect(isNetworkOnline, isOfflineFile, episodeToken) {
        if (!prevOnlineState && isNetworkOnline && !isOfflineFile) {
            val resumeAt = lastKnownPositionMs.coerceAtLeast(exoPlayer.currentPosition)
            errorCodeName = null
            errorMessage = null
            retryCount = 0
            appliedInitialResume = true
            exoPlayer.prepare()
            if (resumeAt > 1000L) {
                exoPlayer.seekTo(resumeAt)
            }
            exoPlayer.playWhenReady = autoplayWhenReady
            if (autoplayWhenReady) exoPlayer.play()
        }
        prevOnlineState = isNetworkOnline
    }

    val lowerQualitySource = remember(sources, selectedSource) {
        findLowerQualitySource(sources, selectedSource)
    }
    LaunchedEffect(isSpinning, lowerQualitySource) {
        if (isSpinning && lowerQualitySource != null) {
            delay(6000L)
            if (isSpinning) showLowQualityHint = true
        } else {
            showLowQualityHint = false
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isSpinning, isLocked, showSpeedMenu, showQualityMenu, showMoreMenu, isSeeking) {
        if (controlsVisible && !isLocked && !showSpeedMenu && !showQualityMenu && !showMoreMenu && !isSeeking && (isPlaying || isSpinning)) {
            delay(if (isSpinning && !isPlaying) 2500L else 3000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(autoPlayCountdown, canGoNext, isNetworkOnline, isNextDownloaded) {
        if (autoPlayCountdown >= 0 && hasNext && !isNetworkOnline && !isNextDownloaded) {
            autoPlayCountdown = -1
            onExitOfflineToDownloads(strings.nextEpisodeNotDownloaded)
            return@LaunchedEffect
        }
        if (autoPlayCountdown > 0) {
            delay(1000L)
            autoPlayCountdown -= 1
        } else if (autoPlayCountdown == 0) {
            autoPlayCountdown = -1
            onNextEpisode()
        }
    }

    LaunchedEffect(doubleTapNonce) {
        if (doubleTapNonce > 0) {
            delay(750L)
            doubleTapSide = 0
            doubleTapAccumSec = 0
            pendingSeekTargetMs = -1L
            delay(250L)
            isDoubleTapSeeking = false
        }
    }

    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(850L)
            gestureHudLabel = null
        }
    }

    val effectiveControlsVisible = computeEffectiveControlsVisibleForSeek(
        controlsVisible = controlsVisible,
        isPlaying = isPlaying,
        isSpinning = isSpinning,
        isDoubleTapSeeking = isDoubleTapSeeking,
        isLocked = isLocked
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Single TextureView-backed PlayerView inside Compose (never reused across episodes)
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.exo_texture_player_view, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { pv ->
                if (pv.player !== exoPlayer) {
                    pv.player = exoPlayer
                }
                pv.keepScreenOn = isPlaying || isSpinning
            },
            onRelease = { pv ->
                pv.player = null
            },
            modifier = Modifier.fillMaxSize()
        )

        // Poster fallback is completely removed from composition once new video fires playing + ready + width > 0
        if (!revealVideoLayer) {
            VideoPosterFallback(
                episodeThumbnailUrl = episodeThumbnailUrl,
                animePosterUrl = animePosterUrl,
                episodeTitle = episodeTitle,
                modifier = Modifier.fillMaxSize()
            )
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }

        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("player_gesture_surface")
                    .pointerInput(episodeToken) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                            },
                            onDoubleTap = { offset ->
                                if (latestIsLocked) return@detectTapGestures
                                val liveDur = resolveLiveDurationMs()
                                val liveSeekable = resolveLiveSeekable()
                                if (liveDur <= 0L) {
                                    if ((latestExoPlaybackState == Player.STATE_READY || latestExoPlaybackState == Player.STATE_ENDED) &&
                                        !liveSeekable
                                    ) {
                                        latestOnShowToast(latestStrings.seekDisabledToast)
                                    }
                                    return@detectTapGestures
                                }
                                if (!liveSeekable) {
                                    latestOnShowToast(latestStrings.seekDisabledToast)
                                    return@detectTapGestures
                                }
                                val isRight = offset.x > size.width / 2f
                                val newSide = if (isRight) 1 else -1
                                val stepSec = if (isRight) 10 else -10
                                doubleTapAccumSec = accumulateDoubleTapSeconds(
                                    currentSide = doubleTapSide,
                                    newSide = newSide,
                                    currentAccumSec = if (doubleTapNonce > 0) doubleTapAccumSec else 0,
                                    stepSec = stepSec
                                )
                                doubleTapSide = newSide
                                isDoubleTapSeeking = true
                                doubleTapNonce += 1
                                skipByDelta(stepSec * 1000L, isFromDoubleTap = true)
                            }
                        )
                    }
                    .pointerInput(isLocked, isFullscreen) {
                        if (isLocked || !isFullscreen) return@pointerInput
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val isRightSide = change.position.x > size.width / 2f
                            if (isRightSide) {
                                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val step = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                                if (step != 0) {
                                    val nextVol = (currentVol + step).coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                    val pct = ((nextVol * 100f) / maxVolume).toInt()
                                    gestureHudLabel = "${strings.volume}: $pct%"
                                }
                            } else if (activity != null) {
                                val lp = activity.window.attributes
                                val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                val next = (cur - dragAmount / 700f).coerceIn(0.05f, 1.0f)
                                lp.screenBrightness = next
                                activity.window.attributes = lp
                                gestureHudLabel = "${strings.brightness}: ${(next * 100).toInt()}%"
                            }
                        }
                    }
            )
        }

        // Mid-stream connection drop non-blocking banner (keeps buffered segment playing)
        if (!isNetworkOnline && !isOfflineFile && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MidnightBg.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .testTag("player_offline_midstream_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.offlineBannerTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = StarlightWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.openDownloads,
                        style = MaterialTheme.typography.labelSmall,
                        color = SakuraPink,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onGoToDownloads)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("player_offline_go_downloads")
                    )
                }
            }
        }

        if (showLowQualityHint && lowerQualitySource != null && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MidnightBg.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, NeonMagenta),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .clickable {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val keepPlay = exoPlayer.playWhenReady || exoPlayer.isPlaying
                        onSelectSource(lowerQualitySource, pos, keepPlay)
                        showLowQualityHint = false
                    }
            ) {
                Text(
                    text = "${strings.switchLowerQualityHint} (${lowerQualitySource.quality})",
                    style = MaterialTheme.typography.labelSmall,
                    color = SakuraPink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        val doubleTapIndicatorAlpha by animateFloatAsState(
            targetValue = if (doubleTapSide != 0 && doubleTapAccumSec != 0) 1f else 0f,
            animationSpec = tween(160),
            label = "double_tap_seek_alpha"
        )
        if (doubleTapIndicatorAlpha > 0.01f && doubleTapSide != 0 && doubleTapAccumSec != 0) {
            val isRight = doubleTapSide > 0
            val indicatorText = if (doubleTapAccumSec > 0) "+${doubleTapAccumSec}s" else "${doubleTapAccumSec}s"
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MidnightBg.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 28.dp)
                    .graphicsLayer {
                        alpha = doubleTapIndicatorAlpha
                        scaleX = 0.92f + (0.08f * doubleTapIndicatorAlpha)
                        scaleY = 0.92f + (0.08f * doubleTapIndicatorAlpha)
                    }
                    .testTag("double_tap_seek_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isRight) {
                        Icon(
                            Icons.Filled.Replay10,
                            contentDescription = null,
                            tint = SakuraPink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = indicatorText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StarlightWhite
                    )
                    if (isRight) {
                        Icon(
                            Icons.Filled.Forward10,
                            contentDescription = null,
                            tint = SakuraPink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        gestureHudLabel?.let { label ->
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MidnightBg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, SakuraPink.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (label.startsWith(strings.volume)) Icons.Filled.VolumeUp else Icons.Filled.Brightness6,
                        contentDescription = null,
                        tint = SakuraPink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall, color = StarlightWhite)
                }
            }
        }

        // Clean minimal spinner when controls are hidden during initial loading/buffering
        if (!effectiveControlsVisible && isSpinning && !isInPipMode && errorMessage == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = SakuraPink,
                    trackColor = StarlightWhite.copy(alpha = 0.25f),
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("player_minimal_loading_spinner")
                )
                if (isSlowLoadingNotice) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MidnightBg.copy(alpha = 0.78f),
                        modifier = Modifier.testTag("player_minimal_loading_status")
                    ) {
                        Text(
                            text = strings.slowConnectionStillLoading,
                            style = MaterialTheme.typography.labelSmall,
                            color = SakuraPink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // Error Overlay with Retry + Lower Quality option + Open in Browser
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightBg.copy(alpha = 0.90f))
                    .testTag("player_error_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = errorMessage ?: strings.playbackErrorTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = StarlightWhite
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientButton(
                            text = strings.retry,
                            onClick = {
                                onResetFallbackHistory()
                                errorCodeName = null
                                errorMessage = null
                                isUnsupportedCodecFailure = false
                                retryCount = 0
                                internalPrepareNonce += 1
                                autoplayWhenReady = true
                            },
                            modifier = Modifier.height(36.dp)
                        )
                        if (isUnsupportedCodecFailure && lowerQualitySource != null) {
                            OutlinedButton(
                                onClick = {
                                    onSelectSource(lowerQualitySource, exoPlayer.currentPosition.coerceAtLeast(0L), true)
                                },
                                border = BorderStroke(1.dp, NeonMagenta),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = "${strings.tryLowerQuality} (${lowerQualitySource.quality})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakuraPink
                                )
                            }
                        }
                        if (!isOfflineFile && isNetworkOnline) {
                            OutlinedButton(
                                onClick = onOpenInBrowser,
                                border = BorderStroke(1.dp, GalaxyBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.openInBrowserFallback, style = MaterialTheme.typography.labelSmall, color = StarlightWhite)
                            }
                            if (canStreamOnlineFallback && !isUnsupportedCodecFailure) {
                                TextButton(onClick = onSwitchToEmbed) {
                                    Text(strings.tryEmbedMode, style = MaterialTheme.typography.labelSmall, color = SakuraPink)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto-play next episode countdown (only if online or next episode is downloaded)
        if (autoPlayCountdown > 0 && canGoNext && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GalaxySurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, NeonMagenta),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${strings.autoPlayNextIn} ${autoPlayCountdown}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = SakuraPink
                    )
                    Text(
                        text = nextEpisodeTitle.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = StarlightWhite,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { autoPlayCountdown = -1 }) {
                            Text(strings.cancel, color = LavenderMuted)
                        }
                        GradientButton(
                            text = strings.skipNow,
                            onClick = {
                                autoPlayCountdown = -1
                                onNextEpisode()
                            },
                            modifier = Modifier.height(34.dp)
                        )
                    }
                }
            }
        }

        // Controls Overlay INSIDE the 16:9 / Fullscreen box (forced visible while loading/buffering)
        AnimatedVisibility(
            visible = effectiveControlsVisible && !isInPipMode && errorMessage == null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(14.dp)
                            .clip(CircleShape)
                            .background(MidnightBg.copy(alpha = 0.8f))
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = strings.tapToUnlock, tint = NeonMagenta)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PlayerGradientScrim)
                ) {
                    // Top Bar inside video box
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StarlightWhite)
                        }
                        Text(
                            text = if (isFullscreen) "$animeTitle • $episodeTitle" else episodeTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = StarlightWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isFullscreen) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                IconButton(onClick = onEnterPip) {
                                    Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "PiP", tint = StarlightWhite)
                                }
                            }
                            IconButton(onClick = onOpenReport) {
                                Icon(Icons.Filled.Flag, contentDescription = strings.reportBrokenLink, tint = StarlightWhite)
                            }
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Filled.LockOpen, contentDescription = "Lock", tint = StarlightWhite)
                            }
                        } else {
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = strings.moreOptions, tint = StarlightWhite)
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    modifier = Modifier.background(GalaxySurface)
                                ) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        DropdownMenuItem(
                                            text = { Text("Picture-in-Picture", color = StarlightWhite) },
                                            leadingIcon = { Icon(Icons.Filled.PictureInPictureAlt, null, tint = SakuraPink) },
                                            onClick = {
                                                showMoreMenu = false
                                                onEnterPip()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.controlsLocked, color = StarlightWhite) },
                                        leadingIcon = { Icon(Icons.Filled.Lock, null, tint = SakuraPink) },
                                        onClick = {
                                            showMoreMenu = false
                                            isLocked = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.reportBrokenLink, color = StarlightWhite) },
                                        leadingIcon = { Icon(Icons.Filled.Flag, null, tint = SakuraPink) },
                                        onClick = {
                                            showMoreMenu = false
                                            onOpenReport()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Center Transport Controls (Always enabled & visible during loading, with circular ring spinner)
                    val iconSize = if (isFullscreen) 34.dp else 28.dp
                    val playBtnSize = if (isFullscreen) 60.dp else 48.dp
                    val showPauseIcon = computeShouldShowPauseIcon(
                        isPlaying = isPlaying,
                        isLoadingOrBuffering = isSpinning,
                        autoplayWhenReady = autoplayWhenReady
                    )
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 18.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFullscreen) {
                                Box(
                                    modifier = Modifier.clickable(enabled = hasPrev && !canGoPrev && !isNetworkOnline) {
                                        onShowToast(strings.nextEpisodeNotDownloaded)
                                    }
                                ) {
                                    IconButton(
                                        onClick = onPrevEpisode,
                                        enabled = canGoPrev,
                                        modifier = Modifier.testTag("player_prev_episode")
                                    ) {
                                        Icon(
                                            Icons.Filled.SkipPrevious,
                                            contentDescription = strings.prevEpisode,
                                            tint = if (canGoPrev) StarlightWhite else LavenderMuted.copy(alpha = 0.35f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { skipByDelta(-10_000L, isFromDoubleTap = false) },
                                modifier = Modifier.testTag("player_replay_10")
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "-10s", tint = StarlightWhite, modifier = Modifier.size(iconSize))
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(playBtnSize + 12.dp)
                            ) {
                                if (isSpinning) {
                                    CircularProgressIndicator(
                                        color = SakuraPink,
                                        trackColor = StarlightWhite.copy(alpha = 0.25f),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier
                                            .size(playBtnSize + 10.dp)
                                            .testTag("player_loading_spinner")
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(playBtnSize)
                                        .clip(CircleShape)
                                        .background(BrandGradientBrush)
                                        .clickable(onClick = ::handlePlayPauseClick)
                                        .testTag("player_play_pause_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (showPauseIcon) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (showPauseIcon) strings.pause else strings.play,
                                        tint = StarlightWhite,
                                        modifier = Modifier.size(if (isFullscreen) 34.dp else 28.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { skipByDelta(10_000L, isFromDoubleTap = false) },
                                modifier = Modifier.testTag("player_forward_10")
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "+10s", tint = StarlightWhite, modifier = Modifier.size(iconSize))
                            }
                            if (isFullscreen) {
                                Box(
                                    modifier = Modifier.clickable(enabled = hasNext && !canGoNext && !isNetworkOnline) {
                                        onShowToast(strings.nextEpisodeNotDownloaded)
                                    }
                                ) {
                                    IconButton(
                                        onClick = onNextEpisode,
                                        enabled = canGoNext,
                                        modifier = Modifier.testTag("player_next_episode")
                                    ) {
                                        Icon(
                                            Icons.Filled.SkipNext,
                                            contentDescription = strings.nextEpisode,
                                            tint = if (canGoNext) StarlightWhite else LavenderMuted.copy(alpha = 0.35f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }

                        if (isSpinning) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MidnightBg.copy(alpha = 0.78f),
                                modifier = Modifier.testTag("player_loading_status_pill")
                            ) {
                                Text(
                                    text = if (isSlowLoadingNotice) strings.slowConnectionStillLoading else strings.loading,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSlowLoadingNotice) SakuraPink else StarlightWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Isolated Bottom Timeline + Controls (position ticks NEVER recompose parent Watch page!)
                    PlayerSeekAndTimeBar(
                        exoPlayer = exoPlayer,
                        episodeId = episodeId,
                        mediaUrl = mediaUrl,
                        durationMs = durationMs,
                        isPlaying = isPlaying,
                        isLoading = isSpinning,
                        isSeeking = isSeeking,
                        isSeekable = effectiveSeekable,
                        playbackSpeed = playbackSpeed,
                        selectedSource = selectedSource,
                        sources = sources,
                        partsCount = if (partsList.isNotEmpty()) partsList.size else 1,
                        currentPartIndex = currentPartIndex,
                        onSelectPart = onPartChanged,
                        isFullscreen = isFullscreen,
                        showSpeedMenu = showSpeedMenu,
                        showQualityMenu = showQualityMenu,
                        strings = strings,
                        onSeekRequested = ::performSeek,
                        onSetSeeking = { isSeeking = it },
                        onShowSpeedMenu = { showSpeedMenu = it },
                        onSelectSpeed = { spd ->
                            playbackSpeed = spd
                            exoPlayer.setPlaybackSpeed(spd)
                            showSpeedMenu = false
                        },
                        onShowQualityMenu = { showQualityMenu = it },
                        onSelectSource = { src ->
                            if (src != selectedSource) {
                                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                val keepPlay = exoPlayer.playWhenReady || exoPlayer.isPlaying
                                onSelectSource(src, pos, keepPlay)
                            }
                            showQualityMenu = false
                        },
                        onToggleFullscreen = onToggleFullscreen,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerSeekAndTimeBar(
    exoPlayer: ExoPlayer,
    episodeId: String,
    mediaUrl: String,
    durationMs: Long,
    isPlaying: Boolean,
    isLoading: Boolean,
    isSeeking: Boolean,
    isSeekable: Boolean,
    playbackSpeed: Float,
    selectedSource: VideoSource,
    sources: List<VideoSource>,
    partsCount: Int = 1,
    currentPartIndex: Int = 0,
    onSelectPart: (Int) -> Unit = {},
    isFullscreen: Boolean,
    showSpeedMenu: Boolean,
    showQualityMenu: Boolean,
    strings: AppStrings,
    onSeekRequested: (Long) -> Unit,
    onSetSeeking: (Boolean) -> Unit,
    onShowSpeedMenu: (Boolean) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onShowQualityMenu: (Boolean) -> Unit,
    onSelectSource: (VideoSource) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var positionMs by remember(episodeId, mediaUrl) { mutableLongStateOf(0L) }
    var bufferedMs by remember(episodeId, mediaUrl) { mutableLongStateOf(0L) }
    var dragPreviewMs by remember(episodeId, mediaUrl) { mutableFloatStateOf(0f) }

    LaunchedEffect(exoPlayer, episodeId, mediaUrl, isPlaying, isSeeking) {
        while (true) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            delay(if (isPlaying) 120L else 400L)
        }
    }

    val hasValidDuration = durationMs > 0L
    val maxMs = durationMs.coerceAtLeast(1L).toFloat()
    val displayPos = if (isSeeking) dragPreviewMs else positionMs.toFloat().coerceIn(0f, maxMs)
    val bufferedFrac = if (hasValidDuration) (bufferedMs.toFloat() / maxMs).coerceIn(0f, 1f) else 0f

    Column(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(StarlightWhite.copy(alpha = 0.22f))
            ) {
                if (!hasValidDuration && isLoading) {
                    LinearProgressIndicator(
                        color = NeonMagenta,
                        trackColor = Color.Transparent,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bufferedFrac)
                            .fillMaxHeight()
                            .background(SakuraPink.copy(alpha = 0.55f))
                    )
                }
            }

            Slider(
                value = if (hasValidDuration) displayPos else 0f,
                onValueChange = {
                    if (hasValidDuration && isSeekable) {
                        onSetSeeking(true)
                        dragPreviewMs = it
                    }
                },
                onValueChangeFinished = {
                    if (hasValidDuration && isSeekable) {
                        onSeekRequested(dragPreviewMs.toLong())
                    }
                },
                enabled = hasValidDuration && isSeekable,
                valueRange = 0f..maxMs,
                colors = SliderDefaults.colors(
                    thumbColor = NeonMagenta,
                    activeTrackColor = NeonMagenta,
                    inactiveTrackColor = Color.Transparent,
                    disabledThumbColor = SakuraPink.copy(alpha = 0.65f),
                    disabledActiveTrackColor = NeonMagenta.copy(alpha = 0.45f)
                ),
                modifier = Modifier.testTag("player_seek_bar")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatMillis(displayPos.toLong())} / ${if (hasValidDuration) formatMillis(durationMs) else "--:--"}",
                style = MaterialTheme.typography.labelSmall,
                color = StarlightWhite,
                modifier = Modifier.testTag("player_time_label")
            )
            Spacer(Modifier.weight(1f))

            // Speed Selector
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onShowSpeedMenu(true) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = strings.speed, tint = SakuraPink, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${playbackSpeed}x", color = StarlightWhite, style = MaterialTheme.typography.labelSmall)
                }
                DropdownMenu(
                    expanded = showSpeedMenu,
                    onDismissRequest = { onShowSpeedMenu(false) },
                    modifier = Modifier.background(GalaxySurface)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                        DropdownMenuItem(
                            text = { Text("${spd}x", color = if (spd == playbackSpeed) NeonMagenta else StarlightWhite) },
                            onClick = { onSelectSpeed(spd) }
                        )
                    }
                }
            }

            // Quality Selector
            if (sources.isNotEmpty()) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onShowQualityMenu(true) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.HighQuality, contentDescription = strings.quality, tint = SakuraPink, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(selectedSource.quality, color = StarlightWhite, style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(
                        expanded = showQualityMenu,
                        onDismissRequest = { onShowQualityMenu(false) },
                        modifier = Modifier.background(GalaxySurface)
                    ) {
                        sources.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src.quality, color = if (src == selectedSource) NeonMagenta else StarlightWhite) },
                                onClick = { onSelectSource(src) }
                            )
                        }
                    }
                }
            }

            // Part Selector
            if (partsCount > 1) {
                var showPartsMenu by remember { mutableStateOf(false) }
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showPartsMenu = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("P${currentPartIndex + 1}/$partsCount", color = NeonMagenta, style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(
                        expanded = showPartsMenu,
                        onDismissRequest = { showPartsMenu = false },
                        modifier = Modifier.background(GalaxySurface)
                    ) {
                        for (p in 0 until partsCount) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Part ${p + 1}",
                                        color = if (p == currentPartIndex) NeonMagenta else StarlightWhite
                                    )
                                },
                                onClick = {
                                    onSelectPart(p)
                                    showPartsMenu = false
                                }
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(36.dp).testTag("player_fullscreen_button")
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = "Fullscreen",
                    tint = StarlightWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoPosterFallback(
    episodeThumbnailUrl: String,
    animePosterUrl: String,
    episodeTitle: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thumbFailed by remember(episodeThumbnailUrl) { mutableStateOf(episodeThumbnailUrl.isBlank()) }
    var posterFailed by remember(animePosterUrl) { mutableStateOf(animePosterUrl.isBlank()) }

    val activeUrl = when {
        !thumbFailed -> episodeThumbnailUrl
        !posterFailed -> animePosterUrl
        else -> ""
    }

    Box(
        modifier = modifier.background(PosterFallbackRadial),
        contentAlignment = Alignment.Center
    ) {
        if (activeUrl.isNotBlank()) {
            val imageRequest = remember(activeUrl) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .size(560, 315)
                    .precision(Precision.INEXACT)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = episodeTitle,
                contentScale = ContentScale.Crop,
                onError = {
                    if (!thumbFailed && activeUrl == episodeThumbnailUrl) {
                        thumbFailed = true
                    } else if (!posterFailed && activeUrl == animePosterUrl) {
                        posterFailed = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = episodeTitle,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape),
                alpha = 0.7f
            )
        }
    }
}

@Composable
private fun EmbedFramePlayer(
    url: String,
    episodeTitle: String,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    strings: AppStrings,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    val context = LocalContext.current
    val webViewSupported = remember { DeviceCapabilityDetector.isWebViewAvailable(context) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewFailed by remember(url) { mutableStateOf(!webViewSupported) }
    var reloadNonce by remember(url) { mutableIntStateOf(0) }
    val initialHost = remember(url) { Uri.parse(url).host.orEmpty() }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (!isInPipMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GalaxySurface)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StarlightWhite)
                }
                Text(
                    text = episodeTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = StarlightWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!webViewFailed) {
                    IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload", tint = StarlightWhite)
                    }
                }
                IconButton(onClick = onOpenReport, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Flag, contentDescription = strings.reportBrokenLink, tint = SakuraPink)
                }
                IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = StarlightWhite
                    )
                }
            }
        }

        if (webViewFailed) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(30.dp))
                    Text(
                        text = strings.webViewUnavailable,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StarlightWhite
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (webViewSupported) {
                            OutlinedButton(onClick = {
                                webViewFailed = false
                                reloadNonce += 1
                            }) {
                                Text(strings.retry, color = SakuraPink)
                            }
                        }
                        GradientButton(
                            text = strings.openInBrowserFallback,
                            onClick = onOpenInBrowser,
                            modifier = Modifier.height(38.dp)
                        )
                    }
                }
            }
        } else {
            key(url, reloadNonce) {
                AndroidView(
                    factory = { ctx ->
                        runCatching {
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mediaPlaybackRequiresUserGesture = false
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    setSupportMultipleWindows(false)
                                    javaScriptCanOpenWindowsAutomatically = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val reqUri = request?.url ?: return true
                                        val scheme = reqUri.scheme.orEmpty().lowercase()
                                        if (scheme != "http" && scheme != "https") return true
                                        val reqHost = reqUri.host.orEmpty()
                                        return initialHost.isNotBlank() && !reqHost.endsWith(initialHost)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            webViewFailed = true
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        webViewFailed = true
                                        return true
                                    }
                                }
                                tag = url
                                loadUrl(url)
                                webViewRef = this
                            }
                        }.getOrElse {
                            webViewFailed = true
                            android.view.View(ctx)
                        }
                    },
                    onRelease = { view ->
                        if (view is WebView) {
                            runCatching {
                                view.stopLoading()
                                view.loadUrl("about:blank")
                                view.clearHistory()
                                view.removeAllViews()
                                view.destroy()
                            }
                        }
                        if (webViewRef === view) webViewRef = null
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

internal fun shouldRevealVideoSurface(
    firstFrameRendered: Boolean,
    isPlaying: Boolean,
    playbackStateReady: Boolean = true,
    videoWidth: Int,
    videoHeight: Int
): Boolean = videoWidth > 0 && videoHeight > 0 && (firstFrameRendered || (playbackStateReady && isPlaying))

internal fun computeEffectiveSeekable(
    isOfflineFile: Boolean,
    isMediaSeekable: Boolean,
    exoPlaybackState: Int,
    linkCheckResult: LinkTestResult?
): Boolean = when {
    isOfflineFile -> true
    exoPlaybackState == Player.STATE_READY || exoPlaybackState == Player.STATE_ENDED -> isMediaSeekable
    else -> isMediaSeekable && (linkCheckResult?.let {
        if (it.statusCode in 200..299) it.isSeekable else true
    } ?: true)
}

internal fun shouldShowControlsDuringPlayback(
    controlsVisible: Boolean,
    @Suppress("UNUSED_PARAMETER") isPlaying: Boolean,
    @Suppress("UNUSED_PARAMETER") isLoadingOrBuffering: Boolean,
    @Suppress("UNUSED_PARAMETER") isLocked: Boolean
): Boolean = controlsVisible

internal fun computeShouldShowPauseIcon(
    isPlaying: Boolean,
    isLoadingOrBuffering: Boolean,
    autoplayWhenReady: Boolean
): Boolean = isPlaying || (isLoadingOrBuffering && autoplayWhenReady)

internal fun isZeroVideoDimensionsWithAudio(
    isPlaying: Boolean,
    videoWidth: Int,
    videoHeight: Int,
    hasAudioTrack: Boolean
): Boolean = isPlaying && hasAudioTrack && (videoWidth <= 0 || videoHeight <= 0)

internal fun clampSeekTargetMs(
    targetMs: Long,
    durationMs: Long,
    edgeGuardMs: Long = 250L
): Long {
    val dur = durationMs.coerceAtLeast(0L)
    return if (dur > edgeGuardMs) targetMs.coerceIn(0L, dur - edgeGuardMs) else targetMs.coerceAtLeast(0L)
}

internal fun pickInitialSource(sources: List<VideoSource>, isSlowConnection: Boolean): VideoSource {
    if (sources.isEmpty()) return VideoSource(quality = "Auto", url = "", type = "direct")
    if (isSlowConnection) {
        return sources.firstOrNull { it.quality == "360p" }
            ?: sources.firstOrNull { it.quality == "480p" }
            ?: sources.first()
    }
    return sources.firstOrNull { it.quality == "Auto" }
        ?: sources.firstOrNull { it.quality == "720p" }
        ?: sources.firstOrNull { it.quality == "1080p" }
        ?: sources.first()
}

internal fun findLowerQualitySource(sources: List<VideoSource>, current: VideoSource): VideoSource? {
    val rank = mapOf("1080p" to 4, "720p" to 3, "480p" to 2, "360p" to 1, "Auto" to 3)
    val curRank = rank[current.quality] ?: 3
    return sources
        .filter { it != current && (rank[it.quality] ?: 0) < curRank }
        .maxByOrNull { rank[it.quality] ?: 0 }
}

internal fun findNextFallbackSource(
    sources: List<VideoSource>,
    current: VideoSource,
    triedUrls: Set<String>
): VideoSource? {
    val rank = mapOf("1080p" to 4, "Auto" to 4, "720p" to 3, "480p" to 2, "360p" to 1)
    val curUrl = current.url.trim()
    val curRank = rank[current.quality] ?: 3
    val candidates = sources.filter { src ->
        val url = src.url.trim()
        url.isNotBlank() && url != curUrl && !triedUrls.contains(url)
    }
    if (candidates.isEmpty()) return null
    return candidates
        .filter { (rank[it.quality] ?: 0) < curRank }
        .maxByOrNull { rank[it.quality] ?: 0 }
        ?: candidates
            .filter { (rank[it.quality] ?: 0) <= curRank }
            .maxByOrNull { rank[it.quality] ?: 0 }
}

internal enum class NextEpisodeAction {
    PLAY_NEXT, OFFLINE_EXIT_TO_DOWNLOADS, NONE
}

internal fun resolveVerifiedDownloadedIds(
    downloadedEpisodes: List<DownloadedEpisode>,
    fileExists: (String) -> Boolean = { path -> path.isNotBlank() && File(path).exists() }
): Set<String> = downloadedEpisodes
    .asSequence()
    .filter { it.verified && fileExists(it.filePath) }
    .map { it.episodeId }
    .toSet()

internal fun canSelectEpisodeForPlayback(
    episodeId: String,
    isOnline: Boolean,
    verifiedDownloadedIds: Set<String>
): Boolean = isOnline || verifiedDownloadedIds.contains(episodeId)

internal fun resolveNextEpisodeAction(
    hasNextEpisode: Boolean,
    isOnline: Boolean,
    isNextDownloaded: Boolean
): NextEpisodeAction = when {
    !hasNextEpisode -> NextEpisodeAction.NONE
    isOnline || isNextDownloaded -> NextEpisodeAction.PLAY_NEXT
    else -> NextEpisodeAction.OFFLINE_EXIT_TO_DOWNLOADS
}

internal fun accumulateDoubleTapSeconds(
    currentSide: Int,
    newSide: Int,
    currentAccumSec: Int,
    stepSec: Int
): Int = if (currentSide == newSide) currentAccumSec + stepSec else stepSec

internal fun computeEffectiveControlsVisibleForSeek(
    controlsVisible: Boolean,
    isPlaying: Boolean,
    isSpinning: Boolean,
    isDoubleTapSeeking: Boolean,
    isLocked: Boolean
): Boolean = shouldShowControlsDuringPlayback(
    controlsVisible = controlsVisible,
    isPlaying = isPlaying,
    isLoadingOrBuffering = isSpinning && !isDoubleTapSeeking,
    isLocked = isLocked
)

internal fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
