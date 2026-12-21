package com.framex.app.ui.screens.sessiondetail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.screens.thermal.formatDurationMinSec
import com.framex.app.ui.screens.thermal.rememberDurationFormats
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes

/** Facts the KPI card does not cover: how long the session ran and how much battery it took. */
@Composable
fun SessionFactsRow(summary: GameSessionSummary, modifier: Modifier = Modifier) {
    val duration = formatDurationMinSec(summary.durationSec, rememberDurationFormats())
    val battery = summary.batteryDropPercent?.let { "$it%" } ?: "\u2014"
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FrameXShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(FrameXBorders.ActiveBorderWidth, FrameXBorders.CardStroke)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Fact(value = duration, label = stringResource(R.string.session_fact_duration))
            Fact(value = battery, label = stringResource(R.string.session_fact_battery_used))
        }
    }
}

@Composable
private fun Fact(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = Color(0xFF9E9E9E), fontSize = 11.sp)
    }
}
