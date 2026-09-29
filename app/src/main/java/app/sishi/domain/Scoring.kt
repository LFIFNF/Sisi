package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.SlotScorePolicy

fun scoreBySlot(arrangements: List<ArrangementEntity>, policies: List<SlotScorePolicy>): Map<Pair<String, String>, Int> {
    val rules = policies.associate { (it.date to it.slot) to it.rule }
    return arrangements.filter { it.score != null }.groupBy { it.date to it.slot }.mapValues { (key, rows) ->
        if (rules[key] == "MAX") rows.maxOf { it.score!! } else rows.sumOf { it.score!! }
    }
}

fun initialScorePolicies(arrangements: List<ArrangementEntity>, limited: Boolean = false) =
    arrangements.filter { it.score != null }.map { SlotScorePolicy(it.date, it.slot, if (limited) "MAX" else "SUM") }.distinct()
