from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8-sig")

# Ensure YearMonth import
if "import java.time.YearMonth" not in t:
    t = t.replace("import java.time.LocalDate\n", "import java.time.LocalDate\nimport java.time.YearMonth\n")

# Replace constants block - keep list window, add strip constants
t = t.replace(
    """/** 列表无限拼接：窗口上限（天）。*/
private const val MAX_WINDOW_DAYS = 35L

/** 列表无限拼接：每次拼接的步长（天）。*/
private const val PAGE_DAYS = 7L
""",
    """/** 列表无限拼接：窗口上限（天）。*/
private const val MAX_WINDOW_DAYS = 35L

/** 列表无限拼接：每次拼接的步长（天）。*/
private const val PAGE_DAYS = 7L

/** 日期横滑条：每次向两端扩展的天数。*/
private const val STRIP_PAGE_DAYS = 45L

/** 日期横滑条：窗口上限（天），防止无限膨胀。*/
private const val STRIP_MAX_DAYS = 730L
""",
)

# Replace strip section from comment through MonthBlock/LazyRow end - do in chunks

old_strip_init = """    // ---- 日期横滑条：静态窗口（选中日 ±14，共 29 天），点击只选中 ----
    val stripDates = remember(state.selectedDate) {
        (-14..14).map { state.selectedDate.plusDays(it.toLong()) }
    }
    LaunchedEffect(state.selectedDate) {
        programmatic.incrementAndGet()
        try {
            stripState.animateScrollToItem(14)
        } finally {
            programmatic.decrementAndGet()
        }
    }
"""

new_strip_init = """    // ---- 日期横滑条：可跨月无限扩展（有上限），点击选中；月份框按「1 号」滞后切换 ----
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
        val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, state.selectedDate).toInt()
        if (idx in stripDates.indices) {
            programmatic.incrementAndGet()
            try {
                stripState.animateScrollToItem(idx)
            } finally {
                programmatic.decrementAndGet()
            }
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
                    stripPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        val keep = stripDates.getOrNull(first) ?: return@collect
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
                    stripPaging.value = true
                    programmatic.incrementAndGet()
                    try {
                        val keep = stripDates.getOrNull(first) ?: return@collect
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
            when {
                towardFuture || (prev == leftDate && fullyLeft && leftDate.dayOfMonth == 1) -> {
                    if (leftDate.dayOfMonth == 1 && fullyLeft) {
                        displayMonth = YearMonth.from(leftDate)
                    }
                }
                towardPast -> {
                    val firstOfDisplayed = displayMonth.atDay(1)
                    if (leftDate.isBefore(firstOfDisplayed)) {
                        displayMonth = YearMonth.from(leftDate)
                    }
                }
            }
        }
    }
"""

# Try flexible match for chinese comment encoding
m = re.search(
    r"    // ---- 日期横滑条：[\s\S]*?    LaunchedEffect\(state\.selectedDate\) \{\n        programmatic\.incrementAndGet\(\)\n        try \{\n            stripState\.animateScrollToItem\(14\)\n        \} finally \{\n            programmatic\.decrementAndGet\(\)\n        \}\n    \}\n\n",
    t,
)
if not m:
    m = re.search(
        r"    val stripDates = remember\(state\.selectedDate\) \{\n        \(-14\.\.14\)\.map \{ state\.selectedDate\.plusDays\(it\.toLong\(\)\) \}\n    \}\n    LaunchedEffect\(state\.selectedDate\) \{\n        programmatic\.incrementAndGet\(\)\n        try \{\n            stripState\.animateScrollToItem\(14\)\n        \} finally \{\n            programmatic\.decrementAndGet\(\)\n        \}\n    \}\n\n",
        t,
    )
    if m:
        # include preceding comment line if present
        start = m.start()
        # find comment before
        line_start = t.rfind("\n", 0, start)
        prev_line_start = t.rfind("\n", 0, line_start)
        if "strip" in t[prev_line_start:start].lower() or "日期" in t[prev_line_start:start] or "横滑" in t[prev_line_start:start]:
            start = prev_line_start + 1
        t = t[:start] + new_strip_init + t[m.end():]
        print("strip init replaced via regex")
    else:
        raise SystemExit("strip init not found")
else:
    t = t[:m.start()] + new_strip_init + t[m.end():]
    print("strip init replaced via comment regex")

p.write_text(t, encoding="utf-8")
print("len", len(t))
