package org.quietinterval

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.fromKeyword

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun timelinePointerIcon(direction: TimelineDirection, grip: TimelineGrip?): PointerIcon =
    PointerIcon.fromKeyword(
        when (grip) {
            null -> "default"
            TimelineGrip.Middle -> "move"
            else -> if (direction == TimelineDirection.Vertical) "ns-resize" else "ew-resize"
        },
    )
