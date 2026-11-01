package app.sishi.domain

import app.sishi.data.db.*

data class OperationState(val nodes: List<NodeEntity>, val arrangements: List<ArrangementEntity>, val completions: List<NodeCompletionEntity>,
    val recurrences: List<RecurrenceEntity> = emptyList())
data class OperationUndo(val before: OperationState, val after: OperationState)

fun <T> changedIds(before: List<T>, after: List<T>, id: (T) -> String): Set<String> {
    val b = before.associateBy(id); val a = after.associateBy(id)
    return (b.keys + a.keys).filter { b[it] != a[it] }.toSet()
}

fun canUndoOperation(undo: OperationUndo, current: OperationState): Boolean {
    fun <T> unchanged(before: List<T>, after: List<T>, now: List<T>, id: (T) -> String,
                      same: (T?, T?) -> Boolean = { a, b -> a == b }): Boolean {
        val ids = changedIds(before, after, id); val expected = after.associateBy(id); val actual = now.associateBy(id)
        return ids.all { same(expected[it], actual[it]) }
    }
    if (!unchanged(undo.before.nodes, undo.after.nodes, current.nodes, { it.id }) ||
        !unchanged(undo.before.arrangements, undo.after.arrangements, current.arrangements, { it.id }) ||
        !unchanged(undo.before.completions, undo.after.completions, current.completions, { it.id }) ||
        !unchanged(undo.before.recurrences, undo.after.recurrences, current.recurrences, { it.id }, ::sameRecurrenceExceptIgnoreConflict)) return false
    val nodes = changedIds(undo.before.nodes, undo.after.nodes) { it.id }
    // Refuse newly created dependents and changed sibling order instead of removing later work.
    if (current.nodes.any { it.parentId in nodes && it !in undo.after.nodes }) return false
    if (current.arrangements.any { it.nodeId in nodes && it !in undo.after.arrangements }) return false
    if (current.completions.any { it.nodeId in nodes && it !in undo.after.completions }) return false
    return true
}
