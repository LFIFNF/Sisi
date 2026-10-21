from pathlib import Path
import re

ps_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
ps = ps_p.read_text(encoding="utf-8")

# Wrap list: find `val dropOthers` or `Box(` that starts the list
# After tabs we have visible/rowY cleanup then Box with LazyColumn

# Change onPick to edit, and combinedClickable behavior in ProjectNodeRowFlat
ps = ps.replace("onPick = { vm.onMenuSchedule(it) },", "onPick = { vm.onMenuEditNode(it) },")

# In ProjectNodeRowFlat: middle always onPick (edit); chevron alone toggles
old_click = """                    .combinedClickable(
                        onClick = {
                            if (hasChildren) onToggle(node) else onPick(node)
                        },
                        onLongClick = { onLongClick(node) }
                    ),"""
new_click = """                    .combinedClickable(
                        onClick = { onPick(node) },
                        onLongClick = { onLongClick(node) }
                    ),"""
if old_click in ps:
    ps = ps.replace(old_click, new_click)
    print("row click ok")
else:
    print("WARN row click")

# Long press menu: remove 添加同级/子级 (moved to edit); keep 完成 编辑 删除
# Find ActionMenuSheet actions
old_actions = """            actions = listOf(
                MenuAction("添加同级") { vm.onMenuAddSibling(node) },
                MenuAction("添加子级") { vm.onMenuAddChild(node) },
                MenuAction("标记完成") { vm.markComplete(node.id) },
                MenuAction("编辑") { vm.onMenuEdit(node) },
                MenuAction("删除", danger = true) { vm.onMenuDelete(node) }
            ),"""
# text might be 完成 not 标记完成
m = re.search(r"actions = listOf\([\s\S]*?\)\s*,\s*\n\s*anchorBounds", ps)
if m:
    print("actions block:", repr(m.group(0)[:300]))
    new_actions = """actions = listOf(
                MenuAction("标记完成") { vm.markComplete(node.id) },
                MenuAction("改名") { vm.onMenuEdit(node) },
                MenuAction("删除", danger = true) { vm.onMenuDelete(node) }
            ),
            anchorBounds"""
    # careful with anchorBounds duplication
    ps = ps[:m.start()] + new_actions + ps[m.end():]
    print("menu trimmed")
else:
    print("WARN menu actions")

# Replace ScheduleSheet with NodeEditSheet
old_sched = re.search(
    r"is ProjectsViewModel\.Sheet\.Schedule -> ScheduleSheet\([\s\S]*?\)\n        is ProjectsViewModel\.Sheet\.AddNode",
    ps,
)
# After rename it's Edit
old_sched = re.search(
    r"is ProjectsViewModel\.Sheet\.(Schedule|Edit) ->[\s\S]*?\n        is ProjectsViewModel\.Sheet\.AddNode",
    ps,
)
if old_sched:
    print("found sheet block", old_sched.group(0)[:80])
    replacement = """is ProjectsViewModel.Sheet.Edit -> NodeEditSheet(
            nodeId = s.node.id,
            nodeName = s.node.name,
            defaultDate = selectedDate,
            existing = vm.recurrenceFor(s.node.id),
            onSchedule = { title, date, slot -> vm.scheduleNode(s.node, title, date, slot) },
            onAddSibling = {
                vm.dismissSheet()
                vm.onMenuAddSibling(s.node)
            },
            onAddChild = {
                vm.dismissSheet()
                vm.onMenuAddChild(s.node)
            },
            onSaveRecurrence = { entity -> vm.saveNodeRecurrence(s.node.id, entity) },
            onClearRecurrence = { vm.clearNodeRecurrence(s.node.id) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddRecurrence -> StandaloneRecurrenceSheet(
            onSave = { title, config -> vm.saveStandaloneRecurrence(title, config) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddNode"""
    ps = ps[:old_sched.start()] + replacement + ps[old_sched.end():]
    print("sheets replaced")
else:
    print("WARN schedule/edit sheet")
    i = ps.find("Sheet.Edit")
    print("Edit at", i, repr(ps[i:i+200] if i>=0 else ""))
    i = ps.find("ScheduleSheet")
    print("ScheduleSheet at", i)

ps_p.write_text(ps, encoding="utf-8")
