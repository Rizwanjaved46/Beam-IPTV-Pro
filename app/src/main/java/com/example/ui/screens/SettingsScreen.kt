package com.example.ui.screens
import com.example.ui.components.tvClickable
import androidx.compose.ui.platform.LocalUriHandler

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.SyncProgress
import com.example.data.local.AccentSwatch
import com.example.data.local.GlassTheme
import com.example.data.local.NavLabelMode
import com.example.data.local.BeamPreferences
import com.example.data.local.BufferProfile
import com.example.data.local.ThemeMode
import com.example.data.local.UserAgentPreset
import com.example.data.network.UpdateCheckResult
import com.example.ui.components.glassPanel
import com.example.ui.theme.LocalBeamGlass
import com.example.ui.theme.accentColorFor
import com.example.ui.theme.glassPaletteFor
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    prefs: BeamPreferences,
    syncProgress: SyncProgress,
    updateCheckState: UpdateCheckResult,
    liveCount: Int,
    vodCount: Int,
    seriesCount: Int,
    onBack: () -> Unit,
    onOpenAccountModal: () -> Unit,
    onTriggerSync: () -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onSetCategoriesPinned: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentSwatch: (AccentSwatch) -> Unit,
    onSetGlassTheme: (GlassTheme) -> Unit,
    onSetNavLabelMode: (NavLabelMode) -> Unit = {},
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAuroraBackground: (Boolean) -> Unit,
    onSetBufferProfile: (BufferProfile) -> Unit,
    onSetUserAgent: (UserAgentPreset) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalBeamGlass.current
    val lastSyncedLabel = if (prefs.account.lastSyncedMs > 0L) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", LocalLocale.current.platformLocale).format(Date(prefs.account.lastSyncedMs))
    } else "Never synced"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = glass.textPrimary)
                }
                Text("Settings & Database Sync", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            }
        }

        // Refresh DB & Account section
        item {
            SettingsSectionCard(title = "Account & Refresh DB", icon = Icons.Rounded.Refresh) {
                Text(
                    text = if (prefs.account.isConfigured) {
                        if (prefs.account.profileName.isNotBlank()) {
                            "${prefs.account.displayName} (${maskUsername(prefs.account.username)}) · ${maskServer(prefs.account.serverUrl)}"
                        } else {
                            "${maskUsername(prefs.account.username)} · ${maskServer(prefs.account.serverUrl)}"
                        }
                    } else {
                        "No Xtream Codes account connected yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textPrimary
                )
                Text(
                    text = "Catalog: $liveCount Live · $vodCount Movies · $seriesCount Series  |  Last sync: $lastSyncedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Text(
                    text = "Login credentials encrypted locally with Android Keystore (AES-256-GCM)",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.statusGreen
                )

                if (syncProgress.isRunning) {
                    LinearProgressIndicator(
                        progress = { syncProgress.fraction },
                        color = glass.accent,
                        trackColor = glass.borderSubtle,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Text(syncProgress.stage, style = MaterialTheme.typography.bodySmall, color = glass.linkCyan)
                } else if (!syncProgress.error.isNullOrBlank()) {
                    Text(syncProgress.error, style = MaterialTheme.typography.bodySmall, color = glass.liveRed)
                } else if (!syncProgress.lastMessage.isNullOrBlank()) {
                    Text(syncProgress.lastMessage, style = MaterialTheme.typography.bodySmall, color = glass.statusGreen)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill("Edit Account", testTag = "settings_edit_account_button", onClick = onOpenAccountModal)
                    ActionPill(
                        label = if (syncProgress.isRunning) "Syncing..." else "Sync Now",
                        primary = true,
                        testTag = "settings_sync_now_button",
                        onClick = onTriggerSync
                    )
                }
                SettingToggleRow(
                    title = "7-Day Auto Refresh",
                    subtitle = "Automatically refresh catalog when older than 7 days",
                    checked = prefs.autoRefresh7Days,
                    onCheckedChange = onSetAutoRefresh
                )
            }
        }

        // Playback & Buffering Reliability
        item {
            SettingsSectionCard(title = "Playback & Buffering Controls", icon = Icons.Rounded.Speed) {
                Text("Buffer Profile", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BufferProfile.entries) { profile ->
                        SelectPill(
                            label = profile.label,
                            selected = profile == prefs.bufferProfile,
                            onClick = { onSetBufferProfile(profile) }
                        )
                    }
                }
                Text(prefs.bufferProfile.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)

                Spacer(Modifier.height(4.dp))
                Text("Live Stream Format", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectPill(
                        label = "MPEG-TS (.ts)",
                        selected = true,
                        onClick = {}
                    )
                }
                Text(
                    text = "Live channels use MPEG-TS (.ts) exclusively.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )

                Text("Player User-Agent", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(UserAgentPreset.entries) { ua ->
                        SelectPill(
                            label = ua.label,
                            selected = ua == prefs.userAgentPreset,
                            onClick = { onSetUserAgent(ua) }
                        )
                    }
                }
            }
        }

        // Appearance & Layout
        item {
            SettingsSectionCard(title = "Appearance & Layout", icon = Icons.Rounded.Palette) {
                Text("Theme", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ThemeMode.entries) { mode ->
                        SelectPill(
                            label = mode.label,
                            selected = mode == prefs.themeMode,
                            onClick = { onSetThemeMode(mode) }
                        )
                    }
                }

                Text("Glass Theme", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                Text(
                    "Tinted Liquid Glass. Graphite keeps the accent swatch below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(GlassTheme.entries) { theme ->
                        val palette = glassPaletteFor(theme)
                        val selected = theme == prefs.glassTheme
                        Column(
                            modifier = Modifier
                                .width(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            palette.canvas, palette.deep,
                                            palette.mid, palette.accent
                                        )
                                    )
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.5.dp,
                                    color = if (selected) palette.highlight else glass.borderSubtle,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .tvClickable(shape = RoundedCornerShape(16.dp)) {
                                    onSetDynamicColor(false)
                                    onSetGlassTheme(theme)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("glass_theme_${theme.name.lowercase()}")
                        ) {
                            Spacer(Modifier.height(26.dp))
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = if (selected) "Active" else "Tap to apply",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.highlight,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text("Nav Labels", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                Text(
                    "Bottom navigation label mode. Selected label is the Cine IPTV default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NavLabelMode.entries) { mode ->
                        SelectPill(
                            label = mode.label,
                            selected = mode == prefs.navLabelMode,
                            onClick = { onSetNavLabelMode(mode) }
                        )
                    }
                }

                Text("Accent Swatch", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    items(AccentSwatch.entries) { swatch ->
                        val color = accentColorFor(swatch)
                        val selected = swatch == prefs.accentSwatch && !prefs.dynamicColor
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                            if (glass.isDark) Color.White else glass.textPrimary
                                        } else glass.borderSubtle,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onSetDynamicColor(false)
                                    onSetAccentSwatch(swatch)
                                }
                        )
                    }
                }

                SettingToggleRow(
                    title = "Pin Live TV Categories Sidebar (Option A)",
                    subtitle = "Turn off for compact category dropdown pill (Option B)",
                    checked = prefs.categoriesPinned,
                    onCheckedChange = onSetCategoriesPinned
                )
                SettingToggleRow(
                    title = "Aurora Glass Wallpaper",
                    subtitle = "Soft pre-blurred aurora lights behind translucent panels",
                    checked = prefs.auroraBackground,
                    onCheckedChange = onSetAuroraBackground
                )
                SettingToggleRow(
                    title = "Material 3 Dynamic Color (Android 12+)",
                    subtitle = "Adapt accents to your device wallpaper",
                    checked = prefs.dynamicColor,
                    onCheckedChange = onSetDynamicColor
                )
            }
        }

        // App Updates (GitHub Releases)
        item {
            // Update source is pinned to the official repo (read-only).
            SettingsSectionCard(title = "App Updates (GitHub Releases)", icon = Icons.Rounded.SystemUpdate) {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Text(
                    text = "Source: ${prefs.githubRepo} (pinned for your security)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionPill(
                        label = if (updateCheckState is UpdateCheckResult.Checking) "Checking..." else "Check for Updates",
                        primary = true,
                        testTag = "settings_check_updates_button",
                        onClick = onCheckForUpdates
                    )
                }
                when (updateCheckState) {
                    is UpdateCheckResult.Checking -> Text(
                        text = "Checking GitHub Releases...",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.linkCyan
                    )
                    is UpdateCheckResult.UpToDate -> Text(
                        text = "You're up to date (v${updateCheckState.currentVersion}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusGreen
                    )
                    is UpdateCheckResult.UpdateAvailable -> Text(
                        text = "Update ${updateCheckState.release.tagName} available!" +
                            (updateCheckState.release.sha256?.let { "\nSHA-256: $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.linkCyan
                    )
                    is UpdateCheckResult.NotConfigured -> Text(
                        text = "Enter your GitHub repo slug above to enable update checks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                    is UpdateCheckResult.Error -> Text(
                        text = updateCheckState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.liveRed
                    )
                    UpdateCheckResult.Idle -> Unit
                }
                SettingToggleRow(
                    title = "Auto-check on launch",
                    subtitle = "Silently checks GitHub Releases once per app start",
                    checked = prefs.autoCheckUpdates,
                    onCheckedChange = onSetAutoCheckUpdates
                )
            }
        }

        // About
        item {
            SettingsSectionCard(title = "About Cine IPTV", icon = Icons.Rounded.Info) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.beam_logo_mark),
                        contentDescription = stringResource(R.string.cd_cine_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(0.5.dp, glass.borderStrong, RoundedCornerShape(12.dp))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Cine IPTV v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "${stringResource(R.string.credit_prefix)} ${stringResource(R.string.credit_author)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.linkCyan
                        )
                    }
                }
                Text(
                text = "Native Kotlin  Jetpack Compose  OkHttp IPv4-first  Media3 ExoPlayer  Native Android PiP (no overlay permission).",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Beam IPTV Lite also available (GitHub build)  streamlined edition without Pro modules.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            val uriHandler = LocalUriHandler.current
            Text(
                text = "Privacy Policy ?",
                style = MaterialTheme.typography.labelLarge,
                color = glass.linkCyan,
                modifier = Modifier
                    .testTag("settings_privacy_link")
                    .tvClickable(shape = RoundedCornerShape(10.dp)) {
                        uriHandler.openUri("https://github.com/Rizwanjaved46/Beam-IPTV-Pro#privacy")
                    }
                    .padding(vertical = 4.dp)
            )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val glass = LocalBeamGlass.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(cornerRadius = 16.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        }
        content()
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val glass = LocalBeamGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SelectPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) glass.accentFill else glass.searchFill)
            .border(0.5.dp, if (selected) glass.accent else glass.borderSubtle, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else glass.textSecondary
        )
    }
}

@Composable
private fun ActionPill(
    label: String,
    primary: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (primary) glass.accentFill else glass.searchFill)
            .border(0.5.dp, if (primary) glass.accent else glass.borderStrong, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) Color.White else glass.textPrimary
        )
    }
}


/** "rizwan123" -> "ri•••" so screenshots don't leak the full username. */
private fun maskUsername(username: String): String =
    if (username.length <= 2) "•••" else username.take(2) + "•••"

/** Keep scheme + host visible for support, hide port/path details. */
private fun maskServer(serverUrl: String): String {
    val trimmed = serverUrl.trim().trimEnd('/')
    val scheme = when {
        trimmed.startsWith("https://", ignoreCase = true) -> "https://"
        trimmed.startsWith("http://", ignoreCase = true) -> "http://"
        else -> ""
    }
    val host = trimmed.removePrefix(scheme)
        .substringBefore('/').substringBefore(':')
    return scheme + host
}
