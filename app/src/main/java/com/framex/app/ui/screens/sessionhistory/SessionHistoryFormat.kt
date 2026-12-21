package com.framex.app.ui.screens.sessionhistory

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The start of a session in the person's own date and time style, for example "Dec 21, 8:00 PM". */
internal fun formatSessionStart(startedAtMs: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()))

/** Whole minutes, never below one so a short session does not read as zero. */
internal fun sessionMinutes(durationSec: Int): Int = (durationSec / 60).coerceAtLeast(1)
