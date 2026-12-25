package com.framex.app.ui.screens.thermal.components

import com.framex.app.ui.components.asString
import androidx.compose.ui.res.stringResource
import com.framex.app.R
import com.framex.app.ui.screens.thermal.ThermalThresholds
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.metrics.MetricsState
import com.framex.app.ui.screens.thermal.getBatteryDisplayValue
import com.framex.app.ui.screens.thermal.getThermalDisplayValue
import com.framex.app.ui.theme.FrameXSpacing
import java.util.Locale

@Composable
fun ThermalReadingsGrid(
    metricsState: MetricsState,
    cpuDelta: Float,
    cpuPeak: Float,
    cpuAvg: Float,
    gpuPeak: Float,
    gpuAvg: Float,
    skinDelta: Float,
    skinPeak: Float,
    skinAvg: Float,
    batteryDelta: Float,
    batteryPeak: Float,
    batteryAvg: Float,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // CPU & GPU row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(FrameXSpacing.Medium)
        ) {
            ReadingCard(
                label = stringResource(R.string.thermal_card_cpu),
                kind = "CPU",
                value = getThermalDisplayValue(metricsState.thermalCpuC, metricsState.hasThermalCpu, metricsState.thermalReadStatus).asString(),
                delta30s = cpuDelta,
                peakVal = cpuPeak,
                avgVal = cpuAvg,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            ReadingCard(
                label = stringResource(R.string.thermal_card_gpu),
                kind = "GPU",
                value = getThermalDisplayValue(metricsState.thermalGpuC, metricsState.hasThermalGpu, metricsState.thermalReadStatus).asString(),
                delta30s = 0f,
                peakVal = gpuPeak,
                avgVal = gpuAvg,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Spacer(modifier = Modifier.height(FrameXSpacing.Medium))

        // SKIN & NPU row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(FrameXSpacing.Medium)
        ) {
            ReadingCard(
                label = stringResource(R.string.thermal_card_skin),
                kind = "SKIN",
                value = getThermalDisplayValue(metricsState.thermalSkinC, metricsState.hasThermalSkin, metricsState.thermalReadStatus).asString(),
                delta30s = skinDelta,
                peakVal = skinPeak,
                avgVal = skinAvg,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            ReadingCard(
                label = stringResource(R.string.thermal_card_npu),
                kind = "NPU",
                value = getThermalDisplayValue(metricsState.thermalNpuC, metricsState.hasThermalNpu, metricsState.thermalReadStatus).asString(),
                delta30s = 0f,
                peakVal = 0f,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Spacer(modifier = Modifier.height(FrameXSpacing.Medium))

        // BATTERY & JANK RATE row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(FrameXSpacing.Medium)
        ) {
            ReadingCard(
                label = stringResource(R.string.thermal_card_battery),
                kind = "BATTERY",
                value = getBatteryDisplayValue(metricsState.batteryTempC).asString(),
                delta30s = batteryDelta,
                peakVal = batteryPeak,
                avgVal = batteryAvg,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            val jankRate = String.format(Locale.US, "%.1f/s", metricsState.jankyFrames / ThermalThresholds.JANK_RATE_DIVISOR)
            val jankLabel = stringResource(
                when {
                    metricsState.jankyFrames == 0 -> R.string.thermal_jank_smooth
                    metricsState.jankyFrames < JANK_MINOR_MAX_FRAMES -> R.string.thermal_jank_minor
                    else -> R.string.thermal_jank_stutter
                }
            )
            ReadingCard(
                label = stringResource(R.string.thermal_card_jank_rate),
                kind = "JANK RATE",
                value = "$jankRate ($jankLabel)",
                delta30s = 0f,
                peakVal = 0f,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Spacer(modifier = Modifier.height(FrameXSpacing.Medium))

        // Top Processes
        TopProcessCard(
            topProcesses = metricsState.topProcesses,
            readStatus = metricsState.topProcessReadStatus,
            topProcessName = metricsState.topProcessName,
            topProcessCpuPercent = metricsState.topProcessCpuPercent,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private const val JANK_MINOR_MAX_FRAMES = 5
