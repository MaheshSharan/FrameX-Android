package com.framex.app.ui.seasonal

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate
import java.time.Month

/**
 * Date gate and composition local for FrameX seasonal Christmas touches.
 * Active automatically from December 1 through January 2 (closes January 3).
 */
object SeasonalConfig {
    fun isChristmasSeason(date: LocalDate = LocalDate.now()): Boolean =
        date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.dayOfMonth <= 2)
}

val LocalSeasonalActive = staticCompositionLocalOf { false }
