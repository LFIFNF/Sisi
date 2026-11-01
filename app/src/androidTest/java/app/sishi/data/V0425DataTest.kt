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

class V0425DataTest {
    private val stamp = "2026-11-01T10:00:00"
    private fun n(id: String, parent: String? = null, sort: Int = 0, priority: Boolean = false) =
        NodeEntity(id, parent, id, 0, null, stamp, sort, "ACTIVE", priority)

    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v0425-${UUID.randomUUID()}"; val dir = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = app.getSharedPreferences("$prefix-$name", mode)
        }
        val dbs = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build() } }
        try { block(session) } finally { session.scope.cancel(); dbs.values.forEach { it.close() }; dir.deleteRecursively() }
    }

    @Test fun completingPriorityNodeSucceedsToNextSibling() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            s.database(token.mode).sishiDao().insertNodes(listOf(
                n("root"), n("a", "root", 0, priority = true), n("b", "root", 1)))
        }
        repository.completeNode("a", "2026-11-01")
        val nodes = s.snapshot(token).nodes.associateBy { it.id }
        assertEquals("2026-11-01", nodes.getValue("a").completedAt)
        assertTrue(nodes.getValue("a").isPriority) // 标记随节点保留
        assertTrue(nodes.getValue("b").isPriority) // 接续到同级 b
        assertFalse(nodes.getValue("root").isPriority) // 顶层主题不受影响
    } }

    @Test fun noSuccessionWhenTopicStillHasPriority() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            s.database(token.mode).sishiDao().insertNodes(listOf(
                n("root"), n("a", "root", 0, priority = true), n("b", "root", 1, priority = true)))
        }
        repository.completeNode("a", "2026-11-01")
        val nodes = s.snapshot(token).nodes.associateBy { it.id }
        assertTrue(nodes.getValue("b").isPriority)
        // b 保持原标记，无新增标记
        assertEquals(2, nodes.values.count { it.isPriority })
    } }

    @Test fun successionStaysWithinTopic() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            s.database(token.mode).sishiDao().insertNodes(listOf(
                n("root"), n("a", "root", 0, priority = true),
                n("other"), n("o1", "other", 0)))
        }
        repository.completeNode("a", "2026-11-01")
        val nodes = s.snapshot(token).nodes.associateBy { it.id }
        assertFalse(nodes.getValue("root").isPriority)
        assertFalse(nodes.getValue("other").isPriority)
        assertFalse(nodes.getValue("o1").isPriority)
    } }

    @Test fun undoCompletionRestoresPriorityFlags() = runBlocking { isolated { s ->
        val token = s.state.value
        val repository = s.repository(token)
        s.transaction(token) {
            s.database(token.mode).sishiDao().insertNodes(listOf(
                n("root"), n("a", "root", 0, priority = true), n("b", "root", 1)))
        }
        val undo = requireNotNull(repository.completeNodeUndoable("a", "2026-11-01"))
        assertTrue(s.snapshot(token).nodes.first { it.id == "b" }.isPriority)
        assertTrue(repository.undoOperation(undo))
        val nodes = s.snapshot(token).nodes.associateBy { it.id }
        assertNull(nodes.getValue("a").completedAt)
        assertTrue(nodes.getValue("a").isPriority)
        assertFalse(nodes.getValue("b").isPriority) // 接续标记随撤销还原
    } }
}
