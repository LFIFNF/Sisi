package app.sishi.data.repo

import android.content.Context
import app.sishi.data.SettingsStore
import app.sishi.domain.*
import app.sishi.data.db.NodeCompletionEntity
import app.sishi.data.session.DataSnapshot
import app.sishi.domain.logicalToday
import androidx.room.withTransaction
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NameUseEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.SishiDao
import app.sishi.data.db.SishiDatabase
import app.sishi.data.db.SpendEntity
import app.sishi.domain.CancelPlan
import app.sishi.domain.CompletePlan
import app.sishi.domain.DeleteNodePlan
import app.sishi.domain.balance
import app.sishi.domain.cancelArrangementCompletePlan
import app.sishi.domain.cancelNodeCompletePlan
import app.sishi.domain.completeFromDayPlan
import app.sishi.domain.completeNodePlan
import app.sishi.domain.deleteNodePlan
import app.sishi.domain.rememberName
import app.sishi.domain.SpendError
import app.sishi.widget.TodayWidgetUpdater
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/** Business data failure (not coroutine cancellation). */
class DataOpException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 删除节点前的快照（被删子树 + 相关安排），供「撤销删除」原样重建。 */
data class NodeDeleteSnapshot(
    val nodes: List<NodeEntity>,
    val arrangements: List<ArrangementEntity>,
    val recurrences: List<app.sishi.data.db.RecurrenceEntity>
)

data class ArrangementDeleteSnapshot(
    val arrangement: ArrangementEntity,
    val recurrenceBefore: app.sishi.data.db.RecurrenceEntity?,
    val recurrenceAfter: app.sishi.data.db.RecurrenceEntity?
)

/**
 * 单一数据入口：Room → Repository → ViewModel → Compose。
 * 所有写操作成功后刷新小部件；跨表规则在单事务内应用。
 */
class SishiRepository(
    private val dao: SishiDao,
    private val db: SishiDatabase,
    private val appContext: Context,
    private val session: app.sishi.data.session.DataSession,
    val token: app.sishi.data.session.Session
) {
    private val arrangementWrites = ArrangementWrites(dao, db)
    private val recurrenceWrites = RecurrenceWrites(dao)
    private val projectWrites = ProjectWrites(dao, db, recurrenceWrites)
    private val spendWrites = SpendWrites(dao)

    private suspend fun <T> guard(block: suspend () -> T): T = try {
        session.transaction(token, block = block)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: Exception) {
        val msg = e.message ?: "数据保存失败，请重试"
        session.error.value = msg
        throw DataOpException(msg, e)
    }
    private suspend fun <T> guardUi(block: suspend () -> T): T = try {
        session.writeUi(token, block = block)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: Exception) {
        val msg = e.message ?: "数据保存失败，请重试"
        session.error.value = msg
        throw DataOpException(msg, e)
    }
    private suspend fun <T> guardRead(block: suspend () -> T): T = try {
        session.transaction(token, write = false, block = block)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: Exception) {
        val msg = e.message ?: "数据读取失败，请重试"
        session.error.value = msg
        throw DataOpException(msg, e)
    }
    suspend fun <T> atomic(block: suspend () -> T): T = guard(block)

    val nodes: Flow<List<NodeEntity>> = dao.observeNodes()
    val arrangements: Flow<List<ArrangementEntity>> = dao.observeArrangements()
    val spends: Flow<List<SpendEntity>> = dao.observeSpends()
    val nameUses: Flow<List<NameUseEntity>> = dao.observeNameUses()
    val recurrences: Flow<List<app.sishi.data.db.RecurrenceEntity>> = dao.observeRecurrences()
    val historyData = session.data.filterNotNull()
    suspend fun editArrangement(a: ArrangementEntity, baseline: ArrangementEntity? = null): Unit = guard {
        arrangementWrites.editArrangement(a, baseline)
    }



    suspend fun hideHistory(type: String, value: String, label: String) = guard {
        require(type in listOf("PROJECT", "LOOSE"))
        val key = app.sishi.domain.historyKey(type, value)
        if (dao.suppressions().none { it.scopeKey == key }) {
            val now = java.time.Instant.now().toString()
            dao.saveSuppressions(listOf(app.sishi.data.db.HistorySuppression(key, type, value, "TRASH", label, now, now)))
        }
    }
    suspend fun restoreHistory(key: String) = guard {
        if (dao.suppressions().any { it.scopeKey == key && it.state == "TRASH" }) {
            dao.removeMembers(key); dao.removeSuppression(key)
        }
    }
    suspend fun purgeHistory(key: String? = null) = guard {
        dao.saveSuppressions(dao.suppressions().filter { it.state == "TRASH" && (key == null || it.scopeKey == key) }
            .map { it.copy(state = "PURGED", updatedAt = java.time.Instant.now().toString()) })
    }
    suspend fun expandHistory(key: String, expanded: Boolean) = session.expansion(token, key, expanded)

    // ---------- 查询（一次性） ----------
    suspend fun snapshotNodes(): List<NodeEntity> = guardRead { dao.allNodes() }

    suspend fun snapshotArrangements(): List<ArrangementEntity> = guardRead { dao.allArrangements() }

    suspend fun snapshotSpends(): List<SpendEntity> = guardRead { dao.allSpends() }

    suspend fun snapshotBalance(): Int = guardRead { balance(dao.allArrangements(), dao.allSpends(), dao.policies()) }

    suspend fun snapshotNameUses(): List<NameUseEntity> = guardRead { dao.allNameUses() }

    // ---------- 安排 ----------

    /** 新增安排（不再自动记常用词；常用词由用户在表单里点 + 手动添加）。 */
    suspend fun addArrangement(a: ArrangementEntity): Unit = guard {
        arrangementWrites.addArrangement(a)
    }

    /** 编辑安排（不再自动记常用词）。 */
    suspend fun updateArrangement(a: ArrangementEntity): Unit = guard {
        arrangementWrites.updateArrangement(a)
    }

    suspend fun deleteArrangement(id: String): Unit = guard {
        arrangementWrites.deleteArrangement(id)
    }

    suspend fun deleteArrangementUndoable(id: String): ArrangementDeleteSnapshot? = guard {
        arrangementWrites.deleteArrangementUndoable(id)
    }

    suspend fun restoreArrangementDelete(snapshot: ArrangementDeleteSnapshot): Unit = guard {
        arrangementWrites.restoreArrangementDelete(snapshot)
    }

    /** 从今日完成一条安排（挂项目的整棵进历史；临时只打标）。 */
    suspend fun completeArrangementFromDay(arrangementId: String): Unit = guard {
        db.withTransaction {
            val nodes = dao.allNodes()
            val arrangements = dao.allArrangements()
            val plan = completeFromDayPlan(nodes, arrangements, arrangementId)
            // 必须传入该安排的日期作为 at，否则 completedAt 会被写成 null（等于没完成）
            val at = arrangements.firstOrNull { it.id == arrangementId }?.date
            apply(plan, at)
            succeedPriority(plan.nodeIdsToComplete)
        }
        refreshWidget("完成安排")

    }

    /** 项目页「标记完成」= completeNode(menu.id, selectedDate ?: logicalToday())。 */
    suspend fun completeNode(nodeId: String, at: String): Unit = guard {
        db.withTransaction {
            val nodes = dao.allNodes()
            val arrangements = dao.allArrangements()
            apply(completeNodePlan(nodes, arrangements, nodeId, at), at)
            succeedPriority(listOf(nodeId))
        }
        refreshWidget("完成节点")

    }

    /**
     * 「优先进行」接续（v0.4.25）：刚完成的节点原带优先标记、且其主题内已无其他未完成优先节点时，
     * 按规则自动标记下一个节点。须在完成写库之后、同一事务内调用。
     */
    private suspend fun succeedPriority(completedNodeIds: List<String>) {
        if (completedNodeIds.isEmpty()) return
        // 完成后的列表：completedAt 已由 apply 写入；isPriority 不受完成影响
        val after = dao.allNodes()
        val completed = after.filter { it.id in completedNodeIds && it.isPriority }
        if (completed.isEmpty()) return
        val index = NodeIndex(after)
        for (n in completed) {
            val root = index.rootOf(n.id) ?: continue
            val stillPriority = after.any { it.isPriority && it.completedAt == null && it.id != n.id &&
                index.rootOf(it.id)?.id == root.id }
            if (stillPriority) continue
            val successor = app.sishi.domain.prioritySuccessor(after, n.id) ?: continue
            dao.updateNodePriority(successor, true)
            // 重复规则交接：候选无规则时改挂；候选已有规则时保留双方（v0.4.26）
            val rule = dao.recurrenceForNode(n.id)
            if (rule != null && dao.recurrenceForNode(successor) == null) {
                dao.upsertRecurrence(rule.copy(nodeId = successor))
            }
        }
    }

    private suspend fun apply(plan: CompletePlan, at: String? = null) {
        if (plan.nodeIdsToComplete.isNotEmpty()) {
            val existing = dao.allNodes().associateBy { it.id }
            dao.updateNodes(
                plan.nodeIdsToComplete.mapNotNull { id ->
                    existing[id]?.copy(completedAt = at)
                }
            )
        }
        if (at != null && plan.nodeIdsToComplete.isNotEmpty()) {
            val nodes = dao.allNodes()
            val existing = dao.completions().associateBy { it.id }
            dao.saveCompletions(nodes.filter { it.id in plan.nodeIdsToComplete }.map { n ->
                val id = historyKey("completion", n.id, at)
                existing[id]?.copy(completedAt = at) ?: NodeCompletionEntity(id, n.id, n.name, at, at, n.createdAt,
                    encodeSource(sourceChain(nodes, n.id)))
            })
        }
        if (plan.arrangementIdsToComplete.isNotEmpty()) {
            val existing = dao.allArrangements().associateBy { it.id }
            dao.updateArrangements(
                plan.arrangementIdsToComplete.mapNotNull { id ->
                    existing[id]?.copy(completedAt = at)
                }
            )
        }
        if (plan.arrangementIdsToDelete.isNotEmpty()) {
            dao.deleteArrangements(plan.arrangementIdsToDelete)
        }
    }

    // ---------- 取消完成 ----------

    /** 历史里取消标记完成：节点或临时安排。 */
    suspend fun cancelComplete(plan: CancelPlan): Unit = guard { 
        db.withTransaction {
            if (plan.nodeIdsToUncomplete.isNotEmpty()) {
                val existing = dao.allNodes().associateBy { it.id }
                dao.updateNodes(
                    plan.nodeIdsToUncomplete.mapNotNull { id ->
                        existing[id]?.copy(completedAt = null)
                    }
                )
            }
            dao.saveCompletions(dao.completions().filter { it.nodeId in plan.nodeIdsToUncomplete && it.completedAt != null }
                .map { it.copy(completedAt = null) })
            if (plan.arrangementIdsToUncomplete.isNotEmpty()) {
                val existing = dao.allArrangements().associateBy { it.id }
                dao.updateArrangements(
                    plan.arrangementIdsToUncomplete.mapNotNull { id ->
                        existing[id]?.copy(completedAt = null)
                    }
                )
            }
        }
        refreshWidget("取消完成")
    
    }

    suspend fun cancelNodeComplete(nodeId: String) = guard { 
        cancelComplete(cancelNodeCompletePlan(dao.allArrangements(), nodeId)) }

    suspend fun cancelArrangementComplete(arrangementId: String) = guard { 
        cancelComplete(cancelArrangementCompletePlan(arrangementId)) }

    suspend fun cancelCompletion(id: String): Unit = guard {
        val event = dao.completions().firstOrNull { it.id == id && it.completedAt != null } ?: return@guard
        if (dao.nodeById(event.nodeId)?.completedAt == event.date) cancelNodeComplete(event.nodeId)
        dao.saveCompletions(listOf(event.copy(completedAt = null)))
    }

    private suspend fun operationState(): OperationState {
        val raw = DataSnapshot(dao.allNodes(), dao.allArrangements(), emptyList(), emptyList(), dao.settings()!!, 0,
            completions = dao.completions())
        val normalized = withSourceSnapshots(raw)
        dao.updateArrangements(normalized.arrangements.filter { it !in raw.arrangements })
        dao.saveCompletions(normalized.completions.filter { it !in raw.completions })
        return OperationState(normalized.nodes, normalized.arrangements, normalized.completions, dao.allRecurrences())
    }

    suspend fun addNodeUndoable(node: NodeEntity, first: Boolean): OperationUndo = guard {
        require(node.name.isNotBlank()) { "名称不能为空" }
        check(dao.nodeById(node.id) == null && (node.parentId == null || dao.nodeById(node.parentId) != null)) { "项目已改变，请重新打开" }
        val before = operationState()
        if (first) addNodeAsFirstChild(node) else addNode(node)
        OperationUndo(before, operationState())
    }

    suspend fun completeNodeUndoable(nodeId: String, date: String): OperationUndo? = guard {
        if (dao.nodeById(nodeId) == null) return@guard null
        val before = operationState()
        completeNode(nodeId, date)
        val after = operationState()
        if (before == after) null else OperationUndo(before, after)
    }

    suspend fun undoOperation(undo: OperationUndo): Boolean = guard {
        val current = operationState()
        if (!canUndoOperation(undo, current)) return@guard false
        val nodeIds = changedIds(undo.before.nodes, undo.after.nodes) { it.id }
        val arrIds = changedIds(undo.before.arrangements, undo.after.arrangements) { it.id }
        val eventIds = changedIds(undo.before.completions, undo.after.completions) { it.id }
        val recurrenceIds = changedIds(undo.before.recurrences, undo.after.recurrences) { it.id }
        dao.deleteNodes(nodeIds.toList()); dao.insertNodes(undo.before.nodes.filter { it.id in nodeIds })
        dao.deleteArrangements(arrIds.toList()); dao.insertArrangements(undo.before.arrangements.filter { it.id in arrIds })
        dao.deleteCompletions(eventIds.toList()); dao.saveCompletions(undo.before.completions.filter { it.id in eventIds })
        // 先撤销删除（before 有、after 无），再还原变更
        undo.before.recurrences.filter { it.id in recurrenceIds }.forEach {
            dao.upsertRecurrence(if (current.recurrences.none { currentRule -> currentRule.id == it.id })
                it.invalidateIgnoreAfterDeletion() else it)
        }
        recurrenceIds.filter { id -> undo.before.recurrences.none { it.id == id } }.forEach { dao.deleteRecurrence(it) }
        true
    }

    // ---------- 节点 ----------

    suspend fun addNode(node: NodeEntity): Unit = guard {
        projectWrites.addNode(node)
    }

    /** 插入为父级子级队列的第一个：先给同层兄弟 sortIndex 让位，再插入。 */
    suspend fun addNodeAsFirstChild(node: NodeEntity): Unit = guard {
        projectWrites.addNodeAsFirstChild(node)
    }

    suspend fun updateNode(node: NodeEntity, baseline: NodeEntity): Boolean = guard {
        projectWrites.updateNode(node, baseline)
    }

    suspend fun updateNodeCollapsed(nodeId: String, collapsed: Int): Boolean = guardUi {
        projectWrites.updateNodeCollapsed(nodeId, collapsed)
    }

    /** 优先进行标记：仅作展示，不参与业务计算。 */
    suspend fun setNodePriority(nodeId: String, priority: Boolean): Boolean = guard {
        projectWrites.setNodePriority(nodeId, priority)
    }

    /**
     * 快速编辑：把 targetId 移动到 newParentId 下，排在 beforeId 之前（beforeId=null 表示末尾）。
     * 同层兄弟重排 sortIndex；不允许把节点移到自己或其子孙下。
     */
    suspend fun reorderNode(targetId: String, newParentId: String?, beforeId: String?): Boolean = guard {
        projectWrites.reorderNode(targetId, newParentId, beforeId)
    }

    suspend fun deleteNode(nodeId: String): NodeDeleteSnapshot? = guard { 
        val snapshot = db.withTransaction {
            val prepared = operationState()
            val nodes = prepared.nodes
            val arrangements = prepared.arrangements
            val plan = deleteNodePlan(nodes, arrangements, nodeId, deletionToday())
            if (plan.nodeIdsToDelete.isEmpty()) return@withTransaction null
            val deletedIds = plan.nodeIdsToDelete.toSet()
            val snap = NodeDeleteSnapshot(
                nodes = nodes.filter { it.id in plan.nodeIdsToDelete },
                arrangements = arrangements.filter { it.id in plan.arrangementIdsToDelete },
                recurrences = dao.allRecurrences().filter { it.nodeId in deletedIds }
            )
            if (plan.nodeIdsToDelete.isNotEmpty()) {
                plan.nodeIdsToDelete.forEach { dao.deleteRecurrenceForNode(it) }
                dao.deleteNodes(plan.nodeIdsToDelete)
            }
            if (plan.reparent.isNotEmpty()) {
                val existing = dao.allNodes().associateBy { it.id }
                dao.updateNodes(
                    plan.reparent.mapNotNull { (id, newParent) ->
                        existing[id]?.copy(parentId = newParent)
                    }
                )
            }
            if (plan.arrangementIdsToDelete.isNotEmpty()) {
                dao.deleteArrangements(plan.arrangementIdsToDelete)
            }
            snap
        }
        refreshWidget("删除节点")
        return@guard snapshot
    
    }

    /** 撤销只重建被删数据，不覆盖仍存在安排的最新完成状态或分数。 */
    suspend fun restoreNodeDelete(snap: NodeDeleteSnapshot): Unit = guard { 
        db.withTransaction {
            val events = dao.completions()
            val existingNodeIds = dao.allNodes().map { it.id }.toSet()
            val snapNodeIds = snap.nodes.map { it.id }.toSet()
            val missingNodes = snap.nodes.filter { it.id !in existingNodeIds }
            val restoredNodeIds = existingNodeIds + missingNodes.map { it.id }
            val recurrencesToInsert = snap.recurrences.filter { recurrence ->
                val nodeId = recurrence.nodeId
                    ?: error("节点撤销快照中包含独立重复活动")
                check(nodeId in snapNodeIds && nodeId in restoredNodeIds) { "重复规则来源项目不存在，无法撤销删除" }
                val sameNode = dao.recurrenceForNode(nodeId)
                val sameId = dao.recurrence(recurrence.id)
                check((sameNode == null || sameNode == recurrence) &&
                    (sameId == null || sameId == recurrence)) { "重复规则已改变，无法撤销删除" }
                sameNode == null && sameId == null
            }
            dao.insertNodes(missingNodes.map { n ->
                if (n.completedAt != null && events.any { it.nodeId == n.id && it.date == n.completedAt && it.completedAt == null })
                    n.copy(completedAt = null) else n
            })
            val existingIds = dao.allArrangements().map { it.id }.toSet()
            val missing = snap.arrangements.filter { it.id !in existingIds }
            if (missing.isNotEmpty()) dao.insertArrangements(missing)
            recurrencesToInsert.forEach { dao.upsertRecurrence(it.invalidateIgnoreAfterDeletion()) }
        }
        refreshWidget("撤销删除节点")
    
    }

    private fun deletionToday(): String = logicalToday(
        nightBelongsToPrevious = SettingsStore.nightBelongsToPrevious(appContext)
    ).toString()

    // ---------- 支出 ----------

    /**
     * 添加支出：金额整数 ≥ 1，备注必填；amount > balance → 积分不足。
     */
    suspend fun addSpend(s: SpendEntity): SpendError? = guard {
        spendWrites.addSpend(s)
    }

    /** 编辑支出：用「去掉本条后的余额」重新校验。 */
    suspend fun updateSpend(s: SpendEntity): SpendError? = guard {
        spendWrites.updateSpend(s)
    }

    suspend fun deleteSpend(id: String): Unit = guard {
        spendWrites.deleteSpend(id)
    }

    // ---------- 常用输入历史 ----------

    /** 表单里点「+」手动把标题存为常用词。 */
    suspend fun rememberName(name: String): Unit = guard { 
        rememberNameInternal(name)
    
    }

    suspend fun rememberNameInternal(name: String): Unit = guard { 
        if (name.isBlank()) return@guard
        val now = LocalDateTime.now().toString()
        val existing = dao.nameUse(name)
        dao.upsertNameUse(rememberName(existing, name, now))
        dao.trimNameUse() // 最多保留 40 条
    
    }

    /** × → forgetName：从历史去掉，不删已有安排。 */
    suspend fun forgetName(name: String): Unit = guard { 
        dao.deleteNameUse(name)
    
    }

    // ---------- 小部件 ----------
    private fun refreshWidget(reason: String) {
        // The outer session transaction refreshes once, only after a successful commit.
    }


    // ---------- 重复提醒 ----------

    suspend fun snapshotRecurrences() = guardRead { dao.allRecurrences() }

    /** 日期须为调用方使用的逻辑日；同日再次点击撤销忽略。 */
    suspend fun dismissRecurrenceReminder(id: String, today: java.time.LocalDate): Unit = guard {
        recurrenceWrites.dismissRecurrenceReminder(id, today)
    }

    suspend fun dismissFixedReminders(ids: Set<String>): Unit = guard {
        recurrenceWrites.dismissFixedReminders(ids)
    }

    suspend fun restartVisibleReminders(): Unit = guard {
        recurrenceWrites.restartVisibleReminders()
    }

    suspend fun saveRecurrence(entity: app.sishi.data.db.RecurrenceEntity): Unit = guard {
        recurrenceWrites.saveRecurrence(entity)
    }

    /** 「设置重复」保存（可撤销，v0.4.27）。 */
    suspend fun saveNodeRecurrenceUndoable(nodeId: String, entity: app.sishi.data.db.RecurrenceEntity): OperationUndo = guard {
        val before = operationState()
        saveRecurrence(entity.copy(nodeId = nodeId))
        OperationUndo(before, operationState())
    }

    /** 「设置重复」清除（可撤销，v0.4.27）。 */
    suspend fun clearNodeRecurrenceUndoable(nodeId: String): OperationUndo? = guard {
        if (dao.recurrenceForNode(nodeId) == null) return@guard null
        val before = operationState()
        dao.deleteRecurrenceForNode(nodeId)
        OperationUndo(before, operationState())
    }

    /** 保存安排时记录当前周期锚点，使该重复项到下一次重复日期前显示为已安排。 */
    suspend fun anchorIntervalReminder(id: String, anchorDate: java.time.LocalDate, source: ReminderAnchorSource): Unit = guard {
        recurrenceWrites.anchorIntervalReminder(id, anchorDate, source)
    }

    suspend fun setRecurrencePaused(id: String, paused: Boolean): Unit = guard {
        recurrenceWrites.setRecurrencePaused(id, paused)
    }



    /** 仅顶层、未完成的主题可切换状态。 */
    suspend fun setTopicStatus(nodeId: String, status: app.sishi.domain.ProjectStatus): Boolean = guard {
        projectWrites.setTopicStatus(nodeId, status)
    }

    /** 被安排后：该节点所属主题若为「未开始」则转为「正在进行」。 */
    suspend fun activateTopicForArrangement(nodeId: String): Unit = guard {
        projectWrites.activateTopicForArrangement(nodeId)
    }

    suspend fun deleteRecurrence(id: String): Unit = guard {
        recurrenceWrites.deleteRecurrence(id)
    }

    suspend fun deleteRecurrenceForNode(nodeId: String): Unit = guard {
        recurrenceWrites.deleteRecurrenceForNode(nodeId)
    }
}
