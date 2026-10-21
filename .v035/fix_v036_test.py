from pathlib import Path
p = Path(r"E:\sisi\app\src\test\java\app\sishi\domain\V036RulesTest.kt")
t = p.read_text(encoding="utf-8-sig")
t = t.replace(
'''    private fun a(id: String, date: String = "2026-09-29", slot: String = "morning", nodeId: String? = "n") =
        ArrangementEntity(id, date, slot, "阅读", nodeId, null, "2026-09-29", "2026-01-01T10:00:00", record = "正文$id")''',
'''    private fun a(id: String, date: String = "2026-09-29", slot: String = "morning", nodeId: String? = "n") =
        ArrangementEntity(id, date, slot, "阅读", nodeId, null, null, "2026-01-01T10:00:00", record = "正文$id")'''
)
p.write_text(t, encoding="utf-8")
print("test fixed")
