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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.i18n.AppStrings
import com.example.model.AppSettings
import com.example.model.UserProfile
import com.example.ui.components.AppLogoView
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite

@Composable
fun ProfileScreen(
    currentUser: UserProfile?,
    settings: AppSettings,
    strings: AppStrings,
    onOpenLogin: (initialTab: Int) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenMyList: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetAutoDownload: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetMaxStorageMb: (Int) -> Unit,
    onSetDeveloperDebugMode: (Boolean) -> Unit,
    onRunPerfCheck: () -> Unit,
    onShowToast: (String) -> Unit,
    onClearCache: () -> Unit,
    onLogout: () -> Unit
) {
    var showAboutDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }

    fun handleVersionTap() {
        val nextCount = versionTapCount + 1
        if (nextCount >= 5) {
            versionTapCount = 0
            val nextEnabled = !settings.developerDebugMode
            onSetDeveloperDebugMode(nextEnabled)
            onShowToast(
                if (nextEnabled) strings.developerModeEnabledToast
                else strings.developerModeDisabledToast
            )
        } else {
            versionTapCount = nextCount
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header_title") {
            Text(
                text = strings.navProfile,
                style = MaterialTheme.typography.headlineMedium,
                color = StarlightWhite
            )
        }

        // Account Card
        item(key = "account_card") {
            if (currentUser == null) {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppLogoView(size = 64.dp, cornerRadius = 18.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(strings.guestTitle, style = MaterialTheme.typography.titleLarge, color = StarlightWhite)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.guestSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LavenderMuted
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GradientButton(
                                text = strings.login,
                                onClick = { onOpenLogin(0) },
                                testTag = "profile_login_button",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onOpenLogin(1) },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, NeonPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_signup_button")
                            ) {
                                Text(strings.signUp, color = StarlightWhite)
                            }
                        }
                    }
                }
            } else {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val initial = currentUser.name.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(BrandGradientBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.headlineMedium,
                                color = StarlightWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(currentUser.name, style = MaterialTheme.typography.titleLarge, color = StarlightWhite)
                            Text(currentUser.email, style = MaterialTheme.typography.bodyMedium, color = LavenderMuted)
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (currentUser.isAdmin) NeonMagenta.copy(alpha = 0.25f) else NeonPurple.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, if (currentUser.isAdmin) NeonMagenta else NeonPurple)
                            ) {
                                Text(
                                    text = if (currentUser.isAdmin) strings.adminBadge else strings.memberBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakuraPink,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Admin Panel Entry (Strictly only visible to admins)
        if (currentUser?.isAdmin == true) {
            item(key = "admin_entry") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(BrandGradientBrush)
                        .clickable(onClick = onOpenAdminPanel)
                        .testTag("profile_admin_panel_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = StarlightWhite, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.adminPanel, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                            Text("Manage banners, anime, episodes & users", style = MaterialTheme.typography.labelSmall, color = StarlightWhite.copy(alpha = 0.85f))
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = StarlightWhite)
                    }
                }
            }
        }

        // Shortcuts
        item(key = "shortcuts") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column {
                    ProfileActionRow(
                        icon = Icons.Filled.Bookmark,
                        title = strings.navMyList,
                        onClick = onOpenMyList
                    )
                    HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.5f))
                    if (currentUser != null) {
                        ProfileActionRow(
                            icon = Icons.Filled.History,
                            title = strings.watchHistory,
                            onClick = onOpenHistory
                        )
                        HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.5f))
                    }
                    ProfileActionRow(
                        icon = Icons.Filled.Download,
                        title = strings.downloadsTitle,
                        onClick = onOpenDownloads
                    )
                }
            }
        }

        // Settings
        item(key = "settings") {
            Text(strings.settings, style = MaterialTheme.typography.titleLarge, color = StarlightWhite)
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Language Toggle (English / Bangla)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = SakuraPink)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.language, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = settings.language == "en",
                                onClick = { onSetLanguage("en") },
                                label = { Text("EN") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonPurple,
                                    selectedLabelColor = StarlightWhite,
                                    containerColor = GalaxySurfaceVariant,
                                    labelColor = LavenderMuted
                                )
                            )
                            FilterChip(
                                selected = settings.language == "bn",
                                onClick = { onSetLanguage("bn") },
                                label = { Text("বাংলা") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonMagenta,
                                    selectedLabelColor = StarlightWhite,
                                    containerColor = GalaxySurfaceVariant,
                                    labelColor = LavenderMuted
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.45f))

                    // Smart Auto-Download Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.autoDownloadNext, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                            Text(strings.autoDownloadSubtitle, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                        }
                        Switch(
                            checked = settings.autoDownloadEnabled,
                            onCheckedChange = onSetAutoDownload,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StarlightWhite,
                                checkedTrackColor = NeonMagenta
                            )
                        )
                    }

                    if (settings.autoDownloadEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.wifiOnly, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                                Text(strings.wifiOnlySubtitle, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                            }
                            Switch(
                                checked = settings.wifiOnlyDownload,
                                onCheckedChange = onSetWifiOnly,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = StarlightWhite,
                                    checkedTrackColor = NeonPurple
                                )
                            )
                        }

                        Column {
                            Text(strings.storageLimit, style = MaterialTheme.typography.labelLarge, color = LavenderMuted)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(512 to "512 MB", 1024 to "1 GB", 2048 to "2 GB", 5120 to "5 GB").forEach { (mb, label) ->
                                    FilterChip(
                                        selected = settings.maxAutoDownloadMb == mb,
                                        onClick = { onSetMaxStorageMb(mb) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonPurple,
                                            selectedLabelColor = StarlightWhite,
                                            containerColor = GalaxySurfaceVariant,
                                            labelColor = LavenderMuted
                                        )
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.45f))

                    // Developer Mode (Live FPS HUD + Perf Check + Player Debug, OFF by default)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.developerMode, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                            Text(strings.developerModeSubtitle, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                        }
                        Switch(
                            checked = settings.developerDebugMode,
                            onCheckedChange = onSetDeveloperDebugMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StarlightWhite,
                                checkedTrackColor = NeonPurple
                            ),
                            modifier = Modifier.testTag("settings_developer_switch")
                        )
                    }

                    if (settings.developerDebugMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GalaxySurfaceVariant.copy(alpha = 0.65f))
                                .clickable(onClick = onRunPerfCheck)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_run_perf_check"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = NeonMagenta)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.runPerformanceCheck,
                                style = MaterialTheme.typography.titleSmall,
                                color = StarlightWhite,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LavenderMuted)
                        }
                    }

                    HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.45f))

                    // Clear Cache
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClearCache)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = SakuraPink)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.clearCache, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                    }
                }
            }
        }

        // About, 5-tap Version & Logout
        item(key = "about_logout") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column {
                    ProfileActionRow(
                        icon = Icons.Filled.Info,
                        title = strings.about,
                        onClick = { showAboutDialog = true }
                    )
                    HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = ::handleVersionTap)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("settings_version_tap_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${strings.version}: ${AppConfig.APP_VERSION}",
                                style = MaterialTheme.typography.titleSmall,
                                color = StarlightWhite
                            )
                            Text(
                                text = strings.versionTapHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = LavenderMuted
                            )
                        }
                        if (versionTapCount in 1..4) {
                            Text(
                                text = "${5 - versionTapCount} left",
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPink
                            )
                        }
                    }
                    if (currentUser != null) {
                        HorizontalDivider(color = GalaxyBorder.copy(alpha = 0.5f))
                        ProfileActionRow(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            title = strings.logout,
                            tint = CrimsonError,
                            onClick = onLogout
                        )
                    }
                }
            }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = GalaxySurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogoView(size = 42.dp, cornerRadius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(AppConfig.APP_NAME, color = StarlightWhite)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(AppConfig.APP_TAGLINE, style = MaterialTheme.typography.labelLarge, color = SakuraPink)
                    Text(strings.aboutDescription, style = MaterialTheme.typography.bodyMedium, color = LavenderMuted)
                    Text(
                        text = "${strings.version}: ${AppConfig.APP_VERSION}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SakuraPink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = ::handleVersionTap)
                            .padding(vertical = 4.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(strings.ok, color = NeonMagenta)
                }
            }
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    tint: androidx.compose.ui.graphics.Color = SakuraPink,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LavenderMuted)
    }
}
