package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import org.junit.Assert.*
import org.junit.Test

class RecordsTest {
    private fun a(id: String, title: String = "阅读", date: String = "2026-09-29", record: String = "记录", done: String? = null, node: String? = null, slot: String = "morning") =
        ArrangementEntity(id, date, slot, title, node, null, done, "2026-09-29T10:00:00", record = record)
    @Test fun blanksDisappearButNonBlankBodyIsPreserved() {
        assertEquals("", normalizeRecord(" \n\t"))
        assertEquals(" 第一行\n\n第二行 ", normalizeRecord(" 第一行\n\n第二行 "))
    }
    @Test fun summaryReplacesAllLineEndingsOnly() { assertEquals("a b c d", recordSummary("a\r\nb\rc\nd")) }
    @Test fun allRecordedArrangementsAreIncludedRegardlessOfDateCompletionOrSource() {
        val groups = groupRecords(listOf(a("1", date="2099-01-01"), a("2", done="2026-09-29", node="deleted"), a("3")))
        assertEquals(3, groups.sumOf { it.months.sumOf { m -> m.entries.size } })
    }
    @Test fun nameGroupingUsesTrimButKeepsCaseAndDistinctNames() {
        val groups = groupRecords(listOf(a("1","Read"),a("2"," Read ",node="different"),a("3","read"),a("4",record=" \n")))
        assertEquals(2,groups.size)
        assertEquals(2,groups.first { it.name == "Read" }.months.single().entries.size)
    }
    @Test fun yearMonthGroupsDoNotMergeAcrossYearsAndSlotsAreChronological() {
        val groups=groupRecords(listOf(a("2",slot="night"),a("1",slot="morning"),a("3",date="2025-09-15")))
        assertEquals(listOf("2026-09","2025-09"),groups.single().months.map { it.month })
        assertEquals(listOf("1","2"),groups.single().months.first().entries.map { it.id })
    }
}
