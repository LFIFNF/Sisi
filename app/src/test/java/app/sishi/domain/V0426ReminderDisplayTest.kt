package app.sishi.domain

import app.sishi.data.backup.BackupCodec
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test

class V0426ReminderDisplayTest {
    private val stamp = "2026-11-01T11:00:00"
    private fun n(id: String, parent: String? = null, sort: Int = 0, priority: Boolean = false, done: Boolean = false) =
        NodeEntity(id, parent, id, 0, if (done) "2026-11-01" else null, stamp, sort, "ACTIVE", priority)
    private fun r(nodeId: String?) = RecurrenceEntity("r", "复习", nodeId, "WEEKLY", 1, "DAY", "1", "", "", stamp, stamp)

    @Test fun standaloneRecurrenceKeepsTitle() {
        val d = r(null).reminderDisplay(emptyList())
        assertEquals("复习", d.label); assertNull(d.pickNodeId); assertEquals("复习", d.pickTitle)
    }

    @Test fun topicWithoutParentShowsTitleOnly() {
        val nodes = listOf(n("root"))
        val d = r("root").reminderDisplay(nodes)
        assertEquals("root", d.label); assertEquals("root", d.pickNodeId)
    }

    @Test fun childOfTopicShowsChildDashTopic() {
        val nodes = listOf(n("root"), n("child", "root"))
        val d = r("child").reminderDisplay(nodes)
        assertEquals("child - root", d.label)
    }

    @Test fun deepNodeShowsParentAndTopic() {
        val nodes = listOf(n("root"), n("mid", "root"), n("leaf", "mid"))
        val d = r("leaf").reminderDisplay(nodes)
        assertEquals("leaf - mid ~ root", d.label)
    }

    @Test fun priorityDescendantReplacesLabelAndPick() {
        val nodes = listOf(n("root"), n("mid", "root"), n("leaf", "mid", priority = true))
        val d = r("mid").reminderDisplay(nodes)
        assertEquals("leaf - mid ~ root", d.label)
        assertEquals("leaf", d.pickNodeId)
        assertEquals("leaf", d.pickTitle)
    }

    @Test fun priorityChildOfTopicShowsChildDashTopic() {
        val nodes = listOf(n("root"), n("mid", "root"), n("leaf", "mid", priority = true))
        val d = r("root").reminderDisplay(nodes)
        // 优先子级 leaf 的父级是 mid（非主题）→ leaf - mid ~ root
        assertEquals("leaf - mid ~ root", d.label)
        assertEquals("leaf", d.pickNodeId)
    }

    @Test fun firstPriorityDescendantInListOrderWins() {
        val nodes = listOf(
            n("root"), n("a", "root", 0), n("a1", "a", 0, priority = true),
            n("b", "root", 1), n("b1", "b", 0, priority = true))
        val d = r("root").reminderDisplay(nodes)
        assertEquals("a1", d.pickNodeId)
    }

    @Test fun completedPriorityDescendantIsSkipped() {
        val nodes = listOf(n("root"), n("a", "root", 0, priority = true, done = true), n("b", "root", 1))
        val d = r("root").reminderDisplay(nodes)
        assertEquals("root", d.label); assertEquals("root", d.pickNodeId)
    }

    @Test fun priorityHighlightRoundTripsThroughBackup() {
        val s = DataSnapshot(nodes = emptyList(), arrangements = emptyList(), spends = emptyList(), names = emptyList(),
            settings = ModeSettings(priorityHighlight = "ORANGE"), revision = 0)
        val parsed = BackupCodec.parse(BackupCodec.payload(s))
        assertEquals("ORANGE", parsed.settings.priorityHighlight)
    }

    @Test fun legacyBackupDefaultsPriorityHighlightToOrange() {
        // v0.4.27 起默认深橙
        val s = DataSnapshot(nodes = emptyList(), arrangements = emptyList(), spends = emptyList(), names = emptyList(),
            settings = ModeSettings(priorityHighlight = "GREEN"), revision = 0)
        val payload = BackupCodec.payload(s)
        payload.getJSONObject("modeSettings").remove("priorityHighlight")
        assertEquals("ORANGE", BackupCodec.parse(payload).settings.priorityHighlight)
    }

    @Test fun invalidPriorityHighlightRejected() {
        val s = DataSnapshot(nodes = emptyList(), arrangements = emptyList(), spends = emptyList(), names = emptyList(),
            settings = ModeSettings(priorityHighlight = "PURPLE"), revision = 0)
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s) }
    }
}
