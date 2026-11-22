package app.sishi.domain

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import org.json.JSONArray
import org.json.JSONObject

data class SourcePart(val id: String, val name: String)

fun sourceChain(nodes: List<NodeEntity>, nodeId: String?): List<SourcePart> {
    return sourceChain(nodes.associateBy { it.id }, nodeId)
}

fun sourceChain(nodesById: Map<String, NodeEntity>, nodeId: String?): List<SourcePart> {
    val path = mutableListOf<SourcePart>(); val seen = mutableSetOf<String>(); var id = nodeId
    while (id != null && seen.add(id)) {
        val n = nodesById[id] ?: return emptyList() // A partial ancestor chain is not a complete source.
        path += SourcePart(n.id, n.name); id = n.parentId
    }
    return if (id == null) path.reversed() else emptyList()
}

fun encodeSource(path: List<SourcePart>): String = if (path.isEmpty()) "" else
    JSONArray().apply { path.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } }.toString()

fun decodeSource(value: String): List<SourcePart> {
    if (value.isEmpty()) return emptyList()
    val rows = JSONArray(value)
    require(rows.length() in 1..200000) { "来源快照无效" }
    val path = (0 until rows.length()).map {
        val row = rows.getJSONObject(it)
        require(row.get("id") is String && row.get("name") is String) { "来源快照字段无效" }
        SourcePart(row.getString("id"), row.getString("name"))
    }
    require(path.all { it.id.isNotBlank() && it.name.isNotBlank() } && path.map { it.id }.distinct().size == path.size) { "来源快照无效" }
    return path
}

fun ArrangementEntity.hasHistory(): Boolean = record.isNotBlank() || completedAt != null || score != null
fun sourceLabel(path: String, nodeId: String?, title: String? = null): String {
    if (nodeId == null) return "非项目"
    val chain = decodeSource(path)
    if (chain.isEmpty()) return "来源信息缺失"
    val display = if (chain.size > 1 && chain.last().name == title) chain.dropLast(1) else chain
    return display.joinToString(" / ") { it.name }
}

fun todaySourceLabel(a: ArrangementEntity, nodes: List<NodeEntity>): String {
    val current = sourceChain(nodes, a.nodeId)
    return (current.ifEmpty { decodeSource(a.sourcePath) }).takeIf { it.isNotEmpty() }
        ?.reversed()?.joinToString(" - ") { it.name } ?: a.title
}

/** Idempotent backfill, also used for legacy restores and in-memory projection fixtures. */
fun withSourceSnapshots(s: DataSnapshot): DataSnapshot {
    val nodesById = s.nodes.associateBy { it.id }
    val arrangements = withArrangementSources(s.arrangements, nodesById)
    return s.copy(arrangements = arrangements, completions = withCompletionEvents(s.completions, nodesById))
}

internal fun withArrangementSources(
    arrangements: List<ArrangementEntity>, nodesById: Map<String, NodeEntity>
): List<ArrangementEntity> = arrangements.map { a ->
    val path = if (a.nodeId == null) "" else if (a.sourcePath.isEmpty() || !a.hasHistory())
        encodeSource(sourceChain(nodesById, a.nodeId)).ifEmpty { a.sourcePath } else a.sourcePath
    if (path == a.sourcePath) a else a.copy(sourcePath = path)
}

internal fun withCompletionEvents(
    completions: List<NodeCompletionEntity>, nodesById: Map<String, NodeEntity>
): List<NodeCompletionEntity> {
    val events = completions.associateBy { it.id }.toMutableMap()
    // An active node owns its current completion; deleted nodes retain their event.
    events.replaceAll { _, e ->
        val n = nodesById[e.nodeId]
        if (n != null && e.completedAt != null && n.completedAt != e.date) e.copy(completedAt = null) else e
    }
    nodesById.values.filter { it.completedAt != null }.forEach { n ->
        val date = n.completedAt!!
        val id = historyKey("completion", n.id, date)
        if (events[id] == null) events[id] = NodeCompletionEntity(id, n.id, n.name, date, date,
            n.createdAt, encodeSource(sourceChain(nodesById, n.id)))
        // Do not reactivate a deliberately cancelled event while its node was unchanged.
    }
    return events.values.sortedWith(compareBy<NodeCompletionEntity> { it.date }.thenBy { it.id })
}

/** Positive choices are UI policy; legacy scores remain valid data. */
val selectablePositiveScores = (1..5).toList()
