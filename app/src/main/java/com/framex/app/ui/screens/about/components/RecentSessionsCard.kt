package com.framex.app.ui.screens.about.components

import com.framex.app.ui.components.quietClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.metrics.RecordableMetric
import com.framex.app.ui.theme.FrameXAccessibility

/**
 * Opt-in switch for keeping a timeline of each game session, off by default. While it is on, a
 * collapsed "Recorded metrics" row opens one switch per metric.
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
    var expanded by rememberSaveable { mutableStateOf(false) }
    val options = RecordableMetric.SESSION_OPTIONS
    AnimatedVisibility(visible = enabled) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp)) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = FrameXAccessibility.MinTouchTarget)
                    .quietClickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_sessions_metrics_title),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        R.string.recent_sessions_metrics_count,
                        options.count { it.id in selectedMetricIds },
                        options.size
                    ),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = Color.Gray
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Text(
                        text = stringResource(R.string.recent_sessions_metrics_hint),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    options.forEach { metric ->
                        MetricSwitchRow(
                            label = stringResource(metric.labelRes),
                            checked = metric.id in selectedMetricIds,
                            onCheckedChange = { onToggleMetric(metric.id, it) }
                        )
                    }
                }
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
