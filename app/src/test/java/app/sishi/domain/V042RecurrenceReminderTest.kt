package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test

class V042RecurrenceReminderTest {
    private fun r(id: String, updatedAt: String = id) = RecurrenceEntity(
        id = id, title = id, nodeId = null, kind = "INTERVAL",
        intervalCount = 1, intervalUnit = "DAY",
        weekdays = "", monthDays = "", months = "",
        createdAt = updatedAt, updatedAt = updatedAt
    )

    @Test
    fun multipleReminders_hideDismissedAndConsumed() {
        val all = listOf(r("a"), r("b"), r("c"))
        val visible = visibleRecurrenceReminders(
            all,
            dismissedIds = setOf("b"),
            consumedByArrangementIds = setOf("c")
        )
        assertEquals(listOf("a"), visible.map { it.id })
    }

    @Test
    fun deletingArrangementRestoresReminder() {
        val all = listOf(r("x"), r("y"))
        val afterSchedule = visibleRecurrenceReminders(all, emptySet(), setOf("x"))
        assertEquals(listOf("y"), afterSchedule.map { it.id })
        val afterDelete = visibleRecurrenceReminders(all, emptySet(), emptySet())
        assertEquals(listOf("x", "y"), afterDelete.map { it.id })
    }
}
