package org.quietinterval

import androidx.compose.ui.input.pointer.PointerIcon

internal actual fun timelinePointerIcon(direction: TimelineDirection, grip: TimelineGrip?): PointerIcon = when (grip) {
    null -> PointerIcon.Default
    TimelineGrip.Middle -> PointerIcon.Hand
    else -> PointerIcon.Crosshair
}
