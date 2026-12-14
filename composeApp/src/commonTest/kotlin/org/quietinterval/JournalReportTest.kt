package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Instant

class JournalReportTest {
    @Test fun weeklyAverageUsesFourCompleteWeeksIncludingEmptyOnes() {
        val zone = TimeZone.UTC
        fun focus(date: String, minutes: Long, category: String) = LocalDate.parse(date).daySpan(zone).let { day ->
            val duration = minutes * MINUTE_MS
            val end = day.from + duration
            Entry(date, day.from, date, end, duration, 0, "", category, "", spans = listOf(TimeSpan(day.from, end)))
        }
        val journal = Journal(entries = listOf(
            focus("2024-12-16", 480, "Work"),
            focus("2025-01-06", 120, "Work"),
            focus("2025-01-14", 60, "Work"),
            focus("2025-01-19", 60, "Study"),
            focus("2025-01-20", 480, "Work"),
        ))
        val week = LocalDate(2025, 1, 24)
        assertEquals(60 * MINUTE_MS, journal.fourWeekFocusAverage(week, null, zone))
        assertEquals(45 * MINUTE_MS, journal.fourWeekFocusAverage(week, "Work", zone))
    }

    @Test fun focusAndBreaksKeepExactActiveTimeAcrossMidnightAndRecovery() {
        val store = object : SnapshotStore {
            private var snapshot: String? = null
            override fun read() = snapshot
            override fun write(snapshot: String) { this.snapshot = snapshot }
        }
        var now = Instant.parse("2025-04-19T23:55:00Z").toEpochMilliseconds()
        fun launch() = FocusController(store, clock = { now }, zone = { TimeZone.UTC })
        val first = launch()
        first.start(BlockKind.Focus, 25)
        now += 2 * MINUTE_MS
        first.togglePause()
        now += 5 * MINUTE_MS
        val resumed = launch()
        resumed.togglePause()
        now += 3 * MINUTE_MS
        val focus = assertNotNull(resumed.journal.value.active)
        resumed.finishPhase(focus.id, startNext = true)
        val rest = assertNotNull(resumed.journal.value.active)
        now += 4 * MINUTE_MS

        val yesterday = LocalDate(2025, 4, 19)
        val today = LocalDate(2025, 4, 20)
        val live = resumed.journal.value.report(today, Period.Day, zone = TimeZone.UTC, now = now)
        assertEquals(3 * MINUTE_MS, live.focusMillis)
        assertEquals(4 * MINUTE_MS, live.breakMillis)
        assertTrue(live.entries.getValue(today).single { it.entry.id == rest.id }.inProgress)

        resumed.finishPhase(rest.id)
        resumed.finishPhase(rest.id, startNext = true)
        val journal = launch().journal.value
        assertNull(journal.active)
        assertEquals(2, journal.entries.size)
        assertEquals(2, journal.entries.first().spans?.size)
        assertEquals(2 * MINUTE_MS, journal.report(yesterday, Period.Day, zone = TimeZone.UTC).focusMillis)
        assertEquals(3 * MINUTE_MS, journal.report(today, Period.Day, zone = TimeZone.UTC).focusMillis)
        assertEquals(4 * MINUTE_MS, journal.report(today, Period.Day, zone = TimeZone.UTC).breakMillis)
        assertEquals(4 * MINUTE_MS, journal.report(today, Period.Day, "a different category", TimeZone.UTC).breakMillis)
    }

    @Test fun olderRecordsKeepSavedTotalsAndHaveApproximateTimelineWindows() {
        val journal = decodeJournal("""{
          "schemaVersion":1,
          "entries":[{"id":"old","startedAt":1745106000000,"startedDay":"2025-04-20",
                       "endedAt":1745109600000,"focusedMillis":900000,
                       "overtimeMillis":0,"intention":"Reading","categoryId":null,"note":""}]
        }""")
        assertEquals(2, journal.schemaVersion)
        assertEquals(TimelineDirection.Vertical, journal.preferences.timelineDirection)
        assertEquals(listOf(25, 5, 20), BlockKind.entries.map(journal.preferences::duration))
        assertEquals(TimelineRange.FourHours, journal.preferences.homeTimeline)
        assertEquals(TimelineRange.FullDay, journal.preferences.journalTimeline)
        val old = journal.entries.single()
        assertEquals(BlockKind.Focus, old.kind)
        assertNull(old.spans)
        assertEquals(60 * MINUTE_MS, old.plotSpans().single().millis)
        val report = journal.report(LocalDate(2025, 4, 20), Period.Day, zone = TimeZone.UTC)
        assertEquals(15 * MINUTE_MS, report.focusMillis)
        assertEquals(0L, report.breakMillis)
    }

    @Test fun reportsUseSavedSegmentsBeyondTheOuterWindowAndKeepZeroLengthRows() {
        val zone = TimeZone.UTC
        val today = LocalDate(2025, 4, 20)
        val midnight = today.daySpan(zone).from
        val minute = MINUTE_MS
        val recorded = Entry(
            "recorded", midnight - 10 * minute, "2025-04-19", midnight - minute, 7 * minute,
            0, "", "Work", "", spans = listOf(
                TimeSpan(midnight + 9 * minute, midnight + 12 * minute),
                TimeSpan(midnight - minute, midnight + 3 * minute),
            ),
        )
        val zero = recorded.copy(
            id = "zero", startedAt = midnight + 13 * minute, startedDay = today.toString(),
            endedAt = midnight + 13 * minute, activeMillis = 0, spans = emptyList(),
        )
        val old = recorded.copy(id = "old", activeMillis = 14 * minute, spans = null)
        val journal = Journal(entries = listOf(zero, old, recorded))
        val day = journal.report(today, Period.Day, zone = zone)
        assertEquals(6 * minute, day.focusMillis)
        assertEquals(mapOf<String?, Long>("Work" to 6 * minute), day.categoryMillis)
        assertEquals(listOf("recorded", "zero"), day.entries.getValue(today).map { it.entry.id })
        assertEquals(TimeSpan(midnight, midnight + 12 * minute), day.entries.getValue(today).first().span)
        val month = journal.report(today, Period.Month, zone = zone)
        assertEquals(21 * minute, month.focusMillis)
        assertEquals(3, month.count)
    }

    @Test fun localDayWindowsRespectDaylightSavingTime() {
        val zone = TimeZone.of("Europe/London")
        assertEquals(23 * 60 * MINUTE_MS, LocalDate(2025, 3, 30).daySpan(zone).millis)
        assertEquals(25 * 60 * MINUTE_MS, LocalDate(2025, 10, 26).daySpan(zone).millis)
    }

    @Test fun entryTimeInputRejectsSkippedHoursAndKeepsAnUnchangedRepeatedHour() {
        val zone = TimeZone.of("Europe/London")
        assertNull(parseEntryTime("2025-03-30 01:30", zone))
        val repeated = Instant.parse("2025-10-26T01:30:54.123Z").toEpochMilliseconds()
        assertEquals(repeated, parseEntryTime(entryTimeText(repeated, zone), zone, repeated))
        assertEquals(Instant.parse("2025-03-30T01:30:00Z").toEpochMilliseconds(), parseEntryTime("2025-03-30 02:30", zone))
    }

    @Test fun shorterTimelinesPageWithinTheSelectedDay() {
        val zone = TimeZone.of("Europe/London")
        val spring = LocalDate(2025, 3, 30).daySpan(zone)
        val hour = 60 * MINUTE_MS
        val lastPage = spring.timelineWindow(TimelineRange.FourHours, spring.until)
        assertEquals(TimeSpan(spring.from + 20 * hour, spring.until), lastPage)
        assertEquals(TimeSpan(spring.from + 16 * hour, lastPage.from), spring.timelineWindow(TimelineRange.FourHours, lastPage.from - 1))
        assertEquals(spring, spring.timelineWindow(TimelineRange.FullDay, lastPage.from))
    }
}
