package com.framex.app.metrics

/**
 * Pure parser for `dumpsys thermalservice` output.
 * No Android dependencies — unit-tested with fixture strings.
 *
 * Strategy (single pass, O(n) in dump length, O(1) sensor slots):
 * 1. Prefer the "Current temperatures from HAL:" section when present.
 * 2. Extract each `Temperature{…}` block; fields may appear in any order.
 * 3. Classify by mType first (AOSP Temperature types), then by mName keywords.
 */
internal object ThermalServiceParser {

    data class RawSensor(
        val name: String,
        val type: Int?,
        val valueC: Float,
        val kind: SensorKind
    )

    enum class CpuCandidateRank(val priority: Int) {
        /** Package or SoC aggregate sensor (highest priority, e.g. SOC, CPU-PACKAGE, CPUSS, MTKTS_SOC, TS_SOC). */
        PACKAGE_OR_SOC(1),
        /** Clustered cores (e.g. CPU-CLUSTER, GOLD, SILVER, PRIME). */
        CLUSTER_AVERAGE(2),
        /** Individual core sensor (e.g. cpu0..cpu7, cpu-1-0-usr). */
        CORE_SENSOR(3),
        /** Generic unlabelled Qualcomm tsens_tz_sensor* zone (lower priority than explicit CPU cores). */
        GENERIC_TSENS(4),
        /** Fallback hotspot or junction diode (e.g. HOTSPOT, JUNCTION, MAX_TEMP). */
        HOTSPOT_FALLBACK(5)
    }

    data class CpuCandidate(
        val sensor: RawSensor,
        val rank: CpuCandidateRank
    )

    data class Result(
        val cpuC: Float? = null,
        val gpuC: Float? = null,
        val skinC: Float? = null,
        val npuC: Float? = null,
        val batteryC: Float? = null,
        val thermalStatus: Int = 0,
        /** Number of Temperature{…} blocks that yielded a value. */
        val entryCount: Int = 0,
        /** True if HAL is explicitly reported as not ready/disabled (e.g. HAL Ready: false). */
        val halNotReady: Boolean = false,
        /** True when the HAL section exists but lists no temperatures (e.g. HyperOS), so no sensor is exposed. */
        val halReportedNoSensors: Boolean = false,
        /** True strictly if CPU/cpufreq cooling devices report active throttling. */
        val isCpuThrottling: Boolean = false,
        /** All raw sensor readings preserved for diagnostics. */
        val rawSensors: List<RawSensor> = emptyList(),
        /** Classified and ranked CPU candidates. */
        val cpuCandidates: List<CpuCandidate> = emptyList()
    ) {
        val hasAnySensor: Boolean
            get() = cpuC != null || gpuC != null || skinC != null || npuC != null || batteryC != null

        // Backwards compatibility alias
        val isThrottling: Boolean
            get() = isCpuThrottling
    }

    private val blockRegex = Regex("""Temperature\{([^}]*mValue[^}]*)\}""")
    private val valueRegex = Regex("""mValue\s*=\s*(-?[0-9.]+)""")
    private val typeRegex = Regex("""mType\s*=\s*(\d+)""")
    private val nameRegex = Regex("""mName\s*=\s*([^\s,}]+)""")
    private val statusRegex = Regex("""Thermal Status:\s*(\d+)""")
    private val propStatusRegex = Regex("""(?:sys\.thermal\.status|thermal_status)[:=]\s*(\d+)""")
    private val coolingBlockRegex = Regex("""CoolingDevice\{([^}]*)\}""")
    private val coolingValueRegex = Regex("""mValue\s*=\s*(\d+)""")
    private val coolingTypeRegex = Regex("""mType\s*=\s*(\d+)""")
    private val coolingNameRegex = Regex("""mName\s*=\s*([^\s,}]+)""")

    /**
     * @return parsed sensors, or null when [output] is blank (caller treats as EmptyOutput).
     *         Non-blank dumps with zero matches return [Result] with [Result.entryCount] == 0
     *         (caller treats as ParseFailed).
     */
    fun parse(output: String): Result? {
        if (output.isBlank()) return null

        val halSection = halSectionOf(output)
        val section = if (halSection.isNotBlank()) halSection else output

        val tally = SensorTally()
        for (match in blockRegex.findAll(section)) {
            val body = match.groupValues[1]
            val value = valueRegex.find(body)?.groupValues?.get(1)?.toFloatOrNull() ?: continue
            if (value !in 0f..120f) continue
            val type = typeRegex.find(body)?.groupValues?.get(1)?.toIntOrNull()
            val name = nameRegex.find(body)?.groupValues?.get(1).orEmpty()
            tally.add(name, type, value, countDuplicates = true)
        }

        var isCpuThrottling = detectCpuThrottling(output)
        if (tally.entryCount == 0) {
            val fallback = parseFallbackZones(output)
            if (fallback.entryCount > 0) {
                tally.absorb(fallback)
                if (fallback.isCpuThrottling) isCpuThrottling = true
            }
        }
        return tally.toResult(
            thermalStatus = thermalStatusOf(output),
            halNotReady = isHalNotReady(output),
            halReportedNoSensors = tally.entryCount == 0 && halSection.isBlank() &&
                output.contains(HAL_HEADER),
            isCpuThrottling = isCpuThrottling
        )
    }

    private fun halSectionOf(output: String): String {
        if (!output.contains(HAL_HEADER)) return ""
        return output.substringAfter(HAL_HEADER)
            .substringBefore("Current cooling devices")
            .substringBefore("Temperature static thresholds")
    }

    /** True when a CPU cooling device reports a non-zero state, in the HAL dump or in sysfs rows. */
    private fun detectCpuThrottling(output: String): Boolean {
        for (match in coolingBlockRegex.findAll(output)) {
            val body = match.groupValues[1]
            val state = coolingValueRegex.find(body)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val type = coolingTypeRegex.find(body)?.groupValues?.get(1)?.toIntOrNull()
            val name = coolingNameRegex.find(body)?.groupValues?.get(1).orEmpty()
            if (state > 0 && isCpuCoolingDevice(type, name)) return true
        }
        return output.lines().any { line ->
            val l = line.lowercase()
            (l.contains("cooling") || l.contains("cooling_device")) &&
                isCpuCoolingDevice(null, line) &&
                line.trim().split(Regex("""[:\s]+""")).lastOrNull()?.toIntOrNull()?.let { it > 0 } == true
        }
    }

    private fun thermalStatusOf(output: String): Int =
        statusRegex.find(output)?.groupValues?.get(1)?.toIntOrNull()
            ?: propStatusRegex.find(output)?.groupValues?.get(1)?.toIntOrNull()
            ?: 0

    private fun isHalNotReady(output: String): Boolean =
        output.contains("HAL Ready: false", ignoreCase = true) ||
            output.contains("mHalReady: false", ignoreCase = true) ||
            output.contains("Thermal HAL is not ready", ignoreCase = true)

    /**
     * Collects classified readings while a dump is walked: one slot per non-CPU kind (the first
     * reading wins) and every CPU reading as a ranked candidate.
     */
    private class SensorTally {
        val rawSensors = mutableListOf<RawSensor>()
        val cpuCandidates = mutableListOf<CpuCandidate>()
        var entryCount = 0
            private set
        private var gpu: Float? = null
        private var skin: Float? = null
        private var npu: Float? = null
        private var battery: Float? = null

        /**
         * [countDuplicates] keeps the HAL block behaviour, where every classified block counts as
         * an entry; the sysfs fallbacks count only the readings that fill a slot.
         */
        fun add(name: String, type: Int?, valueC: Float, countDuplicates: Boolean) {
            val kind = classify(type, name)
            val raw = RawSensor(name = name, type = type, valueC = valueC, kind = kind)
            rawSensors.add(raw)
            when (kind) {
                SensorKind.CPU -> {
                    cpuCandidates.add(CpuCandidate(raw, rankCpuCandidate(name)))
                    entryCount++
                }
                SensorKind.GPU -> gpu = fill(gpu, valueC, countDuplicates)
                SensorKind.SKIN -> skin = fill(skin, valueC, countDuplicates)
                SensorKind.NPU -> npu = fill(npu, valueC, countDuplicates)
                SensorKind.BATTERY -> battery = fill(battery, valueC, countDuplicates)
                SensorKind.UNKNOWN -> Unit
            }
        }

        private fun fill(slot: Float?, valueC: Float, countDuplicates: Boolean): Float? {
            if (slot != null && !countDuplicates) return slot
            entryCount++
            return slot ?: valueC
        }

        fun absorb(other: Result) {
            gpu = other.gpuC
            skin = other.skinC
            npu = other.npuC
            battery = other.batteryC
            entryCount = other.entryCount
            rawSensors.addAll(other.rawSensors)
            cpuCandidates.addAll(other.cpuCandidates)
            cpuOverride = other.cpuC
        }

        private var cpuOverride: Float? = null

        fun toResult(
            thermalStatus: Int = 0,
            halNotReady: Boolean = false,
            halReportedNoSensors: Boolean = false,
            isCpuThrottling: Boolean = false
        ) = Result(
            cpuC = cpuOverride ?: selectRepresentativeCpuTemp(cpuCandidates),
            gpuC = gpu,
            skinC = skin,
            npuC = npu,
            batteryC = battery,
            thermalStatus = thermalStatus,
            entryCount = entryCount,
            halNotReady = halNotReady,
            halReportedNoSensors = halReportedNoSensors,
            isCpuThrottling = isCpuThrottling,
            rawSensors = rawSensors,
            cpuCandidates = cpuCandidates
        )
    }

    fun rankCpuCandidate(name: String): CpuCandidateRank {
        val n = name.uppercase()
        if (n.contains("HOTSPOT") || n.contains("JUNCTION") || n.contains("MAX_TEMP") || n.contains("MAXTEMP")) {
            return CpuCandidateRank.HOTSPOT_FALLBACK
        }
        if (n == "CPU" || n.contains("CPU-PACKAGE") || n.contains("CPUSS") ||
            n.contains("MTKTS_SOC") || n.contains("TS_SOC") || n == "SOC" || n.contains("SOC-THERM")
        ) {
            return CpuCandidateRank.PACKAGE_OR_SOC
        }
        if (n.contains("CLUSTER") || n.contains("GOLD") || n.contains("SILVER") || n.contains("PRIME")) {
            return CpuCandidateRank.CLUSTER_AVERAGE
        }
        if (n.contains("TSENS") && !n.contains("CPU")) {
            return CpuCandidateRank.GENERIC_TSENS
        }
        return CpuCandidateRank.CORE_SENSOR
    }

    fun selectRepresentativeCpuTemp(candidates: List<CpuCandidate>): Float? {
        if (candidates.isEmpty()) return null
        val bestPriority = candidates.minOf { it.rank.priority }
        val bestCandidates = candidates.filter { it.rank.priority == bestPriority }
        return when (bestCandidates.first().rank) {
            CpuCandidateRank.PACKAGE_OR_SOC -> {
                bestCandidates.map { it.sensor.valueC }.average().toFloat()
            }
            CpuCandidateRank.CLUSTER_AVERAGE,
            CpuCandidateRank.CORE_SENSOR -> {
                // Peak across active clusters/cores reflects actual thermal load driving throttling
                bestCandidates.maxOf { it.sensor.valueC }
            }
            CpuCandidateRank.GENERIC_TSENS -> {
                bestCandidates.maxOf { it.sensor.valueC }
            }
            CpuCandidateRank.HOTSPOT_FALLBACK -> {
                // Fallback only if no package/cluster/core sensors exist
                bestCandidates.minOf { it.sensor.valueC }
            }
        }
    }

    private fun isCpuCoolingDevice(type: Int?, name: String): Boolean {
        val n = name.lowercase()
        if (n.contains("fan") || n.contains("gpu") || n.contains("modem") ||
            n.contains("batt") || n.contains("skin") || n.contains("lcd") || n.contains("camera")) {
            return false
        }
        // AOSP CoolingDevice.TYPE_CPU = 2
        if (type == 2) return true
        return n.contains("cpufreq") || n.contains("cpu-cooling") ||
            n.contains("thermal-cpufreq") || n.startsWith("cpu") || n.contains("processor")
    }

    private fun parseFallbackZones(output: String): Result {
        val lines = output.lines().map { it.trim() }.filter { it.isNotBlank() }
        val tally = SensorTally()
        // Strategy 1: explicit name:value rows (from sh -c 'for z in ...; do echo "$name:$temp"; done').
        readNamedRows(lines, tally)
        // Strategy 2: unstructured text, where a name line is followed by its value line.
        if (tally.entryCount == 0) readLooseLines(lines, tally)
        return tally.toResult()
    }

    private fun readNamedRows(lines: List<String>, tally: SensorTally) {
        for (line in lines) {
            val parts = line.split(":").map { it.trim() }
            if (parts.size < 2) continue
            val degC = toCelsius(parts.last().toFloatOrNull() ?: continue)
            if (degC in 0f..120f) tally.add(parts[parts.size - 2], null, degC, countDuplicates = false)
        }
    }

    private fun readLooseLines(lines: List<String>, tally: SensorTally) {
        val names = mutableListOf<Pair<Int, String>>()
        val values = mutableListOf<Pair<Int, Float>>()
        for ((idx, line) in lines.withIndex()) {
            val num = line.toFloatOrNull()
            if (num != null) {
                val degC = toCelsius(num)
                if (degC in 0f..120f) values.add(idx to degC)
            } else if (classify(null, line) != SensorKind.UNKNOWN) {
                names.add(idx to line)
            }
        }
        if (names.isEmpty() || values.isEmpty()) return
        for ((nameIdx, name) in names) {
            val match = values.firstOrNull { it.first >= nameIdx } ?: values.first()
            tally.add(name, null, match.second, countDuplicates = false)
        }
    }

    /** Some kernels report millidegrees; anything above this cut-off cannot be a plain Celsius value. */
    private fun toCelsius(raw: Float): Float = if (kotlin.math.abs(raw) > MILLIDEGREE_CUTOFF) raw / 1000f else raw

    private const val MILLIDEGREE_CUTOFF = 200f
    private const val HAL_HEADER = "Current temperatures from HAL:"

    enum class SensorKind { CPU, GPU, SKIN, NPU, BATTERY, UNKNOWN }

    /**
     * AOSP Temperature types: 0=CPU 1=GPU 2=BATTERY 3=SKIN 9=NPU.
     * Name fallback is case-insensitive with strict GPU matching to avoid false positives.
     */
    fun classify(type: Int?, name: String): SensorKind {
        when (type) {
            0 -> return SensorKind.CPU
            1 -> return SensorKind.GPU
            2 -> return SensorKind.BATTERY
            3 -> return SensorKind.SKIN
            9 -> return SensorKind.NPU
        }

        val n = name.uppercase()
        return when {
            // Modem sensors carry "skin" in some names but are not the device skin.
            n.contains("MODEM") || n.contains("MDMSS") -> SensorKind.UNKNOWN
            n.contains("SKIN") || n.contains("QUIET_THERM") || n.contains("XO_THERM") ||
                n.contains("SHELL_TEMP") || n.contains("BACK_THERM") || n.contains("CHASSIS") -> SensorKind.SKIN
            isGpuName(n) -> SensorKind.GPU
            n.contains("NPU") || n.contains("NSPSS") || n.contains("TPU") || n.contains("APU") || n.contains("Q6-HVX") -> SensorKind.NPU
            n.contains("BATTERY") || n.contains("BATT") -> SensorKind.BATTERY
            n.contains("CPU") || n.contains("SOC") || n.contains("CLUSTER") || n.contains("CPUSS") ||
                n.contains("TSENS") || n.contains("APC") || n.contains("SILVER") || n.contains("GOLD") ||
                n.contains("PRIME") || n.contains("MTKTS") || n.contains("TS_SOC") -> SensorKind.CPU
            else -> SensorKind.UNKNOWN
        }
    }

    /** Strict GPU matching prevents false positives on unrelated '3D' or 'GFX' substrings. */
    private fun isGpuName(n: String): Boolean {
        return n.contains("KGSL") || n.contains("GPUSS") || n.contains("MALI") ||
            n.contains("GRAPHICS") || n.contains("KGSL-3D0") ||
            (n.startsWith("GPU") && (n.length == 3 || n[3] == '-' || n[3] == '_' || n[3].isDigit())) ||
            n.contains("-GPU") || n.contains("_GPU") || n.contains("GPU-") || n.contains("GPU_") ||
            n.startsWith("GFX") || n.endsWith("GFX") || n.contains("GFX-") || n.contains("_GFX") || n.contains("-GFX")
    }
}
