package com.example.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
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

/**
 * Liquid Glass specular sheen for glass surfaces.
 *
 * AGSL tier (API 33+): a RuntimeShader paints the two things that make
 * Apple's material read as glass rather than tinted plastic — a bright
 * specular falloff from the top edge (light catching the rim) and a
 * faint diagonal refraction streak. Lower tiers get the same idea as a
 * plain vertical gradient, so the look degrades gracefully instead of
 * disappearing. This shades the surface itself; it does not sample the
 * backdrop (that needs a recorded layer), so it stays cheap enough to
 * run on every panel, including over live video.
 */
@Composable
fun Modifier.beamGlassSheen(): Modifier {
    val tier = remember { resolveBeamGlassTier() }
    val shader = remember(tier) {
        if (tier == BeamGlassTier.AGSL_REAL &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            RuntimeShader(BEAM_GLASS_AGSL)
        } else {
            null
        }
    }
    return this.drawWithContent {
        drawContent()
        if (shader != null) {
            shader.setFloatUniform("size", size.width, size.height)
            drawRect(brush = ShaderBrush(shader))
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.03f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.45f
                )
            )
        }
    }
}

private const val BEAM_GLASS_AGSL = """
    uniform float2 size;
    half4 main(float2 coord) {
        float2 uv = coord / size;
        float top = pow(clamp(1.0 - uv.y, 0.0, 1.0), 3.0) * 0.13;
        float diag = smoothstep(0.85, 0.0, abs(uv.x + uv.y * 0.35 - 0.45)) * 0.05;
        float rim = smoothstep(0.0, 0.012, uv.y);
        float a = (top + diag) * rim;
        return half4(1.0, 1.0, 1.0, a);
    }
"""
