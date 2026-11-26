package org.quietinterval

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal val Entry.window: TimeSpan get() = TimeSpan(startedAt, endedAt)

internal fun Journal.entryTimeError(window: TimeSpan, now: Long, except: String? = null): String? = when {
    window.millis == 0L -> "End must be later than start."
    window.until > now -> "Use an end time in the past."
    entries.any { entry ->
        entry.id != except && (entry.window.overlap(window).millis > 0 ||
            entry.spans.orEmpty().any { it.overlap(window).millis > 0 })
    } || active?.let { block ->
        TimeSpan(block.startedAt, now).overlap(window).millis > 0 ||
            block.spans(now).any { it.overlap(window).millis > 0 }
    } == true ->
        "This time overlaps another focus or break."
    else -> null
}

internal fun Entry.rescheduled(window: TimeSpan, zone: TimeZone): Entry {
    if (window == this.window) return this
    // Moving translates any pauses. Resizing in place keeps them at their original times.
    val shift = if (window.millis == this.window.millis || window.overlap(this.window).millis == 0L)
        window.from - startedAt else 0L
    val previous = TimeSpan(startedAt + shift, endedAt + shift)
    val extensions = listOf(TimeSpan(window.from, previous.from), TimeSpan(previous.until, window.until))
        .filter { it.millis > 0 }
    val revisedSpans = spans?.let { recorded ->
        (recorded.map { TimeSpan(it.from + shift, it.until + shift).overlap(window) }.filter { it.millis > 0 } +
            extensions).sortedBy { it.from }
    }
    val elapsed = revisedSpans?.sumOf { it.millis }
        ?: (minOf(activeMillis, previous.overlap(window).millis) + extensions.sumOf { it.millis })
    return copy(
        startedAt = window.from, startedDay = localDay(window.from, zone).toString(), endedAt = window.until,
        activeMillis = elapsed, overtimeMillis = if (overtimeMillis == 0L) 0L else (overtimeMillis + elapsed - activeMillis).coerceAtLeast(0),
        spans = revisedSpans,
    )
}

internal fun entryTimeText(at: Long, zone: TimeZone): String =
    Instant.fromEpochMilliseconds(at).toLocalDateTime(zone).toString().replace('T', ' ')

internal fun parseEntryTime(text: String, zone: TimeZone, original: Long? = null): Long? {
    val input = text.trim()
    if (original != null && input == entryTimeText(original, zone)) return original
    return runCatching {
        val local = LocalDateTime.parse(input.replace(' ', 'T'))
        val instant = local.toInstant(zone)
        instant.takeIf { it.toLocalDateTime(zone) == local }?.toEpochMilliseconds()
    }.getOrNull()
}
