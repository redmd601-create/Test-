package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.PosterCard
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.StarlightWhite

@Composable
fun CategoryGridScreen(
    title: String,
    items: List<AnimeItem>,
    strings: AppStrings,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    onLoadMoreFromNetwork: () -> Unit,
    onBack: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var pageLimit by remember(title) { mutableIntStateOf(20) }

    val pagedItems = remember(items, pageLimit) {
        items.take(pageLimit)
    }

    val shouldLoadMore by remember(items.size, pageLimit) {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (pagedItems.size - 6).coerceAtLeast(0)
        }
    }

    LaunchedEffect(shouldLoadMore, items.size) {
        if (shouldLoadMore) {
            if (pageLimit < items.size) {
                pageLimit += 20
            } else {
                onLoadMoreFromNetwork()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = StarlightWhite
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = StarlightWhite
            )
        }

        if (items.isEmpty()) {
            EmptyStateIllustration(
                title = strings.noResultsTitle,
                subtitle = strings.noResultsSubtitle,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(pagedItems, key = { it.id }, contentType = { "poster_card" }) { anime ->
                    PosterCard(
                        anime = anime,
                        newBadgeText = strings.newBadge,
                        onAnimeClick = onOpenAnime,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
