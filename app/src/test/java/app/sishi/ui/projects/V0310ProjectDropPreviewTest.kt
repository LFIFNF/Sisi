package app.sishi.ui.projects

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
