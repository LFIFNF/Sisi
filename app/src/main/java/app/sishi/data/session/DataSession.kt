package app.sishi.data.session

import android.content.Context
import android.util.AtomicFile
import androidx.room.withTransaction
import app.sishi.data.db.*
import app.sishi.data.repo.SishiRepository
import app.sishi.data.SettingsStore
import app.sishi.domain.repairNodeCycles
import app.sishi.domain.cancelIgnoredReminder
import app.sishi.domain.ignoreReminder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

data class Session(val mode: String, val epoch: String = UUID.randomUUID().toString())
data class DataSnapshot(val nodes: List<NodeEntity>, val arrangements: List<ArrangementEntity>,
    val spends: List<SpendEntity>, val names: List<NameUseEntity>, val settings: ModeSettings, val revision: Long,
    val policies: List<SlotScorePolicy> = app.sishi.domain.initialScorePolicies(arrangements),
    val suppressions: List<HistorySuppression> = emptyList(),
    val members: List<HistorySuppressionMember> = emptyList(),
    val expansions: List<HistoryExpansion> = emptyList(),
    val completions: List<NodeCompletionEntity> = emptyList(),
    val recurrences: List<RecurrenceEntity> = emptyList())

/** Compare business content; ignore node.collapsed and revision (UI-only / meta). */
fun DataSnapshot.businessKey(): DataSnapshot = copy(
    revision = 0,
    nodes = nodes.map { it.copy(collapsed = 0) }
)

internal fun recurrenceArrangementIndex(arrangements: List<ArrangementEntity>): Map<String, Set<Triple<String, String, String?>>> {
    val result = mutableMapOf<String, MutableSet<Triple<String, String, String?>>>()
    for (arrangement in arrangements) {
        val id = arrangement.sourceRecurrenceId ?: continue
        result.getOrPut(id) { mutableSetOf() }.add(
            Triple(arrangement.id, arrangement.date, arrangement.reminderWaitingSinceBefore)
        )
    }
    return result
}

class DataSession(val context: Context, private val databaseProvider: (String) -> SishiDatabase = { SishiDatabase.forMode(context, it) }) {
    private val mutex = Mutex()
    private val modeFile = AtomicFile(File(context.noBackupFilesDir, "active-mode"))
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val state = MutableStateFlow(Session(readMode()))
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val settings = MutableStateFlow(ModeSettings())
    /** Shared snapshot: one publish per business write; all UI collectors share this. */
    private val _data = MutableStateFlow<DataSnapshot?>(null)
    val data: StateFlow<DataSnapshot?> = _data.asStateFlow()
    val device = context.getSharedPreferences("sishi_device", Context.MODE_PRIVATE)
    private class Held(val owner: DataSession) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<Held>
    }
    private class TransactionHeld : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<TransactionHeld>
    }
    private fun readMode(): String = if (!modeFile.baseFile.exists() && !File(modeFile.baseFile.path + ".bak").exists()) "normal" else
        modeFile.openRead().bufferedReader().use { it.readText() }.also { require(it == "normal" || it == "test") }
    fun database(mode: String = state.value.mode) = databaseProvider(mode)
    init {
        // Blocking init on IO keeps AppContainer construction fail-fast; work is off the main thread.
        runBlocking(Dispatchers.IO) {
            initialize(state.value.mode)
            database().withTransaction { maintainMetadata(state.value.mode) }
            settings.value = database().sishiDao().settings()!!
            _data.value = snapshotUnlocked(state.value.mode)
        }
    }
    private suspend fun initialize(mode: String) {
        val db = database(mode)
        db.withTransaction {
            val dao = db.sishiDao()
            if (dao.meta()?.settingsInitialized != true) {
                val old = context.getSharedPreferences("sishi_prefs", Context.MODE_PRIVATE)
                val migrated = old.getBoolean("widget_font_v244_migrated", false)
                val percent = old.getInt("widget_font_percent", 100)
                val base = old.getInt("widget_font_base_sp", 27)
                dao.saveSettings(if (mode == "normal") ModeSettings(
                    widgetFontPercent = if (migrated) percent.takeIf { it in SettingsStore.fontPercentages } ?: 100 else SettingsStore.migratedFontPercent(percent),
                    widgetBaseSp = if (migrated) base.takeIf { it in 8..60 } ?: 27 else SettingsStore.migratedBaseSp(base),
                    nightBelongsToPrevious = old.getBoolean("night_ownership", true)
                ) else ModeSettings())
                dao.saveMeta(DatasetMeta(settingsInitialized = true))
            }
        }
    }
    suspend fun <T> access(token: Session, block: suspend () -> T): T {
        if (currentCoroutineContext()[Held]?.owner === this) {
            if (state.value != token) throw CancellationException("数据模式已改变，请重试")
            return block()
        }
        return mutex.withLock {
            if (state.value != token) throw CancellationException("数据模式已改变，请重试")
            withContext(Held(this)) { block() }
        }
    }
    suspend fun <T> transaction(token: Session, write: Boolean = true, block: suspend () -> T): T = access(token) {
        if (currentCoroutineContext()[TransactionHeld] != null) return@access block()
        withContext(NonCancellable) {
        val db = database(token.mode)
        var businessChanged = false
        var published: DataSnapshot? = null
        val result = db.withTransaction {
            val before = if (write) snapshotUnlocked(token.mode) else null
            val result = withContext(TransactionHeld()) { block() }
            if (write) maintainMetadata(token.mode, snapshotUnlocked(token.mode))
            if (before != null) markIgnoreConflicts(db.sishiDao(), before, snapshotUnlocked(token.mode))
            val after = if (write) snapshotUnlocked(token.mode) else null
            val contentChanged = write && before != null && after != null && before != after
            businessChanged = write && before != null && after != null &&
                before.businessKey() != after.businessKey()
            if (businessChanged) db.sishiDao().changed()
            if (after != null && (businessChanged || contentChanged)) {
                val revision = if (!businessChanged) after.revision else if (after.revision == Long.MAX_VALUE) {
                    requireNotNull(db.sishiDao().meta()).revision
                } else after.revision + 1
                published = after.copy(revision = revision)
            }
            result
        }
        published?.let { snap ->
            _data.value = snap
            if (businessChanged) {
                settings.value = snap.settings
                app.sishi.widget.TodayWidgetUpdater.refresh(context, "数据提交")
            }
        }
        result
        }
    }
    suspend fun snapshot(token: Session): DataSnapshot = access(token) {
        database(token.mode).withTransaction { snapshotUnlocked(token.mode) }
    }
    suspend fun expansion(token: Session, key: String, expanded: Boolean) = access(token) {
        withContext(NonCancellable) {
            database(token.mode).withTransaction {
                val d = database(token.mode).sishiDao()
                if (d.expansions().none { it.rowKey == key && it.expanded == expanded }) {
                    d.saveExpansions(listOf(HistoryExpansion(key, expanded, java.time.Instant.now().toString())))
                    d.changed()
                }
            }
            _data.value = snapshotUnlocked(token.mode)
        }
    }
    private suspend fun snapshotUnlocked(mode: String): DataSnapshot {
        val d = database(mode).sishiDao()
        return DataSnapshot(d.allNodes(), d.allArrangements(), d.allSpends(), d.allNameUses(), d.settings()!!, d.meta()!!.revision,
            d.policies(), d.suppressions(), d.suppressionMembers(), d.expansions(), d.completions(), d.allRecurrences())
    }
    private suspend fun markIgnoreConflicts(d: SishiDao, before: DataSnapshot, after: DataSnapshot) {
        val old = before.recurrences.associateBy { it.id }
        val oldBlocked = app.sishi.domain.nodeIdsBlockingRecurrence(before.nodes)
        val newBlocked = app.sishi.domain.nodeIdsBlockingRecurrence(after.nodes)
        val oldArrangements by lazy { recurrenceArrangementIndex(before.arrangements) }
        val newArrangements by lazy { recurrenceArrangementIndex(after.arrangements) }
        fun sameArrangements(id: String) = oldArrangements[id].orEmpty() == newArrangements[id].orEmpty()
        for (r in after.recurrences) {
            val previous = old[r.id]
            if (previous == null) {
                if (r.reminderIgnoreSnapshot != null) {
                    val snapshot = app.sishi.domain.IgnoreReminderSnapshot.decode(r.reminderIgnoreSnapshot)
                    d.upsertRecurrence(r.copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode()))
                }
                continue
            }
            val raw = previous.reminderIgnoreSnapshot
            val wasIgnored = previous.reminderAnchorSource == "IGNORED" && previous.lastReminderAnchorDate != null
            if (raw == null && !wasIgnored) {
                val newSnapshot = r.reminderIgnoreSnapshot?.let(app.sishi.domain.IgnoreReminderSnapshot::decode)
                if (newSnapshot != null && !newSnapshot.conflict &&
                    (runCatching { previous.ignoreReminder(java.time.LocalDate.parse(newSnapshot.date)) }.getOrNull() != r ||
                        !sameArrangements(r.id) ||
                        (previous.nodeId != null && (previous.nodeId in oldBlocked) != (previous.nodeId in newBlocked)))) {
                    d.upsertRecurrence(r.copy(reminderIgnoreSnapshot = newSnapshot.copy(conflict = true).encode()))
                }
                continue
            }
            val legacyUndo = raw == null && r.reminderIgnoreSnapshot == null &&
                r == previous.copy(lastReminderAnchorDate = null, reminderAnchorSource = "DISMISSED",
                    reminderWaitingSince = previous.lastReminderAnchorDate, reminderResetPending = false,
                    reminderWaitingUnknown = false)
            if (legacyUndo) {
                check(
                sameArrangements(r.id) &&
                    (previous.nodeId == null || (previous.nodeId in oldBlocked) == (previous.nodeId in newBlocked))
                ) { "重复提醒已有后续修改，无法撤销忽略" }
                continue
            }
            if (r.reminderIgnoreSnapshot != raw) {
                val oldSnapshot = raw?.let(app.sishi.domain.IgnoreReminderSnapshot::decode)
                val newSnapshot = r.reminderIgnoreSnapshot?.let(app.sishi.domain.IgnoreReminderSnapshot::decode)
                val undo = oldSnapshot != null && !oldSnapshot.conflict &&
                    runCatching { previous.cancelIgnoredReminder(java.time.LocalDate.parse(oldSnapshot.date)) }.getOrNull() == r
                val safeUndo = undo &&
                    sameArrangements(r.id) &&
                    (previous.nodeId == null || (previous.nodeId in oldBlocked) == (previous.nodeId in newBlocked))
                check(!undo || safeUndo) { "重复提醒已有后续修改，无法撤销忽略" }
                val newIgnore = newSnapshot != null && !newSnapshot.conflict &&
                    (oldSnapshot == null || newSnapshot.date > oldSnapshot.date) &&
                    runCatching { previous.ignoreReminder(java.time.LocalDate.parse(newSnapshot.date)) }.getOrNull() == r &&
                    sameArrangements(r.id) &&
                    (previous.nodeId == null || (previous.nodeId in oldBlocked) == (previous.nodeId in newBlocked))
                if (safeUndo || newIgnore) continue
                val snapshot = oldSnapshot ?: app.sishi.domain.IgnoreReminderSnapshot(
                    previous.lastReminderAnchorDate!!, null, null, null, false, false, legacy = true)
                d.upsertRecurrence(r.copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode()))
                continue
            }
            val relevantChange = previous.copy(reminderIgnoreSnapshot = null) != r.copy(reminderIgnoreSnapshot = null) ||
                !sameArrangements(r.id) ||
                (previous.nodeId != null && (previous.nodeId in oldBlocked) != (previous.nodeId in newBlocked))
            if (!relevantChange) continue
            val snapshot = raw?.let(app.sishi.domain.IgnoreReminderSnapshot::decode)
                ?: app.sishi.domain.IgnoreReminderSnapshot(
                    previous.lastReminderAnchorDate!!, null, null, null, false, false, legacy = true)
            d.upsertRecurrence(r.copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode()))
        }
    }
    private suspend fun maintainMetadata(mode: String, source: DataSnapshot? = null) {
        val d = database(mode).sishiDao()
        val current = source ?: snapshotUnlocked(mode)
        val repaired = repairNodeCycles(current.nodes)
        val nodeFixes = repaired.filterIndexed { index, node -> node != current.nodes[index] }
        if (nodeFixes.isNotEmpty()) d.updateNodes(nodeFixes)
        val enriched = app.sishi.domain.withSourceSnapshots(current.copy(nodes = repaired))
        val oldArrangements = current.arrangements.associateBy { it.id }
        val changed = enriched.arrangements.filter { row -> oldArrangements[row.id] != row }
        if (changed.isNotEmpty()) d.updateArrangements(changed)
        val oldEvents = current.completions.associateBy { it.id }
        val events = enriched.completions.filter { row -> oldEvents[row.id] != row }
        if (events.isNotEmpty()) d.saveCompletions(events)
        val arrangements = enriched.arrangements
        d.insertPolicies(app.sishi.domain.initialScorePolicies(arrangements, d.settings()!!.singleSlotScoreLimitEnabled))
        val rules = enriched.suppressions
        if (rules.isNotEmpty()) {
            val membershipIndex = app.sishi.domain.HistoryMembershipIndex(repaired, arrangements, enriched.completions)
            d.insertMembers(rules.flatMap(membershipIndex::matchingMembers))
        }
    }
    /** UI-only write (e.g. collapsed): no maintainMetadata / revision / widget / shared snapshot. */
    suspend fun <T> writeUi(token: Session, block: suspend () -> T): T = access(token) {
        withContext(NonCancellable) {
            database(token.mode).withTransaction { block() }
        }
    }
    fun repository(token: Session = state.value): SishiRepository {
        val db = database(token.mode)
        return SishiRepository(db.sishiDao(), db, context, this, token)
    }
    suspend fun updateSettings(token: Session, transform: (ModeSettings) -> ModeSettings) = transaction(token) {
        val dao = database(token.mode).sishiDao()
        val value = transform(dao.settings()!!)
        dao.saveSettings(value)
    }
    suspend fun exclusive(token: Session, block: suspend () -> Unit) = access(token) {
        busy.value = true
        try { block() } finally { busy.value = false }
    }
    suspend fun switch(token: Session, backup: suspend () -> Unit) = exclusive(token) {
        if (token.mode == "normal") backup()
        withContext(NonCancellable) {
        val target = if (token.mode == "normal") "test" else "normal"
        initialize(target)
        val out = modeFile.startWrite()
        try { out.write(target.toByteArray()); modeFile.finishWrite(out) }
        catch (e: Exception) { modeFile.failWrite(out); throw e }
        settings.value = database(target).sishiDao().settings()!!
        state.value = Session(target)
        _data.value = snapshotUnlocked(target)
        }
    }
    suspend fun replace(token: Session, data: DataSnapshot, beforeCommit: suspend () -> Unit = {}) = access(token) {
        withContext(NonCancellable) {
        val dao = database(token.mode).sishiDao()
        database(token.mode).withTransaction {
            clear(dao)
            dao.insertNodes(data.nodes); dao.insertArrangements(data.arrangements)
            dao.insertSpends(data.spends); data.names.forEach { dao.upsertNameUse(it) }; data.recurrences.forEach { dao.upsertRecurrence(it) }
            dao.saveSettings(data.settings); dao.changed()
            dao.insertPolicies(data.policies)
            dao.saveSuppressions(data.suppressions); dao.insertMembers(data.members); dao.saveExpansions(data.expansions)
            dao.saveCompletions(data.completions)
            maintainMetadata(token.mode)
            beforeCommit()
        }
        settings.value = data.settings
        state.value = Session(token.mode)
        _data.value = snapshotUnlocked(token.mode)
        }
    }
    suspend fun clearTest(token: Session) = transaction(token) {
        check(token.mode == "test") { "只能清空测试数据" }
        clear(database(token.mode).sishiDao())
    }
    private suspend fun clear(d: SishiDao) {
        d.clearCompletions(); d.clearArrangements(); d.clearNodes(); d.clearSpends(); d.clearNames(); d.clearRecurrences()
        d.clearPolicies(); d.clearMembers(); d.clearSuppressions(); d.clearExpansions()
    }
}
