package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReminderAnchorSourceTest {
    private val anchor = LocalDate.of(2026, 10, 27)
    private val recurrence = RecurrenceEntity(
        id = "r", title = "任务", nodeId = null, kind = "INTERVAL",
        intervalCount = 3, createdAt = "2026-10-27T10:00:00",
        updatedAt = "2026-10-27T10:00:00", lastReminderAnchorDate = anchor.toString()
    )

    @Test
    fun scheduledSourceSurvivesMissingArrangementUntilNextCycle() {
        val scheduled = recurrence.copy(reminderAnchorSource = ReminderAnchorSource.SCHEDULED.name)
        val tomorrow = anchor.plusDays(1)
        assertTrue(scheduled.isScheduledForCurrentCycle(emptySet(), tomorrow))
        assertEquals("已安排，下次将在10月30日添加提醒", scheduled.reminderStatus(emptySet(), tomorrow, false))
        assertEquals(listOf(scheduled), visibleRecurrenceReminders(listOf(scheduled), emptySet(), emptySet(), tomorrow))
        assertFalse(scheduled.isScheduledForCurrentCycle(emptySet(), anchor.plusDays(3)))
        assertEquals("已添加提醒", scheduled.reminderStatus(emptySet(), anchor.plusDays(3), false))
    }

    @Test
    fun dismissedSourceOverridesOldArrangementsAndUnknownUsesLegacyBehavior() {
        val dismissed = recurrence.copy(reminderAnchorSource = ReminderAnchorSource.DISMISSED.name)
        assertFalse(dismissed.isScheduledForCurrentCycle(setOf("r"), anchor.plusDays(1)))
        assertEquals("提醒已被忽略，下次将在10月30日添加提醒", dismissed.reminderStatus(setOf("r"), anchor.plusDays(1), false))
        assertTrue(visibleRecurrenceReminders(listOf(dismissed), emptySet(), setOf("r"), anchor.plusDays(1)).isEmpty())
        assertEquals("提醒已被忽略", dismissed.copy(lastReminderAnchorDate = null).reminderStatus(emptySet(), anchor, false))
        assertTrue(recurrence.isScheduledForCurrentCycle(setOf("r"), anchor.plusDays(1)))
        assertFalse(recurrence.isScheduledForCurrentCycle(emptySet(), anchor.plusDays(1)))
        assertEquals("已暂停提醒", dismissed.copy(isPaused = true).reminderStatus(emptySet(), anchor, false))
        assertEquals("已暂停提醒（项目未在进行）", dismissed.reminderStatus(emptySet(), anchor, true))
    }
}
