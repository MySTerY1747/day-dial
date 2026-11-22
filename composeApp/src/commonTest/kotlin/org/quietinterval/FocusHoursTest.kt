package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class FocusHoursTest {
    @Test fun ranksRepeatedHoursByMedianAndUsesOnlyTheSelectedCategory() {
        val through = LocalDate(2025, 1, 29)
        val entries = listOf(
            entry(span("2025-01-01T09:00:00Z", 120)),
            entry(span("2025-01-02T09:00:00Z", 25)),
            entry(span("2025-01-09T09:00:00Z", 45), span("2025-01-09T11:00:00Z", 60)),
            entry(span("2025-01-18T09:45:00Z", 120)),
            entry(span("2025-01-26T11:15:00Z", 40)),
            entry(span("2025-01-28T11:00:00Z", 150)).copy(spans = null, activeMillis = 25 * MINUTE_MS),
            entry(span("2025-01-09T06:00:00Z", 20), span("2025-01-09T06:30:00Z", 25)),
            entry(span("2025-01-12T08:00:00Z", 90), kind = BlockKind.ShortBreak),
            entry(span("2025-01-17T08:00:00Z", 100), kind = BlockKind.LongBreak),
            entry(span("2025-01-20T14:00:00Z", 60), category = "admin"),
            entry(span("2025-01-22T14:20:00Z", 70), category = "admin"),
            entry(span("2025-01-30T14:00:00Z", 120), category = "admin"),
        )
        val writing = listOf(FocusHour(11, 50 * MINUTE_MS, 2, 2), FocusHour(9, 45 * MINUTE_MS, 3, 3))
        val admin = listOf(FocusHour(14, 65 * MINUTE_MS, 2, 2))
        assertEquals(admin + writing, entries.focusHours(through, null, TimeZone.UTC))
        assertEquals(writing, entries.focusHours(through, "writing", TimeZone.UTC))
        assertEquals(admin, entries.focusHours(through, "admin", TimeZone.UTC))
    }

    @Test fun repeatedClockHoursAreGroupedLocallyAndStillNeedTwoDays() {
        val zone = TimeZone.of("Europe/London")
        val day = LocalDate(2025, 10, 26)
        val repeatedHour = listOf(
            entry(span("2025-10-26T00:10:00Z", 30)),
            entry(span("2025-10-26T01:20:00Z", 50)),
        )
        assertTrue(repeatedHour.focusHours(day, null, zone).isEmpty())
        val withPriorDay = repeatedHour + entry(span("2025-10-25T00:30:00Z", 20))
        assertEquals(listOf(FocusHour(1, 30 * MINUTE_MS, 3, 2)), withPriorDay.focusHours(day, null, zone))
    }

    @Test fun exactLegacyAndAdjacentSpansCountWithoutCountingPastTheSelectedWindow() {
        val entries = listOf(
            entry(span("2025-05-31T23:40:00Z", 20), span("2025-06-01T00:00:00Z", 20)),
            entry(span("2025-06-01T23:30:00Z", 50)).copy(spans = null),
        )
        assertTrue(entries.focusHours(LocalDate(2025, 6, 1), null, TimeZone.UTC).isEmpty())
        assertEquals(
            listOf(FocusHour(23, 45 * MINUTE_MS, 2, 2)),
            entries.focusHours(LocalDate(2025, 6, 2), null, TimeZone.UTC),
        )
    }

    private fun span(at: String, minutes: Int): TimeSpan {
        val start = Instant.parse(at).toEpochMilliseconds()
        return TimeSpan(start, start + minutes * MINUTE_MS)
    }

    private fun entry(vararg spans: TimeSpan, kind: BlockKind = BlockKind.Focus, category: String = "writing"): Entry {
        val start = spans.first().from
        return Entry(
            id = start.toString(), startedAt = start, startedDay = localDay(start, TimeZone.UTC).toString(),
            endedAt = spans.last().until, activeMillis = spans.sumOf(TimeSpan::millis), overtimeMillis = 0,
            intention = "", categoryId = category, note = "", kind = kind, spans = spans.toList(),
        )
    }
}
