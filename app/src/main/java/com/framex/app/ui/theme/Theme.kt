package com.framex.app.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

fun getAccentColor(colorIndex: Int): Color =
    PresetAccentColors.getOrElse(colorIndex) { PrimaryRed }

/** Black on the light accents and white on the dark ones, so button text stays readable. */
fun readableOn(fill: Color): Color = if (fill.luminance() > READABLE_LUMINANCE) Color.Black else Color.White

/** Small accent text on a dark card. The brand red is too dim there, so it is lightened. */
fun accentTextColor(accent: Color): Color = if (accent == PrimaryRed) AccentTextRed else accent

private const val READABLE_LUMINANCE = 0.2f
private const val CONTAINER_ALPHA = 0.22f
private val AccentTextRed = Color(0xFFFF4D67)
private val ScriptsWithJoinedLetters = setOf("ar", "hi")

/** Every role is set, so no component falls back to Material's purple baseline. */
private fun frameXColorScheme(accent: Color): ColorScheme {
    val container = accent.copy(alpha = CONTAINER_ALPHA).compositeOver(SurfaceDark)
    return darkColorScheme(
        primary = accent,
        onPrimary = readableOn(accent),
        primaryContainer = container,
        onPrimaryContainer = BackgroundLight,
        inversePrimary = accent,
        secondary = accent,
        onSecondary = readableOn(accent),
        secondaryContainer = container,
        onSecondaryContainer = BackgroundLight,
        tertiary = accentTextColor(accent),
        onTertiary = Color.Black,
        tertiaryContainer = container,
        onTertiaryContainer = BackgroundLight,
        background = BackgroundDark,
        onBackground = BackgroundLight,
        surface = SurfaceDark,
        onSurface = BackgroundLight,
        surfaceVariant = SurfaceLight,
        onSurfaceVariant = Color(0xFFC7C7CC),
        surfaceTint = accent,
        inverseSurface = BackgroundLight,
        inverseOnSurface = BackgroundDark,
        outline = Color(0xFF6B6B70),
        outlineVariant = Color(0xFF3A3A3F),
        error = StatusRed,
        onError = Color.White,
        errorContainer = StatusRed.copy(alpha = CONTAINER_ALPHA).compositeOver(SurfaceDark),
        onErrorContainer = BackgroundLight,
        scrim = Color.Black
    )
}

/** Takes the accent roles from the wallpaper and keeps FrameX's own dark surfaces. */
@Composable
private fun ColorScheme.withWallpaperColors(): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val wallpaper = dynamicDarkColorScheme(LocalContext.current)
    return copy(
        primary = wallpaper.primary,
        onPrimary = wallpaper.onPrimary,
        primaryContainer = wallpaper.primaryContainer,
        onPrimaryContainer = wallpaper.onPrimaryContainer,
        secondary = wallpaper.secondary,
        onSecondary = wallpaper.onSecondary,
        secondaryContainer = wallpaper.secondaryContainer,
        onSecondaryContainer = wallpaper.onSecondaryContainer,
        tertiary = wallpaper.primary,
        surfaceTint = wallpaper.primary
    )
}

@Composable
fun FrameXTheme(
    colorIndex: Int = 0,
    wallpaperColors: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    var colorScheme = frameXColorScheme(getAccentColor(colorIndex))
    if (wallpaperColors) colorScheme = colorScheme.withWallpaperColors()
    if (pureBlack) colorScheme = colorScheme.copy(background = Color.Black, surface = Color(0xFF0A0A0A))
    // Letter spacing breaks the joins of Arabic and Devanagari script.
    val joined = LocalConfiguration.current.locales[0].language in ScriptsWithJoinedLetters

    MaterialTheme(
        colorScheme = colorScheme,
        typography = if (joined) JoinedScriptTypography else AppTypography,
        content = content
    )
}
