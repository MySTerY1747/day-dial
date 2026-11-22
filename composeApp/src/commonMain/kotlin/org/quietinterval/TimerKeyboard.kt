package org.quietinterval

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

// Order matches the native macOS registration table.
internal enum class TimerAction(val label: String, val key: Key, val keyLabel: String) {
    OpenTimer("Open timer", Key.T, "T"),
    StartFocus("Start focus", Key.S, "S"),
    StartShortBreak("Start short break", Key.B, "B"),
    StartLongBreak("Start long break", Key.L, "L"),
    PauseResume("Pause or resume", Key.P, "P"),
    Finish("Finish & save", Key.F, "F"),
    Cancel("Discard", Key.X, "X"),
    Subtract("Subtract five minutes", Key.Minus, "−"),
    Add("Add five minutes", Key.Equals, "="),
    Switch("Switch phase", Key.N, "N"),
}

internal val BlockKind.switchLabel: String
    get() = if (this == BlockKind.ShortBreak) "Switch to break" else "Switch to ${title.lowercase()}"

class TimerKeyboard(val globalAvailable: Boolean, internal val registered: Int = 0) {
    internal fun localAction(event: KeyEvent, enableGlobal: Boolean): TimerAction? {
        if (event.type != KeyEventType.KeyUp || !event.isCtrlPressed || !event.isShiftPressed ||
            event.isAltPressed || event.isMetaPressed
        ) return null
        val action = TimerAction.entries.firstOrNull { it.key == event.key } ?: return null
        return action.takeUnless { enableGlobal && (registered and (1 shl it.ordinal)) != 0 }
    }
}

internal fun FocusController.perform(action: TimerAction) {
    val block = journal.value.active
    when (action) {
        TimerAction.OpenTimer -> Unit
        TimerAction.StartFocus -> start(BlockKind.Focus)
        TimerAction.StartShortBreak -> start(BlockKind.ShortBreak)
        TimerAction.StartLongBreak -> start(BlockKind.LongBreak)
        TimerAction.PauseResume -> togglePause()
        TimerAction.Finish -> block?.let { finishPhase(it.id) }
        TimerAction.Cancel -> block?.let { cancelPhase(it.id) }
        TimerAction.Subtract -> adjustActiveTime(add = false)
        TimerAction.Add -> adjustActiveTime(add = true)
        TimerAction.Switch -> block?.let { finishPhase(it.id, startNext = true) }
    }
}
