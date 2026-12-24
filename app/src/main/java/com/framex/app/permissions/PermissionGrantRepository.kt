package com.framex.app.permissions

import android.content.ComponentName
import android.content.Context
import android.os.Process
import com.framex.app.autogaming.GameDetectionAccessibilityService
import com.framex.app.gaming.GamingNotificationListener
import com.framex.app.gaming.LogStatus
import com.framex.app.gaming.SystemAuditLogRepository
import com.framex.app.privilege.PrivilegeManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/** Grants FrameX's own permissions through Shizuku or root, only when the person asks. */
@Singleton
class PermissionGrantRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privilegeManager: PrivilegeManager,
    private val permissions: PermissionsManager,
    private val auditLog: SystemAuditLogRepository
) {

    /** True once Android itself reports the permission; the shell's exit code is not trusted. */
    suspend fun grant(permission: AppPermission): Boolean {
        privilegeManager.exec(PermissionGrantCommands.forPermission(permission, target()))
        val granted = awaitGranted(permission)
        auditLog.addLog(
            action = "PERMISSION: ${permission.name}",
            details = if (granted) "Granted through the privileged shell" else "Not granted",
            status = if (granted) LogStatus.SUCCESS else LogStatus.FAILED
        )
        return granted
    }

    private suspend fun awaitGranted(permission: AppPermission): Boolean {
        repeat(CHECK_ATTEMPTS) {
            if (permissions.isGranted(permission)) return true
            delay(CHECK_INTERVAL_MS)
        }
        return false
    }

    private fun target() = GrantTarget(
        packageName = context.packageName,
        userId = Process.myUid() / UIDS_PER_USER,
        listenerComponent = component(GamingNotificationListener::class.java),
        accessibilityComponent = component(GameDetectionAccessibilityService::class.java)
    )

    private fun component(type: Class<*>) = ComponentName(context, type).flattenToString()

    private companion object {
        const val UIDS_PER_USER = 100_000
        const val CHECK_ATTEMPTS = 10
        const val CHECK_INTERVAL_MS = 200L
    }
}
