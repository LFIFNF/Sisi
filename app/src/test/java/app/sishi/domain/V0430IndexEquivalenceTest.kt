package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.session.recurrenceArrangementIndex
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class V0430IndexEquivalenceTest {
    private val stamp = "2026-11-02T10:00:00"

    private class CountingList<T>(private val values: List<T>) : AbstractList<T>() {
        var traversals = 0
        override val size: Int get() = values.size
        override fun get(index: Int): T = values[index]
        override fun iterator(): Iterator<T> {
            traversals++
            return values.iterator()
        }
    }

    private fun root(nodes: List<NodeEntity>, id: String): NodeEntity? {
        val byId = nodes.associateBy { it.id }
        var current = byId[id] ?: return null
        val seen = mutableSetOf(current.id)
        while (true) {
            val parent = current.parentId?.let { byId[it] } ?: return current
            if (!seen.add(parent.id)) return current
            current = parent
        }
    }

    private fun display(rule: RecurrenceEntity, nodes: List<NodeEntity>): ReminderDisplay {
        val byId = nodes.associateBy { it.id }
        val node = rule.nodeId?.let { byId[it] }
            ?: return ReminderDisplay(rule.title, rule.nodeId, rule.title)
        fun label(n: NodeEntity): String {
            val parent = n.parentId?.let { byId[it] } ?: return n.name
            val topic = requireNotNull(root(nodes, n.id))
            return if (parent.id == topic.id) "${n.name} - ${topic.name}"
            else "${n.name} - ${parent.name} ~ ${topic.name}"
        }
        val children = nodes.groupBy { it.parentId }
        val pending = ArrayDeque<NodeEntity>()
        children[node.id].orEmpty().sortedBy { it.sortIndex }.forEach(pending::addLast)
        val seen = mutableSetOf(node.id)
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            if (!seen.add(current.id)) continue
            if (current.isPriority && current.completedAt == null) {
                return ReminderDisplay(label(current), current.id, current.name)
            }
            children[current.id].orEmpty().sortedBy { it.sortIndex }.forEach(pending::addLast)
        }
        return ReminderDisplay(label(node), node.id, node.name)
    }

    @Test
    fun existingResultsArePreservedForTreesAndMalformedParentChains() {
        val random = Random(430)
        repeat(40) {
            val nodes = (0 until 30).map { i ->
                val parent = when (random.nextInt(5)) {
                    0 -> null
                    1 -> "missing"
                    else -> "n${random.nextInt(30)}"
                }
                NodeEntity("n$i", parent, "名称$i", 0,
                    if (random.nextBoolean()) "2026-11-02" else null, stamp,
                    random.nextInt(3), ProjectStatus.entries[random.nextInt(ProjectStatus.entries.size)].name,
                    random.nextBoolean())
            }
            val expectedBlocked = nodes.filter {
                root(nodes, it.id)?.projectStatus()?.allowsRecurrence() == false
            }.map { it.id }.toSet()
            val expectedSelectable = nodes.filter {
                root(nodes, it.id)?.projectStatus()?.isSelectableForArrangement() != false
            }
            assertEquals(expectedBlocked, nodeIdsBlockingRecurrence(nodes))
            assertEquals(expectedSelectable, selectableNodesForArrangement(nodes))
            for (id in nodes.map { it.id } + "missing") {
                assertEquals(root(nodes, id), rootOf(nodes, id))
                val rule = RecurrenceEntity("r$id", "提醒", id, "INTERVAL", 1, "DAY", "", "", "", stamp, stamp)
                assertEquals(display(rule, nodes), rule.reminderDisplay(nodes))
                assertEquals(display(rule, nodes), rule.reminderDisplay(NodeIndex(nodes)))
            }
            val standalone = RecurrenceEntity("alone", "独立", null, "INTERVAL", 1, "DAY", "", "", "", stamp, stamp)
            assertEquals(display(standalone, nodes), standalone.reminderDisplay(nodes))
        }
    }

    @Test
    fun batchCalculationsReuseNodeAndChildIndexes() {
        val nodes = CountingList(listOf(
            NodeEntity("root", null, "主题", 0, null, stamp, 0),
            NodeEntity("child", "root", "子项", 0, null, stamp, 0, isPriority = true)
        ))
        val index = NodeIndex(nodes)
        assertEquals(1, nodes.traversals)
        assertEquals(emptySet<String>(), nodeIdsBlockingRecurrence(index))
        assertEquals(2, selectableNodesForArrangement(index).size)
        assertEquals(3, nodes.traversals)
        val rule = RecurrenceEntity("r", "提醒", "root", "INTERVAL", 1, "DAY", "", "", "", stamp, stamp)
        repeat(5) { assertEquals("child", rule.reminderDisplay(index).pickNodeId) }
        assertEquals(4, nodes.traversals)
    }

    @Test
    fun arrangementIndexScansOnceAndPreservesComparisonFields() {
        val a = ArrangementEntity("a", "2026-11-02", "morning", "任务", null, null, null, stamp,
            sourceRecurrenceId = "r", reminderWaitingSinceBefore = "2026-11-01")
        val unrelated = a.copy(id = "b", sourceRecurrenceId = null)
        val changed = a.copy(id = "c", date = "2026-11-03", reminderWaitingSinceBefore = null)
        val arrangements = CountingList(listOf(a, unrelated, changed, a))
        val index = recurrenceArrangementIndex(arrangements)
        assertEquals(1, arrangements.traversals)
        assertEquals(setOf(Triple("a", "2026-11-02", "2026-11-01"), Triple("c", "2026-11-03", null)), index["r"])
        assertEquals(setOf("r"), index.keys)
    }
}
