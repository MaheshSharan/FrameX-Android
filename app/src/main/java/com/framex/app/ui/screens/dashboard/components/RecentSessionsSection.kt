package com.framex.app.ui.screens.dashboard.components

import com.framex.app.ui.theme.tracking
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.screens.sessionhistory.components.SessionCompactRow
import com.framex.app.ui.screens.sessionhistory.components.SessionEmptyRow
import com.framex.app.ui.screens.sessionhistory.formatSessionWhen
import java.util.Locale

private val ViewAllShape = RoundedCornerShape(6.dp)

/**
 * The newest saved Gaming Mode sessions on the Dashboard. The caller passes at most a few rows
 * and only lists this section while recording sessions is switched on.
 */
@Composable
fun RecentSessionsSection(
    sessions: List<GameSessionSummary>,
    onViewAll: () -> Unit,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dashboard_recent_sessions),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = tracking(0.5.sp)
                )
            }
            if (sessions.isNotEmpty()) ViewAllButton(onViewAll)
        }

        if (sessions.isEmpty()) {
            SessionEmptyRow()
        } else {
            val locale = Locale.getDefault()
            val today = stringResource(R.string.session_day_today)
            val yesterday = stringResource(R.string.session_day_yesterday)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sessions.forEach { session ->
                    SessionCompactRow(
                        session = session,
                        whenText = formatSessionWhen(session.startedAtMs, today, yesterday, locale),
                        onClick = { onOpenSession(session.startedAtMs) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewAllButton(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(ViewAllShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = stringResource(R.string.dashboard_view_all),
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF9E9E9E)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(14.dp))
    }
}
