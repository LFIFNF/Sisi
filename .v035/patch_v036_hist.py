from pathlib import Path
import re

# --- 1) HistoryProjection: slot descending within same day ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\domain\HistoryProjection.kt")
t = p.read_text(encoding="utf-8-sig")
old = "val order = compareByDescending<ArrangementEntity> { it.date }.thenBy { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }"
new = "val order = compareByDescending<ArrangementEntity> { it.date }.thenByDescending { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }"
if old not in t:
    raise SystemExit("order line not found")
t = t.replace(old, new)

# Also sort project leaf rows when emitting (arrangements + events mixed)
old_children = """            children = b.children.values.sortedWith(compareBy<Branch> { byId[it.part.id]?.sortIndex ?: Int.MAX_VALUE }.thenBy { it.part.id }.thenBy { it.part.name }).map(::branchRow) +
                b.rows.filter { ownCompletion == null || it.completion?.id != ownCompletion.id })"""
new_children = """            children = b.children.values.sortedWith(compareBy<Branch> { byId[it.part.id]?.sortIndex ?: Int.MAX_VALUE }.thenBy { it.part.id }.thenBy { it.part.name }).map(::branchRow) +
                b.rows.filter { ownCompletion == null || it.completion?.id != ownCompletion.id }
                    .sortedWith(projectLeafOrder))"""
if old_children in t:
    t = t.replace(old_children, new_children)
    # insert projectLeafOrder after order=
    insert = """    val order = compareByDescending<ArrangementEntity> { it.date }.thenByDescending { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }
    val projectLeafOrder = compareByDescending<HistoryRow> { it.arrangement?.date ?: it.completion?.date.orEmpty() }
        .thenByDescending { it.arrangement?.let { a -> Slot.fromStorage(a.slot).ordinal } ?: -1 }
        .thenBy { it.arrangement?.createdAt ?: it.completion?.createdAt.orEmpty() }
        .thenBy { it.arrangement?.id ?: it.completion?.id.orEmpty() }
"""
    t = t.replace(
        "val order = compareByDescending<ArrangementEntity> { it.date }.thenByDescending { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }\n",
        insert,
        1,
    )
    print("projectLeafOrder added")
else:
    print("children block not exact - check manually")
    i = t.find("b.rows.filter")
    print(repr(t[i:i+200]))

p.write_text(t, encoding="utf-8")
print("HistoryProjection updated")
