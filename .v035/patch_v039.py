from pathlib import Path
import re

# --- ProjectsViewModel: add quickMoveToRoot ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
t = p.read_text(encoding="utf-8-sig")
if "fun quickMoveToRoot" not in t:
    needle = "    fun quickMove(targetId: String, destId: String, slot: QuickDrop) {"
    insert = '''    /** 拖到列表末尾空白：升为顶层主题（parentId = null）。 */
    fun quickMoveToRoot(targetId: String) {
        viewModelScope.launch {
            val moved = repository.reorderNode(targetId, null, null)
            if (!moved) shellVm.emitSnackbar("无法移动到自身或子孙项目下，或目标已失效")
        }
    }

    fun quickMove(targetId: String, destId: String, slot: QuickDrop) {'''
    if needle not in t:
        raise SystemExit("quickMove not found")
    t = t.replace(needle, insert, 1)
    p.write_text(t, encoding="utf-8")
    print("ViewModel quickMoveToRoot added")
else:
    print("ViewModel already has quickMoveToRoot")

# --- ProjectsScreen ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
t = p.read_text(encoding="utf-8-sig")

# Update help text if present
t = t.replace(
    "右侧抓手长按可拖动；落到上下约 1/6 插入，中间约 4/6 挂为子级。",
    "右侧抓手长按可拖动（不弹菜单）；落到上下约 1/6 插入，中间约 4/6 挂为子级；拖到列表末尾空白松手变为顶层主题。",
)

# Replace onDragStart to dismiss menu
t = t.replace(
'''                    onDragStart = { id, startY ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        draggingId = id
                        dragY = startY
                        dragOffset = 0f
                    },''',
'''                    onDragStart = { id, startY ->
                        vm.dismissMenu()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        draggingId = id
                        dragY = startY
                        dragOffset = 0f
                    },''',
)

# Replace onDragEnd with empty-space-to-root logic
old_end = '''                    onDragEnd = {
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
                    }'''

new_end = '''                    onDragEnd = {
                        val tgt = draggingId
                        draggingId = null
                        if (tgt != null) {
                            val others = rowY.entries.filter { it.key != tgt }
                            val maxBottom = others.maxOfOrNull { it.value.bottom } ?: Int.MIN_VALUE
                            // 松手在列表末尾空白（低于所有行底）→ 顶层主题
                            if (others.isEmpty() || dragY > maxBottom + 12f) {
                                vm.quickMoveToRoot(tgt)
                            } else {
                                val dest = others.minByOrNull {
                                    kotlin.math.abs((it.value.top + it.value.bottom) / 2f - dragY)
                                }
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
                    }'''

if old_end in t:
    t = t.replace(old_end, new_end)
    print("onDragEnd replaced")
else:
    print("onDragEnd NOT FOUND")

# Replace ProjectNodeRowFlat body: combinedClickable only on content, not handle
old_row = '''    val isDragging = draggingId == node.id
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
}'''

new_row = '''    val isDragging = draggingId == node.id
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
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 点击/长按菜单仅覆盖抓手以外区域，避免长按抓手弹出菜单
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
    Spacer(Modifier.height(6.dp))
}'''

if old_row in t:
    t = t.replace(old_row, new_row)
    print("row replaced exact")
else:
    print("row NOT exact - try regex")
    t2, n = re.subn(
        r"    val isDragging = draggingId == node\.id\n    Row\([\s\S]*?Spacer\(Modifier\.height\(6\.dp\)\)\n\}",
        new_row.rstrip("\n"),
        t,
        count=1,
    )
    print("regex", n)
    t = t2

p.write_text(t, encoding="utf-8")
print("done", "quickMoveToRoot" in Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt").read_text(encoding="utf-8"))
