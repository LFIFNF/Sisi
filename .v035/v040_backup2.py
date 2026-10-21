from pathlib import Path
bc_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\backup\BackupCodec.kt")
bc = bc_p.read_text(encoding="utf-8")

bc = bc.replace(
    "(manifest.getInt(\"schemaVersion\") to manifest.getInt(\"settingsVersion\")) in listOf(3 to 1, 4 to 2, 5 to 2))",
    "(manifest.getInt(\"schemaVersion\") to manifest.getInt(\"settingsVersion\")) in listOf(3 to 1, 4 to 2, 5 to 2, 6 to 2))",
)

# Add recurrences to return copy - find expansions line end in return enrichedBase.copy
old = """        return enrichedBase.copy(
            policies = p.list("policies").map { SlotScorePolicy(it.text("date"), it.text("slot"), it.text("rule")) },
            suppressions = p.list("suppressions").map { HistorySuppression(it.text("scopeKey"), it.text("scopeType"), it.text("scopeValue"),
                it.text("state"), it.text("labelSnapshot"), it.text("hiddenAt"), it.text("updatedAt")) },
            members = p.list("members").map { HistorySuppressionMember(it.text("scopeKey"), it.text("memberType"), it.text("memberId")) },
            expansions = p.list("expansions").map { HistoryExpansion(it.text("rowKey"), it.bool("expanded")"""

# Read the full return block
i = bc.find("return enrichedBase.copy(")
print("copy at", i)
print(repr(bc[i:i+700]))
