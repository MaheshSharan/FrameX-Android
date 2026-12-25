package com.framex.app.ui.screens.about.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R

/** Opt-in: read only what is on screen, and keep no thermal history during Gaming Mode. */
@Composable
fun BatterySaverCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.battery_saver_section,
    titleRes = R.string.battery_saver_title,
    descriptionRes = R.string.battery_saver_desc,
    icon = Icons.Default.BatterySaver,
    enabled = enabled,
    onToggle = onToggle,
    modifier = modifier
)
