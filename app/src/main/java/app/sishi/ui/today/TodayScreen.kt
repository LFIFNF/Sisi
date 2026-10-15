package app.sishi.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlin.math.roundToInt
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Switch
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.data.SettingsStore
import app.sishi.data.db.ArrangementEntity
import app.sishi.di.AppContainer
import app.sishi.domain.Slot
import app.sishi.domain.SlotStatus
import app.sishi.domain.currentSlot
import app.sishi.domain.dayLabelPlain
import app.sishi.domain.dayLabelSelected
import app.sishi.domain.label
import app.sishi.domain.monthTitle
import app.sishi.domain.nextDisplayMonth
import app.sishi.domain.shortDate
import app.sishi.domain.slotStatus
import app.sishi.domain.weekdayCn
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.ArrangementSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.AccentFg
import app.sishi.ui.theme.Bg
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Muted
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Spend
import app.sishi.ui.theme.TabularNumbers
import app.sishi.ui.theme.TodaySoft
import app.sishi.ui.theme.Serif
import app.sishi.widget.TodayWidgetUpdater
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** 列表无限拼接：窗口上限（天）。 */
private const val MAX_WINDOW_DAYS = 35L

/** 列表无限拼接：每次拼接的步长（天）。 */
private const val PAGE_DAYS = 7L

private const val STRIP_PAGE_DAYS = 45L

private const val STRIP_MAX_DAYS = 730L

/** 今日栏高亮样式：与桌面小部件一致（深灰底 + 浅黄字）。 */
private val WidgetHlBg = Color(0xFF423D36)
private val WidgetHlFg = Color(0xFFF0E2B0)

/** 从 LazyColumn item key 解析日期（key 形如 h_2026-09-18 / s_2026-09-18_Morning）。 */
private fun dateFromKey(key: String): LocalDate =
    LocalDate.parse(key.substringAfter('_').substringBefore('_'))

@Composable
fun TodayScreen(container: AppContainer, shellVm: AppShellViewModel) {
    val vm: TodayViewModel = viewModel { TodayViewModel(container.repository, shellVm) }
    val state by vm.state.collectAsState()
    val updatedState by rememberUpdatedState(state)
    val deepLinkSlot by shellVm.deepLinkSlot.collectAsState()
    val widgetAdd by shellVm.widgetAdd.collectAsState()
    val listState = rememberLazyListState()
    val stripState = rememberLazyListState()
    // 双向滚动同步：程序滚动计数器（>0 表示正在被代码滚动，用户滑动检测需跳过）
    val programmatic = remember { AtomicInteger(0) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var showSettings by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(IntRect.Zero) }
    var fontLevel by remember { mutableStateOf(SettingsStore.widgetFontLevel(context)) }
    var nightPrev by remember { mutableStateOf(SettingsStore.nightBelongsToPrevious(context)) }

    // ---- 日期横滑条：可跨月无限扩展（有上限），点击选中；月份框按「1 号」滞后切换 ----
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
    var stripLeftAnchor by remember { mutableStateOf<LocalDate?>(null) }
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

    // 选中日变化：扩展窗口并滚到该日；月份框跟随选中（点击/选月）
    LaunchedEffect(state.selectedDate) {
        ensureStripContains(state.selectedDate)
        displayMonth = YearMonth.from(state.selectedDate)
        val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, state.selectedDate).toInt().coerceAtLeast(0)
        programmatic.incrementAndGet()
        try {
            stripState.animateScrollToItem(idx)
        } finally {
            programmatic.decrementAndGet()
        }
    }

    // 滑到边缘时扩展日期条
    LaunchedEffect(stripState, stripStart, stripEnd) {
        snapshotFlow {
            val info = stripState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.index
            val last = info.visibleItemsInfo.lastOrNull()?.index
            Triple(first, last, stripDates.size)
        }.collect { (first, last, size) ->
            if (stripPaging.value || first == null || last == null || size == 0) return@collect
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
                        val newIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, keep).toInt()
                        stripState.scrollToItem(newIdx.coerceAtLeast(0))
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
                        val newIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, keep).toInt()
                        stripState.scrollToItem(newIdx.coerceAtLeast(0))
                    } finally {
                        programmatic.decrementAndGet()
                        stripPaging.value = false
                    }
                }
            }
        }
    }

    // 月份框：向左滑（看更晚日期）——该月 1 号完全贴左边才切到该月；
    // 向右滑（看更早日期）——当前展示月的 1 号完全离开左边（到其右侧）才切回上一月。
    LaunchedEffect(stripState, stripDates) {
        snapshotFlow {
            val idx = stripState.firstVisibleItemIndex
            val offset = stripState.firstVisibleItemScrollOffset
            val date = stripDates.getOrNull(idx)
            Triple(date, offset, idx)
        }.collect { (leftDate, offset, _) ->
            if (leftDate == null || programmatic.get() != 0) return@collect
            val fullyLeft = offset == 0
            val prev = stripLeftAnchor
            stripLeftAnchor = leftDate
            val towardFuture = prev != null && leftDate.isAfter(prev)
            val towardPast = prev != null && leftDate.isBefore(prev)
            displayMonth = nextDisplayMonth(
                current = displayMonth,
                leftDate = leftDate,
                fullyLeft = fullyLeft,
                towardFuture = towardFuture || (prev == leftDate && fullyLeft && leftDate.dayOfMonth == 1),
                towardPast = towardPast
            )
        }
    }
    // ---- 列表：多天无限拼接窗口（初始选中日 ±10，共 21 天）----
    var windowStart by remember { mutableStateOf(state.selectedDate.minusDays(10)) }
    var windowEnd by remember { mutableStateOf(state.selectedDate.plusDays(10)) }
    val listDates = remember(windowStart, windowEnd) {
        buildList {
            var d = windowStart
            while (!d.isAfter(windowEnd)) {
                add(d)
                d = d.plusDays(1)
            }
        }
    }

    // 某天区块的 item 数：标题 + 四个时段 + 分割线
    fun dayItemCount(d: LocalDate, s: TodayViewModel.UiState): Int = 1 + Slot.entries.size + 1

    // 某日期区块在列表中的起始 item index（按当前窗口实时计算）
    fun dateKeyIndex(d: LocalDate, s: TodayViewModel.UiState): Int {
        var idx = 0
        var cur = windowStart
        while (cur.isBefore(d)) {
            idx += dayItemCount(cur, s)
            cur = cur.plusDays(1)
        }
        return idx
    }

    // 滚动到边缘 → 自动拼接相邻 7 天；窗口超限时从对端裁剪
    val paging = remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.key as? String
            val last = info.visibleItemsInfo.lastOrNull()?.key as? String
            first to last
        }.collect { keys ->
            if (paging.value) return@collect
            val firstKey = keys.first ?: return@collect
            val lastKey = keys.second ?: firstKey
            val firstDate = dateFromKey(firstKey)
            val lastDate = dateFromKey(lastKey)
            val s = updatedState
            when {
                !firstDate.isAfter(windowStart.plusDays(1)) -> {
                    paging.value = true
                    programmatic.incrementAndGet()
                    try {
                        windowStart = windowStart.minusDays(PAGE_DAYS)
                        if (windowStart.plusDays(MAX_WINDOW_DAYS).isBefore(windowEnd)) {
                            windowEnd = windowStart.plusDays(MAX_WINDOW_DAYS)
                        }
                        listState.scrollToItem(dateKeyIndex(firstDate, s))
                    } finally {
                        programmatic.decrementAndGet()
                        paging.value = false
                    }
                }
                !lastDate.isBefore(windowEnd.minusDays(1)) -> {
                    paging.value = true
                    programmatic.incrementAndGet()
                    try {
                        windowEnd = windowEnd.plusDays(PAGE_DAYS)
                        if (windowEnd.minusDays(MAX_WINDOW_DAYS).isAfter(windowStart)) {
                            windowStart = windowEnd.minusDays(MAX_WINDOW_DAYS)
                        }
                        listState.scrollToItem(dateKeyIndex(firstDate, s))
                    } finally {
                        programmatic.decrementAndGet()
                        paging.value = false
                    }
                }
            }
        }
    }

    // 选中日变化：不在列表窗口内则重设窗口；然后滚动到该日区块
    LaunchedEffect(state.selectedDate) {
        val sel = state.selectedDate
        if (sel.isBefore(windowStart) || sel.isAfter(windowEnd)) {
            windowStart = sel.minusDays(10)
            windowEnd = sel.plusDays(10)
        }
        val s = updatedState
        val idx = dateKeyIndex(sel, s)
        programmatic.incrementAndGet()
        try {
            if (idx >= 0) listState.animateScrollToItem(idx)
        } finally {
            programmatic.decrementAndGet()
        }
    }

    // 小部件深链：滚动到目标日期区块的目标时段
    LaunchedEffect(deepLinkSlot) {
        val slot = deepLinkSlot ?: return@LaunchedEffect
        val s = updatedState
        val sel = s.selectedDate
        val dayIdx = dateKeyIndex(sel, s)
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

    // 小部件「+」：弹出今日的添加安排
    LaunchedEffect(widgetAdd) {
        if (widgetAdd) {
            vm.showAdd(state.today)
            shellVm.consumeAdd()
        }
    }

    // ---- 日期栏与任务列表双向同步：用户滑动停下时对齐对端 ----
    // 任务列表停下 → 日期栏对齐到第一个显示的日期
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it && programmatic.get() == 0 }
            .collect {
                val firstKey = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String
                    ?: return@collect
                val d = dateFromKey(firstKey)
                ensureStripContains(d)
                val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt()
                if (idx >= 0 && idx != stripState.firstVisibleItemIndex) {
                    programmatic.incrementAndGet()
                    try {
                        stripState.scrollToItem(idx)
                    } finally {
                        programmatic.decrementAndGet()
                    }
                }
            }
    }

    // 日期栏停下 → 任务列表对齐到日期栏左处的日期
    LaunchedEffect(stripState) {
        snapshotFlow { stripState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it && programmatic.get() == 0 }
            .collect {
                val idx = stripState.firstVisibleItemIndex
                val d = stripDates.getOrNull(idx) ?: return@collect
                if (d.isBefore(windowStart) || d.isAfter(windowEnd)) {
                    windowStart = d.minusDays(10)
                    windowEnd = d.plusDays(10)
                }
                val s = updatedState
                val listIdx = dateKeyIndex(d, s)
                if (listIdx != listState.firstVisibleItemIndex) {
                    programmatic.incrementAndGet()
                    try {
                        listState.animateScrollToItem(listIdx)
                    } finally {
                        programmatic.decrementAndGet()
                    }
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏：四时 + 非今日「今天」按钮（添加入口移到任务列表的日期行）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "四时",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = Serif),
                modifier = Modifier
                    .clickable { showSettings = true }
                    .padding(vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            if (state.selectedDate != state.today) {
                TextButton(onClick = { shellVm.selectDate(state.today) }) {
                    Text("今天", color = Accent)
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

        // 多天任务列表：每天一个区块，四个时段始终显示
        val activeNodes = remember(state.nodes) { state.nodes }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            listDates.forEachIndexed { i, d ->
                item(key = "h_$d") {
                    DayHeader(
                        date = d,
                        today = state.today,
                        selected = d == state.selectedDate
                    )
                }
                Slot.entries.forEach { slot ->
                    item(key = "s_${d}_${slot}") {
                        SlotSection(
                            slot = slot,
                            arrangements = state.arrangementsOf(d, slot),
                            nodes = activeNodes,
                            // 当前时段高亮：仅逻辑今天的区块里、当前时段才铺深灰底浅黄字
                            highlight = (d == state.today && slot == state.currentSlot),
                            onClick = { vm.showEdit(it) },
                            onEmptyClick = { vm.showAdd(d, slot) },
                            onLongClick = { arr, bounds ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuAnchor = bounds
                                vm.openMenu(arr)
                            }
                        )
                    }
                }
                if (i < listDates.lastIndex) {
                    item(key = "v_$d") {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                            color = Muted.copy(alpha = 0.15f)
                        )
                    }
                }
            }
        }
    }

    // 添加 / 编辑安排 Sheet
    when (val s = vm.sheetState) {
        is TodayViewModel.SheetState.Add -> {
            ArrangementSheet(
                initial = null,
                initialDate = s.date,
                nodes = state.nodes.filter { it.completedAt == null },
                nameUses = state.nameUses,
                defaultSlot = s.defaultSlot ?: currentSlot(),
                onSave = { date, title, slot, score, nodeId, record ->
                    vm.saveArrangement(date, title, slot, score, nodeId, record)
                },
                onRememberName = { vm.rememberName(it) },
                onForgetName = { vm.forgetName(it) },
                onDismiss = { vm.dismissSheet() }
            )
        }
        is TodayViewModel.SheetState.Edit -> {
            ArrangementSheet(
                initial = s.arrangement,
                initialDate = runCatching { LocalDate.parse(s.arrangement.date) }
                    .getOrDefault(state.today),
                nodes = emptyList(), // 编辑态禁止「从项目里选」
                nameUses = emptyList(),
                defaultSlot = currentSlot(),
                onSave = { date, title, slot, score, nodeId, record ->
                    vm.saveArrangement(date, title, slot, score, nodeId, record)
                },
                onRememberName = {},
                onForgetName = {},
                onDelete = { vm.deleteArrangementFromEdit(s.arrangement) },
                onDismiss = { vm.dismissSheet() }
            )
        }
        TodayViewModel.SheetState.Hidden -> Unit
        is TodayViewModel.SheetState.AddProgress -> Unit // 单独在下方用「添加节点」弹窗处理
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

    // 长按动作菜单：项目任务 → 添加节点 / 标记完成(或取消完成) / 添加新安排 / 移除安排；
    // 普通任务（未挂项目）不提供「添加节点」「标记完成/取消完成」
    vm.menuTarget?.let { target ->
        val isDone = target.completedAt != null
        val isProjectTask = target.nodeId != null
        ActionMenuSheet(
            actions = buildList {
                if (isProjectTask) {
                    add(MenuAction("添加节点") { vm.showAddProgress(target, false) })
                    add(MenuAction("修改节点") { vm.showAddProgress(target, true) })
                    if (isDone) {
                        add(MenuAction("取消完成") { vm.cancelComplete(target) })
                    } else {
                        add(MenuAction("标记完成") { vm.completeArrangement(target.id) })
                    }
                }
                add(MenuAction("添加新安排") {
                    vm.dismissMenu()
                    vm.showAdd(LocalDate.parse(target.date))
                })
                add(MenuAction("移除安排", danger = true) { vm.deleteArrangement(target.id) })
            },
            anchorBounds = menuAnchor,
            onDismiss = { vm.dismissMenu() }
        )
    }

    // 「添加节点 / 修改节点」输入框
    (vm.sheetState as? TodayViewModel.SheetState.AddProgress)?.let { s ->
        val nodeName = state.nodes.firstOrNull { it.id == s.arrangement.nodeId }?.name ?: s.arrangement.title
        AddProgressSheet(
            nodeName = nodeName,
            initial = s.initialName,
            isEdit = s.isEdit,
            onConfirm = { name, markCompleted -> vm.saveProgress(name, markCompleted) },
            onDismiss = { vm.dismissSheet() }
        )
    }

    // 设置窗口：左上角「四时」弹出
    if (showSettings) {
        SettingsDialog(
            fontLevel = fontLevel,
            onChange = { level ->
                fontLevel = level
                SettingsStore.setWidgetFontLevel(context, level)
                TodayWidgetUpdater.refresh(context, "字号变化")
            },
            nightPrev = nightPrev,
            onNightChange = { v ->
                nightPrev = v
                SettingsStore.setNightBelongsToPrevious(context, v)
                TodayWidgetUpdater.refresh(context, "夜时段归属变化")
                shellVm.onNightOwnershipChanged(v)
            },
            onDismiss = { showSettings = false }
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

/** 每天区块的标题行：日期。今日文字块深灰底浅黄字（仅包文字）。 */
@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, selected: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isToday = date == today
        Text(
            text = "${shortDate(date)} ${weekdayCn(date)}",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Serif,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> WidgetHlFg
                    selected -> Accent
                    date.isBefore(today) -> Muted
                    else -> Fg
                }
            ),
            // 今日：仅文字块铺深灰底（wrap 内容）；其他日子占满行把得分与 + 推右
            modifier = if (isToday) {
                Modifier
                    .background(WidgetHlBg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            } else {
                Modifier.weight(1f)
            }
        )
        if (isToday) {
            Spacer(Modifier.weight(1f))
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

@Composable
private fun SettingsDialog(
    fontLevel: Int,
    onChange: (Int) -> Unit,
    nightPrev: Boolean,
    onNightChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var developerEnabled by remember { mutableStateOf(SettingsStore.developerEnabled(context)) }
    var titleClicks by remember { mutableStateOf(0) }
    var showDeveloper by remember { mutableStateOf(false) }
    var showBackup by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val dataSession = (context.applicationContext as app.sishi.SishiApp).container.session
    val modeSettings by dataSession.settings.collectAsState()
    if (showBackup) {
        AlertDialog(onDismissRequest = { showBackup = false }, title = { Text("备份与恢复") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { app.sishi.ui.settings.DataControls() } },
            confirmButton = { TextButton(onClick = { showBackup = false }) { Text("返回设置") } })
        return
    }
    if (showDeveloper) {
        DeveloperSettingsDialog(
            onBack = { showDeveloper = false },
            onCloseEntry = {
                SettingsStore.setDeveloperEnabled(context, false)
                developerEnabled = false
                titleClicks = 0
                showDeveloper = false
            }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("设置", modifier = Modifier.clickable {
                if (!developerEnabled) {
                    titleClicks++
                    if (titleClicks >= 5) {
                        SettingsStore.setDeveloperEnabled(context, true)
                        developerEnabled = true
                    }
                }
            })
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "小部件字体大小",
                    style = MaterialTheme.typography.labelMedium
                )
                Text("${fontLevel}%")
                Slider(
                    value = SettingsStore.fontPercentages.indexOf(fontLevel).coerceAtLeast(0).toFloat(),
                    onValueChange = { value ->
                        val percent = SettingsStore.fontPercentages[value.roundToInt().coerceIn(0, 4)]
                        if (percent != fontLevel) onChange(percent)
                    },
                    valueRange = 0f..4f,
                    steps = 3
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SettingsStore.fontPercentages.forEach {
                        Text("$it%", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "「夜」时段（0:00–5:59）归属",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = nightPrev,
                        onClick = { onNightChange(true) }
                    )
                    Text("前一天")
                    Spacer(Modifier.width(16.dp))
                    RadioButton(
                        selected = !nightPrev,
                        onClick = { onNightChange(false) }
                    )
                    Text("当天")
                }
                Text(
                    text = "凌晨时 App 与桌面小部件显示的「今天」和当前时段高亮会随此设置变化。",
                    style = MaterialTheme.typography.labelSmall,
                    color = Faint
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "选中即生效并刷新桌面小部件。小部件尺寸可在桌面长按调整。",
                    style = MaterialTheme.typography.labelSmall,
                    color = Faint
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("记录评分模式", Modifier.weight(1f))
                    Switch(checked = modeSettings.recordScoringEnabled, onCheckedChange = { enabled ->
                        SettingsStore.setRecordScoring(context, enabled)
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("单时段分数限制", Modifier.weight(1f))
                    Switch(checked = modeSettings.singleSlotScoreLimitEnabled, onCheckedChange = { enabled ->
                        SettingsStore.setSlotScoreLimit(context, enabled)
                    })
                }
                Text("新时段首次评分时启用最高分计分；已评分时段沿用原规则。", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { showBackup = true }) { Text("备份与恢复") }
                if (developerEnabled) {
                    TextButton(onClick = { showDeveloper = true }) { Text("开发者入口") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}

@Composable
private fun DeveloperSettingsDialog(onBack: () -> Unit, onCloseEntry: () -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf(SettingsStore.widgetBaseSp(context).toString()) }
    val base = input.toIntOrNull()
    val valid = base != null && base in 8..60
    fun save(value: Int) {
        SettingsStore.setWidgetBaseSp(context, value)
        TodayWidgetUpdater.refresh(context, "基准字号变化")
    }
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text("开发者设置") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("小部件 100% 基准字号（sp）") },
                    supportingText = {
                        Text(if (valid) "任务标题字号，8–60 sp，步长 1 sp" else "请输入 8–60 的整数")
                    },
                    isError = !valid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("其余文字按比例调整，当前百分比保持不变。", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = {
                    save(SettingsStore.DEFAULT_BASE_SP)
                    input = SettingsStore.DEFAULT_BASE_SP.toString()
                }) { Text("恢复默认") }
                app.sishi.ui.settings.DataControls(developer = true)
                TextButton(onClick = onCloseEntry) { Text("关闭开发者入口") }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { base?.let { save(it) }; onBack() }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onBack) { Text("返回") } }
    )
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

/** 「添加节点 / 修改节点」输入框：显式完成保存才标记完成，非显式关闭保存不标记完成。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProgressSheet(
    nodeName: String,
    initial: String,
    isEdit: Boolean,
    onConfirm: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    ModalBottomSheet(
        onDismissRequest = {
            if (name.isNotBlank()) onConfirm(name.trim(), false)
            onDismiss()
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = if (isEdit) "修改节点 · $nodeName" else "添加节点 · $nodeName",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("节点名称") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed, !isEdit)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEdit) "保存修改" else "完成并保存")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlotSection(
    slot: Slot,
    arrangements: List<ArrangementEntity>,
    nodes: List<app.sishi.data.db.NodeEntity>,
    highlight: Boolean = false,
    onClick: (ArrangementEntity) -> Unit,
    onEmptyClick: () -> Unit,
    onLongClick: (ArrangementEntity, IntRect) -> Unit
) {
    // 时段名固定宽度：第一条任务与其同行，后续任务按此宽度缩进对齐
    // 点击时段名 = 添加新安排（与空时段卡片点击效果一致），无论该时段是否已有安排
    val slotNameMod = if (highlight) {
        Modifier
            .width(36.dp)
            .clickable { onEmptyClick() }
            .background(WidgetHlBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    } else {
        Modifier
            .width(36.dp)
            .clickable { onEmptyClick() }
            .padding(vertical = 2.dp)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val first = arrangements.firstOrNull()
        // 首行：时段名 + 第一条任务同行；标签按任务卡片高度垂直居中
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = slotNameMod,
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slot.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (highlight) WidgetHlFg else Fg
                )
            }
            Spacer(Modifier.width(4.dp))
            if (first != null) {
                TaskCard(
                    a = first,
                    nodes = nodes,
                    modifier = Modifier.weight(1f),
                    onClick = { onClick(first) },
                    onLongClick = { bounds -> onLongClick(first, bounds) }
                )
            } else {
                EmptySlotCard(
                    modifier = Modifier.weight(1f),
                    onClick = onEmptyClick
                )
            }
        }
        // 其余任务：与第一条任务左对齐往下排
        arrangements.drop(1).forEach { a ->
            Spacer(Modifier.height(6.dp))
            Row {
                Spacer(Modifier.width(40.dp)) // 时段名(36) + 间隔(4)
                TaskCard(
                    a = a,
                    nodes = nodes,
                    modifier = Modifier.weight(1f),
                    onClick = { onClick(a) },
                    onLongClick = { bounds -> onLongClick(a, bounds) }
                )
            }
        }
    }
}

/** 单条任务卡片：Paper 圆角底，已完成半透明 + 删除线。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskCard(
    a: ArrangementEntity,
    nodes: List<app.sishi.data.db.NodeEntity>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (IntRect) -> Unit
) {
    val done = a.completedAt != null
    var bounds by remember { mutableStateOf(IntRect.Zero) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Paper, RoundedCornerShape(12.dp))
            .alpha(if (done) 0.5f else 1f) // 已完成 50% 透明度
            .onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                bounds = IntRect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
            }
            .combinedClickable(onClick = onClick, onLongClick = { onLongClick(bounds) })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 从项目排进日程的任务：显示层级路径（子级 - 上一级 - … - 主题）
        val titleText = app.sishi.domain.todaySourceLabel(a, nodes)
        Column(Modifier.weight(1f)) {
        Text(
            text = titleText,
            style = MaterialTheme.typography.bodyLarge.copy(
                textDecoration = if (done) TextDecoration.LineThrough else null
            ),
            color = if (done) Muted else Fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
            app.sishi.ui.components.RecordSummary(a.record, MaterialTheme.typography.labelMedium.copy(color = Muted), compact = false)
        }
        a.score?.let {
            Text(
                text = if (it > 0) "+$it" else it.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFeatureSettings = TabularNumbers.fontFeatureSettings,
                    color = when {
                        it > 0 -> Accent
                        it < 0 -> Spend
                        else -> Muted
                    }
                )
            )
        }
    }
}

@Composable
private fun EmptySlotCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(44.dp)
            .background(Bg, RoundedCornerShape(12.dp))
            .border(1.dp, Paper, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    )
}
