from pathlib import Path
repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
old = "if (plan.nodeIdsToDelete.isNotEmpty()) dao.deleteNodes(plan.nodeIdsToDelete)"
new = """if (plan.nodeIdsToDelete.isNotEmpty()) {
                plan.nodeIdsToDelete.forEach { dao.deleteRecurrenceForNode(it) }
                dao.deleteNodes(plan.nodeIdsToDelete)
            }"""
if old in repo and "deleteRecurrenceForNode(it)" not in repo:
    repo_p.write_text(repo.replace(old, new, 1), encoding="utf-8")
    print("delete hook ok")
else:
    print("skip", old in repo)

# BackupCodec - add recurrences optionally
bc_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\backup\BackupCodec.kt")
bc = bc_p.read_text(encoding="utf-8")
if '"recurrences"' not in bc:
    bc = bc.replace(
        '"nameUses" to array(s.names.map { obj("name" to it.name, "count" to it.count, "lastUsedAt" to it.lastUsedAt) }),',
        '"nameUses" to array(s.names.map { obj("name" to it.name, "count" to it.count, "lastUsedAt" to it.lastUsedAt) }),\n'
        '        "recurrences" to array(s.recurrences.map { obj("id" to it.id, "title" to it.title, "nodeId" to it.nodeId, "kind" to it.kind,\n'
        '            "intervalCount" to it.intervalCount, "intervalUnit" to it.intervalUnit, "weekdays" to it.weekdays,\n'
        '            "monthDays" to it.monthDays, "months" to it.months, "createdAt" to it.createdAt, "updatedAt" to it.updatedAt) }),',
    )
    bc = bc.replace('schemaVersion" to 5', 'schemaVersion" to 6')
    # decode: find nameUses parse and add recurrences after
    # Look for names parse line
    needle = 'p.list("nameUses").map { NameUseEntity(it.text("name"), it.int("count"), it.text("lastUsedAt")) },'
    if needle in bc:
        # DataSnapshot constructor call - need to see full decode
        print("found nameUses parse")
    bc_p.write_text(bc, encoding="utf-8")
    print("backup encode updated")
else:
    print("backup has recurrences")

# Show decode DataSnapshot construction
bc = bc_p.read_text(encoding="utf-8")
idx = bc.find("DataSnapshot(")
print(bc[idx:idx+800] if idx>=0 else "no DataSnapshot in backup")
