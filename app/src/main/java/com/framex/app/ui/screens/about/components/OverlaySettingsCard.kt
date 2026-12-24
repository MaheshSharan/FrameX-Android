package com.framex.app.ui.screens.about.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R

/** Lets the user lock the overlay gestures that are easy to trigger by accident. */
@Composable
fun OverlaySettingsCard(
    tapToCollapse: Boolean,
    longPressSwitch: Boolean,
    onTapToCollapse: (Boolean) -> Unit,
    onLongPressSwitch: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.overlay_settings_title,
    titleRes = R.string.overlay_tap_collapse_title,
    descriptionRes = R.string.overlay_tap_collapse_desc,
    icon = Icons.Default.Layers,
    enabled = tapToCollapse,
    onToggle = onTapToCollapse,
    modifier = modifier
) {
    ToggleSettingRow(
        titleRes = R.string.overlay_long_press_title,
        descriptionRes = R.string.overlay_long_press_desc,
        enabled = longPressSwitch,
        onToggle = onLongPressSwitch
    )
}
