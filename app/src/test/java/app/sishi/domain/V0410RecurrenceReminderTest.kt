package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class V0410RecurrenceReminderTest {
    private val today = LocalDate.of(2026, 10, 22)

    private fun interval(
        id: String,
        updatedAt: String,
        count: Int = 1,
        unit: String = "DAY",
        anchor: String? = null
    ) = RecurrenceEntity(
        id = id, title = id, nodeId = null, kind = "INTERVAL",
        intervalCount = count, intervalUnit = unit,
        weekdays = "", monthDays = "", months = "",
        lastReminderAnchorDate = anchor,
        createdAt = updatedAt, updatedAt = updatedAt
    )

    @Test
    fun order_oldToNew_newerAtBack() {
        val all = listOf(
            interval("new", "2026-10-20"),
            interval("old", "2026-10-01")
        )
        val visible = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(listOf("old", "new"), visible.map { it.id })
    }

    @Test
    fun interval_noAnchor_showsImmediately() {
        val all = listOf(interval("a", "t1", anchor = null))
        val visible = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(listOf("a"), visible.map { it.id })
    }

    @Test
    fun interval_anchorToday_count1Day_hiddenUntilTomorrow() {
        val all = listOf(interval("a", "t1", count = 1, unit = "DAY", anchor = "2026-10-22"))
        val todayVisible = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertTrue(todayVisible.isEmpty())
        val tomorrow = visibleRecurrenceReminders(all, emptySet(), emptySet(), today.plusDays(1))
        assertEquals(listOf("a"), tomorrow.map { it.id })
    }

    @Test
    fun interval_anchorYesterday_count1Day_showsToday() {
        val all = listOf(interval("a", "t1", count = 1, unit = "DAY", anchor = "2026-10-21"))
        val visible = visibleRecurrenceReminders(all, emptySet(), emptySet(), today)
        assertEquals(listOf("a"), visible.map { it.id })
    }

    @Test
    fun fixedKind_stillHiddenByDismissOnly() {
        val w = RecurrenceEntity(
            id = "w", title = "w", nodeId = null, kind = "WEEKLY",
            intervalCount = 1, intervalUnit = "DAY", weekdays = "1",
            monthDays = "", months = "", lastReminderAnchorDate = "2026-10-22",
            createdAt = "t", updatedAt = "t"
        )
        // 固定类忽略锚点；未 dismiss 则显示
        assertEquals(1, visibleRecurrenceReminders(listOf(w), emptySet(), emptySet(), today).size)
        assertTrue(visibleRecurrenceReminders(listOf(w), setOf("w"), emptySet(), today).isEmpty())
    }

    @Test
    fun withKindDefaults_fillsFirstOption() {
        assertEquals(setOf(1), RecurrenceConfig(RecurrenceKind.WEEKLY).withKindDefaults().weekdays)
        assertEquals(setOf(1), RecurrenceConfig(RecurrenceKind.MONTHLY).withKindDefaults().monthDays)
        assertEquals(setOf(1), RecurrenceConfig(RecurrenceKind.YEARLY).withKindDefaults().months)
    }

    @Test
    fun changeKind_appliesDefaults() {
        val c = RecurrenceConfig(RecurrenceKind.INTERVAL).changeKind(RecurrenceKind.WEEKLY)
        assertEquals(RecurrenceKind.WEEKLY, c.kind)
        assertEquals(setOf(1), c.weekdays)
    }
}
