package app.sishi.domain

import app.sishi.data.db.RecurrenceEntity
import java.time.LocalDate
import org.json.JSONObject

/** 持久化忽略前的周期状态；冲突标记一旦置位不能自动解除。 */
data class IgnoreReminderSnapshot(
    val date: String,
    val anchor: String?,
    val source: String?,
    val waiting: String?,
    val reset: Boolean,
    val unknown: Boolean,
    val conflict: Boolean = false,
    val legacy: Boolean = false
) {
    fun encode(): String = JSONObject().apply {
        put("date", date); put("anchor", anchor ?: JSONObject.NULL)
        put("source", source ?: JSONObject.NULL); put("waiting", waiting ?: JSONObject.NULL)
        put("reset", reset); put("unknown", unknown); put("conflict", conflict); put("legacy", legacy)
    }.toString()

    companion object {
        fun capture(r: RecurrenceEntity, today: LocalDate) = IgnoreReminderSnapshot(
            today.toString(), r.lastReminderAnchorDate, r.reminderAnchorSource,
            r.reminderWaitingSince, r.reminderResetPending, r.reminderWaitingUnknown
        )

        fun decode(raw: String): IgnoreReminderSnapshot {
            val o = JSONObject(raw)
            fun text(key: String): String? {
                val value = o.get(key)
                require(value == JSONObject.NULL || value is String) { "忽略快照字段无效" }
                return if (value == JSONObject.NULL) null else value as String
            }
            fun bool(key: String): Boolean {
                val value = o.get(key)
                require(value is Boolean) { "忽略快照字段无效" }
                return value
            }
            val date = requireNotNull(text("date"))
            fun checkDate(value: String?) { value?.let { require(LocalDate.parse(it).toString() == it) } }
            checkDate(date)
            val anchor = text("anchor"); val source = text("source"); val waiting = text("waiting")
            checkDate(anchor); checkDate(waiting)
            require(source == null || source in ReminderAnchorSource.entries.map { it.name })
            require(source != ReminderAnchorSource.IGNORED.name || anchor != null)
            return IgnoreReminderSnapshot(date, anchor, source, waiting, bool("reset"),
                bool("unknown"), bool("conflict"), bool("legacy"))
        }
    }
}

fun RecurrenceEntity.cancelIgnoredReminder(today: LocalDate): RecurrenceEntity {
    val snapshot = reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
    check(snapshot?.date == today.toString() || (snapshot == null && isIgnoredToday(today))) {
        "重复提醒已变化，请重新打开"
    }

    check(snapshot?.conflict != true && isIgnoredToday(today) &&
        (snapshot == null || (reminderWaitingSince == null && !reminderWaitingUnknown && !reminderResetPending))) {
        "重复提醒已有后续修改，无法撤销忽略"
    }
    return if (snapshot == null || snapshot.legacy) {
        copy(lastReminderAnchorDate = null, reminderAnchorSource = ReminderAnchorSource.DISMISSED.name,
            reminderWaitingSince = today.toString(), reminderResetPending = false,
            reminderWaitingUnknown = false, reminderIgnoreSnapshot = null)
    } else copy(lastReminderAnchorDate = snapshot.anchor, reminderAnchorSource = snapshot.source,
        reminderWaitingSince = snapshot.waiting, reminderResetPending = snapshot.reset,
        reminderWaitingUnknown = snapshot.unknown, reminderIgnoreSnapshot = null)
}

fun RecurrenceEntity.invalidateIgnoreAfterDeletion(): RecurrenceEntity {
    val snapshot = reminderIgnoreSnapshot?.let(IgnoreReminderSnapshot::decode)
        ?: if (reminderAnchorSource == ReminderAnchorSource.IGNORED.name && lastReminderAnchorDate != null)
            IgnoreReminderSnapshot(lastReminderAnchorDate, null, null, null, false, false, legacy = true)
        else return this
    return copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode())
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
