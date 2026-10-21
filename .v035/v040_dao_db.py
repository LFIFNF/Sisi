# -*- coding: utf-8 -*-
from pathlib import Path
import re

base = Path(r"E:\sisi\app\src\main\java\app\sishi")

# ---- Dao ----
dao_p = base / "data/db/Dao.kt"
dao = dao_p.read_text(encoding="utf-8")
if "RecurrenceEntity" not in dao:
    # insert before last closing of interface - find trimNameUse end and add after name use block
    marker = "suspend fun trimNameUse()"
    idx = dao.find(marker)
    if idx < 0:
        raise SystemExit("trimNameUse not found")
    # find end of trimNameUse function (next blank line after closing paren of query)
    # Actually trimNameUse has a @Query above - find the function and insert after the whole name use section
    insert_at = dao.find("\n\n", idx)
    if insert_at < 0:
        insert_at = dao.find("\n}", idx)
    block = '''

    @Query("SELECT * FROM recurrence ORDER BY updatedAt DESC")
    suspend fun allRecurrences(): List<RecurrenceEntity>

    @Query("SELECT * FROM recurrence ORDER BY updatedAt DESC")
    fun observeRecurrences(): Flow<List<RecurrenceEntity>>

    @Query("SELECT * FROM recurrence WHERE id = :id")
    suspend fun recurrence(id: String): RecurrenceEntity?

    @Query("SELECT * FROM recurrence WHERE nodeId = :nodeId LIMIT 1")
    suspend fun recurrenceForNode(nodeId: String): RecurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurrence(r: RecurrenceEntity)

    @Query("DELETE FROM recurrence WHERE id = :id")
    suspend fun deleteRecurrence(id: String)

    @Query("DELETE FROM recurrence WHERE nodeId = :nodeId")
    suspend fun deleteRecurrenceForNode(nodeId: String)
'''
    # Find a safe place: after deleteNameUse / trimNameUse block
    # Read around trimNameUse
    end_trim = dao.find(")", dao.find("trimNameUse"))
    # go to end of statement - trimNameUse is suspend fun with @Query multiline
    # simpler: append before final `}` of interface
    last = dao.rstrip()
    if not last.endswith("}"):
        raise SystemExit("dao end")
    # interface ends with }
    dao = last[:-1] + block + "\n}\n"
    dao_p.write_text(dao, encoding="utf-8")
    print("dao ok")
else:
    print("dao exists")

# ---- Database ----
db_p = base / "data/db/SishiDatabase.kt"
db = db_p.read_text(encoding="utf-8")
if "RecurrenceEntity" not in db:
    db = db.replace(
        "NameUseEntity::class, ModeSettings::class",
        "NameUseEntity::class, RecurrenceEntity::class, ModeSettings::class",
    )
if "version = 5" in db:
    db = db.replace("version = 5", "version = 6")
if "MIGRATION_5_6" not in db:
    mig = '''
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
'''
    db = db.replace(
        "val MIGRATION_4_5 = object : Migration(4, 5)",
        mig + "\n        val MIGRATION_4_5 = object : Migration(4, 5)",
    )
    db = db.replace(
        ".addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)",
        ".addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)",
    )
db_p.write_text(db, encoding="utf-8")
print("db ok", "version = 6" in db_p.read_text(encoding="utf-8"))
