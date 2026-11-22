package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.DatasetMeta
import app.sishi.data.db.HistorySuppression
import app.sishi.data.db.HistorySuppressionMember
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import app.sishi.domain.decodeSource
import app.sishi.domain.historyKey
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class V0429SessionDataTest {
    private val stamp = "2026-11-02T10:00:00"

    private suspend fun isolated(block: suspend (DataSession, AtomicInteger) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v0429-session-${UUID.randomUUID()}"
        val directory = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = directory
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val reads = AtomicInteger()
        val databases = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode ->
            databases.getOrPut(mode) {
                Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java)
                    .setQueryCallback({ sql, _ ->
                        if (sql.equals("SELECT * FROM dataset_meta WHERE id = 1", ignoreCase = true)) reads.incrementAndGet()
                    }, Executor { it.run() })
                    .build()
            }
        }
        try {
            block(session, reads)
        } finally {
            session.scope.cancel()
            databases.values.forEach { it.close() }
            app.deleteSharedPreferences("$prefix-sishi_prefs")
            app.deleteSharedPreferences("$prefix-sishi_device")
            directory.deleteRecursively()
        }
    }

    @Test
    fun committedBusinessWritePublishesSnapshotWithoutPostCommitRead() = runBlocking {
        isolated { session, reads ->
            val token = session.state.value
            val before = requireNotNull(session.data.value)
            val dao = session.database().sishiDao()
            reads.set(0)
            session.transaction(token) {
                dao.insertNode(NodeEntity("node", null, "项目", 0, null, stamp, 0))
                dao.insertArrangement(ArrangementEntity("a", "2026-11-02", "morning", "任务", "node", 2, null, stamp))
            }
            assertEquals(4, reads.get())
            val published = requireNotNull(session.data.value)
            assertEquals(before.revision + 1, published.revision)
            assertEquals(session.snapshot(token), published)
            assertTrue(published.arrangements.single().sourcePath.isNotEmpty())
            assertEquals("SUM", published.policies.single().rule)
        }
    }

    @Test
    fun scopedMetadataPreservesHistoryAndFirstScorePolicy() = runBlocking {
        isolated { session, _ ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            val date = "2026-11-02"
            val node = NodeEntity("node", null, "原项目", 0, null, stamp, 0)
            val scored = ArrangementEntity("scored", date, "morning", "已记录", node.id, 2, null, stamp)
            val open = scored.copy(id = "open", title = "待办", score = null)
            val scope = historyKey("PROJECT", node.id)
            session.transaction(token) {
                dao.insertNode(node)
                dao.insertArrangement(scored)
                dao.saveSuppressions(listOf(HistorySuppression(
                    scope, "PROJECT", node.id, "TRASH", node.name, stamp, stamp
                )))
            }
            session.updateSettings(token) { it.copy(singleSlotScoreLimitEnabled = true) }
            session.transaction(token) { dao.insertArrangement(open) }
            session.transaction(token) { dao.updateNode(node.copy(name = "新项目", completedAt = date)) }
            session.transaction(token) { dao.insertArrangement(scored.copy(id = "new-slot", slot = "night")) }
            val snap = session.snapshot(token)
            assertEquals(snap, session.data.value)
            assertEquals("原项目", decodeSource(snap.arrangements.first { it.id == scored.id }.sourcePath).single().name)
            assertEquals("新项目", decodeSource(snap.arrangements.first { it.id == open.id }.sourcePath).single().name)
            assertEquals(mapOf("morning" to "SUM", "night" to "MAX"), snap.policies.associate { it.slot to it.rule })
            val event = snap.completions.single()
            assertEquals("新项目", event.name)
            assertEquals(setOf(
                HistorySuppressionMember(scope, "NODE", node.id),
                HistorySuppressionMember(scope, "ARRANGEMENT", scored.id),
                HistorySuppressionMember(scope, "ARRANGEMENT", open.id),
                HistorySuppressionMember(scope, "ARRANGEMENT", "new-slot"),
                HistorySuppressionMember(scope, "COMPLETION", event.id)
            ), snap.members.toSet())
            session.transaction(token) { dao.updateNode(node.copy(name = "新项目")) }
            assertNull(session.snapshot(token).completions.single().completedAt)
        }
    }

    @Test
    fun nestedNoOpUiChangeAndFailureKeepPublicationConsistent() = runBlocking {
        isolated { session, reads ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            val before = requireNotNull(session.data.value)
            reads.set(0)
            session.transaction(token) {}
            assertEquals(4, reads.get())
            assertEquals(before, session.data.value)

            reads.set(0)
            session.transaction(token) {
                session.transaction(token) {
                    dao.insertNode(NodeEntity("node", null, "项目", 0, null, stamp, 0))
                }
            }
            assertEquals(4, reads.get())
            val committed = requireNotNull(session.data.value)
            assertEquals(before.revision + 1, committed.revision)
            assertEquals(session.snapshot(token), committed)

            session.transaction(token) { dao.updateNodeCollapsed("node", 1) }
            val collapsed = requireNotNull(session.data.value)
            assertEquals(committed.revision, collapsed.revision)
            assertEquals(1, collapsed.nodes.single().collapsed)
            assertEquals(session.snapshot(token), collapsed)

            try {
                session.transaction(token) {
                    dao.updateNodeCollapsed("node", 0)
                    dao.insertNode(NodeEntity("rollback", null, "回滚", 0, null, stamp, 1))
                    error("rollback")
                }
                fail("事务应回滚")
            } catch (_: IllegalStateException) {
            }
            assertEquals(collapsed, session.data.value)
            assertEquals(collapsed, session.snapshot(token))
        }
    }

    @Test
    fun staleSessionCannotPublishToAnotherMode() = runBlocking {
        isolated { session, _ ->
            val normal = session.state.value
            session.switch(normal) {}
            val test = session.state.value
            val published = requireNotNull(session.data.value)
            try {
                session.transaction(normal) {
                    session.database(normal.mode).sishiDao().insertNode(NodeEntity("stale", null, "旧会话", 0, null, stamp, 0))
                }
                fail("旧会话不应继续写入")
            } catch (_: CancellationException) {
            }
            assertEquals(published, session.data.value)
            assertEquals(published, session.snapshot(test))
        }
    }

    @Test
    fun maximumRevisionPublishesTheDatabaseValue() = runBlocking {
        isolated { session, _ ->
            val token = session.state.value
            val dao = session.database().sishiDao()
            session.transaction(token) { dao.saveMeta(DatasetMeta(revision = Long.MAX_VALUE, settingsInitialized = true)) }
            session.transaction(token) { dao.insertNode(NodeEntity("node", null, "项目", 0, null, stamp, 0)) }
            assertEquals(session.snapshot(token), session.data.value)
        }
    }
}
