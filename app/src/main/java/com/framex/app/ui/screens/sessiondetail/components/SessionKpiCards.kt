package com.framex.app.ui.screens.sessiondetail.components

import com.framex.app.ui.theme.tracking
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes

/** One number in a KPI card: a small label, the value and its unit. */
@androidx.compose.runtime.Immutable
data class KpiCell(val label: String, val value: String, val unit: String, val highlight: Boolean = false)

/**
 * Two cards side by side, performance on the left and thermal and power on the right, each a
 * 2 x 2 grid. They share one height so the pair reads as a single row.
 */
@Composable
fun SessionKpiCards(performance: List<KpiCell>, thermal: List<KpiCell>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        KpiCard(stringResource(R.string.session_card_performance), performance, Modifier.weight(1f).fillMaxHeight())
        KpiCard(stringResource(R.string.session_card_thermal), thermal, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun KpiCard(title: String, cells: List<KpiCell>, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = FrameXShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(FrameXBorders.ActiveBorderWidth, FrameXBorders.CardStroke)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = tracking(0.6.sp))
            cells.chunked(2).forEach { pair ->
                Spacer(modifier = Modifier.height(12.dp))
                Row {
                    pair.forEach { cell -> Cell(cell, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Cell(cell: KpiCell, modifier: Modifier = Modifier) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(text = cell.label, color = Color(0xFF9E9E9E), fontSize = 11.sp)
        Text(
            text = cell.value,
            color = if (cell.highlight) Color(0xFFF59E0B) else Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(text = cell.unit, color = Color(0xFF9E9E9E), fontSize = 11.sp)
    }
}
