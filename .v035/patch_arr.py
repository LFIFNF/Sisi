from pathlib import Path
import re

# --- ArrangementSheet ---
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet\ArrangementSheet.kt")
t = p.read_text(encoding="utf-8-sig")

# Fix deprecated icon
if "automirrored.outlined.KeyboardArrowRight" not in t:
    t = t.replace(
        "import androidx.compose.material.icons.outlined.KeyboardArrowRight\n",
        "import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight\n",
    )
    t = t.replace("Icons.Outlined.KeyboardArrowRight", "Icons.AutoMirrored.Outlined.KeyboardArrowRight")

# Remove historyData subscription for policy - use settings only
old_policy = '''            val formRepository = remember(sessionToken) { session.repository(sessionToken) }
            val snapshot by formRepository.historyData.collectAsState(initial = null)
            val rule = snapshot?.policies?.firstOrNull { it.date == date.toString() && it.slot == slot.storage }?.rule
            Text(if (rule != null) "此时段：${if (rule == "MAX") "最高分计分" else "相加计分"}（已锁定）"
                else "首次评分将采用：${if (settings.singleSlotScoreLimitEnabled) "最高分计分" else "相加计分"}", style = MaterialTheme.typography.labelSmall)
'''
# encoding may differ for Chinese - use regex
t2, n = re.subn(
    r"            val formRepository = remember\(sessionToken\) \{ session\.repository\(sessionToken\) \}\n"
    r"            val snapshot by formRepository\.historyData\.collectAsState\(initial = null\)\n"
    r"            val rule = snapshot\?\.policies\?\.firstOrNull \{ it\.date == date\.toString\(\) && it\.slot == slot\.storage \}\?\.rule\n"
    r"            Text\(if \(rule != null\).*?\n"
    r"                else \".*?\", style = MaterialTheme\.typography\.labelSmall\)\n",
    '            Text(\n'
    '                "计分规则以该时段首次评分为准；当前默认：${if (settings.singleSlotScoreLimitEnabled) \"最高分计分\" else \"相加计分\"}",\n'
    '                style = MaterialTheme.typography.labelSmall\n'
    '            )\n',
    t,
    count=1,
)
print("policy replace", n)
t = t2 if n else t

# Remove unused sessionToken if we removed formRepository
if "formRepository" not in t and "val sessionToken by session.state.collectAsState()" in t:
    t = t.replace("    val sessionToken by session.state.collectAsState()\n", "")

# ProjectTreeList: groupBy + local collapsed overrides
old_tree = '''@Composable
fun ProjectTreeList(
    nodes: List<NodeEntity>,
    onPick: (NodeEntity) -> Unit,
    onToggleCollapsed: (NodeEntity) -> Unit
) {
    val depth = remember(nodes) { nodeDepth(nodes) }
    Column {
        nodes.filter { it.parentId == null }.forEach { root ->
            ProjectTreeRow(
                nodes = nodes,
                node = root,
                depth = depth,
                onToggle = onToggleCollapsed,
                onPick = onPick
            )
        }
    }
}
'''

new_tree = '''@Composable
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
'''

if old_tree in t:
    t = t.replace(old_tree, new_tree)
    print("tree list replaced exact")
else:
    t2, n = re.subn(
        r"@Composable\nfun ProjectTreeList\([\s\S]*?\n\}\n\n@Composable\nprivate fun ProjectTreeRow\(",
        new_tree + "\n@Composable\nprivate fun ProjectTreeRow(",
        t,
        count=1,
    )
    print("tree list regex", n)
    t = t2

new_row = '''@Composable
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
            Text(node.name, modifier = Modifier.fillMaxWidth())
        }
    }
    if (expanded) {
        children.forEach { child ->
            ProjectTreeRow(byParent, child, depth, collapsedLocal, onToggle, onPick)
        }
    }
}
'''

t2, n = re.subn(
    r"@Composable\nprivate fun ProjectTreeRow\([\s\S]*?\n\}\n\nprivate fun nodeDepth",
    new_row + "\nprivate fun nodeDepth",
    t,
    count=1,
)
print("tree row", n)
t = t2 if n else t

# nodeDepth can use groupBy too
t = t.replace(
'''private fun nodeDepth(nodes: List<NodeEntity>): Map<String, Int> {
    val result = mutableMapOf<String, Int>()
    fun walk(id: String?, d: Int) {
        nodes.filter { it.parentId == id }.forEach { n ->
            result[n.id] = d
            walk(n.id, d + 1)
        }
    }
    walk(null, 0)
    return result
}''',
'''private fun nodeDepth(nodes: List<NodeEntity>): Map<String, Int> {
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
}'''
)

p.write_text(t, encoding="utf-8")
print("ArrangementSheet done", "byParent" in t, "formRepository" in t)
