package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.network.ReleaseInfo
import com.example.ui.components.tvClickable
import com.example.ui.theme.LocalBeamGlass
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    release: ReleaseInfo,
    currentVersion: String,
    onDownload: (String) -> Unit,
    onSkipVersion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.9f)
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.headerSurface.copy(alpha = 0.96f),
                            glass.panelSurface.copy(alpha = 0.96f)
                        )
                    ),
                    cardShape
                )
                .border(0.5.dp, glass.borderStrong, cardShape)
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.accent.copy(alpha = 0.2f))
                        .border(0.5.dp, glass.linkCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = glass.linkCyan,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Update Available",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    val ext = release.assetExtension ?: "APK"
                    val sizeText = release.assetSizeMb?.let { String.format(Locale.US, " · %.1f MB %s", it, ext) }.orEmpty()
                    Text(
                        text = "${release.tagName} (installed v$currentVersion)$sizeText",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.linkCyan
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp, max = 160.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.searchFill)
                    .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (release.displayName.isNotBlank() && release.displayName != release.tagName) {
                    Text(
                        text = release.displayName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                }
                Text(
                    text = release.changelog,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                release.sha256?.let { sha ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "SHA-256: $sha",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textPlaceholder
                    )
                }
                if (release.publishedAt.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Published ${release.publishedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textPlaceholder
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .testTag("update_skip_button")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.04f) {
                            onSkipVersion(release.tagName)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Skip version",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .testTag("update_later_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.searchFill)
                            .border(0.5.dp, glass.borderStrong, RoundedCornerShape(16.dp))
                            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.04f, onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Later",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .testTag("update_download_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.accentFill)
                            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f) {
                                onDownload(release.preferredOpenUrl)
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (release.assetExtension) {
                                "APK" -> "Download APK"
                                "ZIP" -> "Download ZIP"
                                else -> "Open Release"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
