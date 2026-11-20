package org.quietinterval

import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.Cursor

internal actual fun timelinePointerIcon(direction: TimelineDirection, grip: TimelineGrip?): PointerIcon {
    val cursor = when (grip) {
        null -> Cursor.DEFAULT_CURSOR
        TimelineGrip.Middle -> Cursor.MOVE_CURSOR
        else -> if (direction == TimelineDirection.Vertical) Cursor.N_RESIZE_CURSOR else Cursor.E_RESIZE_CURSOR
    }
    return PointerIcon(Cursor.getPredefinedCursor(cursor))
}
