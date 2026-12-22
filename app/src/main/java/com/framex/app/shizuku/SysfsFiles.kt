package com.framex.app.shizuku

import java.io.BufferedReader
import java.io.File
import java.io.FileReader

/** First trimmed line of [file], or empty when it is missing, unreadable or fails to read. */
internal fun readFirstLineFast(file: File): String = try {
    if (file.exists() && file.canRead()) {
        BufferedReader(FileReader(file), 64).use { it.readLine()?.trim().orEmpty() }
    } else {
        ""
    }
} catch (_: Exception) {
    ""
}
