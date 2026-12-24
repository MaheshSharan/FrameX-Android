package com.framex.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Gradient start and end so a scrim begins on the reading side, where the text sits. */
@Composable
fun readingSideGradient(): Pair<Float, Float> =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) Float.POSITIVE_INFINITY to 0f
    else 0f to Float.POSITIVE_INFINITY

/** Letter spacing, dropped for scripts whose letters join. */
@Composable
fun tracking(value: TextUnit): TextUnit =
    if (LocalConfiguration.current.locales[0].language in setOf("ar", "hi")) 0.sp else value
