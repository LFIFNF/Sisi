package app.sishi.domain

import app.sishi.data.db.*

// Length prefixes make arbitrary Unicode names and separators unambiguous.
fun historyKey(vararg parts: String): String = parts.joinToString("") { "${it.length}:$it" }

class HistoryMembershipIndex(
    nodes: List<NodeEntity>,
    arrangements: List<ArrangementEntity>,
    completions: List<NodeCompletionEntity>
) {
    private val nodeIds = nodes.mapTo(mutableSetOf()) { it.id }
    private val children = nodes.groupBy { it.parentId }
    private val arrangementsByNode = arrangements.filter { it.nodeId != null }.groupBy { it.nodeId }
    private val arrangementsBySourceNode = arrangements.flatMap { row ->
        decodeSource(row.sourcePath).map { it.id to row }
    }.groupBy({ it.first }, { it.second })
    private val looseArrangementsByTitle = arrangements.filter { row ->
        (row.nodeId == null || (row.nodeId !in nodeIds && row.sourcePath.isEmpty()))
    }.groupBy { it.title.trim() }
    private val completionsByNode = completions.groupBy { it.nodeId }
    private val completionsBySourceNode = completions.flatMap { row ->
        decodeSource(row.sourcePath).map { it.id to row }
    }.groupBy({ it.first }, { it.second })

    fun matchingMembers(rule: HistorySuppression): List<HistorySuppressionMember> {
    val covered = mutableSetOf<String>()
    if (rule.scopeType == "PROJECT") {
        val pending = java.util.ArrayDeque<String>()
        pending.add(rule.scopeValue)
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (covered.add(id)) children[id].orEmpty().forEach { pending.add(it.id) }
        }
    }
    val rows = if (rule.scopeType == "PROJECT") {
        val byId = linkedMapOf<String, ArrangementEntity>()
        covered.forEach { id ->
            arrangementsByNode[id].orEmpty().forEach { byId[it.id] = it }
            arrangementsBySourceNode[id].orEmpty().forEach { byId[it.id] = it }
        }
        byId.values.toList()
    } else {
        looseArrangementsByTitle[rule.scopeValue].orEmpty()
    }
    val events = if (rule.scopeType == "PROJECT") {
        val byId = linkedMapOf<String, NodeCompletionEntity>()
        covered.forEach { id ->
            completionsByNode[id].orEmpty().forEach { byId[it.id] = it }
            completionsBySourceNode[id].orEmpty().forEach { byId[it.id] = it }
        }
        byId.values
    } else emptyList()
    return covered.map { HistorySuppressionMember(rule.scopeKey, "NODE", it) } +
        rows.map { HistorySuppressionMember(rule.scopeKey, "ARRANGEMENT", it.id) } +
        events.map { HistorySuppressionMember(rule.scopeKey, "COMPLETION", it.id) }
    }
}

fun matchingMembers(rule: HistorySuppression, nodes: List<NodeEntity>, arrangements: List<ArrangementEntity>, completions: List<NodeCompletionEntity> = emptyList()): List<HistorySuppressionMember> =
    HistoryMembershipIndex(nodes, arrangements, completions).matchingMembers(rule)

fun qualifiedLooseNames(arrangements: List<ArrangementEntity>, nodes: List<NodeEntity>, today: java.time.LocalDate): Set<String> {
    val ids = nodes.map { it.id }.toSet()
    val start = today.minusDays(99).toString()
    return arrangements.filter { (it.nodeId == null || (it.nodeId !in ids && it.sourcePath.isEmpty())) && it.record.isNotBlank() && it.date >= start && it.date <= today.toString() }
        .groupingBy { it.title.trim() }.eachCount().filterValues { it > 10 }.keys
}
