from pathlib import Path

path = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
t = path.read_text(encoding="utf-8")

# --- imports for overlay ---
adds = [
    ("import androidx.compose.foundation.layout.height\n", "import androidx.compose.foundation.layout.height\nimport androidx.compose.foundation.layout.offset\n"),
    ("import androidx.compose.ui.unit.IntRect\n", "import androidx.compose.ui.unit.IntOffset\nimport androidx.compose.ui.unit.IntRect\n"),
    ("import androidx.compose.ui.graphics.graphicsLayer\n", "import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.graphicsLayer\n"),
]
for old, new in adds:
    if old in t and new not in t:
        t = t.replace(old, new, 1)

# help text: update if we can find a stable substring about 抓手
# skip if garbled; we'll set via known ASCII-free approach later

# Replace drag state block: remove dragOffset, add listTopInWindow + preview
old_state = """    val rowY = remember { mutableStateMapOf<String, IntRect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    var dragOffset by remember { mutableStateOf(0f) }"""

new_state = """    val rowY = remember { mutableStateMapOf<String, IntRect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    var listTopInWindow by remember { mutableStateOf(0f) }"""

if old_state not in t:
    raise SystemExit("state block missing")
t = t.replace(old_state, new_state, 1)

# Wrap LazyColumn in Box with overlay — find from LazyColumn to closing of Column's list section
# Replace the LazyColumn(...) { ... } block carefully.

marker_start = "        LazyColumn(\n            modifier = Modifier.fillMaxSize(),\n            contentPadding = PaddingValues(bottom = 16.dp)\n        ) {"
if marker_start not in t:
    raise SystemExit("LazyColumn start missing")

# Find end: after empty-state item closing before `    }` of Column — the LazyColumn ends at line before `    }` that closes Column
# Use the comment after LazyColumn: `    }\n\n    // ` for menu
idx0 = t.index(marker_start)
# Find matching end of LazyColumn: look for `\n        }\n    }\n\n    //`
end_marker = "\n        }\n    }\n\n    // "
# Actually after LazyColumn there's `        }` then `    }` for Column
# From dump: LazyColumn closes, then `    }` closes Column, then menu.
end_idx = t.index("\n        }\n    }\n\n    // ", idx0)
# end_idx points to before LazyColumn's closing `        }` — wait the pattern includes LazyColumn close + Column close
# Structure:
#        LazyColumn { ... }
#    }  // Column
# So pattern `\n        }\n    }\n\n    // ` — the first `        }` closes LazyColumn

lazy_end = end_idx + len("\n        }")  # position after LazyColumn close
lazy_block = t[idx0:lazy_end]

new_lazy = '''        Box(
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
                    val others = rowY.entries
                        .filter { it.key != draggingId }
                        .map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
                    val dropPreview = if (draggingId != null) {
                        ProjectsViewModel.resolveDropTarget(dragY, others)
                    } else null
                    ProjectNodeRowFlat(
                        node = node,
                        depth = depth,
                        hasChildren = hasChildren,
                        onToggle = { vm.toggleCollapsed(it) },
                        onPick = { vm.onMenuSchedule(it) },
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
                val othersPrev = rowY.entries.filter { it.key != draggingId }
                val preview = ProjectsViewModel.resolveDropTarget(
                    dragY,
                    othersPrev.map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
                )
                if (preview == ProjectsViewModel.DropTarget.Root && othersPrev.isNotEmpty()) {
                    val bottomLocal = (othersPrev.maxOf { it.value.bottom } - listTopInWindow).toInt() + 4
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
        }'''

t = t[:idx0] + new_lazy + t[lazy_end:]

# Replace ProjectNodeRowFlat entirely
fn_start = t.index("/** Flat row for LazyColumn")
fn_end = t.index("\n\n\n/** ", fn_start)  # next doc comment before NameInputSheet
# In file it's `\n\n\n/** 项目统一` or similar - find NameInputSheet
fn_end = t.index("@OptIn(ExperimentalMaterial3Api::class)\n@Composable\ninternal fun NameInputSheet", fn_start)
# Include blank lines before NameInputSheet - keep a newline
new_fn = '''/** Flat row: 拖拽时原行半透明留位；落点预览 BEFORE/AFTER 画插入条，INTO 高亮。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectNodeRowFlat(
    node: NodeEntity,
    depth: Int,
    hasChildren: Boolean,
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
                        onClick = {
                            if (hasChildren) onToggle(node) else onPick(node)
                        },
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
                    text = node.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Fg,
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


'''

t = t[:fn_start] + new_fn + t[fn_end:]

# Bump help text about gray line — try replace a unique English-free pattern in the help Text
# Find `text = "` after 说明 comment near projects - the long help string
import re
help_m = re.search(r'(Text\(\s*text = ")([^"]{20,})("\s*,\s*\n\s*style = MaterialTheme\.typography\.labelSmall)', t)
if help_m:
    new_help = (
        "点按一行：折叠/展开同级；长按左侧：子级、编辑、删除。"
        "右侧抓手长按拖动：原项半透明留位，灰线跟手；列表按灰线预览落点"
        "（上约1/6插入前、中约4/6收为子级、下约1/6插入后；松到列表末尾空白升为顶层主题）。"
        "无箭头表示没有子级。"
    )
    t = t[: help_m.start(2)] + new_help + t[help_m.end(2) :]
    print("help updated")
else:
    print("help not found, skip")

path.write_text(t, encoding="utf-8")
print("screen written", len(t))
