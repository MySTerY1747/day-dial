package org.quietinterval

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
        if (LocalBuiltinTheme.current == BuiltinTheme.Pride) PrideOverviewPhotos()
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
