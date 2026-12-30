package com.example.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.local.AccentSwatch
import com.example.data.local.ThemeMode

@Immutable
data class BeamGlassColors(
    val canvas: Color,
    val panelSurface: Color,
    val headerSurface: Color,
    val railTop: Color,
    val railMid: Color,
    val railBottom: Color,
    val borderStrong: Color,
    val borderSubtle: Color,
    val searchFill: Color,
    val accent: Color,
    val accentGlow: Color,
    val linkCyan: Color,
    val badgeBorder: Color,
    val liveRed: Color,
    val statusGreen: Color,
    val statusGreenFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textNumber: Color,
    val textPlaceholder: Color,
    val seekBarRed: Color,
    val isDark: Boolean
) {
    /**
     * Opaque-enough glass for floating menus/dialogs (Batch 6.1).
     * panelSurface alone is too translucent over posters/video, so menus
     * boost alpha while keeping the theme tint — never Material's default
     * near-black surfaceContainer.
     */
    val menuSurface: Color
        get() = panelSurface.copy(alpha = maxOf(panelSurface.alpha, 0.94f))
}

val LocalBeamGlass = staticCompositionLocalOf {
    BeamGlassColors(
        canvas = MidnightCanvas,
        panelSurface = MidnightPanelBg,
        headerSurface = MidnightHeaderBg,
        railTop = MidnightRailTop,
        railMid = MidnightRailMid,
        railBottom = MidnightRailBottom,
        borderStrong = MidnightBorderStrong,
        borderSubtle = MidnightBorderSubtle,
        searchFill = MidnightSearchFill,
        accent = BeamElectricBlue,
        accentGlow = BeamElectricBlueGlow,
        linkCyan = BeamCyan,
        badgeBorder = BeamBadgeBlueBorder,
        liveRed = BeamLiveRed,
        statusGreen = BeamStatusGreen,
        statusGreenFill = BeamStatusGreenFill,
        textPrimary = BeamTextPrimary,
        textSecondary = BeamTextSecondary,
        textNumber = BeamTextNumber,
        textPlaceholder = BeamTextPlaceholder,
        seekBarRed = BeamCinemaRed,
        isDark = true
    )
}

@Composable
fun BeamIptvTheme(
    themeMode: ThemeMode = ThemeMode.MIDNIGHT_GLASS,
    accentSwatch: AccentSwatch = AccentSwatch.ELECTRIC_BLUE,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.MIDNIGHT_GLASS, ThemeMode.AMOLED, ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val basePrimary = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    } else {
        accentColorFor(accentSwatch)
    }
    val secondaryAccent = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context).tertiary else dynamicLightColorScheme(context).tertiary
    } else {
        secondaryAccentFor(accentSwatch)
    }

    val glass = when {
        !useDark -> BeamGlassColors(
            canvas = LightCanvas,
            panelSurface = LightPanelBg,
            headerSurface = LightHeaderBg,
            railTop = Color(0xFFDCE6F7),
            railMid = Color(0xFFEBF1FB),
            railBottom = Color(0xFFD5E1F5),
            borderStrong = LightBorder,
            borderSubtle = Color(0x1A0A1038),
            searchFill = Color(0x0D0A1038),
            accent = basePrimary,
            accentGlow = basePrimary.copy(alpha = 0.55f),
            linkCyan = if (accentSwatch == AccentSwatch.ELECTRIC_BLUE) Color(0xFF0066CC) else basePrimary,
            badgeBorder = basePrimary,
            liveRed = BeamLiveRed,
            statusGreen = Color(0xFF16A34A),
            statusGreenFill = Color(0x1F16A34A),
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textNumber = Color(0xFF64748B),
            textPlaceholder = Color(0xFF64748B),
            seekBarRed = BeamCinemaRed,
            isDark = false
        )
        themeMode == ThemeMode.AMOLED -> BeamGlassColors(
            canvas = AmoledCanvas,
            panelSurface = AmoledPanelBg,
            headerSurface = AmoledHeaderBg,
            railTop = Color(0xFF16161E),
            railMid = Color(0xFF0B0B10),
            railBottom = Color(0xFF000000),
            borderStrong = AmoledBorder,
            borderSubtle = Color(0x24FFFFFF),
            searchFill = Color(0x14FFFFFF),
            accent = basePrimary,
            accentGlow = basePrimary.copy(alpha = 0.72f),
            linkCyan = secondaryAccent,
            badgeBorder = basePrimary,
            liveRed = BeamLiveRed,
            statusGreen = BeamStatusGreen,
            statusGreenFill = BeamStatusGreenFill,
            textPrimary = BeamTextPrimary,
            textSecondary = Color(0xFF9EA8BC),
            textNumber = Color(0xFFB4BED1),
            textPlaceholder = Color(0xFF9EA8BC),
            seekBarRed = BeamCinemaRed,
            isDark = true
        )
        themeMode == ThemeMode.DARK -> BeamGlassColors(
            canvas = DarkCanvas,
            panelSurface = DarkPanelBg,
            headerSurface = DarkHeaderBg,
            railTop = Color(0xFF202736),
            railMid = Color(0xFF151B26),
            railBottom = Color(0xFF10151E),
            borderStrong = Color(0x33FFFFFF),
            borderSubtle = Color(0x24FFFFFF),
            searchFill = Color(0x14FFFFFF),
            accent = basePrimary,
            accentGlow = basePrimary.copy(alpha = 0.7f),
            linkCyan = secondaryAccent,
            badgeBorder = basePrimary,
            liveRed = BeamLiveRed,
            statusGreen = BeamStatusGreen,
            statusGreenFill = BeamStatusGreenFill,
            textPrimary = BeamTextPrimary,
            textSecondary = BeamTextSecondary,
            textNumber = BeamTextNumber,
            textPlaceholder = BeamTextPlaceholder,
            seekBarRed = BeamCinemaRed,
            isDark = true
        )
        else -> BeamGlassColors(
            canvas = MidnightCanvas,
            panelSurface = MidnightPanelBg,
            headerSurface = MidnightHeaderBg,
            railTop = MidnightRailTop,
            railMid = MidnightRailMid,
            railBottom = MidnightRailBottom,
            borderStrong = MidnightBorderStrong,
            borderSubtle = MidnightBorderSubtle,
            searchFill = MidnightSearchFill,
            accent = basePrimary,
            accentGlow = basePrimary.copy(alpha = 0.8f),
            linkCyan = secondaryAccent,
            badgeBorder = if (accentSwatch == AccentSwatch.ELECTRIC_BLUE) BeamBadgeBlueBorder else basePrimary,
            liveRed = BeamLiveRed,
            statusGreen = BeamStatusGreen,
            statusGreenFill = BeamStatusGreenFill,
            textPrimary = BeamTextPrimary,
            textSecondary = BeamTextSecondary,
            textNumber = BeamTextNumber,
            textPlaceholder = BeamTextPlaceholder,
            seekBarRed = BeamCinemaRed,
            isDark = true
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = glass.accent,
            onPrimary = Color.White,
            secondary = glass.linkCyan,
            onSecondary = glass.canvas,
            background = glass.canvas,
            onBackground = glass.textPrimary,
            surface = glass.panelSurface,
            onSurface = glass.textPrimary,
            surfaceVariant = glass.headerSurface,
            onSurfaceVariant = glass.textSecondary,
            outline = glass.borderSubtle,
            surfaceDim = glass.canvas,
            surfaceBright = glass.headerSurface,
            surfaceContainerLowest = glass.canvas,
            surfaceContainerLow = glass.panelSurface,
            surfaceContainer = glass.menuSurface,
            surfaceContainerHigh = glass.menuSurface,
            surfaceContainerHighest = glass.headerSurface,
            error = glass.liveRed
        )
    } else {
        lightColorScheme(
            primary = glass.accent,
            onPrimary = Color.White,
            secondary = glass.linkCyan,
            onSecondary = Color.White,
            background = glass.canvas,
            onBackground = glass.textPrimary,
            surface = glass.panelSurface,
            onSurface = glass.textPrimary,
            surfaceVariant = glass.headerSurface,
            onSurfaceVariant = glass.textSecondary,
            outline = glass.borderSubtle,
            surfaceDim = glass.canvas,
            surfaceBright = glass.headerSurface,
            surfaceContainerLowest = glass.canvas,
            surfaceContainerLow = glass.panelSurface,
            surfaceContainer = glass.menuSurface,
            surfaceContainerHigh = glass.menuSurface,
            surfaceContainerHighest = glass.headerSurface,
            error = glass.liveRed
        )
    }

    // Batch 6: TV type runs well under tvOS minimums; scale up on leanback.
    val isTelevision = remember(context) {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }
    val typography = if (isTelevision) scaledTypography(Typography, 1.3f) else Typography

    CompositionLocalProvider(LocalBeamGlass provides glass) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
