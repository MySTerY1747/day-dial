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
import androidx.compose.ui.text.TextStyle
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
            val sidebar = maxWidth >= 840.dp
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
                        Modifier.width(176.dp).fillMaxHeight().navigationSurface().padding(13.dp),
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
    val item: @Composable (Page) -> Unit = { destination ->
        val chosen = destination == page
        TextButton(
            onClick = { select(destination) },
            modifier = (if (vertical) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = 43.dp).testTag(destination.name.lowercase()),
            colors = ButtonDefaults.textButtonColors(
                containerColor = if (chosen) AccentTint else Color.Transparent,
                contentColor = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else Muted,
            ),
            shape = ControlShape, contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            if (vertical) {
                PageMark(destination)
                Spacer(Modifier.width(9.dp))
            }
            Text(destination.title, fontSize = 14.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium)
            if (vertical) Spacer(Modifier.weight(1f))
        }
    }
    if (vertical) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Page.entries.forEach { item(it) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Page.entries.forEach { item(it) }
    }
}

@Composable
private fun PageMark(page: Page) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(17.dp)) {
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
        Text(title, style = TextStyle(
            fontWeight = FontWeight.SemiBold, letterSpacing = (-.7).sp,
            fontSize = if (compact) 27.sp else 33.sp,
            lineHeight = if (compact) 34.sp else 40.sp, color = Ink,
        ))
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
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        if (supporting != null) Text(supporting, fontSize = 13.sp, color = Muted)
    }
}

@Composable
internal fun TagButton(title: String, chosen: Boolean, action: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = chosen, onClick = action, label = { Text(title, maxLines = 1, fontSize = 13.sp) },
        modifier = modifier, shape = LocalThemeComponents.current.chipShape,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentTint, selectedLabelColor = Accent),
    )
}

@Composable
internal fun Primary(text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val finish = LocalThemeComponents.current.buttonFinish
    val highlight = enabled && finish.hasHighlight
    val shape = ControlShape
    Button(
        onClick = action, enabled = enabled, shape = shape,
        modifier = modifier.heightIn(min = 47.dp)
            .then(if (highlight) Modifier.clip(shape).componentFill(finish, Accent) else Modifier),
        colors = if (highlight) ButtonDefaults.buttonColors(containerColor = Color.Transparent)
            else ButtonDefaults.buttonColors(),
        elevation = if (finish == ThemeFinish.Raised) ButtonDefaults.buttonElevation(defaultElevation = 3.dp) else null,
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Secondary(
    text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
    OutlinedButton(
        onClick = action, enabled = enabled, modifier = modifier.heightIn(min = 44.dp),
        shape = ControlShape, contentPadding = contentPadding,
    ) {
        Text(text, fontWeight = FontWeight.Medium)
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
