package app.sishi.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.data.db.ArrangementEntity
import app.sishi.di.AppContainer
import app.sishi.domain.Slot
import app.sishi.domain.NodeIndex
import app.sishi.domain.nodeIdsBlockingRecurrence
import app.sishi.domain.selectableNodesForArrangement
import app.sishi.domain.currentSlot
import app.sishi.domain.label
import app.sishi.domain.shortDate
import app.sishi.domain.weekdayCn
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.ArrangementSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.Bg
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Muted
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Spend
import app.sishi.ui.theme.TabularNumbers
import app.sishi.ui.theme.Serif
import java.time.LocalDate
import kotlinx.coroutines.flow.filter

@Composable
fun TodayScreen(container: AppContainer, shellVm: AppShellViewModel, menu: @Composable () -> Unit) {
    val vm: TodayViewModel = viewModel { TodayViewModel(container.repository, shellVm) }
    val state by vm.state.collectAsState()
    val settings by container.session.settings.collectAsState()
    val widgetAdd by shellVm.widgetAdd.collectAsState()
    val haptic = LocalHapticFeedback.current
    var menuAnchor by remember { mutableStateOf(IntRect.Zero) }

    LaunchedEffect(widgetAdd) {
        if (widgetAdd) {
            vm.showAdd(state.today)
            shellVm.consumeAdd()
        }
    }

    TodayDateNavigation(state, shellVm, menu) { listState, range ->
        // 多天任务列表：每天一个区块，四个时段始终显示
        val activeNodes = remember(state.nodes) { state.nodes }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("today-task-list")
                .semantics { this[TodayViewportDate] = range.taskDate(listState.firstVisibleItemIndex) },
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(
                count = range.taskItemCount,
                key = { index ->
                    val date = range.taskDate(index)
                    val part = index % TodayDateRange.ITEMS_PER_DAY
                    when (part) {
                        0 -> "h_$date"
                        TodayDateRange.ITEMS_PER_DAY - 1 -> "v_$date"
                        else -> "s_${date}_${Slot.entries[part - 1]}"
                    }
                }
            ) { index ->
                val date = range.taskDate(index)
                when (val part = index % TodayDateRange.ITEMS_PER_DAY) {
                    0 -> DayHeader(date, state.today, date == state.selectedDate)
                    TodayDateRange.ITEMS_PER_DAY - 1 -> HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                        color = Muted.copy(alpha = 0.15f)
                    )
                    else -> {
                        val slot = Slot.entries[part - 1]
                        SlotSection(
                            slot = slot,
                            arrangements = state.arrangementsOf(date, slot),
                            nodes = activeNodes,
                            highlight = state.highlightTarget == (date to slot),
                            onClick = { vm.showEdit(it) },
                            onEmptyClick = { vm.showAdd(date, slot) },
                            onLongClick = { arr, bounds ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuAnchor = bounds
                                vm.openMenu(arr)
                            }
                        )
                    }
                }
            }
        }
    }

    // 添加 / 编辑安排 Sheet
    when (val s = vm.sheetState) {
        is TodayViewModel.SheetState.Add -> {
            val nodeIndex = remember(state.nodes) { NodeIndex(state.nodes) }
            ArrangementSheet(
                initial = null,
                initialDate = s.date,
                nodes = selectableNodesForArrangement(nodeIndex).filter { it.completedAt == null },
                recurrences = state.recurrences,
                blockedRecurrenceNodeIds = nodeIdsBlockingRecurrence(nodeIndex),
                consumedRecurrenceIds = state.arrangements.mapNotNull { it.sourceRecurrenceId }.toSet(),
                logicalToday = state.today,
                recordScoringEnabled = settings.recordScoringEnabled,
                singleSlotScoreLimitEnabled = settings.singleSlotScoreLimitEnabled,
                defaultSlot = s.defaultSlot ?: currentSlot(),
                onSave = { date, title, slot, score, nodeId, record, sourceRecurrenceId ->
                    vm.saveArrangement(date, title, slot, score, nodeId, record, sourceRecurrenceId)
                },
                onToggleCollapsed = vm::setArrangementNodeCollapsed,
                onReminderDismiss = { r -> vm.dismissRecurrenceReminder(r.id, state.today) },
                onReminderWindowOpened = { vm.restartVisibleReminders() },
                onDismiss = { vm.dismissSheet() }
            )
        }
        is TodayViewModel.SheetState.Edit -> {
            ArrangementSheet(
                initial = s.arrangement,
                initialDate = runCatching { LocalDate.parse(s.arrangement.date) }
                    .getOrDefault(state.today),
                nodes = emptyList(), // 编辑态禁止「从项目里选」
                recurrences = emptyList(),
                logicalToday = state.today,
                recordScoringEnabled = settings.recordScoringEnabled,
                singleSlotScoreLimitEnabled = settings.singleSlotScoreLimitEnabled,
                defaultSlot = currentSlot(),
                onSave = { date, title, slot, score, nodeId, record, sourceRecurrenceId ->
                    vm.saveArrangement(date, title, slot, score, nodeId, record, sourceRecurrenceId)
                },
                onDelete = { vm.deleteArrangementFromEdit(s.arrangement) },
                onDismiss = { vm.dismissSheet() }
            )
        }
        TodayViewModel.SheetState.Hidden -> Unit
        is TodayViewModel.SheetState.AddProgress -> Unit // 单独在下方用「添加节点」弹窗处理
    }

    // 长按动作菜单：项目任务 → 添加节点 / 标记完成(或取消完成) / 添加新安排 / 移除安排；
    // 普通任务（未挂项目）不提供「添加节点」「标记完成/取消完成」
    vm.menuTarget?.let { target ->
        val isDone = target.completedAt != null
        val isProjectTask = target.nodeId != null
        ActionMenuSheet(
            actions = buildList {
                if (isProjectTask) {
                    add(MenuAction("添加节点") { vm.showAddProgress(target, false) })
                    add(MenuAction("修改节点") { vm.showAddProgress(target, true) })
                    if (isDone) {
                        add(MenuAction("取消完成") { vm.cancelComplete(target) })
                    } else {
                        add(MenuAction("标记完成") { vm.completeArrangement(target.id) })
                    }
                }
                add(MenuAction("添加新安排") {
                    vm.dismissMenu()
                    vm.showAdd(LocalDate.parse(target.date))
                })
                add(MenuAction("移除安排", danger = true) { vm.deleteArrangement(target.id) })
            },
            anchorBounds = menuAnchor,
            onDismiss = { vm.dismissMenu() }
        )
    }

    // 「添加节点 / 修改节点」输入框
    (vm.sheetState as? TodayViewModel.SheetState.AddProgress)?.let { s ->
        val nodeName = state.nodes.firstOrNull { it.id == s.arrangement.nodeId }?.name ?: s.arrangement.title
        AddProgressSheet(
            nodeName = nodeName,
            initial = s.initialName,
            isEdit = s.isEdit,
            onConfirm = { name, markCompleted -> vm.saveProgress(name, markCompleted) },
            onDismiss = { vm.dismissSheet() }
        )
    }

}

/** 每天区块的标题行：日期。今日文字块深灰底浅黄字（仅包文字）。 */
@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, selected: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isToday = date == today
        Text(
            text = "${shortDate(date)} ${weekdayCn(date)}",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Serif,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> WidgetHlFg
                    selected -> Accent
                    date.isBefore(today) -> Muted
                    else -> Fg
                }
            ),
            // 今日：仅文字块铺深灰底（wrap 内容）；其他日子占满行把得分与 + 推右
            modifier = if (isToday) {
                Modifier
                    .background(WidgetHlBg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            } else {
                Modifier.weight(1f)
            }
        )
        if (isToday) {
            Spacer(Modifier.weight(1f))
        }
    }
}

/** 「添加节点 / 修改节点」输入框：显式完成保存才标记完成，非显式关闭保存不标记完成。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProgressSheet(
    nodeName: String,
    initial: String,
    isEdit: Boolean,
    onConfirm: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    ModalBottomSheet(
        onDismissRequest = {
            if (name.isNotBlank()) onConfirm(name.trim(), false)
            onDismiss()
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = if (isEdit) "修改节点 · $nodeName" else "添加节点 · $nodeName",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("节点名称") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed, !isEdit)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEdit) "保存修改" else "完成并保存")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlotSection(
    slot: Slot,
    arrangements: List<ArrangementEntity>,
    nodes: List<app.sishi.data.db.NodeEntity>,
    highlight: Boolean = false,
    onClick: (ArrangementEntity) -> Unit,
    onEmptyClick: () -> Unit,
    onLongClick: (ArrangementEntity, IntRect) -> Unit
) {
    // 时段名固定宽度：第一条任务与其同行，后续任务按此宽度缩进对齐
    // 点击时段名 = 添加新安排（与空时段卡片点击效果一致），无论该时段是否已有安排
    val slotNameMod = if (highlight) {
        Modifier
            .width(36.dp)
            .clickable { onEmptyClick() }
            .background(WidgetHlBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    } else {
        Modifier
            .width(36.dp)
            .clickable { onEmptyClick() }
            .padding(vertical = 2.dp)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val first = arrangements.firstOrNull()
        // 首行：时段名 + 第一条任务同行；标签按任务卡片高度垂直居中
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = slotNameMod,
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slot.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (highlight) WidgetHlFg else Fg
                )
            }
            Spacer(Modifier.width(4.dp))
            if (first != null) {
                TaskCard(
                    a = first,
                    nodes = nodes,
                    modifier = Modifier.weight(1f),
                    onClick = { onClick(first) },
                    onLongClick = { bounds -> onLongClick(first, bounds) }
                )
            } else {
                EmptySlotCard(
                    modifier = Modifier.weight(1f),
                    onClick = onEmptyClick
                )
            }
        }
        // 其余任务：与第一条任务左对齐往下排
        arrangements.drop(1).forEach { a ->
            Spacer(Modifier.height(6.dp))
            Row {
                Spacer(Modifier.width(40.dp)) // 时段名(36) + 间隔(4)
                TaskCard(
                    a = a,
                    nodes = nodes,
                    modifier = Modifier.weight(1f),
                    onClick = { onClick(a) },
                    onLongClick = { bounds -> onLongClick(a, bounds) }
                )
            }
        }
    }
}

/** 单条任务卡片：Paper 圆角底，已完成半透明 + 删除线。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskCard(
    a: ArrangementEntity,
    nodes: List<app.sishi.data.db.NodeEntity>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (IntRect) -> Unit
) {
    val done = a.completedAt != null
    var bounds by remember { mutableStateOf(IntRect.Zero) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Paper, RoundedCornerShape(12.dp))
            .alpha(if (done) 0.5f else 1f) // 已完成 50% 透明度
            .onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                bounds = IntRect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
            }
            .combinedClickable(onClick = onClick, onLongClick = { onLongClick(bounds) })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 从项目排进日程的任务：显示层级路径（子级 - 上一级 - … - 主题）
        val titleText = app.sishi.domain.todaySourceLabel(a, nodes)
        Column(Modifier.weight(1f)) {
        Text(
            text = titleText,
            style = MaterialTheme.typography.bodyLarge.copy(
                textDecoration = if (done) TextDecoration.LineThrough else null
            ),
            color = if (done) Muted else Fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
            app.sishi.ui.components.RecordSummary(a.record, MaterialTheme.typography.labelMedium.copy(color = Muted), compact = false)
        }
        a.score?.let {
            Text(
                text = if (it > 0) "+$it" else it.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFeatureSettings = TabularNumbers.fontFeatureSettings,
                    color = when {
                        it > 0 -> Accent
                        it < 0 -> Spend
                        else -> Muted
                    }
                )
            )
        }
    }
}

@Composable
private fun EmptySlotCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(44.dp)
            .background(Bg, RoundedCornerShape(12.dp))
            .border(1.dp, Paper, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    )
}
