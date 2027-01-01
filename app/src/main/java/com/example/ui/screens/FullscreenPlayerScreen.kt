@file:OptIn(UnstableApi::class)

package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.data.local.LiveChannelEntity
import com.example.data.local.MediaType
import com.example.player.PlayerAspectMode
import com.example.player.PlayerUiState
import com.example.player.StreamPlayerController
import com.example.player.TrackOption
import com.example.ui.components.CatchUpBadge
import com.example.ui.components.KeepScreenOnEffect
import com.example.ui.components.LiveBadge
import com.example.ui.components.QualityBadge
import com.example.ui.components.tvClickable
import com.example.ui.theme.LocalBeamGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder

private enum class PlayerMenuType {
    NONE,
    CHANNELS,
    SUBTITLES,
    AUDIO,
    QUALITY,
    ASPECT
}

// Patch 14 fix: Slider thumb/track lambdas + SliderState are experimental Material3.
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenPlayerScreen(
    playerState: PlayerUiState,
    playerController: StreamPlayerController,
    channels: List<LiveChannelEntity>,
    isFavorite: Boolean,
    isInPipMode: Boolean,
    onExit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onStepChannel: (Int) -> Unit,
    onSelectChannel: (LiveChannelEntity) -> Unit,
    onEnterPip: () -> Unit
) {
    val glass = LocalBeamGlass.current
    // Never let the screen time out mid-playback (incl. buffering/reconnect);
    // cleared on pause/stop/exit and in PiP, where the system owns the window.
    KeepScreenOnEffect(
        keepOn = !isInPipMode && playerState.currentRequest != null &&
            (playerState.isPlaying || playerState.isBuffering)
    )
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var controlsVisible by remember { mutableStateOf(true) }
    var activeMenu by remember { mutableStateOf(PlayerMenuType.NONE) }
    var isSeeking by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var showSubtitleUrlDialog by remember { mutableStateOf(false) }
    var subtitleBusy by remember { mutableStateOf(false) }
    var subtitleToast by remember { mutableStateOf<String?>(null) }
    var subtitleToastTick by remember { mutableIntStateOf(0) }

    BackHandler {
        when {
            showSubtitleUrlDialog -> showSubtitleUrlDialog = false
            activeMenu != PlayerMenuType.NONE -> {
                activeMenu = PlayerMenuType.NONE
                interactionTick++
            }
            else -> onExit()
        }
    }

    LaunchedEffect(subtitleToastTick) {
        if (subtitleToast != null) {
            delay(3000L)
            subtitleToast = null
        }
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            subtitleBusy = true
            activeMenu = PlayerMenuType.NONE
            interactionTick++
            scope.launch {
                val displayName = resolveDocumentDisplayName(context, uri)
                val result = playerController.importSubtitleFromUri(uri, displayName)
                subtitleBusy = false
                result.onSuccess { sub ->
                    playerController.attachExternalSubtitle(sub)
                    subtitleToast = "Loaded: ${sub.label}"
                    subtitleToastTick++
                }.onFailure { err ->
                    subtitleToast = err.message ?: "Could not load subtitle file."
                    subtitleToastTick++
                }
            }
        }
    }

    // Brightness state (restores original window brightness on exit)
    val initialBrightness = remember {
        activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.65f
    }
    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var volume by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
        )
    }
    var draggingBrightness by remember { mutableStateOf(false) }
    var draggingVolume by remember { mutableStateOf(false) }
    var brightnessHudVisible by remember { mutableStateOf(false) }
    var volumeHudVisible by remember { mutableStateOf(false) }
    var brightnessHudTick by remember { mutableIntStateOf(0) }
    var volumeHudTick by remember { mutableIntStateOf(0) }
    var lastAppliedVolumeStep by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    val applyBrightness: (Float) -> Unit = { raw ->
        val clamped = raw.coerceIn(0.05f, 1f)
        brightness = clamped
        brightnessHudVisible = true
        brightnessHudTick++
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = clamped
            win.attributes = lp
        }
    }

    val applyVolume: (Float) -> Unit = { raw ->
        val clamped = raw.coerceIn(0f, 1f)
        volume = clamped
        volumeHudVisible = true
        volumeHudTick++
        val step = (clamped * maxVolume).toInt().coerceIn(0, maxVolume)
        if (step != lastAppliedVolumeStep) {
            lastAppliedVolumeStep = step
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }
    }

    LaunchedEffect(brightnessHudVisible, draggingBrightness, brightnessHudTick) {
        if (brightnessHudVisible && !draggingBrightness) {
            delay(1100L)
            brightnessHudVisible = false
        }
    }
    LaunchedEffect(volumeHudVisible, draggingVolume, volumeHudTick) {
        if (volumeHudVisible && !draggingVolume) {
            delay(1100L)
            volumeHudVisible = false
        }
    }

    // Double-tap seek ripple state (cumulative ±10s like Netflix / YouTube)
    var seekRippleSide by remember { mutableIntStateOf(0) } // -1 = left rewind, +1 = right forward, 0 = hidden
    var seekRippleSeconds by remember { mutableIntStateOf(0) }
    var seekRippleTick by remember { mutableIntStateOf(0) }
    var seekRippleOffset by remember { mutableStateOf(Offset.Unspecified) }
    val seekRippleProgress = remember { Animatable(0f) }

    val triggerDoubleTapSeek: (Int, Offset) -> Unit = { side, tapPos ->
        val deltaMs = if (side < 0) -10_000L else 10_000L
        playerController.seekBy(deltaMs)
        seekRippleSeconds = if (seekRippleSide == side && seekRippleProgress.value < 0.95f) {
            seekRippleSeconds + 10
        } else {
            10
        }
        seekRippleSide = side
        seekRippleOffset = tapPos
        seekRippleTick++
        interactionTick++
    }

    LaunchedEffect(seekRippleTick) {
        if (seekRippleTick > 0) {
            seekRippleProgress.snapTo(0f)
            seekRippleProgress.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
            delay(220L)
            seekRippleSide = 0
            seekRippleSeconds = 0
        }
    }

    DisposableEffect(Unit) {
        val original = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose {
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = original
                win.attributes = lp
            }
        }
    }

    val req = playerState.currentRequest
    val isLive = req?.mediaType == MediaType.LIVE && !req.isCatchUp

    // 4-second Netflix-style auto-hide timer (pauses when paused, seeking, menu/dialog open, dragging, or error)
    LaunchedEffect(
        controlsVisible,
        interactionTick,
        playerState.isPlaying,
        isSeeking,
        draggingBrightness,
        draggingVolume,
        activeMenu,
        showSubtitleUrlDialog,
        subtitleBusy,
        playerState.errorMessage
    ) {
        if (controlsVisible && playerState.isPlaying && !isSeeking && !draggingBrightness && !draggingVolume &&
            activeMenu == PlayerMenuType.NONE && !showSubtitleUrlDialog && !subtitleBusy &&
            playerState.errorMessage == null
        ) {
            delay(4000L)
            controlsVisible = false
        }
    }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val popoverFocusRequester = remember { FocusRequester() }
    val retryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(controlsVisible, activeMenu, showSubtitleUrlDialog, playerState.errorMessage, isInPipMode) {
        if (isInPipMode || showSubtitleUrlDialog) return@LaunchedEffect
        when {
            playerState.errorMessage != null -> {
                delay(60L)
                runCatching { retryFocusRequester.requestFocus() }
            }
            controlsVisible && activeMenu != PlayerMenuType.NONE -> {
                delay(70L)
                runCatching { popoverFocusRequester.requestFocus() }
            }
            controlsVisible -> {
                delay(60L)
                runCatching { playPauseFocusRequester.requestFocus() }
            }
            else -> {
                delay(40L)
                runCatching { rootFocusRequester.requestFocus() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (showSubtitleUrlDialog) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Back, Key.Escape -> {
                        if (activeMenu != PlayerMenuType.NONE) {
                            activeMenu = PlayerMenuType.NONE
                            interactionTick++
                            true
                        } else {
                            false
                        }
                    }
                    Key.Menu, Key.Info -> {
                        if (activeMenu != PlayerMenuType.NONE) {
                            activeMenu = PlayerMenuType.NONE
                        } else {
                            controlsVisible = !controlsVisible
                        }
                        interactionTick++
                        true
                    }
                    Key.MediaPlayPause, Key.Spacebar -> {
                        playerController.togglePlayPause()
                        controlsVisible = true
                        interactionTick++
                        true
                    }
                    Key.MediaPlay -> {
                        if (!playerState.isPlaying) playerController.togglePlayPause()
                        controlsVisible = true
                        interactionTick++
                        true
                    }
                    Key.MediaPause -> {
                        if (playerState.isPlaying) playerController.togglePlayPause()
                        controlsVisible = true
                        interactionTick++
                        true
                    }
                    Key.MediaRewind -> {
                        if (!isLive) {
                            triggerDoubleTapSeek(-1, Offset.Unspecified)
                            true
                        } else false
                    }
                    Key.MediaFastForward -> {
                        if (!isLive) {
                            triggerDoubleTapSeek(1, Offset.Unspecified)
                            true
                        } else false
                    }
                    Key.ChannelUp -> {
                        if (isLive) {
                            onStepChannel(1)
                            controlsVisible = true
                            interactionTick++
                            true
                        } else false
                    }
                    Key.ChannelDown -> {
                        if (isLive) {
                            onStepChannel(-1)
                            controlsVisible = true
                            interactionTick++
                            true
                        } else false
                    }
                    Key.DirectionUp -> {
                        interactionTick++
                        if (activeMenu == PlayerMenuType.NONE && !controlsVisible) {
                            if (isLive) onStepChannel(-1)
                            controlsVisible = true
                            true
                        } else false
                    }
                    Key.DirectionDown -> {
                        interactionTick++
                        if (activeMenu == PlayerMenuType.NONE && !controlsVisible) {
                            if (isLive) onStepChannel(1)
                            controlsVisible = true
                            true
                        } else false
                    }
                    Key.DirectionLeft -> {
                        interactionTick++
                        if (activeMenu == PlayerMenuType.NONE && !controlsVisible && !isLive) {
                            triggerDoubleTapSeek(-1, Offset.Unspecified)
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        interactionTick++
                        if (activeMenu == PlayerMenuType.NONE && !controlsVisible && !isLive) {
                            triggerDoubleTapSeek(1, Offset.Unspecified)
                            true
                        } else false
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        interactionTick++
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Video Surface (must never steal D-pad focus on Android TV)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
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

        if (playerState.isBuffering && playerState.errorMessage == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(color = glass.seekBarRed, strokeWidth = 3.dp)
                if (!playerState.statusNotice.isNullOrBlank()) {
                    Text(
                        text = playerState.statusNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Fullscreen Left (Brightness + Rewind) & Right (Volume + Forward) gesture zones
        if (!isInPipMode) {
            val toggleControls: () -> Unit = {
                if (activeMenu != PlayerMenuType.NONE) {
                    activeMenu = PlayerMenuType.NONE
                } else {
                    controlsVisible = !controlsVisible
                    interactionTick++
                }
            }
            Row(modifier = Modifier.fillMaxSize()) {
                var leftZoneHeight by remember { mutableFloatStateOf(1f) }
                Box(
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight()
                        .onSizeChanged { leftZoneHeight = it.height.toFloat().coerceAtLeast(1f) }
                        .pointerInput(isLive, activeMenu) {
                            detectTapGestures(
                                onTap = { toggleControls() },
                                onDoubleTap = { offset ->
                                    if (!isLive) triggerDoubleTapSeek(-1, offset)
                                    else toggleControls()
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingBrightness = true
                                    brightnessHudVisible = true
                                    brightnessHudTick++
                                },
                                onDragEnd = { draggingBrightness = false },
                                onDragCancel = { draggingBrightness = false },
                                onVerticalDrag = { _, dragAmount ->
                                    val delta = -dragAmount / (leftZoneHeight * 0.65f)
                                    applyBrightness(brightness + delta)
                                }
                            )
                        }
                )
                var rightZoneHeight by remember { mutableFloatStateOf(1f) }
                Box(
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight()
                        .onSizeChanged { rightZoneHeight = it.height.toFloat().coerceAtLeast(1f) }
                        .pointerInput(isLive, activeMenu) {
                            detectTapGestures(
                                onTap = { toggleControls() },
                                onDoubleTap = { offset ->
                                    if (!isLive) triggerDoubleTapSeek(1, offset)
                                    else toggleControls()
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingVolume = true
                                    volumeHudVisible = true
                                    volumeHudTick++
                                },
                                onDragEnd = { draggingVolume = false },
                                onDragCancel = { draggingVolume = false },
                                onVerticalDrag = { _, dragAmount ->
                                    val delta = -dragAmount / (rightZoneHeight * 0.65f)
                                    applyVolume(volume + delta)
                                }
                            )
                        }
                )
            }
        }

        // Expanding Ripple Feedback Overlay for Double-Tap ±10s Seek
        if (!isInPipMode && seekRippleSide != 0) {
            val isForward = seekRippleSide > 0
            val p = seekRippleProgress.value
            val alpha = (1f - p * p).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .fillMaxHeight()
                    .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseCenter = if (seekRippleOffset != Offset.Unspecified) {
                        Offset(
                            x = seekRippleOffset.x.coerceIn(0f, size.width),
                            y = seekRippleOffset.y.coerceIn(0f, size.height)
                        )
                    } else {
                        Offset(size.width * 0.5f, size.height * 0.5f)
                    }
                    val maxRadius = size.maxDimension * 0.92f
                    // Soft curved zone glow
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f * alpha),
                        radius = size.height * 0.72f,
                        center = Offset(if (isForward) size.width * 1.12f else -size.width * 0.12f, size.height * 0.5f)
                    )
                    // Expanding tap ripple burst
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f * alpha),
                        radius = (24.dp.toPx() + maxRadius * p),
                        center = baseCenter
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = if (isForward) "Forward $seekRippleSeconds seconds" else "Rewind $seekRippleSeconds seconds",
                        tint = Color.White.copy(alpha = (alpha + 0.18f).coerceAtMost(1f)),
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "${if (isForward) "+" else "-"}${seekRippleSeconds}s",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White.copy(alpha = (alpha + 0.2f).coerceAtMost(1f))
                    )
                }
            }
        }

        // Fullscreen Overlay Controls (hidden in PiP mode)
        AnimatedVisibility(
            visible = controlsVisible && !isInPipMode,
            enter = fadeIn(tween(260, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(340, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Batch 6: keep player chrome clear of notch/pill cutout
                    // in both landscape directions; video stays full-bleed.
                    // Gradient below already exceeds the HIG 35% dimming rule.
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            ) {
                // Patch 14: tap outside a player menu closes it.
                // Scrim sits under top/bottom controls (later
                // children), so menu and buttons stay tappable.
                if (activeMenu != PlayerMenuType.NONE) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null
                            ) {
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            }
                    )
                }
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("player_back_button")
                                .size(48.dp)
                                .clip(CircleShape)
                                .tvClickable(shape = CircleShape, focusedScale = 1.1f, onClick = onExit),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = req?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isLive) LiveBadge()
                                if (req?.isCatchUp == true) CatchUpBadge()
                                if (!req?.qualityTag.isNullOrBlank()) QualityBadge(req.qualityTag)
                            }
                            Text(
                                text = "${req?.subtitle.orEmpty()} · ${playerState.activeFormatLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1
                            )
                        }
                    }

                    if (isLive && channels.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .testTag("player_channels_dropdown_button")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f) {
                                    activeMenu = if (activeMenu == PlayerMenuType.CHANNELS) PlayerMenuType.NONE else PlayerMenuType.CHANNELS
                                    interactionTick++
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.List, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Channels ▾", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }

                // Center Transport Buttons (hidden while Error card is shown so controls never overlap)
                if (playerState.errorMessage == null) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("player_prev_button")
                                .size(52.dp)
                                .clip(CircleShape)
                                .tvClickable(shape = CircleShape, focusedScale = 1.1f) {
                                    if (isLive) onStepChannel(-1) else playerController.seekBy(-10_000L)
                                    interactionTick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Rounded.SkipPrevious else Icons.Rounded.Replay10,
                                contentDescription = if (isLive) "Previous channel" else "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .testTag("player_play_pause_button")
                                .focusRequester(playPauseFocusRequester)
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                .tvClickable(shape = CircleShape, focusedScale = 1.08f) {
                                    playerController.togglePlayPause()
                                    interactionTick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .testTag("player_next_button")
                                .size(52.dp)
                                .clip(CircleShape)
                                .tvClickable(shape = CircleShape, focusedScale = 1.1f) {
                                    if (isLive) onStepChannel(1) else playerController.seekBy(10_000L)
                                    interactionTick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Rounded.SkipNext else Icons.Rounded.Forward10,
                                contentDescription = if (isLive) "Next channel" else "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                // Bottom Controls Block (zero-overlap popovers render ABOVE seek bar)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Popover Menu (intercepts clicks so taps don't bleed through)
                    AnimatedVisibility(
                        visible = activeMenu != PlayerMenuType.NONE,
                        enter = fadeIn(tween(200)) + scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.96f),
                        exit = fadeOut(tween(150)) + scaleOut(tween(160), targetScale = 0.97f)
                    ) {
                        PlayerPopoverMenu(
                            menuType = activeMenu,
                            playerState = playerState,
                            channels = channels,
                            firstItemFocusRequester = popoverFocusRequester,
                            onSelectTrack = { track ->
                                playerController.selectTrack(track)
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onAutoTrack = { trackType ->
                                playerController.clearTrackOverride(trackType)
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onDisableSubtitles = {
                                playerController.disableTrackType(C.TRACK_TYPE_TEXT)
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onLoadSubtitleFile = {
                                subtitlePickerLauncher.launch(
                                    arrayOf(
                                        "*/*",
                                        "application/x-subrip",
                                        "text/vtt",
                                        "text/x-ssa",
                                        "text/plain",
                                        "application/zip"
                                    )
                                )
                            },
                            onOpenSubtitleUrlDialog = {
                                activeMenu = PlayerMenuType.NONE
                                showSubtitleUrlDialog = true
                                interactionTick++
                            },
                            onSearchOnlineSubtitles = {
                                val searchUrl = buildOpenSubtitlesUrl(req?.title.orEmpty())
                                val launched = runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl))
                                    context.startActivity(intent)
                                }.isSuccess
                                if (!launched) {
                                    subtitleToast = "No web browser found to open OpenSubtitles."
                                    subtitleToastTick++
                                }
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onRemoveExternalSubtitle = {
                                playerController.removeExternalSubtitle()
                                subtitleToast = "Custom subtitle removed."
                                subtitleToastTick++
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onSelectAspect = { mode ->
                                playerController.setAspectMode(mode)
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            },
                            onSelectChannel = { ch ->
                                onSelectChannel(ch)
                                activeMenu = PlayerMenuType.NONE
                                interactionTick++
                            }
                        )
                    }

                    // Netflix-style #E50914 Seek Bar (hidden/static for pure live streams)
                    if (!isLive && playerState.durationMs > 0L) {
                AnimatedVisibility(
                    visible = isSeeking,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .testTag("player_seek_bubble")
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(0.5.dp, glass.borderStrong, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${formatDuration(playerState.positionMs)} / ${formatDuration(playerState.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formatDuration(playerState.positionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                modifier = Modifier.widthIn(min = 44.dp)
                            )
                            // Patch 14: custom round-dot thumb. Material3's
                            // default thumb is a vertical red bar - Rizwan
                            // circled it on device. Dot centred on track,
                            // grows a lil while scrubbing; track shows
                            // played (red) vs buffered (bright) vs rest.
                            Slider(
                                value = playerState.positionMs.toFloat().coerceIn(0f, playerState.durationMs.toFloat()),
                                onValueChange = { pos ->
                                    isSeeking = true
                                    interactionTick++
                                    playerController.seekTo(pos.toLong())
                                },
                                onValueChangeFinished = { isSeeking = false },
                                valueRange = 0f..playerState.durationMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = glass.seekBarRed,
                                    activeTrackColor = glass.seekBarRed,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                                ),
                                thumb = {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isSeeking) 20.dp else 16.dp)
                                            .shadow(4.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(glass.seekBarRed, CircleShape)
                                            .border(2.dp, Color.White, CircleShape)
                                    )
                                },
                                track = { sliderState ->
                                    val range = sliderState.valueRange
                                    val span = (range.endInclusive - range.start).coerceAtLeast(1f)
                                    val playedFrac = ((sliderState.value - range.start) / span).coerceIn(0f, 1f)
                                    val bufferedFrac = (playerState.bufferedMs.toFloat() / span).coerceIn(0f, 1f)
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color.White.copy(alpha = 0.28f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(maxWidth * bufferedFrac)
                                                .fillMaxHeight()
                                                .background(Color.White.copy(alpha = 0.55f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(maxWidth * playedFrac)
                                                .fillMaxHeight()
                                                .background(glass.seekBarRed)
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_seek_bar")
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (keyEvent.key) {
                                            Key.DirectionLeft -> {
                                                playerController.seekBy(-10_000L)
                                                interactionTick++
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                playerController.seekBy(10_000L)
                                                interactionTick++
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                            )
                            Text(
                                text = formatDuration(playerState.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.widthIn(min = 44.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(glass.seekBarRed)
                        )
                    }

                    // Bottom Action Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerActionButton(
                            icon = Icons.Rounded.ClosedCaption,
                            label = "Subtitles",
                            active = activeMenu == PlayerMenuType.SUBTITLES,
                            onClick = {
                                activeMenu = if (activeMenu == PlayerMenuType.SUBTITLES) PlayerMenuType.NONE else PlayerMenuType.SUBTITLES
                                interactionTick++
                            }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.Audiotrack,
                            label = "Audio",
                            active = activeMenu == PlayerMenuType.AUDIO,
                            onClick = {
                                activeMenu = if (activeMenu == PlayerMenuType.AUDIO) PlayerMenuType.NONE else PlayerMenuType.AUDIO
                                interactionTick++
                            }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.HighQuality,
                            label = "Quality",
                            active = activeMenu == PlayerMenuType.QUALITY,
                            onClick = {
                                activeMenu = if (activeMenu == PlayerMenuType.QUALITY) PlayerMenuType.NONE else PlayerMenuType.QUALITY
                                interactionTick++
                            }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.AspectRatio,
                            label = playerState.aspectMode.label,
                            active = activeMenu == PlayerMenuType.ASPECT,
                            onClick = {
                                activeMenu = if (activeMenu == PlayerMenuType.ASPECT) PlayerMenuType.NONE else PlayerMenuType.ASPECT
                                interactionTick++
                            }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            label = "PiP",
                            active = false,
                            onClick = onEnterPip
                        )
                        PlayerActionButton(
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = "Favorite",
                            active = isFavorite,
                            tintOverride = if (isFavorite) glass.liveRed else null,
                            onClick = {
                                onToggleFavorite()
                                interactionTick++
                            }
                        )
                    }
                }
            }
        }

        // Error card (rendered above gesture zones and controls overlay so it is crisp and clickable)
        if (playerState.errorMessage != null && !isInPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.90f))
                    .border(0.5.dp, glass.liveRed, RoundedCornerShape(16.dp))
                    .clickable(enabled = false) {}
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Playback Error",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.liveRed,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = playerState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier
                        .testTag("player_retry_button")
                        .focusRequester(retryFocusRequester)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(glass.seekBarRed)
                        .tvClickable(shape = RoundedCornerShape(24.dp), focusedScale = 1.05f) { playerController.retry() }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Retry Stream", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }

        // Netflix-style borderless Brightness bar (left edge — shows while controls visible or swiping)
        AnimatedVisibility(
            visible = !isInPipMode && (controlsVisible || brightnessHudVisible),
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(320, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 26.dp)
        ) {
            val briIcon = when {
                brightness < 0.34f -> Icons.Rounded.BrightnessLow
                brightness < 0.68f -> Icons.Rounded.BrightnessMedium
                else -> Icons.Rounded.BrightnessHigh
            }
            NetflixEdgeBar(
                contentDescription = "Brightness",
                icon = briIcon,
                value = brightness,
                showPercent = draggingBrightness || brightnessHudVisible,
                onDragStart = {
                    draggingBrightness = true
                    brightnessHudVisible = true
                    brightnessHudTick++
                    interactionTick++
                },
                onDragEnd = { draggingBrightness = false },
                onValueChange = { v ->
                    interactionTick++
                    applyBrightness(v)
                }
            )
        }

        // Netflix-style borderless Volume bar (right edge — shows while controls visible or swiping)
        AnimatedVisibility(
            visible = !isInPipMode && (controlsVisible || volumeHudVisible),
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(320, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 26.dp)
        ) {
            val volIcon = when {
                volume <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                volume < 0.50f -> Icons.AutoMirrored.Rounded.VolumeDown
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            }
            NetflixEdgeBar(
                contentDescription = "Volume",
                icon = volIcon,
                value = volume,
                showPercent = draggingVolume || volumeHudVisible,
                onDragStart = {
                    draggingVolume = true
                    volumeHudVisible = true
                    volumeHudTick++
                    interactionTick++
                },
                onDragEnd = { draggingVolume = false },
                onValueChange = { v ->
                    interactionTick++
                    applyVolume(v)
                }
            )
        }

        // Subtitle status toast pill (loaded / error / removed)
        AnimatedVisibility(
            visible = !isInPipMode && (subtitleToast != null || subtitleBusy),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(glass.menuSurface)
                    .border(0.5.dp, glass.borderStrong, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (subtitleBusy) {
                    CircularProgressIndicator(
                        color = glass.linkCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Loading subtitle...", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                } else {
                    Icon(Icons.Rounded.ClosedCaption, null, tint = glass.linkCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = subtitleToast.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Custom Subtitle URL Loader Dialog
        if (showSubtitleUrlDialog && !isInPipMode) {
            SubtitleUrlDialog(
                playerController = playerController,
                onLoaded = { sub ->
                    showSubtitleUrlDialog = false
                    playerController.attachExternalSubtitle(sub)
                    subtitleToast = "Loaded: ${sub.label}"
                    subtitleToastTick++
                    interactionTick++
                },
                onDismiss = {
                    showSubtitleUrlDialog = false
                    interactionTick++
                }
            )
        }
    }
}

@Composable
private fun NetflixEdgeBar(
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Float,
    showPercent: Boolean,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val smoothValue by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "netflixEdgeBarFill"
    )
    var trackHeightPx by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = modifier
            .width(48.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val yFraction = 1f - (offset.y / trackHeightPx).coerceIn(0f, 1f)
                    onValueChange(yFraction)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val yFraction = 1f - (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                        onValueChange(yFraction)
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .size(20.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
        )

        Box(
            modifier = Modifier
                .height(148.dp)
                .width(4.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.24f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(smoothValue.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
            )
        }

        AnimatedVisibility(
            visible = showPercent,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(220))
        ) {
            Text(
                text = "${(smoothValue * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    tintOverride: Color? = null,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val tint = tintOverride ?: if (active) glass.linkCyan else Color.White
    Row(
        modifier = Modifier
            // Batch 4 (#20): expose as a button to TalkBack; the visible
            // label doubles as the content description.
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .tvClickable(shape = RoundedCornerShape(16.dp), focusedScale = 1.05f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@Composable
private fun PlayerPopoverMenu(
    menuType: PlayerMenuType,
    playerState: PlayerUiState,
    channels: List<LiveChannelEntity>,
    firstItemFocusRequester: FocusRequester,
    onSelectTrack: (TrackOption) -> Unit,
    onAutoTrack: (Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onLoadSubtitleFile: () -> Unit,
    onOpenSubtitleUrlDialog: () -> Unit,
    onSearchOnlineSubtitles: () -> Unit,
    onRemoveExternalSubtitle: () -> Unit,
    onSelectAspect: (PlayerAspectMode) -> Unit,
    onSelectChannel: (LiveChannelEntity) -> Unit
) {
    val glass = LocalBeamGlass.current
    // Patch 14: compact frost popover, sized to content, centred.
    // Was a full-width tall sheet with small text and "Active"
    // clipped at the edge; over video it is always dark frost
    // (cinema chrome), whatever the app light/dark theme.
    val menuMaxHeight = if (menuType == PlayerMenuType.SUBTITLES) 224.dp else 196.dp
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Column(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 440.dp)
            .fillMaxWidth(0.62f)
            .heightIn(max = menuMaxHeight)
            .shadow(18.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF21C2638),
                        Color(0xF2111826)
                    )
                ),
                RoundedCornerShape(18.dp)
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(enabled = false) {}
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val title = when (menuType) {
            PlayerMenuType.CHANNELS -> "Switch Channel"
            PlayerMenuType.SUBTITLES -> "Subtitles"
            PlayerMenuType.AUDIO -> "Audio Tracks"
            PlayerMenuType.QUALITY -> "Video Quality"
            PlayerMenuType.ASPECT -> "Aspect Ratio"
            PlayerMenuType.NONE -> ""
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.heightIn(max = menuMaxHeight - 44.dp)
        ) {
            when (menuType) {
                PlayerMenuType.CHANNELS -> {
                    // Batch 4 (#18): LazyColumn only composes visible
                    // rows, so the old take(80) cap just hid channels.
                    val list = channels
                    items(list.size, key = { list[it].streamId }) { idx ->
                        val ch = list[idx]
                        val active = ch.streamId.toString() == playerState.currentRequest?.contentId
                        PopoverRow(
                            text = "${ch.num} · ${ch.name}",
                            selected = active,
                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                            onClick = { onSelectChannel(ch) }
                        )
                    }
                }
                PlayerMenuType.SUBTITLES -> {
                    val extSub = playerState.externalSubtitle
                    item(key = "sub_load_file") {
                        PopoverRow(
                            text = "Load Subtitle from Device (.srt / .vtt / .ass)",
                            selected = false,
                            leadingIcon = Icons.Rounded.FolderOpen,
                            badgeText = "Browse",
                            modifier = Modifier
                                .testTag("subtitle_load_file_button")
                                .focusRequester(firstItemFocusRequester),
                            onClick = onLoadSubtitleFile
                        )
                    }
                    item(key = "sub_load_url") {
                        PopoverRow(
                            text = "Load Subtitle from Direct URL (.srt / .vtt / .zip)",
                            selected = false,
                            leadingIcon = Icons.Rounded.Link,
                            badgeText = "URL",
                            modifier = Modifier.testTag("subtitle_load_url_button"),
                            onClick = onOpenSubtitleUrlDialog
                        )
                    }
                    item(key = "sub_search_online") {
                        PopoverRow(
                            text = "Search Online Subtitles (OpenSubtitles)",
                            selected = false,
                            leadingIcon = Icons.Rounded.Public,
                            badgeText = "Web",
                            modifier = Modifier.testTag("subtitle_search_online_button"),
                            onClick = onSearchOnlineSubtitles
                        )
                    }
                    if (extSub != null) {
                        item(key = "sub_remove_ext") {
                            PopoverRow(
                                text = "Custom: ${extSub.label}",
                                selected = true,
                                leadingIcon = Icons.Rounded.Delete,
                                badgeText = "Remove",
                                modifier = Modifier.testTag("subtitle_remove_custom_button"),
                                onClick = onRemoveExternalSubtitle
                            )
                        }
                    }
                    item(key = "sub_off") {
                        PopoverRow(
                            text = "Off",
                            selected = extSub == null && playerState.subtitleTracks.none { it.selected },
                            onClick = onDisableSubtitles
                        )
                    }
                    items(playerState.subtitleTracks, key = { it.id }) { t ->
                        PopoverRow(t.label, t.selected) { onSelectTrack(t) }
                    }
                }
                PlayerMenuType.AUDIO -> {
                    item(key = "audio_auto") {
                        PopoverRow(
                            text = "Auto (Default)",
                            selected = playerState.audioTracks.none { it.selected },
                            modifier = Modifier.focusRequester(firstItemFocusRequester)
                        ) { onAutoTrack(C.TRACK_TYPE_AUDIO) }
                    }
                    items(playerState.audioTracks, key = { it.id }) { t ->
                        PopoverRow(t.label, t.selected) { onSelectTrack(t) }
                    }
                }
                PlayerMenuType.QUALITY -> {
                    item(key = "quality_auto") {
                        PopoverRow(
                            text = "Auto Adaptive",
                            selected = playerState.videoTracks.none { it.selected },
                            modifier = Modifier.focusRequester(firstItemFocusRequester)
                        ) { onAutoTrack(C.TRACK_TYPE_VIDEO) }
                    }
                    items(playerState.videoTracks, key = { it.id }) { t ->
                        PopoverRow(t.label, t.selected) { onSelectTrack(t) }
                    }
                }
                PlayerMenuType.ASPECT -> {
                    val modes = PlayerAspectMode.entries
                    items(modes.size) { idx ->
                        val mode = modes[idx]
                        PopoverRow(
                            text = mode.label,
                            selected = mode == playerState.aspectMode,
                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier
                        ) { onSelectAspect(mode) }
                    }
                }
                PlayerMenuType.NONE -> {}
            }
        }
    }
    }
}

@Composable
private fun PopoverRow(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    val glass = LocalBeamGlass.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) glass.accentFill
                else Color.White.copy(alpha = 0.07f)
            )
            .tvClickable(shape = RoundedCornerShape(12.dp), focusedScale = 1.02f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) Color.White else glass.linkCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val tag = badgeText ?: if (selected) "Active" else null
        if (tag != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                if (selected && badgeText == null) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SubtitleUrlDialog(
    playerController: StreamPlayerController,
    onLoaded: (com.example.player.ExternalSubtitle) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalBeamGlass.current
    val scope = rememberCoroutineScope()
    val inputFocus = remember { FocusRequester() }
    var urlText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { inputFocus.requestFocus() }
    }

    val submit: () -> Unit = {
        if (!loading) {
            loading = true
            errorMsg = null
            scope.launch {
                val res = playerController.downloadSubtitleFromUrl(urlText)
                loading = false
                res.onSuccess(onLoaded).onFailure { err ->
                    errorMsg = err.message ?: "Failed to download subtitle."
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .clip(RoundedCornerShape(24.dp))
                .background(glass.menuSurface)
                .border(0.5.dp, glass.borderStrong, RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ClosedCaption, null, tint = glass.linkCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Load Subtitle from URL",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .tvClickable(shape = CircleShape, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = glass.textPrimary)
                }
            }

            Text(
                text = "Paste a direct HTTPS/HTTP link to a .srt, .vtt, .ass, .ssa, or .zip subtitle file (max 5 MB).",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            OutlinedTextField(
                value = urlText,
                onValueChange = {
                    urlText = it
                    errorMsg = null
                },
                singleLine = true,
                placeholder = { Text("https://example.com/movie.srt", color = glass.textPlaceholder) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.linkCyan,
                    unfocusedBorderColor = glass.borderStrong,
                    focusedTextColor = glass.textPrimary,
                    unfocusedTextColor = glass.textPrimary,
                    cursorColor = glass.linkCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subtitle_url_input")
                    .focusRequester(inputFocus)
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.liveRed
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .testTag("subtitle_url_cancel_button")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.searchFill)
                        .tvClickable(shape = RoundedCornerShape(16.dp), onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                }

                Row(
                    modifier = Modifier
                        .testTag("subtitle_url_load_button")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.accentFill)
                        .tvClickable(shape = RoundedCornerShape(16.dp), enabled = !loading && urlText.isNotBlank(), onClick = submit)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (loading) "Downloading..." else "Load Subtitle",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
        } else null
    }
}.getOrNull() ?: uri.lastPathSegment

private fun buildOpenSubtitlesUrl(rawTitle: String): String {
    val cleaned = rawTitle
        .replace(Regex("\\[[^\\]]*]|\\([^)]*(?:4K|UHD|FHD|HD|HEVC|1080p|720p|EN|ENG|AR|FR|ES|MULTI)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\b(4K|UHD|FHD|HD|HEVC|H265|H264|VIP|RAW)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("[:|]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { rawTitle.trim() }
    val encoded = runCatching { URLEncoder.encode(cleaned, "UTF-8") }.getOrDefault(cleaned)
    return "https://www.opensubtitles.org/en/search2/sublanguageid-all/moviename-$encoded"
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
