package org.quietinterval

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class FocusGoalTest {
    @Test fun weekdaysSkipTheWeekendAndTodayStaysOpen() {
        val goal = FocusGoal(60, DayOfWeek.entries.take(5).toSet())
        val achieved = mutableMapOf(LocalDate(2025, 1, 9) to 60L, LocalDate(2025, 1, 10) to 65L)
        fun progress(day: Int) = goal.progress(LocalDate(2025, 1, day)) { (achieved[it] ?: 0) * MINUTE_MS }
        assertEquals(FocusGoalProgress(0, false, 2), progress(12))
        assertEquals(FocusGoalProgress(0, true, 2), progress(13))
        assertEquals(FocusGoalProgress(0, true, 0), progress(14))
        achieved[LocalDate(2025, 1, 13)] = 60
        assertEquals(FocusGoalProgress(60 * MINUTE_MS, true, 3), progress(13))
        assertEquals(FocusGoalProgress(0, true, 3), progress(14))
    }

    @Test fun customAndEveryDaySchedulesCountOnlyTheirOwnDays() {
        val friday = LocalDate(2025, 1, 10)
        val monday = LocalDate(2025, 1, 13)
        val tuesday = LocalDate(2025, 1, 14)
        val met = setOf(friday, monday, tuesday)
        val custom = FocusGoal(30, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        val daily = FocusGoal(30, DayOfWeek.entries.toSet())
        fun logged(date: LocalDate) = if (date in met) 30 * MINUTE_MS else 0
        assertEquals(FocusGoalProgress(30 * MINUTE_MS, false, 2), custom.progress(tuesday, ::logged))
        assertEquals(FocusGoalProgress(30 * MINUTE_MS, true, 2), daily.progress(tuesday, ::logged))
        assertEquals(1, daily.progress(monday, ::logged).streak)
    }

    @Test fun streakTotalsMatchReportsAcrossMidnightAndLegacyEntries() {
        val zone = TimeZone.of("Europe/London")
        fun time(iso: String) = Instant.parse(iso).toEpochMilliseconds()
        val segments = listOf(
            TimeSpan(time("2025-03-29T23:45:00Z"), time("2025-03-30T00:05:00Z")),
            TimeSpan(time("2025-03-30T00:30:00Z"), time("2025-03-30T01:15:00Z")),
        )
        val focus = Entry(
            "focus", segments.first().from, "2025-03-29", segments.last().until, 65 * MINUTE_MS,
            0, "", null, "", spans = segments,
        )
        val legacy = focus.copy(id = "legacy", startedDay = "2025-03-30", spans = null, activeMillis = 13 * MINUTE_MS)
        val breaks = focus.copy(id = "break", kind = BlockKind.ShortBreak)
        val journal = Journal(entries = listOf(focus, legacy, breaks))
        val byDay = journal.entries.focusByDay(zone)
        val saturday = LocalDate(2025, 3, 29)
        val sunday = LocalDate(2025, 3, 30)
        assertEquals(mapOf(saturday to 15 * MINUTE_MS, sunday to 63 * MINUTE_MS), byDay)
        for (day in byDay.keys) assertEquals(journal.report(day, Period.Day, zone = zone).focusMillis, byDay[day])
    }

    @Test fun goalRoundTripsAndRejectsInvalidPreferences() {
        assertNull(decodeJournal("""{"schemaVersion":2,"preferences":{"focusMinutes":25}}""").preferences.focusGoal)
        val goal = FocusGoal(75, setOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        var stored: String? = null
        val store = object : SnapshotStore {
            override fun read() = stored
            override fun write(snapshot: String) { stored = snapshot }
        }
        val timer = FocusController(store)
        assertFalse(timer.savePreferences(Preferences(focusGoal = goal.copy(days = emptySet()))))
        assertFalse(timer.savePreferences(Preferences(focusGoal = goal.copy(minutes = 0))))
        assertFalse(timer.savePreferences(Preferences(focusGoal = goal.copy(minutes = 1441))))
        assertNull(stored)
        assertTrue(timer.savePreferences(Preferences(focusGoal = goal)))
        assertEquals(goal, FocusController(store).journal.value.preferences.focusGoal)
    }
}
