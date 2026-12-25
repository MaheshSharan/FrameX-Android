package com.framex.app.gaming.catalog

import com.framex.app.device.DeviceDiagnosticManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** The one place a [ResolveContext] is built, so every command sees the real display. */
@Singleton
class ResolveContextFactory internal constructor(private val refreshRateHz: () -> Int) {

    @Inject
    constructor(device: DeviceDiagnosticManager) : this({ device.getMaxHardwareRefreshRate().roundToInt() })

    fun create(targetPackage: String?, uid: Int? = null) = ResolveContext(
        targetPackage = targetPackage,
        uid = uid,
        refreshRateHz = refreshRateHz()
    )
}
