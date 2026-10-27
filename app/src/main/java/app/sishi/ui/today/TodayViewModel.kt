package app.sishi.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NameUseEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.repo.SishiRepository
import app.sishi.domain.Slot
import app.sishi.domain.logicalToday
import app.sishi.domain.uid
import app.sishi.ui.shell.AppShellViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TodayViewModel(
    private val repository: SishiRepository,
    private val shellVm: AppShellViewModel
) : ViewModel() {

    data class UiState(
        val selectedDate: LocalDate = logicalToday(),
        val today: LocalDate = logicalToday(),
        val arrangements: List<ArrangementEntity> = emptyList(),
        val nodes: List<NodeEntity> = emptyList(),
        val nameUses: List<NameUseEntity> = emptyList(),
        val recurrences: List<RecurrenceEntity> = emptyList(),
        val policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList(),
        val arrangementsBySlot: Map<Pair<String, String>, List<ArrangementEntity>> = emptyMap(),
        val currentSlot: Slot = app.sishi.domain.currentSlot()
    ) {
        fun dayScore(date: LocalDate): Int =
            app.sishi.domain.dayScore(arrangements, date.toString(), policies)

        fun arrangementsOf(date: LocalDate, slot: Slot): List<ArrangementEntity> =
            arrangementsBySlot[date.toString() to slot.storage].orEmpty()

        fun statusesOf(date: LocalDate): List<app.sishi.domain.SlotStatus> =
            Slot.entries.map { slot ->
                val list = arrangementsOf(date, slot)
                when {
                    list.isEmpty() -> app.sishi.domain.SlotStatus.Empty
                    list.all { it.completedAt != null } -> app.sishi.domain.SlotStatus.Done
                    else -> app.sishi.domain.SlotStatus.Open
                }
            }
    }

    sealed interface SheetState {
        data object Hidden : SheetState
        data class Add(val date: LocalDate, val defaultSlot: Slot? = null) : SheetState
        data class Edit(val arrangement: ArrangementEntity) : SheetState
        data class AddProgress(
            val arrangement: ArrangementEntity,
            val isEdit: Boolean,
            val initialName: String
        ) : SheetState
    }

    /** Minute-aligned tick: refresh logical today / current slot without 1Hz recomposition. */
    private val clockTick = kotlinx.coroutines.flow.flow {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            emit(now)
            delay(((60 - now.second).coerceIn(1, 60)) * 1000L)
        }
    }

    val state: StateFlow<UiState> = combine(
        shellVm.selectedDate,
        repository.historyData,
        shellVm.nightBelongsToPrevious,
        clockTick
    ) { date, snapshot, nightPrev, now ->
        val arrangements = snapshot.arrangements
        UiState(
            selectedDate = date,
            today = logicalToday(now = now, nightBelongsToPrevious = nightPrev),
            arrangements = arrangements,
            nodes = snapshot.nodes,
            nameUses = snapshot.names,
                recurrences = snapshot.recurrences,
            policies = snapshot.policies,
            arrangementsBySlot = arrangements.groupBy { it.date to it.slot }
                .mapValues { (_, rows) -> rows.sortedBy { it.createdAt } },
            currentSlot = app.sishi.domain.currentSlot(now)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    var sheetState by mutableStateOf<SheetState>(SheetState.Hidden)
        private set

    var menuTarget by mutableStateOf<ArrangementEntity?>(null)
        private set

    fun showAdd(date: LocalDate, slot: Slot? = null) {
        sheetState = SheetState.Add(date, slot)
    }

    fun showEdit(arrangement: ArrangementEntity) {
        // 编辑态：用被点中那条填表，禁止沿用上一次表单
        sheetState = SheetState.Edit(arrangement)
    }

    fun dismissSheet() {
        sheetState = SheetState.Hidden
    }

    fun openMenu(arrangement: ArrangementEntity) {
        menuTarget = arrangement
    }

    fun dismissMenu() {
        menuTarget = null
    }

    /** 长按「添加节点/修改节点」：仅项目任务可用，弹出子级命名输入框；本条安排已生成过进度则转为编辑态。 */
    fun showAddProgress(arrangement: ArrangementEntity, isEdit: Boolean = false) {
        if (state.value.nodes.none { it.id == arrangement.nodeId }) {
            menuTarget = null
            viewModelScope.launch { shellVm.emitSnackbar("来源项目已删除，无法添加或修改项目节点") }
            return
        }
        sheetState = SheetState.AddProgress(
            arrangement = arrangement,
            isEdit = isEdit,
            initialName = if (isEdit) state.value.nodes.first { it.id == arrangement.nodeId }.name else ""
        )
        menuTarget = null
    }

    /** 添加 / 编辑保存（编辑时日期 = 当前选中日，与 Web 一致）。成功弹「保存成功」+ 撤销。 */
    suspend fun saveArrangement(date: LocalDate, title: String, slot: Slot, score: Int?, nodeId: String?, record: String, sourceRecurrenceId: String? = null, dismissedFixedIds: Set<String> = emptySet()) {
        val now = LocalDateTime.now().toString()
        val captured = sheetState
        when (val s = captured) {
            is SheetState.Add -> {
                val entity = ArrangementEntity(
                    id = uid("a_"),
                    date = date.toString(),
                    slot = slot.storage,
                    title = title,
                    nodeId = nodeId,
                    score = null,
                    record = "",
                    completedAt = null,
                    createdAt = now,
                    sourceRecurrenceId = sourceRecurrenceId
                )
                repository.atomic {
                    repository.addArrangement(entity)
                    if (nodeId != null) repository.activateTopicForArrangement(nodeId)
                    if (sourceRecurrenceId != null) {
                        repository.anchorIntervalReminder(sourceRecurrenceId, date, app.sishi.domain.ReminderAnchorSource.SCHEDULED)
                    }
                    repository.dismissFixedReminders(dismissedFixedIds)
                }
                shellVm.emitSnackbar("保存成功") {
                    viewModelScope.launch { repository.deleteArrangement(entity.id) }
                }
            }
            is SheetState.Edit -> {
                val original = s.arrangement
                repository.editArrangement(
                    original.copy(
                        date = date.toString(),
                        slot = slot.storage,
                        title = title,
                        nodeId = nodeId,
                        score = score,
                        record = record
                    ), baseline = original
                )
                // 未做任何修改就关闭：不弹「保存成功」
                val unchanged = original.date == date.toString() &&
                    original.slot == slot.storage &&
                    original.title == title &&
                    original.nodeId == nodeId &&
                    original.score == score && original.record == app.sishi.domain.normalizeRecord(record)
                if (!unchanged) {
                    shellVm.emitSnackbar("保存成功") {
                        viewModelScope.launch { repository.updateArrangement(original) }
                    }
                }
            }
            SheetState.Hidden -> Unit
            is SheetState.AddProgress -> Unit
        }
    }

    fun deleteArrangement(id: String) {
        viewModelScope.launch {
            val deleted = repository.deleteArrangementUndoable(id)
            menuTarget = null
            shellVm.emitSnackbar("删除成功") {
                if (deleted != null) viewModelScope.launch { repository.restoreArrangementDelete(deleted) }
            }
        }
    }

    /** 编辑弹窗「删除」：直接删除并关闭，可撤销。 */
    fun deleteArrangementFromEdit(entity: ArrangementEntity) {
        viewModelScope.launch {
            val deleted = repository.deleteArrangementUndoable(entity.id)
            sheetState = SheetState.Hidden
            shellVm.emitSnackbar("删除成功") {
                if (deleted != null) viewModelScope.launch { repository.restoreArrangementDelete(deleted) }
            }
        }
    }

    fun completeArrangement(id: String) {
        viewModelScope.launch {
            repository.completeArrangementFromDay(id)
            menuTarget = null
        }
    }

    /** 取消完成：挂项目的还原该节点（及其全部安排）；临时只还原这一条。 */
    fun cancelComplete(entity: ArrangementEntity) {
        viewModelScope.launch {
            if (entity.nodeId == null || repository.snapshotNodes().none { it.id == entity.nodeId }) {
                repository.cancelArrangementComplete(entity.id)
            } else {
                repository.cancelNodeComplete(entity.nodeId)
            }
            menuTarget = null
        }
    }

    /**
     * 「添加节点」保存：新增子节点并替换触发的安排；仅显式完成保存才标记完成。
     * 「修改节点」保存：仅改已生成子节点的名称，并同步安排标题，不新增节点、不改 nodeId/completedAt。
     */
    fun saveProgress(name: String, markCompleted: Boolean) {
        val s = sheetState as? SheetState.AddProgress ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            sheetState = SheetState.Hidden
            return
        }
        viewModelScope.launch {
          repository.atomic {
            val original = repository.snapshotArrangements().firstOrNull { it.id == s.arrangement.id } ?: return@atomic
            check(original.nodeId == s.arrangement.nodeId) { "安排来源已改变，请重新打开" }
            if (repository.snapshotNodes().none { it.id == original.nodeId }) {
                sheetState = SheetState.Hidden
                shellVm.emitSnackbar("来源项目已删除，无法添加或修改项目节点")
                return@atomic
            }
            if (s.isEdit) {
                val nodeId = original.nodeId ?: return@atomic
                val node = repository.snapshotNodes().firstOrNull { it.id == nodeId } ?: return@atomic
                val originalNodeName = node.name
                repository.updateNode(node.copy(name = trimmed), baseline = node)
                repository.updateArrangement(original.copy(title = trimmed))
                val savedNode = repository.snapshotNodes().first { it.id == nodeId }
                val savedArrangement = repository.snapshotArrangements().first { it.id == original.id }
                sheetState = SheetState.Hidden
                shellVm.emitSnackbar("保存成功") {
                    viewModelScope.launch { repository.atomic {
                        check(repository.snapshotNodes().firstOrNull { it.id == nodeId } == savedNode &&
                            repository.snapshotArrangements().firstOrNull { it.id == original.id } == savedArrangement) { "数据已被后续修改，不能撤销本次节点修改" }
                        repository.updateNode(node.copy(name = originalNodeName), baseline = savedNode)
                        repository.updateArrangement(original)
                    } }
                }
            } else {
                val parentId = original.nodeId ?: return@atomic
                val siblingCount = repository.snapshotNodes().count { it.parentId == parentId }
                val child = NodeEntity(
                    id = uid("n_"),
                    parentId = parentId,
                    name = trimmed,
                    collapsed = 1,
                    completedAt = if (markCompleted) original.date else null,
                    createdAt = LocalDateTime.now().toString(),
                    sortIndex = siblingCount
                )
                repository.addNode(child)
                repository.updateArrangement(
                    original.copy(
                        nodeId = child.id,
                        title = trimmed,
                        completedAt = if (markCompleted) original.date else null,
                        isProgress = 1
                    )
                )
                val savedArrangement = repository.snapshotArrangements().first { it.id == original.id }
                sheetState = SheetState.Hidden
                shellVm.emitSnackbar("保存成功") {
                    viewModelScope.launch { repository.atomic {
                        val currentNodes = repository.snapshotNodes()
                        val currentArrangements = repository.snapshotArrangements()
                        check(currentNodes.firstOrNull { it.id == child.id } == child && currentNodes.none { it.parentId == child.id } &&
                            currentArrangements.firstOrNull { it.id == original.id } == savedArrangement &&
                            currentArrangements.none { it.nodeId == child.id && it.id != original.id }) { "节点已有后续修改，不能撤销新增" }
                        repository.cancelNodeComplete(child.id)
                        repository.deleteNode(child.id)
                        repository.updateArrangement(original)
                    } }
                }
            }
          }
        }
    }

    fun deleteRecurrenceReminder(id: String) {
        viewModelScope.launch { repository.deleteRecurrence(id) }
    }

    suspend fun dismissIntervalReminder(id: String, today: java.time.LocalDate) =
        repository.anchorIntervalReminder(id, today, app.sishi.domain.ReminderAnchorSource.DISMISSED)

    suspend fun dismissFixedReminders(ids: Set<String>) = repository.dismissFixedReminders(ids)

    suspend fun restartVisibleReminders() = repository.restartVisibleReminders()
}
