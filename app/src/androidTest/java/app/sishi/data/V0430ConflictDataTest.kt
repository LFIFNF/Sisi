package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.repo.DataOpException
import app.sishi.data.session.DataSession
import app.sishi.domain.IgnoreReminderSnapshot
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class V0430ConflictDataTest {
    @Test
    fun onlyRelatedRuleConflictsAndOtherRuleCanBeRestored() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v0430-conflict-${UUID.randomUUID()}"
        val directory = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = directory
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build()
        val session = DataSession(context) { db }
        val stamp = "2026-11-02T10:00:00"
        val today = LocalDate.of(2026, 11, 2)
        val rules = (0 until 4).map { i ->
            RecurrenceEntity("r$i", "提醒$i", null, "INTERVAL", 30, "DAY", "", "", "", stamp, stamp,
                lastReminderAnchorDate = "2026-11-01", reminderAnchorSource = "SCHEDULED")
        }
        val arrangements = rules.map { r ->
            ArrangementEntity("a${r.id}", today.toString(), "morning", "任务", null, null, null, stamp,
                sourceRecurrenceId = r.id)
        }
        try {
            val token = session.state.value
            val repo = session.repository(token)
            session.transaction(token) {
                rules.forEach { db.sishiDao().upsertRecurrence(it) }
                db.sishiDao().insertArrangements(arrangements)
            }
            rules.forEach { repo.dismissRecurrenceReminder(it.id, today) }
            session.transaction(token) {
                db.sishiDao().updateArrangement(arrangements.first().copy(date = "2026-11-03"))
            }
            val changed = session.snapshot(token)
            val snapshots = changed.recurrences.associate { it.id to IgnoreReminderSnapshot.decode(requireNotNull(it.reminderIgnoreSnapshot)) }
            assertTrue(requireNotNull(snapshots["r0"]).conflict)
            rules.drop(1).forEach { assertFalse(requireNotNull(snapshots[it.id]).conflict) }
            try {
                repo.dismissRecurrenceReminder("r0", today)
                fail("已冲突的忽略不应撤销")
            } catch (_: DataOpException) {
            }
            assertEquals(changed, session.snapshot(token))
            repo.dismissRecurrenceReminder("r1", today)
            assertEquals(rules[1], session.snapshot(token).recurrences.first { it.id == "r1" })
        } finally {
            session.scope.cancel()
            db.close()
            app.deleteSharedPreferences("$prefix-sishi_prefs")
            app.deleteSharedPreferences("$prefix-sishi_device")
            directory.deleteRecursively()
        }
    }
}
