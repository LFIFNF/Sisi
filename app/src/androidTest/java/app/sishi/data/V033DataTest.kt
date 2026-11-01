package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.backup.BackupCodec
import app.sishi.data.backup.BackupService
import app.sishi.data.db.*
import app.sishi.data.session.*
import app.sishi.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

class V033DataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)
    private val date = "2026-10-07"
    private val stamp = "2026-10-07T10:00:00"
    private fun n(id: String, parent: String? = null, done: String? = null) = NodeEntity(id, parent, id, 0, done, stamp, 0)
    private fun a(id: String, day: String = date, score: Int? = null) = ArrangementEntity(id, day, "morning", "leaf", "leaf", score, null, stamp)
    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v033-${UUID.randomUUID()}"; val dir = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = app.getSharedPreferences("$prefix-$name", mode)
        }
        val dbs = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build() } }
        try { block(session) } finally { session.scope.cancel(); dbs.values.forEach { it.close() }; dir.deleteRecursively() }
    }
    private fun all(rows: List<HistoryRow>): List<HistoryRow> = rows.flatMap { listOf(it) + all(it.children) }

    @Test fun migrationElevenToTwelvePreservesUnknownAnchorSources() {
        val name = "v0422-migrate-${UUID.randomUUID()}"
        migration.createDatabase(name, 11).apply {
            execSQL("INSERT INTO recurrence(id,title,nodeId,kind,intervalCount,intervalUnit,weekdays,monthDays,months,createdAt,updatedAt,lastReminderAnchorDate,isPaused) VALUES('r','任务',NULL,'INTERVAL',3,'DAY','','','','$stamp','$stamp','$date',0)")
            close()
        }
        migration.runMigrationsAndValidate(name, 12, true, SishiDatabase.MIGRATION_11_12).apply {
            query("SELECT lastReminderAnchorDate,reminderAnchorSource FROM recurrence WHERE id='r'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(date, c.getString(0))
                assertTrue(c.isNull(1))
            }
            close()
        }
    }

    @Test fun migrationTwelveToThirteenPreservesUnknownWaitingDates() {
        val name = "v0423-migrate-${UUID.randomUUID()}"
        migration.createDatabase(name, 12).apply {
            execSQL("INSERT INTO recurrence(id,title,nodeId,kind,intervalCount,intervalUnit,weekdays,monthDays,months,createdAt,updatedAt,lastReminderAnchorDate,isPaused,reminderAnchorSource) VALUES('r','任务',NULL,'INTERVAL',3,'DAY','','','','$stamp','$stamp','$date',0,'SCHEDULED')")
            close()
        }
        migration.runMigrationsAndValidate(name, 13, true, SishiDatabase.MIGRATION_12_13).apply {
            query("SELECT reminderWaitingSince,reminderResetPending,reminderWaitingUnknown FROM recurrence WHERE id='r'").use { c ->
                assertTrue(c.moveToFirst())
                assertTrue(c.isNull(0))
                assertEquals(0, c.getInt(1))
                assertEquals(0, c.getInt(2))
            }
            close()
        }
    }

    @Test fun removingLastCurrentArrangementRestoresWaitingDate() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        val initial = today.minusDays(10)
        val recurrence = RecurrenceEntity("r", "任务", null, "INTERVAL", 30, "DAY", "", "", "", stamp, stamp,
            reminderWaitingSince = initial.toString())
        s.transaction(token) { s.database(token.mode).sishiDao().upsertRecurrence(recurrence) }
        val arrangement = a("scheduled", today.toString()).copy(nodeId = null, sourceRecurrenceId = "r")
        repository.atomic {
            repository.addArrangement(arrangement)
            repository.anchorIntervalReminder("r", today, ReminderAnchorSource.SCHEDULED)
        }
        assertEquals(initial.toString(), s.snapshot(token).arrangements.single().reminderWaitingSinceBefore)
        repository.deleteArrangement(arrangement.id)
        val result = s.snapshot(token).recurrences.single()
        assertEquals(initial.toString(), result.reminderWaitingSince)
        assertEquals("任务（已过13天）", result.reminderLabel(emptySet(), today.plusDays(3)))
    } }

    @Test fun multipleSchedulesAndDeleteUndoPreserveWaitingSnapshot() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        val initial = today.minusDays(10).toString()
        val recurrence = RecurrenceEntity("r", "任务", null, "INTERVAL", 30, "DAY", "", "", "", stamp, stamp,
            reminderWaitingSince = initial)
        s.transaction(token) { s.database(token.mode).sishiDao().upsertRecurrence(recurrence) }
        val first = a("first", today.toString()).copy(nodeId = null, sourceRecurrenceId = "r", createdAt = "2026-10-01T10:00:00")
        val second = first.copy(id = "second", createdAt = "2026-10-02T10:00:00")
        for (arrangement in listOf(first, second)) {
            repository.atomic {
                repository.addArrangement(arrangement)
                repository.anchorIntervalReminder("r", today, ReminderAnchorSource.SCHEDULED)
            }
        }
        assertTrue(s.snapshot(token).arrangements.all { it.reminderWaitingSinceBefore == initial })
        repository.deleteArrangement("first")
        assertEquals("SCHEDULED", s.snapshot(token).recurrences.single().reminderAnchorSource)
        val beforeDelete = s.snapshot(token)
        val undo = requireNotNull(repository.deleteArrangementUndoable("second"))
        assertEquals(initial, s.snapshot(token).recurrences.single().reminderWaitingSince)
        repository.restoreArrangementDelete(undo)
        assertEquals(beforeDelete.arrangements, s.snapshot(token).arrangements)
        assertEquals(beforeDelete.recurrences, s.snapshot(token).recurrences)
    } }

    @Test fun fixedDismissalAndPauseRestartWaitingWithoutChangingCycle() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        val recurrence = RecurrenceEntity("r", "任务", null, "WEEKLY", 1, "DAY", "1", "", "", stamp, stamp,
            reminderWaitingSince = today.minusDays(7).toString())
        s.transaction(token) { s.database(token.mode).sishiDao().upsertRecurrence(recurrence) }
        repository.dismissFixedReminders(setOf("r"))
        assertTrue(s.snapshot(token).recurrences.single().reminderResetPending)
        repository.restartVisibleReminders()
        assertEquals(today.toString(), s.snapshot(token).recurrences.single().reminderWaitingSince)
        repository.setRecurrencePaused("r", true)
        repository.setRecurrencePaused("r", false)
        assertEquals(today.toString(), s.snapshot(token).recurrences.single().reminderWaitingSince)
    } }

    @Test fun editingRepeatRuleKeepsExistingWaitingStart() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        val recurrence = RecurrenceEntity("r", "任务", null, "INTERVAL", 3, "DAY", "", "", "", stamp, stamp,
            lastReminderAnchorDate = today.minusDays(10).toString(), reminderAnchorSource = "DISMISSED")
        s.transaction(token) { s.database(token.mode).sishiDao().upsertRecurrence(recurrence) }
        repository.saveRecurrence(recurrence.copy(kind = "WEEKLY", weekdays = "1"))
        assertEquals(today.minusDays(7).toString(), s.snapshot(token).recurrences.single().reminderWaitingSince)
    } }

    @Test fun restoringProjectRestartsItsReminderWaitingDate() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        repository.addNode(n("root").copy(status = "PAUSED"))
        val recurrence = RecurrenceEntity("r", "任务", "root", "INTERVAL", 3, "DAY", "", "", "", stamp, stamp,
            reminderWaitingSince = today.minusDays(10).toString())
        s.transaction(token) { s.database(token.mode).sishiDao().upsertRecurrence(recurrence) }
        assertTrue(repository.setTopicStatus("root", ProjectStatus.ACTIVE))
        assertEquals(today.toString(), s.snapshot(token).recurrences.single().reminderWaitingSince)
    } }

    @Test fun recurrenceAnchorSourceTracksScheduleDismissAndRemoval() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val recurrence = RecurrenceEntity("r", "任务", null, "INTERVAL", 3, "DAY", "", "", "", stamp, stamp)
        val arrangement = a("scheduled").copy(nodeId = null, sourceRecurrenceId = "r")
        repository.saveRecurrence(recurrence)
        repository.atomic {
            repository.addArrangement(arrangement)
            repository.anchorIntervalReminder("r", LocalDate.parse(date), ReminderAnchorSource.SCHEDULED)
        }
        assertEquals("SCHEDULED", s.snapshot(token).recurrences.single().reminderAnchorSource)
        s.transaction(token) { s.database(token.mode).sishiDao().deleteArrangements(listOf(arrangement.id)) }
        val silentlyRemoved = s.snapshot(token).recurrences.single()
        assertEquals("已安排，下次将在10月10日添加提醒", silentlyRemoved.reminderStatus(emptySet(), LocalDate.parse(date).plusDays(1), false))

        repository.addArrangement(arrangement)
        repository.deleteArrangement(arrangement.id)
        val removed = s.snapshot(token).recurrences.single()
        assertEquals("DISMISSED", removed.reminderAnchorSource)
        assertNull(removed.lastReminderAnchorDate)
        assertEquals("提醒已被忽略", removed.reminderStatus(emptySet(), LocalDate.parse(date), false))
        repository.anchorIntervalReminder("r", LocalDate.parse(date), ReminderAnchorSource.DISMISSED)
        assertEquals("提醒已被忽略，下次将在10月10日添加提醒",
            s.snapshot(token).recurrences.single().reminderStatus(emptySet(), LocalDate.parse(date), false))
    } }

    @Test fun ignoredReminderIsCommittedAndOldArrangementDeletionDoesNotEraseIt() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        val today = logicalToday(nightBelongsToPrevious = s.settings.value.nightBelongsToPrevious)
        val recurrence = RecurrenceEntity("r", "任务", null, "WEEKLY", 1, "DAY", "1", "", "", stamp, stamp,
            lastReminderAnchorDate = today.minusDays(8).toString(), reminderAnchorSource = "SCHEDULED",
            reminderWaitingSince = today.minusDays(7).toString())
        val old = a("old", today.toString()).copy(nodeId = null, sourceRecurrenceId = "r")
        s.transaction(token) {
            s.database(token.mode).sishiDao().upsertRecurrence(recurrence)
            s.database(token.mode).sishiDao().insertArrangement(old)
        }
        repository.dismissRecurrenceReminder("r", today)
        val ignored = s.snapshot(token).recurrences.single()
        assertEquals("IGNORED", ignored.reminderAnchorSource)
        assertEquals(today.toString(), ignored.lastReminderAnchorDate)
        repository.deleteArrangement(old.id)
        val afterRemoval = s.snapshot(token).recurrences.single()
        assertEquals(ignored.lastReminderAnchorDate, afterRemoval.lastReminderAnchorDate)
        assertTrue(IgnoreReminderSnapshot.decode(afterRemoval.reminderIgnoreSnapshot!!).conflict)

        val selected = old.copy(id = "selected")
        repository.atomic {
            repository.addArrangement(selected)
            repository.anchorIntervalReminder("r", today, ReminderAnchorSource.SCHEDULED)
        }
        val scheduled = s.snapshot(token).recurrences.single()
        assertEquals("SCHEDULED", scheduled.reminderAnchorSource)
        assertEquals("任务（已安排）", scheduled.reminderLabel(setOf("r"), today))
        try {
            repository.dismissRecurrenceReminder("r", today)
            fail("安排变更后不能撤销忽略")
        } catch (_: app.sishi.data.repo.DataOpException) { }
        val afterDismiss = s.snapshot(token)
        assertEquals(listOf(selected.id), afterDismiss.arrangements.map { it.id })
        assertEquals(scheduled, afterDismiss.recurrences.single())
    } }

    @Test fun ignoringMissingReminderReportsError() = runBlocking { isolated { s ->
        val repository = s.repository(s.state.value)
        try {
            repository.dismissRecurrenceReminder("missing", LocalDate.parse(date))
            fail("missing reminder must report an error")
        } catch (_: app.sishi.data.repo.DataOpException) {}
    } }

    @Test fun missingRecurrenceRollsBackArrangementTransaction() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        try {
            repository.atomic {
                repository.addArrangement(a("orphan").copy(nodeId = null, sourceRecurrenceId = "missing"))
                repository.anchorIntervalReminder("missing", LocalDate.parse(date), ReminderAnchorSource.SCHEDULED)
            }
            fail("missing recurrence must reject the transaction")
        } catch (_: app.sishi.data.repo.DataOpException) {
        }
        assertTrue(s.snapshot(token).arrangements.isEmpty())
    } }

    @Test fun migrationFourToFiveBackfillsPathsAndCompletionWithoutTouchingSix() {
        val name = "v033-migrate-${UUID.randomUUID()}"
        migration.createDatabase(name, 4).apply {
            execSQL("INSERT INTO node VALUES('root',NULL,'学习',0,NULL,'$stamp',0)")
            execSQL("INSERT INTO node VALUES('leaf','root','听力',0,'$date','$stamp',0)")
            execSQL("INSERT INTO arrangement VALUES('a','$date','morning','听力','leaf',6,NULL,'$stamp',0,'正文')")
            close()
        }
        migration.runMigrationsAndValidate(name, 5, true, SishiDatabase.MIGRATION_4_5).apply {
            query("SELECT sourcePath,score,record FROM arrangement").use { c ->
                assertTrue(c.moveToFirst()); assertEquals(listOf("学习", "听力"), decodeSource(c.getString(0)).map { it.name }); assertEquals(6, c.getInt(1)); assertEquals("正文", c.getString(2))
            }
            query("SELECT sourcePath,completedAt FROM node_completion").use { c -> assertEquals(1, c.count); c.moveToFirst(); assertEquals(date, c.getString(1)); assertEquals("leaf", decodeSource(c.getString(0)).last().id) }
            close()
        }
    }
    @Test fun deletionPreservesRecordAndStandaloneCompletionAndUndoDoesNotDuplicate() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root")); r.addNode(n("leaf", "root")); r.addNode(n("standalone", "root", date))
        r.addArrangement(a("record", "2026-10-06").copy(record = "正文"))
        val before = s.snapshot(token); val deleted = r.deleteNode("root")!!
        val after = s.snapshot(token); assertTrue(after.nodes.isEmpty()); assertEquals(before.arrangements, after.arrangements)
        assertEquals(1, all(projectHistory(after, LocalDate.parse(date)).dates).count { it.completion != null })
        r.restoreNodeDelete(deleted)
        assertEquals(before.arrangements, s.snapshot(token).arrangements)
        assertEquals(1, all(projectHistory(s.snapshot(token), LocalDate.parse(date)).dates).count { it.completion != null })
    } }
    @Test fun deletingNodeUndoRestoresItsRecurrenceAtomically() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root"))
        val recurrence = RecurrenceEntity(
            "repeat-root", "root", "root", "WEEKLY", 1, "DAY", "1,3", "", "",
            "2026-10-01T00:00:00Z", "2026-10-02T00:00:00Z"
        )
        r.saveRecurrence(recurrence)
        val savedRecurrence = s.snapshot(token).recurrences.single()
        val deleted = r.deleteNode("root")!!
        assertEquals(listOf(savedRecurrence), deleted.recurrences)
        assertTrue(s.snapshot(token).recurrences.isEmpty())
        r.restoreNodeDelete(deleted)
        assertEquals(listOf(savedRecurrence), s.snapshot(token).recurrences)
    } }
    @Test fun deletingNodeUndoRejectsConflictingNewRecurrenceWithoutPartialRestore() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root"))
        val recurrence = RecurrenceEntity(
            "repeat-root", "root", "root", "INTERVAL", 1, "DAY", "", "", "",
            "2026-10-01T00:00:00Z", "2026-10-02T00:00:00Z"
        )
        r.saveRecurrence(recurrence)
        val deleted = r.deleteNode("root")!!
        r.addNode(n("root"))
        val replacement = recurrence.copy(id = "new-repeat", title = "newer")
        r.saveRecurrence(replacement)
        val beforeUndo = s.snapshot(token)
        try {
            r.restoreNodeDelete(deleted)
            fail("conflicting recurrence should reject undo")
        } catch (_: app.sishi.data.repo.DataOpException) {
        }
        assertEquals(beforeUndo, s.snapshot(token))
    } }
    @Test fun collapsedUpdateCannotOverwriteNodeAndStaleEditorsAreRejected() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root"))
        val originalNode = r.snapshotNodes().single()
        val beforeCollapse = s.snapshot(token).revision
        assertTrue(r.updateNodeCollapsed("root", 1))
        val collapsed = s.snapshot(token)
        assertEquals(beforeCollapse, collapsed.revision)
        assertEquals("root", collapsed.nodes.single().name)
        assertEquals(1, collapsed.nodes.single().collapsed)
        try {
            r.updateNode(originalNode.copy(name = "旧快照改名"), baseline = originalNode)
            fail("stale node edit should be rejected")
        } catch (_: app.sishi.data.repo.DataOpException) {
        }
        assertEquals("root", r.snapshotNodes().single().name)

        val arrangement = ArrangementEntity("edit", date, "morning", "任务", null, 2, null, stamp)
        r.addArrangement(arrangement)
        val baseline = r.snapshotArrangements().single()
        r.updateArrangement(baseline.copy(slot = "night"))
        val newer = r.snapshotArrangements().single()
        try {
            r.editArrangement(baseline.copy(title = "旧标题"), baseline)
            fail("stale arrangement edit should be rejected")
        } catch (_: app.sishi.data.repo.DataOpException) {
        }
        assertEquals(newer, r.snapshotArrangements().single())
    } }
    @Test fun invalidRecurrenceBackupIsRejectedBeforeReplacingCurrentData() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root"))
        r.addArrangement(a("keep").copy(nodeId = null))
        val before = s.snapshot(token)
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("sishi-invalid-recurrence", ".zip", app.cacheDir)
        try {
            BackupCodec.encode(file, before, token.mode, "manual", "0.4.6", 62)
            val backup = BackupCodec.decode(file)
            val payload = BackupCodec.payload(backup.data).put(
                "recurrences",
                JSONArray().put(JSONObject().apply {
                    put("id", "orphan")
                    put("title", "孤立规则")
                    put("nodeId", "missing-node")
                    put("kind", "INTERVAL")
                    put("intervalCount", 1)
                    put("intervalUnit", "DAY")
                    put("weekdays", "")
                    put("monthDays", "")
                    put("months", "")
                    put("createdAt", stamp)
                    put("updatedAt", stamp)
                })
            )
            val bytes = payload.toString().toByteArray(Charsets.UTF_8)
            val manifest = backup.manifest
                .put("payloadBytes", bytes.size)
                .put("payloadSha256", BackupCodec.hash(bytes))
                .put("recurrences", 1)
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("payload.json"))
                zip.write(bytes)
                zip.closeEntry()
            }
            val fingerprint = BackupCodec.hash(file.readBytes())
            try {
                BackupService(s).restore(token, file, fingerprint)
                fail("invalid recurrence reference should reject restore")
            } catch (_: IllegalArgumentException) {
            }
            assertEquals(before, s.snapshot(token))
        } finally {
            file.delete()
        }
    } }
    @Test fun completionUndoRestoresOriginalDatesAndCancelledFutureArrangement() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root")); r.addNode(n("leaf", "root")); r.addNode(n("already", "root", "2026-10-01"))
        r.addArrangement(a("today", score = 6)); r.addArrangement(a("future", "2026-10-10", 4))
        val before = s.snapshot(token); val undo = r.completeNodeUndoable("root", date)!!
        assertEquals(listOf("today"), s.snapshot(token).arrangements.map { it.id }); assertEquals(6, r.snapshotBalance())
        assertTrue(r.undoOperation(undo)); val restored = s.snapshot(token)
        assertEquals(before.nodes.toSet(), restored.nodes.toSet()); assertEquals(before.arrangements, restored.arrangements)
        assertEquals(before.completions, restored.completions); assertEquals(10, r.snapshotBalance())
        assertFalse(r.undoOperation(undo))
    } }
    @Test fun completionUndoRejectsLaterScoreEditAtomically() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root")); r.addNode(n("leaf", "root")); r.addArrangement(a("a", score = 6))
        val undo = r.completeNodeUndoable("root", date)!!
        r.updateArrangement(s.snapshot(token).arrangements.single().copy(score = 5))
        val changed = s.snapshot(token)
        assertFalse(r.undoOperation(undo)); assertEquals(changed, s.snapshot(token))
    } }
    @Test fun addUndoIsPerSubmissionAndRefusesLaterDependents() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root"))
        val first = r.addNodeUndoable(n("first", "root"), false)
        val second = r.addNodeUndoable(n("second", "root").copy(sortIndex = 1), false)
        assertTrue(r.undoOperation(first)); assertEquals(setOf("root", "second"), s.snapshot(token).nodes.map { it.id }.toSet())
        assertTrue(r.undoOperation(second))
        val third = r.addNodeUndoable(n("third", "root"), false)
        r.addNode(n("dependent", "third")); val later = s.snapshot(token)
        assertFalse(r.undoOperation(third)); assertEquals(later, s.snapshot(token))
    } }
    @Test fun oldSixSurvivesEditingAndPathsFreezeThroughRenameAndMove() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root")); r.addNode(n("leaf", "root")); r.addArrangement(a("a", score = 6).copy(record = "原文"))
        val original = s.snapshot(token).arrangements.single()
        r.editArrangement(original.copy(record = "改正文", slot = "night"), original)
        val root = r.snapshotNodes().first { it.id == "root" }
        r.updateNode(root.copy(name = "新主题"), baseline = root); r.reorderNode("leaf", null, null)
        val saved = s.snapshot(token).arrangements.single()
        assertEquals(6, saved.score); assertEquals(original.sourcePath, saved.sourcePath)
        r.editArrangement(saved.copy(score = 5), saved); assertEquals(5, s.snapshot(token).arrangements.single().score)
    } }
    @Test fun deletedCompletionCanBeCancelledAndOldSessionCannotUndo() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root", done = date)); r.deleteNode("root")
        val e = s.snapshot(token).completions.single(); r.cancelCompletion(e.id)
        assertTrue(projectHistory(s.snapshot(token), LocalDate.parse(date)).dates.isEmpty())
        val undo = r.addNodeUndoable(n("new"), false)
        s.replace(token, s.snapshot(token))
        try { r.undoOperation(undo); fail("old session must be rejected") } catch (_: CancellationException) { }
    } }
    @Test fun migrationTwoThroughFivePreservesMissingSourceAndLegacyScore() {
        val name = "v033-migrate-two-${UUID.randomUUID()}"
        migration.createDatabase(name, 2).apply {
            execSQL("INSERT INTO arrangement VALUES('a','$date','night','原任务','missing',6,NULL,'$stamp',1)"); close()
        }
        migration.runMigrationsAndValidate(name, 5, true, SishiDatabase.MIGRATION_2_3, SishiDatabase.MIGRATION_3_4, SishiDatabase.MIGRATION_4_5).apply {
            query("SELECT title,score,nodeId,sourcePath FROM arrangement").use { c -> c.moveToFirst(); assertEquals("原任务", c.getString(0)); assertEquals(6, c.getInt(1)); assertEquals("missing", c.getString(2)); assertEquals("", c.getString(3)) }
            query("SELECT rule FROM slot_score_policy").use { c -> c.moveToFirst(); assertEquals("SUM", c.getString(0)) }; close()
        }
    }
    @Test fun cancelledDeletedEventStaysCancelledWhenDeletionIsUndone() = runBlocking { isolated { s ->
        val token = s.state.value; val r = s.repository(token)
        r.addNode(n("root", done = date)); val deletion = r.deleteNode("root")!!
        r.cancelCompletion(s.snapshot(token).completions.single().id)
        r.restoreNodeDelete(deletion)
        assertNull(s.snapshot(token).nodes.single().completedAt)
        assertTrue(projectHistory(s.snapshot(token), LocalDate.parse(date)).dates.isEmpty())
        r.completeNode("root", date)
        assertEquals(date, s.snapshot(token).completions.single().completedAt)
    } }

}
