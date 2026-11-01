package app.sishi.ui.projects
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.repo.SishiRepository
import app.sishi.domain.Slot
import app.sishi.domain.descendantIds
import app.sishi.domain.uid
import app.sishi.ui.shell.AppShellViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
class ProjectsViewModel(
    private val repository: SishiRepository,
    private val shellVm: AppShellViewModel
) : ViewModel() {
    /** 列表只展示 completed_at == null 的节点（进行中）。 */
    val nodes: StateFlow<List<NodeEntity>> = repository.nodes
        .map { list -> list.filter { it.completedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** 0=主题 1=重复 */
    var segment by mutableStateOf(0)
    val recurrences: StateFlow<List<RecurrenceEntity>> = repository.recurrences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val arrangements: StateFlow<List<ArrangementEntity>> = repository.arrangements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    sealed interface Sheet {
        data object Hidden : Sheet
        data class Edit(val node: NodeEntity) : Sheet
        data object AddRecurrence : Sheet
        data class EditRecurrence(val entity: RecurrenceEntity) : Sheet
        data class AddNode(val parentId: String?, val title: String, val insertFirst: Boolean = false) : Sheet
        data class Rename(val node: NodeEntity) : Sheet
    }
    var sheet by mutableStateOf<Sheet>(Sheet.Hidden)
        private set
    var menuTarget by mutableStateOf<NodeEntity?>(null)
        private set
    var deleteTarget by mutableStateOf<NodeEntity?>(null)
        private set
    // ---------- 长按菜单 ----------
    /** 拖拽落点：BEFORE=上约 1/6 插入前，INTO=中约 4/6 挂到该父级下，AFTER=下约 1/6 插入后。 */
    enum class QuickDrop { BEFORE, INTO, AFTER }
    /** 拖拽落点预览/提交共用。 */
    sealed class DropTarget {
        data object Root : DropTarget()
        data class OnRow(val destId: String, val slot: QuickDrop) : DropTarget()
    }
    data class RowBounds(val id: String, val top: Int, val bottom: Int)
    companion object {
        /** 松手 Y 低于所有其它行底边（含余量）视为列表末尾空白 → 升为顶层。 */
        fun dropTargetIsRootGap(dragY: Float, otherBottoms: Collection<Int>, slackPx: Float = 12f): Boolean {
            if (otherBottoms.isEmpty()) return true
            return dragY > (otherBottoms.maxOrNull() ?: Int.MIN_VALUE) + slackPx
        }
        fun resolveDropTarget(dragY: Float, others: List<RowBounds>, slackPx: Float = 12f): DropTarget? {
            if (others.isEmpty() || dropTargetIsRootGap(dragY, others.map { it.bottom }, slackPx)) {
                return DropTarget.Root
            }
            val dest = others.minByOrNull { kotlin.math.abs((it.top + it.bottom) / 2f - dragY) } ?: return null
            val top = dest.top.toFloat()
            val bot = dest.bottom.toFloat()
            val sixth = (bot - top) / 6f
            val slot = when {
                dragY < top + sixth -> QuickDrop.BEFORE
                dragY > bot - sixth -> QuickDrop.AFTER
                else -> QuickDrop.INTO
            }
            return DropTarget.OnRow(dest.id, slot)
        }
    }
    fun quickMoveToRoot(targetId: String) {
        viewModelScope.launch {
            val moved = repository.reorderNode(targetId, null, null)
            if (!moved) shellVm.emitSnackbar("无法移动到自身或子孙项目下，或目标已失效")
        }
    }
    fun quickMove(targetId: String, destId: String, slot: QuickDrop) {
        if (targetId == destId) return
        viewModelScope.launch {
            val all = repository.snapshotNodes()
            val target = all.firstOrNull { it.id == targetId } ?: return@launch
            val dest = all.firstOrNull { it.id == destId } ?: return@launch
            val moved = when (slot) {
                QuickDrop.INTO -> repository.reorderNode(target.id, dest.id, null)
                QuickDrop.BEFORE -> repository.reorderNode(targetId, dest.parentId, destId)
                QuickDrop.AFTER -> {
                    val siblings = all
                        .filter { it.parentId == dest.parentId && it.id != targetId }
                        .sortedBy { it.sortIndex }
                    val idx = siblings.indexOfFirst { it.id == destId }
                    val next = siblings.getOrNull(idx + 1)?.id
                    repository.reorderNode(targetId, dest.parentId, next)
                }
            }
            if (!moved) shellVm.emitSnackbar("无法移动到自身或子孙项目下，或目标已失效")
        }
    }
    fun openMenu(node: NodeEntity) {
        menuTarget = node
    }
    fun dismissMenu() {
        menuTarget = null
    }
    /** 动作菜单点「编辑」：先记下目标 id 和当前名称（快照），再关菜单、开编辑 Sheet。 */
    fun onMenuEdit(node: NodeEntity) {
        sheet = Sheet.Rename(node) // 快照：菜单关掉后快照仍在
        menuTarget = null
    }
    fun onMenuAddSibling(node: NodeEntity) {
        sheet = Sheet.AddNode(node.parentId, "添加同级")
        menuTarget = null
    }
    fun onMenuAddChild(node: NodeEntity) {
        sheet = Sheet.AddNode(node.id, "添加子级", insertFirst = true)
        menuTarget = null
    }
    fun onMenuAddTopic() {
        sheet = Sheet.AddNode(null, "添加主题")
        menuTarget = null
    }
    fun onMenuEditNode(node: NodeEntity) {
        sheet = Sheet.Edit(node)
        menuTarget = null
    }
    fun onMenuDelete(node: NodeEntity) {
        deleteTarget = null
        menuTarget = null
        deleteNode(node.id)
    }
    fun dismissDelete() {
        deleteTarget = null
    }

    /** 状态选项只对顶层主题开放；子级菜单不显示。 */
    fun setTopicStatus(node: NodeEntity, status: app.sishi.domain.ProjectStatus) {
        menuTarget = null
        viewModelScope.launch {
            try {
                if (repository.setTopicStatus(node.id, status)) {
                    shellVm.emitSnackbar("已设为「${status.label}」")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                shellVm.emitSnackbar(e.message ?: "操作失败，请重试")
            }
        }
    }
    fun openAddRecurrence() {
        sheet = Sheet.AddRecurrence
    }
    fun openEditRecurrence(entity: RecurrenceEntity) {
        sheet = Sheet.EditRecurrence(entity)
    }
    fun recurrenceFor(nodeId: String): RecurrenceEntity? =
        recurrences.value.firstOrNull { it.nodeId == nodeId }
    suspend fun clearNodeRecurrence(nodeId: String) {
        val undo = repository.clearNodeRecurrenceUndoable(nodeId) ?: return
        notifyUndo("已清除重复", undo)
    }
    fun deleteRecurrence(id: String) {
        viewModelScope.launch { repository.deleteRecurrence(id) }
    }
    fun setRecurrencePaused(id: String, paused: Boolean) {
        viewModelScope.launch {
            try {
                repository.setRecurrencePaused(id, paused)
                shellVm.emitSnackbar(if (paused) "已暂停提醒" else "已恢复提醒")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                shellVm.emitSnackbar(e.message ?: "操作失败，请重试")
            }
        }
    }
    suspend fun saveStandaloneRecurrence(
        title: String,
        config: app.sishi.domain.RecurrenceConfig,
        existingId: String? = null,
        nodeId: String? = null
    ) {
        val now = java.time.Instant.now().toString()
        val prev = existingId?.let { id -> recurrences.value.firstOrNull { it.id == id } }
        repository.saveRecurrence(
            RecurrenceEntity(
                id = existingId ?: uid("r_"),
                title = title,
                nodeId = nodeId ?: prev?.nodeId,
                kind = config.kind.name,
                intervalCount = app.sishi.domain.clampIntervalCount(config.intervalCount),
                intervalUnit = config.intervalUnit.storage,
                weekdays = app.sishi.domain.formatIntCsv(config.weekdays),
                monthDays = app.sishi.domain.formatIntCsv(config.monthDays),
                months = app.sishi.domain.formatIntCsv(config.months),
                createdAt = prev?.createdAt ?: now,
                updatedAt = now,
                lastReminderAnchorDate = prev?.lastReminderAnchorDate,
                isPaused = prev?.isPaused ?: false
            )
        )
        sheet = Sheet.Hidden
    }
    fun dismissSheet() {
        sheet = Sheet.Hidden
    }
    // ---------- 操作 ----------
    fun toggleCollapsed(node: NodeEntity) {
        viewModelScope.launch {
            repository.updateNodeCollapsed(node.id, if (node.collapsed == 1) 0 else 1)
        }
    }
    /** 优先进行／取消优先。 */
    fun togglePriority(node: NodeEntity) {
        menuTarget = null
        viewModelScope.launch {
            try {
                repository.setNodePriority(node.id, !node.isPriority)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                shellVm.emitSnackbar(e.message ?: "操作失败，请重试")
            }
        }
    }
    /** 添加主题 / 子级 / 同级。添加同级、子级都必须用快照里的 parentId。成功弹「保存成功」+ 撤销。 */
    fun saveAddNode(parentId: String?, name: String, insertFirst: Boolean = false) {
        viewModelScope.launch {
            val undo = repository.addNodeUndoable(createNode(parentId, name, insertFirst), insertFirst)
            sheet = Sheet.Hidden
            notifyUndo("保存成功", undo)
        }
    }
    suspend fun saveAddNodeAndContinue(parentId: String?, name: String, insertFirst: Boolean = false): Boolean {
        val undo = repository.addNodeUndoable(createNode(parentId, name, insertFirst), insertFirst)
        notifyUndo("添加成功", undo)
        return true
    }
    private fun notifyUndo(message: String, undo: app.sishi.domain.OperationUndo) {
        shellVm.emitSnackbar(message) {
            viewModelScope.launch {
                try {
                    shellVm.emitSnackbar(if (repository.undoOperation(undo)) "已撤销" else "数据已有后续修改，无法撤销本次操作")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    if (kotlinx.coroutines.currentCoroutineContext().isActive) shellVm.emitSnackbar(e.message ?: "撤销失败，请重试")
                } catch (e: Exception) {
                    shellVm.emitSnackbar(e.message ?: "撤销失败，请重试")
                }
            }
        }
    }
    private suspend fun createNode(parentId: String?, name: String, insertFirst: Boolean = false): NodeEntity {
        val siblings = repository.snapshotNodes()
            .filter { it.parentId == parentId }
            .size
        return NodeEntity(
            id = uid("n_"),
            parentId = parentId,
            name = name,
            collapsed = 1,
            completedAt = null,
            createdAt = LocalDateTime.now().toString(),
            sortIndex = if (insertFirst) 0 else siblings,
            status = if (parentId == null) app.sishi.domain.ProjectStatus.NOT_STARTED.name else app.sishi.domain.ProjectStatus.ACTIVE.name
        )
    }
    /** 编辑名称必须改原节点（用快照 id），绝不能变成新增。未改名就关闭不弹提示。 */
    fun saveRename(node: NodeEntity, name: String) {
        viewModelScope.launch {
            val updated = node.copy(name = name)
            repository.updateNode(updated, baseline = node)
            sheet = Sheet.Hidden
            // 未做任何修改就关闭：不弹「保存成功」
            if (node.name != name) {
                shellVm.emitSnackbar("保存成功") {
                    viewModelScope.launch { repository.updateNode(node, baseline = updated) }
                }
            }
        }
    }
    fun renameNode(node: NodeEntity, name: String) {
        viewModelScope.launch {
            val updated = node.copy(name = name)
            repository.updateNode(updated, baseline = node)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("修改成功") {
                viewModelScope.launch { repository.updateNode(node, baseline = updated) }
            }
        }
    }
    /** 标记完成 = completeNode(id, selectedDate ?: logicalToday())。 */
    fun markComplete(nodeId: String) {
        viewModelScope.launch {
            val undo = repository.completeNodeUndoable(nodeId, shellVm.selectedDate.value.toString())
            menuTarget = null
            if (undo != null) notifyUndo("已标记完成", undo)
        }
    }
    /** 删除（含级联）。成功弹「删除成功」+ 撤销（重建整棵子树）。 */
    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            val snap = repository.deleteNode(nodeId)
            deleteTarget = null
            shellVm.emitSnackbar("删除成功") {
                if (snap != null) viewModelScope.launch { repository.restoreNodeDelete(snap) }
            }
        }
    }
    /** 编辑弹窗「删除」：直接删除并关闭，可撤销。 */
    fun deleteNodeFromRename(node: NodeEntity) {
        viewModelScope.launch {
            val snap = repository.deleteNode(node.id)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("删除成功") {
                if (snap != null) viewModelScope.launch { repository.restoreNodeDelete(snap) }
            }
        }
    }
    suspend fun saveNodeEdit(node: NodeEntity, title: String, schedule: Pair<LocalDate, Slot>?, recurrence: RecurrenceEntity?) {
        val updated = node.copy(name = title)
        if (updated == node && schedule == null && recurrence == null) return
        val arrangement = schedule?.let { (date, slot) ->
            ArrangementEntity(
                id = uid("a_"), date = date.toString(), slot = slot.storage, title = title,
                nodeId = node.id, score = null, completedAt = null, createdAt = LocalDateTime.now().toString()
            )
        }
        var recurrenceUndo: app.sishi.domain.OperationUndo? = null
        repository.atomic {
            if (updated != node) check(repository.updateNode(updated, baseline = node)) { "项目已改变或不存在，请重新打开" }
            if (arrangement != null) {
                repository.addArrangement(arrangement)
                repository.activateTopicForArrangement(node.id)
            }
            if (recurrence != null) recurrenceUndo = repository.saveNodeRecurrenceUndoable(node.id, recurrence)
        }
        if (arrangement != null) {
            shellVm.emitSnackbar("已排进日程") {
                viewModelScope.launch { repository.deleteArrangement(arrangement.id) }
            }
        } else if (recurrenceUndo != null) {
            notifyUndo("保存成功", requireNotNull(recurrenceUndo))
        } else if (updated != node) {
            shellVm.emitSnackbar("保存成功") {
                viewModelScope.launch {
                    try {
                        if (!repository.updateNode(node, baseline = updated)) shellVm.emitSnackbar("项目已改变或不存在，无法撤销")
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        shellVm.emitSnackbar(e.message ?: "撤销失败，请重试")
                    }
                }
            }
        }
    }
}
