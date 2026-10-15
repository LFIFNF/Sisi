package app.sishi.domain

import app.sishi.data.db.NodeEntity
import app.sishi.data.db.ModeSettings
import app.sishi.data.session.DataSnapshot
import app.sishi.data.session.businessKey
import org.junit.Assert.*
import org.junit.Test

class V035PerfRulesTest {
    private fun node(id: String, parent: String? = null, collapsed: Int = 0, sort: Int = 0) =
        NodeEntity(id, parent, id, collapsed, null, "2026-01-01T00:00:00", sort)

    @Test
    fun `businessKey ignores collapsed and revision`() {
        val a = DataSnapshot(
            nodes = listOf(node("n1", collapsed = 0)),
            arrangements = emptyList(),
            spends = emptyList(),
            names = emptyList(),
            settings = ModeSettings(),
            revision = 1
        )
        val b = a.copy(
            nodes = listOf(node("n1", collapsed = 1)),
            revision = 99
        )
        assertEquals(a.businessKey(), b.businessKey())
    }

    @Test
    fun `businessKey detects name change`() {
        val a = DataSnapshot(
            nodes = listOf(node("n1")),
            arrangements = emptyList(),
            spends = emptyList(),
            names = emptyList(),
            settings = ModeSettings(),
            revision = 1
        )
        val b = a.copy(nodes = listOf(node("n1").copy(name = "改名")))
        assertNotEquals(a.businessKey(), b.businessKey())
    }

    @Test
    fun `cancelNodeComplete still only targets one node (product design)`() {
        val plan = cancelNodeCompletePlan(
            arrangements = emptyList(),
            nodeId = "n1"
        )
        assertEquals(listOf("n1"), plan.nodeIdsToUncomplete)
    }
}
