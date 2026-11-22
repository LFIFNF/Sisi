package app.sishi.data.backup

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import org.json.JSONObject

internal object BackupPayloadReader {
    private fun JSONObject.text(k: String) = get(k).also { require(it is String) { "字段 $k 必须是文字" } } as String
    private fun JSONObject.nullText(k: String): String? = if (get(k) == JSONObject.NULL) null else text(k)
    private fun JSONObject.int(k: String): Int {
        val v = get(k); require(v is Int || v is Long) { "字段 $k 必须是整数" }
        val l = (v as Number).toLong(); require(l in Int.MIN_VALUE..Int.MAX_VALUE); return l.toInt()
    }
    private fun JSONObject.bool(k: String) = get(k).also { require(it is Boolean) } as Boolean
    private fun JSONObject.list(k: String): List<JSONObject> {
        val a = getJSONArray(k); require(a.length() <= 200000)
        return (0 until a.length()).map { a.getJSONObject(it) }
    }
    fun parse(p: JSONObject, revision: Long, legacy: Boolean): DataSnapshot {
        val settings = p.getJSONObject("modeSettings")
        val base = DataSnapshot(
            p.list("nodes").map { NodeEntity(it.text("id"), it.nullText("parentId"), it.text("name"), it.int("collapsed"), it.nullText("completedAt"), it.text("createdAt"), it.int("sortIndex"),
                if (it.has("status")) it.text("status") else "ACTIVE",
                if (it.has("isPriority")) it.bool("isPriority") else false) },
            p.list("arrangements").map { ArrangementEntity(it.text("id"), it.text("date"), it.text("slot"), it.text("title"), it.nullText("nodeId"),
                if (it.get("score") == JSONObject.NULL) null else it.int("score"), it.nullText("completedAt"), it.text("createdAt"), it.int("isProgress"), it.text("record"), if (it.has("sourcePath")) it.text("sourcePath") else "", if (it.has("sourceRecurrenceId") && it.get("sourceRecurrenceId") != org.json.JSONObject.NULL) it.nullText("sourceRecurrenceId") else null,
                if (it.has("reminderWaitingSinceBefore")) it.nullText("reminderWaitingSinceBefore") else null) },
            p.list("spends").map { SpendEntity(it.text("id"), it.text("date"), it.int("amount"), it.text("note"), it.text("createdAt")) },
            p.list("nameUses").map { NameUseEntity(it.text("name"), it.int("count"), it.text("lastUsedAt")) },
            ModeSettings(widgetFontPercent = settings.int("widgetFontPercent"), widgetBaseSp = settings.int("widgetBaseSp"),
                nightBelongsToPrevious = settings.bool("nightBelongsToPrevious"), autoBackupEnabled = settings.bool("autoBackupEnabled"),
                recordScoringEnabled = if (legacy) false else settings.bool("recordScoringEnabled"),
                singleSlotScoreLimitEnabled = if (legacy) false else settings.bool("singleSlotScoreLimitEnabled"),
                advanceSlotHighlight = settings.has("advanceSlotHighlight") && settings.bool("advanceSlotHighlight"),
                priorityHighlight = if (settings.has("priorityHighlight")) settings.text("priorityHighlight") else "ORANGE"), revision)
        val enrichedBase = base.copy(completions = if (p.has("completions")) p.list("completions").map {
            NodeCompletionEntity(it.text("id"), it.text("nodeId"), it.text("name"), it.text("date"), it.nullText("completedAt"), it.text("createdAt"), it.text("sourcePath"))
        } else emptyList()).let { s ->
            // 旧备份没有项目状态：与升级迁移一致，按未完成安排推断
            if (p.list("nodes").any { !it.has("status") }) s.copy(nodes = app.sishi.domain.withInitialTopicStatuses(s.nodes, s.arrangements)) else s
        }
        if (legacy) return enrichedBase
        return enrichedBase.copy(
            policies = p.list("policies").map { SlotScorePolicy(it.text("date"), it.text("slot"), it.text("rule")) },
            suppressions = p.list("suppressions").map { HistorySuppression(it.text("scopeKey"), it.text("scopeType"), it.text("scopeValue"),
                it.text("state"), it.text("labelSnapshot"), it.text("hiddenAt"), it.text("updatedAt")) },
            members = p.list("members").map { HistorySuppressionMember(it.text("scopeKey"), it.text("memberType"), it.text("memberId")) },
            expansions = p.list("expansions").map { HistoryExpansion(it.text("rowKey"), it.bool("expanded"), it.text("updatedAt")) },
            recurrences = if (p.has("recurrences")) p.list("recurrences").map {
                RecurrenceEntity(
                    it.text("id"), it.text("title"), it.nullText("nodeId"), it.text("kind"),
                    it.int("intervalCount"), it.text("intervalUnit"), it.text("weekdays"),
                    it.text("monthDays"), it.text("months"),
                    it.text("createdAt"), it.text("updatedAt"),
                    if (it.has("lastReminderAnchorDate") && it.get("lastReminderAnchorDate") != org.json.JSONObject.NULL)
                        it.nullText("lastReminderAnchorDate") else null,
                    if (it.has("isPaused")) it.bool("isPaused") else false,
                    if (it.has("reminderAnchorSource")) it.nullText("reminderAnchorSource") else null,
                    if (it.has("reminderWaitingSince")) it.nullText("reminderWaitingSince") else null,
                    if (it.has("reminderResetPending")) it.bool("reminderResetPending") else false,
                    if (it.has("reminderWaitingUnknown")) it.bool("reminderWaitingUnknown") else false,
                    if (it.has("reminderIgnoreSnapshot")) it.nullText("reminderIgnoreSnapshot") else null
                )
            } else emptyList())
    }
}
