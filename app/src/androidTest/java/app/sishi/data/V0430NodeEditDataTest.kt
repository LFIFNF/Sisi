package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.repo.DataOpException
import app.sishi.data.session.DataSession
import app.sishi.domain.Slot
import app.sishi.ui.projects.ProjectsViewModel
import app.sishi.ui.shell.AppShellViewModel
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class V0430NodeEditDataTest {
    @Test fun noOpDoesNotWriteAndFailedCombinedSaveRollsBack() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "node-edit-data-${UUID.randomUUID()}"
        val directory = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = directory
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build()
        val session = DataSession(context) { db }
        val stamp = "2026-11-02T10:00:00"
        val node = NodeEntity("node", null, "项目", 0, null, stamp, 0, status = "PAUSED")
        try {
            val token = session.state.value
            session.transaction(token) { db.sishiDao().insertNode(node) }
            val repository = session.repository(token)
            val vm = ProjectsViewModel(repository, AppShellViewModel(repository))
            val before = session.snapshot(token)
            vm.saveNodeEdit(node, node.name, null, null)
            assertEquals(before, session.snapshot(token))

            val rule = RecurrenceEntity("r", "新标题", node.id, "INTERVAL", 1, "DAY", "", "", "", stamp, stamp)
            try {
                vm.saveNodeEdit(node, "新标题", LocalDate.of(2026, 11, 2) to Slot.Morning, rule)
                fail("暂停项目不应新增重复规则")
            } catch (_: DataOpException) {
            }
            assertEquals(before, session.snapshot(token))

            vm.saveNodeEdit(node, "新标题", LocalDate.of(2026, 11, 2) to Slot.Morning, null)
            val saved = session.snapshot(token)
            assertEquals("新标题", saved.nodes.single().name)
            assertEquals("新标题", saved.arrangements.single().title)
            assertEquals(node.id, saved.arrangements.single().nodeId)
            assertEquals(before.revision + 1, saved.revision)
        } finally {
            session.scope.cancel()
            db.close()
            app.deleteSharedPreferences("$prefix-sishi_prefs")
            app.deleteSharedPreferences("$prefix-sishi_device")
            directory.deleteRecursively()
        }
    }
}
