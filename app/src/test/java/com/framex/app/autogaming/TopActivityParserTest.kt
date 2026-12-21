package com.framex.app.autogaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopActivityParserTest {

    @Test
    fun `reads top resumed activity from the Android 10+ format`() {
        val out = "  topResumedActivity=ActivityRecord{4f1a2b u0 com.tencent.uc/.MainActivity t512}"
        assertEquals("com.tencent.uc", TopActivityParser.parse(out))
    }

    @Test
    fun `reads resumed activity from the older dump format`() {
        val out = "  mResumedActivity: ActivityRecord{9c0d u0 com.miui.home/.launcher.Launcher t2}"
        assertEquals("com.miui.home", TopActivityParser.parse(out))
    }

    @Test
    fun `uses the first match when both lines are printed`() {
        val out = """
            topResumedActivity=ActivityRecord{a u0 com.game/.Main t1}
            mResumedActivity: ActivityRecord{b u0 com.other/.Main t2}
        """.trimIndent()
        assertEquals("com.game", TopActivityParser.parse(out))
    }

    @Test
    fun `returns null for blank or unknown output`() {
        assertNull(TopActivityParser.parse(""))
        assertNull(TopActivityParser.parse("Permission denied"))
    }

    @Test
    fun `parseAll returns every pane of a split screen`() {
        val out = """
            topResumedActivity=ActivityRecord{a u0 com.game/.Main t1}
            mResumedActivity: ActivityRecord{b u0 com.other/.Main t2}
        """.trimIndent()
        assertEquals(listOf("com.game", "com.other"), TopActivityParser.parseAll(out))
    }
}
