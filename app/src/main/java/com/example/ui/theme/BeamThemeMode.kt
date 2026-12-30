package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

enum class BeamThemeMode { System, Dark, Light }

@Composable
fun rememberBeamIsDarkTheme(mode: BeamThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return remember(mode, systemDark) {
        when (mode) {
            BeamThemeMode.System -> systemDark
            BeamThemeMode.Dark -> true
            BeamThemeMode.Light -> false
        }
    }
}

