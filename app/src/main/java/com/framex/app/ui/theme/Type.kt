package com.framex.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font as ResourceFont
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.framex.app.R

val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

val fontNameSpaceGrotesk = GoogleFont("Space Grotesk")
val SpaceGroteskFontFamily = FontFamily(
    Font(googleFont = fontNameSpaceGrotesk, fontProvider = provider),
    Font(googleFont = fontNameSpaceGrotesk, fontProvider = provider, weight = FontWeight.Bold)
)

val fontNameJetBrainsMono = GoogleFont("JetBrains Mono")
val JetBrainsMonoFontFamily = FontFamily(
    Font(googleFont = fontNameJetBrainsMono, fontProvider = provider)
)

/** The bundled font behind the overlay's monospace option, which works without Play services. */
val OverlayMonoFontFamily = FontFamily(ResourceFont(R.font.jetbrains_mono))

private fun style(
    size: TextUnit,
    line: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    spacing: TextUnit = 0.sp,
    family: FontFamily = SpaceGroteskFontFamily
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = line,
    letterSpacing = spacing
)

val AppTypography = Typography(
    displayLarge = style(57.sp, 64.sp),
    displayMedium = style(45.sp, 52.sp),
    displaySmall = style(36.sp, 44.sp, FontWeight.Bold),
    headlineLarge = style(32.sp, 40.sp, FontWeight.Bold),
    headlineMedium = style(28.sp, 36.sp, FontWeight.Bold),
    headlineSmall = style(24.sp, 32.sp, FontWeight.Bold),
    titleLarge = style(22.sp, 28.sp, FontWeight.Bold),
    titleMedium = style(18.sp, 24.sp, FontWeight.Bold, 0.15.sp),
    titleSmall = style(14.sp, 20.sp, FontWeight.Bold, 0.1.sp),
    bodyLarge = style(16.sp, 24.sp, spacing = 0.5.sp),
    bodyMedium = style(14.sp, 20.sp, spacing = 0.25.sp),
    bodySmall = style(12.sp, 16.sp, spacing = 0.4.sp),
    labelLarge = style(14.sp, 20.sp, FontWeight.Medium, 0.1.sp),
    labelMedium = style(12.sp, 16.sp, FontWeight.Medium, 0.5.sp),
    labelSmall = style(11.sp, 16.sp, spacing = 0.5.sp, family = JetBrainsMonoFontFamily)
)

private fun TextStyle.joined() = copy(letterSpacing = 0.sp)

val JoinedScriptTypography = AppTypography.copy(
    titleMedium = AppTypography.titleMedium.joined(),
    titleSmall = AppTypography.titleSmall.joined(),
    bodyLarge = AppTypography.bodyLarge.joined(),
    bodyMedium = AppTypography.bodyMedium.joined(),
    bodySmall = AppTypography.bodySmall.joined(),
    labelLarge = AppTypography.labelLarge.joined(),
    labelMedium = AppTypography.labelMedium.joined(),
    labelSmall = AppTypography.labelSmall.joined()
)
