package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.ui.SearchFilter
import com.example.ui.SearchResults
import com.example.ui.components.QualityBadge
import com.example.ui.components.glassPanel
import com.example.ui.theme.LocalBeamGlass

@Composable
fun SearchOverlay(
    query: String,
    activeFilter: SearchFilter,
    results: SearchResults,
    recentSearches: List<String>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onCommitRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onSelectLive: (LiveChannelEntity) -> Unit,
    onSelectVod: (VodEntity) -> Unit,
    onSelectSeries: (SeriesEntity) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val glass = LocalBeamGlass.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.canvas.copy(alpha = 0.86f))
            .clickable(onClick = onClose)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .glassPanel(cornerRadius = 20.dp, strongBorder = true)
                .clickable(enabled = false) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Search input header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(glass.searchFill)
                    .border(0.5.dp, glass.borderStrong, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = glass.textPlaceholder
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = glass.textPrimary),
                        cursorBrush = SolidColor(glass.linkCyan),
                        modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                    )
                }
                IconButton(onClick = {
                    if (query.isNotEmpty()) onQueryChange("") else onClose()
                }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = glass.textPrimary)
                }
            }

            // Filter chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SearchFilter.entries) { filter ->
                    val selected = filter == activeFilter
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) glass.accentFill else glass.searchFill)
                            .border(0.5.dp, if (selected) glass.accent else glass.borderSubtle, RoundedCornerShape(50))
                            .clickable { onFilterChange(filter) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else glass.textSecondary
                        )
                    }
                }
            }

            if (query.trim().length < 2) {
                // Recent searches
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Searches", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                        if (recentSearches.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.linkCyan,
                                modifier = Modifier.clickable(onClick = onClearRecent).padding(6.dp)
                            )
                        }
                    }
                    if (recentSearches.isEmpty()) {
                        Text(
                            text = "Type at least 2 characters to search Live TV, Movies, Series, and EPG programmes instantly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { item ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(glass.searchFill)
                                        .border(0.5.dp, glass.borderSubtle, RoundedCornerShape(16.dp))
                                        .clickable { onQueryChange(item) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.History, null, tint = glass.linkCyan, modifier = Modifier.size(16.dp))
                                    Text(item, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (activeFilter == SearchFilter.ALL || activeFilter == SearchFilter.LIVE) {
                        if (results.live.isNotEmpty()) {
                            item {
                                Text("Live TV (${results.live.size})", style = MaterialTheme.typography.titleSmall, color = glass.linkCyan)
                            }
                            items(results.live, key = { "sr_l_${it.streamId}" }) { ch ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(glass.searchFill)
                                        .clickable {
                                            onCommitRecent(query)
                                            onSelectLive(ch)
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.LiveTv, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                                    Text(ch.num.toString(), style = MaterialTheme.typography.bodySmall, color = glass.textNumber, modifier = Modifier.width(36.dp))
                                    Text(ch.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    QualityBadge(ch.qualityTag)
                                }
                            }
                        }
                    }
                    if (activeFilter == SearchFilter.ALL || activeFilter == SearchFilter.MOVIES) {
                        if (results.vod.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Movies (${results.vod.size})", style = MaterialTheme.typography.titleSmall, color = glass.linkCyan)
                            }
                            items(results.vod, key = { "sr_v_${it.streamId}" }) { vod ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(glass.searchFill)
                                        .clickable {
                                            onCommitRecent(query)
                                            onSelectVod(vod)
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Movie, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                                    Text(vod.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (activeFilter == SearchFilter.ALL || activeFilter == SearchFilter.SERIES) {
                        if (results.series.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Series (${results.series.size})", style = MaterialTheme.typography.titleSmall, color = glass.linkCyan)
                            }
                            items(results.series, key = { "sr_s_${it.seriesId}" }) { s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(glass.searchFill)
                                        .clickable {
                                            onCommitRecent(query)
                                            onSelectSeries(s)
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.VideoLibrary, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                                    Text(s.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (activeFilter == SearchFilter.ALL || activeFilter == SearchFilter.EPG) {
                        if (results.epg.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Guide Programmes (${results.epg.size})", style = MaterialTheme.typography.titleSmall, color = glass.linkCyan)
                            }
                            items(results.epg, key = { "sr_e_${it.id}" }) { prog ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(glass.searchFill)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Tv, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prog.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (prog.description.isNotBlank()) {
                                            Text(prog.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
}
