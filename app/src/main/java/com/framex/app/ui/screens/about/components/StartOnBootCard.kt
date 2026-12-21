package com.framex.app.ui.screens.about.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R

/** Opt-in switch for restoring the overlay after the phone restarts; off by default. */
@Composable
fun StartOnBootCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.startup_section_title,
    titleRes = R.string.startup_toggle_title,
    descriptionRes = R.string.startup_toggle_desc,
    icon = Icons.Default.PowerSettingsNew,
    enabled = enabled,
    onToggle = onToggle,
    modifier = modifier
)
