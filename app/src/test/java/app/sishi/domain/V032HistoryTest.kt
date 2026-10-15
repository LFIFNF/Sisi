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

    @Test fun markdownExportOnlyIncludesSelectedColumnsAndEscapesFullRecords() {
        val record = "第一行 | <tag> & `代码`\\\r\n第二行 [链接](url)" + "完整正文".repeat(100)
        val s = snapshot(a("secret-id").copy(record = record, title = "secret-title"))
        val out = StringWriter()
        historyExport(projectHistory(s, today).projects.single(), s, "normal", out, setOf(HistoryExportField.RECORD))
        val table = out.toString().substringAfter("\n\n| ")
        assertTrue(table.startsWith("记录正文 |\n| --- |\n"))
        assertTrue(table.contains("第一行 &#124; &lt;tag&gt; &amp; &#96;代码&#96;&#92;<br>第二行 &#91;链接&#93;(url)"))
        assertTrue(table.contains("完整正文".repeat(100)))
        assertFalse(table.contains("secret-id")); assertFalse(table.contains("secret-title"))
        assertEquals(3, table.trimEnd().lines().size)
    }

    @Test fun emptyFieldSelectionFailsBeforeWriting() {
        val s = snapshot(a("a")); val out = StringWriter()
        assertThrows(IllegalArgumentException::class.java) {
            historyExport(projectHistory(s, today).projects.single(), s, "normal", out, emptySet())
        }
        assertEquals("", out.toString())
    }

    @Test fun markdownNodeCompletionHasFullSourceAndNoInventedScoreOrSlot() {
        val s = snapshot().copy(nodes = listOf(node.copy(parentId = "root", completedAt = "2026-09-29"),
            node.copy(id = "root", name = "学习")))
        val out = StringWriter()
        assertEquals(0 to 1, historyExport(projectHistory(s, today).dates.single(), s, "normal", out,
            setOf(HistoryExportField.SOURCE, HistoryExportField.SLOT, HistoryExportField.SCORE, HistoryExportField.COMPLETED_DATE)))
        assertTrue(out.toString().endsWith("| 学习 / 阅读 |  |  | 2026-09-29 |\n"))
    }

    @Test fun dateSourcesOmitRepeatedLeafButPreserveLooseAndDeletedOrigin() {
        val s = snapshot(a("project"), a("loose", nodeId = null), a("deleted", nodeId = "missing"))
            .copy(nodes = listOf(node.copy(parentId = "root"), node.copy(id = "root", name = "学习")))
        val entries = all(projectHistory(s, today).dates).filter { it.arrangement != null }.associateBy { it.arrangement!!.id }
        assertEquals("学习", entries.getValue("project").subtitle)
        assertEquals("非项目", entries.getValue("loose").subtitle)
        assertEquals("来源信息缺失", entries.getValue("deleted").subtitle)
    }

    @Test fun dateSourcesKeepRootAndAncestorsEvenWhenTheirNamesRepeatTitle() {
        val root = node.copy(id = "root", name = "阅读")
        val middle = node.copy(id = "middle", parentId = "root", name = "章节")
        val leaf = node.copy(parentId = "middle", completedAt = "2026-09-28")
        val s = snapshot(a("leaf"), a("root", nodeId = "root"), a("snapshot").copy(title = "旧标题"))
            .copy(nodes = listOf(root, middle, leaf))
        val entries = all(projectHistory(s, today).dates)
        assertEquals("阅读 / 章节", entries.first { it.arrangement?.id == "leaf" }.subtitle)
        assertEquals("阅读", entries.first { it.arrangement?.id == "root" }.subtitle)
        assertEquals("阅读 / 章节 / 阅读", entries.first { it.arrangement?.id == "snapshot" }.subtitle)
        assertEquals("阅读 / 章节", entries.first { it.kind == "NODE_ENTRY" }.subtitle)
    }

    @Test fun projectArrangementIsOneLeafEvenWithLegacyFoldedState() {
        val s = snapshot(a("a"), a("b", "2026-09-28"))
        val p = projectHistory(s, today)
        val rows = flattenHistory(p.projects, mapOf(historyKey("time", "a") to false))
        assertEquals(listOf("n", "a", "b"), rows.map { it.first.node?.id ?: it.first.arrangement?.id })
        val leaf = rows[1].first
        assertEquals("正文a\n第二行", leaf.title)
        assertEquals("260929早", leaf.timeLabel)
        assertTrue(leaf.children.isEmpty()); assertFalse(leaf.canExpand); assertFalse(leaf.canExport)
        assertThrows(IllegalArgumentException::class.java) { historyExport(leaf, s, "normal", StringWriter()) }
        val out = StringWriter()
        assertEquals(2, historyExport(p.projects.single(), s, "normal", out).first)
        assertTrue(out.toString().contains("正文a<br>第二行"))
    }

    @Test fun dateViewHasYearMonthDayGroupsWithCurrentDefaults() {
        val s = snapshot(a("now"), a("previous", "2026-08-05"), a("past", "2025-09-05"), a("future", "2027-01-01"))
        val p = projectHistory(s, today)
        assertEquals(listOf("2027年", "2026年", "2025年"), p.dates.map { it.title })
        assertEquals(listOf(false, true, false), p.dates.map { it.defaultExpanded })
        val months = p.dates[1].children
        assertEquals(listOf("9月", "8月"), months.map { it.title })
        assertEquals(listOf(true, false), months.map { it.defaultExpanded })
        assertEquals(historyKey("date-month", "2026-09"), months[0].key)
        assertTrue(months.flatMap { it.children }.all { it.kind == "DATE_GROUP" && it.canExpand && it.canExport })
        assertEquals(listOf("now"), flattenHistory(p.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
        assertEquals("29日", months[0].children.single().title)
        assertEquals("早", months[0].children.single().children.single().timeLabel)
    }

    @Test fun inMemoryDayMonthAndYearChoicesControlTheirOwnBranches() {
        val p = projectHistory(snapshot(a("a")), today)
        val old = mapOf(historyKey("date-day", "2026-09-29") to false, historyKey("date-arrangement", "a") to false)
        assertEquals(0, flattenHistory(p.dates, old).count { it.first.arrangement != null })
        assertEquals(1, flattenHistory(p.dates, emptyMap()).count { it.first.arrangement != null })
        assertEquals(0, flattenHistory(p.dates, old + (historyKey("date-month", "2026-09") to false)).count { it.first.arrangement != null })
        assertEquals(1, flattenHistory(p.dates, mapOf(historyKey("date-year", "2026") to false)).size)
    }

    @Test fun dateOrderingUsesDateThenSlotThenCreationThenIdentity() {
        val rows = arrayOf(a("night", slot = "night"), a("b"), a("older", "2026-09-28"),
            a("a"), a("early").copy(createdAt = "2025-01-01T10:00:00"), a("evening", slot = "evening"))
        val entries = all(projectHistory(snapshot(*rows), today).dates).filter { it.arrangement != null }
        assertEquals(listOf("night", "evening", "early", "a", "b", "older"), entries.map { it.arrangement!!.id })
    }

    @Test fun monthWithOneArrangementStillExportsWithoutLeakingOtherMonthsOrGroups() {
        val loose = (1..11).map { a("a$it", nodeId = null) } + a("old", "2025-09-01", nodeId = null)
        val s = snapshot(*(loose + a("other", "2025-09-01")).toTypedArray())
        val root = projectHistory(s, today).projects.first { it.kind == "LOOSE" }
        val month = all(listOf(root)).single { it.title == "2025-09" }
        assertTrue(month.canExport); assertTrue(month.canExpand)
        val out = StringWriter()
        assertEquals(1, historyExport(month, s, "normal", out).first)
        assertTrue(out.toString().contains("| 安排 | old |")); assertFalse(out.toString().contains("| 安排 | other |"))
        assertEquals(12, historyExport(root, s, "normal", StringWriter()).first)
    }

    @Test fun completionOnlyRowsKeepGroupingDateAndNodesDoNotInventSlots() {
        val completed = a("blank", "2026-08-20").copy(record = "", completedAt = "2026-09-05")
        val s = snapshot(completed).copy(nodes = listOf(node.copy(completedAt = "2026-09-06")))
        val days = projectHistory(s, today).dates.single().children.single().children
        assertEquals(listOf("6日", "5日"), days.map { it.title })
        val entries = days.flatMap { it.children }
        assertEquals(listOf("", "早"), entries.map { it.timeLabel })
        assertEquals(listOf("NODE_ENTRY", "ENTRY"), entries.map { it.kind })
        assertTrue(entries.all { !it.canExpand && !it.canExport })
        val projectLeaf = projectHistory(s, today).projects.single().children.single { it.arrangement != null }
        assertEquals("阅读", projectLeaf.title)
    }

    @Test fun newCurrentMonthAndYearExpandAfterClockChangesWithoutSavedChoice() {
        val s = snapshot(a("dec", "2026-12-31"), a("jan", "2027-01-01"))
        val before = projectHistory(s, LocalDate.of(2026, 12, 31))
        val after = projectHistory(s, LocalDate.of(2027, 1, 1))
        assertEquals(listOf("dec"), flattenHistory(before.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
        assertEquals(listOf("jan"), flattenHistory(after.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
    }

    @Test fun onlyTodayAndPreviousTwoDaysDefaultOpenIncludingMonthBoundary() {
        val s = snapshot(a("today", "2026-10-01"), a("yesterday", "2026-09-30"),
            a("edge", "2026-09-29"), a("old", "2026-09-28"), a("future", "2026-10-02"))
        val p = projectHistory(s, LocalDate.of(2026, 10, 1))
        val days = p.dates.single().children.flatMap { it.children }
        assertEquals(setOf("1日", "30日", "29日"), days.filter { it.defaultExpanded }.map { it.title }.toSet())
        // Previous month stays closed even when it contains a recent day.
        assertEquals(listOf("today"), flattenHistory(p.dates, emptyMap()).mapNotNull { it.first.arrangement?.id })
    }

    @Test fun dateTimeGroupsExportOnlyTheirVisibleScopeRegardlessOfFolding() {
        val s = snapshot(a("now"), a("other-day", "2026-09-28"), a("other-month", "2026-08-01"),
            a("other-year", "2025-09-29"), a("loose", nodeId = null))
        val year = projectHistory(s, today).dates.first()
        val month = year.children.first()
        val day = month.children.first()
        assertEquals(4, historyExport(year, s, "normal", StringWriter()).first)
        assertEquals(3, historyExport(month, s, "normal", StringWriter()).first)
        val out = StringWriter()
        assertEquals(2, historyExport(day, s, "normal", out).first)
        assertTrue(out.toString().contains("| 安排 | loose |"))
        assertFalse(out.toString().contains("| 安排 | other-day |"))
        assertFalse(day.children.first().canExport)
        assertEquals(0, flattenHistory(listOf(day), mapOf(day.key to false)).count { it.first.arrangement != null })
    }
}
