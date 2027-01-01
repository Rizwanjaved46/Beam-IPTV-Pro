package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Beam Animated Nav icons — exact vector paths locked 2026-12-31
 * (Beam Animated Nav Final Spec). 24x24 viewBox, thin stroke 1.1
 * everywhere except Live TV 1.6 in both states, round caps/joins.
 * Drawn on Canvas from the spec path strings so geometry is the
 * spec geometry, not a redrawn approximation.
 */
enum class BeamNavGlyph {
    HOME, LIVE_TV, MOVIES, SERIES, FAVS, SETTINGS, REFRESH, PROFILE
}

object BeamNavIconPaths {
    // Home: rounded outline; filled even-odd, door notch traced in
    // base path, hollow bird hole (12, 9.5) r2.2 selected only.
    const val HOME_OUTLINE =
        "M4.2 9.6 Q3.5 10.1 3.5 11 V19.5 Q3.5 21 5 21 H8.2 Q9.5 21 9.5 19.7 V15.5 " +
        "Q9.5 14 11 14 H13 Q14.5 14 14.5 15.5 V19.7 Q14.5 21 15.8 21 H19 " +
        "Q20.5 21 20.5 19.5 V11 Q20.5 10.1 19.8 9.6 L12.9 4.1 Q12 3.4 11.1 4.1 Z"
    const val HOME_FILLED =
        "M11.1 3.4 Q12 2.7 12.9 3.4 L20.1 9.1 Q21 9.8 21 11 V19.5 Q21 22 18.5 22 " +
        "H15.8 Q14.5 22 14.5 20.7 V16 Q14.5 14.5 13 14.5 H11 Q9.5 14.5 9.5 16 " +
        "V20.7 Q9.5 22 8.2 22 H5.5 Q3 22 3 19.5 V11 Q3 9.8 3.9 9.1 Z " +
        "M12 7.3a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z"

    // Live TV radar arcs (1.6 both states); core drawn as circle.
    const val LIVE_ARCS =
        "M7.5 7.5a6.4 6.4 0 0 0 0 9 M16.5 7.5a6.4 6.4 0 0 1 0 9 " +
        "M4.8 4.8a10.2 10.2 0 0 0 0 14.4 M19.2 4.8a10.2 10.2 0 0 1 0 14.4"

    // Movies ticket; four perforation dots drawn as circles.
    const val MOVIES_OUTLINE =
        "M3 8a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v2a2.5 2.5 0 0 0 0 5v1a2 2 0 0 1-2 2" +
        "H5a2 2 0 0 1-2-2v-1a2.5 2.5 0 0 0 0-5z"
    // Split pieces: sidewise split at x15.5, matching round zig-zag
    // ends (left edge spec curve, right edge complementary reverse).
    const val MOVIES_LEFT =
        "M3 8a2 2 0 0 1 2-2h10.5v0 " +
        "Q16.3 7.5 15.5 9 Q14.7 10.5 15.5 12 Q16.3 13.5 15.5 15 Q14.7 16.5 15.5 18 " +
        "H5a2 2 0 0 1-2-2v-1a2.5 2.5 0 0 0 0-5z"
    const val MOVIES_RIGHT =
        "M15.5 6H19a2 2 0 0 1 2 2v2a2.5 2.5 0 0 0 0 5v1a2 2 0 0 1-2 2h-3.5 " +
        "Q14.7 16.5 15.5 15 Q16.3 13.5 15.5 12 Q14.7 10.5 15.5 9 Q16.3 7.5 15.5 6z"

    // Series: empty frame inactive; filled + centred play selected.
    const val SERIES_OUTLINE =
        "M6.5 4.2h11 M9 20.8h6 " +
        "M5.5 6.8h13a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z"
    const val SERIES_FILLED =
        "M6.5 4.2h11v1.6h-11z M9 20.8h6v-1.6H9z " +
        "M5.5 6.8h13a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z " +
        "M10.55 9.65 a0.55 0.55 0 0 0 -0.83 0.47 v3.76 a0.55 0.55 0 0 0 0.83 0.47 " +
        "l3.18 -1.88 a0.55 0.55 0 0 0 0 -0.94 l-3.18 -1.88 z"

    const val FAVS_HEART =
        "M12 20.3S4.7 15.7 3.6 10.9C2.8 7.5 5.1 4.8 8.2 4.8c1.6 0 3 .8 3.8 2 " +
        ".8-1.2 2.2-2 3.8-2 3.1 0 5.4 2.7 4.6 6.1C19.3 15.7 12 20.3 12 20.3z"

    const val SETTINGS_OUTLINE =
        "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06" +
        "a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09" +
        "A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83" +
        "l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09" +
        "A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83" +
        "l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09" +
        "a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83" +
        "l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09" +
        "a1.65 1.65 0 0 0-1.51 1z"
    const val SETTINGS_FILLED =
        "M12 1.25c-1.1 0-2 .9-2 2v.09c0 .64-.38 1.22-.97 1.47-.59.25-1.27.11-1.72-.34" +
        "l-.06-.06a2 2 0 0 0-2.83 2.83l.06.06c.45.45.59 1.13.34 1.72-.25.59-.83.97-1.47.97" +
        "h-.1c-1.1 0-2 .9-2 2s.9 2 2 2h.1c.64 0 1.22.38 1.47.97.25.59.11 1.27-.34 1.72" +
        "l-.06.06a2 2 0 0 0 2.83 2.83l.06-.06c.45-.45 1.13-.59 1.72-.34.59.25.97.83.97 1.47" +
        "v.1c0 1.1.9 2 2 2s2-.9 2-2v-.1c0-.64.38-1.22.97-1.47.59-.25 1.27-.11 1.72.34" +
        "l.06.06a2 2 0 0 0 2.83-2.83l-.06-.06c-.45-.45-.59-1.13-.34-1.72.25-.59.83-.97 1.47-.97" +
        "h.1c1.1 0 2-.9 2-2s-.9-2-2-2h-.1c-.64 0-1.22-.38-1.47-.97-.25-.59-.11-1.27.34-1.72" +
        "l.06-.06a2 2 0 0 0-2.83-2.83l-.06.06c-.45.45-1.13.59-1.72.34-.59-.25-.97-.83-.97-1.47" +
        "v-.09c0-1.1-.9-2-2-2zm0 7.5a3.25 3.25 0 1 0 0 6.5 3.25 3.25 0 0 0 0-6.5z"

    // Refresh: arrows flipped, arrowheads point clockwise.
    const val REFRESH =
        "M4 11A8.1 8.1 0 0 1 19.5 9M20 5v4h-4 " +
        "M20 13a8.1 8.1 0 0 1-15.5 2m-.5 4v-4h4"

    const val PROFILE_OUTLINE =
        "M5.8 19.2a7 7 0 0 1 12.4 0"
    const val PROFILE_FILLED =
        "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z " +
        "M12 6.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z " +
        "M5.8 19.2a7 7 0 0 1 12.4 0l-1.4 1.6a7.5 7.5 0 0 0-9.6 0z"
}

private fun parsePath(data: String, evenOdd: Boolean = false): Path =
    PathParser().parsePathString(data).toPath().apply {
        if (evenOdd) fillType = PathFillType.EvenOdd
    }

/**
 * Draws one nav glyph. [selected] crossfades outline -> filled for
 * glyphs that have both drawings (caller animates [fillAlpha]).
 * [moviesSplit] 0 = complete ticket, 1 = fully split sideways;
 * the caller animates split -> join -> normal on selection.
 */
@Composable
fun BeamNavIcon(
    glyph: BeamNavGlyph,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    fillAlpha: Float = if (selected) 1f else 0f,
    moviesSplit: Float = 0f
) {
    val paths = remember(glyph) { glyphPaths(glyph) }
    Canvas(modifier = modifier) {
        val scale = size.minDimension / 24f
        val strokeWidth = (if (glyph == BeamNavGlyph.LIVE_TV) 1.6f else 1.1f) * scale
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        fun drawScaled(path: Path, filled: Boolean, alpha: Float, dx: Float = 0f) {
            if (alpha <= 0f) return
            translate(left = dx * scale) {
                // Scale viewport -> canvas via path transform copy.
                val scaled = Path().apply {
                    // addPath does not copy fillType: without this the
                    // EvenOdd cutouts (Settings centre hole, Profile
                    // head/shoulders, Home bird hole, Series play)
                    // render as solid blobs under NonZero winding.
                    fillType = path.fillType
                    addPath(path)
                    transform(
                        androidx.compose.ui.graphics.Matrix().apply {
                            scale(scale, scale, 1f)
                        }
                    )
                }
                if (filled) {
                    drawPath(scaled, tint, alpha = alpha)
                } else {
                    drawPath(scaled, tint, alpha = alpha, style = stroke)
                }
            }
        }
        when (glyph) {
            BeamNavGlyph.LIVE_TV -> {
                drawScaled(paths.outline, filled = false, alpha = 1f)
                val r = (if (selected) 2.6f else 2.2f) * scale
                drawCircle(tint, radius = r, center = Offset(12f * scale, 12f * scale))
            }
            BeamNavGlyph.MOVIES -> {
                if (moviesSplit > 0.01f) {
                    val gap = 1.4f * moviesSplit
                    drawScaled(paths.left!!, filled = false, alpha = 1f, dx = -gap)
                    drawScaled(paths.right!!, filled = false, alpha = 1f, dx = gap)
                } else {
                    drawScaled(paths.outline, filled = false, alpha = 1f)
                }
                // Four perforation dots, visible in every state.
                val dotAlpha = 1f - moviesSplit.coerceIn(0f, 1f)
                if (dotAlpha > 0f) {
                    listOf(8.4f, 10.8f, 13.2f, 15.6f).forEach { cy ->
                        drawCircle(
                            tint,
                            radius = 0.55f * scale,
                            center = Offset(15.5f * scale, cy * scale),
                            alpha = dotAlpha
                        )
                    }
                }
            }
            BeamNavGlyph.SETTINGS -> {
                drawScaled(paths.outline, filled = false, alpha = 1f - fillAlpha)
                drawCircle(
                    tint,
                    radius = 3f * scale,
                    center = Offset(12f * scale, 12f * scale),
                    alpha = 1f - fillAlpha,
                    style = stroke
                )
                paths.filled?.let { drawScaled(it, filled = true, alpha = fillAlpha) }
            }
            BeamNavGlyph.PROFILE -> {
                drawScaled(paths.outline, filled = false, alpha = 1f - fillAlpha)
                drawCircle(
                    tint,
                    radius = 9f * scale,
                    center = Offset(12f * scale, 12f * scale),
                    alpha = 1f - fillAlpha,
                    style = stroke
                )
                drawCircle(
                    tint,
                    radius = 3.2f * scale,
                    center = Offset(12f * scale, 10f * scale),
                    alpha = 1f - fillAlpha,
                    style = stroke
                )
                paths.filled?.let { drawScaled(it, filled = true, alpha = fillAlpha) }
            }
            BeamNavGlyph.FAVS -> {
                drawScaled(paths.outline, filled = false, alpha = 1f - fillAlpha)
                paths.filled?.let { drawScaled(it, filled = true, alpha = fillAlpha) }
            }
            else -> {
                drawScaled(paths.outline, filled = false, alpha = 1f - fillAlpha)
                paths.filled?.let { drawScaled(it, filled = true, alpha = fillAlpha) }
            }
        }
    }
}

private class GlyphPaths(
    val outline: Path,
    val filled: Path? = null,
    val left: Path? = null,
    val right: Path? = null
)

private fun glyphPaths(glyph: BeamNavGlyph): GlyphPaths = when (glyph) {
    BeamNavGlyph.HOME -> GlyphPaths(
        parsePath(BeamNavIconPaths.HOME_OUTLINE),
        parsePath(BeamNavIconPaths.HOME_FILLED, evenOdd = true)
    )
    BeamNavGlyph.LIVE_TV -> GlyphPaths(parsePath(BeamNavIconPaths.LIVE_ARCS))
    BeamNavGlyph.MOVIES -> GlyphPaths(
        outline = parsePath(BeamNavIconPaths.MOVIES_OUTLINE),
        left = parsePath(BeamNavIconPaths.MOVIES_LEFT),
        right = parsePath(BeamNavIconPaths.MOVIES_RIGHT)
    )
    BeamNavGlyph.SERIES -> GlyphPaths(
        parsePath(BeamNavIconPaths.SERIES_OUTLINE),
        parsePath(BeamNavIconPaths.SERIES_FILLED, evenOdd = true)
    )
    BeamNavGlyph.FAVS -> GlyphPaths(
        parsePath(BeamNavIconPaths.FAVS_HEART),
        parsePath(BeamNavIconPaths.FAVS_HEART)
    )
    BeamNavGlyph.SETTINGS -> GlyphPaths(
        parsePath(BeamNavIconPaths.SETTINGS_OUTLINE),
        parsePath(BeamNavIconPaths.SETTINGS_FILLED, evenOdd = true)
    )
    BeamNavGlyph.REFRESH -> GlyphPaths(parsePath(BeamNavIconPaths.REFRESH))
    BeamNavGlyph.PROFILE -> GlyphPaths(
        parsePath(BeamNavIconPaths.PROFILE_OUTLINE),
        parsePath(BeamNavIconPaths.PROFILE_FILLED, evenOdd = true)
    )
}
