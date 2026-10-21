from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8")

# Fix selectedDate scroll to not use stale stripDates.indices
t = t.replace(
"""        ensureStripContains(state.selectedDate)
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
""",
"""        ensureStripContains(state.selectedDate)
        displayMonth = YearMonth.from(state.selectedDate)
        val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, state.selectedDate).toInt().coerceAtLeast(0)
        programmatic.incrementAndGet()
        try {
            stripState.animateScrollToItem(idx)
        } finally {
            programmatic.decrementAndGet()
        }
"""
)

# Fix list->strip sync indices check
t = t.replace(
"""                ensureStripContains(d)
                val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt()
                if (idx in stripDates.indices && idx != stripState.firstVisibleItemIndex) {
""",
"""                ensureStripContains(d)
                val idx = java.time.temporal.ChronoUnit.DAYS.between(stripStart, d).toInt()
                if (idx >= 0 && idx != stripState.firstVisibleItemIndex) {
"""
)

# Fix strip paging early return bug
old = """                first <= 2 -> {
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
                }"""

new = """                first <= 2 -> {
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
                }"""

if old in t:
    t = t.replace(old, new)
    print("paging early-return fixed")
else:
    print("paging block not found")

p.write_text(t, encoding="utf-8")
