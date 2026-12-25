package com.framex.app.ui.screens.performance.sections

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.gaming.AppInfo
import com.framex.app.ui.components.WovenNetBackground
import com.framex.app.ui.screens.performance.AppSwitchState
import com.framex.app.ui.screens.performance.components.AppToggleList
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.FrameXSpacing

private val DeepFreezeAccent = Color(0xFF38BDF8)

/** The OEM group: user-facing system apps (Google and vendor), suspended only with Deep Freeze on. */
fun LazyListScope.SystemAppsSection(
    systemApps: List<AppInfo>,
    switchState: AppSwitchState,
    onToggle: (packageName: String, keepRunning: Boolean) -> Unit,
    onRememberChoiceChange: (Boolean) -> Unit,
    deepFreezeEnabled: Boolean,
    onToggleDeepFreeze: (Boolean) -> Unit
) {
    if (systemApps.isEmpty()) return

    item(key = "system_apps_section") {
        SystemAppsContent(
            systemApps = systemApps,
            switchState = switchState,
            onToggle = onToggle,
            onRememberChoiceChange = onRememberChoiceChange,
            deepFreezeEnabled = deepFreezeEnabled,
            onToggleDeepFreeze = onToggleDeepFreeze
        )
    }
}

@Composable
private fun SystemAppsContent(
    systemApps: List<AppInfo>,
    switchState: AppSwitchState,
    onToggle: (packageName: String, keepRunning: Boolean) -> Unit,
    onRememberChoiceChange: (Boolean) -> Unit,
    deepFreezeEnabled: Boolean,
    onToggleDeepFreeze: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val keepRunning = remember(systemApps, switchState) { switchState.keepRunning(systemApps) }
    val statusText = when {
        !deepFreezeEnabled -> stringResource(R.string.perf_system_apps_safe_off)
        switchState.sessionActive ->
            stringResource(R.string.perf_whitelist_suspended_count, switchState.suspendedCount(systemApps))
        else -> stringResource(R.string.perf_protected_count, systemApps.count { it.packageName in switchState.whitelist })
    }

    Column(modifier = modifier.padding(horizontal = FrameXSpacing.XLarge)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.perf_system_apps_title),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.Gray,
                modifier = Modifier.padding(start = 4.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (deepFreezeEnabled) DeepFreezeAccent else Color(0xFF10B981)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (switchState.sessionActive && deepFreezeEnabled) {
                stringResource(R.string.perf_system_apps_hint_live)
            } else {
                stringResource(R.string.perf_system_apps_hint_off)
            },
            color = Color.Gray,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
        )

        DeepFreezeToggleCard(deepFreezeEnabled = deepFreezeEnabled, onToggleDeepFreeze = onToggleDeepFreeze)

        if (deepFreezeEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            AppToggleList(
                apps = systemApps,
                keepRunning = keepRunning,
                roles = switchState.protectedRoles,
                accent = DeepFreezeAccent,
                showRememberChoice = switchState.sessionActive,
                rememberChoice = switchState.rememberChoice,
                onRememberChoiceChange = onRememberChoiceChange,
                onToggle = onToggle
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DeepFreezeToggleCard(
    deepFreezeEnabled: Boolean,
    onToggleDeepFreeze: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FrameXShapes.Medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            FrameXBorders.ActiveBorderWidth,
            if (deepFreezeEnabled) DeepFreezeAccent.copy(alpha = 0.4f) else FrameXBorders.CardStroke
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WovenNetBackground(modifier = Modifier.matchParentSize())

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AcUnit,
                            contentDescription = null,
                            tint = if (deepFreezeEnabled) DeepFreezeAccent else Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.perf_deep_freeze_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (deepFreezeEnabled) {
                            stringResource(R.string.perf_deep_freeze_on)
                        } else {
                            stringResource(R.string.perf_deep_freeze_off)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                val switchName = stringResource(R.string.perf_deep_freeze_title)
                Switch(
                    modifier = Modifier.semantics { contentDescription = switchName },
                    checked = deepFreezeEnabled,
                    onCheckedChange = onToggleDeepFreeze,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = DeepFreezeAccent,
                        uncheckedThumbColor = Color.Gray,
                        uncheckedTrackColor = Color(0xFF272730)
                    )
                )
            }
        }
    }
}
