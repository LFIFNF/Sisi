package app.sishi.ui.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.sishi.domain.HistoryRow
import app.sishi.ui.components.RecordSummary

/** An arrangement is one clickable item; only actual tree/group rows can fold. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryItem(
    row: HistoryRow, depth: Int, expanded: Boolean,
    onToggle: () -> Unit, onDetail: () -> Unit, onMenu: () -> Unit
) {
    val hasMenu = row.hideType != null || row.canExport || row.node?.completedAt != null || row.arrangement?.completedAt != null
    Row(Modifier.fillMaxWidth().padding(start = (12 + depth.coerceAtMost(12) * 14).dp,
        end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (row.canExpand) IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
            Icon(if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight, "展开／折叠")
        } else Spacer(Modifier.width(36.dp))
        Column(Modifier.weight(1f).testTag("history-item-${row.key}").combinedClickable(
            onClick = { if (row.canExpand) onToggle() else if (row.arrangement != null) onDetail() },
            onLongClick = if (hasMenu) onMenu else null
        ), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            when (row.kind) {
                "ARRANGEMENT" -> {
                    RecordSummary(row.title, MaterialTheme.typography.bodyLarge, compact = false)
                    Text(row.timeLabel, style = MaterialTheme.typography.labelSmall)
                }
                "ENTRY", "NODE_ENTRY" -> {
                    Text(row.title, style = MaterialTheme.typography.bodyLarge)
                    val summary = row.arrangement?.record?.takeIf { it.isNotBlank() }
                        ?.let { "${row.timeLabel} $it" } ?: row.timeLabel
                    RecordSummary(summary, MaterialTheme.typography.labelSmall, compact = false)
                }
                else -> {
                    Text(row.title, style = MaterialTheme.typography.bodyLarge)
                    row.node?.completedAt?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                }
            }
            if (row.subtitle.isNotBlank()) Text(row.subtitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}
