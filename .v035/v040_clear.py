from pathlib import Path
dao_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\db\Dao.kt")
dao = dao_p.read_text(encoding="utf-8")
if "clearRecurrences" not in dao:
    dao = dao.replace(
        '@Query("DELETE FROM name_use") suspend fun clearNames()',
        '@Query("DELETE FROM name_use") suspend fun clearNames()\n    @Query("DELETE FROM recurrence") suspend fun clearRecurrences()',
    )
    dao_p.write_text(dao, encoding="utf-8")
    print("dao clear added")
else:
    print("dao clear exists")

sess_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\session\DataSession.kt")
s = sess_p.read_text(encoding="utf-8")
if "clearRecurrences" not in s:
    s = s.replace(
        "d.clearCompletions(); d.clearArrangements(); d.clearNodes(); d.clearSpends(); d.clearNames()",
        "d.clearCompletions(); d.clearArrangements(); d.clearNodes(); d.clearSpends(); d.clearNames(); d.clearRecurrences()",
    )
    sess_p.write_text(s, encoding="utf-8")
    print("session clear updated")
else:
    print("session clear exists")
