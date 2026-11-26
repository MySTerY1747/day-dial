package org.quietinterval.desktop

import org.quietinterval.Block
import org.quietinterval.BlockKind
import org.quietinterval.MAX_MINUTES
import org.quietinterval.MINUTE_MS
import org.quietinterval.face
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuBarTimeTest {
    @Test fun idleTotalsUseWholeMinutes() {
        assertEquals("1h 33m", menuBarDuration(5_620_000))
        assertEquals("0m", menuBarDuration(59_999))
    }

    @Test fun secondsAppearOnlyWhileCountingDown() {
        for (kind in BlockKind.entries) {
            val block = Block("timer", kind, 0, "1970-01-01", runningSince = 0, targetMillis = 90 * MINUTE_MS)
            assertEquals("1:29:59", block.face(1_000).menuBarTime(isRunning = true))
            assertEquals("00:01", block.face(block.targetMillis - 500).menuBarTime(isRunning = true))
            assertEquals("+2m", block.face(block.targetMillis + 179_999).menuBarTime(isRunning = true))
            val paused = block.copy(runningSince = null, carriedMillis = 31 * MINUTE_MS - 30_000)
            assertEquals("1h 00m", paused.face(0).menuBarTime(isRunning = false))
            val pausedInOvertime = paused.copy(carriedMillis = block.targetMillis + 179_999)
            assertEquals("+2m", pausedInOvertime.face(0).menuBarTime(isRunning = false))
        }
    }

    @Test fun theDialDrainsUntilTheDeadlineInEveryPhase() {
        val target = MAX_MINUTES * MINUTE_MS
        for (kind in BlockKind.entries) {
            val block = Block("timer", kind, 0, "1970-01-01", runningSince = 0, targetMillis = target)
            assertEquals(360, menuBarDisplay(block, 0, null, showTimerText = true).dialDegrees)
            assertEquals(180, menuBarDisplay(block, target / 2, null, showTimerText = true).dialDegrees)
            assertEquals(6, menuBarDisplay(block, target - 1, null, showTimerText = true).dialDegrees)
            assertEquals(0, menuBarDisplay(block, target, null, showTimerText = true).dialDegrees)
        }
    }

    @Test fun theDialShowsRemainingTimeWithoutTextAndUsesTheAdjustedTarget() {
        val block = Block("timer", BlockKind.Focus, 0, "1970-01-01", runningSince = 0, targetMillis = 20 * MINUTE_MS)
        val now = 5 * MINUTE_MS
        assertEquals(
            MenuBarDisplay("", "Focus · 15:00", dialDegrees = 270),
            menuBarDisplay(block, now, null, showTimerText = false),
        )
        val extended = block.copy(targetMillis = 25 * MINUTE_MS)
        assertEquals(288, menuBarDisplay(extended, now, null, showTimerText = true).dialDegrees)
        val paused = extended.copy(runningSince = null, carriedMillis = now)
        assertEquals(
            MenuBarDisplay("20m", "Focus · 20m · Paused", dialDegrees = 288, paused = true),
            menuBarDisplay(paused, now + 8 * MINUTE_MS, null, showTimerText = true),
        )
        val overtime = block.copy(kind = BlockKind.ShortBreak, targetMillis = 0)
        assertEquals(
            MenuBarDisplay("+5m", "Short break · +5m · Overtime", dialDegrees = 0, overtime = true),
            menuBarDisplay(overtime, now, null, showTimerText = true),
        )
        assertEquals(
            MenuBarDisplay("1h 05m", "1h 05m focused today"),
            menuBarDisplay(null, now, "1h 05m", showTimerText = false),
        )
    }
}
