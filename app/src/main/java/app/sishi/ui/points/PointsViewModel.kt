package app.sishi.ui.points

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sishi.data.db.SpendEntity
import app.sishi.data.repo.SishiRepository
import app.sishi.domain.SpendError
import app.sishi.domain.balance
import app.sishi.domain.logicalToday
import app.sishi.domain.uid
import app.sishi.ui.shell.AppShellViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PointsViewModel(
    private val repository: SishiRepository,
    private val shellVm: AppShellViewModel
) : ViewModel() {

    data class DayView(
        val date: String,
        val gain: Int,
        val spends: List<SpendEntity>
    )

    data class MonthView(
        val yearMonth: String, // YYYY-MM
        val gain: Int,
        val loss: Int,
        val days: List<DayView>
    )

    data class UiState(
        val balance: Int = 0,
        val months: List<MonthView> = emptyList()
    )

    sealed interface SpendSheetState {
        data object Hidden : SpendSheetState
        data object Add : SpendSheetState
        data class Edit(val spend: SpendEntity) : SpendSheetState
    }

    val state: StateFlow<UiState> = repository.historyData.map { snapshot ->
        val arrangements = snapshot.arrangements
        val spends = snapshot.spends
        val policies = snapshot.policies
        val monthKeys = (
            arrangements.map { it.date.take(7) } + spends.map { it.date.take(7) }
            ).distinct().sortedDescending()
        val months = monthKeys.mapNotNull { ym ->
            val gain = app.sishi.domain.scoreBySlot(arrangements.filter { it.date.startsWith(ym) }, policies).values.sum()
            val loss = spends.filter { it.date.startsWith(ym) }.sumOf { it.amount }
            val dayKeys = (
                arrangements.filter { it.date.startsWith(ym) }.map { it.date } +
                    spends.filter { it.date.startsWith(ym) }.map { it.date }
                ).distinct().sortedDescending()
            val days = dayKeys.mapNotNull { date ->
                val dayGain = app.sishi.domain.dayScore(arrangements, date, policies)
                val daySpends = spends.filter { it.date == date }.sortedBy { it.createdAt }
                // 修改后当天既无得分也无扣分 → 不显示该日期
                if (dayGain == 0 && daySpends.isEmpty()) null
                else DayView(date = date, gain = dayGain, spends = daySpends)
            }
            // 某月没有任何有记录的日期 → 该月也不显示
            if (days.isEmpty()) null
            else MonthView(ym, gain, loss, days)
        }
        UiState(balance = balance(arrangements, spends, policies), months = months)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** 月折叠状态：默认全部展开。 */
    var expandedMonths by mutableStateOf(setOf<String>())
        private set

    var spendSheet by mutableStateOf<SpendSheetState>(SpendSheetState.Hidden)
        private set

    var spendError by mutableStateOf<String?>(null)
        private set

    var menuTarget by mutableStateOf<SpendEntity?>(null)
        private set

    fun toggleMonth(yearMonth: String) {
        expandedMonths = if (yearMonth in expandedMonths) expandedMonths - yearMonth
        else expandedMonths + yearMonth
    }

    fun showAddSpend() {
        spendError = null
        spendSheet = SpendSheetState.Add
    }

    fun showEditSpend(spend: SpendEntity) {
        spendError = null
        spendSheet = SpendSheetState.Edit(spend)
    }

    fun dismissSpendSheet() {
        spendSheet = SpendSheetState.Hidden
    }

    fun saveSpend(amount: Int, note: String) {
        viewModelScope.launch {
            val error = when (val s = spendSheet) {
                SpendSheetState.Hidden -> null
                SpendSheetState.Add -> {
                    val entity = SpendEntity(
                        id = uid("s_"),
                        date = logicalToday().toString(),
                        amount = amount,
                        note = note,
                        createdAt = LocalDateTime.now().toString()
                    )
                    val err = repository.addSpend(entity)
                    if (err == null) {
                        shellVm.emitSnackbar("保存成功") {
                            viewModelScope.launch { repository.deleteSpend(entity.id) }
                        }
                    }
                    err
                }
                is SpendSheetState.Edit -> {
                    val original = s.spend
                    val err = repository.updateSpend(original.copy(amount = amount, note = note))
                    // 未做任何修改就关闭：不弹「保存成功」
                    val unchanged = original.amount == amount && original.note == note
                    if (err == null && !unchanged) {
                        shellVm.emitSnackbar("保存成功") {
                            viewModelScope.launch { repository.updateSpend(original) }
                        }
                    }
                    err
                }
            }
            spendError = error?.let { errorText(it) }
            if (error == null) spendSheet = SpendSheetState.Hidden
        }
    }

    fun deleteSpend(id: String) {
        val entity = menuTarget
        viewModelScope.launch {
            repository.deleteSpend(id)
            menuTarget = null
            shellVm.emitSnackbar("删除成功") {
                if (entity != null) viewModelScope.launch { repository.addSpend(entity) }
            }
        }
    }

    /** 编辑弹窗「删除」：直接删除并关闭，可撤销。 */
    fun deleteSpendFromEdit(entity: SpendEntity) {
        viewModelScope.launch {
            repository.deleteSpend(entity.id)
            spendSheet = SpendSheetState.Hidden
            shellVm.emitSnackbar("删除成功") {
                viewModelScope.launch { repository.addSpend(entity) }
            }
        }
    }

    fun openMenu(spend: SpendEntity) {
        menuTarget = spend
    }

    fun dismissMenu() {
        menuTarget = null
    }

    private fun errorText(error: SpendError): String = when (error) {
        SpendError.InvalidAmount -> "金额需为 ≥ 1 的整数"
        SpendError.MissingNote -> "备注必填"
        SpendError.InsufficientBalance -> "积分不足"
    }
}
