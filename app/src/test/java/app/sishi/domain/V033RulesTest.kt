package app.sishi.domain

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import app.sishi.data.backup.BackupCodec
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.io.File
import java.io.StringWriter

class V033RulesTest {
    private val date = "2026-10-07"
    private val timestamp = "2026-10-07T10:00:00"
    private val nodes = listOf(NodeEntity("root", null, "学习", 0, null, timestamp, 0),
        NodeEntity("middle", "root", "英语", 0, null, timestamp, 0), NodeEntity("leaf", "middle", "听力", 0, null, timestamp, 0))
    private fun a(id: String = "a") = ArrangementEntity(id, date, "morning", "听力", "leaf", 6, null, timestamp, record = "正文\n第二行")
    private fun snap(arr: List<ArrangementEntity> = listOf(a()), ns: List<NodeEntity> = nodes) =
        DataSnapshot(ns, arr, emptyList(), emptyList(), ModeSettings(), 0)
    private fun flatten(rows: List<HistoryRow>): List<HistoryRow> = rows.flatMap { listOf(it) + flatten(it.children) }

    @Test fun deletedSourceKeepsPathAndOriginalProjectBranchBelowLooseThreshold() {
        val s = withSourceSnapshots(snap()).copy(nodes = emptyList())
        val p = projectHistory(s, LocalDate.parse(date))
        assertEquals(listOf("学习", "英语", "听力"), flatten(p.projects).filter { it.kind == "PROJECT" }.map { it.title })
        assertEquals("学习 / 英语", flatten(p.dates).single { it.kind == "ENTRY" }.subtitle)
        assertEquals("听力 - 英语 - 学习", todaySourceLabel(s.arrangements.single(), emptyList()))
        assertEquals(1, flatten(p.projects).count { it.arrangement != null })
        val out = StringWriter(); historyExport(p.projects.single(), s, "normal", out)
        assertTrue(out.toString().contains("学习 / 英语 / 听力"))
        assertTrue(out.toString().contains("| 6 |"))
    }
    @Test fun historyFreezesNamesAndMovesWhileUnrecordedScheduleTracksCurrentPath() {
        val original = withSourceSnapshots(snap(listOf(a(), a("pending").copy(record = "", score = null))))
        val changed = original.copy(nodes = nodes.map { if (it.id == "leaf") it.copy(parentId = "root", name = "新听力") else it })
        val updated = withSourceSnapshots(changed)
        assertEquals(original.arrangements.first().sourcePath, updated.arrangements.first().sourcePath)
        assertEquals(listOf("学习", "新听力"), decodeSource(updated.arrangements.last().sourcePath).map { it.name })
        assertEquals("新听力 - 学习", todaySourceLabel(updated.arrangements.first(), updated.nodes))
    }
    @Test fun deletionProtectsPastCompletedScoredAndRecordedFuture() {
        val rows = listOf(a("past").copy(date = "2026-10-06", record = "", score = null),
            a("record").copy(date = "2026-10-08", score = null),
            a("complete").copy(date = "2026-10-08", record = "", score = null, completedAt = date),
            a("score").copy(date = "2026-10-08", record = ""),
            a("cancel").copy(date = "2026-10-08", record = "", score = null))
        assertEquals(listOf("cancel"), deleteNodePlan(nodes, rows, "root", date).arrangementIdsToDelete)
    }
    @Test fun standaloneCompletionSurvivesDeletionAndIsDeduplicatedAgainstArrangements() {
        val completed = nodes.map { if (it.id == "leaf") it.copy(completedAt = date) else it }
        val s = withSourceSnapshots(snap(emptyList(), completed)).copy(nodes = emptyList())
        val p = projectHistory(s, LocalDate.parse(date))
        assertEquals(1, flatten(p.dates).count { it.completion != null })
        val out = StringWriter(); assertEquals(0 to 1, historyExport(p.dates.single(), s, "normal", out))
        assertTrue(out.toString().contains("学习 / 英语 / 听力"))
        val paired = s.copy(arrangements = listOf(a().copy(completedAt = date, sourcePath = s.completions.single().sourcePath)))
        assertEquals(0, flatten(projectHistory(paired, LocalDate.parse(date)).dates).count { it.completion != null })
    }
    @Test fun missingLegacySourceIsExplicitAndSnapshotSupportsUnicodeSeparators() {
        assertEquals("来源信息缺失", sourceLabel("", "missing"))
        val path = listOf(SourcePart("a:/", "主题 / \"甲\""), SourcePart("b", "中文\n子级"))
        assertEquals(path, decodeSource(encodeSource(path)))
        assertThrows(IllegalArgumentException::class.java) { decodeSource("[{\"id\":1,\"name\":\"x\"}]") }
    }
    @Test fun sameNamesWithDifferentIdsDoNotMerge() {
        val source = encodeSource(sourceChain(nodes, "leaf"))
        val other = encodeSource(sourceChain(nodes.map { it.copy(id = it.id + "2", parentId = it.parentId?.plus("2")) }, "leaf2"))
        val s = snap(listOf(a().copy(sourcePath = source), a("b").copy(nodeId = "leaf2", sourcePath = other)), emptyList())
        val p = projectHistory(s, LocalDate.parse(date))
        assertEquals(2, p.projects.size)
        assertEquals(2, flatten(p.projects).count { it.arrangement != null })
    }
    @Test fun hiddenDeletedAncestorCoversBothArrangementsAndCompletionEvents() {
        val original = withSourceSnapshots(snap(ns = nodes.map { if (it.id == "middle") it.copy(completedAt = date) else it })).copy(nodes = emptyList())
        val rule = HistorySuppression(historyKey("PROJECT", "root"), "PROJECT", "root", "TRASH", "学习", "2026-10-07T00:00:00Z", "2026-10-07T00:00:00Z")
        val members = matchingMembers(rule, original.nodes, original.arrangements, original.completions)
        assertTrue(members.any { it.memberType == "ARRANGEMENT" }); assertTrue(members.any { it.memberType == "COMPLETION" })
        assertTrue(projectHistory(original.copy(suppressions = listOf(rule)), LocalDate.parse(date)).dates.isEmpty())
    }
    @Test fun snapshotAndCompletionBackupRoundTripRetainsSixAndCancelledEvents() {
        val s = withSourceSnapshots(snap(ns = nodes.map { if (it.id == "middle") it.copy(completedAt = date) else it })).copy(nodes = emptyList())
        val file = File.createTempFile("v033", ".zip")
        try { BackupCodec.encode(file, s, "test", "manual", "0.3.3", 48); assertEquals(s, BackupCodec.decode(file).data) }
        finally { file.delete() }
    }
    @Test fun positiveChoicesExcludeSixButLegacyDataStillValid() {
        assertEquals(listOf(1,2,3,4,5), selectablePositiveScores)
        BackupCodec.validate(withSourceSnapshots(snap()))
        assertEquals(6, balance(snap().arrangements, emptyList()))
    }
    @Test fun undoRejectsChangedScoreAndNewDependentButAcceptsUnrelatedData() {
        val before = OperationState(nodes, listOf(a()), emptyList())
        val after = before.copy(nodes = nodes.map { it.copy(completedAt = date) }, arrangements = emptyList())
        val undo = OperationUndo(before, after)
        assertTrue(canUndoOperation(undo, after))
        assertFalse(canUndoOperation(undo, after.copy(arrangements = listOf(a().copy(score = 5)))))
        assertFalse(canUndoOperation(undo, after.copy(nodes = after.nodes + NodeEntity("new", "leaf", "后来", 0, null, timestamp, 0))))
        assertTrue(canUndoOperation(undo, after.copy(arrangements = listOf(a("unrelated").copy(nodeId = null)))))
    }
    @Test fun actualSchemaFourBackupBackfillsSourceAndCompletion() {
        val old = snap(ns = nodes.map { if (it.id == "middle") it.copy(completedAt = date) else it })
        val file = File.createTempFile("v033-old", ".zip")
        try {
            BackupCodec.encode(file, old, "normal", "manual", "0.3.2", 47)
            val manifest = BackupCodec.decode(file).manifest
            val payload = BackupCodec.payload(old)
            payload.remove("completions"); manifest.remove("completions")
            val rows = payload.getJSONArray("arrangements")
            (0 until rows.length()).forEach { rows.getJSONObject(it).remove("sourcePath") }
            val bytes = payload.toString().toByteArray(Charsets.UTF_8)
            manifest.put("schemaVersion", 4).put("payloadBytes", bytes.size).put("payloadSha256", BackupCodec.hash(bytes))
            java.util.zip.ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                zip.putNextEntry(java.util.zip.ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
            }
            val restored = BackupCodec.decode(file).data
            assertEquals(6, restored.arrangements.single().score)
            assertEquals(listOf("学习", "英语", "听力"), decodeSource(restored.arrangements.single().sourcePath).map { it.name })
            assertEquals(1, restored.completions.size)
        } finally { file.delete() }
    }
    @Test fun deletedProjectRetainsExistingFoldIdentityAndCompletionDate() {
        val s = withSourceSnapshots(snap(ns = nodes.map { if (it.id == "middle") it.copy(completedAt = date) else it }))
        val before = projectHistory(s, LocalDate.parse(date)).projects
        val after = projectHistory(s.copy(nodes = emptyList()), LocalDate.parse(date)).projects
        assertEquals(before.single().key, after.single().key)
        assertEquals(date, flatten(after).first { it.completion != null }.completion!!.completedAt)
    }

}
