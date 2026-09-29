package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NameUseEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {

    private fun node(id: String, parent: String? = null, done: Boolean = false): NodeEntity =
        NodeEntity(
            id = id,
            parentId = parent,
            name = id,
            collapsed = 0,
            completedAt = if (done) "2026-09-10" else null,
            createdAt = "2026-01-01T00:00:00",
            sortIndex = 0
        )

    private fun arr(
        id: String,
        date: String,
        nodeId: String? = null,
        score: Int? = null,
        done: Boolean = false
    ): ArrangementEntity = ArrangementEntity(
        id = id,
        date = date,
        slot = "morning",
        title = id,
        nodeId = nodeId,
        score = score,
        completedAt = if (done) date else null,
        createdAt = "2026-01-01T00:00:00"
    )

    // ---------- completeNode ----------

    @Test
    fun `completeNode 整棵进历史 未来安排删除 过去得分保留`() {
        val nodes = listOf(
            node("n1"),
            node("n2", "n1"),       // 未完成子孙
            node("n3", "n1", done = true) // 已完成子孙（保留）
        )
        val arrangements = listOf(
            arr("a_future", "2026-09-20", "n1"),     // 未来 → 删
            arr("a_future2", "2026-09-21", "n2"),    // 未来子孙 → 删
            arr("a_today", "2026-09-18", "n1"),      // =at 未完成 → 打标
            arr("a_today_done", "2026-09-18", "n2", done = true), // =at 已完成 → 不动
            arr("a_past", "2026-09-17", "n1"),       // <at → 保留
            arr("a_past_done", "2026-09-15", "n1", done = true)  // <at 已完成 → 保留
        )
        val plan = completeNodePlan(nodes, arrangements, "n1", "2026-09-18")

        assertEquals(listOf("n1", "n2"), plan.nodeIdsToComplete)
        assertEquals(listOf("a_today"), plan.arrangementIdsToComplete)
        assertEquals(listOf("a_future", "a_future2"), plan.arrangementIdsToDelete)
    }

    @Test
    fun `completeNode 已完成节点不重复打标`() {
        val nodes = listOf(node("n1", done = true))
        val plan = completeNodePlan(nodes, emptyList(), "n1", "2026-09-18")
        assertTrue(plan.nodeIdsToComplete.isEmpty())
    }

    @Test
    fun `completeFromDay 临时安排只打标不碰项目树`() {
        val a = arr("a1", "2026-09-18")
        val plan = completeFromDayPlan(emptyList(), listOf(a), "a1")
        assertEquals(listOf("a1"), plan.arrangementIdsToComplete)
        assertTrue(plan.nodeIdsToComplete.isEmpty())
        assertTrue(plan.arrangementIdsToDelete.isEmpty())
    }

    @Test
    fun `completeFromDay 挂项目的走 completeNode`() {
        val nodes = listOf(node("n1"), node("n2", "n1"))
        val a = arr("a1", "2026-09-18", "n1")
        val future = arr("a2", "2026-09-19", "n2")
        val plan = completeFromDayPlan(nodes, listOf(a, future), "a1")
        assertEquals(listOf("n1", "n2"), plan.nodeIdsToComplete)
        assertEquals(listOf("a1"), plan.arrangementIdsToComplete)
        assertEquals(listOf("a2"), plan.arrangementIdsToDelete)
    }

    // ---------- 取消完成 ----------

    @Test
    fun `cancelNodeComplete 该节点及其安排全部去掉完成标记`() {
        val arrangements = listOf(
            arr("a1", "2026-09-18", "n1", done = true),
            arr("a2", "2026-09-18", "n1", done = true),
            arr("a3", "2026-09-18", "n2", done = true) // 别的节点不动
        )
        val plan = cancelNodeCompletePlan(arrangements, "n1")
        assertEquals(listOf("n1"), plan.nodeIdsToUncomplete)
        assertEquals(listOf("a1", "a2"), plan.arrangementIdsToUncomplete)
    }

    @Test
    fun `cancelArrangementComplete 只去掉这一条`() {
        val plan = cancelArrangementCompletePlan("a1")
        assertTrue(plan.nodeIdsToUncomplete.isEmpty())
        assertEquals(listOf("a1"), plan.arrangementIdsToUncomplete)
    }

    // ---------- 删除节点 ----------

    @Test
    fun `deleteNode 删除整棵子树但保留今日全部安排`() {
        val nodes = listOf(
            node("n1"),
            node("n2", "n1"),                // 未完成 → 删
            node("n3", "n1", done = true),   // 已完成 → 也删（历史不再保留）
            node("n4", "n3", done = true)    // 已完成孙 → 也删
        )
        val arrangements = listOf(
            arr("a1", "2026-09-18", "n1"),
            arr("a2", "2026-09-18", "n2"),
            arr("a3", "2026-09-18", "n3", done = true) // 已完成节点上的安排也删
        )
        val plan = deleteNodePlan(nodes, arrangements, "n1", "2026-09-18")

        assertEquals(listOf("n1", "n2", "n3", "n4"), plan.nodeIdsToDelete)
        assertTrue(plan.reparent.isEmpty())
        assertTrue(plan.arrangementIdsToDelete.isEmpty())
    }

    @Test
    fun `deleteNode 删除中间节点时 子孙全部删除 不提升`() {
        val nodes = listOf(
            node("root"),
            node("n1", "root"),
            node("n2", "n1", done = true)
        )
        val plan = deleteNodePlan(nodes, emptyList(), "n1", "2026-09-18")
        assertEquals(listOf("n1", "n2"), plan.nodeIdsToDelete)
        assertTrue(plan.reparent.isEmpty())
    }

    @Test
    fun `deleteNode preserves scored snapshots and totals across dates`() {
        val nodes = listOf(node("root"), node("child", "root"), node("other"))
        val arrangements = listOf(
            arr("today1", "2026-09-18", "root"),
            arr("today2", "2026-09-18", "child", done = true),
            arr("past", "2026-08-01", "child", score = 7, done = true),
            arr("negative", "2026-09-17", "root", score = -2),
            arr("zero", "2026-09-16", "child", score = 0),
            arr("futureScored", "2026-09-20", "root", score = 3),
            arr("future", "2026-09-20", "child"),
            arr("oldUnscored", "2026-09-10", "root"),
            arr("other", "2026-09-20", "other", score = 5)
        )
        val plan = deleteNodePlan(nodes, arrangements, "root", "2026-09-18")
        assertEquals(listOf("future", "oldUnscored"), plan.arrangementIdsToDelete)
        val remaining = arrangements.filter { it.id !in plan.arrangementIdsToDelete }
        assertEquals(arrangements.filter { it.date == "2026-09-18" }, remaining.filter { it.date == "2026-09-18" })
        assertEquals(arrangements.filter { it.score != null }, remaining.filter { it.score != null })
        assertEquals(balance(arrangements, emptyList()), balance(remaining, emptyList()))
        assertEquals(dayScore(arrangements, "2026-09-18"), dayScore(remaining, "2026-09-18"))
        assertEquals(monthSummary(arrangements, emptyList(), "2026-09"), monthSummary(remaining, emptyList(), "2026-09"))
    }

    @Test
    fun `deleted source completion affects only selected arrangement`() {
        val arrangements = listOf(
            arr("a1", "2026-09-18", "deleted", score = 4),
            arr("a2", "2026-09-18", "deleted", score = 3),
            arr("future", "2026-09-20", "deleted", score = 2)
        )
        val plan = completeFromDayPlan(emptyList(), arrangements, "a1")
        assertEquals(listOf("a1"), plan.arrangementIdsToComplete)
        assertTrue(plan.nodeIdsToComplete.isEmpty())
        assertTrue(plan.arrangementIdsToDelete.isEmpty())
        val completed = arrangements.map { if (it.id == "a1") it.copy(completedAt = it.date) else it }
        assertEquals(balance(arrangements, emptyList()), balance(completed, emptyList()))
    }

    @Test
    fun `deleteNode uses supplied logical date and missing node is a no-op`() {
        val nodes = listOf(node("n1"))
        val arrangements = listOf(arr("night", "2026-09-17", "n1"), arr("day", "2026-09-18", "n1"))
        assertEquals(listOf("day"), deleteNodePlan(nodes, arrangements, "n1", "2026-09-17").arrangementIdsToDelete)
        assertEquals(listOf("night"), deleteNodePlan(nodes, arrangements, "n1", "2026-09-18").arrangementIdsToDelete)
        val plan = deleteNodePlan(nodes, arrangements, "missing", "2026-09-18")
        assertTrue(plan.nodeIdsToDelete.isEmpty())
        assertTrue(plan.arrangementIdsToDelete.isEmpty())
    }

    // ---------- 积分 ----------

    @Test
    fun `balance 得分减支出`() {
        val arrangements = listOf(arr("a1", "2026-09-18", score = 4), arr("a2", "2026-09-17", score = 6))
        val spends = listOf(SpendEntity("s1", "2026-09-18", 10, "乐", "t"))
        assertEquals(0, balance(arrangements, spends))
    }

    @Test
    fun `dayScore 只算当天`() {
        val arrangements = listOf(
            arr("a1", "2026-09-18", score = 4),
            arr("a2", "2026-09-18", score = -1),
            arr("a3", "2026-09-17", score = 100)
        )
        assertEquals(3, dayScore(arrangements, "2026-09-18"))
    }

    @Test
    fun `validateSpend 金额备注与余额`() {
        assertEquals(SpendError.InvalidAmount, validateSpend(0, "x", 10))
        assertEquals(SpendError.MissingNote, validateSpend(1, "  ", 10))
        assertEquals(SpendError.InsufficientBalance, validateSpend(11, "x", 10))
        assertNull(validateSpend(10, "x", 10))
    }

    // ---------- 常用输入历史 ----------

    @Test
    fun `rememberName 已有则 count+1 没有则插入`() {
        val existing = NameUseEntity("吃饭", 12, "t1")
        assertEquals(13, rememberName(existing, "吃饭", "t2").count)
        assertEquals("t2", rememberName(existing, "吃饭", "t2").lastUsedAt)
        val fresh = rememberName(null, "新名", "t3")
        assertEquals(1, fresh.count)
    }

    @Test
    fun `topNameUses 排序 count DESC lastUsedAt DESC 且限 10 条`() {
        val all = (1..15).map { NameUseEntity("n$it", it, "t$it") }
        val top = topNameUses(all)
        assertEquals(10, top.size)
        assertEquals("n15", top.first().name)
    }
}
