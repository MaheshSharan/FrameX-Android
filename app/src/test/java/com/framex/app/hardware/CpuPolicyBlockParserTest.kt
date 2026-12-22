package com.framex.app.hardware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuPolicyBlockParserTest {

    private val block = """
        /sys/devices/system/cpu/cpufreq/policy4
        affected:4 5 6
        cur:1800000
        min:500000
        max:2400000
        hwmax:
        avail_freq:2400000 500000 1800000
        avail_gov:schedutil performance
        gov:schedutil
    """.trimIndent()

    @Test
    fun parsesAllFields_andFallsBackToMaxWhenHardwareMaxMissing() {
        val policy = requireNotNull(parseCpuPolicyBlock(block))
        assertEquals(4, policy.policyId)
        assertEquals(listOf(4, 5, 6), policy.affectedCpus)
        assertEquals(1_800_000L, policy.curFreqKHz)
        assertEquals(2_400_000L, policy.maxFreqKHz)
        assertEquals(2_400_000L, policy.hardwareMaxKHz)
        assertEquals(listOf(500_000L, 1_800_000L, 2_400_000L), policy.availableFrequenciesKHz)
        assertEquals(listOf("schedutil", "performance"), policy.availableGovernors)
        assertEquals("schedutil", policy.currentGovernor)
    }

    @Test
    fun blockWithoutPolicyId_isRejected() {
        assertNull(parseCpuPolicyBlock("garbage\ncur:1"))
        assertNull(parseCpuPolicyBlock(""))
    }

    @Test
    fun readOnlyCheck_requiresNoOwnerWriteBitOnEveryNode() {
        assertTrue(allNodesReadOnly("444\n444\n"))
        assertEquals(false, allNodesReadOnly("444\n664\n"))
        assertEquals(false, allNodesReadOnly(""))
    }
}
