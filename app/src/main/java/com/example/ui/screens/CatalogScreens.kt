package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
import com.example.ui.theme.BeamTokens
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
    items: List<VodEntity>,
    favoriteIds: Set<String>,
    activeDetail: VodEntity?,
    onSelectCategory: (String) -> Unit,
    onOpenDetail: (VodEntity) -> Unit,
    onCloseDetail: () -> Unit,
    onPlayVod: (VodEntity) -> Unit,
    onToggleFavorite: (VodEntity) -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    // Patch 23: transition keyed on detail-vs-grid ONLY.
    // Keying AnimatedContent on the entity re-ran the whole
    // scale/fade when metadata enrichment replaced the
    // entity (backdrop poster swapped mid-animation = the
    // expanding circular-mask glitch), and the grid fading
    // out under the detail was the double ghost. Now: grid
    // leaves instantly, detail fades/slides in once, and
    // enrichment updates in place with no re-transition.
    var lastDetail by remember { mutableStateOf<VodEntity?>(null) }
    LaunchedEffect(activeDetail) {
        if (activeDetail != null) lastDetail = activeDetail
    }
    AnimatedContent(
        targetState = activeDetail != null,
        transitionSpec = {
            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                ExitTransition.None
        },
        modifier = modifier,
        label = "vodDetailTransition"
    ) { showDetail ->
        val detail = activeDetail ?: lastDetail
        if (showDetail && detail != null) {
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
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().glassPanel().padding(8.dp)) {
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Movie, null, tint = glass.linkCyan, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "No movies cached yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        // Patch 24: prefetch visible + next rows
                        // (Series covers are full-size provider
                        // images; without this they only start
                        // loading when scrolled into view).
                        PrefetchPosters(
                            urls = remember(items) { items.map { it.streamIcon } },
                            gridState = gridState
                        )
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
                        // Patch 21: exactly two full rows of 5
                        // visible in phone landscape (10 cards),
                        // name at the bottom, no peek/cut row.
                        // Card height is derived from the grid
                        // height; the poster fills the remaining
                        // height with Crop (never distorted).
                        // Wider tablets scale to 6-8 columns;
                        // TV keeps 5 and also shows two rows.
                        // Scroll + growing limit + D-pad
                        // unchanged.
                        val gridColumns = catalogGridColumns(maxWidth)
                        val cardHeight = (maxHeight - 10.dp) / 2
                        val titleHeight =
                            if (maxHeight < 340.dp) 36.dp else 44.dp
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(gridColumns),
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
                                    largeCatalog = true,
                                    cardHeight = cardHeight,
                                    titleHeight = titleHeight,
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
    items: List<SeriesEntity>,
    favoriteIds: Set<String>,
    activeDetail: SeriesEntity?,
    episodes: List<EpisodeEntity>,
    onSelectCategory: (String) -> Unit,
    onOpenDetail: (SeriesEntity) -> Unit,
    onCloseDetail: () -> Unit,
    onPlayEpisode: (SeriesEntity, EpisodeEntity) -> Unit,
    onToggleFavorite: (SeriesEntity) -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalBeamGlass.current
    // Patch 23: transition keyed on detail-vs-grid ONLY.
    // Keying AnimatedContent on the entity re-ran the whole
    // scale/fade when metadata enrichment replaced the
    // entity (backdrop poster swapped mid-animation = the
    // expanding circular-mask glitch), and the grid fading
    // out under the detail was the double ghost. Now: grid
    // leaves instantly, detail fades/slides in once, and
    // enrichment updates in place with no re-transition.
    var lastDetail by remember { mutableStateOf<SeriesEntity?>(null) }
    LaunchedEffect(activeDetail) {
        if (activeDetail != null) lastDetail = activeDetail
    }
    AnimatedContent(
        targetState = activeDetail != null,
        transitionSpec = {
            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                ExitTransition.None
        },
        modifier = modifier,
        label = "seriesDetailTransition"
    ) { showDetail ->
        val detail = activeDetail ?: lastDetail
        if (showDetail && detail != null) {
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
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().glassPanel().padding(8.dp)) {
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.VideoLibrary, null, tint = glass.linkCyan, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "No series cached yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        // Patch 24: prefetch visible + next rows
                        // (Series covers are full-size provider
                        // images; without this they only start
                        // loading when scrolled into view).
                        PrefetchPosters(
                            urls = remember(items) { items.map { it.cover } },
                            gridState = gridState
                        )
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
                        // Patch 21: exactly two full rows of 5
                        // visible in phone landscape (10 cards),
                        // name at the bottom, no peek/cut row.
                        // Card height is derived from the grid
                        // height; the poster fills the remaining
                        // height with Crop (never distorted).
                        // Wider tablets scale to 6-8 columns;
                        // TV keeps 5 and also shows two rows.
                        // Scroll + growing limit + D-pad
                        // unchanged.
                        val gridColumns = catalogGridColumns(maxWidth)
                        val cardHeight = (maxHeight - 10.dp) / 2
                        val titleHeight =
                            if (maxHeight < 340.dp) 36.dp else 44.dp
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(gridColumns),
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
                                    largeCatalog = true,
                                    cardHeight = cardHeight,
                                    titleHeight = titleHeight,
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

/**
 * Patch 20 (Rizwan, approved preview): Movies/Series header
 * carries ONLY the Category pill here; BeamTopHeaderBar adds
 * Search + Cine logo + green expiry pill after it, one line.
 * Sort/Uploaded UI removed - catalog always uses Default
 * provider order internally (BeamViewModel). Rendered into
 * BeamTopHeaderBar's catalogControls slot on Movies/Series.
 */
@Composable
fun RowScope.CineCatalogControls(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit
) {
    val totalCount = categories.sumOf { it.itemCount }
    val selectedCategoryLabel = when (selectedCategoryId) {
        CATEGORY_ALL -> "ALL ($totalCount)"
        CATEGORY_FAVORITES -> "FAVOURITES"
        else -> categories.firstOrNull { it.categoryId == selectedCategoryId }
            ?.let { "${it.categoryName} (${it.itemCount})" } ?: "ALL"
    }
    // Category wraps its label (capped, ellipsises on
    // narrow/TV widths) instead of flex-stretching, so the
    // Search pill sits right beside it; Search flexes,
    // logo + green pill intrinsic right, no overlap.
    CatalogDropdownPill(
            label = selectedCategoryLabel,
            modifier = Modifier.widthIn(max = 240.dp),
            testTag = "catalog_category_dropdown"
        ) { close ->
            CatalogMenuItem("ALL", totalCount, selectedCategoryId == CATEGORY_ALL) {
                close(); onSelectCategory(CATEGORY_ALL)
            }
            CatalogMenuItem("FAVOURITES", null, selectedCategoryId == CATEGORY_FAVORITES) {
                close(); onSelectCategory(CATEGORY_FAVORITES)
            }
            categories.forEach { cat ->
                CatalogMenuItem(
                    cat.categoryName, cat.itemCount,
                    selectedCategoryId == cat.categoryId
                ) {
                    close(); onSelectCategory(cat.categoryId)
                }
            }
        }
}

@Composable
private fun CatalogDropdownPill(
    label: String,
    modifier: Modifier = Modifier,
    testTag: String,
    menuContent: @Composable (() -> Unit) -> Unit
) {
    val glass = LocalBeamGlass.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .testTag(testTag)
                .height(36.dp)
                .clip(RoundedCornerShape(50))
                .background(glass.panelSurface)
                .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(50))
                .tvClickable(shape = RoundedCornerShape(50), focusedScale = 1.04f) {
                    expanded = true
                }
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = glass.linkCyan,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 220.dp, max = 320.dp)
                .heightIn(max = 380.dp),
            shape = BeamTokens.ShapeMd,
            containerColor = glass.menuSurface,
            tonalElevation = 0.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(BeamTokens.Hairline, glass.borderStrong)
        ) {
            menuContent { expanded = false }
        }
    }
}

@Composable
private fun CatalogMenuItem(
    name: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    DropdownMenuItem(
        text = {
            Text(
                text = if (count != null) "$name ($count)" else name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) glass.accent else glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = glass.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        onClick = onClick,
        colors = MenuDefaults.itemColors(textColor = glass.textPrimary)
    )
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

/**
 * Patch 16: phone landscape (and TV, ~960dp wide) get
 * exactly 5 catalog cards per row. Only genuinely wider
 * tablet grids add columns, holding card width near the
 * phone size instead of shrinking names again.
 */
private fun catalogGridColumns(maxWidth: Dp): Int =
    if (maxWidth <= 1120.dp) {
        5
    } else {
        kotlin.math.floor((maxWidth.value + 10f) / 200f)
            .toInt().coerceIn(6, 8)
    }

/**
 * Patch 21 geometry: the caller sizes each catalog card to
 * (gridHeight - 10dp row gap) / 2, so exactly two full rows
 * fill the grid height with no peek of a third row. The
 * poster fills cardHeight - titleHeight via ContentScale.Crop
 * (centre-cropped, never stretched) and the title sits in a
 * compact bottom block (36dp phone landscape, 44dp taller
 * TV/tablet grids). Edge 50 landscape: grid ~969x289dp ->
 * card ~186x140dp, poster ~186x104dp, title 36dp,
 * 2 rows + 10dp gap = 289dp exactly.
 */
@Composable
private fun PosterCard(
    title: String,
    posterUrl: String,
    rating: String,
    uploadedLabel: String = "",
    isFavorite: Boolean,
    testTag: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    largeCatalog: Boolean = false,
    cardHeight: Dp = 140.dp,
    titleHeight: Dp = 36.dp
) {
    val glass = LocalBeamGlass.current
    if (largeCatalog) {
        // Patch 21 (Rizwan): two full rows of 5. Card fills
        // its 5-across cell width and half the grid height;
        // poster Crop-fills the space above the bottom title
        // (centre crop, no distortion), name at the BOTTOM.
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .testTag(testTag)
                .fillMaxWidth()
                .height(cardHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(glass.searchFill)
                .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(14.dp))
                .tvClickable(shape = RoundedCornerShape(14.dp), focusedScale = 1.03f, onClick = onClick)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight - titleHeight)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                if (posterUrl.isNotBlank()) {
                    val context = LocalContext.current
                    AsyncImage(
                        model = remember(posterUrl) {
                            posterRequest(context, posterUrl, 640, 360)
                        },
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (rating.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "\u2605 $rating",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCD34D),
                            maxLines = 1
                        )
                    }
                }
                if (uploadedLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xB808142C))
                            .border(0.5.dp, glass.linkCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = uploadedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.linkCyan,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .tvClickable(shape = RoundedCornerShape(50), focusedScale = 1.08f, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (isFavorite) glass.liveRed else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            // Name at the bottom: fixed compact block so every
            // card in the row aligns, 2 lines bold (13sp/16sp
            // phone, 14sp/18sp taller grids), full card width.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(titleHeight)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (titleHeight < 44.dp) 13.sp else 14.sp,
                        lineHeight = if (titleHeight < 44.dp) 16.sp else 18.sp
                    ),
                    color = glass.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        }
        return
    }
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
                val context = LocalContext.current
                AsyncImage(
                    model = remember(posterUrl) {
                        posterRequest(context, posterUrl, 384, 576)
                    },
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
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}


/**
 * Patch 24: one sized, cached poster request shared by the
 * card and the prefetcher, so both hit the exact same Coil
 * memory/disk cache entry (no duplicate downloads).
 *
 * Cause of slow Series posters: Movies and Series already
 * shared this card and loader, but Series `cover` URLs are
 * typically full-size provider/TMDB originals while Movie
 * `stream_icon` URLs are smaller. With no explicit decode
 * size, no prefetch and a 100MB disk cache, Series paid
 * full-size download + decode only when scrolled into view.
 * Now: decode capped at card size, dark placeholder (fixed
 * card box, so no layout shift), short crossfade.
 */
private fun posterRequest(
    context: android.content.Context,
    url: String,
    widthPx: Int,
    heightPx: Int
): ImageRequest = ImageRequest.Builder(context)
    .data(url)
    .size(widthPx, heightPx)
    .memoryCacheKey("$url@${widthPx}x$heightPx")
    .diskCacheKey("$url@${widthPx}x$heightPx")
    .placeholder(android.graphics.drawable.ColorDrawable(0xFF0B1220.toInt()))
    .error(android.graphics.drawable.ColorDrawable(0xFF0B1220.toInt()))
    .crossfade(120)
    .build()

/**
 * Patch 24: enqueue posters for the visible rows plus the
 * next ~3 rows ahead of scroll, each URL once per screen
 * visit. Same request/key as PosterCard, so scrolling into
 * a prefetched card is a cache hit, not a new download.
 */
@Composable
private fun PrefetchPosters(
    urls: List<String>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState
) {
    val context = LocalContext.current
    val imageLoader: ImageLoader =
        remember(context) { Coil.imageLoader(context) }
    val enqueued = remember { mutableSetOf<String>() }
    LaunchedEffect(urls, gridState) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 9
        }.collect { lastVisible ->
            val end = (lastVisible + 16).coerceAtMost(urls.size)
            for (i in 0 until end) {
                val url = urls[i]
                if (url.isNotBlank() && enqueued.add(url)) {
                    imageLoader.enqueue(posterRequest(context, url, 640, 360))
                }
            }
        }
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

/**
 * Patch 23: shared Movies/Series detail backdrop.
 * Full-bleed rectangular crop only (rounded panel corners),
 * blurred on API 31+ and dimmed under a canvas gradient so
 * text stays readable. URL changes (poster -> enriched
 * backdrop) crossfade in place - no scale, no circular
 * mask, no expanding artwork.
 */
@Composable
private fun DetailBackdrop(url: String, contentDescription: String) {
    val glass = LocalBeamGlass.current
    if (url.isBlank()) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
    ) {
        Crossfade(
            targetState = url,
            animationSpec = tween(300, easing = FastOutSlowInEasing),
            label = "detailBackdrop"
        ) { model ->
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(18.dp)
                        } else {
                            Modifier
                        }
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            glass.canvas.copy(alpha = 0.96f),
                            glass.canvas.copy(alpha = 0.74f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            glass.canvas.copy(alpha = 0.55f)
                        )
                    )
                )
        )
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
        DetailBackdrop(
            url = vod.backdropUrl.ifBlank { vod.streamIcon },
            contentDescription = vod.name
        )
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

    Box(modifier = modifier.fillMaxSize().glassPanel(cornerRadius = 16.dp, strongBorder = true)) {
        DetailBackdrop(
            url = series.backdropUrl.ifBlank { series.cover },
            contentDescription = series.name
        )
    Row(
        modifier = Modifier.fillMaxSize().padding(12.dp),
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
