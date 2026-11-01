package app.sishi.domain

import app.sishi.data.db.NodeEntity

/** 顶层主题的项目状态；「完成」沿用 node.completedAt，不在此枚举内。 */
enum class ProjectStatus(val label: String) {
    NOT_STARTED("未开始"),
    ACTIVE("正在进行"),
    PAUSED("暂停"),
    STAGE_ENDED("阶段性结束");

    companion object {
        fun fromStorage(v: String): ProjectStatus = entries.firstOrNull { it.name == v } ?: ACTIVE
        fun isValid(v: String): Boolean = entries.any { it.name == v }
    }
}

/** 「未开始」「暂停」「阶段性结束」排在主题列表末尾，并以分隔线与「正在进行」隔开。 */
fun ProjectStatus.isTrailingGroup(): Boolean = this != ProjectStatus.ACTIVE

/** 仅「正在进行」的主题（及其子级）允许重复提醒；未开始、暂停、阶段性结束均暂停提醒。 */
fun ProjectStatus.allowsRecurrence(): Boolean = this == ProjectStatus.ACTIVE

/** 暂停的主题不在「添加安排」里出现。 */
fun ProjectStatus.isSelectableForArrangement(): Boolean = this != ProjectStatus.PAUSED

/** 被安排后的状态：未开始 → 正在进行；阶段性结束等其余状态不变。 */
fun ProjectStatus.afterArrangement(): ProjectStatus =
    if (this == ProjectStatus.NOT_STARTED) ProjectStatus.ACTIVE else this

/** 长按菜单中允许手动切换到的目标状态。 */
fun ProjectStatus.manualTargets(): List<ProjectStatus> = when (this) {
    ProjectStatus.ACTIVE -> listOf(ProjectStatus.PAUSED, ProjectStatus.NOT_STARTED, ProjectStatus.STAGE_ENDED)
    ProjectStatus.PAUSED, ProjectStatus.STAGE_ENDED, ProjectStatus.NOT_STARTED -> listOf(ProjectStatus.ACTIVE)
}

/** 菜单文案：切到「正在进行」时，暂停叫「恢复项目」，其余叫「开始项目」。 */
fun ProjectStatus.menuLabelFrom(current: ProjectStatus): String = when (this) {
    ProjectStatus.ACTIVE -> if (current == ProjectStatus.PAUSED) "恢复项目" else "开始项目"
    ProjectStatus.PAUSED -> "暂停项目"
    ProjectStatus.NOT_STARTED -> "标记未开始"
    ProjectStatus.STAGE_ENDED -> "阶段性结束"
}

fun NodeEntity.projectStatus(): ProjectStatus = ProjectStatus.fromStorage(status)

/** 节点所属顶层主题；父链断裂时返回链上最后一个可达节点。 */
fun rootOf(nodes: List<NodeEntity>, nodeId: String): NodeEntity? = NodeIndex(nodes).rootOf(nodeId)

/** 节点生效的项目状态：取其所属顶层主题。 */
fun effectiveStatus(nodes: List<NodeEntity>, nodeId: String): ProjectStatus? =
    rootOf(nodes, nodeId)?.projectStatus()

/** 不允许重复提醒的节点 id（其所属主题不是「正在进行」）。 */
fun nodeIdsBlockingRecurrence(nodes: List<NodeEntity>): Set<String> =
    nodeIdsBlockingRecurrence(NodeIndex(nodes))

internal fun nodeIdsBlockingRecurrence(index: NodeIndex): Set<String> =
    index.nodes.filter { index.rootOf(it.id)?.projectStatus()?.allowsRecurrence() == false }.map { it.id }.toSet()

/** 「添加安排」里可选的节点：排除暂停主题及其子级。 */
fun selectableNodesForArrangement(nodes: List<NodeEntity>): List<NodeEntity> =
    selectableNodesForArrangement(NodeIndex(nodes))

internal fun selectableNodesForArrangement(index: NodeIndex): List<NodeEntity> =
    index.nodes.filter { index.rootOf(it.id)?.projectStatus()?.isSelectableForArrangement() != false }

/** 升级与旧备份：有未完成安排的未完成主题为「正在进行」，其余为「未开始」；其他节点保持默认。 */
fun withInitialTopicStatuses(nodes: List<NodeEntity>, arrangements: List<app.sishi.data.db.ArrangementEntity>): List<NodeEntity> =
    withInitialTopicStatuses(nodes, arrangements.filter { it.completedAt == null }.mapNotNull { it.nodeId })

/** [openArrangementNodeIds]：未完成安排所挂的节点 id（可重复）。 */
fun withInitialTopicStatuses(nodes: List<NodeEntity>, openArrangementNodeIds: Collection<String>): List<NodeEntity> {
    val index = NodeIndex(nodes)
    val activeRoots = openArrangementNodeIds.mapNotNull { index.rootOf(it)?.id }.toSet()
    return nodes.map { n ->
        if (n.parentId == null && n.completedAt == null && n.id !in activeRoots) {
            n.copy(status = ProjectStatus.NOT_STARTED.name)
        } else n.copy(status = ProjectStatus.ACTIVE.name)
    }
}

/** 主题页顺序：正在进行在前，未开始／暂停／阶段性结束在后；组内按 sortIndex。 */
fun topicDisplayOrder(roots: List<NodeEntity>): List<NodeEntity> =
    roots.sortedWith(compareBy<NodeEntity> { it.projectStatus().isTrailingGroup() }.thenBy { it.sortIndex })
