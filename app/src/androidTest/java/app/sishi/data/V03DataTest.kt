package app.sishi.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.*
import app.sishi.data.session.*
import app.sishi.data.backup.TestDataService
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class V03DataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)
    @Test fun migratesVersionTwoWithoutDroppingData() {
        migration.createDatabase("v03-migration-test", 2).apply {
            execSQL("INSERT INTO node VALUES ('n',NULL,'原项目',0,NULL,'2026-09-29T10:00:00',0)")
            execSQL("INSERT INTO arrangement VALUES ('a','2026-09-29','night','已删除来源','missing',-2,'2026-09-29','2026-09-29T10:00:00',1)")
            execSQL("INSERT INTO spend VALUES ('s','2026-09-29',1,'原消费','2026-09-29T10:00:00')")
            close()
        }
        migration.runMigrationsAndValidate("v03-migration-test",3,true,SishiDatabase.MIGRATION_2_3).apply {
            query("SELECT record,score,isProgress,nodeId FROM arrangement WHERE id='a'").use {
                assertTrue(it.moveToFirst());assertEquals("",it.getString(0));assertEquals(-2,it.getInt(1));assertEquals(1,it.getInt(2));assertEquals("missing",it.getString(3))
            }
            query("SELECT count(*) FROM node").use { it.moveToFirst(); assertEquals(1,it.getInt(0)) }
            query("SELECT note FROM spend").use { it.moveToFirst(); assertEquals("原消费",it.getString(0)) }
            close()
        }
    }
    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val prefix="test-${UUID.randomUUID()}"
        val directory=File(app.cacheDir,prefix).apply { mkdirs() }
        val context=object: ContextWrapper(app) {
            override fun getNoBackupFilesDir()=directory
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences=app.getSharedPreferences("$prefix-$name",mode)
        }
        val dbs=mutableMapOf<String,SishiDatabase>()
        val session=DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app,SishiDatabase::class.java).build() } }
        try { block(session) } finally { session.scope.cancel();dbs.values.forEach { it.close() }; directory.deleteRecursively() }
    }
    @Test fun restoreFailureRollsBackDataAndSettingsTogether() = runBlocking {
        isolated { s ->
            val token=s.state.value
            val original=s.snapshot(token)
            val replacement=original.copy(settings=ModeSettings(widgetFontPercent=150),arrangements=listOf(
                ArrangementEntity("a","2026-09-29","morning","记录",null,3,null,"2026-09-29T10:00:00",record="正文\n第二行")))
            try { s.replace(token,replacement) { error("injected failure") };fail("should roll back") } catch (_: IllegalStateException) {}
            assertEquals(original,s.snapshot(token))
        }
    }
    @Test fun switchRequiresBackupAndOldSessionCannotWrite() = runBlocking {
        isolated { s ->
            val normal=s.state.value
            try { s.switch(normal) { error("backup failed") };fail() } catch (_: IllegalStateException) {}
            assertEquals(normal,s.state.value)
            var backedUp=false
            s.switch(normal) { backedUp=true }
            assertTrue(backedUp);assertEquals("test",s.state.value.mode)
            try { s.clearTest(normal);fail() } catch (_: CancellationException) {}
            val test=s.state.value
            TestDataService.inject(s,test)
            val first=s.snapshot(test)
            TestDataService.inject(s,test)
            assertEquals(37,s.snapshot(test).arrangements.size)
            assertEquals(34,first.arrangements.count { it.record.isNotBlank() })
            s.switch(test) { fail("test to normal must not call normal backup") }
            assertTrue(s.snapshot(s.state.value).arrangements.isEmpty())
            try { s.clearTest(s.state.value);fail() } catch (_: IllegalStateException) {}
        }
    }
    @Test fun mutationRollsBackAndNoOpDoesNotIncreaseRevision() = runBlocking {
        isolated { s ->
            val token=s.state.value
            val before=s.snapshot(token)
            s.transaction(token) {}
            assertEquals(before.revision,s.snapshot(token).revision)
            try { s.transaction(token) { s.database().sishiDao().saveSettings(ModeSettings(widgetBaseSp=40));error("rollback") } } catch (_:IllegalStateException) {}
            assertEquals(before,s.snapshot(token))
        }
    }
}
