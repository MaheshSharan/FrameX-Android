package com.framex.app.shizuku

import org.junit.Assert.assertEquals
import org.junit.Test

class ProcessTreeKillerTest {

    private val listing = """
          1     0
        100     1
        200   100
        201   100
        300   200
        400     1
    """.trimIndent()

    @Test
    fun descendantsOf_returnsChildrenBeforeParents() {
        assertEquals(listOf(300, 200, 201), ProcessTreeKiller.descendantsOf(100, listing))
    }

    @Test
    fun descendantsOf_leafAndUnknownPidHaveNone() {
        assertEquals(emptyList<Int>(), ProcessTreeKiller.descendantsOf(300, listing))
        assertEquals(emptyList<Int>(), ProcessTreeKiller.descendantsOf(999, listing))
    }

    @Test
    fun descendantsOf_ignoresGarbageAndCycles() {
        val messy = "PID PPID\n10 20\n20 10\nnot a row\n"
        assertEquals(listOf(20), ProcessTreeKiller.descendantsOf(10, messy).distinct().filter { it != 10 })
    }
}
