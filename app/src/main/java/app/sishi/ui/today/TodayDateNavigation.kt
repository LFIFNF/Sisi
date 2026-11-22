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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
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
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** 列表无限拼接：窗口上限（天）。 */
private const val LIST_MAX_DAYS = 730L

/** 列表无限拼接：每次拼接的步长（天）。 */
private const val LIST_PAGE_DAYS = 14L

private const val STRIP_PAGE_DAYS = 45L

private const val STRIP_MAX_DAYS = 730L

/** 今日栏高亮样式：与桌面小部件一致（深灰底 + 浅黄字）。 */
internal val WidgetHlBg = Color(0xFF423D36)
internal val WidgetHlFg = Color(0xFFF0E2B0)

/** 从 LazyColumn item key 解析日期（key 形如 h_2026-09-18 / s_2026-09-18_Morning）。 */
private fun dateFromKey(key: String): LocalDate =
    LocalDate.parse(key.substringAfter('_').substringBefore('_'))

@Composable
internal fun TodayDateNavigation(
    state: TodayViewModel.UiState,
    shellVm: AppShellViewModel,
    menu: @Composable () -> Unit,
    content: @Composable (LazyListState, List<LocalDate>) -> Unit
) {
    val updatedState by rememberUpdatedState(state)
    val deepLinkSlot by shellVm.deepLinkSlot.collectAsState()
    // Start on the selected day and do not restore a stale viewport from the previous app process.
    val listState = remember {
        LazyListState(firstVisibleItemIndex = (LIST_PAGE_DAYS * (Slot.entries.size + 2)).toInt())
    }
    val stripState = remember {
        LazyListState(firstVisibleItemIndex = STRIP_PAGE_DAYS.toInt())
    }
    // 双向滚动同步：程序滚动计数器（>0 表示正在被代码滚动，用户滑动检测需跳过）
    val programmatic = remember { AtomicInteger(0) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var todayScrollRequest by remember { mutableStateOf(0) }

    // ---- 日期横滑条：可跨月扩展；月份框按 1 号位置滞后切换 ----
    var stripStart by remember { mutableStateOf(state.today.minusDays(STRIP_PAGE_DAYS)) }
    var stripEnd by remember { mutableStateOf(state.today.plusDays(STRIP_PAGE_DAYS)) }
    val stripDates = remember(stripStart, stripEnd) {
        buildList {
            var d = stripStart
            while (!d.isAfter(stripEnd)) {
                add(d)
                d = d.plusDays(1)
            }
        }
    }
    var displayMonth by remember { mutableStateOf(YearMonth.from(state.selectedDate)) }
    val stripPaging = remember { mutableStateOf(false) }

    fun ensureStripContains(date: LocalDate) {
        if (date.isBefore(stripStart)) {
            stripStart = date.minusDays(STRIP_PAGE_DAYS)
            if (stripStart.plusDays(STRIP_MAX_DAYS).isBefore(stripEnd)) {
                stripEnd = stripStart.plusDays(STRIP_MAX_DAYS)
            }
        } else if (date.isAfter(stripEnd)) {
            stripEnd = date.plusDays(STRIP_PAGE_DAYS)
            if (stripEnd.minusDays(STRIP_MAX_DAYS).isAfter(stripStart)) {
                stripStart = stripEnd.minusDays(STRIP_MAX_DAYS)
            }
        }
    }

    // ---- 任务列表：与日期条同级可扩展，不再卡在约 30 天窗口 ----
    var windowStart by remember { mutableStateOf(state.selectedDate.minusDays(LIST_PAGE_DAYS)) }
    var windowEnd by remember { mutableStateOf(state.selectedDate.plusDays(LIST_PAGE_DAYS)) }
    val listDates = remember(windowStart, windowEnd) {
        buildList {
            var d = windowStart
            while (!d.isAfter(windowEnd)) {
                add(d)
                d = d.plusDays(1)
            }
        }
    }
    val listPaging = remember { mutableStateOf(false) }

    fun ensureListContains(date: LocalDate) {
        if (date.isBefore(windowStart)) {
            windowStart = date.minusDays(LIST_PAGE_DAYS)
            if (windowStart.plusDays(LIST_MAX_DAYS).isBefore(windowEnd)) {
                windowEnd = windowStart.plusDays(LIST_MAX_DAYS)
            }
        } else if (date.isAfter(windowEnd)) {
            windowEnd = date.plusDays(LIST_PAGE_DAYS)
            if (windowEnd.minusDays(LIST_MAX_DAYS).isAfter(windowStart)) {
                windowStart = windowEnd.minusDays(LIST_MAX_DAYS)
            }
        }
    }

    fun dateKeyIndex(date: LocalDate): Int =
        java.time.temporal.ChronoUnit.DAYS.between(windowStart, date).toInt().coerceAtLeast(0) *
            (Slot.entries.size + 2)
    fun visibleListDate(): LocalDate? {
        val key = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String ?: return null
        return runCatching { dateFromKey(key) }.getOrNull()
    }

    fun visibleStripDate(): LocalDate? =
        stripDates.getOrNull(stripState.firstVisibleItemIndex)

    // 选中日：两边扩展并带动画对齐（点击 / 选月 /「今天」）
    LaunchedEffect(state.selectedDate, todayScrollRequest) {
        ensureStripContains(state.selectedDate)
        ensureListContains(state.selectedDate)
        displayMonth = YearMonth.from(state.selectedDate)
        val stripIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, state.selectedDate).toInt().coerceAtLeast(0)
        val listIdx = dateKeyIndex(state.selectedDate)
        programmatic.incrementAndGet()
        try {
            stripState.animateScrollToItem(stripIdx)
            listState.animateScrollToItem(listIdx.coerceAtLeast(0))
        } finally {
            programmatic.decrementAndGet()
        }
    }

    // 日期条边缘扩展
    LaunchedEffect(stripState, stripStart, stripEnd) {
        snapshotFlow {
            val info = stripState.layoutInfo
            Triple(
                info.visibleItemsInfo.firstOrNull()?.index,
                info.visibleItemsInfo.lastOrNull()?.index,
                stripDates.size
            )
        }.collect { (first, last, size) ->
            if (stripPaging.value || programmatic.get() != 0 || first == null || last == null || size == 0) return@collect
            when {
                first <= 2 -> {
                    val keep = stripDates.getOrNull(first) ?: return@collect
                    stripPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        stripStart = stripStart.minusDays(STRIP_PAGE_DAYS)
                        if (stripStart.plusDays(STRIP_MAX_DAYS).isBefore(stripEnd)) {
                            stripEnd = stripStart.plusDays(STRIP_MAX_DAYS)
                        }
                        val newIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, keep).toInt().coerceAtLeast(0)
                        stripState.scrollToItem(newIdx)
                    } finally {
                        programmatic.decrementAndGet()
                        stripPaging.value = false
                    }
                }
                last >= size - 3 -> {
                    val keep = stripDates.getOrNull(first) ?: return@collect
                    stripPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        stripEnd = stripEnd.plusDays(STRIP_PAGE_DAYS)
                        if (stripEnd.minusDays(STRIP_MAX_DAYS).isAfter(stripStart)) {
                            stripStart = stripEnd.minusDays(STRIP_MAX_DAYS)
                        }
                        val newIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, keep).toInt().coerceAtLeast(0)
                        stripState.scrollToItem(newIdx)
                    } finally {
                        programmatic.decrementAndGet()
                        stripPaging.value = false
                    }
                }
            }
        }
    }

    // 月份框：基于左缘日期（1 号贴左边 / 1 号离开左边）
    // 月份框年月 = 日期条上紧挨其右侧（当前左缘可见）那一天的年月
    LaunchedEffect(stripState, stripDates) {
        snapshotFlow {
            stripDates.getOrNull(stripState.firstVisibleItemIndex)
        }.collect { leftDate ->
            if (leftDate == null) return@collect
            val month = monthFromStripLeft(leftDate)
            if (month != displayMonth) displayMonth = month
        }
    }

    // 任务列表边缘扩展（可滑到任意已扩展日期，上限与日期条同级）
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.key as? String
            val last = info.visibleItemsInfo.lastOrNull()?.key as? String
            first to last
        }.collect { keys ->
            if (listPaging.value || programmatic.get() != 0) return@collect
            val firstKey = keys.first ?: return@collect
            val lastKey = keys.second ?: firstKey
            val firstDate = dateFromKey(firstKey)
            val lastDate = dateFromKey(lastKey)
            when {
                !firstDate.isAfter(windowStart.plusDays(1)) -> {
                    listPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        windowStart = windowStart.minusDays(LIST_PAGE_DAYS)
                        if (windowStart.plusDays(LIST_MAX_DAYS).isBefore(windowEnd)) {
                            windowEnd = windowStart.plusDays(LIST_MAX_DAYS)
                        }
                        listState.scrollToItem(dateKeyIndex(firstDate).coerceAtLeast(0))
                    } finally {
                        programmatic.decrementAndGet()
                        listPaging.value = false
                    }
                }
                !lastDate.isBefore(windowEnd.minusDays(1)) -> {
                    listPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        windowEnd = windowEnd.plusDays(LIST_PAGE_DAYS)
                        if (windowEnd.minusDays(LIST_MAX_DAYS).isAfter(windowStart)) {
                            windowStart = windowEnd.minusDays(LIST_MAX_DAYS)
                        }
                        listState.scrollToItem(dateKeyIndex(firstDate).coerceAtLeast(0))
                    } finally {
                        programmatic.decrementAndGet()
                        listPaging.value = false
                    }
                }
            }
        }
    }

    // 小部件深链：滚到目标日时段
    LaunchedEffect(deepLinkSlot) {
        val slot = deepLinkSlot ?: return@LaunchedEffect
        val s = updatedState
        val sel = s.selectedDate
        ensureListContains(sel)
        val dayIdx = dateKeyIndex(sel)
        val nonEmptyBefore = Slot.entries
            .filter { it.ordinal < slot.ordinal }
            .count { s.arrangementsOf(sel, it).isNotEmpty() }
        programmatic.incrementAndGet()
        try {
            listState.animateScrollToItem(dayIdx + 1 + nonEmptyBefore)
        } finally {
            programmatic.decrementAndGet()
        }
        shellVm.consumeDeepLinkSlot()
    }

    // ---- 双向跟随：停下后带动画对齐；忽略程序滚动与分页，避免回弹闪烁 ----
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (inProgress) return@collect
                delay(48)
                if (programmatic.get() != 0 || listPaging.value || stripPaging.value) return@collect
                if (listState.isScrollInProgress || stripState.isScrollInProgress) return@collect
                val d = visibleListDate() ?: return@collect
                val stripDate = visibleStripDate()
                if (stripDate == d && stripState.firstVisibleItemScrollOffset == 0) return@collect
                programmatic.incrementAndGet()
                try {
                    ensureStripContains(d)
                    val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt().coerceAtLeast(0)
                    stripState.animateScrollToItem(idx)
                } finally {
                    programmatic.decrementAndGet()
                }
            }
    }

    LaunchedEffect(stripState) {
        snapshotFlow { stripState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (inProgress) return@collect
                delay(48)
                if (programmatic.get() != 0 || listPaging.value || stripPaging.value) return@collect
                if (listState.isScrollInProgress || stripState.isScrollInProgress) return@collect
                val d = visibleStripDate() ?: return@collect
                val listDate = visibleListDate()
                if (listDate == d) return@collect
                programmatic.incrementAndGet()
                try {
                    ensureListContains(d)
                    val listIdx = dateKeyIndex(d).coerceAtLeast(0)
                    listState.animateScrollToItem(listIdx)
                } finally {
                    programmatic.decrementAndGet()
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
                if (stripLeftDay != null && stripLeftDay != state.today) {
                    TextButton(onClick = {
                        shellVm.selectDate(state.today)
                        todayScrollRequest++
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
                date = displayMonth.atDay(1), onClick = { showMonthPicker = true })
            Spacer(Modifier.width(8.dp))
            LazyRow(
                state = stripState,
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stripDates.forEach { d ->
                    item(key = "s_$d") {
                        DayCell(
                            date = d,
                            today = state.today,
                            selected = d == state.selectedDate,
                            isToday = d == state.today,
                            statuses = state.statusesOf(d),
                            modifier = Modifier.width(48.dp),
                            onClick = { shellVm.selectDate(d) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        content(listState, listDates)
    }

    // 月份选择框：点击日期栏左侧月份方块弹出（风格与本体一致）
    if (showMonthPicker) {
        MonthPickerSheet(
            selected = state.selectedDate,
            today = state.today,
            onPick = { d ->
                shellVm.selectDate(d)
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false }
        )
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
