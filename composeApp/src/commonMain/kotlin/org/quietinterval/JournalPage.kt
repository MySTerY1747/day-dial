package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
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
    var adding by remember { mutableStateOf<TimeSpan?>(null) }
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
    val agenda = period == Period.Day && journal.preferences.journalDayLayout == JournalDayLayout.Agenda

    val editorOpen = adding != null || editing != null || deleting != null
    Heading("Journal", compact = !wide)
    if (!(LocalInlineEditors.current && editorOpen)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Period.entries.forEach { option -> TagButton(option.title, period == option, { period = option }) }
            AddSessionButton(enabled = !editorOpen, modifier = Modifier.align(Alignment.CenterVertically)) {
                val day = anchor.daySpan(zone)
                val end = if (anchor == today) (second / MINUTE_MS) * MINUTE_MS else minOf(day.from + 10 * 60 * MINUTE_MS, day.until)
                adding = TimeSpan(maxOf(day.from, end - journal.preferences.focusMinutes * MINUTE_MS), end)
            }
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
            if (period == Period.Week) {
                val average = remember(journal.entries, first, category, zone) {
                    journal.fourWeekFocusAverage(first, category, zone)
                }
                JournalStat("Average focus per week", "Previous 4 full weeks", focusTime(average))
            }
            if (period == Period.Day) {
                val weekday = first.minus(Period.Week.step)
                val lastWeekFocus = remember(journal.entries, weekday, category, zone) {
                    journal.report(weekday, Period.Day, category, zone).focusMillis
                }
                JournalStat(
                    "Same weekday last week", "${weekday.shortLabel()} · ${focusTime(lastWeekFocus)} focus",
                    durationDelta(report.focusMillis, lastWeekFocus) ?: "No change",
                )
                if (first == today) TodayFocusGoal(journal, today, second, zone)
            }
            if (report.entries.values.any { rows -> rows.any { it.inProgress } }) {
                Text("Includes the current phase.", color = Muted, fontSize = 12.sp)
            }
        }

        if (period == Period.Day) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                JournalDayLayout.entries.forEach { layout ->
                    TagButton(
                        layout.name, layout == journal.preferences.journalDayLayout,
                        { controller.savePreferences(journal.preferences.copy(journalDayLayout = layout)) },
                        Modifier.testTag("journal-${layout.name.lowercase()}"),
                    )
                }
            }
            if (!agenda) {
                JournalDayTimeline(
                    report.entries[report.from].orEmpty(), report.from, today, second, zone,
                    journal.preferences.journalTimeline,
                )
            }
        } else {
            Panel(Modifier.fillMaxWidth()) {
                PanelTitle(
                    if (period == Period.Week) "Week by day" else "Monthly calendar",
                    "Select a day to see its activity.",
                )
                JournalDayChart(report.days, today, calendar = period == Period.Month) { picked ->
                    selectedDay = picked
                    period = Period.Day
                }
            }
        }

        if (period == Period.Week) {
            val through = minOf(today, last.minus(Period.Day.step))
            val hours = remember(journal.entries, through, category, zone) { journal.entries.focusHours(through, category, zone) }
            BestFocusHours(hours.take(3), through)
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
            PanelTitle(if (agenda) "Agenda" else "Activity", "$count completed ${if (count == 1) "phase" else "phases"}")
            if (report.entries.isEmpty()) Text("No focus or break time logged in this period.", color = Muted, fontSize = 14.sp)
            report.entries.entries.toList().asReversed().forEach { (day, rows) ->
                if (period != Period.Day) {
                    Text("${weekdayName(day.dayOfWeek)} · ${day.shortLabel()}", fontSize = 13.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                }
                rows.forEach { row ->
                    HorizontalDivider(color = Line)
                    ActivityRow(row, journal, zone, agenda) { editing = row.entry }
                }
            }
        }
    }

    adding?.let { initial ->
        JournalEntryEditor(initial, journal, now, zone, close = { adding = null }) { name, id, note, window ->
            controller.addFocusEntry(window, name, id, note).also { saved ->
                if (saved) {
                    adding = null
                    period = Period.Day
                    selectedDay = localDay(window.from, zone).takeUnless { it == today }
                    if (category != id) category = null
                }
            }
        }
    }
    editing?.let { entry ->
        JournalEntryEditor(entry.window, journal, now, zone, entry, { editing = null }, {
            editing = null
            deleting = entry
        }) { name, id, note, window ->
            controller.updateEntry(entry.id, name, id, note, window).also { saved ->
                if (saved) {
                    editing = null
                    if (period == Period.Day && window != entry.window) {
                        selectedDay = localDay(window.from, zone).takeUnless { it == today }
                    }
                }
            }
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

@Composable
private fun AddSessionButton(enabled: Boolean, modifier: Modifier = Modifier, add: () -> Unit) {
    val ink = if (enabled) Accent else Muted
    TextButton(
        onClick = add, enabled = enabled, contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = modifier.semantics { contentDescription = "Add focus session" },
        colors = if (LocalBuiltinTheme.current == BuiltinTheme.Pride) {
            ButtonDefaults.textButtonColors(containerColor = SurfaceColor, disabledContainerColor = SurfaceColor)
        } else ButtonDefaults.textButtonColors(),
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(AccentTint), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(12.dp)) {
                val radius = 4.dp.toPx()
                val stroke = 1.8.dp.toPx()
                val horizontal = Offset(radius, 0f)
                val vertical = Offset(0f, radius)
                drawLine(ink, center - horizontal, center + horizontal, stroke, StrokeCap.Round)
                drawLine(ink, center - vertical, center + vertical, stroke, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text("Add")
    }
}

@Composable
private fun JournalDayTimeline(
    rows: List<DayEntry>, date: LocalDate, today: LocalDate, now: Long, zone: TimeZone, range: TimelineRange,
) {
    val points = rows.map { it.entry }
    val day = date.daySpan(zone)
    var anchor by remember(date, range) { mutableStateOf<Long?>(null) }
    val latest = if (date == today) now else day.until - 1
    val initial = if (date == today) latest else rows.maxOfOrNull { it.span.until - 1 } ?: day.from
    val window = day.timelineWindow(range, anchor ?: initial)
    Panel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PanelTitle("Time of day") }
            if (window != day) {
                TextButton(
                    onClick = { anchor = window.from - 1 }, enabled = window.from > day.from,
                    modifier = Modifier.semantics { contentDescription = "Earlier hours" },
                ) { Text("Earlier") }
                TextButton(
                    onClick = { anchor = window.until }, enabled = window.until < day.until && window.until <= latest,
                    modifier = Modifier.semantics { contentDescription = "Later hours" },
                ) { Text("Later") }
            }
        }
        PhaseTimeline(points, window, zone, TimelineDirection.Horizontal, "24:00".takeIf { window.until == day.until })
        if (points.any { it.spans == null }) {
            Text("Older records show the whole session window. Totals exclude pauses.", color = Muted, fontSize = 12.sp)
        }
    }
}

private fun periodTitle(report: Report, period: Period, today: LocalDate): String = when (period) {
    Period.Day -> (if (report.from == today) "Today · " else "") + "${report.from.shortLabel()} ${report.from.year}"
    Period.Week -> "${report.from.shortLabel()} – ${report.until.minus(Period.Day.step).shortLabel()} ${report.until.minus(Period.Day.step).year}"
    Period.Month -> "${monthName(report.from.month)} ${report.from.year}"
}

@Composable
private fun JournalStat(label: String, detail: String, value: String) {
    HorizontalDivider(color = Line)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = Muted, fontSize = 12.sp)
        }
        Text(value, color = Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun periodDifference(current: Long, previous: Long, period: Period): String =
    durationDelta(current, previous)?.let { "$it vs ${period.previous}" } ?: "Same as ${period.previous}"

private fun durationDelta(current: Long, previous: Long): String? {
    val delta = (current / 1_000 - previous / 1_000) * 1_000
    return when {
        delta > 0 -> "+${focusTime(delta)}"
        delta < 0 -> "−${focusTime(-delta)}"
        else -> null
    }
}

@Composable
private fun ActivityRow(row: DayEntry, journal: Journal, zone: TimeZone, agenda: Boolean, edit: () -> Unit) {
    val entry = row.entry
    val isFocus = entry.kind == BlockKind.Focus
    val tint = if (isFocus) Accent else MaterialTheme.colorScheme.tertiary
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (agenda) {
            Column(Modifier.widthIn(min = 45.dp)) {
                Text(clockLabel(row.span.from, zone), color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(clockLabel(row.span.until, zone), color = Muted, fontSize = 11.sp)
            }
        } else Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(tint))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (isFocus) entry.intention.ifBlank { "Focus" } else entry.kind.title,
                color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
            val detail = listOfNotNull(
                if (agenda) null else "${clockLabel(row.span.from, zone)} – ${clockLabel(row.span.until, zone)}",
                if (row.inProgress) "In progress" else entry.categoryId?.takeIf { isFocus }?.let(journal::categoryName),
            )
            if (detail.isNotEmpty()) Text(detail.joinToString(" · "), color = Muted, fontSize = 12.sp)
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
