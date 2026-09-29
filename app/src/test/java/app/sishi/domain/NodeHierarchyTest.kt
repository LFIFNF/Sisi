package app.sishi.domain

import app.sishi.data.db.NodeEntity
import org.junit.Assert.*
import org.junit.Test

class NodeHierarchyTest {
    private fun node(id: String, parent: String? = null, index: Int = 0) =
        NodeEntity(id, parent, id, 0, null, "2026-09-27", index)

    private val tree = listOf(node("a"), node("b", "a"), node("c", "b"), node("d"))

    @Test fun rejectsSelfChildAndDeepDescendant() {
        for (parent in listOf("a", "b", "c")) {
            assertFalse(canMoveNode(tree, "a", parent))
        }
    }

    @Test fun rejectsReorderingBesideDescendantWhenParentWouldBeSelfOrDescendant() {
        for (destination in tree.filter { it.id in listOf("b", "c") }) {
            // BEFORE 和 AFTER 都使用落点的 parentId。
            assertFalse(canMoveNode(tree, "a", destination.parentId))
        }
    }

    @Test fun allowsTopLevelSiblingAndUnrelatedParent() {
        assertTrue(canMoveNode(tree, "c", null))
        assertTrue(canMoveNode(tree, "c", "a"))
        assertTrue(canMoveNode(tree, "a", "d"))
        assertTrue(canMoveNode(tree, "b", "a"))
    }

    @Test fun includesCompletedDescendantsAndRejectsMissingTargets() {
        val completed = tree.map { it.copy(completedAt = "2026-09-27") }
        assertFalse(canMoveNode(completed, "a", "c"))
        assertFalse(canMoveNode(tree, "missing", null))
        assertFalse(canMoveNode(tree, "a", "missing"))
    }

    @Test fun rejectsMovingIntoAnExistingCycle() {
        val corrupt = listOf(node("a", "b"), node("b", "a"), node("c"))
        assertFalse(canMoveNode(corrupt, "c", "a"))
        assertTrue(canMoveNode(corrupt, "a", null))
    }

    @Test fun traversalTerminatesOnCycleWithoutIncludingSelfOrDuplicates() {
        val corrupt = listOf(node("a", "b"), node("b", "a"), node("c", "b"))
        assertEquals(listOf("b", "c"), descendantIds(corrupt, "a"))
        assertEquals(emptyList<String>(), descendantIds(listOf(node("a", "a")), "a"))
        assertEquals(setOf("a", "b", "c"),
            completeNodePlan(corrupt, emptyList(), "a", "2026-09-27").nodeIdsToComplete.toSet())
    }

    @Test fun traversalPreservesDepthFirstSiblingOrder() {
        val nodes = listOf(node("a"), node("b", "a", 2), node("c", "a", 1), node("d", "c"))
        assertEquals(listOf("c", "d", "b"), descendantIds(nodes, "a"))
    }

    @Test fun traversalHandlesDeepTreesWithoutRecursion() {
        val nodes = (0..10000).map { node("$it", if (it == 0) null else "${it - 1}") }
        assertEquals(10000, descendantIds(nodes, "0").size)
    }

    @Test fun repairBreaksEachCycleOncePreservingAllOtherFields() {
        val corrupt = listOf(node("a", "b"), node("b", "a"), node("c", "b"),
            node("self", "self"), node("normal"), node("done", "normal").copy(completedAt = "2026-09-27"))
        val repaired = repairNodeCycles(corrupt)
        assertEquals(corrupt.size, repaired.size)
        assertEquals(2, repaired.zip(corrupt).count { (a, b) -> a.parentId != b.parentId })
        repaired.zip(corrupt).forEach { (actual, original) ->
            assertEquals(original, actual.copy(parentId = original.parentId))
            assertTrue(canMoveNode(repaired, actual.id, actual.parentId))
        }
        assertEquals(setOf("a", "b", "c"),
            (listOf("a") + descendantIds(repaired, "a")).toSet())
        assertEquals(repaired, repairNodeCycles(repaired))
    }

    @Test fun validTreeIsUnchangedByRepair() {
        assertEquals(tree, repairNodeCycles(tree))
        assertEquals(emptyList<NodeEntity>(), repairNodeCycles(emptyList()))
    }
}
