package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test

class V043RecurrenceDedupeTest {
    private fun r(
        id: String,
        nodeId: String? = null,
        updatedAt: String = id,
        title: String = id
    ) = RecurrenceEntity(
        id = id, title = title, nodeId = nodeId, kind = "INTERVAL",
        intervalCount = 1, intervalUnit = "DAY",
        weekdays = "", monthDays = "", months = "",
        createdAt = updatedAt, updatedAt = updatedAt
    )

    @Test
    fun sameNode_onlyOneReminder_keepsNewer() {
        val all = listOf(
            r("old", nodeId = "n1", updatedAt = "2020"),
            r("new", nodeId = "n1", updatedAt = "2026", title = "keep"),
            r("solo", nodeId = null, updatedAt = "2025")
        )
        // input newer-first as DAO does
        val ordered = all.sortedByDescending { it.updatedAt }
        val visible = visibleRecurrenceReminders(ordered, emptySet(), emptySet())
        assertEquals(listOf("new", "solo"), visible.map { it.id })
    }

    @Test
    fun differentNodes_eachOne() {
        val all = listOf(
            r("a", nodeId = "n1", updatedAt = "2"),
            r("b", nodeId = "n2", updatedAt = "1")
        )
        val visible = visibleRecurrenceReminders(all, emptySet(), emptySet())
        assertEquals(2, visible.size)
    }
}
