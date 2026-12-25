package com.framex.app.gaming

import com.framex.app.privilege.SuspendOutcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuspendBatchesTest {

    private val apps = List(90) { "app.p$it" }

    @Test
    fun onlyAppsAndroidRefusedAreRememberedAsRefused() = runBlocking {
        val sizes = mutableListOf<Int>()

        val (outcome, refused) = suspendInBatches(apps, 40) { batch ->
            sizes += batch.size
            when (sizes.size) {
                1 -> SuspendOutcome(listOf("app.p0"), 39)
                2 -> null
                else -> SuspendOutcome(batch, 0)
            }
        }

        assertEquals(listOf(40, 40, 10), sizes)
        assertEquals(setOf("app.p0"), refused)
        assertEquals(39, outcome?.successCount)
        assertEquals(51, outcome?.failedPackages?.size)
    }

    @Test
    fun noAnswerAtAllIsNotARefusal() = runBlocking {
        val (outcome, refused) = suspendInBatches(apps, 40) { null }

        assertNull(outcome)
        assertEquals(emptySet<String>(), refused)
    }
}
