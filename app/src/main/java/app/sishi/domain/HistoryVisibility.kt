package app.sishi.domain

import app.sishi.data.db.*

// Length prefixes make arbitrary Unicode names and separators unambiguous.
fun historyKey(vararg parts: String): String = parts.joinToString("") { "${it.length}:$it" }

fun matchingMembers(rule: HistorySuppression, nodes: List<NodeEntity>, arrangements: List<ArrangementEntity>, completions: List<NodeCompletionEntity> = emptyList()): List<HistorySuppressionMember> {
    val nodeIds = nodes.map { it.id }.toSet()
    val covered = mutableSetOf<String>()
    if (rule.scopeType == "PROJECT") {
        val children = nodes.groupBy { it.parentId }
        val pending = java.util.ArrayDeque<String>()
        pending.add(rule.scopeValue)
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (covered.add(id)) children[id].orEmpty().forEach { pending.add(it.id) }
        }
    }
    val rows = arrangements.filter { a ->
        if (rule.scopeType == "PROJECT") a.nodeId in covered || decodeSource(a.sourcePath).any { it.id in covered }
        else (a.nodeId == null || (a.nodeId !in nodeIds && a.sourcePath.isEmpty())) && a.title.trim() == rule.scopeValue
    }
    return covered.map { HistorySuppressionMember(rule.scopeKey, "NODE", it) } +
        rows.map { HistorySuppressionMember(rule.scopeKey, "ARRANGEMENT", it.id) } +
        completions.filter { rule.scopeType == "PROJECT" && (it.nodeId in covered || decodeSource(it.sourcePath).any { p -> p.id in covered }) }
            .map { HistorySuppressionMember(rule.scopeKey, "COMPLETION", it.id) }
}

fun qualifiedLooseNames(arrangements: List<ArrangementEntity>, nodes: List<NodeEntity>, today: java.time.LocalDate): Set<String> {
    val ids = nodes.map { it.id }.toSet()
    val start = today.minusDays(99).toString()
    return arrangements.filter { (it.nodeId == null || (it.nodeId !in ids && it.sourcePath.isEmpty())) && it.record.isNotBlank() && it.date >= start && it.date <= today.toString() }
        .groupingBy { it.title.trim() }.eachCount().filterValues { it > 10 }.keys
}
