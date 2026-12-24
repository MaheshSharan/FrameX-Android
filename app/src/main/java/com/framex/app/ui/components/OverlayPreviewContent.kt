package com.framex.app.ui.components

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.metrics.METRIC_MODULE_REGISTRY
import com.framex.app.metrics.MetricsState
import com.framex.app.metrics.isIconShown
import com.framex.app.metrics.metricValueFor
import com.framex.app.metrics.resolveMetricModuleOrder
import com.framex.app.metrics.resolveModuleIcon

@Immutable
data class OverlayDisplayConfig(
    val mode: String = "Compact",
    val enabledModules: Set<String> = setOf("fps"),
    val moduleOrder: List<String> = emptyList(),
    val opacity: Float = 0.75f,
    val textSize: Int = 1,
    val overlayScale: Float = 1.0f,
    val useMonospace: Boolean = false,
    val colorIndex: Int = 0,
    val bgColorIndex: Int = 0,
    val borderColorIndex: Int = 0,
    val textColorIndex: Int = 0,
    val enabledModuleIcons: Set<String> = emptySet(),
    val cpuHotWarningEnabled: Boolean = true,
    val isCollapsed: Boolean = false
)

private data class MetricRenderItem(
    val storageKey: String,
    val shortLabel: String,
    val displayValue: String,
    val icon: ImageVector,
    val showIcon: Boolean
)

private const val MINIMAL_SINGLE_ROW_MAX_ITEMS = 4
private const val COMPACT_SINGLE_ROW_MAX_ITEMS = 3

@Composable
fun OverlayPreviewContent(
    config: OverlayDisplayConfig,
    modifier: Modifier = Modifier,
    metricsState: MetricsState? = null,
    fpsHistory: List<Int> = emptyList()
) {
    OverlayPreviewContent(
        mode = config.mode,
        enabledModules = config.enabledModules,
        moduleOrder = config.moduleOrder,
        opacity = config.opacity,
        textSize = config.textSize,
        overlayScale = config.overlayScale,
        useMonospace = config.useMonospace,
        colorIndex = config.colorIndex,
        bgColorIndex = config.bgColorIndex,
        borderColorIndex = config.borderColorIndex,
        textColorIndex = config.textColorIndex,
        enabledModuleIcons = config.enabledModuleIcons,
        cpuHotWarningEnabled = config.cpuHotWarningEnabled,
        isCollapsed = config.isCollapsed,
        metricsState = metricsState,
        fpsHistory = fpsHistory,
        modifier = modifier
    )
}

private const val FAINT_OPACITY = 0.4f
private const val FPS_GOOD_SHARE = 0.85f
private const val FPS_FAIR_SHARE = 0.5f

/** The standard frame rate closest below the best one seen recently; 60 until then. */
private fun fpsColorTarget(history: List<Int>): Int {
    val best = history.maxOrNull() ?: 0
    return when {
        best >= 130 -> 144
        best >= 105 -> 120
        best >= 80 -> 90
        else -> 60
    }
}

/** Fixed-width digits stop the box resizing; a shadow keeps text readable over a bright game. */
@Composable
private fun overlayTextStyle(faintBackground: Boolean): TextStyle {
    val base = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
    return if (faintBackground) base.copy(shadow = Shadow(Color.Black, Offset(0f, 1f), blurRadius = 4f)) else base
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlayPreviewContent(
    mode: String,
    enabledModules: Set<String>,
    moduleOrder: List<String>,
    opacity: Float,
    useMonospace: Boolean,
    colorIndex: Int,
    modifier: Modifier = Modifier,
    textSize: Int = 1,
    overlayScale: Float = 1.0f,
    bgColorIndex: Int = 0,
    borderColorIndex: Int = 0,
    textColorIndex: Int = 0,
    enabledModuleIcons: Set<String> = emptySet(),
    cpuHotWarningEnabled: Boolean = true,
    metricsState: MetricsState? = null,
    fpsHistory: List<Int> = emptyList(),
    isCollapsed: Boolean = false
) {
    val activeList = remember(
        moduleOrder,
        enabledModules,
        metricsState,
        cpuHotWarningEnabled,
        enabledModuleIcons,
        isCollapsed
    ) {
        resolveMetricModuleOrder(moduleOrder)
            .filter { if (isCollapsed) it.storageKey == "fps" else enabledModules.contains(it.storageKey) }
            .map { id ->
                val info = METRIC_MODULE_REGISTRY.getValue(id)
                val icon = resolveModuleIcon(id, metricsState)
                val displayValue = if (metricsState != null) {
                    metricValueFor(id, metricsState, cpuHotWarningEnabled)
                } else {
                    info.previewSampleValue
                }
                val showIcon = isIconShown(enabledModuleIcons, id.storageKey)
                MetricRenderItem(
                    storageKey = id.storageKey,
                    shortLabel = info.overlayShortLabel,
                    displayValue = displayValue,
                    icon = icon,
                    showIcon = showIcon
                )
            }
    }

    val accentColor = com.framex.app.ui.theme.getAccentColor(colorIndex)
    val fontFamily = if (useMonospace) com.framex.app.ui.theme.OverlayMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily
    val textScale = if (overlayScale != 1.0f || textSize == 1) overlayScale else when (textSize) { 0 -> 0.8f; 2 -> 1.2f; else -> 1.0f }

    val bgBase = BackgroundOption.fromIndex(bgColorIndex).color
    val effectiveBg = if (bgBase == Color.Transparent) Color.Transparent else bgBase.copy(alpha = opacity)

    val borderStyle = BorderStyleOption.fromIndex(borderColorIndex)

    // Judged against the rate this game has been reaching, so a fall from 120 to 65 shows.
    val targetFps = fpsColorTarget(fpsHistory)
    val currentFps = metricsState?.fps ?: targetFps
    val autoFpsColor = when {
        currentFps >= targetFps * FPS_GOOD_SHARE -> Color(0xFF22C55E)
        currentFps >= targetFps * FPS_FAIR_SHARE -> Color(0xFFFBBF24)
        else -> Color(0xFFEF4444)
    }
    val textValueColor = when (textColorIndex) {
        1 -> accentColor
        2 -> Color(0xFFCBD5E1)
        3 -> autoFpsColor
        else -> Color.White
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(OVERLAY_CORNER_RADIUS))
            .background(effectiveBg)
            .overlayBorder(borderStyle, accentColor)
            .padding(if (isCollapsed || mode == "Minimal") (5 * textScale).dp else (8 * textScale).dp)
    ) {
        val faint = effectiveBg == Color.Transparent || opacity < FAINT_OPACITY
        CompositionLocalProvider(LocalTextStyle provides overlayTextStyle(faint)) {
            if (isCollapsed) {
                Text(
                    text = activeList.firstOrNull()?.displayValue ?: "--",
                    color = textValueColor,
                    fontSize = (18 * textScale).sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            } else if (activeList.isEmpty()) {
                EmptyModulesText(textScale, fontFamily)
            } else {
                when (mode) {
                    "Expanded" -> {
                        Column(
                            modifier = Modifier.widthIn(min = (130 * textScale).dp, max = (200 * textScale).dp),
                            verticalArrangement = Arrangement.spacedBy((6 * textScale).dp)
                        ) {
                            if ("fps" in enabledModules && fpsHistory.size > 1) {
                                FpsHistorySparkline(
                                    values = fpsHistory,
                                    modifier = Modifier.fillMaxWidth().height((30 * textScale).dp)
                                )
                            }
                            activeList.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.showIcon) {
                                        Icon(
                                            item.icon,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size((14 * textScale).dp)
                                        )
                                        Spacer(modifier = Modifier.width((6 * textScale).dp))
                                    }
                                    Text(
                                        text = item.shortLabel,
                                        color = Color(0xFFBDBDBD),
                                        fontSize = (10 * textScale).sp,
                                        fontFamily = fontFamily,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width((8 * textScale).dp))
                                    Text(
                                        text = item.displayValue,
                                        color = textValueColor,
                                        fontSize = (12 * textScale).sp,
                                        fontFamily = fontFamily,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                    "Minimal" -> {
                        if (activeList.size <= MINIMAL_SINGLE_ROW_MAX_ITEMS) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy((8 * textScale).dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = (4 * textScale).dp)
                            ) {
                                activeList.forEachIndexed { index, item ->
                                    MinimalMetricItem(item, textScale, accentColor, textValueColor, fontFamily)
                                    if (index < activeList.size - 1) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height((12 * textScale).dp)
                                                .background(Color.DarkGray)
                                        )
                                    }
                                }
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy((8 * textScale).dp),
                                verticalArrangement = Arrangement.spacedBy((4 * textScale).dp),
                                modifier = Modifier.padding(horizontal = (4 * textScale).dp)
                            ) {
                                activeList.forEach { item ->
                                    MinimalMetricItem(item, textScale, accentColor, textValueColor, fontFamily)
                                }
                            }
                        }
                    }
                    else -> { // Compact
                        if (activeList.size <= COMPACT_SINGLE_ROW_MAX_ITEMS) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy((10 * textScale).dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = (4 * textScale).dp)
                            ) {
                                activeList.forEachIndexed { index, item ->
                                    CompactMetricItem(item, textScale, accentColor, textValueColor, fontFamily)
                                    if (index < activeList.size - 1) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height((24 * textScale).dp)
                                                .background(Color.DarkGray)
                                        )
                                    }
                                }
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy((10 * textScale).dp),
                                verticalArrangement = Arrangement.spacedBy((6 * textScale).dp),
                                modifier = Modifier.padding(horizontal = (4 * textScale).dp)
                            ) {
                                activeList.forEach { item ->
                                    CompactMetricItem(item, textScale, accentColor, textValueColor, fontFamily)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyModulesText(textScale: Float, fontFamily: FontFamily?) {
    Text(
        text = stringResource(R.string.overlay_no_modules),
        color = Color(0xFFBDBDBD),
        fontFamily = fontFamily,
        fontSize = (12 * textScale).sp,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun MinimalMetricItem(
    item: MetricRenderItem,
    textScale: Float,
    accentColor: Color,
    textValueColor: Color,
    fontFamily: FontFamily?
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (item.showIcon) {
            Icon(
                item.icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size((13 * textScale).dp)
            )
            Spacer(modifier = Modifier.width((4 * textScale).dp))
        }
        Text(
            text = item.displayValue,
            color = textValueColor,
            fontFamily = fontFamily,
            fontSize = (14 * textScale).sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun CompactMetricItem(
    item: MetricRenderItem,
    textScale: Float,
    accentColor: Color,
    textValueColor: Color,
    fontFamily: FontFamily?
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.showIcon) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size((10 * textScale).dp)
                )
                Spacer(modifier = Modifier.width((3 * textScale).dp))
            }
            Text(
                text = item.shortLabel,
                color = Color(0xFFBDBDBD),
                fontFamily = fontFamily,
                fontSize = (10 * textScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = item.displayValue,
            color = textValueColor,
            fontFamily = fontFamily,
            fontSize = (16 * textScale).sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
    }
}
