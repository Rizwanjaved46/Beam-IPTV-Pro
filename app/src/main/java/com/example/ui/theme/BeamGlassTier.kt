package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Rendering tiers for BeamGlass surfaces (V2.6).
 * - API 33+: AGSL real glass shaders
 * - API 31-32: RenderEffect blur
 * - API 24-30: Frosted alpha + crisp border fallback
 * - Weak TV / low-RAM: Lightweight scrim for locked 60fps scrolling
 */
enum class BeamGlassTier {
    AGSL_REAL,
    RENDER_EFFECT_BLUR,
    FROSTED_FALLBACK,
    WEAK_TV_LIGHT
}

fun resolveBeamGlassTier(
    sdkInt: Int = Build.VERSION.SDK_INT,
    isLowRamOrWeakTv: Boolean = false
): BeamGlassTier = when {
    isLowRamOrWeakTv -> BeamGlassTier.WEAK_TV_LIGHT
    sdkInt >= Build.VERSION_CODES.TIRAMISU -> BeamGlassTier.AGSL_REAL
    sdkInt >= Build.VERSION_CODES.S -> BeamGlassTier.RENDER_EFFECT_BLUR
    else -> BeamGlassTier.FROSTED_FALLBACK
}

/**
 * Spring-driven press physics for interactive glass surfaces.
 */
@Composable
fun Modifier.beamPressPhysics(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "beamPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
