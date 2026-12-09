package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.TimeZone

@Composable
internal fun PhaseTimeline(
    entries: List<Entry>, window: TimeSpan, zone: TimeZone, direction: TimelineDirection, lastLabel: String? = null,
    verticalPlot: Modifier = Modifier.height(154.dp), liveEntryId: String? = null,
    overview: OverviewStyle = OverviewStyle.Default,
    onReschedule: ((TimelineDrag) -> String?)? = null,
) {
    var drag by remember(direction) { mutableStateOf<TimelineDrag?>(null) }
    var editError by remember(direction) { mutableStateOf<String?>(null) }
    val visibleTime = drag?.viewport ?: window
    val marks = remember(entries, visibleTime, drag, zone) {
        val moved = drag
        buildList {
            for (original in entries) {
                val entry = if (moved?.entry?.id == original.id) original.rescheduled(moved.window, zone) else original
                for (span in entry.plotSpans()) {
                    if (span.overlapMillis(visibleTime) > 0) add(TimelineMark(entry, span.overlap(visibleTime)))
                }
            }
        }.sortedWith(compareBy<TimelineMark> { it.entry.spans != null }.thenBy { it.span.from })
    }
    val dragInput = if (onReschedule == null) Modifier else timelineDragModifier(
        direction, window, marks, liveEntryId,
        show = { drag = it; if (it != null) editError = null },
        save = { editError = onReschedule(it) },
    )
    val ink = Accent
    val rest = MaterialTheme.colorScheme.tertiary
    val grid = Line
    val vertical = direction == TimelineDirection.Vertical
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TimelineLegend("Focus", ink, overview)
        TimelineLegend("Break", rest, overview)
    }
    val plot: @Composable (Modifier) -> Unit = { modifier ->
        Canvas(
            modifier.then(dragInput).testTag("phase-timeline").semantics {
                contentDescription = "${direction.name} focus and break timeline, ${marks.size} activity segments"
            },
        ) {
            val length = if (vertical) size.height else size.width
            val breadth = if (vertical) size.width else size.height
            if (length < 1f || breadth < 1f) return@Canvas
            val thickness = minOf((overview.trackWidth?.dp ?: if (vertical) 26.dp else 12.dp).toPx(), breadth)
            val cross = (breadth - thickness) / 2
            fun pixel(time: Long) = visibleTime.timelinePixel(time, length)
            fun point(time: Float, across: Float): Offset =
                if (vertical) Offset(across, time) else Offset(time, across)
            fun trackSize(span: Float): Size = if (vertical) Size(thickness, span) else Size(span, thickness)
            for (tick in 0..4) {
                val at = (length - 1f).coerceAtLeast(0f) * tick / 4
                when (overview.guides) {
                    TimelineGuides.Grid -> drawLine(grid, point(at, 0f), point(at, breadth), 1.dp.toPx())
                    TimelineGuides.Ticks -> drawLine(grid, point(at, 0f), point(at, minOf(10.dp.toPx(), breadth)), 2.dp.toPx())
                    TimelineGuides.None -> Unit
                }
            }
            val track = Rect(point(0f, cross), trackSize(length))
            val radius = CornerRadius(if (overview.roundTrack) thickness / 2 else 0f)
            drawRoundRect(grid, track.topLeft, track.size, radius)
            val clip = Path().apply { addRoundRect(RoundRect(track, radius)) }
            clipPath(clip) {
                marks.forEach { mark ->
                    val at = pixel(mark.span.from).coerceAtMost(length - 1f)
                    val end = pixel(mark.span.until).coerceIn(at + 1f, length)
                    val color = if (mark.entry.kind == BlockKind.Focus) ink else rest
                    drawRect(if (mark.entry.spans == null) lerp(grid, color, .5f) else color, point(at, cross), trackSize(end - at))
                }
            }
        }
    }
    val labels: @Composable () -> Unit = {
        for (tick in 0..4 step (if (vertical) 1 else 2)) {
            val time = visibleTime.from + visibleTime.millis * tick / 4
            val label = if (tick == 4) lastLabel ?: clockLabel(time, zone) else clockLabel(time, zone)
            Text(label, color = Muted, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
                .withTheme(overview.timelineLabel, 16))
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
    if (onReschedule != null && (drag != null || editError != null || marks.any { it.entry.id != liveEntryId })) {
        val changed = drag
        Text(
            editError ?: if (changed == null) "Drag to move. Drag an edge to resize."
                else "${clockLabel(changed.window.from, zone)} – ${clockLabel(changed.window.until, zone)}",
            color = if (editError == null) Muted else MaterialTheme.colorScheme.error, fontSize = 12.sp,
        )
    }
}

@Composable
internal fun TimelineLegend(title: String, tint: Color, overview: OverviewStyle = OverviewStyle.Default) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(overview.markerSize.dp).clip(CircleShape).background(tint))
        Text(title, color = Muted, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            .withTheme(overview.timelineLabel, 16))
    }
}
