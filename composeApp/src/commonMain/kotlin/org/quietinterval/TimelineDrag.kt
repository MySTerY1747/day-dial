package org.quietinterval

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal data class TimelineMark(val entry: Entry, val span: TimeSpan)
internal data class TimelineDrag(val entry: Entry, val window: TimeSpan, val viewport: TimeSpan)

internal fun TimeSpan.timelinePixel(time: Long, length: Float): Float =
    (length * ((time - from).toDouble() / millis.coerceAtLeast(1))).roundToInt().toFloat()

private enum class Grip { Start, Middle, End }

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
    return Modifier.pointerInput(direction) {
        val vertical = direction == TimelineDirection.Vertical
        fun axis(point: Offset) = if (vertical) point.y else point.x
        awaitEachGesture {
            val down = awaitFirstDown()
            val length = (if (vertical) size.height else size.width).toFloat()
            val width = (if (vertical) size.width else size.height).toFloat()
            val cross = if (vertical) down.position.x else down.position.y
            if (length < 1f || abs(cross - width / 2) > 22.dp.toPx()) return@awaitEachGesture

            val viewport = currentWindow.value
            if (viewport.millis == 0L) return@awaitEachGesture
            val at = axis(down.position)
            fun pixel(time: Long) = viewport.timelinePixel(time, length)
            val ordered = currentMarks.value.asReversed()
            val exact = ordered.firstOrNull { mark ->
                val start = pixel(mark.span.from).coerceAtMost(length - 1)
                at >= start && at < maxOf(start + 1, pixel(mark.span.until))
            }
            val edge = 7.dp.toPx()
            val entry = (exact?.entry ?: ordered.firstOrNull { mark ->
                mark.entry.id != currentLive.value && listOf(mark.entry.startedAt, mark.entry.endedAt).any {
                    it in viewport.from..viewport.until && abs(pixel(it) - at) <= edge
                }
            }?.entry)?.takeUnless { it.id == currentLive.value || it.window.millis == 0L } ?: return@awaitEachGesture
            val start = pixel(entry.startedAt)
            val end = pixel(entry.endedAt)
            val gripRadius = minOf(edge, (end - start) / 3)
            val grip = when {
                entry.startedAt >= viewport.from && abs(start - at) <= gripRadius -> Grip.Start
                entry.endedAt <= viewport.until && abs(end - at) <= gripRadius -> Grip.End
                else -> Grip.Middle
            }
            val minimum = minOf(entry.window.millis, MINUTE_MS)
            var changed = entry.window
            down.consume()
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
                        Grip.Start -> TimeSpan(minOf(entry.startedAt + offset, entry.endedAt - minimum), entry.endedAt)
                        Grip.Middle -> TimeSpan(entry.startedAt + offset, entry.endedAt + offset)
                        Grip.End -> TimeSpan(entry.startedAt, maxOf(entry.endedAt + offset, entry.startedAt + minimum))
                    }
                    preview.value(TimelineDrag(entry, changed, viewport))
                }
            } finally {
                preview.value(null)
            }
        }
    }
}
