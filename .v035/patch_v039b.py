from pathlib import Path

# Add pure helper near QuickDrop in ViewModel for testability
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
t = p.read_text(encoding="utf-8")
if "fun dropTargetIsRootGap" not in t:
    t = t.replace(
        "    enum class QuickDrop { BEFORE, INTO, AFTER }",
        '''    enum class QuickDrop { BEFORE, INTO, AFTER }

    companion object {
        /** 拖放 Y 低于其它行底边（加余量）则视为列表末尾空白 → 升为顶层。 */
        fun dropTargetIsRootGap(dragY: Float, otherBottoms: Collection<Int>, slackPx: Float = 12f): Boolean {
            if (otherBottoms.isEmpty()) return true
            return dragY > (otherBottoms.maxOrNull() ?: Int.MIN_VALUE) + slackPx
        }
    }''',
        1,
    )
    p.write_text(t, encoding="utf-8")
    print("helper added")

# Use helper in ProjectsScreen
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
t = p.read_text(encoding="utf-8")
t = t.replace(
'''                            val others = rowY.entries.filter { it.key != tgt }
                            val maxBottom = others.maxOfOrNull { it.value.bottom } ?: Int.MIN_VALUE
                            // 松手在列表末尾空白（低于所有行底）→ 顶层主题
                            if (others.isEmpty() || dragY > maxBottom + 12f) {
                                vm.quickMoveToRoot(tgt)
                            } else {''',
'''                            val others = rowY.entries.filter { it.key != tgt }
                            // 松手在列表末尾空白（低于所有行底）→ 顶层主题
                            if (ProjectsViewModel.dropTargetIsRootGap(dragY, others.map { it.value.bottom })) {
                                vm.quickMoveToRoot(tgt)
                            } else {''',
)
p.write_text(t, encoding="utf-8")
print("screen uses helper")

# Unit test
Path(r"E:\sisi\app\src\test\java\app\sishi\ui\projects").mkdir(parents=True, exist_ok=True)
Path(r"E:\sisi\app\src\test\java\app\sishi\ui\projects\V039ProjectDropTest.kt").write_text('''package app.sishi.ui.projects

import org.junit.Assert.*
import org.junit.Test

class V039ProjectDropTest {
    @Test
    fun `below all row bottoms is root gap`() {
        assertTrue(ProjectsViewModel.dropTargetIsRootGap(500f, listOf(100, 200, 300)))
        assertFalse(ProjectsViewModel.dropTargetIsRootGap(250f, listOf(100, 200, 300)))
    }

    @Test
    fun `no other rows counts as root gap`() {
        assertTrue(ProjectsViewModel.dropTargetIsRootGap(10f, emptyList()))
    }
}
''', encoding='utf-8')
print("test written")

# version
p = Path(r"E:\sisi\app\build.gradle.kts")
t = p.read_text(encoding="utf-8")
t = t.replace("versionCode = 53", "versionCode = 54")
t = t.replace('versionName = "0.3.8"', 'versionName = "0.3.9"')
p.write_text(t, encoding="utf-8")
print("version ok")
