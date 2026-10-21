# -*- coding: utf-8 -*-
from pathlib import Path
import re

base = Path(r"E:\sisi\app\src\main\java\app\sishi")

# DataSnapshot
sess_p = base / "data/session/DataSession.kt"
s = sess_p.read_text(encoding="utf-8")
if "recurrences" not in s:
    # data class DataSnapshot(...)
    old = "data class DataSnapshot(val nodes: List<NodeEntity>, val arrangements: List<ArrangementEntity>,\n    val spends: List<SpendEntity>, val names: List<NameUseEntity>"
    # read actual
    m = re.search(r"data class DataSnapshot\([^)]+\)", s, re.S)
    if not m:
        raise SystemExit("DataSnapshot not found")
    print("OLD SNAP:", m.group(0)[:300])
    snap = m.group(0)
    if "recurrences" not in snap:
        # insert before closing
        snap2 = snap[:-1] + ",\n    val recurrences: List<RecurrenceEntity> = emptyList())"
        # wait that might double paren - snap ends with )
        snap2 = snap.rstrip(")") + ", val recurrences: List<RecurrenceEntity> = emptyList())"
        s = s[:m.start()] + snap2 + s[m.end():]

    # load snapshot
    if "allRecurrences()" not in s:
        s = s.replace(
            "d.allNameUses(), d.settings()!!",
            "d.allNameUses(), d.settings()!!",
        )
        # find return DataSnapshot(
        m2 = re.search(r"return DataSnapshot\([^)]+\)", s, re.S)
        if not m2:
            # multiline
            m2 = re.search(r"return DataSnapshot\([\s\S]*?\)\n", s)
        if m2:
            call = m2.group(0)
            if "allRecurrences" not in call:
                call2 = call.rstrip()
                if call2.endswith(")"):
                    # insert before last )
                    # DataSnapshot(..., expansions)
                    call2 = call2[:-1] + ", d.allRecurrences())"
                    if call.endswith("\n"):
                        call2 += "\n"
                    s = s[:m2.start()] + call2 + s[m2.end():]
                    print("updated load snapshot")
        else:
            print("WARN no return DataSnapshot")

    # restore/replace data path - insertRecurrences
    if "upsertRecurrence" not in s:
        # after name uses forEach
        s = s.replace(
            "data.names.forEach { dao.upsertNameUse(it) }",
            "data.names.forEach { dao.upsertNameUse(it) }; data.recurrences.forEach { dao.upsertRecurrence(it) }",
        )
        print("restore upsert ok")

    # businessKey - ignore nothing new needed

    sess_p.write_text(s, encoding="utf-8")
    print("session written")
else:
    print("session already has recurrences")

# show DataSnapshot
s2 = sess_p.read_text(encoding="utf-8")
m = re.search(r"data class DataSnapshot\([\s\S]*?\)\n", s2)
print(m.group(0) if m else "no snap")
m2 = re.search(r"return DataSnapshot\([\s\S]*?\)\n", s2)
print("LOAD:", (m2.group(0)[:400] if m2 else "none"))
