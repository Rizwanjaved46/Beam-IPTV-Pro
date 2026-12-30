package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Beam design tokens (Batch 6, Apple HIG audit quick wins).
 * New UI code should use these instead of raw dp/alpha literals so spacing,
 * corners and glass edges stay on one scale app-wide.
 */
object BeamTokens {
    // Spacing — 4dp half-steps on an 8dp grid
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp

    // Corner radii — five tiers plus capsule (radius = half height)
    val RadiusXs = 8.dp    // badges
    val RadiusSm = 12.dp   // inputs, chips-inside, poster cards (concentric)
    val RadiusMd = 16.dp   // cards
    val RadiusLg = 24.dp   // panels, dialogs
    val RadiusXl = 32.dp   // sheets
    val ShapeXs = RoundedCornerShape(RadiusXs)
    val ShapeSm = RoundedCornerShape(RadiusSm)
    val ShapeMd = RoundedCornerShape(RadiusMd)
    val ShapeLg = RoundedCornerShape(RadiusLg)
    val ShapeXl = RoundedCornerShape(RadiusXl)
    val ShapeCapsule = RoundedCornerShape(50)

    // Glass edge: hairline specular rim instead of a 1dp border.
    // TV focus ring intentionally stays 2dp (see TvFocus.kt).
    val Hairline = 0.5.dp

    // Alpha steps for fills/scrims (avoid ad-hoc values)
    const val Alpha08 = 0.08f
    const val Alpha14 = 0.14f
    const val Alpha22 = 0.22f
    const val Alpha35 = 0.35f  // HIG dimming under clear glass over media
    const val Alpha55 = 0.55f
    const val Alpha75 = 0.75f

    // Icon sizes (transport buttons may use 28/36dp)
    val IconSmall = 16.dp
    val IconMedium = 20.dp
    val IconLarge = 24.dp

    // Minimum touch target (Android 48dp, not Apple's 44pt)
    val MinTouchTarget = 48.dp

    // Motion durations (ms): exit / standard / enter
    const val MotionExitMs = 160
    const val MotionStandardMs = 240
    const val MotionEnterMs = 360

    // Nav/panel collapse spring (V2 spec §2.7: springs, not tweens, for
    // press/selection/nav; damping 0.85 = slight settle, no visible overshoot
    // that would clip labels against the rail edge).
    const val NavSpringDamping = 0.85f
    const val NavSpringStiffness = 300f
}
