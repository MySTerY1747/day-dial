package org.quietinterval.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.quietinterval.BackupFiles
import org.quietinterval.MAX_BACKUP_BYTES
import org.quietinterval.backupText
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path

internal class DesktopBackupFiles(private val parent: Frame, private val store: FileJournal) : BackupFiles {
    override suspend fun save(name: String, text: String): Boolean {
        val path = pick(FileDialog.SAVE, "Export backup", name) ?: return false
        withContext(Dispatchers.IO) {
            check(!store.isStorageFile(path))
            writeAtomically(path, text)
        }
        return true
    }

    override suspend fun open(): String? {
        val path = pick(FileDialog.LOAD, "Restore backup") ?: return null
        return withContext(Dispatchers.IO) {
            Files.newInputStream(path).use { it.readNBytes(MAX_BACKUP_BYTES + 1).backupText() }
        }
    }

    private fun pick(mode: Int, title: String, name: String? = null): Path? {
        val dialog = FileDialog(parent, title, mode)
        try {
            if (name != null) dialog.file = name
            dialog.isVisible = true
            return dialog.file?.let { Path.of(dialog.directory, it).toAbsolutePath() }
        } finally {
            dialog.dispose()
        }
    }
}
