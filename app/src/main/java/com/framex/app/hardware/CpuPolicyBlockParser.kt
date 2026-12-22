package com.framex.app.hardware

/** One `[POLICY]:` block of the cpufreq batch script output; null when it has no usable policy id. */
internal fun parseCpuPolicyBlock(block: String): CpuClusterPolicy? {
    val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val policyId = lines.firstOrNull()?.substringAfter("policy")?.toIntOrNull() ?: return null
    fun value(key: String) = lines.firstOrNull { it.startsWith("$key:") }?.substringAfter(':')?.trim()
    fun longValue(key: String) = value(key)?.toLongOrNull()
    fun words(key: String) = value(key)?.split(" ", "\t").orEmpty().map { it.trim() }.filter { it.isNotEmpty() }

    val maxFreq = longValue("max") ?: 0L
    val hardwareMax = (longValue("hwmax") ?: maxFreq).takeIf { it != 0L } ?: maxFreq
    return CpuClusterPolicy(
        policyId = policyId,
        affectedCpus = words("affected").mapNotNull { it.toIntOrNull() },
        curFreqKHz = longValue("cur") ?: 0L,
        minFreqKHz = longValue("min") ?: 0L,
        maxFreqKHz = maxFreq,
        hardwareMaxKHz = hardwareMax,
        availableFrequenciesKHz = words("avail_freq").mapNotNull { it.toLongOrNull() }.sorted(),
        availableGovernors = words("avail_gov"),
        currentGovernor = value("gov").orEmpty()
    )
}
