package app.sishi.ui.projects

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import app.sishi.data.db.NodeEntity
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.domain.isTrailingGroup
import app.sishi.domain.manualTargets
import app.sishi.domain.menuLabelFrom
import app.sishi.domain.priorityAncestorIds
import app.sishi.domain.projectStatus
import app.sishi.domain.topicDisplayOrder
import androidx.compose.material3.HorizontalDivider
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Paper


@Composable
internal fun ProjectTreeSection(vm: ProjectsViewModel, nodes: List<NodeEntity>) {
    val haptic = LocalHapticFeedback.current
    val priorityColor by app.sishi.data.SettingsStore.priorityHighlightFlow(androidx.compose.ui.platform.LocalContext.current)
        .collectAsState(initial = "GREEN")

    // 拖拽共享状态：每行窗口 y 范围、当前拖动中的节点与指针 y
    val rowY = remember { mutableStateMapOf<String, IntRect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    var listTopInWindow by remember { mutableStateOf(0f) }
    // 树（只展示未完成节点）
    val visible = remember(nodes) { flattenVisible(nodes) }
    // 含优先子孙的祖先（不含顶层主题），用于名称高亮
    val priorityAncestors = remember(nodes) { priorityAncestorIds(nodes) }
    // Keep rowY only for currently visible rows (avoid drop onto collapsed ghosts).
    LaunchedEffect(visible.map { it.first.id }) {
        val ids = visible.map { it.first.id }.toSet()
        rowY.keys.filter { it !in ids }.forEach { rowY.remove(it) }
    }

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

}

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
