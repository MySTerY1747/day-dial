package org.quietinterval

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

@Composable
internal fun BestFocusHours(hours: List<FocusHour>, through: LocalDate) {
    Panel(Modifier.fillMaxWidth().testTag("best-hours")) {
        PanelTitle("Best hours", "Typical uninterrupted focus by start hour · 28 days through ${through.shortLabel()}")
        if (hours.isEmpty()) {
            Text("Log focus starting in the same hour on at least two days to see a pattern.", color = Muted, fontSize = 14.sp)
        } else {
            val peak = hours.first().medianMillis
            for (hour in hours) {
                val start = hour.hour.toString().padStart(2, '0')
                val end = (hour.hour + 1).toString().padStart(2, '0')
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("$start:00–$end:00", Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(focusTime(hour.medianMillis), color = Accent, fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Line)) {
                        Box(Modifier.fillMaxWidth((hour.medianMillis.toDouble() / peak).toFloat()).fillMaxHeight().background(Accent))
                    }
                    Text("${hour.stretches} stretches across ${hour.days} days", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
internal fun JournalDayChart(days: List<DailyTotal>, today: LocalDate, calendar: Boolean, openDay: (LocalDate) -> Unit) {
    val peak = (days.maxOfOrNull { it.totalMillis } ?: 0).coerceAtLeast(1)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TimelineLegend("Focus", Accent)
        TimelineLegend("Breaks", MaterialTheme.colorScheme.tertiary)
    }
    if (calendar) {
        val leading = days.first().date.dayOfWeek.ordinal
        val cells = List<DailyTotal?>(leading) { null } + days
        Column(Modifier.fillMaxWidth().testTag("month-calendar"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.entries.forEach { day ->
                    Text(
                        weekdayName(day).take(3), Modifier.weight(1f), color = Muted,
                        fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center,
                    )
                }
            }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { index ->
                        val day = week.getOrNull(index)
                        if (day == null) Spacer(Modifier.weight(1f)) else Column(
                            Modifier.weight(1f).heightIn(min = 48.dp).clip(ControlShape)
                                .background(if (day.date == today) AccentTint else MaterialTheme.colorScheme.surfaceVariant)
                                .dayLink(day, today, openDay).padding(horizontal = 5.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(day.date.day.toString(), color = if (day.date <= today) Ink else Muted, fontSize = 13.sp)
                            DayBar(day, peak, Modifier.fillMaxWidth().height(5.dp))
                        }
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxWidth().testTag("week-bars"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { day ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(ControlShape)
                        .dayLink(day, today, openDay).padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(weekdayName(day.date.dayOfWeek).take(3), Modifier.width(36.dp), fontSize = 13.sp, color = Ink)
                    DayBar(day, peak, Modifier.weight(1f).height(8.dp))
                    Text(
                        focusTime(day.totalMillis), Modifier.widthIn(min = 44.dp, max = 97.dp),
                        color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

private fun Modifier.dayLink(day: DailyTotal, today: LocalDate, openDay: (LocalDate) -> Unit) =
    semantics {
        contentDescription = "${day.date.shortLabel()}, focus ${focusTime(day.focusMillis)}, breaks ${focusTime(day.breakMillis)}"
    }.clickable(enabled = day.date <= today, role = Role.Button) { openDay(day.date) }

@Composable
private fun DayBar(day: DailyTotal, peak: Long, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(Line)) {
        if (day.totalMillis > 0) {
            Row(Modifier.fillMaxWidth((day.totalMillis.toDouble() / peak).toFloat()).fillMaxHeight()) {
                if (day.focusMillis > 0) Box(Modifier.weight(day.focusMillis.toFloat()).fillMaxHeight().background(Accent))
                if (day.breakMillis > 0) Box(
                    Modifier.weight(day.breakMillis.toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.tertiary),
                )
            }
        }
    }
}
