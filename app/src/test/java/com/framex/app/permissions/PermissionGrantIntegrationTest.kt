package com.framex.app.permissions

import com.framex.app.privilege.root.RootShell
import com.framex.app.testing.StubDevice
import com.framex.app.testing.TestShell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Runs the accessibility grant script, which edits a list shared with other apps. */
class PermissionGrantIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val target = GrantTarget("com.framex.app", 0, "com.framex.app/L", "com.framex.app/A")
    private val list = "secure.enabled_accessibility_services"

    private fun grant(device: StubDevice) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val shell = RootShell(listOf(device.command), scope, expectedUid = TestShell.uid(device.command))
        try {
            val command = PermissionGrantCommands.forPermission(AppPermission.ACCESSIBILITY, target)
            assertTrue(shell.exec(command, 5_000).isSuccess)
        } finally {
            shell.close()
            scope.cancel()
        }
    }

    @Test
    fun frameXIsAppendedToOtherServicesAndOnlyOnce() {
        val device = StubDevice(folder.root)
        device.put(list, "com.reader/S")

        grant(device)
        grant(device)

        assertEquals("com.reader/S:com.framex.app/A", device.get(list))
        assertEquals("1", device.get("secure.accessibility_enabled"))
    }

    @Test
    fun anEmptyListGetsOnlyFrameX() {
        val device = StubDevice(folder.root)

        grant(device)

        assertEquals("com.framex.app/A", device.get(list))
    }
}
