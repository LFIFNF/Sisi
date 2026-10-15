package app.sishi.ui.history

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sishi.data.repo.SishiRepository
import app.sishi.data.session.DataSnapshot
import app.sishi.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class HistoryViewModel(val repository: SishiRepository) : ViewModel() {
    data class State(val snapshot: DataSnapshot? = null, val projection: HistoryProjection = HistoryProjection(emptyList(), emptyList()))
    /** Tick near minute boundaries so logical day can flip without 1Hz recomposition. */
    private val dayTick = flow {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            emit(now)
            val sec = 60 - now.second
            delay(((sec.coerceIn(1, 60)) * 1000L))
        }
    }
    private var cachedInput: DataSnapshot? = null
    private var cachedDay: java.time.LocalDate? = null
    private var cachedProjection = HistoryProjection(emptyList(), emptyList())
    val state = combine(repository.historyData, dayTick) { snapshot, now ->
        val day = logicalToday(now, snapshot.settings.nightBelongsToPrevious)
        val input = snapshot.copy(expansions = emptyList(), revision = 0)
        if (cachedInput != input || cachedDay != day) {
            cachedProjection = withContext(Dispatchers.Default) { projectHistory(snapshot, day) }
            cachedInput = input; cachedDay = day
        }
        State(snapshot, cachedProjection)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), State())
    var segment by mutableStateOf(0)
    var recycle by mutableStateOf(false)
    var message by mutableStateOf("")
    var menu by mutableStateOf<HistoryRow?>(null)
    var detail by mutableStateOf<app.sishi.data.db.ArrangementEntity?>(null)
    var exportKey: String? = null
    var exportDate: String? = null
    var exportTarget by mutableStateOf<HistoryRow?>(null)
    var selectedExportFields by mutableStateOf(HistoryExportField.entries.toSet())
    var pendingExportFields: Set<HistoryExportField> = emptySet()
    private val pendingExpansion = mutableMapOf<String, Boolean>()
    // Date folding is session-only; never load or write the persisted expansion table.
    var dateExpansions by mutableStateOf<Map<String, Boolean>>(emptyMap())
        private set
    fun run(action: suspend () -> Unit) { viewModelScope.launch {
        try { action() } catch (e: CancellationException) { if (isActive) message = e.message ?: "操作已取消"; else throw e }
        catch (e: Exception) { message = e.message ?: "操作失败" }
    } }
    fun toggle(row: HistoryRow) {
        if (!row.canExpand) return
        if (row.kind == "DATE_GROUP") {
            dateExpansions = dateExpansions + (row.key to !(dateExpansions[row.key] ?: row.defaultExpanded))
            return
        }
        val saved = state.value.snapshot?.expansions?.associate { it.rowKey to it.expanded }.orEmpty()
        val next = !(pendingExpansion[row.key] ?: saved[row.key] ?: row.defaultExpanded)
        pendingExpansion[row.key] = next
        run { try { repository.expandHistory(row.key, next) } finally { if (pendingExpansion[row.key] == next) pendingExpansion.remove(row.key) } }
    }
    fun hide(row: HistoryRow) { menu = null; run { repository.hideHistory(row.hideType!!, row.hideValue!!, row.title) } }
    fun cancel(row: HistoryRow) { menu = null; run {
        if (row.completion != null) repository.cancelCompletion(row.completion.id)
        else if (row.node != null) repository.cancelNodeComplete(row.node.id)
        else row.arrangement?.let { repository.cancelArrangementComplete(it.id) }
    } }
    fun restore(key: String) = run { repository.restoreHistory(key); message = "已恢复展示；仍受父级隐藏、折叠及按项目门槛限制，可在按日期查看" }
    fun purge(key: String?) = run { repository.purgeHistory(key); message = "已从回收站移除，业务数据未改变" }
}
