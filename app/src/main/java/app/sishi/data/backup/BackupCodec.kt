package app.sishi.data.backup

import app.sishi.data.session.DataSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.MessageDigest
import java.time.Instant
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
            require(payload.has("completions") && data.completions.size == manifest.getInt("completions")) { "完成事件数量不匹配" }
            require(payload.getJSONArray("arrangements").let { rows -> (0 until rows.length()).all { rows.getJSONObject(it).has("sourcePath") } }) { "缺少来源快照字段" }
        }
        validate(data)
        return Backup(manifest, if (manifest.getInt("schemaVersion") < 5) app.sishi.domain.withSourceSnapshots(data) else data)
    }
    fun parse(p: JSONObject, revision: Long = 0, legacy: Boolean = false): DataSnapshot =
        BackupPayloadReader.parse(p, revision, legacy)

    fun validate(s: DataSnapshot) = BackupDataValidator.validate(s)
}
