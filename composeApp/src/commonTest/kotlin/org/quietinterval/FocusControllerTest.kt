package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Instant

class FocusControllerTest {
    private class MemoryStore(var snapshot: String? = null) : SnapshotStore {
        var failWrite = false
        override fun read() = snapshot
        override fun write(snapshot: String) {
            check(!failWrite)
            this.snapshot = snapshot
        }
    }

    private class Notices(override val schedulesWithSystem: Boolean = false) : Alerts {
        var pending: Deadline? = null
        val sent = mutableListOf<Deadline>()
        override fun schedule(deadline: Deadline?) { pending = deadline }
        override fun present(deadline: Deadline) { sent += deadline }
    }

    private class Fixture(native: Boolean = false, initialTime: String = "2025-01-19T12:00:00Z") {
        val storage = MemoryStore()
        val notices = Notices(native)
        var now = Instant.parse(initialTime).toEpochMilliseconds()
        fun launch(zone: String = "UTC") = FocusController(storage, notices, { now }, { TimeZone.of(zone) })
        fun step(milliseconds: Long) { now += milliseconds }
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
        val entry = assertNotNull(restored.finish(active.id))
        assertEquals(65_000, entry.focusedMillis)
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

        restored.discard(restored.journal.value.active!!.id)
        restored.start(BlockKind.ShortBreak, 1)
        f.step(70_000)
        assertEquals("Break complete", f.launch().journal.value.active?.face(f.now)?.label)
        assertEquals(1, f.notices.sent.size)
    }

    @Test fun earlyFinishPersistsNotesAndIsIdempotentAfterWriteFailure() {
        val f = Fixture()
        val timer = f.launch()
        timer.start(BlockKind.Focus, 25, "  Write tests  ")
        timer.saveDraft("Check recovery")
        val reopened = f.launch()
        val block = assertNotNull(reopened.journal.value.active)
        assertEquals("Check recovery", block.note)
        f.step(20_000)
        f.storage.failWrite = true
        assertNull(reopened.finish(block.id))
        assertEquals(block.id, reopened.journal.value.active?.id)
        assertTrue(reopened.journal.value.entries.isEmpty())
        assertNotNull(reopened.problem.value)
        f.storage.failWrite = false
        val entry = assertNotNull(reopened.finish(block.id))
        assertEquals("Write tests", entry.intention)
        assertEquals(20_000, entry.focusedMillis)
        assertEquals(0, entry.overtimeMillis)
        assertEquals(entry, reopened.finish(block.id))
        assertEquals(listOf(entry), f.launch().journal.value.entries)
        assertNull(reopened.problem.value)
    }

    @Test fun changingDurationReplacesDeadlineAndRejectsStaleSystemAlerts() {
        val f = Fixture(native = true)
        val timer = f.launch()
        timer.start(BlockKind.Focus, 1)
        val first = assertNotNull(f.notices.pending)
        f.step(10_000)
        assertFalse(timer.changeTarget(0))
        assertTrue(timer.changeTarget(2))
        val second = assertNotNull(f.notices.pending)
        assertEquals(first.atMillis + MINUTE_MS, second.atMillis)
        f.step(50_000)
        timer.systemDeadline(first.blockId, first.atMillis)
        assertTrue(f.notices.sent.isEmpty())
        f.step(60_000)
        timer.refresh(foregroundAlert = true)
        timer.systemDeadline(second.blockId, second.atMillis)
        assertEquals(listOf(second), f.notices.sent)
    }

    @Test fun shorteningAnActiveTimerAcrossZeroAlertsOnce() {
        val f = Fixture(native = true)
        val timer = f.launch()
        timer.start(BlockKind.Focus, 25)
        f.step(90_000)
        assertTrue(timer.changeTarget(1))
        assertEquals("+00:30", timer.journal.value.active?.face(f.now)?.time)
        assertEquals(1, f.notices.sent.size)
        f.step(1_000)
        timer.togglePause()
        timer.togglePause()
        assertEquals(1, f.notices.sent.size)
    }

    @Test fun breaksAndDiscardsNeverCountAndFourthSavedBlockSuggestsLongBreak() {
        val f = Fixture()
        val timer = f.launch()
        timer.start(BlockKind.LongBreak, 1)
        f.step(60_000)
        timer.refresh()
        val rest = assertNotNull(timer.journal.value.active)
        assertEquals("Break complete", rest.face(f.now).label)
        assertNull(timer.finish(rest.id))
        timer.discard(rest.id)
        timer.start(BlockKind.Focus, 1)
        timer.discard(timer.journal.value.active!!.id)
        assertEquals(0, timer.journal.value.completedFocusBlocks)
        repeat(4) {
            timer.start(BlockKind.Focus, 1)
            f.step(5_000)
            timer.finish(timer.journal.value.active!!.id)
            assertEquals(
                if (it == 3) BlockKind.LongBreak else BlockKind.ShortBreak,
                timer.journal.value.suggestedBreak,
            )
        }
        assertEquals(4, timer.journal.value.entries.size)
        timer.dismissBreak()
        assertNull(timer.journal.value.suggestedBreak)
    }

    @Test fun analyticsUseLocalStartDateAndChangeAfterEditsAndDeletion() {
        val f = Fixture(initialTime = "2025-01-20T00:59:50Z")
        val timer = f.launch("America/New_York")
        assertTrue(timer.saveCategory(null, "Study"))
        val category = timer.journal.value.categories.single()
        timer.start(BlockKind.Focus, 1, "Read", category.id)
        f.step(65_000)
        val entry = assertNotNull(timer.finish(timer.journal.value.active!!.id))
        val sunday = LocalDate(2025, 1, 19)
        val monday = LocalDate(2025, 1, 20)
        assertEquals("2025-01-19", entry.startedDay)
        assertEquals(65_000, timer.journal.value.report(sunday, Period.Day, category.id).totalMillis)
        assertEquals(0, timer.journal.value.report(monday, Period.Week).totalMillis)
        assertEquals(65_000, timer.journal.value.report(monday, Period.Month).totalMillis)

        assertTrue(timer.setArchived(category.id, true))
        assertEquals("Study", f.launch().journal.value.categoryName(category.id))
        assertTrue(timer.updateEntry(entry.id, "Read notes", null, "Done"))
        assertEquals(0, timer.journal.value.report(sunday, Period.Day, category.id).totalMillis)
        assertTrue(timer.deleteEntry(entry.id))
        assertEquals(0, timer.journal.value.report(sunday, Period.Day).totalMillis)
    }

    @Test fun unreadableOrFutureJournalIsPreserved() {
        val store = MemoryStore("""{"schemaVersion":2}""")
        val timer = FocusController(store)
        assertFalse(timer.ready.value)
        assertFalse(timer.start(BlockKind.Focus, 1))
        assertEquals("""{"schemaVersion":2}""", store.snapshot)
        store.snapshot = null
        timer.load()
        assertTrue(timer.ready.value)
    }
}
