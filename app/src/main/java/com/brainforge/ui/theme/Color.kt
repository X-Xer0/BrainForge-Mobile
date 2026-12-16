package com.brainforge.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// BrainForge palette (docs/DESIGN.md). "Forge" = heat + calibration:
// ink ground, ember primary, teal reserved for success / freeze signals.
val ForgeInk = Color(0xFF0F1419)
val ForgeSurface = Color(0xFF171E26)
val ForgeEmber = Color(0xFFF5A524)
val ForgeTeal = Color(0xFF2DD4BF)
val ForgeDanger = Color(0xFFF87171)
val ForgeText = Color(0xFFE8EEF2)
val ForgeMuted = Color(0xFF93A5B5)

// Dark surface steps derived from ForgeSurface, kept inside the theme only.
private val ForgeSurfaceRaised = Color(0xFF202B36)
private val ForgeOutlineDark = Color(0xFF3A4756)

// Light scheme: clean cool paper (no cream cliché), white surfaces, deep ember
// primary so amber-on-white still meets contrast.
private val PaperLight = Color(0xFFEEF2F5)
val PaperSurfaceLight = Color(0xFFFFFFFF)
private val DeepEmber = Color(0xFFB97A0A)
private val DeepTeal = Color(0xFF0E7C6F)
private val DangerLight = Color(0xFFB3261E)
private val InkTextLight = Color(0xFF141B22)
private val MutedLight = Color(0xFF52616E)
private val SurfaceVariantLight = Color(0xFFE3EAF0)
private val OutlineLight = Color(0xFF8A9BA8)

val BrainForgeDarkColors = darkColorScheme(
    primary = ForgeEmber,
    onPrimary = ForgeInk,
    primaryContainer = ForgeEmber,
    onPrimaryContainer = ForgeInk,
    secondary = ForgeTeal,
    onSecondary = ForgeInk,
    secondaryContainer = ForgeSurfaceRaised,
    onSecondaryContainer = ForgeTeal,
    tertiary = ForgeTeal,
    onTertiary = ForgeInk,
    background = ForgeInk,
    onBackground = ForgeText,
    surface = ForgeSurface,
    onSurface = ForgeText,
    surfaceVariant = ForgeSurfaceRaised,
    onSurfaceVariant = ForgeMuted,
    surfaceContainer = ForgeSurfaceRaised,
    surfaceContainerHigh = ForgeSurfaceRaised,
    surfaceContainerHighest = ForgeSurfaceRaised,
    error = ForgeDanger,
    onError = ForgeInk,
    errorContainer = ForgeSurfaceRaised,
    onErrorContainer = ForgeDanger,
    outline = ForgeOutlineDark,
    outlineVariant = ForgeOutlineDark,
    scrim = ForgeInk,
    inverseSurface = ForgeText,
    inverseOnSurface = ForgeInk,
    inversePrimary = DeepEmber
)

val BrainForgeLightColors = lightColorScheme(
    primary = DeepEmber,
    onPrimary = PaperSurfaceLight,
    primaryContainer = Color(0xFFFBEED3),
    onPrimaryContainer = InkTextLight,
    secondary = DeepTeal,
    onSecondary = PaperSurfaceLight,
    secondaryContainer = Color(0xFFD9F2EE),
    onSecondaryContainer = InkTextLight,
    tertiary = DeepTeal,
    onTertiary = PaperSurfaceLight,
    background = PaperLight,
    onBackground = InkTextLight,
    surface = PaperSurfaceLight,
    onSurface = InkTextLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = MutedLight,
    surfaceContainer = PaperSurfaceLight,
    surfaceContainerHigh = SurfaceVariantLight,
    surfaceContainerHighest = SurfaceVariantLight,
    error = DangerLight,
    onError = PaperSurfaceLight,
    errorContainer = Color(0xFFFDE8E6),
    onErrorContainer = DangerLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    scrim = InkTextLight,
    inverseSurface = InkTextLight,
    inverseOnSurface = PaperLight,
    inversePrimary = ForgeEmber
)
