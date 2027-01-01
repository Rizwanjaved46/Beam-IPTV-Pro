package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BeamDao {
    // Categories
    @Query(
        """
        SELECT * FROM categories
        WHERE mediaType = :mediaType
        ORDER BY
            CASE
                WHEN :mediaType = 'LIVE' AND (LOWER(categoryName) LIKE '%cricket%' OR LOWER(categoryName) LIKE '%cric%') THEN 0
                WHEN :mediaType = 'LIVE' AND (
                    LOWER(categoryName) LIKE '%football%' OR LOWER(categoryName) LIKE '%soccer%' OR
                    LOWER(categoryName) LIKE '%epl%' OR LOWER(categoryName) LIKE '%premier league%' OR
                    LOWER(categoryName) LIKE '%la liga%' OR LOWER(categoryName) LIKE '%serie a%' OR
                    LOWER(categoryName) LIKE '%bundesliga%' OR LOWER(categoryName) LIKE '%champions league%' OR
                    LOWER(categoryName) LIKE '%ucl%' OR LOWER(categoryName) LIKE '%fifa%'
                ) THEN 1
                WHEN :mediaType IN ('VOD', 'SERIES') AND LOWER(categoryName) LIKE '%netflix%' THEN 0
                WHEN :mediaType IN ('VOD', 'SERIES') AND (LOWER(categoryName) LIKE '%amazon%' OR LOWER(categoryName) LIKE '%prime%') THEN 1
                ELSE 2
            END ASC,
            sortOrder ASC,
            categoryName ASC
        """
    )
    fun observeCategories(mediaType: String): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE mediaType = :mediaType")
    suspend fun clearCategories(mediaType: String)

    // Live channels
    @Query(
        """
        SELECT * FROM live_channels
        ORDER BY
            CASE
                WHEN LOWER(name) LIKE '%cricket%' OR LOWER(name) LIKE '%cric%' OR
                    categoryId IN (
                        SELECT categoryId FROM categories
                        WHERE mediaType = 'LIVE' AND (LOWER(categoryName) LIKE '%cricket%' OR LOWER(categoryName) LIKE '%cric%')
                    ) THEN 0
                WHEN LOWER(name) LIKE '%football%' OR LOWER(name) LIKE '%soccer%' OR
                    LOWER(name) LIKE '%epl%' OR LOWER(name) LIKE '%premier%' OR
                    LOWER(name) LIKE '%la liga%' OR LOWER(name) LIKE '%serie a%' OR
                    LOWER(name) LIKE '%bundesliga%' OR LOWER(name) LIKE '%champions%' OR
                    LOWER(name) LIKE '%ucl%' OR LOWER(name) LIKE '%fifa%' OR
                    categoryId IN (
                        SELECT categoryId FROM categories
                        WHERE mediaType = 'LIVE' AND (
                            LOWER(categoryName) LIKE '%football%' OR LOWER(categoryName) LIKE '%soccer%' OR
                            LOWER(categoryName) LIKE '%epl%' OR LOWER(categoryName) LIKE '%premier league%' OR
                            LOWER(categoryName) LIKE '%la liga%' OR LOWER(categoryName) LIKE '%serie a%' OR
                            LOWER(categoryName) LIKE '%bundesliga%' OR LOWER(categoryName) LIKE '%champions league%' OR
                            LOWER(categoryName) LIKE '%ucl%' OR LOWER(categoryName) LIKE '%fifa%'
                        )
                    ) THEN 1
                ELSE 2
            END ASC,
            num ASC,
            name ASC
        """
    )
    fun observeAllLiveChannels(): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels WHERE categoryId = :categoryId ORDER BY num ASC, name ASC")
    fun observeLiveChannelsByCategory(categoryId: String): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels WHERE streamId IN (SELECT CAST(contentId AS INTEGER) FROM favorites WHERE mediaType = 'LIVE') ORDER BY num ASC")
    fun observeFavoriteLiveChannels(): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels WHERE name LIKE '%' || :query || '%' ESCAPE '\\' OR CAST(num AS TEXT) LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY num ASC LIMIT 120")
    fun searchLiveChannels(query: String): Flow<List<LiveChannelEntity>>

    @Query("SELECT COUNT(*) FROM live_channels")
    fun observeLiveCount(): Flow<Int>

    @Query("SELECT * FROM live_channels WHERE streamId = :streamId LIMIT 1")
    suspend fun getLiveChannel(streamId: Int): LiveChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveChannels(items: List<LiveChannelEntity>)

    @Query("DELETE FROM live_channels")
    suspend fun clearLiveChannels()

    // VOD
    @Query(
        """
        SELECT * FROM vod_items
        WHERE (:minAdded = 0 OR (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END) >= :minAdded)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'PRIORITY' THEN
                CASE
                    WHEN LOWER(name) LIKE '%netflix%' OR
                        categoryId IN (
                            SELECT categoryId FROM categories
                            WHERE mediaType = 'VOD' AND LOWER(categoryName) LIKE '%netflix%'
                        ) THEN 0
                    WHEN LOWER(name) LIKE '%amazon%' OR LOWER(name) LIKE '%prime%' OR
                        categoryId IN (
                            SELECT categoryId FROM categories
                            WHERE mediaType = 'VOD' AND (LOWER(categoryName) LIKE '%amazon%' OR LOWER(categoryName) LIKE '%prime%')
                        ) THEN 1
                    ELSE 2
                END
            ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END)
            ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN streamId ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeAllVodFiltered(sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE categoryId = :categoryId
          AND (:minAdded = 0 OR (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END) >= :minAdded)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END)
            ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN streamId ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeVodByCategoryFiltered(categoryId: String, sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE streamId IN (SELECT CAST(contentId AS INTEGER) FROM favorites WHERE mediaType = 'VOD')
          AND (:minAdded = 0 OR (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END) >= :minAdded)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN added > 10000000000 THEN added / 1000 ELSE added END)
            ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeFavoriteVodFiltered(sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>>

    @Query("SELECT * FROM vod_items WHERE streamId IN (SELECT CAST(contentId AS INTEGER) FROM favorites WHERE mediaType = 'VOD') ORDER BY added DESC, streamId DESC, name COLLATE NOCASE ASC")
    fun observeFavoriteVod(): Flow<List<VodEntity>>

    @Query("SELECT * FROM vod_items WHERE name LIKE '%' || :query || '%' ESCAPE '\\' OR plot LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY added DESC, name COLLATE NOCASE ASC LIMIT 80")
    fun searchVod(query: String): Flow<List<VodEntity>>

    @Query("SELECT COUNT(*) FROM vod_items")
    fun observeVodCount(): Flow<Int>

    @Query("SELECT * FROM vod_items WHERE streamId = :streamId LIMIT 1")
    suspend fun getVod(streamId: Int): VodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVodItems(items: List<VodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVod(item: VodEntity)

    @Query("DELETE FROM vod_items")
    suspend fun clearVod()

    // Series
    @Query(
        """
        SELECT * FROM series_items
        WHERE (:minModified = 0 OR (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END) >= :minModified)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'PRIORITY' THEN
                CASE
                    WHEN LOWER(name) LIKE '%netflix%' OR
                        categoryId IN (
                            SELECT categoryId FROM categories
                            WHERE mediaType = 'SERIES' AND LOWER(categoryName) LIKE '%netflix%'
                        ) THEN 0
                    WHEN LOWER(name) LIKE '%amazon%' OR LOWER(name) LIKE '%prime%' OR
                        categoryId IN (
                            SELECT categoryId FROM categories
                            WHERE mediaType = 'SERIES' AND (LOWER(categoryName) LIKE '%amazon%' OR LOWER(categoryName) LIKE '%prime%')
                        ) THEN 1
                    ELSE 2
                END
            ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END)
            ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN seriesId ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeAllSeriesFiltered(sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>>

    @Query(
        """
        SELECT * FROM series_items
        WHERE categoryId = :categoryId
          AND (:minModified = 0 OR (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END) >= :minModified)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END)
            ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN seriesId ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeSeriesByCategoryFiltered(categoryId: String, sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>>

    @Query(
        """
        SELECT * FROM series_items
        WHERE seriesId IN (SELECT CAST(contentId AS INTEGER) FROM favorites WHERE mediaType = 'SERIES')
          AND (:minModified = 0 OR (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END) >= :minModified)
        ORDER BY
            CASE WHEN :sortMode = 'DEFAULT' THEN providerOrder ELSE 0 END ASC,
            CASE WHEN :sortMode = 'RATING' THEN CAST(rating AS REAL) ELSE 0 END DESC,
            CASE WHEN :sortMode IN ('LATEST', 'PRIORITY') THEN
                (CASE WHEN lastModified > 10000000000 THEN lastModified / 1000 ELSE lastModified END)
            ELSE 0 END DESC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeFavoriteSeriesFiltered(sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series_items WHERE seriesId IN (SELECT CAST(contentId AS INTEGER) FROM favorites WHERE mediaType = 'SERIES') ORDER BY lastModified DESC, seriesId DESC, name COLLATE NOCASE ASC")
    fun observeFavoriteSeries(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series_items WHERE name LIKE '%' || :query || '%' ESCAPE '\\' OR plot LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY lastModified DESC, name COLLATE NOCASE ASC LIMIT 80")
    fun searchSeries(query: String): Flow<List<SeriesEntity>>

    @Query("SELECT COUNT(*) FROM series_items")
    fun observeSeriesCount(): Flow<Int>

    @Query("SELECT * FROM series_items WHERE seriesId = :seriesId LIMIT 1")
    suspend fun getSeries(seriesId: Int): SeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeriesItems(items: List<SeriesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeries(item: SeriesEntity)

    @Query("DELETE FROM series_items")
    suspend fun clearSeries()

    // Episodes
    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodes(seriesId: Int): Flow<List<EpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(items: List<EpisodeEntity>)

    @Query("DELETE FROM episodes WHERE seriesId = :seriesId")
    suspend fun clearEpisodesForSeries(seriesId: Int)

    // EPG
    @Query("SELECT * FROM epg_programs WHERE (epgChannelId = :epgChannelId OR streamId = :streamId) AND endUtcMs > :nowMs ORDER BY startUtcMs ASC LIMIT 12")
    fun observeUpcomingEpg(epgChannelId: String, streamId: Int, nowMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE endUtcMs > :windowStartMs AND startUtcMs < :windowEndMs ORDER BY startUtcMs ASC")
    fun observeEpgWindow(windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE title LIKE '%' || :query || '%' ESCAPE '\\' OR description LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY startUtcMs ASC LIMIT 60")
    fun searchEpg(query: String): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(items: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE endUtcMs < :cutoffMs")
    suspend fun pruneExpiredEpg(cutoffMs: Long)

    // Watch Progress / Continue Watching
    @Query("SELECT * FROM watch_progress WHERE completed = 0 AND mediaType IN ('VOD', 'EPISODE') ORDER BY updatedAtMs DESC LIMIT 20")
    fun observeContinueWatching(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE mediaType = 'LIVE' ORDER BY updatedAtMs DESC LIMIT 16")
    fun observeRecentLive(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE mediaType = :mediaType AND contentId = :contentId LIMIT 1")
    suspend fun getProgress(mediaType: String, contentId: String): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(item: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE mediaType = :mediaType AND contentId = :contentId")
    suspend fun removeProgress(mediaType: String, contentId: String)

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAtMs DESC")
    fun observeAllFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT COUNT(*) FROM favorites WHERE mediaType = :mediaType")
    fun observeFavoriteCount(mediaType: String): Flow<Int>

    @Query("SELECT contentId FROM favorites WHERE mediaType = :mediaType")
    fun observeFavoriteIds(mediaType: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaType = :mediaType AND contentId = :contentId)")
    suspend fun isFavorite(mediaType: String, contentId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(item: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaType = :mediaType AND contentId = :contentId")
    suspend fun deleteFavorite(mediaType: String, contentId: String)

    @Query("DELETE FROM live_channels")
    suspend fun nukeLive()

    @Query("DELETE FROM vod_items")
    suspend fun nukeVod()

    @Query("DELETE FROM series_items")
    suspend fun nukeSeries()

    @Query("DELETE FROM episodes")
    suspend fun nukeEpisodes()

    @Query("DELETE FROM epg_programs")
    suspend fun nukeEpg()

    @Query("DELETE FROM categories")
    suspend fun nukeCategories()

    @Query("DELETE FROM favorites")
    suspend fun nukeFavorites()

    @Query("DELETE FROM watch_progress")
    suspend fun nukeWatchProgress()

    // --- Sync merge helpers (Batch 1: sync safety) ---

    @Query("SELECT * FROM vod_items WHERE detailLoaded = 1 AND metadataJson != ''")
    suspend fun getEnrichedVodItems(): List<VodEntity>

    @Query("SELECT * FROM series_items WHERE detailLoaded = 1 AND metadataJson != ''")
    suspend fun getEnrichedSeriesItems(): List<SeriesEntity>

    @Query("SELECT streamId FROM vod_items")
    suspend fun getAllVodIds(): List<Int>

    @Query("SELECT seriesId FROM series_items")
    suspend fun getAllSeriesIds(): List<Int>

    @Query("DELETE FROM vod_items WHERE streamId IN (:ids)")
    suspend fun deleteVodByIds(ids: List<Int>)

    @Query("DELETE FROM series_items WHERE seriesId IN (:ids)")
    suspend fun deleteSeriesByIds(ids: List<Int>)

    @Query("DELETE FROM episodes WHERE seriesId NOT IN (SELECT seriesId FROM series_items)")
    suspend fun deleteOrphanEpisodes()

    /** Atomically replace Live categories + channels. */
    @Transaction
    suspend fun replaceLiveCatalog(
        mediaType: String,
        categories: List<CategoryEntity>,
        channels: List<LiveChannelEntity>
    ) {
        clearCategories(mediaType)
        insertCategories(categories)
        clearLiveChannels()
        channels.chunked(500).forEach { insertLiveChannels(it) }
    }

    /** Atomically merge Movies: upsert fetched rows, delete only stale ids. */
    @Transaction
    suspend fun mergeVodCatalog(
        mediaType: String,
        categories: List<CategoryEntity>,
        items: List<VodEntity>,
        staleIds: List<Int>
    ) {
        clearCategories(mediaType)
        insertCategories(categories)
        items.chunked(500).forEach { insertVodItems(it) }
        staleIds.chunked(500).forEach { deleteVodByIds(it) }
    }

    /** Atomically merge Series: upsert fetched rows, delete only stale ids. */
    @Transaction
    suspend fun mergeSeriesCatalog(
        mediaType: String,
        categories: List<CategoryEntity>,
        items: List<SeriesEntity>,
        staleIds: List<Int>
    ) {
        clearCategories(mediaType)
        insertCategories(categories)
        items.chunked(500).forEach { insertSeriesItems(it) }
        staleIds.chunked(500).forEach { deleteSeriesByIds(it) }
        deleteOrphanEpisodes()
    }
}
