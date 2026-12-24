package com.framex.app.ui.screens.sessionhistory

import com.framex.app.ui.components.WovenNetBackground
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import com.framex.app.ui.theme.tracking
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.screens.sessionhistory.components.SessionCompactRow
import com.framex.app.ui.screens.sessionhistory.components.SessionEmptyRow
import java.time.LocalDate
import java.util.Locale

/** Every saved session, newest first, grouped under the day it was played. */
@Composable
fun SessionHistoryScreen(
    sessions: List<GameSessionSummary>,
    onClear: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmingClear by rememberSaveable { mutableStateOf(false) }
    val groups = remember(sessions) { groupByDay(sessions) }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SessionHistoryBackdrop()
        Column(modifier = Modifier.fillMaxSize()) {
            FrameXTopBar(
                title = stringResource(R.string.session_history_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { confirmingClear = true },
                        enabled = sessions.isNotEmpty(),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.session_history_clear),
                            tint = if (sessions.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (groups.isEmpty()) {
                    item(key = "empty") { SessionEmptyRow() }
                }
                groups.forEach { (day, daySessions) ->
                    item(key = "day_$day") { DayHeader(day) }
                    items(items = daySessions, key = { it.startedAtMs }) { session ->
                        SessionCompactRow(
                            session = session,
                            whenText = formatSessionTime(session.startedAtMs, Locale.getDefault()),
                            onClick = { onOpenSession(session.startedAtMs) }
                        )
                    }
                }
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.session_history_clear_title)) },
            text = { Text(stringResource(R.string.session_history_clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClear = false
                    onClear()
                }) { Text(stringResource(R.string.session_history_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun DayHeader(day: LocalDate) {
    val today = LocalDate.now()
    val text = when (day) {
        today -> stringResource(R.string.session_day_today)
        today.minusDays(1) -> stringResource(R.string.session_day_yesterday)
        else -> formatDay(day, Locale.getDefault())
    }
    Text(
        text = text.uppercase(Locale.getDefault()),
        color = Color(0xFF9E9E9E),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = tracking(0.8.sp),
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp)
    )
}

/** The woven pattern the app's cards use, with a soft accent glow, so a short list is not bare. */
@Composable
private fun BoxScope.SessionHistoryBackdrop() {
    val accent = MaterialTheme.colorScheme.primary
    WovenNetBackground(modifier = Modifier.matchParentSize())
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent)))
    )
}
