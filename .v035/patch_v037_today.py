from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8")

# Update constants: list uses large max like strip
t = t.replace(
"""private const val MAX_WINDOW_DAYS = 35L

/** 列表无限拼接：每次拼接的步长（天）。*/
private const val PAGE_DAYS = 7L

private const val STRIP_PAGE_DAYS = 45L

private const val STRIP_MAX_DAYS = 730L
""",
"""/** 任务列表向两端扩展的步长（天）。*/
private const val LIST_PAGE_DAYS = 14L

/** 任务列表窗口上限（天），与日期条同级可滑范围。*/
private const val LIST_MAX_DAYS = 730L

/** 日期横滑条：每次向两端扩展的天数。*/
private const val STRIP_PAGE_DAYS = 45L

/** 日期横滑条：窗口上限（天）。*/
private const val STRIP_MAX_DAYS = 730L
"""
)
# If comments differ, force constants
if "LIST_MAX_DAYS" not in t:
    t = t.replace("private const val MAX_WINDOW_DAYS = 35L", "private const val LIST_MAX_DAYS = 730L")
    t = t.replace("private const val PAGE_DAYS = 7L", "private const val LIST_PAGE_DAYS = 14L")
    if "STRIP_PAGE_DAYS" not in t.split("fun TodayScreen")[0]:
        t = t.replace(
            "private const val LIST_PAGE_DAYS = 14L\n",
            "private const val LIST_PAGE_DAYS = 14L\n\nprivate const val STRIP_PAGE_DAYS = 45L\n\nprivate const val STRIP_MAX_DAYS = 730L\n",
        )
    print("constants forced")

# Ensure delay import
if "import kotlinx.coroutines.delay" not in t:
    t = t.replace("import kotlinx.coroutines.flow.distinctUntilChanged", "import kotlinx.coroutines.delay\nimport kotlinx.coroutines.flow.distinctUntilChanged")

# Replace from strip section start through end of strip<->list sync, before Column(
# Find markers
start_marker = "    // ---- 日期横滑条"
start = t.find(start_marker)
if start < 0:
    start = t.find("    var stripStart by remember")
    # back up to comment
    start = t.rfind("\n", 0, start) + 1

end_marker = "    Column(modifier = Modifier.fillMaxSize())"
end = t.find(end_marker)
if start < 0 or end < 0:
    raise SystemExit(f"markers not found start={start} end={end}")

replacement = r'''    // ---- 日期横滑条：可跨月扩展；月份框按 1 号位置滞后切换 ----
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

    fun dayItemCount(d: LocalDate, s: TodayViewModel.UiState): Int = 1 + Slot.entries.size + 1

    fun dateKeyIndex(d: LocalDate, s: TodayViewModel.UiState): Int {
        var idx = 0
        var cur = windowStart
        while (cur.isBefore(d)) {
            idx += dayItemCount(cur, s)
            cur = cur.plusDays(1)
        }
        return idx
    }

    fun visibleListDate(): LocalDate? {
        val key = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String ?: return null
        return runCatching { dateFromKey(key) }.getOrNull()
    }

    fun visibleStripDate(): LocalDate? =
        stripDates.getOrNull(stripState.firstVisibleItemIndex)

    // 选中日：两边扩展并带动画对齐（点击 / 选月 /「今天」）
    LaunchedEffect(state.selectedDate) {
        ensureStripContains(state.selectedDate)
        ensureListContains(state.selectedDate)
        displayMonth = YearMonth.from(state.selectedDate)
        val stripIdx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, state.selectedDate).toInt().coerceAtLeast(0)
        val listIdx = dateKeyIndex(state.selectedDate, updatedState)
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
    LaunchedEffect(stripState, stripDates) {
        snapshotFlow {
            val idx = stripState.firstVisibleItemIndex
            val offset = stripState.firstVisibleItemScrollOffset
            stripDates.getOrNull(idx) to offset
        }.collect { (leftDate, offset) ->
            if (leftDate == null || programmatic.get() != 0) return@collect
            displayMonth = nextDisplayMonth(
                current = displayMonth,
                leftDate = leftDate,
                fullyLeft = offset == 0
            )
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
            val s = updatedState
            when {
                !firstDate.isAfter(windowStart.plusDays(1)) -> {
                    listPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        windowStart = windowStart.minusDays(LIST_PAGE_DAYS)
                        if (windowStart.plusDays(LIST_MAX_DAYS).isBefore(windowEnd)) {
                            windowEnd = windowStart.plusDays(LIST_MAX_DAYS)
                        }
                        listState.scrollToItem(dateKeyIndex(firstDate, s).coerceAtLeast(0))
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
                        listState.scrollToItem(dateKeyIndex(firstDate, s).coerceAtLeast(0))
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

    LaunchedEffect(widgetAdd) {
        if (widgetAdd) {
            vm.showAdd(state.today)
            shellVm.consumeAdd()
        }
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
                    val listIdx = dateKeyIndex(d, updatedState).coerceAtLeast(0)
                    listState.animateScrollToItem(listIdx)
                } finally {
                    programmatic.decrementAndGet()
                }
            }
    }

'''

t = t[:start] + replacement + t[end:]
# Replace leftover MAX_WINDOW_DAYS / PAGE_DAYS references if any
t = t.replace("MAX_WINDOW_DAYS", "LIST_MAX_DAYS")
t = t.replace("PAGE_DAYS", "LIST_PAGE_DAYS")
# Fix accidental STRIP_LIST_PAGE rename - STRIP uses STRIP_PAGE_DAYS
t = t.replace("STRIP_LIST_PAGE_DAYS", "STRIP_PAGE_DAYS")

p.write_text(t, encoding="utf-8")
print("TodayScreen section replaced")
print("LIST_MAX", "LIST_MAX_DAYS" in t, "MAX_WINDOW", "MAX_WINDOW_DAYS" in t)
print("paging var", "val paging" in t, "listPaging" in t)
