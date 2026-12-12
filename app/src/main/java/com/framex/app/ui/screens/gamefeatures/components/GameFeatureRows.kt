package com.framex.app.ui.screens.gamefeatures.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.permissions.AppPermission
import com.framex.app.ui.theme.StatusAmber

private val NOTICE_SHAPE = RoundedCornerShape(14.dp)
private val MUTED_TEXT = Color.White.copy(alpha = 0.55f)

/**
 * A labelled switch whose whole row is the touch target, at least 48dp tall, matching the
 * ripple-free row toggle style used across Settings.
 */
@Composable
fun GameFeatureToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(text = description, color = MUTED_TEXT, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color.Gray,
                uncheckedTrackColor = Color(0xFF20222A),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/** One missing grant, in an amber box, with the button that opens its system screen. */
@Composable
fun PermissionNotice(
    permission: AppPermission,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val message = when (permission) {
        AppPermission.ACCESSIBILITY -> R.string.gamefeatures_need_accessibility
        else -> R.string.gamefeatures_need_generic
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(NOTICE_SHAPE)
            .background(StatusAmber.copy(alpha = 0.09f))
            .border(1.dp, StatusAmber.copy(alpha = 0.28f), NOTICE_SHAPE)
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(message),
            color = StatusAmber,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Button(
            onClick = onGrant,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.heightIn(min = 48.dp).testTag("grant_${permission.name.lowercase()}")
        ) {
            Text(text = stringResource(R.string.gamefeatures_grant), fontWeight = FontWeight.Bold)
        }
    }
}
