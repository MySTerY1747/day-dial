package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val LocalInlineEditors = staticCompositionLocalOf { false }

@Composable
internal fun Heading(title: String, note: String? = null, compact: Boolean = false) {
    val backing = if (LocalBuiltinTheme.current == BuiltinTheme.Pride) {
        Modifier.clip(ControlShape).background(SurfaceColor).padding(horizontal = 12.dp, vertical = 3.dp)
    } else Modifier
    Column(backing, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold, letterSpacing = (-.7).sp,
            fontSize = if (compact) 27.sp else 33.sp,
            lineHeight = if (compact) 34.sp else 40.sp, color = Ink,
        ).withTheme(ThemeInterface.typography.heading, if (compact) 32 else 40))
        if (note != null) Text(note, fontSize = 14.sp, color = Muted)
    }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.themedPanel().padding(19.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp), content = content,
    )
}

@Composable
internal fun PanelTitle(title: String, supporting: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink,
        ).withTheme(ThemeInterface.typography.panelTitle, 30))
        if (supporting != null) Text(supporting, fontSize = 13.sp, color = Muted)
    }
}

@Composable
internal fun TagButton(title: String, chosen: Boolean, action: () -> Unit, modifier: Modifier = Modifier) {
    val settings = ThemeInterface
    val control = settings.chip
    val shape = control.shapeOr(LocalThemeComponents.current.chipShape)
    val paint = control.paint(selected = chosen)
    val textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
        .withTheme(settings.typography.chip, 18).withTheme(control?.label, 18)
    FilterChip(
        selected = chosen, onClick = action, label = { Text(title, maxLines = 1, style = textStyle) },
        modifier = modifier.then(paint.border(shape)), shape = shape, interactionSource = paint.source,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = paint.fill ?: Color.Transparent,
            labelColor = paint.ink ?: MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = paint.fill ?: AccentTint, selectedLabelColor = paint.ink ?: Accent,
        ),
    )
}

@Composable
internal fun Primary(text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val finish = LocalThemeComponents.current.buttonFinish
    val control = ThemeInterface.primary
    val paint = control.paint(enabled = enabled)
    val highlight = enabled && finish.hasHighlight
    val shape = control.shapeOr(ControlShape)
    val defaults = ButtonDefaults.buttonColors()
    Button(
        onClick = action, enabled = enabled, shape = shape, interactionSource = paint.source,
        modifier = modifier.heightIn(min = 47.dp)
            .then(if (highlight) Modifier.clip(shape).componentFill(finish, paint.fill ?: Accent) else Modifier)
            .then(paint.border(shape)),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (highlight) Color.Transparent else paint.fill ?: defaults.containerColor,
            contentColor = paint.ink ?: defaults.contentColor,
            disabledContainerColor = paint.fill ?: defaults.disabledContainerColor,
            disabledContentColor = paint.ink ?: defaults.disabledContentColor,
        ),
        elevation = if (finish == ThemeFinish.Raised) ButtonDefaults.buttonElevation(defaultElevation = 3.dp) else null,
    ) {
        Text(text, style = labelStyle(control?.label).let {
            if (control?.label == null && ThemeInterface.typography.button == null) {
                it.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            } else it
        })
    }
}

@Composable
internal fun Secondary(
    text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
    val control = ThemeInterface.secondary
    val paint = control.paint(enabled = enabled)
    val shape = control.shapeOr(ControlShape)
    val defaults = ButtonDefaults.outlinedButtonColors()
    OutlinedButton(
        onClick = action, enabled = enabled, modifier = modifier.heightIn(min = 44.dp).then(paint.border(shape)),
        shape = shape, contentPadding = contentPadding, interactionSource = paint.source,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = paint.fill ?: defaults.containerColor, contentColor = paint.ink ?: defaults.contentColor,
            disabledContainerColor = paint.fill ?: defaults.disabledContainerColor,
            disabledContentColor = paint.ink ?: defaults.disabledContentColor,
        ),
    ) {
        val style = labelStyle(control?.label)
        Text(text, style = if (control?.label?.weight == null && ThemeInterface.typography.button?.weight == null) {
            style.copy(fontWeight = FontWeight.Medium)
        } else style)
    }
}

@Composable
internal fun CategoryPicker(
    categories: List<Category>,
    value: String?,
    onSelect: (String?) -> Unit,
    emptyLabel: String = "No category",
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = categories.firstOrNull { it.id == value }?.name ?: emptyLabel
    val options: @Composable () -> Unit = {
        DropdownMenuItem(text = { Text(emptyLabel) }, onClick = { onSelect(null); expanded = false })
        categories.forEach { item ->
            DropdownMenuItem(
                text = { Text(if (item.archived) "${item.name} (archived)" else item.name) },
                onClick = { onSelect(item.id); expanded = false },
            )
        }
    }
    val trigger: @Composable () -> Unit = {
        OutlinedButton(
            onClick = { expanded = !expanded }, shape = ControlShape,
            modifier = Modifier.heightIn(min = 44.dp).testTag("category-picker"),
            colors = if (LocalBuiltinTheme.current == BuiltinTheme.Pride) {
                ButtonDefaults.outlinedButtonColors(containerColor = SurfaceColor)
            } else ButtonDefaults.outlinedButtonColors(),
        ) {
            Text(label, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            val tint = Accent
            Canvas(Modifier.size(8.dp, 5.dp)) {
                drawLine(tint, Offset.Zero, Offset(center.x, size.height), 1.25.dp.toPx(), StrokeCap.Round)
                drawLine(tint, Offset(center.x, size.height), Offset(size.width, 0f), 1.25.dp.toPx(), StrokeCap.Round)
            }
        }
    }
    if (LocalInlineEditors.current) {
        Column(modifier) {
            trigger()
            if (expanded) {
                Column(Modifier.widthIn(min = 156.dp, max = 260.dp).heightIn(max = 200.dp)
                    .clip(ControlShape).background(Paper).verticalScroll(rememberScrollState())) {
                    options()
                }
            }
        }
    } else {
        Box(modifier) {
            trigger()
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { options() }
        }
    }
}

// Compose web can lose its accessibility tree when a native popup is dismissed (CMP-10623).
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorPrompt(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    if (LocalInlineEditors.current) {
        Panel(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dismissButton()
                confirmButton()
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest, title = title, text = text,
            confirmButton = confirmButton, dismissButton = dismissButton,
        )
    }
}

@Composable
internal fun Confirm(title: String, message: String, action: String, close: () -> Unit, confirm: () -> Unit) {
    EditorPrompt(
        onDismissRequest = close, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = confirm) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}
