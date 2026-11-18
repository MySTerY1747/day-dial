package org.quietinterval

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JournalPage(controller: FocusController, journal: Journal, today: LocalDate, now: Long, wide: Boolean) {
    var period by remember { mutableStateOf(Period.Day) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    var category by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    val anchor = selectedDay ?: today
    val zone = remember(today) { TimeZone.currentSystemDefault() }
    val second = now / 1_000 * 1_000
    val first = period.start(anchor)
    val last = first.plus(period.step)
    val currentPeriod = today >= first && today < last
    val live = second.takeIf { currentPeriod && journal.active != null }
    val report = remember(journal, anchor, period, category, zone, live) {
        journal.report(anchor, period, category, zone, live)
    }
    val previous = remember(journal.entries, first, period, category, zone) {
        journal.report(first.minus(period.step), period, category, zone)
    }

    Heading("Journal", compact = !wide)
    if (!(LocalInlineEditors.current && (editing != null || deleting != null))) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Period.entries.forEach { option -> TagButton(option.title, period == option, { period = option }) }
            if (journal.categories.isNotEmpty()) CategoryPicker(journal.categories, category, { category = it }, "All focus categories")
        }
        Panel(Modifier.fillMaxWidth().testTag("journal-summary")) {
            val canGoForward = last <= today
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(periodTitle(report, period, today), Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { selectedDay = null; period = Period.Day }, enabled = selectedDay != null || period != Period.Day) {
                    Text("Today")
                }
                IconButton(
                    onClick = { selectedDay = first.minus(period.step) },
                    modifier = Modifier.semantics { contentDescription = "Previous ${period.title.lowercase()}" },
                ) { Text("‹", color = Ink, fontSize = 25.sp) }
                IconButton(
                    onClick = { selectedDay = last.takeIf { period.start(today) != it } },
                    enabled = canGoForward,
                    modifier = Modifier.semantics { contentDescription = "Next ${period.title.lowercase()}" },
                ) { Text("›", color = if (canGoForward) Ink else Muted.copy(alpha = .4f), fontSize = 25.sp) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                PhaseTotal(
                    "Focus", report.focusMillis, Accent, AccentTint, Modifier.weight(1f),
                    periodDifference(report.focusMillis, previous.focusMillis, period),
                )
                PhaseTotal(
                    "Breaks", report.breakMillis, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer,
                    Modifier.weight(1f), periodDifference(report.breakMillis, previous.breakMillis, period),
                )
            }
            if (report.entries.values.any { rows -> rows.any { it.inProgress } }) {
                Text("Includes the current phase.", color = Muted, fontSize = 12.sp)
            }
        }

        Panel(Modifier.fillMaxWidth()) {
            if (period == Period.Day) {
                val rows = report.entries[report.from].orEmpty()
                val points = rows.map { it.entry }
                val day = report.from.daySpan(zone)
                val range = journal.preferences.journalTimeline
                var windowAnchor by remember(report.from, range) { mutableStateOf<Long?>(null) }
                val latest = if (report.from == today) second else day.until - 1
                val initial = if (report.from == today) latest else rows.maxOfOrNull { it.span.until - 1 } ?: day.from
                val window = day.timelineWindow(range, windowAnchor ?: initial)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { PanelTitle("Timeline") }
                    if (range != TimelineRange.FullDay && window != day) {
                        TextButton(
                            onClick = { windowAnchor = window.from - 1 }, enabled = window.from > day.from,
                            modifier = Modifier.semantics { contentDescription = "Earlier hours" },
                        ) { Text("Earlier") }
                        TextButton(
                            onClick = { windowAnchor = window.until }, enabled = window.until < day.until && window.until <= latest,
                            modifier = Modifier.semantics { contentDescription = "Later hours" },
                        ) { Text("Later") }
                    }
                }
                PhaseTimeline(
                    points, window, zone, journal.preferences.timelineDirection,
                    lastLabel = "24:00".takeIf { window.until == day.until },
                )
                if (points.any { it.spans == null }) {
                    Text("Older records show the whole session window. Totals exclude pauses.", color = Muted, fontSize = 12.sp)
                }
            } else {
                PanelTitle("Time by day", "Select a day to see its timeline.")
                PeriodChart(report.days, today) { picked -> selectedDay = picked; period = Period.Day }
            }
        }

        if (report.categoryMillis.keys.any { it != null }) {
            Panel(Modifier.fillMaxWidth()) {
                PanelTitle("Focus by category")
                report.categoryMillis.entries.sortedByDescending { it.value }.forEach { (id, millis) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(journal.categoryName(id), Modifier.weight(1f), fontSize = 14.sp, color = Muted)
                        Text(focusTime(millis), fontSize = 14.sp, color = Ink, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Panel(Modifier.fillMaxWidth().testTag("journal-list")) {
            val count = report.count
            PanelTitle("Activity", "$count completed ${if (count == 1) "phase" else "phases"}")
            if (report.entries.isEmpty()) Text("No focus or break time logged in this period.", color = Muted, fontSize = 14.sp)
            report.entries.entries.toList().asReversed().forEach { (day, rows) ->
                if (period != Period.Day) {
                    Text("${weekdayName(day.dayOfWeek)} · ${day.shortLabel()}", fontSize = 13.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                }
                rows.forEach { row ->
                    HorizontalDivider(color = Line)
                    ActivityRow(row, journal, zone) { editing = row.entry }
                }
            }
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
            "Delete this ${if (entry.kind == BlockKind.Focus) "focus block" else "break"}?",
            "This entry will be removed from the journal and totals.", "Delete",
            { deleting = null }, { if (controller.deleteEntry(entry.id)) deleting = null },
        )
    }
}

private fun periodTitle(report: Report, period: Period, today: LocalDate): String = when (period) {
    Period.Day -> (if (report.from == today) "Today · " else "") + "${report.from.shortLabel()} ${report.from.year}"
    Period.Week -> "${report.from.shortLabel()} – ${report.until.minus(Period.Day.step).shortLabel()} ${report.until.minus(Period.Day.step).year}"
    Period.Month -> "${monthName(report.from.month)} ${report.from.year}"
}

private fun periodDifference(current: Long, previous: Long, period: Period): String {
    val delta = (current / 1_000 - previous / 1_000) * 1_000
    return when {
        delta > 0 -> "+${focusTime(delta)} vs ${period.previous}"
        delta < 0 -> "−${focusTime(-delta)} vs ${period.previous}"
        else -> "Same as ${period.previous}"
    }
}

@Composable
private fun ActivityRow(row: DayEntry, journal: Journal, zone: TimeZone, edit: () -> Unit) {
    val entry = row.entry
    val isFocus = entry.kind == BlockKind.Focus
    val tint = if (isFocus) Accent else MaterialTheme.colorScheme.tertiary
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(tint))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (isFocus) entry.intention.ifBlank { "Focus" } else entry.kind.title,
                color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
            val hours = "${clockLabel(row.span.from, zone)} – ${clockLabel(row.span.until, zone)}"
            val detail = when {
                row.inProgress -> "$hours · In progress"
                isFocus && entry.categoryId != null -> "$hours · ${journal.categoryName(entry.categoryId)}"
                else -> hours
            }
            Text(detail, color = Muted, fontSize = 12.sp)
            if (entry.note.isNotBlank()) Text(entry.note, color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(focusTime(row.activeMillis), color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (entry.overtimeMillis >= 1_000 && row.activeMillis == entry.activeMillis) {
                Text("+${focusTime(entry.overtimeMillis)} overtime", color = OvertimeAccent, fontSize = 11.sp)
            }
        }
        if (!row.inProgress) TextButton(onClick = edit) { Text("Edit") }
    }
}

@Composable
private fun PeriodChart(days: List<DailyTotal>, today: LocalDate, openDay: (LocalDate) -> Unit) {
    val peak = (days.maxOfOrNull { it.totalMillis } ?: 0).coerceAtLeast(1)
    val rest = MaterialTheme.colorScheme.tertiary
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val chartWidth = maxWidth.coerceAtLeast(38.dp * days.size)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).width(chartWidth).height(133.dp),
            horizontalArrangement = Arrangement.spacedBy(if (days.size > 10) 3.dp else 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { day ->
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .semantics { contentDescription = "${day.date.shortLabel()}, focus ${focusTime(day.focusMillis)}, breaks ${focusTime(day.breakMillis)}" }
                        .clickable(enabled = day.date <= today, role = Role.Button) { openDay(day.date) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Column(Modifier.fillMaxWidth(.7f).clip(RoundedCornerShape(5.dp))) {
                        if (day.breakMillis > 0) {
                            Box(Modifier.fillMaxWidth().height((day.breakMillis.toDouble() / peak * 110).coerceAtLeast(2.0).dp).background(rest))
                        }
                        if (day.focusMillis > 0) {
                            Box(Modifier.fillMaxWidth().height((day.focusMillis.toDouble() / peak * 110).coerceAtLeast(2.0).dp).background(Accent))
                        }
                        if (day.totalMillis == 0L) Box(Modifier.fillMaxWidth().height(3.dp).background(Line))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(day.date.day.toString(), color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
    Text("Purple · Focus    Teal · Breaks", color = Muted, fontSize = 12.sp)
}

@Composable
private fun EditEntry(
    entry: Entry, journal: Journal, close: () -> Unit, delete: () -> Unit, save: (String, String?, String) -> Unit,
) {
    var intention by remember(entry.id) { mutableStateOf(entry.intention) }
    var category by remember(entry.id) { mutableStateOf(entry.categoryId) }
    var note by remember(entry.id) { mutableStateOf(entry.note) }
    val focus = entry.kind == BlockKind.Focus
    EditorPrompt(
        onDismissRequest = close, title = { Text(if (focus) "Edit focus block" else "Edit break") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
                TextButton(onClick = delete) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { save(intention, category, note) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}
