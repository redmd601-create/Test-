package com.example

import android.content.Context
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
import com.example.data.OfflineFileDiagnostics
import com.example.i18n.EnglishStrings
import com.example.model.AnimeItem
import com.example.model.BannerItem
import com.example.model.Category
import com.example.model.DownloadBannerState
import com.example.model.Episode
import com.example.model.Season
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.AnimeGalaxyTheme
import com.example.util.NetworkStatus
import com.example.util.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    fun notificationPromptAndDownloadTopPillRenderStatesAndHandleClicks() {
        var allowed = false
        var openedDownloads = false
        composeTestRule.setContent {
            AnimeGalaxyTheme {
                androidx.compose.foundation.layout.Column {
                    NotificationPermissionPromptCard(
                        visible = true,
                        strings = EnglishStrings,
                        onNotNow = {},
                        onAllow = { allowed = true }
                    )
                    DownloadStatusTopPillCard(
                        bannerState = DownloadBannerState(
                            isCompleted = true,
                            title = "Solo Leveling EP 1",
                            progressPercent = 100
                        ),
                        strings = EnglishStrings,
                        onOpenDownloads = { openedDownloads = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("notif_permission_prompt").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_allow_button").performClick()
        assertTrue(allowed)

        composeTestRule.onNodeWithTag("download_top_pill").assertIsDisplayed().performClick()
        assertTrue(openedDownloads)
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
}

