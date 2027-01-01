package com.example

import android.app.PictureInPictureParams
import android.content.Intent

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.data.local.GlassTheme
import com.example.data.local.ThemeMode
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BeamViewModel
import com.example.ui.components.BeamCapsuleNavBar
import android.app.UiModeManager
import android.content.res.Configuration
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.example.ui.components.BeamTab
import com.example.ui.components.BeamTopHeaderBar
import com.example.ui.screens.AccountProfileModal
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FullscreenPlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LaunchSplashOverlay
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.SearchOverlay
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdateAvailableDialog
import com.example.ui.theme.BeamIptvTheme
import com.example.ui.theme.LocalBeamGlass
import com.example.data.network.GitHubUpdateChecker
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    private val viewModel: BeamViewModel by viewModels {
        BeamViewModel.factory((application as BeamApplication).container)
    }

    private var inPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Batch 6: background edge-to-edge into notch/pill cutout (short
        // edges in landscape); content is inset via safeDrawing below, so
        // the nav rail shifts by cutout inset + 16dp in both rotations.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.decorView.post {
            if (!inPipMode && !isFinishing && !isDestroyed) {
                hideSystemBars()
            }
        }

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            BeamIptvTheme(
                themeMode = prefs.themeMode,
                accentSwatch = prefs.accentSwatch,
                glassTheme = prefs.glassTheme,
                dynamicColor = prefs.dynamicColor
            ) {
                BeamAppRoot(
                    viewModel = viewModel,
                    isInPipMode = inPipMode,
                    onEnterPip = { enterBeamPipMode() }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !inPipMode) {
            hideSystemBars()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.isFullscreenPlayer.value && viewModel.playerState.value.isPlaying) {
            enterBeamPipMode()
        }
    }

    override fun onStop() {
        super.onStop()
        val pipActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
        if (!pipActive && !inPipMode && !isChangingConfigurations) {
            viewModel.onAppBackgrounded(isFinishing)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun enterBeamPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(true)
                builder.setSeamlessResizeEnabled(true)
            }
            enterPictureInPictureMode(builder.build())
        }
    }
}

@Composable
private fun BeamAppRoot(
    viewModel: BeamViewModel,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val railExpanded by viewModel.railExpanded.collectAsStateWithLifecycle()
    val showSearch by viewModel.showSearchOverlay.collectAsStateWithLifecycle()
    val showAccount by viewModel.showAccountModal.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreenPlayer.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()

    val liveViewMode by viewModel.liveViewMode.collectAsStateWithLifecycle()
    val liveCategories by viewModel.liveCategories.collectAsStateWithLifecycle()
    val selectedLiveCat by viewModel.selectedLiveCategory.collectAsStateWithLifecycle()
    val liveCatSearch by viewModel.liveCategorySearch.collectAsStateWithLifecycle()
    val liveCount by viewModel.liveCount.collectAsStateWithLifecycle()
    val vodCount by viewModel.vodCount.collectAsStateWithLifecycle()
    val seriesCount by viewModel.seriesCount.collectAsStateWithLifecycle()
    val favLiveCount by viewModel.favLiveCount.collectAsStateWithLifecycle()
    val filteredLive by viewModel.filteredLiveChannels.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedLiveChannel.collectAsStateWithLifecycle()
    val upcomingEpg by viewModel.activeChannelEpg.collectAsStateWithLifecycle()

    val vodCategories by viewModel.vodCategories.collectAsStateWithLifecycle()
    val selectedVodCat by viewModel.selectedVodCategory.collectAsStateWithLifecycle()
    val vodSortMode by viewModel.vodSortMode.collectAsStateWithLifecycle()
    val vodDateFilter by viewModel.vodDateFilter.collectAsStateWithLifecycle()
    val vodItems by viewModel.filteredVodItems.collectAsStateWithLifecycle()
    val activeVodDetail by viewModel.activeVodDetail.collectAsStateWithLifecycle()

    val seriesCategories by viewModel.seriesCategories.collectAsStateWithLifecycle()
    val selectedSeriesCat by viewModel.selectedSeriesCategory.collectAsStateWithLifecycle()
    val seriesSortMode by viewModel.seriesSortMode.collectAsStateWithLifecycle()
    val seriesDateFilter by viewModel.seriesDateFilter.collectAsStateWithLifecycle()
    val seriesItems by viewModel.filteredSeriesItems.collectAsStateWithLifecycle()
    val activeSeriesDetail by viewModel.activeSeriesDetail.collectAsStateWithLifecycle()
    val activeSeriesEpisodes by viewModel.activeSeriesEpisodes.collectAsStateWithLifecycle()

    val favLiveIds by viewModel.favoriteLiveIds.collectAsStateWithLifecycle()
    val favVodIds by viewModel.favoriteVodIds.collectAsStateWithLifecycle()
    val favSeriesIds by viewModel.favoriteSeriesIds.collectAsStateWithLifecycle()
    val favLiveItems by viewModel.favoriteLiveItems.collectAsStateWithLifecycle()
    val favVodItems by viewModel.favoriteVodItems.collectAsStateWithLifecycle()
    val favSeriesItems by viewModel.favoriteSeriesItems.collectAsStateWithLifecycle()

    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val recentLive by viewModel.recentLive.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    val accountSaving by viewModel.accountSaving.collectAsStateWithLifecycle()
    val accountFeedback by viewModel.accountFeedback.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.prefsLoaded.collectAsStateWithLifecycle()
    val loginSyncActive by viewModel.loginSyncActive.collectAsStateWithLifecycle()
    val loginSyncCompleted by viewModel.loginSyncCompleted.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val pendingUpdateDialog by viewModel.pendingUpdateDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.canvas)
    ) {
        if (prefsLoaded && prefs.auroraBackground && !isFullscreen && !isInPipMode) {
            // Patch 09: themed aurora light behind the glass. Gradient
            // only (no shader), so weak tiers pay nothing. Graphite
            // keeps the original blurred aurora image on top.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(
                                glass.auroraDeep,
                                glass.auroraMid.copy(alpha = 0.75f),
                                glass.auroraAccent.copy(alpha = 0.45f),
                                glass.auroraDeep
                            )
                        )
                    )
            )
            if (prefs.glassTheme == GlassTheme.GRAPHITE) Image(
                painter = painterResource(id = R.drawable.aurora_bg_blurred),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val scrimAlpha = when {
                // Tinted themes: lighter scrim so the coloured light
                // actually reaches the glass; text sits on panels.
                prefs.glassTheme != GlassTheme.GRAPHITE ->
                    if (glass.isDark) 0.48f else 0.58f
                !glass.isDark -> 0.72f
                prefs.themeMode == ThemeMode.AMOLED -> 0.68f
                prefs.themeMode == ThemeMode.DARK -> 0.58f
                else -> 0.62f
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.canvas.copy(alpha = scrimAlpha))
            )
        }

        val shellKey = when {
            isFullscreen || isInPipMode -> "player"
            !prefsLoaded -> "boot"
            !prefs.account.isConfigured || loginSyncActive -> "login"
            else -> "main"
        }

        AnimatedContent(
            targetState = shellKey,
            transitionSpec = {
                // Keep PiP and SurfaceView player transitions free of scale transforms to avoid SurfaceSyncGroup stalls
                if (isInPipMode || initialState == "boot") {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState == "player") {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                } else if (initialState == "player") {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                } else {
                    (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                        scaleIn(tween(300, easing = FastOutSlowInEasing), initialScale = 0.985f)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                }
            },
            label = "appShellTransition"
        ) { targetShell ->
            when (targetShell) {
                "boot" -> {
                    Box(modifier = Modifier.fillMaxSize().background(glass.canvas))
                }
                "player" -> {
                    // Batch 3 (#9): collect the 1s player ticker (and the full
                    // channel list fallback) only in the player branch, not at
                    // the root, so it cannot recompose the whole shell.
                    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
                    val allLive by viewModel.allLiveChannels.collectAsStateWithLifecycle()
                    val currentIsFav = when (playerState.currentRequest?.mediaType) {
                        com.example.data.local.MediaType.LIVE -> favLiveIds.contains(playerState.currentRequest?.contentId)
                        com.example.data.local.MediaType.VOD -> favVodIds.contains(playerState.currentRequest?.contentId)
                        com.example.data.local.MediaType.EPISODE -> favSeriesIds.contains(playerState.currentRequest?.seriesId?.toString())
                        else -> false
                    }
                    FullscreenPlayerScreen(
                        playerState = playerState,
                        playerController = viewModel.player,
                        channels = filteredLive.ifEmpty { allLive },
                        isFavorite = currentIsFav,
                        isInPipMode = isInPipMode,
                        onExit = viewModel::exitFullscreenPlayer,
                        onToggleFavorite = viewModel::toggleCurrentPlayerFavorite,
                        onStepChannel = viewModel::stepChannel,
                        onSelectChannel = { ch -> viewModel.selectAndPreviewChannel(ch, openFullscreen = true) },
                        onEnterPip = onEnterPip
                    )
                }
                "login" -> {
                    LoginScreen(
                        account = prefs.account,
                        currentUserAgent = prefs.userAgentPreset,
                        saving = accountSaving,
                        feedback = accountFeedback,
                        syncActive = loginSyncActive,
                        syncCompleted = loginSyncCompleted,
                        syncProgress = syncProgress,
                        onLogin = viewModel::loginAndSync,
                        onRetrySync = viewModel::retryLoginSync,
                        onSkipToHome = viewModel::dismissLoginSyncToHome
                    )
                }
                else -> {
            // V2.2 tvOS Cinema shell: bottom floating capsule (touch) / top floating capsule (TV)
            val isTv = remember(context) {
                val uiModeManager = context.getSystemService(android.content.Context.UI_MODE_SERVICE) as? UiModeManager
                uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isTv) 64.dp else 0.dp,
                            // Locked bottom capsule (58dp) + margin:
                            // content ends above it, never buried.
                            bottom = if (isTv) 0.dp else 74.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BeamTopHeaderBar(
                        account = prefs.account,
                        onOpenSearch = viewModel::openSearch,
                        onOpenAccount = viewModel::openAccountModal
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        val contentRoute = if (showSettings) "SETTINGS" else selectedTab.name
                        AnimatedContent(
                            targetState = contentRoute,
                            transitionSpec = {
                                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 28 } +
                                    scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.985f)) togetherWith
                                    (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                        slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it / 40 })
                            },
                            label = "mainContentTransition"
                        ) { route ->
                            if (route == "SETTINGS") {
                                SettingsScreen(
                                    prefs = prefs,
                                    syncProgress = syncProgress,
                                    updateCheckState = updateCheckState,
                                    liveCount = liveCount,
                                    vodCount = vodCount,
                                    seriesCount = seriesCount,
                                    onBack = viewModel::closeSettings,
                                    onOpenAccountModal = viewModel::openAccountModal,
                                    onTriggerSync = viewModel::triggerFullSync,
                                    onSetAutoRefresh = viewModel::setAutoRefresh7Days,
                                    onSetCategoriesPinned = viewModel::setCategoriesPinned,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetAccentSwatch = viewModel::setAccentSwatch,
                                    onSetGlassTheme = viewModel::setGlassTheme,
                                    onSetDynamicColor = viewModel::setDynamicColor,
                                    onSetAuroraBackground = viewModel::setAuroraBackground,
                                    onSetBufferProfile = viewModel::setBufferProfile,
                                    onSetUserAgent = viewModel::setUserAgentPreset,
                                    onSaveGithubRepo = viewModel::saveGithubRepoAndCheck,
                                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                    onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates
                                )
                            } else {
                                when (BeamTab.valueOf(route)) {
                                    BeamTab.HOME -> HomeScreen(
                                        account = prefs.account,
                                        liveCount = liveCount,
                                        vodCount = vodCount,
                                        seriesCount = seriesCount,
                                        continueWatching = continueWatching,
                                        recentLive = recentLive,
                                        favoriteLive = favLiveItems,
                                        onResumeItem = viewModel::resumeWatchProgress,
                                        onRemoveContinueItem = viewModel::removeFromContinueWatching,
                                        onPlayLiveChannel = { ch ->
                                            viewModel.selectTab(BeamTab.LIVE_TV)
                                            viewModel.selectAndPreviewChannel(ch, openFullscreen = false)
                                        },
                                        onOpenLiveTv = { viewModel.selectTab(BeamTab.LIVE_TV) },
                                        onOpenAccountModal = viewModel::openAccountModal
                                    )
                                    BeamTab.LIVE_TV -> {
                                        val playerState by viewModel.playerState.collectAsStateWithLifecycle()
                                        LiveTvScreen(
                                        isConfigured = prefs.account.isConfigured,
                                        viewMode = liveViewMode,
                                        categoriesPinned = prefs.categoriesPinned,
                                        categories = liveCategories,
                                        selectedCategoryId = selectedLiveCat,
                                        categorySearch = liveCatSearch,
                                        totalLiveCount = liveCount,
                                        favoriteLiveCount = favLiveCount,
                                        channels = filteredLive,
                                        selectedChannel = selectedChannel,
                                        favoriteIds = favLiveIds,
                                        upcomingEpg = upcomingEpg,
                                        playerState = playerState,
                                        playerController = viewModel.player,
                                        onSelectCategory = viewModel::selectLiveCategory,
                                        onCategorySearchChange = viewModel::updateLiveCategorySearch,
                                        onToggleCategoriesPinned = viewModel::toggleCategoriesPinned,
                                        onSetViewMode = viewModel::setLiveViewMode,
                                        onSelectChannel = { ch -> viewModel.selectAndPreviewChannel(ch, openFullscreen = false) },
                                        onEnterFullscreen = viewModel::enterFullscreenPlayer,
                                        onToggleFavorite = viewModel::toggleLiveFavorite,
                                        onRefreshChannelEpg = viewModel::refreshEpgOnly,
                                        onPlayCatchUp = viewModel::playCatchUpProgram,
                                        onOpenAccountModal = viewModel::openAccountModal
                                        )
                                    }
                                    BeamTab.MOVIES -> MoviesScreen(
                                        categories = vodCategories,
                                        selectedCategoryId = selectedVodCat,
                                        sortMode = vodSortMode,
                                        dateFilter = vodDateFilter,
                                        items = vodItems,
                                        favoriteIds = favVodIds,
                                        activeDetail = activeVodDetail,
                                        onSelectCategory = viewModel::selectVodCategory,
                                        onSelectSortMode = viewModel::setVodSortMode,
                                        onSelectDateFilter = viewModel::setVodDateFilter,
                                        onOpenDetail = viewModel::openVodDetail,
                                        onCloseDetail = viewModel::closeVodDetail,
                                        onPlayVod = { v -> viewModel.playVod(v, resumeFromSaved = true) },
                                        onToggleFavorite = viewModel::toggleVodFavorite,
                                        onLoadMore = viewModel::loadMoreVod
                                    )
                                    BeamTab.SERIES -> SeriesScreen(
                                        categories = seriesCategories,
                                        selectedCategoryId = selectedSeriesCat,
                                        sortMode = seriesSortMode,
                                        dateFilter = seriesDateFilter,
                                        items = seriesItems,
                                        favoriteIds = favSeriesIds,
                                        activeDetail = activeSeriesDetail,
                                        episodes = activeSeriesEpisodes,
                                        onSelectCategory = viewModel::selectSeriesCategory,
                                        onSelectSortMode = viewModel::setSeriesSortMode,
                                        onSelectDateFilter = viewModel::setSeriesDateFilter,
                                        onOpenDetail = viewModel::openSeriesDetail,
                                        onCloseDetail = viewModel::closeSeriesDetail,
                                        onPlayEpisode = { s, ep -> viewModel.playEpisode(s, ep, resumeFromSaved = true) },
                                        onToggleFavorite = viewModel::toggleSeriesFavorite,
                                        onLoadMore = viewModel::loadMoreSeries
                                    )
                                    BeamTab.FAVORITES -> FavoritesScreen(
                                        favoriteLive = favLiveItems,
                                        favoriteVod = favVodItems,
                                        favoriteSeries = favSeriesItems,
                                        onPlayLive = { ch ->
                                            viewModel.selectTab(BeamTab.LIVE_TV)
                                            viewModel.selectAndPreviewChannel(ch, openFullscreen = false)
                                        },
                                        onOpenVod = { vod ->
                                            viewModel.selectTab(BeamTab.MOVIES)
                                            viewModel.openVodDetail(vod)
                                        },
                                        onOpenSeries = { series ->
                                            viewModel.selectTab(BeamTab.SERIES)
                                            viewModel.openSeriesDetail(series)
                                        },
                                        onToggleLiveFav = viewModel::toggleLiveFavorite,
                                        onToggleVodFav = viewModel::toggleVodFavorite,
                                        onToggleSeriesFav = viewModel::toggleSeriesFavorite
                                    )
                                }
                            }
                        }

                    } // content Box
                } // Column
                // Locked capsule nav, sibling of the Column in the
                // outer Box: bottom-centred on touch, top-centred on
                // TV. Always visible; no drag/collapse/idle fade
                // (B-orb removed 2026-12-31, Rizwan's call).
                BeamCapsuleNavBar(
                    selectedTab = selectedTab,
                    isSettingsActive = showSettings,
                    isSyncing = syncProgress.isRunning,
                    onSelectTab = viewModel::selectTab,
                    onRefreshDb = viewModel::triggerFullSync,
                    onOpenSettings = viewModel::openSettings,
                    modifier = Modifier
                        .align(
                            if (isTv) Alignment.TopCenter
                            else Alignment.BottomCenter
                        )
                        .padding(bottom = if (isTv) 0.dp else 4.dp)
                )
            }
        }
            }

        AnimatedVisibility(
            visible = showSearch && !isInPipMode,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) + scaleOut(tween(180), targetScale = 0.97f)
        ) {
            SearchOverlay(
                query = searchQuery,
                activeFilter = searchFilter,
                results = searchResults,
                recentSearches = prefs.recentSearches,
                onQueryChange = viewModel::updateSearchQuery,
                onFilterChange = viewModel::setSearchFilter,
                onCommitRecent = viewModel::commitRecentSearch,
                onClearRecent = viewModel::clearRecentSearches,
                onSelectLive = { ch ->
                    viewModel.selectTab(BeamTab.LIVE_TV)
                    viewModel.selectAndPreviewChannel(ch, openFullscreen = false)
                },
                onSelectVod = { vod ->
                    viewModel.selectTab(BeamTab.MOVIES)
                    viewModel.openVodDetail(vod)
                },
                onSelectSeries = { s ->
                    viewModel.selectTab(BeamTab.SERIES)
                    viewModel.openSeriesDetail(s)
                },
                onClose = viewModel::closeSearch
            )
        }

        AnimatedVisibility(
            visible = showAccount && !isInPipMode,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) + scaleOut(tween(180), targetScale = 0.97f)
        ) {
            AccountProfileModal(
                account = prefs.account,
                currentUserAgent = prefs.userAgentPreset,
                saving = accountSaving,
                feedback = accountFeedback,
                onSaveAndRefresh = viewModel::saveAndRefreshAccount,
                onLogout = viewModel::logoutAccount,
                onDismiss = viewModel::closeAccountModal
            )
        }

        AnimatedVisibility(
            visible = pendingUpdateDialog != null && !isInPipMode && !showSplash,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) + scaleOut(tween(180), targetScale = 0.97f)
        ) {
            pendingUpdateDialog?.let { update ->
                UpdateAvailableDialog(
                    release = update.release,
                    currentVersion = update.currentVersion,
                    onDownload = { url ->
                        GitHubUpdateChecker.sanitizeHttpsUrl(url)?.let { safeUrl ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                            }
                        }
                        viewModel.dismissUpdateDialog()
                    },
                    onSkipVersion = viewModel::skipUpdateVersion,
                    onDismiss = viewModel::dismissUpdateDialog
                )
            }
        }

        LaunchSplashOverlay(
            visible = showSplash && !isInPipMode,
            onFinished = { showSplash = false }
        )
    }
}
}
