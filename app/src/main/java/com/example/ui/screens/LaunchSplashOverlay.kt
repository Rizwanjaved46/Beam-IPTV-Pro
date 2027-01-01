package com.example.ui.screens

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cine IPTV launch (Patch 18, Rizwan video findings).
 *
 * Patch 17's flying settle into the header glitched on device:
 * the estimated landing spot missed, so the lockup landed
 * beside the header logo and the exit crossfade showed both.
 * The system splash icon also rendered huge/partial and the
 * radial field read as a navy band against the window.
 *
 * Patch 18 simplifies to a seamless, premium sequence with no
 * flying logo and no duplicate:
 *
 *  1. System splash (Patch 19): BLANK solid #070C24, no mark -
 *     Rizwan: "launch must start as landscape blank, then logo
 *     animation, then transition to home page".
 *  2. First app frame: the SAME solid #070C24 field, full
 *     screen, no gradient band, in every theme (launch is
 *     always navy, like a cinema ident) - so system splash ->
 *     app launch is one continuous surface.
 *  3. The ribbon play draws in left-to-right with a soft halo,
 *     "Cine IPTV" fades/slides in beside it, short hold.
 *  4. The whole overlay (field + lockup together) fades out
 *     in place at centre; the header logo underneath is only
 *     revealed by that single fade. Nothing flies, nothing
 *     lands, nothing duplicates.
 *
 * Timeline stays gated on a landscape configuration: while the
 * window is still rotating from portrait only the solid field
 * shows (identical to the system splash), never a sideways
 * lockup. A 1.5s fallback starts anyway on a window that never
 * rotates so launch can never stick. TV / reduced motion:
 * plain fade in, hold, fade out. Tap skips with a quick fade.
 */
@Composable
fun LaunchSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // No AnimatedVisibility exit animation: the overlay fades
    // itself out (field + lockup as one) and only then calls
    // onFinished, so removal happens at alpha 0 - no second
    // fade, no pop, no duplicate header logo.
    AnimatedVisibility(
        visible = visible,
        exit = ExitTransition.None,
        modifier = modifier.fillMaxSize()
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val isTv = remember(context) {
            val uiModeManager = context.getSystemService(
                Context.UI_MODE_SERVICE
            ) as? UiModeManager
            uiModeManager?.currentModeType ==
                Configuration.UI_MODE_TYPE_TELEVISION
        }
        val reducedMotion = remember(context) {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }
        val simple = isTv || reducedMotion

        val configuration = LocalConfiguration.current
        val isLandscape =
            configuration.screenWidthDp > configuration.screenHeightDp
        var timelineReady by remember { mutableStateOf(false) }
        LaunchedEffect(isLandscape) {
            if (isLandscape) timelineReady = true
        }
        LaunchedEffect(Unit) {
            delay(1500L)
            timelineReady = true
        }

        val playReveal = remember { Animatable(0f) }
        val glow = remember { Animatable(0f) }
        val textIn = remember { Animatable(0f) }
        val overlayAlpha = remember { Animatable(1f) }
        var finishing by remember { mutableStateOf(false) }

        suspend fun fadeOutAndFinish(durationMs: Int) {
            if (finishing) return
            finishing = true
            overlayAlpha.animateTo(
                0f,
                tween(durationMs, easing = FastOutSlowInEasing)
            )
            onFinished()
        }

        LaunchedEffect(timelineReady) {
            if (!timelineReady) return@LaunchedEffect
            // Blank navy beat first (landscape, nothing on
            // screen), then the logo animation begins.
            delay(350L)
            if (simple) {
                playReveal.snapTo(1f)
                textIn.snapTo(1f)
                delay(900L)
                fadeOutAndFinish(240)
                return@LaunchedEffect
            }
            launch {
                playReveal.animateTo(
                    1f,
                    tween(520, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            launch {
                glow.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                glow.animateTo(0.45f, tween(520, easing = FastOutSlowInEasing))
            }
            launch {
                delay(260L)
                textIn.animateTo(
                    1f,
                    tween(440, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            // Hold so the lockup registers, then one clean
            // fade-out at centre, revealing Home (initial tab).
            // Total ~0.35 blank + 1.50 hold + 280ms fade.
            delay(1500L)
            fadeOutAndFinish(280)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = overlayAlpha.value }
                // Solid field, exactly the system-splash /
                // window-background colour: no radial band, no
                // letterbox edge, any theme, any rotation.
                .background(Color(0xFF070C24))
                .testTag("launch_splash_overlay")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        scope.launch { fadeOutAndFinish(140) }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Soft halo behind the play mark only.
                Box(
                    modifier = Modifier
                        .size(300.dp)
                        .graphicsLayer {
                            alpha = glow.value * 0.34f
                            val s = 0.8f + 0.2f * glow.value
                            scaleX = s
                            scaleY = s
                            translationX = -118.dp.toPx()
                        }
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0977FF).copy(alpha = 0.55f),
                                    Color(0xFF0977FF).copy(alpha = 0f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .width(342.dp)
                        .height(108.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.cine_play),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(102.dp)
                            .height(108.dp)
                            .graphicsLayer {
                                val s = 0.94f + 0.06f * playReveal.value
                                scaleX = s
                                scaleY = s
                            }
                            .drawWithContent {
                                val revealWidth =
                                    size.width * playReveal.value
                                if (revealWidth > 0f) {
                                    with(drawContext.canvas) {
                                        save()
                                        clipRect(
                                            0f, 0f,
                                            revealWidth, size.height
                                        )
                                        drawContent()
                                        restore()
                                    }
                                }
                            }
                    )
                    // Always the light-text variant: the launch
                    // field is always navy (see header).
                    Image(
                        painter = painterResource(
                            id = R.drawable.cine_text_dark
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(240.dp)
                            .height(108.dp)
                            .graphicsLayer {
                                alpha = textIn.value
                                translationX =
                                    -14.dp.toPx() * (1f - textIn.value)
                            }
                    )
                }
            }
        }
    }
}
