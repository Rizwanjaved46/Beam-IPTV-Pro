@file:OptIn(UnstableApi::class)

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.LiveChannelEntity
import com.example.player.PlayerUiState
import com.example.player.StreamPlayerController
import com.example.ui.CATEGORY_ALL
import com.example.ui.CATEGORY_FAVORITES
import com.example.ui.LiveViewMode
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.KeepScreenOnEffect
import com.example.ui.components.LiveBadge
import com.example.ui.components.QualityBadge
import com.example.ui.components.glassPanel
import com.example.ui.components.tvClickable
import com.example.ui.theme.BeamTokens
import com.example.ui.theme.LocalBeamGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTvScreen(
    isConfigured: Boolean,
    viewMode: LiveViewMode,
    categoriesPinned: Boolean,
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    categorySearch: String,
    totalLiveCount: Int,
    favoriteLiveCount: Int,
    channels: List<LiveChannelEntity>,
    selectedChannel: LiveChannelEntity?,
    favoriteIds: Set<String>,
    upcomingEpg: List<EpgProgramEntity>,
    playerState: PlayerUiState,
    playerController: StreamPlayerController,
    onSelectCategory: (String) -> Unit,
    onCategorySearchChange: (String) -> Unit,
    onToggleCategoriesPinned: () -> Unit,
    onSetViewMode: (LiveViewMode) -> Unit,
    onSelectChannel: (LiveChannelEntity) -> Unit,
    onEnterFullscreen: () -> Unit,
    onToggleFavorite: (LiveChannelEntity) -> Unit,
    onRefreshChannelEpg: (LiveChannelEntity) -> Unit,
    onPlayCatchUp: (LiveChannelEntity, EpgProgramEntity) -> Unit,
    onOpenAccountModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Split-view preview is real playback: keep the screen on while it plays
    // or buffers. Grid browsing (no preview) still times out normally.
    KeepScreenOnEffect(
        keepOn = viewMode == LiveViewMode.SPLIT &&
            playerState.currentRequest != null &&
            (playerState.isPlaying || playerState.isBuffering)
    )
    BackHandler(enabled = viewMode == LiveViewMode.SPLIT) {
        onSetViewMode(LiveViewMode.GRID)
    }
    val glass = LocalBeamGlass.current
    val filteredCategories = remember(categories, categorySearch) {
        if (categorySearch.isBlank()) categories
        else categories.filter { it.categoryName.contains(categorySearch, ignoreCase = true) }
    }
    val selectedCategoryLabel = remember(selectedCategoryId, categories) {
        when (selectedCategoryId) {
            CATEGORY_ALL -> "ALL"
            CATEGORY_FAVORITES -> "FAVOURITES"
            else -> categories.firstOrNull { it.categoryId == selectedCategoryId }?.categoryName ?: "ALL"
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerMaxWidth = maxWidth
        val canPinCategories = categoriesPinned && containerMaxWidth >= 660.dp

        if (!isConfigured && channels.isEmpty()) {
            LiveEmptyPrompt(onConnect = onOpenAccountModal)
            return@BoxWithConstraints
        }

        AnimatedContent(
            targetState = viewMode,
            transitionSpec = {
                (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                    scaleIn(tween(300, easing = FastOutSlowInEasing), initialScale = 0.975f)) togetherWith
                    fadeOut(tween(190, easing = FastOutSlowInEasing))
            },
            label = "liveViewModeTransition"
        ) { activeMode ->
            if (activeMode == LiveViewMode.GRID) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedCategoriesPanel(
                        visible = canPinCategories,
                        panelWidth = 164.dp,
                        categories = filteredCategories,
                        selectedCategoryId = selectedCategoryId,
                        categorySearch = categorySearch,
                        totalCount = totalLiveCount,
                        favCount = favoriteLiveCount,
                        onSelectCategory = onSelectCategory,
                        onSearchChange = onCategorySearchChange
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .glassPanel()
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedContent(
                                targetState = canPinCategories,
                                transitionSpec = {
                                    fadeIn(tween(BeamTokens.MotionStandardMs, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(BeamTokens.MotionExitMs, easing = FastOutSlowInEasing))
                                },
                                label = "liveCategoryHeader"
                            ) { pinned ->
                            if (!pinned) {
                                CategoryDropdownPill(
                                    label = selectedCategoryLabel,
                                    selectedCategoryId = selectedCategoryId,
                                    categories = filteredCategories,
                                    totalCount = totalLiveCount,
                                    favCount = favoriteLiveCount,
                                    onSelectCategory = onSelectCategory
                                )
                            } else {
                                Text(
                                    text = "$selectedCategoryLabel · ${channels.size} channels",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                            }
                            }
                            Text(
                                text = "Split view →",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.linkCyan,
                                modifier = Modifier
                                    .testTag("live_switch_split_button")
                                    .clip(RoundedCornerShape(12.dp))
                                    .tvClickable(shape = RoundedCornerShape(12.dp), focusedScale = 1.04f) { onSetViewMode(LiveViewMode.SPLIT) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 150.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(channels, key = { it.streamId }) { ch ->
                                val isFav = favoriteIds.contains(ch.streamId.toString())
                                ChannelGridCard(
                                    channel = ch,
                                    isSelected = ch.streamId == selectedChannel?.streamId,
                                    isFavorite = isFav,
                                    onClick = { onSelectChannel(ch) },
                                    onToggleFavorite = { onToggleFavorite(ch) }
                                )
                            }
                        }
                    }
                }
            } else {
                // SPLIT VIEW — Matches attached Main.dc.html (Option A) & CategoriesHidden.dc.html (Option B)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedCategoriesPanel(
                        visible = canPinCategories,
                        panelWidth = 160.dp,
                        categories = filteredCategories,
                        selectedCategoryId = selectedCategoryId,
                        categorySearch = categorySearch,
                        totalCount = totalLiveCount,
                        favCount = favoriteLiveCount,
                        onSelectCategory = onSelectCategory,
                        onSearchChange = onCategorySearchChange
                    )

                    // Channels panel — smoothly resizes when categories sidebar expands/collapses
                    val channelsPanelWidth by animateDpAsState(
                        targetValue = if (canPinCategories) 236.dp else 292.dp,
                        animationSpec = spring(
                            dampingRatio = BeamTokens.NavSpringDamping,
                            stiffness = BeamTokens.NavSpringStiffness
                        ),
                        label = "channelsPanelWidth"
                    )

                    Column(
                        modifier = Modifier
                            .width(channelsPanelWidth)
                            .fillMaxHeight()
                            .glassPanel()
                            .padding(8.dp)
                    ) {
                    // Header row adapts cleanly between Option A and Option B
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canPinCategories) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Channels",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                                IconButton(
                                    onClick = onToggleCategoriesPinned,
                                    modifier = Modifier.testTag("live_toggle_categories_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ViewSidebar,
                                        contentDescription = stringResource(R.string.cd_collapse_categories),
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                CategoryDropdownPill(
                                    label = selectedCategoryLabel,
                                    selectedCategoryId = selectedCategoryId,
                                    categories = filteredCategories,
                                    totalCount = totalLiveCount,
                                    favCount = favoriteLiveCount,
                                    onSelectCategory = onSelectCategory
                                )
                                if (containerMaxWidth >= 660.dp) {
                                    IconButton(
                                        onClick = onToggleCategoriesPinned,
                                        modifier = Modifier.testTag("live_toggle_categories_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ViewSidebar,
                                            contentDescription = stringResource(R.string.cd_collapse_categories),
                                            tint = glass.linkCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.back_to_grid),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.linkCyan,
                            modifier = Modifier
                                .testTag("live_back_to_grid_button")
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetViewMode(LiveViewMode.GRID) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    if (channels.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No channels in this category",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(channels, key = { it.streamId }) { ch ->
                                val isSelected = ch.streamId == selectedChannel?.streamId
                                val isFav = favoriteIds.contains(ch.streamId.toString())
                                ChannelListRow(
                                    channel = ch,
                                    selected = isSelected,
                                    favorite = isFav,
                                    onClick = { onSelectChannel(ch) },
                                    onToggleFavorite = { onToggleFavorite(ch) }
                                )
                            }
                        }
                    }
                }

                // Right preview + channel title + NOW/NEXT EPG card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // 16:9 Live Preview Box
                    Box(
                        modifier = Modifier
                            .testTag("live_preview_player_box")
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .border(0.5.dp, glass.borderStrong, RoundedCornerShape(16.dp))
                            .clickable(onClick = onEnterFullscreen)
                    ) {
                        if (playerState.currentRequest != null) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        player = playerController.exoPlayer
                                        resizeMode = playerState.aspectMode.resizeMode
                                    }
                                },
                                update = { view ->
                                    view.player = playerController.exoPlayer
                                    view.resizeMode = playerState.aspectMode.resizeMode
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LiveTv,
                                    contentDescription = null,
                                    tint = glass.textSecondary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "Select a channel to start live preview",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                        }

                        if (playerState.isBuffering && playerState.errorMessage == null) {
                            CircularProgressIndicator(
                                color = glass.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp).align(Alignment.Center)
                            )
                        }

                        if (playerState.errorMessage != null) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.80f))
                                    .border(0.5.dp, glass.liveRed.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                                    .clickable { playerController.retry() }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = playerState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tap to retry",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.linkCyan
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LiveBadge()
                            if (playerState.currentRequest != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "TS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.linkCyan
                                    )
                                }
                            }
                        }

                        if (playerState.statusNotice != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = playerState.statusNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.linkCyan
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.tap_for_fullscreen),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Title + Resolution Badge row
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedChannel?.name ?: "No channel selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (selectedChannel != null && selectedChannel.qualityTag.isNotBlank()) {
                            QualityBadge(tag = selectedChannel.qualityTag)
                        }
                        if (selectedChannel != null && selectedChannel.tvArchive == 1) {
                            CatchUpBadge()
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Inline per-channel EPG NOW / NEXT + expandable schedule card
                    EpgNowNextCard(
                        channel = selectedChannel,
                        upcomingPrograms = upcomingEpg,
                        onRefreshChannelEpg = onRefreshChannelEpg,
                        onPlayCatchUp = onPlayCatchUp
                    )
                }
            }
            }
        }
    }
}

/**
 * Batch 6.1: categories collapse/expand on ONE spring. Inner panel keeps its
 * full fixed width (requiredWidth) and is clipped+alpha-faded by the animated
 * outer width, so rows never squeeze/reflow/ellipsis mid-flight. Removed from
 * composition only once fully collapsed, so D-pad focus is never trapped in a
 * zero-width panel (the Row's 8dp spacing then disappears with it).
 */
@Composable
private fun AnimatedCategoriesPanel(
    visible: Boolean,
    panelWidth: androidx.compose.ui.unit.Dp,
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    categorySearch: String,
    totalCount: Int,
    favCount: Int,
    onSelectCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit
) {
    val animatedWidth by animateDpAsState(
        targetValue = if (visible) panelWidth else 0.dp,
        animationSpec = spring(
            dampingRatio = BeamTokens.NavSpringDamping,
            stiffness = BeamTokens.NavSpringStiffness
        ),
        label = "categoriesPanelWidth"
    )
    if (visible || animatedWidth > 0.5.dp) {
        val fraction = (animatedWidth / panelWidth).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .width(animatedWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(BeamTokens.RadiusLg))
        ) {
            CategoriesSidebarPanel(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                categorySearch = categorySearch,
                totalCount = totalCount,
                favCount = favCount,
                onSelectCategory = onSelectCategory,
                onSearchChange = onSearchChange,
                modifier = Modifier
                    .requiredWidth(panelWidth)
                    .fillMaxHeight()
                    .alpha(fraction)
            )
        }
    }
}

@Composable
private fun CategoriesSidebarPanel(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    categorySearch: String,
    totalCount: Int,
    favCount: Int,
    onSelectCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    Column(
        modifier = modifier
            .glassPanel()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Search categories box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (categorySearch.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_categories),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            BasicTextField(
                value = categorySearch,
                onValueChange = onSearchChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = glass.textPrimary),
                cursorBrush = SolidColor(glass.linkCyan),
                modifier = Modifier.fillMaxWidth().testTag("live_category_search_input")
            )
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = CATEGORY_ALL) {
                CategoryRow(
                    name = "ALL",
                    count = totalCount,
                    selected = selectedCategoryId == CATEGORY_ALL,
                    onClick = { onSelectCategory(CATEGORY_ALL) }
                )
            }
            item(key = CATEGORY_FAVORITES) {
                CategoryRow(
                    name = "FAVOURITES",
                    count = favCount,
                    selected = selectedCategoryId == CATEGORY_FAVORITES,
                    onClick = { onSelectCategory(CATEGORY_FAVORITES) }
                )
            }
            items(categories, key = { it.categoryId }) { cat ->
                CategoryRow(
                    name = cat.categoryName,
                    count = cat.itemCount,
                    selected = selectedCategoryId == cat.categoryId,
                    onClick = { onSelectCategory(cat.categoryId) }
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(
    name: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(
                if (selected) {
                    // Light mode: white fill/text on a white panel was
                    // invisible (device photo 2026-12-31); accent tint instead.
                    if (glass.isDark) Color.White.copy(alpha = 0.16f)
                    else glass.accent.copy(alpha = 0.14f)
                } else Color.Transparent,
                shape
            )
            .border(
                width = BeamTokens.Hairline,
                color = if (selected) {
                    if (glass.isDark) Color.White.copy(alpha = 0.22f)
                    else glass.accent.copy(alpha = 0.35f)
                } else Color.Transparent,
                shape = shape
            )
            .tvClickable(shape = shape, focusedScale = 1.02f, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected && glass.isDark) Color.White else if (selected) glass.textPrimary else glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected && glass.isDark) Color.White else if (selected) glass.textPrimary else glass.textNumber
        )
    }
}

@Composable
private fun CategoryDropdownPill(
    label: String,
    selectedCategoryId: String,
    categories: List<CategoryEntity>,
    totalCount: Int,
    favCount: Int,
    onSelectCategory: (String) -> Unit
) {
    val glass = LocalBeamGlass.current
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .testTag("live_category_dropdown_pill")
                .height(32.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(glass.linkCyan.copy(alpha = 0.45f), glass.accent)
                    )
                )
                .border(0.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .tvClickable(shape = RoundedCornerShape(24.dp), focusedScale = 1.04f) { expanded = true }
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val arrowRotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = spring(
                    dampingRatio = BeamTokens.NavSpringDamping,
                    stiffness = BeamTokens.NavSpringStiffness
                ),
                label = "categoryArrowRotation"
            )
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = stringResource(R.string.cd_choose_category),
                tint = Color.White,
                modifier = Modifier.size(20.dp).rotate(arrowRotation)
            )
        }

        // Batch 6.1: themed fake glass (true AGSL refraction is V2). Was
        // Material default container = near-black, ignoring the glass theme.
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 220.dp, max = 280.dp)
                .heightIn(max = 380.dp),
            shape = BeamTokens.ShapeMd,
            containerColor = glass.menuSurface,
            tonalElevation = 0.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(BeamTokens.Hairline, glass.borderStrong)
        ) {
            CategoryMenuItem(
                name = "ALL",
                count = totalCount,
                selected = selectedCategoryId == CATEGORY_ALL
            ) {
                expanded = false
                onSelectCategory(CATEGORY_ALL)
            }
            CategoryMenuItem(
                name = "FAVOURITES",
                count = favCount,
                selected = selectedCategoryId == CATEGORY_FAVORITES
            ) {
                expanded = false
                onSelectCategory(CATEGORY_FAVORITES)
            }
            categories.forEach { cat ->
                CategoryMenuItem(
                    name = cat.categoryName,
                    count = cat.itemCount,
                    selected = selectedCategoryId == cat.categoryId
                ) {
                    expanded = false
                    onSelectCategory(cat.categoryId)
                }
            }
        }
    }
}

@Composable
private fun CategoryMenuItem(
    name: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) glass.linkCyan else glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) glass.linkCyan else glass.textNumber
                )
            }
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = glass.linkCyan,
                    modifier = Modifier.size(BeamTokens.IconMedium)
                )
            }
        } else null,
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .heightIn(min = BeamTokens.MinTouchTarget)
            .clip(BeamTokens.ShapeSm)
            .background(
                if (selected) glass.accent.copy(alpha = BeamTokens.Alpha22)
                else Color.Transparent,
                BeamTokens.ShapeSm
            ),
        colors = MenuDefaults.itemColors(
            textColor = glass.textPrimary,
            leadingIconColor = glass.linkCyan
        )
    )
}

@Composable
private fun ChannelListRow(
    channel: LiveChannelEntity,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .testTag("channel_row_${channel.streamId}")
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .background(
                if (selected) {
                    // Light mode: white fill/text on a white panel was
                    // invisible (device photo 2026-12-31); accent tint instead.
                    if (glass.isDark) Color.White.copy(alpha = 0.16f)
                    else glass.accent.copy(alpha = 0.14f)
                } else Color.Transparent,
                shape
            )
            .border(
                width = BeamTokens.Hairline,
                color = if (selected) {
                    if (glass.isDark) Color.White.copy(alpha = 0.22f)
                    else glass.accent.copy(alpha = 0.35f)
                } else Color.Transparent,
                shape = shape
            )
            .tvClickable(shape = shape, focusedScale = 1.02f, onClick = onClick)
            .padding(start = 8.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = channel.num.toString(),
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected && glass.isDark) Color.White else if (selected) glass.textPrimary else glass.textNumber,
            maxLines = 1,
            modifier = Modifier.width(30.dp)
        )
        Text(
            text = channel.name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected && glass.isDark) Color.White else glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.cd_favorite),
                tint = if (favorite) glass.liveRed else if (selected && glass.isDark) Color.White else if (selected) glass.accent else glass.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ChannelGridCard(
    channel: LiveChannelEntity,
    isSelected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .testTag("channel_grid_card_${channel.streamId}")
            .clip(shape)
            .background(if (isSelected) glass.accent.copy(alpha = 0.25f) else glass.searchFill)
            .border(
                width = 0.5.dp,
                color = if (isSelected) glass.accent else glass.borderSubtle,
                shape = shape
            )
            .tvClickable(shape = shape, focusedScale = 1.035f, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            if (channel.streamIcon.isNotBlank()) {
                AsyncImage(
                    model = channel.streamIcon,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = glass.textSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
            if (channel.qualityTag.isNotBlank()) {
                QualityBadge(
                    tag = channel.qualityTag,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${channel.num} · ${channel.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (isFavorite) glass.liveRed else glass.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EpgNowNextCard(
    channel: LiveChannelEntity?,
    upcomingPrograms: List<EpgProgramEntity>,
    onRefreshChannelEpg: (LiveChannelEntity) -> Unit,
    onPlayCatchUp: (LiveChannelEntity, EpgProgramEntity) -> Unit
) {
    val glass = LocalBeamGlass.current
    val now = System.currentTimeMillis()
    val current = upcomingPrograms.firstOrNull { now in it.startUtcMs..it.endUtcMs }
        ?: upcomingPrograms.firstOrNull()
    val next = upcomingPrograms.firstOrNull { current != null && it.startUtcMs >= current.endUtcMs }
        ?: upcomingPrograms.getOrNull(1)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var expanded by remember(channel?.streamId) { mutableStateOf(false) }

    val progress = if (current != null && current.endUtcMs > current.startUtcMs) {
        ((now - current.startUtcMs).toFloat() / (current.endUtcMs - current.startUtcMs).toFloat())
            .coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(cornerRadius = 16.dp)
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NOW · ${current?.title ?: "Live programme information unavailable"}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (channel != null && current != null && current.hasArchive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPlayCatchUp(channel, current) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Watch Catch-Up",
                            tint = glass.linkCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Catch-Up",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.linkCyan
                        )
                    }
                }
                if (channel != null) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh channel EPG",
                        tint = glass.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onRefreshChannelEpg(channel) }
                            .padding(2.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse channel guide" else "Expand channel guide",
                    tint = glass.linkCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (current != null && current.endUtcMs > current.startUtcMs) {
            LinearProgressIndicator(
                progress = { progress },
                color = glass.accent,
                trackColor = glass.borderSubtle,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
            )
        }

        Text(
            text = current?.description?.ifBlank { "Tap to expand this channel's upcoming schedule." }
                ?: "Tap refresh or switch channel to load this channel's guide.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = if (expanded) 3 else 1,
            overflow = TextOverflow.Ellipsis
        )

        val nextLabel = if (next != null) {
            "NEXT · ${next.title} (${timeFmt.format(Date(next.startUtcMs))})"
        } else {
            "NEXT · Schedule updates on channel switch"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = nextLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = glass.linkCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (upcomingPrograms.size > 2) {
                Text(
                    text = if (expanded) "Hide" else "+${upcomingPrograms.size - 1} more",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
        }

        // Inline expandable schedule for THIS channel (stays right with the channel!)
        AnimatedVisibility(visible = expanded && upcomingPrograms.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(upcomingPrograms, key = { it.id }) { prog ->
                    val isLiveNow = now in prog.startUtcMs..prog.endUtcMs
                    val isPast = prog.endUtcMs < now
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isLiveNow) glass.accent.copy(alpha = 0.25f) else glass.searchFill
                            )
                            .clickable(enabled = channel != null && prog.hasArchive && isPast) {
                                if (channel != null) onPlayCatchUp(channel, prog)
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeFmt.format(Date(prog.startUtcMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLiveNow) glass.linkCyan else glass.textNumber
                        )
                        Text(
                            text = prog.title,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isLiveNow) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (channel != null && prog.hasArchive) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Catch-Up available",
                                tint = glass.linkCyan,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onPlayCatchUp(channel, prog) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEmptyPrompt(onConnect: () -> Unit) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier.fillMaxSize().glassPanel(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = glass.linkCyan,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Connect your Xtream Codes account",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Text(
                text = "Beam IPTV streams directly over OkHttp + Media3 ExoPlayer with IPv4-first DNS and MPEG-TS (.ts) Live TV.",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .testTag("empty_connect_account_button")
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(glass.accentFill)
                    .clickable(onClick = onConnect)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Add IPTV Account",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }
}
