package com.framex.app.autogaming

/**
 * Reads the foreground package out of `dumpsys activity activities`. Accessibility window
 * events also come from overlays and system popups, so the controller asks this before it
 * ends a session on the strength of those events alone.
 */
internal object TopActivityParser {

    /** Prints only the resumed-activity lines, so the privileged call returns a few hundred bytes. */
    const val COMMAND = "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"

    // e.g. "topResumedActivity=ActivityRecord{1a2b3c u0 com.tencent.uc/.MainActivity t42}"
    private val RESUMED =
        Regex("""(?:topResumedActivity|mResumedActivity)[=:]\s*ActivityRecord\{\S+ u\d+ ([\w.]+)/""")

    /**
     * Every resumed package in the output. Split-screen and multi-display devices print one
     * line per pane, so a game in either pane counts as still being in front.
     */
    fun parseAll(output: String): List<String> =
        RESUMED.findAll(output).map { it.groupValues[1] }.toList()

    /** The first resumed package, or null when the output has none (blank, other format). */
    fun parse(output: String): String? = parseAll(output).firstOrNull()
}
