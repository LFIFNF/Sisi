package app.sishi.data.repo

import androidx.room.withTransaction
import app.sishi.data.db.*
import app.sishi.domain.*

/** Business writes run inside the repository's session transaction. */
internal class ProjectWrites(private val dao: SishiDao, private val db: SishiDatabase, private val recurrenceWrites: RecurrenceWrites) {
    suspend fun addNode(node: NodeEntity): Unit {
        dao.insertNode(node)
    }

    suspend fun addNodeAsFirstChild(node: NodeEntity): Unit {
        db.withTransaction {
            val siblings = dao.allNodes().filter { it.parentId == node.parentId }
            if (siblings.isNotEmpty()) {
                dao.updateNodes(siblings.map { it.copy(sortIndex = it.sortIndex + 1) })
            }
            dao.insertNode(node)
        }
    }

    suspend fun updateNode(node: NodeEntity, baseline: NodeEntity): Boolean {
        val updated = db.withTransaction {
                val current = dao.nodeById(node.id) ?: return@withTransaction false
                check(current == baseline) { "项目已改变，请重新打开" }
                if (!canMoveNode(dao.allNodes(), node.id, node.parentId)) return@withTransaction false
                dao.updateNode(node)
                if (node.completedAt == null) {
                    val arrangements = dao.allArrangements()
                        .filter { it.nodeId == node.id && it.completedAt == null && it.title != node.name }
                        .map { it.copy(title = node.name) }
                    if (arrangements.isNotEmpty()) dao.updateArrangements(arrangements)
                }
                true
            }
        return updated
    }

    suspend fun updateNodeCollapsed(nodeId: String, collapsed: Int): Boolean {
        require(collapsed in 0..1) { "折叠状态无效" }
        return dao.updateNodeCollapsed(nodeId, collapsed) > 0
    }

    suspend fun setNodePriority(nodeId: String, priority: Boolean): Boolean {
        return dao.updateNodePriority(nodeId, priority) > 0
    }

    suspend fun reorderNode(targetId: String, newParentId: String?, beforeId: String?): Boolean {
        val moved = db.withTransaction {
            val all = dao.allNodes()
            val target = all.firstOrNull { it.id == targetId } ?: return@withTransaction false
            // 防环：不能作为自己/子孙的子级
            if (!canMoveNode(all, targetId, newParentId)) return@withTransaction false
            val siblings = all
                .filter { it.parentId == newParentId && it.id != targetId }
                .sortedBy { it.sortIndex }
            // 插入：beforeId 在兄弟中则插到其前，否则末尾
            val insertPos = beforeId?.let { id -> siblings.indexOfFirst { it.id == id } } ?: siblings.size
            val ordered = siblings.toMutableList()
            ordered.add(insertPos.coerceIn(0, ordered.size), target.copy(parentId = newParentId))
            // 重新赋 sortIndex
            dao.updateNodes(ordered.mapIndexed { idx, n -> n.copy(sortIndex = idx) })
            recurrenceWrites.restartNewlyAvailableRecurrences(all, dao.allNodes())
            true
        }
        return moved
    }

    suspend fun setTopicStatus(nodeId: String, status: app.sishi.domain.ProjectStatus): Boolean {
        val node = dao.nodeById(nodeId) ?: return false
        if (node.parentId != null || node.completedAt != null) return false
        if (node.status == status.name) return false
        val before = dao.allNodes()
        dao.updateNode(node.copy(status = status.name))
        recurrenceWrites.restartNewlyAvailableRecurrences(before, dao.allNodes())
        return true
    }

    suspend fun activateTopicForArrangement(nodeId: String): Unit {
        val nodes = dao.allNodes()
        val root = app.sishi.domain.rootOf(nodes, nodeId) ?: return
        if (root.completedAt != null) return
        val next = root.projectStatus().afterArrangement()
        if (next != root.projectStatus()) {
            dao.updateNode(root.copy(status = next.name))
            recurrenceWrites.restartNewlyAvailableRecurrences(nodes, dao.allNodes())
        }
    }
}
