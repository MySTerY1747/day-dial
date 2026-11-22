package org.quietinterval

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun ChimeSettings(current: Preferences, controller: FocusController) {
    var enabled by remember(current.sound) { mutableStateOf(current.sound) }
    var focus by remember(current.focusChime) { mutableStateOf(current.focusChime) }
    var rest by remember(current.breakChime) { mutableStateOf(current.breakChime) }
    Panel(Modifier.fillMaxWidth()) {
        PanelTitle("Chimes")
        PreferenceToggle("Alert sound", "Play a chime when the timer reaches zero on its own.", enabled) { enabled = it }
        HorizontalDivider(color = Line)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 610.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    ChimeOptions("Focus", focus, { focus = it }, controller::previewChime, Modifier.weight(1f))
                    ChimeOptions("Break", rest, { rest = it }, controller::previewChime, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChimeOptions("Focus", focus, { focus = it }, controller::previewChime)
                    HorizontalDivider(color = Line)
                    ChimeOptions("Break", rest, { rest = it }, controller::previewChime)
                }
            }
        }
        Primary(
            "Save chimes",
            { controller.savePreferences(controller.journal.value.preferences.copy(sound = enabled, focusChime = focus, breakChime = rest)) },
            enabled = enabled != current.sound || focus != current.focusChime || rest != current.breakChime,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChimeOptions(
    phase: String, chime: Chime, update: (Chime) -> Unit, preview: (Chime) -> Unit, modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("$phase chime", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ChimeTone.entries.forEach { tone ->
                TagButton(tone.title, tone == chime.tone, { update(chime.copy(tone = tone)) }, Modifier.semantics {
                    contentDescription = "$phase chime, ${tone.title}"
                })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Slider(
                chime.volume.toFloat(), { update(chime.copy(volume = it.roundToInt())) },
                Modifier.weight(1f).semantics { contentDescription = "$phase chime volume" },
                valueRange = 0f..100f, steps = 9,
            )
            Text(if (chime.volume == 0) "Muted" else "${chime.volume}%", color = Muted, fontSize = 13.sp)
        }
        TextButton(
            onClick = { preview(chime) }, enabled = chime.volume > 0,
            modifier = Modifier.semantics { contentDescription = "Preview ${phase.lowercase()} chime" },
        ) { Text("Preview") }
    }
}
