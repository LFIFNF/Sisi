from pathlib import Path
import re

# --- Dates.kt: replace nextDisplayMonth with simple helper ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\domain\Dates.kt")
t = p.read_text(encoding="utf-8-sig")
t2, n = re.subn(
    r"/\*\*[\s\S]*?\*/\s*fun nextDisplayMonth\([\s\S]*?\n\}\n*",
    """/** 月份框年月：取日期条上紧挨月份框右侧（左缘可见）那一天的年月。 */
fun monthFromStripLeft(leftDate: LocalDate): YearMonth = YearMonth.from(leftDate)

""",
    t,
    count=1,
)
print("Dates replace", n)
if n == 0:
    raise SystemExit("Dates nextDisplayMonth not found")
# Drop unused YearMonth if still needed - monthFromStripLeft still uses YearMonth
p.write_text(t2, encoding="utf-8")

# --- TodayScreen ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8")
t = t.replace(
    "import app.sishi.domain.nextDisplayMonth\n",
    "import app.sishi.domain.monthFromStripLeft\n",
)
old = """    LaunchedEffect(stripState, stripDates) {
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
"""
new = """    // 月份框年月 = 日期条上紧挨其右侧（当前左缘可见）那一天的年月
    LaunchedEffect(stripState, stripDates) {
        snapshotFlow {
            stripDates.getOrNull(stripState.firstVisibleItemIndex)
        }.collect { leftDate ->
            if (leftDate == null) return@collect
            val month = monthFromStripLeft(leftDate)
            if (month != displayMonth) displayMonth = month
        }
    }
"""
if old in t:
    t = t.replace(old, new)
    print("TodayScreen exact")
else:
    t2, n = re.subn(
        r"    // 月份框[\s\S]*?LaunchedEffect\(stripState, stripDates\) \{[\s\S]*?displayMonth = nextDisplayMonth\([\s\S]*?\}\s*\}\s*\n",
        new,
        t,
        count=1,
    )
    print("TodayScreen regex", n)
    t = t2
    if n == 0:
        t2, n = re.subn(
            r"    LaunchedEffect\(stripState, stripDates\) \{\n        snapshotFlow \{\n            val idx = stripState\.firstVisibleItemIndex\n[\s\S]*?nextDisplayMonth\([\s\S]*?\}\s*\}\s*\n",
            new,
            t,
            count=1,
        )
        print("TodayScreen regex2", n)
        t = t2
p.write_text(t, encoding="utf-8")
print("has monthFromStripLeft", "monthFromStripLeft" in t, "nextDisplayMonth" in t)
