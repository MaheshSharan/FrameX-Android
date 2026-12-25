package com.framex.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderStateTest {

    private val order = mutableListOf("fps", "a", "b", "c", "d")
    private val state = ReorderState(slotPx = 100f, minIndex = 1, itemCount = { order.size }) { from, to ->
        order.add(to, order.removeAt(from))
    }

    @Test
    fun aLongDragMovesTheRowAllTheWayButNotAboveThePinnedOne() {
        state.start("d", 4)
        state.drag(-1_000f)

        assertEquals(listOf("fps", "d", "a", "b", "c"), order)
        assertEquals(100f, state.draggedTop)
    }

    @Test
    fun smallStepsSwapOneSlotAtATime() {
        state.start("a", 1)
        repeat(16) { state.drag(10f) }

        assertEquals(listOf("fps", "b", "c", "a", "d"), order)
        state.end()
        assertNull(state.draggingKey)
    }

    @Test
    fun thePinnedRowCannotBeStarted() {
        state.start("fps", 0)

        assertNull(state.draggingKey)
    }

    @Test
    fun autoScrollFollowsTheFingersDirectionOnly() {
        assertEquals(-0.5f, edgePull(center = 30f, visible = 600f, zone = 60f, travelled = -5f))
        assertEquals(1f, edgePull(center = 700f, visible = 600f, zone = 60f, travelled = 5f))
        assertEquals(0f, edgePull(center = 590f, visible = 600f, zone = 60f, travelled = 0f))
        assertEquals(0f, edgePull(center = 30f, visible = 600f, zone = 60f, travelled = 5f))
    }
}
