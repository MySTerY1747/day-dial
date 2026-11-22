package org.quietinterval

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FocusPresetPicker(presets: List<FocusPreset>, select: (FocusPreset) -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
            presets.forEach { preset ->
                DropdownMenuItem(
                    text = { PresetSummary(preset) }, onClick = { select(preset) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
internal fun FocusPresetSettings(preferences: Preferences, save: (List<FocusPreset>) -> Boolean) {
    val presets = preferences.focusPresets
    var editing by remember { mutableStateOf<FocusPreset?>(null) }
    Panel(Modifier.fillMaxWidth()) {
        PanelTitle("Focus presets", "Save starting durations you can load from the timer.")
        val original = editing
        if (original == null) {
            presets.forEach { preset ->
                HorizontalDivider(color = Line)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) { PresetSummary(preset) }
                    TextButton(
                        onClick = { editing = preset },
                        modifier = Modifier.semantics { contentDescription = "Edit ${preset.name} preset" },
                    ) { Text("Edit") }
                }
            }
            Secondary("Add preset", {
                editing = FocusPreset("", preferences.focusMinutes, preferences.shortMinutes, preferences.longMinutes)
            })
        } else {
            FocusPresetEditor(original, presets, close = { editing = null }) { edited ->
                val updated = when {
                    edited == null -> presets - original
                    original.name.isEmpty() -> presets + edited
                    else -> presets.map { if (it == original) edited else it }
                }
                if (save(updated)) editing = null
            }
        }
    }
}

@Composable
private fun PresetSummary(preset: FocusPreset) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(preset.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "${preset.focusMinutes}m focus · ${preset.shortMinutes}m break · ${preset.longMinutes}m long break",
            color = Muted, fontSize = 12.sp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusPresetEditor(
    original: FocusPreset, presets: List<FocusPreset>, close: () -> Unit, save: (FocusPreset?) -> Unit,
) {
    var name by remember(original) { mutableStateOf(original.name) }
    var focus by remember(original) { mutableStateOf(original.focusMinutes.toString()) }
    var short by remember(original) { mutableStateOf(original.shortMinutes.toString()) }
    var long by remember(original) { mutableStateOf(original.longMinutes.toString()) }
    val edited = FocusPreset(name.trim(), focus.toIntOrNull() ?: 0, short.toIntOrNull() ?: 0, long.toIntOrNull() ?: 0)
    val duplicate = presets.any { it != original && it.name.lowercase() == edited.name.lowercase() }

    OutlinedTextField(
        name, { name = it.take(MAX_PRESET_NAME_LENGTH) }, Modifier.widthIn(max = 370.dp).fillMaxWidth().testTag("preset-name"),
        label = { Text("Preset name") }, singleLine = true, shape = ControlShape, isError = duplicate,
        supportingText = if (duplicate) ({ Text("This name is already in use.") }) else null,
    )
    Text("Minutes", fontSize = 13.sp, color = Muted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DurationField("Focus", focus, { focus = it }, Modifier.width(118.dp).testTag("preset-focus"))
        DurationField("Break", short, { short = it }, Modifier.width(118.dp).testTag("preset-break"))
        DurationField("Long break", long, { long = it }, Modifier.width(118.dp).testTag("preset-long-break"))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Primary("Save preset", { save(edited) }, enabled = edited.isValid && !duplicate && edited != original)
        TextButton(onClick = close) { Text("Cancel") }
        if (original.name.isNotEmpty()) {
            TextButton(onClick = { save(null) }) { Text("Remove preset") }
        }
    }
}
