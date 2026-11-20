package org.quietinterval

import android.view.PointerIcon as SystemPointerIcon
import androidx.compose.ui.input.pointer.PointerIcon

internal actual fun timelinePointerIcon(direction: TimelineDirection, grip: TimelineGrip?): PointerIcon =
    PointerIcon(
        when (grip) {
            null -> SystemPointerIcon.TYPE_ARROW
            TimelineGrip.Middle -> SystemPointerIcon.TYPE_ALL_SCROLL
            else -> if (direction == TimelineDirection.Vertical) SystemPointerIcon.TYPE_VERTICAL_DOUBLE_ARROW
                else SystemPointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW
        },
    )
