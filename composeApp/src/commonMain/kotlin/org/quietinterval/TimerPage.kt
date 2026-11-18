package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimerPage(
    controller: FocusController, journal: Journal, now: Long, today: LocalDate, wide: Boolean, openJournal: () -> Unit,
) {
    val active = journal.active
    var kind by remember { mutableStateOf(BlockKind.Focus) }
    var minutes by remember(kind, journal.preferences) { mutableStateOf(journal.preferences.duration(kind)) }
    var intention by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var breathe by remember { mutableStateOf(false) }
    var adjust by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var reflecting by remember { mutableStateOf<Entry?>(null) }

    val face = active?.face(now) ?: TimerFace(kind.title, timerText(minutes * MINUTE_MS), 0f, false)
    val start = {
        if (kind == BlockKind.Focus && journal.preferences.breathe) {
            breathe = true
        } else {
            controller.start(kind, minutes, intention, category)
        }
        Unit
    }
    val finish = {
        if (active != null) {
            if (active.kind == BlockKind.Focus) {
                controller.finish(active.id)?.let { reflecting = it }
            } else {
                controller.discard(active.id)
                kind = BlockKind.Focus
            }
        }
    }

    val setUp: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            OutlinedTextField(
                value = intention, onValueChange = { intention = it.take(160) },
                modifier = Modifier.fillMaxWidth().testTag("intention"),
                label = { Text("What will you work on?") },
                placeholder = { Text("e.g. Outline the next chapter") }, singleLine = true,
                shape = ControlShape,
            )
            CategoryPicker(journal.categories.filterNot { it.archived }, category, { category = it })
            val recent = journal.recentIntentions()
            if (recent.isNotEmpty()) {
                Text("Recent intentions", fontSize = 12.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    recent.forEach { entry ->
                        TagButton(entry.intention.take(30), entry.intention == intention, {
                            intention = entry.intention
                            category = entry.categoryId
                        })
                    }
                }
            }
        }
    }

    Heading("Focus timer", "${weekdayName(today.dayOfWeek)}, ${today.day} ${monthName(today.month)}", !wide)

    val timer: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = if (wide) 4.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 11.dp),
            ) {
                if (active == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        BlockKind.entries.forEach { mode ->
                            TagButton(mode.title, mode == kind, { kind = mode })
                        }
                    }
                    if (!wide && kind == BlockKind.Focus) setUp()
                } else if (active.kind == BlockKind.Focus) {
                    Text(active.intention.ifBlank { "Untitled focus" }, fontSize = 19.sp, color = Ink, fontWeight = FontWeight.Medium)
                } else {
                    Text(active.kind.title, fontSize = 19.sp, color = Ink, fontWeight = FontWeight.Medium)
                }

                TimerDial(face, wide)

                if (active == null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedButton(
                            onClick = { minutes = (minutes - 5).coerceAtLeast(1) },
                            shape = CircleShape, modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        ) { Text("−5 min") }
                        TextButton(onClick = { adjust = true }, modifier = Modifier.testTag("duration")) {
                            Text("$minutes min", color = Fern, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { minutes = (minutes + 5).coerceAtMost(MAX_MINUTES) },
                            shape = CircleShape, modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        ) { Text("+5 min") }
                    }
                    Primary(
                        if (kind == BlockKind.Focus) "Start focus" else "Start break",
                        start, Modifier.widthIn(max = 320.dp).fillMaxWidth().testTag("start"),
                    )
                } else {
                    val done = active.kind != BlockKind.Focus && active.expired(now)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!done) Secondary(
                            if (active.runningSince == null) "Resume" else "Pause",
                            controller::togglePause, Modifier.weight(1f, fill = false).testTag("pause-resume"),
                        )
                        Primary(
                            if (active.kind == BlockKind.Focus) "Finish focus" else if (done) "Done" else "End break",
                            finish, Modifier.weight(1f, fill = false).testTag("finish"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!done) TextButton(onClick = { adjust = true }) { Text("Adjust duration") }
                        if (active.kind == BlockKind.Focus) TextButton(onClick = { discard = true }) { Text("Discard") }
                    }
                }
            }
        }
    }

    val details: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            val nextBreak = journal.suggestedBreak
            if (active == null && nextBreak != null) {
                Panel(Modifier.fillMaxWidth()) {
                    PanelTitle("Focus saved", "${journal.preferences.duration(nextBreak)} min · ${nextBreak.title}")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Primary("Start break", { controller.start(nextBreak, journal.preferences.duration(nextBreak)) })
                        TextButton(onClick = controller::dismissBreak) { Text("Skip break") }
                    }
                    journal.entries.lastOrNull()?.let { last ->
                        TextButton(onClick = {
                            intention = last.intention
                            category = last.categoryId
                            if (journal.preferences.breathe) {
                                kind = BlockKind.Focus
                                minutes = journal.preferences.focusMinutes
                                breathe = true
                            } else controller.start(BlockKind.Focus, journal.preferences.focusMinutes, intention, category)
                        }) { Text("Repeat last focus") }
                    }
                }
            }
            if (active?.kind == BlockKind.Focus) {
                Panel(Modifier.fillMaxWidth()) {
                    PanelTitle("Session notes")
                    OutlinedTextField(
                        value = active.note, onValueChange = { controller.saveDraft(it) },
                        modifier = Modifier.fillMaxWidth().testTag("focus-note"), minLines = 3, maxLines = 7,
                        placeholder = { Text("What’s worth remembering?") },
                    )
                }
            } else if (active == null && wide && kind == BlockKind.Focus) {
                Panel(Modifier.fillMaxWidth()) {
                    PanelTitle("Intention")
                    setUp()
                }
            }
            val report = remember(journal.entries, today) { journal.report(today, Period.Day) }
            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Today’s focus", fontSize = 14.sp, color = Muted, fontWeight = FontWeight.Medium)
                        Text(focusTime(report.totalMillis), fontFamily = FontFamily.Serif, fontSize = 40.sp, color = Ink)
                        Text("${report.count} ${if (report.count == 1) "focus block" else "focus blocks"}", fontSize = 13.sp, color = Muted)
                    }
                    TextButton(onClick = openJournal) { Text("View journal") }
                }
            }
        }
    }

    val showInlineEditor = LocalInlineEditors.current && (breathe || adjust || discard || reflecting != null)
    if (!showInlineEditor) {
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(17.dp)) {
                Box(Modifier.weight(1.45f)) { timer() }
                Box(Modifier.weight(1f)) { details() }
            }
        } else {
            timer()
            details()
        }
    }

    if (breathe) {
        val startFocus: () -> Unit = {
            breathe = false
            controller.start(BlockKind.Focus, minutes, intention, category)
        }
        LaunchedEffect(Unit) {
            delay(5_000)
            startFocus()
        }
        EditorPrompt(
            onDismissRequest = { breathe = false },
            title = { Text("Take a breath") },
            text = { Text("Breathe in slowly, then let it out.") },
            confirmButton = { Button(onClick = startFocus) { Text("Start now") } },
            dismissButton = { TextButton(onClick = { breathe = false }) { Text("Cancel") } },
        )
    }

    if (adjust) {
        val current = active?.targetMillis?.div(MINUTE_MS)?.toInt() ?: minutes
        DurationDialog(current, { adjust = false }) {
            if (active == null) {
                minutes = it
                adjust = false
            } else if (controller.changeTarget(it)) adjust = false
        }
    }

    if (discard && active != null) Confirm(
        "Discard this focus block?", "The time and notes from this block will be cleared.", "Discard",
        { discard = false }, { controller.discard(active.id); discard = false },
    )

    reflecting?.let { entry ->
        var note by remember(entry.id) { mutableStateOf(entry.note) }
        EditorPrompt(
            onDismissRequest = { reflecting = null },
            title = { Text("Reflect on your focus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("${focusTime(entry.focusedMillis)} saved to your journal.")
                    OutlinedTextField(
                        note, { note = it.take(20_000) }, Modifier.fillMaxWidth(),
                        placeholder = { Text("What did you get done?") }, minLines = 3, maxLines = 6,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (controller.updateEntry(entry.id, entry.intention, entry.categoryId, note)) reflecting = null
                }) { Text("Save reflection") }
            },
            dismissButton = { TextButton(onClick = { reflecting = null }) { Text("Skip reflection") } },
        )
    }
}

@Composable
private fun TimerDial(face: TimerFace, wide: Boolean) {
    val accent = if (face.overtime) Rose else Fern
    Box(
        Modifier.size(if (wide) 282.dp else 238.dp).testTag("timer-dial"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            drawCircle(if (face.overtime) SoftRose.copy(alpha = .42f) else SoftFern.copy(alpha = .35f), radius * .83f)
            repeat(60) { tick ->
                val angle = tick * PI / 30 - PI / 2
                val vector = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                val isFive = tick % 5 == 0
                drawLine(
                    if (isFive) Muted.copy(alpha = .65f) else Line,
                    center + vector * (radius * if (isFive) .894f else .917f),
                    center + vector * (radius * .95f),
                    strokeWidth = if (isFive) 1.7.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val arcRadius = radius * .842f
            val arcSize = Size(arcRadius * 2, arcRadius * 2)
            val arcOrigin = center - Offset(arcRadius, arcRadius)
            drawCircle(Line, arcRadius, style = Stroke(2.dp.toPx()))
            if (face.progress > 0f) drawArc(
                accent, -90f, face.progress * 360f, false, arcOrigin, arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${face.label}, ${face.time}" },
        ) {
            Box(Modifier.clip(CircleShape).background(if (face.overtime) SoftRose else SoftFern).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(face.label, fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                face.time, color = Ink, fontFamily = FontFamily.Monospace,
                fontSize = if (face.time.length > 6) 37.sp else if (wide) 57.sp else 48.sp,
                lineHeight = 64.sp, letterSpacing = (-2).sp, maxLines = 1,
            )
        }
    }
}

@Composable
private fun DurationDialog(minutes: Int, close: () -> Unit, save: (Int) -> Unit) {
    var text by remember { mutableStateOf(minutes.toString()) }
    val valid = text.toIntOrNull()?.takeIf { it in 1..MAX_MINUTES }
    EditorPrompt(
        onDismissRequest = close,
        title = { Text("Set duration") },
        text = { MinuteField("Minutes", text, { text = it }, Modifier.fillMaxWidth().testTag("duration-input")) },
        confirmButton = { TextButton(enabled = valid != null, onClick = { valid?.let(save) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}

@Composable
internal fun MinuteField(label: String, text: String, update: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = text, onValueChange = { update(it.filter { char -> char in '0'..'9' }.take(3)) },
        label = { Text(label) }, singleLine = true, modifier = modifier, shape = ControlShape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = text.isNotEmpty() && (text.toIntOrNull() ?: 0) !in 1..MAX_MINUTES,
    )
}
