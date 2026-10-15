package app.sishi.ui.projects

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
