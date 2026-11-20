package org.quietinterval

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelineTargetTest {
    private val window = TimeSpan(0, 100 * MINUTE_MS)
    private val size = IntSize(100, 100)

    @Test fun mapsBothAxesToTheSameMoveAndResizeRegions() {
        val marks = listOf(mark("saved", 20, 60), mark("live", 75, 95))
        for (direction in TimelineDirection.entries) {
            fun hit(at: Float, cross: Float = 50f): TimelineGrip? {
                val point = if (direction == TimelineDirection.Horizontal) Offset(at, cross) else Offset(cross, at)
                return Density(1f).timelineTarget(direction, size, point, window, marks, "live")?.grip
            }
            assertEquals(TimelineGrip.Start, hit(17f))
            assertEquals(TimelineGrip.Start, hit(24f))
            assertEquals(TimelineGrip.Middle, hit(40f))
            assertEquals(TimelineGrip.End, hit(57f))
            assertEquals(TimelineGrip.End, hit(63f))
            assertNull(hit(69f))
            assertNull(hit(84f))
            assertNull(hit(40f, 20f))
        }
    }

    @Test fun aClippedStartIsMovableButHasNoResizeGrip() {
        val marks = listOf(mark("clipped", -15, 35))
        val target = Density(1f).timelineTarget(TimelineDirection.Vertical, size, Offset(50f, 1f), window, marks, null)
        assertEquals(TimelineGrip.Middle, target?.grip)
    }

    private fun mark(id: String, start: Int, end: Int): TimelineMark {
        val span = TimeSpan(start * MINUTE_MS, end * MINUTE_MS)
        return TimelineMark(
            Entry(id, span.from, "2025-01-01", span.until, span.millis, 0, "", null, "", spans = listOf(span)),
            span.overlap(window),
        )
    }
}
