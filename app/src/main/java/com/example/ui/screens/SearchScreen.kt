package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.PosterCard
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.LiveSearchSuggestion
import kotlinx.coroutines.delay

private val SearchInputShape = RoundedCornerShape(16.dp)
private val SuggestionRowShape = RoundedCornerShape(14.dp)
private val RankBadgeShape = RoundedCornerShape(8.dp)

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    strings: AppStrings,
    trendingTerms: List<String>,
    recentAnime: List<AnimeItem>,
    mostSearchedAnime: List<AnimeItem>,
    popularGenres: List<Pair<String, Int>>,
    recentSearches: List<String>,
    newAnimeIds: Set<String>,
    liveSuggestionsProvider: (String) -> List<LiveSearchSuggestion>,
    onBack: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onOpenAnimeFromSearch: (AnimeItem, String) -> Unit,
    onClearRecentSearches: () -> Unit
) {
    BackHandler(onBack = onBack)

    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    var entered by remember { mutableStateOf(false) }

    // 200ms transform + opacity entrance
    val introProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "search_intro"
    )

    LaunchedEffect(Unit) {
        entered = true
        delay(60L)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(200L)
            debouncedQuery = searchQuery
        }
    }

    val liveSuggestions = remember(debouncedQuery, recentAnime, mostSearchedAnime) {
        if (debouncedQuery.isBlank()) emptyList() else liveSuggestionsProvider(debouncedQuery)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .graphicsLayer {
                alpha = introProgress
                translationY = (1f - introProgress) * 28f
            }
    ) {
        // Top Search Header with Back Arrow & Focused Search Field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    onBack()
                },
                modifier = Modifier.testTag("search_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = StarlightWhite
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = strings.searchPlaceholder,
                        color = LavenderMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = SakuraPink)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                debouncedQuery = ""
                            },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = strings.clear, tint = LavenderMuted)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val trimmed = searchQuery.trim()
                        if (trimmed.isNotEmpty()) {
                            focusManager.clearFocus()
                            onSubmitSearch(trimmed)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GalaxySurface,
                    unfocusedContainerColor = GalaxySurface,
                    focusedBorderColor = NeonMagenta,
                    unfocusedBorderColor = GalaxyBorder,
                    focusedTextColor = StarlightWhite,
                    unfocusedTextColor = StarlightWhite,
                    cursorColor = NeonMagenta
                ),
                shape = SearchInputShape,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .testTag("search_page_input")
            )
        }

        if (searchQuery.isBlank()) {
            // Empty Input Discovery Sections
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("search_empty_sections_list"),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Trending Searches
                if (trendingTerms.isNotEmpty()) {
                    item(key = "trending_searches", contentType = "trending_searches") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SearchSectionTitle(title = strings.trendingSearches)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                trendingTerms.forEachIndexed { idx, term ->
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = GalaxySurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (idx < 3) NeonMagenta.copy(alpha = 0.65f) else GalaxyBorder
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .clickable {
                                                focusManager.clearFocus()
                                                onSubmitSearch(term)
                                            }
                                            .testTag("trending_chip_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = if (idx < 3) NeonMagenta else SakuraPink,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SakuraPink,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = StarlightWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. New on Anime Galaxy
                if (recentAnime.isNotEmpty()) {
                    item(key = "new_on_galaxy", contentType = "new_on_galaxy") {
                        Column {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                SearchSectionTitle(title = strings.newOnAnimeGalaxy)
                            }
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentAnime.take(10), key = { "new_${it.id}" }, contentType = { "poster_card" }) { anime ->
                                    PosterCard(
                                        anime = anime,
                                        newBadgeText = strings.newBadge,
                                        isNew = newAnimeIds.contains(anime.id),
                                        cardWidth = 108.dp,
                                        cardHeight = 162.dp,
                                        onAnimeClick = {
                                            focusManager.clearFocus()
                                            onOpenAnimeFromSearch(anime, "")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Most Searched (Ranked List 1, 2, 3...)
                if (mostSearchedAnime.isNotEmpty()) {
                    item(key = "most_searched_header", contentType = "section_header") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SearchSectionTitle(title = strings.mostSearched)
                        }
                    }
                    itemsIndexed(
                        items = mostSearchedAnime,
                        key = { _, item -> "most_${item.id}" },
                        contentType = { _, _ -> "most_searched_row" }
                    ) { index, anime ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(SuggestionRowShape)
                                .background(GalaxySurface)
                                .border(1.dp, GalaxyBorder, SuggestionRowShape)
                                .clickable {
                                    focusManager.clearFocus()
                                    onOpenAnimeFromSearch(anime, "")
                                }
                                .padding(10.dp)
                                .testTag("most_searched_row_${index + 1}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .then(
                                        if (index < 3) {
                                            Modifier.background(BrandGradientBrush, RankBadgeShape)
                                        } else {
                                            Modifier.background(GalaxySurfaceVariant, RankBadgeShape)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StarlightWhite
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            GalaxyAsyncImage(
                                url = anime.posterUrl,
                                contentDescription = anime.title,
                                targetWidthPx = 120,
                                targetHeightPx = 180,
                                modifier = Modifier
                                    .width(44.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = anime.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StarlightWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val genresLabel = anime.genres.take(3).joinToString(" • ").ifBlank {
                                    anime.type.uppercase()
                                }
                                Text(
                                    text = genresLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LavenderMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = LavenderMuted
                            )
                        }
                    }
                }

                // 4. Popular Genres
                if (popularGenres.isNotEmpty()) {
                    item(key = "popular_genres", contentType = "popular_genres") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SearchSectionTitle(title = strings.popularGenres)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                popularGenres.take(12).forEach { (genre, _) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(GalaxySurfaceVariant)
                                            .border(1.dp, GalaxyBorder, RoundedCornerShape(99.dp))
                                            .clickable {
                                                focusManager.clearFocus()
                                                onSubmitSearch(genre)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                            .testTag("popular_genre_$genre")
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SakuraPink
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Recent Searches (Device-local with Clear button)
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_searches", contentType = "recent_searches") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SearchSectionTitle(title = strings.recentSearches)
                                TextButton(
                                    onClick = onClearRecentSearches,
                                    modifier = Modifier.testTag("search_clear_recent_button")
                                ) {
                                    Text(strings.clear, color = SakuraPink)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recentSearches, key = { "rec_$it" }, contentType = { "recent_chip" }) { recent ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onSubmitSearch(recent)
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
                                            containerColor = GalaxySurface,
                                            labelColor = StarlightWhite,
                                            iconColor = SakuraPink
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Live Debounced Suggestions List
            if (debouncedQuery.isNotBlank() && liveSuggestions.isEmpty()) {
                EmptyStateIllustration(
                    title = strings.noResultsTitle,
                    subtitle = strings.noResultsSubtitle,
                    actionLabel = "${strings.seeAll}: \"${searchQuery.trim()}\"",
                    onAction = {
                        focusManager.clearFocus()
                        onSubmitSearch(searchQuery.trim())
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("search_live_suggestions_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = liveSuggestions,
                        key = { item ->
                            when (item) {
                                is LiveSearchSuggestion.AnimeSuggestion -> "sug_anime_${item.anime.id}"
                                is LiveSearchSuggestion.TaxonomySuggestion -> "sug_tax_${item.isGenre}_${item.label}"
                            }
                        },
                        contentType = { item ->
                            if (item is LiveSearchSuggestion.AnimeSuggestion) "anime_sug" else "tax_sug"
                        }
                    ) { suggestion ->
                        when (suggestion) {
                            is LiveSearchSuggestion.AnimeSuggestion -> {
                                val anime = suggestion.anime
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(SuggestionRowShape)
                                        .background(GalaxySurface)
                                        .border(1.dp, GalaxyBorder, SuggestionRowShape)
                                        .clickable {
                                            focusManager.clearFocus()
                                            onOpenAnimeFromSearch(anime, searchQuery.trim())
                                        }
                                        .padding(8.dp)
                                        .testTag("live_sug_anime_${anime.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GalaxyAsyncImage(
                                        url = anime.posterUrl,
                                        contentDescription = anime.title,
                                        targetWidthPx = 120,
                                        targetHeightPx = 180,
                                        modifier = Modifier
                                            .width(42.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = anime.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StarlightWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = anime.type.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SakuraPink,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (anime.genres.isNotEmpty()) {
                                                Text(
                                                    text = " • ${anime.genres.take(2).joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LavenderMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = LavenderMuted
                                    )
                                }
                            }

                            is LiveSearchSuggestion.TaxonomySuggestion -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(SuggestionRowShape)
                                        .background(GalaxySurfaceVariant)
                                        .border(1.dp, GalaxyBorder, SuggestionRowShape)
                                        .clickable {
                                            focusManager.clearFocus()
                                            onSubmitSearch(suggestion.label)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("live_sug_tax_${suggestion.label}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(NeonPurple.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (suggestion.isGenre) Icons.Filled.Tag else Icons.Filled.Category,
                                            contentDescription = null,
                                            tint = SakuraPink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = suggestion.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StarlightWhite
                                        )
                                        Text(
                                            text = "${suggestion.matchCount} ${strings.resultsLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LavenderMuted
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = SakuraPink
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
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = StarlightWhite,
        fontWeight = FontWeight.Bold
    )
}
