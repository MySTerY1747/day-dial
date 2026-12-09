package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@Composable
internal fun TodayOverview(
    controller: FocusController, journal: Journal, today: LocalDate, now: Long, openJournal: () -> Unit,
    minimumVerticalHeight: Dp = 0.dp,
) {
    val second = now / 1_000 * 1_000
    val zone = remember(today) { TimeZone.currentSystemDefault() }
    val live = second.takeIf { journal.active != null }
    val todayReport = remember(journal.entries, journal.active, today, zone, live) {
        journal.report(today, Period.Day, zone = zone, now = live)
    }
    val entries = remember(journal.entries, journal.active, live) { journal.visibleEntries(now = live) }
    val range = journal.preferences.homeTimeline
    val direction = journal.preferences.timelineDirection
    val expand = direction == TimelineDirection.Vertical && minimumVerticalHeight > 0.dp
    val panelSize = if (expand) Modifier.heightIn(min = minimumVerticalHeight) else Modifier
    val style = ThemeInterface.overview
    Panel(Modifier.fillMaxWidth().then(panelSize).testTag("today-overview")) {
        val title: @Composable () -> Unit = {
            Text("Today", color = Ink, style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            ).withTheme(ThemeInterface.typography.panelTitle, 30).withTheme(style.title, 30))
        }
        val action: @Composable () -> Unit = { OverviewAction(style, openJournal) }
        if (style.header == OverviewHeader.Stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                title()
                action()
                HorizontalDivider(color = Line)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) { title() }
                action()
            }
        }
        val totals: @Composable (Modifier) -> Unit = { modifier ->
            PhaseTotal("Focus", todayReport.focusMillis, Accent, AccentTint, modifier, overview = style)
            PhaseTotal("Breaks", todayReport.breakMillis, MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.tertiaryContainer, modifier, overview = style)
        }
        if (style.totals == TotalsLayout.Rows) {
            Column(verticalArrangement = Arrangement.spacedBy(style.gap.dp)) { totals(Modifier.fillMaxWidth()) }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(style.gap.dp)) {
                totals(Modifier.weight(1f))
            }
        }
        TodayFocusGoal(journal, today, second, zone)
        Text(
            if (range.hours == 1) "Last hour" else "Last ${range.hours} hours",
            color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
        PhaseTimeline(
            entries, TimeSpan(second - range.millis, second), zone, direction, "Now",
            verticalPlot = if (expand) Modifier.weight(1f) else Modifier.height(154.dp),
            liveEntryId = journal.active?.id, overview = style,
        ) { edit ->
            val current = controller.journal.value
            val entry = current.entries.firstOrNull { it.id == edit.entry.id && it.window == edit.entry.window }
            if (entry == null) "This entry changed. Try again." else {
                current.entryTimeError(edit.window, controller.now.value, entry.id) ?:
                    if (controller.updateEntry(entry.id, entry.intention, entry.categoryId, entry.note, edit.window)) null
                    else "The entry could not be saved. Try again."
            }
        }
    }
}

@Composable
private fun OverviewAction(style: OverviewStyle, openJournal: () -> Unit) {
    val paint = style.action.paint()
    val shape = style.action.shapeOr(MaterialTheme.shapes.extraLarge)
    TextButton(
        onClick = openJournal, modifier = Modifier.heightIn(min = 44.dp).then(paint.border(shape)),
        shape = shape, interactionSource = paint.source,
        colors = ButtonDefaults.textButtonColors(containerColor = paint.fill ?: Color.Transparent, contentColor = paint.ink ?: Accent),
    ) {
        Text("Open journal", style = labelStyle(style.actionLabel ?: style.action?.label, 18))
    }
}

@Composable
internal fun PhaseTotal(
    name: String, millis: Long, color: Color, tint: Color, modifier: Modifier = Modifier, comparison: String? = null,
    overview: OverviewStyle = OverviewStyle.Default,
) {
    val typography = MaterialTheme.typography
    val shape = ControlShape
    val compact = overview.totals == TotalsLayout.Rows
    val tiles = overview.totals == TotalsLayout.Tiles
    val label: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(overview.markerSize.dp).clip(CircleShape).background(color))
            Text(name, color = color, style = typography.bodyLarge.copy(
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            ).withTheme(overview.totalLabel, 20))
        }
    }
    val duration: @Composable (Modifier) -> Unit = { textModifier ->
        BoxWithConstraints(textModifier) {
            val text = focusTime(millis)
            val preferredSize = overview.duration?.size ?: if (compact) 19 else 27
            val widthLimit = (maxWidth.value / (text.length * .68f)).toInt().coerceAtLeast(11)
            Text(
                text, modifier = Modifier.fillMaxWidth(), color = Ink,
                textAlign = when {
                    compact -> TextAlign.End
                    tiles -> TextAlign.Center
                    else -> TextAlign.Start
                },
                style = typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
                    .withTheme(overview.duration),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp,
                    maxFontSize = minOf(preferredSize, widthLimit).coerceAtLeast(11).sp, stepSize = 1.sp),
            )
        }
    }
    val container = modifier.clip(shape).componentFill(overview.tileFinish, tint)
        .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 12.dp)
    if (compact) {
        Row(container, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { label() }
            duration(Modifier.weight(1.25f))
        }
    } else {
        Column(container, verticalArrangement = Arrangement.spacedBy(if (tiles) 9.dp else 5.dp),
            horizontalAlignment = if (tiles) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (tiles) duration(Modifier)
            label()
            if (!tiles) duration(Modifier)
            if (comparison != null) Text(comparison, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun PhaseTimeline(
    entries: List<Entry>, window: TimeSpan, zone: TimeZone, direction: TimelineDirection, lastLabel: String? = null,
    verticalPlot: Modifier = Modifier.height(154.dp), liveEntryId: String? = null,
    overview: OverviewStyle = OverviewStyle.Default,
    onReschedule: ((TimelineDrag) -> String?)? = null,
) {
    var drag by remember(direction) { mutableStateOf<TimelineDrag?>(null) }
    var editError by remember(direction) { mutableStateOf<String?>(null) }
    val visibleTime = drag?.viewport ?: window
    val marks = remember(entries, visibleTime, drag, zone) {
        val moved = drag
        buildList {
            for (original in entries) {
                val entry = if (moved?.entry?.id == original.id) original.rescheduled(moved.window, zone) else original
                for (span in entry.plotSpans()) {
                    if (span.overlapMillis(visibleTime) > 0) add(TimelineMark(entry, span.overlap(visibleTime)))
                }
            }
        }.sortedWith(compareBy<TimelineMark> { it.entry.spans != null }.thenBy { it.span.from })
    }
    val dragInput = if (onReschedule == null) Modifier else timelineDragModifier(
        direction, window, marks, liveEntryId,
        show = { drag = it; if (it != null) editError = null },
        save = { editError = onReschedule(it) },
    )
    val ink = Accent
    val rest = MaterialTheme.colorScheme.tertiary
    val grid = Line
    val vertical = direction == TimelineDirection.Vertical
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TimelineLegend("Focus", ink, overview)
        TimelineLegend("Break", rest, overview)
    }
    val plot: @Composable (Modifier) -> Unit = { modifier ->
        Canvas(
            modifier.then(dragInput).testTag("phase-timeline").semantics {
                contentDescription = "${direction.name} focus and break timeline, ${marks.size} activity segments"
            },
        ) {
            val length = if (vertical) size.height else size.width
            val breadth = if (vertical) size.width else size.height
            if (length < 1f || breadth < 1f) return@Canvas
            val thickness = minOf((overview.trackWidth?.dp ?: if (vertical) 26.dp else 12.dp).toPx(), breadth)
            val cross = (breadth - thickness) / 2
            fun pixel(time: Long) = visibleTime.timelinePixel(time, length)
            fun point(time: Float, across: Float): Offset =
                if (vertical) Offset(across, time) else Offset(time, across)
            fun trackSize(span: Float): Size = if (vertical) Size(thickness, span) else Size(span, thickness)
            for (tick in 0..4) {
                val at = (length - 1f).coerceAtLeast(0f) * tick / 4
                when (overview.guides) {
                    TimelineGuides.Grid -> drawLine(grid, point(at, 0f), point(at, breadth), 1.dp.toPx())
                    TimelineGuides.Ticks -> drawLine(grid, point(at, 0f), point(at, minOf(10.dp.toPx(), breadth)), 2.dp.toPx())
                    TimelineGuides.None -> Unit
                }
            }
            val track = Rect(point(0f, cross), trackSize(length))
            val radius = CornerRadius(if (overview.roundTrack) thickness / 2 else 0f)
            drawRoundRect(grid, track.topLeft, track.size, radius)
            val clip = Path().apply { addRoundRect(RoundRect(track, radius)) }
            clipPath(clip) {
                marks.forEach { mark ->
                    val at = pixel(mark.span.from).coerceAtMost(length - 1f)
                    val end = pixel(mark.span.until).coerceIn(at + 1f, length)
                    val color = if (mark.entry.kind == BlockKind.Focus) ink else rest
                    drawRect(if (mark.entry.spans == null) lerp(grid, color, .5f) else color, point(at, cross), trackSize(end - at))
                }
            }
        }
    }
    val labels: @Composable () -> Unit = {
        for (tick in 0..4 step (if (vertical) 1 else 2)) {
            val time = visibleTime.from + visibleTime.millis * tick / 4
            val label = if (tick == 4) lastLabel ?: clockLabel(time, zone) else clockLabel(time, zone)
            Text(label, color = Muted, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
                .withTheme(overview.timelineLabel, 16))
        }
    }
    if (vertical) {
        Row(Modifier.fillMaxWidth().then(verticalPlot), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) { labels() }
            plot(Modifier.weight(1f).fillMaxHeight().padding(vertical = 7.dp))
        }
    } else {
        plot(Modifier.fillMaxWidth().height(29.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { labels() }
    }
    if (marks.isEmpty()) Text("No activity in this time window.", color = Muted, fontSize = 12.sp)
    if (onReschedule != null && (drag != null || editError != null || marks.any { it.entry.id != liveEntryId })) {
        val changed = drag
        Text(
            editError ?: if (changed == null) "Drag to move. Drag an edge to resize."
                else "${clockLabel(changed.window.from, zone)} – ${clockLabel(changed.window.until, zone)}",
            color = if (editError == null) Muted else MaterialTheme.colorScheme.error, fontSize = 12.sp,
        )
    }
}

@Composable
internal fun TimelineLegend(title: String, tint: Color, overview: OverviewStyle = OverviewStyle.Default) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(overview.markerSize.dp).clip(CircleShape).background(tint))
        Text(title, color = Muted, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            .withTheme(overview.timelineLabel, 16))
    }
}
