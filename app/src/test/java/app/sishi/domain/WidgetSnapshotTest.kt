package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSnapshotTest {

    @Test
    fun `deleted source keeps widget title score completion and ordering`() {
        val tasks = listOf(
            arr("first", "morning", score = 4).copy(nodeId = "deleted"),
            arr("second", "morning", score = -1, done = true).copy(nodeId = "deleted")
        )
        val snapshot = buildWidgetSnapshot(date, tasks, now)
        val morning = snapshot.cells.first { it.slot == Slot.Morning }
        assertEquals(listOf("first", "second"), morning.tasks.map { it.title })
        assertEquals(3, snapshot.dayScore)
        assertEquals(listOf(4, -1), morning.tasks.map { it.score })
        assertEquals(listOf(false, true), morning.tasks.map { it.done })
    }

    @Test
    fun `evening retains night and tomorrow tasks`() {
        val evening = ZonedDateTime.of(2026, 9, 18, 20, 0, 0, 0, ZoneId.systemDefault())
        val tasks = listOf(
            arr("evening", "evening"),
            arr("night", "night"),
            arr("tomorrow", "morning").copy(date = date.plusDays(1).toString())
        )
        val snapshot = buildWidgetSnapshot(date, tasks, evening)
        assertEquals(4, snapshot.cells.size)
        assertTrue(snapshot.cells[2].current)
        assertEquals("night", snapshot.cells[3].tasks.single().title)
        assertEquals("19日", snapshot.nextLabel)
        assertEquals("tomorrow", snapshot.nextCells.single().tasks.single().title)
        assertFalse(snapshot.nextCells.single().current)
    }

    private val date = LocalDate.of(2026, 9, 18)
    private val now = ZonedDateTime.of(2026, 9, 18, 10, 0, 0, 0, ZoneId.systemDefault())

    private fun arr(
        id: String,
        slot: String,
        score: Int? = null,
        done: Boolean = false,
        created: String = id
    ): ArrangementEntity = ArrangementEntity(
        id = id,
        date = date.toString(),
        slot = slot,
        title = id,
        nodeId = null,
        score = score,
        completedAt = if (done) date.toString() else null,
        createdAt = created
    )

    @Test
    fun `空安排 四格均无任务 得分0 保留次日日期`() {
        val s = buildWidgetSnapshot(date, emptyList(), now)
        assertEquals("18日", s.dateLabel)
        assertEquals(0, s.dayScore)
        assertEquals(4, s.cells.size)
        s.cells.forEach {
            assertTrue(it.tasks.isEmpty())
        }
        assertEquals("19日", s.nextLabel)
        assertTrue(s.nextCells.isEmpty())
    }

    @Test
    fun `单条 标题加分数 未完成`() {
        val s = buildWidgetSnapshot(date, listOf(arr("英语", "morning", 4)), now)
        val morning = s.cells.first { it.slot == Slot.Morning }
        assertEquals(1, morning.tasks.size)
        assertEquals("英语", morning.tasks[0].title)
        assertEquals(4, morning.tasks[0].score)
        assertFalse(morning.tasks[0].done)
        assertTrue(morning.current) // 10 点属于早
    }

    @Test
    fun `多条 全部列出 保持创建顺序 各自标记完成`() {
        val list = listOf(
            arr("已完成A", "morning", 3, done = true, created = "1"),
            arr("未完成B", "morning", 5, created = "2"),
            arr("未完成C", "morning", null, created = "3")
        )
        val s = buildWidgetSnapshot(date, list, now)
        val morning = s.cells.first { it.slot == Slot.Morning }
        assertEquals(3, morning.tasks.size)
        assertEquals("已完成A", morning.tasks[0].title)
        assertTrue(morning.tasks[0].done)
        assertEquals("未完成B", morning.tasks[1].title)
        assertEquals(5, morning.tasks[1].score)
        assertFalse(morning.tasks[1].done)
        assertEquals("未完成C", morning.tasks[2].title)
        assertEquals(null, morning.tasks[2].score)
        assertFalse(morning.tasks[2].done)
    }

    @Test
    fun `全完成 逐条标记 done`() {
        val list = listOf(
            arr("A", "morning", 3, done = true, created = "1"),
            arr("B", "morning", 4, done = true, created = "2")
        )
        val s = buildWidgetSnapshot(date, list, now)
        val morning = s.cells.first { it.slot == Slot.Morning }
        assertEquals(2, morning.tasks.size)
        assertTrue(morning.tasks.all { it.done })
    }

    @Test
    fun `dayScore 汇总当天全时段`() {
        val list = listOf(
            arr("早", "morning", 4),
            arr("午", "afternoon", 6),
            arr("晚", "evening", null),
            arr("夜", "night", -1)
        )
        val s = buildWidgetSnapshot(date, list, now)
        assertEquals(9, s.dayScore)
    }

    @Test
    fun `当前时段只标当前`() {
        val list = listOf(arr("午", "afternoon", 6))
        val s = buildWidgetSnapshot(date, list, now)
        assertTrue(s.cells.first { it.slot == Slot.Morning }.current)
        assertFalse(s.cells.first { it.slot == Slot.Afternoon }.current)
    }

    @Test
    fun `次日预览 只含有任务的时段 日期为次日`() {
        val list = listOf(
            arr("早", "morning", 4),          // 今日
            arr("明日早", "morning", 2, created = "a2"),  // 次日
            arr("明日午", "afternoon", 3, created = "b2")
        ).map { if (it.createdAt == "a2" || it.createdAt == "b2") it.copy(date = date.plusDays(1).toString()) else it }
        val s = buildWidgetSnapshot(date, list, now)
        assertEquals("19日", s.nextLabel)
        assertEquals(2, s.nextCells.size)
        assertEquals(Slot.Morning, s.nextCells[0].slot)
        assertEquals("明日早", s.nextCells[0].tasks[0].title)
        assertEquals(Slot.Afternoon, s.nextCells[1].slot)
        assertFalse(s.nextCells[0].current) // 次日恒不标当前
    }

    @Test
    fun `次日无任务 保留日期供空态预览`() {
        val list = listOf(arr("早", "morning", 4))
        val s = buildWidgetSnapshot(date, list, now)
        assertEquals("19日", s.nextLabel)
        assertTrue(s.nextCells.isEmpty())
    }
}
