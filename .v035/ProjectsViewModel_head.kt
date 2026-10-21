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
import kotlinx.coroutines.isActive

class ProjectsViewModel(
    private val repository: SishiRepository,
    private val shellVm: AppShellViewModel
) : ViewModel() {

    /** 鍒楄〃鍙睍绀?completed_at == null 鐨勮妭鐐癸紙杩涜涓級銆?*/
    val nodes: StateFlow<List<NodeEntity>> = repository.nodes
        .map { list -> list.filter { it.completedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    sealed interface Sheet {
        data object Hidden : Sheet
        data class Schedule(val node: NodeEntity) : Sheet
        data class AddNode(val parentId: String?, val title: String, val insertFirst: Boolean = false) : Sheet
        data class Rename(val node: NodeEntity) : Sheet
    }

    var sheet by mutableStateOf<Sheet>(Sheet.Hidden)
        private set

    var menuTarget by mutableStateOf<NodeEntity?>(null)
        private set

    var deleteTarget by mutableStateOf<NodeEntity?>(null)
        private set

    // ---------- 闀挎寜鑿滃崟 ----------

    /** 鎷栨嫿钀界偣锛欱EFORE=涓婄害 1/6 鎻掑叆鍓嶏紝INTO=涓害 4/6 鎸傚埌璇ョ埗绾т笅锛孉FTER=涓嬬害 1/6 鎻掑叆鍚庛€?*/
    enum class QuickDrop { BEFORE, INTO, AFTER }

    companion object {
        /** 鎷栨斁 Y 浣庝簬鍏跺畠琛屽簳杈癸紙鍔犱綑閲忥級鍒欒涓哄垪琛ㄦ湯灏剧┖鐧?鈫?鍗囦负椤跺眰銆?*/
        fun dropTargetIsRootGap(dragY: Float, otherBottoms: Collection<Int>, slackPx: Float = 12f): Boolean {
            if (otherBottoms.isEmpty()) return true
            return dragY > (otherBottoms.maxOrNull() ?: Int.MIN_VALUE) + slackPx
        }
    }

    /** 鎷栧埌鍒楄〃鏈熬绌虹櫧锛氬崌涓洪《灞備富棰橈紙parentId = null锛夈€?*/
    fun quickMoveToRoot(targetId: String) {
        viewModelScope.launch {
            val moved = repository.reorderNode(targetId, null, null)
            if (!moved) shellVm.emitSnackbar("鏃犳硶绉诲姩鍒拌嚜韬垨瀛愬瓩椤圭洰涓嬶紝鎴栫洰鏍囧凡澶辨晥")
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
            if (!moved) shellVm.emitSnackbar("鏃犳硶绉诲姩鍒拌嚜韬垨瀛愬瓩椤圭洰涓嬶紝鎴栫洰鏍囧凡澶辨晥")
        }
    }

    fun openMenu(node: NodeEntity) {
        menuTarget = node
    }

    fun dismissMenu() {
        menuTarget = null
    }

    /** 鍔ㄤ綔鑿滃崟鐐广€岀紪杈戙€嶏細鍏堣涓嬬洰鏍?id 鍜屽綋鍓嶅悕绉帮紙蹇収锛夛紝鍐嶅叧鑿滃崟銆佸紑缂栬緫 Sheet銆?*/
    fun onMenuEdit(node: NodeEntity) {
        sheet = Sheet.Rename(node) // 蹇収锛氳彍鍗曞叧鎺夊悗蹇収浠嶅湪
        menuTarget = null
    }

    fun onMenuAddSibling(node: NodeEntity) {
        sheet = Sheet.AddNode(node.parentId, "娣诲姞鍚岀骇")
        menuTarget = null
    }

    fun onMenuAddChild(node: NodeEntity) {
        sheet = Sheet.AddNode(node.id, "娣诲姞瀛愮骇", insertFirst = true)
        menuTarget = null
    }

    fun onMenuAddTopic() {
        sheet = Sheet.AddNode(null, "娣诲姞涓婚")
        menuTarget = null
    }

    fun onMenuSchedule(node: NodeEntity) {
        sheet = Sheet.Schedule(node)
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

    // ---------- 鎿嶄綔 ----------

    fun toggleCollapsed(node: NodeEntity) {
        viewModelScope.launch {
            repository.updateNode(node.copy(collapsed = if (node.collapsed == 1) 0 else 1))
        }
    }

    /** 娣诲姞涓婚 / 瀛愮骇 / 鍚岀骇銆傛坊鍔犲悓绾с€佸瓙绾ч兘蹇呴』鐢ㄥ揩鐓ч噷鐨?parentId銆傛垚鍔熷脊銆屼繚瀛樻垚鍔熴€? 鎾ら攢銆?*/
    fun saveAddNode(parentId: String?, name: String, insertFirst: Boolean = false) {
        viewModelScope.launch {
            val undo = repository.addNodeUndoable(createNode(parentId, name, insertFirst), insertFirst)
            sheet = Sheet.Hidden
            notifyUndo("淇濆瓨鎴愬姛", undo)
        }
    }

    suspend fun saveAddNodeAndContinue(parentId: String?, name: String, insertFirst: Boolean = false): Boolean {
        val undo = repository.addNodeUndoable(createNode(parentId, name, insertFirst), insertFirst)
        notifyUndo("娣诲姞鎴愬姛", undo)
        return true
    }

    private fun notifyUndo(message: String, undo: app.sishi.domain.OperationUndo) {
        shellVm.emitSnackbar(message) {
            viewModelScope.launch {
                try {
                    shellVm.emitSnackbar(if (repository.undoOperation(undo)) "宸叉挙閿€" else "鏁版嵁宸叉湁鍚庣画淇敼锛屾棤娉曟挙閿€鏈鎿嶄綔")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    if (kotlinx.coroutines.currentCoroutineContext().isActive) shellVm.emitSnackbar(e.message ?: "鎾ら攢澶辫触锛岃閲嶈瘯")
                } catch (e: Exception) {
                    shellVm.emitSnackbar(e.message ?: "鎾ら攢澶辫触锛岃閲嶈瘯")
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
            sortIndex = if (insertFirst) 0 else siblings
        )
    }

    /** 缂栬緫鍚嶇О蹇呴』鏀瑰師鑺傜偣锛堢敤蹇収 id锛夛紝缁濅笉鑳藉彉鎴愭柊澧炪€傛湭鏀瑰悕灏卞叧闂笉寮规彁绀恒€?*/
    fun saveRename(node: NodeEntity, name: String) {
        viewModelScope.launch {
            repository.updateNode(node.copy(name = name))
            sheet = Sheet.Hidden
            // 鏈仛浠讳綍淇敼灏卞叧闂細涓嶅脊銆屼繚瀛樻垚鍔熴€?            if (node.name != name) {
                shellVm.emitSnackbar("淇濆瓨鎴愬姛") {
                    viewModelScope.launch { repository.updateNode(node) }
                }
            }
        }
    }

    fun renameNode(node: NodeEntity, name: String) {
        viewModelScope.launch {
            repository.updateNode(node.copy(name = name))
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("淇敼鎴愬姛") {
                viewModelScope.launch { repository.updateNode(node) }
            }
        }
    }

    /** 鏍囪瀹屾垚 = completeNode(id, selectedDate ?: logicalToday())銆?*/
    fun markComplete(nodeId: String) {
        viewModelScope.launch {
            val undo = repository.completeNodeUndoable(nodeId, shellVm.selectedDate.value.toString())
            menuTarget = null
            if (undo != null) notifyUndo("宸叉爣璁板畬鎴?, undo)
        }
    }

    /** 鍒犻櫎锛堝惈绾ц仈锛夈€傛垚鍔熷脊銆屽垹闄ゆ垚鍔熴€? 鎾ら攢锛堥噸寤烘暣妫靛瓙鏍戯級銆?*/
    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            val snap = repository.deleteNode(nodeId)
            deleteTarget = null
            shellVm.emitSnackbar("鍒犻櫎鎴愬姛") {
                if (snap != null) viewModelScope.launch { repository.restoreNodeDelete(snap) }
            }
        }
    }

    /** 缂栬緫寮圭獥銆屽垹闄ゃ€嶏細鐩存帴鍒犻櫎骞跺叧闂紝鍙挙閿€銆?*/
    fun deleteNodeFromRename(node: NodeEntity) {
        viewModelScope.launch {
            val snap = repository.deleteNode(node.id)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("鍒犻櫎鎴愬姛") {
                if (snap != null) viewModelScope.launch { repository.restoreNodeDelete(snap) }
            }
        }
    }


    /** 鎺掕繘鏃ョ▼锛氶€夋棩鏈?+ 鏃舵锛屾爣棰?= 鑺傜偣鍚嶏紝nodeId = 璇ヨ妭鐐癸紝鍒嗘暟绌恒€傛垚鍔熷脊銆屼繚瀛樻垚鍔熴€? 鎾ら攢銆?*/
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
            shellVm.emitSnackbar("淇濆瓨鎴愬姛") {
                viewModelScope.launch { repository.deleteArrangement(entity.id) }
            }
        }
    }
}
