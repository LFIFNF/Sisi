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
