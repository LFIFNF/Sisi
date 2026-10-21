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
    fun multipleReminders_hideDismissedAndConsumed() {
        val all = listOf(r("a"), r("b"), r("c"))
        val visible = visibleRecurrenceReminders(
            all,
            dismissedIds = setOf("b"),
            consumedByArrangementIds = setOf("c"),
            today = today
        )
        assertEquals(listOf("a"), visible.map { it.id })
    }

    @Test
    fun deletingArrangementRestoresReminder() {
        val all = listOf(r("x"), r("y"))
        val afterSchedule = visibleRecurrenceReminders(all, emptySet(), setOf("x"), today)
        assertEquals(listOf("y"), afterSchedule.map { it.id })
        val afterDelete = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(listOf("x", "y"), afterDelete.map { it.id })
    }
}
