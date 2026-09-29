package app.sishi.ui.projects

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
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

class ProjectsViewModel(
    private val repository: SishiRepository,
    private val shellVm: AppShellViewModel
) : ViewModel() {

    /** 列表只展示 completed_at == null 的节点（进行中）。 */
    val nodes: StateFlow<List<NodeEntity>> = repository.nodes
        .map { list -> list.filter { it.completedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    sealed interface Sheet {
        data object Hidden : Sheet
        data class Schedule(val node: NodeEntity) : Sheet
        data class AddNode(val parentId: String?, val title: String, val insertFirst: Boolean = false) : Sheet
        data class Rename(val node: NodeEntity) : Sheet
        data class Move(val node: NodeEntity) : Sheet
    }

    var sheet by mutableStateOf<Sheet>(Sheet.Hidden)
        private set

    var menuTarget by mutableStateOf<NodeEntity?>(null)
        private set

    var deleteTarget by mutableStateOf<NodeEntity?>(null)
        private set

    // ---------- 长按菜单 ----------

    /** 快速编辑模式：点击=编辑，长按=拖动移动。 */
    var quickEdit by mutableStateOf(false)
        private set

    fun toggleQuickEdit() {
        quickEdit = !quickEdit
    }

    /** 快速编辑松手落点：BEFORE=插到前，INTO=作为子级，AFTER=插到后。 */
    enum class QuickDrop { BEFORE, INTO, AFTER }

    /** 快速编辑：把 targetId 拖到 dest 行的上/中/下 1/3。 */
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

    fun onMenuSchedule(node: NodeEntity) {
        sheet = Sheet.Schedule(node)
        menuTarget = null
    }

    fun onMenuMove(node: NodeEntity) {
        sheet = Sheet.Move(node)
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

    fun dismissSheet() {
        sheet = Sheet.Hidden
    }

    // ---------- 操作 ----------

    fun toggleCollapsed(node: NodeEntity) {
        viewModelScope.launch {
            repository.updateNode(node.copy(collapsed = if (node.collapsed == 1) 0 else 1))
        }
    }

    /** 添加主题 / 子级 / 同级。添加同级、子级都必须用快照里的 parentId。成功弹「保存成功」+ 撤销。 */
    fun saveAddNode(parentId: String?, name: String, insertFirst: Boolean = false) {
        viewModelScope.launch {
            val entity = createNode(parentId, name, insertFirst)
            if (insertFirst) repository.addNodeAsFirstChild(entity) else repository.addNode(entity)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("保存成功") {
                viewModelScope.launch { repository.deleteNode(entity.id) }
            }
        }
    }

    fun saveAddNodeAndContinue(parentId: String?, name: String, insertFirst: Boolean = false) {
        viewModelScope.launch {
            val entity = createNode(parentId, name, insertFirst)
            if (insertFirst) repository.addNodeAsFirstChild(entity) else repository.addNode(entity)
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
            collapsed = 0,
            completedAt = null,
            createdAt = LocalDateTime.now().toString(),
            sortIndex = if (insertFirst) 0 else siblings
        )
    }

    /** 编辑名称必须改原节点（用快照 id），绝不能变成新增。未改名就关闭不弹提示。 */
    fun saveRename(node: NodeEntity, name: String) {
        viewModelScope.launch {
            repository.updateNode(node.copy(name = name))
            sheet = Sheet.Hidden
            // 未做任何修改就关闭：不弹「保存成功」
            if (node.name != name) {
                shellVm.emitSnackbar("保存成功") {
                    viewModelScope.launch { repository.updateNode(node) }
                }
            }
        }
    }

    fun renameNode(node: NodeEntity, name: String) {
        viewModelScope.launch {
            repository.updateNode(node.copy(name = name))
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("修改成功") {
                viewModelScope.launch { repository.updateNode(node) }
            }
        }
    }

    /** 标记完成 = completeNode(id, selectedDate ?: logicalToday())。 */
    fun markComplete(nodeId: String) {
        viewModelScope.launch {
            repository.completeNode(nodeId, shellVm.selectedDate.value.toString())
            menuTarget = null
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

    /** 移动：不能移到自己或子孙下面；可移到「作为主题（顶层）」。 */
    fun moveCandidates(target: NodeEntity): List<NodeEntity?> {
        val all = nodes.value
        val forbidden = descendantIds(all, target.id).toSet() + target.id
        return listOf(null) + all.filter { it.id !in forbidden }
    }

    fun moveNode(nodeId: String, newParentId: String?) {
        viewModelScope.launch {
            if (repository.reorderNode(nodeId, newParentId, null)) {
                sheet = Sheet.Hidden
            } else {
                shellVm.emitSnackbar("无法移动到自身或子孙项目下，或目标已失效")
            }
        }
    }

    /** 排进日程：选日期 + 时段，标题 = 节点名，nodeId = 该节点，分数空。成功弹「保存成功」+ 撤销。 */
    fun scheduleNode(node: NodeEntity, title: String, date: LocalDate, slot: Slot) {
        viewModelScope.launch {
            val entity = ArrangementEntity(
                id = uid("a_"),
                date = date.toString(),
                slot = slot.storage,
                title = title,
                nodeId = node.id,
                score = null,
                completedAt = null,
                createdAt = LocalDateTime.now().toString()
            )
            repository.addArrangement(entity)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("保存成功") {
                viewModelScope.launch { repository.deleteArrangement(entity.id) }
            }
        }
    }
}
