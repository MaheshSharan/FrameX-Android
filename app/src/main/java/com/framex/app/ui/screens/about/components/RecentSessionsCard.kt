package com.framex.app.ui.screens.about.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R

/** Opt-in switch for keeping a summary of each Gaming Mode session; off by default. */
@Composable
fun RecentSessionsCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.dashboard_recent_sessions,
    titleRes = R.string.recent_sessions_toggle_title,
    descriptionRes = R.string.recent_sessions_toggle_desc,
    icon = Icons.Default.History,
    enabled = enabled,
    onToggle = onToggle,
    modifier = modifier
)
