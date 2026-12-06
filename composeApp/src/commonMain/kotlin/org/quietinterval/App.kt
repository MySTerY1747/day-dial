package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

internal val LocalInlineEditors = staticCompositionLocalOf { false }

private enum class Page(val title: String) { Timer("Timer"), Journal("Journal"), Settings("Settings") }

@Composable
fun FocusHeartbeat(controller: FocusController, foregroundAlert: () -> Boolean = { false }) {
    val journal by controller.journal.collectAsState()
    val isRunning = journal.active?.runningSince != null
    val deliverInForeground by rememberUpdatedState(foregroundAlert)
    LaunchedEffect(controller, isRunning) {
        while (true) {
            controller.refresh(foregroundAlert = deliverInForeground())
            delay(if (isRunning) 225 else 3_000)
        }
    }
}

@Composable
fun QuietIntervalApp(
    controller: FocusController,
    modifier: Modifier = Modifier,
    timerRequest: Int = 0,
    keyboard: TimerKeyboard? = null,
    prefersReducedMotion: () -> Boolean = { false },
    menuBarAvailable: Boolean = false,
) {
    val journal by controller.journal.collectAsState()
    val now by controller.now.collectAsState()
    val problem by controller.problem.collectAsState()
    val ready by controller.ready.collectAsState()
    var page by remember { mutableStateOf(Page.Timer) }
    val today = remember(now / 60_000) { localDay(now) }
    LaunchedEffect(timerRequest) { if (timerRequest > 0) page = Page.Timer }

    IntervalTheme(journal.preferences.theme) {
        BoxWithConstraints(
            modifier.fillMaxSize().background(Paper).windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            ThemeBackdrop()
            val navigation = ThemeInterface.navigation
            val railWidth = navigation.railWidth.dp
            val sidebar = maxWidth >= maxOf(840.dp, railWidth + 664.dp)
            val body: @Composable (Modifier) -> Unit = { viewport ->
                key(page) {
                    BoxWithConstraints(viewport) {
                        val viewportHeight = maxHeight
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BoxWithConstraints(Modifier.widthIn(max = 1080.dp).fillMaxWidth()) {
                                val wide = maxWidth >= 750.dp
                                val margin = if (wide) 30.dp else 16.dp
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = margin)
                                        .padding(top = if (sidebar) 27.dp else 14.dp, bottom = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (wide) 19.dp else 13.dp),
                                ) {
                                    if (problem != null) {
                                        Row(
                                            Modifier.fillMaxWidth().clip(ControlShape).background(OvertimeTint).padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(problem.orEmpty(), Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                                            if (!ready) TextButton(onClick = controller::load) { Text("Retry") }
                                        }
                                    }
                                    if (ready || page == Page.Settings) when (page) {
                                        Page.Timer -> TimerPage(controller, journal, now, today, wide, viewportHeight, prefersReducedMotion) {
                                            page = Page.Journal
                                        }
                                        Page.Journal -> JournalPage(controller, journal, today, now, wide)
                                        Page.Settings -> SettingsPage(controller, journal, wide, keyboard, menuBarAvailable, ready)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (sidebar) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(railWidth).fillMaxHeight().navigationSurface().padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(17.dp),
                    ) {
                        Wordmark(Modifier.padding(vertical = 9.dp, horizontal = 3.dp))
                        Navigation(page, vertical = true) { page = it }
                    }
                    VerticalDivider(color = Line)
                    body(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().navigationSurface().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Wordmark() }
                    Box(Modifier.fillMaxWidth().navigationSurface().padding(start = 12.dp, end = 12.dp, bottom = 7.dp)) {
                        Navigation(page, vertical = false) { page = it }
                    }
                    HorizontalDivider(color = Line)
                    body(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Wordmark(modifier: Modifier = Modifier) {
    val mark = MaterialTheme.colorScheme.onPrimary
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.size(29.dp).clip(RoundedCornerShape(9.dp)).background(Accent)) {
            drawCircle(mark, size.width * .29f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            drawLine(mark, center, Offset(center.x, size.height * .30f), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(mark, center, Offset(size.width * .65f, center.y), 1.5.dp.toPx(), StrokeCap.Round)
        }
        Text(APP_NAME, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun Navigation(page: Page, vertical: Boolean, select: (Page) -> Unit) {
    val navigation = ThemeInterface.navigation
    val tiles = navigation.layout == NavLayout.Tiles
    val custom = navigation != InterfaceStyle.Default.navigation
    val item: @Composable (Page, Modifier) -> Unit = { destination, modifier ->
        val chosen = destination == page
        val tab = navigation.control
        val paint = tab.paint(selected = chosen)
        val shape = tab.shapeOr(ControlShape)
        val fill = paint.fill ?: if (chosen && navigation.selection == NavSelection.Fill) AccentTint else Color.Transparent
        val outline = paint.outline ?: Accent.takeIf { chosen && navigation.selection == NavSelection.Outline }
        val label = navigation.label ?: tab?.label
        val textStyle = MaterialTheme.typography.labelLarge.copy(
            fontSize = 14.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
        ).withTheme(label, 18).withTheme(navigation.selectedLabel.takeIf { chosen }, 18)
        val gloss = tiles && fill != Color.Transparent
        TextButton(
            onClick = { select(destination) },
            modifier = modifier.heightIn(min = navigation.itemHeight.dp)
                .testTag(destination.name.lowercase()).semantics { selected = chosen }
                .then(if (gloss) Modifier.clip(shape).componentFill(LocalThemeComponents.current.buttonFinish, fill) else Modifier)
                .then(paint.copy(outline = outline).border(shape)),
            interactionSource = paint.source,
            colors = ButtonDefaults.textButtonColors(
                containerColor = if (gloss) Color.Transparent else fill,
                contentColor = paint.ink ?: if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else Muted,
            ),
            shape = shape, contentPadding = PaddingValues(horizontal = if (vertical || !custom) 12.dp else 6.dp, vertical = if (custom) 8.dp else 0.dp),
        ) {
            if (navigation.selection == NavSelection.Bar) {
                Box(Modifier.width(3.dp).height(20.dp).clip(CircleShape).background(if (chosen) Accent else Color.Transparent))
                Spacer(Modifier.width(6.dp))
            }
            if (tiles) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PageMark(destination, navigation.iconSize)
                    Text(destination.title, style = textStyle)
                }
            } else {
                if (vertical) {
                    PageMark(destination, navigation.iconSize)
                    Spacer(Modifier.width(9.dp))
                }
                Text(destination.title, style = textStyle)
                if (vertical && navigation.layout == NavLayout.Leading) Spacer(Modifier.weight(1f))
            }
        }
    }
    if (vertical) Column(verticalArrangement = Arrangement.spacedBy(navigation.gap.dp)) {
        Page.entries.forEach { item(it, Modifier.fillMaxWidth()) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(navigation.gap.dp)) {
        Page.entries.forEach { item(it, if (custom) Modifier.weight(1f) else Modifier) }
    }
}

@Composable
private fun PageMark(page: Page, iconSize: Int) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(iconSize.dp)) {
        val width = 1.4.dp.toPx()
        when (page) {
            Page.Timer -> {
                drawCircle(tint, size.width * .40f, style = androidx.compose.ui.graphics.drawscope.Stroke(width))
                drawLine(tint, center, Offset(size.width * .5f, size.height * .25f), width, StrokeCap.Round)
                drawLine(tint, center, Offset(size.width * .68f, center.y), width, StrokeCap.Round)
            }
            Page.Journal -> {
                for (column in 0..2) {
                    val x = size.width * (.23f + .27f * column)
                    drawLine(tint, Offset(x, size.height * (.62f - .19f * column)), Offset(x, size.height * .84f), width * 1.2f, StrokeCap.Round)
                }
            }
            Page.Settings -> {
                for (row in 0..1) {
                    val y = size.height * (.34f + row * .32f)
                    drawLine(tint, Offset(size.width * .13f, y), Offset(size.width * .87f, y), width, StrokeCap.Round)
                    drawCircle(tint, width * 1.3f, Offset(size.width * (.38f + row * .24f), y))
                }
            }
        }
    }
}

@Composable
internal fun Heading(title: String, note: String? = null, compact: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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

private val monthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val weekdayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
internal fun monthName(month: Month) = monthNames[month.ordinal]
internal fun weekdayName(day: DayOfWeek) = weekdayNames[day.ordinal]
internal fun LocalDate.shortLabel() = "${day} ${monthName(month).take(3)}"
