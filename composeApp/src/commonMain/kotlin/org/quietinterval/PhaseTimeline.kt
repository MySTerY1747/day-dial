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
    val range = journal.preferences.homeTimeline
    Panel(Modifier.fillMaxWidth().testTag("today-overview")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PanelTitle("Today") }
            TextButton(onClick = openJournal) { Text("Open journal") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PhaseTotal("Focus", todayReport.focusMillis, Accent, AccentTint, Modifier.weight(1f))
            PhaseTotal("Breaks", todayReport.breakMillis, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
        }
        Text(
            if (range.hours == 1) "Last hour" else "Last ${range.hours} hours",
            color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
        PhaseTimeline(entries, TimeSpan(second - range.millis, second), zone, journal.preferences.timelineDirection, "Now")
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
internal fun PhaseTimeline(
    entries: List<Entry>, window: TimeSpan, zone: TimeZone, direction: TimelineDirection, lastLabel: String? = null,
) {
    val marks = remember(entries, window) {
        entries.flatMap { entry ->
            entry.plotSpans().map { it.overlap(window) }.filter { it.millis > 0 }
                .map { TimelineMark(entry.kind == BlockKind.Focus, it, entry.spans == null) }
        }
    }
    val ink = Accent
    val rest = MaterialTheme.colorScheme.tertiary
    val grid = Line
    val duration = window.millis.coerceAtLeast(1)
    val vertical = direction == TimelineDirection.Vertical
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TimelineLegend("Focus", ink)
        TimelineLegend("Break", rest)
    }
    val lanes: @Composable (Modifier) -> Unit = { modifier ->
        Canvas(
            modifier.testTag("phase-timeline").semantics {
                contentDescription = "${direction.name} focus and break timeline, ${marks.size} activity segments"
            },
        ) {
            val length = if (vertical) size.height else size.width
            val breadth = if (vertical) size.width else size.height
            val thickness = minOf((if (vertical) 14.dp else 9.dp).toPx(), breadth / 4)
            val focusLane = breadth * .3f - thickness / 2
            val breakLane = breadth * .7f - thickness / 2
            val radius = CornerRadius(thickness / 2)
            fun position(time: Float, lane: Float): Offset =
                if (vertical) Offset(lane, time) else Offset(time, lane)
            fun bar(color: Color, time: Float, lane: Float, distance: Float) {
                val bounds = if (vertical) Size(thickness, distance) else Size(distance, thickness)
                drawRoundRect(color, position(time, lane), bounds, radius)
            }
            for (tick in 0..4) {
                val at = (length - 1f).coerceAtLeast(0f) * tick / 4
                drawLine(grid, position(at, 0f), position(at, breadth), 1.dp.toPx())
            }
            bar(grid, 0f, focusLane, length)
            bar(grid, 0f, breakLane, length)
            marks.forEach { mark ->
                val at = length * ((mark.span.from - window.from).toDouble() / duration).toFloat()
                val distance = length * (mark.span.millis.toDouble() / duration).toFloat()
                val color = if (mark.focus) ink else rest
                bar(
                    color.copy(alpha = if (mark.approximate) .5f else .9f), at,
                    if (mark.focus) focusLane else breakLane,
                    distance.coerceAtLeast(2.dp.toPx()).coerceAtMost(length - at),
                )
            }
        }
    }
    val labels: @Composable () -> Unit = {
        listOf(
            clockLabel(window.from, zone), clockLabel(window.from + window.millis / 2, zone),
            lastLabel ?: clockLabel(window.until, zone),
        ).forEach { label ->
            Text(label, color = Muted, fontSize = 11.sp)
        }
    }
    if (vertical) {
        Row(Modifier.fillMaxWidth().height(154.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) { labels() }
            lanes(Modifier.weight(1f).fillMaxHeight().padding(vertical = 7.dp))
        }
    } else {
        lanes(Modifier.fillMaxWidth().height(49.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { labels() }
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
