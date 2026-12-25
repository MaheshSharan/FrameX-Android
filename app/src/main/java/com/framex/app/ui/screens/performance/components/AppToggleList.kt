package com.framex.app.ui.screens.performance.components

import com.framex.app.ui.components.quietClickable
import com.framex.app.ui.components.asString
import com.framex.app.ui.components.UiText
import com.framex.app.R
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.framex.app.gaming.AppInfo
import com.framex.app.gaming.ProtectionRole
import com.framex.app.ui.components.WovenNetBackground
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes

private const val COLLAPSED_COUNT = 4

/**
 * One switch per app, shared by the user-app and system-app sections. A switch that is on means
 * the app keeps running. Apps that are on sit at the top, so while Gaming Mode runs the apps it
 * left alone are the first thing the user sees. [roles] apps hold a default role: they start
 * on, name the role, and ask for confirmation before being switched off.
 */
@Composable
fun AppToggleList(
    apps: List<AppInfo>,
    keepRunning: Set<String>,
    roles: Map<String, ProtectionRole>,
    accent: Color,
    showRememberChoice: Boolean,
    rememberChoice: Boolean,
    onRememberChoiceChange: (Boolean) -> Unit,
    onToggle: (packageName: String, keepRunning: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var pendingRoleSwitch by remember { mutableStateOf<AppInfo?>(null) }
    // Sorted when the list opens or a session starts or ends, so a tapped row never jumps away.
    val sortedApps = remember(apps, showRememberChoice) {
        apps.sortedWith(
            compareByDescending<AppInfo> { it.packageName in keepRunning }
                .thenBy { it.label.lowercase() }
        )
    }
    var query by remember { mutableStateOf("") }
    val visibleApps = if (isExpanded) {
        sortedApps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    } else {
        sortedApps.take(COLLAPSED_COUNT)
    }

    Column(modifier = modifier) {
        if (isExpanded) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.perf_search_apps)) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleApps.forEach { app ->
                key(app.packageName) {
                    val role = roles[app.packageName]
                    AppToggleCard(
                        app = app,
                        checked = app.packageName in keepRunning,
                        note = role?.let { stringResource(it.labelRes) },
                        accent = accent,
                        onCheckedChange = { keep ->
                            if (!keep && role != null) pendingRoleSwitch = app else onToggle(app.packageName, keep)
                        }
                    )
                }
            }
        }
        if (sortedApps.size > COLLAPSED_COUNT) {
            ExpandToggle(
                isExpanded = isExpanded,
                total = sortedApps.size,
                accent = accent,
                onClick = { isExpanded = !isExpanded }
            )
        }
        if (showRememberChoice) {
            Spacer(modifier = Modifier.height(4.dp))
            RememberChoiceCheckbox(checked = rememberChoice, onCheckedChange = onRememberChoiceChange)
        }
    }

    pendingRoleSwitch?.let { app ->
        RoleSwitchWarningDialog(
            appLabel = app.label,
            roleLabel = stringResource(requireNotNull(roles[app.packageName]).labelRes),
            onConfirm = {
                onToggle(app.packageName, false)
                pendingRoleSwitch = null
            },
            onDismiss = { pendingRoleSwitch = null }
        )
    }
}

@Composable
private fun AppToggleCard(
    app: AppInfo,
    checked: Boolean,
    note: String?,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = FrameXShapes.Medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            FrameXBorders.ActiveBorderWidth,
            if (checked) accent.copy(alpha = 0.35f) else FrameXBorders.CardStroke
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WovenNetBackground(modifier = Modifier.matchParentSize())
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                AppWhitelistRow(
                    app = app,
                    checked = checked,
                    note = note,
                    onCheckedChange = onCheckedChange
                )
            }
        }
    }
}

@Composable
private fun ExpandToggle(isExpanded: Boolean, total: Int, accent: Color, onClick: () -> Unit) {
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .quietClickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isExpanded) stringResource(R.string.perf_show_less) else UiText.Plural(R.plurals.perf_show_all, total, listOf(total)).asString(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, color = accent)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
    }
}
