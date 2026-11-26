package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

internal const val MAX_BACKUP_BYTES = 64 * 1024 * 1024
private const val BACKUP_FORMAT = "day-dial-backup"
private val requiredJournalFields = setOf("schemaVersion", "entries", "categories", "preferences")

@Serializable
private data class Backup<T>(val format: String, val journal: T)

internal class BackupTooLarge : Exception()

internal fun checkBackupSize(bytes: Long) {
    if (bytes > MAX_BACKUP_BYTES) throw BackupTooLarge()
}

internal fun ByteArray.backupText(): String {
    checkBackupSize(size.toLong())
    return decodeToString(throwOnInvalidSequence = true)
}

internal fun encodeBackup(journal: Journal): String =
    journalJson.encodeToString(Backup(BACKUP_FORMAT, journal.copy(active = null))).also {
        checkBackupSize(it.encodeToByteArray().size.toLong())
    }

internal fun decodeBackup(text: String): Journal {
    val backup = journalJson.decodeFromString<Backup<JsonObject>>(text.removePrefix("\uFEFF"))
    require(backup.format == BACKUP_FORMAT && backup.journal.keys.containsAll(requiredJournalFields))
    val journal = journalJson.decodeFromJsonElement<Journal>(backup.journal).currentSchema()
    require(journal.active == null && journal.completedFocusBlocks >= 0 && journal.preferences.isValid)
    require(journal.categories.all { it.id.isNotBlank() && it.name.isNotBlank() })
    require(journal.categories.distinctBy { it.id }.size == journal.categories.size)
    require(journal.entries.distinctBy { it.id }.size == journal.entries.size)
    journal.entries.forEach { entry ->
        require(entry.id.isNotBlank() && entry.startedAt <= entry.endedAt)
        require(entry.activeMillis >= 0 && entry.overtimeMillis in 0..entry.activeMillis)
        LocalDate.parse(entry.startedDay)
        // Legacy records can have totals without segment timestamps.
        entry.spans?.let { spans ->
            var remaining = entry.activeMillis
            for (span in spans) {
                require(span.until > span.from && span.millis in 1..remaining)
                remaining -= span.millis
            }
            require(remaining == 0L)
        }
    }
    return journal
}
