from pathlib import Path
bc_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\backup\BackupCodec.kt")
bc = bc_p.read_text(encoding="utf-8")

bc = bc.replace(
    "listOf(3 to 1, 4 to 2, 5 to 2)",
    "listOf(3 to 1, 4 to 2, 5 to 2, 6 to 2)",
)

old_copy = """            expansions = p.list("expansions").map { HistoryExpansion(it.text("rowKey"), it.bool("expanded"), it.text("updatedAt")) })
    }"""
new_copy = """            expansions = p.list("expansions").map { HistoryExpansion(it.text("rowKey"), it.bool("expanded"), it.text("updatedAt")) },
            recurrences = if (p.has("recurrences")) p.list("recurrences").map {
                RecurrenceEntity(
                    it.text("id"), it.text("title"), it.nullText("nodeId"), it.text("kind"),
                    it.int("intervalCount"), it.text("intervalUnit"), it.text("weekdays"),
                    it.text("monthDays"), it.text("months"), it.text("createdAt"), it.text("updatedAt")
                )
            } else emptyList())
    }"""
if old_copy not in bc:
    raise SystemExit("copy block not found")
bc = bc.replace(old_copy, new_copy, 1)
bc_p.write_text(bc, encoding="utf-8")
print("backup decode ok", "6 to 2" in bc, "recurrences = if" in bc)
