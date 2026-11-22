package org.quietinterval

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsPage(
    controller: FocusController, journal: Journal, wide: Boolean, keyboard: TimerKeyboard?, menuBarAvailable: Boolean,
) {
    val current = journal.preferences
    var focus by remember(current.focusMinutes) { mutableStateOf(current.focusMinutes.toString()) }
    var short by remember(current.shortMinutes) { mutableStateOf(current.shortMinutes.toString()) }
    var long by remember(current.longMinutes) { mutableStateOf(current.longMinutes.toString()) }
    var sound by remember(current.sound) { mutableStateOf(current.sound) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    val values = listOf(focus.toIntOrNull(), short.toIntOrNull(), long.toIntOrNull())
    val next = if (values.all { (it ?: 0) in 1..MAX_MINUTES })
        current.copy(focusMinutes = values[0]!!, shortMinutes = values[1]!!, longMinutes = values[2]!!, sound = sound) else null

    Heading("Settings", compact = !wide)
    val timerSettings: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            PanelTitle("Timer defaults", "Duration in minutes")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DurationField("Focus", focus, { focus = it }, Modifier.weight(1f))
                DurationField("Short break", short, { short = it }, Modifier.weight(1f))
                DurationField("Long break", long, { long = it }, Modifier.weight(1f))
            }
            HorizontalDivider(color = Line)
            PreferenceToggle("Alert sound", "Play a sound when the timer reaches zero on its own.", sound) { sound = it }
            Primary(
                "Save settings", { next?.let(controller::savePreferences) }, Modifier.testTag("save-settings"),
                enabled = next != null && next != current,
            )
        }
    }
    val categories: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            PanelTitle("Categories")
            if (journal.categories.isEmpty()) Text("Group your focus blocks by project or activity.", fontSize = 14.sp, color = Muted)
            journal.categories.forEach { category ->
                HorizontalDivider(color = Line)
                Column {
                    Text(category.name, fontSize = 15.sp, color = if (category.archived) Muted else Ink)
                    Row {
                        TextButton(onClick = { editing = category }) { Text("Rename") }
                        TextButton(onClick = { controller.setArchived(category.id, !category.archived) }) {
                            Text(if (category.archived) "Restore" else "Archive")
                        }
                    }
                }
            }
            Secondary("Add category", { adding = true })
        }
    }
    if (!(LocalInlineEditors.current && (adding || editing != null))) {
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(17.dp)) {
                Box(Modifier.weight(1.25f)) { timerSettings() }
                Box(Modifier.weight(1f)) { categories() }
            }
        } else {
            timerSettings()
            categories()
        }
        FocusPresetSettings(current) { presets ->
            controller.savePreferences(controller.journal.value.preferences.copy(focusPresets = presets))
        }
        FocusGoalSettings(current.focusGoal) { controller.savePreferences(current.copy(focusGoal = it)) }
        Panel(Modifier.fillMaxWidth().testTag("appearance-settings")) {
            PanelTitle("Appearance")
            Text("Clock face", color = Ink, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ClockStyle.entries.forEach { style ->
                    TagButton(
                        style.name, style == current.clockStyle,
                        { controller.savePreferences(current.copy(clockStyle = style)) },
                        Modifier.testTag("clock-${style.name.lowercase()}"),
                    )
                }
            }
            HorizontalDivider(color = Line)
            PreferenceToggle("Show second hand", "Show a second hand on the analog clock.", current.showSecondHand) {
                controller.savePreferences(current.copy(showSecondHand = it))
            }
            PreferenceToggle("Today overview", "Show focus, breaks and recent activity beside the timer.", current.showOverview) {
                controller.savePreferences(current.copy(showOverview = it))
            }
            PreferenceToggle("Phase animations", "Briefly highlight the clock when a new phase begins.", current.phaseAnimations) {
                controller.savePreferences(current.copy(phaseAnimations = it))
            }
        }
        if (menuBarAvailable) {
            Panel(Modifier.fillMaxWidth()) {
                PanelTitle("Menu bar")
                PreferenceToggle("Timer text", "Show the time next to the dial during an active phase.", current.showMenuBarTimerText) {
                    controller.savePreferences(current.copy(showMenuBarTimerText = it))
                }
            }
        }
        Panel(Modifier.fillMaxWidth().testTag("timeline-settings")) {
            PanelTitle("Timelines")
            Text("Home timeline orientation", color = Ink, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TimelineDirection.entries.forEach { direction ->
                    TagButton(
                        direction.name, direction == current.timelineDirection,
                        { controller.savePreferences(current.copy(timelineDirection = direction)) },
                        Modifier.testTag("timeline-${direction.name.lowercase()}"),
                    )
                }
            }
            TimelineRangePicker("Home timeline length", current.homeTimeline, fullDayLabel = "24h") {
                controller.savePreferences(current.copy(homeTimeline = it))
            }
            TimelineRangePicker("Journal timeline length", current.journalTimeline, fullDayLabel = "Full day") {
                controller.savePreferences(current.copy(journalTimeline = it))
            }
        }
        if (keyboard != null) {
            KeyboardPanel(keyboard, current.globalShortcuts) {
                controller.savePreferences(current.copy(globalShortcuts = it))
            }
        }
        Text("Your journal is stored on this device.", color = Muted, fontSize = 13.sp)
    }

    if (adding || editing != null) {
        val existing = editing
        var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
        val close = { adding = false; editing = null }
        val duplicate = journal.categories.any { it.id != existing?.id && it.name.equals(name.trim(), ignoreCase = true) }
        EditorPrompt(
            onDismissRequest = close, title = { Text(if (adding) "Add category" else "Rename category") },
            text = {
                OutlinedTextField(
                    name, { name = it.take(40) }, Modifier.fillMaxWidth(),
                    label = { Text("Name") }, singleLine = true, isError = duplicate,
                    supportingText = { if (duplicate) Text("This name is already in use.") },
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && !duplicate, onClick = {
                    if (controller.saveCategory(existing?.id, name)) close()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineRangePicker(
    label: String, selected: TimelineRange, fullDayLabel: String, update: (TimelineRange) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Ink, fontSize = 15.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            TimelineRange.entries.forEach { range ->
                val name = if (range == TimelineRange.FullDay) fullDayLabel else "${range.hours}h"
                TagButton(name, range == selected, { update(range) }, Modifier.semantics {
                    contentDescription = "$label, $name"
                })
            }
        }
    }
}

@Composable
private fun PreferenceToggle(label: String, description: String, value: Boolean, update: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value, role = Role.Switch, onValueChange = update)
            .semantics { contentDescription = label }.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, fontSize = 15.sp)
            Text(description, color = Muted, fontSize = 13.sp)
        }
        Switch(checked = value, onCheckedChange = null)
    }
}


@Composable
private fun KeyboardPanel(keyboard: TimerKeyboard, enabled: Boolean, setEnabled: (Boolean) -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        PanelTitle("Keyboard shortcuts")
        if (keyboard.globalAvailable) {
            PreferenceToggle("Global timer shortcuts", "Use these keys while another app is in front.", enabled, setEnabled)
        } else {
            Text("Available while Day Dial is focused.", color = Muted, fontSize = 13.sp)
        }
        TimerAction.entries.forEach { action ->
            val local = keyboard.globalAvailable && enabled && (keyboard.registered and (1 shl action.ordinal)) == 0
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(action.label, Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                Text("Ctrl + Shift + ${action.keyLabel}", color = Accent, fontSize = 12.sp)
            }
            if (local) Text("This combination is available in the app only.", color = Muted, fontSize = 11.sp)
        }
    }
}
