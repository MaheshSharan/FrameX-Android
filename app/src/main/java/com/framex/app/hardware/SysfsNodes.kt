package com.framex.app.hardware

import com.framex.app.privilege.PrivilegeManager

/**
 * Writes [value] to a sysfs node and reads it back; success means the kernel now reports exactly
 * that value. A write accepted and later overridden by a system service is outside what this
 * call can see.
 */
internal suspend fun PrivilegeManager.writeAndReadBack(path: String, value: String): Boolean {
    val res = exec("echo '$value' > '$path' && cat '$path'")
    return res.isSuccess && res.output.trim() == value
}

/** True when every `stat -c %a` row shows no owner write bit, that is the nodes are locked. */
internal fun allNodesReadOnly(statOutput: String): Boolean {
    val modes = statOutput.lines().map { it.trim() }.filter { it.isNotEmpty() }
    return modes.isNotEmpty() && modes.all { it.length >= 3 && (it[it.length - 3] - '0') < OWNER_WRITE_DIGIT }
}

/** Octal owner digit from which the write bit (2) is set in a mode such as 664. */
private const val OWNER_WRITE_DIGIT = 6
