package com.framex.app.ui.screens.about.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.metrics.RecordableMetric
import com.framex.app.ui.theme.FrameXAccessibility

/**
 * Opt-in switch for keeping a timeline of each Gaming Mode session, off by default. While it is
 * on, one switch per metric decides what a session reads.
 */
@Composable
fun RecentSessionsCard(
    enabled: Boolean,
    selectedMetricIds: Set<String>,
    onToggle: (Boolean) -> Unit,
    onToggleMetric: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) = ToggleSettingCard(
    sectionTitleRes = R.string.dashboard_recent_sessions,
    titleRes = R.string.recent_sessions_toggle_title,
    descriptionRes = R.string.recent_sessions_toggle_desc_v2,
    icon = Icons.Default.History,
    enabled = enabled,
    onToggle = onToggle,
    modifier = modifier
) {
    AnimatedVisibility(visible = enabled) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Text(
                text = stringResource(R.string.recent_sessions_metrics_hint),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            RecordableMetric.SESSION_OPTIONS.forEach { metric ->
                MetricSwitchRow(
                    label = stringResource(metric.labelRes),
                    checked = metric.id in selectedMetricIds,
                    onCheckedChange = { onToggleMetric(metric.id, it) }
                )
            }
        }
    }
}

@Composable
private fun MetricSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FrameXAccessibility.MinTouchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = Color.Gray,
                uncheckedTrackColor = Color(0xFF20222A),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
