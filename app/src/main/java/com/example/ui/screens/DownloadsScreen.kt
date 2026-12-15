package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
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
import com.example.model.ActiveDownload
import com.example.model.DownloadStatus
import com.example.model.DownloadedEpisode
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.GlassCard
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.NetworkStatus
import java.util.Locale

@Composable
fun DownloadsScreen(
    downloadedEpisodes: List<DownloadedEpisode>,
    activeDownloads: Map<String, ActiveDownload>,
    networkStatus: NetworkStatus,
    strings: AppStrings,
    onPlayOffline: (DownloadedEpisode) -> Unit,
    onDeleteDownloaded: (DownloadedEpisode) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit
) {
    val totalBytes = remember(downloadedEpisodes) {
        downloadedEpisodes.sumOf { it.fileSizeBytes }
    }
    var pendingDeleteDownload by remember { mutableStateOf<DownloadedEpisode?>(null) }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Text(
            text = strings.downloadsTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = StarlightWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        if (!networkStatus.isOnline) {
            OfflineBanner(
                title = strings.offlineBannerTitle,
                subtitle = strings.offlineBannerSubtitle,
                actionText = strings.playOffline,
                onAction = {
                    downloadedEpisodes.firstOrNull()?.let(onPlayOffline)
                }
            )
        }

        // Storage Used Summary Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            cornerRadius = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Storage, contentDescription = null, tint = SakuraPink)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.storageUsed, style = MaterialTheme.typography.labelLarge, color = LavenderMuted)
                    Text(
                        text = "${formatBytes(totalBytes)} • ${downloadedEpisodes.size} ${strings.episodes}",
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightWhite
                    )
                }
            }
        }

        if (downloadedEpisodes.isEmpty() && activeDownloads.isEmpty()) {
            EmptyStateIllustration(
                title = strings.noDownloadsTitle,
                subtitle = strings.noDownloadsSubtitle,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeDownloads.isNotEmpty()) {
                    items(activeDownloads.values.toList(), key = { "active_${it.episodeId}" }, contentType = { "active_download" }) { active ->
                        val isFailed = active.status == DownloadStatus.FAILED
                        val isQueued = active.status == DownloadStatus.QUEUED
                        val isPaused = active.status == DownloadStatus.PAUSED
                        val statusText = when (active.status) {
                            DownloadStatus.QUEUED -> "${active.episodeTitle} (${active.quality}) • ${strings.queuedStatus}"
                            DownloadStatus.DOWNLOADING -> "${active.episodeTitle} (${active.quality}) • ${active.progressPercent}%"
                            DownloadStatus.PAUSED -> "${active.episodeTitle} (${active.quality}) • ${strings.pause} (${active.progressPercent}%)"
                            DownloadStatus.FAILED -> active.errorMessage ?: strings.downloadFailedRetry
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = GalaxySurface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isFailed -> CrimsonError.copy(alpha = 0.7f)
                                    isQueued -> NeonPurple.copy(alpha = 0.6f)
                                    else -> NeonMagenta.copy(alpha = 0.6f)
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(active.animeTitle, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                isFailed -> CrimsonError
                                                isQueued || isPaused -> LavenderMuted
                                                else -> SakuraPink
                                            }
                                        )
                                    }
                                    when (active.status) {
                                        DownloadStatus.QUEUED -> {
                                            Icon(
                                                imageVector = Icons.Filled.HourglassEmpty,
                                                contentDescription = strings.queuedStatus,
                                                tint = NeonPurple,
                                                modifier = Modifier.padding(end = 6.dp).size(18.dp)
                                            )
                                        }
                                        DownloadStatus.DOWNLOADING -> {
                                            IconButton(onClick = { onPauseDownload(active.episodeId) }) {
                                                Icon(Icons.Filled.Pause, contentDescription = strings.pause, tint = StarlightWhite)
                                            }
                                        }
                                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                                            IconButton(onClick = { onResumeDownload(active.episodeId) }) {
                                                Icon(
                                                    imageVector = if (isFailed) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                                                    contentDescription = strings.resume,
                                                    tint = NeonMagenta
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { onCancelDownload(active.episodeId) }) {
                                        Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = CrimsonError)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                if (isQueued) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = NeonPurple,
                                        trackColor = GalaxySurfaceVariant
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        progress = { active.progressPercent / 100f },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = if (isFailed) CrimsonError else NeonMagenta,
                                        trackColor = GalaxySurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                items(downloadedEpisodes, key = { it.episodeId }, contentType = { "downloaded_episode" }) { dl ->
                    Surface(
                        onClick = { onPlayOffline(dl) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_item_${dl.episodeId}"),
                        shape = RoundedCornerShape(16.dp),
                        color = GalaxySurface,
                        border = BorderStroke(1.dp, GalaxyBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                GalaxyAsyncImage(
                                    url = dl.thumbnailUrl.ifBlank { dl.posterUrl },
                                    contentDescription = dl.episodeTitle,
                                    targetWidthPx = 200,
                                    targetHeightPx = 128,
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
                                    Icon(Icons.Filled.PlayArrow, contentDescription = strings.playOffline, tint = StarlightWhite, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dl.animeTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StarlightWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = dl.episodeTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SakuraPink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = strings.downloadedLabel,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${dl.quality} • ${formatBytes(dl.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LavenderMuted
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onPlayOffline(dl) },
                                modifier = Modifier.testTag("download_play_${dl.episodeId}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = strings.play, tint = NeonPurple)
                            }
                            IconButton(
                                onClick = { pendingDeleteDownload = dl },
                                modifier = Modifier.testTag("download_delete_${dl.episodeId}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteDownload?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDownload = null },
            containerColor = GalaxySurface,
            title = { Text(strings.confirmDeleteDownloadTitle, color = StarlightWhite) },
            text = {
                Text(
                    text = "${target.animeTitle} • ${target.episodeTitle}\n\n${strings.confirmDeleteDownloadMessage}",
                    color = LavenderMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteDownload = null
                        onDeleteDownloaded(target)
                    },
                    modifier = Modifier.testTag("confirm_delete_download_button")
                ) {
                    Text(strings.delete, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteDownload = null },
                    modifier = Modifier.testTag("cancel_delete_download_button")
                ) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
