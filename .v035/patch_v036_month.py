from pathlib import Path

# Add helper to Dates.kt
p = Path(r"E:\sisi\app\src\main\java\app\sishi\domain\Dates.kt")
t = p.read_text(encoding="utf-8-sig")
if "nextDisplayMonth" not in t:
    if "import java.time.YearMonth" not in t:
        t = t.replace("import java.time.LocalDate\n", "import java.time.LocalDate\nimport java.time.YearMonth\n")
    t = t.rstrip() + """

/**
 * 今日日期条月份框滞后规则：
 * - 向更晚日期滑：该月 1 号完全贴左边才切到该月
 * - 向更早日期滑：当前展示月 1 号已离开左边（左缘日期早于 1 号）才切回
 */
fun nextDisplayMonth(
    current: YearMonth,
    leftDate: LocalDate,
    fullyLeft: Boolean,
    towardFuture: Boolean,
    towardPast: Boolean
): YearMonth = when {
    towardFuture && leftDate.dayOfMonth == 1 && fullyLeft -> YearMonth.from(leftDate)
    towardPast && leftDate.isBefore(current.atDay(1)) -> YearMonth.from(leftDate)
    else -> current
}
"""
    p.write_text(t + "\n", encoding="utf-8")
    print("Dates.kt helper added")

# Wire TodayScreen to use nextDisplayMonth
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8")
if "nextDisplayMonth" not in t:
    t = t.replace(
        "import app.sishi.domain.monthTitle\n",
        "import app.sishi.domain.monthTitle\nimport app.sishi.domain.nextDisplayMonth\n",
    )
    old = """            when {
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
            }"""
    new = """            displayMonth = nextDisplayMonth(
                current = displayMonth,
                leftDate = leftDate,
                fullyLeft = fullyLeft,
                towardFuture = towardFuture || (prev == leftDate && fullyLeft && leftDate.dayOfMonth == 1),
                towardPast = towardPast
            )"""
    if old in t:
        t = t.replace(old, new)
        print("wired nextDisplayMonth")
    else:
        print("when block not found")
    p.write_text(t, encoding="utf-8")
