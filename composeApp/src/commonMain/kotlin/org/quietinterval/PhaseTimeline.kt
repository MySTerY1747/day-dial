package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@Composable
internal fun TodayOverview(journal: Journal, today: LocalDate, now: Long, openJournal: () -> Unit) {
    val second = now / 1_000 * 1_000
    val zone = remember(today) { TimeZone.currentSystemDefault() }
    val todayReport = remember(journal, today, second, zone) { journal.report(today, Period.Day, zone = zone, now = second) }
    val entries = remember(journal, second) { journal.visibleEntries(now = second) }
    Panel(Modifier.fillMaxWidth().testTag("today-overview")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PanelTitle("Today") }
            TextButton(onClick = openJournal) { Text("Open journal") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PhaseTotal("Focus", todayReport.focusMillis, Accent, AccentTint, Modifier.weight(1f))
            PhaseTotal("Breaks", todayReport.breakMillis, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
        }
        Text("Last 4 hours", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        PhaseTimeline(entries, TimeSpan(second - 240 * MINUTE_MS, second), zone, "Now")
    }
}

@Composable
internal fun PhaseTotal(
    name: String, millis: Long, color: Color, tint: Color, modifier: Modifier = Modifier, comparison: String? = null,
) {
    Column(
        modifier.clip(ControlShape).background(tint).padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(name, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(focusTime(millis), color = Ink, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
        if (comparison != null) Text(comparison, color = Muted, fontSize = 12.sp)
    }
}

private data class TimelineMark(val focus: Boolean, val span: TimeSpan, val approximate: Boolean)

@Composable
internal fun PhaseTimeline(entries: List<Entry>, window: TimeSpan, zone: TimeZone, lastLabel: String? = null) {
    val marks = remember(entries, window) {
        entries.flatMap { entry ->
            entry.plotSpans().map { it.overlap(window) }.filter { it.millis > 0 }
                .map { TimelineMark(entry.kind == BlockKind.Focus, it, entry.spans == null) }
        }
    }
    val ink = Accent
    val rest = MaterialTheme.colorScheme.tertiary
    val grid = Line
    val floor = if (window.millis == 0L) 1 else window.millis
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TimelineLegend("Focus", ink)
        TimelineLegend("Break", rest)
    }
    Canvas(
        Modifier.fillMaxWidth().height(49.dp).testTag("phase-timeline").semantics {
            contentDescription = if (marks.isEmpty()) "No activity in this time window"
                else "Focus and break timeline, ${marks.size} activity segments"
        },
    ) {
        val laneHeight = 9.dp.toPx()
        val top = 11.dp.toPx()
        val bottom = 31.dp.toPx()
        val radius = CornerRadius(laneHeight / 2)
        for (tick in 0..4) {
            val x = (size.width - 1f) * tick / 4
            drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        for (y in listOf(top, bottom)) {
            drawRoundRect(grid, Offset(0f, y), Size(size.width, laneHeight), radius)
        }
        marks.forEach { mark ->
            val x = size.width * (mark.span.from - window.from).toFloat() / floor
            val travel = size.width * mark.span.millis.toFloat() / floor
            val color = if (mark.focus) ink else rest
            drawRoundRect(
                color.copy(alpha = if (mark.approximate) .5f else .9f),
                Offset(x, if (mark.focus) top else bottom),
                Size(minOf(travel.coerceAtLeast(2.dp.toPx()), size.width - x), laneHeight),
                radius,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (tick in listOf(0, 2, 4)) {
            val label = if (tick == 4 && lastLabel != null) lastLabel
                else clockLabel(window.from + window.millis * tick / 4, zone)
            Text(label, color = Muted, fontSize = 11.sp)
        }
    }
    if (marks.isEmpty()) Text("No activity in this time window.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun TimelineLegend(title: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
        Text(title, color = Muted, fontSize = 12.sp)
    }
}
