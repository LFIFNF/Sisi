package app.sishi.data

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

class V0429WriteBenchmarkTest {
    @Test
    fun measureBusinessWrites() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("sishiBenchmark") == "true")
        val requestedSize = InstrumentationRegistry.getArguments().getString("sishiBenchmarkSize")?.toInt()
        require(requestedSize == null || requestedSize >= 4)
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val stamp = "2026-11-02T10:00:00"
        val today = LocalDate.of(2026, 11, 2)

        for (size in requestedSize?.let { listOf(it) } ?: listOf(20, 1_000, 10_000)) {
            val prefix = "v0429-benchmark-${UUID.randomUUID()}"
            val directory = File(app.cacheDir, prefix).apply { mkdirs() }
            val context = object : ContextWrapper(app) {
                override fun getNoBackupFilesDir() = directory
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                    app.getSharedPreferences("$prefix-$name", mode)
            }
            val snapshotReads = AtomicInteger()
            val db = Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java)
                .setQueryCallback({ sql, _ ->
                    if (sql.equals("SELECT * FROM dataset_meta WHERE id = 1", ignoreCase = true)) {
                        snapshotReads.incrementAndGet()
                    }
                }, Executor { it.run() })
                .build()
            val session = DataSession(context) { db }
            try {
                val token = session.state.value
                val repository = session.repository(token)
                val nodes = (0 until size).map { NodeEntity("n$it", null, "项目$it", 0, null, stamp, it) }
                val arrangements = (0 until size).map {
                    ArrangementEntity("a$it", today.toString(), "morning", "安排$it", null, null, null, stamp)
                }
                session.transaction(token) {
                    val dao = db.sishiDao()
                    dao.insertNodes(nodes)
                    dao.insertArrangements(arrangements)
                    repeat(4) {
                        dao.upsertRecurrence(RecurrenceEntity("r$it", "提醒$it", null, "INTERVAL", 30, "DAY", "", "", "", stamp, stamp))
                    }
                }

                suspend fun measure(name: String, operation: suspend (Int) -> Unit) {
                    val times = mutableListOf<Long>()
                    val reads = mutableListOf<Int>()
                    val allocated = mutableListOf<Long?>()
                    repeat(4) { sample ->
                        snapshotReads.set(0)
                        val before = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
                        val start = SystemClock.elapsedRealtimeNanos()
                        operation(sample)
                        val elapsed = SystemClock.elapsedRealtimeNanos() - start
                        if (sample > 0) {
                            times.add(elapsed / 1_000_000)
                            reads.add(snapshotReads.get())
                            val after = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
                            allocated.add(if (after != null && before != null) after - before else null)
                        }
                    }
                    val result = "size=$size action=$name warmup=1 samples=3 elapsed_ms=$times snapshots=$reads allocated_bytes=$allocated"
                    Log.i("SishiWriteBenchmark", result)
                    println("SISHI_BENCHMARK $result")
                }

                measure("add") { i ->
                    repository.addArrangement(ArrangementEntity("new$i", today.toString(), "morning", "新增$i", null, null, null, stamp))
                }
                measure("edit") { i ->
                    repository.editArrangement(arrangements[i].copy(record = "记录$i"))
                }
                measure("complete") { i ->
                    repository.completeNode("n$i", today.toString())
                }
                measure("ignore") { i ->
                    repository.dismissRecurrenceReminder("r$i", today)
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
