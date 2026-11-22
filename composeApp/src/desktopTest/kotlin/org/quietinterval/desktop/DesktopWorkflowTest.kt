package org.quietinterval.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.atStartOfDayIn
import org.quietinterval.BlockKind
import org.quietinterval.Alerts
import org.quietinterval.Chime
import org.quietinterval.ChimeTone
import org.quietinterval.FocusController
import org.quietinterval.FocusGoal
import org.quietinterval.FocusPreset
import org.quietinterval.IntervalTheme
import org.quietinterval.JournalDayLayout
import org.quietinterval.LocalInlineEditors
import org.quietinterval.MINUTE_MS
import org.quietinterval.PhaseTotal
import org.quietinterval.Preferences
import org.quietinterval.QuietIntervalApp
import org.quietinterval.SnapshotStore
import org.quietinterval.TimelineRange
import org.quietinterval.TimelineDirection
import org.quietinterval.TimeSpan
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class DesktopWorkflowTest {
    @Test fun chimesCanBePreviewedAndSavedSeparatelyOnAPhoneSizedScreen() = runDesktopComposeUiTest(width = 320, height = 780) {
        val previews = mutableListOf<Chime>()
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, alerts = object : Alerts {
            override fun preview(chime: Chime) { previews += chime }
        })
        setContent { QuietIntervalApp(timer) }
        onNodeWithTag("settings").performClick()
        onNodeWithContentDescription("Focus chime, Double").performScrollTo().performClick()
        onNodeWithContentDescription("Focus chime volume").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(40f)) }
        onNodeWithContentDescription("Preview focus chime").performScrollTo().performClick()
        onNodeWithContentDescription("Break chime, Pulse").performScrollTo().performClick()
        onNodeWithContentDescription("Break chime volume").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(20f)) }
        onNodeWithContentDescription("Preview break chime").performScrollTo().performClick()
        val focus = Chime(ChimeTone.TwoNotes, 40)
        val rest = Chime(ChimeTone.Pulse, 20)
        assertEquals(listOf(focus, rest), previews)
        assertEquals(Chime(), timer.journal.value.preferences.focusChime)
        onNodeWithText("Save chimes").performScrollTo().performClick()
        assertEquals(focus, timer.journal.value.preferences.focusChime)
        assertEquals(rest, timer.journal.value.preferences.breakChime)

        onNodeWithContentDescription("Break chime volume").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0f)) }
        onNodeWithContentDescription("Preview break chime").assertIsNotEnabled()
    }

    @Test fun bestHoursFollowsTheJournalCategoryFilterAndEntryChanges() = runDesktopComposeUiTest(width = 320, height = 780) {
        val zone = TimeZone.currentSystemDefault()
        val noon = 12 * 60 * MINUTE_MS
        val epoch = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + noon
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        timer.saveCategory(null, "Writing")
        timer.saveCategory(null, "Admin")
        val (writing, admin) = timer.journal.value.categories
        for (day in listOf(17, 18)) {
            val start = LocalDate(2025, 1, day).atStartOfDayIn(zone).toEpochMilliseconds()
            val morning = start + 9 * 60 * MINUTE_MS
            val afternoon = start + 14 * 60 * MINUTE_MS
            assertTrue(timer.addFocusEntry(TimeSpan(morning, morning + 45 * MINUTE_MS), "", writing.id, ""))
            assertTrue(timer.addFocusEntry(TimeSpan(afternoon, afternoon + 30 * MINUTE_MS), "", admin.id, ""))
        }
        setContent {
            CompositionLocalProvider(LocalInlineEditors provides true) { QuietIntervalApp(timer) }
        }
        onNodeWithTag("journal").performClick()
        onNodeWithText("Week").performClick()
        onNodeWithText("Best hours").performScrollTo().assertIsDisplayed()
        onNodeWithText("09:00–10:00").performScrollTo().assertIsDisplayed()
        onNodeWithText("14:00–15:00").performScrollTo().assertIsDisplayed()
        onNodeWithText("All focus categories").performScrollTo().performClick()
        onNode(hasText("Writing") and hasClickAction()).performScrollTo().performClick()
        onNodeWithText("14:00–15:00").assertDoesNotExist()
        onNodeWithText("09:00–10:00").performScrollTo().assertIsDisplayed()
        runOnIdle {
            val entry = timer.journal.value.entries.first { it.categoryId == writing.id }
            assertTrue(timer.deleteEntry(entry.id))
        }
        onNodeWithText("Log focus starting in the same hour on at least two days to see a pattern.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun theMacMenuBarTextSettingPersists() = runDesktopComposeUiTest(width = 1030, height = 740) {
        val store = object : SnapshotStore {
            private var snapshot: String? = null
            override fun read() = snapshot
            override fun write(snapshot: String) { this.snapshot = snapshot }
        }
        val timer = FocusController(store)
        setContent { QuietIntervalApp(timer, menuBarAvailable = true) }
        onNodeWithTag("settings").performClick()
        assertTrue(timer.journal.value.preferences.showMenuBarTimerText)
        onNodeWithContentDescription("Timer text").performScrollTo().assertIsDisplayed().performClick()
        assertFalse(FocusController(store).journal.value.preferences.showMenuBarTimerText)
    }

    @Test fun createLoadEditAndRemoveAPresetOnAPhoneSizedScreen() = runDesktopComposeUiTest(width = 320, height = 780) {
        val epoch = Instant.parse("2025-01-19T12:00:00Z").toEpochMilliseconds()
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch })
        setContent { QuietIntervalApp(timer) }

        onNodeWithText("Presets").assertDoesNotExist()
        onNodeWithTag("settings").performClick()
        onNodeWithText("Add preset").performScrollTo().assertIsDisplayed().performClick()
        onNodeWithText("Save preset").performScrollTo().assertIsNotEnabled()
        onNodeWithTag("preset-name").performScrollTo().performTextReplacement("Deep work")
        onNodeWithTag("preset-focus").performScrollTo().performTextReplacement("45")
        onNodeWithTag("preset-break").performScrollTo().performTextReplacement("10")
        onNodeWithTag("preset-long-break").performScrollTo().performTextReplacement("30")
        onNodeWithText("Save preset").performScrollTo().performClick()
        assertEquals(listOf(FocusPreset("Deep work", 45, 10, 30)), timer.journal.value.preferences.focusPresets)

        onNodeWithTag("timer").performClick()
        onNodeWithText("Presets").assertIsDisplayed().performClick()
        onNodeWithText("Deep work").performScrollTo().performClick()
        onNodeWithContentDescription("Ready, 45:00").performScrollTo().assertIsDisplayed()
        onNodeWithTag("start").performScrollTo().performClick()
        onNodeWithText("Presets").assertDoesNotExist()
        onNodeWithTag("switch-phase").performScrollTo().performClick()
        onNodeWithContentDescription("Short break, 10:00").performScrollTo().assertIsDisplayed()
        onNodeWithTag("cancel-phase").performScrollTo().performClick()

        onNodeWithTag("settings").performClick()
        onNodeWithContentDescription("Edit Deep work preset").performScrollTo().performClick()
        onNodeWithTag("preset-name").performScrollTo().performTextReplacement("Writing")
        onNodeWithText("Save preset").performScrollTo().performClick()
        onNodeWithContentDescription("Edit Writing preset").performScrollTo().performClick()
        onNodeWithText("Remove preset").performScrollTo().performClick()
        onNodeWithTag("timer").performClick()
        onNodeWithText("Presets").assertDoesNotExist()
        assertEquals(45, timer.journal.value.preferences.focusMinutes)
    }

    @Test fun longSidebarTotalFitsOnOneLine() = runComposeUiTest {
        setContent {
            IntervalTheme {
                Box(Modifier.width(92.dp)) {
                    PhaseTotal("Focus", 5_620_000, Color.Magenta, Color.Transparent)
                }
            }
        }
        onNodeWithText("1h 33m 40s").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(read(layouts))
            assertEquals(1, layouts.single().lineCount)
            assertTrue(!layouts.single().isLineEllipsized(0))
        }
    }

    @Test fun dragTheIdleHandAndBrowseShorterTimelines() {
        val zone = TimeZone.currentSystemDefault()
        val epoch = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + 13 * 60 * MINUTE_MS
        val store = object : SnapshotStore {
            private var snapshot: String? = null
            override fun read() = snapshot
            override fun write(snapshot: String) { this.snapshot = snapshot }
        }
        val timer = FocusController(store, clock = { epoch }, zone = { zone })
        runDesktopComposeUiTest(width = 1200, height = 810) {
            setContent { QuietIntervalApp(timer) }
            val dial = onNodeWithTag("analog-dial", useUnmergedTree = true)
            dial.performScrollTo().performTouchInput {
                down(minuteTip(25))
                for (minute in listOf(35, 45, 50)) moveTo(minuteTip(minute))
                up()
            }
            assertEquals(50, timer.journal.value.preferences.focusMinutes)
            onNodeWithTag("start").performScrollTo().performClick()
            dial.performScrollTo().performTouchInput {
                down(minuteTip(50))
                moveTo(minuteTip(55))
                up()
            }
            assertEquals(50 * MINUTE_MS, timer.journal.value.active?.targetMillis)
            assertEquals(50, timer.journal.value.preferences.focusMinutes)
            onNodeWithTag("cancel-phase").performScrollTo().performClick()

            onNodeWithTag("settings").performClick()
            onNodeWithContentDescription("Home timeline length, 2h").performScrollTo().performClick()
            onNodeWithContentDescription("Journal timeline length, 4h").performScrollTo().performClick()
            onNodeWithTag("timer").performClick()
            onNodeWithText("Last 2 hours").performScrollTo().assertIsDisplayed()
            onNodeWithContentDescription("Vertical focus and break timeline, 0 activity segments").assertExists()
            onNodeWithTag("phase-timeline").assertHeightIsAtLeast(350.dp)
            onNodeWithTag("journal").performClick()
            onNodeWithContentDescription("Horizontal focus and break timeline, 0 activity segments").assertExists()
            onNodeWithText("16:00").assertExists()
            onNodeWithContentDescription("Earlier hours").performScrollTo().performClick()
            onNodeWithText("08:00").assertExists()
            onNodeWithContentDescription("Later hours").performScrollTo().performClick()
            onNodeWithText("16:00").assertExists()
            onNodeWithTag("journal-agenda").performScrollTo().performClick()
            onNodeWithTag("phase-timeline").assertDoesNotExist()
            onNodeWithTag("settings").performClick()
            onNodeWithTag("timeline-horizontal").performScrollTo().performClick()
        }
        val reopened = FocusController(store, clock = { epoch }, zone = { zone })
        assertEquals(timer.journal.value.preferences, reopened.journal.value.preferences)
        assertEquals(TimelineDirection.Horizontal, reopened.journal.value.preferences.timelineDirection)
        assertEquals(TimelineRange.TwoHours, reopened.journal.value.preferences.homeTimeline)
        assertEquals(JournalDayLayout.Agenda, reopened.journal.value.preferences.journalDayLayout)
    }

    @Test fun journalWeekAndCalendarFitAPhoneAndOpenADay() = runDesktopComposeUiTest(width = 320, height = 780) {
        val zone = TimeZone.currentSystemDefault()
        val noon = 12 * 60 * MINUTE_MS
        var epoch = LocalDate(2025, 1, 12).atStartOfDayIn(zone).toEpochMilliseconds() + noon
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        timer.start(BlockKind.Focus, 25, "Prior week")
        epoch += 10 * MINUTE_MS
        timer.finishPhase(timer.journal.value.active!!.id)
        epoch = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + noon
        timer.start(BlockKind.Focus, 25, "Read")
        epoch += 25 * MINUTE_MS
        timer.finishPhase(timer.journal.value.active!!.id)
        setContent { QuietIntervalApp(timer) }
        onNodeWithTag("journal").performClick()
        onNodeWithText("12 Jan · 10m focus").assertExists()
        onNodeWithText("+15m").assertExists()
        onNodeWithText("Week").performClick()
        onNodeWithText("Previous 4 full weeks").assertExists()
        assertTrue(onNodeWithTag("week-bars").fetchSemanticsNode().boundsInRoot.width <= 320f)
        onNodeWithContentDescription("19 Jan, focus 25m, breaks 0s").performScrollTo().performClick()
        onNodeWithTag("journal-agenda").performScrollTo().performClick()
        onNodeWithText("Read").performScrollTo().assertIsDisplayed()
        onNodeWithText("12:00").assertExists()
        onNodeWithText("Month").performScrollTo().performClick()
        assertTrue(onNodeWithTag("month-calendar").fetchSemanticsNode().boundsInRoot.width <= 320f)
        onNodeWithContentDescription("20 Jan, focus 0s, breaks 0s").assertIsNotEnabled()
        onNodeWithContentDescription("13 Jan, focus 0s, breaks 0s").performScrollTo().performClick()
        onNodeWithText("13 Jan 2025").assertIsDisplayed()
    }

    @Test fun journalEditorMovesAnEntryToAnotherDay() = runDesktopComposeUiTest(width = 320, height = 780) {
        val zone = TimeZone.currentSystemDefault()
        var epoch = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + 12 * 60 * MINUTE_MS
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        timer.start(BlockKind.Focus, 25, "Edited focus")
        epoch += 25 * MINUTE_MS
        timer.finishPhase(timer.journal.value.active!!.id)
        setContent {
            CompositionLocalProvider(LocalInlineEditors provides true) { QuietIntervalApp(timer) }
        }
        onNodeWithTag("journal").performClick()
        onNodeWithText("Edit").performScrollTo().performClick()
        onNodeWithTag("entry-start").performScrollTo().performTextReplacement("2025-01-18 12:00")
        onNodeWithTag("entry-end").performScrollTo().performTextReplacement("2025-01-18 11:00")
        onNodeWithText("Save").performScrollTo().performClick()
        onNodeWithText("End must be later than start.").assertExists()
        onNodeWithTag("entry-end").performScrollTo().performTextReplacement("2025-01-18 12:25")
        onNodeWithText("Save").performScrollTo().performClick()
        onNodeWithText("18 Jan 2025").performScrollTo().assertIsDisplayed()
        onNodeWithText("Edited focus").performScrollTo().assertIsDisplayed()
        assertEquals("2025-01-18", timer.journal.value.entries.single().startedDay)
    }

    @Test fun journalPlusRecordsAFocusSession() = runDesktopComposeUiTest(width = 320, height = 780) {
        val zone = TimeZone.currentSystemDefault()
        val epoch = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + 12 * 60 * MINUTE_MS
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        setContent {
            CompositionLocalProvider(LocalInlineEditors provides true) { QuietIntervalApp(timer) }
        }
        onNodeWithTag("journal").performClick()
        onNodeWithText("Add").assertIsDisplayed()
        onNodeWithContentDescription("Add focus session").performClick()
        onNodeWithTag("entry-start").performTextReplacement("2025-01-18 09:15")
        onNodeWithTag("entry-end").performTextReplacement("2025-01-18 10:00")
        onNodeWithText("Save").performScrollTo().performClick()
        onNodeWithText("18 Jan 2025").performScrollTo().assertIsDisplayed()
        onNodeWithText("09:15 – 10:00").performScrollTo().assertIsDisplayed()
        assertEquals(45 * MINUTE_MS, timer.journal.value.entries.single().activeMillis)
    }

    @Test fun customFocusGoalUpdatesTheStreakDuringASession() = runDesktopComposeUiTest(width = 320, height = 780) {
        val zone = TimeZone.currentSystemDefault()
        val streakHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        val monday = LocalDate(2025, 1, 13).atStartOfDayIn(zone).toEpochMilliseconds()
        val friday = LocalDate(2025, 1, 10).atStartOfDayIn(zone).toEpochMilliseconds()
        var epoch = monday + 12 * 60 * MINUTE_MS
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        timer.addFocusEntry(TimeSpan(friday, friday + 90 * MINUTE_MS), "Friday", null, "")
        timer.addFocusEntry(TimeSpan(monday, monday + 65 * MINUTE_MS), "Monday", null, "")
        setContent { QuietIntervalApp(timer) }

        onNodeWithTag("focus-goal-progress").assertDoesNotExist()
        onNodeWithTag("settings").performClick()
        onNodeWithTag("goal-hours").performScrollTo().performTextReplacement("1")
        onNodeWithTag("goal-minutes").performScrollTo().performTextReplacement("15")
        onNodeWithText("Weekdays").performScrollTo().performClick()
        onNodeWithText("Custom").performScrollTo().performClick()
        for (name in listOf("Tuesday", "Wednesday", "Thursday")) {
            onNodeWithContentDescription(name).performScrollTo().performClick()
        }
        onNodeWithText("Save goal").performScrollTo().performClick()
        assertEquals(FocusGoal(75, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)), timer.journal.value.preferences.focusGoal)

        onNodeWithTag("timer").performClick()
        onNodeWithText("1-day streak").performScrollTo().assertIsDisplayed().assert(streakHeading)
        onNodeWithText("1h 5m of 1h 15m").assertExists()
        onNodeWithTag("start").performScrollTo().performClick()
        runOnIdle {
            epoch += 15 * MINUTE_MS
            timer.refresh()
        }
        onNodeWithText("2-day streak").performScrollTo().assertIsDisplayed()
        onNodeWithText("1h 20m of 1h 15m").assertExists()
        onNodeWithTag("journal").performClick()
        onNodeWithText("2-day streak").performScrollTo().assertIsDisplayed().assert(streakHeading)
        runOnIdle {
            timer.finishPhase(timer.journal.value.active!!.id)
            epoch = LocalDate(2025, 1, 14).atStartOfDayIn(zone).toEpochMilliseconds() + 12 * 60 * MINUTE_MS
            timer.refresh()
        }
        onNodeWithText("2-day streak").performScrollTo().assertIsDisplayed()
        onNodeWithText("Rest day").assertIsDisplayed()

        onNodeWithTag("settings").performClick()
        onNodeWithText("Turn off goal").performScrollTo().performClick()
        onNodeWithTag("timer").performClick()
        onNodeWithTag("focus-goal-progress").assertDoesNotExist()
    }

    @Test fun homeTimelineMovesAndResizesCompletedPhases() = runDesktopComposeUiTest(width = 1200, height = 810) {
        val zone = TimeZone.currentSystemDefault()
        val beginning = LocalDate(2025, 1, 19).atStartOfDayIn(zone).toEpochMilliseconds() + 11 * 60 * MINUTE_MS
        fun minute(value: Int) = beginning + value * MINUTE_MS
        var epoch = minute(180)
        val timer = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        }, clock = { epoch }, zone = { zone })
        timer.start(BlockKind.ShortBreak, 20)
        epoch = minute(200)
        timer.finishPhase(timer.journal.value.active!!.id)
        epoch = minute(240)
        timer.addFocusEntry(TimeSpan(minute(120), minute(150)), "Focus", null, "")
        timer.savePreferences(Preferences(timelineDirection = TimelineDirection.Vertical))
        setContent { QuietIntervalApp(timer) }
        val chart = onNodeWithTag("phase-timeline")
        chart.performScrollTo().performTouchInput { dragTimeline(135, 145, vertical = true) }
        runOnIdle { assertEquals(minute(130), timer.journal.value.entries.single { it.kind == BlockKind.Focus }.startedAt) }
        chart.performTouchInput { dragTimeline(199, 209, vertical = true) }
        runOnIdle { assertEquals(minute(210), timer.journal.value.entries.single { it.kind == BlockKind.ShortBreak }.endedAt) }
        chart.performTouchInput { dragTimeline(195, 145, vertical = true) }
        onNodeWithText("This time overlaps another focus or break.").assertExists()
        assertEquals(minute(180), timer.journal.value.entries.single { it.kind == BlockKind.ShortBreak }.startedAt)

        onNodeWithTag("settings").performClick()
        onNodeWithTag("timeline-horizontal").performScrollTo().performClick()
        onNodeWithTag("timer").performClick()
        chart.performScrollTo().performTouchInput { dragTimeline(131, 136, vertical = false) }
        assertEquals(minute(135), timer.journal.value.entries.single { it.kind == BlockKind.Focus }.startedAt)
    }

    private fun TouchInjectionScope.dragTimeline(from: Int, to: Int, vertical: Boolean) {
        fun point(minute: Int): Offset = if (vertical) Offset(center.x, height * minute / 240f)
            else Offset(width * minute / 240f, center.y)
        down(point(from))
        moveTo(point(to))
        up()
    }

    private fun TouchInjectionScope.minuteTip(minute: Int): Offset {
        val angle = (minute / 60.0 - .25) * 2 * PI
        return center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (width * .345f)
    }

    @Test fun saveAnOvertimeBlockAndShowItAfterReopening() {
        val directory = Files.createTempDirectory("quiet-interval-test")
        var epoch = Instant.parse("2025-01-19T12:00:00Z").toEpochMilliseconds()
        try {
            FileJournal(directory).use { store ->
                val timer = FocusController(store, clock = { epoch }, zone = { TimeZone.UTC })
                assertTrue(timer.savePreferences(Preferences(focusMinutes = 1, sound = false)))
                runDesktopComposeUiTest(width = 320, height = 780) {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.2f)) {
                            QuietIntervalApp(timer)
                        }
                    }
                    assertFalse(timer.journal.value.preferences.showSecondHand)
                    onNodeWithTag("analog-dial", useUnmergedTree = true).assertIsDisplayed()
                    onNodeWithTag("today-overview").assertExists()
                    onNodeWithTag("settings").performClick()
                    onNodeWithContentDescription("Show second hand").performScrollTo().performClick()
                    assertTrue(timer.journal.value.preferences.showSecondHand)
                    onNodeWithTag("clock-digital").performScrollTo().performClick()
                    onNodeWithContentDescription("Today overview").performScrollTo().performClick()
                    onNodeWithTag("timer").performClick()
                    onNodeWithTag("analog-dial", useUnmergedTree = true).assertDoesNotExist()
                    onNodeWithTag("today-overview").assertDoesNotExist()
                    onNodeWithTag("toggle-details").performScrollTo().performClick()
                    onNodeWithTag("intention").performScrollTo().performTextReplacement("Check the release")
                    onNodeWithTag("start").performScrollTo().performClick()
                    runOnIdle { epoch += 67_000; timer.refresh() }
                    onNodeWithContentDescription("Overtime, +00:07").assertIsDisplayed()
                    onNodeWithTag("add-time").performClick()
                    onNodeWithContentDescription("Focus, 05:00").assertIsDisplayed()
                    onNodeWithTag("subtract-time").performClick()
                    onNodeWithContentDescription("Overtime, +00:00").assertIsDisplayed()
                    runOnIdle { epoch += 7_000; timer.refresh() }
                    val switch = onNodeWithTag("switch-phase")
                    switch.performScrollTo().assertIsDisplayed().assertTextEquals("Break")
                        .assertContentDescriptionEquals("Switch to break").performClick()
                    assertEquals(BlockKind.ShortBreak, timer.journal.value.active?.kind)
                    runOnIdle { epoch += 20_000; timer.refresh() }
                    switch.performScrollTo().assertIsDisplayed().assertTextEquals("Focus")
                        .assertContentDescriptionEquals("Switch to focus").performClick()
                    assertEquals(BlockKind.Focus, timer.journal.value.active?.kind)
                    runOnIdle { epoch += 30_000; timer.refresh() }
                    onNodeWithText("Pause").performScrollTo().assertIsDisplayed().performClick()
                    onNodeWithText("Resume", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
                            val layouts = mutableListOf<TextLayoutResult>()
                            assertTrue(read(layouts))
                            assertEquals(1, layouts.single().lineCount)
                        }
                    runOnIdle { epoch += MINUTE_MS; timer.refresh() }
                    onNodeWithText("Finish & save").performScrollTo().assertIsDisplayed().performClick()
                    assertNull(timer.journal.value.active)
                    assertEquals(30_000L, timer.journal.value.entries.last().activeMillis)
                    onNodeWithTag("start").performScrollTo().performClick()
                    runOnIdle { epoch += 25_000; timer.refresh() }
                    onNodeWithText("Discard").performScrollTo().assertIsDisplayed().performClick()
                    assertNull(timer.journal.value.active)
                    onNodeWithTag("journal").performClick()
                    onAllNodesWithText("Check the release").assertCountEquals(2)
                    onNodeWithText("+7s overtime").performScrollTo().assertIsDisplayed()
                    assertEquals(74_000L, timer.journal.value.entries.first().activeMillis)
                }
            }
            FileJournal(directory).use { reopened ->
                val restored = FocusController(reopened, clock = { epoch }, zone = { TimeZone.UTC })
                assertTrue(restored.journal.value.preferences.showSecondHand)
                runComposeUiTest {
                    setContent { QuietIntervalApp(restored) }
                    onNodeWithTag("journal").performClick()
                    onAllNodesWithText("Check the release").assertCountEquals(2)
                    onNodeWithText("3 completed phases").performScrollTo().assertIsDisplayed()
                    assertEquals(3, restored.journal.value.entries.size)
                    assertNull(restored.journal.value.active)
                }
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
