package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.SyncProgress
import com.example.data.local.AccentSwatch
import com.example.data.local.GlassTheme
import com.example.data.local.AccountProfile
import com.example.data.local.BeamPreferences
import com.example.data.local.BufferProfile
import com.example.data.local.CategoryEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.LiveStreamFormat
import com.example.data.local.MediaType
import com.example.data.local.SeriesEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserAgentPreset
import com.example.data.local.VodEntity
import com.example.data.local.WatchProgressEntity
import com.example.data.network.XtreamApi
import com.example.player.PlaybackRequest
import com.example.player.PlayerUiState
import com.example.ui.components.BeamTab
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val CATEGORY_ALL = "__ALL__"
const val CATEGORY_FAVORITES = "__FAV__"

// Batch 3 (#9): catalog page size / hard cap for the growing-LIMIT grid query.
const val CATALOG_PAGE_SIZE = 600
const val CATALOG_MAX_LIMIT = 12_000

private data class CatalogQuery(
    val categoryId: String,
    val sort: CatalogSortMode,
    val minEpoch: Long,
    val limit: Int
)

enum class LiveViewMode {
    GRID,
    SPLIT
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    MOVIES("Movies"),
    SERIES("Series"),
    EPG("Guide")
}

enum class CatalogSortMode(val label: String) {
    // Patch 14: provider's own order, exactly as fetched.
    DEFAULT("Default"),
    LATEST("Latest"),
    PRIORITY("Priority"),
    RATING("Top Rated"),
    TITLE("A–Z")
}

enum class UploadDateFilter(val label: String) {
    ALL_DATES("All Dates"),
    LAST_24H("24h"),
    LAST_7D("7 Days"),
    LAST_30D("30 Days"),
    THIS_YEAR("This Year");

    fun minEpochSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val nowSec = nowMs / 1000L
        return when (this) {
            ALL_DATES -> 0L
            LAST_24H -> nowSec - 86_400L
            LAST_7D -> nowSec - 7L * 86_400L
            LAST_30D -> nowSec - 30L * 86_400L
            // Batch 4 (#18): "This Year" means Jan 1 of the current
            // calendar year (local time), not a rolling 365 days.
            // Calendar instead of java.time: minSdk is 24.
            THIS_YEAR -> {
                val cal = java.util.Calendar.getInstance()
                cal.timeInMillis = nowMs
                cal.set(java.util.Calendar.MONTH, java.util.Calendar.JANUARY)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                cal.set(java.util.Calendar.MINUTE, 0)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                cal.timeInMillis / 1000L
            }
        }
    }
}

data class SearchResults(
    val query: String = "",
    val live: List<LiveChannelEntity> = emptyList(),
    val vod: List<VodEntity> = emptyList(),
    val series: List<SeriesEntity> = emptyList(),
    val epg: List<EpgProgramEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class BeamViewModel(private val container: AppContainer) : ViewModel() {
    val repo = container.repository
    val player = container.playerController

    val preferences: StateFlow<BeamPreferences> = repo.prefs.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BeamPreferences())

    val syncProgress: StateFlow<SyncProgress> = repo.syncProgress
    val playerState: StateFlow<PlayerUiState> = player.state

    // Navigation state
    // Patch 19: cold launch / fresh login lands on Home, not
    // Live TV. In-session tab choice is untouched (selectTab).
    private val _selectedTab = MutableStateFlow(BeamTab.HOME)
    val selectedTab: StateFlow<BeamTab> = _selectedTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _railExpanded = MutableStateFlow(true)
    val railExpanded: StateFlow<Boolean> = _railExpanded.asStateFlow()

    private val _showSearchOverlay = MutableStateFlow(false)
    val showSearchOverlay: StateFlow<Boolean> = _showSearchOverlay.asStateFlow()

    private val _showAccountModal = MutableStateFlow(false)
    val showAccountModal: StateFlow<Boolean> = _showAccountModal.asStateFlow()

    private val _isFullscreenPlayer = MutableStateFlow(false)
    val isFullscreenPlayer: StateFlow<Boolean> = _isFullscreenPlayer.asStateFlow()

    // Live TV state — starts in Grid with full-width nav rail & pinned categories
    private val _liveViewMode = MutableStateFlow(LiveViewMode.GRID)
    val liveViewMode: StateFlow<LiveViewMode> = _liveViewMode.asStateFlow()

    private val _selectedLiveCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedLiveCategory: StateFlow<String> = _selectedLiveCategory.asStateFlow()

    private val _liveCategorySearch = MutableStateFlow("")
    val liveCategorySearch: StateFlow<String> = _liveCategorySearch.asStateFlow()

    private val _selectedLiveChannel = MutableStateFlow<LiveChannelEntity?>(null)
    val selectedLiveChannel: StateFlow<LiveChannelEntity?> = _selectedLiveChannel.asStateFlow()

    // VOD & Series selection/detail state
    private val _selectedVodCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedVodCategory: StateFlow<String> = _selectedVodCategory.asStateFlow()

    private val _selectedSeriesCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedSeriesCategory: StateFlow<String> = _selectedSeriesCategory.asStateFlow()

    private val _vodSortMode = MutableStateFlow(CatalogSortMode.DEFAULT)
    val vodSortMode: StateFlow<CatalogSortMode> = _vodSortMode.asStateFlow()

    private val _vodDateFilter = MutableStateFlow(UploadDateFilter.ALL_DATES)
    val vodDateFilter: StateFlow<UploadDateFilter> = _vodDateFilter.asStateFlow()

    private val _seriesSortMode = MutableStateFlow(CatalogSortMode.DEFAULT)
    val seriesSortMode: StateFlow<CatalogSortMode> = _seriesSortMode.asStateFlow()

    private val _seriesDateFilter = MutableStateFlow(UploadDateFilter.ALL_DATES)
    val seriesDateFilter: StateFlow<UploadDateFilter> = _seriesDateFilter.asStateFlow()

    // Batch 3 (#9): catalog grids load in pages instead of a silent LIMIT 600
    // truncation (or an unbounded full-table list). The limit grows as the
    // user scrolls near the end and resets when category/sort/filter changes.
    private val _vodLimit = MutableStateFlow(CATALOG_PAGE_SIZE)
    private val _seriesLimit = MutableStateFlow(CATALOG_PAGE_SIZE)

    fun loadMoreVod() {
        _vodLimit.value = (_vodLimit.value + CATALOG_PAGE_SIZE).coerceAtMost(CATALOG_MAX_LIMIT)
    }

    fun loadMoreSeries() {
        _seriesLimit.value = (_seriesLimit.value + CATALOG_PAGE_SIZE).coerceAtMost(CATALOG_MAX_LIMIT)
    }

    private val _activeVodDetail = MutableStateFlow<VodEntity?>(null)
    val activeVodDetail: StateFlow<VodEntity?> = _activeVodDetail.asStateFlow()

    private val _activeSeriesDetail = MutableStateFlow<SeriesEntity?>(null)
    val activeSeriesDetail: StateFlow<SeriesEntity?> = _activeSeriesDetail.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    private val _accountFeedback = MutableStateFlow<String?>(null)
    val accountFeedback: StateFlow<String?> = _accountFeedback.asStateFlow()

    private val _accountSaving = MutableStateFlow(false)
    val accountSaving: StateFlow<Boolean> = _accountSaving.asStateFlow()

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    private val _loginSyncActive = MutableStateFlow(false)
    val loginSyncActive: StateFlow<Boolean> = _loginSyncActive.asStateFlow()

    private val _loginSyncCompleted = MutableStateFlow(false)
    val loginSyncCompleted: StateFlow<Boolean> = _loginSyncCompleted.asStateFlow()

    private val _updateCheckState = MutableStateFlow<com.example.data.network.UpdateCheckResult>(
        com.example.data.network.UpdateCheckResult.Idle
    )
    val updateCheckState: StateFlow<com.example.data.network.UpdateCheckResult> = _updateCheckState.asStateFlow()

    private val _pendingUpdateDialog = MutableStateFlow<com.example.data.network.UpdateCheckResult.UpdateAvailable?>(null)
    val pendingUpdateDialog: StateFlow<com.example.data.network.UpdateCheckResult.UpdateAvailable?> = _pendingUpdateDialog.asStateFlow()

    private var startupUpdateChecked = false

    // Counts & catalogs
    val liveCount: StateFlow<Int> = repo.observeLiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val vodCount: StateFlow<Int> = repo.observeVodCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val seriesCount: StateFlow<Int> = repo.observeSeriesCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val favLiveCount: StateFlow<Int> = repo.observeFavoriteCount(MediaType.LIVE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val favVodCount: StateFlow<Int> = repo.observeFavoriteCount(MediaType.VOD)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val favSeriesCount: StateFlow<Int> = repo.observeFavoriteCount(MediaType.SERIES)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val liveCategories: StateFlow<List<CategoryEntity>> = repo.observeCategories(MediaType.LIVE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vodCategories: StateFlow<List<CategoryEntity>> = repo.observeCategories(MediaType.VOD)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val seriesCategories: StateFlow<List<CategoryEntity>> = repo.observeCategories(MediaType.SERIES)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredLiveChannels: StateFlow<List<LiveChannelEntity>> = _selectedLiveCategory
        .flatMapLatest { catId ->
            when (catId) {
                CATEGORY_ALL -> repo.observeAllLive()
                CATEGORY_FAVORITES -> repo.observeFavoriteLive()
                else -> repo.observeLiveByCategory(catId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveChannels: StateFlow<List<LiveChannelEntity>> = repo.observeAllLive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredVodItems: StateFlow<List<VodEntity>> = combine(
        _selectedVodCategory,
        _vodSortMode,
        _vodDateFilter,
        _vodLimit
    ) { catId, sort, dateFilter, limit ->
        CatalogQuery(catId, sort, dateFilter.minEpochSeconds(), limit)
    }.flatMapLatest { q ->
        when (q.categoryId) {
            CATEGORY_ALL -> repo.observeAllVod(q.sort.name, q.minEpoch, q.limit)
            CATEGORY_FAVORITES -> repo.observeFavoriteVodFiltered(q.sort.name, q.minEpoch, q.limit)
            else -> repo.observeVodByCategory(q.categoryId, q.sort.name, q.minEpoch, q.limit)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSeriesItems: StateFlow<List<SeriesEntity>> = combine(
        _selectedSeriesCategory,
        _seriesSortMode,
        _seriesDateFilter,
        _seriesLimit
    ) { catId, sort, dateFilter, limit ->
        CatalogQuery(catId, sort, dateFilter.minEpochSeconds(), limit)
    }.flatMapLatest { q ->
        when (q.categoryId) {
            CATEGORY_ALL -> repo.observeAllSeries(q.sort.name, q.minEpoch, q.limit)
            CATEGORY_FAVORITES -> repo.observeFavoriteSeriesFiltered(q.sort.name, q.minEpoch, q.limit)
            else -> repo.observeSeriesByCategory(q.categoryId, q.sort.name, q.minEpoch, q.limit)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteLiveItems: StateFlow<List<LiveChannelEntity>> = repo.observeFavoriteLive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteVodItems: StateFlow<List<VodEntity>> = repo.observeFavoriteVod()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteSeriesItems: StateFlow<List<SeriesEntity>> = repo.observeFavoriteSeries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteLiveIds: StateFlow<Set<String>> = repo.observeFavoriteIds(MediaType.LIVE)
        .flatMapLatest { flowOf(it.toSet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val favoriteVodIds: StateFlow<Set<String>> = repo.observeFavoriteIds(MediaType.VOD)
        .flatMapLatest { flowOf(it.toSet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val favoriteSeriesIds: StateFlow<Set<String>> = repo.observeFavoriteIds(MediaType.SERIES)
        .flatMapLatest { flowOf(it.toSet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val continueWatching: StateFlow<List<WatchProgressEntity>> = repo.observeContinueWatching()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentLive: StateFlow<List<WatchProgressEntity>> = repo.observeRecentLive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeChannelEpg: StateFlow<List<EpgProgramEntity>> = _selectedLiveChannel
        .flatMapLatest { ch ->
            if (ch == null) flowOf(emptyList()) else repo.observeUpcomingEpg(ch)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Batch 4 (#22): epgWindowPrograms removed -- it was collected
    // nowhere (verified across all screens); the guide UI uses
    // activeChannelEpg / search instead. DAO+repository queries kept
    // for a future guide grid.

    val activeSeriesEpisodes: StateFlow<List<EpisodeEntity>> = _activeSeriesDetail
        .flatMapLatest { s ->
            if (s == null) flowOf(emptyList()) else repo.observeEpisodes(s.seriesId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchResults: StateFlow<SearchResults> = _searchQuery
        .debounce(180)
        .flatMapLatest { q ->
            val clean = q.trim()
            if (clean.length < 2) {
                flowOf(SearchResults())
            } else {
                combine(
                    repo.searchLive(clean),
                    repo.searchVod(clean),
                    repo.searchSeries(clean),
                    repo.searchEpg(clean)
                ) { live, vod, series, epg ->
                    SearchResults(clean, live, vod, series, epg)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    init {
        player.onProgressCheckpoint = { req, pos, dur ->
            viewModelScope.launch {
                repo.recordWatchProgress(
                    type = req.mediaType,
                    contentId = req.contentId,
                    title = req.title,
                    subtitle = req.subtitle,
                    posterUrl = req.posterUrl,
                    containerExtension = req.containerExtension,
                    seriesId = req.seriesId,
                    positionMs = pos,
                    durationMs = dur
                )
            }
        }

        // Encrypt any legacy plaintext credentials stored before Keystore upgrade
        viewModelScope.launch {
            runCatching { repo.prefs.migrateLegacyPlaintextCredentialsIfNeeded() }
        }

        // Sync runtime networking + player config with persisted preferences
        viewModelScope.launch {
            repo.prefs.preferences.collect { prefs ->
                repo.http.currentUserAgent = prefs.userAgentPreset.headerValue
                player.applyConfig(prefs.bufferProfile)
                if (!_prefsLoaded.value) {
                    _prefsLoaded.value = true
                }
                if (!startupUpdateChecked && prefs.autoCheckUpdates && prefs.githubRepo.isNotBlank()) {
                    startupUpdateChecked = true
                    checkForUpdates(manual = false)
                }
            }
        }

        // Auto-select first live channel if DB is populated
        viewModelScope.launch {
            allLiveChannels.collect { channels ->
                if (_selectedLiveChannel.value == null && channels.isNotEmpty()) {
                    _selectedLiveChannel.value = channels.first()
                }
            }
        }

        // Check 7-day auto-refresh on startup if account configured
        viewModelScope.launch {
            // Wait for DataStore's first real emission; preferences.value is
            // still the empty default during init.
            val prefs = repo.prefs.preferences.first()
            val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
            if (prefs.account.isConfigured && prefs.autoRefresh7Days &&
                System.currentTimeMillis() - prefs.account.lastSyncedMs > sevenDaysMs
            ) {
                repo.syncFullDatabase(prefs.account)
            }
        }
    }

    // Navigation handlers
    fun selectTab(tab: BeamTab) {
        if (tab != BeamTab.LIVE_TV && !_isFullscreenPlayer.value) {
            player.stopAndClear()
        }
        _selectedTab.value = tab
        _showSettings.value = false
        _activeVodDetail.value = null
        _activeSeriesDetail.value = null
    }

    fun openSettings() {
        player.stopAndClear()
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun toggleRailExpanded() {
        _railExpanded.value = !_railExpanded.value
    }

    fun openSearch() {
        _showSearchOverlay.value = true
    }

    fun closeSearch() {
        _showSearchOverlay.value = false
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    fun commitRecentSearch(query: String) {
        viewModelScope.launch { repo.prefs.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { repo.prefs.clearRecentSearches() }
    }

    fun openAccountModal() {
        _accountFeedback.value = null
        _showAccountModal.value = true
    }

    fun closeAccountModal() {
        _showAccountModal.value = false
        _accountFeedback.value = null
    }

    // Account & Sync
    fun saveAndRefreshAccount(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
        userAgent: UserAgentPreset
    ) {
        val cleanProfile = profileName.trim()
        val cleanServer = serverUrl.trim().trimEnd('/')
        val cleanUser = username.trim()
        val typedPass = password.trim()
        val existing = preferences.value.account
        // Blank password in the edit modal means "keep the saved password",
        // but only when server + username are unchanged.
        val sameIdentity = existing.isConfigured &&
            existing.serverUrl.trimEnd('/').equals(cleanServer, ignoreCase = true) &&
            existing.username == cleanUser
        val cleanPass = typedPass.ifBlank { if (sameIdentity) existing.password else "" }
        if (cleanServer.isBlank() || cleanUser.isBlank() || cleanPass.isBlank()) {
            _accountFeedback.value = if (typedPass.isBlank() && existing.isConfigured && !sameIdentity) {
                "Enter your password to change the server or username."
            } else {
                "Please enter server URL, username, and password."
            }
            return
        }
        val credentialsChanged = !existing.isConfigured ||
            !existing.serverUrl.trimEnd('/').equals(cleanServer, ignoreCase = true) ||
            existing.username != cleanUser ||
            existing.password != cleanPass

        viewModelScope.launch {
            repo.prefs.setUserAgentPreset(userAgent)
            repo.http.currentUserAgent = userAgent.headerValue

            if (!credentialsChanged) {
                // Keep username, password, and server address untouched — just save profile name & UA
                repo.prefs.updateProfileName(cleanProfile)
                _accountFeedback.value = null
                _showAccountModal.value = false
                return@launch
            }

            _accountSaving.value = true
            _accountFeedback.value = null
            val input = AccountProfile(
                profileName = cleanProfile,
                serverUrl = cleanServer,
                username = cleanUser,
                password = cleanPass
            )
            val result = repo.verifyAndSaveAccount(input)
            result.onSuccess { verified ->
                _accountFeedback.value = "Connected! Syncing catalog..."
                _accountSaving.value = false
                _showAccountModal.value = false
                repo.syncFullDatabase(verified)
            }.onFailure { err ->
                _accountSaving.value = false
                _accountFeedback.value = scrubError(err.message) ?: "Unable to connect to IPTV server."
            }
        }
    }

    fun triggerFullSync() {
        val acc = preferences.value.account
        if (!acc.isConfigured) {
            openAccountModal()
            return
        }
        viewModelScope.launch { repo.syncFullDatabase(acc) }
    }

    fun refreshEpgOnly(channel: LiveChannelEntity) {
        val acc = preferences.value.account
        if (!acc.isConfigured) return
        viewModelScope.launch { repo.refreshShortEpgForChannel(acc, channel) }
    }

    fun loginAndSync(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
        userAgent: UserAgentPreset
    ) {
        val cleanProfile = profileName.trim()
        val cleanServer = serverUrl.trim().trimEnd('/')
        val cleanUser = username.trim()
        val existing = preferences.value.account
        val sameIdentity = existing.isConfigured &&
            existing.serverUrl.trimEnd('/').equals(cleanServer, ignoreCase = true) &&
            existing.username == cleanUser
        val cleanPass = password.trim().ifBlank { if (sameIdentity) existing.password else "" }
        if (cleanServer.isBlank() || cleanUser.isBlank() || cleanPass.isBlank()) {
            _accountFeedback.value = "Please enter server URL, username, and password."
            return
        }

        viewModelScope.launch {
            repo.prefs.setUserAgentPreset(userAgent)
            repo.http.currentUserAgent = userAgent.headerValue

            _accountSaving.value = true
            _accountFeedback.value = null
            _loginSyncActive.value = true
            _loginSyncCompleted.value = false

            val input = AccountProfile(
                profileName = cleanProfile,
                serverUrl = cleanServer,
                username = cleanUser,
                password = cleanPass
            )
            val result = repo.verifyAndSaveAccount(input)
            result.onSuccess { verified ->
                _accountSaving.value = false
                repo.syncFullDatabase(verified)
                if (repo.syncProgress.value.error.isNullOrBlank()) {
                    _loginSyncCompleted.value = true
                    _selectedTab.value = BeamTab.HOME
                    _showSettings.value = false
                    kotlinx.coroutines.delay(900L)
                    _loginSyncActive.value = false
                    _loginSyncCompleted.value = false
                }
            }.onFailure { err ->
                _accountSaving.value = false
                _loginSyncActive.value = false
                _accountFeedback.value = scrubError(err.message) ?: "Unable to connect to IPTV server."
            }
        }
    }

    fun retryLoginSync() {
        val acc = preferences.value.account
        if (!acc.isConfigured) {
            _loginSyncActive.value = false
            return
        }
        viewModelScope.launch {
            _loginSyncActive.value = true
            _loginSyncCompleted.value = false
            repo.syncFullDatabase(acc)
            if (repo.syncProgress.value.error.isNullOrBlank()) {
                _loginSyncCompleted.value = true
                _selectedTab.value = BeamTab.HOME
                _showSettings.value = false
                kotlinx.coroutines.delay(900L)
                _loginSyncActive.value = false
                _loginSyncCompleted.value = false
            }
        }
    }

    fun dismissLoginSyncToHome() {
        _selectedTab.value = BeamTab.HOME
        _showSettings.value = false
        _loginSyncActive.value = false
        _loginSyncCompleted.value = false
    }

    /** Remove URLs/credentials from server errors before showing them. */
    private fun scrubError(raw: String?): String? = raw
        ?.replace(Regex("https?://\\S+"), "server")
        ?.replace(Regex("(?i)(password|username)=[^&\\s]+"), "$1=***")
        ?.take(160)

    fun logoutAccount() {
        viewModelScope.launch {
            player.stopAndClear()
            repo.clearAllCache()
            repo.prefs.clearAccount()
            _selectedLiveChannel.value = null
            _selectedTab.value = BeamTab.HOME
            _showSettings.value = false
            _showAccountModal.value = false
            _loginSyncActive.value = false
            _loginSyncCompleted.value = false
            _accountFeedback.value = null
        }
    }

    // Live TV actions
    fun setLiveViewMode(mode: LiveViewMode) {
        _liveViewMode.value = mode
        if (mode == LiveViewMode.GRID) {
            // Stop preview playback immediately so audio stops and max_connections: 1 is released
            player.stopAndClear()
            // Returning to Grid restores full-width nav bar and pinned categories sidebar
            _railExpanded.value = true
            viewModelScope.launch { repo.prefs.setCategoriesPinned(true) }
        } else {
            // Entering Split View shrinks nav bar to icons and collapses categories to dropdown pill
            _railExpanded.value = false
            viewModelScope.launch { repo.prefs.setCategoriesPinned(false) }
        }
    }

    fun selectLiveCategory(categoryId: String) {
        _selectedLiveCategory.value = categoryId
    }

    fun updateLiveCategorySearch(query: String) {
        _liveCategorySearch.value = query
    }

    fun toggleCategoriesPinned() {
        viewModelScope.launch {
            repo.prefs.setCategoriesPinned(!preferences.value.categoriesPinned)
        }
    }

    fun setCategoriesPinned(pinned: Boolean) {
        viewModelScope.launch {
            repo.prefs.setCategoriesPinned(pinned)
        }
    }

    fun selectAndPreviewChannel(channel: LiveChannelEntity, openFullscreen: Boolean = false) {
        _selectedLiveChannel.value = channel
        _liveViewMode.value = LiveViewMode.SPLIT
        // Smoothly shrink nav bar to icons and collapse categories into dropdown pill when opening a channel
        _railExpanded.value = false
        viewModelScope.launch { repo.prefs.setCategoriesPinned(false) }
        val account = preferences.value.account
        if (account.isConfigured) {
            val tsUrl = XtreamApi.buildLiveUrl(account, channel.streamId, LiveStreamFormat.TS.extension)
            val shortTsUrl = XtreamApi.buildShortLiveTsUrl(account, channel.streamId)
            val legacyShortUrl = XtreamApi.buildLegacyLiveUrl(account, channel.streamId)
            player.play(
                PlaybackRequest(
                    url = tsUrl,
                    fallbackUrls = listOf(shortTsUrl, legacyShortUrl),
                    title = channel.name,
                    subtitle = "Live TV · Ch ${channel.num}",
                    mediaType = MediaType.LIVE,
                    contentId = channel.streamId.toString(),
                    posterUrl = channel.streamIcon,
                    containerExtension = LiveStreamFormat.TS.extension,
                    qualityTag = channel.qualityTag
                )
            )
            viewModelScope.launch {
                repo.refreshShortEpgForChannel(account, channel)
            }
        }
        if (openFullscreen) {
            _isFullscreenPlayer.value = true
        }
    }

    fun playCatchUpProgram(channel: LiveChannelEntity, program: EpgProgramEntity) {
        val account = preferences.value.account
        if (!account.isConfigured) {
            openAccountModal()
            return
        }
        val durationMins = ((program.endUtcMs - program.startUtcMs) / 60_000L).toInt().coerceAtLeast(1)
        val url = XtreamApi.buildCatchupUrl(
            account = account,
            streamId = channel.streamId,
            startUtcMs = program.startUtcMs,
            durationMins = durationMins,
            ext = "ts"
        )
        _selectedLiveChannel.value = channel
        player.play(
            PlaybackRequest(
                url = url,
                title = program.title,
                subtitle = "Catch-Up · ${channel.name}",
                mediaType = MediaType.LIVE,
                contentId = channel.streamId.toString(),
                posterUrl = channel.streamIcon,
                containerExtension = "ts",
                qualityTag = channel.qualityTag,
                isCatchUp = true
            )
        )
        _isFullscreenPlayer.value = true
    }

    // VOD & Series actions
    fun selectVodCategory(categoryId: String) {
        _selectedVodCategory.value = categoryId
        _vodLimit.value = CATALOG_PAGE_SIZE
    }

    fun setVodSortMode(mode: CatalogSortMode) {
        _vodSortMode.value = mode
        _vodLimit.value = CATALOG_PAGE_SIZE
    }

    fun setVodDateFilter(filter: UploadDateFilter) {
        _vodDateFilter.value = filter
        _vodLimit.value = CATALOG_PAGE_SIZE
    }

    fun selectSeriesCategory(categoryId: String) {
        _selectedSeriesCategory.value = categoryId
        _seriesLimit.value = CATALOG_PAGE_SIZE
    }

    fun setSeriesSortMode(mode: CatalogSortMode) {
        _seriesSortMode.value = mode
        _seriesLimit.value = CATALOG_PAGE_SIZE
    }

    fun setSeriesDateFilter(filter: UploadDateFilter) {
        _seriesDateFilter.value = filter
        _seriesLimit.value = CATALOG_PAGE_SIZE
    }

    fun openVodDetail(vod: VodEntity) {
        _activeVodDetail.value = vod
        val account = preferences.value.account
        if (account.isConfigured && !vod.detailLoaded) {
            viewModelScope.launch {
                val enriched = repo.ensureVodDetails(account, vod)
                if (_activeVodDetail.value?.streamId == vod.streamId) {
                    _activeVodDetail.value = enriched
                }
            }
        }
    }

    fun closeVodDetail() {
        _activeVodDetail.value = null
    }

    fun playVod(vod: VodEntity, resumeFromSaved: Boolean = true) {
        val account = preferences.value.account
        if (!account.isConfigured) {
            openAccountModal()
            return
        }
        viewModelScope.launch {
            val startMs = if (resumeFromSaved) {
                repo.getSavedPosition(MediaType.VOD, vod.streamId.toString())
            } else {
                0L
            }
            val url = XtreamApi.buildVodUrl(account, vod.streamId, vod.containerExtension)
            player.play(
                PlaybackRequest(
                    url = url,
                    title = vod.name,
                    subtitle = vod.releaseDate.ifBlank { "Movie" },
                    mediaType = MediaType.VOD,
                    contentId = vod.streamId.toString(),
                    posterUrl = vod.streamIcon,
                    containerExtension = vod.containerExtension,
                    startPositionMs = startMs
                )
            )
            _isFullscreenPlayer.value = true
        }
    }

    fun openSeriesDetail(series: SeriesEntity) {
        _activeSeriesDetail.value = series
        val account = preferences.value.account
        if (account.isConfigured && !series.detailLoaded) {
            viewModelScope.launch {
                val enriched = repo.ensureSeriesDetails(account, series)
                if (_activeSeriesDetail.value?.seriesId == series.seriesId) {
                    _activeSeriesDetail.value = enriched
                }
            }
        }
    }

    fun closeSeriesDetail() {
        _activeSeriesDetail.value = null
    }

    fun playEpisode(series: SeriesEntity, episode: EpisodeEntity, resumeFromSaved: Boolean = true) {
        val account = preferences.value.account
        if (!account.isConfigured) {
            openAccountModal()
            return
        }
        viewModelScope.launch {
            val startMs = if (resumeFromSaved) {
                repo.getSavedPosition(MediaType.EPISODE, episode.episodeId)
            } else {
                0L
            }
            val url = XtreamApi.buildSeriesEpisodeUrl(account, episode.episodeId, episode.containerExtension)
            player.play(
                PlaybackRequest(
                    url = url,
                    title = "${series.name} · S${episode.seasonNumber}E${episode.episodeNumber}",
                    subtitle = episode.title,
                    mediaType = MediaType.EPISODE,
                    contentId = episode.episodeId,
                    seriesId = series.seriesId,
                    posterUrl = episode.stillUrl.ifBlank { series.cover },
                    containerExtension = episode.containerExtension,
                    startPositionMs = startMs
                )
            )
            _isFullscreenPlayer.value = true
        }
    }

    fun resumeWatchProgress(item: WatchProgressEntity) {
        val account = preferences.value.account
        if (!account.isConfigured) {
            openAccountModal()
            return
        }
        when (item.mediaType) {
            MediaType.LIVE.name -> {
                val id = item.contentId.toIntOrNull() ?: return
                val ch = allLiveChannels.value.firstOrNull { it.streamId == id }
                if (ch != null) selectAndPreviewChannel(ch, openFullscreen = true)
            }
            MediaType.VOD.name -> {
                val id = item.contentId.toIntOrNull() ?: return
                val url = XtreamApi.buildVodUrl(account, id, item.containerExtension)
                player.play(
                    PlaybackRequest(
                        url = url,
                        title = item.title,
                        subtitle = item.subtitle,
                        mediaType = MediaType.VOD,
                        contentId = item.contentId,
                        posterUrl = item.posterUrl,
                        containerExtension = item.containerExtension,
                        startPositionMs = item.positionMs
                    )
                )
                _isFullscreenPlayer.value = true
            }
            MediaType.EPISODE.name -> {
                val url = XtreamApi.buildSeriesEpisodeUrl(account, item.contentId, item.containerExtension)
                player.play(
                    PlaybackRequest(
                        url = url,
                        title = item.title,
                        subtitle = item.subtitle,
                        mediaType = MediaType.EPISODE,
                        contentId = item.contentId,
                        seriesId = item.seriesId,
                        posterUrl = item.posterUrl,
                        containerExtension = item.containerExtension,
                        startPositionMs = item.positionMs
                    )
                )
                _isFullscreenPlayer.value = true
            }
        }
    }

    fun removeFromContinueWatching(item: WatchProgressEntity) {
        viewModelScope.launch {
            repo.clearContinueWatchingItem(item.mediaType, item.contentId)
        }
    }

    // Fullscreen player controls
    fun enterFullscreenPlayer() {
        if (playerState.value.currentRequest != null) {
            _isFullscreenPlayer.value = true
        }
    }

    fun exitFullscreenPlayer() {
        val current = playerState.value.currentRequest
        _isFullscreenPlayer.value = false
        val returningToLivePreview = current?.mediaType == MediaType.LIVE &&
            !current.isCatchUp &&
            _selectedTab.value == BeamTab.LIVE_TV &&
            _liveViewMode.value == LiveViewMode.SPLIT
        if (!returningToLivePreview) {
            player.stopAndClear()
        }
    }

    fun onAppBackgrounded(isFinishing: Boolean) {
        val current = playerState.value.currentRequest ?: return
        if (isFinishing || current.mediaType == MediaType.LIVE) {
            player.stopAndClear()
        } else {
            player.pause()
        }
    }

    fun stepChannel(delta: Int) {
        val list = filteredLiveChannels.value.ifEmpty { allLiveChannels.value }
        if (list.isEmpty()) return
        val current = _selectedLiveChannel.value
        val idx = list.indexOfFirst { it.streamId == current?.streamId }.takeIf { it >= 0 } ?: 0
        val nextIdx = (idx + delta + list.size) % list.size
        selectAndPreviewChannel(list[nextIdx], openFullscreen = _isFullscreenPlayer.value)
    }

    // Favorites
    fun toggleLiveFavorite(channel: LiveChannelEntity) {
        viewModelScope.launch {
            repo.toggleFavorite(MediaType.LIVE, channel.streamId.toString(), channel.name, channel.streamIcon)
        }
    }

    fun toggleVodFavorite(vod: VodEntity) {
        viewModelScope.launch {
            repo.toggleFavorite(MediaType.VOD, vod.streamId.toString(), vod.name, vod.streamIcon)
        }
    }

    fun toggleSeriesFavorite(series: SeriesEntity) {
        viewModelScope.launch {
            repo.toggleFavorite(MediaType.SERIES, series.seriesId.toString(), series.name, series.cover)
        }
    }

    fun toggleCurrentPlayerFavorite() {
        val req = playerState.value.currentRequest ?: return
        val targetType = if (req.mediaType == MediaType.EPISODE && req.seriesId != null) {
            MediaType.SERIES
        } else {
            req.mediaType
        }
        val targetId = if (req.mediaType == MediaType.EPISODE && req.seriesId != null) {
            req.seriesId.toString()
        } else {
            req.contentId
        }
        viewModelScope.launch {
            repo.toggleFavorite(targetType, targetId, req.title, req.posterUrl)
        }
    }

    // Preferences
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repo.prefs.setThemeMode(mode) }
    fun setAccentSwatch(swatch: AccentSwatch) = viewModelScope.launch { repo.prefs.setAccentSwatch(swatch) }
    fun setNavLabelMode(mode: com.example.data.local.NavLabelMode) = viewModelScope.launch { repo.prefs.setNavLabelMode(mode) }
    fun setGlassTheme(theme: GlassTheme) = viewModelScope.launch { repo.prefs.setGlassTheme(theme) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.prefs.setDynamicColor(enabled) }
    fun setAuroraBackground(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAuroraBackground(enabled) }
    fun setBufferProfile(profile: BufferProfile) = viewModelScope.launch { repo.prefs.setBufferProfile(profile) }
    fun setUserAgentPreset(preset: UserAgentPreset) = viewModelScope.launch { repo.prefs.setUserAgentPreset(preset) }
    fun setAutoRefresh7Days(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAutoRefresh7Days(enabled) }
    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAutoCheckUpdates(enabled) }

    fun saveGithubRepoAndCheck(rawInput: String) {
        // Update source is pinned to the official repo; the setting is
        // read-only in the UI and any stored value is ignored.
        viewModelScope.launch {
            repo.prefs.setGithubRepo(
                com.example.data.local.BeamPreferences.DEFAULT_GITHUB_REPO
            )
            checkForUpdates(manual = true)
        }
    }

    fun checkForUpdates(manual: Boolean = true, repoOverride: String? = null) {
        val prefs = preferences.value
        val repoSlug = com.example.data.local.BeamPreferences.DEFAULT_GITHUB_REPO
        if (repoSlug.isBlank()) {
            if (manual) {
                _updateCheckState.value = com.example.data.network.UpdateCheckResult.NotConfigured
            }
            return
        }
        viewModelScope.launch {
            _updateCheckState.value = com.example.data.network.UpdateCheckResult.Checking
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                container.updateChecker.checkLatestRelease(
                    rawRepo = repoSlug,
                    currentVersionName = com.example.BuildConfig.VERSION_NAME
                )
            }
            _updateCheckState.value = result
            if (result is com.example.data.network.UpdateCheckResult.UpdateAvailable) {
                val shouldShow = manual || !result.release.tagName.equals(prefs.skippedUpdateTag, ignoreCase = true)
                if (shouldShow) {
                    _pendingUpdateDialog.value = result
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _pendingUpdateDialog.value = null
    }

    fun skipUpdateVersion(tag: String) {
        _pendingUpdateDialog.value = null
        viewModelScope.launch { repo.prefs.setSkippedUpdateTag(tag) }
    }

    override fun onCleared() {
        super.onCleared()
        player.release()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BeamViewModel(container) as T
                }
            }
    }
}
