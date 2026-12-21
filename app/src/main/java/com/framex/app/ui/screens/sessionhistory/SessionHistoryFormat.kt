package com.framex.app.ui.screens.sessionhistory

import com.framex.app.sessions.GameSessionSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The start of a session in the person's own date and time style, for example "Dec 21, 8:00 PM". */
internal fun formatSessionStart(startedAtMs: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()))

/** Only the clock time, used under a day heading. */
internal fun formatSessionTime(startedAtMs: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()))

internal fun formatDay(day: LocalDate, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day)

internal fun sessionDay(startedAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(startedAtMs).atZone(zone).toLocalDate()

/** Sessions grouped by the day they started, keeping the newest-first order of [sessions]. */
internal fun groupByDay(
    sessions: List<GameSessionSummary>,
    zone: ZoneId = ZoneId.systemDefault()
): List<Pair<LocalDate, List<GameSessionSummary>>> =
    sessions.groupBy { sessionDay(it.startedAtMs, zone) }.toList()

/** Whole minutes, never below one so a short session does not read as zero. */
internal fun sessionMinutes(durationSec: Int): Int = (durationSec / 60).coerceAtLeast(1)
