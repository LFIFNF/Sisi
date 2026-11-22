package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.session.DataSnapshot
import java.time.LocalDate

private const val IGNORE_CONFLICT = "重复提醒已有后续修改，无法撤销忽略"

internal fun RecurrenceEntity.updateReminderAnchor(date: LocalDate, source: ReminderAnchorSource): RecurrenceEntity =
    copy(lastReminderAnchorDate = date.toString(), reminderAnchorSource = source.name,
        reminderWaitingSince = null, reminderWaitingUnknown = false, reminderResetPending = false)

internal fun RecurrenceEntity.restartReminderWaiting(date: LocalDate): RecurrenceEntity =
    copy(reminderWaitingSince = date.toString(), reminderWaitingUnknown = false, reminderResetPending = false)

internal fun RecurrenceEntity.restartAvailableReminder(today: LocalDate): RecurrenceEntity =
    restartReminderWaiting(maxOf(today, nextReminderDate() ?: today))

internal fun RecurrenceEntity.changeReminderPause(paused: Boolean, today: LocalDate): RecurrenceEntity {
    val restart = maxOf(today, nextReminderDate() ?: today)
    val updated = copy(isPaused = paused)
    return if (!paused && isPaused) updated.restartReminderWaiting(restart) else updated
}

internal fun RecurrenceEntity.toggleReminderIgnore(
    today: LocalDate, consumed: Set<String>, blocked: Set<String>
): RecurrenceEntity {
    val pending = reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
    if (isIgnoredToday(today) || pending?.date == today.toString()) {
        check(!isPaused && nodeId !in blocked) { "重复提醒已暂停，无法撤销忽略" }
        return cancelIgnoredReminder(today)
    }
    check(visibleRecurrenceReminders(listOf(this), emptySet(), consumed, today, blocked).isNotEmpty()) {
        "重复提醒已变化，请重新打开"
    }
    return ignoreReminder(today)
}

internal fun reminderConflictUpdates(before: DataSnapshot, after: DataSnapshot): List<RecurrenceEntity> {
    val old = before.recurrences.associateBy { it.id }
    val oldBlocked by lazy { nodeIdsBlockingRecurrence(before.nodes) }
    val newBlocked by lazy { nodeIdsBlockingRecurrence(after.nodes) }
    val oldArrangements by lazy { recurrenceArrangementIndex(before.arrangements) }
    val newArrangements by lazy { recurrenceArrangementIndex(after.arrangements) }
    return after.recurrences.mapNotNull { current ->
        val previous = old[current.id]
        val resolved = reconcileIgnoreTransition(previous, current) {
            oldArrangements[current.id].orEmpty() != newArrangements[current.id].orEmpty() ||
                previous?.nodeId?.let { (it in oldBlocked) != (it in newBlocked) } == true
        }
        resolved.takeIf { it != current }
    }
}

internal fun reconcileIgnoreTransition(
    previous: RecurrenceEntity?, current: RecurrenceEntity, contextChanged: () -> Boolean
): RecurrenceEntity {
    val currentRaw = current.reminderIgnoreSnapshot
    if (previous == null) {
        return currentRaw?.let { current.withIgnoreConflict(IgnoreReminderSnapshot.decode(it)) } ?: current
    }

    val previousRaw = previous.reminderIgnoreSnapshot
    val legacyDate = previous.lastReminderAnchorDate.takeIf {
        previous.reminderAnchorSource == ReminderAnchorSource.IGNORED.name
    }
    if (previousRaw == null && legacyDate == null) {
        val candidate = currentRaw?.let(IgnoreReminderSnapshot::decode)
        return if (candidate != null && !candidate.conflict &&
            (!previous.matchesNewIgnore(current, candidate) || contextChanged())
        ) current.withIgnoreConflict(candidate) else current
    }

    if (previousRaw == null && currentRaw == null &&
        current == previous.restoreLegacyIgnore(requireNotNull(legacyDate))
    ) {
        check(!contextChanged()) { IGNORE_CONFLICT }
        return current
    }

    if (currentRaw != previousRaw) {
        val oldSnapshot = previousRaw?.let(IgnoreReminderSnapshot::decode)
        val newSnapshot = currentRaw?.let(IgnoreReminderSnapshot::decode)
        val undo = oldSnapshot != null && !oldSnapshot.conflict &&
            runCatching { previous.cancelIgnoredReminder(LocalDate.parse(oldSnapshot.date)) }.getOrNull() == current
        if (undo) {
            check(!contextChanged()) { IGNORE_CONFLICT }
            return current
        }
        if (newSnapshot != null && !newSnapshot.conflict &&
            (oldSnapshot == null || newSnapshot.date > oldSnapshot.date) &&
            previous.matchesNewIgnore(current, newSnapshot) && !contextChanged()
        ) return current
    } else if (previous.copy(reminderIgnoreSnapshot = null) == current.copy(reminderIgnoreSnapshot = null) &&
        !contextChanged()
    ) return current

    val original = previousRaw?.let(IgnoreReminderSnapshot::decode)
        ?: legacyIgnoreSnapshot(requireNotNull(legacyDate))
    return current.withIgnoreConflict(original)
}

private fun RecurrenceEntity.matchesNewIgnore(current: RecurrenceEntity, snapshot: IgnoreReminderSnapshot): Boolean =
    runCatching { ignoreReminder(LocalDate.parse(snapshot.date)) }.getOrNull() == current

private fun RecurrenceEntity.restoreLegacyIgnore(date: String): RecurrenceEntity =
    copy(lastReminderAnchorDate = null, reminderAnchorSource = ReminderAnchorSource.DISMISSED.name,
        reminderWaitingSince = date, reminderResetPending = false, reminderWaitingUnknown = false,
        reminderIgnoreSnapshot = null)

private fun legacyIgnoreSnapshot(date: String): IgnoreReminderSnapshot =
    IgnoreReminderSnapshot(date, null, null, null, false, false, legacy = true)

private fun RecurrenceEntity.withIgnoreConflict(snapshot: IgnoreReminderSnapshot): RecurrenceEntity =
    copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode())

internal fun recurrenceArrangementIndex(arrangements: List<ArrangementEntity>): Map<String, Set<Triple<String, String, String?>>> {
    val result = mutableMapOf<String, MutableSet<Triple<String, String, String?>>>()
    for (arrangement in arrangements) {
        val id = arrangement.sourceRecurrenceId ?: continue
        result.getOrPut(id) { mutableSetOf() }.add(
            Triple(arrangement.id, arrangement.date, arrangement.reminderWaitingSinceBefore)
        )
    }
    return result
}

fun RecurrenceEntity.ignoreReminder(today: LocalDate): RecurrenceEntity =
    updateReminderAnchor(today, ReminderAnchorSource.IGNORED)
        .copy(reminderIgnoreSnapshot = IgnoreReminderSnapshot.capture(this, today).encode())

fun RecurrenceEntity.isIgnoredToday(today: LocalDate): Boolean =
    reminderAnchorSource == ReminderAnchorSource.IGNORED.name && lastReminderAnchorDate == today.toString()

fun RecurrenceEntity.afterArrangementRemoved(
    removedDate: String, remainingDates: List<String>, waitingBefore: String?
): RecurrenceEntity {
    if (reminderAnchorSource == ReminderAnchorSource.IGNORED.name) return this
    val anchor = anchorAfterArrangementRemoved(lastReminderAnchorDate, removedDate, remainingDates)
    val removedCurrent = lastReminderAnchorDate == removedDate || (lastReminderAnchorDate == null && remainingDates.isEmpty())
    val restore = removedCurrent && remainingDates.none { it == lastReminderAnchorDate } &&
        reminderAnchorSource != ReminderAnchorSource.DISMISSED.name
    val source = if (removedCurrent && reminderAnchorSource != ReminderAnchorSource.DISMISSED.name) {
        if (restore) ReminderAnchorSource.DISMISSED.name else ReminderAnchorSource.SCHEDULED.name
    } else reminderAnchorSource
    return copy(lastReminderAnchorDate = anchor, reminderAnchorSource = source,
        reminderWaitingSince = if (restore) waitingBefore else reminderWaitingSince,
        reminderWaitingUnknown = if (restore) waitingBefore == null else reminderWaitingUnknown,
        reminderResetPending = if (restore) false else reminderResetPending)
}

fun RecurrenceEntity.cancelIgnoredReminder(today: LocalDate): RecurrenceEntity {
    val snapshot = reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
    check(snapshot?.date == today.toString() || (snapshot == null && isIgnoredToday(today))) {
        "重复提醒已变化，请重新打开"
    }

    check(snapshot?.conflict != true && isIgnoredToday(today) &&
        (snapshot == null || (reminderWaitingSince == null && !reminderWaitingUnknown && !reminderResetPending))) {
        IGNORE_CONFLICT
    }
    return if (snapshot == null || snapshot.legacy) {
        restoreLegacyIgnore(today.toString())
    } else copy(lastReminderAnchorDate = snapshot.anchor, reminderAnchorSource = snapshot.source,
        reminderWaitingSince = snapshot.waiting, reminderResetPending = snapshot.reset,
        reminderWaitingUnknown = snapshot.unknown, reminderIgnoreSnapshot = null)
}

fun RecurrenceEntity.invalidateIgnoreAfterDeletion(): RecurrenceEntity {
    val snapshot = reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
        ?: if (reminderAnchorSource == ReminderAnchorSource.IGNORED.name && lastReminderAnchorDate != null)
            legacyIgnoreSnapshot(lastReminderAnchorDate)
        else return this
    return withIgnoreConflict(snapshot)
}

fun sameRecurrenceExceptIgnoreConflict(expected: RecurrenceEntity?, actual: RecurrenceEntity?): Boolean {
    if (expected == actual) return true
    if (expected == null || actual == null ||
        expected.copy(reminderIgnoreSnapshot = null) != actual.copy(reminderIgnoreSnapshot = null)) return false
    val current = actual.reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode) ?: return false
    if (!current.conflict) return false
    val old = expected.reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
    return if (old != null) current == old.copy(conflict = true)
    else current.legacy && current.date == expected.lastReminderAnchorDate &&
        expected.reminderAnchorSource == ReminderAnchorSource.IGNORED.name
}
