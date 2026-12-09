package org.quietinterval

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class Period(val title: String, val previous: String, val step: DatePeriod) {
    Day("Day", "previous day", DatePeriod(days = 1)),
    Week("Week", "previous week", DatePeriod(days = 7)),
    Month("Month", "previous month", DatePeriod(months = 1));

    fun start(on: LocalDate): LocalDate = when (this) {
        Day -> on
        Week -> on.minus(DatePeriod(days = on.dayOfWeek.ordinal))
        Month -> LocalDate(on.year, on.month, 1)
    }
}

data class DailyTotal(val date: LocalDate, val focusMillis: Long, val breakMillis: Long) {
    val totalMillis: Long get() = focusMillis + breakMillis
}

data class DayEntry(val entry: Entry, val span: TimeSpan, val activeMillis: Long, val inProgress: Boolean)

data class Report(
    val from: LocalDate,
    val until: LocalDate,
    val days: List<DailyTotal>,
    val categoryMillis: Map<String?, Long>,
    val entries: Map<LocalDate, List<DayEntry>>,
) {
    val focusMillis: Long get() = days.sumOf { it.focusMillis }
    val breakMillis: Long get() = days.sumOf { it.breakMillis }
    val count: Int get() = buildSet {
        for (rows in entries.values) {
            for (row in rows) if (!row.inProgress) add(row.entry.id)
        }
    }.size
}

fun LocalDate.daySpan(zone: TimeZone): TimeSpan = TimeSpan(
    atStartOfDayIn(zone).toEpochMilliseconds(),
    plus(Period.Day.step).atStartOfDayIn(zone).toEpochMilliseconds(),
)

internal fun TimeSpan.timelineWindow(range: TimelineRange, anchor: Long): TimeSpan {
    if (range == TimelineRange.FullDay || millis <= range.millis) return this
    val offset = (anchor - from).coerceIn(0, millis - 1)
    val start = from + (offset / range.millis) * range.millis
    return TimeSpan(start, minOf(start + range.millis, until))
}

internal fun Journal.fourWeekFocusAverage(on: LocalDate, categoryId: String?, zone: TimeZone): Long {
    val week = Period.Week.start(on)
    val start = week.minus(DatePeriod(days = 28))
    return reportRange(start, week, categoryId, zone, now = null).focusMillis / 4
}

fun Journal.visibleEntries(categoryId: String? = null, now: Long? = null): List<Entry> {
    val live = now?.let { active?.asEntry(it) }
    val all = if (live == null) entries else entries + live
    return if (categoryId == null) all
    else all.filter { it.kind != BlockKind.Focus || it.categoryId == categoryId }
}

fun Journal.report(
    on: LocalDate, period: Period, categoryId: String? = null,
    zone: TimeZone = TimeZone.currentSystemDefault(), now: Long? = null,
): Report {
    val from = period.start(on)
    return reportRange(from, from.plus(period.step), categoryId, zone, now)
}

private fun Journal.reportRange(
    from: LocalDate, until: LocalDate, categoryId: String?, zone: TimeZone, now: Long?,
): Report {
    val dates = generateSequence(from) { it.plus(Period.Day.step) }.takeWhile { it < until }.toList()
    val dateKeys = dates.mapTo(mutableSetOf()) { it.toString() }
    val range = TimeSpan(from.atStartOfDayIn(zone).toEpochMilliseconds(), until.atStartOfDayIn(zone).toEpochMilliseconds())
    val records = visibleEntries(categoryId, now).filter { entry ->
        val spans = entry.spans
        // Saved segments can extend past the outer window after a wall-clock rollback.
        when {
            spans == null -> entry.startedDay in dateKeys
            entry.activeMillis == 0L && entry.startedDay in dateKeys -> true
            else -> spans.any { it.overlapMillis(range) > 0 }
        }
    }
    val categoryMillis = mutableMapOf<String?, Long>()
    val days = mutableListOf<DailyTotal>()
    val rows = linkedMapOf<LocalDate, List<DayEntry>>()
    val activeId = active?.id

    for (day in dates) {
        val window = day.daySpan(zone)
        val dayKey = day.toString()
        var focus = 0L
        var rest = 0L
        val included = mutableListOf<DayEntry>()
        for (entry in records) {
            val segments = entry.spans
            var millis = 0L
            var first = Long.MAX_VALUE
            var last = Long.MIN_VALUE
            if (segments == null) {
                // Earlier versions saved elapsed totals under the start day, without pause timestamps.
                if (entry.startedDay == dayKey) millis = entry.activeMillis
            } else {
                for (segment in segments) {
                    val start = maxOf(segment.from, window.from)
                    val end = minOf(segment.until, window.until)
                    val duration = end - start
                    if (duration <= 0) continue
                    millis += duration
                    first = minOf(first, start)
                    last = maxOf(last, end)
                }
            }
            if (millis <= 0 && !(entry.activeMillis == 0L && entry.startedDay == dayKey)) continue
            val span = if (first <= last) TimeSpan(first, last) else {
                val outer = entry.window
                outer.overlap(window).takeIf { it.from <= it.until } ?: outer
            }
            included += DayEntry(entry, span, millis, entry.id == activeId)
            if (entry.kind == BlockKind.Focus) {
                focus += millis
                categoryMillis[entry.categoryId] = (categoryMillis[entry.categoryId] ?: 0) + millis
            } else rest += millis
        }
        days += DailyTotal(day, focus, rest)
        if (included.isNotEmpty()) rows[day] = included.sortedBy { it.span.from }
    }
    return Report(from, until, days, categoryMillis, rows)
}

fun clockLabel(milliseconds: Long, zone: TimeZone): String {
    val time = Instant.fromEpochMilliseconds(milliseconds).toLocalDateTime(zone).time
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}
