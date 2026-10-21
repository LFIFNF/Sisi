from pathlib import Path

ps_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
ps = ps_p.read_text(encoding="utf-8")

marker = "        val dropOthers = rowY.entries"
idx = ps.find(marker)
if idx < 0:
    raise SystemExit("dropOthers not found")

# Find end of the Box that contains LazyColumn - after the list there's `    }` closing Column before menuTarget
# Look for menuTarget and work backwards - the Column closes just before menu
menu = ps.find("    // 长按动作菜单")
if menu < 0:
    menu = ps.find("vm.menuTarget?.let")
if menu < 0:
    raise SystemExit("menu not found")

# The structure: dropOthers ... Box { LazyColumn ... overlays }  then `    }` closes Column
# Everything from dropOthers to just before menu should be wrapped

block = ps[idx:menu]
# Indent wrap
wrapped = (
    "        if (vm.segment == 0) {\n"
    + block
    + "        } else {\n"
    + """            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (recurrences.isEmpty()) {
                    item {
                        Text(
                            text = "暂无重复。点右上角 + 添加重复性活动，或在主题里「设置重复」。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Faint,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
                items(recurrences.size, key = { recurrences[it].id }) { index ->
                    val r = recurrences[index]
                    val linked = r.nodeId?.let { id -> nodes.firstOrNull { it.id == id }?.name }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .background(Paper, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.bodyLarge, color = Fg)
                            Text(
                                r.toConfig().summaryLabel() + (if (linked != null) " · 来自主题「$linked」" else " · 独立活动"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Faint
                            )
                        }
                        TextButton(onClick = { vm.deleteRecurrence(r.id) }) {
                            Text("×", color = Faint)
                        }
                    }
                }
            }
"""
    + "        }\n\n"
)

ps = ps[:idx] + wrapped + ps[menu:]
ps_p.write_text(ps, encoding="utf-8")
print("segment wrap ok", "暂无重复" in ps)
print("brace", ps.count("{")-ps.count("}"))
