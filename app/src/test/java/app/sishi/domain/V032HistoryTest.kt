package app.sishi.domain

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter
import java.time.LocalDate

class V032HistoryTest {
    private val today = LocalDate.of(2026, 9, 29)
    private val node = NodeEntity("n", null, "阅读", 0, null, "2026-01-01T10:00:00", 0)
    private fun a(id: String, date: String = "2026-09-29", slot: String = "morning", nodeId: String? = "n") =
        ArrangementEntity(id, date, slot, "阅读", nodeId, null, null, "2026-01-01T10:00:00", record = "正文$id\n第二行")
    private fun snapshot(vararg rows: ArrangementEntity) = DataSnapshot(listOf(node), rows.toList(), emptyList(), emptyList(), ModeSettings(), 0)
    private fun all(rows: List<HistoryRow>): List<HistoryRow> = rows.flatMap { listOf(it) + all(it.children) }

    @Test fun projectArrangementIsOneLeafEvenWithLegacyFoldedState() {
        val s = snapshot(a("a"), a("b", "2026-09-28"))
        val p = projectHistory(s, today)
        val rows = flattenHistory(p.projects, mapOf(historyKey("time", "a") to false))
        assertEquals(listOf("n", "a", "b"), rows.map { it.first.node?.id ?: it.first.arrangement?.id })
        val leaf = rows[1].first
        assertEquals("正文a\n第二行", leaf.title)
        assertEquals("2026-09-29 早", leaf.timeLabel)
        assertTrue(leaf.children.isEmpty()); assertFalse(leaf.canExpand); assertFalse(leaf.canExport)
        assertThrows(IllegalArgumentException::class.java) { historyExport(leaf, s, "normal", StringWriter()) }
        val out = StringWriter()
        assertEquals(2, historyExport(p.projects.single(), s, "normal", out).first)
        assertTrue(out.toString().contains("正文a\n第二行"))
    }

    @Test fun dateViewHasOnlyYearAndMonthGroupsWithCurrentDefaults() {
        val s = snapshot(a("now"), a("previous", "2026-08-05"), a("past", "2025-09-05"), a("future", "2027-01-01"))
        val p = projectHistory(s, today)
        assertEquals(listOf("2027年", "2026年", "2025年"), p.dates.map { it.title })
        assertEquals(listOf(false, true, false), p.dates.map { it.defaultExpanded })
        val months = p.dates[1].children
        assertEquals(listOf("9月", "8月"), months.map { it.title })
        assertEquals(listOf(true, false), months.map { it.defaultExpanded })
        assertEquals(historyKey("date-month", "2026-09"), months[0].key)
        assertTrue(months.flatMap { it.children }.all { it.kind == "ENTRY" && !it.canExpand && it.children.isEmpty() })
        assertEquals(listOf("now"), flattenHistory(p.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
        assertEquals("29早", months[0].children.single().timeLabel)
    }

    @Test fun oldMonthChoiceWinsButOldDayAndEntryChoicesDoNotHideRecords() {
        val p = projectHistory(snapshot(a("a")), today)
        val old = mapOf(historyKey("date-day", "2026-09-29") to false, historyKey("date-arrangement", "a") to false)
        assertEquals(1, flattenHistory(p.dates, old).count { it.first.arrangement != null })
        assertEquals(0, flattenHistory(p.dates, old + (historyKey("date-month", "2026-09") to false)).count { it.first.arrangement != null })
        assertEquals(1, flattenHistory(p.dates, mapOf(historyKey("date-year", "2026") to false)).size)
    }

    @Test fun dateOrderingUsesDateThenSlotThenCreationThenIdentity() {
        val rows = arrayOf(a("night", slot = "night"), a("b"), a("older", "2026-09-28"),
            a("a"), a("early").copy(createdAt = "2025-01-01T10:00:00"), a("evening", slot = "evening"))
        val entries = projectHistory(snapshot(*rows), today).dates.single().children.single().children
        assertEquals(listOf("early", "a", "b", "evening", "night", "older"), entries.map { it.arrangement!!.id })
    }

    @Test fun monthWithOneArrangementStillExportsWithoutLeakingOtherMonthsOrGroups() {
        val loose = (1..11).map { a("a$it", nodeId = null) } + a("old", "2025-09-01", nodeId = null)
        val s = snapshot(*(loose + a("other", "2025-09-01")).toTypedArray())
        val root = projectHistory(s, today).projects.first { it.kind == "LOOSE" }
        val month = all(listOf(root)).single { it.title == "2025-09" }
        assertTrue(month.canExport); assertTrue(month.canExpand)
        val out = StringWriter()
        assertEquals(1, historyExport(month, s, "normal", out).first)
        assertTrue(out.toString().contains("安排 old")); assertFalse(out.toString().contains("安排 other"))
        assertEquals(12, historyExport(root, s, "normal", StringWriter()).first)
    }

    @Test fun completionOnlyRowsKeepGroupingDateAndNodesDoNotInventSlots() {
        val completed = a("blank", "2026-08-20").copy(record = "", completedAt = "2026-09-05")
        val s = snapshot(completed).copy(nodes = listOf(node.copy(completedAt = "2026-09-06")))
        val entries = projectHistory(s, today).dates.single().children.single().children
        assertEquals(listOf("6日", "5早"), entries.map { it.timeLabel })
        assertEquals(listOf("NODE_ENTRY", "ENTRY"), entries.map { it.kind })
        assertTrue(entries.all { !it.canExpand && !it.canExport })
        val projectLeaf = projectHistory(s, today).projects.single().children.single()
        assertEquals("阅读", projectLeaf.title)
    }

    @Test fun newCurrentMonthAndYearExpandAfterClockChangesWithoutSavedChoice() {
        val s = snapshot(a("dec", "2026-12-31"), a("jan", "2027-01-01"))
        val before = projectHistory(s, LocalDate.of(2026, 12, 31))
        val after = projectHistory(s, LocalDate.of(2027, 1, 1))
        assertEquals(listOf("dec"), flattenHistory(before.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
        assertEquals(listOf("jan"), flattenHistory(after.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
    }
}
