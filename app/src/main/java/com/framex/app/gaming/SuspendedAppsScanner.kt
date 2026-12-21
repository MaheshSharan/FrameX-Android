package com.framex.app.gaming

import android.content.Context
import android.content.pm.ApplicationInfo
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads which apps Android reports as suspended right now. The shell only returns an exit code
 * for a suspend or unsuspend call, so this is the check that tells whether the call really took
 * effect. It needs no privilege. The package list is large, so the read runs on the IO dispatcher.
 */
@Singleton
open class SuspendedAppsScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Suspended packages, or null when the package list could not be read. */
    open suspend fun suspendedPackages(): Set<String>? = withContext(Dispatchers.IO) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getInstalledApplications(0)
                .filter { isSuspended(it.flags) }
                .mapTo(HashSet()) { it.packageName }
        } catch (e: RuntimeException) {
            FrameXLog.e("Suspended app scan failed", e, tag = TAG)
            null
        }
    }

    companion object {
        private const val TAG = "SuspendedAppsScanner"

        fun isSuspended(flags: Int): Boolean = flags and ApplicationInfo.FLAG_SUSPENDED != 0
    }
}
