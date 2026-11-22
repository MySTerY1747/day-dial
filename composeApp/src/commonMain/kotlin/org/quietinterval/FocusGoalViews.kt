package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

private val everyDay = DayOfWeek.entries.toSet()
private val weekdays = everyDay - setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

private enum class GoalSchedule(val title: String) {
    EveryDay("Every day"), Weekdays("Weekdays"), Custom("Custom");
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FocusGoalSettings(goal: FocusGoal?, save: (FocusGoal?) -> Unit) {
    val minutes = goal?.minutes ?: 60
    var hoursText by remember(goal) { mutableStateOf((minutes / 60).toString()) }
    var minutesText by remember(goal) { mutableStateOf((minutes % 60).toString()) }
    var schedule by remember(goal) {
        mutableStateOf(when (goal?.days) {
            null, everyDay -> GoalSchedule.EveryDay
            weekdays -> GoalSchedule.Weekdays
            else -> GoalSchedule.Custom
        })
    }
    var customDays by remember(goal) { mutableStateOf(goal?.days ?: everyDay) }
    val days = when (schedule) {
        GoalSchedule.EveryDay -> everyDay
        GoalSchedule.Weekdays -> weekdays
        GoalSchedule.Custom -> customDays
    }
    val hours = hoursText.ifEmpty { "0" }.toIntOrNull()
    val remainder = minutesText.ifEmpty { "0" }.toIntOrNull()
    val draft = if (hours != null && hours in 0..MAX_FOCUS_GOAL_HOURS && remainder != null && remainder in 0..59)
        FocusGoal(hours * 60 + remainder, days).takeIf { it.isValid } else null

    Panel(Modifier.fillMaxWidth().testTag("focus-goal-settings")) {
        PanelTitle("Focus goal", "Choose how much focus time to log on each scheduled day.")
        Row(Modifier.widthIn(max = 330.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DurationField("Hours", hoursText, { hoursText = it }, Modifier.weight(1f).testTag("goal-hours"), 0..MAX_FOCUS_GOAL_HOURS)
            DurationField("Minutes", minutesText, { minutesText = it }, Modifier.weight(1f).testTag("goal-minutes"), 0..59)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            GoalSchedule.entries.forEach { option ->
                TagButton(option.title, schedule == option, {
                    if (option == GoalSchedule.Custom && schedule != option) customDays = days
                    schedule = option
                })
            }
        }
        if (schedule == GoalSchedule.Custom) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DayOfWeek.entries.forEach { day ->
                    TagButton(weekdayName(day).take(3), day in days, {
                        customDays = if (day in customDays) customDays - day else customDays + day
                    }, Modifier.semantics { contentDescription = weekdayName(day) })
                }
            }
        }
        if (draft == null) {
            Text(
                if (days.isEmpty()) "Select at least one day." else "Enter a goal from 1 minute to 24 hours.",
                color = Muted, fontSize = 13.sp,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
            Primary("Save goal", { draft?.let(save) }, enabled = draft != null && draft != goal)
            if (goal != null) TextButton(onClick = { save(null) }) { Text("Turn off goal") }
        }
    }
}

@Composable
internal fun TodayFocusGoal(journal: Journal, today: LocalDate, now: Long, zone: TimeZone) {
    val goal = journal.preferences.focusGoal?.takeIf { it.isValid } ?: return
    val completed = remember(journal.entries, zone) { journal.entries.focusByDay(zone) }
    val active = journal.active?.takeIf { it.kind == BlockKind.Focus }
    val second = now / 1_000 * 1_000
    val live = if (active == null) emptyMap() else remember(active, second, zone) {
        listOf(active.asEntry(second)).focusByDay(zone)
    }
    val progress = remember(goal, today, completed, live) {
        goal.progress(today) { (completed[it] ?: 0) + (live[it] ?: 0) }
    }
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        Modifier.fillMaxWidth().clip(ControlShape).background(AccentTint).padding(12.dp).testTag("focus-goal-progress"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Canvas(Modifier.size(34.dp).clip(ControlShape).background(contentColor.copy(alpha = .09f)).padding(7.dp)) {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    contentColor, topLeft = Offset(size.width * .12f, size.height * .24f),
                    size = Size(size.width * .76f, size.height * .63f),
                    cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(stroke),
                )
                drawLine(
                    contentColor, Offset(size.width * .12f, size.height * .46f),
                    Offset(size.width * .88f, size.height * .46f), stroke,
                )
                for (fraction in listOf(.33f, .67f)) {
                    val x = size.width * fraction
                    drawLine(contentColor, Offset(x, size.height * .14f), Offset(x, size.height * .31f), stroke, StrokeCap.Round)
                }
            }
            Text(
                "${progress.streak}-day streak", Modifier.semantics { heading() },
                color = contentColor, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Focus goal", Modifier.weight(1f), color = contentColor, fontSize = 12.sp)
            Text(
                if (progress.scheduledToday) "${focusTime(progress.focusedToday)} of ${focusTime(goal.targetMillis)}" else "Rest day",
                Modifier.weight(1.7f), color = contentColor, fontSize = 12.sp, textAlign = TextAlign.End,
            )
        }
        if (progress.scheduledToday) {
            val fraction = (progress.focusedToday.toDouble() / goal.targetMillis).coerceIn(0.0, 1.0).toFloat()
            LinearProgressIndicator(
                progress = { fraction }, modifier = Modifier.fillMaxWidth(),
                color = Accent, trackColor = contentColor.copy(alpha = .18f),
            )
        }
    }
}
