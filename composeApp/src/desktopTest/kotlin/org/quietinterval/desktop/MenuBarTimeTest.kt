package org.quietinterval.desktop

import org.quietinterval.TimerFace
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuBarTimeTest {
    @Test fun statusUsesWholeMinutesWithCountdownRoundedUp() {
        assertEquals("1h 33m", menuBarDuration(5_620_000))
        assertEquals("0m", menuBarDuration(59_999))
        assertEquals("1m", TimerFace("Focus", "00:01", 0f, false, 500).menuBarTime())
        assertEquals("1h 00m", TimerFace("Paused", "59:30", 0f, false, 3_570_000).menuBarTime())
        assertEquals("+2m", TimerFace("Overtime", "+02:59", 1f, true, 179_999).menuBarTime())
    }
}
