from pathlib import Path
import re

vm = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
t = vm.read_text(encoding="utf-8")

# Ensure IntRect import if we use it in companion - better use simple bottoms/tops
# Add DropTarget sealed + resolveDropTarget after dropTargetIsRootGap

old = '''    companion object {
        /** 松手 Y 低于所有其它行底边（含余量）视为列表末尾空白 → 升为顶层。 */
        fun dropTargetIsRootGap(dragY: Float, otherBottoms: Collection<Int>, slackPx: Float = 12f): Boolean {
            if (otherBottoms.isEmpty()) return true
            return dragY > (otherBottoms.maxOrNull() ?: Int.MIN_VALUE) + slackPx
        }
    }'''

# Encoding may be garbled - match structurally
m = re.search(
    r"companion object \{.*?fun dropTargetIsRootGap\([^)]*\)[^{]*\{.*?^\s{4}\}",
    t,
    re.M | re.S,
)
if not m:
    raise SystemExit("companion block not found")

new_companion = '''    companion object {
        /** 松手 Y 低于所有其它行底边（含余量）视为列表末尾空白 → 升为顶层。 */
        fun dropTargetIsRootGap(dragY: Float, otherBottoms: Collection<Int>, slackPx: Float = 12f): Boolean {
            if (otherBottoms.isEmpty()) return true
            return dragY > (otherBottoms.maxOrNull() ?: Int.MIN_VALUE) + slackPx
        }

        /** 拖拽落点预览/提交共用：按灰线 Y 与现有 1/6·4/6·1/6 规则解析。 */
        sealed class DropTarget {
            data object Root : DropTarget()
            data class OnRow(val destId: String, val slot: QuickDrop) : DropTarget()
        }

        data class RowBounds(val id: String, val top: Int, val bottom: Int)

        fun resolveDropTarget(dragY: Float, others: List<RowBounds>, slackPx: Float = 12f): DropTarget? {
            if (others.isEmpty() || dropTargetIsRootGap(dragY, others.map { it.bottom }, slackPx)) {
                return DropTarget.Root
            }
            val dest = others.minByOrNull { abs((it.top + it.bottom) / 2f - dragY) } ?: return null
            val top = dest.top.toFloat()
            val bot = dest.bottom.toFloat()
            val sixth = (bot - top) / 6f
            val slot = when {
                dragY < top + sixth -> QuickDrop.BEFORE
                dragY > bot - sixth -> QuickDrop.AFTER
                else -> QuickDrop.INTO
            }
            return DropTarget.OnRow(dest.id, slot)
        }
    }'''

# Need kotlin.math.abs import in ViewModel
if "import kotlin.math.abs" not in t:
    t = t.replace(
        "import kotlinx.coroutines.isActive",
        "import kotlinx.coroutines.isActive\nimport kotlin.math.abs",
    )

t = t[: m.start()] + new_companion + t[m.end() :]
vm.write_text(t, encoding="utf-8")
print("ViewModel patched", m.start(), m.end())
