package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.*
import app.sishi.data.session.*
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class V0427DataTest {
    private val stamp = "2026-11-01T11:00:00"
    private fun n(id: String, parent: String? = null) = NodeEntity(id, parent, id, 0, null, stamp, 0)
    private fun r(id: String, nodeId: String?) = RecurrenceEntity(id, "任务$id", nodeId, "WEEKLY", 1, "DAY", "1", "", "", stamp, stamp)

    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v0427-${UUID.randomUUID()}"; val dir = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = app.getSharedPreferences("$prefix-$name", mode)
        }
        val dbs = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build() } }
        try { block(session) } finally { session.scope.cancel(); dbs.values.forEach { it.close() }; dir.deleteRecursively() }
    }

    @Test fun saveNodeRecurrenceIsUndoable() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) { s.database(token.mode).sishiDao().insertNode(n("root")) }
        val undo = repository.saveNodeRecurrenceUndoable("root", r("r1", null))
        assertEquals("root", s.snapshot(token).recurrences.single().nodeId)
        assertTrue(repository.undoOperation(undo))
        assertTrue(s.snapshot(token).recurrences.isEmpty()) // 撤销后新建规则被移除
    } }

    @Test fun saveNodeRecurrenceUndoRestoresPreviousRule() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            val dao = s.database(token.mode).sishiDao()
            dao.insertNode(n("root"))
            dao.upsertRecurrence(r("r1", "root").copy(title = "旧规则", intervalCount = 1))
        }
        val undo = repository.saveNodeRecurrenceUndoable("root", r("r1", null).copy(title = "新规则", kind = "MONTHLY", monthDays = "1,15", weekdays = ""))
        assertEquals("新规则", s.snapshot(token).recurrences.single().title)
        assertTrue(repository.undoOperation(undo))
        val restored = s.snapshot(token).recurrences.single()
        assertEquals("旧规则", restored.title)
        assertEquals("WEEKLY", restored.kind)
    } }

    @Test fun clearNodeRecurrenceIsUndoable() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            val dao = s.database(token.mode).sishiDao()
            dao.insertNode(n("root"))
            dao.upsertRecurrence(r("r1", "root"))
        }
        val undo = requireNotNull(repository.clearNodeRecurrenceUndoable("root"))
        assertTrue(s.snapshot(token).recurrences.isEmpty())
        assertTrue(repository.undoOperation(undo))
        assertEquals("r1", s.snapshot(token).recurrences.single().id)
    } }
}
