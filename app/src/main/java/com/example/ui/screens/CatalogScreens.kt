package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.data.network.MetadataItem
import com.example.data.network.XtreamApi
import com.example.ui.CATALOG_PAGE_SIZE
import com.example.ui.CATEGORY_ALL
import com.example.ui.CATEGORY_FAVORITES
import com.example.ui.CatalogSortMode
import com.example.ui.UploadDateFilter
import com.example.ui.components.glassPanel
import com.example.ui.components.tvClickable
import com.example.ui.theme.LocalBeamGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoviesScreen(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    sortMode: CatalogSortMode,
    dateFilter: UploadDateFilter,
    items: List<VodEntity>,
    favoriteIds: Set<String>,
    activeDetail: VodEntity?,
    onSelectCategory: (String) -> Unit,
    onSelectSortMode: (CatalogSortMode) -> Unit,
    onSelectDateFilter: (UploadDateFilter) -> Unit,
    onOpenDetail: (VodEntity) -> Unit,
    onCloseDetail: () -> Unit,
    onPlayVod: (VodEntity) -> Unit,
    onToggleFavorite: (VodEntity) -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    AnimatedContent(
        targetState = activeDetail,
        transitionSpec = {
            (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                fadeOut(tween(180, easing = FastOutSlowInEasing))
        },
        modifier = modifier,
        label = "vodDetailTransition"
    ) { detail ->
        if (detail != null) {
            BackHandler(onBack = onCloseDetail)
            VodDetailView(
                vod = detail,
                isFavorite = favoriteIds.contains(detail.streamId.toString()),
                onBack = onCloseDetail,
                onPlay = { onPlayVod(detail) },
                onToggleFavorite = { onToggleFavorite(detail) }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CategoryChipStrip(
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = onSelectCategory
                )
                SortAndDateFilterBar(
                    sortMode = sortMode,
                    dateFilter = dateFilter,
                    resultCount = items.size,
                    onSelectSortMode = onSelectSortMode,
                    onSelectDateFilter = onSelectDateFilter
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth().glassPanel().padding(8.dp)) {
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Movie, null, tint = glass.linkCyan, modifier = Modifier.size(36.dp))
                                Text(
                                    text = if (dateFilter != UploadDateFilter.ALL_DATES) {
                                        "No movies uploaded in the last ${dateFilter.label.lowercase(Locale.US)}"
                                    } else {
                                        "No movies cached yet"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                                if (dateFilter != UploadDateFilter.ALL_DATES) {
                                    PillChip(
                                        label = "Show All Dates",
                                        selected = true,
                                        onClick = { onSelectDateFilter(UploadDateFilter.ALL_DATES) }
                                    )
                                }
                            }
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        // Batch 3 (#9): ask for the next page before the user
                        // reaches the end of the currently loaded items.
                        LaunchedEffect(gridState, items.size) {
                            var requested = false
                            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                                .collect { lastVisible ->
                                    if (!requested && items.size >= CATALOG_PAGE_SIZE && lastVisible >= items.size - 24) {
                                        requested = true
                                        onLoadMore()
                                    }
                                }
                        }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 122.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items, key = { it.streamId }) { vod ->
                                PosterCard(
                                    title = vod.name,
                                    posterUrl = vod.streamIcon,
                                    rating = vod.rating,
                                    uploadedLabel = formatUploadBadge(vod.added),
                                    isFavorite = favoriteIds.contains(vod.streamId.toString()),
                                    testTag = "movie_card_${vod.streamId}",
                                    onClick = { onOpenDetail(vod) },
                                    onToggleFavorite = { onToggleFavorite(vod) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesScreen(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    sortMode: CatalogSortMode,
    dateFilter: UploadDateFilter,
    items: List<SeriesEntity>,
    favoriteIds: Set<String>,
    activeDetail: SeriesEntity?,
    episodes: List<EpisodeEntity>,
    onSelectCategory: (String) -> Unit,
    onSelectSortMode: (CatalogSortMode) -> Unit,
    onSelectDateFilter: (UploadDateFilter) -> Unit,
    onOpenDetail: (SeriesEntity) -> Unit,
    onCloseDetail: () -> Unit,
    onPlayEpisode: (SeriesEntity, EpisodeEntity) -> Unit,
    onToggleFavorite: (SeriesEntity) -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    AnimatedContent(
        targetState = activeDetail,
        transitionSpec = {
            (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                fadeOut(tween(180, easing = FastOutSlowInEasing))
        },
        modifier = modifier,
        label = "seriesDetailTransition"
    ) { detail ->
        if (detail != null) {
            BackHandler(onBack = onCloseDetail)
            SeriesDetailView(
                series = detail,
                episodes = episodes,
                isFavorite = favoriteIds.contains(detail.seriesId.toString()),
                onBack = onCloseDetail,
                onPlayEpisode = { ep -> onPlayEpisode(detail, ep) },
                onToggleFavorite = { onToggleFavorite(detail) }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CategoryChipStrip(
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = onSelectCategory
                )
                SortAndDateFilterBar(
                    sortMode = sortMode,
                    dateFilter = dateFilter,
                    resultCount = items.size,
                    onSelectSortMode = onSelectSortMode,
                    onSelectDateFilter = onSelectDateFilter
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth().glassPanel().padding(8.dp)) {
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.VideoLibrary, null, tint = glass.linkCyan, modifier = Modifier.size(36.dp))
                                Text(
                                    text = if (dateFilter != UploadDateFilter.ALL_DATES) {
                                        "No series updated in the last ${dateFilter.label.lowercase(Locale.US)}"
                                    } else {
                                        "No series cached yet"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                                if (dateFilter != UploadDateFilter.ALL_DATES) {
                                    PillChip(
                                        label = "Show All Dates",
                                        selected = true,
                                        onClick = { onSelectDateFilter(UploadDateFilter.ALL_DATES) }
                                    )
                                }
                            }
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        // Batch 3 (#9): ask for the next page before the user
                        // reaches the end of the currently loaded items.
                        LaunchedEffect(gridState, items.size) {
                            var requested = false
                            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                                .collect { lastVisible ->
                                    if (!requested && items.size >= CATALOG_PAGE_SIZE && lastVisible >= items.size - 24) {
                                        requested = true
                                        onLoadMore()
                                    }
                                }
                        }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 122.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items, key = { it.seriesId }) { series ->
                                PosterCard(
                                    title = series.name,
                                    posterUrl = series.cover,
                                    rating = series.rating,
                                    uploadedLabel = formatUploadBadge(series.lastModified),
                                    isFavorite = favoriteIds.contains(series.seriesId.toString()),
                                    testTag = "series_card_${series.seriesId}",
                                    onClick = { onOpenDetail(series) },
                                    onToggleFavorite = { onToggleFavorite(series) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    favoriteLive: List<LiveChannelEntity>,
    favoriteVod: List<VodEntity>,
    favoriteSeries: List<SeriesEntity>,
    onPlayLive: (LiveChannelEntity) -> Unit,
    onOpenVod: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onToggleLiveFav: (LiveChannelEntity) -> Unit,
    onToggleVodFav: (VodEntity) -> Unit,
    onToggleSeriesFav: (SeriesEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val isEmpty = favoriteLive.isEmpty() && favoriteVod.isEmpty() && favoriteSeries.isEmpty()

    if (isEmpty) {
        Box(modifier = modifier.fillMaxSize().glassPanel(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Star, null, tint = glass.linkCyan, modifier = Modifier.size(40.dp))
                Text("No favorites yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text(
                    text = "Tap the heart icon on any channel, movie, or series to pin it here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (favoriteLive.isNotEmpty()) {
            item {
                Text("Live Channels (${favoriteLive.size})", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favoriteLive, key = { "fav_l_${it.streamId}" }) { ch ->
                        Row(
                            modifier = Modifier
                                .width(220.dp)
                                .glassPanel(cornerRadius = 12.dp)
                                .clickable { onPlayLive(ch) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${ch.num} · ${ch.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onToggleLiveFav(ch) }) {
                                Icon(Icons.Rounded.Favorite, stringResource(R.string.cd_favorite), tint = glass.liveRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
        if (favoriteVod.isNotEmpty()) {
            item {
                Text("Movies (${favoriteVod.size})", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favoriteVod, key = { "fav_v_${it.streamId}" }) { vod ->
                        Box(Modifier.width(126.dp)) {
                            PosterCard(
                                title = vod.name,
                                posterUrl = vod.streamIcon,
                                rating = vod.rating,
                                isFavorite = true,
                                testTag = "fav_movie_${vod.streamId}",
                                onClick = { onOpenVod(vod) },
                                onToggleFavorite = { onToggleVodFav(vod) }
                            )
                        }
                    }
                }
            }
        }
        if (favoriteSeries.isNotEmpty()) {
            item {
                Text("Series (${favoriteSeries.size})", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favoriteSeries, key = { "fav_s_${it.seriesId}" }) { s ->
                        Box(Modifier.width(126.dp)) {
                            PosterCard(
                                title = s.name,
                                posterUrl = s.cover,
                                rating = s.rating,
                                isFavorite = true,
                                testTag = "fav_series_${s.seriesId}",
                                onClick = { onOpenSeries(s) },
                                onToggleFavorite = { onToggleSeriesFav(s) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortAndDateFilterBar(
    sortMode: CatalogSortMode,
    dateFilter: UploadDateFilter,
    resultCount: Int,
    onSelectSortMode: (CatalogSortMode) -> Unit,
    onSelectDateFilter: (UploadDateFilter) -> Unit
) {
    val glass = LocalBeamGlass.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = "Sort:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textSecondary,
                modifier = Modifier.padding(end = 2.dp)
            )
        }
        items(CatalogSortMode.entries) { mode ->
            FilterPill(
                label = mode.label,
                selected = mode == sortMode,
                accentColor = glass.accentFill,
                onClick = { onSelectSortMode(mode) }
            )
        }
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(18.dp)
                    .background(Color.White.copy(alpha = 0.22f))
            )
        }
        item {
            Text(
                text = "Uploaded:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textSecondary,
                modifier = Modifier.padding(end = 2.dp)
            )
        }
        items(UploadDateFilter.entries) { filter ->
            FilterPill(
                label = filter.label,
                selected = filter == dateFilter,
                accentColor = glass.linkCyan.copy(alpha = 0.85f),
                selectedTextColor = Color(0xFF061326),
                onClick = { onSelectDateFilter(filter) }
            )
        }
        item {
            Text(
                text = "($resultCount)",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                modifier = Modifier.padding(start = 4.dp, end = 6.dp)
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    selectedTextColor: Color = Color.White,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accentColor else glass.searchFill)
            .border(
                1.dp,
                if (selected) accentColor else glass.borderSubtle,
                RoundedCornerShape(16.dp)
            )
            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) selectedTextColor else glass.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CategoryChipStrip(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit
) {
    val glass = LocalBeamGlass.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            PillChip(
                label = "ALL",
                selected = selectedCategoryId == CATEGORY_ALL,
                onClick = { onSelectCategory(CATEGORY_ALL) }
            )
        }
        item {
            PillChip(
                label = "FAVOURITES",
                selected = selectedCategoryId == CATEGORY_FAVORITES,
                onClick = { onSelectCategory(CATEGORY_FAVORITES) }
            )
        }
        items(categories, key = { it.categoryId }) { cat ->
            PillChip(
                label = "${cat.categoryName} (${cat.itemCount})",
                selected = selectedCategoryId == cat.categoryId,
                onClick = { onSelectCategory(cat.categoryId) }
            )
        }
    }
}

@Composable
private fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) glass.accentFill else glass.panelSurface)
            .border(0.5.dp, if (selected) glass.accent else glass.borderSubtle, RoundedCornerShape(50))
            .tvClickable(shape = RoundedCornerShape(50), focusedScale = 1.05f, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else glass.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun PosterCard(
    title: String,
    posterUrl: String,
    rating: String,
    uploadedLabel: String = "",
    isFavorite: Boolean,
    testTag: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val glass = LocalBeamGlass.current
    Column(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(glass.searchFill)
            .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(12.dp))
            .tvClickable(shape = RoundedCornerShape(12.dp), focusedScale = 1.04f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (rating.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "★ $rating",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFCD34D)
                    )
                }
            }
            if (uploadedLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB808142C))
                        .border(0.5.dp, glass.linkCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = uploadedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.linkCyan
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.align(Alignment.TopEnd).minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (isFavorite) glass.liveRed else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

private fun formatUploadBadge(rawEpoch: Long): String {
    if (rawEpoch <= 0L) return ""
    val epochSec = if (rawEpoch > 10_000_000_000L) rawEpoch / 1000L else rawEpoch
    val diffSec = (System.currentTimeMillis() / 1000L) - epochSec
    return when {
        diffSec < 0L -> ""
        diffSec < 3600L -> "Just added"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        diffSec < 7L * 86_400L -> "${diffSec / 86_400L}d ago"
        diffSec < 365L * 86_400L -> SimpleDateFormat("d MMM", Locale.US).format(Date(epochSec * 1000L))
        else -> SimpleDateFormat("MMM yyyy", Locale.US).format(Date(epochSec * 1000L))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VodDetailView(
    vod: VodEntity,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val metadataItems = remember(vod.metadataJson) { XtreamApi.decodeMetadata(vod.metadataJson) }
    val quickBadges = remember(metadataItems, vod.containerExtension) {
        extractQuickSpecBadges(metadataItems, vod.containerExtension)
    }
    val isLoadingMeta = !vod.detailLoaded || vod.metadataJson.isBlank()

    Box(modifier = modifier.fillMaxSize().glassPanel(cornerRadius = 16.dp, strongBorder = true)) {
        if (vod.backdropUrl.isNotBlank() || vod.streamIcon.isNotBlank()) {
            AsyncImage(
                model = vod.backdropUrl.ifBlank { vod.streamIcon },
                contentDescription = vod.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(glass.canvas.copy(alpha = 0.96f), glass.canvas.copy(alpha = 0.78f))
                        )
                    )
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = glass.textPrimary)
                        }
                        Text(
                            vod.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val subtitle = listOfNotNull(
                        vod.releaseDate.takeIf { it.isNotBlank() },
                        vod.duration.takeIf { it.isNotBlank() },
                        vod.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.linkCyan
                        )
                    }
                    if (quickBadges.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            quickBadges.forEach { badge ->
                                SpecBadgeChip(badge)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .testTag("vod_detail_play_button")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(glass.accentFill)
                                .tvClickable(shape = RoundedCornerShape(24.dp), focusedScale = 1.05f, onClick = onPlay)
                                .padding(horizontal = 22.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text("Play / Resume", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) glass.liveRed else glass.textPrimary
                            )
                        }
                    }
                    if (vod.plot.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(vod.plot, style = MaterialTheme.typography.bodyLarge, color = glass.textPrimary)
                    }
                    if (metadataItems.isEmpty() && vod.director.isNotBlank()) {
                        Text("Director: ${vod.director}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                    if (metadataItems.isEmpty() && vod.cast.isNotBlank()) {
                        Text("Cast: ${vod.cast}", style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                }
            }
            item {
                MetadataSection(
                    items = metadataItems,
                    isLoading = isLoadingMeta,
                    title = "Provider Metadata"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesDetailView(
    series: SeriesEntity,
    episodes: List<EpisodeEntity>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    val seasons = remember(episodes) { episodes.map { it.seasonNumber }.distinct().sorted() }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
    val seasonEpisodes = remember(episodes, selectedSeason) {
        episodes.filter { it.seasonNumber == selectedSeason }
    }
    val seriesMeta = remember(series.metadataJson) { XtreamApi.decodeMetadata(series.metadataJson) }
    val seriesBadges = remember(seriesMeta) { extractQuickSpecBadges(seriesMeta, "") }
    val expandedEpisodeIds = remember(series.seriesId) { mutableStateMapOf<String, Boolean>() }
    val isLoadingMeta = !series.detailLoaded || series.metadataJson.isBlank()

    Row(
        modifier = modifier.fillMaxSize().glassPanel(cornerRadius = 16.dp, strongBorder = true).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(0.45f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = glass.textPrimary)
                        }
                        Text(
                            series.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) glass.liveRed else glass.textPrimary
                            )
                        }
                    }
                    val subtitle = listOfNotNull(
                        series.releaseDate.takeIf { it.isNotBlank() },
                        series.genre.takeIf { it.isNotBlank() },
                        series.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.linkCyan)
                    }
                    if (seriesBadges.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            seriesBadges.forEach { badge ->
                                SpecBadgeChip(badge)
                            }
                        }
                    }
                    if (series.plot.isNotBlank()) {
                        Text(series.plot, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                    }
                    if (seasons.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(seasons) { s ->
                                PillChip(
                                    label = "Season $s",
                                    selected = s == selectedSeason,
                                    onClick = { selectedSeason = s }
                                )
                            }
                        }
                    }
                }
            }
            item {
                MetadataSection(
                    items = seriesMeta,
                    isLoading = isLoadingMeta,
                    title = "Series Metadata",
                    compact = true
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(0.55f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (seasonEpisodes.isEmpty()) {
                item {
                    Text(
                        text = "Loading episodes from server...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                items(seasonEpisodes, key = { it.episodeId }) { ep ->
                    val epMeta = remember(ep.metadataJson) { XtreamApi.decodeMetadata(ep.metadataJson) }
                    val isExpanded = expandedEpisodeIds[ep.episodeId] == true
                    val epSummary = remember(ep, epMeta) {
                        val res = epMeta.firstOrNull { it.label == "Resolution" }?.value
                            ?.substringAfter("(", "")?.substringBefore(")")
                            ?.takeIf { it.isNotBlank() }
                        listOfNotNull(
                            ep.duration.takeIf { it.isNotBlank() },
                            ep.containerExtension.takeIf { it.isNotBlank() }?.uppercase(Locale.US),
                            res,
                            ep.plot.takeIf { it.isNotBlank() && ep.duration.isBlank() }
                        ).joinToString(" · ")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.searchFill)
                            .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .testTag("episode_row_${ep.episodeId}")
                                .fillMaxWidth()
                                .tvClickable(shape = RoundedCornerShape(12.dp), focusedScale = 1.015f) { onPlayEpisode(ep) }
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.accentFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, "Play episode", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "E${ep.episodeNumber} · ${ep.title}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (epSummary.isNotBlank()) {
                                    Text(
                                        text = epSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (epMeta.isNotEmpty() || ep.plot.isNotBlank()) {
                                IconButton(
                                    onClick = { expandedEpisodeIds[ep.episodeId] = !isExpanded },
                                    modifier = Modifier.testTag("episode_info_${ep.episodeId}")
                                ) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.Info else Icons.Rounded.Info,
                                        contentDescription = "Episode details",
                                        tint = if (isExpanded) glass.linkCyan else glass.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (ep.plot.isNotBlank()) {
                                    Text(
                                        text = ep.plot,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                }
                                if (epMeta.isNotEmpty()) {
                                    MetadataSection(
                                        items = epMeta,
                                        isLoading = false,
                                        title = "Episode Metadata",
                                        compact = true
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
private fun SpecBadgeChip(label: String) {
    val glass = LocalBeamGlass.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(glass.linkCyan.copy(alpha = 0.14f))
            .border(0.8.dp, glass.linkCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = glass.linkCyan,
            maxLines = 1
        )
    }
}

private fun extractQuickSpecBadges(items: List<MetadataItem>, containerExt: String): List<String> {
    val badges = mutableListOf<String>()
    val ext = containerExt.trim().uppercase(Locale.US)
    if (ext.isNotBlank()) badges.add(ext)
    items.firstOrNull { it.label == "Resolution" }?.value?.let { res ->
        val shortTag = res.substringAfter("(", "").substringBefore(")").ifBlank { res }
        badges.add(shortTag)
    }
    items.firstOrNull { it.label == "Video Codec" }?.value?.let { codec ->
        badges.add(codec.substringBefore(" /").trim())
    }
    items.firstOrNull { it.label == "Audio Codec" }?.value?.let { codec ->
        val short = when {
            codec.contains("E-AC-3") -> "E-AC-3"
            codec.contains("AC-3") -> "AC-3"
            codec.contains("TrueHD") -> "TrueHD"
            else -> codec
        }
        badges.add(short)
    }
    items.firstOrNull { it.label == "Language" }?.value?.let { lang ->
        if (lang.length <= 6) badges.add(lang)
    }
    items.firstOrNull { it.label == "MPAA Rating" || it.label == "Age Rating" }?.value?.let { age ->
        if (age.length <= 10) badges.add(age)
    }
    return badges.distinct().take(6)
}

private fun isSafeWebUrl(value: String): Boolean =
    value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)

@Composable
private fun MetadataSection(
    items: List<MetadataItem>,
    isLoading: Boolean,
    title: String = "Provider Metadata",
    compact: Boolean = false
) {
    val glass = LocalBeamGlass.current
    val context = LocalContext.current
    val grouped = remember(items) { items.groupBy { it.category } }

    Column(
        modifier = Modifier
            .testTag("provider_metadata_section")
            .fillMaxWidth()
            .glassPanel(cornerRadius = if (compact) 12.dp else 16.dp)
            .padding(if (compact) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = glass.linkCyan
                )
            } else if (items.isNotEmpty()) {
                Text(
                    text = "${items.size} fields",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
        }

        if (items.isEmpty()) {
            Text(
                text = if (isLoading) "Fetching full metadata from provider..." else "No additional provider metadata available.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        } else {
            grouped.forEach { (category, categoryItems) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = category.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.linkCyan,
                        modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp, bottom = 2.dp)
                    )
                    categoryItems.forEachIndexed { index, item ->
                        val isUrl = isSafeWebUrl(item.value)
                        val rowBaseMod = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isUrl) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .tvClickable(shape = RoundedCornerShape(8.dp), focusedScale = 1.01f) {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.value))
                                                context.startActivity(intent)
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                } else {
                                    Modifier.padding(vertical = if (compact) 4.dp else 6.dp)
                                }
                            )
                        Row(
                            modifier = rowBaseMod,
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = item.label,
                                style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall)
                                    .copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textSecondary,
                                modifier = Modifier.weight(0.38f)
                            )
                            Row(
                                modifier = Modifier.weight(0.62f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.value,
                                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                                    color = if (isUrl) glass.linkCyan else glass.textPrimary,
                                    maxLines = if (isUrl) 1 else 6,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isUrl) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open link",
                                        tint = glass.linkCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (index < categoryItems.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = glass.borderSubtle.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }
    }
}
