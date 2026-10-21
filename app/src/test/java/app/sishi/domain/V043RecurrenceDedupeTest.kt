package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class V043RecurrenceDedupeTest {
    private val today = LocalDate.of(2026, 10, 22)

    private fun r(
        id: String,
        nodeId: String? = null,
        updatedAt: String = id,
        title: String = id
    ) = RecurrenceEntity(
        id = id, title = title, nodeId = nodeId, kind = "WEEKLY",
        intervalCount = 1, intervalUnit = "DAY",
        weekdays = "1", monthDays = "", months = "",
        createdAt = updatedAt, updatedAt = updatedAt
    )

    @Test
    fun sameNode_onlyOneReminder_keepsNewer_orderOldToNew() {
        val all = listOf(
            r("old", nodeId = "n1", updatedAt = "2020"),
            r("new", nodeId = "n1", updatedAt = "2026", title = "keep"),
            r("solo", nodeId = null, updatedAt = "2025")
        )
        val ordered = all.sortedByDescending { it.updatedAt }
        val visible = visibleRecurrenceReminders(ordered, emptySet(), emptySet(), today)
        // 去重保留较新 new；整体旧→新：solo(2025) 在 new(2026) 前？ solo 2025 < new 2026 → solo, new
        assertEquals(listOf("solo", "new"), visible.map { it.id })
    }

    @Test
    fun differentNodes_eachOne() {
        val all = listOf(
            r("a", nodeId = "n1", updatedAt = "2"),
            r("b", nodeId = "n2", updatedAt = "1")
        )
        val visible = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(2, visible.size)
        assertEquals(listOf("b", "a"), visible.map { it.id }) // updatedAt 1 then 2
    }
}
