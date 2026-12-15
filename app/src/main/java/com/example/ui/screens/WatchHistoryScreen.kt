package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.WatchHistoryItem
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite

@Composable
fun WatchHistoryScreen(
    history: List<WatchHistoryItem>,
    strings: AppStrings,
    onBack: () -> Unit,
    onResumeEpisode: (WatchHistoryItem) -> Unit,
    onRemoveItem: (WatchHistoryItem) -> Unit = {},
    onClearAll: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var showClearAllConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StarlightWhite)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = strings.watchHistory,
                style = MaterialTheme.typography.headlineMedium,
                color = StarlightWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (history.isNotEmpty()) {
                TextButton(
                    onClick = { showClearAllConfirm = true },
                    modifier = Modifier.testTag("history_clear_all_button")
                ) {
                    Text(strings.clearAll, color = CrimsonError)
                }
            }
        }

        if (history.isEmpty()) {
            EmptyStateIllustration(
                title = strings.noHistoryTitle,
                subtitle = strings.noHistorySubtitle,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(history, key = { it.episodeId }, contentType = { "history_row" }) { item ->
                    Surface(
                        onClick = { onResumeEpisode(item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_item_${item.episodeId}"),
                        shape = RoundedCornerShape(16.dp),
                        color = GalaxySurface,
                        border = BorderStroke(1.dp, GalaxyBorder)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(90.dp)
                                        .height(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    GalaxyAsyncImage(
                                        url = item.posterUrl,
                                        contentDescription = item.animeTitle,
                                        targetWidthPx = 200,
                                        targetHeightPx = 132,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .align(Alignment.Center)
                                            .clip(CircleShape)
                                            .background(BrandGradientBrush),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = StarlightWhite, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.animeTitle, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.episodeTitle, style = MaterialTheme.typography.bodyMedium, color = SakuraPink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (item.durationSec > 0L) {
                                        Text(
                                            text = "${item.progressSec / 60}m / ${item.durationSec / 60}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LavenderMuted
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveItem(item) },
                                    modifier = Modifier.testTag("history_delete_${item.episodeId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = strings.delete,
                                        tint = CrimsonError
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = NeonMagenta,
                                trackColor = GalaxySurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = GalaxySurface,
            title = { Text(strings.confirmClearHistoryTitle, color = StarlightWhite) },
            text = { Text(strings.confirmClearHistoryMessage, color = LavenderMuted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(strings.clearAll, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearAllConfirm = false },
                    modifier = Modifier.testTag("cancel_clear_history_button")
                ) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}
