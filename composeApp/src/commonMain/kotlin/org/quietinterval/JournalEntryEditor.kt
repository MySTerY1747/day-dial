package org.quietinterval

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.TimeZone

@Composable
internal fun JournalEntryEditor(
    initial: TimeSpan, journal: Journal, now: Long, zone: TimeZone,
    entry: Entry? = null, close: () -> Unit, delete: (() -> Unit)? = null,
    save: (String, String?, String, TimeSpan) -> Boolean,
) {
    var start by remember(initial) { mutableStateOf(entryTimeText(initial.from, zone)) }
    var end by remember(initial) { mutableStateOf(entryTimeText(initial.until, zone)) }
    var intention by remember(entry?.id) { mutableStateOf(entry?.intention.orEmpty()) }
    var category by remember(entry?.id) { mutableStateOf(entry?.categoryId) }
    var note by remember(entry?.id) { mutableStateOf(entry?.note.orEmpty()) }
    var error by remember(initial, entry?.id) { mutableStateOf<String?>(null) }
    val focus = entry == null || entry.kind == BlockKind.Focus
    val textScroll = if (LocalInlineEditors.current) Modifier else Modifier.verticalScroll(rememberScrollState())
    EditorPrompt(
        onDismissRequest = close, title = {
            Text(when {
                entry == null -> "Add focus session"
                focus -> "Edit focus block"
                else -> "Edit break"
            })
        },
        text = {
            Column(textScroll, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Local date and time · YYYY-MM-DD HH:MM", color = Muted, fontSize = 12.sp)
                OutlinedTextField(start, { start = it.take(30); error = null }, Modifier.fillMaxWidth().testTag("entry-start"),
                    singleLine = true, label = { Text("Start") })
                OutlinedTextField(end, { end = it.take(30); error = null }, Modifier.fillMaxWidth().testTag("entry-end"),
                    singleLine = true, label = { Text("End") })
                if (focus) {
                    OutlinedTextField(
                        intention, { intention = it.take(160) }, Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Intention") },
                    )
                    CategoryPicker(journal.categories, category, { category = it })
                }
                OutlinedTextField(
                    note, { note = it.take(20_000) }, Modifier.fillMaxWidth(),
                    label = { Text("Notes") }, minLines = 2, maxLines = 4,
                )
                if (delete != null) TextButton(onClick = delete) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val from = parseEntryTime(start, zone, initial.from)
                val until = parseEntryTime(end, zone, initial.until)
                if (from == null || until == null) {
                    error = "Enter valid local start and end times."
                } else {
                    val window = TimeSpan(from, until)
                    error = if (window != entry?.window) journal.entryTimeError(window, now, entry?.id) else null
                    if (error == null && !save(intention, category, note, window)) {
                        error = "The entry could not be saved. Check its times and try again."
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}
