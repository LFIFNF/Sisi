package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReminderWaitingTest {
    private val first = LocalDate.of(2026, 10, 26)
    private val weekly = RecurrenceEntity(
        id = "r", title = "任务", nodeId = null, kind = "WEEKLY", weekdays = "1",
        createdAt = "2026-10-26T10:00:00", updatedAt = "2026-10-26T10:00:00",
        reminderWaitingSince = first.toString()
    )

    @Test fun accumulatedDaysDoNotResetOnSubsequentWeeklyDates() {
        assertEquals("任务", weekly.reminderLabel(emptySet(), first))
        assertEquals("任务（已过1天）", weekly.reminderLabel(emptySet(), first.plusDays(1)))
        assertEquals("任务（已过7天）", weekly.reminderLabel(emptySet(), first.plusDays(7)))
        assertEquals("任务（已过14天）", weekly.reminderLabel(emptySet(), first.plusDays(14)))
    }

    @Test fun nextCycleStartsAtDueDateAndScheduledLabelTakesPriority() {
        val scheduled = weekly.copy(lastReminderAnchorDate = first.toString(), reminderWaitingSince = null,
            reminderAnchorSource = ReminderAnchorSource.SCHEDULED.name)
        assertEquals("任务（已安排）", scheduled.reminderLabel(setOf("r"), first.plusDays(1)))
        assertEquals("任务", scheduled.reminderLabel(setOf("r"), first.plusDays(7)))
        assertEquals("任务（已过1天）", scheduled.reminderLabel(setOf("r"), first.plusDays(8)))
    }

    @Test fun unknownAndPendingNeverInventDays() {
        assertEquals("任务", weekly.copy(reminderWaitingSince = null).reminderLabel(emptySet(), first.plusDays(10)))
        assertEquals("任务", weekly.copy(reminderWaitingUnknown = true).reminderLabel(emptySet(), first.plusDays(10)))
        assertEquals("任务", weekly.copy(reminderResetPending = true).reminderLabel(emptySet(), first.plusDays(10)))
    }

    @Test fun leapAndMonthBoundariesUseDateDifference() {
        val r = weekly.copy(reminderWaitingSince = "2024-02-28")
        assertEquals("任务（已过2天）", r.reminderLabel(emptySet(), LocalDate.of(2024, 3, 1)))
    }

    @Test fun preservedWaitingDateRemainsVisibleAfterRuleChanges() {
        val changed = weekly.copy(kind = "INTERVAL", intervalCount = 99,
            lastReminderAnchorDate = first.toString(), reminderAnchorSource = "SCHEDULED")
        val now = first.plusDays(10)
        assertFalse(changed.isScheduledForCurrentCycle(setOf("r"), now))
        assertEquals("任务（已过10天）", changed.reminderLabel(setOf("r"), now))
        assertEquals(listOf(changed), visibleRecurrenceReminders(listOf(changed), emptySet(), setOf("r"), now))
    }

    @Test fun monthlyAndYearlyDueDatesContinueCountingAcrossMatches() {
        val monthly = weekly.copy(kind = "MONTHLY", weekdays = "", monthDays = "1,15", reminderWaitingSince = null,
            lastReminderAnchorDate = "2026-01-15", reminderAnchorSource = "SCHEDULED")
        assertEquals("任务（已过42天）", monthly.reminderLabel(setOf("r"), LocalDate.of(2026, 3, 15)))
        val yearly = weekly.copy(kind = "YEARLY", weekdays = "", months = "2", reminderWaitingSince = null,
            lastReminderAnchorDate = "2024-01-29", reminderAnchorSource = "SCHEDULED")
        assertEquals("任务（已过365天）", yearly.reminderLabel(setOf("r"), LocalDate.of(2025, 2, 28)))
    }
}
