package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimerPage(controller: FocusController, journal: Journal, now: Long, today: LocalDate, wide: Boolean) {
    val active = journal.active
    var selected by remember { mutableStateOf(BlockKind.Focus) }
    var details by remember { mutableStateOf(false) }
    var exactDuration by remember(active?.id) { mutableStateOf(false) }
    val kind = active?.kind ?: selected
    val minutes = journal.preferences.duration(selected)
    val face = active?.face(now) ?: TimerFace("Ready", timerText(minutes * MINUTE_MS), 0f, false)
    val next = journal.nextPhase(kind)
    val todayReport = remember(journal.entries, today) { journal.report(today, Period.Day) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Heading("Timer", compact = !wide)
        Text("Today  ${focusTime(todayReport.totalMillis)}", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }

    if (active == null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            BlockKind.entries.forEach { option ->
                TagButton(option.title, option == selected, {
                    selected = option
                    exactDuration = false
                }, Modifier.testTag("mode-${option.name}"))
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val tint = when {
        face.overtime -> OvertimeTint
        kind != BlockKind.Focus -> colors.tertiaryContainer
        else -> AccentTint
    }
    val accent = when {
        face.overtime -> OvertimeAccent
        kind != BlockKind.Focus -> colors.tertiary
        else -> Accent
    }
    val graphicEdge = lerp(Line, accent, .25f)

    BoxWithConstraints(Modifier.fillMaxWidth().clip(CardShape)) {
        val spacious = maxWidth >= 550.dp
        val small = maxWidth < 350.dp
        val side = if (spacious) 70.dp else if (small) 47.dp else 52.dp
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(tint, SurfaceColor, SurfaceColor)))
                .border(1.dp, graphicEdge, CardShape),
        ) {
            Canvas(Modifier.matchParentSize()) {
                val halo = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .13f), Color.Transparent),
                    center = Offset(size.width * .88f, size.height * .05f),
                    radius = size.width * .52f,
                )
                drawRect(halo)
                if (spacious) {
                    repeat(3) { line ->
                        val x = size.width * (.82f + line * .048f)
                        drawLine(
                            accent.copy(alpha = .10f), Offset(x, 0f),
                            Offset(x - size.width * .20f, size.height),
                            1.dp.toPx(),
                        )
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = if (spacious) 30.dp else 13.dp)
                    .padding(top = if (spacious) 24.dp else 17.dp, bottom = if (spacious) 27.dp else 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (spacious) 20.dp else 14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.clip(CircleShape).background(tint)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                        Text(kind.title, color = accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    if (active != null) {
                        Text(
                            if (face.label == kind.title) "Running" else face.label,
                            Modifier.padding(start = 9.dp), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (spacious && active != null) Text("Next · ${next.title}", color = Muted, fontSize = 13.sp)
                }

                Column(
                    Modifier.widthIn(max = 660.dp).fillMaxWidth()
                        .padding(vertical = if (spacious) 10.dp else 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (spacious) 13.dp else 9.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = if (spacious) 12.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (spacious) 18.dp else 4.dp),
                    ) {
                        TimeNudge(false, side, active != null || minutes > 1) {
                            if (active != null) controller.adjustActiveTime(add = false)
                            else controller.setStartingDuration(selected, (minutes - TIMER_STEP_MINUTES).coerceAtLeast(1))
                        }
                        val largeDigits = face.time.length <= 6
                        val digitSize = when {
                            spacious && largeDigits -> 115
                            spacious -> 83
                            small && largeDigits -> 50
                            small -> 37
                            largeDigits -> 61
                            else -> 44
                        }
                        Text(
                            face.time,
                            Modifier.weight(1f).testTag("timer-value").semantics {
                                contentDescription = "${face.label}, ${face.time}"
                            },
                            style = TextStyle(
                                color = Ink, fontSize = digitSize.sp, lineHeight = (digitSize + 5).sp,
                                fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum",
                                letterSpacing = (if (spacious) -5 else -2).sp, textAlign = TextAlign.Center,
                            ),
                            maxLines = 1,
                        )
                        TimeNudge(true, side, active != null || minutes < MAX_MINUTES) {
                            if (active != null) controller.adjustActiveTime(add = true)
                            else controller.setStartingDuration(selected, (minutes + TIMER_STEP_MINUTES).coerceAtMost(MAX_MINUTES))
                        }
                    }
                    val track = lerp(Line, accent, .12f)
                    Box(Modifier.fillMaxWidth(.79f).height(6.dp).clip(CircleShape).background(track)) {
                        if (face.progress > 0f) {
                            Box(Modifier.fillMaxWidth(face.progress).fillMaxHeight().clip(CircleShape).background(accent))
                        }
                    }
                    if (active == null) {
                        if (!exactDuration) {
                            TextButton(
                                onClick = { exactDuration = true }, modifier = Modifier.testTag("set-duration"),
                            ) { Text("Set duration", color = Muted, fontSize = 13.sp) }
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(.84f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${focusTime(active.elapsed(now))} elapsed", color = Muted, fontSize = 12.sp)
                            Text(
                                "${focusTime(active.targetMillis)} target", color = Muted, fontSize = 12.sp,
                            )
                        }
                    }
                }

                if (active == null) {
                    Primary(
                        if (kind == BlockKind.Focus) "Start focus" else "Start break",
                        { controller.start(kind) },
                        Modifier.widthIn(max = 260.dp).fillMaxWidth().testTag("start"),
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Primary(
                            if (kind == BlockKind.Focus) "Finish focus" else "Finish break",
                            { controller.finishPhase(active.id) },
                            Modifier.testTag("finish"),
                        )
                        Secondary(
                            if (active.runningSince == null) "Resume" else "Pause",
                            controller::togglePause, Modifier.testTag("pause-resume"),
                        )
                        TextButton(
                            onClick = { controller.cancelPhase(active.id) },
                            modifier = Modifier.heightIn(min = 45.dp).testTag("cancel-phase"),
                        ) { Text("Cancel", color = Muted) }
                    }
                    if (!spacious) Text("Next · ${next.title}", color = Muted, fontSize = 13.sp)
                }
            }
        }
    }

    if (exactDuration) {
        val current = active?.targetMillis?.div(MINUTE_MS)?.coerceIn(1, MAX_MINUTES.toLong())?.toInt() ?: minutes
        EditDuration(current, active != null, { exactDuration = false }) {
            val saved = if (active == null) controller.setStartingDuration(selected, it) else controller.setActiveTarget(it)
            if (saved) exactDuration = false
        }
    }

    Panel(Modifier.fillMaxWidth()) {
        val setup = journal.focusSetup()
        TextButton(
            onClick = { details = !details },
            modifier = Modifier.fillMaxWidth().testTag("toggle-details"),
            shape = ControlShape, contentPadding = PaddingValues(horizontal = 0.dp),
        ) {
            Text("Session details", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(if (details) "Hide" else "Show", color = Muted, fontSize = 13.sp)
        }
        if (details) {
            val liveFocus = active?.takeIf { it.kind == BlockKind.Focus }
            val title = liveFocus?.intention ?: setup.intention
            val category = liveFocus?.categoryId ?: setup.categoryId
            OutlinedTextField(
                value = title, onValueChange = { controller.setFocusSetup(it, category) },
                modifier = Modifier.fillMaxWidth().testTag("intention"),
                label = { Text(if (active != null && liveFocus == null) "Next focus intention" else "Intention") },
                singleLine = true, shape = ControlShape,
            )
            CategoryPicker(journal.categories.filterNot { it.archived }, category, { controller.setFocusSetup(title, it) })
            if (active != null && !exactDuration) TextButton(onClick = { exactDuration = true }) { Text("Set exact target") }
            if (liveFocus != null) {
                NoteField(liveFocus.note, "Notes") { controller.saveDraft(it) }
            } else if (active != null) {
                journal.entries.lastOrNull()?.let { entry ->
                    NoteField(entry.note, "Last focus notes") {
                        controller.updateEntry(entry.id, entry.intention, entry.categoryId, it)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeNudge(add: Boolean, width: Dp, enabled: Boolean, action: () -> Unit) {
    val tint = if (enabled) Accent else Muted
    FilledTonalButton(
        onClick = action, enabled = enabled,
        modifier = Modifier.width(width).height(if (width >= 65.dp) 69.dp else 55.dp)
            .testTag(if (add) "add-time" else "subtract-time")
            .semantics { contentDescription = if (add) "Add five minutes" else "Subtract five minutes" },
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = SurfaceColor, contentColor = Ink),
        shape = ControlShape, contentPadding = PaddingValues(0.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Canvas(Modifier.size(17.dp)) {
                val stroke = 1.8.dp.toPx()
                drawLine(tint, Offset(1.dp.toPx(), center.y), Offset(size.width - 1.dp.toPx(), center.y), stroke, StrokeCap.Round)
                if (add) drawLine(tint, Offset(center.x, 1.dp.toPx()), Offset(center.x, size.height - 1.dp.toPx()), stroke, StrokeCap.Round)
            }
            Text("5 min", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun NoteField(note: String, label: String, update: (String) -> Unit) {
    OutlinedTextField(
        note, update, Modifier.fillMaxWidth().testTag("focus-note"),
        label = { Text(label) }, minLines = 2, maxLines = 5, shape = ControlShape,
    )
}

@Composable
private fun EditDuration(minutes: Int, isActive: Boolean, close: () -> Unit, save: (Int) -> Unit) {
    var text by remember { mutableStateOf(minutes.toString()) }
    val value = text.toIntOrNull()?.takeIf { it in 1..MAX_MINUTES }
    Panel(Modifier.widthIn(max = 390.dp).fillMaxWidth()) {
        PanelTitle(if (isActive) "Set exact target" else "Set starting duration")
        MinuteField("Minutes", text, { text = it }, Modifier.fillMaxWidth().testTag("duration-input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Primary("Apply", { value?.let(save) }, enabled = value != null)
            TextButton(onClick = close) { Text("Cancel") }
        }
    }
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
