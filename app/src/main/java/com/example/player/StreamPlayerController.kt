@file:OptIn(UnstableApi::class)

package com.example.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.data.local.BufferProfile
import com.example.data.local.LiveStreamFormat
import com.example.data.local.MediaType
import com.example.data.local.UserAgentPreset
import com.example.data.network.IptvHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

enum class PlayerAspectMode(val label: String, val resizeMode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
}

data class TrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val trackType: Int,
    val selected: Boolean
)

data class PlaybackRequest(
    val url: String,
    val fallbackUrls: List<String> = emptyList(),
    val title: String,
    val subtitle: String = "",
    val mediaType: MediaType,
    val contentId: String,
    val posterUrl: String = "",
    val containerExtension: String = "ts",
    val seriesId: Int? = null,
    val startPositionMs: Long = 0L,
    val qualityTag: String = "",
    val isCatchUp: Boolean = false
) {
    fun allCandidateUrls(): List<String> =
        (listOf(url) + fallbackUrls).filter { it.isNotBlank() }.distinct()
}

data class ExternalSubtitle(
    val uri: Uri,
    val label: String,
    val mimeType: String,
    val language: String = "und"
)

data class PlayerUiState(
    val currentRequest: PlaybackRequest? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = 3,
    val statusNotice: String? = null,
    val errorMessage: String? = null,
    val aspectMode: PlayerAspectMode = PlayerAspectMode.FIT,
    val activeFormatLabel: String = LiveStreamFormat.TS.label,
    val subtitleTracks: List<TrackOption> = emptyList(),
    val audioTracks: List<TrackOption> = emptyList(),
    val videoTracks: List<TrackOption> = emptyList(),
    val externalSubtitle: ExternalSubtitle? = null
)

@OptIn(UnstableApi::class)
class StreamPlayerController(
    private val context: Context,
    private val iptvHttp: IptvHttp
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeProfile: BufferProfile = BufferProfile.BALANCED
    private var candidateUrls: List<String> = emptyList()
    private var candidateIndex: Int = 0
    private var forcedMimeUrls = mutableSetOf<String>()
    private var lastConfiguredUa: String = iptvHttp.currentUserAgent
    private var activeUaOverride: String? = null
    private var preferPlatformHttp: Boolean = false
    private var lastLoadedUrl: String? = null
    private var lastForcedMime: String? = null
    private var lastTsOnly: Boolean = false
    private var lastUserAgentOverride: String? = null
    private var lastUsePlatformHttp: Boolean = false
    private var lastIsVod: Boolean = false
    private var lastIsMovieOrSeries: Boolean = false
    private var vodDisableMkvCuesSeek: Boolean = false
    private val mkvNoCuesUrls = mutableSetOf<String>()
    // Batch 4: remember where the user actually seeked to. A failed MKV
    // seek (broken Cues / no HTTP Range) surfaces as a player error after
    // currentPosition has already reset to 0, so recovery must resume at
    // the seek target -- not at 0.
    private var pendingSeekTargetMs: Long? = null
    private var pendingSeekAtMs: Long = 0L
    private var lastKnownGoodPositionMs: Long = 0L
    // Batch 4.1: at most one automatic reload per user seek, so a file
    // that truly cannot seek cannot loop reloads forever.
    private var seekReloadCount: Int = 0
    private var reconnectJob: Job? = null
    private var probeJob: Job? = null
    private var progressJob: Job? = null
    private var checkpointCounter = 0

    private val subtitleHttpClient by lazy {
        iptvHttp.vodClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    var onProgressCheckpoint: ((PlaybackRequest, Long, Long) -> Unit)? = null

    private var _exoPlayer: ExoPlayer? = null
    val exoPlayer: ExoPlayer
        get() = _exoPlayer ?: buildPlayer(activeProfile).also { _exoPlayer = it }

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private fun effectiveUserAgent(): String {
        if (iptvHttp.currentUserAgent != lastConfiguredUa) {
            lastConfiguredUa = iptvHttp.currentUserAgent
            activeUaOverride = null
            preferPlatformHttp = false
        }
        return activeUaOverride ?: iptvHttp.currentUserAgent
    }

    private fun isVodOrSeries(mediaType: MediaType): Boolean =
        mediaType == MediaType.VOD || mediaType == MediaType.EPISODE

    private fun createVodDataSourceFactory(): DataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setUserAgent(iptvHttp.currentUserAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setDefaultRequestProperties(
                mapOf("Accept-Encoding" to "identity")
            )

    private fun createVodExtractorsFactory(disableMkvCuesSeek: Boolean): DefaultExtractorsFactory =
        createDefaultExtractorsFactory().apply {
            if (disableMkvCuesSeek) {
                setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
            }
        }

    private fun createDataSourceFactory(
        userAgentOverride: String? = null,
        usePlatformHttp: Boolean = preferPlatformHttp,
        isVod: Boolean = false
    ): DataSource.Factory {
        val ua = userAgentOverride ?: effectiveUserAgent()
        return if (usePlatformHttp) {
            DefaultHttpDataSource.Factory()
                .setUserAgent(ua)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(12_000)
                .setReadTimeoutMs(25_000)
                .setDefaultRequestProperties(
                    mapOf(
                        "Accept" to "*/*",
                        "Accept-Encoding" to "identity"
                    )
                )
        } else {
            val httpClient = if (isVod) iptvHttp.vodClient else iptvHttp.streamClient
            OkHttpDataSource.Factory(httpClient)
                .setUserAgent(ua)
        }
    }

    private fun createTsOnlyExtractorsFactory(): ExtractorsFactory = ExtractorsFactory {
        arrayOf(
            TsExtractor(
                TsExtractor.MODE_MULTI_PMT,
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS,
                TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES
            )
        )
    }

    private fun createDefaultExtractorsFactory(): DefaultExtractorsFactory =
        DefaultExtractorsFactory()
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS
            )

    private fun buildPlayer(profile: BufferProfile): ExoPlayer {
        val dataSourceFactory = createDataSourceFactory()
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, createDefaultExtractorsFactory())
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.bufferForPlaybackMs,
                profile.bufferForPlaybackAfterRebufferMs
            )
            .build()

        return ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            // Snap seeks to the nearest keyframe: exact seeks in MKV/HEVC
            // force long decode-from-keyframe stalls and error out on
            // files with sparse cues.
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .apply {
                // Network streams: hold CPU/Wi-Fi wake locks only while
                // playing, so buffering/PiP/screen-off audio don't stall.
                // Requires WAKE_LOCK (normal permission) in the manifest.
                setWakeMode(C.WAKE_MODE_NETWORK)
                addListener(playerListener)
            }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(
                isPlaying = isPlaying,
                statusNotice = if (isPlaying) null else _state.value.statusNotice
            )
            if (!isPlaying) {
                emitCheckpointNow()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.value = _state.value.copy(isBuffering = true)
                }
                Player.STATE_READY -> {
                    reconnectJob?.cancel()
                    probeJob?.cancel()
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        reconnectAttempt = 0,
                        errorMessage = null,
                        statusNotice = null,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    )
                }
                Player.STATE_ENDED -> {
                    val req = _state.value.currentRequest
                    if (req != null && req.mediaType == MediaType.LIVE && !req.isCatchUp) {
                        handleLiveEndedUnexpectedly(req)
                    } else {
                        _state.value = _state.value.copy(isBuffering = false, isPlaying = false)
                        emitCheckpointNow()
                    }
                }
                Player.STATE_IDLE -> {
                    _state.value = _state.value.copy(isBuffering = false)
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            Log.d(
                "BeamSeek",
                "discontinuity reason=$reason old=${oldPosition.positionMs} new=${newPosition.positionMs} " +
                    "pending=$pendingSeekTargetMs seekable=${_exoPlayer?.isCurrentMediaItemSeekable}"
            )
        }

        override fun onTracksChanged(tracks: Tracks) {
            parseTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            val req = _state.value.currentRequest ?: return
            handlePlaybackFailure(req, error)
        }
    }

    fun applyConfig(profile: BufferProfile) {
        if (profile != activeProfile) {
            activeProfile = profile
            val oldRequest = _state.value.currentRequest
            val resumePos = _exoPlayer?.currentPosition ?: 0L
            // Batch 4 (#18): a buffer-profile change recreates the player;
            // keep the user's track choices and external subtitle instead
            // of silently dropping them.
            val savedTrackParams = _exoPlayer?.trackSelectionParameters
            val savedExternalSubtitle = _state.value.externalSubtitle
            releaseInternal()
            if (oldRequest != null) {
                play(oldRequest.copy(startPositionMs = resumePos))
                if (savedTrackParams != null) {
                    exoPlayer.trackSelectionParameters = savedTrackParams
                }
                if (savedExternalSubtitle != null) {
                    // play() clears externalSubtitle and loads after a
                    // short delay, reading state at load time -- restoring
                    // it here re-merges the subtitle into that load.
                    _state.value = _state.value.copy(externalSubtitle = savedExternalSubtitle)
                }
            }
        }
    }

    /**
     * Synchronously stops, clears active media, and evicts idle OkHttp sockets before opening
     * the next stream so max_connections: 1 IPTV accounts immediately release the slot.
     */
    fun play(request: PlaybackRequest) {
        reconnectJob?.cancel()
        probeJob?.cancel()
        forcedMimeUrls.clear()
        val movieOrSeries = isVodOrSeries(request.mediaType)
        vodDisableMkvCuesSeek = movieOrSeries && mkvNoCuesUrls.contains(request.url)
        candidateUrls = if (movieOrSeries) listOf(request.url) else request.allCandidateUrls()
        candidateIndex = 0
        pendingSeekTargetMs = null
        seekReloadCount = 0
        lastKnownGoodPositionMs = request.startPositionMs.coerceAtLeast(0L)

        val hadActive = _state.value.currentRequest != null
        val player = exoPlayer
        player.stop()
        player.clearMediaItems()
        if (hadActive) {
            iptvHttp.cancelStreamCalls()
        }

        val initialUrl = candidateUrls.firstOrNull() ?: request.url
        val formatLabel = formatLabelFor(initialUrl, request.containerExtension)

        _state.value = _state.value.copy(
            currentRequest = request,
            isBuffering = true,
            reconnectAttempt = 0,
            maxReconnectAttempts = if (movieOrSeries) VOD_MAX_RETRIES else 3,
            statusNotice = null,
            errorMessage = null,
            positionMs = request.startPositionMs,
            durationMs = 0L,
            activeFormatLabel = formatLabel,
            subtitleTracks = emptyList(),
            audioTracks = emptyList(),
            videoTracks = emptyList(),
            externalSubtitle = null
        )

        val isLiveTs = request.mediaType == MediaType.LIVE && !request.isCatchUp
        val forcedMime = if (isLiveTs) MimeTypes.VIDEO_MP2T else null
        if (hadActive) {
            reconnectJob = scope.launch {
                // Allow max_connections: 1 Xtream panels to tear down the previous TCP session
                delay(220L)
                loadUrl(
                    initialUrl,
                    request.startPositionMs,
                    forcedMime = forcedMime,
                    tsOnly = isLiveTs,
                    isVod = !isLiveTs,
                    isMovieOrSeries = movieOrSeries
                )
                startProgressTicker()
            }
        } else {
            loadUrl(
                initialUrl,
                request.startPositionMs,
                forcedMime = forcedMime,
                tsOnly = isLiveTs,
                isVod = !isLiveTs,
                isMovieOrSeries = movieOrSeries
            )
            startProgressTicker()
        }
    }

    private fun buildMediaSource(
        url: String,
        forcedMime: String?,
        userAgentOverride: String? = null,
        usePlatformHttp: Boolean = preferPlatformHttp,
        isVod: Boolean = false,
        isMovieOrSeries: Boolean = false
    ): MediaSource {
        if (isMovieOrSeries) {
            val dataSourceFactory = createVodDataSourceFactory()
            val mediaItem = MediaItem.Builder().setUri(Uri.parse(url)).build()
            return DefaultMediaSourceFactory(dataSourceFactory, createVodExtractorsFactory(vodDisableMkvCuesSeek))
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
                .createMediaSource(mediaItem)
        }

        val dataSourceFactory = createDataSourceFactory(userAgentOverride, usePlatformHttp, isVod = isVod)
        val mime = forcedMime

        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(url))
        if (mime != null) itemBuilder.setMimeType(mime)
        val mediaItem = itemBuilder.build()

        return when (mime) {
            MimeTypes.VIDEO_MP2T -> {
                ProgressiveMediaSource.Factory(dataSourceFactory, createDefaultExtractorsFactory())
                    .createMediaSource(mediaItem)
            }
            else -> {
                DefaultMediaSourceFactory(dataSourceFactory, createDefaultExtractorsFactory())
                    .createMediaSource(mediaItem)
            }
        }
    }

    private fun formatLabelFor(url: String, fallbackExt: String): String {
        val cleanPath = url.substringBefore("?").lowercase()
        return when {
            cleanPath.endsWith(".ts") || fallbackExt.equals("ts", true) -> LiveStreamFormat.TS.label
            cleanPath.endsWith(".m3u8") -> "HLS"
            cleanPath.endsWith(".mkv") -> "MKV"
            cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") -> "MP4"
            cleanPath.endsWith(".avi") -> "AVI"
            else -> fallbackExt.uppercase()
        }
    }

    private fun loadUrl(
        url: String,
        startPositionMs: Long,
        forcedMime: String?,
        tsOnly: Boolean = false,
        userAgentOverride: String? = null,
        usePlatformHttp: Boolean = preferPlatformHttp,
        isVod: Boolean = false,
        isMovieOrSeries: Boolean = false,
        resumePlayWhenReady: Boolean = true
    ) {
        lastLoadedUrl = url
        lastForcedMime = forcedMime
        lastTsOnly = tsOnly
        lastUserAgentOverride = userAgentOverride
        lastUsePlatformHttp = usePlatformHttp
        lastIsVod = isVod
        lastIsMovieOrSeries = isMovieOrSeries

        val player = exoPlayer
        val baseSource = if (tsOnly) {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(url))
                .setMimeType(MimeTypes.VIDEO_MP2T)
                .build()
            ProgressiveMediaSource.Factory(
                createDataSourceFactory(userAgentOverride, usePlatformHttp, isVod = false),
                createTsOnlyExtractorsFactory()
            ).createMediaSource(item)
        } else {
            buildMediaSource(
                url,
                forcedMime,
                userAgentOverride,
                usePlatformHttp,
                isVod = isVod,
                isMovieOrSeries = isMovieOrSeries
            )
        }

        val extSub = _state.value.externalSubtitle
        val finalSource: MediaSource = if (extSub != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(extSub.uri)
                .setMimeType(extSub.mimeType)
                .setLanguage(extSub.language)
                .setLabel(extSub.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(DefaultDataSource.Factory(context))
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(baseSource, subSource)
        } else {
            baseSource
        }

        // Batch 4.1: pass the start position with the media source.
        // seekTo() before prepare() on a not-yet-known (or unseekable)
        // timeline can be clamped to 0 and lost.
        Log.d("BeamSeek", "loadUrl startPos=$startPositionMs cuesDisabled=$vodDisableMkvCuesSeek vod=$isMovieOrSeries")
        player.setMediaSource(finalSource, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = resumePlayWhenReady
    }

    // Batch 3 (#11): remember the winning probe combination per server host
    // so the next failure usually needs a single probe instead of a storm.
    // Only host:port, User-Agent, engine and candidate index are stored --
    // never the stream URL (it contains account credentials).
    private data class RememberedProbe(val urlIndex: Int, val userAgent: String, val usePlatformHttp: Boolean)

    private fun probePrefs() =
        context.getSharedPreferences("beam_probe", Context.MODE_PRIVATE)

    private fun probeHostKey(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        return if (uri.port > 0) "$host:${uri.port}" else host
    }

    private fun loadRememberedProbe(url: String): RememberedProbe? {
        val key = probeHostKey(url) ?: return null
        val prefs = probePrefs()
        val ua = prefs.getString("$key|ua", null)?.takeIf { it.isNotBlank() } ?: return null
        return RememberedProbe(
            urlIndex = prefs.getInt("$key|idx", 0),
            userAgent = ua,
            usePlatformHttp = prefs.getBoolean("$key|platform", false)
        )
    }

    private fun clearRememberedProbe(url: String) {
        val key = probeHostKey(url) ?: return
        probePrefs().edit()
            .remove("$key|ua")
            .remove("$key|idx")
            .remove("$key|platform")
            .apply()
    }

    private fun saveRememberedProbe(url: String, urlIndex: Int, userAgent: String, usePlatformHttp: Boolean) {
        val key = probeHostKey(url) ?: return
        probePrefs().edit()
            .putString("$key|ua", userAgent)
            .putInt("$key|idx", urlIndex)
            .putBoolean("$key|platform", usePlatformHttp)
            .apply()
    }

    private fun shortUaLabel(ua: String): String =
        UserAgentPreset.entries.firstOrNull { it.headerValue == ua }?.label ?: ua.take(18)

    private fun safeSnippet(text: String): String =
        text.replace(Regex("https?://\\S+"), "server")
            .replace(Regex("(?i)(password|username)=[^&\\s]+"), "$1=***")
            .replace(Regex("\\s+"), " ").trim().take(120)

    private fun launchSmartTsProbe(req: PlaybackRequest, reasonKey: String) {
        if (!forcedMimeUrls.add(reasonKey)) {
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                statusNotice = null,
                errorMessage = "Empty or unsupported MPEG-TS stream. Channel may be offline or blocked."
            )
            return
        }

        probeJob?.cancel()
        probeJob = scope.launch {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            iptvHttp.cancelStreamCalls()
            delay(250L)

            val currentUa = effectiveUserAgent()
            val urls = candidateUrls.ifEmpty { listOf(req.url) }.distinct()
            val fallbackUas = UserAgentPreset.entries
                .map { it.headerValue }
                .filterNot { it == currentUa }

            val probes = mutableListOf<Pair<String, IptvHttp.StreamProbeResult>>()
            var winner: Pair<String, IptvHttp.StreamProbeResult>? = null
            // Batch 3 (#11): hard cap on probes per failure (was up to ~10:
            // 3 URL variants + platform retry + 4 UAs + platform retries),
            // which can trip max_connections: 1 accounts. Stop immediately
            // on 401/403 -- more probes only make a lockout worse.
            val maxProbes = 6
            var authBlocked = false
            val triedCombos = mutableSetOf<Triple<String, String, Boolean>>()

            suspend fun tryProbe(
                url: String,
                ua: String,
                usePlatform: Boolean,
                notice: String,
                isRemembered: Boolean = false
            ): IptvHttp.StreamProbeResult? {
                if (winner != null || authBlocked || probes.size >= maxProbes) return null
                if (!triedCombos.add(Triple(url, ua, usePlatform))) return null
                _state.value = _state.value.copy(isBuffering = true, statusNotice = notice, errorMessage = null)
                val res = withContext(Dispatchers.IO) {
                    if (usePlatform) {
                        iptvHttp.probeStreamWithPlatformHttp(url, ua)
                    } else {
                        iptvHttp.probeStream(url, ua)
                    }
                }
                if (res != null) {
                    val engine = if (res.usedPlatformHttp) "HttpURL" else "OkHttp"
                    Log.w(
                        "BeamPlayer",
                        "TSProbe engine=$engine ua=${shortUaLabel(res.userAgentUsed)} code=${res.httpCode} redir=${res.redirected} ct=${res.contentType} cl=${res.contentLength} srv=${res.serverHeader} bytes=${res.firstBytes.size} ts=${res.looksLikeMpegTs} hls=${res.looksLikeHls} snippet=${safeSnippet(res.previewText)}"
                    )
                    probes.add(url to res)
                    if (res.httpCode == 401 || res.httpCode == 403) {
                        if (isRemembered) {
                            // Stale remembered combination (server policy or
                            // account changed): forget it and let the normal
                            // probe sequence run instead of locking the user
                            // into a combination that now gets rejected.
                            clearRememberedProbe(url)
                        } else {
                            authBlocked = true
                        }
                    }
                    // Batch 4 (#12): an HLS playlist is a playable winner
                    // too (media3-exoplayer-hls is already a dependency);
                    // previously it only produced an error message.
                    if (res.looksLikeMpegTs || res.looksLikeHls) {
                        winner = url to res
                    }
                }
                return res
            }

            // 0) Remembered winning combination for this server first.
            val remembered = loadRememberedProbe(urls.first())
            if (remembered != null) {
                val rememberedUrl = urls.getOrElse(remembered.urlIndex) { urls.first() }
                tryProbe(
                    rememberedUrl,
                    remembered.userAgent,
                    remembered.usePlatformHttp,
                    "Finding stream...",
                    isRemembered = true
                )
                if (winner == null && !authBlocked) delay(80L)
            }

            // 1) Try each TS URL variant with current UA on OkHttp.
            //    Aborts on 401/403 (authBlocked) and at the probe cap.
            if (winner == null && !authBlocked) {
                for ((idx, u) in urls.withIndex()) {
                    tryProbe(u, currentUa, false, "Finding stream (${idx + 1}/${urls.size})...")
                    if (winner != null || authBlocked) break
                    delay(80L)
                }
            }

            // 2) If OkHttp got empty HTTP 200 / rejection, try platform HttpURLConnection
            if (winner == null && !authBlocked) {
                tryProbe(urls.first(), currentUa, true, "Trying native HTTP engine...")
                if (winner == null && !authBlocked) delay(80L)
            }

            // 3) Probe top player User-Agents concisely using the fast probeClient
            if (winner == null && !authBlocked) {
                val priorityUas = listOf(
                    UserAgentPreset.VLC.headerValue,
                    UserAgentPreset.LAVF.headerValue,
                    UserAgentPreset.XCIPTV.headerValue,
                    UserAgentPreset.IPTV_SMARTERS.headerValue
                ).filterNot { it == currentUa }
                val firstUrl = urls.first()
                for (ua in priorityUas) {
                    val label = shortUaLabel(ua)
                    val p = tryProbe(firstUrl, ua, false, "Trying $label...")
                    if (winner != null || authBlocked) break
                    if (p?.httpCode == 200 && p.firstBytes.isEmpty() &&
                        (ua == UserAgentPreset.VLC.headerValue || ua == UserAgentPreset.LAVF.headerValue)
                    ) {
                        delay(80L)
                        tryProbe(firstUrl, ua, true, "Trying $label (HTTP)...")
                        if (winner != null || authBlocked) break
                    }
                    delay(80L)
                }
            }

            val found = winner
            if (found != null) {
                val (winUrl, winRes) = found
                activeUaOverride = winRes.userAgentUsed
                preferPlatformHttp = winRes.usedPlatformHttp
                candidateIndex = urls.indexOf(winUrl).coerceAtLeast(0)
                saveRememberedProbe(
                    url = winUrl,
                    urlIndex = candidateIndex,
                    userAgent = winRes.userAgentUsed,
                    usePlatformHttp = winRes.usedPlatformHttp
                )
                val isHls = winRes.looksLikeHls && !winRes.looksLikeMpegTs
                val engineLabel = when {
                    isHls -> "HLS"
                    winRes.usedPlatformHttp -> "HTTP"
                    else -> "TS"
                }
                _state.value = _state.value.copy(
                    isBuffering = true,
                    activeFormatLabel = if (isHls) "HLS" else LiveStreamFormat.TS.label,
                    statusNotice = "Locked $engineLabel · ${shortUaLabel(winRes.userAgentUsed)}",
                    errorMessage = null
                )
                delay(200L)
                loadUrl(
                    url = winUrl,
                    startPositionMs = 0L,
                    // DefaultMediaSourceFactory routes APPLICATION_M3U8 to
                    // HlsMediaSource; TS keeps the progressive TS path.
                    forcedMime = if (isHls) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP2T,
                    tsOnly = !isHls,
                    userAgentOverride = winRes.userAgentUsed,
                    usePlatformHttp = winRes.usedPlatformHttp
                )
                return@launch
            }

            val last = probes.lastOrNull()?.second
            val first = probes.firstOrNull()?.second ?: last
            val detail = when {
                probes.any { it.second.looksLikeHls } ->
                    "Server sent an HLS playlist that could not be played (HTTP ${first?.httpCode ?: 200})."
                probes.any { it.second.httpCode == 401 || it.second.httpCode == 403 } ->
                    "Stream access denied (HTTP ${probes.first { it.second.httpCode == 401 || it.second.httpCode == 403 }.second.httpCode}). " +
                        "Check account expiry or active connections, then try again."
                first != null && first.httpCode >= 400 ->
                    "Server rejected the stream (HTTP ${first.httpCode}). " +
                        "Check your account, connection limit, or try another channel."
                first != null && first.firstBytes.isEmpty() -> {
                    val meta = buildList {
                        add("HTTP ${first.httpCode}")
                        if (first.contentType.isNotBlank()) add(first.contentType.substringBefore(";"))
                        if (first.contentLength.isNotBlank()) add("len=${first.contentLength}")
                        if (first.redirected) add("redir=yes")
                        if (first.serverHeader.isNotBlank()) add(first.serverHeader)
                    }.joinToString(" · ")
                    "Empty response ($meta) across all TS URLs & UAs. Channel may be offline, geo/IP-blocked, or connection limit reached."
                }
                first != null && safeSnippet(first.previewText).isNotBlank() ->
                    "Server returned an unexpected response instead of video. " +
                        "Channel may be offline or blocked."
                else ->
                    "No valid MPEG-TS data returned. Channel may be offline or check User-Agent in Settings."
            }
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                statusNotice = null,
                errorMessage = detail
            )
        }
    }

    private fun handleLiveEndedUnexpectedly(req: PlaybackRequest) {
        val currentUrl = candidateUrls.getOrElse(candidateIndex) { req.url }
        launchSmartTsProbe(req, "ended:$currentUrl")
    }

    private fun handlePlaybackFailure(req: PlaybackRequest, error: PlaybackException) {
        val cause = error.cause
        val httpCode = (cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        val isFormatError = cause is UnrecognizedInputFormatException
        val currentUrl = candidateUrls.getOrElse(candidateIndex) { req.url }
        val isLiveTs = req.mediaType == MediaType.LIVE && !req.isCatchUp

        if (isVodOrSeries(req.mediaType)) {
            val safeTarget = runCatching {
                val u = Uri.parse(req.url)
                "${u.scheme}://${u.host}/.../${u.lastPathSegment.orEmpty()}"
            }.getOrDefault("unknown")
            val causeChain = generateSequence<Throwable>(error.cause) { it.cause }
                .take(4)
                .joinToString(" -> ") { t ->
                    val name = t.javaClass.simpleName
                    val msg = t.message?.take(140).orEmpty()
                    if (msg.isNotBlank()) "$name: $msg" else name
                }
            val isMkvVarintError = generateSequence<Throwable>(error.cause) { it.cause }
                .any { it.message?.contains("varint length mask", ignoreCase = true) == true }
            if (isMkvVarintError && !vodDisableMkvCuesSeek) {
                Log.w(
                    "BeamPlayer",
                    "VOD MKV Cues seek failed; retrying sequentially without Cues target=$safeTarget cause=$causeChain"
                )
            } else {
                Log.e(
                    "BeamPlayer",
                    "VOD error code=${error.errorCodeName} target=$safeTarget ua=${iptvHttp.currentUserAgent} disableMkvCues=$vodDisableMkvCuesSeek attempt=${_state.value.reconnectAttempt} cause=$causeChain",
                    error
                )
            }

            val lastPos = (_exoPlayer?.currentPosition?.takeIf { it > 0L } ?: _state.value.positionMs).coerceAtLeast(0L)
            // Batch 4: if this error interrupted a seek, currentPosition
            // has usually already reset to 0 -- resume at the seek target.
            // A stale target (seek long since completed) is ignored.
            val seekTarget = pendingSeekTargetMs?.takeIf {
                System.currentTimeMillis() - pendingSeekAtMs < 60_000L
            }
            val resumePos = (seekTarget ?: lastPos.takeIf { it > 0L } ?: lastKnownGoodPositionMs)
                .coerceAtLeast(0L)
            Log.d("BeamSeek", "error code=${error.errorCodeName} resumePos=$resumePos pending=$pendingSeekTargetMs cuesDisabled=$vodDisableMkvCuesSeek")
            val nextAttempt = _state.value.reconnectAttempt + 1

            val exoErr = error as? ExoPlaybackException
            val isDecoderError = error.errorCode in listOf(
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
            )
            val formatUnsupportedOrExceeds = exoErr != null && exoErr.rendererFormatSupport in listOf(
                C.FORMAT_EXCEEDS_CAPABILITIES,
                C.FORMAT_UNSUPPORTED_SUBTYPE,
                C.FORMAT_UNSUPPORTED_TYPE
            )

            // Stop immediately when the device decoder cannot handle the stream's codec/resolution
            // (e.g., 4K 10-bit HEVC on an emulator) instead of hammering MediaCodec into Released state.
            if (isDecoderError && (formatUnsupportedOrExceeds || nextAttempt > 1)) {
                val fmt = exoErr?.rendererFormat
                val res = fmt?.let { if (it.width > 0 && it.height > 0) "${it.width}×${it.height}" else null }
                val codec = when (fmt?.sampleMimeType) {
                    MimeTypes.VIDEO_H265 -> "HEVC / H.265"
                    MimeTypes.VIDEO_AV1 -> "AV1"
                    MimeTypes.VIDEO_VP9 -> "VP9"
                    MimeTypes.VIDEO_H264 -> "H.264"
                    else -> fmt?.sampleMimeType?.substringAfter("/")?.uppercase(Locale.US)
                }
                val spec = listOfNotNull(codec, res).joinToString(" ").ifBlank { "this video format" }
                reconnectJob?.cancel()
                runCatching {
                    _exoPlayer?.stop()
                    _exoPlayer?.clearMediaItems()
                }
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusNotice = null,
                    // Decoder fallback is already enabled in buildPlayer();
                    // if every decoder still fails, say so plainly and
                    // point at a version the device can actually play.
                    errorMessage = if (formatUnsupportedOrExceeds) {
                        "Playback error: ${error.errorCodeName}\nThis device cannot decode $spec. Try a 1080p/HD version or a 4K-capable device."
                    } else {
                        "Playback error: ${error.errorCodeName}\nVideo decoder failed for $spec. Try a 1080p/HD version of this title."
                    }
                )
                return
            }

            // When MatroskaExtractor hits a broken SeekHead/Cues varint offset on IPTV MKVs,
            // switch immediately to sequential reading without seeking for Cues from byte 0.
            if (isMkvVarintError && !vodDisableMkvCuesSeek && nextAttempt <= VOD_MAX_RETRIES) {
                mkvNoCuesUrls.add(req.url)
                vodDisableMkvCuesSeek = true
                _state.value = _state.value.copy(
                    reconnectAttempt = nextAttempt,
                    maxReconnectAttempts = VOD_MAX_RETRIES,
                    isBuffering = true,
                    statusNotice = "Retrying MKV stream ($nextAttempt/$VOD_MAX_RETRIES)...",
                    errorMessage = null
                )
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    runCatching {
                        exoPlayer.stop()
                        exoPlayer.clearMediaItems()
                    }
                    iptvHttp.cancelStreamCalls()
                    delay(150L)
                    loadUrl(
                        url = req.url,
                        // Batch 4: was hard-coded 0L, so a seek that hit
                        // the broken-Cues path restarted the movie. Resume
                        // where the user was heading instead.
                        startPositionMs = resumePos,
                        forcedMime = null,
                        tsOnly = false,
                        isVod = true,
                        isMovieOrSeries = true
                    )
                }
                return
            }

            if (isMkvVarintError && vodDisableMkvCuesSeek) {
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusNotice = null,
                    errorMessage = "Playback error: ${error.errorCodeName}\nMalformed MKV stream (server file has a corrupted header/index)."
                )
                return
            }

            if (nextAttempt <= VOD_MAX_RETRIES) {
                _state.value = _state.value.copy(
                    reconnectAttempt = nextAttempt,
                    maxReconnectAttempts = VOD_MAX_RETRIES,
                    isBuffering = true,
                    statusNotice = "Reconnecting ($nextAttempt/$VOD_MAX_RETRIES)...",
                    errorMessage = null
                )
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    iptvHttp.cancelStreamCalls()
                    delay(VOD_RETRY_DELAY_MS)
                    loadUrl(
                        url = req.url,
                        startPositionMs = resumePos,
                        forcedMime = null,
                        tsOnly = false,
                        isVod = true,
                        isMovieOrSeries = true
                    )
                }
            } else {
                val rootCause = generateSequence<Throwable>(error.cause) { it.cause }.lastOrNull()
                val detail = rootCause?.let {
                    val name = it.javaClass.simpleName
                    val msg = it.message?.replace(Regex("\\s+"), " ")?.trim()?.take(140).orEmpty()
                    if (msg.isNotBlank()) "\n$name: $msg" else "\n$name"
                }.orEmpty()
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusNotice = null,
                    errorMessage = "Playback error: ${error.errorCodeName}$detail"
                )
            }
            return
        }

        // Live TV: auto-fallback to flexible extractors on format error once before full probe,
        // and launch fast TS probe on format / 403 / 404 / 405 / IO failures.
        if (isLiveTs) {
            if (isFormatError && forcedMimeUrls.add("flex:$currentUrl")) {
                _state.value = _state.value.copy(
                    isBuffering = true,
                    statusNotice = "Retrying stream decoder...",
                    errorMessage = null
                )
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    delay(150L)
                    loadUrl(
                        url = currentUrl,
                        startPositionMs = 0L,
                        forcedMime = null,
                        tsOnly = false,
                        isVod = false
                    )
                }
                return
            }
            if (isFormatError || httpCode in listOf(403, 404, 405)) {
                launchSmartTsProbe(req, "probe:$currentUrl:${httpCode ?: "fmt"}")
                return
            }
        }

        val isNonRetryableHttp = httpCode != null && httpCode in listOf(401, 403, 404, 405, 410)
        if ((isNonRetryableHttp || isFormatError) && candidateIndex + 1 < candidateUrls.size && httpCode != 401) {
            advanceToNextCandidate(req)
            return
        }

        if (isNonRetryableHttp) {
            val friendlyMsg = when (httpCode) {
                405 -> "Server rejected request (HTTP 405). Try changing User-Agent in Settings."
                401, 403 -> "Stream access denied (HTTP $httpCode). Check account expiry or active connections."
                404, 410 -> "Stream not found (HTTP $httpCode). Refresh DB in Settings."
                else -> "Stream server returned HTTP $httpCode."
            }
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                statusNotice = null,
                errorMessage = friendlyMsg
            )
            return
        }

        if (isFormatError) {
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                statusNotice = null,
                errorMessage = "Unsupported stream format. Try another channel, movie, or User-Agent."
            )
            return
        }

        val nextAttempt = _state.value.reconnectAttempt + 1
        if (nextAttempt <= _state.value.maxReconnectAttempts) {
            if (candidateIndex + 1 < candidateUrls.size) {
                candidateIndex++
            }
            // On second retry, flip HTTP engine automatically for live streams too
            val usePlatform = if (nextAttempt >= 2) !preferPlatformHttp else preferPlatformHttp
            val targetUrl = candidateUrls.getOrElse(candidateIndex) { req.url }
            val backoffMs = (600L * nextAttempt).coerceAtMost(2000L)
            _state.value = _state.value.copy(
                reconnectAttempt = nextAttempt,
                isBuffering = true,
                activeFormatLabel = formatLabelFor(targetUrl, req.containerExtension),
                statusNotice = "Reconnecting ($nextAttempt/${_state.value.maxReconnectAttempts})...",
                errorMessage = null
            )
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                iptvHttp.cancelStreamCalls()
                delay(backoffMs)
                val seek = if (isLiveTs) 0L else _state.value.positionMs
                loadUrl(
                    url = targetUrl,
                    startPositionMs = seek,
                    forcedMime = if (isLiveTs) MimeTypes.VIDEO_MP2T else null,
                    tsOnly = isLiveTs && nextAttempt == 1,
                    usePlatformHttp = usePlatform,
                    isVod = !isLiveTs
                )
            }
        } else {
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                statusNotice = null,
                errorMessage = "${error.localizedMessage ?: "Stream connection error"}. Tap Retry to reconnect."
            )
        }
    }


    private fun advanceToNextCandidate(req: PlaybackRequest) {
        candidateIndex++
        val nextUrl = candidateUrls[candidateIndex]
        val nextLabel = formatLabelFor(nextUrl, req.containerExtension)
        val isLiveTs = req.mediaType == MediaType.LIVE && !req.isCatchUp
        _state.value = _state.value.copy(
            isBuffering = true,
            statusNotice = "Trying $nextLabel...",
            activeFormatLabel = nextLabel,
            errorMessage = null
        )
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            iptvHttp.cancelStreamCalls()
            delay(200L)
            loadUrl(
                url = nextUrl,
                startPositionMs = if (isLiveTs) 0L else _state.value.positionMs,
                forcedMime = if (isLiveTs) MimeTypes.VIDEO_MP2T else null,
                tsOnly = isLiveTs,
                isVod = !isLiveTs
            )
        }
    }

    fun retry() {
        val req = _state.value.currentRequest ?: return
        val seek = if (req.mediaType == MediaType.LIVE && !req.isCatchUp) 0L else _state.value.positionMs
        play(req.copy(startPositionMs = seek))
    }

    fun togglePlayPause() {
        val player = _exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun pause() {
        _exoPlayer?.pause()
    }

    fun seekBy(deltaMs: Long) {
        val player = _exoPlayer ?: return
        val dur = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, dur)
        performSeek(target)
    }

    fun seekTo(positionMs: Long) {
        if (_exoPlayer == null) return
        performSeek(positionMs.coerceAtLeast(0L))
    }

    private fun performSeek(target: Long) {
        val player = _exoPlayer ?: return
        // The seek slider calls seekTo() continuously while dragging;
        // only a genuinely new seek resets the reload budget.
        if (System.currentTimeMillis() - pendingSeekAtMs > 2_000L) {
            seekReloadCount = 0
        }
        pendingSeekTargetMs = target
        pendingSeekAtMs = System.currentTimeMillis()
        val req = _state.value.currentRequest
        val seekable = player.isCurrentMediaItemSeekable
        Log.d(
            "BeamSeek",
            "seek target=$target from=${player.currentPosition} seekable=$seekable " +
                "cuesDisabled=$vodDisableMkvCuesSeek type=${req?.mediaType}"
        )
        // Batch 4.1 root cause: with FLAG_DISABLE_SEEK_FOR_CUES (set after
        // a Matroska varint error) -- or a file with no usable Cues -- the
        // extractor reports an Unseekable seek map, so seekTo() silently
        // resolves to position 0 with no player error. Reloading with
        // Cues enabled and an explicit start position is the only way
        // to land at the target for such files.
        if (!seekable && req != null && isVodOrSeries(req.mediaType) && target > 3_000L) {
            reloadForSeek(req, target, "unseekable")
            return
        }
        player.seekTo(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    private fun reloadForSeek(req: PlaybackRequest, target: Long, why: String) {
        seekReloadCount = 1
        if (vodDisableMkvCuesSeek) {
            // Re-enable Cues for this reload; if the varint error comes
            // back, handlePlaybackFailure falls back to no-Cues again
            // (and seekReloadCount stops any further automatic reload).
            vodDisableMkvCuesSeek = false
            mkvNoCuesUrls.remove(req.url)
        }
        pendingSeekTargetMs = target
        pendingSeekAtMs = System.currentTimeMillis()
        Log.d("BeamSeek", "reloadForSeek why=$why target=$target attempt=$seekReloadCount cuesDisabled=$vodDisableMkvCuesSeek")
        _state.value = _state.value.copy(
            isBuffering = true,
            positionMs = target,
            statusNotice = "Seeking...",
            errorMessage = null
        )
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            runCatching {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
            delay(150L)
            loadUrl(
                url = req.url,
                startPositionMs = target,
                forcedMime = null,
                tsOnly = false,
                isVod = true,
                isMovieOrSeries = true
            )
        }
    }

    fun cycleAspectMode() {
        val entries = PlayerAspectMode.entries
        val next = entries[(entries.indexOf(_state.value.aspectMode) + 1) % entries.size]
        _state.value = _state.value.copy(aspectMode = next)
    }

    fun setAspectMode(mode: PlayerAspectMode) {
        _state.value = _state.value.copy(aspectMode = mode)
    }

    fun selectTrack(option: TrackOption) {
        val player = _exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            // Batch 4 (#18): re-enable the type first -- selecting a
            // subtitle after choosing "Off" previously stayed disabled.
            .setTrackTypeDisabled(option.trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun disableTrackType(trackType: Int) {
        val player = _exoPlayer ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(trackType, true)
            .build()
    }

    fun clearTrackOverride(trackType: Int) {
        val player = _exoPlayer ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .clearOverridesOfType(trackType)
            .build()
    }

    fun attachExternalSubtitle(subtitle: ExternalSubtitle) {
        _state.value = _state.value.copy(externalSubtitle = subtitle)
        val url = lastLoadedUrl ?: return
        if (_state.value.currentRequest == null) return
        val player = exoPlayer
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        clearTrackOverride(C.TRACK_TYPE_TEXT)
        loadUrl(
            url = url,
            startPositionMs = pos,
            forcedMime = lastForcedMime,
            tsOnly = lastTsOnly,
            userAgentOverride = lastUserAgentOverride,
            usePlatformHttp = lastUsePlatformHttp,
            isVod = lastIsVod,
            isMovieOrSeries = lastIsMovieOrSeries,
            resumePlayWhenReady = wasPlaying
        )
    }

    fun removeExternalSubtitle() {
        val hadExternal = _state.value.externalSubtitle != null
        _state.value = _state.value.copy(externalSubtitle = null)
        if (!hadExternal) return
        val url = lastLoadedUrl ?: return
        if (_state.value.currentRequest == null) return
        val player = exoPlayer
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        loadUrl(
            url = url,
            startPositionMs = pos,
            forcedMime = lastForcedMime,
            tsOnly = lastTsOnly,
            userAgentOverride = lastUserAgentOverride,
            usePlatformHttp = lastUsePlatformHttp,
            isVod = lastIsVod,
            isMovieOrSeries = lastIsMovieOrSeries,
            resumePlayWhenReady = wasPlaying
        )
    }

    suspend fun importSubtitleFromUri(uri: Uri, displayName: String?): Result<ExternalSubtitle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBytesWithLimit(stream, MAX_SUBTITLE_BYTES)
                } ?: throw IllegalStateException("Could not read selected file.")
                persistSubtitlePayload(rawBytes, displayName ?: "Custom Subtitle", sourcePrefix = "local")
            }
        }

    suspend fun downloadSubtitleFromUrl(rawUrl: String): Result<ExternalSubtitle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = rawUrl.trim()
                val parsed = Uri.parse(trimmed)
                val scheme = parsed.scheme?.lowercase(Locale.US)
                if (scheme != "http" && scheme != "https") {
                    throw IllegalArgumentException("Enter a valid http:// or https:// subtitle URL.")
                }
                if (parsed.host.isNullOrBlank()) {
                    throw IllegalArgumentException("Subtitle URL is missing a hostname.")
                }
                val request = Request.Builder()
                    .url(trimmed)
                    .header("Accept", "*/*")
                    .get()
                    .build()
                subtitleHttpClient.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) {
                        throw IllegalStateException("Download failed (HTTP ${res.code}).")
                    }
                    val body = res.body ?: throw IllegalStateException("Empty subtitle response.")
                    val rawBytes = body.byteStream().use { readBytesWithLimit(it, MAX_SUBTITLE_BYTES) }
                    val contentDisposition = res.header("Content-Disposition").orEmpty()
                    val dispositionName = Regex("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
                        .find(contentDisposition)?.groupValues?.getOrNull(1)
                    val pathName = parsed.lastPathSegment
                    val contentType = res.header("Content-Type").orEmpty()
                    persistSubtitlePayload(
                        rawBytes = rawBytes,
                        hintName = dispositionName ?: pathName ?: "Online Subtitle",
                        contentTypeHint = contentType,
                        sourcePrefix = "remote"
                    )
                }
            }
        }

    private fun readBytesWithLimit(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Subtitle file exceeds the 5 MB limit.")
            }
            out.write(buf, 0, read)
        }
        val result = out.toByteArray()
        if (result.isEmpty()) throw IllegalStateException("Subtitle file is empty.")
        return result
    }

    private fun persistSubtitlePayload(
        rawBytes: ByteArray,
        hintName: String,
        contentTypeHint: String = "",
        sourcePrefix: String
    ): ExternalSubtitle {
        var bytes = rawBytes
        var effectiveName = hintName.substringAfterLast('/').substringBefore('?').trim()
        val isZip = effectiveName.endsWith(".zip", ignoreCase = true) ||
            contentTypeHint.contains("zip", ignoreCase = true) ||
            (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())

        if (isZip) {
            val extracted = extractFirstSubtitleFromZip(bytes)
                ?: throw IllegalStateException("ZIP archive does not contain a supported subtitle (.srt, .vtt, .ass, .ssa).")
            effectiveName = extracted.first
            bytes = extracted.second
        }

        val (ext, mime) = detectSubtitleFormat(effectiveName, contentTypeHint, bytes)
        val preview = runCatching {
            String(bytes, 0, minOf(bytes.size, 256), Charsets.UTF_8).trimStart().lowercase(Locale.US)
        }.getOrDefault("")
        if (preview.startsWith("<!doctype html") || preview.startsWith("<html")) {
            throw IllegalStateException("That URL returned a webpage instead of a subtitle file. Paste a direct .srt/.vtt/.ass link.")
        }

        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        pruneOldSubtitleCache(dir)
        val target = File(dir, "${sourcePrefix}_${System.currentTimeMillis()}.$ext")
        target.writeBytes(bytes)

        val label = cleanSubtitleLabel(effectiveName, ext)
        return ExternalSubtitle(
            uri = Uri.fromFile(target),
            label = label,
            mimeType = mime
        )
    }

    private fun extractFirstSubtitleFromZip(zipBytes: ByteArray): Pair<String, ByteArray>? {
        val supported = setOf("srt", "vtt", "ass", "ssa", "ttml", "xml")
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val baseName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                val ext = baseName.substringAfterLast('.', "").lowercase(Locale.US)
                if (ext in supported) {
                    val data = readBytesWithLimit(zis, MAX_SUBTITLE_BYTES)
                    return baseName to data
                }
            }
        }
        return null
    }

    private fun detectSubtitleFormat(name: String, contentType: String, bytes: ByteArray): Pair<String, String> {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        when (ext) {
            "srt" -> return "srt" to MimeTypes.APPLICATION_SUBRIP
            "vtt" -> return "vtt" to MimeTypes.TEXT_VTT
            "ass" -> return "ass" to MimeTypes.TEXT_SSA
            "ssa" -> return "ssa" to MimeTypes.TEXT_SSA
            "ttml", "xml" -> return "ttml" to MimeTypes.APPLICATION_TTML
        }
        val ct = contentType.lowercase(Locale.US)
        when {
            ct.contains("vtt") -> return "vtt" to MimeTypes.TEXT_VTT
            ct.contains("subrip") || ct.contains("srt") -> return "srt" to MimeTypes.APPLICATION_SUBRIP
            ct.contains("ssa") || ct.contains("ass") -> return "ass" to MimeTypes.TEXT_SSA
            ct.contains("ttml") -> return "ttml" to MimeTypes.APPLICATION_TTML
        }
        val head = runCatching {
            String(bytes, 0, minOf(bytes.size, 1024), Charsets.UTF_8)
        }.getOrDefault("")
        return when {
            head.contains("WEBVTT", ignoreCase = true) -> "vtt" to MimeTypes.TEXT_VTT
            head.contains("[Script Info]", ignoreCase = true) -> "ass" to MimeTypes.TEXT_SSA
            head.contains("-->") -> "srt" to MimeTypes.APPLICATION_SUBRIP
            else -> "srt" to MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun cleanSubtitleLabel(rawName: String, ext: String): String {
        val base = rawName
            .replace(Regex("[^A-Za-z0-9._()\\- ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removeSuffix(".$ext")
            .take(40)
            .ifBlank { "Custom Subtitle" }
        return "$base (${ext.uppercase(Locale.US)})"
    }

    private fun pruneOldSubtitleCache(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(10).forEach { runCatching { it.delete() } }
    }

    fun stopAndClear() {
        emitCheckpointNow()
        reconnectJob?.cancel()
        probeJob?.cancel()
        progressJob?.cancel()
        lastLoadedUrl = null
        _exoPlayer?.stop()
        _exoPlayer?.clearMediaItems()
        iptvHttp.cancelStreamCalls()
        _state.value = PlayerUiState(aspectMode = _state.value.aspectMode)
    }

    companion object {
        private const val MAX_SUBTITLE_BYTES = 5 * 1024 * 1024
        private const val VOD_MAX_RETRIES = 5
        private const val VOD_RETRY_DELAY_MS = 1_500L
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        checkpointCounter = 0
        progressJob = scope.launch {
            while (isActive) {
                val player = _exoPlayer
                if (player != null && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    lastKnownGoodPositionMs = pos
                    val pending = pendingSeekTargetMs
                    if (pending != null && kotlin.math.abs(pos - pending) <= 5_000L) {
                        Log.d("BeamSeek", "seek landed pos=$pos target=$pending")
                        pendingSeekTargetMs = null
                    } else if (pending != null && pending > 15_000L && pos < 10_000L &&
                        pos < pending - 10_000L &&
                        System.currentTimeMillis() - pendingSeekAtMs in 3_000L..25_000L
                    ) {
                        // Batch 4.1: seek silently landed near 0 (unseekable
                        // seek map / broken Cues) with no player error.
                        val req = _state.value.currentRequest
                        if (req != null && isVodOrSeries(req.mediaType) && seekReloadCount < 1) {
                            Log.d("BeamSeek", "seek landed at $pos instead of $pending; reloading")
                            reloadForSeek(req, pending, "landed-at-zero")
                        } else {
                            Log.d("BeamSeek", "seek failed pos=$pos target=$pending reloads=$seekReloadCount; giving up")
                            pendingSeekTargetMs = null
                            _state.value = _state.value.copy(
                                statusNotice = "Seeking is not supported for this file/server"
                            )
                        }
                    }
                    val dur = player.duration.coerceAtLeast(0L)
                    val buffered = player.bufferedPosition.coerceAtLeast(0L)
                    val cur = _state.value
                    // Only emit when position/duration/buffered actually changed
                    if (cur.positionMs != pos || cur.durationMs != dur || cur.bufferedMs != buffered) {
                        _state.value = cur.copy(positionMs = pos, durationMs = dur, bufferedMs = buffered)
                    }
                    checkpointCounter++
                    if (checkpointCounter >= 10) {
                        checkpointCounter = 0
                        emitCheckpointNow()
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun emitCheckpointNow() {
        val req = _state.value.currentRequest ?: return
        val pos = _exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
        val dur = _exoPlayer?.duration?.coerceAtLeast(0L) ?: _state.value.durationMs
        if (req.mediaType == MediaType.LIVE || pos > 2000L) {
            onProgressCheckpoint?.invoke(req, pos, dur)
        }
    }

    private fun parseTracks(tracks: Tracks) {
        val subs = mutableListOf<TrackOption>()
        val audio = mutableListOf<TrackOption>()
        val video = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                if (!group.isTrackSupported(tIdx)) continue
                val format = group.getTrackFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                when (group.type) {
                    C.TRACK_TYPE_TEXT -> {
                        val name = format.label ?: format.language?.uppercase() ?: "Subtitle ${subs.size + 1}"
                        subs.add(TrackOption("s_${gIdx}_$tIdx", name, gIdx, tIdx, C.TRACK_TYPE_TEXT, selected))
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        val lang = format.language?.uppercase()
                        val name = format.label ?: listOfNotNull(lang, format.codecs).joinToString(" · ")
                            .ifBlank { "Audio ${audio.size + 1}" }
                        audio.add(TrackOption("a_${gIdx}_$tIdx", name, gIdx, tIdx, C.TRACK_TYPE_AUDIO, selected))
                    }
                    C.TRACK_TYPE_VIDEO -> {
                        val res = if (format.height > 0) "${format.height}p" else "Video ${video.size + 1}"
                        val fps = if (format.frameRate > 0f) " · ${format.frameRate.toInt()}fps" else ""
                        video.add(TrackOption("v_${gIdx}_$tIdx", "$res$fps", gIdx, tIdx, C.TRACK_TYPE_VIDEO, selected))
                    }
                }
            }
        }

        _state.value = _state.value.copy(
            subtitleTracks = subs,
            audioTracks = audio,
            videoTracks = video
        )
    }

    private fun releaseInternal() {
        reconnectJob?.cancel()
        probeJob?.cancel()
        progressJob?.cancel()
        _exoPlayer?.removeListener(playerListener)
        _exoPlayer?.release()
        _exoPlayer = null
    }

    fun release() {
        emitCheckpointNow()
        releaseInternal()
    }
}
