package com.framex.app.ui.screens.overlay

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp
import com.framex.app.metrics.MetricCapability
import com.framex.app.metrics.MetricModuleId
import com.framex.app.metrics.MetricReadStatus
import com.framex.app.metrics.toCapability

/** Exact rendered height every module row must occupy — the reorder maths relies on it. */
val MODULE_ROW_HEIGHT = 84.dp

/** Vertical gap below each module row. */
val MODULE_ROW_SPACING = 12.dp

@Immutable
data class ModuleRowState(
    val id: MetricModuleId,
    val enabled: Boolean,
    val showIcon: Boolean = true,
    val capability: MetricCapability = MetricReadStatus.Ok.toCapability()
)

@Immutable
data class OverlayCustomizationUiState(
    val selectedMode: String = "Compact",
    val modules: List<ModuleRowState> = emptyList(),
    val opacity: Float = 0.75f,
    val overlayScale: Float = 1.0f,
    val useMonospace: Boolean = false,
    val colorIndex: Int = 0,

    /** Container look saved in Appearance; shown here so the preview matches the real overlay. */
    val textSize: Int = 1,
    val bgColorIndex: Int = 0,
    val borderColorIndex: Int = 0,
    val textColorIndex: Int = 0,
    val hasChanges: Boolean = false
)

sealed interface OverlayCustomizationUiEvent {
    data class SelectMode(val mode: String) : OverlayCustomizationUiEvent
    data class ReorderModules(val from: Int, val to: Int) : OverlayCustomizationUiEvent
    data class ToggleModuleEnabled(val id: MetricModuleId, val enabled: Boolean) : OverlayCustomizationUiEvent
    data class ToggleModuleIcon(val id: MetricModuleId) : OverlayCustomizationUiEvent
    data object ResetToDefaultOrder : OverlayCustomizationUiEvent
    data object SaveSettings : OverlayCustomizationUiEvent
}

sealed interface OverlayCustomizationEffect {
    data class ShowToast(val messageRes: Int) : OverlayCustomizationEffect
}
