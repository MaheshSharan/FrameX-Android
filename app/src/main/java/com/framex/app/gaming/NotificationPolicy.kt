package com.framex.app.gaming

import android.app.Notification

/**
 * Which notifications stay while Gaming Mode clears the tray. Calls, alarms, navigation, media
 * controls and anything a service keeps ongoing must stay, because dismissing them breaks the
 * feature behind them. FrameX's own notifications stay so the session can be controlled.
 */
internal fun keepNotificationDuringGaming(
    packageName: String,
    ownPackage: String,
    category: String?,
    flags: Int
): Boolean {
    if (packageName == ownPackage) return true
    if (flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0) return true
    return category in KEPT_CATEGORIES
}

private val KEPT_CATEGORIES = setOf(
    Notification.CATEGORY_CALL,
    Notification.CATEGORY_ALARM,
    Notification.CATEGORY_NAVIGATION,
    Notification.CATEGORY_TRANSPORT,
    Notification.CATEGORY_PROGRESS
)
