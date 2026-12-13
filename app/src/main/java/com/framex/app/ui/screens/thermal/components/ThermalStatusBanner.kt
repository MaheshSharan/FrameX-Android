package com.framex.app.ui.screens.thermal.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.framex.app.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.FrameXSpacing
import com.framex.app.ui.theme.PrimaryRed

/**
 * Conditional Shizuku authorization prompt banner.
 * Only renders when Shizuku is disconnected or lacks permission.
 */
@Composable
fun ThermalStatusBanner(
    isShizukuAvailable: Boolean,
    hasShizukuPermission: Boolean,
    onOpenShizuku: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isShizukuAvailable && hasShizukuPermission) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = FrameXSpacing.Medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)),
        border = BorderStroke(FrameXBorders.ActiveBorderWidth, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
        shape = FrameXShapes.Medium
    ) {
        Column(modifier = Modifier.padding(FrameXSpacing.Standard)) {
            Text(
                text = stringResource(
                    if (!isShizukuAvailable) R.string.thermal_shizuku_not_running else R.string.thermal_shizuku_auth_req
                ),
                color = PrimaryRed,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(FrameXSpacing.XSmall))
            Text(
                text = stringResource(
                    if (!isShizukuAvailable) R.string.thermal_shizuku_not_running_desc else R.string.thermal_shizuku_auth_req_desc
                ),
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(FrameXSpacing.Medium))
            Row(horizontalArrangement = Arrangement.spacedBy(FrameXSpacing.Small)) {
                Button(
                    onClick = onOpenShizuku,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(36.dp),
                    shape = FrameXShapes.Pill
                ) {
                    Text(stringResource(R.string.thermal_shizuku_open), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (isShizukuAvailable && !hasShizukuPermission) {
                    Button(
                        onClick = onRequestShizukuPermission,
                        modifier = Modifier.height(36.dp),
                        shape = FrameXShapes.Pill
                    ) {
                        Text(stringResource(R.string.thermal_shizuku_grant), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
