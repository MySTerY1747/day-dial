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
    val count: Int get() = entries.values.flatten().filterNot { it.inProgress }.map { it.entry.id }.distinct().size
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
    var week = Period.Week.start(on)
    var total = 0L
    repeat(4) {
        week = week.minus(Period.Week.step)
        total += report(week, Period.Week, categoryId, zone).focusMillis
    }
    return total / 4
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
    val until = from.plus(period.step)
    val records = visibleEntries(categoryId, now)
    val categoryMillis = mutableMapOf<String?, Long>()
    val days = mutableListOf<DailyTotal>()
    val rows = linkedMapOf<LocalDate, List<DayEntry>>()

    for (day in generateSequence(from) { it.plus(Period.Day.step) }.takeWhile { it < until }) {
        val window = day.daySpan(zone)
        val dayKey = day.toString()
        var focus = 0L
        var rest = 0L
        val included = mutableListOf<DayEntry>()
        for (entry in records) {
            // Earlier versions recorded elapsed totals and the outer window, without pause timestamps.
            val segments = entry.spans?.map { it.overlap(window) }?.filter { it.millis > 0 }
            val millis = segments?.sumOf(TimeSpan::millis)
                ?: if (entry.startedDay == dayKey) entry.activeMillis else 0L
            if (millis <= 0 && !(entry.activeMillis == 0L && entry.startedDay == dayKey)) continue
            val outer = TimeSpan(entry.startedAt, entry.endedAt)
            val span = if (!segments.isNullOrEmpty()) TimeSpan(segments.minOf { it.from }, segments.maxOf { it.until })
                else outer.overlap(window).takeIf { it.from <= it.until } ?: outer
            included += DayEntry(entry, span, millis, entry.id == active?.id)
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
