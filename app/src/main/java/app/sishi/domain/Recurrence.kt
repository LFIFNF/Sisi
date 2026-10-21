package app.sishi.domain

import java.time.LocalDate

/**
 * 重复规则（产品：间隔重复 / 固定周·月·年）。
 * 存库用 RecurrenceEntity；本文件只做解析、校验与展示文案。
 */
enum class RecurrenceKind { INTERVAL, WEEKLY, MONTHLY, YEARLY }

enum class IntervalUnit(val storage: String, val label: String) {
    DAY("DAY", "日"),
    WEEK("WEEK", "周"),
    MONTH("MONTH", "月"),
    YEAR("YEAR", "年");
    companion object {
        fun fromStorage(v: String): IntervalUnit =
            entries.firstOrNull { it.storage == v } ?: DAY
    }
}

data class RecurrenceConfig(
    val kind: RecurrenceKind,
    val intervalCount: Int = 1,
    val intervalUnit: IntervalUnit = IntervalUnit.DAY,
    /** 周一=1 … 周日=7 */
    val weekdays: Set<Int> = emptySet(),
    /** 1..31 */
    val monthDays: Set<Int> = emptySet(),
    /** 1..12 */
    val months: Set<Int> = emptySet()
)

fun parseIntCsv(raw: String): Set<Int> =
    raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()

fun formatIntCsv(values: Collection<Int>): String =
    values.toSortedSet().joinToString(",")

/** 间隔次数：1..99 */
fun clampIntervalCount(n: Int): Int = n.coerceIn(1, 99)

fun RecurrenceConfig.isValid(): Boolean = when (kind) {
    RecurrenceKind.INTERVAL -> intervalCount in 1..99
    RecurrenceKind.WEEKLY -> weekdays.any { it in 1..7 }
    RecurrenceKind.MONTHLY -> monthDays.any { it in 1..31 }
    RecurrenceKind.YEARLY -> months.any { it in 1..12 }
}

/** 切到周/月/年且集合为空时，默认勾选第一项。 */
fun RecurrenceConfig.withKindDefaults(): RecurrenceConfig = when (kind) {
    RecurrenceKind.INTERVAL -> this
    RecurrenceKind.WEEKLY -> if (weekdays.isEmpty()) copy(weekdays = setOf(1)) else this
    RecurrenceKind.MONTHLY -> if (monthDays.isEmpty()) copy(monthDays = setOf(1)) else this
    RecurrenceKind.YEARLY -> if (months.isEmpty()) copy(months = setOf(1)) else this
}

fun RecurrenceConfig.changeKind(kind: RecurrenceKind): RecurrenceConfig =
    copy(kind = kind).withKindDefaults()

private val weekdayLabels = listOf("", "一", "二", "三", "四", "五", "六", "日")

fun RecurrenceConfig.summaryLabel(): String = when (kind) {
    RecurrenceKind.INTERVAL -> "每${intervalCount}${intervalUnit.label}"
    RecurrenceKind.WEEKLY -> "每周" + weekdays.toSortedSet().joinToString("、") {
        "周${weekdayLabels.getOrElse(it) { "?" }}"
    }
    RecurrenceKind.MONTHLY -> "每月" + monthDays.toSortedSet().joinToString("、") { "${it}日" }
    RecurrenceKind.YEARLY -> "每年" + months.toSortedSet().joinToString("、") { "${it}月" }
}

val weekdayNames = listOf(
    1 to "周一", 2 to "周二", 3 to "周三", 4 to "周四",
    5 to "周五", 6 to "周六", 7 to "周日"
)

fun addInterval(from: LocalDate, count: Int, unit: IntervalUnit): LocalDate = when (unit) {
    IntervalUnit.DAY -> from.plusDays(count.toLong())
    IntervalUnit.WEEK -> from.plusWeeks(count.toLong())
    IntervalUnit.MONTH -> from.plusMonths(count.toLong())
    IntervalUnit.YEAR -> from.plusYears(count.toLong())
}

fun app.sishi.data.db.RecurrenceEntity.toConfig(): RecurrenceConfig = RecurrenceConfig(
    kind = RecurrenceKind.entries.firstOrNull { it.name == kind } ?: RecurrenceKind.INTERVAL,
    intervalCount = clampIntervalCount(intervalCount),
    intervalUnit = IntervalUnit.fromStorage(intervalUnit),
    weekdays = parseIntCsv(weekdays),
    monthDays = parseIntCsv(monthDays),
    months = parseIntCsv(months)
).withKindDefaults()

/**
 * 添加安排提醒：
 * - 排除本窗已隐藏、以及仍有安排占用的重复；
 * - 间隔类：有锚点则仅当 today >= 锚点+间隔 才显示；无锚点立刻显示；
 * - 每个重复任务最多一条（nodeId / id 去重，保留较新）；
 * - 列表顺序：旧 → 新（updatedAt 升序，新建议在后）。
 */
fun visibleRecurrenceReminders(
    all: List<app.sishi.data.db.RecurrenceEntity>,
    dismissedIds: Set<String>,
    consumedByArrangementIds: Set<String>,
    today: LocalDate
): List<app.sishi.data.db.RecurrenceEntity> {
    val filtered = all.filter { r ->
        if (r.id in dismissedIds || r.id in consumedByArrangementIds) return@filter false
        val cfg = r.toConfig()
        if (cfg.kind != RecurrenceKind.INTERVAL) return@filter true
        val anchorRaw = r.lastReminderAnchorDate ?: return@filter true
        val anchor = runCatching { LocalDate.parse(anchorRaw) }.getOrNull() ?: return@filter true
        val next = addInterval(anchor, cfg.intervalCount, cfg.intervalUnit)
        !today.isBefore(next) // today >= next
    }
    val best = linkedMapOf<String, app.sishi.data.db.RecurrenceEntity>()
    for (r in filtered.sortedByDescending { it.updatedAt }) {
        val key = r.nodeId ?: r.id
        if (key !in best) best[key] = r
    }
    return best.values.sortedBy { it.updatedAt }
}
