package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.local.GlassTheme

/**
 * Tinted Liquid Glass palettes (Patch 09, Rizwan's colours 2026-12-31).
 * Order per palette: canvas / deep / mid / accent / highlight.
 * Saturation lives in the light (aurora, rim, accent), never in panel
 * fills: panels stay dark graphite with only an 8-12% mid tint, and
 * body text stays on the neutral ramp in every theme.
 */
data class BeamGlassPalette(
    val canvas: Color,
    val deep: Color,
    val mid: Color,
    val accent: Color,
    val highlight: Color
)

fun glassPaletteFor(theme: GlassTheme): BeamGlassPalette = when (theme) {
    GlassTheme.GRAPHITE -> BeamGlassPalette(
        canvas = Color(0xFF05070C), deep = Color(0xFF0C1424),
        mid = Color(0xFF14509E), accent = Color(0xFF0A84FF),
        highlight = Color(0xFF64D2FF)
    )
    GlassTheme.FROSTED -> BeamGlassPalette(
        canvas = Color(0xFF0B0718), deep = Color(0xFF441D6E),
        mid = Color(0xFFB23282), accent = Color(0xFFF27972),
        highlight = Color(0xFFFFE6D4)
    )
    GlassTheme.SILK -> BeamGlassPalette(
        canvas = Color(0xFF04130F), deep = Color(0xFF0D4C3B),
        mid = Color(0xFF1C9970), accent = Color(0xFF7CE0B6),
        highlight = Color(0xFFEEFFF7)
    )
    GlassTheme.CERAMIC_GLAZE -> BeamGlassPalette(
        canvas = Color(0xFF050E22), deep = Color(0xFF133578),
        mid = Color(0xFF2273AA), accent = Color(0xFF76C5D8),
        highlight = Color(0xFFEAF8FC)
    )
    GlassTheme.VELVET -> BeamGlassPalette(
        canvas = Color(0xFF120307), deep = Color(0xFF4D091D),
        mid = Color(0xFFA81A45), accent = Color(0xFFE8597F),
        highlight = Color(0xFFFFD2E0)
    )
    GlassTheme.LIQUID_CHROME -> BeamGlassPalette(
        canvas = Color(0xFF070A12), deep = Color(0xFF1A386B),
        mid = Color(0xFF4C82C4), accent = Color(0xFFA4CEF0),
        highlight = Color(0xFFF5FAFF)
    )
}

/**
 * Solid fill behind white text (selected chips, primary pills).
 * The bright [BeamGlassPalette.accent] reads well AS text/icon on a
 * dark panel (5.2-11.2:1) but white text ON it fails (1.6-3.4:1),
 * so fills use mid darkened toward deep, which keeps white >= 4.5:1.
 */
fun BeamGlassPalette.accentFill(): Color = lerp(mid, deep, 0.30f)

/**
 * Accent for light mode: mid, darkened toward deep where mid alone
 * is too pale on white (Silk/Chrome), so accent text and white-on-
 * accent both stay readable. Frosted/Ceramic/Velvet mid already pass.
 */
fun BeamGlassPalette.lightAccent(theme: GlassTheme): Color = when (theme) {
    GlassTheme.SILK, GlassTheme.LIQUID_CHROME -> lerp(mid, deep, 0.35f)
    else -> mid
}
