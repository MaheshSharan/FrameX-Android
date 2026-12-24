package com.framex.app.metrics

/** The requester that keeps sampling with the screen off, because the person asked for a log. */
const val SESSION_LOG_REQUESTER = "session_logger"

/** Which collectors should run. With the screen off only an active session log keeps any. */
internal fun activeModules(
    screenOn: Boolean,
    overlayModules: Set<String>,
    requests: Map<String, Set<String>>,
    gamingActive: Boolean
): Set<String> {
    if (!screenOn) return requests[SESSION_LOG_REQUESTER].orEmpty()
    return buildSet {
        addAll(overlayModules)
        requests.values.forEach(::addAll)
        if (gamingActive) add(MODULE_THERMAL)
    }
}
