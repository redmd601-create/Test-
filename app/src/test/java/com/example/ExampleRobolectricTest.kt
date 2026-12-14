package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.EpisodeDownloadManager
import com.example.data.OfflineFileDiagnostics
import com.example.data.PreferencesRepository
import com.example.i18n.EnglishStrings
import com.example.model.AnimeItem
import com.example.model.BannerItem
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.Season
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.ui.components.AdminImageSourceField
import com.example.ui.components.PosterCard
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchHistoryScreen
import com.example.ui.theme.AnimeGalaxyTheme
import com.example.util.ImagePreset
import com.example.util.ImageUploadHelper
import com.example.util.NetworkStatus
import com.example.util.SearchEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun readStringFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Anime Galaxy Network", appName)
    }

    @Test
    fun homeScreenHasHeaderSearchIconAndNoInlineSearchBar() {
        var openedSearch = false
        val sampleAnime = listOf(
            AnimeItem(id = "a1", title = "Solo Leveling", genres = listOf("Action"), rating = 9.5)
        )
        composeTestRule.setContent {
            AnimeGalaxyTheme {
                HomeScreen(
                    strings = EnglishStrings,
                    currentUser = null,
                    banners = listOf(BannerItem(id = "b1", title = "Featured", imageUrl = "")),
                    categories = listOf(Category(id = "c1", name = "Trending")),
                    animeList = sampleAnime,
                    trendingAnime = sampleAnime,
                    recentAnime = sampleAnime,
                    categoryAnimeMap = mapOf("c1" to sampleAnime),
                    newAnimeIds = setOf("a1"),
                    watchHistory = emptyList(),
                    networkStatus = NetworkStatus(isOnline = true),
                    isInitialLoading = false,
                    isRefreshing = false,
                    onRefresh = {},
                    onOpenSearch = { openedSearch = true },
                    onOpenAnime = {},
                    onResumeEpisode = {},
                    onOpenCategoryGrid = { _, _ -> },
                    onOpenLogin = {},
                    onOpenDownloads = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("home_search_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("header_search_button").assertIsDisplayed().performClick()
        assertTrue(openedSearch)
    }

    @Test
    fun searchScreenShowsEmptySectionsAndDebouncedLiveSuggestions() {
        val a1 = AnimeItem(id = "a1", title = "Solo Leveling", genres = listOf("Action"), type = "anime")
        val a2 = AnimeItem(id = "a2", title = "Absolute Solo", genres = listOf("Action"), type = "series")
        val index = SearchEngine.buildIndex(listOf(a1, a2), emptyList())

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                SearchScreen(
                    strings = EnglishStrings,
                    trendingTerms = listOf("Solo Leveling", "Action"),
                    recentAnime = listOf(a1),
                    mostSearchedAnime = listOf(a1),
                    popularGenres = index.popularGenres,
                    recentSearches = listOf("Solo"),
                    newAnimeIds = setOf("a1"),
                    liveSuggestionsProvider = { q -> SearchEngine.buildLiveSuggestions(index, q) },
                    onBack = {},
                    onSubmitSearch = {},
                    onOpenAnimeFromSearch = { _, _ -> },
                    onClearRecentSearches = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("trending_chip_0").assertIsDisplayed()
        composeTestRule.onNodeWithText("New on Anime Galaxy").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_empty_sections_list")
            .performScrollToNode(hasText("Most Searched"))
        composeTestRule.onNodeWithText("Most Searched").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_empty_sections_list")
            .performScrollToNode(hasText("Popular Genres"))
        composeTestRule.onNodeWithText("Popular Genres").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_empty_sections_list")
            .performScrollToNode(hasText("Recent Searches"))
        composeTestRule.onNodeWithText("Recent Searches").assertIsDisplayed()

        composeTestRule.onNodeWithTag("search_page_input").performTextInput("solo")
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("search_live_suggestions_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_sug_anime_a1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_sug_anime_a2").assertIsDisplayed()
    }

    @Test
    fun searchResultsScreenDisplaysAllMatchingActionAnimeAndCount() {
        val actionAnime = listOf(
            AnimeItem(id = "1", title = "Solo Leveling", genres = listOf("Action")),
            AnimeItem(id = "2", title = "Blade Zero", genres = listOf("Action", "Sci-Fi")),
            AnimeItem(id = "3", title = "Neon Striker", genres = listOf("Action")),
            AnimeItem(id = "4", title = "Calm Cafe", genres = listOf("Slice of Life"))
        )
        val index = SearchEngine.buildIndex(actionAnime, emptyList())

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                SearchResultsScreen(
                    query = "action",
                    strings = EnglishStrings,
                    newAnimeIds = emptySet(),
                    trendingTerms = emptyList(),
                    popularGenres = index.popularGenres,
                    searchCatalogProvider = { q, genre, sort -> SearchEngine.searchResults(index, q, genre, sort) },
                    onLoadMoreFromNetwork = {},
                    onBack = {},
                    onOpenAnimeFromSearch = { _, _ -> },
                    onSearchNewTerm = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("search_results_count").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 results").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_results_grid").assertIsDisplayed()
    }

    @Test
    fun notificationPromptAndDoneTickIconWorkCleanly() {
        var allowed = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.resources.getDrawable(R.drawable.ic_download_done_tick, null) != null)
        composeTestRule.setContent {
            AnimeGalaxyTheme {
                NotificationPermissionPromptCard(
                    visible = true,
                    strings = EnglishStrings,
                    onNotNow = {},
                    onAllow = { allowed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("notif_permission_prompt").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_allow_button").performClick()
        assertTrue(allowed)
    }

    @Test
    fun posterCardDoesNotAutoShowNewBadgeAndRendersConfiguredBadgeTag() {
        val noBadge = AnimeItem(id = "a_none", title = "No Badge", badgeTag = "")
        val popularBadge = AnimeItem(id = "a_pop", title = "Popular Show", badgeTag = "POPULAR")

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                androidx.compose.foundation.layout.Row {
                    PosterCard(
                        anime = noBadge,
                        newBadgeText = EnglishStrings.newBadge,
                        isNew = true,
                        onAnimeClick = {}
                    )
                    PosterCard(
                        anime = popularBadge,
                        newBadgeText = EnglishStrings.newBadge,
                        isNew = false,
                        onAnimeClick = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("poster_badge_a_none", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("poster_badge_a_pop", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("POPULAR").assertIsDisplayed()
    }

    @Test
    fun downloadsScreenAsksConfirmationBeforeDeletingVideo() {
        val dl = DownloadedEpisode(
            episodeId = "ep_dl_1",
            animeId = "a1",
            animeTitle = "Solo Leveling",
            episodeTitle = "Ep 1",
            filePath = "/offline/ep1.mp4",
            fileSizeBytes = 10_000_000L
        )
        var deleted: DownloadedEpisode? = null

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                DownloadsScreen(
                    downloadedEpisodes = listOf(dl),
                    activeDownloads = emptyMap(),
                    networkStatus = NetworkStatus(isOnline = true),
                    strings = EnglishStrings,
                    onPlayOffline = {},
                    onDeleteDownloaded = { deleted = it },
                    onPauseDownload = {},
                    onResumeDownload = {},
                    onCancelDownload = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("download_delete_ep_dl_1").performClick()
        assertEquals(null, deleted)
        composeTestRule.onNodeWithTag("confirm_delete_download_button").assertIsDisplayed().performClick()
        assertEquals(dl, deleted)
    }

    @Test
    fun watchHistoryScreenSupportsIndividualDeleteAndConfirmedClearAll() {
        val h1 = WatchHistoryItem(episodeId = "ep1", animeId = "a1", animeTitle = "Anime 1", episodeTitle = "Ep 1")
        var removedId = ""
        var clearedAll = false

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                WatchHistoryScreen(
                    history = listOf(h1),
                    strings = EnglishStrings,
                    onBack = {},
                    onResumeEpisode = {},
                    onRemoveItem = { removedId = it.episodeId },
                    onClearAll = { clearedAll = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("history_delete_ep1").performClick()
        assertEquals("ep1", removedId)
        assertFalse(clearedAll)

        composeTestRule.onNodeWithTag("history_clear_all_button").performClick()
        assertFalse(clearedAll)
        composeTestRule.onNodeWithTag("confirm_clear_history_button").assertIsDisplayed().performClick()
        assertTrue(clearedAll)
    }

    @Test
    fun offlinePlayerDimsNonDownloadedEpisodeAndShowsToastWithoutSwitching() {
        val season = Season(id = "s1", name = "Season 1", order = 1)
        val anime = AnimeItem(id = "a1", title = "Test Anime", seasons = listOf(season))
        val ep1 = Episode(id = "ep1", animeId = "a1", seasonId = "s1", title = "Ep 1", order = 1)
        val ep2 = Episode(id = "ep2", animeId = "a1", seasonId = "s1", title = "Ep 2", order = 2)
        var switched = false
        var lastToast = ""

        composeTestRule.setContent {
            AnimeGalaxyTheme {
                VideoPlayerScreen(
                    anime = anime,
                    episode = ep1,
                    allEpisodesBySeason = mapOf("s1" to listOf(ep1, ep2)),
                    watchHistory = emptyList(),
                    downloadedEpisodes = emptyList(),
                    activeDownloads = emptyMap(),
                    relatedAnime = emptyList(),
                    initialResumeSec = 0L,
                    networkStatus = NetworkStatus(isOnline = false),
                    isInPipMode = false,
                    strings = EnglishStrings,
                    onBack = {},
                    onSelectEpisode = { switched = true },
                    onSelectGenre = {},
                    onOpenRelatedAnime = {},
                    onDownloadEpisode = { _, _, _ -> },
                    onCancelDownload = {},
                    onInspectOfflineFile = {
                        OfflineFileDiagnostics(
                            exists = false,
                            fileSizeBytes = 0L,
                            mimeType = "video/mp4",
                            isPlayable = false,
                            durationMs = 0L,
                            resolution = ""
                        )
                    },
                    onRemoveDamagedDownload = {},
                    onOpenInBrowser = {},
                    onShowToast = { lastToast = it },
                    onSaveProgress = { _, _, _ -> },
                    onAutoDownloadNext = {},
                    onReportBrokenLink = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("watch_ep_btn_2").performScrollTo()
        composeTestRule.onNodeWithTag("watch_ep_locked_2", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_ep_btn_2").performClick()
        assertTrue(!switched)
        assertEquals(EnglishStrings.nextEpisodeNotDownloaded, lastToast)
    }

    @Test
    fun downloadManagerCancelAbortsActiveTransferAndCleansPartialFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PreferencesRepository(context)
        val dm = EpisodeDownloadManager(context, prefsRepo)

        val epId = "ep_cancel_test"
        val downloadsDir = File(context.filesDir, "downloads").apply { mkdirs() }
        ShadowStatFs.registerStats(downloadsDir.absolutePath, 100_000, 100_000, 100_000)
        val server = ServerSocket(0)
        val port = server.localPort
        val keepStreaming = AtomicBoolean(true)

        val serverThread = thread(isDaemon = true) {
            runCatching {
                val client = server.accept()
                client.use { sock ->
                    val reader = sock.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val totalSize = 2 * 1024 * 1024
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: video/mp4\r\n")
                        append("Content-Length: $totalSize\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    val out = sock.getOutputStream()
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    val firstChunk = ByteArray(16 * 1024)
                    byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
                        .copyInto(firstChunk)
                    out.write(firstChunk)
                    out.flush()

                    val chunk = ByteArray(16 * 1024)
                    while (keepStreaming.get() && !sock.isClosed) {
                        Thread.sleep(35L)
                        out.write(chunk)
                        out.flush()
                    }
                }
            }
        }

        try {
            val anime = AnimeItem(id = "a1", title = "Speed Test Anime")
            val episode = Episode(id = epId, animeId = "a1", seasonId = "s1", title = "Ep 1")
            val source = VideoSource(quality = "720p", url = "http://127.0.0.1:$port/ep.mp4", type = "direct")

            dm.startDownload(anime, "Season 1", episode, source)

            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                val active = dm.activeDownloads.value[epId]
                if (active != null && active.downloadedBytes > 0L) break
                Thread.sleep(40L)
            }
            val activeSnap = dm.activeDownloads.value[epId]
            val startedBytes = activeSnap?.downloadedBytes ?: 0L
            assertTrue("Expected download bytes > 0 before cancel, got $startedBytes (state=$activeSnap)", startedBytes > 0L)

            dm.cancelDownload(epId)
            assertNull(dm.activeDownloads.value[epId])

            val abortDeadline = System.currentTimeMillis() + 3_000L
            while (System.currentTimeMillis() < abortDeadline && dm.isCallOrJobActive(epId)) {
                Thread.sleep(30L)
            }
            assertFalse("Active Call/Job must terminate immediately on cancel", dm.isCallOrJobActive(epId))
            assertFalse(File(downloadsDir, "$epId.part").exists())
            assertFalse(File(downloadsDir, "$epId.meta").exists())

            val saved = runBlocking { prefsRepo.downloadedEpisodesFlow.first() }
            assertFalse(saved.any { it.episodeId == epId })
        } finally {
            keepStreaming.set(false)
            runCatching { server.close() }
            runCatching { serverThread.join(500L) }
        }
    }

    @Test
    fun imageUploadHelperCompressesBitmapAndAdminImageSourceFieldSwitchesModes() {
        val srcBitmap = Bitmap.createBitmap(800, 1200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(180, 60, 220))
        }
        val scaled = ImageUploadHelper.scaleDownToFit(
            srcBitmap,
            ImagePreset.POSTER.maxWidth,
            ImagePreset.POSTER.maxHeight
        )
        assertTrue(scaled.width <= ImagePreset.POSTER.maxWidth)
        assertTrue(scaled.height <= ImagePreset.POSTER.maxHeight)

        val compressed = ImageUploadHelper.compressBitmapAdaptive(scaled, ImagePreset.POSTER.maxRawBytes)
        assertTrue(compressed.isNotEmpty())
        assertTrue(compressed.size <= ImagePreset.POSTER.maxRawBytes)

        val dataUri = "data:image/webp;base64," + android.util.Base64.encodeToString(compressed, android.util.Base64.NO_WRAP)
        assertTrue(ContentSanitizer.isValidImageSource(dataUri))
        assertNotNull(ImageUploadHelper.decodeDataUriBytes(dataUri))
        assertTrue(ImageUploadHelper.estimateDataUriKb(dataUri) >= 1)

        var currentVal by mutableStateOf(dataUri)
        composeTestRule.setContent {
            AnimeGalaxyTheme {
                AdminImageSourceField(
                    value = currentVal,
                    onValueChange = { currentVal = it },
                    label = "Poster Image URL",
                    preset = ImagePreset.POSTER,
                    strings = EnglishStrings,
                    testTagPrefix = "test_poster"
                )
            }
        }

        // Data URI defaults cleanly to the Upload tab with compact badge & pick button (no giant Base64 wall of text)
        composeTestRule.onNodeWithTag("test_poster_pick_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_poster_clear_upload").performClick()
        assertEquals("", currentVal)

        // Switching to Link tab reveals the URL text field
        composeTestRule.onNodeWithTag("test_poster_tab_url").performClick()
        composeTestRule.onNodeWithTag("test_poster_url_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_poster_url_input").performTextInput("https://cdn.example.com/p.jpg")
        assertEquals("https://cdn.example.com/p.jpg", currentVal)
    }
}

