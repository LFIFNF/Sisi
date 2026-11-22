package app.sishi.data

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.util.Log
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.backup.BackupService
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class MaintenanceBenchmarkTest {
    @Test fun measureInitializationAndAutomaticBackup() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("sishiMaintenanceBenchmark") == "true")
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext
        val stamp = "2026-11-23T10:00:00"
        for (size in listOf(20, 1_000, 10_000)) {
            val prefix = "maintenance-${UUID.randomUUID()}"
            val directory = File(app.cacheDir, prefix).apply { mkdirs() }
            val provider = BenchmarkDocumentProvider(directory)
            provider.attachInfo(app, ProviderInfo().apply {
                authority = "app.sishi.benchmark"
                exported = true
            })
            val isolatedResolver = ContentResolver.wrap(provider)
            val context = object : ContextWrapper(app) {
                override fun getNoBackupFilesDir() = directory
                override fun getCacheDir() = directory
                override fun getContentResolver() = isolatedResolver
                override fun getSharedPreferences(name: String, mode: Int) =
                    app.getSharedPreferences("$prefix-$name", mode)
            }
            fun openDatabase() = Room.databaseBuilder(app, SishiDatabase::class.java, prefix).build()
            try {
                val seedDatabase = openDatabase()
                val seed = DataSession(context) { seedDatabase }
                try {
                    seed.transaction(seed.state.value) {
                        val dao = seedDatabase.sishiDao()
                        dao.insertNodes(List(size) { NodeEntity("n$it", null, "项目$it", 0, null, stamp, it) })
                        dao.insertArrangements(List(size) {
                            ArrangementEntity("a$it", "2026-11-23", "morning", "安排$it", null, null, null, stamp)
                        })
                    }
                    seed.updateSettings(seed.state.value) { it.copy(autoBackupEnabled = true) }
                    assertTrue(seed.device.edit().putString("auto-dir-normal", "content://app.sishi.benchmark/tree/root").commit())
                } finally {
                    seed.scope.cancel()
                    seedDatabase.close()
                }

                repeat(4) { sample ->
                    lateinit var session: DataSession
                    lateinit var db: SishiDatabase
                    var initMs = 0L
                    instrumentation.runOnMainSync {
                        val start = SystemClock.elapsedRealtimeNanos()
                        db = openDatabase()
                        session = DataSession(context) { db }
                        initMs = elapsedMs(start)
                    }
                    try {
                        val token = session.state.value
                        assertTrue(session.device.edit().putLong("auto-time-normal", 0L)
                            .putLong("auto-revision-normal", -1L).commit())
                        val probe = BackupProbe()
                        provider.probe = probe
                        val allocatedBefore = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
                        val start = SystemClock.elapsedRealtimeNanos()
                        val backup = async(Dispatchers.IO) { BackupService(session).automatic() }
                        try {
                            withTimeout(10_000) { probe.entered.await() }
                            val waitStart = SystemClock.elapsedRealtimeNanos()
                            val waiter = async(start = CoroutineStart.UNDISPATCHED) {
                                session.access(token) { elapsedMs(waitStart) }
                            }
                            probe.release.countDown()
                            val waitMs = waiter.await()
                            assertTrue(backup.await())
                            val allocated = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()
                            val delta = if (allocated != null && allocatedBefore != null) allocated - allocatedBefore else null
                            assertTrue(session.device.getLong("auto-time-normal", 0) > 0)
                            if (sample > 0) Log.i("SishiMaintenanceBench",
                                "size=$size sample=$sample init_ms=$initMs auto_ms=${elapsedMs(start)} lock_wait_ms=$waitMs allocated_bytes=$delta")
                        } finally {
                            probe.release.countDown()
                            provider.probe = null
                        }
                    } finally {
                        session.scope.cancel()
                        db.close()
                    }
                }
            } finally {
                app.deleteDatabase(prefix)
                app.deleteSharedPreferences("$prefix-sishi_prefs")
                app.deleteSharedPreferences("$prefix-sishi_device")
                directory.deleteRecursively()
            }
        }
    }

    private fun elapsedMs(start: Long) = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000

    private class BackupProbe {
        val entered = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
    }

    /** In-process test provider. Uses real files without requesting access to device folders. */
    private class BenchmarkDocumentProvider(private val directory: File) : ContentProvider() {
        @Volatile var probe: BackupProbe? = null
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
            probe?.let {
                it.entered.complete(Unit)
                check(it.release.await(5, TimeUnit.SECONDS))
            }
            return MatrixCursor(projection?.map { it }?.toTypedArray() ?: emptyArray())
        }
        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            require(method == "android:createDocument")
            val uri = DocumentsContract.buildDocumentUriUsingTree(
                Uri.parse("content://app.sishi.benchmark/tree/root"), UUID.randomUUID().toString()
            )
            return Bundle().apply { putParcelable("uri", uri) }
        }
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            ParcelFileDescriptor.open(File(directory, DocumentsContract.getDocumentId(uri)), ParcelFileDescriptor.parseMode(mode))
        override fun getType(uri: Uri) = "application/zip"
        override fun insert(uri: Uri, values: ContentValues?) = error("Unexpected insert")
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) =
            error("Unexpected update")
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = error("Unexpected delete")
    }
}
