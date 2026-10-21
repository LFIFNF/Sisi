package app.sishi.domain

/**
 * 添加安排：点选「重复性任务提醒」或「选择项目」后名称锁定。
 * 独立活动提醒无 nodeId，故不能只看 nodeId。
 */
fun isArrangementNameLockedBySelection(nodeId: String?, selectedRecurrenceId: String?): Boolean =
    nodeId != null || selectedRecurrenceId != null
