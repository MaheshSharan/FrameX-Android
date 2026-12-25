package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.framex.app.ui.screens.performance.AppSwitchState
import com.framex.app.ui.screens.performance.components.AppToggleList
import com.framex.app.ui.theme.FrameXSpacing

fun LazyListScope.AppWhitelistSection(
    userApps: List<AppInfo>,
    switchState: AppSwitchState,
    onToggle: (packageName: String, keepRunning: Boolean) -> Unit,
    onRememberChoiceChange: (Boolean) -> Unit
) {
    item(key = "app_whitelist_section") {
        AppWhitelistContent(
            userApps = userApps,
            switchState = switchState,
            onToggle = onToggle,
            onRememberChoiceChange = onRememberChoiceChange
        )
    }
}

@Composable
private fun AppWhitelistContent(
    userApps: List<AppInfo>,
    switchState: AppSwitchState,
    onToggle: (packageName: String, keepRunning: Boolean) -> Unit,
    onRememberChoiceChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val keepRunning = remember(userApps, switchState) { switchState.keepRunning(userApps) }
    val suspendedCount = remember(userApps, switchState) { switchState.suspendedCount(userApps) }

    Column(modifier = modifier.padding(horizontal = FrameXSpacing.XLarge)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.perf_whitelist_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.padding(start = 4.dp)
            )
            Text(
                text = if (switchState.sessionActive) {
                    stringResource(R.string.perf_whitelist_suspended_count, suspendedCount)
                } else {
                    stringResource(R.string.perf_protected_count, switchState.whitelist.size)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.tertiary
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (switchState.sessionActive) {
                stringResource(R.string.perf_whitelist_hint_live)
            } else {
                stringResource(R.string.perf_whitelist_hint)
            },
            color = Color.Gray,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
        )

        if (userApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp
                )
            }
        } else {
            AppToggleList(
                apps = userApps,
                keepRunning = keepRunning,
                roles = switchState.protectedRoles,
                accent = MaterialTheme.colorScheme.primary,
                showRememberChoice = switchState.sessionActive,
                rememberChoice = switchState.rememberChoice,
                onRememberChoiceChange = onRememberChoiceChange,
                onToggle = onToggle
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
