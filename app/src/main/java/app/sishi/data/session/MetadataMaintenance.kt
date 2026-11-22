package app.sishi.data.session

import app.sishi.data.db.SishiDao
import app.sishi.domain.HistoryMembershipIndex
import app.sishi.domain.initialScorePolicies
import app.sishi.domain.repairNodeCycles
import app.sishi.domain.withArrangementSources
import app.sishi.domain.withCompletionEvents

/** A null baseline requests full repair for initialization, restore or an unchecked mode. */
internal suspend fun maintainMetadata(dao: SishiDao, current: DataSnapshot, before: DataSnapshot? = null) {
    val nodesChanged = before == null || before.nodes != current.nodes
    val topologyChanged = before == null || (nodesChanged &&
        before.nodes.associate { it.id to it.parentId } != current.nodes.associate { it.id to it.parentId })
    val namesChanged = before == null || (nodesChanged &&
        before.nodes.associate { it.id to it.name } != current.nodes.associate { it.id to it.name })
    val nodeCompletionChanged = before == null || (nodesChanged &&
        before.nodes.associate { it.id to it.completedAt } != current.nodes.associate { it.id to it.completedAt })

    val nodes = if (topologyChanged) repairNodeCycles(current.nodes) else current.nodes
    if (nodes !== current.nodes) {
        val fixes = nodes.filterIndexed { index, node -> node != current.nodes[index] }
        if (fixes.isNotEmpty()) dao.updateNodes(fixes)
    }
    val nodesById by lazy { nodes.associateBy { it.id } }
    val changedArrangements by lazy {
        changedRows(before?.arrangements.orEmpty(), current.arrangements) { it.id }
    }
    val sourceCandidates = if (topologyChanged || namesChanged) current.arrangements else changedArrangements
    val arrangementFixes = if (sourceCandidates.isEmpty()) emptyList() else
        withArrangementSources(sourceCandidates, nodesById)
            .filterIndexed { index, row -> row != sourceCandidates[index] }
    if (arrangementFixes.isNotEmpty()) dao.updateArrangements(arrangementFixes)

    val completionFixes = if (nodeCompletionChanged || before?.completions != current.completions) {
        changedRows(current.completions, withCompletionEvents(current.completions, nodesById)) { it.id }
    } else emptyList()
    if (completionFixes.isNotEmpty()) dao.saveCompletions(completionFixes)

    val scoreCandidates = if (before?.policies != current.policies) current.arrangements else changedArrangements
    if (scoreCandidates.isNotEmpty()) {
        val existing = current.policies.mapTo(hashSetOf()) { it.date to it.slot }
        val missing = initialScorePolicies(scoreCandidates, current.settings.singleSlotScoreLimitEnabled)
            .filter { (it.date to it.slot) !in existing }
        if (missing.isNotEmpty()) dao.insertPolicies(missing)
    }

    if (current.suppressions.isEmpty()) return
    // Existing members are sticky. Add matches for changed rows, or rebuild the candidates
    // when tree membership, suppression rules or the saved members themselves have changed.
    val fullMembership = topologyChanged || before?.suppressions != current.suppressions ||
        before?.members != current.members
    val memberArrangements = if (fullMembership) current.arrangements else changedArrangements
    val memberCompletions = if (fullMembership) current.completions else
        changedRows(before?.completions.orEmpty(), current.completions) { it.id }
    if (!fullMembership && memberArrangements.isEmpty() && arrangementFixes.isEmpty() &&
        memberCompletions.isEmpty() && completionFixes.isEmpty()) return
    val index = HistoryMembershipIndex(
        nodes,
        (memberArrangements + arrangementFixes).associateBy { it.id }.values.toList(),
        (memberCompletions + completionFixes).associateBy { it.id }.values.toList()
    )
    val existingMembers = current.members.toHashSet()
    val additions = current.suppressions.flatMap(index::matchingMembers).filter { it !in existingMembers }
    if (additions.isNotEmpty()) dao.insertMembers(additions)
}

private inline fun <T> changedRows(before: List<T>, current: List<T>, id: (T) -> String): List<T> {
    if (before == current) return emptyList()
    val oldRows = before.associateBy(id)
    return current.filter { oldRows[id(it)] != it }
}
