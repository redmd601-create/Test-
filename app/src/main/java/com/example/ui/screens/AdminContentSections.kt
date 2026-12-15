package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.Episode
import com.example.model.Season
import com.example.model.VideoSource
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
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
import com.example.util.LinkTestResult
import com.example.util.NetworkRangeChecker
import kotlinx.coroutines.launch

@Composable
fun AdminAnimeSection(
    animeList: List<AnimeItem>,
    categories: List<Category>,
    allKnownGenres: List<String>,
    strings: AppStrings,
    onSave: (AnimeItem) -> Unit,
    onDelete: (String) -> Unit
) {
    var editingAnime by remember { mutableStateOf<AnimeItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GradientButton(
            text = "${strings.add} ${strings.animeSeries}",
            onClick = { editingAnime = AnimeItem() },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = StarlightWhite) },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(animeList, key = { it.id }) { anime ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GalaxyAsyncImage(
                            url = anime.posterUrl,
                            contentDescription = anime.title,
                            modifier = Modifier
                                .width(50.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(anime.title, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val badgePreview = anime.badgeTag.takeIf { it.isNotBlank() }?.let { " • [$it]" }.orEmpty()
                            Text(
                                text = "${anime.type.uppercase()} • ★ ${anime.rating} • ${anime.year} • ${anime.status}$badgePreview",
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPink
                            )
                            val displayGenres = remember(anime.genres) {
                                ContentSanitizer.sanitizeGenresList(anime.genres)
                            }
                            if (displayGenres.isNotEmpty()) {
                                Text(
                                    text = displayGenres.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LavenderMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { editingAnime = anime }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit, tint = StarlightWhite)
                        }
                        IconButton(onClick = { onDelete(anime.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    editingAnime?.let { initial ->
        AnimeEditorDialog(
            initial = initial,
            categories = categories,
            allKnownGenres = allKnownGenres,
            strings = strings,
            onDismiss = { editingAnime = null },
            onSave = {
                onSave(it)
                editingAnime = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimeEditorDialog(
    initial: AnimeItem,
    categories: List<Category>,
    allKnownGenres: List<String>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (AnimeItem) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var posterUrl by remember { mutableStateOf(initial.posterUrl) }
    var description by remember { mutableStateOf(initial.description) }
    var ratingText by remember { mutableStateOf(if (initial.rating > 0.0) initial.rating.toString() else "8.5") }
    var yearText by remember { mutableStateOf(initial.year.toString()) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "Ongoing" }) }
    var type by remember { mutableStateOf(initial.type.ifBlank { "anime" }) }
    var badgeTag by remember { mutableStateOf(initial.badgeTag) }

    val hadLegacyInvalidGenres = remember(initial.id) {
        ContentSanitizer.hasInvalidLegacyGenres(initial.genres)
    }
    var posterNaturalWidth by remember(posterUrl) { mutableIntStateOf(0) }
    val genreTags = remember {
        mutableStateListOf<String>().apply {
            ContentSanitizer.sanitizeGenresList(initial.genres).forEach { add(it) }
        }
    }
    var genreInput by remember { mutableStateOf("") }

    fun addGenreTag(raw: String) {
        val formatted = ContentSanitizer.formatGenreDisplay(raw)
        if (formatted.isBlank() || formatted.length > ContentSanitizer.MAX_GENRE_LENGTH) return
        val key = ContentSanitizer.normalizeGenreKey(formatted)
        if (genreTags.none { ContentSanitizer.normalizeGenreKey(it) == key }) {
            genreTags.add(formatted)
        }
    }

    val selectedCatIds = remember { mutableStateListOf<String>().apply { addAll(initial.categoryIds) } }
    var error by remember { mutableStateOf<String?>(null) }

    val genreSuggestions = remember(genreInput, genreTags.toList(), allKnownGenres) {
        val currentKeys = genreTags.map { ContentSanitizer.normalizeGenreKey(it) }.toSet()
        val filter = genreInput.trim().lowercase()
        allKnownGenres.filter { g ->
            val key = ContentSanitizer.normalizeGenreKey(g)
            key.length <= ContentSanitizer.MAX_GENRE_LENGTH &&
                !currentKeys.contains(key) &&
                (filter.isBlank() || key.contains(filter))
        }.take(10)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GalaxySurface,
        title = { Text(if (initial.id.isBlank()) "Add Anime / Series" else "Edit Anime / Series", color = StarlightWhite) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ContentSanitizer.isValidHttpUrl(posterUrl)) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(posterUrl.trim())
                            .crossfade(false)
                            .build(),
                        contentDescription = "Poster preview",
                        contentScale = ContentScale.Crop,
                        onSuccess = { state ->
                            posterNaturalWidth = state.result.drawable.intrinsicWidth
                        },
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(2f / 3f)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    label = { Text("Poster Image URL") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = strings.posterSizeTip,
                    style = MaterialTheme.typography.labelSmall,
                    color = LavenderMuted
                )
                if (posterNaturalWidth > 800) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CrimsonError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${strings.posterTooLargeWarning} (${posterNaturalWidth}px)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SakuraPink,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    colors = adminFieldColors(),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ratingText,
                        onValueChange = { ratingText = it },
                        label = { Text("Rating (0-10)") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Year") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Free-text Genres / Types Tag Input (kept strictly separate from Description)
                Text("Genres / Types", style = MaterialTheme.typography.labelLarge, color = SakuraPink)
                if (hadLegacyInvalidGenres) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CrimsonError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.legacyGenresWarning,
                            style = MaterialTheme.typography.labelSmall,
                            color = SakuraPink,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = genreInput,
                    onValueChange = { typed ->
                        if (typed.contains(",")) {
                            typed.split(",").forEach { part -> addGenreTag(part) }
                            genreInput = ""
                        } else {
                            genreInput = typed
                        }
                    },
                    placeholder = { Text(strings.genresInputHint, color = LavenderMuted) },
                    trailingIcon = {
                        if (genreInput.isNotBlank()) {
                            IconButton(onClick = {
                                addGenreTag(genreInput)
                                genreInput = ""
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = strings.add, tint = NeonMagenta)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (genreInput.isNotBlank()) {
                                addGenreTag(genreInput)
                                genreInput = ""
                            }
                        }
                    ),
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (genreTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        genreTags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { genreTags.remove(tag) },
                                label = { Text(tag) },
                                trailingIcon = {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                },
                                colors = InputChipDefaults.inputChipColors(
                                    selectedContainerColor = NeonPurple.copy(alpha = 0.45f),
                                    selectedLabelColor = StarlightWhite,
                                    selectedTrailingIconColor = SakuraPink
                                )
                            )
                        }
                    }
                }

                if (genreSuggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(genreSuggestions, key = { it }) { sug ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    addGenreTag(sug)
                                    genreInput = ""
                                },
                                label = { Text("+ $sug") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GalaxySurfaceVariant,
                                    labelColor = LavenderMuted
                                )
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("anime" to "Anime", "series" to "Series").forEach { (raw, label) ->
                        FilterChip(
                            selected = type == raw,
                            onClick = { type = raw },
                            label = { Text(label) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ongoing", "Completed", "Upcoming").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st) }
                        )
                    }
                }
                Text(strings.badgeLabel, style = MaterialTheme.typography.labelLarge, color = SakuraPink)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("", "NEW", "POPULAR", "TRENDING", "HOT", "TOP").forEach { preset ->
                        val selected = if (preset.isEmpty()) {
                            badgeTag.isBlank()
                        } else {
                            badgeTag.equals(preset, ignoreCase = true)
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { badgeTag = preset },
                            label = { Text(if (preset.isEmpty()) strings.badgeNone else preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonMagenta,
                                selectedLabelColor = StarlightWhite,
                                containerColor = GalaxySurfaceVariant,
                                labelColor = LavenderMuted
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = badgeTag,
                    onValueChange = { typed ->
                        badgeTag = typed.replace("\n", "").take(ContentSanitizer.MAX_BADGE_LENGTH)
                    },
                    label = { Text(strings.badgeCustomHint) },
                    trailingIcon = {
                        if (badgeTag.isNotBlank()) {
                            IconButton(onClick = { badgeTag = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = strings.clear, tint = LavenderMuted)
                            }
                        }
                    },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_anime_badge_input")
                )
                if (categories.isNotEmpty()) {
                    Text(strings.categories, style = MaterialTheme.typography.labelLarge, color = SakuraPink)
                    categories.forEach { cat ->
                        val checked = selectedCatIds.contains(cat.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedCatIds.remove(cat.id) else selectedCatIds.add(cat.id)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedCatIds.add(cat.id) else selectedCatIds.remove(cat.id)
                                }
                            )
                            Text(cat.name, color = StarlightWhite)
                        }
                    }
                }
                error?.let { Text(it, color = CrimsonError, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (genreInput.isNotBlank()) {
                    addGenreTag(genreInput)
                    genreInput = ""
                }
                if (title.isBlank() || !ContentSanitizer.isValidHttpUrl(posterUrl)) {
                    error = "Title and valid Poster URL are required."
                    return@TextButton
                }
                onSave(
                    initial.copy(
                        title = title,
                        posterUrl = posterUrl,
                        description = description,
                        rating = (ratingText.toDoubleOrNull() ?: 8.0).coerceIn(0.0, 10.0),
                        year = yearText.toIntOrNull() ?: 2025,
                        status = status,
                        genres = genreTags.toList(),
                        categoryIds = selectedCatIds.toList(),
                        type = type,
                        badgeTag = ContentSanitizer.sanitizeBadgeTag(badgeTag)
                    )
                )
            }) { Text(strings.save, color = NeonMagenta) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = LavenderMuted) }
        }
    )
}

@Composable
fun AdminEpisodesSection(
    animeList: List<AnimeItem>,
    episodesBySeason: Map<String, List<Episode>>,
    strings: AppStrings,
    onSelectAnime: (String) -> Unit,
    onSaveSeason: (String, Season) -> Unit,
    onDeleteSeason: (String, String) -> Unit,
    onSaveEpisode: (Episode) -> Unit,
    onBulkAddEpisodes: (String, String, String, Int) -> Unit,
    onDeleteEpisode: (String, String, String) -> Unit,
    onReorderEpisodes: (String, String, List<Episode>) -> Unit
) {
    if (animeList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Create an anime/series first.", color = LavenderMuted)
        }
        return
    }

    var selectedAnimeId by remember { mutableStateOf(animeList.first().id) }
    val selectedAnime = animeList.firstOrNull { it.id == selectedAnimeId } ?: animeList.first()
    LaunchedEffect(selectedAnime.id) { onSelectAnime(selectedAnime.id) }

    val seasons = remember(selectedAnime.seasons) { selectedAnime.seasons.sortedBy { it.order } }
    var selectedSeasonId by remember(selectedAnime.id) { mutableStateOf(seasons.firstOrNull()?.id.orEmpty()) }
    LaunchedEffect(seasons) {
        if (seasons.isNotEmpty() && seasons.none { it.id == selectedSeasonId }) {
            selectedSeasonId = seasons.first().id
        }
    }

    val currentEpisodes = episodesBySeason[selectedSeasonId].orEmpty()
        .sortedWith(compareBy<Episode> { it.order }.thenBy { it.createdAt })

    var animeDropdownExpanded by remember { mutableStateOf(false) }
    var editingSeason by remember { mutableStateOf<Season?>(null) }
    var seasonNameInput by remember { mutableStateOf("") }
    var editingEpisode by remember { mutableStateOf<Episode?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var bulkText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            OutlinedButton(
                onClick = { animeDropdownExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Selected: ${selectedAnime.title}", color = StarlightWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(
                expanded = animeDropdownExpanded,
                onDismissRequest = { animeDropdownExpanded = false },
                modifier = Modifier.background(GalaxySurfaceVariant)
            ) {
                animeList.forEach { a ->
                    DropdownMenuItem(
                        text = { Text(a.title, color = StarlightWhite) },
                        onClick = {
                            selectedAnimeId = a.id
                            animeDropdownExpanded = false
                        }
                    )
                }
            }
        }

        // Faststart / HLS Tip Banner for Admin
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonPurple.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = strings.adminFaststartTip,
                style = MaterialTheme.typography.labelSmall,
                color = SakuraPink,
                modifier = Modifier.padding(10.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.seasons, style = MaterialTheme.typography.titleSmall, color = SakuraPink, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                seasonNameInput = "Season ${seasons.size + 1}"
                editingSeason = Season(order = seasons.size + 1)
            }) {
                Text("+ Season", color = NeonMagenta)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(seasons, key = { it.id }) { s ->
                val selected = s.id == selectedSeasonId
                FilterChip(
                    selected = selected,
                    onClick = { selectedSeasonId = s.id },
                    label = { Text(s.name) },
                    trailingIcon = if (selected) {
                        {
                            Row {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Rename",
                                    modifier = Modifier.size(16.dp).clickable {
                                        seasonNameInput = s.name
                                        editingSeason = s
                                    }
                                )
                                if (seasons.size > 1) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete",
                                        tint = CrimsonError,
                                        modifier = Modifier.size(16.dp).clickable {
                                            onDeleteSeason(selectedAnime.id, s.id)
                                        }
                                    )
                                }
                            }
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonPurple,
                        selectedLabelColor = StarlightWhite,
                        containerColor = GalaxySurface,
                        labelColor = LavenderMuted
                    )
                )
            }
        }

        if (selectedSeasonId.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GradientButton(
                    text = "${strings.add} Episode",
                    onClick = {
                        editingEpisode = Episode(
                            animeId = selectedAnime.id,
                            seasonId = selectedSeasonId,
                            title = "Episode ${currentEpisodes.size + 1}",
                            order = currentEpisodes.size + 1,
                            sources = listOf(VideoSource(quality = "720p", url = "", type = "direct"))
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = StarlightWhite) },
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        bulkText = ""
                        showBulkDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.PlaylistAdd, contentDescription = null, tint = SakuraPink)
                    Spacer(Modifier.width(6.dp))
                    Text("Bulk", color = StarlightWhite)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(currentEpisodes, key = { _, ep -> ep.id }) { idx, ep ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GalaxyAsyncImage(
                            url = ep.thumbnailUrl.ifBlank { selectedAnime.posterUrl },
                            contentDescription = ep.title,
                            modifier = Modifier.width(64.dp).height(44.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ep.order}. ${ep.title}", style = MaterialTheme.typography.titleSmall, color = StarlightWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val durBadge = if (ep.durationSec > 0) " • ${ep.durationSec / 60}m" else ""
                            Text("${ep.sources.size} source(s)$durBadge", style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                        }
                        if (idx > 0) {
                            IconButton(onClick = {
                                val m = currentEpisodes.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx - 1, item)
                                onReorderEpisodes(selectedAnime.id, selectedSeasonId, m)
                            }) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Up", tint = LavenderMuted) }
                        }
                        if (idx < currentEpisodes.lastIndex) {
                            IconButton(onClick = {
                                val m = currentEpisodes.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx + 1, item)
                                onReorderEpisodes(selectedAnime.id, selectedSeasonId, m)
                            }) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Down", tint = LavenderMuted) }
                        }
                        IconButton(onClick = { editingEpisode = ep }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit, tint = StarlightWhite)
                        }
                        IconButton(onClick = { onDeleteEpisode(selectedAnime.id, selectedSeasonId, ep.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    editingSeason?.let { s ->
        AlertDialog(
            onDismissRequest = { editingSeason = null },
            containerColor = GalaxySurface,
            title = { Text(if (s.id.isBlank()) "Add Season" else "Rename Season", color = StarlightWhite) },
            text = {
                OutlinedTextField(
                    value = seasonNameInput,
                    onValueChange = { seasonNameInput = it },
                    label = { Text("Season Name") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (seasonNameInput.isNotBlank()) {
                        onSaveSeason(selectedAnime.id, s.copy(name = seasonNameInput))
                        editingSeason = null
                    }
                }) { Text(strings.save, color = NeonMagenta) }
            },
            dismissButton = {
                TextButton(onClick = { editingSeason = null }) { Text(strings.cancel, color = LavenderMuted) }
            }
        )
    }

    editingEpisode?.let { ep ->
        EpisodeEditorDialog(
            initial = ep,
            strings = strings,
            onDismiss = { editingEpisode = null },
            onSave = {
                onSaveEpisode(it)
                editingEpisode = null
            }
        )
    }

    if (showBulkDialog) {
        AlertDialog(
            onDismissRequest = { showBulkDialog = false },
            containerColor = GalaxySurface,
            title = { Text(strings.bulkAddEpisodes, color = StarlightWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.bulkAddHint, style = MaterialTheme.typography.labelSmall, color = SakuraPink)
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it },
                        placeholder = { Text("Episode 1 | https://example.com/ep1.mp4\nEpisode 2 | https://example.com/ep2.mp4") },
                        colors = adminFieldColors(),
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onBulkAddEpisodes(selectedAnime.id, selectedSeasonId, bulkText, currentEpisodes.size + 1)
                    showBulkDialog = false
                }) { Text(strings.add, color = NeonMagenta) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDialog = false }) { Text(strings.cancel, color = LavenderMuted) }
            }
        )
    }
}

@Composable
private fun EpisodeEditorDialog(
    initial: Episode,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (Episode) -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial.title) }
    var thumbUrl by remember { mutableStateOf(initial.thumbnailUrl) }
    var orderText by remember { mutableStateOf(initial.order.toString()) }
    var durationText by remember {
        mutableStateOf(
            if (initial.durationSec > 0) formatDurationInput(initial.durationSec) else ""
        )
    }
    val sources = remember {
        mutableStateListOf<VideoSource>().apply {
            if (initial.sources.isNotEmpty()) addAll(initial.sources)
            else add(VideoSource(quality = "720p", url = "", type = "direct"))
        }
    }
    val linkTestResults = remember { mutableStateMapOf<Int, LinkTestResult>() }
    val testingIndices = remember { mutableStateMapOf<Int, Boolean>() }
    var error by remember { mutableStateOf<String?>(null) }

    // Automatically run link check on existing sources when opening editor
    LaunchedEffect(Unit) {
        sources.forEachIndexed { idx, src ->
            if (ContentSanitizer.isValidHttpUrl(src.url) && src.type == "direct") {
                testingIndices[idx] = true
                linkTestResults[idx] = NetworkRangeChecker.checkLink(src.url, src.type)
                testingIndices[idx] = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GalaxySurface,
        title = { Text(if (initial.id.isBlank()) "Add Episode" else "Edit Episode", color = StarlightWhite) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ContentSanitizer.isValidHttpUrl(thumbUrl)) {
                    GalaxyAsyncImage(
                        url = thumbUrl,
                        contentDescription = "Thumbnail preview",
                        modifier = Modifier.fillMaxWidth().height(95.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Episode Name") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = thumbUrl,
                    onValueChange = { thumbUrl = it },
                    label = { Text("Thumbnail URL (optional)") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = orderText,
                        onValueChange = { orderText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Order") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it },
                        label = { Text(strings.durationOptionalLabel) },
                        placeholder = { Text("24:00") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Video Links", style = MaterialTheme.typography.titleSmall, color = SakuraPink)
                    TextButton(onClick = { sources.add(VideoSource("1080p", "", "direct")) }) {
                        Text("+ Source", color = NeonMagenta)
                    }
                }

                sources.forEachIndexed { idx, src ->
                    val testRes = linkTestResults[idx]
                    val isTesting = testingIndices[idx] == true

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GalaxySurfaceVariant.copy(alpha = 0.45f))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("360p", "480p", "720p", "1080p", "Auto").forEach { q ->
                                val selected = src.quality == q
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NeonMagenta else LavenderMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { sources[idx] = src.copy(quality = q) }
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            if (sources.size > 1) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Remove source",
                                    tint = CrimsonError,
                                    modifier = Modifier.size(18.dp).clickable {
                                        sources.removeAt(idx)
                                        linkTestResults.remove(idx)
                                    }
                                )
                            }
                        }
                        val currentParts = if (src.parts.isNotEmpty()) {
                            src.parts
                        } else if (src.url.contains("\n")) {
                            src.url.lines()
                        } else if (src.url.isNotBlank()) {
                            listOf(src.url)
                        } else {
                            listOf("")
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            currentParts.forEachIndexed { pIdx, pUrl ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = pUrl,
                                        onValueChange = { newVal ->
                                            val updated = currentParts.toMutableList()
                                            updated[pIdx] = newVal
                                            val firstValid = updated.firstOrNull { it.isNotBlank() } ?: updated.firstOrNull().orEmpty()
                                            val autoType = ContentSanitizer.detectSourceType(firstValid, src.type)
                                            sources[idx] = src.copy(
                                                url = firstValid,
                                                parts = updated,
                                                type = autoType
                                            )
                                            linkTestResults.remove(idx)
                                        },
                                        label = {
                                            Text(
                                                if (currentParts.size > 1) "Part ${pIdx + 1} URL" else "Video URL (Direct/Embed/Part)"
                                            )
                                        },
                                        colors = adminFieldColors(),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (currentParts.size > 1) {
                                        IconButton(
                                            onClick = {
                                                val updated = currentParts.toMutableList()
                                                updated.removeAt(pIdx)
                                                val firstValid = updated.firstOrNull { it.isNotBlank() } ?: updated.firstOrNull().orEmpty()
                                                val autoType = ContentSanitizer.detectSourceType(firstValid, src.type)
                                                sources[idx] = src.copy(
                                                    url = firstValid,
                                                    parts = updated,
                                                    type = autoType
                                                )
                                                linkTestResults.remove(idx)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = "Remove part",
                                                tint = CrimsonError,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        val updated = currentParts.toMutableList()
                                        updated.add("")
                                        val firstValid = updated.firstOrNull { it.isNotBlank() } ?: updated.firstOrNull().orEmpty()
                                        val autoType = ContentSanitizer.detectSourceType(firstValid, src.type)
                                        sources[idx] = src.copy(
                                            url = firstValid,
                                            parts = updated,
                                            type = autoType
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = NeonMagenta, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("+ Add Part / Link", style = MaterialTheme.typography.labelSmall, color = NeonMagenta)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("direct", "embed").forEach { t ->
                                    FilterChip(
                                        selected = src.type == t,
                                        onClick = { sources[idx] = src.copy(type = t) },
                                        label = { Text(t.uppercase()) }
                                    )
                                }
                            }
                            OutlinedButton(
                                enabled = ContentSanitizer.isValidHttpUrl(src.url) && !isTesting,
                                onClick = {
                                    scope.launch {
                                        testingIndices[idx] = true
                                        val res = NetworkRangeChecker.checkLink(src.url, src.type)
                                        linkTestResults[idx] = res
                                        if (durationText.isBlank() && res.durationSec != null && res.durationSec > 0) {
                                            durationText = formatDurationInput(res.durationSec)
                                        }
                                        testingIndices[idx] = false
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GalaxyBorder)
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NeonMagenta)
                                } else {
                                    Icon(Icons.Filled.Speed, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(strings.testLink, style = MaterialTheme.typography.labelSmall, color = StarlightWhite)
                            }
                        }

                        if (testRes != null) {
                            val ok = testRes.isValidVideo && testRes.isSeekable
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (ok) EmeraldSuccess else CrimsonError,
                                    modifier = Modifier.size(15.dp)
                                )
                                val videoText = if (testRes.isValidVideo) "Video ✔" else "Video ✖"
                                val seekText = if (testRes.isSeekable) "Seekable ✔" else "Seekable ✖"
                                val corsText = if (testRes.corsOk) "CORS ✔" else "CORS ✖"
                                val durText = testRes.durationSec?.let { " • ${formatDurationInput(it)}" }.orEmpty()
                                val errText = testRes.error?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "$videoText • $seekText • $corsText • ${testRes.formatDetected}$durText$errText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) EmeraldSuccess else CrimsonError
                                )
                            }
                        }
                    }
                }
                error?.let { Text(it, color = CrimsonError, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val validSources = sources.mapNotNull { src ->
                    val cleanParts = if (src.parts.isNotEmpty()) {
                        src.parts.map { it.trim() }.filter { ContentSanitizer.isValidHttpUrl(it) }
                    } else if (src.url.contains("\n")) {
                        src.url.lines().map { it.trim() }.filter { ContentSanitizer.isValidHttpUrl(it) }
                    } else if (ContentSanitizer.isValidHttpUrl(src.url.trim())) {
                        listOf(src.url.trim())
                    } else {
                        emptyList()
                    }
                    if (cleanParts.isEmpty()) null
                    else {
                        val main = cleanParts.first()
                        src.copy(
                            url = main,
                            parts = cleanParts,
                            type = ContentSanitizer.detectSourceType(main, src.type)
                        )
                    }
                }
                if (title.isBlank() || validSources.isEmpty()) {
                    error = "Episode name and at least one valid http/https video URL are required."
                    return@TextButton
                }
                val parsedDur = parseDurationSeconds(durationText)
                onSave(
                    initial.copy(
                        title = title,
                        thumbnailUrl = thumbUrl,
                        order = orderText.toIntOrNull() ?: 1,
                        durationSec = parsedDur,
                        sources = validSources
                    )
                )
            }) { Text(strings.save, color = NeonMagenta) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = LavenderMuted) }
        }
    )
}

private fun parseDurationSeconds(raw: String): Int {
    val clean = raw.trim()
    if (clean.isBlank()) return 0
    if (!clean.contains(":")) return clean.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val parts = clean.split(":").mapNotNull { it.trim().toIntOrNull() }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> 0
    }.coerceAtLeast(0)
}

private fun formatDurationInput(totalSec: Int): String {
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format("%d:%02d", mins, secs)
}
