package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class V042RecurrenceReminderTest {
    private val today = LocalDate.of(2026, 10, 22)

    private fun r(id: String, updatedAt: String = id, kind: String = "WEEKLY") = RecurrenceEntity(
        id = id, title = id, nodeId = null, kind = kind,
        intervalCount = 1, intervalUnit = "DAY",
        weekdays = "1", monthDays = "", months = "",
        createdAt = updatedAt, updatedAt = updatedAt
    )

    @Test
    fun multipleReminders_hideDismissedAndMoveConsumedToEnd() {
        val all = listOf(r("a"), r("b"), r("c"))
        val visible = visibleRecurrenceReminders(
            all,
            dismissedIds = setOf("b"),
            consumedByArrangementIds = setOf("c"),
            today = today
        )
        assertEquals(listOf("a", "c"), visible.map { it.id })
    }

    @Test
    fun deletingArrangementRestoresReminder() {
        val all = listOf(r("x"), r("y"))
        val afterSchedule = visibleRecurrenceReminders(all, emptySet(), setOf("x"), today)
        assertEquals(listOf("y", "x"), afterSchedule.map { it.id })
        val afterDelete = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(listOf("x", "y"), afterDelete.map { it.id })
    }

    @Test
    fun pausedRecurrenceIsExcludedUntilResumed() {
        val paused = r("paused").copy(isPaused = true)
        assertTrue(visibleRecurrenceReminders(listOf(paused), emptySet(), emptySet(), today).isEmpty())
        assertEquals(
            listOf("paused"),
            visibleRecurrenceReminders(listOf(paused.copy(isPaused = false)), emptySet(), emptySet(), today).map { it.id }
        )
    }

    @Test
    fun scheduledIntervalMovesToEndAndReturnsWhenNextCycleIsDue() {
        val scheduled = RecurrenceEntity(
            id = "scheduled", title = "scheduled", nodeId = null, kind = "INTERVAL",
            intervalCount = 3, intervalUnit = "DAY", weekdays = "", monthDays = "", months = "",
            createdAt = "a", updatedAt = "a", lastReminderAnchorDate = "2026-10-21"
        )
        val other = r("other", updatedAt = "b")
        val beforeDue = visibleRecurrenceReminders(
            listOf(scheduled, other), emptySet(), setOf("scheduled"), LocalDate.of(2026, 10, 22)
        )
        assertEquals(listOf("other", "scheduled"), beforeDue.map { it.id })
        assertTrue(beforeDue.last().isScheduledForCurrentCycle(setOf("scheduled"), LocalDate.of(2026, 10, 22)))

        val due = visibleRecurrenceReminders(
            listOf(scheduled, other), emptySet(), setOf("scheduled"), LocalDate.of(2026, 10, 24)
        )
        assertEquals(listOf("scheduled", "other"), due.map { it.id })
        assertFalse(due.first().isScheduledForCurrentCycle(setOf("scheduled"), LocalDate.of(2026, 10, 24)))
    }

    @Test
    fun calculatesNextWeeklyMonthlyAndYearlyDates() {
        assertEquals(
            LocalDate.of(2026, 10, 26),
            nextRecurrenceDate(RecurrenceConfig(RecurrenceKind.WEEKLY, weekdays = setOf(1)), today)
        )
        assertEquals(
            LocalDate.of(2026, 10, 25),
            nextRecurrenceDate(RecurrenceConfig(RecurrenceKind.MONTHLY, monthDays = setOf(25)), today)
        )
        assertEquals(
            LocalDate.of(2027, 1, 22),
            nextRecurrenceDate(RecurrenceConfig(RecurrenceKind.YEARLY, months = setOf(1)), today)
        )
    }
}
