package app.sishi.domain

import app.sishi.data.db.NodeEntity
import org.junit.Assert.*
import org.junit.Test

class V0425PrioritySuccessionTest {
    private val stamp = "2026-11-01T10:00:00"
    private fun n(id: String, parent: String? = null, sort: Int = 0, done: Boolean = false, priority: Boolean = false) =
        NodeEntity(id, parent, id, 0, if (done) "2026-11-01" else null, stamp, sort, "ACTIVE", priority)

    /** 深层树：root → a（a1、a2）、b（b1）；另一主题 other → o1。 */
    private fun tree() = listOf(
        n("root", null, 0),
        n("a", "root", 0), n("a1", "a", 0), n("a2", "a", 1),
        n("b", "root", 1), n("b1", "b", 0),
        n("other", null, 1), n("o1", "other", 0)
    )

    @Test fun siblingAfterTakesNextOpenSibling() {
        val nodes = tree().map { if (it.id == "a1") it.copy(completedAt = "2026-11-01") else it }
        assertEquals("a2", prioritySuccessor(nodes, "a1"))
    }

    @Test fun siblingFallsBackToPreviousWhenNoLaterOpen() {
        val nodes = tree().map { if (it.id == "a2") it.copy(completedAt = "2026-11-01") else it }
        assertEquals("a1", prioritySuccessor(nodes, "a2"))
    }

    @Test fun skipsCompletedSiblings() {
        val nodes = tree().map {
            when (it.id) {
                "a1" -> it.copy(completedAt = "2026-11-01")
                "a2" -> it.copy(completedAt = "2026-10-31")
                else -> it
            }
        }
        // a1 完成：同级 a2 已完成 → 父级 a 的下一个兄弟 b 的最内层 b1
        assertEquals("b1", prioritySuccessor(nodes, "a1"))
    }

    @Test fun nextParentBranchTakesInnermostLeaf() {
        // a 整树完成（a 是唯一子级时由 b 分支接续）
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0, done = true), n("a1", "a", 0, done = true),
            n("b", "root", 1), n("b1", "b", 0), n("b2", "b", 1), n("b2x", "b2", 0)
        )
        // 完成 a1（a 已无其他未完成子级，a 本身已完成）→ 父级 a 的下一个兄弟 b → 最内层 b2x
        assertEquals("b2x", prioritySuccessor(nodes, "a1"))
    }

    @Test fun nextParentBranchReturnsSiblingItselfWhenLeafless() {
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0), n("a1", "a", 0, done = true),
            n("b", "root", 1)
        )
        assertEquals("b", prioritySuccessor(nodes, "a1"))
    }

    @Test fun climbsToGrandparentNextSibling() {
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0), n("a1", "a", 0, done = true),
            n("b", "root", 1), n("b1", "b", 0)
        )
        // a1 完成：同级无 → 父级 a 无下一个兄弟 → 祖父级 root 是顶层，停止于 b？a 的下一个兄弟是 b
        assertEquals("b1", prioritySuccessor(nodes, "a1"))
    }

    @Test fun previousParentWhenNoNextBranch() {
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0), n("a1", "a", 0, done = true)
        )
        // a1 完成：无同级、父级 a 无下一个兄弟且 a 未完成 → 接续到 a
        assertEquals("a", prioritySuccessor(nodes, "a1"))
    }

    @Test fun rootIsNeverCandidate() {
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0, done = true)
        )
        // 主题内只剩顶层主题未完成 → 不接续
        assertNull(prioritySuccessor(nodes, "a"))
    }

    @Test fun neverCrossesTopic() {
        val nodes = listOf(
            n("root", null, 0), n("a", "root", 0, done = true),
            n("other", null, 1), n("o1", "other", 0)
        )
        assertNull(prioritySuccessor(nodes, "a"))
    }

    @Test fun completedDescendantsAreNotCandidates() {
        val nodes = listOf(
            n("root", null, 0),
            n("a", "root", 0, done = true), n("a1", "a", 0, done = true),
            n("b", "root", 1)
        )
        // a 整树完成 → 接续到 b（a1 已完成不可选）
        assertEquals("b", prioritySuccessor(nodes, "a"))
    }
}
