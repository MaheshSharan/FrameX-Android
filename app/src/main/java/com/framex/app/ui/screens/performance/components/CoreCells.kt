package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.framex.app.metrics.CpuClusterMetric
import java.util.Locale

private const val MHZ_PER_GHZ = 1000f
private val CellShape = RoundedCornerShape(3.dp)

/** This phone's own processor: one cell per core, grouped by cluster, filled by clock speed. */
@Composable
fun CoreCells(clusters: List<CpuClusterMetric>, accent: Color, modifier: Modifier = Modifier) {
    if (clusters.isEmpty()) return
    val speeds = clusters.map { String.format(Locale.US, "%.1f", it.currentMhz / MHZ_PER_GHZ) }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = speeds.joinToString() + " GHz" },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        clusters.forEachIndexed { index, cluster ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val fill = if (cluster.maxMhz > 0) cluster.currentMhz / cluster.maxMhz.toFloat() else 0f
                    val level by animateFloatAsState(targetValue = fill.coerceIn(0f, 1f), label = "coreLevel")
                    repeat(cluster.coreIndices.size) { CoreCell(level = { level }, accent = accent) }
                }
                Text(
                    text = speeds[index],
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        Text(text = "GHz", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}

/** [level] is a lambda so a change of speed redraws the cell without recomposing it. */
@Composable
private fun CoreCell(level: () -> Float, accent: Color) {
    Box(
        modifier = Modifier
            .size(width = 9.dp, height = 28.dp)
            .clip(CellShape)
            .background(Color.White.copy(alpha = 0.08f))
            .drawBehind {
                val filled = size.height * level()
                drawRect(accent, Offset(0f, size.height - filled), Size(size.width, filled))
            }
    )
}
