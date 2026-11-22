package app.sishi.data.backup

import app.sishi.data.SettingsStore
import app.sishi.data.session.DataSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime

internal object BackupDataValidator {
    fun validate(s: DataSnapshot) {
        require(s.nodes.size.toLong()+s.arrangements.size+s.spends.size+s.names.size+s.recurrences.size+s.policies.size+s.suppressions.size+s.members.size+s.expansions.size+s.completions.size <= 200000) { "数据条数超过上限" }
        fun unique(ids: List<String>) { require(ids.all { it.isNotBlank() } && ids.distinct().size == ids.size) { "空白或重复 ID" } }
        unique(s.completions.map { it.id }); unique(s.nodes.map { it.id }); unique(s.arrangements.map { it.id }); unique(s.spends.map { it.id }); unique(s.names.map { it.name }); unique(s.recurrences.map { it.id })
        fun date(v: String) { require(LocalDate.parse(v).toString() == v) { "日期格式无效" } }
        fun timestamp(v: String) { require(runCatching { LocalDateTime.parse(v) }.isSuccess || runCatching { OffsetDateTime.parse(v) }.isSuccess) { "时间格式无效" } }
        val nodes = s.nodes.associateBy { it.id }
        val checked = mutableSetOf<String>()
        s.nodes.forEach { n ->
            require(n.name.isNotBlank() && n.collapsed in 0..1 && n.sortIndex >= 0)
            require(app.sishi.domain.ProjectStatus.isValid(n.status)) { "项目状态无效" }
            n.completedAt?.let(::date); timestamp(n.createdAt)
            val visited = mutableSetOf<String>(); var p: String? = n.id
            while (p != null && p !in checked) { require(p in nodes && visited.add(p)) { "项目父级缺失或存在循环" }; p = nodes.getValue(p).parentId }
            checked.addAll(visited)
        }
        s.arrangements.forEach { a ->
            a.reminderWaitingSinceBefore?.let(::date)
            require(a.title.isNotBlank() && a.slot in listOf("morning","afternoon","evening","night") && a.isProgress in 0..1)
            require(a.nodeId == null || a.nodeId.isNotBlank()); date(a.date); a.completedAt?.let(::date); timestamp(a.createdAt)
        }
        fun validSource(path: String, nodeId: String?) {
            val chain = app.sishi.domain.decodeSource(path)
            require(chain.isEmpty() || chain.last().id == nodeId) { "来源末级不匹配" }
            require(nodeId != null || chain.isEmpty()) { "临时安排不能含项目来源" }
        }
        s.arrangements.forEach { validSource(it.sourcePath, it.nodeId) }
        s.completions.forEach {
            require(it.nodeId.isNotBlank() && it.name.isNotBlank())
            date(it.date); it.completedAt?.let { at -> date(at); require(at == it.date) }
            timestamp(it.createdAt); validSource(it.sourcePath, it.nodeId)
            require(it.id == app.sishi.domain.historyKey("completion", it.nodeId, it.date)) { "完成事件身份无效" }
        }
        s.spends.forEach { require(it.amount > 0 && it.note.isNotBlank()); date(it.date); timestamp(it.createdAt) }
        s.names.forEach { require(it.count >= 0); timestamp(it.lastUsedAt) }
        unique(s.recurrences.mapNotNull { it.nodeId })
        fun intSet(raw: String, range: IntRange): Set<Int> {
            if (raw.isEmpty()) return emptySet()
            val values = raw.split(',').map { it.toIntOrNull() ?: throw IllegalArgumentException("重复规则配置无效") }
            require(values.distinct().size == values.size && values.all { it in range }) { "重复规则配置无效" }
            return values.toSet()
        }
        s.recurrences.forEach { recurrence ->
            recurrence.reminderWaitingSince?.let(::date)
            require(recurrence.title.isNotBlank()) { "重复规则标题不能为空" }
            require(recurrence.kind in app.sishi.domain.RecurrenceKind.entries.map { it.name }) { "重复规则类型无效" }
            require(recurrence.intervalCount in 1..99) { "重复间隔无效" }
            require(recurrence.intervalUnit in app.sishi.domain.IntervalUnit.entries.map { it.storage }) { "重复间隔单位无效" }
            require(recurrence.reminderAnchorSource == null || recurrence.reminderAnchorSource in app.sishi.domain.ReminderAnchorSource.entries.map { it.name }) {
                "重复提醒锚点来源无效"
            }
            if (recurrence.reminderAnchorSource == app.sishi.domain.ReminderAnchorSource.IGNORED.name) {
                date(requireNotNull(recurrence.lastReminderAnchorDate) { "忽略提醒缺少锚点日期" })
            }
            recurrence.reminderIgnoreSnapshot?.let { raw ->
                val snapshot = app.sishi.domain.IgnoreReminderSnapshot.decode(raw)
                if (!snapshot.conflict) {
                    require(recurrence.reminderAnchorSource == "IGNORED" &&
                        recurrence.lastReminderAnchorDate == snapshot.date &&
                        recurrence.reminderWaitingSince == null && !recurrence.reminderResetPending &&
                        !recurrence.reminderWaitingUnknown && !snapshot.legacy) { "忽略快照与当前状态不一致" }
                }
            }
            recurrence.nodeId?.let { require(it in nodes) { "重复规则来源项目不存在" } }
            val weekdays = intSet(recurrence.weekdays, 1..7)
            val monthDays = intSet(recurrence.monthDays, 1..31)
            val months = intSet(recurrence.months, 1..12)
            when (recurrence.kind) {
                "INTERVAL" -> Unit
                "WEEKLY" -> require(weekdays.isNotEmpty()) { "每周重复规则未选择星期" }
                "MONTHLY" -> require(monthDays.isNotEmpty()) { "每月重复规则未选择日期" }
                "YEARLY" -> require(months.isNotEmpty()) { "每年重复规则未选择月份" }
            }
            timestamp(recurrence.createdAt); timestamp(recurrence.updatedAt)
        }
        unique(s.policies.map { app.sishi.domain.historyKey(it.date, it.slot) })
        s.policies.forEach { date(it.date); require(it.slot in listOf("morning", "afternoon", "evening", "night") && it.rule in listOf("SUM", "MAX")) }
        val policyKeys = s.policies.map { it.date to it.slot }.toSet()
        require(s.arrangements.all { it.score == null || (it.date to it.slot) in policyKeys }) { "评分缺少时段规则" }
        unique(s.suppressions.map { it.scopeKey }); unique(s.expansions.map { it.rowKey })
        val keys = s.suppressions.map { it.scopeKey }.toSet()
        s.suppressions.forEach {
            require(it.scopeType in listOf("PROJECT", "LOOSE") && it.state in listOf("TRASH", "PURGED") && it.scopeValue.isNotBlank())
            require(it.scopeKey == app.sishi.domain.historyKey(it.scopeType, it.scopeValue))
            Instant.parse(it.hiddenAt); Instant.parse(it.updatedAt)
        }
        unique(s.members.map { app.sishi.domain.historyKey(it.scopeKey, it.memberType, it.memberId) })
        s.members.forEach { require(it.scopeKey in keys && it.memberType in listOf("NODE", "ARRANGEMENT", "COMPLETION") && it.memberId.isNotBlank()) }
        s.expansions.forEach { require(it.rowKey.isNotBlank()); Instant.parse(it.updatedAt) }
        require(s.settings.widgetFontPercent in SettingsStore.fontPercentages && s.settings.widgetBaseSp in 8..60)
        require(s.settings.priorityHighlight in listOf("GREEN", "ORANGE")) { "优先高亮颜色无效" }
    }
}
