from pathlib import Path

ps_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
ps = ps_p.read_text(encoding="utf-8")

# imports
for old, new in [
    ("import app.sishi.ui.sheet.ScheduleSheet",
     "import app.sishi.ui.sheet.NodeEditSheet\nimport app.sishi.ui.sheet.StandaloneRecurrenceSheet\nimport app.sishi.domain.summaryLabel\nimport app.sishi.domain.toConfig"),
]:
    if old in ps and "NodeEditSheet" not in ps:
        ps = ps.replace(old, new)

if "SingleChoiceSegmentedButtonRow" not in ps:
    ps = ps.replace(
        "import androidx.compose.material3.TextButton",
        "import androidx.compose.material3.TextButton\n"
        "import androidx.compose.material3.SingleChoiceSegmentedButtonRow\n"
        "import androidx.compose.material3.SegmentedButton\n"
        "import androidx.compose.material3.SegmentedButtonDefaults",
    )

# After collecting nodes, collect recurrences
if "val recurrences by vm.recurrences" not in ps:
    ps = ps.replace(
        "val nodes by vm.nodes.collectAsState()",
        "val nodes by vm.nodes.collectAsState()\n    val recurrences by vm.recurrences.collectAsState()",
    )

# Replace top bar + help + list with tabbed UI
# Find from `Column(modifier = Modifier.fillMaxSize())` content start through LazyColumn's parent Box end - complex.

# Simpler approach: replace help text and add tabs after title row; wrap list in if segment==0; add segment==1 content.

# 1) Change Add button behavior based on segment - need to find IconButton onClick
ps = ps.replace(
    "IconButton(onClick = { vm.onMenuAddTopic() }) {\n                Icon(Icons.Outlined.Add, contentDescription = \"添加主题\", tint = Accent)\n            }",
    """IconButton(onClick = {
                if (vm.segment == 0) vm.onMenuAddTopic() else vm.openAddRecurrence()
            }) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = if (vm.segment == 0) "添加主题" else "添加重复性活动",
                    tint = Accent
                )
            }""",
)

# 2) Insert segmented tabs + conditional help after title Row's closing, before help Text
old_help = None
# find help Text block
import re
m = re.search(
    r"\n        // 说明\n        Text\(\n            text = \"[^\"]+\",\n            style = MaterialTheme\.typography\.labelSmall,\n            color = Faint,\n            modifier = Modifier\.padding\(horizontal = 16\.dp\)\n        \)\n\n        Spacer\(Modifier\.height\(8\.dp\)\)\n",
    ps,
)
if not m:
    # try find shorter
    i = ps.find("// 说明")
    print("help comment at", i)
    print(repr(ps[i:i+400]))
else:
    new_block = '''
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            listOf("主题", "重复").forEachIndexed { i, text ->
                SegmentedButton(
                    selected = vm.segment == i,
                    onClick = { vm.segment = i },
                    shape = SegmentedButtonDefaults.itemShape(i, 2)
                ) { Text(text) }
            }
        }

        if (vm.segment == 0) {
            Text(
                text = "左侧箭头折叠；点中间编辑（排进日程／同级／子级／重复）。抓手长按拖动：灰线跟手，末尾空白升顶层。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        } else {
            Text(
                text = "重复任务会出现在「今日 → 添加安排」的提醒里，点选填入名称；不会自动写入日程。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

'''
    ps = ps[:m.start()] + new_block + ps[m.end():]
    print("tabs+help ok")

ps_p.write_text(ps, encoding="utf-8")
