package com.framex.app.overlay

import android.graphics.Point
import android.os.Build
import android.view.WindowManager

/** Current window size in pixels, from window metrics where available. */
fun WindowManager.screenSize(): Point {
    val size = Point()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = currentWindowMetrics.bounds
        size.x = bounds.width()
        size.y = bounds.height()
    } else {
        @Suppress("DEPRECATION")
        defaultDisplay.getSize(size)
    }
    return size
}
