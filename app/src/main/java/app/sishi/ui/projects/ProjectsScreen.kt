package app.sishi.ui.projects

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.TouchApp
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
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.data.db.NodeEntity
import app.sishi.di.AppContainer
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.ui.sheet.ScheduleSheet
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Spend
import kotlin.math.abs

/** 快速编辑高亮色：深灰底 + 浅黄字（与今日栏一致）。 */
private val QuickBg = androidx.compose.ui.graphics.Color(0xFF423D36)
private val QuickFg = androidx.compose.ui.graphics.Color(0xFFF0E2B0)

@Composable
fun ProjectsScreen(container: AppContainer, shellVm: AppShellViewModel) {
    val vm: ProjectsViewModel = viewModel { ProjectsViewModel(container.repository, shellVm) }
    val nodes by vm.nodes.collectAsState()
    val selectedDate by shellVm.selectedDate.collectAsState()
    val haptic = LocalHapticFeedback.current
    val quickEdit = vm.quickEdit

    // 拖拽共享状态：每行窗口 y 范围、当前拖动中的节点与指针 y
    val rowY = remember { mutableStateMapOf<String, IntRect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    var dragOffset by remember { mutableStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏：项目标题 + 快速编辑切换 + 添加主题
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "项目",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.weight(1f))
            // 快速编辑开关：开启时深灰底浅黄字
            IconButton(onClick = { vm.toggleQuickEdit() }) {
                Box(
                    modifier = Modifier
                        .background(if (quickEdit) QuickBg else Paper, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.TouchApp,
                        contentDescription = "快速编辑",
                        tint = if (quickEdit) QuickFg else Accent
                    )
                }
            }
            IconButton(onClick = { vm.onMenuAddTopic() }) {
                Icon(Icons.Outlined.Add, contentDescription = "添加主题", tint = Accent)
            }
        }

        // 说明
        Text(
            text = if (quickEdit)
                "快速编辑中：点击名称直接编辑；长按拖动，落到两行中间插入队列，压在某条上松手即作为其子级。"
            else
                "长按一项可添加同级、添加子级、编辑或删除。无折叠箭头表示没有子级。",
            style = MaterialTheme.typography.labelSmall,
            color = Faint,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        // 树（只展示未完成节点）
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            nodes.filter { it.parentId == null }.forEach { root ->
                item(key = root.id) {
                    ProjectNodeRow(
                        node = root,
                        depth = 0,
                        allNodes = nodes,
                        quickEdit = quickEdit,
                        onToggle = { vm.toggleCollapsed(it) },
                        onPick = { vm.onMenuSchedule(it) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.openMenu(it)
                        },
                        onQuickEditClick = { vm.onMenuEdit(it) },
                        rowY = rowY,
                        draggingId = draggingId,
                        dragOffset = dragOffset,
                        dragY = { y -> dragY = y },
                        onDragStart = { id, startY ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingId = id
                            dragY = startY
                            dragOffset = 0f
                        },
                        onDrag = { delta ->
                            dragY += delta
                            dragOffset += delta
                        },
                        onDragEnd = {
                            val t = draggingId
                            draggingId = null
                            if (t != null) {
                                // 找最近命中行（排除自己）
                                val dest = rowY.entries
                                    .filter { it.key != t }
                                    .minByOrNull { abs((it.value.top + it.value.bottom) / 2f - dragY) }
                                if (dest != null) {
                                    val top = dest.value.top.toFloat()
                                    val bot = dest.value.bottom.toFloat()
                                    val third = (bot - top) / 3f
                                    val slot = when {
                                        dragY < top + third -> ProjectsViewModel.QuickDrop.BEFORE
                                        dragY > bot - third -> ProjectsViewModel.QuickDrop.AFTER
                                        else -> ProjectsViewModel.QuickDrop.INTO
                                    }
                                    vm.quickMove(t, dest.key, slot)
                                }
                            }
                        }
                    )
                }
            }
            if (nodes.isEmpty()) {
                item {
                    Text(
                        text = "还没有项目，点右上角 + 添加主题",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Faint,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
    }

    // 长按动作菜单（快速编辑关闭时）
    vm.menuTarget?.let { node ->
        ActionMenuSheet(
            actions = listOf(
                MenuAction("添加同级") { vm.onMenuAddSibling(node) },
                MenuAction("添加子级") { vm.onMenuAddChild(node) },
                MenuAction("标记完成") { vm.markComplete(node.id) },
                MenuAction("编辑") { vm.onMenuEdit(node) },
                MenuAction("删除", danger = true) { vm.onMenuDelete(node) }
            ),
            anchorBounds = rowY[node.id] ?: IntRect.Zero,
            onDismiss = { vm.dismissMenu() }
        )
    }

    // Sheet：排进日程 / 添加 / 改名 / 移动
    when (val s = vm.sheet) {
        ProjectsViewModel.Sheet.Hidden -> Unit
        is ProjectsViewModel.Sheet.Schedule -> ScheduleSheet(
            nodeName = s.node.name,
            defaultDate = selectedDate,
            onSchedule = { title, date, slot -> vm.scheduleNode(s.node, title, date, slot) },
            onComplete = { vm.markComplete(s.node.id) },
            onDismiss = { title ->
                if (title.isNotBlank() && title != s.node.name) {
                    vm.renameNode(s.node, title)
                } else {
                    vm.dismissSheet()
                }
            }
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
        is ProjectsViewModel.Sheet.Move -> MoveDialog(
            target = s.node,
            candidates = vm.moveCandidates(s.node),
            onPick = { newParent -> vm.moveNode(s.node.id, newParent) },
            onDismiss = { vm.dismissSheet() }
        )
    }

}

/** 递归渲染节点树。快速编辑模式下：点击=编辑，长按=拖动移动。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectNodeRow(
    node: NodeEntity,
    depth: Int,
    allNodes: List<NodeEntity>,
    quickEdit: Boolean,
    onToggle: (NodeEntity) -> Unit,
    onPick: (NodeEntity) -> Unit,
    onLongClick: (NodeEntity) -> Unit,
    onQuickEditClick: (NodeEntity) -> Unit,
    rowY: androidx.compose.runtime.snapshots.SnapshotStateMap<String, IntRect>,
    draggingId: String?,
    dragOffset: Float,
    dragY: (Float) -> Unit,
    onDragStart: (String, Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val children = allNodes.filter { it.parentId == node.id }.sortedBy { it.sortIndex }
    Column {
        // 快速编辑与普通模式分开挂手势：快速编辑时长按只启动拖动，绝不弹菜单
        val gesture = if (quickEdit) {
            Modifier
                .clickable { onQuickEditClick(node) }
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
                        onDragEnd = { onDragEnd() }
                    )
                }
        } else {
            Modifier.combinedClickable(
                onClick = {
                    if (children.isNotEmpty()) onToggle(node) else onPick(node)
                },
                onLongClick = { onLongClick(node) }
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(start = (depth * 20).dp)
                .graphicsLayer {
                    translationY = if (draggingId == node.id) dragOffset else 0f
                    alpha = if (draggingId == node.id) 0.5f else 1f
                }
                .background(Paper, RoundedCornerShape(12.dp))
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    rowY[node.id] = IntRect(
                        b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()
                    )
                }
                .then(gesture)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 箭头区固定 28dp：有子级显示可点箭头，无子级显示减号
            Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                if (children.isNotEmpty()) {
                    Icon(
                        imageVector = if (node.collapsed == 1) {
                            Icons.Outlined.KeyboardArrowRight
                        } else {
                            Icons.Outlined.KeyboardArrowDown
                        },
                        contentDescription = if (node.collapsed == 1) "展开" else "折叠",
                        modifier = Modifier.clickable { onToggle(node) }
                    )
                } else {
                    Text(
                        text = "-",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Faint
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = node.name,
                style = MaterialTheme.typography.bodyLarge,
                color = Fg
            )
        }
        Spacer(Modifier.height(6.dp))
        if (node.collapsed == 0) {
            children.forEach { child ->
                ProjectNodeRow(
                    child, depth + 1, allNodes, quickEdit,
                    onToggle, onPick, onLongClick, onQuickEditClick,
                    rowY, draggingId, dragOffset, dragY, onDragStart, onDrag, onDragEnd
                )
            }
        }
    }
}

/** 项目统一输入弹窗（添加主题 / 添加同级 / 添加子级 / 编辑名称）：底部弹出，关闭即保存，名称空则直接关闭。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameInputSheet(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onContinue: ((String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null, // 编辑态显示「删除」
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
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
            if (name.isNotBlank()) onConfirm(name.trim())
            onDismiss()
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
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
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                if (onContinue != null) {
                    Button(
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.isNotEmpty()) {
                                onContinue(trimmed)
                                name = ""
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("继续添加")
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

@Composable
private fun MoveDialog(
    target: NodeEntity,
    candidates: List<NodeEntity?>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移动「${target.name}」到") },
        text = {
            Column {
                TextButton(onClick = { onPick(null) }) {
                    Text("作为主题（顶层）", color = Accent)
                }
                candidates.filterNotNull().forEach { candidate ->
                    TextButton(onClick = { onPick(candidate.id) }) {
                        Text(candidate.name)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
