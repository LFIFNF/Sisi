package app.sishi.domain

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

fun app.sishi.data.db.RecurrenceEntity.toConfig(): RecurrenceConfig = RecurrenceConfig(
    kind = RecurrenceKind.entries.firstOrNull { it.name == kind } ?: RecurrenceKind.INTERVAL,
    intervalCount = clampIntervalCount(intervalCount),
    intervalUnit = IntervalUnit.fromStorage(intervalUnit),
    weekdays = parseIntCsv(weekdays),
    monthDays = parseIntCsv(monthDays),
    months = parseIntCsv(months)
)


/**
 * 添加安排提醒：
 * - 排除本窗已隐藏、以及仍有安排占用的重复；
 * - **每个重复任务最多一条**：有 nodeId 的按 nodeId 去重，独立活动按 id 去重（输入已按 updatedAt 新→旧时保留较新）。
 */
fun visibleRecurrenceReminders(
    all: List<app.sishi.data.db.RecurrenceEntity>,
    dismissedIds: Set<String>,
    consumedByArrangementIds: Set<String>
): List<app.sishi.data.db.RecurrenceEntity> {
    val filtered = all.filter { it.id !in dismissedIds && it.id !in consumedByArrangementIds }
    val seen = linkedSetOf<String>()
    val out = ArrayList<app.sishi.data.db.RecurrenceEntity>(filtered.size)
    for (r in filtered) {
        val key = r.nodeId ?: r.id
        if (seen.add(key)) out += r
    }
    return out
}

/** 同一 nodeId 只保留 updatedAt 最新的一条（并列时保留先出现的）。 */
fun dedupeRecurrencesByNode(all: List<app.sishi.data.db.RecurrenceEntity>): List<app.sishi.data.db.RecurrenceEntity> {
    val best = linkedMapOf<String, app.sishi.data.db.RecurrenceEntity>()
    val standalone = mutableListOf<app.sishi.data.db.RecurrenceEntity>()
    for (r in all) {
        val nid = r.nodeId
        if (nid == null) {
            standalone += r
        } else {
            val prev = best[nid]
            if (prev == null || r.updatedAt >= prev.updatedAt) best[nid] = r
        }
    }
    return best.values.toList() + standalone
}
