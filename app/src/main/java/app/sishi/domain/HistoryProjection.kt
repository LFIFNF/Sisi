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
    val timeLabel: String = ""
) {
    val canExpand: Boolean get() = children.isNotEmpty() && kind in setOf("PROJECT", "LOOSE", "GROUP")
    val canExport: Boolean get() = kind in setOf("PROJECT", "LOOSE", "GROUP") && exportDate == null
}
data class HistoryProjection(val projects: List<HistoryRow>, val dates: List<HistoryRow>)

fun projectHistory(s: DataSnapshot, today: LocalDate): HistoryProjection {
    val byId = s.nodes.associateBy { it.id }
    val children = s.nodes.groupBy { it.parentId }
    val members = s.members + s.suppressions.flatMap { matchingMembers(it, s.nodes, s.arrangements) }
    val hiddenNodes = members.filter { it.memberType == "NODE" }.map { it.memberId }.toSet()
    val hiddenArrangements = members.filter { it.memberType == "ARRANGEMENT" }.map { it.memberId }.toSet()
    val visible = s.arrangements.filter { it.id !in hiddenArrangements && it.nodeId !in hiddenNodes && (it.record.isNotBlank() || it.completedAt != null) }
    val byNode = visible.groupBy { it.nodeId }
    val order = compareByDescending<ArrangementEntity> { it.date }.thenBy { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }
    fun source(a: ArrangementEntity): String {
        if (a.nodeId == null) return "非项目"
        if (a.nodeId !in byId) return "来源项目已删除"
        val path = mutableListOf<String>(); val seen = mutableSetOf<String>(); var id: String? = a.nodeId
        while (id != null && seen.add(id)) { val n = byId[id] ?: break; path.add(n.name); id = n.parentId }
        return path.reversed().joinToString(" / ")
    }
    fun time(a: ArrangementEntity): HistoryRow = HistoryRow(historyKey("time", a.id),
        a.record.ifBlank { a.title }, "ARRANGEMENT", arrangement = a,
        timeLabel = "${a.date} ${Slot.fromStorage(a.slot).label}",
        subtitle = if (a.nodeId != null && a.nodeId !in byId) source(a) else "")
    val involved = mutableSetOf<String>()
    (s.nodes.filter { it.completedAt != null }.map { it.id } + visible.mapNotNull { it.nodeId }).forEach { start ->
        var id: String? = start
        while (id != null && id in byId && id !in hiddenNodes && involved.add(id)) id = byId[id]?.parentId
    }
    fun tree(parent: String?, path: Set<String>): List<HistoryRow> = children[parent].orEmpty()
        .filter { it.id in involved && it.id !in hiddenNodes && it.id !in path }
        .sortedWith(compareBy<NodeEntity> { it.sortIndex }.thenBy { it.id }).map { n ->
            HistoryRow(historyKey("project", n.id), n.name, "PROJECT", node = n,
                hideType = "PROJECT", hideValue = n.id,
                children = tree(n.id, path + n.id) + byNode[n.id].orEmpty().sortedWith(order).map { time(it) })
        }
    val projects = tree(null, emptySet())
    val qualified = qualifiedLooseNames(s.arrangements, s.nodes, today)
    val loose = visible.filter { it.nodeId == null || it.nodeId !in byId }.groupBy { it.title.trim() }
        .filterKeys { it in qualified }.entries.sortedWith(compareByDescending<Map.Entry<String, List<ArrangementEntity>>> { it.value.maxOf { a -> a.date } }.thenBy { it.key })
        .map { (name, rows) ->
            val scope = historyKey("loose", name)
            fun months(list: List<ArrangementEntity>) = list.groupBy { it.date.take(7) }.toSortedMap(reverseOrder()).map { (month, entries) ->
                HistoryRow(historyKey(scope, "month", month), month, "GROUP", defaultExpanded = month == today.toString().take(7),
                    children = entries.sortedWith(order).map { time(it) })
            }
            val groups = rows.groupBy { it.date.take(4) }.toSortedMap(reverseOrder()).flatMap { (year, entries) ->
                if (year == today.year.toString()) months(entries) else listOf(HistoryRow(historyKey(scope, "year", year), year, "GROUP",
                    defaultExpanded = false, children = months(entries)))
            }
            HistoryRow(scope, name, "LOOSE", groups, hideType = "LOOSE", hideValue = name)
        }
    val dateRows = visible.map { a ->
        val project = a.nodeId?.let(byId::get)
        val row = HistoryRow(historyKey("date-arrangement", a.id), a.title, "ENTRY", arrangement = a,
            hideType = if (project == null) "LOOSE" else "PROJECT", hideValue = project?.id ?: a.title.trim(),
            subtitle = if (a.nodeId != null && a.nodeId !in byId) source(a) else "",
            timeLabel = "${LocalDate.parse(if (a.record.isNotBlank()) a.date else a.completedAt!!).dayOfMonth}${Slot.fromStorage(a.slot).label}")
        (if (a.record.isNotBlank()) a.date else a.completedAt!!) to row
    }.toMutableList()
    s.nodes.filter { it.completedAt != null && it.id !in hiddenNodes }.forEach { n ->
        if (s.arrangements.none { it.nodeId == n.id && it.completedAt == n.completedAt }) {
            dateRows.add(n.completedAt!! to HistoryRow(historyKey("date-node", n.id), n.name, "NODE_ENTRY", node = n,
                hideType = "PROJECT", hideValue = n.id, timeLabel = "${LocalDate.parse(n.completedAt).dayOfMonth}日"))
        }
    }
    val dates = dateRows.groupBy { it.first.take(4) }.toSortedMap(reverseOrder()).map { (year, yearEntries) ->
        HistoryRow(historyKey("date-year", year), "${year}年", "GROUP", defaultExpanded = year == today.year.toString(),
            children = yearEntries.groupBy { it.first.take(7) }.toSortedMap(reverseOrder()).map { (month, entries) ->
                // Keep the existing month key so saved choices survive the new year layer.
                HistoryRow(historyKey("date-month", month), "${month.takeLast(2).toInt()}月", "GROUP",
                    defaultExpanded = month == today.toString().take(7),
                    children = entries.sortedWith(compareByDescending<Pair<String, HistoryRow>> { it.first }
                        .thenBy { it.second.arrangement?.let { a -> Slot.fromStorage(a.slot).ordinal } ?: Int.MAX_VALUE }
                        .thenBy { it.second.arrangement?.createdAt ?: it.second.node?.createdAt.orEmpty() }
                        .thenBy { it.second.arrangement?.id ?: it.second.node?.id.orEmpty() }).map { it.second })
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

fun historyExport(row: HistoryRow, snapshot: DataSnapshot, mode: String, writer: java.io.Writer): Pair<Int, Int> {
    require(row.canExport) { "请从项目、同名组、年份或月份导出" }
    val arrangements = linkedMapOf<String, ArrangementEntity>(); val nodes = linkedMapOf<String, NodeEntity>()
    fun collect(r: HistoryRow) { r.arrangement?.let { arrangements[it.id] = it }; r.node?.takeIf { it.completedAt != null }?.let { nodes[it.id] = it }; r.children.forEach(::collect) }
    collect(row)
    row.exportDate?.let { date ->
        arrangements.entries.removeAll { (_, a) -> (if (a.record.isNotBlank()) a.date else a.completedAt) != date }
        nodes.entries.removeAll { (_, n) -> n.completedAt != date }
    }
    nodes.entries.removeAll { (_, n) -> arrangements.values.any { it.nodeId == n.id && it.completedAt == n.completedAt } }
    require(arrangements.isNotEmpty() || nodes.isNotEmpty()) { "此范围暂无可导出内容" }
    writer.write("四时历史\n导出时间：${java.time.Instant.now()}\n模式：$mode\n范围：${row.title}\n原始评分不等于完整时段所得；仅导出所选可见历史。\n")
    val nodeMap = snapshot.nodes.associateBy { it.id }; val policies = snapshot.policies.associateBy { it.date to it.slot }
    arrangements.values.forEach { a ->
        val path = mutableListOf<String>(); var id = a.nodeId; val seen = mutableSetOf<String>()
        while (id != null && seen.add(id)) { val n = nodeMap[id] ?: break; path.add(n.name); id = n.parentId }
        val source = if (path.isEmpty()) if (a.nodeId == null) "非项目" else "来源项目已删除" else path.reversed().joinToString(" / ")
        writer.write("\n----- 安排 ${a.id} -----\n名称：${a.title}\n来源：$source\n时间：${a.date} ${Slot.fromStorage(a.slot).label}\n分数：${a.score ?: "未评分"}\n时段规则：${policies[a.date to a.slot]?.rule ?: "未锁定"}\n状态：${a.completedAt?.let { "完成于 $it" } ?: "未完成"}\n正文开始\n${a.record.ifBlank { "无记录" }}\n正文结束\n")
    }
    nodes.values.forEach { n -> writer.write("\n----- 节点 ${n.id} -----\n名称：${n.name}\n完成日期：${n.completedAt}\n无记录\n") }
    return arrangements.size to nodes.size
}
