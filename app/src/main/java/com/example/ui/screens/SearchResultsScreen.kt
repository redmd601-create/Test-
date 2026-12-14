package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.SearchSortOption
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.PosterCard
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.SearchQueryResults

private const val PAGE_SIZE = 20

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchResultsScreen(
    query: String,
    strings: AppStrings,
    newAnimeIds: Set<String>,
    trendingTerms: List<String>,
    popularGenres: List<Pair<String, Int>>,
    searchCatalogProvider: (query: String, genreFilter: String?, sortOption: SearchSortOption) -> SearchQueryResults,
    onLoadMoreFromNetwork: () -> Unit,
    onBack: () -> Unit,
    onOpenAnimeFromSearch: (AnimeItem, String) -> Unit,
    onSearchNewTerm: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedGenre by rememberSaveable(query) { mutableStateOf<String?>(null) }
    var sortOption by rememberSaveable(query) { mutableStateOf(SearchSortOption.RELEVANCE) }
    var pageLimit by rememberSaveable(query, selectedGenre, sortOption) { mutableIntStateOf(PAGE_SIZE) }
    val gridState = rememberLazyGridState()

    val queryResults = remember(query, selectedGenre, sortOption) {
        searchCatalogProvider(query, selectedGenre, sortOption)
    }
    val allMatched = queryResults.items
    val visibleItems = remember(allMatched, pageLimit) {
        allMatched.take(pageLimit)
    }
    val hasMorePages = allMatched.size > visibleItems.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Header with Back, Query Title, and Result Count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("search_results_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = StarlightWhite
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = query,
                    style = MaterialTheme.typography.headlineSmall,
                    color = StarlightWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${allMatched.size} ${strings.resultsLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SakuraPink,
                    modifier = Modifier.testTag("search_results_count")
                )
            }
        }

        // Sort Pills (Relevance, Newest, Top Rated)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val sorts = listOf(
                SearchSortOption.RELEVANCE to strings.sortRelevance,
                SearchSortOption.NEWEST to strings.sortNewest,
                SearchSortOption.TOP_RATED to strings.sortTopRated
            )
            items(sorts, key = { it.first.name }) { (opt, label) ->
                val active = sortOption == opt
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (active) NeonPurple else GalaxySurface)
                        .border(1.dp, if (active) NeonPurple else GalaxyBorder, RoundedCornerShape(99.dp))
                        .clickable { sortOption = opt }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("sort_${opt.name}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) StarlightWhite else LavenderMuted
                    )
                }
            }
        }

        // Genre Filter Chips (Refine Results)
        if (queryResults.availableGenres.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "genre_all") {
                    val active = selectedGenre == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) NeonMagenta else GalaxySurfaceVariant)
                            .border(1.dp, if (active) NeonMagenta else GalaxyBorder, RoundedCornerShape(99.dp))
                            .clickable { selectedGenre = null }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = strings.allCategories,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) StarlightWhite else LavenderMuted
                        )
                    }
                }
                items(queryResults.availableGenres, key = { "rf_$it" }) { genre ->
                    val active = selectedGenre.equals(genre, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) NeonMagenta else GalaxySurfaceVariant)
                            .border(1.dp, if (active) NeonMagenta else GalaxyBorder, RoundedCornerShape(99.dp))
                            .clickable {
                                selectedGenre = if (active) null else genre
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("refine_genre_$genre")
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) StarlightWhite else SakuraPink
                        )
                    }
                }
            }
        }

        if (allMatched.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStateIllustration(
                    title = strings.noResultsTitle,
                    subtitle = strings.noResultsSubtitle
                )
                val fallbackSuggestions = (trendingTerms.take(4) + popularGenres.take(4).map { it.first }).distinct()
                if (fallbackSuggestions.isNotEmpty()) {
                    Text(
                        text = strings.tryPopularSearches,
                        style = MaterialTheme.typography.labelLarge,
                        color = SakuraPink
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fallbackSuggestions.forEach { term ->
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = GalaxySurface,
                                border = BorderStroke(1.dp, GalaxyBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { onSearchNewTerm(term) }
                            ) {
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StarlightWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_results_grid")
            ) {
                items(visibleItems, key = { it.id }, contentType = { "poster_card" }) { anime ->
                    val onOpenItem: (String) -> Unit = remember(anime.id, query, onOpenAnimeFromSearch) {
                        { _: String -> onOpenAnimeFromSearch(anime, query) }
                    }
                    PosterCard(
                        anime = anime,
                        cardHeight = null,
                        isNew = newAnimeIds.contains(anime.id),
                        newBadgeText = strings.newBadge,
                        onAnimeClick = onOpenItem,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (hasMorePages) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "load_more_footer") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pageLimit += PAGE_SIZE
                                    onLoadMoreFromNetwork()
                                },
                                border = BorderStroke(1.dp, NeonMagenta),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("search_results_load_more")
                            ) {
                                Text(
                                    text = "${strings.loadMore} (${allMatched.size - visibleItems.size})",
                                    color = SakuraPink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
