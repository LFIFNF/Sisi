package app.sishi.domain

import org.junit.Assert.*
import org.junit.Test

class V0411ArrangementSelectionTest {
    @Test
    fun projectPick_locks() {
        assertTrue(isArrangementNameLockedBySelection(nodeId = "n1", selectedRecurrenceId = null))
    }

    @Test
    fun standaloneReminder_locksWithoutNode() {
        assertTrue(isArrangementNameLockedBySelection(nodeId = null, selectedRecurrenceId = "r1"))
    }

    @Test
    fun themedReminder_locks() {
        assertTrue(isArrangementNameLockedBySelection(nodeId = "n1", selectedRecurrenceId = "r1"))
    }

    @Test
    fun cleared_unlocked() {
        assertFalse(isArrangementNameLockedBySelection(null, null))
    }
}
