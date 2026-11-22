package app.sishi.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import app.sishi.data.db.NodeEntity
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.domain.summaryLabel
import app.sishi.domain.kindOrder
import app.sishi.domain.nodeIdsBlockingRecurrence
import androidx.compose.material3.HorizontalDivider
import app.sishi.domain.logicalToday
import app.sishi.domain.reminderStatus
import app.sishi.domain.toConfig
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Paper


@Composable
internal fun ProjectRecurrenceSection(
    vm: ProjectsViewModel,
    shellVm: AppShellViewModel,
    nodes: List<NodeEntity>,
    recurrences: List<app.sishi.data.db.RecurrenceEntity>
) {
    val arrangements by vm.arrangements.collectAsState()
    val consumedRecurrenceIds = remember(arrangements) { arrangements.mapNotNull { it.sourceRecurrenceId }.toSet() }
    val blockedNodeIds = remember(nodes) { nodeIdsBlockingRecurrence(nodes) }
    val nightBelongsToPrevious by shellVm.nightBelongsToPrevious.collectAsState()
    val today = logicalToday(nightBelongsToPrevious = nightBelongsToPrevious)
    val haptic = LocalHapticFeedback.current
    var recurrenceMenu by remember { mutableStateOf<app.sishi.data.db.RecurrenceEntity?>(null) }
    val recurrenceRowBounds = remember { mutableStateMapOf<String, IntRect>() }

    LaunchedEffect(recurrences) {
        val ids = recurrences.map { it.id }.toSet()
        recurrenceRowBounds.keys.filter { it !in ids }.forEach { recurrenceRowBounds.remove(it) }
    }


    val orderedRecurrences = remember(recurrences) { app.sishi.domain.recurrenceDisplayOrder(recurrences) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (recurrences.isEmpty()) {
            item {
                Text(
                    text = "暂无重复。点右上角 + 添加重复性活动，或在主题里「设置重复」。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Faint,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
        items(orderedRecurrences.size, key = { orderedRecurrences[it].id }) { index ->
            val r = orderedRecurrences[index]
            // 方式分组分隔线（间隔→周→月→年）
            if (index > 0 && orderedRecurrences[index - 1].kindOrder() != r.kindOrder()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = Faint.copy(alpha = 0.4f)
                )
            }
            val linked = r.nodeId?.let { id ->
                val node = nodes.firstOrNull { it.id == id } ?: return@let null
                // 有父级显示父节点名；顶层（parentId == null）显示自身
                node.parentId?.let { pid -> nodes.firstOrNull { it.id == pid }?.name } ?: node.name
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(Paper, RoundedCornerShape(12.dp))
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInWindow()
                        recurrenceRowBounds[r.id] = IntRect(
                            left = b.left.toInt(),
                            top = b.top.toInt(),
                            right = b.right.toInt(),
                            bottom = b.bottom.toInt()
                        )
                    }
                    .combinedClickable(
                        onClick = { vm.openEditRecurrence(r) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            recurrenceMenu = r
                        }
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.bodyLarge, color = Fg)
                    Text(
                        r.toConfig().summaryLabel() + (if (linked != null) " · 来自主题「$linked」" else " · 独立活动"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Faint
                    )
                    val blockedByProject = r.nodeId != null && r.nodeId in blockedNodeIds
                    val reminderStatus = r.reminderStatus(consumedRecurrenceIds, today, blockedByProject)
                    Text(
                        reminderStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = Faint
                    )
                }
            }
        }
    }

    // 长按动作菜单
    recurrenceMenu?.let { r ->
        ActionMenuSheet(
            actions = listOf(
                MenuAction("编辑") { recurrenceMenu = null; vm.openEditRecurrence(r) },
                MenuAction(if (r.isPaused) "恢复提醒" else "暂停重复") {
                    recurrenceMenu = null
                    if (r.isPaused && r.nodeId != null && r.nodeId in blockedNodeIds) {
                        shellVm.emitSnackbar("所属项目未在进行中，请先在主题里开始或恢复项目")
                    } else {
                        vm.setRecurrencePaused(r.id, !r.isPaused)
                    }
                },
                MenuAction("删除", danger = true) {
                    recurrenceMenu = null
                    vm.deleteRecurrence(r.id)
                }
            ),
            anchorBounds = recurrenceRowBounds[r.id] ?: IntRect.Zero,
            onDismiss = { recurrenceMenu = null }
        )
    }

}
