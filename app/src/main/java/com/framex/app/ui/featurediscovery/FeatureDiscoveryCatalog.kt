package com.framex.app.ui.featurediscovery

import androidx.annotation.StringRes
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.framex.app.R

object FeatureDiscoveryCatalog {

    fun guideFor(screenId: DiscoveryScreenId): DiscoveryGuideDefinition? = when (screenId) {
        DiscoveryScreenId.PERMISSIONS -> permissionsGuide()
    }

    private fun permissionsGuide() = DiscoveryGuideDefinition(
        titleRes = R.string.discovery_battery_title,
        subtitleRes = R.string.discovery_battery_subtitle,
        stepRes = listOf(
            R.string.discovery_battery_step1,
            R.string.discovery_battery_step2,
            R.string.discovery_battery_step3
        ),
        imageResId = R.drawable.guide_battery_unrestricted,
        actions = listOf(
            DiscoveryAction(R.string.discovery_battery_action) { ctx ->
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${ctx.packageName}")
                }
            }
        )
    )

    @StringRes
    fun completionMessage(screenId: DiscoveryScreenId): Int = when (screenId) {
        DiscoveryScreenId.PERMISSIONS -> R.string.discovery_done_message
    }
}
