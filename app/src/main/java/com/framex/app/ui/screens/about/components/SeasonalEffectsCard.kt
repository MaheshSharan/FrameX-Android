package com.framex.app.ui.screens.about.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R

/** Holiday-window toggle allowing users to disable seasonal snow, lights, frost, and logo hat. */
@Composable
fun SeasonalEffectsCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.seasonal_section_title,
    titleRes = R.string.seasonal_toggle_title,
    descriptionRes = R.string.seasonal_toggle_desc,
    icon = Icons.Default.AcUnit,
    enabled = enabled,
    onToggle = onToggle,
    modifier = modifier
)
