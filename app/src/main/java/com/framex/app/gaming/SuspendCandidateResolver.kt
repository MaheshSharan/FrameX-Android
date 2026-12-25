package com.framex.app.gaming

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Process
import com.framex.app.permissions.ShizukuIntents
import com.framex.app.utils.FrameXLog
import javax.inject.Inject
import javax.inject.Singleton

/** How an installed app relates to suspension, decided from its flags and uid alone. */
internal enum class AppKind {
    /** Installed by the user; always eligible for suspension. */
    USER,

    /** A system or updated-system app with a launcher icon; eligible when the OEM toggle is on. */
    SYSTEM_LAUNCHABLE,

    /** Background or core system software; never touched. */
    OTHER
}

/**
 * The outcome of one planning pass: what to suspend, and which eligible apps were kept with
 * every reason, so the audit log can explain each app that was left running.
 */
data class SuspendPlan(
    val candidates: List<String>,
    val kept: Map<String, List<String>>
)

/**
 * Decides which installed apps Gaming Mode suspends. There are no package-name lists: an app is
 * a candidate by what it is (user-installed, or a user-facing system app with the OEM toggle on)
 * and is kept when the user chose it for something (whitelist, game, default role).
 *
 * System apps are only offered when they have a launcher icon, are not persistent and do not run
 * under a system uid. That keeps SystemUI, telephony, providers and similar core software out of
 * reach on every ROM without naming them.
 */
@Singleton
class SuspendCandidateResolver @Inject constructor(
    private val roleResolver: AppRoleResolver
) {

    /** User-installed apps the user can whitelist; FrameX and its privileged backend are left out. */
    fun userApps(context: Context): List<AppInfo> = listApps(context, AppKind.USER)

    /** User-facing system apps (the "OEM" group) the user can whitelist. */
    fun systemApps(context: Context): List<AppInfo> = listApps(context, AppKind.SYSTEM_LAUNCHABLE)

    /** Packages holding a default role, for showing why an app can never be suspended. */
    fun protectedRoles(context: Context): Map<String, ProtectionRole> = roleResolver.resolve(context)

    /** True for the apps FrameX itself depends on, which no toggle may suspend. */
    fun isNeverSuspendable(context: Context, packageName: String): Boolean =
        packageName in alwaysKept(context)

    /**
     * The packages to suspend now, one log line per eligible app saying why it was kept or taken.
     * An app holding a default role is kept unless the user overrode that in [roleOverrides].
     * Packages the user disabled or suspended outside FrameX stay untouched, but ones FrameX
     * suspended in an earlier unfinished session ([frameXSuspended]) remain eligible and tracked.
     */
    fun resolve(
        context: Context,
        whitelist: Set<String>,
        launcherGames: Set<String>,
        roleOverrides: Set<String>,
        includeSystemApps: Boolean,
        frameXSuspended: Set<String>,
        unsuspendable: Set<String> = emptySet()
    ): SuspendPlan {
        val installed = installedApps(context) ?: return SuspendPlan(emptyList(), emptyMap())
        val launchable = launchablePackages(context)
        val keepReasons = keepReasons(context, whitelist, launcherGames, roleOverrides)
        val candidates = mutableListOf<String>()
        val kept = LinkedHashMap<String, List<String>>()
        var untouched = 0
        for (app in installed) {
            val pkg = app.packageName
            val kind = classify(app.flags, app.uid, pkg in launchable)
            if (!isEligible(kind, includeSystemApps)) {
                untouched++
                continue
            }
            val reasons = keepReasons[pkg].orEmpty() +
                (if (isOutsideFrameX(app, frameXSuspended)) listOf("disabled or suspended outside FrameX") else emptyList()) +
                (if (pkg in unsuspendable) listOf("Android refused to suspend it on this device") else emptyList())
            if (reasons.isEmpty()) {
                candidates.add(pkg)
                FrameXLog.i("SUSPEND $pkg (${kind.name.lowercase()})", tag = TAG)
            } else {
                kept[pkg] = reasons
                FrameXLog.i("SKIP $pkg: ${reasons.joinToString("; ")}", tag = TAG)
            }
        }
        FrameXLog.i(
            "Decisions: ${candidates.size} to suspend, $untouched core or ineligible apps untouched, " +
                "${installed.size} installed, systemApps=${if (includeSystemApps) "included" else "excluded"}",
            tag = TAG
        )
        return SuspendPlan(candidates, kept)
    }

    private fun keepReasons(
        context: Context,
        whitelist: Set<String>,
        launcherGames: Set<String>,
        roleOverrides: Set<String>
    ): Map<String, List<String>> {
        val reasons = mutableMapOf<String, MutableList<String>>()
        fun keep(packages: Collection<String>, reason: String) =
            packages.forEach { reasons.getOrPut(it) { mutableListOf() }.add(reason) }
        keep(alwaysKept(context), "FrameX or its privileged backend")
        keep(whitelist, "user whitelist")
        keep(launcherGames, "launcher game")
        roleResolver.resolve(context)
            .filterKeys { it !in roleOverrides }
            .forEach { (pkg, role) -> keep(listOf(pkg), "default role ${role.name}") }
        return reasons
    }

    private fun alwaysKept(context: Context): Set<String> = setOf(context.packageName, ShizukuIntents.PACKAGE)

    private fun isOutsideFrameX(app: ApplicationInfo, frameXSuspended: Set<String>): Boolean {
        val offOrSuspended = !app.enabled || (app.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
        return offOrSuspended && app.packageName !in frameXSuspended
    }

    private fun listApps(context: Context, wanted: AppKind): List<AppInfo> {
        val installed = installedApps(context) ?: return emptyList()
        val launchable = launchablePackages(context)
        val pm = context.packageManager
        val hidden = alwaysKept(context)
        return installed
            .filter { it.packageName !in hidden && classify(it.flags, it.uid, it.packageName in launchable) == wanted }
            .map { app ->
                val label = runCatching { pm.getApplicationLabel(app).toString() }
                    .getOrDefault(app.packageName.substringAfterLast('.'))
                AppInfo(app.packageName, label, isGame = app.category == ApplicationInfo.CATEGORY_GAME)
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun installedApps(context: Context): List<ApplicationInfo>? = try {
        @Suppress("DEPRECATION")
        context.packageManager.getInstalledApplications(0)
    } catch (e: RuntimeException) {
        FrameXLog.e("Installed app query failed", e, tag = TAG)
        null
    }

    private fun launchablePackages(context: Context): Set<String> = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        context.packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    } catch (e: RuntimeException) {
        FrameXLog.e("Launcher activity query failed", e, tag = TAG)
        emptySet()
    }

    internal companion object {
        private const val TAG = "SuspendCandidates"

        fun classify(flags: Int, uid: Int, isLaunchable: Boolean): AppKind {
            val isSystem = flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (!isSystem) return AppKind.USER
            val isCore = flags and ApplicationInfo.FLAG_PERSISTENT != 0 || uid < Process.FIRST_APPLICATION_UID
            return if (isLaunchable && !isCore) AppKind.SYSTEM_LAUNCHABLE else AppKind.OTHER
        }

        fun isEligible(kind: AppKind, includeSystemApps: Boolean): Boolean =
            kind == AppKind.USER || (kind == AppKind.SYSTEM_LAUNCHABLE && includeSystemApps)
    }
}
