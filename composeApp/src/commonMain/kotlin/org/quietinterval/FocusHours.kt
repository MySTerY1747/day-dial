package org.quietinterval

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal data class FocusHour(val hour: Int, val medianMillis: Long, val stretches: Int, val days: Int)

private data class FocusStretch(val day: LocalDate, val millis: Long)

internal fun List<Entry>.focusHours(through: LocalDate, categoryId: String?, zone: TimeZone): List<FocusHour> {
    val from = through.minus(DatePeriod(days = 27)).daySpan(zone).from
    val until = through.daySpan(zone).until
    val byHour = mutableMapOf<Int, MutableList<FocusStretch>>()
    for (entry in this) {
        if (entry.kind != BlockKind.Focus || (categoryId != null && entry.categoryId != categoryId)) continue
        if (entry.endedAt <= from || entry.startedAt >= until) continue
        for (span in entry.uninterruptedSpans()) {
            if (span.from < from || span.until > until) continue
            val local = Instant.fromEpochMilliseconds(span.from).toLocalDateTime(zone)
            byHour.getOrPut(local.hour) { mutableListOf() } += FocusStretch(local.date, span.millis)
        }
    }
    return byHour.mapNotNull { (hour, samples) ->
        val days = samples.distinctBy(FocusStretch::day).size
        if (days < 2) return@mapNotNull null
        val durations = samples.map(FocusStretch::millis).sorted()
        val lower = durations[(durations.size - 1) / 2]
        val upper = durations[durations.size / 2]
        FocusHour(hour, lower + (upper - lower) / 2, samples.size, days)
    }.sortedWith(compareByDescending<FocusHour> { it.medianMillis }.thenByDescending { it.days }.thenBy { it.hour })
}

private fun Entry.uninterruptedSpans(): List<TimeSpan> {
    // Older entries lack pause timestamps. Their outer window is reliable only when it equals the active time.
    val recorded = spans ?: listOf(window.takeIf { it.millis == activeMillis } ?: return emptyList())
    return buildList {
        for (span in recorded.sortedBy(TimeSpan::from)) {
            if (span.millis <= 0) continue
            val previous = lastOrNull()
            if (previous != null && previous.until >= span.from) {
                this[lastIndex] = TimeSpan(previous.from, maxOf(previous.until, span.until))
            } else {
                add(span)
            }
        }
    }
}
