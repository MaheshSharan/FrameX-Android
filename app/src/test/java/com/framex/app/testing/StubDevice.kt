package com.framex.app.testing

import java.io.File

/**
 * Stand-ins for the Android command line tools, backed by files. `settings` really stores and
 * reads values; the other tools only record how they were called.
 */
internal class StubDevice(private val root: File) {

    private val store = File(root, "store").apply { mkdirs() }
    private val calls = File(root, "calls.log")

    val command: List<String>

    init {
        install("settings", SETTINGS_SCRIPT)
        listOf("cmd", "am", "pm", "device_config").forEach { install(it, RECORDER_SCRIPT) }
        command = TestShell.command(root)
    }

    fun put(key: String, value: String) = File(store, key).writeText("$value\n")

    fun get(key: String): String? = File(store, key).takeIf { it.isFile }?.readText()?.trim()

    /** Every stored setting, for comparing the device before and after. */
    fun snapshot(): Map<String, String> =
        store.listFiles().orEmpty().associate { it.name to it.readText().trim() }

    /** Makes writes and deletes of [key] fail, as a protected setting does. */
    fun setReadOnly(key: String, readOnly: Boolean) {
        val marker = File(store.parentFile, "$key.readonly")
        if (readOnly) marker.writeText("") else marker.delete()
    }

    fun calls(): List<String> = if (calls.isFile) calls.readLines() else emptyList()

    fun clearCalls() {
        calls.delete()
    }

    private fun install(name: String, body: String) {
        File(root, name).apply {
            writeText(body.replace("\r", ""))
            setExecutable(true)
        }
    }

    private companion object {
        val SETTINGS_SCRIPT = """
            #!/bin/sh
            d=${'$'}(cd "${'$'}(dirname "${'$'}0")" && pwd)
            if [ "${'$'}1" = "--user" ]; then shift 2; fi
            key="${'$'}2.${'$'}3"
            case "${'$'}1" in
              get) if [ -f "${'$'}d/store/${'$'}key" ]; then cat "${'$'}d/store/${'$'}key"; else echo null; fi ;;
              put) [ ! -e "${'$'}d/${'$'}key.readonly" ] || exit 1
                   printf '%s\n' "${'$'}4" > "${'$'}d/store/${'$'}key" ;;
              delete) [ ! -e "${'$'}d/${'$'}key.readonly" ] || exit 1
                   rm -f "${'$'}d/store/${'$'}key" ;;
            esac
        """.trimIndent() + "\n"

        val RECORDER_SCRIPT = """
            #!/bin/sh
            d=${'$'}(cd "${'$'}(dirname "${'$'}0")" && pwd)
            echo "${'$'}(basename "${'$'}0") ${'$'}*" >> "${'$'}d/calls.log"
        """.trimIndent() + "\n"
    }
}
