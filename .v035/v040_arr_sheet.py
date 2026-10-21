from pathlib import Path

# Fix NodeEditSheet to take nodeId
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet\NodeEditSheet.kt")
t = p.read_text(encoding="utf-8")
t = t.replace(
    """fun NodeEditSheet(
    nodeName: String,
    defaultDate: LocalDate,
    existing: RecurrenceEntity?,
    onSchedule: suspend (title: String, date: LocalDate, slot: Slot) -> Unit,
    onAddSibling: () -> Unit,
    onAddChild: () -> Unit,
    onSaveRecurrence: suspend (RecurrenceEntity) -> Unit,
    onClearRecurrence: suspend () -> Unit,
    onDismiss: () -> Unit
)""",
    """fun NodeEditSheet(
    nodeId: String,
    nodeName: String,
    defaultDate: LocalDate,
    existing: RecurrenceEntity?,
    onSchedule: suspend (title: String, date: LocalDate, slot: Slot) -> Unit,
    onAddSibling: () -> Unit,
    onAddChild: () -> Unit,
    onSaveRecurrence: suspend (RecurrenceEntity) -> Unit,
    onClearRecurrence: suspend () -> Unit,
    onDismiss: () -> Unit
)""",
)
t = t.replace(
    "nodeId = null, // caller fills nodeId",
    "nodeId = nodeId,",
)
p.write_text(t, encoding="utf-8")
print("nodeId param ok")

# Patch ArrangementSheet
ap = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet\ArrangementSheet.kt")
a = ap.read_text(encoding="utf-8")

# imports
if "RecurrenceEntity" not in a:
    a = a.replace(
        "import app.sishi.data.db.NameUseEntity",
        "import app.sishi.data.db.RecurrenceEntity",
    )
if "NonCancellable" not in a:
    a = a.replace(
        "import kotlinx.coroutines.launch",
        "import kotlinx.coroutines.launch\nimport kotlinx.coroutines.NonCancellable\nimport kotlinx.coroutines.withContext",
    )
if "summaryLabel" not in a:
    a = a.replace(
        "import app.sishi.domain.topNameUses",
        "import app.sishi.domain.summaryLabel\nimport app.sishi.domain.toConfig",
    )

# signature: replace nameUses with recurrences
a = a.replace(
    "nameUses: List<NameUseEntity>,     // 常用（仅新临时展示）",
    "recurrences: List<RecurrenceEntity>, // 重复性任务提醒（仅新增临时）",
)
a = a.replace(
    "onRememberName: (String) -> Unit,\n    onForgetName: (String) -> Unit,",
    "onDeleteRecurrence: (String) -> Unit,",
)

# docstring
a = a.replace(
    " * - 常用词：横排自动换行；「常用」右侧 + 手动添加当前标题（不再自动记常用词）。\n",
    " * - 重复性任务提醒：来自已设重复的任务／活动；点选填入名称；× 删除该提醒。\n",
)

# saveAndClose with NonCancellable
old_save = """    fun saveAndClose() {
        if (saving) return
        if (!canSave) { onDismiss(); return }
        saving = true
        scope.launch {
            try { onSave(date, trimmed, slot, scoreText.toIntOrNull(), nodeId, record); onDismiss() }
            catch (e: Exception) { saveError = e.message ?: "保存失败，请重试" }
            finally { saving = false }
        }
    }"""
new_save = """    fun saveAndClose() {
        if (saving) return
        if (!canSave) { onDismiss(); return }
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) {
                    onSave(date, trimmed, slot, scoreText.toIntOrNull(), nodeId, record)
                }
                onDismiss()
            } catch (e: Exception) {
                saveError = e.message ?: "保存失败，请重试"
            } finally {
                saving = false
            }
        }
    }"""
if old_save not in a:
    # try flexible
    print("WARN saveAndClose block exact match failed")
else:
    a = a.replace(old_save, new_save)
    print("save NonCancellable ok")

# Replace 常用 UI block with 重复提醒
old_common = """            if (!titleLocked) {
                // 常用输入历史：横排自动换行；「常用」右侧 + 手动添加当前标题（仅新增临时）
                if (!isEdit) {
                    val top = topNameUses(nameUses)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "常用",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onRememberName(trimmed) },
                            enabled = trimmed.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "添加常用词",
                                tint = Accent
                            )
                        }
                    }
                    if (top.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            top.forEach { n ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { title = n.name }) { Text(n.name) }
                                    TextButton(onClick = { onForgetName(n.name) }) {
                                        Text(
                                            text = "×",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Faint
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            
            }"""

new_common = """            if (!titleLocked && !isEdit) {
                // 重复性任务提醒：新的在前（updatedAt DESC 已由数据层排序）
                Text(
                    text = "重复性任务提醒",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                if (recurrences.isEmpty()) {
                    Text(
                        text = "可在「项目 → 重复」设置；点选填入名称，不会自动排进日程",
                        style = MaterialTheme.typography.labelSmall,
                        color = Faint,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        recurrences.forEach { r ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { title = r.title; nodeId = r.nodeId }) {
                                    Text("${r.title}（${r.toConfig().summaryLabel()}）")
                                }
                                TextButton(onClick = { onDeleteRecurrence(r.id) }) {
                                    Text("×", style = MaterialTheme.typography.labelSmall, color = Faint)
                                }
                            }
                        }
                    }
                }
            }"""

if old_common not in a:
    print("WARN common block not found, len", len(a))
    # write snippet for debug
    i = a.find("常用")
    print("常用 at", i, repr(a[i:i+200] if i>=0 else ""))
else:
    a = a.replace(old_common, new_common)
    print("reminders UI ok")

# comment 从项目里选
a = a.replace("紧跟在「常用」下方", "紧跟在重复提醒下方")

ap.write_text(a, encoding="utf-8")
print("ArrangementSheet patched", "onDeleteRecurrence" in a, "nameUses" in a)
