package com.framex.app.gaming

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.VpnService
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import com.framex.app.utils.FrameXLog
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finds the apps that currently hold a role the user picked, by asking Android who holds it.
 * No package names are listed here, so it works the same on every device and ROM.
 *
 * Only the real holder of a role counts. Asking the system "who can handle this intent" lists
 * every installed app that merely could, which previously protected messengers, assistants and
 * VPN clients that nobody had chosen for that role.
 */
@Singleton
class AppRoleResolver @Inject constructor() {

    /** Every package holding a role right now, mapped to the first role it holds. */
    fun resolve(context: Context): Map<String, ProtectionRole> {
        val roles = LinkedHashMap<String, ProtectionRole>()
        fun add(role: ProtectionRole, packages: Collection<String>) =
            packages.forEach { roles.putIfAbsent(it, role) }
        add(ProtectionRole.SMS, safely("SMS") { defaultSms(context) })
        add(ProtectionRole.DIALER, safely("dialer") { defaultDialer(context) })
        add(ProtectionRole.HOME, safely("home") { homeApps(context) })
        add(ProtectionRole.BROWSER, safely("browser") { defaultBrowser(context) })
        add(ProtectionRole.ASSISTANT, safely("assistant") { assistants(context) })
        add(ProtectionRole.KEYBOARD, safely("keyboard") { enabledKeyboards(context) })
        add(ProtectionRole.ACCESSIBILITY, safely("accessibility") { accessibilityServices(context) })
        add(ProtectionRole.AUTOFILL, safely("autofill") { autofillService(context) })
        add(ProtectionRole.VPN, safely("VPN") { activeVpnApps(context) })
        return roles
    }

    private inline fun safely(role: String, block: () -> Set<String>): Set<String> =
        try {
            block()
        } catch (e: SecurityException) {
            FrameXLog.w("Role lookup denied: $role", e, tag = TAG)
            emptySet()
        } catch (e: RuntimeException) {
            FrameXLog.w("Role lookup failed: $role", e, tag = TAG)
            emptySet()
        }

    private fun defaultSms(context: Context): Set<String> =
        setOfNotNull(Telephony.Sms.getDefaultSmsPackage(context)?.takeIf { it.isNotEmpty() })

    private fun defaultDialer(context: Context): Set<String> =
        setOfNotNull(context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage)

    /** With no home app chosen the system asks every time, so all candidates stay protected. */
    private fun homeApps(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return resolveDefault(context.packageManager, intent, protectAllIfUnset = true)
    }

    private fun defaultBrowser(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BROWSER_PROBE_URL))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        return resolveDefault(context.packageManager, intent, protectAllIfUnset = false)
    }

    private fun resolveDefault(pm: PackageManager, intent: Intent, protectAllIfUnset: Boolean): Set<String> {
        val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName ?: return emptySet()
        if (resolved != RESOLVER_PACKAGE) return setOf(resolved)
        if (!protectAllIfUnset) return emptySet()
        return pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }

    private fun assistants(context: Context): Set<String> =
        listOf("assistant", "voice_interaction_service")
            .mapNotNull { packageOf(Settings.Secure.getString(context.contentResolver, it)) }
            .toSet()

    private fun enabledKeyboards(context: Context): Set<String> =
        context.getSystemService(InputMethodManager::class.java)
            ?.enabledInputMethodList.orEmpty()
            .map { it.packageName }
            .toSet()

    private fun accessibilityServices(context: Context): Set<String> =
        context.getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .toSet()

    private fun autofillService(context: Context): Set<String> =
        setOfNotNull(packageOf(Settings.Secure.getString(context.contentResolver, "autofill_service")))

    /**
     * Android does not tell an app which VPN owns the tunnel, so this reads the always-on VPN
     * setting first and otherwise protects every VPN client while a tunnel is actually up.
     * With no tunnel up nothing is protected, so idle VPN clients can be suspended.
     */
    private fun activeVpnApps(context: Context): Set<String> {
        if (!isVpnTunnelUp(context)) return emptySet()
        packageOf(Settings.Secure.getString(context.contentResolver, "always_on_vpn_app"))
            ?.let { return setOf(it) }
        return context.packageManager.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0)
            .mapNotNull { it.serviceInfo?.packageName }
            .toSet()
    }

    private fun isVpnTunnelUp(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** Accepts both `pkg/Class` component strings and bare package names. */
    private fun packageOf(flat: String?): String? {
        if (flat.isNullOrBlank()) return null
        return ComponentName.unflattenFromString(flat)?.packageName ?: flat.takeIf { '/' !in it }
    }

    private companion object {
        const val TAG = "AppRoleResolver"
        const val RESOLVER_PACKAGE = "android"
        const val BROWSER_PROBE_URL = "https://www.example.com"
    }
}
