package com.framex.app.metrics

import com.framex.app.R
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/**
 * Readiness of a diagnostic channel (FPS, CPU, thermal sensors, top process, etc.).
 * Lets the UI distinguish real measurements from restricted or unsupported states.
 */
enum class MetricReadStatus {
    /** First poll has not completed yet. */
    Loading,

    /** Parsed usable data on this cycle. */
    Ok,

    /** Shizuku binder missing or permission not granted. */
    NoShizuku,

    /** Kernel or SELinux policy blocked access to the underlying sysfs/procfs node. */
    PermissionDenied,

    /** Device firmware or hardware HAL does not expose this sensor or feature. */
    HardwareUnsupported,

    /** Command ran but returned blank output. */
    EmptyOutput,

    /** Non-blank dump that did not match any known entries. */
    ParseFailed,

    /** Channel is live but this sample/sensor has nothing to show. */
    NoData,

    /** Showing last successful sample after a short run of transient failures. */
    Stale
}

/**
 * High-level capability classification for UI cards, module toggles, and diagnostics.
 */
@Immutable
data class MetricCapability(
    val isAvailable: Boolean,
    val status: MetricReadStatus,
    @StringRes val shortBadgeRes: Int,
    @StringRes val explanationRes: Int
)

fun MetricReadStatus.toCapability(requiresShizuku: Boolean = false): MetricCapability = when (this) {
    MetricReadStatus.Ok,
    MetricReadStatus.Stale -> MetricCapability(
        isAvailable = true,
        status = this,
        shortBadgeRes = R.string.cap_badge_active,
        explanationRes = R.string.cap_expl_active
    )
    MetricReadStatus.Loading -> MetricCapability(
        isAvailable = true,
        status = this,
        shortBadgeRes = R.string.cap_badge_initializing,
        explanationRes = R.string.cap_expl_initializing
    )
    MetricReadStatus.NoShizuku -> MetricCapability(
        isAvailable = false,
        status = this,
        shortBadgeRes = R.string.cap_badge_requires_shizuku,
        explanationRes = R.string.cap_expl_needs_shizuku
    )
    MetricReadStatus.PermissionDenied -> MetricCapability(
        isAvailable = false,
        status = this,
        shortBadgeRes = if (requiresShizuku) R.string.cap_badge_requires_shizuku else R.string.cap_badge_selinux,
        explanationRes = if (requiresShizuku) R.string.cap_expl_selinux_shizuku else R.string.cap_expl_selinux
    )
    MetricReadStatus.HardwareUnsupported,
    MetricReadStatus.EmptyOutput,
    MetricReadStatus.ParseFailed,
    MetricReadStatus.NoData -> MetricCapability(
        isAvailable = false,
        status = this,
        shortBadgeRes = R.string.cap_badge_unsupported,
        explanationRes = R.string.cap_expl_unsupported
    )
}
