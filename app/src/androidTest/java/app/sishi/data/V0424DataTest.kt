package app.sishi.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.SishiDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class V0424DataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)

    @Test fun migrationThirteenToFourteenDefaultsNodesToNotPriority() {
        val name = "v0424-migrate-${UUID.randomUUID()}"
        migration.createDatabase(name, 13).apply {
            execSQL("INSERT INTO node(id,parentId,name,collapsed,completedAt,createdAt,sortIndex,status) VALUES('n1',NULL,'主题',0,NULL,'2026-11-01T09:00:00',0,'ACTIVE')")
            close()
        }
        migration.runMigrationsAndValidate(name, 14, true, SishiDatabase.MIGRATION_13_14).apply {
            query("SELECT isPriority,status,name FROM node WHERE id='n1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
                assertEquals("ACTIVE", c.getString(1))
                assertEquals("主题", c.getString(2))
            }
            close()
        }
    }
}
