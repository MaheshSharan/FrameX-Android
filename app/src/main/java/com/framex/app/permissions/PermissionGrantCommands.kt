package com.framex.app.permissions

/** Who the shell grants to. Every value is FrameX's own; no caller can name another app. */
data class GrantTarget(
    val packageName: String,
    val userId: Int,
    val listenerComponent: String,
    val accessibilityComponent: String
)

/** The shell command behind each permission the privileged backend can grant. */
object PermissionGrantCommands {

    private const val ENABLED_SERVICES = "enabled_accessibility_services"

    fun forPermission(permission: AppPermission, target: GrantTarget): String {
        val pkg = target.packageName
        val user = target.userId
        return when (permission) {
            AppPermission.NOTIFICATIONS -> "pm grant --user $user $pkg android.permission.POST_NOTIFICATIONS"
            AppPermission.OVERLAY -> "cmd appops set --user $user $pkg SYSTEM_ALERT_WINDOW allow"
            AppPermission.BATTERY_OPT -> "cmd deviceidle whitelist +$pkg"
            AppPermission.DND -> "cmd notification allow_dnd $pkg $user"
            AppPermission.NOTIF_LISTENER -> "cmd notification allow_listener ${target.listenerComponent} $user"
            AppPermission.ACCESSIBILITY -> enableAccessibility(target)
        }
    }

    /**
     * The enabled services are one shared list, so FrameX is appended to it. Overwriting it
     * would switch off a screen reader, and a failed read must change nothing.
     */
    private fun enableAccessibility(target: GrantTarget): String {
        val settings = "settings --user ${target.userId}"
        val own = "'${target.accessibilityComponent}'"
        return "cur=$($settings get secure $ENABLED_SERVICES) || exit 1; " +
            "case \":\$cur:\" in *:$own:*) ;; *) " +
            "if [ -z \"\$cur\" ] || [ \"\$cur\" = null ]; then new=$own; else new=\"\$cur\":$own; fi; " +
            "$settings put secure $ENABLED_SERVICES \"\$new\" || exit 1;; esac; " +
            "$settings put secure accessibility_enabled 1"
    }
}
