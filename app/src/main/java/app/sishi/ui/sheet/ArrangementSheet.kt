package app.sishi.ui.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.NodeEntity
import app.sishi.domain.Slot
import app.sishi.domain.dayLabelSelected
import app.sishi.domain.label
import app.sishi.domain.summaryLabel
import app.sishi.domain.toConfig
import app.sishi.domain.RecurrenceKind
import app.sishi.domain.isArrangementNameLockedBySelection
import app.sishi.domain.visibleRecurrenceReminders
import app.sishi.domain.isScheduledForCurrentCycle
import app.sishi.domain.reminderDisplay
import app.sishi.domain.reminderLabel
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Spend
import java.time.LocalDate

/**
 * 添加 / 编辑安排 Sheet。
 * - 编辑态：禁止「从项目里选」，用被点中那条填表（禁止沿用上一次表单）。
 * - 挂项目的安排：标题跟节点（只读）；临时安排可编辑标题。
 * - 重复性任务提醒：新增态始终显示；与选择项目共用名称锁定／×／替换；展示仅标题。
 * - 关闭即保存：下滑 / 点外部关闭 = 保存当前表单；底部「关闭且不保存」才放弃。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArrangementSheet(
    initial: ArrangementEntity?,       // null = 新增
    initialDate: LocalDate,            // 新增 = 点击的日期；编辑 = 该安排的日期
    nodes: List<NodeEntity>,           // 进行中的节点（从项目里选）
    recurrences: List<RecurrenceEntity>, // 重复性任务提醒（仅新增临时）
    consumedRecurrenceIds: Set<String> = emptySet(), // 已有安排占用的重复 id
    blockedRecurrenceNodeIds: Set<String> = emptySet(), // 所属项目未在进行中的节点 id
    logicalToday: LocalDate,
    defaultSlot: Slot,
    onSave: suspend (date: LocalDate, title: String, slot: Slot, score: Int?, nodeId: String?, record: String, sourceRecurrenceId: String?, dismissedFixedIds: Set<String>) -> Unit,
    onIntervalReminderDismiss: suspend (RecurrenceEntity) -> Unit = {},
    onFixedRemindersDismissed: suspend (Set<String>) -> Unit = {},
    onReminderWindowOpened: suspend () -> Unit = {},
    onDelete: (() -> Unit)? = null, // 编辑态显示「删除」
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val session = (context.applicationContext as app.sishi.SishiApp).container.session
    val settings by session.settings.collectAsState()
    val isEdit = initial != null
    var date by remember { mutableStateOf(initialDate) }
    var record by remember(initial?.id) { mutableStateOf(initial?.record ?: "") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var slot by remember { mutableStateOf(initial?.let { Slot.fromStorage(it.slot) } ?: defaultSlot) }
    var scoreText by remember { mutableStateOf(initial?.score?.toString() ?: "") }
    var nodeId by remember { mutableStateOf(initial?.nodeId) }
    val scoreEnabled = !settings.recordScoringEnabled || record.isNotBlank()
    androidx.compose.runtime.LaunchedEffect(scoreEnabled) {
        if (!scoreEnabled) scoreText = initial?.score?.toString() ?: ""
    }

    var selectedRecurrenceId by remember { mutableStateOf<String?>(null) }
    // 新增：提醒或项目选中即锁名称；编辑挂项目仍只读（无 ×）
    val addSelectionLocked = !isEdit && isArrangementNameLockedBySelection(nodeId, selectedRecurrenceId)
    val titleReadOnly = addSelectionLocked || (isEdit && nodeId != null)
    val trimmed = title.trim()
    val canSave = trimmed.isNotEmpty()

    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var dismissedReminderIds by remember { mutableStateOf(setOf<String>()) }
    androidx.compose.runtime.LaunchedEffect(isEdit, logicalToday) {
        if (!isEdit) {
            try {
                onReminderWindowOpened()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                saveError = e.message ?: "提醒更新失败，请重试"
            }
        }
    }
    fun clearSelection() {
        nodeId = null
        selectedRecurrenceId = null
        title = ""
    }
    fun close(save: Boolean) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) {
                    val fixed = recurrences.filter { it.id in dismissedReminderIds && it.toConfig().kind != RecurrenceKind.INTERVAL }.map { it.id }.toSet()
                    if (save && canSave) {
                        onSave(date, trimmed, slot, scoreText.toIntOrNull(), nodeId, record, selectedRecurrenceId, fixed)
                    } else if (fixed.isNotEmpty()) {
                        onFixedRemindersDismissed(fixed)
                    }
                }
                onDismiss()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                saveError = e.message ?: "保存或更新提醒失败，请重试"
            } finally {
                saving = false
            }
        }
    }

    // v0.4.27 修复：内容区 verticalScroll 会消费下拖手势，导致从内容区下滑关闭时
    // ModalBottomSheet 的 onDismissRequest 不触发、保存被跳过。这里在内容已到顶部且
    // 继续下拖时直接走与点外部关闭相同的保存路径。
    val sheetScrollState = rememberScrollState()
    val topOverscroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                return if (available.y > 0 && !sheetScrollState.canScrollBackward && !saving) {
                    close(save = true)
                    available
                } else androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { close(save = true) }) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.85f)
                .imePadding()
                .nestedScroll(topOverscroll)
                .verticalScroll(sheetScrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (isEdit) "编辑安排" else "添加安排",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge
            )
            saveError?.let { Text(it) }
            if (saving) Text("正在保存…")
            Spacer8()

            OutlinedTextField(
                value = title,
                onValueChange = { if (!titleReadOnly) title = it },
                label = { Text(if (titleReadOnly) "名称（已选）" else "名称") },
                readOnly = titleReadOnly,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = if (addSelectionLocked) {
                    {
                        IconButton(onClick = { clearSelection() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清除选择")
                        }
                    }
                } else null
            )

            if (isEdit) {
            OutlinedTextField(
                value = record, onValueChange = { record = it },
                placeholder = { Text("添加记录...") }, minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer8()
            // 分数：1–5 可再点取消（无自由输入框）
            Text(
                text = "分数",
                style = MaterialTheme.typography.labelMedium
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                app.sishi.domain.selectablePositiveScores.forEach { s ->
                    FilterChip(
                        enabled = scoreEnabled,
                        selected = scoreText == s.toString(),
                        onClick = {
                            scoreText = if (scoreText == s.toString()) "" else s.toString()
                        },
                        label = { Text("+$s") }
                    )
                }
            }
            if (!scoreEnabled) Text("添加记录后可评分；已有分数保留")
            if (!scoreEnabled || (scoreText.toIntOrNull()?.let { it !in 1..5 } == true))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("当前分数：${scoreText.ifBlank { "未评分" }}${if (scoreText == "6") "（原有记录）" else ""}", style = MaterialTheme.typography.labelSmall)
                    if (scoreEnabled && scoreText.isNotBlank()) TextButton(onClick = { scoreText = "" }) { Text("清除评分") }
                }
            Text(
                "计分规则以该时段首次评分为准；当前默认：${if (settings.singleSlotScoreLimitEnabled) "最高分计分" else "相加计分"}",
                style = MaterialTheme.typography.labelSmall
            )
            }

            Spacer8()

            if (!isEdit) {
                val visibleReminders = visibleRecurrenceReminders(
                    recurrences, dismissedReminderIds, consumedRecurrenceIds, logicalToday, blockedRecurrenceNodeIds
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "重复性任务提醒",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (dismissedReminderIds.isNotEmpty()) {
                        TextButton(onClick = { dismissedReminderIds = emptySet() }) {
                            Text("撤回")
                        }
                    }
                }
                if (visibleReminders.isEmpty()) {
                    Text(
                        text = if (recurrences.isEmpty())
                            "可在「项目 → 重复」设置；点选填入名称，不会进入今日主列表"
                        else
                            "暂无提醒（间隔未到期或已本窗隐藏，可点「撤回」恢复隐藏项）",
                        style = MaterialTheme.typography.labelSmall,
                        color = Faint,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        visibleReminders.forEach { r ->
                            val alreadyScheduled = r.isScheduledForCurrentCycle(
                                consumedRecurrenceIds, logicalToday
                            )
                            val display = r.reminderDisplay(nodes)
                            val suffix = r.reminderLabel(consumedRecurrenceIds, logicalToday).removePrefix(r.title)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { title = display.pickTitle; nodeId = display.pickNodeId; selectedRecurrenceId = r.id }) {
                                    Text(display.label + suffix, color = if (alreadyScheduled) Faint else Accent)
                                }
                                TextButton(enabled = !saving, onClick = {
                                    if (r.toConfig().kind == RecurrenceKind.INTERVAL) {
                                        saving = true
                                        scope.launch {
                                            try {
                                                withContext(NonCancellable) { onIntervalReminderDismiss(r) }
                                                dismissedReminderIds = dismissedReminderIds + r.id
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                saveError = e.message ?: "关闭提醒失败，请重试"
                                            } finally {
                                                saving = false
                                            }
                                        }
                                    } else {
                                        dismissedReminderIds = dismissedReminderIds + r.id
                                    }
                                }) {
                                    Text("×", style = MaterialTheme.typography.labelSmall, color = Faint)
                                }
                            }
                        }
                    }
                }
            }

            Spacer8()

            // 从项目里选：仅新增（紧跟在重复提醒下方）
            if (!isEdit) {
                Text(
                    text = "选择项目",
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium
                )
                ProjectTreeList(
                    nodes = nodes,
                    onPick = { node ->
                        nodeId = node.id
                        title = node.name
                        selectedRecurrenceId = null
                    },
                    onToggleCollapsed = { node ->
                        // node.collapsed already the desired value (ProjectTreeList local override)
                        scope.launch {
                            val repo = (context.applicationContext as app.sishi.SishiApp).container.repository
                            repo.updateNodeCollapsed(node.id, node.collapsed)
                        }
                    }
                )
            }

            Spacer8()

            // 日期：5 个可选日期（选中日居中，±2），与项目栏「排进日程」一致
            Text(
                text = "日期",
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                (-2..2).map { date.plusDays(it.toLong()) }.forEach { d ->
                    FilterChip(
                        selected = date == d,
                        onClick = { date = d },
                        label = { Text(dayLabelSelected(d)) }
                    )
                }
            }

            Spacer8()

            // 时段四键
            Text(
                text = "时段",
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Slot.entries.forEach { s ->
                    FilterChip(
                        selected = slot == s,
                        onClick = { slot = s },
                        label = { Text(s.label) }
                    )
                }
            }

            Spacer8()

            // 「关闭且不保存」（暗橙）+ 编辑态「删除」（暗红），并排
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { close(save = false) },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                if (isEdit) {
                    Button(
                        onClick = { onDelete?.invoke() },
                        colors = ButtonDefaults.buttonColors(containerColor = Spend),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("移除安排")
                    }
                }
            }
        }
    }
}

/** 项目选择列表（缩进展示层级）。折叠状态复用节点 collapsed 字段持久化；默认不展开（collapsed=1）。 */
@Composable
fun ProjectTreeList(
    nodes: List<NodeEntity>,
    onPick: (NodeEntity) -> Unit,
    onToggleCollapsed: (NodeEntity) -> Unit
) {
    val byParent = remember(nodes) { nodes.groupBy { it.parentId } }
    val depth = remember(nodes) { nodeDepth(nodes) }
    // Local overrides so toggle feels instant without waiting for global snapshot.
    var collapsedLocal by remember(nodes) {
        mutableStateOf(nodes.associate { it.id to it.collapsed })
    }
    fun toggle(node: NodeEntity) {
        val next = if ((collapsedLocal[node.id] ?: node.collapsed) == 1) 0 else 1
        collapsedLocal = collapsedLocal + (node.id to next)
        onToggleCollapsed(node.copy(collapsed = next))
    }
    Column {
        byParent[null].orEmpty().forEach { root ->
            ProjectTreeRow(
                byParent = byParent,
                node = root,
                depth = depth,
                collapsedLocal = collapsedLocal,
                onToggle = { toggle(it) },
                onPick = onPick
            )
        }
    }
}

@Composable
private fun ProjectTreeRow(
    byParent: Map<String?, List<NodeEntity>>,
    node: NodeEntity,
    depth: Map<String, Int>,
    collapsedLocal: Map<String, Int>,
    onToggle: (NodeEntity) -> Unit,
    onPick: (NodeEntity) -> Unit
) {
    val children = byParent[node.id].orEmpty()
    val expanded = (collapsedLocal[node.id] ?: node.collapsed) == 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ((depth[node.id] ?: 0) * 20).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (children.isNotEmpty()) {
            IconButton(onClick = { onToggle(node) }) {
                Icon(
                    imageVector = if (expanded) {
                        Icons.Outlined.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight
                    },
                    contentDescription = if (expanded) "折叠" else "展开"
                )
            }
        } else {
            Box(modifier = Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                Text("-")
            }
        }
        TextButton(
            onClick = { onPick(node) },
            modifier = Modifier.weight(1f)
        ) {
            val priorityColor = app.sishi.data.SettingsStore.priorityHighlight(androidx.compose.ui.platform.LocalContext.current)
            Text(
                node.name,
                color = if (node.isPriority) app.sishi.ui.theme.priorityAccent(priorityColor) else androidx.compose.ui.graphics.Color.Unspecified,
                fontWeight = if (node.isPriority) androidx.compose.ui.text.font.FontWeight.Bold else null,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    if (expanded) {
        children.forEach { child ->
            ProjectTreeRow(byParent, child, depth, collapsedLocal, onToggle, onPick)
        }
    }
}

private fun nodeDepth(nodes: List<NodeEntity>): Map<String, Int> {
    val byParent = nodes.groupBy { it.parentId }
    val result = mutableMapOf<String, Int>()
    fun walk(id: String?, d: Int) {
        byParent[id].orEmpty().forEach { n ->
            result[n.id] = d
            walk(n.id, d + 1)
        }
    }
    walk(null, 0)
    return result
}

@Composable
private fun Spacer8() = androidx.compose.foundation.layout.Spacer(
    modifier = Modifier.padding(vertical = 4.dp)
)
