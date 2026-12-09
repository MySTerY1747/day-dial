package org.quietinterval

import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Instant

class JournalBackupTest {
    private val now = Instant.parse("2025-04-10T12:00:00Z").toEpochMilliseconds()
    private val category = Category("project", "Project", archived = true)
    private val focus = Entry(
        "old-focus", now - 60_000, "2025-04-10", now - 35_000,
        20_000, 2_000, "Read", category.id, "A note with café and ☕",
    )
    private val rest = Entry(
        "break", now - 30_000, "2025-04-10", now - 15_000,
        10_000, 0, "", null, "", BlockKind.ShortBreak,
        listOf(TimeSpan(now - 30_000, now - 25_000), TimeSpan(now - 20_000, now - 15_000)),
    )
    private val saved = Journal(
        entries = listOf(focus, rest), categories = listOf(category),
        lastFocus = FocusSetup("Write"),
        preferences = Preferences(
            clockStyle = ClockStyle.Digital, focusPresets = listOf(FocusPreset("Long work", 45, 10, 25)),
            breakChime = Chime(ChimeTone.TwoNotes, 37),
        ),
    )

    private class Store(var text: String? = null) : SnapshotStore {
        var fail = false
        override fun read(): String? = text
        override fun write(snapshot: String) {
            check(!fail)
            text = snapshot
        }
    }

    private class Notices : Alerts {
        var pending: Deadline? = null
        override fun schedule(deadline: Deadline?) { pending = deadline }
    }

    private fun launch(store: Store, alerts: Alerts = SilentAlerts) =
        FocusController(store, alerts, clock = { now }, zone = { TimeZone.UTC })

    @Test fun backupRoundTripsSavedDataAndStopsTheDestinationTimer() {
        val source = launch(Store(encodeJournal(saved.copy(schemaVersion = 1))))
        assertTrue(source.start(BlockKind.Focus))
        assertTrue(source.saveDraft("Unfinished draft"))
        val backup = decodeBackup(source.exportBackup())
        assertEquals(saved, backup)
        assertEquals("Unfinished draft", source.journal.value.active?.note)

        val destinationStore = Store()
        val notices = Notices()
        val destination = launch(destinationStore, notices)
        assertTrue(destination.start(BlockKind.LongBreak))
        assertNotNull(notices.pending)
        assertTrue(destination.restoreBackup(backup))
        assertNull(notices.pending)
        assertEquals(saved, destination.journal.value)
        assertEquals(saved, launch(destinationStore).journal.value)
    }

    @Test fun failedRestoreKeepsTheSavedJournalAndItsDeadline() {
        val store = Store()
        val notices = Notices()
        val timer = launch(store, notices)
        assertTrue(timer.start(BlockKind.Focus))
        val prior = timer.journal.value
        val priorText = store.text
        val priorDeadline = assertNotNull(notices.pending)
        store.fail = true

        assertFalse(timer.restoreBackup(decodeBackup(encodeBackup(saved))))
        assertEquals(prior, timer.journal.value)
        assertEquals(priorText, store.text)
        assertEquals(priorDeadline, notices.pending)
    }

    @Test fun aBackupCanRecoverAnUnreadableJournal() {
        val store = Store("partial local JSON")
        val timer = launch(store)
        assertFalse(timer.ready.value)
        assertFails { timer.exportBackup() }
        store.fail = true
        val backup = decodeBackup(encodeBackup(Journal()))
        assertFalse(timer.restoreBackup(backup))
        assertFalse(timer.ready.value)
        assertEquals("partial local JSON", store.text)

        store.fail = false
        assertTrue(timer.restoreBackup(backup))
        assertTrue(timer.ready.value)
        assertNull(timer.problem.value)
        assertEquals(Journal(), decodeJournal(store.text))
    }

    @Test fun rejectsUnrelatedIncompleteOrIncompatibleBackups() {
        val backups = listOf(
            "{}",
            encodeJournal(saved),
            """{"format":"day-dial-backup","journal":{"schemaVersion":2}}""",
            encodeBackup(saved).dropLast(1),
            encodeBackup(saved.copy(schemaVersion = 3)),
            encodeBackup(saved.copy(preferences = Preferences(focusMinutes = 0))),
            encodeBackup(saved.copy(entries = listOf(focus, focus))),
            encodeBackup(saved.copy(entries = listOf(rest.copy(activeMillis = 20_000)))),
        )
        for (text in backups) assertFails { decodeBackup(text) }
    }

    @Test fun byteLimitAndUtf8DecodingAreChecked() {
        JsonFileKind.Backup.checkSize(JsonFileKind.Backup.maxBytes.toLong())
        assertFailsWith<JsonFileTooLarge> { JsonFileKind.Backup.checkSize(JsonFileKind.Backup.maxBytes.toLong() + 1) }
        assertFails { byteArrayOf(0xc3.toByte()).jsonText(JsonFileKind.Backup) }
    }

    @Test fun oversizedFocusRangesAreRejectedBeforeCalendarExpansion() {
        val from = Instant.parse("1900-01-01T00:00:00Z").toEpochMilliseconds()
        val span = TimeSpan(from, now - 1)
        val oversized = focus.copy(
            startedAt = from, startedDay = "1900-01-01", endedAt = span.until,
            activeMillis = span.millis, spans = listOf(span),
        )
        val journal = Journal(entries = listOf(oversized))
        assertFails { decodeJournal(encodeJournal(journal)) }
        assertFails { decodeBackup(encodeBackup(journal)) }
        assertFalse(launch(Store()).addFocusEntry(span, "", null, ""))
        assertTrue(journal.entries.focusByDay(TimeZone.UTC).isEmpty())
    }
}
