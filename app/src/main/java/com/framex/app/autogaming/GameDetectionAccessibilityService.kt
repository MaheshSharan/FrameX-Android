package com.framex.app.autogaming

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Event-driven game detector backed by [AccessibilityService]. The OS pushes
 * [AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED] only when the active window changes, so there is
 * zero background polling, zero wakeups while idle, and no persistent watchdog notification.
 */
@AndroidEntryPoint
class GameDetectionAccessibilityService : AccessibilityService() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var autoGamingController: AutoGamingController
    @Inject lateinit var gamingModeEngine: GamingModeEngine

    private var serviceScope: CoroutineScope? = null
    private var defaultImePackage: String? = null
    private val _foregroundGame = MutableStateFlow<String?>(null)

    override fun onServiceConnected() {
        super.onServiceConnected()
        defaultImePackage = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        )?.substringBefore('/')
        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        serviceScope = scope
        scope.launch {
            autoGamingController.run(_foregroundGame.asStateFlow())
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!settingsRepository.autoGameModeEnabled.value) {
            if (_foregroundGame.value != null) _foregroundGame.value = null
            return
        }
        val pkg = event.packageName?.toString()?.takeIf { it.isNotEmpty() } ?: return
        if (isTransientSystemWindow(pkg)) return
        val isSelectedGame = pkg in settingsRepository.launcherGames.value
        // Overlays and popups of other apps (HyperOS barrage, security center, FrameX's own
        // banner) are not full screen and must not read as the game leaving the foreground.
        // Trade-off: leaving for a floating or split-screen window is only noticed at the next
        // full-screen event.
        if (!isSelectedGame && !event.isFullScreen) return
        _foregroundGame.value = if (isSelectedGame) pkg else null
    }

    override fun onInterrupt() = Unit

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (autoGamingController.ownsSession) {
            gamingModeEngine.recoveryScope.launch { autoGamingController.onTaskRemoved() }
        }
    }

    override fun onDestroy() {
        serviceScope?.cancel()
        serviceScope = null
        _foregroundGame.value = null
        super.onDestroy()
    }

    private fun isTransientSystemWindow(pkg: String): Boolean =
        pkg in TRANSIENT_PACKAGES || pkg == defaultImePackage

    companion object {
        private val TRANSIENT_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )

        fun isEnabled(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val target = ComponentName(context, GameDetectionAccessibilityService::class.java)
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component == target) return true
            }
            return false
        }
    }
}
