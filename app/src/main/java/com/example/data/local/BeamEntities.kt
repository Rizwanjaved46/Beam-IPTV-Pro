package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MediaType {
    LIVE,
    VOD,
    SERIES,
    EPISODE
}

@Entity(
    tableName = "categories",
    primaryKeys = ["mediaType", "categoryId"]
)
data class CategoryEntity(
    val mediaType: String, // LIVE, VOD, SERIES
    val categoryId: String,
    val categoryName: String,
    val itemCount: Int = 0,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "live_channels",
    indices = [
        Index("categoryId"),
        Index("epgChannelId"),
        Index("name")
    ]
)
data class LiveChannelEntity(
    @PrimaryKey val streamId: Int,
    val num: Int,
    val name: String,
    val streamIcon: String = "",
    val epgChannelId: String = "",
    val categoryId: String = "",
    val qualityTag: String = "", // 4K, FHD, HD, SD
    val tvArchive: Int = 0,
    val tvArchiveDuration: Int = 0
)

@Entity(
    tableName = "vod_items",
    indices = [Index("categoryId"), Index("name")]
)
data class VodEntity(
    @PrimaryKey val streamId: Int,
    val name: String,
    val streamIcon: String = "",
    val categoryId: String = "",
    val rating: String = "",
    val containerExtension: String = "mp4",
    val added: Long = 0L,
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val releaseDate: String = "",
    val duration: String = "",
    val backdropUrl: String = "",
    val metadataJson: String = "",
    val detailLoaded: Boolean = false,
    // Patch 14: provider fetch order for Default sort.
    val providerOrder: Int = 0
)

@Entity(
    tableName = "series_items",
    indices = [Index("categoryId"), Index("name")]
)
data class SeriesEntity(
    @PrimaryKey val seriesId: Int,
    val name: String,
    val cover: String = "",
    val categoryId: String = "",
    val rating: String = "",
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val releaseDate: String = "",
    val genre: String = "",
    val backdropUrl: String = "",
    val lastModified: Long = 0L,
    val metadataJson: String = "",
    val detailLoaded: Boolean = false,
    val providerOrder: Int = 0
)

@Entity(
    tableName = "episodes",
    indices = [Index("seriesId")]
)
data class EpisodeEntity(
    @PrimaryKey val episodeId: String,
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val containerExtension: String = "mp4",
    val plot: String = "",
    val duration: String = "",
    val stillUrl: String = "",
    val metadataJson: String = ""
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index("epgChannelId"),
        Index("startUtcMs"),
        Index("endUtcMs")
    ]
)
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val epgChannelId: String,
    val streamId: Int = 0,
    val title: String,
    val description: String = "",
    val startUtcMs: Long,
    val endUtcMs: Long,
    val hasArchive: Boolean = false
)

@Entity(
    tableName = "watch_progress",
    primaryKeys = ["mediaType", "contentId"]
)
data class WatchProgressEntity(
    val mediaType: String, // LIVE, VOD, EPISODE
    val contentId: String,
    val seriesId: Int? = null,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val containerExtension: String = "mp4",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val completed: Boolean = false
)

@Entity(
    tableName = "favorites",
    primaryKeys = ["mediaType", "contentId"]
)
data class FavoriteEntity(
    val mediaType: String, // LIVE, VOD, SERIES
    val contentId: String,
    val title: String,
    val posterUrl: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)
