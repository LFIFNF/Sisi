from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
t = p.read_text(encoding="utf-8-sig")

if "AutoMirrored.Outlined.KeyboardArrowRight" not in t:
    t = t.replace(
        "import androidx.compose.material.icons.outlined.KeyboardArrowRight\n",
        "import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight\n",
    )
    t = t.replace("Icons.Outlined.KeyboardArrowRight", "Icons.AutoMirrored.Outlined.KeyboardArrowRight")

t = re.sub(
    r"\s*is ProjectsViewModel\.Sheet\.Move -> MoveDialog\([\s\S]*?\n        \)\n",
    "\n",
    t,
    count=1,
)
t = re.sub(r"\n@Composable\nprivate fun MoveDialog\([\s\S]*?\n\}\n\s*\Z", "\n", t)

helper = '''
/** Flatten visible (expanded) nodes for LazyColumn virtualization. */
private fun flattenVisible(nodes: List<NodeEntity>): List<Pair<NodeEntity, Int>> {
    val byParent = nodes.groupBy { it.parentId }
    val out = mutableListOf<Pair<NodeEntity, Int>>()
    fun walk(parentId: String?, depth: Int) {
        byParent[parentId].orEmpty().sortedBy { it.sortIndex }.forEach { n ->
            out += n to depth
            if (n.collapsed == 0) walk(n.id, depth + 1)
        }
    }
    walk(null, 0)
    return out
}

'''

if "flattenVisible" not in t:
    t = t.replace(
        "@Composable\nfun ProjectsScreen(container: AppContainer, shellVm: AppShellViewModel) {",
        helper + "@Composable\nfun ProjectsScreen(container: AppContainer, shellVm: AppShellViewModel) {",
    )

m = re.search(
    r"        LazyColumn\(\n            modifier = Modifier\.fillMaxSize\(\),\n            contentPadding = PaddingValues\(bottom = 16\.dp\)\n        \) \{[\s\S]*?            if \(nodes\.isEmpty\(\)\) \{[\s\S]*?            \}\n        \}",
    t,
)
print("lazy match", bool(m))

new_lazy = r'''        val visible = remember(nodes) { flattenVisible(nodes) }
        // Keep rowY only for currently visible rows (avoid drop onto collapsed ghosts).
        LaunchedEffect(visible.map { it.first.id }) {
            val ids = visible.map { it.first.id }.toSet()
            rowY.keys.filter { it !in ids }.forEach { rowY.remove(it) }
        }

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
                    dragOffset = dragOffset,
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
                        val tgt = draggingId
                        draggingId = null
                        if (tgt != null) {
                            val dest = rowY.entries
                                .filter { it.key != tgt }
                                .minByOrNull { kotlin.math.abs((it.value.top + it.value.bottom) / 2f - dragY) }
                            if (dest != null) {
                                val top = dest.value.top.toFloat()
                                val bot = dest.value.bottom.toFloat()
                                val sixth = (bot - top) / 6f
                                val slot = when {
                                    dragY < top + sixth -> ProjectsViewModel.QuickDrop.BEFORE
                                    dragY > bot - sixth -> ProjectsViewModel.QuickDrop.AFTER
                                    else -> ProjectsViewModel.QuickDrop.INTO
                                }
                                vm.quickMove(tgt, dest.key, slot)
                            }
                        }
                    }
                )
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
        }'''

if m:
    t = t[: m.start()] + new_lazy + t[m.end() :]
    print("replaced LazyColumn")
else:
    raise SystemExit("FAILED LazyColumn")

flat_row = r'''
/** Flat row for LazyColumn; only the dragged row applies translation. */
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
    dragOffset: Float,
    onDragStart: (String, Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val isDragging = draggingId == node.id
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(start = (depth * 20).dp)
            .graphicsLayer {
                translationY = if (isDragging) dragOffset else 0f
                alpha = if (isDragging) 0.5f else 1f
            }
            .background(Paper, RoundedCornerShape(12.dp))
            .onGloballyPositioned { coords ->
                val b = coords.boundsInWindow()
                rowY[node.id] = IntRect(
                    b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()
                )
            }
            .combinedClickable(
                onClick = {
                    if (hasChildren) onToggle(node) else onPick(node)
                },
                onLongClick = { onLongClick(node) }
            )
            .padding(vertical = 12.dp),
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
                        onDragEnd = { onDragEnd() }
                    )
                }
        )
    }
    Spacer(Modifier.height(6.dp))
}

'''

t2, n = re.subn(
    r"\n@OptIn\(ExperimentalFoundationApi::class\)\n@Composable\nprivate fun ProjectNodeRow\([\s\S]*?\n\}\n\n/\*\* 项目统一",
    "\n" + flat_row + "\n/** 项目统一",
    t,
    count=1,
)
print("row replace count", n)
if n == 0:
    # keep both: append flat and leave old (compile error) - try looser
    t2, n = re.subn(
        r"\n/\*\* 递归渲染节点树。[\s\S]*?\nprivate fun ProjectNodeRow\([\s\S]*?\n\}\n\n/\*\*",
        "\n" + flat_row + "\n/**",
        t,
        count=1,
    )
    print("row replace alt", n)

t = t2 if n else t
# If old ProjectNodeRow still present and unused, remove it separately
if "private fun ProjectNodeRow(" in t and "ProjectNodeRowFlat" in t:
    t3, n3 = re.subn(
        r"\n@OptIn\(ExperimentalFoundationApi::class\)\n@Composable\nprivate fun ProjectNodeRow\([\s\S]*?\n\}\n",
        "\n",
        t,
        count=1,
    )
    print("removed old row", n3)
    t = t3

p.write_text(t, encoding="utf-8")
print("ok", "ProjectNodeRowFlat" in t, "flattenVisible" in t, "MoveDialog" in t, "ProjectNodeRow(" in t)
