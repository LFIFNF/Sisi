package app.sishi.data.backup

import app.sishi.data.session.*
import app.sishi.data.db.*
import app.sishi.domain.logicalToday
import app.sishi.domain.normalizeRecord
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

object TestDataService {
    fun fixture(json: String, today: LocalDate, settings: ModeSettings): DataSnapshot {
        val root = JSONObject(json)
        require(root.getInt("fixtureVersion") == 1 && root.getString("mode") == "test")
        fun date(value: Any): String = when (value) {
            is Number -> today.plusDays(value.toLong())
            "previous_month" -> today.minusMonths(1).withDayOfMonth(15)
            "two_months_ago" -> today.minusMonths(2).withDayOfMonth(15)
            "previous_year_same_month" -> today.minusYears(1).withDayOfMonth(15)
            else -> error("未知样例日期规则")
        }.toString()
        fun list(key: String): List<JSONObject> = root.getJSONArray(key).let { a -> (0 until a.length()).map(a::getJSONObject) }
        fun JSONObject.optional(key: String) = if (isNull(key)) null else getString(key)
        val now = LocalDateTime.now()
        val nodes = list("nodes").mapIndexed { i, n -> NodeEntity(n.getString("id"), n.optional("parentId"), n.getString("name"), 0,
            if(n.getBoolean("completed")) today.toString() else null, now.plusNanos(i * 1000000L).toString(), n.getInt("sortIndex")) }
        val arrangements = list("arrangements").mapIndexed { i, a ->
            val d = date(a.get("dateRule"))
            ArrangementEntity(a.getString("id"), d, a.getString("slot"), a.getString("title"), a.optional("nodeId"),
                if(a.isNull("score")) null else a.getInt("score"), if(a.getBoolean("completed")) d else null,
                now.plusNanos(i * 1000000L).toString(), 0, normalizeRecord(a.getString("record")))
        }
        val spends = list("spends").map { SpendEntity(it.getString("id"), date(it.get("dateRule")), it.getInt("amount"), it.getString("note"), now.toString()) }
        val names = list("nameUses").map { NameUseEntity(it.getString("name"), it.getInt("count"), now.toString()) }
        return DataSnapshot(nodes, arrangements, spends, names, settings, 0).also(BackupCodec::validate)
    }
    suspend fun inject(session: DataSession, token: Session) = session.transaction(token) {
        check(token.mode == "test") { "只能向测试模式注入样例" }
        val dao = session.database(token.mode).sishiDao()
        val settings = dao.settings()!!
        val today = logicalToday(nightBelongsToPrevious = settings.nightBelongsToPrevious)
        val base = fixture(session.context.assets.open("v0.3-fixture.json").bufferedReader().use { it.readText() }, today, settings)
        val extra = buildList {
            listOf("习惯研究（11条）" to 11, "门槛对照（10条）" to 10).forEachIndexed { group, (title, count) ->
                repeat(count) { i -> add(ArrangementEntity("test_v031_${group}_$i", today.minusDays(i.toLong()).toString(), "evening", title,
                    null, null, null, "2026-09-29T10:00:00", record = "第 ${i + 1} 次记录\n用于测试折叠、隐藏及导出")) }
            }
            add(ArrangementEntity("test_v031_old", today.minusYears(2).toString(), "evening", "习惯研究（11条）", null, null, null,
                "2026-09-29T10:00:00", record = "窗口外旧记录仍可浏览与导出"))
        }
        // v0.4.24：多层级项目树，用于验收「优先进行」祖先高亮（顶层不高亮、中间层高亮、折叠仍高亮）
        val extraNodes = run {
            val now = LocalDateTime.now()
            var i = 0
            fun node(id: String, parent: String?, name: String, sort: Int) =
                NodeEntity(id, parent, name, 0, null, now.plusNanos(1000000L * (1000 + i++)).toString(), sort)
            buildList {
                // 深层树：主题 → 子级 → 孙级 → 曾孙级
                add(node("test_v0424_root_deep", null, "产品重构", 10))
                add(node("test_v0424_deep_a", "test_v0424_root_deep", "架构设计", 0))
                add(node("test_v0424_deep_a1", "test_v0424_deep_a", "模块拆分", 0))
                add(node("test_v0424_deep_a1a", "test_v0424_deep_a1", "数据层迁移", 0))
                add(node("test_v0424_deep_a1b", "test_v0424_deep_a1", "接口梳理", 1))
                add(node("test_v0424_deep_b", "test_v0424_root_deep", "界面翻新", 1))
                add(node("test_v0424_deep_b1", "test_v0424_deep_b", "主题页改版", 0))
                // 浅层树：主题 → 子级
                add(node("test_v0424_root_shallow", null, "家庭事务", 11))
                add(node("test_v0424_shallow_a", "test_v0424_root_shallow", "采购清单", 0))
                add(node("test_v0424_shallow_b", "test_v0424_root_shallow", "维修安排", 1))
                // 无子级主题
                add(node("test_v0424_root_solo", null, "个人成长", 12))
            }
        }
        val data = base.copy(nodes = base.nodes + extraNodes, arrangements = base.arrangements + extra)
        val combined = session.snapshot(token).let { old -> data.copy(
            nodes = old.nodes.filter { n -> data.nodes.none { it.id == n.id } } + data.nodes,
            arrangements = old.arrangements.filter { a -> data.arrangements.none { it.id == a.id } } + data.arrangements,
            policies = old.policies + data.policies.filter { p -> old.policies.none { it.date == p.date && it.slot == p.slot } }) }
        BackupCodec.validate(combined)
        dao.insertNodes(data.nodes); dao.insertArrangements(data.arrangements); dao.insertSpends(data.spends)
        data.names.forEach { dao.upsertNameUse(it) }
    }
}
