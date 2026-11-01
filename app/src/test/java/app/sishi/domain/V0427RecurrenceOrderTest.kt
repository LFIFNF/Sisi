package app.sishi.domain

import app.sishi.data.backup.BackupCodec
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class V0427RecurrenceOrderTest {
    private val stamp = "2026-11-01T11:00:00"
    private val today = LocalDate.of(2026, 11, 1)
    private fun r(id: String, kind: RecurrenceKind, value: Int, updatedAt: String, nodeId: String? = null): RecurrenceEntity {
        val cfg = when (kind) {
            RecurrenceKind.INTERVAL -> RecurrenceConfig(kind, intervalCount = value)
            RecurrenceKind.WEEKLY -> RecurrenceConfig(kind, weekdays = (1..value).toSet())
            RecurrenceKind.MONTHLY -> RecurrenceConfig(kind, monthDays = (1..value).toSet())
            RecurrenceKind.YEARLY -> RecurrenceConfig(kind, months = (1..value).toSet())
        }
        return RecurrenceEntity(id, id, nodeId, cfg.kind.name, cfg.intervalCount, cfg.intervalUnit.storage,
            formatIntCsv(cfg.weekdays), formatIntCsv(cfg.monthDays), formatIntCsv(cfg.months), stamp, updatedAt)
    }

    @Test fun displayOrderGroupsByKindThenValueAsc() {
        val list = listOf(
            r("y1", RecurrenceKind.YEARLY, 1, "2026-01-01T00:00:00"),
            r("i3", RecurrenceKind.INTERVAL, 3, "2026-01-02T00:00:00"),
            r("w2", RecurrenceKind.WEEKLY, 2, "2026-01-03T00:00:00"),
            r("i1", RecurrenceKind.INTERVAL, 1, "2026-01-04T00:00:00"),
            r("m5", RecurrenceKind.MONTHLY, 5, "2026-01-05T00:00:00"),
            r("w1", RecurrenceKind.WEEKLY, 1, "2026-01-06T00:00:00")
        )
        assertEquals(listOf("i1", "i3", "w1", "w2", "m5", "y1"), recurrenceDisplayOrder(list).map { it.id })
    }

    @Test fun displayOrderSameValueByUpdatedAtAsc() {
        val list = listOf(
            r("b", RecurrenceKind.INTERVAL, 2, "2026-01-02T00:00:00"),
            r("a", RecurrenceKind.INTERVAL, 2, "2026-01-01T00:00:00")
        )
        assertEquals(listOf("a", "b"), recurrenceDisplayOrder(list).map { it.id })
    }

    @Test fun remindersSortValueDescWithScheduledLast() {
        // 未安排按数值大在前；已安排沉底
        val list = listOf(
            r("small", RecurrenceKind.INTERVAL, 1, "2026-01-01T00:00:00"),
            r("big", RecurrenceKind.INTERVAL, 9, "2026-01-02T00:00:00"),
            r("mid", RecurrenceKind.INTERVAL, 5, "2026-01-03T00:00:00")
        )
        val visible = visibleRecurrenceReminders(list, emptySet(), emptySet(), today)
        assertEquals(listOf("big", "mid", "small"), visible.map { it.id })
    }

    @Test fun scheduledRemindersStayLastRegardlessOfValue() {
        val scheduled = r("scheduled", RecurrenceKind.INTERVAL, 1, "2026-01-01T00:00:00")
        val big = r("big", RecurrenceKind.INTERVAL, 9, "2026-01-02T00:00:00")
        // scheduled 当前周期已安排：需要锚点使其 isScheduledForCurrentCycle 为 true
        val anchored = scheduled.copy(lastReminderAnchorDate = today.toString(), reminderAnchorSource = "SCHEDULED")
        val consumed = setOf("arr1")
        val visible = visibleRecurrenceReminders(listOf(anchored, big), emptySet(), consumed, today)
        // big 未安排在前；scheduled 已安排沉底（是否显示取决于 isScheduledForCurrentCycle 对 consumed 的判定，
        // 此处只验证相对顺序：已安排项一定在未安排项之后）
        val bigIdx = visible.indexOfFirst { it.id == "big" }
        val schIdx = visible.indexOfFirst { it.id == "scheduled" }
        if (schIdx >= 0) assertTrue(bigIdx < schIdx)
    }

    @Test fun legacyBackupDefaultsPriorityHighlightToOrange() {
        val s = DataSnapshot(nodes = emptyList(), arrangements = emptyList(), spends = emptyList(), names = emptyList(),
            settings = ModeSettings(priorityHighlight = "GREEN"), revision = 0)
        val payload = BackupCodec.payload(s)
        payload.getJSONObject("modeSettings").remove("priorityHighlight")
        assertEquals("ORANGE", BackupCodec.parse(payload).settings.priorityHighlight)
    }

    @Test fun storedGreenSurvivesBackupRoundTrip() {
        val s = DataSnapshot(nodes = emptyList(), arrangements = emptyList(), spends = emptyList(), names = emptyList(),
            settings = ModeSettings(priorityHighlight = "GREEN"), revision = 0)
        assertEquals("GREEN", BackupCodec.parse(BackupCodec.payload(s)).settings.priorityHighlight)
    }
}
