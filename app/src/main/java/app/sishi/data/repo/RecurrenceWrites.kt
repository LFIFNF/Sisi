package app.sishi.data.repo

import app.sishi.data.db.*
import app.sishi.domain.*

/** Business writes run inside the repository's session transaction. */
internal class RecurrenceWrites(private val dao: SishiDao) {
    suspend fun dismissRecurrenceReminder(id: String, today: java.time.LocalDate): Unit {
        val r = dao.recurrence(id) ?: error("重复规则已不存在")
        val consumed = dao.allArrangements().mapNotNull { it.sourceRecurrenceId }.toSet()
        val blocked = nodeIdsBlockingRecurrence(dao.allNodes())
        dao.upsertRecurrence(r.toggleReminderIgnore(today, consumed, blocked))
    }

    suspend fun dismissFixedReminders(ids: Set<String>): Unit {
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        val consumed = dao.allArrangements().mapNotNull { it.sourceRecurrenceId }.toSet()
        ids.forEach { id ->
            val r = dao.recurrence(id)
            if (r != null && r.toConfig().kind != RecurrenceKind.INTERVAL && !r.isScheduledForCurrentCycle(consumed, today)) {
                if (!r.isIgnoredToday(today)) dao.upsertRecurrence(r.copy(reminderResetPending = true))
            }
        }
    }

    suspend fun restartVisibleReminders(): Unit {
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        val blocked = nodeIdsBlockingRecurrence(dao.allNodes())
        val consumed = dao.allArrangements().mapNotNull { it.sourceRecurrenceId }.toSet()
        val rows = dao.allRecurrences()
        val visibleIds = visibleRecurrenceReminders(rows, emptySet(), consumed, today, blocked).map { it.id }.toSet()
        rows.filter { it.reminderResetPending && it.id in visibleIds && !it.isScheduledForCurrentCycle(consumed, today) }
            .forEach { dao.upsertRecurrence(it.restartReminderWaiting(today)) }
    }

    suspend fun saveRecurrence(entity: app.sishi.data.db.RecurrenceEntity): Unit {
        val nid = entity.nodeId
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        fun preserve(existing: app.sishi.data.db.RecurrenceEntity): app.sishi.data.db.RecurrenceEntity {
            val waiting = existing.reminderWaitingDate(today)?.toString()
            return entity.copy(
                lastReminderAnchorDate = existing.lastReminderAnchorDate,
                isPaused = existing.isPaused,
                reminderAnchorSource = existing.reminderAnchorSource,
                reminderWaitingSince = waiting ?: existing.reminderWaitingSince,
                reminderResetPending = existing.reminderResetPending,
                reminderWaitingUnknown = existing.reminderWaitingUnknown,
                reminderIgnoreSnapshot = existing.reminderIgnoreSnapshot
            )
        }
        if (nid != null) {
            val existing = dao.recurrenceForNode(nid)
            if (existing == null) {
                check(app.sishi.domain.effectiveStatus(dao.allNodes(), nid)?.allowsRecurrence() != false) { "项目未在进行中，无法设置重复" }
            }
            val toSave = if (existing != null) {
                preserve(existing).copy(
                    id = existing.id,
                    createdAt = existing.createdAt.ifBlank { entity.createdAt }
                )
            } else entity.copy(reminderWaitingSince = today.toString())
            dao.deleteRecurrenceForNode(nid)
            dao.upsertRecurrence(toSave)
        } else {
            val existing = dao.recurrence(entity.id)
            val toSave = if (existing != null) {
                preserve(existing)
            } else entity.copy(reminderWaitingSince = today.toString())
            dao.upsertRecurrence(toSave)
        }
    }

    suspend fun anchorIntervalReminder(id: String, anchorDate: java.time.LocalDate, source: ReminderAnchorSource): Unit {
        val existing = dao.recurrence(id) ?: error("重复规则已不存在")
        if (source == ReminderAnchorSource.IGNORED) {
            dismissRecurrenceReminder(id, anchorDate)
            return
        }
        dao.upsertRecurrence(existing.updateReminderAnchor(anchorDate, source))
    }

    suspend fun setRecurrencePaused(id: String, paused: Boolean): Unit {
        val existing = dao.recurrence(id) ?: error("重复规则已不存在")
        if (!paused) {
            val nodes = dao.allNodes()
            existing.nodeId?.let { nid ->
                check(app.sishi.domain.effectiveStatus(nodes, nid)?.allowsRecurrence() != false) { "项目未在进行中，请先恢复项目" }
            }
        }
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        dao.upsertRecurrence(existing.changeReminderPause(paused, today))
    }

    suspend fun restartNewlyAvailableRecurrences(before: List<NodeEntity>, after: List<NodeEntity>) {
        val previouslyBlocked = nodeIdsBlockingRecurrence(before)
        val currentlyBlocked = nodeIdsBlockingRecurrence(after)
        val becameAvailable = previouslyBlocked - currentlyBlocked
        if (becameAvailable.isEmpty()) return
        val today = logicalToday(nightBelongsToPrevious = requireNotNull(dao.settings()).nightBelongsToPrevious)
        dao.allRecurrences().filter { it.nodeId in becameAvailable && !it.isPaused }.forEach { r ->
            dao.upsertRecurrence(r.restartAvailableReminder(today))
        }
    }

    suspend fun deleteRecurrence(id: String): Unit {
        dao.deleteRecurrence(id)
    }

    suspend fun deleteRecurrenceForNode(nodeId: String): Unit {
        dao.deleteRecurrenceForNode(nodeId)
    }
}
