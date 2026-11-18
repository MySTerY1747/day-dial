package org.quietinterval

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

data class Deadline(
    val blockId: String,
    val atMillis: Long,
    val kind: BlockKind,
    val sound: Boolean,
)

interface Alerts {
    val schedulesWithSystem: Boolean get() = false
    fun schedule(deadline: Deadline?) = Unit
    fun present(deadline: Deadline) = Unit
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

    @OptIn(ExperimentalUuidApi::class)
    fun start(kind: BlockKind, minutes: Int, intention: String = "", categoryId: String? = null): Boolean {
        val current = data.value
        if (current.active != null || minutes !in 1..MAX_MINUTES) return false
        val at = clock()
        val validCategory = current.categories.firstOrNull { it.id == categoryId && !it.archived }
        val block = Block(
            id = Uuid.random().toString(),
            kind = kind,
            startedAt = at,
            startedDay = localDay(at, zone()).toString(),
            runningSince = at,
            targetMillis = minutes * MINUTE_MS,
            intention = if (kind == BlockKind.Focus) intention.trim().take(160) else "",
            categoryId = if (kind == BlockKind.Focus) validCategory?.id else null,
        )
        return save(current.copy(active = block, suggestedBreak = null))
    }

    fun refresh(restoring: Boolean = false, foregroundAlert: Boolean = false) {
        val at = clock()
        time.value = at
        val deadline = pendingDeadline() ?: return
        if (at < deadline.atMillis) return
        val canClaim = restoring || foregroundAlert || !alerts.schedulesWithSystem
        if (canClaim) {
            val fresh = at - deadline.atMillis <= 30_000
            claim(deadline, deliver = !restoring && fresh)
        }
    }

    fun systemDeadline(blockId: String, atMillis: Long) {
        val deadline = pendingDeadline() ?: return
        if (deadline.blockId != blockId || deadline.atMillis != atMillis || clock() < atMillis) return
        claim(deadline, deliver = true)
    }

    fun togglePause() {
        val block = data.value.active ?: return
        val at = clock()
        if (block.kind != BlockKind.Focus && block.expired(at)) return
        val next = if (block.runningSince == null) {
            block.copy(runningSince = at)
        } else {
            block.copy(carriedMillis = block.elapsed(at), runningSince = null)
        }
        if (replaceBlock(next) && next.runningSince != null && next.expired(at)) {
            pendingDeadline()?.let { claim(it, deliver = true) }
        }
    }

    fun changeTarget(minutes: Int): Boolean {
        val block = data.value.active ?: return false
        if (minutes !in 1..MAX_MINUTES) return false
        val target = minutes * MINUTE_MS
        if (target == block.targetMillis) return true
        val at = clock()
        val alreadyAnnounced = (block.announced || alerts.schedulesWithSystem && block.expired(at)) &&
            block.elapsed(at) >= target
        if (!replaceBlock(block.copy(targetMillis = target, announced = alreadyAnnounced))) return false
        pendingDeadline()?.takeIf { it.atMillis <= at }?.let { claim(it, deliver = true) }
        return true
    }

    fun saveDraft(note: String): Boolean {
        val block = data.value.active ?: return false
        return block.kind == BlockKind.Focus && replaceBlock(block.copy(note = note.take(20_000)))
    }

    fun finish(id: String): Entry? {
        val current = data.value
        current.entries.firstOrNull { it.id == id }?.let { return it }
        val block = current.active ?: return null
        if (block.id != id || block.kind != BlockKind.Focus) return null
        val ended = clock()
        val focused = block.elapsed(ended)
        val entry = Entry(
            id, block.startedAt, block.startedDay, ended.coerceAtLeast(block.startedAt), focused,
            (focused - block.targetMillis).coerceAtLeast(0), block.intention, block.categoryId, block.note,
        )
        val completed = current.completedFocusBlocks + 1
        val suggested = if (completed % 4 == 0) BlockKind.LongBreak else BlockKind.ShortBreak
        val next = current.copy(
            active = null, entries = current.entries + entry, completedFocusBlocks = completed, suggestedBreak = suggested,
        )
        return if (save(next)) entry else null
    }

    fun dismissBreak() {
        val current = data.value
        if (current.active == null) save(current.copy(suggestedBreak = null))
    }

    fun discard(id: String) {
        val current = data.value
        if (current.active?.id == id) save(current.copy(active = null))
    }

    fun updateEntry(id: String, intention: String, categoryId: String?, note: String): Boolean {
        val current = data.value
        return save(current.copy(entries = current.entries.map {
            if (it.id == id) it.copy(intention = intention.trim().take(160), categoryId = categoryId, note = note.take(20_000))
            else it
        }))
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
        if (BlockKind.entries.any { preferences.duration(it) !in 1..MAX_MINUTES }) return false
        return save(data.value.copy(preferences = preferences))
    }

    private fun pendingDeadline(): Deadline? {
        val snapshot = data.value
        val block = snapshot.active ?: return null
        val deadline = block.deadline() ?: return null
        if (block.announced) return null
        return Deadline(block.id, deadline, block.kind, snapshot.preferences.sound)
    }

    private fun claim(deadline: Deadline, deliver: Boolean) {
        val block = data.value.active ?: return
        if (deadline != pendingDeadline() || !replaceBlock(block.copy(announced = true))) return
        if (deliver) runCatching { alerts.present(deadline) }
    }

    private fun synchronizeAlert() {
        val pending = pendingDeadline()
        runCatching { alerts.schedule(pending?.takeIf { it.atMillis > clock() }) }
    }

    private fun replaceBlock(block: Block): Boolean = save(data.value.copy(active = block))

    private fun save(next: Journal): Boolean {
        if (!readable.value) return false
        val previous = data.value
        if (next == previous) return true
        try {
            store.write(encodeJournal(next))
        } catch (_: Exception) {
            error.value = "The change could not be saved. Free up local storage or check its permissions, then retry."
            return false
        }
        data.value = next
        time.value = clock()
        error.value = null
        if (previous.active?.copy(note = "") != next.active?.copy(note = "") ||
            previous.preferences.sound != next.preferences.sound
        ) synchronizeAlert()
        return true
    }
}
