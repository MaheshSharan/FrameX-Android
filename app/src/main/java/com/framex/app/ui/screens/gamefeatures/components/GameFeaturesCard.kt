package com.framex.app.ui.screens.gamefeatures.components

import com.framex.app.ui.theme.tracking
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.permissions.AppPermission
import com.framex.app.ui.screens.gamefeatures.GameFeaturesUiEvent
import com.framex.app.ui.screens.gamefeatures.GameFeaturesUiState

private val CardBackground = Color(0xFF0F1015)

/**
 * Settings card for Automatic Gaming Mode (off by default). When enabled without Accessibility
 * access or added games, shows an inline prompt to complete setup.
 */
@Composable
fun GameFeaturesCard(
    state: GameFeaturesUiState,
    onEvent: (GameFeaturesUiEvent) -> Unit,
    onGrant: (AppPermission) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.gamefeatures_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = tracking(0.5.sp)
            )
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                GameFeatureToggleRow(
                    title = stringResource(R.string.gamefeatures_auto_title),
                    description = stringResource(R.string.gamefeatures_auto_desc),
                    checked = state.autoGameModeEnabled,
                    onCheckedChange = { onEvent(GameFeaturesUiEvent.SetAutoGameMode(it)) },
                    testTag = "toggle_auto_game_mode"
                )
                if (state.missingPermissions.isNotEmpty() || state.needsGames) {
                    GameFeaturesNotices(state = state, onGrant = onGrant, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun GameFeaturesNotices(
    state: GameFeaturesUiState,
    onGrant: (AppPermission) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.missingPermissions.forEach { permission ->
            PermissionNotice(permission = permission, onGrant = { onGrant(permission) })
        }
        if (state.needsGames) {
            Text(
                text = stringResource(R.string.gamefeatures_needs_games),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
