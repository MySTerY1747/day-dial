package org.quietinterval

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimerPage(
    controller: FocusController, journal: Journal, now: Long, today: LocalDate, wide: Boolean, viewportHeight: Dp,
    prefersReducedMotion: () -> Boolean, openJournal: () -> Unit,
) {
    val active = journal.active
    var selected by remember { mutableStateOf(BlockKind.Focus) }
    var details by remember { mutableStateOf(false) }
    var exactDuration by remember(active?.id) { mutableStateOf(false) }
    var choosingPreset by remember(active?.id) { mutableStateOf(false) }
    val kind = active?.kind ?: selected
    val minutes = journal.preferences.duration(selected)
    val startingMillis = minutes * MINUTE_MS
    val face = active?.face(now) ?: TimerFace("Ready", timerText(startingMillis), 0f, false, startingMillis)
    val analog = journal.preferences.clockStyle == ClockStyle.Analog
    var visiblePhase by remember { mutableStateOf(active?.id) }
    val transition = remember { Animatable(0f) }
    LaunchedEffect(active?.id, journal.preferences.phaseAnimations) {
        val changed = active != null && active.id != visiblePhase
        visiblePhase = active?.id
        if (changed && journal.preferences.phaseAnimations && !prefersReducedMotion()) {
            transition.snapTo(1f)
            transition.animateTo(0f, tween(durationMillis = 400))
        } else transition.snapTo(0f)
    }
    Heading("Timer", compact = !wide)

    val controls: @Composable ColumnScope.() -> Unit = {
        if (active == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BlockKind.entries.forEach { option ->
                    TagButton(option.title, option == selected, {
                        selected = option
                        exactDuration = false
                        choosingPreset = false
                    }, Modifier.testTag("mode-${option.name}"))
                }
                if (journal.preferences.focusPresets.isNotEmpty()) {
                    TagButton("Presets", choosingPreset, { choosingPreset = !choosingPreset })
                }
            }
            if (choosingPreset) {
                FocusPresetPicker(journal.preferences.focusPresets) { preset ->
                    if (controller.applyFocusPreset(preset.name)) {
                        selected = BlockKind.Focus
                        exactDuration = false
                        choosingPreset = false
                    }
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

        val components = LocalThemeComponents.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val spacious = maxWidth >= 480.dp
            val small = maxWidth < 350.dp
            val side = if (spacious) 70.dp else if (small) 47.dp else 52.dp
            Box(
                Modifier.fillMaxWidth().themedPanel(tint, graphicEdge),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val halo = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = .13f + transition.value * .38f), Color.Transparent),
                        center = Offset(size.width * .88f, size.height * .05f),
                        radius = size.width * .52f,
                    )
                    drawRect(halo)
                    if (transition.value > 0f) {
                        drawRect(accent.copy(alpha = transition.value * .10f))
                        drawRoundRect(
                            color = accent.copy(alpha = transition.value * .65f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(components.panelRadius.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()),
                        )
                    }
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
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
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
                            Column(
                                Modifier.weight(1f).testTag("timer-value").semantics(mergeDescendants = true) {
                                    contentDescription = "${face.label}, ${face.time}"
                                }.graphicsLayer {
                                    val pulse = 1f + transition.value * .026f
                                    scaleX = pulse
                                    scaleY = pulse
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (analog) {
                                    key(selected) {
                                        AnalogDial(
                                            face, accent, tint, journal.preferences.showSecondHand,
                                            onDurationChange = if (active == null) {
                                                { controller.setStartingDuration(selected, it) }
                                            } else null,
                                        )
                                    }
                                } else {
                                    val largeDigits = face.time.length <= 6
                                    val digitSize = when {
                                        spacious && largeDigits -> 103
                                        spacious -> 74
                                        small && largeDigits -> 50
                                        small -> 37
                                        largeDigits -> 61
                                        else -> 44
                                    }
                                    val digits = ThemeInterface.typography.timerReadout
                                    Text(
                                        face.time,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            color = Ink, fontSize = digitSize.sp, lineHeight = (digitSize + 5).sp,
                                            fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum",
                                            letterSpacing = (if (spacious) -5 else -2).sp, textAlign = TextAlign.Center,
                                        ).withTheme(digits, 112),
                                        autoSize = if (digits != null || ThemeInterface.typography.font != null)
                                            TextAutoSize.StepBased(minFontSize = 24.sp,
                                                maxFontSize = (digits?.size ?: digitSize).coerceAtLeast(24).sp, stepSize = 1.sp)
                                            else null,
                                        maxLines = 1,
                                    )
                                }
                            }
                            TimeNudge(true, side, active != null || minutes < MAX_MINUTES) {
                                if (active != null) controller.adjustActiveTime(add = true)
                                else controller.setStartingDuration(selected, (minutes + TIMER_STEP_MINUTES).coerceAtMost(MAX_MINUTES))
                            }
                        }
                        val track = lerp(Line, accent, .12f)
                        TimerProgress(face.progress, track, accent)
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
                        val actionPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        val next = active.nextPhase()
                        Column(
                            Modifier.widthIn(max = 366.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { controller.finishPhase(active.id, startNext = true) },
                                    modifier = Modifier.weight(1.6f).heightIn(min = 47.dp).testTag("switch-phase")
                                        .semantics { contentDescription = next.switchLabel },
                                    shape = ControlShape,
                                    contentPadding = actionPadding,
                                ) {
                                    Text(
                                        if (next == BlockKind.ShortBreak) "Break" else next.title,
                                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                                    )
                                }
                                Secondary(
                                    if (active.runningSince == null) "Resume" else "Pause",
                                    controller::togglePause, Modifier.weight(1f).testTag("pause-resume"),
                                    contentPadding = actionPadding,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Secondary(
                                    TimerAction.Finish.label, { controller.finishPhase(active.id) },
                                    Modifier.weight(1.6f).testTag("finish"),
                                    contentPadding = actionPadding,
                                )
                                TextButton(
                                    onClick = { controller.cancelPhase(active.id) },
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("cancel-phase"),
                                    shape = ControlShape,
                                ) { Text(TimerAction.Cancel.label, color = Muted) }
                            }
                        }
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

    }
    val detailPanel: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            val setup = journal.focusSetup()
            TextButton(
                onClick = { details = !details },
                modifier = Modifier.fillMaxWidth().testTag("toggle-details"),
                shape = ControlShape, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                    journal.entries.lastOrNull { it.kind == BlockKind.Focus }?.let { entry ->
                        NoteField(entry.note, "Last focus notes") {
                            controller.updateEntry(entry.id, entry.intention, entry.categoryId, it)
                        }
                    }
                }
            }
        }
    }
    val overview = journal.preferences.showOverview
    if (wide && overview) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.9f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                controls()
                detailPanel()
            }
            Box(Modifier.weight(1f)) {
                // Leave room for the page heading and outer padding.
                val panelHeight = if (viewportHeight < Dp.Infinity) (viewportHeight - 120.dp).coerceAtLeast(500.dp) else 500.dp
                TodayOverview(controller, journal, today, now, openJournal, minimumVerticalHeight = panelHeight)
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(13.dp), content = controls)
        if (overview) TodayOverview(controller, journal, today, now, openJournal)
        detailPanel()
    }
}

@Composable
private fun TimerProgress(progress: Float, track: Color, accent: Color) {
    val components = LocalThemeComponents.current
    val segments = components.progressSegments
    Row(
        Modifier.fillMaxWidth(.79f).height(components.progressHeight.dp),
        horizontalArrangement = Arrangement.spacedBy(if (segments == 1) 0.dp else 3.dp),
    ) {
        repeat(segments) { index ->
            val fill = (progress * segments - index).coerceIn(0f, 1f)
            Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(track).testTag("timer-progress-segment")) {
                if (fill > 0f) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(accent))
                }
            }
        }
    }
}

@Composable
private fun TimeNudge(add: Boolean, width: Dp, enabled: Boolean, action: () -> Unit) {
    val control = ThemeInterface.timerAdjust
    val paint = control.paint(enabled = enabled)
    val tint = paint.ink ?: if (enabled) Accent else Muted
    val finish = LocalThemeComponents.current.buttonFinish
    val highlight = enabled && finish.hasHighlight
    val shape = control.shapeOr(ControlShape)
    val defaults = ButtonDefaults.filledTonalButtonColors()
    FilledTonalButton(
        onClick = action, enabled = enabled, interactionSource = paint.source,
        modifier = Modifier.width(width).height(if (width >= 65.dp) 69.dp else 55.dp)
            .then(if (highlight) Modifier.clip(shape).componentFill(finish, paint.fill ?: SurfaceColor) else Modifier)
            .then(paint.border(shape)).testTag(if (add) "add-time" else "subtract-time")
            .semantics { contentDescription = if (add) "Add five minutes" else "Subtract five minutes" },
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (highlight) Color.Transparent else paint.fill ?: SurfaceColor,
            contentColor = paint.ink ?: Ink, disabledContainerColor = paint.fill ?: defaults.disabledContainerColor,
            disabledContentColor = paint.ink ?: defaults.disabledContentColor,
        ),
        elevation = if (finish == ThemeFinish.Raised) ButtonDefaults.filledTonalButtonElevation(defaultElevation = 3.dp) else null,
        shape = shape, contentPadding = PaddingValues(0.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Canvas(Modifier.size(17.dp)) {
                val stroke = 1.8.dp.toPx()
                drawLine(tint, Offset(1.dp.toPx(), center.y), Offset(size.width - 1.dp.toPx(), center.y), stroke, StrokeCap.Round)
                if (add) drawLine(tint, Offset(center.x, 1.dp.toPx()), Offset(center.x, size.height - 1.dp.toPx()), stroke, StrokeCap.Round)
            }
            Text("5 min", style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
            ).withTheme(control?.label, 14), maxLines = 1)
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
        DurationField("Minutes", text, { text = it }, Modifier.fillMaxWidth().testTag("duration-input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Primary("Apply", { value?.let(save) }, enabled = value != null)
            TextButton(onClick = close) { Text("Cancel") }
        }
    }
}

@Composable
internal fun DurationField(
    label: String, text: String, update: (String) -> Unit, modifier: Modifier = Modifier, allowed: IntRange = 1..MAX_MINUTES,
) {
    OutlinedTextField(
        value = text, onValueChange = { update(it.filter { char -> char in '0'..'9' }.take(3)) },
        label = { Text(label) }, singleLine = true, modifier = modifier, shape = ControlShape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = text.isNotEmpty() && text.toIntOrNull()?.let { it in allowed } != true,
    )
}
