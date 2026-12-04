package com.framex.app.ui.screens.thermal

/** Warning levels used to colour and flag readings on the Thermal Diagnostics screen. */
object ThermalThresholds {
    const val SOC_WARN_C = 70f
    const val BATTERY_WARN_C = 42f
    const val JITTER_WARN_PERCENT = 12f

    /**
     * Divisor behind the jank rate. The jank count comes from a SurfaceFlinger timestats dump
     * and this value was inherited unverified, so treat the rate as relative, not exact.
     */
    const val JANK_RATE_DIVISOR = 3.0f
}
