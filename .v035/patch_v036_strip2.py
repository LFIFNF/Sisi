from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8")

# Add strip constants if missing
if "STRIP_PAGE_DAYS" not in t:
    t = t.replace(
        "private const val PAGE_DAYS = 7L\n",
        "private const val PAGE_DAYS = 7L\n\n"
        "/** 日期横滑条：每次向两端扩展的天数。*/\n"
        "private const val STRIP_PAGE_DAYS = 45L\n\n"
        "/** 日期横滑条：窗口上限（天），防止无限膨胀。*/\n"
        "private const val STRIP_MAX_DAYS = 730L\n",
    )
    print("constants added")

# Fix list paging: don't put full state in snapshotFlow key
old_paging = """        snapshotFlow {
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.key as? String
            val last = info.visibleItemsInfo.lastOrNull()?.key as? String
            (first to last) to state
        }.collect { (keys, s) ->
            if (paging.value) return@collect
            val firstKey = keys.first ?: return@collect
            val lastKey = keys.second ?: firstKey
            val firstDate = dateFromKey(firstKey)
            val lastDate = dateFromKey(lastKey)
            when {
                // 顶部 → 向前拼接，补偿滚动保持同一日期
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
                // 底部 → 向后拼接；裁剪头部时补偿滚动保持同一日期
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
        }"""

new_paging = """        snapshotFlow {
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
        }"""

if old_paging in t:
    t = t.replace(old_paging, new_paging)
    print("paging fixed exact")
else:
    # looser
    t2, n = re.subn(
        r"\(first to last\) to state\n        \}\.collect \{ \(keys, s\) ->",
        "first to last\n        }.collect { keys ->\n            val s = updatedState",
        t,
        count=1,
    )
    print("paging loose", n)
    t = t2

# Fix sync list->strip: use stripDates indexOf
old_sync1 = """                val strip = (-14..14).map { updatedState.selectedDate.plusDays(it.toLong()) }
                val idx = strip.indexOf(d)
                if (idx >= 0 && idx != stripState.firstVisibleItemIndex) {
                    programmatic.incrementAndGet()
                    try {
                        stripState.scrollToItem(idx)
                    } finally {
                        programmatic.decrementAndGet()
                    }
                }"""

new_sync1 = """                ensureStripContains(d)
                val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt()
                if (idx in stripDates.indices && idx != stripState.firstVisibleItemIndex) {
                    programmatic.incrementAndGet()
                    try {
                        stripState.scrollToItem(idx)
                    } finally {
                        programmatic.decrementAndGet()
                    }
                }"""

if old_sync1 in t:
    t = t.replace(old_sync1, new_sync1)
    print("sync1 ok")
else:
    t2, n = re.subn(
        r"val strip = \(-14\.\.14\)\.map \{ updatedState\.selectedDate\.plusDays\(it\.toLong\(\)\) \}\n"
        r"                val idx = strip\.indexOf\(d\)\n"
        r"                if \(idx >= 0 && idx != stripState\.firstVisibleItemIndex\) \{",
        "ensureStripContains(d)\n"
        "                val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt()\n"
        "                if (idx in stripDates.indices && idx != stripState.firstVisibleItemIndex) {",
        t,
        count=1,
    )
    print("sync1 loose", n)
    t = t2

# Fix sync strip->list
old_sync2 = """                val idx = stripState.firstVisibleItemIndex
                val strip = (-14..14).map { updatedState.selectedDate.plusDays(it.toLong()) }
                val d = strip.getOrNull(idx) ?: return@collect
                if (d.isBefore(windowStart) || d.isAfter(windowEnd)) {
                    windowStart = d.minusDays(10)
                    windowEnd = d.plusDays(10)
                }"""

new_sync2 = """                val idx = stripState.firstVisibleItemIndex
                val d = stripDates.getOrNull(idx) ?: return@collect
                if (d.isBefore(windowStart) || d.isAfter(windowEnd)) {
                    windowStart = d.minusDays(10)
                    windowEnd = d.plusDays(10)
                }"""

if old_sync2 in t:
    t = t.replace(old_sync2, new_sync2)
    print("sync2 ok")
else:
    t2, n = re.subn(
        r"val idx = stripState\.firstVisibleItemIndex\n"
        r"                val strip = \(-14\.\.14\)\.map \{ updatedState\.selectedDate\.plusDays\(it\.toLong\(\)\) \}\n"
        r"                val d = strip\.getOrNull\(idx\) \?: return@collect\n",
        "val idx = stripState.firstVisibleItemIndex\n"
        "                val d = stripDates.getOrNull(idx) ?: return@collect\n",
        t,
        count=1,
    )
    print("sync2 loose", n)
    t = t2

# MonthBlock uses displayMonth
t2, n = re.subn(
    r"MonthBlock\(\s*date = state\.selectedDate,",
    "MonthBlock(\n                date = displayMonth.atDay(1),",
    t,
    count=1,
)
print("MonthBlock", n)
t = t2

# Remember nodes for list - reduce churn: add before LazyColumn
if "val activeNodes" not in t:
    t = t.replace(
        "        // 多天任务列表：每天一个区块，四个时段始终显示\n        LazyColumn(",
        "        // 多天任务列表：每天一个区块，四个时段始终显示\n"
        "        val activeNodes = remember(state.nodes) { state.nodes }\n"
        "        LazyColumn(",
    )
    t = t.replace(
        "                            nodes = state.nodes,",
        "                            nodes = activeNodes,",
        1,
    )
    print("activeNodes")

p.write_text(t, encoding="utf-8")

# Verify no leftover ±14
print("leftover -14", "(-14..14)" in t)
print("displayMonth", "displayMonth" in t)
print("STRIP_PAGE", "STRIP_PAGE_DAYS" in t)
