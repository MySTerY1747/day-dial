package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

internal val Paper = Color(0xFFF4F2EA)
internal val SurfaceColor = Color(0xFFFFFDF6)
internal val Ink = Color(0xFF252F28)
internal val Muted = Color(0xFF58655B)
internal val Fern = Color(0xFF305742)
internal val SoftFern = Color(0xFFE4EBDF)
internal val Line = Color(0xFFDADFD2)
internal val Rose = Color(0xFF895025)
internal val SoftRose = Color(0xFFF4E6D7)
internal val CardShape = RoundedCornerShape(22.dp)
internal val ControlShape = RoundedCornerShape(12.dp)

private val Colors = lightColorScheme(
    primary = Fern, onPrimary = Color.White, primaryContainer = SoftFern, onPrimaryContainer = Ink,
    background = Paper, onBackground = Ink, surface = SurfaceColor, onSurface = Ink,
    surfaceVariant = SoftFern, onSurfaceVariant = Muted, outline = Color(0xFF879587), outlineVariant = Line,
    secondary = Fern, onSecondary = Color.White, secondaryContainer = SoftFern, onSecondaryContainer = Ink,
    surfaceContainer = SurfaceColor, surfaceContainerHigh = Paper, error = Color(0xFF9B372B),
)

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
fun QuietIntervalApp(controller: FocusController, modifier: Modifier = Modifier) {
    val journal by controller.journal.collectAsState()
    val now by controller.now.collectAsState()
    val problem by controller.problem.collectAsState()
    val ready by controller.ready.collectAsState()
    var page by remember { mutableStateOf(Page.Timer) }
    val today = remember(now / 60_000) { localDay(now) }

    MaterialTheme(colorScheme = Colors, shapes = Shapes(medium = ControlShape, large = CardShape)) {
        Column(
            modifier.fillMaxSize().background(Paper).windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                val compact = maxWidth < 580.dp
                Column {
                    Row(
                        Modifier.fillMaxWidth().height(68.dp).padding(horizontal = if (compact) 20.dp else 34.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IntervalMark()
                        Spacer(Modifier.width(11.dp))
                        Text("Quiet Interval", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        if (!compact) {
                            Spacer(Modifier.weight(1f))
                            Navigation(page) { page = it }
                        }
                    }
                    if (compact) {
                        Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp)) {
                            Navigation(page) { page = it }
                        }
                    }
                    HorizontalDivider(color = Line)
                }
            }
            key(page) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BoxWithConstraints(Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        val wide = maxWidth >= 800.dp
                        val margin = if (wide) 36.dp else 18.dp
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = margin).padding(top = if (wide) 30.dp else 19.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(if (wide) 20.dp else 15.dp),
                        ) {
                            if (problem != null) {
                                Row(
                                    Modifier.fillMaxWidth().clip(ControlShape).background(SoftRose).padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(problem.orEmpty(), Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                                    if (!ready) TextButton(onClick = controller::load) { Text("Retry") }
                                }
                            }
                            if (ready) when (page) {
                                Page.Timer -> TimerPage(controller, journal, now, today, wide) { page = Page.Journal }
                                Page.Journal -> JournalPage(controller, journal, today, wide)
                                Page.Settings -> SettingsPage(controller, journal, wide)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntervalMark() {
    Canvas(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(Fern)) {
        val center = this.center
        drawCircle(Color(0xFFE4EAD6), size.width * .29f, style = androidx.compose.ui.graphics.drawscope.Stroke(size.width * .045f))
        drawLine(
            Color(0xFFE4EAD6), center, Offset(center.x, size.height * .27f),
            strokeWidth = size.width * .047f, cap = StrokeCap.Round,
        )
        drawLine(
            Color(0xFFE4EAD6), center, Offset(size.width * .65f, center.y),
            strokeWidth = size.width * .047f, cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun Navigation(page: Page, select: (Page) -> Unit) {
    Row(Modifier.clip(CircleShape).background(Color(0xFFE9EBE2)).padding(3.dp)) {
        Page.entries.forEach { item ->
            TextButton(
                onClick = { select(item) },
                modifier = Modifier.heightIn(min = 40.dp).testTag(item.name.lowercase()),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = if (item == page) SurfaceColor else Color.Transparent,
                    contentColor = if (item == page) Fern else Muted,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) { Text(item.title, fontSize = 14.sp, fontWeight = if (item == page) FontWeight.SemiBold else FontWeight.Medium) }
        }
    }
}

@Composable
internal fun Heading(title: String, note: String? = null, compact: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = TextStyle(
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal,
            fontSize = if (compact) 36.sp else 48.sp,
            lineHeight = if (compact) 41.sp else 54.sp, color = Ink,
        ))
        if (note != null) Text(note, fontSize = 14.sp, color = Muted)
    }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(CardShape).background(SurfaceColor).border(1.dp, Line, CardShape).padding(19.dp),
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
        modifier = modifier, shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftFern, selectedLabelColor = Fern),
    )
}

@Composable
internal fun Primary(text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = action, modifier = modifier.heightIn(min = 47.dp), enabled = enabled, shape = ControlShape) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Secondary(text: String, action: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = action, enabled = enabled, modifier = modifier.heightIn(min = 44.dp), shape = ControlShape) {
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
            Canvas(Modifier.size(8.dp, 5.dp)) {
                drawLine(Fern, Offset.Zero, Offset(center.x, size.height), 1.25.dp.toPx(), StrokeCap.Round)
                drawLine(Fern, Offset(center.x, size.height), Offset(size.width, 0f), 1.25.dp.toPx(), StrokeCap.Round)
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
