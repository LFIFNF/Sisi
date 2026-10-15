package app.sishi.domain

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import app.sishi.data.backup.BackupCodec
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
import java.io.StringWriter

class V031RulesTest {
    private val today = LocalDate.of(2026, 9, 29)
    private fun a(id: String, score: Int? = null, days: Long = 0, node: String? = null, title: String = "习惯", record: String = "正文\n第二行") =
        ArrangementEntity(id, today.plusDays(days).toString(), "morning", title, node, score, null, "2026-09-29T10:00:00", record = record)
    private fun n(id: String, parent: String? = null) = NodeEntity(id, parent, "同名", 0, null, "2026-09-29T10:00:00", 0)
    private fun snapshot(rows: List<ArrangementEntity>, nodes: List<NodeEntity> = emptyList()) =
        DataSnapshot(nodes, rows, emptyList(), emptyList(), ModeSettings(), 0)
    private fun all(rows: List<HistoryRow>): List<HistoryRow> = rows.flatMap { listOf(it) + all(it.children) }
    @Test fun maximumCountsTiesOnceAndDoesNotRewriteScores() {
        val rows = listOf(a("1", 2), a("2", 4), a("3", 4))
        assertEquals(10, balance(rows, emptyList()))
        assertEquals(4, balance(rows, emptyList(), listOf(SlotScorePolicy(today.toString(), "morning", "MAX"))))
        assertEquals(listOf(2,4,4), rows.map { it.score })
    }
    @Test fun maxHandlesNegativeZeroAndUnscored() {
        val policy = listOf(SlotScorePolicy(today.toString(), "morning", "MAX"))
        assertEquals(-1, dayScore(listOf(a("1", -2), a("2", -1), a("3")), today.toString(), policy))
        assertEquals(0, dayScore(listOf(a("1", -2), a("2", 0)), today.toString(), policy))
        assertEquals(0, dayScore(listOf(a("1")), today.toString(), policy))
    }
    @Test fun slotsAndDaysStaySeparateAndSpendUsesEffectiveBalance() {
        val rows = listOf(a("1",2), a("2",4), a("3",3).copy(slot="night"), a("4",5,days=-1))
        val policy = listOf(SlotScorePolicy(today.toString(),"morning","MAX"))
        assertEquals(7, dayScore(rows,today.toString(),policy))
        assertEquals(12, balance(rows,emptyList(),policy))
        assertEquals(SpendError.InsufficientBalance, validateSpend(13,"消费",balance(rows,emptyList(),policy)))
    }
    @Test fun thresholdIsStrictlyMoreThanTen() {
        for (count in listOf(9,10,11)) assertEquals(count == 11,
            "习惯" in qualifiedLooseNames((1..count).map { a("$it") },emptyList(),today))
    }
    @Test fun thresholdIncludesDay99ButExcludes100FutureAndBlank() {
        val base=(1..10).map { a("$it") }
        assertTrue("习惯" in qualifiedLooseNames(base+a("edge",days=-99),emptyList(),today))
        assertTrue(qualifiedLooseNames(base+a("old",days=-100)+a("future",days=1)+a("blank",record=" \n"),emptyList(),today).isEmpty())
    }
    @Test fun missingSourceCountsAsLooseButRealProjectDoesNot() {
        val rows=(1..11).map { a("$it",node="missing") }
        assertEquals(setOf("习惯"),qualifiedLooseNames(rows,listOf(n("real")),today))
        assertTrue(qualifiedLooseNames(rows,listOf(n("missing")),today).isEmpty())
    }
    @Test fun treeUsesIdentityAndIncludesUncompletedAncestors() {
        val p=projectHistory(snapshot(listOf(a("a",node="child"),a("b",node="other")),listOf(n("root"),n("child","root"),n("other"))),today)
        assertEquals(2,p.projects.size)
        assertEquals("child",p.projects.first { it.node?.id=="root" }.children.first().node?.id)
        assertEquals(2,all(p.projects).count { it.kind=="ARRANGEMENT" })
        assertFalse(all(p.projects).any { it.kind=="LOOSE" })
    }
    @Test fun thresholdDoesNotRemoveDateHistoryOrOldRowsFromQualifiedGroup() {
        val base=(1..10).map { a("$it") }
        assertTrue(projectHistory(snapshot(base),today).projects.isEmpty())
        assertEquals(10,all(projectHistory(snapshot(base),today).dates).count { it.kind=="ENTRY" })
        val p=projectHistory(snapshot(base+a("11")+a("old",days=-400)),today)
        assertEquals(12,all(p.projects).count { it.kind=="ARRANGEMENT" })
    }
    @Test fun hiddenParentAndPurgedRulesSuppressBothViewsWithoutChangingScores() {
        val s=snapshot(listOf(a("a",4,node="child")),listOf(n("root"),n("child","root")))
        val rule=HistorySuppression(historyKey("PROJECT","root"),"PROJECT","root","PURGED","root","2026-09-29T10:00:00Z","2026-09-29T10:00:00Z")
        val p=projectHistory(s.copy(suppressions=listOf(rule)),today)
        assertTrue(p.projects.isEmpty()); assertTrue(p.dates.isEmpty())
        assertEquals(4,balance(s.arrangements,s.spends,s.policies))
    }
    @Test fun capturedMemberStaysHiddenAfterRenameAndSourceDeletion() {
        val a=a("a",node="gone",title="new")
        val rule=HistorySuppression(historyKey("PROJECT","gone"),"PROJECT","gone","TRASH","old","2026-09-29T10:00:00Z","2026-09-29T10:00:00Z")
        val s=snapshot(listOf(a)).copy(suppressions=listOf(rule),members=listOf(HistorySuppressionMember(rule.scopeKey,"ARRANGEMENT",a.id)))
        assertTrue(projectHistory(s,today).dates.isEmpty())
    }
    @Test fun foldingDefaultsAndSavedExpansionAreIndependentOfExport() {
        val s=snapshot((1..11).map { a("$it") }+a("old",days=-400))
        val p=projectHistory(s,today); val root=p.projects.single()
        assertFalse(root.children.first { it.kind=="GROUP" && it.title.length==4 }.defaultExpanded)
        val time=all(p.projects).first { it.kind=="ARRANGEMENT" }
        assertFalse(time.canExpand)
        assertEquals(listOf(time), flattenHistory(listOf(time),mapOf(time.key to false)).map { it.first })
        val out=StringWriter(); assertEquals(12,historyExport(root,s,"normal",out).first)
        assertTrue(out.toString().contains("正文<br>第二行"))
    }
    @Test fun dividerOnlyAppearsWhenBothSectionsHaveContents() {
        val loose=(1..11).map { a("$it") }
        assertFalse(projectHistory(snapshot(loose),today).projects.any { it.kind=="DIVIDER" })
        val p=projectHistory(snapshot(loose+a("p",node="n"),listOf(n("n"))),today)
        assertEquals(listOf("PROJECT","DIVIDER","LOOSE"),p.projects.map { it.kind })
    }
    @Test fun newBackupRoundTripKeepsEmptySlotRulesAndPurgedMarkers() {
        val rule=HistorySuppression(historyKey("LOOSE","习惯"),"LOOSE","习惯","PURGED","习惯","2026-09-29T10:00:00Z","2026-09-29T10:00:00Z")
        val s=snapshot(emptyList()).copy(settings=ModeSettings(singleSlotScoreLimitEnabled=true,recordScoringEnabled=true),
            policies=listOf(SlotScorePolicy(today.toString(),"night","MAX")),suppressions=listOf(rule),
            expansions=listOf(HistoryExpansion(historyKey("loose","习惯"),false,"2026-09-29T10:00:00Z")))
        val f=java.io.File.createTempFile("v031", ".zip")
        try { BackupCodec.encode(f,s,"normal","manual","0.3.1",46); assertEquals(s,BackupCodec.decode(f).data) } finally { f.delete() }
    }
    @Test fun newBackupRejectsMissingPolicyWhileLegacyGetsSum() {
        val s=snapshot(listOf(a("a",3)))
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(policies=emptyList())) }
        val payload=BackupCodec.payload(s)
        payload.remove("policies"); payload.remove("suppressions"); payload.remove("members"); payload.remove("expansions")
        payload.getJSONObject("modeSettings").remove("recordScoringEnabled")
        payload.getJSONObject("modeSettings").remove("singleSlotScoreLimitEnabled")
        val old=BackupCodec.parse(payload,legacy=true)
        assertEquals("SUM",old.policies.single().rule)
        assertFalse(old.settings.singleSlotScoreLimitEnabled)
        assertThrows(Exception::class.java) { BackupCodec.parse(payload) }
    }
    @Test fun projectCompletionDateExportIsNoLongerAnAllowedEntryPoint() {
        val nodes=listOf(n("n").copy(completedAt=today.toString()))
        val s=snapshot(listOf(a("current",node="n"),a("old",days=-1,node="n")),nodes)
        val row=projectHistory(s,today).projects.single().copy(exportDate=today.toString())
        assertThrows(IllegalArgumentException::class.java) { historyExport(row,s,"normal",StringWriter()) }
    }
    @Test fun actualLegacyZipDecodesWithSumAndDefaultSettings() {
        val s=snapshot(listOf(a("a",3)))
        val f=java.io.File.createTempFile("legacy031", ".zip")
        try {
            BackupCodec.encode(f,s,"normal","manual","0.3.1",46)
            val manifest=BackupCodec.decode(f).manifest
            val payload=BackupCodec.payload(s)
            listOf("policies","suppressions","members","expansions").forEach { payload.remove(it); manifest.remove(it) }
            payload.getJSONObject("modeSettings").remove("recordScoringEnabled")
            payload.getJSONObject("modeSettings").remove("singleSlotScoreLimitEnabled")
            val bytes=payload.toString().toByteArray(Charsets.UTF_8)
            manifest.put("schemaVersion",3).put("settingsVersion",1).put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
            java.util.zip.ZipOutputStream(f.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                zip.putNextEntry(java.util.zip.ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
            }
            val restored=BackupCodec.decode(f).data
            assertEquals(s,restored); assertEquals("SUM",restored.policies.single().rule)
        } finally { f.delete() }
    }
}
