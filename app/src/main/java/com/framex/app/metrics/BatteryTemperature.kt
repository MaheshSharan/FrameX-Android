package com.framex.app.metrics

/**
 * Battery temperature in °C. The battery broadcast is the primary source; some ROMs report 0 or
 * omit it, so the thermal service's battery sensor is the fallback. 0 means no reading.
 */
internal fun resolveBatteryTempC(broadcastC: Float, thermalServiceC: Float): Float =
    if (broadcastC > 0f) broadcastC else thermalServiceC.coerceAtLeast(0f)
