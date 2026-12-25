package com.framex.app.overlay

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.framex.app.gaming.GamingModeService
import com.framex.app.metrics.SessionLogger
import javax.inject.Inject

/**
 * Handles taps on the FrameX overlay notification's action buttons.
 *
 * Manifest-declared (not runtime-registered) so delivery does not depend on our process
 * already being alive when the system dispatches the [android.app.PendingIntent]. Not
 * exported: only our own PendingIntents target this receiver.
 *
 * All actions are debounced against rapid double-taps, since a system tray button can be
 * tapped faster than a rebuild-and-renotify cycle completes.
 */
@AndroidEntryPoint
class OverlayNotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var overlayManager: OverlayManager

    @Inject
    lateinit var gamingModeEngine: GamingModeEngine

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var sessionLogger: SessionLogger

    override fun onReceive(context: Context, intent: Intent) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastActionElapsedMs < DEBOUNCE_WINDOW_MS) {
            FrameXLog.d("Ignoring notification action tap within debounce window")
            return
        }
        lastActionElapsedMs = now

        when (intent.action) {
            ACTION_START_OVERLAY -> {
                overlayManager.showOverlay()
                renotify(context)
            }
            ACTION_STOP_OVERLAY -> {
                overlayManager.hideOverlay()
                renotify(context)
            }
            ACTION_TEMP_HIDE_OVERLAY -> {
                overlayManager.temporarilyHideOverlay()
                renotify(context)
            }
            ACTION_RESTORE_OVERLAY -> {
                overlayManager.restoreTemporarilyHiddenOverlay()
                renotify(context)
            }
            ACTION_OPEN_APP -> {
                openApp(context)
            }
            ACTION_EXIT_APP -> {
                exitApp(context)
            }
            else -> FrameXLog.w("Unknown overlay notification action: ${intent.action}")
        }
    }

    private fun renotify(context: Context) {
        val notification = OverlayNotificationBuilder.build(
            context = context,
            isOverlayVisible = overlayManager.isOverlayVisible.value,
            isTemporarilyHidden = overlayManager.isTemporarilyHidden.value
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(OverlayService.NOTIFICATION_ID, notification)
    }

    private fun openApp(context: Context) {
        val launchIntent = Intent(context, com.framex.app.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(launchIntent)
    }

    /**
     * Fully tears down FrameX: cancels the notification and stops the overlay service
     * immediately (so the user sees FrameX gone from the shade and screen right away),
     * then deactivates Gaming Mode gracefully in the background before force-stopping the
     * whole process.
     *
     * Ordering matters here to avoid two race conditions:
     *  1. We must call stopService(), never startService(), to tear down the overlay
     *     service. startService() on an already-stopped (or stopping) instance triggers a
     *     fresh onCreate(), which unconditionally re-shows the overlay -- that was the bug
     *     where the overlay reappeared 2-3s after Exit App.
     *  2. Gaming Mode teardown does Shizuku IPC and must not block onReceive/the main
     *     thread, but it must still complete (restoring suspended apps, disabling DND)
     *     before the process is killed, or the device is left in a degraded state.
     */
    private fun exitApp(context: Context) {
        overlayManager.hideOverlay()
        settingsRepository.setOverlayWasRunning(false)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(OverlayService.NOTIFICATION_ID)

        val stopIntent = Intent(context, OverlayService::class.java)
        context.stopService(stopIntent)

        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        receiverScope.launch {
            try {
                if (GamingModeEngine.isActive.value) {
                    gamingModeEngine.disableGamingMode()
                }
                context.stopService(Intent(context, GamingModeService::class.java))
                // Killing the process drops anything still queued, so write it out first.
                withTimeoutOrNull(EXIT_FLUSH_TIMEOUT_MS) {
                    sessionLogger.stopRecordingAndAwait()
                    settingsRepository.flushAllWrites()
                }
            } catch (e: Exception) {
                FrameXLog.e("Failed to deactivate Gaming Mode during Exit App", e)
            } finally {
                Process.killProcess(Process.myPid())
            }
        }
    }

    companion object {
        const val ACTION_START_OVERLAY = "com.framex.app.ACTION_NOTIF_START_OVERLAY"
        const val ACTION_STOP_OVERLAY = "com.framex.app.ACTION_NOTIF_STOP_OVERLAY"
        const val ACTION_TEMP_HIDE_OVERLAY = "com.framex.app.ACTION_NOTIF_TEMP_HIDE_OVERLAY"
        const val ACTION_RESTORE_OVERLAY = "com.framex.app.ACTION_NOTIF_RESTORE_OVERLAY"
        const val ACTION_OPEN_APP = "com.framex.app.ACTION_NOTIF_OPEN_APP"
        const val ACTION_EXIT_APP = "com.framex.app.ACTION_NOTIF_EXIT_APP"

        private const val DEBOUNCE_WINDOW_MS = 500L
        private const val EXIT_FLUSH_TIMEOUT_MS = 3_000L
        @Volatile private var lastActionElapsedMs = 0L
    }
}
