package com.framex.app.ui.screens.sessionhistory.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.screens.performance.AppIconCache
import com.framex.app.ui.screens.sessionhistory.sessionMinutes

private val RowShape = RoundedCornerShape(14.dp)
private val IconShape = RoundedCornerShape(10.dp)
private val RowBackground = Color(0xFF0F1015)
private val RowStroke = Color(0xFF1E2028)
private val Muted = Color(0xFF9E9E9E)
private const val NO_VALUE = "\u2014"

/**
 * The Dashboard's session card shape: a 40dp icon, a title and one muted line, with an optional
 * right-aligned value column. Saved sessions and the empty state share it, so both have one height.
 */
@Composable
private fun SessionCardShell(
    leading: @Composable () -> Unit,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(RowBackground)
            .border(1.dp, RowStroke, RowShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

/**
 * One saved session: game and when it ran on the left, average FPS with peak temperature and
 * battery used right-aligned, so every row lines up the same way.
 */
@Composable
fun SessionCompactRow(
    session: GameSessionSummary,
    whenText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val name = session.label.ifEmpty { session.packageName }
    val minutes = stringResource(R.string.session_duration_minutes, sessionMinutes(session.durationSec))
    val description = stringResource(R.string.session_row_cd, name, session.avgFps, session.peakTempC)
    val secondary = remember(session) {
        listOfNotNull(
            session.peakTempC.takeIf { it > 0 }?.let { "$it\u00B0C" },
            session.batteryDropPercent?.let { "\u2212$it%" }
        ).joinToString(" \u00B7 ").ifEmpty { NO_VALUE }
    }
    SessionCardShell(
        leading = { GameIcon(session.packageName) },
        title = name,
        detail = "$whenText \u00B7 $minutes",
        modifier = modifier
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = session.avgFps.takeIf { it > 0 }?.let { "$it FPS" } ?: NO_VALUE,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = secondary, fontSize = 11.sp, color = Muted, maxLines = 1)
            }
        }
    )
}

/** The empty state, in the same card as a session so the Dashboard keeps its rhythm. */
@Composable
fun SessionEmptyRow(modifier: Modifier = Modifier) {
    SessionCardShell(
        leading = { IconTile() },
        title = stringResource(R.string.dashboard_no_recent_sessions),
        detail = stringResource(R.string.dashboard_no_recent_sessions_desc),
        modifier = modifier
    )
}

@Composable
internal fun GameIcon(packageName: String, size: Int = 40) {
    val context = LocalContext.current
    var icon by remember(packageName) { mutableStateOf(AppIconCache.get(packageName)) }
    // Icons are decoded off the main thread once per package and kept in the shared cache.
    LaunchedEffect(packageName) {
        if (icon == null && packageName.isNotEmpty()) icon = AppIconCache.loadIcon(context, packageName)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(size.dp).clip(IconShape))
    } else {
        IconTile(size)
    }
}

@Composable
private fun IconTile(size: Int = 40) {
    Box(
        modifier = Modifier.size(size.dp).clip(IconShape).background(RowStroke),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Muted, modifier = Modifier.size((size * 0.55f).dp))
    }
}
