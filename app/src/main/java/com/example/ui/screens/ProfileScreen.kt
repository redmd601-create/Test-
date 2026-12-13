package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.i18n.AppStrings
import com.example.model.AppSettings
import com.example.model.UserProfile
import com.example.ui.components.AppLogoView
import com.example.ui.components.GradientButton
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite

private val ProfileCardShape = RoundedCornerShape(16.dp)
private val AccountCardShape = RoundedCornerShape(20.dp)
private val SettingPillShape = RoundedCornerShape(10.dp)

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
    onClearCache: () -> Unit,
    onLogout: () -> Unit
) {
    var showAboutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header_title", contentType = "header") {
            Text(
                text = strings.navProfile,
                style = MaterialTheme.typography.headlineMedium,
                color = StarlightWhite,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // Account Card
        item(key = "account_card", contentType = "account_card") {
            if (currentUser == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AccountCardShape)
                        .background(GalaxySurface)
                        .border(1.dp, GalaxyBorder, AccountCardShape)
                        .padding(20.dp),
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
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AccountCardShape)
                        .background(GalaxySurface)
                        .border(1.dp, GalaxyBorder, AccountCardShape)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val initial = currentUser.name.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                    Box(
                        modifier = Modifier
                            .size(60.dp)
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (currentUser.isAdmin) Color(0x40F107A3) else Color(0x387B2FF7))
                                .border(1.dp, if (currentUser.isAdmin) NeonMagenta else NeonPurple, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (currentUser.isAdmin) strings.adminBadge else strings.memberBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Admin Panel Entry (Strictly only visible to admins)
        if (currentUser?.isAdmin == true) {
            item(key = "admin_entry", contentType = "admin_entry") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ProfileCardShape)
                        .background(BrandGradientBrush)
                        .clickable(onClick = onOpenAdminPanel)
                        .padding(16.dp)
                        .testTag("profile_admin_panel_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = StarlightWhite, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.adminPanel, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                        Text(
                            text = "Manage banners, anime, episodes & users",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xE0FFFFFF)
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = StarlightWhite)
                }
            }
        }

        // Flat, independent shortcut rows (no monolithic stacked card)
        item(key = "shortcut_mylist", contentType = "action_row") {
            ProfileFlatActionCard(
                icon = Icons.Filled.Bookmark,
                title = strings.navMyList,
                onClick = onOpenMyList
            )
        }

        if (currentUser != null) {
            item(key = "shortcut_history", contentType = "action_row") {
                ProfileFlatActionCard(
                    icon = Icons.Filled.History,
                    title = strings.watchHistory,
                    onClick = onOpenHistory
                )
            }
        }

        item(key = "shortcut_downloads", contentType = "action_row") {
            ProfileFlatActionCard(
                icon = Icons.Filled.Download,
                title = strings.downloadsTitle,
                onClick = onOpenDownloads
            )
        }

        // Settings Section Header
        item(key = "settings_header", contentType = "section_header") {
            Text(
                text = strings.settings,
                style = MaterialTheme.typography.titleLarge,
                color = StarlightWhite,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        // Flat Language Setting Item
        item(key = "setting_language", contentType = "language_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ProfileCardShape)
                    .background(GalaxySurface)
                    .border(1.dp, GalaxyBorder, ProfileCardShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Language, contentDescription = null, tint = SakuraPink)
                Spacer(Modifier.width(10.dp))
                Text(strings.language, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsOptionPill(
                        label = "EN",
                        selected = settings.language == "en",
                        selectedColor = NeonPurple,
                        onClick = { onSetLanguage("en") }
                    )
                    SettingsOptionPill(
                        label = "বাংলা",
                        selected = settings.language == "bn",
                        selectedColor = NeonMagenta,
                        onClick = { onSetLanguage("bn") }
                    )
                }
            }
        }

        // Flat Smart Auto-Download Toggle Item
        item(key = "setting_auto_download", contentType = "switch_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ProfileCardShape)
                    .background(GalaxySurface)
                    .border(1.dp, GalaxyBorder, ProfileCardShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.autoDownloadNext, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                    Text(strings.autoDownloadSubtitle, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.autoDownloadEnabled,
                    onCheckedChange = onSetAutoDownload,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StarlightWhite,
                        checkedTrackColor = NeonMagenta
                    )
                )
            }
        }

        if (settings.autoDownloadEnabled) {
            item(key = "setting_wifi_only", contentType = "switch_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ProfileCardShape)
                        .background(GalaxySurface)
                        .border(1.dp, GalaxyBorder, ProfileCardShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.wifiOnly, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                        Text(strings.wifiOnlySubtitle, style = MaterialTheme.typography.labelSmall, color = LavenderMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.wifiOnlyDownload,
                        onCheckedChange = onSetWifiOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StarlightWhite,
                            checkedTrackColor = NeonPurple
                        )
                    )
                }
            }

            item(key = "setting_storage_limit", contentType = "storage_row") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ProfileCardShape)
                        .background(GalaxySurface)
                        .border(1.dp, GalaxyBorder, ProfileCardShape)
                        .padding(14.dp)
                ) {
                    Text(strings.storageLimit, style = MaterialTheme.typography.labelLarge, color = LavenderMuted)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(512 to "512 MB", 1024 to "1 GB", 2048 to "2 GB", 5120 to "5 GB").forEach { (mb, label) ->
                            SettingsOptionPill(
                                label = label,
                                selected = settings.maxAutoDownloadMb == mb,
                                selectedColor = NeonPurple,
                                onClick = { onSetMaxStorageMb(mb) }
                            )
                        }
                    }
                }
            }
        }

        // Flat Clear Cache Item
        item(key = "setting_clear_cache", contentType = "action_row") {
            ProfileFlatActionCard(
                icon = Icons.Filled.CleaningServices,
                title = strings.clearCache,
                showArrow = false,
                onClick = onClearCache
            )
        }

        // Flat About, Version, Logout Items
        item(key = "about_row", contentType = "action_row") {
            ProfileFlatActionCard(
                icon = Icons.Filled.Info,
                title = strings.about,
                onClick = { showAboutDialog = true }
            )
        }

        item(key = "version_row", contentType = "version_row") {
            Surface(
                shape = ProfileCardShape,
                color = GalaxySurface,
                border = BorderStroke(1.dp, GalaxyBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_version_row")
            ) {
                Text(
                    text = "${strings.version}: ${AppConfig.APP_VERSION}",
                    style = MaterialTheme.typography.titleSmall,
                    color = LavenderMuted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }

        if (currentUser != null) {
            item(key = "logout_row", contentType = "action_row") {
                ProfileFlatActionCard(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = strings.logout,
                    tint = CrimsonError,
                    onClick = onLogout
                )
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
                        color = SakuraPink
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
private fun ProfileFlatActionCard(
    icon: ImageVector,
    title: String,
    tint: Color = SakuraPink,
    showArrow: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ProfileCardShape)
            .background(GalaxySurface)
            .border(1.dp, GalaxyBorder, ProfileCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = StarlightWhite, modifier = Modifier.weight(1f))
        if (showArrow) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LavenderMuted)
        }
    }
}

@Composable
private fun SettingsOptionPill(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(SettingPillShape)
            .background(if (selected) selectedColor else GalaxySurfaceVariant)
            .border(1.dp, if (selected) selectedColor else GalaxyBorder, SettingPillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) StarlightWhite else LavenderMuted,
            maxLines = 1
        )
    }
}
