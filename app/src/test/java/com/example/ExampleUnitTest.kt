package com.example

import android.os.Build
import androidx.media3.common.Player
import com.example.model.AnimeItem
import com.example.model.AnimeSearchStat
import com.example.model.AppSettings
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.DownloadedEpisode
import com.example.model.SearchSortOption
import com.example.model.SearchStat
import com.example.model.VideoSource
import com.example.ui.filterAndRankSearch
import com.example.ui.rankRelatedAnime
import com.example.ui.screens.NextEpisodeAction
import com.example.ui.screens.accumulateDoubleTapSeconds
import com.example.ui.screens.canSelectEpisodeForPlayback
import com.example.ui.screens.clampSeekTargetMs
import com.example.ui.screens.computeEffectiveControlsVisibleForSeek
import com.example.ui.screens.computeEffectiveSeekable
import com.example.ui.screens.computeShouldShowPauseIcon
import com.example.ui.screens.findLowerQualitySource
import com.example.ui.screens.findNextFallbackSource
import com.example.ui.screens.formatMillis
import com.example.ui.screens.isZeroVideoDimensionsWithAudio
import com.example.ui.screens.pickInitialSource
import com.example.ui.screens.resolveNextEpisodeAction
import com.example.ui.screens.resolveVerifiedDownloadedIds
import com.example.ui.screens.shouldRevealVideoSurface
import com.example.ui.screens.shouldShowControlsDuringPlayback
import androidx.media3.common.MimeTypes
import com.example.util.DeviceCapabilityDetector
import com.example.util.DownloadNotificationHelper
import com.example.util.LinkTestResult
import com.example.util.LiveSearchSuggestion
import com.example.util.NetworkMonitor
import com.example.util.OkHttpMediaDataSource
import com.example.util.ResolvedMediaKind
import com.example.util.SearchEngine
import com.example.util.StreamProgressMonitor
import com.example.util.VideoSourceResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun genreNormalizationFormatsTitleCaseAndDeduplicatesCaseInsensitiveKeys() {
        assertEquals("Dark Fantasy", ContentSanitizer.formatGenreDisplay("  dark   fantasy "))
        assertEquals("Sci-fi", ContentSanitizer.formatGenreDisplay("sci-fi"))
        assertEquals("isekai", ContentSanitizer.normalizeGenreKey(" ISEKAI "))
        assertEquals("", ContentSanitizer.formatGenreDisplay("   "))
    }

    @Test
    fun detectSourceTypeIdentifiesDirectAndEmbedCorrectly() {
        assertEquals("direct", ContentSanitizer.detectSourceType("https://cdn.example.com/ep1.mp4?token=abc"))
        assertEquals("direct", ContentSanitizer.detectSourceType("https://cdn.example.com/hls/master.m3u8"))
        assertEquals("direct", ContentSanitizer.detectSourceType("https://cdn.example.com/stream/episode1"))
        assertEquals("embed", ContentSanitizer.detectSourceType("https://youtube.com/watch?v=123", "direct"))
        assertEquals("embed", ContentSanitizer.detectSourceType("https://player.example.org/e/123", "embed"))
    }

    @Test
    fun sanitizeGenresDropsLongDescriptionsFlagsLegacyAndKeepsValidTags() {
        val longDescription = "An exiled knight awakens inside a cursed labyrinth and vows to protect the last sky city."
        val raw = listOf("  dark  fantasy ", "DARK FANTASY", longDescription, "Line1\nLine2", "Action")
        assertTrue(ContentSanitizer.hasInvalidLegacyGenres(raw))
        val clean = ContentSanitizer.sanitizeGenresList(raw)
        assertEquals(listOf("Dark Fantasy", "Action"), clean)
        assertFalse(ContentSanitizer.hasInvalidLegacyGenres(clean))

        val anime = AnimeItem(description = longDescription, genres = clean)
        assertEquals(longDescription, anime.description)
        assertEquals(listOf("Dark Fantasy", "Action"), anime.genres)
    }

    @Test
    fun detectMimeTypeAndExtensionResolveContainersAndHeaders() {
        assertEquals("video/webm", ContentSanitizer.detectMimeType("https://cdn.example.com/video.webm?t=1"))
        assertEquals("video/x-matroska", ContentSanitizer.detectMimeType("https://cdn.example.com/ep", "video/x-matroska; codecs=avc1"))
        assertEquals("application/vnd.apple.mpegurl", ContentSanitizer.detectMimeType("https://cdn.example.com/master.m3u8"))
        assertEquals("webm", ContentSanitizer.detectFileExtension("video/webm", "https://cdn.example.com/ep"))
        assertEquals("mkv", ContentSanitizer.detectFileExtension("video/x-matroska", "https://cdn.example.com/ep.mkv"))
        assertEquals("mp4", ContentSanitizer.detectFileExtension("video/mp4", "https://cdn.example.com/stream"))
    }

    @Test
    fun seekClampingNeverExceedsDurationOrGoesNegative() {
        assertEquals(0L, clampSeekTargetMs(-5_000L, 120_000L))
        assertEquals(60_000L, clampSeekTargetMs(60_000L, 120_000L))
        assertEquals(119_750L, clampSeekTargetMs(130_000L, 120_000L))
        assertEquals(15_000L, clampSeekTargetMs(15_000L, 0L))
    }

    @Test
    fun episodeSwitchVideoRevealAndCodecChecksBehaveCorrectly() {
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = false, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = true, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = false, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = true, playbackStateReady = false, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = true, playbackStateReady = false, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = false, playbackStateReady = false, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = false, playbackStateReady = true, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = true, playbackStateReady = true, videoWidth = 1280, videoHeight = 720))

        assertTrue(isZeroVideoDimensionsWithAudio(isPlaying = true, videoWidth = 0, videoHeight = 0, hasAudioTrack = true))
        assertFalse(isZeroVideoDimensionsWithAudio(isPlaying = true, videoWidth = 1920, videoHeight = 1080, hasAudioTrack = true))
        assertFalse(isZeroVideoDimensionsWithAudio(isPlaying = false, videoWidth = 0, videoHeight = 0, hasAudioTrack = true))
    }

    @Test
    fun deviceCapabilityDetectorEvaluatesLowEndProperly() {
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 3800L, cpuCores = 8, isLowRamFlag = false))
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 6000L, cpuCores = 4, isLowRamFlag = false))
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 8000L, cpuCores = 8, isLowRamFlag = true))
        assertFalse(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 8000L, cpuCores = 8, isLowRamFlag = false, slowStartupMs = 200L))
        assertFalse(AppSettings().autoDownloadEnabled)
    }

    @Test
    fun loadingControlsRespectToggleAndPlayButtonReflectsActiveIntent() {
        assertTrue(shouldShowControlsDuringPlayback(controlsVisible = true, isPlaying = false, isLoadingOrBuffering = true, isLocked = false))
        assertFalse(shouldShowControlsDuringPlayback(controlsVisible = false, isPlaying = false, isLoadingOrBuffering = true, isLocked = false))
        assertFalse(shouldShowControlsDuringPlayback(controlsVisible = false, isPlaying = true, isLoadingOrBuffering = false, isLocked = false))

        assertTrue(computeShouldShowPauseIcon(isPlaying = false, isLoadingOrBuffering = true, autoplayWhenReady = true))
        assertFalse(computeShouldShowPauseIcon(isPlaying = false, isLoadingOrBuffering = true, autoplayWhenReady = false))
        assertTrue(computeShouldShowPauseIcon(isPlaying = true, isLoadingOrBuffering = false, autoplayWhenReady = true))
    }

    @Test
    fun qualitySelectionRespectsSlowNetworkAndFindsLowerTier() {
        val q1080 = VideoSource("1080p", "https://cdn.example.com/1080.mp4", "direct")
        val q720 = VideoSource("720p", "https://cdn.example.com/720.mp4", "direct")
        val q480 = VideoSource("480p", "https://cdn.example.com/480.mp4", "direct")
        val q360 = VideoSource("360p", "https://cdn.example.com/360.mp4", "direct")
        val sources = listOf(q1080, q720, q480, q360)

        assertEquals(q360, pickInitialSource(sources, isSlowConnection = true))
        assertEquals(q720, pickInitialSource(sources, isSlowConnection = false))
        assertEquals(q720, findLowerQualitySource(sources, q1080))
        assertEquals(q360, findLowerQualitySource(sources, q480))
        assertNull(findLowerQualitySource(sources, q360))

        val tried = mutableSetOf(q1080.url)
        val firstFallback = findNextFallbackSource(sources, q1080, tried)
        assertEquals(q720, firstFallback)
        tried.add(q720.url)
        val secondFallback = findNextFallbackSource(sources, q720, tried)
        assertEquals(q480, secondFallback)
        tried.add(q480.url)
        val thirdFallback = findNextFallbackSource(sources, q480, tried)
        assertEquals(q360, thirdFallback)
        tried.add(q360.url)
        assertNull(findNextFallbackSource(sources, q360, tried))
    }

    @Test
    fun formatMillisHandlesMinutesAndHours() {
        assertEquals("00:00", formatMillis(0L))
        assertEquals("04:05", formatMillis(245_000L))
        assertEquals("1:01:02", formatMillis(3_662_000L))
    }

    @Test
    fun searchMatchesBothTitleAndFreeTextGenresWithPrefixPriority() {
        val catalog = listOf(
            AnimeItem(id = "1", title = "Galaxy Blade", genres = listOf("Action", "Mecha")),
            AnimeItem(id = "2", title = "Shadow Garden", genres = listOf("Isekai", "Dark Fantasy")),
            AnimeItem(id = "3", title = "Zero Hour", genres = listOf("Psychological", "Mystery")),
            AnimeItem(id = "4", title = "Moonlight", genres = listOf("Romance", "Drama"))
        )

        val isekaiResults = filterAndRankSearch(catalog, "isek")
        assertEquals(listOf("2"), isekaiResults.map { it.id })

        val darkResults = filterAndRankSearch(catalog, "dark")
        assertEquals(listOf("2"), darkResults.map { it.id })

        val bladeResults = filterAndRankSearch(catalog, "blade")
        assertEquals(listOf("1"), bladeResults.map { it.id })
        assertTrue(filterAndRankSearch(catalog, "   ").isEmpty())
    }

    @Test
    fun relatedAnimeScoresSharedGenresHigherThanCategoriesAndExcludesSelf() {
        val current = AnimeItem(
            id = "cur",
            title = "Current",
            genres = listOf("Isekai", "Dark Fantasy", "Action"),
            categoryIds = listOf("cat_top")
        )
        val bothMatch = AnimeItem(
            id = "both",
            title = "Two Shared Genres",
            genres = listOf("dark fantasy", "ACTION"),
            categoryIds = emptyList(),
            rating = 7.0
        )
        val oneGenre = AnimeItem(
            id = "one_g",
            title = "One Shared Genre",
            genres = listOf("Isekai"),
            categoryIds = listOf("cat_top"),
            rating = 8.0
        )
        val catOnly = AnimeItem(
            id = "cat_only",
            title = "Category Only",
            genres = listOf("Comedy"),
            categoryIds = listOf("cat_top"),
            rating = 9.5
        )
        val unrelated = AnimeItem(
            id = "none",
            title = "Unrelated",
            genres = listOf("Sports"),
            categoryIds = emptyList(),
            rating = 9.9
        )

        val ranked = rankRelatedAnime(
            current = current,
            allAnime = listOf(current, unrelated, catOnly, oneGenre, bothMatch),
            limit = 10
        )

        assertFalse(ranked.any { it.id == "cur" })
        assertFalse(ranked.any { it.id == "none" })
        assertEquals(listOf("both", "one_g", "cat_only"), ranked.map { it.id })
    }

    @Test
    fun searchEngineNormalizesQueriesMatchesAllActionAndOrdersSuggestions() {
        assertEquals("solo level", SearchEngine.normalizeQuery("  Solo-Level!!  "))
        assertEquals("solo_leveling", SearchEngine.normalizeStatKey("Solo.Leveling!"))

        val a1 = AnimeItem(
            id = "a1",
            title = "Solo Leveling",
            genres = listOf("Action", "Fantasy"),
            rating = 9.4,
            createdAt = 100L
        )
        val a2 = AnimeItem(
            id = "a2",
            title = "Edge of Solo",
            genres = listOf("Action", "Sci-Fi"),
            rating = 8.2,
            createdAt = 300L
        )
        val a3 = AnimeItem(
            id = "a3",
            title = "Shadow Hunters",
            genres = listOf("Action"),
            description = "Fast sword battles",
            categoryIds = listOf("cat_hot"),
            rating = 9.8,
            createdAt = 200L
        )
        val a4 = AnimeItem(
            id = "a4",
            title = "Sweet Slice",
            genres = listOf("Romance", "Comedy"),
            rating = 9.0,
            createdAt = 400L
        )
        val cats = listOf(Category(id = "cat_hot", name = "Action Hits"))
        val index = SearchEngine.buildIndex(listOf(a2, a3, a1, a4), cats)

        // Ordered live suggestions: startsWith -> contains -> genres/categories
        val soloSuggestions = SearchEngine.buildLiveSuggestions(index, "  SOLO ")
        val animeSuggestions = soloSuggestions.filterIsInstance<LiveSearchSuggestion.AnimeSuggestion>()
        assertEquals(listOf("a1", "a2"), animeSuggestions.map { it.anime.id })

        // Typing "action" yields taxonomy + matching action anime when searching
        val actionResults = SearchEngine.searchResults(index, "  action! ", sortOption = SearchSortOption.RELEVANCE)
        assertEquals(setOf("a1", "a2", "a3"), actionResults.items.map { it.id }.toSet())

        // Sort options: Newest vs Top Rated
        val newest = SearchEngine.searchResults(index, "action", sortOption = SearchSortOption.NEWEST)
        assertEquals(listOf("a2", "a3", "a1"), newest.items.map { it.id })

        val topRated = SearchEngine.searchResults(index, "action", sortOption = SearchSortOption.TOP_RATED)
        assertEquals(listOf("a3", "a1", "a2"), topRated.items.map { it.id })

        // Refine by genre chip
        val refined = SearchEngine.searchResults(index, "action", genreFilter = "Sci-Fi")
        assertEquals(listOf("a2"), refined.items.map { it.id })
    }

    @Test
    fun searchStatsFallbackFillsTrendingAndMostSearchedCleanly() {
        val catalog = listOf(
            AnimeItem(id = "1", title = "Top Rated", rating = 9.8, createdAt = 100L),
            AnimeItem(id = "2", title = "Brand New", rating = 7.5, createdAt = 900L),
            AnimeItem(id = "3", title = "Mid Show", rating = 8.4, createdAt = 400L)
        )

        val fallbackTerms = SearchEngine.buildTrendingTerms(emptyList(), catalog, limit = 10)
        assertEquals(3, fallbackTerms.size)
        assertTrue(fallbackTerms.contains("Top Rated"))
        assertTrue(fallbackTerms.contains("Brand New"))

        val liveStats = listOf(SearchStat(termKey = "isekai", displayTerm = "Isekai", count = 50L))
        val mergedTerms = SearchEngine.buildTrendingTerms(liveStats, catalog, limit = 10)
        assertEquals("Isekai", mergedTerms.first())

        val statsAnime = listOf(AnimeSearchStat(animeId = "3", searchCount = 99L))
        val mostSearched = SearchEngine.buildMostSearchedAnime(statsAnime, catalog, limit = 3)
        assertEquals("3", mostSearched.first().id)
    }

    @Test
    fun notificationPermissionPromptRespectsApiLevelAndSevenDaySnooze() {
        val now = 1_700_000_000_000L
        assertFalse(
            DownloadNotificationHelper.shouldShowPermissionPrompt(
                sdkInt = Build.VERSION_CODES.S,
                hasPermission = false,
                decision = "none",
                dismissedAtMs = 0L,
                nowMs = now
            )
        )
        assertTrue(
            DownloadNotificationHelper.shouldShowPermissionPrompt(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasPermission = false,
                decision = "none",
                dismissedAtMs = 0L,
                nowMs = now
            )
        )
        assertFalse(
            DownloadNotificationHelper.shouldShowPermissionPrompt(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasPermission = false,
                decision = "allowed",
                dismissedAtMs = 0L,
                nowMs = now
            )
        )
        // Dismissed 2 days ago -> stay hidden
        assertFalse(
            DownloadNotificationHelper.shouldShowPermissionPrompt(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasPermission = false,
                decision = "later",
                dismissedAtMs = now - (2L * 24 * 60 * 60 * 1000L),
                nowMs = now
            )
        )
        // Dismissed 7 days ago -> eligible again
        assertTrue(
            DownloadNotificationHelper.shouldShowPermissionPrompt(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                hasPermission = false,
                decision = "later",
                dismissedAtMs = now - DownloadNotificationHelper.SEVEN_DAYS_MS,
                nowMs = now
            )
        )
    }

    @Test
    fun offlineEpisodeGuardPreventsSwitchingToNonDownloadedEpisode() {
        val verified = resolveVerifiedDownloadedIds(
            downloadedEpisodes = listOf(
                DownloadedEpisode(episodeId = "ep1", filePath = "/offline/ep1.mp4", verified = true),
                DownloadedEpisode(episodeId = "ep3", filePath = "/offline/ep3.mp4", verified = false)
            ),
            fileExists = { it == "/offline/ep1.mp4" }
        )
        assertEquals(setOf("ep1"), verified)
        assertTrue(canSelectEpisodeForPlayback("ep1", isOnline = false, verifiedDownloadedIds = verified))
        assertFalse(canSelectEpisodeForPlayback("ep2", isOnline = false, verifiedDownloadedIds = verified))
        assertTrue(canSelectEpisodeForPlayback("ep2", isOnline = true, verifiedDownloadedIds = verified))

        assertEquals(
            NextEpisodeAction.OFFLINE_EXIT_TO_DOWNLOADS,
            resolveNextEpisodeAction(hasNextEpisode = true, isOnline = false, isNextDownloaded = false)
        )
        assertEquals(
            NextEpisodeAction.PLAY_NEXT,
            resolveNextEpisodeAction(hasNextEpisode = true, isOnline = false, isNextDownloaded = true)
        )
        assertEquals(
            NextEpisodeAction.PLAY_NEXT,
            resolveNextEpisodeAction(hasNextEpisode = true, isOnline = true, isNextDownloaded = false)
        )
        assertEquals(
            NextEpisodeAction.NONE,
            resolveNextEpisodeAction(hasNextEpisode = false, isOnline = false, isNextDownloaded = false)
        )
    }

    @Test
    fun doubleTapSeekAccumulatesOnSameSideAndKeepsControlsHidden() {
        val firstRight = accumulateDoubleTapSeconds(currentSide = 0, newSide = 1, currentAccumSec = 0, stepSec = 10)
        assertEquals(10, firstRight)
        val secondRight = accumulateDoubleTapSeconds(currentSide = 1, newSide = 1, currentAccumSec = firstRight, stepSec = 10)
        assertEquals(20, secondRight)
        val switchLeft = accumulateDoubleTapSeconds(currentSide = 1, newSide = -1, currentAccumSec = secondRight, stepSec = -10)
        assertEquals(-10, switchLeft)

        // When user hid controls, they remain hidden even during seek or buffering
        assertFalse(
            computeEffectiveControlsVisibleForSeek(
                controlsVisible = false,
                isPlaying = true,
                isSpinning = true,
                isDoubleTapSeeking = true,
                isLocked = false
            )
        )
        assertFalse(
            computeEffectiveControlsVisibleForSeek(
                controlsVisible = false,
                isPlaying = false,
                isSpinning = true,
                isDoubleTapSeeking = false,
                isLocked = false
            )
        )
        assertTrue(
            computeEffectiveControlsVisibleForSeek(
                controlsVisible = true,
                isPlaying = false,
                isSpinning = true,
                isDoubleTapSeeking = false,
                isLocked = false
            )
        )
    }

    @Test
    fun computeEffectiveSeekableHandlesOfflineAndUnreliableRangeProbes() {
        fun probe(statusCode: Int, isSeekable: Boolean) = LinkTestResult(
            url = "https://cdn.example.com/ep.mp4",
            formatDetected = "MP4",
            isValidVideo = true,
            isSeekable = isSeekable,
            corsOk = true,
            contentType = "video/mp4",
            durationSec = 1440,
            statusCode = statusCode
        )

        // Offline downloads must ALWAYS be seekable regardless of timeline or probe state
        assertTrue(
            computeEffectiveSeekable(
                isOfflineFile = true,
                isMediaSeekable = false,
                exoPlaybackState = Player.STATE_BUFFERING,
                linkCheckResult = probe(statusCode = 0, isSeekable = false)
            )
        )

        // When READY/ENDED, ExoPlayer's seekable flag overrides failed/200 range probes
        assertTrue(
            computeEffectiveSeekable(
                isOfflineFile = false,
                isMediaSeekable = true,
                exoPlaybackState = Player.STATE_READY,
                linkCheckResult = probe(statusCode = 200, isSeekable = false)
            )
        )

        // Failed probe (statusCode = 0) during buffering must NOT block seeking
        assertTrue(
            computeEffectiveSeekable(
                isOfflineFile = false,
                isMediaSeekable = true,
                exoPlaybackState = Player.STATE_BUFFERING,
                linkCheckResult = probe(statusCode = 0, isSeekable = false)
            )
        )

        // Definitive non-range 200 response while still buffering respects probe until READY
        assertFalse(
            computeEffectiveSeekable(
                isOfflineFile = false,
                isMediaSeekable = true,
                exoPlaybackState = Player.STATE_BUFFERING,
                linkCheckResult = probe(statusCode = 200, isSeekable = false)
            )
        )
    }

    @Test
    fun slowInternetWithActiveCapabilityNeverFlagsAppOffline() {
        val slowCellular = NetworkMonitor.computeNetworkStatus(
            hasInternetCapability = true,
            isWifi = false,
            downstreamBandwidthKbps = 150,
            observedSlow = true
        )
        assertTrue(slowCellular.isOnline)
        assertFalse(slowCellular.isWifi)
        assertTrue(slowCellular.isSlowConnection)

        val offlineStatus = NetworkMonitor.computeNetworkStatus(
            hasInternetCapability = false,
            isWifi = false,
            downstreamBandwidthKbps = 0,
            observedSlow = true
        )
        assertFalse(offlineStatus.isOnline)
    }

    @Test
    fun badgeTagResolutionUsesOnlyConfiguredBadgeAndTruncatesLength() {
        assertEquals("", ContentSanitizer.resolvePosterBadgeText("", "NEW"))
        assertEquals("নতুন", ContentSanitizer.resolvePosterBadgeText("NEW", "নতুন"))
        assertEquals("POPULAR", ContentSanitizer.resolvePosterBadgeText("POPULAR", "NEW"))
        assertEquals(
            "ULTRA EXCLUSIVE ",
            ContentSanitizer.sanitizeBadgeTag("ULTRA EXCLUSIVE EXTRA TAG").padEnd(16).take(16)
        )
        assertEquals(ContentSanitizer.MAX_BADGE_LENGTH, ContentSanitizer.sanitizeBadgeTag("12345678901234567890").length)
    }

    @Test
    fun okHttpMediaDataSourceDetectsHtmlResponsesWithoutBlockingPlaylists() {
        assertTrue(OkHttpMediaDataSource.isHtmlOrDocResponse("text/html", "https://cdn.example.com/ep1.mp4"))
        assertTrue(OkHttpMediaDataSource.isHtmlOrDocResponse("application/xhtml+xml", "https://cdn.example.com/ep1.mp4"))
        assertFalse(OkHttpMediaDataSource.isHtmlOrDocResponse("text/html", "https://cdn.example.com/hls/master.m3u8"))
        assertFalse(OkHttpMediaDataSource.isHtmlOrDocResponse("video/mp4", "https://cdn.example.com/ep1.mp4"))

        // Video & image links must remain strictly HTTP/HTTPS
        assertFalse(ContentSanitizer.isValidHttpUrl("data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAv"))
        assertTrue(ContentSanitizer.isValidHttpUrl("https://cdn.example.com/ep1.mp4"))
    }

    @Test
    fun videoSourceResolverNormalizesHostUrlsAndExtractsOrigin() {
        assertEquals(
            "https://pixeldrain.com/api/file/abcXYZ12",
            VideoSourceResolver.normalizeDirectUrl("https://pixeldrain.com/u/abcXYZ12")
        )
        assertEquals(
            "https://www.dropbox.com/s/12345/video.mp4?raw=1",
            VideoSourceResolver.normalizeDirectUrl("https://www.dropbox.com/s/12345/video.mp4?dl=0")
        )
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/ep1.mp4",
            VideoSourceResolver.normalizeDirectUrl("https://github.com/user/repo/blob/main/ep1.mp4")
        )
        assertEquals(
            "https://video.examplecdn.com:8443/",
            VideoSourceResolver.originForUrl("https://video.examplecdn.com:8443/stream/42?token=abc")
        )
        assertTrue(VideoSourceResolver.hasExplicitMediaExtension("https://cdn.example.com/v/ep1.mp4?t=1"))
        assertFalse(VideoSourceResolver.hasExplicitMediaExtension("https://cdn.example.com/watch/12345"))
    }

    @Test
    fun videoSourceResolverClassifiesExtensionlessStreamsFromHeadersAndMagicBytes() {
        val hlsSample = "#EXTM3U\n#EXT-X-VERSION:3\n".toByteArray(Charsets.UTF_8)
        val hlsResolved = VideoSourceResolver.classifySample(
            originalUrl = "https://cdn.example.com/stream/999",
            finalUrl = "https://edge1.example.com/play/999",
            contentTypeHeader = "application/octet-stream",
            sampleBytes = hlsSample,
            sampleLength = hlsSample.size,
            statusCode = 200
        )
        assertEquals(ResolvedMediaKind.HLS, hlsResolved.kind)
        assertEquals(MimeTypes.APPLICATION_M3U8, hlsResolved.mimeType)

        val mp4Sample = byteArrayOf(0x00, 0x00, 0x00, 0x20, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val mp4Resolved = VideoSourceResolver.classifySample(
            originalUrl = "https://cdn.example.com/file/1",
            finalUrl = "https://cdn.example.com/file/1",
            contentTypeHeader = "",
            sampleBytes = mp4Sample,
            sampleLength = mp4Sample.size,
            statusCode = 200
        )
        assertEquals(ResolvedMediaKind.DIRECT_PROGRESSIVE, mp4Resolved.kind)
        assertEquals(MimeTypes.VIDEO_MP4, mp4Resolved.mimeType)

        val ebmlSample = byteArrayOf(0x1A.toByte(), 0x45.toByte(), 0xDF.toByte(), 0xA3.toByte(), 0x9F.toByte())
        val mkvResolved = VideoSourceResolver.classifySample(
            originalUrl = "https://cdn.example.com/file/2",
            finalUrl = "https://cdn.example.com/file/2",
            contentTypeHeader = "application/octet-stream",
            sampleBytes = ebmlSample,
            sampleLength = ebmlSample.size,
            statusCode = 200
        )
        assertEquals(ResolvedMediaKind.DIRECT_PROGRESSIVE, mkvResolved.kind)
        assertEquals(MimeTypes.VIDEO_MATROSKA, mkvResolved.mimeType)

        val htmlEmbed = "<!DOCTYPE html><html><body><iframe src='https://player.host/e/1'></iframe></body></html>".toByteArray()
        val embedResolved = VideoSourceResolver.classifySample(
            originalUrl = "https://cdn.example.com/view/1",
            finalUrl = "https://cdn.example.com/view/1",
            contentTypeHeader = "text/html; charset=utf-8",
            sampleBytes = htmlEmbed,
            sampleLength = htmlEmbed.size,
            statusCode = 200
        )
        assertEquals(ResolvedMediaKind.EMBED_PAGE, embedResolved.kind)

        val htmlWithVideoSrc = "<html><video src=\"https://media.host/v/ep1.mp4?s=1\"></video></html>".toByteArray()
        val extractedResolved = VideoSourceResolver.classifySample(
            originalUrl = "https://cdn.example.com/view/2",
            finalUrl = "https://cdn.example.com/view/2",
            contentTypeHeader = "text/html",
            sampleBytes = htmlWithVideoSrc,
            sampleLength = htmlWithVideoSrc.size,
            statusCode = 200
        )
        assertEquals(ResolvedMediaKind.DIRECT_PROGRESSIVE, extractedResolved.kind)
        assertEquals("https://media.host/v/ep1.mp4?s=1", extractedResolved.resolvedUrl)
    }

    @Test
    fun streamProgressMonitorTracksIncomingBytesAndIdleTime() {
        val monitor = StreamProgressMonitor()
        monitor.reset(nowElapsedMs = 1_000L)
        assertEquals(0L, monitor.snapshotTotalBytes())
        assertEquals(500L, monitor.msSinceLastBytes(nowElapsedMs = 1_500L))

        monitor.recordBytes(4096, nowElapsedMs = 2_000L)
        monitor.recordBytes(2048, nowElapsedMs = 2_300L)
        assertEquals(6144L, monitor.snapshotTotalBytes())
        assertEquals(700L, monitor.msSinceLastBytes(nowElapsedMs = 3_000L))
    }
}

