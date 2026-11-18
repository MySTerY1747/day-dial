package org.quietinterval

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

const val MINUTE_MS = 60_000L
const val MAX_MINUTES = 720
const val TIMER_STEP_MINUTES = 5

@Serializable
enum class BlockKind(val title: String) {
    Focus("Focus"), ShortBreak("Short break"), LongBreak("Long break")
}

@Serializable
data class Preferences(
    val focusMinutes: Int = 25,
    val shortMinutes: Int = 5,
    val longMinutes: Int = 20,
    val sound: Boolean = true,
    val globalShortcuts: Boolean = true,
) {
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
) {
    fun elapsed(now: Long): Long =
        carriedMillis + (runningSince?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun expired(now: Long): Boolean = elapsed(now) >= targetMillis

    fun deadline(): Long? =
        runningSince?.let { it + (targetMillis - carriedMillis).coerceAtLeast(0) }
}

@Serializable
data class Entry(
    val id: String,
    val startedAt: Long,
    val startedDay: String,
    val endedAt: Long,
    val focusedMillis: Long,
    val overtimeMillis: Long,
    val intention: String,
    val categoryId: String?,
    val note: String,
)

@Serializable
data class FocusSetup(val intention: String = "", val categoryId: String? = null)

@Serializable
data class Journal(
    val schemaVersion: Int = 1,
    val active: Block? = null,
    val entries: List<Entry> = emptyList(),
    val categories: List<Category> = emptyList(),
    val preferences: Preferences = Preferences(),
    val completedFocusBlocks: Int = 0,
    val lastFocus: FocusSetup? = null,
) {
    fun categoryName(id: String?): String =
        categories.firstOrNull { it.id == id }?.name ?: "Uncategorised"

    fun focusSetup(): FocusSetup =
        lastFocus ?: active?.takeIf { it.kind == BlockKind.Focus }?.let { FocusSetup(it.intention, it.categoryId) }
        ?: entries.lastOrNull()?.let { FocusSetup(it.intention, it.categoryId) } ?: FocusSetup()

    fun nextPhase(from: BlockKind): BlockKind = when {
        from != BlockKind.Focus -> BlockKind.Focus
        (completedFocusBlocks + 1) % 4 == 0 -> BlockKind.LongBreak
        else -> BlockKind.ShortBreak
    }
}

interface SnapshotStore {
    fun read(): String?
    fun write(snapshot: String)
}

private val journalJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }

internal fun encodeJournal(journal: Journal): String = journalJson.encodeToString(Journal.serializer(), journal)

internal fun decodeJournal(text: String?): Journal {
    val journal = text?.let { journalJson.decodeFromString<Journal>(it) } ?: Journal()
    require(journal.schemaVersion == 1) { "Unsupported journal version" }
    return journal
}

fun localDay(milliseconds: Long, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    Instant.fromEpochMilliseconds(milliseconds).toLocalDateTime(zone).date

enum class Period(val title: String) { Day("Day"), Week("Week"), Month("Month") }

data class DailyTotal(val date: LocalDate, val millis: Long)

data class Report(
    val from: LocalDate,
    val until: LocalDate,
    val days: List<DailyTotal>,
    val categoryMillis: Map<String?, Long>,
    val count: Int,
) {
    val totalMillis: Long get() = days.sumOf { it.millis }
}

fun Journal.report(on: LocalDate, period: Period, categoryId: String? = null): Report {
    val from = when (period) {
        Period.Day -> on
        Period.Week -> on.minus(DatePeriod(days = on.dayOfWeek.ordinal))
        Period.Month -> LocalDate(on.year, on.month, 1)
    }
    val until = when (period) {
        Period.Day -> from.plus(DatePeriod(days = 1))
        Period.Week -> from.plus(DatePeriod(days = 7))
        Period.Month -> from.plus(DatePeriod(months = 1))
    }
    val included = entries.filter {
        val day = LocalDate.parse(it.startedDay)
        day >= from && day < until && (categoryId == null || categoryId == it.categoryId)
    }
    val totals = included.groupBy { it.startedDay }.mapValues { (_, rows) -> rows.sumOf { it.focusedMillis } }
    val categories = included.groupBy { it.categoryId }.mapValues { (_, rows) -> rows.sumOf { it.focusedMillis } }
    val days = generateSequence(from) { it.plus(DatePeriod(days = 1)) }.takeWhile { it < until }
        .map { DailyTotal(it, totals[it.toString()] ?: 0) }.toList()
    return Report(from, until, days, categories, included.size)
}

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

data class TimerFace(val label: String, val time: String, val progress: Float, val overtime: Boolean)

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
    return TimerFace(label, time, progress, overtime)
}
