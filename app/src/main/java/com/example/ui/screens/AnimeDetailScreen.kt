package com.example.ui.screens

import android.content.Intent
import android.os.Build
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.ActiveDownload
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.model.DownloadStatus
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.ui.components.EmptyStateIllustration
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.GradientButton
import com.example.ui.theme.AmberStar
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import com.example.util.NetworkRangeChecker

private val HeroOverlayBrush = Brush.verticalGradient(
    listOf(
        MidnightBg.copy(alpha = 0.45f),
        MidnightBg.copy(alpha = 0.72f),
        MidnightBg
    )
)
private val DetailPosterBorderBrush = Brush.linearGradient(listOf(NeonPurple, NeonMagenta))
private val DetailPosterShape = RoundedCornerShape(16.dp)
private val EpisodeCardShape = RoundedCornerShape(16.dp)
private val EpisodeCardBorder = BorderStroke(1.dp, GalaxyBorder.copy(alpha = 0.7f))
private val EpisodeThumbShape = RoundedCornerShape(12.dp)
private val EpisodeThumbOverlayBg = MidnightBg.copy(alpha = 0.35f)
private val EpisodeBadgeBg = MidnightBg.copy(alpha = 0.8f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailScreen(
    anime: AnimeItem?,
    episodesBySeason: Map<String, List<Episode>>,
    isInMyList: Boolean,
    watchHistory: List<WatchHistoryItem>,
    downloadedEpisodes: List<DownloadedEpisode>,
    activeDownloads: Map<String, ActiveDownload>,
    strings: AppStrings,
    onBack: () -> Unit,
    onToggleMyList: (String) -> Unit,
    onPlayEpisode: (seasonId: String, episode: Episode, allSeasonEpisodes: List<Episode>) -> Unit,
    onDownloadEpisode: (seasonName: String, episode: Episode, source: VideoSource) -> Unit,
    onCancelDownload: (episodeId: String) -> Unit,
    onSelectGenre: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    if (anime == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NeonMagenta)
        }
        return
    }

    val sortedSeasons = remember(anime.seasons) { anime.seasons.sortedBy { it.order } }
    var selectedSeasonId by rememberSaveable(anime.id) {
        mutableStateOf(sortedSeasons.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(sortedSeasons) {
        if (sortedSeasons.isNotEmpty() && sortedSeasons.none { it.id == selectedSeasonId }) {
            selectedSeasonId = sortedSeasons.first().id
        }
    }

    var expandDescription by rememberSaveable(anime.id) { mutableStateOf(false) }
    var episodePendingQualityPick by remember { mutableStateOf<Episode?>(null) }

    val currentEpisodes = remember(episodesBySeason, selectedSeasonId, sortedSeasons) {
        val key = selectedSeasonId.ifBlank { sortedSeasons.firstOrNull()?.id ?: episodesBySeason.keys.firstOrNull().orEmpty() }
        episodesBySeason[key].orEmpty().sortedWith(compareBy<Episode> { it.order }.thenBy { it.createdAt })
    }
    val currentSeasonName = sortedSeasons.firstOrNull { it.id == selectedSeasonId }?.name ?: "Season 1"

    val historyByEpisode = remember(watchHistory) {
        watchHistory.associateBy { it.episodeId }
    }
    val downloadedIds = remember(downloadedEpisodes) {
        downloadedEpisodes.map { it.episodeId }.toSet()
    }

    val firstEpisodeWarmUrl = remember(currentEpisodes) {
        currentEpisodes.firstOrNull()?.sources?.firstOrNull {
            ContentSanitizer.detectSourceType(it.url, it.type) == "direct" &&
                ContentSanitizer.isValidHttpUrl(it.url)
        }?.url
    }
    LaunchedEffect(firstEpisodeWarmUrl) {
        if (!firstEpisodeWarmUrl.isNullOrBlank()) {
            NetworkRangeChecker.warmUpUrl(firstEpisodeWarmUrl)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Poster Hero Header
        item(key = "hero_header", contentType = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                GalaxyAsyncImage(
                    url = anime.posterUrl,
                    contentDescription = null,
                    targetWidthPx = 400,
                    targetHeightPx = 300,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HeroOverlayBrush)
                )

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(MidnightBg.copy(alpha = 0.65f))
                        .align(Alignment.TopStart)
                        .testTag("detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StarlightWhite)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    GalaxyAsyncImage(
                        url = anime.posterUrl,
                        contentDescription = anime.title,
                        targetWidthPx = 260,
                        targetHeightPx = 390,
                        modifier = Modifier
                            .width(122.dp)
                            .aspectRatio(2f / 3f)
                            .clip(DetailPosterShape)
                            .border(1.5.dp, DetailPosterBorderBrush, DetailPosterShape)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = anime.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = StarlightWhite,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = AmberStar,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = String.format("%.1f", anime.rating),
                                style = MaterialTheme.typography.labelLarge,
                                color = StarlightWhite
                            )
                            Text("• ${anime.year}", style = MaterialTheme.typography.bodyMedium, color = LavenderMuted)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NeonPurple.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = anime.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakuraPink,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        val validGenres = remember(anime.genres) {
                            ContentSanitizer.sanitizeGenresList(anime.genres)
                        }
                        if (validGenres.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                validGenres.forEach { genre ->
                                    Surface(
                                        onClick = { onSelectGenre(genre) },
                                        shape = RoundedCornerShape(99.dp),
                                        color = GalaxySurfaceVariant.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SakuraPink,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons (Play, My List, Share)
        item(key = "actions", contentType = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradientButton(
                    text = strings.play,
                    onClick = {
                        val firstEp = currentEpisodes.firstOrNull()
                            ?: episodesBySeason.values.flatten().firstOrNull()
                        if (firstEp != null) {
                            val listForSeason = episodesBySeason[firstEp.seasonId].orEmpty()
                            onPlayEpisode(firstEp.seasonId, firstEp, listForSeason)
                        }
                    },
                    enabled = currentEpisodes.isNotEmpty() || episodesBySeason.values.any { it.isNotEmpty() },
                    leadingIcon = {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = StarlightWhite)
                    },
                    testTag = "detail_play_button",
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = { onToggleMyList(anime.id) },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isInMyList) NeonMagenta else GalaxyBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("detail_mylist_button")
                ) {
                    Icon(
                        imageVector = if (isInMyList) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = null,
                        tint = if (isInMyList) NeonMagenta else StarlightWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isInMyList) strings.inMyList else strings.addToMyList,
                        color = if (isInMyList) SakuraPink else StarlightWhite
                    )
                }

                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Watch ${anime.title} (★ ${anime.rating}) on Anime Galaxy Network!\n\n${anime.description}"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, strings.share))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GalaxySurface)
                        .border(1.dp, GalaxyBorder, RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Filled.Share, contentDescription = strings.share, tint = StarlightWhite)
                }
            }
        }

        // Expandable Description
        if (anime.description.isNotBlank()) {
            item(key = "description", contentType = "description") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = anime.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LavenderMuted,
                        maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (anime.description.length > 110) {
                        Text(
                            text = if (expandDescription) strings.showLess else strings.readMore,
                            style = MaterialTheme.typography.labelLarge,
                            color = SakuraPink,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable { expandDescription = !expandDescription }
                        )
                    }
                }
            }
        }

        // Season Selector
        if (sortedSeasons.isNotEmpty()) {
            item(key = "season_selector", contentType = "seasons") {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Text(
                        text = strings.seasons,
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightWhite,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sortedSeasons, key = { it.id }, contentType = { "season_chip" }) { season ->
                            val selected = season.id == selectedSeasonId
                            FilterChip(
                                selected = selected,
                                onClick = { selectedSeasonId = season.id },
                                label = { Text(season.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonPurple,
                                    selectedLabelColor = StarlightWhite,
                                    containerColor = GalaxySurface,
                                    labelColor = LavenderMuted
                                )
                            )
                        }
                    }
                }
            }
        }

        // Episodes Header
        item(key = "episodes_header", contentType = "header") {
            Text(
                text = "${strings.episodes} (${currentEpisodes.size})",
                style = MaterialTheme.typography.titleLarge,
                color = StarlightWhite,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            )
        }

        if (currentEpisodes.isEmpty()) {
            item(key = "no_episodes", contentType = "empty") {
                EmptyStateIllustration(
                    title = strings.episodes,
                    subtitle = strings.noEpisodesYet
                )
            }
        } else {
            items(currentEpisodes, key = { it.id }, contentType = { "episode_row" }) { episode ->
                val historyFraction = historyByEpisode[episode.id]?.progressFraction ?: 0f
                val isDownloaded = downloadedIds.contains(episode.id)
                val activeDl = activeDownloads[episode.id]
                EpisodeRowCard(
                    episode = episode,
                    animePosterUrl = anime.posterUrl,
                    historyFraction = historyFraction,
                    isDownloaded = isDownloaded,
                    activeDownload = activeDl,
                    episodePrefix = strings.episodePrefix,
                    cancelLabel = strings.cancel,
                    onPlayClick = {
                        onPlayEpisode(
                            selectedSeasonId.ifBlank { episode.seasonId },
                            episode,
                            currentEpisodes
                        )
                    },
                    onDownloadClick = {
                        if (episode.sources.size == 1) {
                            onDownloadEpisode(currentSeasonName, episode, episode.sources.first())
                        } else {
                            episodePendingQualityPick = episode
                        }
                    },
                    onCancelDownload = onCancelDownload
                )
            }
        }
    }

    // Quality Picker Dialog for Download
    val pendingEp = episodePendingQualityPick
    if (pendingEp != null) {
        AlertDialog(
            onDismissRequest = { episodePendingQualityPick = null },
            containerColor = GalaxySurface,
            title = { Text(strings.selectQuality, color = StarlightWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingEp.sources.forEach { src ->
                        Surface(
                            onClick = {
                                episodePendingQualityPick = null
                                onDownloadEpisode(currentSeasonName, pendingEp, src)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = GalaxySurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(src.quality, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                                Text(src.type.uppercase(), style = MaterialTheme.typography.labelSmall, color = SakuraPink)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { episodePendingQualityPick = null }) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}

@Composable
private fun EpisodeRowCard(
    episode: Episode,
    animePosterUrl: String,
    historyFraction: Float,
    isDownloaded: Boolean,
    activeDownload: ActiveDownload?,
    episodePrefix: String,
    cancelLabel: String,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownload: (String) -> Unit
) {
    val qualitiesText = remember(episode.sources) {
        episode.sources.joinToString(" • ") { it.quality }
    }
    Surface(
        onClick = onPlayClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        shape = EpisodeCardShape,
        color = GalaxySurface,
        border = EpisodeCardBorder
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(106.dp)
                        .height(64.dp)
                        .clip(EpisodeThumbShape)
                ) {
                    GalaxyAsyncImage(
                        url = episode.thumbnailUrl.ifBlank { animePosterUrl },
                        contentDescription = episode.title,
                        targetWidthPx = 220,
                        targetHeightPx = 136,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                drawContent()
                                drawRect(EpisodeThumbOverlayBg)
                            }
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.Center)
                            .background(BrandGradientBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = StarlightWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .background(EpisodeBadgeBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "$episodePrefix ${episode.order}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SakuraPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.title.ifBlank { "$episodePrefix ${episode.order}" },
                        style = MaterialTheme.typography.titleSmall,
                        color = StarlightWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (qualitiesText.isNotEmpty()) {
                        Text(
                            text = qualitiesText,
                            style = MaterialTheme.typography.labelSmall,
                            color = LavenderMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when {
                    isDownloaded -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Downloaded",
                            tint = EmeraldSuccess,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    activeDownload != null &&
                        (activeDownload.status == DownloadStatus.DOWNLOADING ||
                            activeDownload.status == DownloadStatus.QUEUED) -> {
                        val isQueued = activeDownload.status == DownloadStatus.QUEUED
                        Box(contentAlignment = Alignment.Center) {
                            if (isQueued) {
                                CircularProgressIndicator(
                                    color = NeonPurple,
                                    trackColor = GalaxySurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                    strokeWidth = 3.dp
                                )
                            } else {
                                CircularProgressIndicator(
                                    progress = { activeDownload.progressPercent / 100f },
                                    color = NeonMagenta,
                                    trackColor = GalaxySurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                    strokeWidth = 3.dp
                                )
                            }
                            IconButton(
                                onClick = { onCancelDownload(episode.id) },
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("episode_cancel_download_${episode.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = cancelLabel,
                                    tint = StarlightWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    episode.sources.isNotEmpty() -> {
                        IconButton(onClick = onDownloadClick) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Download",
                                tint = SakuraPink
                            )
                        }
                    }
                }
            }

            if (historyFraction > 0.02f) {
                LinearProgressIndicator(
                    progress = { historyFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = NeonMagenta,
                    trackColor = GalaxySurfaceVariant
                )
            }
        }
    }
}
