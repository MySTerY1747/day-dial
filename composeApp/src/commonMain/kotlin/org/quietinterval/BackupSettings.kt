package org.quietinterval

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal interface BackupFiles {
    suspend fun save(name: String, text: String): Boolean
    suspend fun open(kind: JsonFileKind): String?
}

internal val LocalBackupFiles = staticCompositionLocalOf<BackupFiles?> { null }

@Composable
internal fun BackupSettings(controller: FocusController, ready: Boolean) {
    val files = LocalBackupFiles.current ?: return
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var candidate by remember { mutableStateOf<Journal?>(null) }

    fun useFiles(failure: String, action: suspend () -> Unit) {
        busy = true
        feedback = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: JsonFileTooLarge) {
                feedback = "Day Dial backups can be up to 64 MiB."
            } catch (_: Exception) {
                feedback = failure
            } finally {
                busy = false
            }
        }
    }

    Panel(Modifier.fillMaxWidth()) {
        PanelTitle("Backup", "Keep a JSON copy of your saved sessions, notes, categories, presets and settings.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Secondary("Export backup", enabled = ready && !busy && candidate == null, action = {
                useFiles("The backup could not be saved. Try a different location.") {
                    val name = "day-dial-backup-${localDay(controller.now.value)}.json"
                    if (files.save(name, controller.exportBackup())) feedback = "Backup exported."
                }
            })
            Secondary("Restore backup", enabled = !busy && candidate == null, action = {
                useFiles("Choose a readable Day Dial backup compatible with this version.") {
                    files.open(JsonFileKind.Backup)?.let { text ->
                        candidate = withContext(Dispatchers.Default) { decodeBackup(text) }
                    }
                }
            })
        }
        val status = if (busy) "Working with backup…" else feedback
        if (status != null) {
            Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Muted, fontSize = 13.sp)
        }
    }

    candidate?.let { backup ->
        val count = backup.entries.size
        val sessions = if (count == 1) "1 saved session" else "$count saved sessions"
        Confirm(
            title = "Restore this backup?",
            message = "This backup contains $sessions. Restoring replaces the journal and settings on this device and stops any active timer.",
            action = "Replace data",
            close = { candidate = null },
            confirm = {
                feedback = if (controller.restoreBackup(backup)) "Backup restored."
                    else "The backup could not be restored. Your current data was kept."
                candidate = null
            },
        )
    }
}
