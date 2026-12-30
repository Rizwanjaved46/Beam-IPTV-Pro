package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AccountProfile
import com.example.data.local.LiveChannelEntity
import com.example.data.local.WatchProgressEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.QualityBadge
import com.example.ui.components.glassPanel
import com.example.ui.components.tvClickable
import com.example.ui.theme.LocalBeamGlass

@Composable
fun HomeScreen(
    account: AccountProfile,
    liveCount: Int,
    vodCount: Int,
    seriesCount: Int,
    continueWatching: List<WatchProgressEntity>,
    recentLive: List<WatchProgressEntity>,
    favoriteLive: List<LiveChannelEntity>,
    onResumeItem: (WatchProgressEntity) -> Unit,
    onRemoveContinueItem: (WatchProgressEntity) -> Unit,
    onPlayLiveChannel: (LiveChannelEntity) -> Unit,
    onOpenLiveTv: () -> Unit,
    onOpenAccountModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_midnight_backdrop_1798477677351)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Hero card using generated midnight glass backdrop
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .glassPanel(cornerRadius = 16.dp, strongBorder = true)
            ) {
                AsyncImage(
                    model = R.drawable.img_midnight_backdrop_1798477677351,
                    contentDescription = "Beam IPTV midnight backdrop",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    glass.canvas.copy(alpha = 0.92f),
                                    glass.canvas.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (account.isConfigured) "Welcome ${account.displayName}" else "Beam IPTV",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (account.isConfigured) {
                            "$liveCount Live · $vodCount Movies · $seriesCount Series ready offline"
                        } else {
                            "Connect your Xtream Codes provider for Live TV, EPG Catch-Up, Movies & Series."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .testTag("home_primary_cta")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glass.accent)
                                .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.04f) {
                                    if (account.isConfigured) onOpenLiveTv() else onOpenAccountModal()
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (account.isConfigured) Icons.Rounded.PlayArrow else Icons.Rounded.LiveTv,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (account.isConfigured) "Watch Live TV" else "Connect Account",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Continue Watching shelf
        if (continueWatching.isNotEmpty()) {
            item {
                SectionHeader("Continue Watching", "${continueWatching.size} in progress")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(continueWatching, key = { "${it.mediaType}_${it.contentId}" }) { item ->
                        ContinueWatchingCard(
                            item = item,
                            onClick = { onResumeItem(item) },
                            onRemove = { onRemoveContinueItem(item) }
                        )
                    }
                }
            }
        }

        // Recent Live channels
        if (recentLive.isNotEmpty()) {
            item {
                SectionHeader("Recently Watched Live", "Quick switch")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentLive, key = { "recent_${it.contentId}" }) { item ->
                        RecentLiveCard(
                            item = item,
                            onClick = { onResumeItem(item) }
                        )
                    }
                }
            }
        }

        // Favorite Live channels
        if (favoriteLive.isNotEmpty()) {
            item {
                SectionHeader("Favorite Channels", "${favoriteLive.size} pinned")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favoriteLive, key = { "fav_ch_${it.streamId}" }) { ch ->
                        FavoriteChannelShelfCard(
                            channel = ch,
                            onClick = { onPlayLiveChannel(ch) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, meta: String) {
    val glass = LocalBeamGlass.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = glass.textPrimary
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.labelMedium,
            color = glass.linkCyan
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    item: WatchProgressEntity,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val progress = if (item.durationMs > 0L) {
        (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.1f

    Column(
        modifier = Modifier
            .testTag("continue_card_${item.contentId}")
            .width(196.dp)
            .glassPanel(cornerRadius = 16.dp)
            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.03f, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd).minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove from Continue Watching",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(glass.accent.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { progress },
            color = glass.seekBarRed,
            trackColor = glass.borderSubtle,
            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
        )
        Text(
            text = formatResumeLabel(item.positionMs, item.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
    }
}

@Composable
private fun RecentLiveCard(item: WatchProgressEntity, onClick: () -> Unit) {
    val glass = LocalBeamGlass.current
    Row(
        modifier = Modifier
            .width(204.dp)
            .glassPanel(cornerRadius = 16.dp)
            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.03f, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp)
                )
            } else {
                Icon(Icons.Rounded.LiveTv, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            LiveBadge()
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FavoriteChannelShelfCard(channel: LiveChannelEntity, onClick: () -> Unit) {
    val glass = LocalBeamGlass.current
    Column(
        modifier = Modifier
            .width(156.dp)
            .glassPanel(cornerRadius = 16.dp)
            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.04f, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CH ${channel.num}",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textNumber
            )
            QualityBadge(channel.qualityTag)
        }
        Text(
            text = channel.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatResumeLabel(posMs: Long, durMs: Long): String {
    if (durMs <= 0L) return "Resume playback"
    val remainMin = ((durMs - posMs).coerceAtLeast(0L) / 60_000L)
    return if (remainMin <= 1) "Almost finished" else "$remainMin min left"
}
