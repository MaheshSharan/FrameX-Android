package com.framex.app.gaming

import android.app.NotificationManager
import android.content.Context
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog

/**
 * Do Not Disturb during Gaming Mode, only when the person has granted notification policy
 * access. The filter in effect before the session is saved, so ending the session puts back
 * what the person had. Nothing is changed when no filter was saved, and a filter the person
 * changed during the session is left alone.
 */
internal object GamingDnd {
    private const val TAG = "GamingDnd"
    private const val PRIORITY = NotificationManager.INTERRUPTION_FILTER_PRIORITY
    private val VALID_FILTERS = NotificationManager.INTERRUPTION_FILTER_ALL..NotificationManager.INTERRUPTION_FILTER_ALARMS

    /** True for a filter that can be set again; UNKNOWN and unlisted values cannot. */
    internal fun isRestorable(filter: Int): Boolean = filter in VALID_FILTERS

    /**
     * Only a filter that lets everything through is tightened. Priority-only, alarms-only and
     * total silence are already as quiet or quieter, and a session must never loosen them.
     */
    internal fun shouldTighten(current: Int): Boolean = current == NotificationManager.INTERRUPTION_FILTER_ALL

    /** The filter to set when the session ends, or null when it must not be touched. */
    internal fun restoreTarget(saved: Int?, current: Int): Int? =
        saved?.takeIf { isRestorable(it) && current == PRIORITY }

    /** Saves the current filter once, then allows priority interruptions only if it was wide open. */
    suspend fun enable(context: Context, settings: SettingsRepository) {
        val manager = manager(context) ?: return
        if (settings.getGamingDndBaseline() == null) {
            val current = manager.currentInterruptionFilter
            if (!isRestorable(current) || !shouldTighten(current)) return
            settings.setGamingDndBaseline(current)
            if (!settings.flushRecoveryWrites()) {
                FrameXLog.w("DND baseline not durable; leaving Do Not Disturb unchanged", tag = TAG)
                settings.setGamingDndBaseline(null)
                return
            }
        }
        runCatching { manager.setInterruptionFilter(PRIORITY) }
            .onFailure { FrameXLog.w("Could not enable Do Not Disturb", it, tag = TAG) }
    }

    /** Puts the saved filter back and forgets it, whether or not it could be set. */
    fun restore(context: Context, settings: SettingsRepository) {
        val saved = settings.getGamingDndBaseline()
        val manager = manager(context)
        if (manager == null) {
            if (saved != null) FrameXLog.w("DND access is gone; dropping the saved filter", tag = TAG)
        } else {
            restoreTarget(saved, manager.currentInterruptionFilter)?.let { target ->
                runCatching { manager.setInterruptionFilter(target) }
                    .onFailure { FrameXLog.w("Could not restore Do Not Disturb", it, tag = TAG) }
            }
        }
        if (saved != null) settings.setGamingDndBaseline(null)
    }

    private fun manager(context: Context): NotificationManager? {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return manager?.takeIf { it.isNotificationPolicyAccessGranted }
    }
}
