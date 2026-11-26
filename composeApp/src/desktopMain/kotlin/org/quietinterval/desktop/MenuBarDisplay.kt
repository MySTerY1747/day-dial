package org.quietinterval.desktop

import org.quietinterval.APP_NAME
import org.quietinterval.Block
import org.quietinterval.MINUTE_MS
import org.quietinterval.TimerFace
import org.quietinterval.face

internal fun menuBarDuration(milliseconds: Long, roundUp: Boolean = false): String {
    val minutes = milliseconds / MINUTE_MS + if (roundUp && milliseconds % MINUTE_MS > 0) 1 else 0
    return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
}

internal fun TimerFace.menuBarTime(isRunning: Boolean): String = when {
    overtime -> "+${menuBarDuration(millis)}"
    isRunning -> time
    else -> menuBarDuration(millis, roundUp = true)
}

internal data class MenuBarDisplay(
    val title: String,
    val summary: String,
    val dialDegrees: Int = -1,
    val paused: Boolean = false,
    val overtime: Boolean = false,
)

internal fun menuBarDisplay(active: Block?, now: Long, focusedToday: String?, showTimerText: Boolean): MenuBarDisplay {
    if (active == null) {
        return MenuBarDisplay(focusedToday.orEmpty(), focusedToday?.let { "$it focused today" } ?: APP_NAME)
    }
    val face = active.face(now)
    val paused = active.runningSince == null
    val time = face.menuBarTime(isRunning = !paused)
    val summary = if (face.label == active.kind.title) "${active.kind.title} · $time"
        else "${active.kind.title} · $time · ${face.label}"
    return MenuBarDisplay(
        title = if (showTimerText) time else "",
        summary = summary,
        dialDegrees = if (face.overtime) 0 else 360 - (face.progress * 60).toInt().coerceIn(0, 59) * 6,
        paused = paused,
        overtime = face.overtime,
    )
}
