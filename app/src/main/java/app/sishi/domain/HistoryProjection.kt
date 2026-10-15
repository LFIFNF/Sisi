package app.sishi.domain

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import java.time.LocalDate

data class HistoryRow(
    val key: String, val title: String, val kind: String,
    val children: List<HistoryRow> = emptyList(), val defaultExpanded: Boolean = true,
    val node: NodeEntity? = null, val arrangement: ArrangementEntity? = null,
    val hideType: String? = null, val hideValue: String? = null,
    val subtitle: String = "", val exportDate: String? = null,
    val timeLabel: String = "", val completion: NodeCompletionEntity? = null
) {
    val canExpand: Boolean get() = children.isNotEmpty() && kind in setOf("PROJECT", "LOOSE", "GROUP", "DATE_GROUP")
    val canExport: Boolean get() = kind in setOf("PROJECT", "LOOSE", "GROUP", "DATE_GROUP") && exportDate == null
}
data class HistoryProjection(val projects: List<HistoryRow>, val dates: List<HistoryRow>)

fun projectHistory(snapshot: DataSnapshot, today: LocalDate): HistoryProjection {
    val s = withSourceSnapshots(snapshot)
    val byId = s.nodes.associateBy { it.id }
    val members = s.members + s.suppressions.flatMap { matchingMembers(it, s.nodes, s.arrangements, s.completions) }
    val hiddenNodes = members.filter { it.memberType == "NODE" }.map { it.memberId }.toSet()
    val hiddenArrangements = members.filter { it.memberType == "ARRANGEMENT" }.map { it.memberId }.toSet()
    val hiddenEvents = members.filter { it.memberType == "COMPLETION" }.map { it.memberId }.toSet()
    fun hiddenSource(path: String, nodeId: String?) = nodeId in hiddenNodes || decodeSource(path).any { it.id in hiddenNodes }
    val visible = s.arrangements.filter { it.id !in hiddenArrangements && !hiddenSource(it.sourcePath, it.nodeId) && (it.record.isNotBlank() || it.completedAt != null) }
    val events = s.completions.filter { e -> e.completedAt != null && e.id !in hiddenEvents && !hiddenSource(e.sourcePath, e.nodeId) &&
        s.arrangements.none { it.nodeId == e.nodeId && it.completedAt == e.date } }
        val order = compareByDescending<ArrangementEntity> { it.date }.thenByDescending { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }
    val projectLeafOrder = compareByDescending<HistoryRow> { it.arrangement?.date ?: it.completion?.date.orEmpty() }
        .thenByDescending { it.arrangement?.let { a -> Slot.fromStorage(a.slot).ordinal } ?: -1 }
        .thenBy { it.arrangement?.createdAt ?: it.completion?.createdAt.orEmpty() }
        .thenBy { it.arrangement?.id ?: it.completion?.id.orEmpty() }
    fun time(a: ArrangementEntity) = HistoryRow(historyKey("time", a.id), a.record.ifBlank { a.title }, "ARRANGEMENT", arrangement = a,
        timeLabel = "${LocalDate.parse(a.date).format(java.time.format.DateTimeFormatter.ofPattern("yyMMdd"))}${Slot.fromStorage(a.slot).label}")
    fun eventRow(e: NodeCompletionEntity, key: String) = HistoryRow(key, e.name, "NODE_ENTRY", completion = e,
        hideType = "PROJECT", hideValue = e.nodeId, subtitle = sourceLabel(e.sourcePath, e.nodeId, e.name))

    // Branch identity includes historical path and names; live paths retain legacy fold keys.
    data class Branch(val part: SourcePart, val path: List<SourcePart>, val children: LinkedHashMap<String, Branch> = linkedMapOf(),
        val rows: MutableList<HistoryRow> = mutableListOf())
    val roots = linkedMapOf<String, Branch>()
    fun attach(path: List<SourcePart>, row: HistoryRow) {
        var children = roots
        var branch: Branch? = null
        path.forEachIndexed { i, part ->
            val key = historyKey(part.id, part.name)
            branch = children.getOrPut(key) { Branch(part, path.take(i + 1)) }
            children = branch!!.children
        }
        branch?.rows?.add(row)
    }
    visible.sortedWith(order).forEach { a -> attach(decodeSource(a.sourcePath), time(a)) }
    events.sortedWith(compareByDescending<NodeCompletionEntity> { it.date }.thenBy { it.id }).forEach { e ->
        attach(decodeSource(e.sourcePath).ifEmpty { listOf(SourcePart(e.nodeId, e.name)) }, eventRow(e, historyKey("event", e.id)))
    }
    val usedProjectKeys = mutableSetOf<String>()
    fun branchRow(b: Branch): HistoryRow {
        val live = byId[b.part.id]?.takeIf { sourceChain(s.nodes, it.id) == b.path }
        val key = if (usedProjectKeys.add(b.part.id)) historyKey("project", b.part.id) else historyKey("source", *b.path.flatMap { listOf(it.id, it.name) }.toTypedArray())
        val ownCompletion = b.rows.filter { it.completion != null }.singleOrNull()?.completion
        return HistoryRow(key, b.part.name, "PROJECT", node = live, completion = ownCompletion,
            hideType = "PROJECT", hideValue = b.part.id,
            children = b.children.values.sortedWith(compareBy<Branch> { byId[it.part.id]?.sortIndex ?: Int.MAX_VALUE }.thenBy { it.part.id }.thenBy { it.part.name }).map(::branchRow) +
                b.rows.filter { ownCompletion == null || it.completion?.id != ownCompletion.id }
                    .sortedWith(projectLeafOrder))
    }
    val projects = roots.values.sortedWith(compareBy<Branch> { byId[it.part.id]?.sortIndex ?: Int.MAX_VALUE }.thenBy { it.part.id }.thenBy { it.part.name }).map(::branchRow)
    val qualified = qualifiedLooseNames(s.arrangements, s.nodes, today)
    val loose = visible.filter { it.sourcePath.isEmpty() }.groupBy { it.title.trim() }
        .filterKeys { it in qualified }.entries.sortedWith(compareByDescending<Map.Entry<String, List<ArrangementEntity>>> { it.value.maxOf { a -> a.date } }.thenBy { it.key })
        .map { (name, rows) ->
            val scope = historyKey("loose", name)
            fun months(list: List<ArrangementEntity>) = list.groupBy { it.date.take(7) }.toSortedMap(reverseOrder()).map { (month, entries) ->
                HistoryRow(historyKey(scope, "month", month), month, "GROUP", defaultExpanded = month == today.toString().take(7), children = entries.sortedWith(order).map { time(it) })
            }
            val groups = rows.groupBy { it.date.take(4) }.toSortedMap(reverseOrder()).flatMap { (year, entries) ->
                if (year == today.year.toString()) months(entries) else listOf(HistoryRow(historyKey(scope, "year", year), year, "GROUP", defaultExpanded = false, children = months(entries)))
            }
            HistoryRow(scope, name, "LOOSE", groups, hideType = "LOOSE", hideValue = name)
        }
    val dateRows = visible.map { a ->
        val row = HistoryRow(historyKey("date-arrangement", a.id), a.title, "ENTRY", arrangement = a,
            hideType = if (a.nodeId == null) "LOOSE" else "PROJECT", hideValue = a.nodeId ?: a.title.trim(),
            subtitle = sourceLabel(a.sourcePath, a.nodeId, a.title), timeLabel = Slot.fromStorage(a.slot).label)
        (if (a.record.isNotBlank()) a.date else a.completedAt!!) to row
    }.toMutableList()
    events.forEach { e -> dateRows.add(e.date to eventRow(e, historyKey("date-event", e.id))) }
    val dates = dateRows.groupBy { it.first.take(4) }.toSortedMap(reverseOrder()).map { (year, yearEntries) ->
        HistoryRow(historyKey("date-year", year), "${year}年", "DATE_GROUP", defaultExpanded = year == today.year.toString(),
            children = yearEntries.groupBy { it.first.take(7) }.toSortedMap(reverseOrder()).map { (month, entries) ->
                HistoryRow(historyKey("date-month", month), "${month.takeLast(2).toInt()}月", "DATE_GROUP",
                    defaultExpanded = month == today.toString().take(7),
                    children = entries.groupBy { it.first }.toSortedMap(reverseOrder()).map { (date, dayEntries) ->
                        HistoryRow(historyKey("date-day", date), "${LocalDate.parse(date).dayOfMonth}日", "DATE_GROUP",
                            defaultExpanded = date >= today.minusDays(2).toString() && date <= today.toString(),
                            children = dayEntries.map { it.second }.sortedWith(
                                compareByDescending<HistoryRow> { it.arrangement?.let { a -> Slot.fromStorage(a.slot).ordinal } ?: -1 }
                                    .thenBy { it.arrangement?.createdAt ?: it.completion?.createdAt ?: it.node?.createdAt.orEmpty() }
                                    .thenBy { it.arrangement?.id ?: it.completion?.id ?: it.node?.id.orEmpty() }))
                    })
            })
    }
    return HistoryProjection(projects + (if (projects.isNotEmpty() && loose.isNotEmpty()) listOf(HistoryRow("divider", "非项目", "DIVIDER")) else emptyList()) + loose, dates)
}

fun flattenHistory(rows: List<HistoryRow>, expanded: Map<String, Boolean>, depth: Int = 0): List<Pair<HistoryRow, Int>> = buildList {
    rows.forEach { row ->
        add(row to depth)
        if (row.canExpand && (expanded[row.key] ?: row.defaultExpanded)) addAll(flattenHistory(row.children, expanded, depth + 1))
    }
}

fun historyExport(row: HistoryRow, snapshot: DataSnapshot, mode: String, writer: java.io.Writer, fields: Set<HistoryExportField> = HistoryExportField.entries.toSet()): Pair<Int, Int> {
    require(fields.isNotEmpty()) { "请至少选择一个导出字段" }
    require(row.canExport) { "请从项目、同名组或时间分组导出" }
    val arrangements = linkedMapOf<String, ArrangementEntity>(); val nodes = linkedMapOf<String, NodeCompletionEntity>()
    fun collect(r: HistoryRow) { r.arrangement?.let { arrangements[it.id] = it }; r.completion?.takeIf { it.completedAt != null }?.let { nodes[it.id] = it }; r.children.forEach(::collect) }
    collect(row)
    row.exportDate?.let { date ->
        arrangements.entries.removeAll { (_, a) -> (if (a.record.isNotBlank()) a.date else a.completedAt) != date }
        nodes.entries.removeAll { (_, n) -> n.completedAt != date }
    }
    nodes.entries.removeAll { (_, n) -> arrangements.values.any { it.nodeId == n.nodeId && it.completedAt == n.completedAt } }
    require(arrangements.isNotEmpty() || nodes.isNotEmpty()) { "此范围暂无可导出内容" }
    val columns = HistoryExportField.entries.filter { it in fields }
    fun tableRow(values: List<String>) = writer.write(values.joinToString(" | ", "| ", " |\n") { markdownCell(it) })
    writer.write("# 四时历史\n\n导出时间：${java.time.Instant.now()}<br>\n模式：${markdownCell(mode)}<br>\n范围：${markdownCell(row.title)}\n\n仅导出所选可见历史；原始评分不等于完整时段所得。\n\n")
    tableRow(columns.map { it.label })
    writer.write(columns.joinToString(" | ", "| ", " |\n") { "---" })
    val policies = snapshot.policies.associateBy { it.date to it.slot }
    arrangements.values.forEach { a ->
        tableRow(columns.map { field -> when (field) {
            HistoryExportField.TYPE -> "安排"
            HistoryExportField.ID -> a.id
            HistoryExportField.TITLE -> a.title
            HistoryExportField.SOURCE -> sourceLabel(a.sourcePath, a.nodeId)
            HistoryExportField.DATE -> a.date
            HistoryExportField.SLOT -> Slot.fromStorage(a.slot).label
            HistoryExportField.RECORD -> a.record.ifBlank { "无记录" }
            HistoryExportField.SCORE -> a.score?.toString() ?: "未评分"
            HistoryExportField.RULE -> policies[a.date to a.slot]?.rule ?: "未锁定"
            HistoryExportField.STATUS -> if (a.completedAt != null) "已完成" else "未完成"
            HistoryExportField.COMPLETED_DATE -> a.completedAt.orEmpty()
        } })
    }
    nodes.values.forEach { n ->
        tableRow(columns.map { field -> when (field) {
            HistoryExportField.TYPE -> "节点完成"
            HistoryExportField.ID -> n.id
            HistoryExportField.TITLE -> n.name
            HistoryExportField.SOURCE -> sourceLabel(n.sourcePath, n.nodeId)
            HistoryExportField.DATE, HistoryExportField.COMPLETED_DATE -> n.completedAt.orEmpty()
            HistoryExportField.RECORD -> "无记录"
            HistoryExportField.STATUS -> "已完成"
            else -> ""
        } })
    }
    return arrangements.size to nodes.size
}

enum class HistoryExportField(val label: String) {
    TYPE("类型"), ID("ID"), TITLE("标题"), SOURCE("项目来源"), DATE("日期"), SLOT("时段"),
    RECORD("记录正文"), SCORE("原始评分"), RULE("时段规则"), STATUS("完成状态"), COMPLETED_DATE("完成日期")
}

// Encode user markup as literal text; only our line break tag remains active HTML.
private fun markdownCell(value: String): String = buildString {
    value.replace("\r\n", "\n").replace('\r', '\n').forEach { c ->
        append(when (c) {
            '\n' -> "<br>"
            '&' -> "&amp;"
            '<' -> "&lt;"
            '>' -> "&gt;"
            '|', '\\', '`', '*', '_', '[', ']', '~' -> "&#${c.code};"
            else -> c.toString()
        })
    }
}