package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.BannerItem
import com.example.model.Category
import com.example.model.UserProfile
import com.example.model.WatchHistoryItem
import com.example.ui.components.AnimeSkeletonRow
import com.example.ui.components.AppLogoView
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PosterCard
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.NetworkStatus
import kotlinx.coroutines.delay

private val BannerShape = RoundedCornerShape(22.dp)
private val BannerBorderStroke = BorderStroke(1.dp, GalaxyBorder.copy(alpha = 0.7f))
private val BannerOverlayBrush = Brush.verticalGradient(
    listOf(
        Color.Transparent,
        MidnightBg.copy(alpha = 0.55f),
        MidnightBg.copy(alpha = 0.94f)
    )
)
private val BannerDotInactiveColor = LavenderMuted.copy(alpha = 0.35f)
private val ContinueCardShape = RoundedCornerShape(16.dp)
private val ContinueCardBorder = BorderStroke(1.dp, GalaxyBorder)
private val ContinueOverlayColor = MidnightBg.copy(alpha = 0.32f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    currentUser: UserProfile?,
    banners: List<BannerItem>,
    categories: List<Category>,
    animeList: List<AnimeItem>,
    watchHistory: List<WatchHistoryItem>,
    recentSearches: List<String>,
    networkStatus: NetworkStatus,
    isInitialLoading: Boolean,
    isRefreshing: Boolean,
    isTabActive: Boolean = true,
    homeListState: LazyListState = rememberLazyListState(),
    searchResultsProvider: (String) -> List<AnimeItem>,
    onRefresh: () -> Unit,
    onPrefetchAnime: (String) -> Unit = {},
    onRecordSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenAnime: (String) -> Unit,
    onResumeEpisode: (WatchHistoryItem) -> Unit,
    onOpenCategoryGrid: (title: String, categoryId: String?) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }

    var showFullSearchGrid by rememberSaveable { mutableStateOf(false) }
    var activeGridQuery by rememberSaveable { mutableStateOf("") }
    var clearSearchNonce by remember { mutableIntStateOf(0) }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    val rowItemCap = 12

    val gridMatches = remember(activeGridQuery, animeList) {
        if (showFullSearchGrid) searchResultsProvider(activeGridQuery) else emptyList()
    }

    val trendingAnime = remember(animeList) {
        animeList.sortedByDescending { it.rating }.take(rowItemCap)
    }
    val recentAnime = remember(animeList) {
        animeList.sortedByDescending { it.createdAt }.take(rowItemCap)
    }
    val categoryAnimeMap = remember(animeList, categories) {
        categories.associate { cat ->
            cat.id to animeList.filter { it.categoryIds.contains(cat.id) }.take(rowItemCap)
        }
    }
    val filteredAnime = remember(animeList, selectedCategoryId) {
        if (selectedCategoryId == null) {
            animeList
        } else {
            animeList.filter { it.categoryIds.contains(selectedCategoryId) }
        }
    }

    // Defer episode prefetch until after first Home paint so initial scroll is silky smooth
    LaunchedEffect(trendingAnime.firstOrNull()?.id) {
        if (trendingAnime.isNotEmpty()) {
            delay(650L)
            trendingAnime.take(2).forEach { onPrefetchAnime(it.id) }
        }
    }

    if (showFullSearchGrid) {
        BackHandler {
            showFullSearchGrid = false
            activeGridQuery = ""
            clearSearchNonce += 1
            focusManager.clearFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // App Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogoView(size = 38.dp, cornerRadius = 11.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppConfig.APP_NAME,
                    style = MaterialTheme.typography.titleLarge,
                    color = StarlightWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = SakuraPink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { searchFocusRequester.requestFocus() },
                modifier = Modifier.testTag("header_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = strings.searchPlaceholder,
                    tint = StarlightWhite
                )
            }
            if (currentUser == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrandGradientBrush)
                        .clickable(onClick = onOpenLogin)
                        .testTag("header_login_button")
                ) {
                    Text(
                        text = strings.login,
                        style = MaterialTheme.typography.labelLarge,
                        color = StarlightWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Isolated Search Bar + Suggestions (typing never recomposes the Home feed below!)
        HomeSearchBarSection(
            strings = strings,
            animeList = animeList,
            recentSearches = recentSearches,
            searchFocusRequester = searchFocusRequester,
            clearSearchNonce = clearSearchNonce,
            showFullSearchGrid = showFullSearchGrid,
            searchResultsProvider = searchResultsProvider,
            onRecordSearch = onRecordSearch,
            onClearRecentSearches = onClearRecentSearches,
            onOpenAnime = onOpenAnime,
            onShowGrid = { query ->
                activeGridQuery = query
                showFullSearchGrid = true
                focusManager.clearFocus()
            },
            onExitGrid = {
                showFullSearchGrid = false
                activeGridQuery = ""
                focusManager.clearFocus()
            }
        )

        if (!networkStatus.isOnline) {
            OfflineBanner(
                title = strings.offlineBannerTitle,
                subtitle = strings.offlineBannerSubtitle,
                actionText = strings.openDownloads,
                onAction = onOpenDownloads
            )
        }

        if (showFullSearchGrid) {
            if (gridMatches.isEmpty()) {
                EmptyStateIllustration(
                    title = strings.noResultsTitle,
                    subtitle = strings.noResultsSubtitle,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(gridMatches, key = { it.id }, contentType = { "poster_card" }) { anime ->
                        PosterCard(
                            anime = anime,
                            newBadgeText = strings.newBadge,
                            onAnimeClick = onOpenAnime,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            return
        }

        // Main Home Feed with Pull-to-Refresh
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = homeListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Category Filter Chips
                if (categories.isNotEmpty()) {
                    item(key = "category_chips", contentType = "category_chips") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "cat_all", contentType = "chip") {
                                val selected = selectedCategoryId == null
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategoryId = null },
                                    label = { Text(strings.allCategories) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonPurple,
                                        selectedLabelColor = StarlightWhite,
                                        containerColor = GalaxySurface,
                                        labelColor = LavenderMuted
                                    )
                                )
                            }
                            items(categories, key = { it.id }, contentType = { "chip" }) { cat ->
                                val selected = selectedCategoryId == cat.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedCategoryId = if (selected) null else cat.id
                                    },
                                    label = { Text(cat.name) },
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

                // Banner Carousel (auto-slide pauses when Home tab is inactive)
                if (banners.isNotEmpty() && selectedCategoryId == null) {
                    item(key = "banner_carousel", contentType = "banner_carousel") {
                        BannerCarousel(
                            banners = banners,
                            watchNowLabel = strings.watchNow,
                            isTabActive = isTabActive,
                            onOpenAnime = onOpenAnime,
                            onOpenExternalLink = { url ->
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    )
                                }
                            }
                        )
                    }
                }

                // Continue Watching (logged-in users with history)
                if (currentUser != null && watchHistory.isNotEmpty() && selectedCategoryId == null) {
                    item(key = "continue_watching", contentType = "continue_watching") {
                        Column {
                            SectionHeader(title = strings.continueWatching)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(watchHistory.take(rowItemCap), key = { it.episodeId }, contentType = { "continue_card" }) { item ->
                                    ContinueWatchingCard(
                                        item = item,
                                        onResumeEpisode = onResumeEpisode
                                    )
                                }
                            }
                        }
                    }
                }

                // Skeleton Loading State
                if (isInitialLoading && animeList.isEmpty()) {
                    item(key = "skeletons", contentType = "skeletons") {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            SectionHeader(title = strings.trendingTopRated)
                            AnimeSkeletonRow()
                            SectionHeader(title = strings.recentlyAdded)
                            AnimeSkeletonRow()
                        }
                    }
                } else if (animeList.isEmpty()) {
                    item(key = "empty_catalog", contentType = "empty") {
                        EmptyStateIllustration(
                            title = "Anime Galaxy Awaits",
                            subtitle = "Catalog is currently empty. Admins can add banners, categories, and anime from the Admin Panel."
                        )
                    }
                } else {
                    if (selectedCategoryId != null) {
                        val activeCat = categories.firstOrNull { it.id == selectedCategoryId }
                        item(key = "filtered_category_grid", contentType = "horizontal_section") {
                            Column {
                                SectionHeader(
                                    title = activeCat?.name ?: strings.allCategories,
                                    actionLabel = strings.seeAll,
                                    onAction = {
                                        onOpenCategoryGrid(
                                            activeCat?.name ?: strings.allCategories,
                                            selectedCategoryId
                                        )
                                    }
                                )
                                Spacer(Modifier.height(10.dp))
                                if (filteredAnime.isEmpty()) {
                                    EmptyStateIllustration(
                                        title = strings.noResultsTitle,
                                        subtitle = strings.noResultsSubtitle
                                    )
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(filteredAnime.take(rowItemCap), key = { it.id }, contentType = { "poster_card" }) { anime ->
                                            PosterCard(
                                                anime = anime,
                                                newBadgeText = strings.newBadge,
                                                onAnimeClick = onOpenAnime
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Trending / Top Rated
                        item(key = "trending_row", contentType = "horizontal_section") {
                            AnimeHorizontalSection(
                                title = strings.trendingTopRated,
                                items = trendingAnime,
                                maxItems = rowItemCap,
                                newBadgeText = strings.newBadge,
                                seeAllText = strings.seeAll,
                                onSeeAll = { onOpenCategoryGrid(strings.trendingTopRated, "__trending__") },
                                onOpenAnime = onOpenAnime
                            )
                        }

                        // Recently Added
                        item(key = "recent_row", contentType = "horizontal_section") {
                            AnimeHorizontalSection(
                                title = strings.recentlyAdded,
                                items = recentAnime,
                                maxItems = rowItemCap,
                                newBadgeText = strings.newBadge,
                                seeAllText = strings.seeAll,
                                onSeeAll = { onOpenCategoryGrid(strings.recentlyAdded, "__recent__") },
                                onOpenAnime = onOpenAnime
                            )
                        }

                        // Category Sections
                        categories.forEach { cat ->
                            val catAnime = categoryAnimeMap[cat.id].orEmpty()
                            if (catAnime.isNotEmpty()) {
                                item(key = "cat_${cat.id}", contentType = "horizontal_section") {
                                    AnimeHorizontalSection(
                                        title = cat.name,
                                        items = catAnime,
                                        maxItems = rowItemCap,
                                        newBadgeText = strings.newBadge,
                                        seeAllText = strings.seeAll,
                                        onSeeAll = { onOpenCategoryGrid(cat.name, cat.id) },
                                        onOpenAnime = onOpenAnime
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

@Composable
private fun HomeSearchBarSection(
    strings: AppStrings,
    animeList: List<AnimeItem>,
    recentSearches: List<String>,
    searchFocusRequester: FocusRequester,
    clearSearchNonce: Int,
    showFullSearchGrid: Boolean,
    searchResultsProvider: (String) -> List<AnimeItem>,
    onRecordSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenAnime: (String) -> Unit,
    onShowGrid: (String) -> Unit,
    onExitGrid: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }

    LaunchedEffect(clearSearchNonce) {
        if (clearSearchNonce > 0) {
            searchQuery = ""
            debouncedQuery = ""
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(250L)
            debouncedQuery = searchQuery
            if (showFullSearchGrid) {
                onShowGrid(searchQuery)
            }
        }
    }

    val liveMatches = remember(debouncedQuery, animeList) {
        searchResultsProvider(debouncedQuery)
    }

    OutlinedTextField(
        value = searchQuery,
        onValueChange = {
            searchQuery = it
            if (it.isBlank()) onExitGrid()
        },
        placeholder = {
            Text(
                text = strings.searchPlaceholder,
                color = LavenderMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = SakuraPink)
        },
        trailingIcon = {
            if (searchQuery.isNotEmpty() || showFullSearchGrid) {
                IconButton(onClick = {
                    searchQuery = ""
                    onExitGrid()
                }) {
                    Icon(Icons.Filled.Close, contentDescription = strings.clear, tint = LavenderMuted)
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                if (searchQuery.isNotBlank()) {
                    onRecordSearch(searchQuery)
                    onShowGrid(searchQuery)
                }
            }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GalaxySurface,
            unfocusedContainerColor = GalaxySurface.copy(alpha = 0.75f),
            focusedBorderColor = NeonMagenta,
            unfocusedBorderColor = GalaxyBorder,
            focusedTextColor = StarlightWhite,
            unfocusedTextColor = StarlightWhite,
            cursorColor = NeonMagenta
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .focusRequester(searchFocusRequester)
            .onFocusChanged { isSearchFocused = it.isFocused }
            .testTag("home_search_input")
    )

    val showSuggestions = !showFullSearchGrid && (searchQuery.isNotBlank() || (isSearchFocused && recentSearches.isNotEmpty()))
    AnimatedVisibility(
        visible = showSuggestions,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            cornerRadius = 16.dp
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (searchQuery.isBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.recentSearches,
                            style = MaterialTheme.typography.labelLarge,
                            color = SakuraPink
                        )
                        TextButton(onClick = onClearRecentSearches) {
                            Text(strings.clear, color = LavenderMuted)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentSearches, key = { it }, contentType = { "recent_chip" }) { recent ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    searchQuery = recent
                                    onShowGrid(recent)
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(recent) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GalaxySurfaceVariant,
                                    labelColor = StarlightWhite,
                                    iconColor = LavenderMuted
                                )
                            )
                        }
                    }
                } else if (liveMatches.isEmpty()) {
                    Text(
                        text = strings.noResultsTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LavenderMuted,
                        modifier = Modifier.padding(8.dp)
                    )
                } else {
                    liveMatches.take(5).forEach { match ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onRecordSearch(match.title)
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                    onOpenAnime(match.id)
                                }
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GalaxyAsyncImage(
                                url = match.posterUrl,
                                contentDescription = match.title,
                                targetWidthPx = 120,
                                targetHeightPx = 180,
                                modifier = Modifier
                                    .width(38.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = match.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StarlightWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${match.type.uppercase()} • ${match.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LavenderMuted
                                )
                            }
                        }
                    }
                    if (liveMatches.size > 5) {
                        TextButton(
                            onClick = {
                                onRecordSearch(searchQuery)
                                onShowGrid(searchQuery)
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("${strings.seeAll} (${liveMatches.size})", color = NeonPink)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerCarousel(
    banners: List<BannerItem>,
    watchNowLabel: String,
    isTabActive: Boolean,
    onOpenAnime: (String) -> Unit,
    onOpenExternalLink: (String) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { banners.size })

    LaunchedEffect(banners.size, isTabActive) {
        if (banners.size > 1 && isTabActive) {
            while (true) {
                delay(4500L)
                if (!pagerState.isScrollInProgress) {
                    runCatching {
                        val next = (pagerState.currentPage + 1) % banners.size
                        pagerState.scrollToPage(next)
                    }
                }
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            key = { idx -> banners[idx].id },
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val banner = banners[page]
            Surface(
                shape = BannerShape,
                color = GalaxySurface,
                border = BannerBorderStroke,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GalaxyAsyncImage(
                        url = banner.imageUrl,
                        contentDescription = banner.title,
                        targetWidthPx = 640,
                        targetHeightPx = 360,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(BannerOverlayBrush)
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = StarlightWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        val btnText = if (banner.actionType == "anime") {
                            watchNowLabel
                        } else {
                            banner.buttonText.ifBlank { "Open Link" }
                        }
                        GradientButton(
                            text = btnText,
                            onClick = {
                                if (banner.actionType == "anime" && banner.animeId.isNotBlank()) {
                                    onOpenAnime(banner.animeId)
                                } else if (banner.linkUrl.isNotBlank()) {
                                    onOpenExternalLink(banner.linkUrl)
                                }
                            },
                            leadingIcon = if (banner.actionType == "anime") {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = StarlightWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }
            }
        }

        if (banners.size > 1) {
            Spacer(Modifier.height(10.dp))
            BannerDotsRow(
                count = banners.size,
                currentPageProvider = { pagerState.currentPage }
            )
        }
    }
}

@Composable
private fun BannerDotsRow(
    count: Int,
    currentPageProvider: () -> Int
) {
    val activePage = currentPageProvider()
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until count) {
            val isActive = activePage == index
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(if (isActive) 24.dp else 8.dp)
                    .clip(CircleShape)
                    .then(
                        if (isActive) {
                            Modifier.background(BrandGradientBrush)
                        } else {
                            Modifier.background(BannerDotInactiveColor)
                        }
                    )
            )
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: WatchHistoryItem,
    onResumeEpisode: (WatchHistoryItem) -> Unit
) {
    val clickModifier = remember(item.episodeId, onResumeEpisode) {
        Modifier.clickable { onResumeEpisode(item) }
    }
    Surface(
        modifier = Modifier
            .width(172.dp)
            .clip(ContinueCardShape)
            .then(clickModifier),
        shape = ContinueCardShape,
        color = GalaxySurface,
        border = ContinueCardBorder
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
            ) {
                GalaxyAsyncImage(
                    url = item.posterUrl,
                    contentDescription = item.animeTitle,
                    targetWidthPx = 280,
                    targetHeightPx = 160,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ContinueOverlayColor),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(BrandGradientBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = StarlightWhite
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = NeonMagenta,
                trackColor = GalaxySurfaceVariant
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.animeTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = StarlightWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.episodeTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SakuraPink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = StarlightWhite,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = SakuraPink
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = SakuraPink,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AnimeHorizontalSection(
    title: String,
    items: List<AnimeItem>,
    maxItems: Int,
    newBadgeText: String,
    seeAllText: String,
    onSeeAll: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    val visibleItems = remember(items, maxItems) { items.take(maxItems) }
    Column {
        SectionHeader(title = title, actionLabel = seeAllText, onAction = onSeeAll)
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleItems, key = { it.id }, contentType = { "poster_card" }) { anime ->
                PosterCard(
                    anime = anime,
                    newBadgeText = newBadgeText,
                    onAnimeClick = onOpenAnime
                )
            }
        }
    }
}
