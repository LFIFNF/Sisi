# -*- coding: utf-8 -*-
from pathlib import Path

base = Path(r"E:\sisi\app\src\main\java\app\sishi")
test = Path(r"E:\sisi\app\src\test\java\app\sishi")

# ---- domain/Recurrence.kt ----
(base / "domain/Recurrence.kt").write_text('''package app.sishi.domain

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
''', encoding="utf-8")

# ---- Entity append ----
ent = base / "data/db/Entities.kt"
et = ent.read_text(encoding="utf-8")
if "RecurrenceEntity" not in et:
    et = et.rstrip() + '''

/** 重复性任务／活动提醒（不自动写入日程）。 */
@Entity(tableName = "recurrence")
data class RecurrenceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val nodeId: String?,
    val kind: String,
    @ColumnInfo(defaultValue = "1") val intervalCount: Int = 1,
    @ColumnInfo(defaultValue = "'DAY'") val intervalUnit: String = "DAY",
    @ColumnInfo(defaultValue = "''") val weekdays: String = "",
    @ColumnInfo(defaultValue = "''") val monthDays: String = "",
    @ColumnInfo(defaultValue = "''") val months: String = "",
    val createdAt: String,
    val updatedAt: String
)
'''
    ent.write_text(et, encoding="utf-8")
    print("entity ok")
else:
    print("entity exists")

print("domain ok")
