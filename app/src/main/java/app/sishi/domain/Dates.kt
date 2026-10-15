package app.sishi.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

fun toIsoDate(d: LocalDate): String = d.toString() // 已是 YYYY-MM-DD

/**
 * 逻辑今日：0:00–5:59 属于前一天的「夜」，默认逻辑今日仍是昨天；
 * 设置「夜」归属当天后，凌晨 0–5 点逻辑今日为当天。
 */
fun logicalToday(
    now: ZonedDateTime = ZonedDateTime.now(),
    nightBelongsToPrevious: Boolean = true
): LocalDate {
    val d = now.toLocalDate()
    return if (nightBelongsToPrevious && now.hour < 6) d.minusDays(1) else d
}

fun currentSlot(now: ZonedDateTime = ZonedDateTime.now()): Slot = when (now.hour) {
    in 6..11 -> Slot.Morning
    in 12..17 -> Slot.Afternoon
    in 18..23 -> Slot.Evening
    else -> Slot.Night // 0–5
}

fun isPast(iso: String, today: LocalDate = logicalToday()): Boolean = iso < today.toString()

fun isFuture(iso: String, today: LocalDate = logicalToday()): Boolean = iso > today.toString()

/** 今日页日期条固定 7 天，选中日居中：selected − 3 … selected + 3。 */
fun weekWindow(selected: LocalDate): List<LocalDate> =
    (-3..3).map { selected.plusDays(it.toLong()) }

/**
 * 换月：selected 的月份 ±1。
 * 若新月包含逻辑今日，落到今日；否则落到该月 1 号。
 */
fun monthTarget(selected: LocalDate, delta: Int, today: LocalDate = logicalToday()): LocalDate {
    val target = selected.plusMonths(delta.toLong())
    return if (target.year == today.year && target.month == today.month) today
    else target.withDayOfMonth(1)
}

/** 月标题：`9月`。 */
fun monthTitle(d: LocalDate): String = "${d.monthValue}月"

/** 积分 / 历史短日期：`9.18`。 */
fun shortDate(d: LocalDate): String = "${d.monthValue}.${d.dayOfMonth}"

/** 选中日数字：`18日`。 */
fun dayLabelSelected(d: LocalDate): String = "${d.dayOfMonth}日"

/** 未选中日数字：`18`。 */
fun dayLabelPlain(d: LocalDate): String = d.dayOfMonth.toString()

/** 周几中文：`周一` … `周日`。 */
fun weekdayCn(d: LocalDate): String = when (d.dayOfWeek.value) {
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    6 -> "周六"
    else -> "周日"
}

/**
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

