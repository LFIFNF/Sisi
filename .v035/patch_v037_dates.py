from pathlib import Path

# --- Dates.kt: position-based nextDisplayMonth ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\domain\Dates.kt")
t = p.read_text(encoding="utf-8-sig")
old = '''/**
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
'''
new = '''/**
 * 今日日期条月份框滞后规则（基于左缘日期，不依赖滑动方向采样）：
 * - 进入更晚月份：该月 1 号完全贴左边才切到该月
 * - 回到更早月份：当前展示月 1 号已完全离开左边（左缘日期早于该 1 号）才切回
 */
fun nextDisplayMonth(
    current: YearMonth,
    leftDate: LocalDate,
    fullyLeft: Boolean
): YearMonth {
    val firstOfCurrent = current.atDay(1)
    val leftMonth = YearMonth.from(leftDate)
    // 向右滑：1 号完全到左边以右（左缘已早于 1 号）→ 切到左缘所在月
    if (leftDate.isBefore(firstOfCurrent)) return leftMonth
    // 向左滑进入更晚月：未贴上新月 1 号前保持旧月
    if (leftMonth > current) {
        return if (leftDate.dayOfMonth == 1 && fullyLeft) leftMonth else current
    }
    if (leftDate.dayOfMonth == 1 && fullyLeft) return leftMonth
    return current
}
'''
if old not in t:
    # try replace function only
    import re
    t2, n = re.subn(
        r"fun nextDisplayMonth\([\s\S]*?\n\}\n",
        '''fun nextDisplayMonth(
    current: YearMonth,
    leftDate: LocalDate,
    fullyLeft: Boolean
): YearMonth {
    val firstOfCurrent = current.atDay(1)
    val leftMonth = YearMonth.from(leftDate)
    if (leftDate.isBefore(firstOfCurrent)) return leftMonth
    if (leftMonth > current) {
        return if (leftDate.dayOfMonth == 1 && fullyLeft) leftMonth else current
    }
    if (leftDate.dayOfMonth == 1 && fullyLeft) return leftMonth
    return current
}
''',
        t,
        count=1,
    )
    print("regex replace", n)
    t = t2
else:
    t = t.replace(old, new)
    print("exact replace")
p.write_text(t, encoding="utf-8")
