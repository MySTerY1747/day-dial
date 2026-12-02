package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Instant

class FocusControllerTest {
    private class MemoryStore(var snapshot: String? = null) : SnapshotStore {
        var failWrite = false
        var onWrite: () -> Unit = {}
        override fun read() = snapshot
        override fun write(snapshot: String) {
            check(!failWrite)
            this.snapshot = snapshot
            onWrite()
        }
    }

    private class Notices(override val schedulesWithSystem: Boolean = false) : Alerts {
        var pending: Deadline? = null
        val sent = mutableListOf<Deadline>()
        val previews = mutableListOf<Chime>()
        override fun schedule(deadline: Deadline?) { pending = deadline }
        override fun present(deadline: Deadline) { sent += deadline }
        override fun preview(chime: Chime) { previews += chime }
    }

    private class Fixture(native: Boolean = false, initialTime: String = "2025-01-19T12:00:00Z") {
        val storage = MemoryStore()
        val notices = Notices(native)
        var now = Instant.parse(initialTime).toEpochMilliseconds()
        fun launch(zone: String = "UTC") = FocusController(storage, notices, { now }, { TimeZone.of(zone) })
        fun step(milliseconds: Long) { now += milliseconds }
    }

    @Test fun presetsLoadAllStartingDurationsAndRemainIntactDuringTheCycle() {
        val f = Fixture()
        val timer = f.launch()
        val deep = FocusPreset("Deep work", 45, 10, 30)
        val admin = FocusPreset("Admin", 15, 5, 12)
        assertTrue(timer.savePreferences(Preferences(focusPresets = listOf(deep, admin))))
        assertTrue(timer.applyFocusPreset(deep.name))
        val restored = f.launch()
        val settings = restored.journal.value.preferences
        assertEquals(listOf(45, 10, 30), BlockKind.entries.map(settings::duration))

        assertTrue(restored.start(BlockKind.Focus))
        val focus = assertNotNull(restored.journal.value.active)
        assertEquals(45 * MINUTE_MS, focus.targetMillis)
        assertFalse(restored.applyFocusPreset(admin.name))
        assertTrue(restored.adjustActiveTime(add = true))
        assertEquals(50 * MINUTE_MS, restored.journal.value.active?.targetMillis)
        f.step(MINUTE_MS)
        restored.finishPhase(focus.id, startNext = true)
        val rest = assertNotNull(restored.journal.value.active)
        assertEquals(BlockKind.ShortBreak, rest.kind)
        assertEquals(10 * MINUTE_MS, rest.targetMillis)
        restored.finishPhase(rest.id)
        assertTrue(restored.start(BlockKind.LongBreak))
        assertEquals(30 * MINUTE_MS, restored.journal.value.active?.targetMillis)
        assertEquals(listOf(deep, admin), f.launch().journal.value.preferences.focusPresets)
    }

    @Test fun invalidPresetsAndFailedPresetWritesPreserveSavedSettings() {
        val f = Fixture()
        f.storage.snapshot = """{"schemaVersion":2,"preferences":{"focusMinutes":19}}"""
        val timer = f.launch()
        assertTrue(timer.journal.value.preferences.focusPresets.isEmpty())
        val deep = FocusPreset("Deep work", 45, 10, 30)
        val settings = timer.journal.value.preferences.copy(focusPresets = listOf(deep))
        assertTrue(timer.savePreferences(settings))
        assertFalse(timer.savePreferences(settings.copy(focusPresets = listOf(deep, deep.copy(name = "DEEP WORK")))))
        assertFalse(timer.savePreferences(settings.copy(focusPresets = listOf(deep.copy(name = " ")))))
        assertFalse(timer.savePreferences(settings.copy(focusPresets = listOf(deep.copy(shortMinutes = 0)))))
        assertFalse(timer.applyFocusPreset("Removed preset"))
        f.storage.failWrite = true
        assertFalse(timer.applyFocusPreset(deep.name))
        assertEquals(settings, timer.journal.value.preferences)
        assertEquals(settings, f.launch().journal.value.preferences)
    }

    @Test fun pauseAndRelaunchDoNotCountPausedTime() {
        val f = Fixture()
        val timer = f.launch()
        assertTrue(timer.start(BlockKind.Focus, 1, "Read"))
        f.step(15_000)
        timer.togglePause()
        assertNull(f.notices.pending)
        f.step(300_000)
        val restored = f.launch()
        val active = assertNotNull(restored.journal.value.active)
        assertEquals("Paused", active.face(f.now).label)
        assertEquals(15_000, active.elapsed(f.now))
        restored.togglePause()
        f.step(50_000)
        restored.refresh()
        assertEquals("+00:05", restored.journal.value.active?.face(f.now)?.time)
        val entry = assertNotNull(restored.finishPhase(active.id))
        assertEquals(65_000, entry.activeMillis)
        assertEquals(5_000, entry.overtimeMillis)
    }

    @Test fun targetExpiryAlertsOnceAndRecoversSilently() {
        val f = Fixture()
        val timer = f.launch()
        timer.start(BlockKind.Focus, 1)
        f.step(60_000)
        timer.refresh()
        timer.refresh()
        assertEquals(1, f.notices.sent.size)
        val restored = f.launch()
        assertEquals("Overtime", restored.journal.value.active?.face(f.now)?.label)
        restored.refresh()
        assertEquals(1, f.notices.sent.size)

        restored.cancelPhase(restored.journal.value.active!!.id)
        restored.start(BlockKind.ShortBreak, 1)
        f.step(70_000)
        assertEquals("+00:10", f.launch().journal.value.active?.face(f.now)?.time)
        assertEquals(1, f.notices.sent.size)
    }

    @Test fun aNewDeadlineThatPassesDuringASaveStillReachesTheSystem() {
        val f = Fixture(native = true)
        val timer = f.launch()
        assertTrue(timer.start(BlockKind.Focus, 25))
        val newTime = f.now + 20 * MINUTE_MS
        f.step(20 * MINUTE_MS - 100)
        f.storage.onWrite = { f.step(200) }
        assertTrue(timer.adjustActiveTime(add = false))
        f.storage.onWrite = {}
        val deadline = assertNotNull(f.notices.pending)
        assertEquals(newTime, deadline.atMillis)
        repeat(2) { timer.systemDeadline(deadline.blockId, newTime) }
        assertEquals(listOf(deadline), f.notices.sent)
    }

    @Test fun rearmingSystemAlertsRetriesOnlyFutureDeadlines() {
        val f = Fixture(native = true)
        val timer = f.launch()
        assertTrue(timer.start(BlockKind.Focus, 1))
        val deadline = assertNotNull(f.notices.pending)
        f.notices.pending = null
        timer.rearmFutureAlert()
        assertEquals(deadline, f.notices.pending)

        f.notices.pending = null
        f.step(MINUTE_MS)
        timer.rearmFutureAlert()
        assertNull(f.notices.pending)
        assertTrue(f.notices.sent.isEmpty())
    }

    @Test fun naturalBreakExpiryStillPostsAnAlertWhenItsSoundIsMuted() {
        val f = Fixture()
        val timer = f.launch()
        assertTrue(timer.savePreferences(Preferences(sound = false)))
        assertTrue(timer.start(BlockKind.ShortBreak, 1))
        f.step(MINUTE_MS)
        repeat(2) { timer.refresh() }
        assertNull(f.notices.sent.single().chime)
        assertEquals(BlockKind.ShortBreak, f.notices.sent.single().kind)
    }

    @Test fun chimeChangesUpdateThePendingDeadlineAndUseTheRightPhase() {
        val f = Fixture(native = true)
        val timer = f.launch()
        assertTrue(timer.start(BlockKind.Focus, 1))
        val original = assertNotNull(f.notices.pending)
        val focus = Chime(ChimeTone.TwoNotes, 40)
        val rest = Chime(ChimeTone.Pulse, 20)
        assertTrue(timer.savePreferences(timer.journal.value.preferences.copy(focusChime = focus, breakChime = rest)))
        val updated = assertNotNull(f.notices.pending)
        assertEquals(original.copy(chime = focus), updated)
        f.step(MINUTE_MS)
        repeat(2) { timer.systemDeadline(updated.blockId, updated.atMillis) }
        assertEquals(listOf(updated), f.notices.sent)
        timer.finishPhase(updated.blockId)

        val restored = f.launch()
        assertEquals(focus, restored.journal.value.preferences.focusChime)
        assertEquals(rest, restored.journal.value.preferences.breakChime)
        for (kind in listOf(BlockKind.ShortBreak, BlockKind.LongBreak)) {
            assertTrue(restored.start(kind, 1))
            val deadline = assertNotNull(f.notices.pending)
            assertEquals(rest, deadline.chime)
            f.step(MINUTE_MS)
            restored.systemDeadline(deadline.blockId, deadline.atMillis)
            assertEquals(deadline, f.notices.sent.last())
            restored.finishPhase(deadline.blockId)
        }
        assertEquals(3, f.notices.sent.size)
    }

    @Test fun previewDoesNotChangeTheTimerAndStoredMuteStillApplies() {
        val f = Fixture()
        f.storage.snapshot = """{"schemaVersion":2,"preferences":{"sound":false}}"""
        val timer = f.launch()
        val pulse = Chime(ChimeTone.Pulse, 30)
        val before = f.storage.snapshot
        timer.previewChime(pulse)
        timer.previewChime(pulse.copy(volume = 0))
        assertEquals(listOf(pulse), f.notices.previews)
        assertEquals(before, f.storage.snapshot)
        assertNull(f.notices.pending)
        assertTrue(timer.start(BlockKind.Focus, 1))
        assertNull(assertNotNull(f.notices.pending).chime)
        val settings = timer.journal.value.preferences
        assertFalse(timer.savePreferences(settings.copy(focusChime = pulse.copy(volume = 101))))
        assertEquals(settings, timer.journal.value.preferences)
        assertTrue(timer.savePreferences(settings.copy(sound = true, focusChime = pulse.copy(volume = 0))))
        f.step(MINUTE_MS)
        timer.refresh()
        assertNull(f.notices.sent.single().chime)
    }

    @Test fun reschedulingPreservesPausesAndRejectsConflictsBeforeWriting() {
        val f = Fixture(initialTime = "2025-01-20T00:00:00Z")
        val timer = f.launch()
        val start = f.now
        val minute = MINUTE_MS
        timer.start(BlockKind.Focus, 20, "Read")
        f.step(10 * minute)
        timer.togglePause()
        f.step(5 * minute)
        timer.togglePause()
        f.step(15 * minute)
        val focus = assertNotNull(timer.finishPhase(timer.journal.value.active!!.id, startNext = true))
        f.step(5 * minute)
        timer.finishPhase(timer.journal.value.active!!.id)
        val moved = TimeSpan(start - 15 * minute, start + 15 * minute)
        assertTrue(timer.updateEntry(focus.id, focus.intention, null, "Kept", moved))
        val saved = f.launch().journal.value.entries.first()
        assertEquals("2025-01-19", saved.startedDay)
        assertEquals(25 * minute, saved.activeMillis)
        assertEquals(5 * minute, saved.overtimeMillis)
        assertEquals(listOf(TimeSpan(moved.from, start - 5 * minute), TimeSpan(start, moved.until)), saved.spans)
        assertEquals("Kept", saved.note)

        val before = f.storage.snapshot
        assertFalse(timer.updateEntry(focus.id, "", null, "", TimeSpan(start + 10 * minute, start + 32 * minute)))
        assertFalse(timer.updateEntry(focus.id, "", null, "", TimeSpan(start, start)))
        assertFalse(timer.updateEntry(focus.id, "", null, "", TimeSpan(start, f.now + minute)))
        assertEquals(before, f.storage.snapshot)
        assertTrue(timer.updateEntry(focus.id, focus.intention, null, "Kept", TimeSpan(moved.from + 2 * minute, moved.until)))
        assertEquals(23 * minute, timer.journal.value.entries.first().activeMillis)
    }

    @Test fun savedSegmentsStillPreventOverlapsAfterTheClockMovesBack() {
        val f = Fixture()
        val timer = f.launch()
        val start = f.now
        assertTrue(timer.start(BlockKind.Focus))
        f.step(10 * MINUTE_MS)
        timer.togglePause()
        f.step(-5 * MINUTE_MS)
        timer.togglePause()
        f.step(MINUTE_MS)
        val entry = assertNotNull(timer.finishPhase(assertNotNull(timer.journal.value.active).id))
        assertEquals(start + 6 * MINUTE_MS, entry.endedAt)
        f.step(9 * MINUTE_MS)
        val pastSegment = TimeSpan(start + 7 * MINUTE_MS, start + 9 * MINUTE_MS)
        assertFalse(f.launch().addFocusEntry(pastSegment, "", null, ""))
    }

    @Test fun manualFocusAddsValidatedHistoryWithoutStartingTheTimer() {
        val f = Fixture()
        val timer = f.launch()
        val minute = MINUTE_MS
        val window = TimeSpan(f.now - 60 * minute, f.now - 20 * minute)
        assertTrue(timer.addFocusEntry(window, "  Review  ", null, "By hand"))
        assertFalse(timer.addFocusEntry(window, "Duplicate", null, ""))
        assertFalse(timer.addFocusEntry(TimeSpan(f.now, f.now + minute), "Future", null, ""))
        val journal = f.launch().journal.value
        assertNull(journal.active)
        assertEquals("", journal.focusSetup().intention)
        val entry = journal.entries.single()
        assertEquals("Review", entry.intention)
        assertEquals("By hand", entry.note)
        assertEquals(40 * minute, entry.activeMillis)
        assertEquals(listOf(window), entry.spans)
        assertTrue(timer.start(BlockKind.ShortBreak))
        f.step(10 * minute)
        assertFalse(timer.addFocusEntry(TimeSpan(f.now - 5 * minute, f.now), "Overlap", null, ""))
    }

    @Test fun earlyFinishStopsAndSavesNoteExactlyOnceAfterWriteFailure() {
        val f = Fixture(native = true)
        val timer = f.launch()
        timer.start(BlockKind.Focus, 25, "  Write tests  ")
        timer.saveDraft("Check recovery")
        val reopened = f.launch()
        val block = assertNotNull(reopened.journal.value.active)
        assertEquals("Check recovery", block.note)
        val deadline = assertNotNull(f.notices.pending)
        f.step(20_000)
        f.storage.failWrite = true
        assertNull(reopened.finishPhase(block.id))
        assertEquals(block.id, reopened.journal.value.active?.id)
        assertTrue(reopened.journal.value.entries.isEmpty())
        assertNotNull(reopened.problem.value)
        assertEquals(deadline, f.notices.pending)
        f.storage.failWrite = false
        val entry = assertNotNull(reopened.finishPhase(block.id))
        assertEquals("Write tests", entry.intention)
        assertEquals("Check recovery", entry.note)
        assertEquals(20_000, entry.activeMillis)
        assertEquals(0, entry.overtimeMillis)
        assertEquals(entry, reopened.finishPhase(block.id, startNext = true))
        assertNull(f.notices.pending)
        val saved = f.launch().journal.value
        assertNull(saved.active)
        assertEquals(listOf(entry), saved.entries)
        assertNull(reopened.problem.value)
    }

    @Test fun changingDurationReplacesDeadlineAndRejectsStaleSystemAlerts() {
        val f = Fixture(native = true)
        val timer = f.launch()
        timer.start(BlockKind.Focus, 1)
        val first = assertNotNull(f.notices.pending)
        f.step(10_000)
        assertTrue(timer.adjustActiveTime(add = true))
        val second = assertNotNull(f.notices.pending)
        assertEquals(first.atMillis + 5 * MINUTE_MS, second.atMillis)
        f.step(50_000)
        timer.systemDeadline(first.blockId, first.atMillis)
        assertTrue(f.notices.sent.isEmpty())
        f.step(5 * MINUTE_MS)
        timer.refresh(foregroundAlert = true)
        timer.systemDeadline(second.blockId, second.atMillis)
        assertEquals(listOf(second), f.notices.sent)
    }

    @Test fun crossingZeroManuallyIsSilentForFocusAndBreaks() {
        for (kind in BlockKind.entries) {
            val f = Fixture(native = true)
            val timer = f.launch()
            assertTrue(timer.start(kind, 20))
            val original = assertNotNull(f.notices.pending)
            f.step(18 * MINUTE_MS)
            assertTrue(timer.adjustActiveTime(add = false))
            assertEquals("+03:00", timer.journal.value.active?.face(f.now)?.time)
            assertNull(f.notices.pending)
            f.step(2 * MINUTE_MS)
            timer.systemDeadline(original.blockId, original.atMillis)
            timer.refresh(foregroundAlert = true)
            timer.togglePause()
            assertEquals("Paused in overtime", timer.journal.value.active?.face(f.now)?.label)
            timer.togglePause()
            timer.refresh(foregroundAlert = true)
            assertTrue(f.notices.sent.isEmpty())
        }
    }

    @Test fun extendingDeepOvertimeGivesFiveFreshMinutesEvenWhilePaused() {
        for (kind in BlockKind.entries) {
            val f = Fixture()
            val timer = f.launch()
            timer.start(kind, 20)
            f.step(32 * MINUTE_MS + 347)
            assertEquals("+12:00", timer.journal.value.active?.face(f.now)?.time)
            timer.togglePause()
            assertTrue(timer.adjustActiveTime(add = true))
            assertNull(f.notices.pending)
            f.step(30 * MINUTE_MS)
            assertEquals("05:00", timer.journal.value.active?.face(f.now)?.time)
            timer.togglePause()
            assertEquals(f.now + 5 * MINUTE_MS, f.notices.pending?.atMillis)
            f.step(5 * MINUTE_MS)
            timer.refresh()
            timer.refresh()
            assertEquals(1, f.notices.sent.size)
        }
    }

    @Test fun shorteningAOneMinuteBlockClampsAtZeroAndKeepsItAdjustable() {
        val f = Fixture()
        val timer = f.launch()
        timer.start(BlockKind.Focus, 1)
        assertTrue(timer.adjustActiveTime(add = false))
        val block = assertNotNull(timer.journal.value.active)
        assertEquals(0, block.targetMillis)
        assertEquals(1f, block.face(f.now).progress)
        assertEquals("+00:00", block.face(f.now).time)
        assertTrue(timer.adjustActiveTime(add = true))
        assertEquals("05:00", timer.journal.value.active?.face(f.now)?.time)
    }

    @Test fun switchingAlternatesPhasesAndDiscardSkipsTheActiveBlock() {
        val f = Fixture()
        var timer = f.launch()
        timer.start(BlockKind.Focus, 19, "Read")
        val cancelled = assertNotNull(timer.journal.value.active)
        timer.cancelPhase(cancelled.id)
        assertNull(timer.journal.value.active)

        timer.start(BlockKind.Focus)
        repeat(4) {
            val focus = assertNotNull(timer.journal.value.active)
            assertEquals(BlockKind.Focus, focus.kind)
            assertEquals("Read", focus.intention)
            assertEquals(19 * MINUTE_MS, focus.targetMillis)
            f.step(5_000)
            timer.adjustActiveTime(add = true)
            timer.finishPhase(focus.id, startNext = true)
            timer.finishPhase(focus.id)
            val rest = assertNotNull(timer.journal.value.active)
            assertEquals(if (it == 3) BlockKind.LongBreak else BlockKind.ShortBreak, rest.kind)
            assertEquals(it + 1, timer.journal.value.entries.count { entry -> entry.kind == BlockKind.Focus })
            timer = f.launch()
            assertEquals(rest.id, timer.journal.value.active?.id)
            assertNotNull(timer.finishPhase(rest.id, startNext = true))
        }
        val focus = assertNotNull(timer.journal.value.active)
        assertEquals(BlockKind.ShortBreak, focus.nextPhase())
        timer.cancelPhase(focus.id)
        assertNull(timer.journal.value.active)
        assertNull(f.notices.pending)
        assertEquals(8, timer.journal.value.entries.size)
    }

    @Test fun stoppingTheTimerResetsTheBreakCycle() {
        for (discard in listOf(false, true)) {
            val f = Fixture()
            val timer = f.launch()
            assertTrue(timer.start(BlockKind.Focus))
            repeat(3) { index ->
                f.step(MINUTE_MS)
                assertNotNull(timer.finishPhase(assertNotNull(timer.journal.value.active).id, startNext = true))
                assertEquals(BlockKind.ShortBreak, timer.journal.value.active?.kind)
                if (index < 2) {
                    f.step(MINUTE_MS)
                    assertNotNull(timer.finishPhase(assertNotNull(timer.journal.value.active).id, startNext = true))
                }
            }
            f.step(MINUTE_MS)
            val rest = assertNotNull(timer.journal.value.active)
            if (discard) timer.cancelPhase(rest.id) else assertNotNull(timer.finishPhase(rest.id))
            assertNull(timer.journal.value.active)

            // Cover both a fresh start on the same day and one on the next day.
            if (!discard) f.step(24 * 60 * MINUTE_MS)
            val reopened = f.launch()
            assertTrue(reopened.start(BlockKind.Focus))
            f.step(MINUTE_MS)
            assertNotNull(reopened.finishPhase(assertNotNull(reopened.journal.value.active).id, startNext = true))
            assertEquals(BlockKind.ShortBreak, reopened.journal.value.active?.kind)
        }
    }

    @Test fun switchingFromAnOvernightBreakStartsAFreshCycleAtLocalMidnight() {
        val f = Fixture(initialTime = "2025-01-19T07:50:00Z")
        val timer = f.launch(zone = "America/Los_Angeles")
        assertTrue(timer.start(BlockKind.Focus))
        repeat(5) {
            f.step(MINUTE_MS)
            assertNotNull(timer.finishPhase(assertNotNull(timer.journal.value.active).id, startNext = true))
        }
        val rest = assertNotNull(timer.journal.value.active)
        assertEquals(BlockKind.ShortBreak, rest.kind)
        assertEquals("2025-01-18", rest.startedDay)
        f.step(5 * MINUTE_MS)

        assertNotNull(timer.finishPhase(rest.id, startNext = true))
        val focus = assertNotNull(timer.journal.value.active)
        assertEquals("2025-01-19", focus.startedDay)
        f.step(MINUTE_MS)
        assertNotNull(timer.finishPhase(focus.id, startNext = true))
        assertEquals(BlockKind.ShortBreak, timer.journal.value.active?.kind)
    }

    @Test fun preUpgradeJournalKeepsTimingPreferencesAndCanStartWithLastIntention() {
        val saved = """{
          "schemaVersion":1,
          "preferences":{"focusMinutes":19,"shortMinutes":7,"longMinutes":22,"breathe":true,"sound":false},
          "suggestedBreak":"ShortBreak",
          "completedFocusBlocks":3,
          "entries":[
            {"id":"legacy","startedAt":1000,"startedDay":"1970-01-01","endedAt":17000,"focusedMillis":16000,
             "overtimeMillis":0,"intention":"Write by hand","categoryId":null,"note":"Keep me"}
          ]
        }"""
        val timer = FocusController(MemoryStore(saved))
        assertTrue(timer.ready.value)
        assertEquals("Keep me", timer.journal.value.entries.single().note)
        assertTrue(timer.start(BlockKind.Focus))
        assertEquals("Write by hand", timer.journal.value.active?.intention)
        assertEquals(19 * MINUTE_MS, timer.journal.value.active?.targetMillis)
        assertFalse(timer.journal.value.preferences.sound)
        assertEquals(BlockKind.ShortBreak, timer.journal.value.active?.nextPhase())
    }

    @Test fun analyticsUseLocalStartDateAndChangeAfterEditsAndDeletion() {
        val f = Fixture(initialTime = "2025-01-20T00:59:50Z")
        val timer = f.launch("America/New_York")
        assertTrue(timer.saveCategory(null, "Study"))
        val category = timer.journal.value.categories.single()
        timer.start(BlockKind.Focus, 1, "Read", category.id)
        f.step(65_000)
        val entry = assertNotNull(timer.finishPhase(timer.journal.value.active!!.id))
        val zone = TimeZone.of("America/New_York")
        val sunday = LocalDate(2025, 1, 19)
        val monday = LocalDate(2025, 1, 20)
        assertEquals("2025-01-19", entry.startedDay)
        assertEquals(65_000, timer.journal.value.report(sunday, Period.Day, category.id, zone).focusMillis)
        assertEquals(0, timer.journal.value.report(monday, Period.Week, zone = zone).focusMillis)
        assertEquals(65_000, timer.journal.value.report(monday, Period.Month, zone = zone).focusMillis)

        assertTrue(timer.setArchived(category.id, true))
        assertEquals("Study", f.launch().journal.value.categoryName(category.id))
        assertTrue(timer.updateEntry(entry.id, "Read notes", null, "Done"))
        assertEquals(0, timer.journal.value.report(sunday, Period.Day, category.id, zone).focusMillis)
        assertTrue(timer.deleteEntry(entry.id))
        assertEquals(0, timer.journal.value.report(sunday, Period.Day, zone = zone).focusMillis)
    }

    @Test fun unreadableOrFutureJournalIsPreserved() {
        val store = MemoryStore("""{"schemaVersion":3}""")
        val timer = FocusController(store)
        assertFalse(timer.ready.value)
        assertFalse(timer.start(BlockKind.Focus, 1))
        assertEquals("""{"schemaVersion":3}""", store.snapshot)
        store.snapshot = null
        timer.load()
        assertTrue(timer.ready.value)
    }

    @Test fun unrelatedJsonAndInvalidPreferencesNeverOpenAsAnEditableJournal() {
        for (text in listOf("{}", encodeBackup(Journal()), """{"schemaVersion":2,"preferences":{"focusMinutes":0}}""")) {
            val store = MemoryStore(text)
            val timer = FocusController(store)
            assertFalse(timer.ready.value)
            assertFalse(timer.start(BlockKind.Focus))
            assertEquals(text, store.snapshot)
        }
        assertTrue(FocusController(MemoryStore("""{"schemaVersion":1}""")).ready.value)
    }
}
