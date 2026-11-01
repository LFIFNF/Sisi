package app.sishi.domain

import app.sishi.data.db.NodeEntity

internal class NodeIndex(val nodes: List<NodeEntity>) {
    val byId = nodes.associateBy { it.id }
    val childrenByParent by lazy { nodes.groupBy { it.parentId } }

    fun rootOf(nodeId: String): NodeEntity? {
        var current = byId[nodeId] ?: return null
        val seen = mutableSetOf(current.id)
        while (true) {
            val parent = current.parentId?.let { byId[it] } ?: return current
            if (!seen.add(parent.id)) return current
            current = parent
        }
    }
}
