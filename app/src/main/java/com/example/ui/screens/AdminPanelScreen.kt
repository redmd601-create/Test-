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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AnimeItem
import com.example.model.BannerItem
import com.example.model.BrokenLinkReport
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.Episode
import com.example.model.Season
import com.example.model.UserProfile
import com.example.ui.components.GalaxyAsyncImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MidnightBgElevated
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminSection {
    DASHBOARD, BANNERS, CATEGORIES, ANIME, EPISODES, USERS, REPORTS
}

@Composable
fun AdminPanelScreen(
    currentUser: UserProfile?,
    users: List<UserProfile>,
    banners: List<BannerItem>,
    categories: List<Category>,
    animeList: List<AnimeItem>,
    allKnownGenres: List<String>,
    totalEpisodesCount: Int,
    selectedAnimeEpisodes: Map<String, List<Episode>>,
    reports: List<BrokenLinkReport>,
    strings: AppStrings,
    onRefreshDashboardStats: () -> Unit,
    onSelectAnimeForEpisodes: (String) -> Unit,
    onSaveBanner: (BannerItem) -> Unit,
    onDeleteBanner: (String) -> Unit,
    onReorderBanners: (List<BannerItem>) -> Unit,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onReorderCategories: (List<Category>) -> Unit,
    onSaveAnime: (AnimeItem) -> Unit,
    onDeleteAnime: (String) -> Unit,
    onSaveSeason: (String, Season) -> Unit,
    onDeleteSeason: (String, String) -> Unit,
    onSaveEpisode: (Episode) -> Unit,
    onBulkAddEpisodes: (String, String, String, Int) -> Unit,
    onDeleteEpisode: (String, String, String) -> Unit,
    onReorderEpisodes: (String, String, List<Episode>) -> Unit,
    onToggleUserRole: (UserProfile) -> Unit,
    onToggleBanUser: (UserProfile) -> Unit,
    onDeleteReport: (String) -> Unit,
    onExit: () -> Unit
) {
    // Hard UI protection: never expose Admin UI to non-admins
    if (currentUser?.isAdmin != true) {
        LaunchedEffect(Unit) { onExit() }
        return
    }

    LaunchedEffect(Unit) {
        onRefreshDashboardStats()
    }

    BackHandler(onBack = onExit)

    var activeSection by rememberSaveable { mutableStateOf(AdminSection.DASHBOARD) }
    var confirmDeleteAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Distinct Dashboard Header
        Surface(
            color = MidnightBgElevated,
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExit, modifier = Modifier.testTag("admin_exit_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Admin", tint = StarlightWhite)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.adminPanel, style = MaterialTheme.typography.titleLarge, color = StarlightWhite)
                        Text(currentUser.name, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrandGradientBrush)
                    ) {
                        Text(
                            text = strings.adminBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = StarlightWhite,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }

                // Section Navigation Pills
                val sections = listOf(
                    Triple(AdminSection.DASHBOARD, strings.dashboard, Icons.Filled.Dashboard),
                    Triple(AdminSection.BANNERS, strings.banners, Icons.Filled.Image),
                    Triple(AdminSection.CATEGORIES, strings.categories, Icons.Filled.Category),
                    Triple(AdminSection.ANIME, strings.animeSeries, Icons.Filled.Movie),
                    Triple(AdminSection.EPISODES, strings.seasonsEpisodes, Icons.Filled.PlaylistPlay),
                    Triple(AdminSection.USERS, strings.users, Icons.Filled.Group),
                    Triple(AdminSection.REPORTS, strings.reports, Icons.Filled.Flag)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sections, key = { it.first.name }) { (sec, label, icon) ->
                        val selected = activeSection == sec
                        FilterChip(
                            selected = selected,
                            onClick = { activeSection = sec },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonMagenta,
                                selectedLabelColor = StarlightWhite,
                                selectedLeadingIconColor = StarlightWhite,
                                containerColor = GalaxySurface,
                                labelColor = LavenderMuted,
                                iconColor = SakuraPink
                            )
                        )
                    }
                }
            }
        }

        // Section Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                AdminSection.DASHBOARD -> AdminDashboardSection(
                    usersCount = users.size,
                    animeCount = animeList.size,
                    episodesCount = totalEpisodesCount,
                    bannersCount = banners.size,
                    reportsCount = reports.size,
                    strings = strings,
                    onJump = { activeSection = it }
                )

                AdminSection.BANNERS -> AdminBannersSection(
                    banners = banners,
                    animeList = animeList,
                    strings = strings,
                    onSave = onSaveBanner,
                    onDelete = { id -> confirmDeleteAction = { onDeleteBanner(id) } },
                    onReorder = onReorderBanners
                )

                AdminSection.CATEGORIES -> AdminCategoriesSection(
                    categories = categories,
                    strings = strings,
                    onSave = onSaveCategory,
                    onDelete = { id -> confirmDeleteAction = { onDeleteCategory(id) } },
                    onReorder = onReorderCategories
                )

                AdminSection.ANIME -> AdminAnimeSection(
                    animeList = animeList,
                    categories = categories,
                    allKnownGenres = allKnownGenres,
                    strings = strings,
                    onSave = onSaveAnime,
                    onDelete = { id -> confirmDeleteAction = { onDeleteAnime(id) } }
                )

                AdminSection.EPISODES -> AdminEpisodesSection(
                    animeList = animeList,
                    episodesBySeason = selectedAnimeEpisodes,
                    strings = strings,
                    onSelectAnime = onSelectAnimeForEpisodes,
                    onSaveSeason = onSaveSeason,
                    onDeleteSeason = { animeId, seasonId ->
                        confirmDeleteAction = { onDeleteSeason(animeId, seasonId) }
                    },
                    onSaveEpisode = onSaveEpisode,
                    onBulkAddEpisodes = onBulkAddEpisodes,
                    onDeleteEpisode = { animeId, seasonId, epId ->
                        confirmDeleteAction = { onDeleteEpisode(animeId, seasonId, epId) }
                    },
                    onReorderEpisodes = onReorderEpisodes
                )

                AdminSection.USERS -> AdminUsersSection(
                    users = users,
                    currentAdminUid = currentUser.uid,
                    strings = strings,
                    onToggleRole = onToggleUserRole,
                    onToggleBan = onToggleBanUser
                )

                AdminSection.REPORTS -> AdminReportsSection(
                    reports = reports,
                    strings = strings,
                    onDeleteReport = { id -> confirmDeleteAction = { onDeleteReport(id) } }
                )
            }
        }
    }

    confirmDeleteAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmDeleteAction = null },
            containerColor = GalaxySurface,
            title = { Text(strings.delete, color = StarlightWhite) },
            text = { Text(strings.confirmDelete, color = LavenderMuted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        action()
                        confirmDeleteAction = null
                    }
                ) {
                    Text(strings.delete, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAction = null }) {
                    Text(strings.cancel, color = LavenderMuted)
                }
            }
        )
    }
}

@Composable
private fun AdminDashboardSection(
    usersCount: Int,
    animeCount: Int,
    episodesCount: Int,
    bannersCount: Int,
    reportsCount: Int,
    strings: AppStrings,
    onJump: (AdminSection) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(strings.totalUsers, usersCount.toString(), Icons.Filled.Group, Modifier.weight(1f)) {
                    onJump(AdminSection.USERS)
                }
                MetricCard(strings.totalAnime, animeCount.toString(), Icons.Filled.Movie, Modifier.weight(1f)) {
                    onJump(AdminSection.ANIME)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(strings.totalEpisodes, episodesCount.toString(), Icons.Filled.PlaylistPlay, Modifier.weight(1f)) {
                    onJump(AdminSection.EPISODES)
                }
                MetricCard(strings.totalBanners, bannersCount.toString(), Icons.Filled.Image, Modifier.weight(1f)) {
                    onJump(AdminSection.BANNERS)
                }
            }
        }
        item {
            MetricCard(strings.openReports, reportsCount.toString(), Icons.Filled.Flag, Modifier.fillMaxWidth()) {
                onJump(AdminSection.REPORTS)
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(modifier = modifier, cornerRadius = 18.dp, onClick = onClick) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.35f), NeonMagenta.copy(alpha = 0.35f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = SakuraPink)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(value, style = MaterialTheme.typography.headlineMedium, color = StarlightWhite)
                Text(label, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
            }
        }
    }
}

@Composable
private fun AdminBannersSection(
    banners: List<BannerItem>,
    animeList: List<AnimeItem>,
    strings: AppStrings,
    onSave: (BannerItem) -> Unit,
    onDelete: (String) -> Unit,
    onReorder: (List<BannerItem>) -> Unit
) {
    var editingBanner by remember { mutableStateOf<BannerItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GradientButton(
            text = "${strings.add} Banner",
            onClick = { editingBanner = BannerItem(order = banners.size) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = StarlightWhite) },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(banners, key = { _, b -> b.id }) { index, banner ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GalaxyAsyncImage(
                            url = banner.imageUrl,
                            contentDescription = banner.title,
                            modifier = Modifier.width(86.dp).height(52.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(banner.title, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (banner.actionType == "anime") "Anime Link" else "External URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPink
                            )
                        }
                        if (index > 0) {
                            IconButton(onClick = {
                                val mutable = banners.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index - 1, item)
                                onReorder(mutable)
                            }) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = LavenderMuted)
                            }
                        }
                        if (index < banners.lastIndex) {
                            IconButton(onClick = {
                                val mutable = banners.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index + 1, item)
                                onReorder(mutable)
                            }) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = LavenderMuted)
                            }
                        }
                        IconButton(onClick = { editingBanner = banner }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit, tint = StarlightWhite)
                        }
                        IconButton(onClick = { onDelete(banner.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    editingBanner?.let { initial ->
        BannerEditorDialog(
            initial = initial,
            animeList = animeList,
            strings = strings,
            onDismiss = { editingBanner = null },
            onSave = {
                onSave(it)
                editingBanner = null
            }
        )
    }
}

@Composable
private fun BannerEditorDialog(
    initial: BannerItem,
    animeList: List<AnimeItem>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (BannerItem) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var imageUrl by remember { mutableStateOf(initial.imageUrl) }
    var orderText by remember { mutableStateOf(initial.order.toString()) }
    var actionType by remember { mutableStateOf(initial.actionType) }
    var animeId by remember { mutableStateOf(initial.animeId) }
    var linkUrl by remember { mutableStateOf(initial.linkUrl) }
    var buttonText by remember { mutableStateOf(initial.buttonText) }
    var animePickerExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GalaxySurface,
        title = { Text(if (initial.id.isBlank()) "Add Banner" else "Edit Banner", color = StarlightWhite) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ContentSanitizer.isValidHttpUrl(imageUrl)) {
                    GalaxyAsyncImage(
                        url = imageUrl,
                        contentDescription = "Preview",
                        modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("Image URL") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Order") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = actionType == "anime",
                        onClick = { actionType = "anime" },
                        label = { Text("Open Anime") }
                    )
                    FilterChip(
                        selected = actionType == "link",
                        onClick = { actionType = "link" },
                        label = { Text("Open Link") }
                    )
                }
                if (actionType == "anime") {
                    val selectedAnimeTitle = animeList.firstOrNull { it.id == animeId }?.title ?: "Select Anime"
                    Box {
                        OutlinedButton(
                            onClick = { animePickerExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedAnimeTitle, color = StarlightWhite)
                        }
                        DropdownMenu(
                            expanded = animePickerExpanded,
                            onDismissRequest = { animePickerExpanded = false },
                            modifier = Modifier.background(GalaxySurfaceVariant)
                        ) {
                            animeList.forEach { a ->
                                DropdownMenuItem(
                                    text = { Text(a.title, color = StarlightWhite) },
                                    onClick = {
                                        animeId = a.id
                                        animePickerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("Target URL") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = buttonText,
                        onValueChange = { buttonText = it },
                        label = { Text("Button Text (e.g. Join Telegram)") },
                        colors = adminFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let { Text(it, color = CrimsonError, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank() || !ContentSanitizer.isValidHttpUrl(imageUrl)) {
                    error = "Valid Image URL and Title are required."
                    return@TextButton
                }
                if (actionType == "anime" && animeId.isBlank()) {
                    error = "Please select an anime."
                    return@TextButton
                }
                if (actionType == "link" && !ContentSanitizer.isValidHttpUrl(linkUrl)) {
                    error = "Valid Target URL is required."
                    return@TextButton
                }
                onSave(
                    initial.copy(
                        title = title,
                        imageUrl = imageUrl,
                        order = orderText.toIntOrNull() ?: 0,
                        actionType = actionType,
                        animeId = animeId,
                        linkUrl = linkUrl,
                        buttonText = buttonText
                    )
                )
            }) {
                Text(strings.save, color = NeonMagenta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = LavenderMuted) }
        }
    )
}

@Composable
private fun AdminCategoriesSection(
    categories: List<Category>,
    strings: AppStrings,
    onSave: (Category) -> Unit,
    onDelete: (String) -> Unit,
    onReorder: (List<Category>) -> Unit
) {
    var editing by remember { mutableStateOf<Category?>(null) }
    var nameInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        GradientButton(
            text = "${strings.add} Category",
            onClick = {
                nameInput = ""
                editing = Category(order = categories.size)
            },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = StarlightWhite) },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(categories, key = { _, c -> c.id }) { idx, cat ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, modifier = Modifier.weight(1f))
                        if (idx > 0) {
                            IconButton(onClick = {
                                val m = categories.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx - 1, item)
                                onReorder(m)
                            }) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Up", tint = LavenderMuted) }
                        }
                        if (idx < categories.lastIndex) {
                            IconButton(onClick = {
                                val m = categories.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx + 1, item)
                                onReorder(m)
                            }) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Down", tint = LavenderMuted) }
                        }
                        IconButton(onClick = {
                            nameInput = cat.name
                            editing = cat
                        }) { Icon(Icons.Filled.Edit, contentDescription = strings.edit, tint = StarlightWhite) }
                        IconButton(onClick = { onDelete(cat.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    editing?.let { cat ->
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = GalaxySurface,
            title = { Text(if (cat.id.isBlank()) "New Category" else "Rename Category", color = StarlightWhite) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Category Name") },
                    colors = adminFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nameInput.isNotBlank()) {
                        onSave(cat.copy(name = nameInput))
                        editing = null
                    }
                }) { Text(strings.save, color = NeonMagenta) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(strings.cancel, color = LavenderMuted) }
            }
        )
    }
}

@Composable
private fun AdminUsersSection(
    users: List<UserProfile>,
    currentAdminUid: String,
    strings: AppStrings,
    onToggleRole: (UserProfile) -> Unit,
    onToggleBan: (UserProfile) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) users
        else users.filter { it.name.lowercase().contains(q) || it.email.lowercase().contains(q) }
    }
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search users by name or email...", color = LavenderMuted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SakuraPink) },
            colors = adminFieldColors(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.uid }) { user ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name.ifBlank { "Unnamed" }, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = LavenderMuted)
                                Text(
                                    text = "Joined: ${if (user.createdAt > 0L) dateFmt.format(Date(user.createdAt)) else "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LavenderMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (user.isAdmin) NeonMagenta.copy(alpha = 0.25f) else GalaxySurfaceVariant
                            ) {
                                Text(
                                    text = if (user.banned) strings.bannedTag else user.role.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (user.banned) CrimsonError else SakuraPink,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (user.uid != currentAdminUid) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onToggleRole(user) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Shield, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (user.isAdmin) strings.demoteUser else strings.promoteAdmin,
                                        color = StarlightWhite,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onToggleBan(user) },
                                    border = BorderStroke(1.dp, if (user.banned) EmeraldSuccess else CrimsonError),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = if (user.banned) EmeraldSuccess else CrimsonError, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (user.banned) strings.unbanUser else strings.banUser,
                                        color = if (user.banned) EmeraldSuccess else CrimsonError,
                                        style = MaterialTheme.typography.labelSmall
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
private fun AdminReportsSection(
    reports: List<BrokenLinkReport>,
    strings: AppStrings,
    onDeleteReport: (String) -> Unit
) {
    if (reports.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No broken-link reports.", color = LavenderMuted)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(reports, key = { it.id }) { report ->
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${report.animeTitle} • ${report.episodeTitle}", style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                        Text(report.reason, style = MaterialTheme.typography.bodyMedium, color = SakuraPink)
                        Text(report.sourceUrl, style = MaterialTheme.typography.labelSmall, color = LavenderMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("By: ${report.reportedBy}", style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                    }
                    IconButton(onClick = { onDeleteReport(report.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = CrimsonError)
                    }
                }
            }
        }
    }
}

@Composable
fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = GalaxySurfaceVariant.copy(alpha = 0.45f),
    unfocusedContainerColor = GalaxySurfaceVariant.copy(alpha = 0.25f),
    focusedBorderColor = NeonMagenta,
    unfocusedBorderColor = GalaxyBorder,
    focusedTextColor = StarlightWhite,
    unfocusedTextColor = StarlightWhite,
    focusedLabelColor = SakuraPink,
    unfocusedLabelColor = LavenderMuted,
    cursorColor = NeonMagenta
)
