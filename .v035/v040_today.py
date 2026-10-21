from pathlib import Path

# TodayViewModel
tv_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayViewModel.kt")
tv = tv_p.read_text(encoding="utf-8")
tv = tv.replace(
    "import app.sishi.data.db.NameUseEntity",
    "import app.sishi.data.db.NameUseEntity\nimport app.sishi.data.db.RecurrenceEntity",
)
tv = tv.replace(
    "val nameUses: List<NameUseEntity> = emptyList(),",
    "val nameUses: List<NameUseEntity> = emptyList(),\n        val recurrences: List<RecurrenceEntity> = emptyList(),",
)
tv = tv.replace(
    "nameUses = snapshot.names,",
    "nameUses = snapshot.names,\n                recurrences = snapshot.recurrences,",
)
# replace remember/forget with deleteRecurrence
if "fun deleteRecurrence" not in tv:
    tv = tv.replace(
        """    fun forgetName(name: String) {
        viewModelScope.launch { repository.forgetName(name) }
    }

    /** 表单里点「+」：把当前标题存为常用词。 */
    fun rememberName(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.rememberName(name) }
    }""",
        """    fun deleteRecurrenceReminder(id: String) {
        viewModelScope.launch { repository.deleteRecurrence(id) }
    }""",
    )
    # try alternate formatting
    if "fun rememberName" in tv and "deleteRecurrenceReminder" not in tv:
        # looser replace
        import re
        tv2, n = re.subn(
            r"fun forgetName\(name: String\) \{[\s\S]*?fun rememberName\(name: String\) \{[\s\S]*?\n    \}",
            "fun deleteRecurrenceReminder(id: String) {\n        viewModelScope.launch { repository.deleteRecurrence(id) }\n    }",
            tv,
            count=1,
        )
        print("regex replace", n)
        tv = tv2
tv_p.write_text(tv, encoding="utf-8")
print("TodayVM", "deleteRecurrenceReminder" in tv, "rememberName" in tv)

# TodayScreen call sites
ts_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
ts = ts_p.read_text(encoding="utf-8")
ts = ts.replace("nameUses = state.nameUses,", "recurrences = state.recurrences,")
ts = ts.replace("nameUses = emptyList(),", "recurrences = emptyList(),")
ts = ts.replace("onRememberName = { vm.rememberName(it) },\n                onForgetName = { vm.forgetName(it) },",
                "onDeleteRecurrence = { vm.deleteRecurrenceReminder(it) },")
ts = ts.replace("onRememberName = {},\n                onForgetName = {},",
                "onDeleteRecurrence = {},")
# maybe whitespace differs for edit sheet
if "onRememberName" in ts:
    print("WARN still onRememberName")
    for i,l in enumerate(ts.splitlines(),1):
        if "Remember" in l or "Forget" in l or "nameUses" in l:
            print(i, l.strip())
ts_p.write_text(ts, encoding="utf-8")
print("TodayScreen patched")
