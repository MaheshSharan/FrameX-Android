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

/** "Today, 9:25 PM", "Yesterday, 8:10 PM" or "Dec 18, 7:42 PM": short enough for one card line. */
internal fun formatSessionWhen(
    startedAtMs: Long,
    today: String,
    yesterday: String,
    locale: Locale,
    zone: ZoneId = ZoneId.systemDefault()
): String {
    val day = sessionDay(startedAtMs, zone)
    val now = LocalDate.now(zone)
    val dayText = when (day) {
        now -> today
        now.minusDays(1) -> yesterday
        else -> DateTimeFormatter.ofPattern(if (day.year == now.year) "MMM d" else "MMM d, yyyy", locale).format(day)
    }
    return "$dayText, ${formatSessionTime(startedAtMs, locale)}"
}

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
