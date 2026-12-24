package com.framex.app.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionGrantCommandsTest {

    private val target = GrantTarget("com.framex.app", 0, "com.framex.app/L", "com.framex.app/A")

    @Test
    fun everyPermissionHasACommandForFrameXOnly() {
        AppPermission.entries.forEach { permission ->
            val command = PermissionGrantCommands.forPermission(permission, target)
            assertTrue(permission.name, command.isNotBlank())
        }
        assertEquals(
            "cmd deviceidle whitelist +com.framex.app",
            PermissionGrantCommands.forPermission(AppPermission.BATTERY_OPT, target)
        )
    }

    @Test
    fun accessibilityAppendsToTheExistingListAndStopsWhenItCannotBeRead() {
        val command = PermissionGrantCommands.forPermission(AppPermission.ACCESSIBILITY, target)
        assertTrue(command.contains("|| exit 1"))
        assertTrue(command.contains("new=\"\$cur\":'com.framex.app/A'"))
    }
}
