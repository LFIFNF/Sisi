package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.*
import app.sishi.data.session.*
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class V0426DataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)
    private val stamp = "2026-11-01T11:00:00"
    private fun n(id: String, parent: String? = null, sort: Int = 0, priority: Boolean = false) =
        NodeEntity(id, parent, id, 0, null, stamp, sort, "ACTIVE", priority)
    private fun r(id: String, nodeId: String?) = RecurrenceEntity(id, "任务$id", nodeId, "WEEKLY", 1, "DAY", "1", "", "", stamp, stamp)

    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v0426-${UUID.randomUUID()}"; val dir = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = app.getSharedPreferences("$prefix-$name", mode)
        }
        val dbs = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build() } }
        try { block(session) } finally { session.scope.cancel(); dbs.values.forEach { it.close() }; dir.deleteRecursively() }
    }

    @Test fun migrationFourteenToFifteenDefaultsPriorityHighlightToGreen() {
        val name = "v0426-migrate-${UUID.randomUUID()}"
        migration.createDatabase(name, 14).apply {
            execSQL("INSERT INTO mode_settings(id,widgetFontPercent,widgetBaseSp,nightBelongsToPrevious,autoBackupEnabled,recordScoringEnabled,singleSlotScoreLimitEnabled) VALUES(1,100,27,1,0,0,0)")
            close()
        }
        migration.runMigrationsAndValidate(name, 15, true, SishiDatabase.MIGRATION_14_15).apply {
            query("SELECT priorityHighlight FROM mode_settings WHERE id=1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("GREEN", c.getString(0))
            }
            close()
        }
    }

    @Test fun successionHandsOffRecurrenceToSuccessor() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            val dao = s.database(token.mode).sishiDao()
            dao.insertNodes(listOf(n("root"), n("a", "root", 0, priority = true), n("b", "root", 1)))
            dao.upsertRecurrence(r("r1", "a"))
        }
        repository.completeNode("a", "2026-11-01")
        val recurrences = s.snapshot(token).recurrences
        assertEquals("b", recurrences.single { it.id == "r1" }.nodeId) // 规则改挂接续节点
        assertTrue(s.snapshot(token).nodes.first { it.id == "b" }.isPriority)
    } }

    @Test fun successionKeepsBothRecurrencesWhenSuccessorHasOne() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            val dao = s.database(token.mode).sishiDao()
            dao.insertNodes(listOf(n("root"), n("a", "root", 0, priority = true), n("b", "root", 1)))
            dao.upsertRecurrence(r("r1", "a"))
            dao.upsertRecurrence(r("r2", "b"))
        }
        repository.completeNode("a", "2026-11-01")
        val recurrences = s.snapshot(token).recurrences.associateBy { it.id }
        assertEquals("a", recurrences.getValue("r1").nodeId) // 原规则保留在已完成节点
        assertEquals("b", recurrences.getValue("r2").nodeId) // 接续节点原有规则不变
    } }

    @Test fun undoCompletionRestoresRecurrenceHandoff() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            val dao = s.database(token.mode).sishiDao()
            dao.insertNodes(listOf(n("root"), n("a", "root", 0, priority = true), n("b", "root", 1)))
            dao.upsertRecurrence(r("r1", "a"))
        }
        val undo = requireNotNull(repository.completeNodeUndoable("a", "2026-11-01"))
        assertEquals("b", s.snapshot(token).recurrences.single().nodeId)
        assertTrue(repository.undoOperation(undo))
        val snap = s.snapshot(token)
        assertEquals("a", snap.recurrences.single().nodeId) // 规则还原
        assertFalse(snap.nodes.first { it.id == "b" }.isPriority) // 接续标记还原
        assertTrue(snap.nodes.first { it.id == "a" }.isPriority)
    } }
}
