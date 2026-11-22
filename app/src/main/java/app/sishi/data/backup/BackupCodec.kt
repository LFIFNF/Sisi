package app.sishi.data.backup

import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import app.sishi.data.SettingsStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.MessageDigest
import java.time.*
import java.util.UUID
import java.util.zip.*

data class Backup(val manifest: JSONObject, val data: DataSnapshot)

object BackupCodec {
    const val MAX_FILE = 64L * 1024 * 1024
    const val MAX_PAYLOAD = 256L * 1024 * 1024
    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun obj(vararg values: Pair<String, Any?>) = JSONObject().apply { values.forEach { (k,v) -> put(k, v ?: JSONObject.NULL) } }
    private fun array(values: List<JSONObject>) = JSONArray().apply { values.forEach { put(it) } }
    fun payload(s: DataSnapshot): JSONObject = obj(
        "nodes" to array(s.nodes.map { obj("id" to it.id, "parentId" to it.parentId, "name" to it.name, "collapsed" to it.collapsed,
            "completedAt" to it.completedAt, "createdAt" to it.createdAt, "sortIndex" to it.sortIndex, "status" to it.status,
            "isPriority" to it.isPriority) }),
        "arrangements" to array(s.arrangements.map { obj("id" to it.id, "date" to it.date, "slot" to it.slot, "title" to it.title,
            "nodeId" to it.nodeId, "score" to it.score, "completedAt" to it.completedAt, "createdAt" to it.createdAt,
            "isProgress" to it.isProgress, "record" to it.record, "sourcePath" to it.sourcePath,
            "sourceRecurrenceId" to it.sourceRecurrenceId, "reminderWaitingSinceBefore" to it.reminderWaitingSinceBefore) }),
        "completions" to array(s.completions.map { obj("id" to it.id, "nodeId" to it.nodeId, "name" to it.name, "date" to it.date,
            "completedAt" to it.completedAt, "createdAt" to it.createdAt, "sourcePath" to it.sourcePath) }),
        "spends" to array(s.spends.map { obj("id" to it.id, "date" to it.date, "amount" to it.amount, "note" to it.note, "createdAt" to it.createdAt) }),
        "nameUses" to array(s.names.map { obj("name" to it.name, "count" to it.count, "lastUsedAt" to it.lastUsedAt) }),
        "recurrences" to array(s.recurrences.map { obj("id" to it.id, "title" to it.title, "nodeId" to it.nodeId, "kind" to it.kind,
            "intervalCount" to it.intervalCount, "intervalUnit" to it.intervalUnit, "weekdays" to it.weekdays,
            "monthDays" to it.monthDays, "months" to it.months, "lastReminderAnchorDate" to it.lastReminderAnchorDate,
            "isPaused" to it.isPaused, "reminderAnchorSource" to it.reminderAnchorSource,
            "reminderWaitingSince" to it.reminderWaitingSince, "reminderResetPending" to it.reminderResetPending,
            "reminderWaitingUnknown" to it.reminderWaitingUnknown,
            "reminderIgnoreSnapshot" to it.reminderIgnoreSnapshot,
            "createdAt" to it.createdAt, "updatedAt" to it.updatedAt) }),
        "modeSettings" to obj("widgetFontPercent" to s.settings.widgetFontPercent, "widgetBaseSp" to s.settings.widgetBaseSp,
            "advanceSlotHighlight" to s.settings.advanceSlotHighlight,
            "nightBelongsToPrevious" to s.settings.nightBelongsToPrevious, "autoBackupEnabled" to s.settings.autoBackupEnabled,
            "recordScoringEnabled" to s.settings.recordScoringEnabled, "singleSlotScoreLimitEnabled" to s.settings.singleSlotScoreLimitEnabled,
            "priorityHighlight" to s.settings.priorityHighlight),
        "policies" to array(s.policies.map { obj("date" to it.date, "slot" to it.slot, "rule" to it.rule) }),
        "suppressions" to array(s.suppressions.map { obj("scopeKey" to it.scopeKey, "scopeType" to it.scopeType, "scopeValue" to it.scopeValue,
            "state" to it.state, "labelSnapshot" to it.labelSnapshot, "hiddenAt" to it.hiddenAt, "updatedAt" to it.updatedAt) }),
        "members" to array(s.members.map { obj("scopeKey" to it.scopeKey, "memberType" to it.memberType, "memberId" to it.memberId) }),
        "expansions" to array(s.expansions.map { obj("rowKey" to it.rowKey, "expanded" to it.expanded, "updatedAt" to it.updatedAt) })
    )
    fun encode(file: File, data: DataSnapshot, mode: String, kind: String, version: String, code: Long) {
        validate(data)
        require(mode in listOf("normal", "test"))
        val bytes = payload(data).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_PAYLOAD) { "数据超过备份大小上限" }
        val manifest = obj("magic" to "sishi-backup", "formatVersion" to 1, "schemaVersion" to 13, "settingsVersion" to 2,
            "appVersionName" to version, "appVersionCode" to code, "backupId" to UUID.randomUUID().toString(),
            "mode" to mode, "kind" to kind, "createdAt" to Instant.now().toString(), "revision" to data.revision,
            "payloadBytes" to bytes.size, "payloadSha256" to hash(bytes), "nodes" to data.nodes.size,
            "completions" to data.completions.size, "arrangements" to data.arrangements.size, "spends" to data.spends.size, "nameUses" to data.names.size,
            "recurrences" to data.recurrences.size,
            "policies" to data.policies.size, "suppressions" to data.suppressions.size, "members" to data.members.size, "expansions" to data.expansions.size)
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
        }
        require(file.length() <= MAX_FILE) { "备份超过文件大小上限" }
    }
    fun readLimited(input: InputStream, limit: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer); if (n < 0) break
            require(out.size().toLong() + n <= limit) { "文件超过大小上限" }
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
    fun decode(file: File): Backup {
        require(file.length() in 1..MAX_FILE) { "备份文件为空或过大" }
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(entry.name in listOf("manifest.json", "payload.json") && entry.name !in entries && !entry.isDirectory) { "备份文件结构无效" }
                entries[entry.name] = readLimited(zip, if (entry.name == "manifest.json") 65536 else MAX_PAYLOAD)
            }
        }
        require(entries.size == 2) { "备份文件不完整" }
        val manifest = JSONObject(String(entries.getValue("manifest.json"), Charsets.UTF_8))
        require(manifest.getString("magic") == "sishi-backup" && manifest.getInt("formatVersion") == 1 &&
            (manifest.getInt("schemaVersion") to manifest.getInt("settingsVersion")) in listOf(3 to 1, 4 to 2, 5 to 2, 6 to 2, 7 to 2, 8 to 2, 9 to 2, 10 to 2, 11 to 2, 12 to 2, 13 to 2)) { "不支持的备份版本" }
        require(manifest.getString("mode") in listOf("normal", "test"))
        require(manifest.getString("kind") in listOf("manual", "auto", "before_mode_switch", "before_restore"))
        UUID.fromString(manifest.getString("backupId")); Instant.parse(manifest.getString("createdAt"))
        val bytes = entries.getValue("payload.json")
        require(bytes.size.toLong() == manifest.getLong("payloadBytes") && hash(bytes) == manifest.getString("payloadSha256")) { "备份完整性校验失败" }
        val legacy = manifest.getInt("schemaVersion") == 3
        val payload = JSONObject(String(bytes, Charsets.UTF_8))
        if (manifest.getInt("schemaVersion") >= 10) {
            require(payload.has("recurrences") && payload.getJSONArray("recurrences").let { rows ->
                (0 until rows.length()).all { rows.getJSONObject(it).has("reminderAnchorSource") }
            }) { "缺少重复提醒锚点来源字段" }
        }
        if (manifest.getInt("schemaVersion") >= 11) {
            require(payload.getJSONArray("recurrences").let { rows ->
                (0 until rows.length()).all { i -> rows.getJSONObject(i).let { it.has("reminderWaitingSince") && it.has("reminderResetPending") && it.has("reminderWaitingUnknown") } }
            } && payload.getJSONArray("arrangements").let { rows ->
                (0 until rows.length()).all { rows.getJSONObject(it).has("reminderWaitingSinceBefore") }
            }) { "缺少提醒计时字段" }
        }
        if (manifest.getInt("schemaVersion") >= 13) {
            require(payload.getJSONArray("recurrences").let { rows ->
                (0 until rows.length()).all { rows.getJSONObject(it).has("reminderIgnoreSnapshot") }
            }) { "缺少忽略快照字段" }
        }
        val data = parse(payload, manifest.getLong("revision"), legacy)
        if (manifest.getInt("schemaVersion") < 13) {
            require(data.recurrences.none { it.reminderIgnoreSnapshot != null }) { "旧版本备份不能包含忽略快照" }
        }
        if (manifest.getInt("schemaVersion") < 12) {
            require(data.recurrences.none { it.reminderAnchorSource == app.sishi.domain.ReminderAnchorSource.IGNORED.name }) {
                "旧版本备份不能包含新的忽略状态"
            }
        }
        if (!legacy) require(data.policies.size == manifest.getInt("policies") && data.suppressions.size == manifest.getInt("suppressions") &&
            data.members.size == manifest.getInt("members") && data.expansions.size == manifest.getInt("expansions")) { "元数据数量不匹配" }
        if (manifest.has("recurrences")) {
            require(data.recurrences.size == manifest.getInt("recurrences")) { "重复规则数量不匹配" }
        }
        require(data.nodes.size == manifest.getInt("nodes") && data.arrangements.size == manifest.getInt("arrangements") &&
            data.spends.size == manifest.getInt("spends") && data.names.size == manifest.getInt("nameUses")) { "备份数量不匹配" }
        if (manifest.getInt("schemaVersion") == 5) {
            require(JSONObject(String(bytes, Charsets.UTF_8)).has("completions") && data.completions.size == manifest.getInt("completions")) { "完成事件数量不匹配" }
            require(JSONObject(String(bytes, Charsets.UTF_8)).getJSONArray("arrangements").let { rows -> (0 until rows.length()).all { rows.getJSONObject(it).has("sourcePath") } }) { "缺少来源快照字段" }
        }
        validate(data)
        return Backup(manifest, if (manifest.getInt("schemaVersion") < 5) app.sishi.domain.withSourceSnapshots(data) else data)
    }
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
    fun parse(p: JSONObject, revision: Long = 0, legacy: Boolean = false): DataSnapshot {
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
