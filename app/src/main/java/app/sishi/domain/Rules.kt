package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NameUseEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.SpendEntity

/**
 * 业务规则纯函数：只计算「变更计划」，由 Repository 在 DAO 事务中应用。
 * 对应 Web `src/lib/store.ts`，安卓必须逐条复现。全部可单测。
 */

// ---------- 派生量 ----------

/** 现有积分：Σ(score ?? 0) − Σ(spend.amount)。 */
fun balance(arrangements: List<ArrangementEntity>, spends: List<SpendEntity>, policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList()): Int =
    scoreBySlot(arrangements, policies).values.sum() - spends.sumOf { it.amount }

/** 当天得分：Σ(当天 score ?? 0)，不含花掉的积分。 */
fun dayScore(arrangements: List<ArrangementEntity>, date: String, policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList()): Int =
    scoreBySlot(arrangements.filter { it.date == date }, policies).values.sum()

enum class SlotStatus { Empty, Open, Done }

fun slotStatus(arrangements: List<ArrangementEntity>, date: String, slot: Slot): SlotStatus {
    val list = arrangements.filter { it.date == date && it.slot == slot.storage }
    if (list.isEmpty()) return SlotStatus.Empty
    return if (list.all { it.completedAt != null }) SlotStatus.Done else SlotStatus.Open
}

/** 积分页月账：每月一行 `+得分  -支出`。 */
fun monthSummary(
    arrangements: List<ArrangementEntity>,
    spends: List<SpendEntity>,
    yearMonth: String,
    policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList()
): Pair<Int, Int> {
    val gain = scoreBySlot(arrangements.filter { it.date.startsWith(yearMonth) }, policies).values.sum()
    val loss = spends.filter { it.date.startsWith(yearMonth) }.sumOf { it.amount }
    return gain to loss
}

// ---------- 完成（整棵进历史） ----------

data class CompletePlan(
    /** 未完成的节点 id：completed_at = at */
    val nodeIdsToComplete: List<String>,
    /** 日期 = at 且未完成的安排 id：completed_at = at */
    val arrangementIdsToComplete: List<String>,
    /** 日期 > at 的安排 id：删除（取消未来排期） */
    val arrangementIdsToDelete: List<String>
)

/** 全部子孙（不含自身）；使用显式栈和去重，兼容旧数据中的环。 */
fun descendantIds(nodes: List<NodeEntity>, id: String): List<String> {
    val result = mutableListOf<String>()
    val children = nodes.groupBy { it.parentId }
    val visited = mutableSetOf(id)
    val pending = java.util.ArrayDeque<String>()
    fun pushChildren(parent: String) {
        children[parent].orEmpty().sortedBy { it.sortIndex }.asReversed()
            .forEach { pending.addLast(it.id) }
    }
    pushChildren(id)
    while (pending.isNotEmpty()) {
        val next = pending.removeLast()
        if (!visited.add(next)) continue
        result += next
        pushChildren(next)
    }
    return result
}

/** 含优先子孙、需要祖先高亮的节点 id；顶层主题不因子孙高亮（其高亮只来自自身标记）。 */
fun priorityAncestorIds(nodes: List<NodeEntity>): Set<String> {
    val byId = nodes.associateBy { it.id }
    val result = mutableSetOf<String>()
    for (n in nodes) {
        if (!n.isPriority) continue
        val seen = mutableSetOf(n.id)
        var cur = n.parentId?.let { byId[it] }
        while (cur != null && seen.add(cur.id)) {
            if (cur.parentId == null) break // 顶层主题不高亮
            result += cur.id
            cur = byId[cur.parentId]
        }
    }
    return result
}

/**
 * 「优先进行」完成后的接续候选（v0.4.25）。
 * [nodes] 为完成后的最新列表；[completedId] 为刚完成、原带优先标记的节点。
 * 候选须未完成、与 N 同顶层主题、非顶层主题本身。顺序：同级（向后优先，向前兜底）→
 * 下一个父级子树的最内层（每层取 sortIndex 最后的未完成子级）→ 最近未完成祖先（不含顶层）。
 */
fun prioritySuccessor(nodes: List<NodeEntity>, completedId: String): String? {
    val byId = nodes.associateBy { it.id }
    val target = byId[completedId] ?: return null
    val children = nodes.groupBy { it.parentId }
    fun rootOf(n: NodeEntity): NodeEntity {
        val seen = mutableSetOf(n.id)
        var cur = n
        while (true) {
            val p = cur.parentId?.let { byId[it] } ?: return cur
            if (!seen.add(p.id)) return cur
            cur = p
        }
    }
    val root = rootOf(target)
    fun inTopic(n: NodeEntity) = rootOf(n).id == root.id
    fun openChildren(id: String) = children[id].orEmpty().filter { it.completedAt == null }.sortedBy { it.sortIndex }
    /** 最内层：每层取 sortIndex 最后的未完成子级直到叶子；无未完成子级时返回自身。 */
    fun innermost(n: NodeEntity): NodeEntity {
        var cur = n
        val seen = mutableSetOf(n.id)
        while (true) {
            val next = openChildren(cur.id).lastOrNull() ?: return cur
            if (!seen.add(next.id)) return cur
            cur = next
        }
    }
    // 1. 同级：向后优先，向前兜底
    val siblings = children[target.parentId].orEmpty().sortedBy { it.sortIndex }
    val idx = siblings.indexOfFirst { it.id == completedId }
    if (idx >= 0) {
        siblings.drop(idx + 1).firstOrNull { it.completedAt == null && inTopic(it) }?.let { return it.id }
        siblings.take(idx).lastOrNull { it.completedAt == null && inTopic(it) }?.let { return it.id }
    }
    // 2. 下一个父级：沿父级链自近及远，取每个祖先的下一个兄弟，进入后取最内层未完成节点
    run {
        val seen = mutableSetOf(target.id)
        var cur = target
        while (true) {
            val p = cur.parentId?.let { byId[it] } ?: break
            if (!seen.add(p.id) || p.parentId == null) break // 到顶层主题即止
            val aunts = children[p.parentId].orEmpty().sortedBy { it.sortIndex }
            val pIdx = aunts.indexOfFirst { it.id == p.id }
            if (pIdx >= 0) {
                for (next in aunts.drop(pIdx + 1)) {
                    if (!inTopic(next)) continue
                    val leaf = innermost(next)
                    if (leaf.completedAt == null) return leaf.id
                }
            }
            cur = p
        }
    }
    // 3. 上一个父级：最近未完成祖先（不含顶层主题）
    run {
        val seen = mutableSetOf(target.id)
        var cur = target.parentId?.let { byId[it] }
        while (cur != null && seen.add(cur.id)) {
            if (cur.parentId == null) break // 顶层主题不作候选
            if (cur.completedAt == null) return cur.id
            cur = byId[cur.parentId]
        }
    }
    return null
}

/** 写入前检查完整父链，包括已完成节点；拒绝缺失目标和已有环。 */
fun canMoveNode(nodes: List<NodeEntity>, nodeId: String, parentId: String?): Boolean {
    val byId = nodes.associateBy { it.id }
    if (nodeId !in byId) return false
    val visited = mutableSetOf(nodeId)
    var current = parentId
    while (current != null) {
        if (!visited.add(current)) return false
        current = (byId[current] ?: return false).parentId
    }
    return true
}

/** 每个旧循环仅断开一条父关系并提升到顶层；保留节点及其所有业务字段。 */
fun repairNodeCycles(nodes: List<NodeEntity>): List<NodeEntity> {
    val byId = nodes.associateBy { it.id }.toMutableMap()
    val checked = mutableSetOf<String>()
    nodes.forEach { start ->
        val path = mutableSetOf<String>()
        var current: String? = start.id
        while (current != null && current !in checked) {
            val node = byId[current] ?: break
            if (!path.add(current)) {
                byId[current] = node.copy(parentId = null)
                break
            }
            current = node.parentId
        }
        checked.addAll(path)
    }
    return nodes.map { byId.getValue(it.id) }
}

/**
 * completeNode(id, at)：
 * 1. 目标 = 该节点 + 全部子孙。
 * 2. 其中尚未完成的节点：completed_at = at。
 * 3. 这些节点上、日期 > at 的安排：删除（取消未来排期）。
 * 4. 日期 = at 且未完成的安排：打上 completed_at = at。
 * 5. 日期 < at 的安排：保留（已记下的过去得分留下）。
 */
fun completeNodePlan(
    nodes: List<NodeEntity>,
    arrangements: List<ArrangementEntity>,
    id: String,
    at: String
): CompletePlan {
    val targetIds = (listOf(id) + descendantIds(nodes, id)).toSet()
    val nodeIdsToComplete = nodes
        .filter { it.id in targetIds && it.completedAt == null }
        .map { it.id }
    val onTarget = arrangements.filter { it.nodeId in targetIds }
    return CompletePlan(
        nodeIdsToComplete = nodeIdsToComplete,
        arrangementIdsToComplete = onTarget
            .filter { it.date == at && it.completedAt == null }
            .map { it.id },
        arrangementIdsToDelete = onTarget
            .filter { it.date > at }
            .map { it.id }
    )
}

/**
 * 从今日完成一条挂了项目的安排：找到 nodeId 后 completeNode(nodeId, at = arrangement.date)。
 * 临时安排或来源已删除的安排只给这一条打 completed_at，不碰项目树。
 */
fun completeFromDayPlan(
    nodes: List<NodeEntity>,
    arrangements: List<ArrangementEntity>,
    arrangementId: String
): CompletePlan {
    val arrangement = arrangements.firstOrNull { it.id == arrangementId }
        ?: return CompletePlan(emptyList(), emptyList(), emptyList())
    val nodeId = arrangement.nodeId
    if (nodeId == null || nodes.none { it.id == nodeId }) {
        return CompletePlan(
            nodeIdsToComplete = emptyList(),
            arrangementIdsToComplete = listOf(arrangement.id),
            arrangementIdsToDelete = emptyList()
        )
    }
    return completeNodePlan(nodes, arrangements, nodeId, arrangement.date)
}

// ---------- 取消完成 ----------

data class CancelPlan(
    val nodeIdsToUncomplete: List<String>,
    val arrangementIdsToUncomplete: List<String>
)

/** 历史「取消标记完成」- 节点：该节点 completed_at = null，且 nodeId == 该节点的安排全部去掉完成标记。 */
fun cancelNodeCompletePlan(
    arrangements: List<ArrangementEntity>,
    nodeId: String
): CancelPlan = CancelPlan(
    nodeIdsToUncomplete = listOf(nodeId),
    arrangementIdsToUncomplete = arrangements
        .filter { it.nodeId == nodeId }
        .map { it.id }
)

/** 历史「取消标记完成」- 临时：只去掉这一条安排的完成标记。 */
fun cancelArrangementCompletePlan(arrangementId: String): CancelPlan =
    CancelPlan(emptyList(), listOf(arrangementId))

// ---------- 删除节点 ----------

data class DeleteNodePlan(
    /** 被删的自己 + 全部子孙（含已完成）：全部删除 */
    val nodeIdsToDelete: List<String>,
    /** 恒为空（删除即彻底删除，不再提升已完成子孙） */
    val reparent: List<Pair<String, String?>>,
    /** 仅删除未来无正文、未完成、未评分的关联安排；受保护安排保留完整快照和来源 ID。 */
    val arrangementIdsToDelete: List<String>
)

/**
 * 删除节点（彻底删除）：
 * - 自己 + 全部子孙（含已完成）：从项目树删除。
 * - 今日、过去及所有有正文／已完成／已评分安排保留，不依赖来源节点继续存在。
 */
fun deleteNodePlan(
    nodes: List<NodeEntity>,
    arrangements: List<ArrangementEntity>,
    id: String,
    today: String
): DeleteNodePlan {
    if (nodes.none { it.id == id }) return DeleteNodePlan(emptyList(), emptyList(), emptyList())
    val all = listOf(id) + descendantIds(nodes, id)
    val allSet = all.toSet()
    return DeleteNodePlan(
        nodeIdsToDelete = all,
        reparent = emptyList(),
        arrangementIdsToDelete = arrangements
            .filter { it.nodeId in allSet && it.date > today && !it.hasHistory() }
            .map { it.id }
    )
}

// ---------- 积分 ----------

/** 添加 / 编辑支出校验：金额整数 ≥ 1；amount > 校验余额 → 积分不足。 */
fun validateSpend(amount: Int, note: String, availableBalance: Int): SpendError? = when {
    amount < 1 -> SpendError.InvalidAmount
    note.isBlank() -> SpendError.MissingNote
    amount > availableBalance -> SpendError.InsufficientBalance
    else -> null
}

enum class SpendError { InvalidAmount, MissingNote, InsufficientBalance }

// ---------- 常用输入历史 ----------

/** 提交临时安排成功 → rememberName：已有则 count+1 并更新 last_used_at；没有则插入。 */
fun rememberName(existing: NameUseEntity?, name: String, now: String): NameUseEntity =
    if (existing == null) {
        NameUseEntity(name = name, count = 1, lastUsedAt = now)
    } else {
        existing.copy(count = existing.count + 1, lastUsedAt = now)
    }

/** 排序：count DESC, last_used_at DESC；展示最多 10 条。 */
fun topNameUses(all: List<NameUseEntity>, limit: Int = 10): List<NameUseEntity> =
    all.sortedWith(compareByDescending<NameUseEntity> { it.count }.thenByDescending { it.lastUsedAt })
        .take(limit)

/** ID：`n_` / `a_` / `s_` + UUID 短码，对齐 Web `uid()`。 */
fun uid(prefix: String): String =
    prefix + java.util.UUID.randomUUID().toString().replace("-", "").take(8)
