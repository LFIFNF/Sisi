from pathlib import Path
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
t = p.read_text(encoding="utf-8")
# Insert dropPreview once before Box, remove per-item calc
needle = """        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    listTopInWindow = coords.boundsInWindow().top
                }
        ) {"""
if needle not in t:
    raise SystemExit("box not found")
hoist = """        val dropOthers = rowY.entries
            .filter { it.key != draggingId }
            .map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
        val dropPreview = if (draggingId != null) {
            ProjectsViewModel.resolveDropTarget(dragY, dropOthers)
        } else null

""" + needle
t = t.replace(needle, hoist, 1)
# Remove per-item others/dropPreview
old_item = """                    val hasChildren = nodes.any { it.parentId == node.id }
                    val others = rowY.entries
                        .filter { it.key != draggingId }
                        .map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
                    val dropPreview = if (draggingId != null) {
                        ProjectsViewModel.resolveDropTarget(dragY, others)
                    } else null
                    ProjectNodeRowFlat("""
new_item = """                    val hasChildren = nodes.any { it.parentId == node.id }
                    ProjectNodeRowFlat("""
if old_item not in t:
    raise SystemExit("per-item block missing")
t = t.replace(old_item, new_item, 1)
# Simplify root preview overlay to use dropPreview / dropOthers
old_root = """                val othersPrev = rowY.entries.filter { it.key != draggingId }
                val preview = ProjectsViewModel.resolveDropTarget(
                    dragY,
                    othersPrev.map { ProjectsViewModel.RowBounds(it.key, it.value.top, it.value.bottom) }
                )
                if (preview == ProjectsViewModel.DropTarget.Root && othersPrev.isNotEmpty()) {
                    val bottomLocal = (othersPrev.maxOf { it.value.bottom } - listTopInWindow).toInt() + 4"""
new_root = """                if (dropPreview == ProjectsViewModel.DropTarget.Root && dropOthers.isNotEmpty()) {
                    val bottomLocal = (dropOthers.maxOf { it.bottom } - listTopInWindow).toInt() + 4"""
if old_root not in t:
    raise SystemExit("root preview block missing")
t = t.replace(old_root, new_root, 1)
p.write_text(t, encoding="utf-8")
print("hoist ok")
