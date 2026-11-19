package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

@Composable
internal fun TodayOverview(
    journal: Journal, today: LocalDate, now: Long, openJournal: () -> Unit, minimumVerticalHeight: Dp = 0.dp,
) {
    val second = now / 1_000 * 1_000
    val zone = remember(today) { TimeZone.currentSystemDefault() }
    val todayReport = remember(journal, today, second, zone) { journal.report(today, Period.Day, zone = zone, now = second) }
    val entries = remember(journal, second) { journal.visibleEntries(now = second) }
    val range = journal.preferences.homeTimeline
    val direction = journal.preferences.timelineDirection
    val expand = direction == TimelineDirection.Vertical && minimumVerticalHeight > 0.dp
    val panelSize = if (expand) Modifier.heightIn(min = minimumVerticalHeight) else Modifier
    Panel(Modifier.fillMaxWidth().then(panelSize).testTag("today-overview")) {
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
        PhaseTimeline(
            entries, TimeSpan(second - range.millis, second), zone, direction, "Now",
            verticalPlot = if (expand) Modifier.weight(1f) else Modifier.height(154.dp),
        )
    }
}

@Composable
internal fun PhaseTotal(
    name: String, millis: Long, color: Color, tint: Color, modifier: Modifier = Modifier, comparison: String? = null,
) {
    Column(
        modifier.clip(ControlShape).background(tint).padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(name, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            focusTime(millis), color = Ink, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp,
            maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 27.sp, stepSize = 1.sp),
        )
        if (comparison != null) Text(comparison, color = Muted, fontSize = 12.sp)
    }
}

private data class TimelineMark(val focus: Boolean, val span: TimeSpan, val approximate: Boolean)

@Composable
internal fun PhaseTimeline(
    entries: List<Entry>, window: TimeSpan, zone: TimeZone, direction: TimelineDirection, lastLabel: String? = null,
    verticalPlot: Modifier = Modifier.height(154.dp),
) {
    val marks = remember(entries, window) {
        entries.flatMap { entry ->
            entry.plotSpans().map { it.overlap(window) }.filter { it.millis > 0 }
                .map { TimelineMark(entry.kind == BlockKind.Focus, it, entry.spans == null) }
        }.sortedWith(compareBy<TimelineMark> { !it.approximate }.thenBy { it.span.from })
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
    val plot: @Composable (Modifier) -> Unit = { modifier ->
        Canvas(
            modifier.testTag("phase-timeline").semantics {
                contentDescription = "${direction.name} focus and break timeline, ${marks.size} activity segments"
            },
        ) {
            val length = if (vertical) size.height else size.width
            val breadth = if (vertical) size.width else size.height
            if (length < 1f || breadth < 1f) return@Canvas
            val thickness = minOf((if (vertical) 26.dp else 12.dp).toPx(), breadth)
            val cross = (breadth - thickness) / 2
            fun pixel(time: Long): Float =
                (length * ((time - window.from).toDouble() / duration)).roundToInt().toFloat()
            fun point(time: Float, across: Float): Offset =
                if (vertical) Offset(across, time) else Offset(time, across)
            fun trackSize(span: Float): Size = if (vertical) Size(thickness, span) else Size(span, thickness)
            for (tick in 0..4) {
                val at = (length - 1f).coerceAtLeast(0f) * tick / 4
                drawLine(grid, point(at, 0f), point(at, breadth), 1.dp.toPx())
            }
            val track = Rect(point(0f, cross), trackSize(length))
            val radius = CornerRadius(thickness / 2)
            drawRoundRect(grid, track.topLeft, track.size, radius)
            val clip = Path().apply { addRoundRect(RoundRect(track, radius)) }
            clipPath(clip) {
                marks.forEach { mark ->
                    val at = pixel(mark.span.from).coerceAtMost(length - 1f)
                    val end = pixel(mark.span.until).coerceIn(at + 1f, length)
                    val color = if (mark.focus) ink else rest
                    drawRect(if (mark.approximate) lerp(grid, color, .5f) else color, point(at, cross), trackSize(end - at))
                }
            }
        }
    }
    val labels: @Composable () -> Unit = {
        for (tick in 0..4 step (if (vertical) 1 else 2)) {
            val time = window.from + window.millis * tick / 4
            val label = if (tick == 4) lastLabel ?: clockLabel(time, zone) else clockLabel(time, zone)
            Text(label, color = Muted, fontSize = 11.sp)
        }
    }
    if (vertical) {
        Row(Modifier.fillMaxWidth().then(verticalPlot), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) { labels() }
            plot(Modifier.weight(1f).fillMaxHeight().padding(vertical = 7.dp))
        }
    } else {
        plot(Modifier.fillMaxWidth().height(29.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { labels() }
    }
    if (marks.isEmpty()) Text("No activity in this time window.", color = Muted, fontSize = 12.sp)
}

@Composable
internal fun TimelineLegend(title: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
        Text(title, color = Muted, fontSize = 12.sp)
    }
}
