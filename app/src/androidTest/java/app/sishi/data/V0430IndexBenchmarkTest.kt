package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import app.sishi.domain.nodeIdsBlockingRecurrence
import app.sishi.domain.NodeIndex
import app.sishi.domain.reminderDisplay
import app.sishi.domain.selectableNodesForArrangement
import java.io.File
import java.util.UUID
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

class V0430IndexBenchmarkTest {
    private val stamp = "2026-11-02T10:00:00"
    private val day = "2026-11-02"

    @Test
    fun measureIndexWork() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("sishiIndexBenchmark") == "true")
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val sizes = listOf(Triple("wide", 20, 4), Triple("wide", 1_000, 100),
            Triple("wide", 10_000, 1_000), Triple("deep", 1_000, 100))
        for ((shape, size, ruleCount) in sizes) {
            val nodes = (0 until size).map { i ->
                val parent = when {
                    i == 0 -> null
                    shape == "deep" -> "n${i - 1}"
                    else -> "n0"
                }
                NodeEntity("n$i", parent, "项目$i", 0, null, stamp, i)
            }
            val rules = (0 until ruleCount).map { i ->
                RecurrenceEntity("r$i", "提醒$i", "n${i % size}", "INTERVAL", 30, "DAY",
                    "", "", "", stamp, stamp, lastReminderAnchorDate = day, reminderAnchorSource = "IGNORED")
            }
            val arrangements = (0 until size).map { i ->
                ArrangementEntity("a$i", day, "morning", "安排$i", null, null, null, stamp,
                    sourceRecurrenceId = "r${i % ruleCount}", reminderWaitingSinceBefore = day)
            }
            suspend fun measure(name: String, action: suspend (Int) -> Unit) {
                val samples = mutableListOf<Long>()
                repeat(4) { sample ->
                    val start = SystemClock.elapsedRealtimeNanos()
                    action(sample)
                    if (sample > 0) samples += (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000
                }
                Log.i("SishiIndexBenchmark", "shape=$shape size=$size rules=$ruleCount action=$name elapsed_ms=$samples")
            }

            measure("project") {
                val index = NodeIndex(nodes)
                check(nodeIdsBlockingRecurrence(index).isEmpty())
                check(selectableNodesForArrangement(index).size == size)
            }
            measure("display") {
                val index = NodeIndex(nodes)
                check(rules.map { it.reminderDisplay(index) }.size == ruleCount)
            }

            val prefix = "v0430-benchmark-${UUID.randomUUID()}"
            val directory = File(app.cacheDir, prefix).apply { mkdirs() }
            val context = object : ContextWrapper(app) {
                override fun getNoBackupFilesDir() = directory
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                    app.getSharedPreferences("$prefix-$name", mode)
            }
            val db = Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build()
            val session = DataSession(context) { db }
            try {
                db.withTransaction {
                    val dao = db.sishiDao()
                    dao.insertNodes(nodes)
                    dao.insertArrangements(arrangements)
                    rules.forEach { dao.upsertRecurrence(it) }
                }
                val token = session.state.value
                measure("conflict-write") { sample ->
                    session.transaction(token) {
                        db.sishiDao().updateArrangement(arrangements.first().copy(record = "样本$sample"))
                    }
                }
            } finally {
                session.scope.cancel()
                db.close()
                app.deleteSharedPreferences("$prefix-sishi_prefs")
                app.deleteSharedPreferences("$prefix-sishi_device")
                directory.deleteRecursively()
            }
        }
    }
}
