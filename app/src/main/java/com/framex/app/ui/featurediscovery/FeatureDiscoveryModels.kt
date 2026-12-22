package com.framex.app.ui.featurediscovery

import androidx.annotation.StringRes
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes

enum class DiscoveryScreenId {
    PERMISSIONS
}

data class DiscoveryAction(
    @StringRes val labelRes: Int,
    val intentBuilder: (Context) -> Intent
)

data class DiscoveryGuideDefinition(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val stepRes: List<Int> = emptyList(),
    @DrawableRes val imageResId: Int? = null,
    val actions: List<DiscoveryAction> = emptyList()
)

sealed class DiscoveryGuideState {
    data object Hidden : DiscoveryGuideState()

    data class Active(
        val screenId: DiscoveryScreenId,
        val guide: DiscoveryGuideDefinition
    ) : DiscoveryGuideState()
}

data class DiscoveryCompletionEvent(
    val screenId: DiscoveryScreenId,
    @StringRes val messageRes: Int,
    @StringRes val actionLabelRes: Int? = null
)

sealed interface DiscoveryUiEffect {
    data class LaunchAction(val action: DiscoveryAction) : DiscoveryUiEffect
}
