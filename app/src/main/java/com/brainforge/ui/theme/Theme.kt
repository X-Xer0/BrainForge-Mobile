package com.brainforge.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.brainforge.data.ThemeMode

/**
 * BrainForge theme. [themeMode] SYSTEM follows the device; LIGHT/DARK pin the
 * static schemes from Color.kt (no dynamic colour: the target phone is API 30).
 */
@Composable
fun BrainForgeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) BrainForgeDarkColors else BrainForgeLightColors,
        typography = BrainForgeTypography,
        content = content
    )
}
