package com.framex.app.overlay

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.framex.app.MainActivity
import com.framex.app.R

/** Builds the persistent FrameX overlay notification from the current visibility state. */
object OverlayNotificationBuilder {

    fun build(
        context: Context,
        isOverlayVisible: Boolean,
        isTemporarilyHidden: Boolean = false
    ): Notification {
        val active = isOverlayVisible || isTemporarilyHidden
        val title = if (active) R.string.overlay_notif_title_active else R.string.overlay_notif_title_stopped

        return NotificationCompat.Builder(context, OverlayService.CHANNEL_ID)
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(R.string.overlay_notif_content_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingActivityIntent(context))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.overlay_notif_content_text)))
            .addAction(primaryAction(context, isOverlayVisible, isTemporarilyHidden))
            .addAction(secondaryAction(context, active))
            .build()
    }

    private fun primaryAction(
        context: Context,
        isOverlayVisible: Boolean,
        isTemporarilyHidden: Boolean
    ): NotificationCompat.Action = when {
        isOverlayVisible -> action(
            context,
            R.drawable.ic_action_close,
            context.getString(R.string.overlay_notif_action_hide_temporarily),
            OverlayNotificationActionReceiver.ACTION_TEMP_HIDE_OVERLAY,
            REQUEST_CODE_PRIMARY
        )
        isTemporarilyHidden -> action(
            context,
            R.drawable.ic_action_play,
            context.getString(R.string.overlay_notif_action_restore),
            OverlayNotificationActionReceiver.ACTION_RESTORE_OVERLAY,
            REQUEST_CODE_PRIMARY
        )
        else -> action(
            context,
            R.drawable.ic_action_play,
            context.getString(R.string.overlay_notif_action_start),
            OverlayNotificationActionReceiver.ACTION_START_OVERLAY,
            REQUEST_CODE_PRIMARY
        )
    }

    private fun secondaryAction(
        context: Context,
        isSessionActive: Boolean
    ): NotificationCompat.Action = if (isSessionActive) {
        action(
            context,
            R.drawable.ic_action_close,
            context.getString(R.string.overlay_notif_action_exit),
            OverlayNotificationActionReceiver.ACTION_EXIT_APP,
            REQUEST_CODE_SECONDARY
        )
    } else {
        action(
            context,
            R.drawable.ic_action_dashboard,
            context.getString(R.string.overlay_notif_action_open),
            OverlayNotificationActionReceiver.ACTION_OPEN_APP,
            REQUEST_CODE_SECONDARY
        )
    }

    private fun action(
        context: Context,
        icon: Int,
        label: String,
        broadcastAction: String,
        requestCode: Int
    ): NotificationCompat.Action {
        val intent = Intent(context, OverlayNotificationActionReceiver::class.java).apply {
            action = broadcastAction
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(icon, label, pendingIntent).build()
    }

    private fun pendingActivityIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_CONTENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val REQUEST_CODE_CONTENT = 100
    private const val REQUEST_CODE_PRIMARY = 101
    private const val REQUEST_CODE_SECONDARY = 102
}
