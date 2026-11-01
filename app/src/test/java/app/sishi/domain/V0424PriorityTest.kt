package app.sishi.domain

import app.sishi.data.backup.BackupCodec
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.NodeEntity
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test

class V0424PriorityTest {
    private val stamp = "2026-11-01T09:00:00"
    private fun n(id: String, parent: String? = null, priority: Boolean = false) =
        NodeEntity(id, parent, id, 0, null, stamp, 0, "ACTIVE", priority)

    @Test fun priorityAncestorsCoverMiddleLayersButNotRoot() {
        val nodes = listOf(
            n("root"),
            n("mid", "root"),
            n("leaf", "mid", priority = true)
        )
        assertEquals(setOf("mid"), priorityAncestorIds(nodes))
    }

    @Test fun priorityRootHasNoAncestorsAndDirectChildDoesNotHighlightRoot() {
        val nodes = listOf(
            n("root"),
            n("leaf", "root", priority = true)
        )
        assertTrue(priorityAncestorIds(nodes).isEmpty())
    }

    @Test fun multiplePriorityNodesUnionAncestors() {
        val nodes = listOf(
            n("rootA"), n("childA", "rootA", priority = true),
            n("rootB"), n("midB", "rootB"), n("leafB", "midB", priority = true)
        )
        assertEquals(setOf("midB"), priorityAncestorIds(nodes))
    }

    private fun snapshot(nodes: List<NodeEntity>) = DataSnapshot(
        nodes = nodes, arrangements = emptyList(), spends = emptyList(), names = emptyList(),
        settings = ModeSettings(), revision = 0)

    @Test fun priorityFlagRoundTripsThroughBackup() {
        val nodes = listOf(n("root"), n("leaf", "root", priority = true))
        val payload = BackupCodec.payload(snapshot(nodes))
        val parsed = BackupCodec.parse(payload)
        assertEquals(nodes, parsed.nodes)
    }

    @Test fun legacyBackupWithoutPriorityDefaultsToFalse() {
        val nodes = listOf(n("root"), n("leaf", "root", priority = true))
        val payload = BackupCodec.payload(snapshot(nodes))
        payload.getJSONArray("nodes").let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).remove("isPriority")
        }
        val parsed = BackupCodec.parse(payload)
        assertEquals(2, parsed.nodes.size)
        assertTrue(parsed.nodes.none { it.isPriority })
    }
}
