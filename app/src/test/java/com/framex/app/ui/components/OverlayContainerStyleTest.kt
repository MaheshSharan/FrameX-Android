package com.framex.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayContainerStyleTest {

    private val accent = Color(0xFF38BDF8)

    @Test
    fun everyBorderStyleLooksDifferentFromTheOthers() {
        val looks = BorderStyleOption.entries.map { it.color(accent) to it.dashed }
        assertEquals(BorderStyleOption.entries.size, looks.toSet().size)
    }

    @Test
    fun ghostIsTheOnlyDashedStyleAndIsVisible() {
        val dashed = BorderStyleOption.entries.filter { it.dashed }
        assertEquals(listOf(BorderStyleOption.GHOST), dashed)
        val ghost = requireNotNull(BorderStyleOption.GHOST.color(accent))
        assertTrue(ghost.alpha >= 0.3f)
        assertNotEquals(BorderStyleOption.SUBTLE.color(accent), ghost)
    }

    @Test
    fun noneDrawsNothing() {
        assertNull(BorderStyleOption.NONE.color(accent))
    }

    @Test
    fun accentFollowsTheChosenAccentColour() {
        assertEquals(accent, BorderStyleOption.ACCENT.color(accent))
    }

    @Test
    fun savedOrdinalsKeepTheirMeaning() {
        assertEquals(BorderStyleOption.ACCENT, BorderStyleOption.fromIndex(0))
        assertEquals(BorderStyleOption.NONE, BorderStyleOption.fromIndex(1))
        assertEquals(BorderStyleOption.SUBTLE, BorderStyleOption.fromIndex(2))
        assertEquals(BorderStyleOption.GHOST, BorderStyleOption.fromIndex(3))
        assertEquals(BorderStyleOption.ACCENT, BorderStyleOption.fromIndex(99))
        assertEquals(BackgroundOption.BLACK, BackgroundOption.fromIndex(-1))
    }
}
