package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.PosterCard
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.StarlightWhite

@Composable
fun MyListScreen(
    currentUser: UserProfile?,
    myListAnime: List<AnimeItem>,
    strings: AppStrings,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    onOpenLogin: () -> Unit,
    onOpenAnime: (String) -> Unit
) {
    var pageLimit by remember { mutableIntStateOf(20) }
    val pagedItems = remember(myListAnime, pageLimit) {
        myListAnime.take(pageLimit)
    }
    val shouldLoadMore by remember(myListAnime.size, pageLimit) {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (pagedItems.size - 6).coerceAtLeast(0)
        }
    }
    LaunchedEffect(shouldLoadMore, myListAnime.size) {
        if (shouldLoadMore && pageLimit < myListAnime.size) {
            pageLimit += 20
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Text(
            text = strings.navMyList,
            style = MaterialTheme.typography.headlineMedium,
            color = StarlightWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        if (currentUser == null) {
            EmptyStateIllustration(
                title = strings.loginRequiredTitle,
                subtitle = strings.loginRequiredMessage,
                actionLabel = strings.login,
                onAction = onOpenLogin,
                modifier = Modifier.weight(1f)
            )
        } else if (myListAnime.isEmpty()) {
            EmptyStateIllustration(
                title = strings.myListEmptyTitle,
                subtitle = strings.myListEmptySubtitle,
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
