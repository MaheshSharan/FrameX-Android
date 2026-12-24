package com.framex.app.privilege.scripts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageCommandsTest {

    @Test
    fun invalidPackageNamesNeverReachTheShell() {
        val valid = PackageCommands.validPackages(listOf("com.good.app", "bad;rm -rf /", "x y", ""))
        assertEquals(listOf("com.good.app"), valid)
    }

    @Test
    fun everyPackageIsHandledInOneCall() {
        var calls = 0
        val outcome = PackageCommands.applySuspend(listOf("a.b", "c.d"), suspended = true) { cmd ->
            calls++
            assertTrue(cmd.contains("cmd package suspend --user 0 a.b"))
            assertTrue(cmd.contains("cmd package suspend --user 0 c.d"))
            0 to "FXS|a.b|0|0\nFXS|c.d|0|0"
        }
        assertEquals(1, calls)
        assertEquals(2, outcome.successCount)
        assertTrue(outcome.failedPackages.isEmpty())
    }

    @Test
    fun rejectedPackagesAreReportedAndUninstalledOnesSkipped() {
        val report = "FXS|a.b|0|0\nFXS|c.d|1|1\nFXS|e.f|255|0"
        val outcome = PackageCommands.parseSuspendReport(listOf("a.b", "c.d", "e.f", "g.h"), report)
        assertEquals(1, outcome.successCount)
        assertEquals(listOf("e.f", "g.h"), outcome.failedPackages)
    }

    @Test
    fun emptyOrInvalidInputRunsNothing() {
        var calls = 0
        val outcome = PackageCommands.applySuspend(listOf("bad pkg"), suspended = true) { calls++; 0 to "" }
        assertEquals(0, calls)
        assertEquals(0, outcome.successCount)
    }


}
