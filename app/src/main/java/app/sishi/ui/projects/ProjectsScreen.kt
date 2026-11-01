package app.sishi.ui.projects

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.data.db.NodeEntity
import app.sishi.di.AppContainer
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.ui.sheet.NodeEditSheet
import app.sishi.ui.sheet.StandaloneRecurrenceSheet
import app.sishi.domain.summaryLabel
import app.sishi.domain.allowsRecurrence
import app.sishi.domain.effectiveStatus
import app.sishi.domain.isTrailingGroup
import app.sishi.domain.manualTargets
import app.sishi.domain.menuLabelFrom
import app.sishi.domain.kindOrder
import app.sishi.domain.nodeIdsBlockingRecurrence
import app.sishi.domain.priorityAncestorIds
import app.sishi.domain.projectStatus
import app.sishi.domain.topicDisplayOrder
import androidx.compose.material3.HorizontalDivider
import app.sishi.domain.logicalToday
import app.sishi.domain.reminderStatus
import app.sishi.domain.toConfig
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Spend
import kotlin.math.abs


/** Flatten visible (expanded) nodes for LazyColumn virtualization. */
private fun flattenVisible(nodes: List<NodeEntity>): List<Pair<NodeEntity, Int>> {
    val byParent = nodes.groupBy { it.parentId }
    val out = mutableListOf<Pair<NodeEntity, Int>>()
    fun walk(parentId: String?, depth: Int) {
        val children = byParent[parentId].orEmpty()
        val ordered = if (parentId == null) topicDisplayOrder(children) else children.sortedBy { it.sortIndex }
        ordered.forEach { n ->
            out += n to depth
            if (n.collapsed == 0) walk(n.id, depth + 1)
        }
    }
    walk(null, 0)
    return out
}

@Composable
fun ProjectsScreen(container: AppContainer, shellVm: AppShellViewModel) {
    val vm: ProjectsViewModel = viewModel { ProjectsViewModel(container.repository, shellVm) }
    val nodes by vm.nodes.collectAsState()
    val recurrences by vm.recurrences.collectAsState()
    val arrangements by vm.arrangements.collectAsState()
    val consumedRecurrenceIds = remember(arrangements) { arrangements.mapNotNull { it.sourceRecurrenceId }.toSet() }
    val blockedNodeIds = remember(nodes) { nodeIdsBlockingRecurrence(nodes) }
    val selectedDate by shellVm.selectedDate.collectAsState()
    val nightBelongsToPrevious by shellVm.nightBelongsToPrevious.collectAsState()
    val today = logicalToday(nightBelongsToPrevious = nightBelongsToPrevious)
    val haptic = LocalHapticFeedback.current
    val priorityColor by app.sishi.data.SettingsStore.priorityHighlightFlow(androidx.compose.ui.platform.LocalContext.current)
        .collectAsState(initial = "GREEN")

    // 拖拽共享状态：每行窗口 y 范围、当前拖动中的节点与指针 y
    val rowY = remember { mutableStateMapOf<String, IntRect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    var listTopInWindow by remember { mutableStateOf(0f) }
    var recurrenceMenu by remember { mutableStateOf<app.sishi.data.db.RecurrenceEntity?>(null) }
    val recurrenceRowBounds = remember { mutableStateMapOf<String, IntRect>() }

    LaunchedEffect(recurrences) {
        val ids = recurrences.map { it.id }.toSet()
        recurrenceRowBounds.keys.filter { it !in ids }.forEach { recurrenceRowBounds.remove(it) }
    }


    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏：项目标题 + 添加主题
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "项目",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                if (vm.segment == 0) vm.onMenuAddTopic() else vm.openAddRecurrence()
            }) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = if (vm.segment == 0) "添加主题" else "添加重复性活动",
                    tint = Accent
                )
            }
        }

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


        // 树（只展示未完成节点）
        val visible = remember(nodes) { flattenVisible(nodes) }
        // 含优先子孙的祖先（不含顶层主题），用于名称高亮
        val priorityAncestors = remember(nodes) { priorityAncestorIds(nodes) }
        // Keep rowY only for currently visible rows (avoid drop onto collapsed ghosts).
        LaunchedEffect(visible.map { it.first.id }) {
            val ids = visible.map { it.first.id }.toSet()
            rowY.keys.filter { it !in ids }.forEach { rowY.remove(it) }
        }

        if (vm.segment == 0) {
        val dropOthers = rowY.entries
            .filter { it.key != draggingId }
            .map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
        val dropPreview = if (draggingId != null) {
            ProjectsViewModel.resolveDropTarget(dragY, dropOthers)
        } else null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    listTopInWindow = coords.boundsInWindow().top
                }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    count = visible.size,
                    key = { visible[it].first.id }
                ) { index ->
                    val (node, depth) = visible[index]
                    val hasChildren = nodes.any { it.parentId == node.id }
                    // 第一个「未开始／暂停／阶段性结束」主题上方画分隔线，与正在进行的主题隔开
                    val startsTrailingGroup = depth == 0 && node.projectStatus().isTrailingGroup() &&
                        visible.take(index).none { it.second == 0 && it.first.projectStatus().isTrailingGroup() } &&
                        index > 0
                    Column {
                    if (startsTrailingGroup) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            color = Faint.copy(alpha = 0.4f)
                        )
                    }
                    ProjectNodeRowFlat(
                        node = node,
                        depth = depth,
                        hasChildren = hasChildren,
                        isPriorityAncestor = node.id in priorityAncestors,
                        priorityColor = app.sishi.ui.theme.priorityAccent(priorityColor),
                        onToggle = { vm.toggleCollapsed(it) },
                        onPick = { vm.onMenuEditNode(it) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.openMenu(it)
                        },
                        rowY = rowY,
                        draggingId = draggingId,
                        dropPreview = dropPreview,
                        onDragStart = { id, startY ->
                            vm.dismissMenu()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingId = id
                            dragY = startY
                        },
                        onDrag = { delta ->
                            dragY += delta
                        },
                        onDragEnd = {
                            val tgt = draggingId
                            draggingId = null
                            if (tgt != null) {
                                val othersEnd = rowY.entries
                                    .filter { it.key != tgt }
                                    .map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
                                when (val hit = ProjectsViewModel.resolveDropTarget(dragY, othersEnd)) {
                                    null -> Unit
                                    ProjectsViewModel.DropTarget.Root -> vm.quickMoveToRoot(tgt)
                                    is ProjectsViewModel.DropTarget.OnRow ->
                                        vm.quickMove(tgt, hit.destId, hit.slot)
                                }
                            }
                        }
                    )
                    }
                }
                if (nodes.isEmpty()) {
                    item {
                        Text(
                            text = "还没有项目，点右上角 + 新建主题",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Faint,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
            // 跟手灰线（窗口坐标 → 列表局部）
            if (draggingId != null) {
                val localY = (dragY - listTopInWindow).toInt()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .offset { IntOffset(0, localY) }
                        .padding(horizontal = 12.dp)
                        .background(Color(0xFF9E9E9E), RoundedCornerShape(1.dp))
                )
                // 末尾升根：在列表底边再画一条落点预览线
                if (dropPreview == ProjectsViewModel.DropTarget.Root && dropOthers.isNotEmpty()) {
                    val bottomLocal = (dropOthers.maxOf { it.bottom } - listTopInWindow).toInt() + 4
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .offset { IntOffset(0, bottomLocal) }
                            .padding(horizontal = 12.dp)
                            .background(Accent, RoundedCornerShape(1.dp))
                    )
                }
            }
        }
        } else {
            val orderedRecurrences = remember(recurrences) { app.sishi.domain.recurrenceDisplayOrder(recurrences) }
            LazyColumn(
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
                items(orderedRecurrences.size, key = { orderedRecurrences[it].id }) { index ->
                    val r = orderedRecurrences[index]
                    // 方式分组分隔线（间隔→周→月→年）
                    if (index > 0 && orderedRecurrences[index - 1].kindOrder() != r.kindOrder()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            color = Faint.copy(alpha = 0.4f)
                        )
                    }
                    val linked = r.nodeId?.let { id ->
                        val node = nodes.firstOrNull { it.id == id } ?: return@let null
                        // 有父级显示父节点名；顶层（parentId == null）显示自身
                        node.parentId?.let { pid -> nodes.firstOrNull { it.id == pid }?.name } ?: node.name
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .background(Paper, RoundedCornerShape(12.dp))
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInWindow()
                                recurrenceRowBounds[r.id] = IntRect(
                                    left = b.left.toInt(),
                                    top = b.top.toInt(),
                                    right = b.right.toInt(),
                                    bottom = b.bottom.toInt()
                                )
                            }
                            .combinedClickable(
                                onClick = { vm.openEditRecurrence(r) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    recurrenceMenu = r
                                }
                            )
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
                            val blockedByProject = r.nodeId != null && r.nodeId in blockedNodeIds
                            val reminderStatus = r.reminderStatus(consumedRecurrenceIds, today, blockedByProject)
                            Text(
                                reminderStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = Faint
                            )
                        }
                    }
                }
            }
        }
    }

    // 长按动作菜单
    recurrenceMenu?.let { r ->
        ActionMenuSheet(
            actions = listOf(
                MenuAction("编辑") { recurrenceMenu = null; vm.openEditRecurrence(r) },
                MenuAction(if (r.isPaused) "恢复提醒" else "暂停重复") {
                    recurrenceMenu = null
                    if (r.isPaused && r.nodeId != null && r.nodeId in blockedNodeIds) {
                        shellVm.emitSnackbar("所属项目未在进行中，请先在主题里开始或恢复项目")
                    } else {
                        vm.setRecurrencePaused(r.id, !r.isPaused)
                    }
                },
                MenuAction("删除", danger = true) {
                    recurrenceMenu = null
                    vm.deleteRecurrence(r.id)
                }
            ),
            anchorBounds = recurrenceRowBounds[r.id] ?: IntRect.Zero,
            onDismiss = { recurrenceMenu = null }
        )
    }

    vm.menuTarget?.let { node ->
        // 状态选项只对顶层主题出现，子级菜单不显示
        val statusActions = if (node.parentId == null) {
            val current = node.projectStatus()
            current.manualTargets().map { target ->
                MenuAction(target.menuLabelFrom(current)) { vm.setTopicStatus(node, target) }
            }
        } else emptyList()
        ActionMenuSheet(
            actions = listOf(
                MenuAction("标记完成") { vm.markComplete(node.id) },
                MenuAction(if (node.isPriority) "取消优先" else "优先进行") { vm.togglePriority(node) }
            ) + statusActions + listOf(
                MenuAction("改名") { vm.onMenuEdit(node) },
                MenuAction("删除", danger = true) { vm.onMenuDelete(node) }
            ),
            anchorBounds = rowY[node.id] ?: IntRect.Zero,
            onDismiss = { vm.dismissMenu() }
        )
    }

    // Sheet：排进日程 / 添加 / 改名 / 移动
    when (val s = vm.sheet) {
        ProjectsViewModel.Sheet.Hidden -> Unit
        is ProjectsViewModel.Sheet.Edit -> NodeEditSheet(
            nodeId = s.node.id,
            nodeName = s.node.name,
            defaultDate = selectedDate,
            existing = vm.recurrenceFor(s.node.id),
            recurrenceAllowed = effectiveStatus(nodes, s.node.id)?.allowsRecurrence() != false,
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
            onMarkComplete = { vm.markComplete(s.node.id) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddRecurrence -> StandaloneRecurrenceSheet(
            onSave = { title, config, existingId ->
                vm.saveStandaloneRecurrence(title, config, existingId)
            },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.EditRecurrence -> StandaloneRecurrenceSheet(
            existing = s.entity,
            onSave = { title, config, existingId ->
                vm.saveStandaloneRecurrence(title, config, existingId, s.entity.nodeId)
            },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddNode -> NameInputSheet(
            title = s.title,
            initial = "",
            onConfirm = { name -> vm.saveAddNode(s.parentId, name, s.insertFirst) },
            onContinue = { name -> vm.saveAddNodeAndContinue(s.parentId, name, s.insertFirst) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.Rename -> NameInputSheet(
            title = "编辑名称",
            initial = s.node.name,
            onConfirm = { name -> vm.saveRename(s.node, name) },
            onDelete = { vm.deleteNodeFromRename(s.node) },
            onDismiss = { vm.dismissSheet() }
        )
    }

}

/** 递归渲染节点树。右侧抓手长按拖动；行本身点击折叠／排程，长按打开菜单。 */

/** Flat row: 拖拽时原行半透明留位；落点预览 BEFORE/AFTER 画插入条，INTO 高亮。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectNodeRowFlat(
    node: NodeEntity,
    depth: Int,
    hasChildren: Boolean,
    isPriorityAncestor: Boolean,
    priorityColor: Color,
    onToggle: (NodeEntity) -> Unit,
    onPick: (NodeEntity) -> Unit,
    onLongClick: (NodeEntity) -> Unit,
    rowY: androidx.compose.runtime.snapshots.SnapshotStateMap<String, IntRect>,
    draggingId: String?,
    dropPreview: ProjectsViewModel.DropTarget?,
    onDragStart: (String, Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val isDragging = draggingId == node.id
    val onMe = dropPreview as? ProjectsViewModel.DropTarget.OnRow
    val showBefore = onMe != null && onMe.destId == node.id && onMe.slot == ProjectsViewModel.QuickDrop.BEFORE
    val showAfter = onMe != null && onMe.destId == node.id && onMe.slot == ProjectsViewModel.QuickDrop.AFTER
    val showInto = onMe != null && onMe.destId == node.id && onMe.slot == ProjectsViewModel.QuickDrop.INTO
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showBefore) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(start = (depth * 20).dp)
                    .height(3.dp)
                    .background(Accent, RoundedCornerShape(1.dp))
            )
            Spacer(Modifier.height(2.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(start = (depth * 20).dp)
                .graphicsLayer {
                    // v0.3.10：原项不跟手，仅半透明留位
                    alpha = if (isDragging) 0.45f else 1f
                }
                .background(
                    if (showInto) Accent.copy(alpha = 0.22f) else Paper,
                    RoundedCornerShape(12.dp)
                )
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    rowY[node.id] = IntRect(
                        b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()
                    )
                }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = { onPick(node) },
                        onLongClick = { onLongClick(node) }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                    if (hasChildren) {
                        Icon(
                            imageVector = if (node.collapsed == 1) {
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight
                            } else {
                                Icons.Outlined.KeyboardArrowDown
                            },
                            contentDescription = if (node.collapsed == 1) "展开" else "折叠",
                            modifier = Modifier.clickable { onToggle(node) }
                        )
                    } else {
                        Text(text = "-", style = MaterialTheme.typography.bodyLarge, color = Faint)
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (node.parentId == null && node.projectStatus() != app.sishi.domain.ProjectStatus.ACTIVE)
                        "${node.name}（${node.projectStatus().label}）" else node.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (node.isPriority || isPriorityAncestor) priorityColor else Fg,
                    fontWeight = if (node.isPriority) androidx.compose.ui.text.font.FontWeight.Bold else null,
                    modifier = Modifier.weight(1f)
                )
            }
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = "拖动",
                tint = Faint,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .pointerInput(node.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { off ->
                                val top = rowY[node.id]?.top?.toFloat() ?: 0f
                                onDragStart(node.id, top + off.y)
                            },
                            onDrag = { change, off ->
                                change.consume()
                                onDrag(off.y)
                            },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() }
                        )
                    }
            )
        }
        if (showAfter) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(start = (depth * 20).dp)
                    .height(3.dp)
                    .background(Accent, RoundedCornerShape(1.dp))
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NameInputSheet(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onContinue: (suspend (String) -> Boolean)? = null,
    onDelete: (() -> Unit)? = null, // 编辑态显示「删除」
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val submitScope = androidx.compose.runtime.rememberCoroutineScope()
    val snackbarState = app.sishi.ui.shell.LocalActionSnackbarHostState.current
    // 自动聚焦并弹出输入法
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    ModalBottomSheet(
        onDismissRequest = {
            // 关闭即保存：名称非空才保存，否则直接关闭
            if (!saving) {
                if (name.isNotBlank()) onConfirm(name.trim())
                onDismiss()
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            error?.let { Text(it, color = Spend) }
            if (snackbarState != null) SnackbarHost(snackbarState)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                enabled = !saving,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("名称") },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
            Spacer(Modifier.height(16.dp))
            // 「关闭且不保存」（暗橙）+ 编辑态「删除」（暗红），并排
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                if (onContinue != null) {
                    Button(
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.isNotEmpty() && !saving) {
                                saving = true; error = null
                                submitScope.launch {
                                    try { if (onContinue(trimmed)) name = "" }
                                    catch (e: Exception) { error = e.message ?: "保存失败，请重试" }
                                    finally { saving = false }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (saving) "正在保存…" else "继续添加")
                    }
                }
                if (onDelete != null) {
                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = Spend),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("删除")
                    }
                }
            }
        }
    }
}
