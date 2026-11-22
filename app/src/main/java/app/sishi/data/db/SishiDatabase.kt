package app.sishi.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NodeEntity::class,
        ArrangementEntity::class,
        SpendEntity::class,
        NameUseEntity::class, RecurrenceEntity::class, ModeSettings::class, DatasetMeta::class,
        SlotScorePolicy::class, HistorySuppression::class, HistorySuppressionMember::class, HistoryExpansion::class, NodeCompletionEntity::class
    ],
    version = 17,
    exportSchema = true
)
abstract class SishiDatabase : RoomDatabase() {

    abstract fun sishiDao(): SishiDao

    companion object {
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mode_settings ADD COLUMN advanceSlotHighlight INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurrence ADD COLUMN reminderIgnoreSnapshot TEXT DEFAULT NULL")
            }
        }
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mode_settings ADD COLUMN priorityHighlight TEXT NOT NULL DEFAULT 'GREEN'")
            }
        }
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE node ADD COLUMN isPriority INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurrence ADD COLUMN reminderWaitingSince TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE recurrence ADD COLUMN reminderResetPending INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE recurrence ADD COLUMN reminderWaitingUnknown INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE arrangement ADD COLUMN reminderWaitingSinceBefore TEXT DEFAULT NULL")
            }
        }
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurrence ADD COLUMN reminderAnchorSource TEXT DEFAULT NULL")
            }
        }
        
        
        

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurrence ADD COLUMN lastReminderAnchorDate TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE node ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'")
                val nodes = mutableListOf<NodeEntity>()
                db.query("SELECT id,parentId,name,collapsed,completedAt,createdAt,sortIndex FROM node").use { c ->
                    while (c.moveToNext()) nodes += NodeEntity(c.getString(0), if (c.isNull(1)) null else c.getString(1), c.getString(2), c.getInt(3),
                        if (c.isNull(4)) null else c.getString(4), c.getString(5), c.getInt(6))
                }
                val openNodeIds = mutableListOf<String>()
                db.query("SELECT nodeId FROM arrangement WHERE nodeId IS NOT NULL AND completedAt IS NULL").use { c ->
                    while (c.moveToNext()) openNodeIds += c.getString(0)
                }
                app.sishi.domain.withInitialTopicStatuses(nodes, openNodeIds)
                    .filter { it.status == app.sishi.domain.ProjectStatus.NOT_STARTED.name }
                    .forEach { db.execSQL("UPDATE node SET status = 'NOT_STARTED' WHERE id = ?", arrayOf(it.id)) }
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurrence ADD COLUMN isPaused INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE recurrence
                    SET lastReminderAnchorDate = (
                        SELECT MAX(arrangement.date)
                        FROM arrangement
                        WHERE arrangement.sourceRecurrenceId = recurrence.id
                    )
                    WHERE lastReminderAnchorDate IS NULL
                      AND EXISTS (
                        SELECT 1 FROM arrangement
                        WHERE arrangement.sourceRecurrenceId = recurrence.id
                      )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 同一 nodeId 只留 updatedAt 最新（并列取 id 更大）；不依赖窗口函数（兼容 API 26）
                db.execSQL(
                    """
                    DELETE FROM recurrence
                    WHERE nodeId IS NOT NULL
                      AND id NOT IN (
                        SELECT r.id FROM recurrence r
                        WHERE r.nodeId IS NOT NULL
                          AND NOT EXISTS (
                            SELECT 1 FROM recurrence r2
                            WHERE r2.nodeId = r.nodeId
                              AND (
                                r2.updatedAt > r.updatedAt
                                OR (r2.updatedAt = r.updatedAt AND r2.id > r.id)
                              )
                          )
                      )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_recurrence_nodeId ON recurrence(nodeId)"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE arrangement ADD COLUMN sourceRecurrenceId TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS recurrence (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        nodeId TEXT,
                        kind TEXT NOT NULL,
                        intervalCount INTEGER NOT NULL DEFAULT 1,
                        intervalUnit TEXT NOT NULL DEFAULT 'DAY',
                        weekdays TEXT NOT NULL DEFAULT '',
                        monthDays TEXT NOT NULL DEFAULT '',
                        months TEXT NOT NULL DEFAULT '',
                        createdAt TEXT NOT NULL,
                        updatedAt TEXT NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE arrangement ADD COLUMN sourcePath TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS node_completion (id TEXT NOT NULL PRIMARY KEY, nodeId TEXT NOT NULL, name TEXT NOT NULL, date TEXT NOT NULL, completedAt TEXT, createdAt TEXT NOT NULL, sourcePath TEXT NOT NULL)")
                val nodes = mutableListOf<NodeEntity>()
                db.query("SELECT id,parentId,name,collapsed,completedAt,createdAt,sortIndex FROM node").use { c ->
                    while (c.moveToNext()) nodes += NodeEntity(c.getString(0), if (c.isNull(1)) null else c.getString(1), c.getString(2), c.getInt(3),
                        if (c.isNull(4)) null else c.getString(4), c.getString(5), c.getInt(6))
                }
                db.query("SELECT id,nodeId FROM arrangement WHERE nodeId IS NOT NULL").use { c ->
                    while (c.moveToNext()) db.execSQL("UPDATE arrangement SET sourcePath = ? WHERE id = ?", arrayOf(
                        app.sishi.domain.encodeSource(app.sishi.domain.sourceChain(nodes, c.getString(1))), c.getString(0)))
                }
                nodes.filter { it.completedAt != null }.forEach { n ->
                    db.execSQL("INSERT INTO node_completion VALUES(?,?,?,?,?,?,?)", arrayOf(
                        app.sishi.domain.historyKey("completion", n.id, n.completedAt!!), n.id, n.name, n.completedAt, n.completedAt,
                        n.createdAt, app.sishi.domain.encodeSource(app.sishi.domain.sourceChain(nodes, n.id))))
                }
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mode_settings ADD COLUMN recordScoringEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE mode_settings ADD COLUMN singleSlotScoreLimitEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS slot_score_policy (date TEXT NOT NULL, slot TEXT NOT NULL, rule TEXT NOT NULL, PRIMARY KEY(date, slot))")
                db.execSQL("INSERT INTO slot_score_policy SELECT DISTINCT date, slot, 'SUM' FROM arrangement WHERE score IS NOT NULL")
                db.execSQL("CREATE TABLE IF NOT EXISTS history_suppression (scopeKey TEXT NOT NULL PRIMARY KEY, scopeType TEXT NOT NULL, scopeValue TEXT NOT NULL, state TEXT NOT NULL, labelSnapshot TEXT NOT NULL, hiddenAt TEXT NOT NULL, updatedAt TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS history_suppression_member (scopeKey TEXT NOT NULL, memberType TEXT NOT NULL, memberId TEXT NOT NULL, PRIMARY KEY(scopeKey, memberType, memberId))")
                db.execSQL("CREATE TABLE IF NOT EXISTS history_expansion (rowKey TEXT NOT NULL PRIMARY KEY, expanded INTEGER NOT NULL, updatedAt TEXT NOT NULL)")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE arrangement ADD COLUMN record TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS mode_settings (id INTEGER NOT NULL PRIMARY KEY, widgetFontPercent INTEGER NOT NULL, widgetBaseSp INTEGER NOT NULL, nightBelongsToPrevious INTEGER NOT NULL, autoBackupEnabled INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS dataset_meta (id INTEGER NOT NULL PRIMARY KEY, revision INTEGER NOT NULL, settingsInitialized INTEGER NOT NULL)")
            }
        }
        private val instances = mutableMapOf<String, SishiDatabase>()
        @Synchronized fun forMode(context: Context, mode: String): SishiDatabase = instances.getOrPut(mode) {
            require(mode == "normal" || mode == "test")
            builder(context, if (mode == "normal") "sishi.db" else "sishi_test.db").build()
        }
        internal fun builder(context: Context, name: String) =
            Room.databaseBuilder(context.applicationContext, SishiDatabase::class.java, name)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
    }
}
