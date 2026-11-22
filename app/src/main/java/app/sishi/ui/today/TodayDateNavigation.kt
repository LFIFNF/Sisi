package app.sishi.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.sishi.domain.Slot
import app.sishi.domain.SlotStatus
import app.sishi.domain.dayLabelPlain
import app.sishi.domain.dayLabelSelected
import app.sishi.domain.monthTitle
import app.sishi.domain.monthFromStripLeft
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.shell.MainPageHeader
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.AccentFg
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Muted
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.TodaySoft
import app.sishi.ui.theme.Serif
import java.time.LocalDate
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** 今日栏高亮样式：与桌面小部件一致（深灰底 + 浅黄字）。 */
internal val WidgetHlBg = Color(0xFF423D36)
internal val WidgetHlFg = Color(0xFFF0E2B0)
internal val TodayViewportDate = SemanticsPropertyKey<LocalDate>("TodayViewportDate")

private const val DATE_RANGE_RADIUS_DAYS = 100_000L

/** A lazy calendar with stable indices for ordinary scrolling and long-distance jumps. */
internal class TodayDateRange(center: LocalDate) {
    private val firstDay = (center.toEpochDay() - DATE_RANGE_RADIUS_DAYS).coerceAtLeast(LocalDate.MIN.toEpochDay())
    private val lastDay = (center.toEpochDay() + DATE_RANGE_RADIUS_DAYS).coerceAtMost(LocalDate.MAX.toEpochDay())
    val dayCount = (lastDay - firstDay + 1).toInt()
    val taskItemCount = dayCount * ITEMS_PER_DAY

    fun contains(date: LocalDate): Boolean = date.toEpochDay() in firstDay..lastDay

    fun date(dayIndex: Int): LocalDate = LocalDate.ofEpochDay(firstDay + dayIndex)
    fun dayIndex(date: LocalDate): Int = (date.toEpochDay() - firstDay).toInt()
    fun taskDate(itemIndex: Int): LocalDate = date(itemIndex / ITEMS_PER_DAY)
    fun taskIndex(date: LocalDate, slot: Slot? = null): Int =
        dayIndex(date) * ITEMS_PER_DAY + (slot?.let { it.ordinal + 1 } ?: 0)

    companion object {
        val ITEMS_PER_DAY = Slot.entries.size + 2
    }
}

@Composable
internal fun TodayDateNavigation(
    state: TodayViewModel.UiState,
    shellVm: AppShellViewModel,
    menu: @Composable () -> Unit,
    content: @Composable (LazyListState, TodayDateRange) -> Unit
) {
    val selectedDate by shellVm.selectedDate.collectAsState()
    val deepLinkSlot by shellVm.deepLinkSlot.collectAsState()
    var range by remember { mutableStateOf(TodayDateRange(selectedDate)) }
    val listState = remember { LazyListState(firstVisibleItemIndex = range.taskIndex(selectedDate, deepLinkSlot)) }
    val stripState = remember { LazyListState(firstVisibleItemIndex = range.dayIndex(selectedDate)) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var dateScrollRequest by remember { mutableIntStateOf(0) }
    var lastPositionedDate by remember { mutableStateOf(selectedDate) }
    var lastDateRequest by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var listFollowing by remember { mutableIntStateOf(0) }
    var stripFollowing by remember { mutableIntStateOf(0) }

    fun visibleStripDate(): LocalDate = range.date(stripState.firstVisibleItemIndex)

    // One explicit request positions both lists, including the slot for a widget deep link.
    LaunchedEffect(selectedDate, dateScrollRequest, deepLinkSlot) {
        val slot = deepLinkSlot
        if (slot == null && lastPositionedDate == selectedDate && lastDateRequest == dateScrollRequest) return@LaunchedEffect
        lastPositionedDate = selectedDate
        lastDateRequest = dateScrollRequest
        if (!range.contains(selectedDate)) range = TodayDateRange(selectedDate)
        val stripIndex = range.dayIndex(selectedDate)
        val taskIndex = range.taskIndex(selectedDate, slot)
        if (stripFollowing > 0 || stripState.firstVisibleItemIndex != stripIndex || stripState.firstVisibleItemScrollOffset != 0) {
            stripState.requestScrollToItem(stripIndex)
        }
        if (listFollowing > 0 || listState.firstVisibleItemIndex != taskIndex || listState.firstVisibleItemScrollOffset != 0) {
            listState.requestScrollToItem(taskIndex)
        }
        if (slot != null) shellVm.consumeDeepLinkSlot()
    }

    OnTodayUserScrollSettled(listState, { listFollowing > 0 }) {
        val target = range.dayIndex(range.taskDate(listState.firstVisibleItemIndex))
        if ((stripFollowing > 0 || !stripState.isScrollInProgress) &&
            (stripState.firstVisibleItemIndex != target || stripState.firstVisibleItemScrollOffset != 0)
        ) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                stripFollowing++
                try {
                    stripState.animateScrollToItem(target)
                } finally {
                    stripFollowing--
                }
            }
        }
    }
    OnTodayUserScrollSettled(stripState, { stripFollowing > 0 }) {
        val date = visibleStripDate()
        if ((listFollowing > 0 || !listState.isScrollInProgress) && range.taskDate(listState.firstVisibleItemIndex) != date) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                listFollowing++
                try {
                    listState.animateScrollToItem(range.taskIndex(date))
                } finally {
                    listFollowing--
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MainPageHeader(menu) {
            Spacer(Modifier.weight(1f))
            // 「今天」依据月份框右侧日期条左缘可见日（与月份框同一套 visibleStripDate）
            val stripLeftDay = visibleStripDate()
            Box(
                modifier = Modifier.width(112.dp).height(48.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (stripLeftDay != state.today) {
                    TextButton(onClick = {
                        shellVm.selectDate(state.today)
                        dateScrollRequest++
                    }) {
                        Text("回到今天", color = Accent)
                    }
                }
            }
        }

        // 日期栏：左侧月份方块（固定）+ 右侧日期横滑条（点击只选中）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonthBlock(
                date = monthFromStripLeft(visibleStripDate()).atDay(1), onClick = { showMonthPicker = true })
            Spacer(Modifier.width(8.dp))
            LazyRow(
                state = stripState,
                modifier = Modifier.weight(1f).testTag("today-date-strip")
                    .semantics { this[TodayViewportDate] = visibleStripDate() },
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(range.dayCount, key = { "s_${range.date(it)}" }) { index ->
                    val d = range.date(index)
                    DayCell(
                        date = d,
                        today = state.today,
                        selected = d == selectedDate,
                        isToday = d == state.today,
                        statuses = state.statusesOf(d),
                        modifier = Modifier.width(48.dp),
                        onClick = {
                            shellVm.selectDate(d)
                            dateScrollRequest++
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        content(listState, range)
    }

    // 月份选择框：点击日期栏左侧月份方块弹出（风格与本体一致）
    if (showMonthPicker) {
        MonthPickerSheet(
            selected = selectedDate,
            today = state.today,
            onPick = { d ->
                shellVm.selectDate(d)
                dateScrollRequest++
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false }
        )
    }

}

@Composable
private fun OnTodayUserScrollSettled(state: LazyListState, following: () -> Boolean, onSettled: () -> Unit) {
    val isFollowing by rememberUpdatedState(following)
    val settled by rememberUpdatedState(onSettled)
    LaunchedEffect(state) {
        var userScroll = false
        snapshotFlow { state.isScrollInProgress to isFollowing() }.collect { (scrolling, fromAnimation) ->
            if (scrolling) {
                if (!fromAnimation) userScroll = true
            } else if (userScroll) {
                userScroll = false
                if (!fromAnimation) settled()
            }
        }
    }
}

/** 月份方块：正方形 + 圆角，固定在日期栏最左侧（不随横滑移动）。 */
@Composable
private fun MonthBlock(date: LocalDate, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .background(Fg, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${date.year}",
                style = MaterialTheme.typography.labelSmall.copy(color = AccentFg.copy(alpha = 0.7f))
            )
            Text(
                text = monthTitle(date),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Serif, color = AccentFg)
            )
        }
    }
}

/** 月份选择框：年切换 + 12 个月网格，风格与本体一致。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthPickerSheet(
    selected: LocalDate,
    today: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var year by remember { mutableStateOf(selected.year) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Paper) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { year -= 1 }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "上一年")
                }
                Text(
                    text = "${year}年",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = Serif),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { year += 1 }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "下一年")
                }
            }
            Spacer(Modifier.height(4.dp))
            (1..12).chunked(4).forEach { rowMonths ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowMonths.forEach { m ->
                        val isCurrentMonth = year == today.year && m == today.monthValue
                        val isSelectedMonth = year == selected.year && m == selected.monthValue
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .background(
                                    color = when {
                                        isSelectedMonth -> Accent
                                        isCurrentMonth -> TodaySoft
                                        else -> Color.Transparent
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    // 选中的是本月 → 落到逻辑今日；否则落到该月 1 号
                                    val target = if (isCurrentMonth) today else LocalDate.of(year, m, 1)
                                    onPick(target)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${m}月",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isCurrentMonth) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelectedMonth) AccentFg else Fg
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 日期格：今日（isToday）固定为深灰底 + 浅黄字，底部圆点也浅黄；点击无闪烁、无持久选中样式。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    date: LocalDate,
    today: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    statuses: List<SlotStatus>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        isToday -> WidgetHlBg
        else -> Color.Transparent
    }
    // 日期文字：今日浅黄；过去灰；未来不变
    val fg = when {
        isToday -> WidgetHlFg
        date.isBefore(today) -> Muted
        else -> Fg
    }

    Column(
        modifier = modifier
            .background(bg, RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (selected) dayLabelSelected(date) else dayLabelPlain(date),
            style = MaterialTheme.typography.bodyMedium.copy(color = fg)
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            statuses.forEach { s ->
                Box(
                    when (s) {
                        // 无任务：灰边空心圆；有任务：实心点（今日浅黄）
                        SlotStatus.Empty -> Modifier
                            .size(6.dp)
                            .border(1.dp, Faint, CircleShape)
                        SlotStatus.Open -> Modifier
                            .size(6.dp)
                            .background(if (isToday) WidgetHlFg else Fg, CircleShape)
                        SlotStatus.Done -> Modifier
                            .size(6.dp)
                            .background(if (isToday) WidgetHlFg else Accent, CircleShape)
                    }
                )
            }
        }
    }
}
