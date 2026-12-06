package org.quietinterval

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

@Composable
internal fun ThemePicker(settings: ThemeSettings, controller: FocusController) {
    val files = LocalBackupFiles.current
    val activeId = settings.activeId
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Text("Theme", color = Ink, fontSize = 15.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        BuiltinTheme.entries.forEach { theme ->
            TagButton(theme.title, activeId == theme.id, {
                if (controller.selectTheme(theme.id)) feedback = null
            }, Modifier.testTag(theme.id))
        }
    }
    settings.imported.forEach { theme ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TagButton(theme.definition.name, activeId == theme.id, {
                if (controller.selectTheme(theme.id)) feedback = null
            }, Modifier.weight(1f))
            TextButton(onClick = {
                feedback = if (controller.removeTheme(theme.id)) null else "The theme could not be removed."
            }) {
                Text("Remove", modifier = Modifier.semantics {
                    contentDescription = "Remove ${theme.definition.name}"
                })
            }
        }
    }
    if (files != null) {
        Secondary("Import theme", enabled = !opening, action = {
            opening = true
            feedback = null
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    files.open(JsonFileKind.Theme)?.let { text ->
                        val definition = decodeTheme(text)
                        feedback = controller.importTheme(definition) ?: "Theme imported."
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: JsonFileTooLarge) {
                    feedback = "Theme files can be up to 8 KiB."
                } catch (_: Exception) {
                    feedback = "Choose a valid Day Dial theme JSON file."
                } finally {
                    opening = false
                }
            }
        })
    }
    feedback?.let { message ->
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Muted, fontSize = 13.sp)
    }
    HorizontalDivider(color = Line)
}
