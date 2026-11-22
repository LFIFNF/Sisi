package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class V0432ReminderStateTest {
    private val today = LocalDate.parse("2026-11-22")
    private val rule = RecurrenceEntity(
        "r", "任务", "n", "INTERVAL", 1, "DAY", "", "", "",
        "2026-11-21T10:00:00", "2026-11-21T10:00:00"
    )

    @Test fun reconcilesIgnoreTransitions() {
        val ignored = rule.ignoreReminder(today)
        val tomorrow = today.plusDays(1)
        val ignoredAgain = ignored.ignoreReminder(tomorrow)
        val legacy = ignored.copy(reminderIgnoreSnapshot = null)
        val legacyUndo = legacy.cancelIgnoredReminder(today)
        data class Case(
            val description: String, val before: RecurrenceEntity?, val after: RecurrenceEntity,
            val changed: Boolean = false, val conflict: Boolean = false
        )
        val cases = listOf(
            Case("首次忽略", rule, ignored),
            Case("首次忽略同时更改关联", rule, ignored, changed = true, conflict = true),
            Case("同日撤销", ignored, rule),
            Case("跨逻辑日重新忽略", ignored, ignoredAgain),
            Case("同日替换原快照", ignored, ignored.ignoreReminder(today), conflict = true),
            Case("重新插入已有忽略快照", null, ignored, conflict = true),
            Case("旧数据回退", legacy, legacyUndo),
            Case("旧数据关联已变化", legacy, legacy, changed = true, conflict = true),
            Case("忽略后编辑规则", ignored, ignored.copy(intervalCount = 2), conflict = true)
        )
        cases.forEach { case ->
            val result = reconcileIgnoreTransition(case.before, case.after) { case.changed }
            if (case.conflict) {
                val snapshot = IgnoreReminderSnapshot.decode(requireNotNull(result.reminderIgnoreSnapshot))
                assertTrue(case.description, snapshot.conflict)
                assertEquals(case.description, case.after.copy(reminderIgnoreSnapshot = null),
                    result.copy(reminderIgnoreSnapshot = null))
            } else {
                assertEquals(case.description, case.after, result)
            }
        }
        val legacyConflict = reconcileIgnoreTransition(legacy, legacy) { true }
        assertTrue(IgnoreReminderSnapshot.decode(requireNotNull(legacyConflict.reminderIgnoreSnapshot)).legacy)
        listOf(ignored to rule, legacy to legacyUndo).forEach { (before, after) ->
            val failure = assertThrows(IllegalStateException::class.java) {
                reconcileIgnoreTransition(before, after) { true }
            }
            assertEquals("重复提醒已有后续修改，无法撤销忽略", failure.message)
        }
    }

    @Test fun usesLogicalDayAndPreservesPausedAndScheduledToggleRules() {
        val now = ZonedDateTime.parse("2026-11-23T02:00:00+08:00")
        val scheduled = rule.copy(lastReminderAnchorDate = today.toString(), reminderAnchorSource = "SCHEDULED")
        val ignored = scheduled.toggleReminderIgnore(today, setOf(rule.id), emptySet())
        assertEquals(scheduled, ignored.toggleReminderIgnore(logicalToday(now, true), emptySet(), emptySet()))
        val next = ignored.toggleReminderIgnore(logicalToday(now, false), emptySet(), emptySet())
        assertEquals("2026-11-23", next.lastReminderAnchorDate)
        assertEquals(ignored, next.cancelIgnoredReminder(today.plusDays(1)).copy(
            reminderIgnoreSnapshot = ignored.reminderIgnoreSnapshot
        ))
        for ((row, blocked) in listOf(ignored.copy(isPaused = true) to emptySet(), ignored to setOf("n"))) {
            val failure = assertThrows(IllegalStateException::class.java) {
                row.toggleReminderIgnore(today, emptySet(), blocked)
            }
            assertEquals("重复提醒已暂停，无法撤销忽略", failure.message)
        }
    }
}
