package app.sishi.domain

import app.sishi.data.db.NodeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V0419ProjectStatusTest {
    private fun n(id: String, parent: String? = null, status: ProjectStatus = ProjectStatus.ACTIVE, sort: Int = 0) =
        NodeEntity(id, parent, id, 0, null, "2026-01-01T00:00:00", sort, status = status.name)

    @Test fun transitionsAndLabels() {
        assertEquals(
            listOf(ProjectStatus.PAUSED, ProjectStatus.NOT_STARTED, ProjectStatus.STAGE_ENDED),
            ProjectStatus.ACTIVE.manualTargets()
        )
        assertEquals(listOf(ProjectStatus.ACTIVE), ProjectStatus.PAUSED.manualTargets())
        assertEquals("恢复项目", ProjectStatus.ACTIVE.menuLabelFrom(ProjectStatus.PAUSED))
        assertEquals("开始项目", ProjectStatus.ACTIVE.menuLabelFrom(ProjectStatus.STAGE_ENDED))
    }

    @Test fun arrangementEffects() {
        assertEquals(ProjectStatus.ACTIVE, ProjectStatus.NOT_STARTED.afterArrangement())
        assertEquals(ProjectStatus.STAGE_ENDED, ProjectStatus.STAGE_ENDED.afterArrangement())
        assertFalse(ProjectStatus.PAUSED.isSelectableForArrangement())
        assertTrue(ProjectStatus.STAGE_ENDED.isSelectableForArrangement())
    }

    @Test fun childrenFollowRootForRecurrenceAndSelection() {
        val nodes = listOf(n("p", status = ProjectStatus.PAUSED), n("c", "p"), n("a"), n("s", status = ProjectStatus.STAGE_ENDED))
        assertEquals(setOf("p", "c", "s"), nodeIdsBlockingRecurrence(nodes))
        assertEquals(setOf("a", "s"), selectableNodesForArrangement(nodes).map { it.id }.toSet())
    }

    @Test fun trailingGroupOrdering() {
        val roots = listOf(
            n("x", status = ProjectStatus.PAUSED, sort = 0),
            n("y", sort = 2),
            n("z", status = ProjectStatus.NOT_STARTED, sort = 1),
            n("w", sort = 1)
        )
        assertEquals(listOf("w", "y", "x", "z"), topicDisplayOrder(roots).map { it.id })
    }

    @Test fun initialStatuses() {
        val nodes = listOf(n("a"), n("b"), n("b1", "b"), n("c"))
        val result = withInitialTopicStatuses(nodes, listOf("b1")).associate { it.id to it.status }
        assertEquals("NOT_STARTED", result["a"])
        assertEquals("ACTIVE", result["b"])
        assertEquals("ACTIVE", result["b1"])
    }
}
