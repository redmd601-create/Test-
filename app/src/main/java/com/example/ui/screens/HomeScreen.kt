package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PosterCard
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.NetworkStatus
import kotlinx.coroutines.delay

private val BannerShape = RoundedCornerShape(20.dp)
private val BannerCtaShape = RoundedCornerShape(14.dp)
private val BannerOverlayBrush = Brush.verticalGradient(
    listOf(
        Color.Transparent,
        Color(0x8C0B0614),
        Color(0xF00B0614)
    )
)
private val BannerDotInactiveColor = Color(0x59C4B5DF)
private val ContinueCardShape = RoundedCornerShape(16.dp)
private val ContinueOverlayColor = Color(0x520B0614)
private val ChipPillShape = RoundedCornerShape(99.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    currentUser: UserProfile?,
    banners: List<BannerItem>,
    categories: List<Category>,
    animeList: List<AnimeItem>,
    trendingAnime: List<AnimeItem>,
    recentAnime: List<AnimeItem>,
    categoryAnimeMap: Map<String, List<AnimeItem>>,
    newAnimeIds: Set<String>,
    watchHistory: List<WatchHistoryItem>,
    networkStatus: NetworkStatus,
    isInitialLoading: Boolean,
    isRefreshing: Boolean,
    isTabActive: Boolean = true,
    homeListState: LazyListState = rememberLazyListState(),
    onRefresh: () -> Unit,
    onPrefetchAnime: (String) -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenAnime: (String) -> Unit,
    onResumeEpisode: (WatchHistoryItem) -> Unit,
    onOpenCategoryGrid: (title: String, categoryId: String?) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val context = LocalContext.current

    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    val sectionRowStates = remember { mutableMapOf<String, LazyListState>() }
    val categoryPillsState = rememberLazyListState()
    val bannerPagerState = rememberPagerState(pageCount = { banners.size })

    val rowItemCap = 12

    val filteredAnime = remember(categoryAnimeMap, animeList, selectedCategoryId) {
        val catId = selectedCategoryId
        if (catId == null) {
            emptyList()
        } else {
            categoryAnimeMap[catId]
                ?: animeList.filter { it.categoryIds.contains(catId) }.take(rowItemCap)
        }
    }

    // Defer episode prefetch until after first Home paint so initial scroll stays unobstructed
    LaunchedEffect(trendingAnime.firstOrNull()?.id) {
        if (trendingAnime.isNotEmpty()) {
            delay(650L)
            trendingAnime.take(2).forEach { onPrefetchAnime(it.id) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // App Header (search icon opens full-screen Search page)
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
                onClick = onOpenSearch,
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

        if (!networkStatus.isOnline) {
            OfflineBanner(
                title = strings.offlineBannerTitle,
                subtitle = strings.offlineBannerSubtitle,
                actionText = strings.openDownloads,
                onAction = onOpenDownloads
            )
        }

        // Main Home Feed (Starts directly with Category Chips, then Banner)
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
                // Lightweight Category Filter Pills
                if (categories.isNotEmpty()) {
                    item(key = "category_chips", contentType = "category_chips") {
                        LazyRow(
                            state = categoryPillsState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "cat_all", contentType = "chip") {
                                HomeCategoryPill(
                                    label = strings.allCategories,
                                    selected = selectedCategoryId == null,
                                    activeColor = NeonPurple,
                                    onClick = { selectedCategoryId = null }
                                )
                            }
                            items(categories, key = { it.id }, contentType = { "chip" }) { cat ->
                                val selected = selectedCategoryId == cat.id
                                HomeCategoryPill(
                                    label = cat.name,
                                    selected = selected,
                                    activeColor = NeonMagenta,
                                    onClick = {
                                        selectedCategoryId = if (selected) null else cat.id
                                    }
                                )
                            }
                        }
                    }
                }

                // Banner Carousel (smooth slide + zero-recomposition Canvas indicator)
                if (banners.isNotEmpty() && selectedCategoryId == null) {
                    item(key = "banner_carousel", contentType = "banner_carousel") {
                        BannerCarousel(
                            banners = banners,
                            pagerState = bannerPagerState,
                            watchNowLabel = strings.watchNow,
                            isTabActive = isTabActive,
                            homeScrollInProgressProvider = { homeListState.isScrollInProgress },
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
                        val continueRowState = remember {
                            sectionRowStates.getOrPut("continue_watching") { LazyListState() }
                        }
                        Column {
                            SectionHeader(title = strings.continueWatching)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                state = continueRowState,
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
                            val filteredRowState = remember(selectedCategoryId) {
                                sectionRowStates.getOrPut("filtered_${selectedCategoryId}") { LazyListState() }
                            }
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
                                        state = filteredRowState,
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(filteredAnime, key = { it.id }, contentType = { "poster_card" }) { anime ->
                                            PosterCard(
                                                anime = anime,
                                                newBadgeText = strings.newBadge,
                                                isNew = newAnimeIds.contains(anime.id),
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
                            val rowState = remember {
                                sectionRowStates.getOrPut("trending_row") { LazyListState() }
                            }
                            AnimeHorizontalSection(
                                title = strings.trendingTopRated,
                                items = trendingAnime,
                                newAnimeIds = newAnimeIds,
                                newBadgeText = strings.newBadge,
                                seeAllText = strings.seeAll,
                                rowState = rowState,
                                onSeeAll = { onOpenCategoryGrid(strings.trendingTopRated, "__trending__") },
                                onOpenAnime = onOpenAnime
                            )
                        }

                        // Recently Added
                        item(key = "recent_row", contentType = "horizontal_section") {
                            val rowState = remember {
                                sectionRowStates.getOrPut("recent_row") { LazyListState() }
                            }
                            AnimeHorizontalSection(
                                title = strings.recentlyAdded,
                                items = recentAnime,
                                newAnimeIds = newAnimeIds,
                                newBadgeText = strings.newBadge,
                                seeAllText = strings.seeAll,
                                rowState = rowState,
                                onSeeAll = { onOpenCategoryGrid(strings.recentlyAdded, "__recent__") },
                                onOpenAnime = onOpenAnime
                            )
                        }

                        // Category Sections
                        categories.forEach { cat ->
                            val catAnime = categoryAnimeMap[cat.id].orEmpty()
                            if (catAnime.isNotEmpty()) {
                                item(key = "cat_${cat.id}", contentType = "horizontal_section") {
                                    val rowState = remember(cat.id) {
                                        sectionRowStates.getOrPut("cat_${cat.id}") { LazyListState() }
                                    }
                                    val seeAllCategory = remember(cat.id, cat.name, onOpenCategoryGrid) {
                                        { onOpenCategoryGrid(cat.name, cat.id) }
                                    }
                                    AnimeHorizontalSection(
                                        title = cat.name,
                                        items = catAnime,
                                        newAnimeIds = newAnimeIds,
                                        newBadgeText = strings.newBadge,
                                        seeAllText = strings.seeAll,
                                        rowState = rowState,
                                        onSeeAll = seeAllCategory,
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
private fun HomeCategoryPill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(ChipPillShape)
            .background(if (selected) activeColor else GalaxySurface)
            .border(1.dp, if (selected) activeColor else GalaxyBorder, ChipPillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) StarlightWhite else LavenderMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun BannerCarousel(
    banners: List<BannerItem>,
    pagerState: PagerState,
    watchNowLabel: String,
    isTabActive: Boolean,
    homeScrollInProgressProvider: () -> Boolean,
    onOpenAnime: (String) -> Unit,
    onOpenExternalLink: (String) -> Unit
) {
    LaunchedEffect(banners.size, isTabActive) {
        if (banners.size > 1 && isTabActive) {
            while (true) {
                delay(4500L)
                if (!pagerState.isScrollInProgress && !homeScrollInProgressProvider()) {
                    runCatching {
                        val next = (pagerState.currentPage + 1) % banners.size
                        pagerState.animateScrollToPage(
                            page = next,
                            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
        }
    }

    val bannerFling = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.25f,
        snapAnimationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        )
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            key = { idx -> banners.getOrNull(idx)?.id ?: idx },
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            flingBehavior = bannerFling,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val banner = banners.getOrNull(page) ?: return@HorizontalPager
            val bannerClick = remember(banner.id, banner.actionType, banner.animeId, banner.linkUrl) {
                {
                    if (banner.actionType == "anime" && banner.animeId.isNotBlank()) {
                        onOpenAnime(banner.animeId)
                    } else if (banner.linkUrl.isNotBlank()) {
                        onOpenExternalLink(banner.linkUrl)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .graphicsLayer {
                        clip = true
                        shape = BannerShape
                    }
                    .background(GalaxySurface)
                    .clickable(onClick = bannerClick)
            ) {
                GalaxyAsyncImage(
                    url = banner.imageUrl,
                    contentDescription = banner.title,
                    targetWidthPx = 560,
                    targetHeightPx = 315,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(BrandGradientBrush, BannerCtaShape)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        if (banner.actionType == "anime") {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = StarlightWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = btnText,
                            style = MaterialTheme.typography.labelLarge,
                            color = StarlightWhite,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (banners.size > 1) {
            Spacer(Modifier.height(10.dp))
            BannerIndicatorCanvas(
                count = banners.size,
                currentPageProvider = { pagerState.currentPage },
                pageOffsetProvider = { pagerState.currentPageOffsetFraction }
            )
        }
    }
}

@Composable
private fun BannerIndicatorCanvas(
    count: Int,
    currentPageProvider: () -> Int,
    pageOffsetProvider: () -> Float
) {
    // Reading pagerState strictly inside Canvas draw phase yields zero recompositions while sliding
    val dotGapDp = 6.dp
    val dotDiameterDp = 7.dp
    val activePillWidthDp = 24.dp
    val totalWidth = activePillWidthDp + (dotDiameterDp * (count - 1)) + (dotGapDp * (count - 1))

    Canvas(
        modifier = Modifier
            .width(totalWidth)
            .height(dotDiameterDp)
    ) {
        val dotDiameter = dotDiameterDp.toPx()
        val activeWidth = activePillWidthDp.toPx()
        val gap = dotGapDp.toPx()
        val corner = CornerRadius(dotDiameter / 2f, dotDiameter / 2f)

        val currentPage = currentPageProvider().coerceIn(0, (count - 1).coerceAtLeast(0))
        val fraction = pageOffsetProvider().coerceIn(-1f, 1f)
        val continuousPage = (currentPage + fraction).coerceIn(0f, (count - 1).toFloat())

        val step = dotDiameter + gap
        val dotCenterOffset = (activeWidth - dotDiameter) / 2f

        for (i in 0 until count) {
            drawRoundRect(
                color = BannerDotInactiveColor,
                topLeft = Offset(i * step + dotCenterOffset, 0f),
                size = Size(dotDiameter, dotDiameter),
                cornerRadius = corner
            )
        }

        val activeX = (continuousPage * step).coerceIn(0f, (size.width - activeWidth).coerceAtLeast(0f))
        drawRoundRect(
            brush = BrandGradientBrush,
            topLeft = Offset(activeX, 0f),
            size = Size(activeWidth, dotDiameter),
            cornerRadius = corner
        )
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
    Column(
        modifier = Modifier
            .width(172.dp)
            .clip(ContinueCardShape)
            .background(GalaxySurface)
            .then(clickModifier)
    ) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(ContinueOverlayColor)
                    }
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .align(Alignment.Center)
                    .background(BrandGradientBrush, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = StarlightWhite
                )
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
    newAnimeIds: Set<String>,
    newBadgeText: String,
    seeAllText: String,
    rowState: LazyListState,
    onSeeAll: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    Column {
        SectionHeader(title = title, actionLabel = seeAllText, onAction = onSeeAll)
        Spacer(Modifier.height(10.dp))
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }, contentType = { "poster_card" }) { anime ->
                PosterCard(
                    anime = anime,
                    newBadgeText = newBadgeText,
                    isNew = newAnimeIds.contains(anime.id),
                    onAnimeClick = onOpenAnime
                )
            }
        }
    }
}
