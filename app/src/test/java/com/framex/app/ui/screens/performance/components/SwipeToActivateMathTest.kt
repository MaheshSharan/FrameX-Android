package com.framex.app.ui.screens.performance.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeToActivateMathTest {

    @Test
    fun normalizeProgress_withinBounds_returnsAccurateRatio() {
        val maxDrag = 200f
        assertEquals(0.0f, SliderEffects.calculateProgress(0f, maxDrag), 0.001f)
        assertEquals(0.5f, SliderEffects.calculateProgress(100f, maxDrag), 0.001f)
        assertEquals(1.0f, SliderEffects.calculateProgress(200f, maxDrag), 0.001f)
    }

    @Test
    fun normalizeProgress_outOfBounds_clampsCorrectly() {
        val maxDrag = 200f
        assertEquals(0.0f, SliderEffects.calculateProgress(-50f, maxDrag), 0.001f)
        assertEquals(1.0f, SliderEffects.calculateProgress(250f, maxDrag), 0.001f)
        assertEquals(0.0f, SliderEffects.calculateProgress(100f, 0f), 0.001f)
    }
}
