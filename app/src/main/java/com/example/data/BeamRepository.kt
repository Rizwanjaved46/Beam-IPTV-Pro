package com.example.data

import com.example.data.local.AccountProfile
import com.example.data.local.BeamDao
import com.example.data.local.CategoryEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.MediaType
import com.example.data.local.SeriesEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VodEntity
import com.example.data.local.WatchProgressEntity
import com.example.data.network.IptvHttp
import com.example.data.network.XtreamApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

data class SyncProgress(
    val isRunning: Boolean = false,
    val stage: String = "",
    val fraction: Float = 0f,
    val error: String? = null,
    val lastMessage: String? = null
)

class BeamRepository(
    private val dao: BeamDao,
    val prefs: UserPreferencesRepository,
    val http: IptvHttp,
    val api: XtreamApi
) {
    private val syncMutex = Mutex()
    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    fun observeCategories(type: MediaType): Flow<List<CategoryEntity>> =
        dao.observeCategories(type.name)

    fun observeAllLive(): Flow<List<LiveChannelEntity>> = dao.observeAllLiveChannels()
    fun observeLiveByCategory(categoryId: String): Flow<List<LiveChannelEntity>> =
        dao.observeLiveChannelsByCategory(categoryId)
    fun observeFavoriteLive(): Flow<List<LiveChannelEntity>> = dao.observeFavoriteLiveChannels()
    fun observeLiveCount(): Flow<Int> = dao.observeLiveCount()

    fun observeAllVod(sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>> =
        dao.observeAllVodFiltered(sortMode, minAdded, limit)
    fun observeVodByCategory(categoryId: String, sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>> =
        dao.observeVodByCategoryFiltered(categoryId, sortMode, minAdded, limit)
    fun observeFavoriteVodFiltered(sortMode: String, minAdded: Long, limit: Int): Flow<List<VodEntity>> =
        dao.observeFavoriteVodFiltered(sortMode, minAdded, limit)
    fun observeFavoriteVod(): Flow<List<VodEntity>> = dao.observeFavoriteVod()
    fun observeVodCount(): Flow<Int> = dao.observeVodCount()

    fun observeAllSeries(sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>> =
        dao.observeAllSeriesFiltered(sortMode, minModified, limit)
    fun observeSeriesByCategory(categoryId: String, sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>> =
        dao.observeSeriesByCategoryFiltered(categoryId, sortMode, minModified, limit)
    fun observeFavoriteSeriesFiltered(sortMode: String, minModified: Long, limit: Int): Flow<List<SeriesEntity>> =
        dao.observeFavoriteSeriesFiltered(sortMode, minModified, limit)
    fun observeFavoriteSeries(): Flow<List<SeriesEntity>> = dao.observeFavoriteSeries()
    fun observeSeriesCount(): Flow<Int> = dao.observeSeriesCount()

    fun observeEpisodes(seriesId: Int): Flow<List<EpisodeEntity>> = dao.observeEpisodes(seriesId)

    fun observeUpcomingEpg(channel: LiveChannelEntity): Flow<List<EpgProgramEntity>> {
        val now = System.currentTimeMillis()
        return dao.observeUpcomingEpg(
            epgChannelId = channel.epgChannelId.ifBlank { channel.streamId.toString() },
            streamId = channel.streamId,
            nowMs = now
        )
    }

    fun observeEpgWindow(windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>> =
        dao.observeEpgWindow(windowStartMs, windowEndMs)

    fun observeContinueWatching(): Flow<List<WatchProgressEntity>> = dao.observeContinueWatching()
    fun observeRecentLive(): Flow<List<WatchProgressEntity>> = dao.observeRecentLive()
    fun observeFavoriteIds(type: MediaType): Flow<List<String>> = dao.observeFavoriteIds(type.name)
    fun observeFavoriteCount(type: MediaType): Flow<Int> = dao.observeFavoriteCount(type.name)

    // Escape LIKE metacharacters so a user typing % or _ searches for those
    // characters literally instead of matching everything (Batch 3, #10).
    // DAO search queries declare ESCAPE '\\' to match.
    private fun escapeLike(query: String): String = query
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    fun searchLive(query: String): Flow<List<LiveChannelEntity>> = dao.searchLiveChannels(escapeLike(query))
    fun searchVod(query: String): Flow<List<VodEntity>> = dao.searchVod(escapeLike(query))
    fun searchSeries(query: String): Flow<List<SeriesEntity>> = dao.searchSeries(escapeLike(query))
    fun searchEpg(query: String): Flow<List<EpgProgramEntity>> = dao.searchEpg(escapeLike(query))

    suspend fun verifyAndSaveAccount(input: AccountProfile): Result<AccountProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = input.serverUrl.trim().trimEnd('/')
                val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true)
                // Scheme-less input: try HTTPS first so credentials are not
                // sent in cleartext when the provider supports TLS. The UI
                // warns that HTTP may be used as a fallback.
                val verified = if (hasScheme) {
                    api.authenticate(input)
                } else {
                    runCatching {
                        api.authenticate(input.copy(serverUrl = "https://$trimmed"))
                    }.getOrElse {
                        api.authenticate(input.copy(serverUrl = "http://$trimmed"))
                    }
                }
                prefs.saveAccount(verified)
                verified
            }
        }

    suspend fun refreshAccountStatusOnly(current: AccountProfile): Result<AccountProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val verified = api.authenticate(current)
                prefs.saveAccount(verified.copy(lastSyncedMs = current.lastSyncedMs))
                verified
            }
        }

    /**
     * Sequential DB sync:
     * Live -> Movies (VOD) -> Series -> Short EPG prune
     * Isolated stages prevent a single failing endpoint from wiping already-synced data.
     */
    suspend fun syncFullDatabase(account: AccountProfile) = withContext(Dispatchers.IO) {
        // Only one sync at a time; extra triggers are ignored.
        if (!syncMutex.tryLock()) return@withContext
        try {
            syncFullDatabaseLocked(account)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun syncFullDatabaseLocked(account: AccountProfile) =
        withContext(Dispatchers.IO) {
        if (!account.isConfigured) {
            _syncProgress.value = SyncProgress(error = "Connect an Xtream Codes account first.")
            return@withContext
        }
        try {
            _syncProgress.value = SyncProgress(true, "Verifying account status...", 0.08f)
            // Strict auth: a failed login aborts sync instead of wiping data.
            val verified = api.authenticate(account)
            prefs.saveAccount(verified)

            _syncProgress.value = SyncProgress(true, "Syncing Live TV categories & channels...", 0.22f)
            // Isolated stage like Movies/Series: a Live failure (or a
            // VOD-only account) must not block the other catalogs.
            val liveResult = runCatching {
                val liveCats = api.fetchCategories(verified, MediaType.LIVE)
                val liveChannels = api.fetchLiveChannels(verified)
                check(liveChannels.isNotEmpty()) {
                    "Server returned no live channels. Keeping existing data."
                }
                check(liveCats.isNotEmpty()) {
                    "Server returned no live categories. Keeping existing data."
                }
                val liveCounts = liveChannels.groupingBy { it.categoryId }.eachCount()
                val liveCatsWithCounts = liveCats.map { it.copy(itemCount = liveCounts[it.categoryId] ?: 0) }
                dao.replaceLiveCatalog(MediaType.LIVE.name, liveCatsWithCounts, liveChannels)
                liveChannels.size
            }

            _syncProgress.value = SyncProgress(true, "Syncing Movies (VOD)...", 0.52f)
            val vodResult = runCatching {
                val vodCats = api.fetchCategories(verified, MediaType.VOD)
                val fetchedVod = api.fetchVodStreams(verified)
                check(fetchedVod.isNotEmpty()) {
                    "Server returned no movies. Keeping existing data."
                }
                check(vodCats.isNotEmpty()) {
                    "Server returned no movie categories. Keeping existing data."
                }
                // Preserve enriched details fetched earlier for surviving ids.
                val enrichedVod = dao.getEnrichedVodItems().associateBy { it.streamId }
                val vodItems = fetchedVod.map { item ->
                    enrichedVod[item.streamId]?.let { old ->
                        item.copy(
                            plot = item.plot.ifBlank { old.plot },
                            cast = item.cast.ifBlank { old.cast },
                            director = item.director.ifBlank { old.director },
                            releaseDate = item.releaseDate.ifBlank { old.releaseDate },
                            duration = item.duration.ifBlank { old.duration },
                            backdropUrl = item.backdropUrl.ifBlank { old.backdropUrl },
                            metadataJson = old.metadataJson,
                            detailLoaded = old.detailLoaded
                        )
                    } ?: item
                }
                val fetchedVodIds = vodItems.mapTo(HashSet()) { it.streamId }
                val staleVodIds = dao.getAllVodIds().filter { it !in fetchedVodIds }
                val vodCounts = vodItems.groupingBy { it.categoryId }.eachCount()
                dao.mergeVodCatalog(
                    MediaType.VOD.name,
                    vodCats.map { it.copy(itemCount = vodCounts[it.categoryId] ?: 0) },
                    vodItems,
                    staleVodIds
                )
                vodItems.size
            }

            _syncProgress.value = SyncProgress(true, "Syncing Series...", 0.78f)
            val seriesResult = runCatching {
                val seriesCats = api.fetchCategories(verified, MediaType.SERIES)
                val fetchedSeries = api.fetchSeries(verified)
                check(fetchedSeries.isNotEmpty()) {
                    "Server returned no series. Keeping existing data."
                }
                check(seriesCats.isNotEmpty()) {
                    "Server returned no series categories. Keeping existing data."
                }
                // Preserve enriched details fetched earlier for surviving ids.
                val enrichedSeries = dao.getEnrichedSeriesItems().associateBy { it.seriesId }
                val seriesItems = fetchedSeries.map { item ->
                    enrichedSeries[item.seriesId]?.let { old ->
                        item.copy(
                            plot = item.plot.ifBlank { old.plot },
                            cast = item.cast.ifBlank { old.cast },
                            director = item.director.ifBlank { old.director },
                            releaseDate = item.releaseDate.ifBlank { old.releaseDate },
                            genre = item.genre.ifBlank { old.genre },
                            backdropUrl = item.backdropUrl.ifBlank { old.backdropUrl },
                            metadataJson = old.metadataJson,
                            detailLoaded = old.detailLoaded
                        )
                    } ?: item
                }
                val fetchedSeriesIds = seriesItems.mapTo(HashSet()) { it.seriesId }
                val staleSeriesIds = dao.getAllSeriesIds().filter { it !in fetchedSeriesIds }
                val seriesCounts = seriesItems.groupingBy { it.categoryId }.eachCount()
                dao.mergeSeriesCatalog(
                    MediaType.SERIES.name,
                    seriesCats.map { it.copy(itemCount = seriesCounts[it.categoryId] ?: 0) },
                    seriesItems,
                    staleSeriesIds
                )
                seriesItems.size
            }

            _syncProgress.value = SyncProgress(true, "Refreshing EPG cache...", 0.92f)
            val cutoff = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
            dao.pruneExpiredEpg(cutoff)

            val now = System.currentTimeMillis()
            prefs.updateLastSynced(now)
            val summary = buildString {
                liveResult.onSuccess { append("Synced $it Live") }
                    .onFailure { append("Live failed (kept existing)") }
                vodResult.onSuccess { append(" · $it Movies") }
                    .onFailure { append(" · Movies failed (kept existing)") }
                seriesResult.onSuccess { append(" · $it Series") }
                    .onFailure { append(" · Series failed (kept existing)") }
            }
            _syncProgress.value = SyncProgress(
                isRunning = false,
                stage = "Sync complete",
                fraction = 1f,
                lastMessage = summary
            )
        } catch (e: Exception) {
            _syncProgress.value = SyncProgress(
                isRunning = false,
                error = friendlyError(e)
            )
        }
    }

    /** Scrub credentials/URLs out of errors before they reach the UI. */
    private fun friendlyError(e: Exception): String {
        val raw = e.message ?: return "Unable to sync catalog. Check server URL & network."
        return raw
            .replace(Regex("https?://\\S+"), "server")
            .replace(Regex("(?i)(password|username)=[^&\\s]+"), "$1=***")
            .take(160)
    }

    suspend fun refreshShortEpgForChannel(account: AccountProfile, channel: LiveChannelEntity) =
        withContext(Dispatchers.IO) {
            if (!account.isConfigured) return@withContext
            runCatching {
                val programs = api.fetchShortEpg(account, channel, limit = 16)
                if (programs.isNotEmpty()) {
                    dao.insertEpgPrograms(programs)
                }
            }
        }

    suspend fun ensureVodDetails(account: AccountProfile, vod: VodEntity): VodEntity =
        withContext(Dispatchers.IO) {
            if ((vod.detailLoaded && vod.metadataJson.isNotBlank()) || !account.isConfigured) return@withContext vod
            runCatching {
                val enriched = api.fetchVodInfo(account, vod)
                dao.upsertVod(enriched)
                enriched
            }.getOrDefault(vod)
        }

    suspend fun ensureSeriesDetails(account: AccountProfile, series: SeriesEntity): SeriesEntity =
        withContext(Dispatchers.IO) {
            if ((series.detailLoaded && series.metadataJson.isNotBlank()) || !account.isConfigured) return@withContext series
            runCatching {
                val (enriched, episodes) = api.fetchSeriesInfo(account, series)
                dao.upsertSeries(enriched)
                if (episodes.isNotEmpty()) {
                    dao.clearEpisodesForSeries(series.seriesId)
                    dao.insertEpisodes(episodes)
                }
                enriched
            }.getOrDefault(series)
        }

    suspend fun toggleFavorite(type: MediaType, contentId: String, title: String, posterUrl: String) =
        withContext(Dispatchers.IO) {
            if (dao.isFavorite(type.name, contentId)) {
                dao.deleteFavorite(type.name, contentId)
            } else {
                dao.insertFavorite(
                    FavoriteEntity(
                        mediaType = type.name,
                        contentId = contentId,
                        title = title,
                        posterUrl = posterUrl
                    )
                )
            }
        }

    suspend fun recordWatchProgress(
        type: MediaType,
        contentId: String,
        title: String,
        subtitle: String = "",
        posterUrl: String = "",
        containerExtension: String = "mp4",
        seriesId: Int? = null,
        positionMs: Long,
        durationMs: Long
    ) = withContext(Dispatchers.IO) {
        val completed = type != MediaType.LIVE &&
            durationMs > 30_000L &&
            positionMs.toFloat() / durationMs.toFloat() >= 0.92f
        dao.upsertProgress(
            WatchProgressEntity(
                mediaType = type.name,
                contentId = contentId,
                seriesId = seriesId,
                title = title,
                subtitle = subtitle,
                posterUrl = posterUrl,
                containerExtension = containerExtension,
                positionMs = if (completed) durationMs else positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                updatedAtMs = System.currentTimeMillis(),
                completed = completed
            )
        )
    }

    suspend fun clearContinueWatchingItem(type: String, contentId: String) =
        withContext(Dispatchers.IO) {
            dao.removeProgress(type, contentId)
        }

    suspend fun getSavedPosition(type: MediaType, contentId: String): Long =
        withContext(Dispatchers.IO) {
            val saved = dao.getProgress(type.name, contentId)
            if (saved != null && !saved.completed) saved.positionMs else 0L
        }

    suspend fun clearAllCache() = withContext(Dispatchers.IO) {
        dao.nukeLive()
        dao.nukeVod()
        dao.nukeSeries()
        dao.nukeEpisodes()
        dao.nukeEpg()
        dao.nukeCategories()
        // Logout must not leak the previous account's favorites/history.
        dao.nukeFavorites()
        dao.nukeWatchProgress()
    }
}
