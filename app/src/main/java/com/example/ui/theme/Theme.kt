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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.example.data.local.AccentSwatch
import com.example.data.local.GlassTheme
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
    val isDark: Boolean,
    // Patch 09 glass-theme tokens (Graphite defaults = pre-theme look).
    /** Solid accent fill behind white text; [accent] itself is for text/icons. */
    val accentFill: Color = BeamElectricBlue,
    val auroraDeep: Color = Color(0xFF0C1424),
    val auroraMid: Color = Color(0xFF14509E),
    val auroraAccent: Color = BeamElectricBlue,
    val auroraHighlight: Color = BeamCyan,
    /** Mid-colour tint already blended into panel/header surfaces. */
    val panelTint: Color = Color.Transparent,
    /** Specular rim tint for lens/capsule/panel edges. */
    val rimTint: Color = BeamCyan,
    val accentSoft: Color = BeamElectricBlue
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
    glassTheme: GlassTheme = GlassTheme.GRAPHITE,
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

    val baseGlass = when {
        !useDark -> BeamGlassColors(
            canvas = LightCanvas,
            panelSurface = LightPanelBg,
            headerSurface = LightHeaderBg,
            railTop = Color(0xFFF2F4F8),
            railMid = Color(0xFFFFFFFF),
            railBottom = Color(0xFFE8ECF2),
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

    // Patch 09: tinted glass themes. Graphite keeps the exact current
    // look (accent swatch / dynamic colour still apply there); a tinted
    // theme owns accent + aurora + panel tint as one palette.
    val palette = glassPaletteFor(glassTheme)
    val tinted = if (glassTheme == GlassTheme.GRAPHITE) {
        baseGlass.copy(
            accentFill = baseGlass.accent,
            auroraDeep = palette.deep, auroraMid = palette.mid,
            auroraAccent = palette.accent, auroraHighlight = palette.highlight,
            rimTint = baseGlass.linkCyan, accentSoft = baseGlass.accent
        )
    } else if (!useDark) {
        // Light: pale highlight wash, dark neutral text, mid accent.
        val lightAccent = palette.lightAccent(glassTheme)
        baseGlass.copy(
            canvas = lerp(Color.White, palette.highlight, 0.45f),
            panelSurface = lerp(Color.White, palette.highlight, 0.20f).copy(alpha = 0.90f),
            headerSurface = lerp(Color.White, palette.highlight, 0.28f).copy(alpha = 0.85f),
            railTop = lerp(Color.White, palette.highlight, 0.35f),
            railMid = lerp(Color.White, palette.highlight, 0.20f),
            railBottom = lerp(Color.White, palette.accent, 0.18f),
            searchFill = palette.mid.copy(alpha = 0.08f),
            accent = lightAccent,
            accentFill = lightAccent,
            accentGlow = lightAccent.copy(alpha = 0.45f),
            linkCyan = lightAccent,
            badgeBorder = lightAccent,
            auroraDeep = palette.deep, auroraMid = palette.mid,
            auroraAccent = palette.accent, auroraHighlight = palette.highlight,
            panelTint = palette.mid.copy(alpha = 0.10f),
            rimTint = palette.accent, accentSoft = palette.accent
        )
    } else {
        // Dark: palette canvas (AMOLED stays true black), panels keep
        // their graphite body with only a 10% mid tint blended in.
        baseGlass.copy(
            canvas = if (themeMode == ThemeMode.AMOLED) baseGlass.canvas else palette.canvas,
            panelSurface = lerp(baseGlass.panelSurface, palette.mid, 0.10f)
                .copy(alpha = baseGlass.panelSurface.alpha),
            headerSurface = lerp(baseGlass.headerSurface, palette.mid, 0.12f)
                .copy(alpha = baseGlass.headerSurface.alpha),
            railTop = lerp(baseGlass.railTop, palette.mid, 0.18f),
            railMid = lerp(baseGlass.railMid, palette.deep, 0.22f),
            railBottom = lerp(baseGlass.railBottom, palette.canvas, 0.35f),
            borderStrong = lerp(Color.White, palette.highlight, 0.45f).copy(alpha = 0.20f),
            searchFill = palette.mid.copy(alpha = 0.10f),
            accent = palette.accent,
            accentFill = palette.accentFill(),
            accentGlow = palette.accent.copy(alpha = 0.55f),
            linkCyan = palette.highlight,
            badgeBorder = palette.accent,
            auroraDeep = palette.deep, auroraMid = palette.mid,
            auroraAccent = palette.accent, auroraHighlight = palette.highlight,
            panelTint = palette.mid.copy(alpha = 0.10f),
            rimTint = palette.accent, accentSoft = palette.accent
        )
    }

    // 300ms colour crossfade on theme change; layout never moves.
    // Token-only animation, no shader/blur cost on weak tiers.
    val animCanvas by animateColorAsState(tinted.canvas, tween(300), label = "glassCanvas")
    val animPanel by animateColorAsState(tinted.panelSurface, tween(300), label = "glassPanel")
    val animHeader by animateColorAsState(tinted.headerSurface, tween(300), label = "glassHeader")
    val animAccent by animateColorAsState(tinted.accent, tween(300), label = "glassAccent")
    val animAccentFill by animateColorAsState(tinted.accentFill, tween(300), label = "glassAccentFill")
    val animAuroraDeep by animateColorAsState(tinted.auroraDeep, tween(300), label = "auroraDeep")
    val animAuroraMid by animateColorAsState(tinted.auroraMid, tween(300), label = "auroraMid")
    val animAuroraAccent by animateColorAsState(tinted.auroraAccent, tween(300), label = "auroraAccent")
    val animAuroraHighlight by animateColorAsState(tinted.auroraHighlight, tween(300), label = "auroraHighlight")
    val animRim by animateColorAsState(tinted.rimTint, tween(300), label = "glassRim")
    val glass = tinted.copy(
        canvas = animCanvas, panelSurface = animPanel, headerSurface = animHeader,
        accent = animAccent, accentFill = animAccentFill,
        auroraDeep = animAuroraDeep, auroraMid = animAuroraMid,
        auroraAccent = animAuroraAccent, auroraHighlight = animAuroraHighlight,
        rimTint = animRim, accentSoft = animAccent
    )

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
