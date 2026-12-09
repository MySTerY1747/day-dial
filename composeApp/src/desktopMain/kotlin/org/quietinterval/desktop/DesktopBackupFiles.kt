package org.quietinterval.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.quietinterval.BackupFiles
import org.quietinterval.JsonFileKind
import org.quietinterval.jsonText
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

    override suspend fun open(kind: JsonFileKind): String? {
        val path = pick(FileDialog.LOAD, kind.title) ?: return null
        return withContext(Dispatchers.IO) {
            Files.newInputStream(path).use { it.readNBytes(kind.maxBytes + 1).jsonText(kind) }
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
