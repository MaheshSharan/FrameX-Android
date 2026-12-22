package com.framex.app.metrics

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionLoggerCsvTest {

    @Test
    fun csvUnsafeCharacters_neverSplitARow() {
        val unsafe = "my,app\n\"x\"\r"
        assertEquals("my;app;;x;;", unsafe.replace(SessionLogger.CSV_UNSAFE, ";"))
    }
}
