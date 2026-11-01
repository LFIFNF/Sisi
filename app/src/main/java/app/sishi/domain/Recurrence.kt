package app.sishi.domain

import java.time.LocalDate

/**
 * 重复规则（产品：间隔重复 / 固定周·月·年）。
 * 存库用 RecurrenceEntity；本文件只做解析、校验与展示文案。
 */
enum class RecurrenceKind { INTERVAL, WEEKLY, MONTHLY, YEARLY }

enum class ReminderAnchorSource { SCHEDULED, DISMISSED, IGNORED }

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

fun nextRecurrenceDate(config: RecurrenceConfig, after: LocalDate): LocalDate? = when (config.kind) {
    RecurrenceKind.INTERVAL -> addInterval(after, config.intervalCount, config.intervalUnit)
    RecurrenceKind.WEEKLY -> (1L..7L)
        .map(after::plusDays)
        .firstOrNull { it.dayOfWeek.value in config.weekdays }
    RecurrenceKind.MONTHLY -> (0L..24L).asSequence()
        .map { after.plusMonths(it).withDayOfMonth(1) }
        .flatMap { month ->
            config.monthDays.sorted().asSequence()
                .filter { it <= month.lengthOfMonth() }
                .map { month.withDayOfMonth(it) }
        }
        .firstOrNull { it.isAfter(after) }
    RecurrenceKind.YEARLY -> (0L..2L).asSequence()
        .flatMap { yearOffset ->
            config.months.sorted().asSequence().mapNotNull { month ->
                val yearMonth = after.plusYears(yearOffset).withMonth(month)
                yearMonth.withDayOfMonth(minOf(after.dayOfMonth, yearMonth.lengthOfMonth()))
            }
        }
        .firstOrNull { it.isAfter(after) }
}

fun app.sishi.data.db.RecurrenceEntity.nextReminderDate(): LocalDate? {
    val anchor = lastReminderAnchorDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    return nextRecurrenceDate(toConfig(), anchor)
}

/**
 * 移除一条由重复提醒产生的安排后，提醒锚点应变为多少。
 * 仅当锚点正是被移除安排写入的日期时回退（回退为剩余安排的最晚日期，没有则无锚点）；
 * 其他锚点（如忽略提醒产生的）由调用方保留。
 */
fun anchorAfterArrangementRemoved(currentAnchor: String?, removedDate: String, remainingDates: List<String>): String? =
    if (currentAnchor == removedDate) remainingDates.maxOrNull() else currentAnchor

fun app.sishi.data.db.RecurrenceEntity.hasScheduledAnchor(consumedByArrangementIds: Set<String>): Boolean =
    when (reminderAnchorSource) {
        ReminderAnchorSource.SCHEDULED.name -> true
        ReminderAnchorSource.DISMISSED.name, ReminderAnchorSource.IGNORED.name -> false
        null -> id in consumedByArrangementIds
        else -> error("重复提醒锚点来源无效：$reminderAnchorSource")
    }

fun app.sishi.data.db.RecurrenceEntity.isScheduledForCurrentCycle(
    consumedByArrangementIds: Set<String>,
    today: LocalDate
): Boolean {
    if (reminderWaitingSince?.let { !LocalDate.parse(it).isAfter(today) } == true || reminderWaitingUnknown) return false
    if (!hasScheduledAnchor(consumedByArrangementIds)) return false
    val next = nextReminderDate() ?: return true
    return today.isBefore(next)
}

fun app.sishi.data.db.RecurrenceEntity.ignoreReminder(today: LocalDate): app.sishi.data.db.RecurrenceEntity =
    copy(lastReminderAnchorDate = today.toString(), reminderAnchorSource = ReminderAnchorSource.IGNORED.name,
        reminderWaitingSince = null, reminderWaitingUnknown = false, reminderResetPending = false,
        reminderIgnoreSnapshot = IgnoreReminderSnapshot.capture(this, today).encode())

fun app.sishi.data.db.RecurrenceEntity.isIgnoredToday(today: LocalDate): Boolean =
    reminderAnchorSource == ReminderAnchorSource.IGNORED.name && lastReminderAnchorDate == today.toString()

fun app.sishi.data.db.RecurrenceEntity.afterArrangementRemoved(
    removedDate: String, remainingDates: List<String>, waitingBefore: String?
): app.sishi.data.db.RecurrenceEntity {
    if (reminderAnchorSource == ReminderAnchorSource.IGNORED.name) return this
    val anchor = anchorAfterArrangementRemoved(lastReminderAnchorDate, removedDate, remainingDates)
    val removedCurrent = lastReminderAnchorDate == removedDate || (lastReminderAnchorDate == null && remainingDates.isEmpty())
    val restore = removedCurrent && remainingDates.none { it == lastReminderAnchorDate } &&
        reminderAnchorSource != ReminderAnchorSource.DISMISSED.name
    val source = if (removedCurrent && reminderAnchorSource != ReminderAnchorSource.DISMISSED.name) {
        if (restore) ReminderAnchorSource.DISMISSED.name else ReminderAnchorSource.SCHEDULED.name
    } else reminderAnchorSource
    return copy(lastReminderAnchorDate = anchor, reminderAnchorSource = source,
        reminderWaitingSince = if (restore) waitingBefore else reminderWaitingSince,
        reminderWaitingUnknown = if (restore) waitingBefore == null else reminderWaitingUnknown,
        reminderResetPending = if (restore) false else reminderResetPending)
}

fun app.sishi.data.db.RecurrenceEntity.reminderWaitingDate(today: LocalDate): LocalDate? {
    if (reminderResetPending || reminderWaitingUnknown) return null
    val start = reminderWaitingSince?.let(LocalDate::parse) ?: nextReminderDate()
    return start?.takeUnless { it.isAfter(today) }
}

fun app.sishi.data.db.RecurrenceEntity.reminderLabel(consumedByArrangementIds: Set<String>, today: LocalDate): String {
    if (isScheduledForCurrentCycle(consumedByArrangementIds, today)) return "$title（已安排）"
    if (isIgnoredToday(today)) return "$title（下次一定）"
    val start = reminderWaitingDate(today) ?: return title
    val days = java.time.temporal.ChronoUnit.DAYS.between(start, today)
    return if (days > 0) "$title（已过${days}天）" else title
}

/** 提醒在「添加安排」窗口的展示与点选结果（v0.4.26）。 */
data class ReminderDisplay(
    /** 展示名（不含计时后缀）；独立活动或节点缺失时等于原标题。 */
    val label: String,
    /** 点选后关联的节点 id（优先子级存在时为优先子级，否则为原关联节点）。 */
    val pickNodeId: String?,
    /** 点选后填入名称框的标题。 */
    val pickTitle: String
)

/**
 * 提醒展示名：优先子级存在时显示 `优先节点 - 父级 ~ 主题`（不显示本节点），点选改挂优先子级；
 * 否则按来源显示 `本节点 - 父级 ~ 主题`（父级即主题时 `子级 - 主题`；无父级仅标题）。
 */
fun app.sishi.data.db.RecurrenceEntity.reminderDisplay(nodes: List<app.sishi.data.db.NodeEntity>): ReminderDisplay =
    reminderDisplay(NodeIndex(nodes))

internal fun app.sishi.data.db.RecurrenceEntity.reminderDisplay(index: NodeIndex): ReminderDisplay {
    val byId = index.byId
    val node = nodeId?.let { byId[it] }
    if (node == null) return ReminderDisplay(title, nodeId, title)
    fun parentOf(n: app.sishi.data.db.NodeEntity) = n.parentId?.let { byId[it] }
    fun rootOf(n: app.sishi.data.db.NodeEntity): app.sishi.data.db.NodeEntity {
        val seen = mutableSetOf(n.id); var cur = n
        while (true) { val p = parentOf(cur) ?: return cur; if (!seen.add(p.id)) return cur; cur = p }
    }
    fun chainLabel(n: app.sishi.data.db.NodeEntity): String {
        val parent = parentOf(n)
        if (parent == null) return n.name
        val root = rootOf(n)
        return if (parent.id == root.id) "${n.name} - ${root.name}" else "${n.name} - ${parent.name} ~ ${root.name}"
    }
    // 未完成优先子孙：按 sortIndex 深度优先取第一个
    val children = index.childrenByParent
    fun firstPriorityDescendant(id: String): app.sishi.data.db.NodeEntity? {
        val pending = ArrayDeque<app.sishi.data.db.NodeEntity>()
        children[id].orEmpty().sortedBy { it.sortIndex }.forEach { pending.addLast(it) }
        val seen = mutableSetOf(id)
        while (pending.isNotEmpty()) {
            val cur = pending.removeFirst()
            if (!seen.add(cur.id)) continue
            if (cur.isPriority && cur.completedAt == null) return cur
            children[cur.id].orEmpty().sortedBy { it.sortIndex }.forEach { pending.addLast(it) }
        }
        return null
    }
    val priority = firstPriorityDescendant(node.id)
    return if (priority != null) ReminderDisplay(chainLabel(priority), priority.id, priority.name)
    else ReminderDisplay(chainLabel(node), node.id, node.name)
}

fun app.sishi.data.db.RecurrenceEntity.reminderStatus(
    consumedByArrangementIds: Set<String>,
    today: LocalDate,
    blockedByProject: Boolean
): String {
    val next = nextReminderDate()
    val scheduled = hasScheduledAnchor(consumedByArrangementIds)
    return when {
        isPaused -> "已暂停提醒"
        blockedByProject -> "已暂停提醒（项目未在进行）"
        reminderAnchorSource == ReminderAnchorSource.SCHEDULED.name &&
            reminderWaitingSince?.let { !LocalDate.parse(it).isAfter(today) } == true -> "已添加提醒"
        next != null && today.isBefore(next) ->
            "${if (scheduled) "已安排" else "提醒已被忽略"}，下次将在${next.monthValue}月${next.dayOfMonth}日添加提醒"
        scheduled && next == null -> "已安排"
        reminderAnchorSource in setOf(ReminderAnchorSource.DISMISSED.name, ReminderAnchorSource.IGNORED.name) && next == null -> "提醒已被忽略"
        else -> "已添加提醒"
    }
}

fun app.sishi.data.db.RecurrenceEntity.toConfig(): RecurrenceConfig = RecurrenceConfig(
    kind = RecurrenceKind.entries.firstOrNull { it.name == kind } ?: RecurrenceKind.INTERVAL,
    intervalCount = clampIntervalCount(intervalCount),
    intervalUnit = IntervalUnit.fromStorage(intervalUnit),
    weekdays = parseIntCsv(weekdays),
    monthDays = parseIntCsv(monthDays),
    months = parseIntCsv(months)
).withKindDefaults()

/** 编辑重复：标题与（只看当前方式相关的）规则参数都没变 → 无需保存。 */
fun isRecurrenceUnchanged(existing: app.sishi.data.db.RecurrenceEntity, title: String, config: RecurrenceConfig): Boolean {
    fun RecurrenceConfig.effective() = when (kind) {
        RecurrenceKind.INTERVAL -> RecurrenceConfig(kind, clampIntervalCount(intervalCount), intervalUnit)
        RecurrenceKind.WEEKLY -> RecurrenceConfig(kind, weekdays = weekdays)
        RecurrenceKind.MONTHLY -> RecurrenceConfig(kind, monthDays = monthDays)
        RecurrenceKind.YEARLY -> RecurrenceConfig(kind, months = months)
    }
    return title.trim() == existing.title.trim() && config.effective() == existing.toConfig().effective()
}

/** 排序口径（v0.4.27）：方式分组顺序 间隔→周→月→年。 */
fun app.sishi.data.db.RecurrenceEntity.kindOrder(): Int = when (toConfig().kind) {
    RecurrenceKind.INTERVAL -> 0
    RecurrenceKind.WEEKLY -> 1
    RecurrenceKind.MONTHLY -> 2
    RecurrenceKind.YEARLY -> 3
}

/** 排序口径（v0.4.27）：数值 = 间隔数／匹配日数／日期数／月份数。 */
fun app.sishi.data.db.RecurrenceEntity.sortValue(): Int {
    val c = toConfig()
    return when (c.kind) {
        RecurrenceKind.INTERVAL -> c.intervalCount
        RecurrenceKind.WEEKLY -> c.weekdays.size
        RecurrenceKind.MONTHLY -> c.monthDays.size
        RecurrenceKind.YEARLY -> c.months.size
    }
}

private fun app.sishi.data.db.RecurrenceEntity.projectSortValue(): Int {
    val config = toConfig()
    if (config.kind != RecurrenceKind.INTERVAL) return sortValue()
    val days = when (config.intervalUnit) {
        IntervalUnit.DAY -> 1
        IntervalUnit.WEEK -> 7
        IntervalUnit.MONTH -> 30
        IntervalUnit.YEAR -> 365
    }
    return config.intervalCount * days
}

/** 项目页间隔按日数近似换算；其他类型仍按选中项数排序。 */
fun recurrenceDisplayOrder(all: List<app.sishi.data.db.RecurrenceEntity>): List<app.sishi.data.db.RecurrenceEntity> =
    all.sortedWith(compareBy({ it.kindOrder() }, { it.projectSortValue() }, { it.updatedAt }))

/**
 * 添加安排提醒：
 * - 排除本窗已隐藏、暂停提醒的重复，以及所属项目未在进行中的重复；
 * - 当日忽略项显示在普通项后，已安排项排在最后；
 * - 有锚点的重复仅在到期后显示；无锚点的新规则可立刻显示；
 * - 每个重复任务最多一条（nodeId / id 去重，保留较新）；
 * - 组内按数值大在前，同值 updatedAt 旧在前。
 */
fun visibleRecurrenceReminders(
    all: List<app.sishi.data.db.RecurrenceEntity>,
    dismissedIds: Set<String>,
    consumedByArrangementIds: Set<String>,
    today: LocalDate,
    blockedNodeIds: Set<String> = emptySet()
): List<app.sishi.data.db.RecurrenceEntity> {
    val filtered = all.filter { r ->
        if (r.isPaused || r.id in dismissedIds || (r.nodeId != null && r.nodeId in blockedNodeIds)) return@filter false
        val next = r.nextReminderDate()
        val scheduled = r.isScheduledForCurrentCycle(consumedByArrangementIds, today)
        val waiting = r.reminderWaitingUnknown || r.reminderWaitingSince?.let { !LocalDate.parse(it).isAfter(today) } == true
        scheduled || r.isIgnoredToday(today) || waiting || next == null || !today.isBefore(next)
    }
    val best = linkedMapOf<String, app.sishi.data.db.RecurrenceEntity>()
    for (r in filtered.sortedByDescending { it.updatedAt }) {
        val key = r.nodeId ?: r.id
        if (key !in best) best[key] = r
    }
    return best.values.sortedWith(
        compareBy<app.sishi.data.db.RecurrenceEntity> {
            when {
                it.isScheduledForCurrentCycle(consumedByArrangementIds, today) -> 2
                it.isIgnoredToday(today) -> 1
                else -> 0
            }
        }.thenByDescending { it.sortValue() }.thenBy { it.updatedAt }
    )
}
