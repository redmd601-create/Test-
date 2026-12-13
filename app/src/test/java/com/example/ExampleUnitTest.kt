package com.example

import com.example.model.AnimeItem
import com.example.model.AppSettings
import com.example.model.ContentSanitizer
import com.example.model.VideoSource
import com.example.ui.filterAndRankSearch
import com.example.ui.rankRelatedAnime
import com.example.ui.screens.clampSeekTargetMs
import com.example.ui.screens.computeShouldShowPauseIcon
import com.example.ui.screens.findLowerQualitySource
import com.example.ui.screens.formatMillis
import com.example.ui.screens.isZeroVideoDimensionsWithAudio
import com.example.ui.screens.pickInitialSource
import com.example.ui.screens.shouldRevealVideoSurface
import com.example.ui.screens.shouldShowControlsDuringPlayback
import com.example.ui.components.PerfMetricsTracker
import com.example.util.DeviceCapabilityDetector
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
        // Fresh/switched episode starts hidden until STATE_READY + video size > 0 + active frame/playing
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = false, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = true, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = false, playbackStateReady = true, videoWidth = 0, videoHeight = 0))
        assertFalse(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = true, playbackStateReady = false, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = true, isPlaying = false, playbackStateReady = true, videoWidth = 1280, videoHeight = 720))
        assertTrue(shouldRevealVideoSurface(firstFrameRendered = false, isPlaying = true, playbackStateReady = true, videoWidth = 1280, videoHeight = 720))

        // Audio playing with 0x0 video triggers unsupported video check instead of frozen thumbnail
        assertTrue(isZeroVideoDimensionsWithAudio(isPlaying = true, videoWidth = 0, videoHeight = 0, hasAudioTrack = true))
        assertFalse(isZeroVideoDimensionsWithAudio(isPlaying = true, videoWidth = 1920, videoHeight = 1080, hasAudioTrack = true))
        assertFalse(isZeroVideoDimensionsWithAudio(isPlaying = false, videoWidth = 0, videoHeight = 0, hasAudioTrack = true))
    }

    @Test
    fun deviceCapabilityAndPerfMetricsTrackerWorkProperly() {
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 3800L, cpuCores = 8, isLowRamFlag = false))
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 6000L, cpuCores = 4, isLowRamFlag = false))
        assertTrue(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 8000L, cpuCores = 8, isLowRamFlag = true))
        assertFalse(DeviceCapabilityDetector.evaluateLowEndDevice(totalRamMb = 8000L, cpuCores = 8, isLowRamFlag = false, slowStartupMs = 200L))
        assertFalse(AppSettings().developerDebugMode)

        assertEquals(60, PerfMetricsTracker.computeFps(30, 500_000_000L))
        assertEquals(0, PerfMetricsTracker.computeFps(0, 500_000_000L))

        val tracker = PerfMetricsTracker()
        tracker.recordFrameDeltaMs(16.6f)
        tracker.recordFrameDeltaMs(142.4f)
        assertEquals(1, tracker.longTaskCount)
        assertEquals(142, tracker.maxFrameMs)

        var notifications = 0
        var tNs = 1_000_000_000L
        repeat(35) {
            tNs += 16_666_667L
            tracker.onFrame(tNs) { notifications++ }
        }
        assertTrue(notifications >= 1)
        assertTrue(tracker.liveFps in 50..65)
        assertTrue(tracker.minFps5s in 50..65)
    }

    @Test
    fun loadingControlsStayVisibleAndPlayButtonReflectsActiveIntent() {
        // Controls stay visible during loading/buffering even if controlsVisible flag was false
        assertTrue(shouldShowControlsDuringPlayback(controlsVisible = false, isPlaying = false, isLoadingOrBuffering = true, isLocked = false))
        assertFalse(shouldShowControlsDuringPlayback(controlsVisible = false, isPlaying = true, isLoadingOrBuffering = false, isLocked = false))

        // During loading, play button shows Pause (active playing intent) when autoplayWhenReady=true, toggles cleanly to Play when paused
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
}
