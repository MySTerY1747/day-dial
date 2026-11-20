package org.quietinterval.desktop

import org.quietinterval.Block
import org.quietinterval.BlockKind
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
}
