package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.local.AccentSwatch

// Attached Beam IPTV mockup palette tokens (Midnight Glass default)
val MidnightCanvas = Color(0xFF0A1038)
val MidnightPanelBg = Color(0xBF121E50) // rgba(18,30,80,0.75)
val MidnightHeaderBg = Color(0x7346508C) // rgba(70,80,140,0.45)
val MidnightRailTop = Color(0xFF3D3D6E)
val MidnightRailMid = Color(0xFF10298A)
val MidnightRailBottom = Color(0xFF1A2046)
val MidnightBorderStrong = Color(0x47FFFFFF) // rgba(255,255,255,0.28)
val MidnightBorderSubtle = Color(0x38FFFFFF) // rgba(255,255,255,0.22)
val MidnightSearchFill = Color(0x17FFFFFF) // rgba(255,255,255,0.09)

val BeamElectricBlue = Color(0xFF0A6FE8)
val BeamElectricBlueGlow = Color(0xCC1488FF)
val BeamCyan = Color(0xFF64D2FF)
val BeamBadgeBlueBorder = Color(0xFF0A84FF)
val BeamLiveRed = Color(0xFFD92D23)
val BeamCinemaRed = Color(0xFFE50914)
val BeamStatusGreen = Color(0xFF30D158)
val BeamStatusGreenFill = Color(0x2E30D158)
val BeamEmerald = Color(0xFF10B981)
val BeamAmber = Color(0xFFF59E0B)
val BeamViolet = Color(0xFF8B5CF6)

val BeamTextPrimary = Color(0xFFF5F7FA)
val BeamTextSecondary = Color(0xFFB8C2D6)
val BeamTextNumber = Color(0xFFC3CCE0)
val BeamTextPlaceholder = Color(0xFFD3DAEA)

val AmoledCanvas = Color(0xFF000000)
val AmoledPanelBg = Color(0xCC121218)
val AmoledHeaderBg = Color(0xCC191922)
val AmoledBorder = Color(0x33FFFFFF)

val DarkCanvas = Color(0xFF0E1117)
val DarkPanelBg = Color(0xD9181E29)
val DarkHeaderBg = Color(0xD9202736)

val LightCanvas = Color(0xFFEEF2F9)
val LightPanelBg = Color(0xE6FFFFFF)
val LightHeaderBg = Color(0xD9FFFFFF)
val LightBorder = Color(0x240A1038)
val LightTextPrimary = Color(0xFF0C1430)
val LightTextSecondary = Color(0xFF475569)

fun accentColorFor(swatch: AccentSwatch): Color = when (swatch) {
    AccentSwatch.ELECTRIC_BLUE -> BeamElectricBlue
    AccentSwatch.CINEMA_RED -> BeamCinemaRed
    AccentSwatch.EMERALD -> BeamEmerald
    AccentSwatch.AMBER -> BeamAmber
    AccentSwatch.VIOLET -> BeamViolet
}

fun secondaryAccentFor(swatch: AccentSwatch): Color = when (swatch) {
    AccentSwatch.ELECTRIC_BLUE -> BeamCyan
    AccentSwatch.CINEMA_RED -> Color(0xFFFF8A80)
    AccentSwatch.EMERALD -> Color(0xFF6EE7B7)
    AccentSwatch.AMBER -> Color(0xFFFCD34D)
    AccentSwatch.VIOLET -> Color(0xFFC4B5FD)
}
