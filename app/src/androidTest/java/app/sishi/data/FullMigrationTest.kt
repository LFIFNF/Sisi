package app.sishi.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.SishiDatabase
import app.sishi.domain.decodeSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class FullMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    @get:Rule val migration = MigrationTestHelper(instrumentation, SishiDatabase::class.java)

    @Test fun everySupportedSchemaOpensThroughProductionMigrations() {
        for (version in 2..15) {
            withDatabase(version) { name ->
                SishiDatabase.builder(context, name).build().useRoom {
                    assertEquals("Starting schema $version", 16, it.openHelper.writableDatabase.version)
                }
            }
        }
    }

    @Test fun oldestSupportedDataSurvivesEntireChain() = runBlocking {
        withDatabase(2) { name ->
            SishiDatabase.builder(context, name).build().useRoom { db ->
                val dao = db.sishiDao()
                val node = dao.allNodes().single()
                assertEquals("原项目", node.name)
                assertEquals("2026-09-29", node.completedAt)
                assertFalse(node.isPriority)
                val arrangement = dao.allArrangements().single()
                assertEquals(-2, arrangement.score)
                assertEquals("", arrangement.record)
                assertEquals("n", decodeSource(arrangement.sourcePath).single().id)
                assertEquals("SUM", dao.policies().single().rule)
                assertEquals("n", dao.completions().single().nodeId)
                assertEquals("原消费", dao.allSpends().single().note)
            }
        }
    }

    @Test fun failedFinalMigrationRollsBackEarlierChangesAndKeepsData() {
        withDatabase(2) { name ->
            val failure = object : Migration(15, 16) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    SishiDatabase.MIGRATION_15_16.migrate(db)
                    error("Injected migration failure")
                }
            }
            SishiDatabase.builder(context, name).addMigrations(failure).build().useRoom { db ->
                val error = runCatching { db.openHelper.writableDatabase }.exceptionOrNull()
                assertEquals("Injected migration failure", error?.message)
            }
            SQLiteDatabase.openDatabase(
                context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                assertEquals(2, db.version)
                db.rawQuery("SELECT name FROM node WHERE id = 'n'", null).use {
                    assertTrue(it.moveToFirst())
                    assertEquals("原项目", it.getString(0))
                }
                db.rawQuery("SELECT * FROM arrangement WHERE id = 'a'", null).use {
                    assertTrue(it.moveToFirst())
                    assertEquals(-1, it.getColumnIndex("record"))
                    assertEquals(-2, it.getInt(it.getColumnIndexOrThrow("score")))
                }
                db.rawQuery("SELECT name FROM sqlite_master WHERE name = 'recurrence'", null).use {
                    assertFalse(it.moveToFirst())
                }
            }
            SishiDatabase.builder(context, name).build().useRoom {
                assertEquals(16, it.openHelper.writableDatabase.version)
            }
        }
    }

    private inline fun SishiDatabase.useRoom(block: (SishiDatabase) -> Unit) {
        try {
            block(this)
        } finally {
            close()
        }
    }

    private inline fun withDatabase(version: Int, block: (String) -> Unit) {
        val name = "full-migration-${UUID.randomUUID()}"
        try {
            migration.createDatabase(name, version).use { db ->
                if (version == 2) {
                    db.execSQL("INSERT INTO node VALUES ('n',NULL,'原项目',0,'2026-09-29','2026-09-29T10:00:00',0)")
                    db.execSQL("INSERT INTO arrangement VALUES ('a','2026-09-29','night','原安排','n',-2,'2026-09-29','2026-09-29T10:00:00',1)")
                    db.execSQL("INSERT INTO spend VALUES ('s','2026-09-29',1,'原消费','2026-09-29T10:00:00')")
                }
            }
            block(name)
        } finally {
            context.deleteDatabase(name)
        }
    }
}
