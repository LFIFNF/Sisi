package app.sishi.data.repo

import androidx.room.withTransaction
import app.sishi.data.db.*
import app.sishi.domain.*

/** Business writes run inside the repository's session transaction. */
internal class ArrangementWrites(private val dao: SishiDao, private val db: SishiDatabase) {
    suspend fun editArrangement(a: ArrangementEntity, baseline: ArrangementEntity? = null): Unit {
        val current = dao.arrangementById(a.id) ?: error("安排已删除，请重新打开")
        if (baseline != null) check(current == baseline) { "安排已改变，请重新打开" }
        val score = if (dao.settings()!!.recordScoringEnabled && a.record.isBlank()) current.score else a.score
        dao.updateArrangement(current.copy(date = a.date, slot = a.slot, title = a.title,
            nodeId = a.nodeId, score = score, record = app.sishi.domain.normalizeRecord(a.record),
            sourcePath = arrangementSource(a, current)))
    }

    private suspend fun arrangementSource(a: ArrangementEntity, current: ArrangementEntity?): String = when {
        a.nodeId == null -> ""
        current != null && current.nodeId == a.nodeId && current.hasHistory() -> current.sourcePath
        current != null && current.nodeId == a.nodeId && a.sourcePath.isNotEmpty() -> a.sourcePath
        else -> encodeSource(sourceChain(dao.allNodes(), a.nodeId)).ifEmpty { a.sourcePath }
    }

    suspend fun addArrangement(a: ArrangementEntity): Unit {
        val recurrence = a.sourceRecurrenceId?.let { dao.recurrence(it) }
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        val existing = if (recurrence != null) dao.allArrangements().filter { it.sourceRecurrenceId == recurrence.id } else emptyList()
        val previous = if (recurrence == null) null else if (recurrence.isScheduledForCurrentCycle(setOf(recurrence.id).takeIf { existing.isNotEmpty() } ?: emptySet(), today)) {
            existing.maxByOrNull { it.createdAt }?.reminderWaitingSinceBefore
        } else recurrence.reminderWaitingDate(today)?.toString()
        dao.insertArrangement(a.copy(record = app.sishi.domain.normalizeRecord(a.record), sourcePath = arrangementSource(a, dao.arrangementById(a.id)),
            reminderWaitingSinceBefore = previous))
    }

    suspend fun updateArrangement(a: ArrangementEntity): Unit {
        dao.updateArrangement(a.copy(record = app.sishi.domain.normalizeRecord(a.record), sourcePath = arrangementSource(a, dao.arrangementById(a.id))))
    }

    suspend fun deleteArrangement(id: String): Unit {
        db.withTransaction {
            val removed = dao.arrangementById(id)
            dao.deleteArrangements(listOf(id))
            val recurrenceId = removed?.sourceRecurrenceId
            val recurrence = recurrenceId?.let { dao.recurrence(it) }
            if (removed != null && recurrence != null) {
                val remaining = dao.allArrangements()
                    .filter { it.sourceRecurrenceId == recurrence.id }
                    .map { it.date }
                val updated = recurrence.afterArrangementRemoved(removed.date, remaining, removed.reminderWaitingSinceBefore)
                if (updated != recurrence) dao.upsertRecurrence(updated)
            }
        }
    }

    suspend fun deleteArrangementUndoable(id: String): ArrangementDeleteSnapshot? {
        val arrangement = dao.arrangementById(id) ?: return null
        val before = arrangement.sourceRecurrenceId?.let { dao.recurrence(it) }
        deleteArrangement(id)
        val after = arrangement.sourceRecurrenceId?.let { dao.recurrence(it) }
        return ArrangementDeleteSnapshot(arrangement, before, after)
    }

    suspend fun restoreArrangementDelete(snapshot: ArrangementDeleteSnapshot): Unit {
        check(dao.arrangementById(snapshot.arrangement.id) == null) { "安排已存在，无法撤销删除" }
        val id = snapshot.arrangement.sourceRecurrenceId
        if (id != null) {
            check(sameRecurrenceExceptIgnoreConflict(snapshot.recurrenceAfter, dao.recurrence(id))) { "重复提醒已有后续修改，无法撤销删除" }
        }
        dao.insertArrangement(snapshot.arrangement)
        snapshot.recurrenceBefore?.let { dao.upsertRecurrence(it) }
    }
}
