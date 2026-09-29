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
        NameUseEntity::class, ModeSettings::class, DatasetMeta::class,
        SlotScorePolicy::class, HistorySuppression::class, HistorySuppressionMember::class, HistoryExpansion::class
    ],
    version = 4,
    exportSchema = true
)
abstract class SishiDatabase : RoomDatabase() {

    abstract fun sishiDao(): SishiDao

    companion object {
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
            Room.databaseBuilder(context.applicationContext, SishiDatabase::class.java,
                if (mode == "normal") "sishi.db" else "sishi_test.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4).build()
        }
    }
}
