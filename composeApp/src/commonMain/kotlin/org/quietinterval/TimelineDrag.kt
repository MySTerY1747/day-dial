package org.quietinterval

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal data class TimelineMark(val entry: Entry, val span: TimeSpan)
internal data class TimelineDrag(val entry: Entry, val window: TimeSpan, val viewport: TimeSpan)

internal fun TimeSpan.timelinePixel(time: Long, length: Float): Float =
    (length * ((time - from).toDouble() / millis.coerceAtLeast(1))).roundToInt().toFloat()

internal enum class TimelineGrip { Start, Middle, End }
internal data class TimelineTarget(val entry: Entry, val grip: TimelineGrip)

internal expect fun timelinePointerIcon(direction: TimelineDirection, grip: TimelineGrip?): PointerIcon

internal fun Density.timelineTarget(
    direction: TimelineDirection, size: IntSize, position: Offset,
    window: TimeSpan, marks: List<TimelineMark>, liveEntryId: String?,
): TimelineTarget? {
    val vertical = direction == TimelineDirection.Vertical
    val length = (if (vertical) size.height else size.width).toFloat()
    val breadth = (if (vertical) size.width else size.height).toFloat()
    val at = if (vertical) position.y else position.x
    val cross = if (vertical) position.x else position.y
    if (length < 1f || window.millis == 0L || at !in 0f..length || abs(cross - breadth / 2) > 22.dp.toPx()) return null

    fun pixel(time: Long) = window.timelinePixel(time, length)
    fun Entry.editable() = id != liveEntryId && this.window.millis > 0
    fun edge(entry: Entry): TimelineGrip? {
        val start = pixel(entry.startedAt)
        val end = pixel(entry.endedAt)
        val radius = minOf(7.dp.toPx(), (end - start) / 3)
        return when {
            entry.startedAt >= window.from && abs(start - at) <= radius -> TimelineGrip.Start
            entry.endedAt <= window.until && abs(end - at) <= radius -> TimelineGrip.End
            else -> null
        }
    }

    val ordered = marks.asReversed()
    val exact = ordered.firstOrNull { mark ->
        val start = pixel(mark.span.from).coerceAtMost(length - 1)
        at >= start && at < maxOf(start + 1, pixel(mark.span.until))
    }
    if (exact != null) {
        val entry = exact.entry.takeIf { it.editable() } ?: return null
        return TimelineTarget(entry, edge(entry) ?: TimelineGrip.Middle)
    }
    return ordered.firstNotNullOfOrNull { mark ->
        val entry = mark.entry.takeIf { it.editable() } ?: return@firstNotNullOfOrNull null
        edge(entry)?.let { TimelineTarget(entry, it) }
    }
}

@Composable
internal fun timelineDragModifier(
    direction: TimelineDirection, window: TimeSpan, marks: List<TimelineMark>, liveEntryId: String?,
    show: (TimelineDrag?) -> Unit, save: (TimelineDrag) -> Unit,
): Modifier {
    val currentWindow = rememberUpdatedState(window)
    val currentMarks = rememberUpdatedState(marks)
    val currentLive = rememberUpdatedState(liveEntryId)
    val preview = rememberUpdatedState(show)
    val commit = rememberUpdatedState(save)
    val density = LocalDensity.current
    var plotSize by remember { mutableStateOf(IntSize.Zero) }
    var mouse by remember(direction) { mutableStateOf<Offset?>(null) }
    var held by remember(direction) { mutableStateOf<TimelineGrip?>(null) }
    val hovering by remember(direction, density) {
        derivedStateOf {
            mouse?.let {
                density.timelineTarget(direction, plotSize, it, currentWindow.value, currentMarks.value, currentLive.value)?.grip
            }
        }
    }
    return Modifier.onSizeChanged { plotSize = it }
        .pointerHoverIcon(timelinePointerIcon(direction, held ?: hovering))
        .pointerInput(direction) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Exit) mouse = null
                    else event.changes.firstOrNull { it.type == PointerType.Mouse }?.let { mouse = it.position }
                }
            }
        }
        .pointerInput(direction) {
            val vertical = direction == TimelineDirection.Vertical
            fun axis(point: Offset) = if (vertical) point.y else point.x
            awaitEachGesture {
                val down = awaitFirstDown()
                val viewport = currentWindow.value
                val (entry, grip) = timelineTarget(direction, size, down.position, viewport, currentMarks.value, currentLive.value)
                    ?: return@awaitEachGesture
                val length = (if (vertical) size.height else size.width).toFloat()
                val at = axis(down.position)
                val minimum = minOf(entry.window.millis, MINUTE_MS)
                var changed = entry.window
                down.consume()
                held = grip
                preview.value(TimelineDrag(entry, changed, viewport))
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        change.consume()
                        if (!change.pressed) {
                            if (changed != entry.window) commit.value(TimelineDrag(entry, changed, viewport))
                            break
                        }
                        val distance = (axis(change.position) - at).toDouble()
                        val offset = (distance / length * viewport.millis / MINUTE_MS).roundToLong() * MINUTE_MS
                        changed = when (grip) {
                            TimelineGrip.Start -> TimeSpan(minOf(entry.startedAt + offset, entry.endedAt - minimum), entry.endedAt)
                            TimelineGrip.Middle -> TimeSpan(entry.startedAt + offset, entry.endedAt + offset)
                            TimelineGrip.End -> TimeSpan(entry.startedAt, maxOf(entry.endedAt + offset, entry.startedAt + minimum))
                        }
                        preview.value(TimelineDrag(entry, changed, viewport))
                    }
                } finally {
                    held = null
                    preview.value(null)
                }
            }
        }
}
