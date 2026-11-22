package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.backup.BackupCodec
import app.sishi.data.db.*
import app.sishi.data.repo.DataOpException
import app.sishi.data.session.DataSession
import app.sishi.domain.*
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class V0428IgnoreToggleDataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2026, 11, 2)
    private val stamp = "2026-11-02T10:00:00"
    private fun rule() = RecurrenceEntity("r", "任务", null, "INTERVAL", 30, "DAY", "", "", "", stamp, stamp,
        lastReminderAnchorDate = "2026-11-01", reminderAnchorSource = "SCHEDULED")
    private fun arrangement(id: String) = ArrangementEntity(id, "2026-11-01", "morning", "任务", null, null, null, stamp,
        sourceRecurrenceId = "r")

    private suspend fun isolated(block: suspend (DataSession, () -> DataSession, File) -> Unit) {
        val prefix = "ignore-test-${UUID.randomUUID()}"
        val dir = File(app.filesDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val sessions = mutableListOf<DataSession>()
        val databases = mutableListOf<SishiDatabase>()
        fun open(): DataSession {
            val db = Room.databaseBuilder(app, SishiDatabase::class.java, prefix).build()
            databases += db
            return DataSession(context) { db }.also { sessions += it }
        }
        try { block(open(), ::open, dir) }
        finally {
            sessions.forEach { it.scope.cancel() }
            databases.forEach { it.close() }
            app.deleteDatabase(prefix)
            app.deleteSharedPreferences("$prefix-sishi_prefs")
            app.deleteSharedPreferences("$prefix-sishi_device")
            dir.deleteRecursively()
        }
    }

    @Test fun migrationPreservesLegacyIgnoredWithoutSnapshot() {
        val name = "ignore-migration-${UUID.randomUUID()}"
        try {
            migration.createDatabase(name, 15).apply {
                execSQL("INSERT INTO recurrence(id,title,nodeId,kind,createdAt,updatedAt,lastReminderAnchorDate,reminderAnchorSource) VALUES('r','任务',NULL,'INTERVAL','$stamp','$stamp','2026-11-02','IGNORED')")
                close()
            }
            migration.runMigrationsAndValidate(name, 16, true, SishiDatabase.MIGRATION_15_16).apply {
                query("SELECT reminderIgnoreSnapshot, reminderAnchorSource FROM recurrence WHERE id='r'").use {
                    assertTrue(it.moveToFirst()); assertTrue(it.isNull(0)); assertEquals("IGNORED", it.getString(1))
                }
                close()
            }
        } finally { app.deleteDatabase(name) }
    }

    @Test fun toggleSurvivesReopenAndBackupAndRestoresScheduledCycle() = runBlocking {
        isolated { first, open, dir ->
            val token = first.state.value
            first.transaction(token) {
                first.database().sishiDao().upsertRecurrence(rule())
                first.database().sishiDao().insertArrangement(arrangement("a"))
            }
            first.repository(token).dismissRecurrenceReminder("r", today)
            val ignored = first.snapshot(token)
            assertNotNull(ignored.recurrences.single().reminderIgnoreSnapshot)
            val file = File(dir, "snapshot.zip")
            BackupCodec.encode(file, ignored, "normal", "manual", "0.4.28", 84)
            val second = open()
            val secondToken = second.state.value
            assertEquals(ignored.recurrences, second.snapshot(secondToken).recurrences)
            second.repository(secondToken).dismissRecurrenceReminder("r", today)
            assertEquals(rule(), second.snapshot(secondToken).recurrences.single())
            second.replace(secondToken, BackupCodec.decode(file).data)
            val restoredToken = second.state.value
            second.repository(restoredToken).dismissRecurrenceReminder("r", today)
            assertEquals(rule(), second.snapshot(restoredToken).recurrences.single())
            assertTrue(rule().isScheduledForCurrentCycle(setOf("r"), today))
        }
    }

    @Test fun legacyToggleAndConflictChangesAreAtomic() = runBlocking {
        isolated { session, _, _ ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            val repo = session.repository(token)
            session.transaction(token) { dao.upsertRecurrence(rule().copy(lastReminderAnchorDate = today.toString(), reminderAnchorSource = "IGNORED")) }
            repo.dismissRecurrenceReminder("r", today)
            assertEquals(today.toString(), session.snapshot(token).recurrences.single().reminderWaitingSince)
            repo.dismissRecurrenceReminder("r", today)
            repo.addArrangement(arrangement("new"))
            val changed = session.snapshot(token)
            try { repo.dismissRecurrenceReminder("r", today); fail("应拒绝覆盖后续安排") }
            catch (_: DataOpException) { }
            assertEquals(changed, session.snapshot(token))
        }
    }

    @Test fun undoWaitingForAnotherWriteSeesTheCommittedConflict() = runBlocking {
        isolated { session, _, _ ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            val repo = session.repository(token)
            session.transaction(token) {
                dao.upsertRecurrence(rule())
                dao.insertArrangement(arrangement("a"))
            }
            repo.dismissRecurrenceReminder("r", today)
            coroutineScope {
                val edited = CompletableDeferred<Unit>()
                val commit = CompletableDeferred<Unit>()
                val writer = async {
                    session.transaction(token) {
                        dao.updateArrangement(arrangement("a").copy(date = today.toString()))
                        edited.complete(Unit)
                        commit.await()
                    }
                }
                edited.await()
                val undo = async(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { repo.dismissRecurrenceReminder("r", today) }
                }
                val waitedForWriter = !undo.isCompleted
                commit.complete(Unit)
                writer.await()
                assertTrue(waitedForWriter)
                assertTrue(undo.await().exceptionOrNull() is DataOpException)
            }
            val committed = session.snapshot(token)
            assertEquals(today.toString(), committed.arrangements.single().date)
            assertTrue(IgnoreReminderSnapshot.decode(requireNotNull(committed.recurrences.single().reminderIgnoreSnapshot)).conflict)
            assertEquals(committed, session.data.value)
        }
    }

    @Test fun editsPauseAndArrangementRemovalPreventUnsafeRestore() = runBlocking {
        isolated { session, _, _ ->
            var token = session.state.value
            val dao = session.database().sishiDao()
            var repo = session.repository(token)
            session.transaction(token) { dao.upsertRecurrence(rule()); dao.insertArrangement(arrangement("a")) }
            repo.dismissRecurrenceReminder("r", today)
            repo.saveRecurrence(rule().copy(intervalCount = 10))
            val edited = session.snapshot(token)
            try { repo.dismissRecurrenceReminder("r", today); fail("应拒绝覆盖规则编辑") } catch (_: DataOpException) { }
            assertEquals(edited, session.snapshot(token))
            session.replace(token, session.snapshot(token).copy(recurrences = listOf(rule())))
            token = session.state.value; repo = session.repository(token)
            repo.dismissRecurrenceReminder("r", today)
            repo.setRecurrencePaused("r", true)
            repo.setRecurrencePaused("r", false)
            val resumed = session.snapshot(token)
            try { repo.dismissRecurrenceReminder("r", today); fail("应拒绝覆盖暂停恢复") } catch (_: DataOpException) { }
            assertEquals(resumed, session.snapshot(token))
            session.replace(token, session.snapshot(token).copy(recurrences = listOf(rule())))
            token = session.state.value; repo = session.repository(token)
            repo.dismissRecurrenceReminder("r", today)
            repo.deleteArrangement("a")
            val removed = session.snapshot(token)
            try { repo.dismissRecurrenceReminder("r", today); fail("应拒绝覆盖安排删除") } catch (_: DataOpException) { }
            assertEquals(removed, session.snapshot(token))
        }
    }

    @Test fun ignoredChangeInsideFailedTransactionRollsBackAndDeleteUndoKeepsConflict() = runBlocking {
        isolated { session, _, _ ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            val repo = session.repository(token)
            session.transaction(token) { dao.upsertRecurrence(rule()); dao.insertArrangement(arrangement("a")) }
            try {
                repo.atomic {
                    repo.dismissRecurrenceReminder("r", today)
                    error("rollback")
                }
                fail("事务应回滚")
            } catch (_: DataOpException) { }
            assertEquals(rule(), session.snapshot(token).recurrences.single())
            repo.dismissRecurrenceReminder("r", today)
            val deletion = requireNotNull(repo.deleteArrangementUndoable("a"))
            repo.restoreArrangementDelete(deletion)
            assertEquals(listOf("a"), session.snapshot(token).arrangements.map { it.id })
            assertTrue(IgnoreReminderSnapshot.decode(session.snapshot(token).recurrences.single().reminderIgnoreSnapshot!!).conflict)
            try { repo.dismissRecurrenceReminder("r", today); fail("删除与恢复后仍应检测冲突") } catch (_: DataOpException) { }
        }
    }
}
