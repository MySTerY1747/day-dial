package org.quietinterval

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

const val APP_NAME = "Day Dial"
const val MINUTE_MS = 60_000L
const val MAX_MINUTES = 720
const val TIMER_STEP_MINUTES = 5
internal const val MAX_PRESET_NAME_LENGTH = 40

@Serializable
enum class BlockKind(val title: String) {
    Focus("Focus"), ShortBreak("Short break"), LongBreak("Long break")
}

@Serializable
enum class ClockStyle { Analog, Digital }

@Serializable
enum class TimelineDirection { Horizontal, Vertical }

@Serializable
enum class JournalDayLayout { Timeline, Agenda }

@Serializable
enum class TimelineRange(val hours: Int) {
    OneHour(1), TwoHours(2), FourHours(4), EightHours(8), TwelveHours(12), FullDay(24);

    val millis: Long get() = hours * 60 * MINUTE_MS
}

@Serializable
data class FocusPreset(val name: String, val focusMinutes: Int, val shortMinutes: Int, val longMinutes: Int) {
    internal val isValid: Boolean
        get() = name.isNotBlank() && name == name.trim() && name.length <= MAX_PRESET_NAME_LENGTH &&
            focusMinutes in 1..MAX_MINUTES && shortMinutes in 1..MAX_MINUTES && longMinutes in 1..MAX_MINUTES
}

@Serializable
data class Preferences(
    val focusMinutes: Int = 25,
    val shortMinutes: Int = 5,
    val longMinutes: Int = 20,
    val sound: Boolean = true,
    val globalShortcuts: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.Analog,
    val showSecondHand: Boolean = false,
    val showOverview: Boolean = true,
    val phaseAnimations: Boolean = true,
    val timelineDirection: TimelineDirection = TimelineDirection.Vertical,
    val homeTimeline: TimelineRange = TimelineRange.FourHours,
    val journalTimeline: TimelineRange = TimelineRange.FullDay,
    val journalDayLayout: JournalDayLayout = JournalDayLayout.Timeline,
    val focusGoal: FocusGoal? = null,
    val focusPresets: List<FocusPreset> = emptyList(),
    val showMenuBarTimerText: Boolean = true,
    val focusChime: Chime = Chime(),
    val breakChime: Chime = Chime(),
    val theme: ThemeSettings = ThemeSettings(),
) {
    internal val isValid: Boolean get() =
        BlockKind.entries.all { duration(it) in 1..MAX_MINUTES } &&
            focusGoal?.isValid != false &&
            focusPresets.all { it.isValid } &&
            focusPresets.distinctBy { it.name.lowercase() }.size == focusPresets.size &&
            focusChime.volume in 0..100 && breakChime.volume in 0..100 && theme.isValid

    internal fun chime(kind: BlockKind): Chime? =
        (if (kind == BlockKind.Focus) focusChime else breakChime).takeIf { sound && it.volume in 1..100 }

    fun duration(kind: BlockKind): Int = when (kind) {
        BlockKind.Focus -> focusMinutes
        BlockKind.ShortBreak -> shortMinutes
        BlockKind.LongBreak -> longMinutes
    }

    fun withDuration(kind: BlockKind, minutes: Int): Preferences = when (kind) {
        BlockKind.Focus -> copy(focusMinutes = minutes)
        BlockKind.ShortBreak -> copy(shortMinutes = minutes)
        BlockKind.LongBreak -> copy(longMinutes = minutes)
    }
}

@Serializable
data class Category(val id: String, val name: String, val archived: Boolean = false)

@Serializable
data class TimeSpan(val from: Long, val until: Long) {
    val millis: Long get() = (until - from).coerceAtLeast(0)

    fun overlap(other: TimeSpan): TimeSpan =
        TimeSpan(maxOf(from, other.from), minOf(until, other.until))

    internal fun overlapMillis(other: TimeSpan): Long =
        (minOf(until, other.until) - maxOf(from, other.from)).coerceAtLeast(0)
}

@Serializable
data class Block(
    val id: String,
    val kind: BlockKind,
    val startedAt: Long,
    val startedDay: String,
    val runningSince: Long?,
    val carriedMillis: Long = 0,
    val targetMillis: Long,
    val intention: String = "",
    val categoryId: String? = null,
    val note: String = "",
    val announced: Boolean = false,
    val pastSpans: List<TimeSpan> = emptyList(),
    val completedFocusInCycle: Int = 0,
) {
    internal fun nextPhase(): BlockKind = when {
        kind != BlockKind.Focus -> BlockKind.Focus
        completedFocusInCycle == 3 -> BlockKind.LongBreak
        else -> BlockKind.ShortBreak
    }

    fun elapsed(now: Long): Long =
        carriedMillis + (runningSince?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun deadline(): Long? =
        runningSince?.let { it + (targetMillis - carriedMillis).coerceAtLeast(0) }

    fun spans(now: Long): List<TimeSpan> =
        if (runningSince != null && runningSince < now) pastSpans + TimeSpan(runningSince, now) else pastSpans

    fun asEntry(now: Long): Entry {
        val active = elapsed(now)
        val segments = spans(now)
        return Entry(
            id = id, startedAt = startedAt, startedDay = startedDay, endedAt = now.coerceAtLeast(startedAt),
            activeMillis = active, overtimeMillis = (active - targetMillis).coerceAtLeast(0),
            intention = intention.trim(), categoryId = categoryId, note = note, kind = kind,
            spans = segments.takeIf { it.sumOf(TimeSpan::millis) == active },
        )
    }
}

@Serializable
data class Entry(
    val id: String,
    val startedAt: Long,
    val startedDay: String,
    val endedAt: Long,
    @SerialName("focusedMillis") val activeMillis: Long,
    val overtimeMillis: Long,
    val intention: String,
    val categoryId: String?,
    val note: String,
    val kind: BlockKind = BlockKind.Focus,
    val spans: List<TimeSpan>? = null,
) {
    fun plotSpans(): List<TimeSpan> = spans ?: listOf(TimeSpan(startedAt, endedAt))
}

@Serializable
data class FocusSetup(val intention: String = "", val categoryId: String? = null)

@Serializable
data class Journal(
    @Required val schemaVersion: Int = 2,
    val active: Block? = null,
    val entries: List<Entry> = emptyList(),
    val categories: List<Category> = emptyList(),
    val preferences: Preferences = Preferences(),
    val lastFocus: FocusSetup? = null,
) {
    fun categoryName(id: String?): String =
        categories.firstOrNull { it.id == id }?.name ?: "Uncategorised"

    fun focusSetup(): FocusSetup =
        lastFocus ?: active?.takeIf { it.kind == BlockKind.Focus }?.let { FocusSetup(it.intention, it.categoryId) }
        ?: entries.lastOrNull { it.kind == BlockKind.Focus }?.let { FocusSetup(it.intention, it.categoryId) } ?: FocusSetup()
}

interface SnapshotStore {
    fun read(): String?
    fun write(snapshot: String)
}

internal val journalJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }

internal fun encodeJournal(journal: Journal): String = journalJson.encodeToString(Journal.serializer(), journal)

internal fun decodeJournal(text: String?): Journal =
    (text?.let { journalJson.decodeFromString<Journal>(it) } ?: Journal()).currentSchema()

internal fun Journal.currentSchema(): Journal {
    require(schemaVersion in 1..2) { "Unsupported journal version" }
    require(preferences.isValid) { "Invalid journal preferences" }
    require(active == null || active.completedFocusInCycle in 0..3) { "Invalid focus cycle progress" }
    require(entries.fitsFocusCalendar()) { "Focus history exceeds the supported calendar range" }
    return copy(schemaVersion = 2)
}

fun localDay(milliseconds: Long, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    Instant.fromEpochMilliseconds(milliseconds).toLocalDateTime(zone).date

fun timerText(milliseconds: Long, roundUp: Boolean = false): String {
    val seconds = (milliseconds.coerceAtLeast(0) + if (roundUp) 999 else 0) / 1_000
    val hours = seconds / 3_600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$remainder" else "$minutes:$remainder"
}

fun focusTime(milliseconds: Long): String {
    val seconds = milliseconds / 1_000
    return buildList {
        if (seconds >= 3_600) add("${seconds / 3_600}h")
        if (seconds / 60 % 60 > 0) add("${seconds / 60 % 60}m")
        if (seconds % 60 > 0 || isEmpty()) add("${seconds % 60}s")
    }.joinToString(" ")
}

data class TimerFace(val label: String, val time: String, val progress: Float, val overtime: Boolean, val millis: Long)

fun Block.face(now: Long): TimerFace {
    val elapsed = elapsed(now)
    val left = targetMillis - elapsed
    val overtime = left <= 0
    val label = when {
        runningSince == null -> if (overtime) "Paused in overtime" else "Paused"
        overtime -> "Overtime"
        else -> kind.title
    }
    val time = if (overtime) "+${timerText(-left)}" else timerText(left, roundUp = true)
    val progress = if (overtime) 1f else (elapsed.toDouble() / targetMillis).toFloat()
    return TimerFace(label, time, progress, overtime, if (overtime) -left else left)
}
