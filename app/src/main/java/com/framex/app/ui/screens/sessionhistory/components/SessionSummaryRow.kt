package com.framex.app.ui.screens.sessionhistory.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.screens.performance.AppIconCache
import com.framex.app.ui.screens.sessionhistory.formatSessionStart
import com.framex.app.ui.screens.sessionhistory.sessionMinutes
import java.util.Locale

private val RowShape = RoundedCornerShape(14.dp)
private val IconShape = RoundedCornerShape(10.dp)
private const val NO_VALUE = "\u2014"

/** One finished Gaming Mode session: the game, when it ran, and its three headline numbers. */
@Composable
fun SessionSummaryRow(session: GameSessionSummary, modifier: Modifier = Modifier) {
    val name = session.label.ifEmpty { stringResource(R.string.session_game_fallback) }
    val summaryDescription = stringResource(R.string.session_row_cd, name, session.avgFps, session.peakTempC)
    val whenText = remember(session.startedAtMs) { formatSessionStart(session.startedAtMs, Locale.getDefault()) }
    val minutes = stringResource(R.string.session_duration_minutes, sessionMinutes(session.durationSec))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(Color(0xFF0F1015))
            .border(1.dp, Color(0xFF1E2028), RowShape)
            .padding(14.dp)
            .semantics(mergeDescendants = true) { contentDescription = summaryDescription }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameIcon(session.packageName)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$whenText \u00B7 $minutes",
                    fontSize = 11.sp,
                    color = Color(0xFF9E9E9E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat(session.avgFps.takeIf { it > 0 }?.toString() ?: NO_VALUE, R.string.session_stat_fps)
            Stat(session.peakTempC.takeIf { it > 0 }?.let { "$it\u00B0C" } ?: NO_VALUE, R.string.session_stat_temp)
            Stat(session.batteryDropPercent?.let { "\u2212$it%" } ?: NO_VALUE, R.string.session_stat_battery)
        }
    }
}

@Composable
private fun GameIcon(packageName: String) {
    val context = LocalContext.current
    var icon by remember(packageName) { mutableStateOf(AppIconCache.get(packageName)) }
    LaunchedEffect(packageName) {
        if (icon == null && packageName.isNotEmpty()) icon = AppIconCache.loadIcon(context, packageName)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp).clip(IconShape))
    } else {
        Box(
            modifier = Modifier.size(40.dp).clip(IconShape).background(Color(0xFF1E2028)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun Stat(value: String, labelRes: Int) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(text = stringResource(labelRes), fontSize = 10.sp, color = Color(0xFF9E9E9E))
    }
}
