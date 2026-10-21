from pathlib import Path

rec = Path(r"E:\sisi\app\src\main\java\app\sishi\domain\Recurrence.kt")
t = rec.read_text(encoding="utf-8")
if "fun RecurrenceEntity.toConfig" not in t and "toConfig" not in t:
    t = t.rstrip() + """

fun app.sishi.data.db.RecurrenceEntity.toConfig(): RecurrenceConfig = RecurrenceConfig(
    kind = RecurrenceKind.entries.firstOrNull { it.name == kind } ?: RecurrenceKind.INTERVAL,
    intervalCount = clampIntervalCount(intervalCount),
    intervalUnit = IntervalUnit.fromStorage(intervalUnit),
    weekdays = parseIntCsv(weekdays),
    monthDays = parseIntCsv(monthDays),
    months = parseIntCsv(months)
)
"""
    rec.write_text(t, encoding="utf-8")
    print("domain helpers ok")
else:
    print("domain helpers exist")

repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
if "fun saveRecurrence" not in repo:
    insert = """

    // ---------- 重复提醒 ----------

    suspend fun snapshotRecurrences() = guard { dao.allRecurrences() }

    suspend fun saveRecurrence(entity: app.sishi.data.db.RecurrenceEntity): Unit = write {
        dao.upsertRecurrence(entity)
    }

    suspend fun deleteRecurrence(id: String): Unit = write {
        dao.deleteRecurrence(id)
    }

    suspend fun deleteRecurrenceForNode(nodeId: String): Unit = write {
        dao.deleteRecurrenceForNode(nodeId)
    }
"""
    stripped = repo.rstrip()
    if not stripped.endswith("}"):
        raise SystemExit("repo end bad")
    repo_p.write_text(stripped[:-1] + insert + "}\n", encoding="utf-8")
    print("repo ok")
else:
    print("repo exists")

# delete node: find where nodeIdsToDelete applied
repo = repo_p.read_text(encoding="utf-8")
idx = repo.find("nodeIdsToDelete")
print("nodeIdsToDelete at", idx)
# show context
if idx > 0:
    print(repo[idx:idx+500])
