package com.framex.app.gaming

import android.content.ContextWrapper

/** Scanner that answers from a queue, so each call can show a different device state. */
internal class QueuedScanner(vararg states: Set<String>?) : SuspendedAppsScanner(ContextWrapper(null)) {
    private val queue = ArrayDeque(states.toList())
    private var last: Set<String>? = emptySet()

    override suspend fun suspendedPackages(): Set<String>? {
        if (queue.isNotEmpty()) last = queue.removeFirst()
        return last
    }
}
