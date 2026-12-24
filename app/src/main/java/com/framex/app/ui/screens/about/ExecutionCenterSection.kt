package com.framex.app.ui.screens.about

import com.framex.app.ui.components.quietClickable
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.framex.app.ui.theme.tracking
import androidx.compose.ui.res.stringResource
import com.framex.app.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.alpha
import com.framex.app.ui.components.WovenNetBackground
import com.framex.app.ui.screens.about.components.CommandToggleCard
import com.framex.app.ui.screens.about.components.ExperimentalSectionDivider

@Composable
fun ExecutionCenterSection(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "chevron_rotation"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Terminal,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.about_exec_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = tracking(0.5.sp)
            )
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1015)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                WovenNetBackground(modifier = Modifier.matchParentSize())

                Column(modifier = Modifier.padding(20.dp)) {
                    ExecutionCenterHeader(
                        isExpanded = isExpanded,
                        chevronRotation = chevronRotation,
                        onToggleExpand = { isExpanded = !isExpanded }
                    )

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(modifier = Modifier.padding(top = 16.dp)) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            CommandList(state, onEvent)

                            Spacer(modifier = Modifier.height(16.dp))
                            RescanDeviceAction(
                                isRescanning = state.isRescanningDevice,
                                onRescan = { onEvent(AboutUiEvent.RescanDevice) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutionCenterHeader(
    isExpanded: Boolean,
    chevronRotation: Float,
    onToggleExpand: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .quietClickable { onToggleExpand() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.about_exec_title),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (isExpanded) R.string.about_exec_expanded_desc
                        else R.string.about_exec_collapsed_desc
                    ),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }
        }

        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(
                if (isExpanded) R.string.about_exec_collapse else R.string.about_exec_expand
            ),
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .size(24.dp)
                .rotate(chevronRotation)
        )
    }
}

/** Every supported command, the everyday ones first and the experimental ones below. */
@Composable
private fun CommandList(state: AboutUiState, onEvent: (AboutUiEvent) -> Unit) {
    if (state.capableCommandIds.isEmpty()) {
        Text(text = stringResource(R.string.about_exec_none), color = Color.Gray, fontSize = 13.sp)
        return
    }
    var confirmThermal by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CommonCommandsTab(state, onEvent = { event ->
            // Removing thermal protection is the one switch that asks first.
            if (event is AboutUiEvent.SetDisableThermalThrottling && event.enabled) {
                confirmThermal = true
            } else {
                onEvent(event)
            }
        })
        GenericCommandsTab(state, onEvent)
    }
    if (confirmThermal) {
        ThermalBypassDialog(
            onConfirm = {
                onEvent(AboutUiEvent.SetDisableThermalThrottling(true))
                confirmThermal = false
            },
            onDismiss = { confirmThermal = false }
        )
    }
}

@Composable
private fun ThermalBypassDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_exec_thermal_title)) },
        text = { Text(stringResource(R.string.about_exec_thermal_warning)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.about_exec_turn_on)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun CommonCommandsTab(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ExecutionCenterCapabilities.THERMAL_OVERRIDE in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_thermal_title),
                description = stringResource(R.string.about_exec_thermal_plain),
                commandSummary = stringResource(R.string.about_exec_thermal_summary),
                statusText = stringResource(
                    if (state.disableThermalThrottling) R.string.about_exec_thermal_on else R.string.about_exec_thermal_off
                ),
                statusColor = if (state.disableThermalThrottling) Color(0xFFEF4444) else Color(0xFF10B981),
                isChecked = state.disableThermalThrottling,
                onCheckedChange = { onEvent(AboutUiEvent.SetDisableThermalThrottling(it)) },
                icon = Icons.Default.Thermostat,
                warningText = stringResource(R.string.about_exec_thermal_warning)
            )
        }

        if (ExecutionCenterCapabilities.RAM_TRIM in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_ram_title),
                description = stringResource(R.string.about_exec_ram_plain),
                commandSummary = stringResource(R.string.about_exec_ram_summary),
                statusText = stringResource(
                    if (state.ramCachePreTrimEnabled) R.string.about_exec_ram_on else R.string.about_exec_ram_off
                ),
                statusColor = if (state.ramCachePreTrimEnabled) Color(0xFF10B981) else Color.Gray,
                isChecked = state.ramCachePreTrimEnabled,
                onCheckedChange = { onEvent(AboutUiEvent.SetRamCachePreTrim(it)) },
                icon = Icons.Default.Memory
            )
        }

        val hasAdvanced = state.capableCommandIds.any {
            it != ExecutionCenterCapabilities.THERMAL_OVERRIDE && it != ExecutionCenterCapabilities.RAM_TRIM
        }
        if (hasAdvanced) {
            ExperimentalSectionDivider(description = stringResource(R.string.about_exec_footer_note))
        }

        if (ExecutionCenterCapabilities.PHANTOM_PROC_KILLER in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_ppk_title),
                description = stringResource(R.string.about_exec_ppk_plain),
                commandSummary = stringResource(R.string.about_exec_ppk_summary),
                statusText = stringResource(
                    if (state.disablePhantomProcKiller) R.string.about_exec_ppk_on else R.string.about_exec_ppk_off
                ),
                statusColor = if (state.disablePhantomProcKiller) Color(0xFF10B981) else Color.Gray,
                isChecked = state.disablePhantomProcKiller,
                onCheckedChange = { onEvent(AboutUiEvent.SetDisablePhantomProcKiller(it)) },
                icon = Icons.Default.Security
            )
        }

        if (ExecutionCenterCapabilities.CPU_PRIORITY_LOCK in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_cpu_title),
                description = stringResource(R.string.about_exec_cpu_plain),
                commandSummary = stringResource(R.string.about_exec_cpu_summary),
                statusText = stringResource(
                    if (state.cpuPriorityLock) R.string.about_exec_cpu_on else R.string.about_exec_cpu_off
                ),
                statusColor = if (state.cpuPriorityLock) Color(0xFF10B981) else Color.Gray,
                isChecked = state.cpuPriorityLock,
                onCheckedChange = { onEvent(AboutUiEvent.SetCpuPriorityLock(it)) },
                icon = Icons.Default.Speed
            )
        }
    }
}

@Composable
private fun GenericCommandsTab(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ExecutionCenterCapabilities.FIXED_PERFORMANCE_MODE in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_fixed_title),
                description = stringResource(R.string.about_exec_fixed_plain),
                commandSummary = stringResource(R.string.about_exec_fixed_summary),
                statusText = stringResource(
                    if (state.fixedPerformanceMode) R.string.about_exec_fixed_on else R.string.about_exec_fixed_off
                ),
                statusColor = if (state.fixedPerformanceMode) Color(0xFFF59E0B) else Color.Gray,
                isChecked = state.fixedPerformanceMode,
                onCheckedChange = { onEvent(AboutUiEvent.SetFixedPerformanceMode(it)) },
                icon = Icons.Default.Bolt
            )
        }

        if (ExecutionCenterCapabilities.NETWORK_FIREWALL in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_net_title),
                description = stringResource(R.string.about_exec_net_plain),
                commandSummary = stringResource(R.string.about_exec_net_summary),
                statusText = stringResource(
                    if (state.networkFirewall) R.string.about_exec_net_on else R.string.about_exec_net_off
                ),
                statusColor = if (state.networkFirewall) Color(0xFF10B981) else Color.Gray,
                isChecked = state.networkFirewall,
                onCheckedChange = { onEvent(AboutUiEvent.SetNetworkFirewall(it)) },
                icon = Icons.Default.Wifi
            )
        }

        if (ExecutionCenterCapabilities.REFRESH_RATE_LOCK in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_refresh_title),
                description = stringResource(R.string.about_exec_refresh_plain),
                commandSummary = stringResource(R.string.about_exec_refresh_summary),
                statusText = stringResource(
                    if (state.refreshRateLock) R.string.about_exec_refresh_on else R.string.about_exec_refresh_off
                ),
                statusColor = if (state.refreshRateLock) Color(0xFF10B981) else Color.Gray,
                isChecked = state.refreshRateLock,
                onCheckedChange = { onEvent(AboutUiEvent.SetRefreshRateLock(it)) },
                icon = Icons.Default.Refresh
            )
        }

        if (ExecutionCenterCapabilities.TOUCH_BOOST in state.capableCommandIds) {
            CommandToggleCard(
                title = stringResource(R.string.about_exec_touch_title),
                description = stringResource(R.string.about_exec_touch_plain),
                commandSummary = stringResource(R.string.about_exec_touch_summary),
                statusText = stringResource(
                    if (state.touchBoost) R.string.about_exec_touch_on else R.string.about_exec_touch_off
                ),
                statusColor = if (state.touchBoost) Color(0xFF10B981) else Color.Gray,
                isChecked = state.touchBoost,
                onCheckedChange = { onEvent(AboutUiEvent.SetTouchBoost(it)) },
                icon = Icons.Default.TouchApp
            )
        }
    }
}

/** The catalog ids that gate each Execution Center card's visibility. */
private object ExecutionCenterCapabilities {
    const val THERMAL_OVERRIDE = "service:thermal_override"
    const val RAM_TRIM = "service:ram_trim_caches"
    const val PHANTOM_PROC_KILLER = "service:phantom_proc_max_override"
    const val CPU_PRIORITY_LOCK = "service:cpu_priority_bg_restriction"
    const val FIXED_PERFORMANCE_MODE = "service:fixed_performance_mode"
    const val NETWORK_FIREWALL = "service:network_restrict_bg_whitelist"
    const val REFRESH_RATE_LOCK = "settings:system:peak_refresh_rate"
    const val TOUCH_BOOST = "settings:system:touch_response_speed"
}

@Composable
private fun RescanDeviceAction(isRescanning: Boolean, onRescan: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isRescanning) { onRescan() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isRescanning) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Autorenew,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.about_exec_rescan),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.alpha(if (isRescanning) 0.6f else 1f)
        )
    }
}
