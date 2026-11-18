package org.quietinterval

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JournalPage(controller: FocusController, journal: Journal, today: LocalDate, wide: Boolean) {
    var period by remember { mutableStateOf(Period.Week) }
    var anchor by remember { mutableStateOf(today) }
    var category by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    val report = remember(journal.entries, anchor, period, category) { journal.report(anchor, period, category) }
    val lastDate = report.until.minus(DatePeriod(days = 1))
    val entries = remember(journal.entries, report.from, report.until, category) {
        journal.entries.filter {
            val day = LocalDate.parse(it.startedDay)
            day >= report.from && day < report.until && (category == null || it.categoryId == category)
        }.sortedByDescending { it.startedAt }.groupBy { it.startedDay }
    }
    val shift = { forward: Boolean ->
        val step = if (forward) 1 else -1
        anchor = report.from.plus(when (period) {
            Period.Day -> DatePeriod(days = step)
            Period.Week -> DatePeriod(days = step * 7)
            Period.Month -> DatePeriod(months = step)
        })
    }

    Heading("Focus journal", compact = !wide)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Period.entries.forEach { item -> TagButton(item.title, period == item, { period = item }) }
        Spacer(Modifier.width(4.dp))
        if (journal.categories.isNotEmpty()) CategoryPicker(journal.categories, category, { category = it }, "All categories")
    }

    val summary: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            val label = when (period) {
                Period.Day -> "${anchor.shortLabel()} ${anchor.year}"
                Period.Week -> "${report.from.shortLabel()} – ${lastDate.shortLabel()} ${lastDate.year}"
                Period.Month -> "${monthName(report.from.month)} ${report.from.year}"
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = Muted, fontSize = 14.sp)
                    IconButton(onClick = { shift(false) }, modifier = Modifier.semantics { contentDescription = "Previous period" }) {
                        Text("‹", fontSize = 25.sp)
                    }
                    IconButton(
                        onClick = { shift(true) }, enabled = report.until <= today,
                        modifier = Modifier.semantics { contentDescription = "Next period" },
                    ) { Text("›", fontSize = 25.sp) }
                }
                Text(focusTime(report.totalMillis), fontFamily = FontFamily.Serif, fontSize = 43.sp, color = Ink)
                Text("${report.count} ${if (report.count == 1) "focus block" else "focus blocks"}", color = Muted, fontSize = 13.sp)
            }
            TimeChart(report)
            if (report.categoryMillis.isNotEmpty()) {
                HorizontalDivider(color = Line)
                report.categoryMillis.entries.sortedByDescending { it.value }.forEach { (id, millis) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(journal.categoryName(id), Modifier.weight(1f), fontSize = 14.sp, color = Muted)
                        Text(focusTime(millis), fontSize = 14.sp, color = Ink, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
    val list: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth().testTag("journal-list")) {
            PanelTitle("Sessions")
            if (entries.isEmpty()) Text("No focus blocks in this period.", color = Muted, fontSize = 14.sp)
            entries.forEach { (day, blocks) ->
                val date = LocalDate.parse(day)
                Text("${weekdayName(date.dayOfWeek)} · ${date.shortLabel()}", fontSize = 13.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                blocks.forEach { entry ->
                    HorizontalDivider(color = Line)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.intention.ifBlank { "Untitled focus" }, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${entryClock(entry.startedAt)} · ${journal.categoryName(entry.categoryId)}",
                                color = Muted, fontSize = 13.sp,
                            )
                            if (entry.note.isNotBlank()) {
                                Text(entry.note, color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(focusTime(entry.focusedMillis), color = Fern, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            if (entry.overtimeMillis > 0) Text("+${focusTime(entry.overtimeMillis)} overtime", color = Rose, fontSize = 11.sp)
                            TextButton(onClick = { editing = entry }) { Text("Edit") }
                        }
                    }
                }
            }
        }
    }
    if (!(LocalInlineEditors.current && (editing != null || deleting != null))) {
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(17.dp)) {
                Box(Modifier.weight(.95f)) { summary() }
                Box(Modifier.weight(1.2f)) { list() }
            }
        } else {
            summary()
            list()
        }
    }

    editing?.let { entry ->
        EditEntry(entry, journal, { editing = null }, {
            editing = null
            deleting = entry
        }) { name, id, note ->
            if (controller.updateEntry(entry.id, name, id, note)) editing = null
        }
    }
    deleting?.let { entry ->
        Confirm(
            "Delete this focus block?", "This entry will be removed from your journal and totals.", "Delete",
            { deleting = null }, { if (controller.deleteEntry(entry.id)) deleting = null },
        )
    }
}

@Composable
private fun TimeChart(report: Report) {
    val peak = (report.days.maxOfOrNull { it.millis } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(82.dp),
            horizontalArrangement = Arrangement.spacedBy(if (report.days.size > 10) 2.dp else 5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            report.days.forEach { day ->
                val ratio = day.millis.toFloat() / peak
                Box(
                    Modifier.weight(1f).fillMaxHeight().semantics {
                        contentDescription = "${day.date.shortLabel()}: ${focusTime(day.millis)}"
                    },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier.fillMaxWidth().height((3 + 78 * ratio).dp).clip(RoundedCornerShape(5.dp))
                            .background(if (ratio == 0f) Line else Fern.copy(alpha = .58f + .42f * ratio)),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(report.days.first().date.shortLabel(), color = Muted, fontSize = 12.sp)
            if (report.days.size > 1) Text(report.days.last().date.shortLabel(), color = Muted, fontSize = 12.sp)
        }
    }
}

private fun entryClock(milliseconds: Long): String {
    val time: LocalTime = Instant.fromEpochMilliseconds(milliseconds).toLocalDateTime(TimeZone.currentSystemDefault()).time
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

@Composable
private fun EditEntry(
    entry: Entry, journal: Journal, close: () -> Unit, delete: () -> Unit, save: (String, String?, String) -> Unit,
) {
    var intention by remember(entry.id) { mutableStateOf(entry.intention) }
    var category by remember(entry.id) { mutableStateOf(entry.categoryId) }
    var note by remember(entry.id) { mutableStateOf(entry.note) }
    EditorPrompt(
        onDismissRequest = close, title = { Text("Edit focus block") },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                OutlinedTextField(
                    intention, { intention = it.take(160) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Intention") },
                )
                CategoryPicker(journal.categories, category, { category = it })
                OutlinedTextField(
                    note, { note = it.take(20_000) }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2, maxLines = 4,
                )
                TextButton(onClick = delete) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { save(intention, category, note) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}
