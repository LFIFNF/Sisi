package app.sishi.ui.shell

import androidx.lifecycle.ViewModel
import app.sishi.data.repo.SishiRepository
import app.sishi.domain.Slot
import app.sishi.domain.logicalToday
import app.sishi.domain.monthTarget
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** 全局临时提示（Snackbar）：保存/删除成功，可带「撤销」动作。 */
data class SnackbarEvent(
    val message: String,
    val actionLabel: String = "撤销",
    val onAction: (() -> Unit)? = null
)

/** 四个 Tab 共享的 App 级状态：选中的日期 + 小部件深链目标 + 全局 Snackbar。 */
class AppShellViewModel(
    private val repository: SishiRepository,
    initialNightBelongsToPrevious: Boolean = true
) : ViewModel() {

    /** 「夜」时段归属（true=归前一天，默认）。设置变化时同步刷新选中日期。 */
    private val _nightBelongsToPrevious = MutableStateFlow(initialNightBelongsToPrevious)
    val nightBelongsToPrevious: StateFlow<Boolean> = _nightBelongsToPrevious.asStateFlow()

    private val _selectedDate = MutableStateFlow(
        logicalToday(now = java.time.ZonedDateTime.now(), nightBelongsToPrevious = initialNightBelongsToPrevious)
    )
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _deepLinkSlot = MutableStateFlow<Slot?>(null)
    val deepLinkSlot: StateFlow<Slot?> = _deepLinkSlot.asStateFlow()

    /** 小部件「+」请求：值为 true 时今日 Tab 应弹出添加安排。 */
    private val _widgetAdd = MutableStateFlow(false)
    val widgetAdd: StateFlow<Boolean> = _widgetAdd.asStateFlow()

    /** 全局 Snackbar 事件流（AppShell 收集显示，底部 Tab 栏上方，5 秒自动隐藏）。 */
    private val _snackbars = Channel<SnackbarEvent>(Channel.BUFFERED)
    val snackbars: Flow<SnackbarEvent> = _snackbars.receiveAsFlow()

    fun emitSnackbar(message: String, onAction: (() -> Unit)? = null) {
        _snackbars.trySend(SnackbarEvent(message, "撤销", onAction))
    }

    fun requestAdd() {
        _widgetAdd.value = true
    }

    /** 设置里修改「夜」时段归属：更新状态，并让选中日期跟随新的逻辑今日。 */
    fun onNightOwnershipChanged(nightBelongsToPrevious: Boolean) {
        _nightBelongsToPrevious.value = nightBelongsToPrevious
        _selectedDate.value = logicalToday(
            now = java.time.ZonedDateTime.now(),
            nightBelongsToPrevious = nightBelongsToPrevious
        )
    }

    fun consumeAdd() {
        _widgetAdd.value = false
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun prevMonth() {
        _selectedDate.value = monthTarget(_selectedDate.value, -1)
    }

    fun nextMonth() {
        _selectedDate.value = monthTarget(_selectedDate.value, 1)
    }

    /** 小部件深链：落到今日 Tab，selectedDate 设为深链日期（缺省逻辑今日）。 */
    fun onDeepLink(date: LocalDate, slot: Slot?) {
        _selectedDate.value = date
        _deepLinkSlot.value = slot
    }

    fun consumeDeepLinkSlot() {
        _deepLinkSlot.value = null
    }
}
