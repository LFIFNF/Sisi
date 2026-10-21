from pathlib import Path
import re

# version bump
g = Path(r"E:\sisi\app\build.gradle.kts")
gt = g.read_text(encoding="utf-8")
gt2 = gt.replace('versionCode = 54', 'versionCode = 55').replace('versionName = "0.3.9"', 'versionName = "0.3.10"')
if gt2 == gt:
    raise SystemExit("version bump failed")
g.write_text(gt2, encoding="utf-8")

# hoist dropPreview outside items — optional polish via quick check of screen
screen = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
s = screen.read_text(encoding="utf-8")

# Fix nested type: in Kotlin companion nested classes are ProjectsViewModel.DropTarget OK
# But RowBounds might need to be ProjectsViewModel.Companion.RowBounds in some versions — usually not.

# Write test
test = Path(r"E:\sisi\app\src\test\java\app\sishi\ui\projects\V0310ProjectDropPreviewTest.kt")
test.write_text('''package app.sishi.ui.projects

import org.junit.Assert.*
import org.junit.Test

class V0310ProjectDropPreviewTest {
    private fun rows(vararg bounds: Triple<String, Int, Int>) =
        bounds.map { ProjectsViewModel.RowBounds(it.first, it.second, it.third) }

    @Test
    fun `upper sixth is BEFORE`() {
        val hit = ProjectsViewModel.resolveDropTarget(105f, rows(Triple("a", 100, 160)))
        assertEquals(
            ProjectsViewModel.DropTarget.OnRow("a", ProjectsViewModel.QuickDrop.BEFORE),
            hit
        )
    }

    @Test
    fun `middle band is INTO`() {
        val hit = ProjectsViewModel.resolveDropTarget(130f, rows(Triple("a", 100, 160)))
        assertEquals(
            ProjectsViewModel.DropTarget.OnRow("a", ProjectsViewModel.QuickDrop.INTO),
            hit
        )
    }

    @Test
    fun `lower sixth is AFTER`() {
        val hit = ProjectsViewModel.resolveDropTarget(155f, rows(Triple("a", 100, 160)))
        assertEquals(
            ProjectsViewModel.DropTarget.OnRow("a", ProjectsViewModel.QuickDrop.AFTER),
            hit
        )
    }

    @Test
    fun `below last bottom is Root`() {
        val hit = ProjectsViewModel.resolveDropTarget(
            400f,
            rows(Triple("a", 100, 160), Triple("b", 170, 230))
        )
        assertEquals(ProjectsViewModel.DropTarget.Root, hit)
    }

    @Test
    fun `empty others is Root`() {
        assertEquals(ProjectsViewModel.DropTarget.Root, ProjectsViewModel.resolveDropTarget(10f, emptyList()))
    }
}
''', encoding="utf-8")
print("version+test ok")
