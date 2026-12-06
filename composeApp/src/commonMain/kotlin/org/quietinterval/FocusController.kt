package org.quietinterval

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal const val DEADLINE_GRACE_MS = 30_000L

data class Deadline(
    val blockId: String,
    val atMillis: Long,
    val kind: BlockKind,
    val chime: Chime?,
)

interface Alerts {
    val schedulesWithSystem: Boolean get() = false
    fun schedule(deadline: Deadline?) = Unit
    fun present(deadline: Deadline) = Unit
    fun preview(chime: Chime) = Unit
}

object SilentAlerts : Alerts

/** Platform entry points call this controller on their UI thread. */
class FocusController(
    private val store: SnapshotStore,
    private val alerts: Alerts = SilentAlerts,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    private val data = MutableStateFlow(Journal())
    val journal = data.asStateFlow()
    private val time = MutableStateFlow(clock())
    val now = time.asStateFlow()
    private val error = MutableStateFlow<String?>(null)
    val problem = error.asStateFlow()
    private val readable = MutableStateFlow(false)
    val ready = readable.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (readable.value) return
        try {
            data.value = decodeJournal(store.read())
            readable.value = true
            error.value = null
        } catch (_: Exception) {
            error.value = "The local journal could not be opened. Its saved data has been kept."
            return
        }
        refresh(restoring = !alerts.schedulesWithSystem)
        synchronizeAlert()
    }

    fun start(
        kind: BlockKind,
        minutes: Int = data.value.preferences.duration(kind),
        intention: String = data.value.focusSetup().intention,
        categoryId: String? = data.value.focusSetup().categoryId,
    ): Boolean {
        val current = data.value
        if (current.active != null || minutes !in 1..MAX_MINUTES) return false
        val focus = validSetup(intention, categoryId)
        return save(current.copy(
            active = newBlock(kind, clock(), minutes, focus),
            preferences = current.preferences.withDuration(kind, minutes),
            lastFocus = if (kind == BlockKind.Focus) focus else current.focusSetup(),
        ))
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newBlock(kind: BlockKind, at: Long, minutes: Int, focus: FocusSetup): Block {
        return Block(
            id = Uuid.random().toString(),
            kind = kind,
            startedAt = at,
            startedDay = localDay(at, zone()).toString(),
            runningSince = at,
            targetMillis = minutes * MINUTE_MS,
            intention = if (kind == BlockKind.Focus) focus.intention else "",
            categoryId = if (kind == BlockKind.Focus) focus.categoryId else null,
        )
    }

    private fun validSetup(intention: String, categoryId: String?): FocusSetup {
        val category = data.value.categories.firstOrNull { it.id == categoryId && !it.archived }
        return FocusSetup(intention.trim().take(160), category?.id)
    }

    fun setFocusSetup(intention: String, categoryId: String?): Boolean {
        val current = data.value
        val focus = validSetup(intention, categoryId).copy(intention = intention.take(160))
        val active = current.active?.let { block ->
            if (block.kind == BlockKind.Focus) block.copy(intention = focus.intention, categoryId = focus.categoryId)
            else block
        }
        return save(current.copy(active = active, lastFocus = focus))
    }

    fun setStartingDuration(kind: BlockKind, minutes: Int): Boolean {
        if (data.value.active != null) return false
        return savePreferences(data.value.preferences.withDuration(kind, minutes))
    }

    fun applyFocusPreset(name: String): Boolean {
        val current = data.value
        if (current.active != null) return false
        val preset = current.preferences.focusPresets.firstOrNull { it.name == name } ?: return false
        return savePreferences(current.preferences.copy(
            focusMinutes = preset.focusMinutes, shortMinutes = preset.shortMinutes, longMinutes = preset.longMinutes,
        ))
    }

    fun refresh(restoring: Boolean = false, foregroundAlert: Boolean = false) {
        val at = clock()
        time.value = at
        val deadline = pendingDeadline() ?: return
        if (at < deadline.atMillis) return
        val canClaim = restoring || foregroundAlert || !alerts.schedulesWithSystem
        if (canClaim) {
            val fresh = at - deadline.atMillis <= DEADLINE_GRACE_MS
            claim(deadline, deliver = !restoring && fresh)
        }
    }

    fun systemDeadline(blockId: String, atMillis: Long) {
        val deadline = pendingDeadline() ?: return
        if (deadline.blockId != blockId || deadline.atMillis != atMillis || clock() < atMillis) return
        claim(deadline, deliver = true)
    }

    internal fun rearmFutureAlert() {
        val deadline = pendingDeadline()?.takeIf { it.atMillis > clock() } ?: return
        runCatching { alerts.schedule(deadline) }
    }

    fun togglePause() {
        val block = data.value.active ?: return
        val at = clock()
        val next = if (block.runningSince == null) {
            block.copy(runningSince = at)
        } else {
            val elapsed = block.elapsed(at)
            block.copy(
                carriedMillis = elapsed, runningSince = null, pastSpans = block.spans(at),
                announced = block.announced || elapsed >= block.targetMillis,
            )
        }
        replaceBlock(next)
    }

    fun adjustActiveTime(add: Boolean): Boolean {
        val block = data.value.active ?: return false
        val elapsed = block.elapsed(clock())
        val step = TIMER_STEP_MINUTES * MINUTE_MS
        val target = when {
            !add -> (block.targetMillis - step).coerceAtLeast(0)
            elapsed >= block.targetMillis -> elapsed + step
            else -> block.targetMillis + step
        }
        return setTarget(block, target, elapsed)
    }

    fun setActiveTarget(minutes: Int): Boolean {
        val block = data.value.active ?: return false
        if (minutes !in 1..MAX_MINUTES) return false
        return setTarget(block, minutes * MINUTE_MS, block.elapsed(clock()))
    }

    private fun setTarget(block: Block, target: Long, elapsed: Long): Boolean =
        replaceBlock(block.copy(targetMillis = target, announced = elapsed >= target))

    fun saveDraft(note: String): Boolean {
        val block = data.value.active ?: return false
        return block.kind == BlockKind.Focus && replaceBlock(block.copy(note = note.take(20_000)))
    }

    fun finishPhase(id: String, startNext: Boolean = false): Entry? {
        val current = data.value
        current.entries.firstOrNull { it.id == id }?.let { return it }
        val block = current.active ?: return null
        if (block.id != id) return null
        val ended = clock()
        val entry = block.asEntry(ended)
        val previousSetup = current.focusSetup()
        val setup = if (block.kind == BlockKind.Focus) FocusSetup(block.intention.trim(), block.categoryId)
            else validSetup(previousSetup.intention, previousSetup.categoryId)
        val nextBlock = if (startNext) {
            val kind = block.nextPhase()
            val next = newBlock(kind, ended, current.preferences.duration(kind), setup)
            val completedFocus = when {
                kind == BlockKind.LongBreak || next.startedDay != block.startedDay -> 0
                block.kind == BlockKind.Focus -> block.completedFocusInCycle + 1
                else -> block.completedFocusInCycle
            }
            next.copy(completedFocusInCycle = completedFocus)
        } else null
        val next = current.copy(
            active = nextBlock,
            entries = current.entries + entry,
            lastFocus = setup,
        )
        return if (save(next)) entry else null
    }

    fun cancelPhase(id: String) {
        val current = data.value
        if (current.active?.id == id) save(current.copy(active = null))
    }

    fun updateEntry(id: String, intention: String, categoryId: String?, note: String, window: TimeSpan? = null): Boolean {
        val current = data.value
        val entry = current.entries.firstOrNull { it.id == id } ?: return false
        val timed = if (window == null || window == entry.window) entry else {
            if (current.entryTimeError(window, clock(), id) != null) return false
            entry.rescheduled(window, zone())
        }
        val updated = timed.copy(intention = intention.trim().take(160), categoryId = categoryId, note = note.take(20_000))
        return save(current.copy(entries = current.entries.map { if (it.id == id) updated else it }))
    }

    @OptIn(ExperimentalUuidApi::class)
    fun addFocusEntry(window: TimeSpan, intention: String, categoryId: String?, note: String): Boolean {
        val current = data.value
        if (current.entryTimeError(window, clock()) != null) return false
        val entry = Entry(
            id = Uuid.random().toString(), startedAt = window.from, startedDay = localDay(window.from, zone()).toString(),
            endedAt = window.until, activeMillis = window.millis, overtimeMillis = 0, kind = BlockKind.Focus,
            intention = intention.trim().take(160), categoryId = categoryId, note = note.take(20_000),
            spans = listOf(window),
        )
        return save(current.copy(entries = current.entries + entry, lastFocus = current.focusSetup()))
    }

    fun deleteEntry(id: String): Boolean =
        save(data.value.copy(entries = data.value.entries.filterNot { it.id == id }))

    @OptIn(ExperimentalUuidApi::class)
    fun saveCategory(id: String?, name: String): Boolean {
        val label = name.trim().take(40)
        val current = data.value
        if (label.isBlank() || current.categories.any { it.id != id && it.name.equals(label, ignoreCase = true) }) return false
        val categories = if (id == null) {
            current.categories + Category(Uuid.random().toString(), label)
        } else {
            current.categories.map { if (it.id == id) it.copy(name = label) else it }
        }
        return save(current.copy(categories = categories))
    }

    fun setArchived(id: String, archived: Boolean) =
        save(data.value.copy(categories = data.value.categories.map { if (it.id == id) it.copy(archived = archived) else it }))

    fun savePreferences(preferences: Preferences): Boolean {
        return preferences.isValid && save(data.value.copy(preferences = preferences))
    }

    internal fun selectTheme(id: String): Boolean {
        val preferences = data.value.preferences
        if (!preferences.theme.contains(id)) return false
        return savePreferences(preferences.copy(theme = preferences.theme.copy(selectedId = id)))
    }

    @OptIn(ExperimentalUuidApi::class)
    internal fun importTheme(definition: ThemeDefinition): String? {
        val preferences = data.value.preferences
        val theme = preferences.theme
        if (!definition.isValid) return "This theme has invalid color settings."
        theme.importProblem(definition.name)?.let { return it }
        val id = "imported:${Uuid.random()}"
        val updated = ThemeSettings(id, theme.imported + ImportedTheme(id, definition))
        return if (savePreferences(preferences.copy(theme = updated))) null else "The theme could not be saved."
    }

    internal fun removeTheme(id: String): Boolean {
        val preferences = data.value.preferences
        val theme = preferences.theme
        if (theme.imported.none { it.id == id }) return false
        val selectedId = if (theme.selectedId == id) BuiltinTheme.System.id else theme.selectedId
        val updated = ThemeSettings(selectedId, theme.imported.filterNot { it.id == id })
        return savePreferences(preferences.copy(theme = updated))
    }

    internal fun exportBackup(): String {
        check(readable.value)
        return encodeBackup(data.value)
    }

    internal fun restoreBackup(backup: Journal): Boolean =
        save(backup, replaceUnreadable = true)

    internal fun previewChime(chime: Chime) {
        if (chime.volume in 1..100) runCatching { alerts.preview(chime) }
    }

    private fun pendingDeadline(): Deadline? {
        val snapshot = data.value
        val block = snapshot.active ?: return null
        val deadline = block.deadline() ?: return null
        if (block.announced) return null
        return Deadline(block.id, deadline, block.kind, snapshot.preferences.chime(block.kind))
    }

    private fun claim(deadline: Deadline, deliver: Boolean) {
        val block = data.value.active ?: return
        if (deadline != pendingDeadline() || !replaceBlock(block.copy(announced = true))) return
        if (deliver) runCatching { alerts.present(deadline) }
    }

    private fun synchronizeAlert(writeStartedAt: Long? = null) {
        val at = clock()
        val pending = pendingDeadline()?.takeIf {
            it.atMillis > at ||
                (writeStartedAt != null && it.atMillis > writeStartedAt && at - it.atMillis <= DEADLINE_GRACE_MS)
        }
        runCatching { alerts.schedule(pending) }
    }

    private fun replaceBlock(block: Block): Boolean = save(data.value.copy(active = block))

    private fun save(next: Journal, replaceUnreadable: Boolean = false): Boolean {
        val wasReady = readable.value
        if (!wasReady && !replaceUnreadable) return false
        if (wasReady && next == data.value) return true
        if (next.entries !== data.value.entries && !next.entries.fitsFocusCalendar()) {
            error.value = "The recorded focus ranges are too long to calculate daily goals."
            return false
        }
        val oldDeadline = pendingDeadline()
        val writeStartedAt = clock()
        try {
            store.write(encodeJournal(next))
        } catch (_: Exception) {
            error.value = "The change could not be saved. Free up local storage or check its permissions, then retry."
            return false
        }
        data.value = next
        time.value = clock()
        error.value = null
        if (!wasReady) readable.value = true
        if (!wasReady || oldDeadline != pendingDeadline()) synchronizeAlert(writeStartedAt)
        return true
    }
}
