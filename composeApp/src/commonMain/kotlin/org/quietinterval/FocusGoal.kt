package org.quietinterval

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.serializers.DayOfWeekSerializer
import kotlinx.serialization.Serializable

internal const val MAX_FOCUS_GOAL_HOURS = 24
private const val MAX_FOCUS_CALENDAR_DAYS = 36_600L

@Serializable
data class FocusGoal(
    val minutes: Int,
    val days: Set<@Serializable(with = DayOfWeekSerializer::class) DayOfWeek>,
) {
    internal val isValid: Boolean get() = minutes in 1..(MAX_FOCUS_GOAL_HOURS * 60) && days.isNotEmpty()
    internal val targetMillis: Long get() = minutes * MINUTE_MS
}

internal data class FocusGoalProgress(val focusedToday: Long, val scheduledToday: Boolean, val streak: Int)

internal fun FocusGoal.progress(today: LocalDate, focusOn: (LocalDate) -> Long): FocusGoalProgress {
    val focusedToday = focusOn(today)
    val scheduledToday = today.dayOfWeek in days
    if (!isValid) return FocusGoalProgress(focusedToday, scheduledToday, 0)

    // A scheduled day stays open until midnight, even if its target is still unmet.
    var date = if (scheduledToday && focusedToday >= targetMillis) today else today.minus(Period.Day.step)
    var streak = 0
    while (true) {
        if (date.dayOfWeek in days) {
            if (focusOn(date) < targetMillis) break
            streak++
        }
        date = date.minus(Period.Day.step)
    }
    return FocusGoalProgress(focusedToday, scheduledToday, streak)
}

internal fun Iterable<Entry>.fitsFocusCalendar(): Boolean {
    // Short spans cost one or two dates each. Bound the extra work from multi-day spans.
    var remaining = MAX_FOCUS_CALENDAR_DAYS
    for (entry in this) {
        if (entry.kind != BlockKind.Focus) continue
        for (span in entry.spans.orEmpty()) {
            val duration = span.until - span.from
            if (span.until < span.from || duration < 0) return false
            remaining -= duration / (24 * 60 * MINUTE_MS)
            if (remaining < 0) return false
        }
    }
    return true
}

internal fun Iterable<Entry>.focusByDay(zone: TimeZone): Map<LocalDate, Long> = buildMap {
    if (!this@focusByDay.fitsFocusCalendar()) return@buildMap
    fun accumulate(date: LocalDate, millis: Long) {
        if (millis > 0) put(date, (get(date) ?: 0) + millis)
    }
    for (entry in this@focusByDay) {
        if (entry.kind != BlockKind.Focus) continue
        val segments = entry.spans
        if (segments == null) {
            val date = runCatching { LocalDate.parse(entry.startedDay) }.getOrNull() ?: continue
            accumulate(date, entry.activeMillis)
        } else for (segment in segments) {
            if (segment.millis == 0L) continue
            var date = localDay(segment.from, zone)
            val last = localDay(segment.until - 1, zone)
            while (date <= last) {
                accumulate(date, segment.overlap(date.daySpan(zone)).millis)
                date = date.plus(Period.Day.step)
            }
        }
    }
}
