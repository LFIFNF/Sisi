from pathlib import Path

# Append to Recurrence.kt helpers for entity mapping - keep in domain file
rec = Path(r"E:\sishi\app\src\main\java\app\sishi\domain\Recurrence.kt")
t = rec.read_text(encoding="utf-8")
if "fun RecurrenceEntity.toConfig" not in t:
    t += '''

fun app.sishi.data.db.RecurrenceEntity.toConfig(): RecurrenceConfig = RecurrenceConfig(
    kind = RecurrenceKind.entries.firstOrNull { it.name == kind } ?: RecurrenceKind.INTERVAL,
    intervalCount = clampIntervalCount(intervalCount),
    intervalUnit = IntervalUnit.fromStorage(intervalUnit),
    weekdays = parseIntCsv(weekdays),
    monthDays = parseIntCsv(monthDays),
    months = parseIntCsv(months)
)

fun RecurrenceConfig.toEntityFields(): Triple<String, Int, String> =
    Triple(kind.name, intervalCount, intervalUnit.storage)
'''
    # Actually better not use Triple - repository will map manually
    rec.write_text(t, encoding="utf-8")

# Repository - add recurrence APIs near name use section
repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
if "upsertRecurrence" not in repo and "fun saveRecurrence" not in repo:
    # find forgetName section end
    marker = "suspend fun forgetName"
    idx = repo.find(marker)
    if idx < 0:
        raise SystemExit("forgetName missing")
    # find next fun after forgetName block or end of class-ish
    # Insert before last closing of class - find forgetName function body end
    insert = '''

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
'''
    # Place before final } of class
    # Find last occurrence of forgetName and after its closing brace
    # Simpler: append before the last `\n}\n` of file
    stripped = repo.rstrip()
    if not stripped.endswith("}"):
        raise SystemExit("repo end")
    repo = stripped[:-1] + insert + "}\n"
    repo_p.write_text(repo, encoding="utf-8")
    print("repo recurrence APIs added")
else:
    print("repo already")

# Hook delete node to also remove recurrence - search deleteNode in repo
repo = repo_p.read_text(encoding="utf-8")
# look for delete node plan application
if "deleteRecurrenceForNode" in repo:
    # try to find where nodes are deleted in delete flow
    for key in ["deleteNodes", "nodeIdsToDelete", "fun deleteNode"]:
        print(key, repo.find(key))
