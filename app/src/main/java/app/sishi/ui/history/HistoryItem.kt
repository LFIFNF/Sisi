package app.sishi.ui.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.sishi.domain.HistoryRow
import app.sishi.ui.components.RecordSummary
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Faint

/** An arrangement is one clickable item; only actual tree/group rows can fold. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryItem(
    row: HistoryRow, depth: Int, expanded: Boolean,
    onToggle: () -> Unit, onDetail: () -> Unit, onMenu: () -> Unit
) {
    val hasMenu = row.hideType != null || row.canExport || row.completion?.completedAt != null || row.node?.completedAt != null || row.arrangement?.completedAt != null
    Row(Modifier.fillMaxWidth().padding(start = (12 + depth.coerceAtMost(12) * 14).dp,
        end = 12.dp,
        top = 2.dp, bottom = 2.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(Paper)
        .testTag("history-item-${row.key}").combinedClickable(
            onClick = { if (row.canExpand) onToggle() else if (row.arrangement != null) onDetail() },
            onLongClick = if (hasMenu) onMenu else null
        ).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (row.canExpand) Icon(
                if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                if (expanded) "折叠" else "展开", Modifier.clickable(onClick = onToggle))
            else if (row.kind == "ENTRY") Text(row.timeLabel, style = MaterialTheme.typography.bodyMedium)
            else Text("-", style = MaterialTheme.typography.bodyLarge, color = Faint)
        }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f).padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (row.kind) {
                "ARRANGEMENT" -> {
                    RecordSummary("${row.timeLabel} ${row.title}", MaterialTheme.typography.bodyMedium, compact = false, maxLines = 2)
                }
                "ENTRY", "NODE_ENTRY" -> {
                    Text(row.title, style = MaterialTheme.typography.bodyLarge)
                    val prefix = "[ ${row.subtitle} ]"
                    val summary = row.arrangement?.record?.takeIf { it.isNotBlank() }
                        ?.let { "$prefix $it" } ?: prefix
                    RecordSummary(summary, MaterialTheme.typography.labelSmall, compact = false)
                }
                else -> {
                    Text(row.title, style = MaterialTheme.typography.bodyLarge)
                    (row.completion?.completedAt ?: row.node?.completedAt)?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                }
            }
            if (row.kind !in setOf("ENTRY", "NODE_ENTRY") && row.subtitle.isNotBlank()) Text(row.subtitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}
