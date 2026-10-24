package app.sishi.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.sishi.data.log.AppLog
import app.sishi.data.log.LogLevel

/** 开发者设置中的日志入口：查看日志 / 导出日志。 */
@Composable
fun LogControls() {
    val context = LocalContext.current
    var showViewer by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = { showViewer = true }) { Text("查看日志") }
        TextButton(onClick = {
            val intent = runCatching { AppLog.buildShareIntent(context) }
                .onFailure { AppLog.e("LogExport", "生成导出文件失败", it) }
                .getOrNull()
            if (intent == null) {
                Toast.makeText(context, "导出失败", Toast.LENGTH_SHORT).show()
            } else {
                runCatching { context.startActivity(android.content.Intent.createChooser(intent, "导出日志")) }
                    .onFailure {
                        AppLog.e("LogExport", "没有可用的接收方", it)
                        Toast.makeText(context, "没有可用的分享应用，导出失败", Toast.LENGTH_SHORT).show()
                    }
            }
        }) { Text("导出日志") }
    }
    if (showViewer) LogViewerDialog(onDismiss = { showViewer = false })
}

@Composable
private fun LogViewerDialog(onDismiss: () -> Unit) {
    var warnOnly by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val entries = remember(warnOnly, refresh) {
        AppLog.read(if (warnOnly) LogLevel.WARN else LogLevel.DEBUG)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("日志") },
        text = {
            Column {
                Row {
                    FilterChip(selected = !warnOnly, onClick = { warnOnly = false }, label = { Text("全部") })
                    FilterChip(
                        selected = warnOnly, onClick = { warnOnly = true }, label = { Text("警告及以上") },
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                if (entries.isEmpty()) {
                    Text("暂无日志", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
                } else {
                    SelectionContainer {
                        LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 8.dp)) {
                            items(entries) { line ->
                                Text(line, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        dismissButton = {
            Row {
                TextButton(onClick = { refresh++ }) { Text("刷新") }
                TextButton(enabled = entries.isNotEmpty(), onClick = { confirmClear = true }) { Text("清空") }
            }
        }
    )
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空日志？") },
            text = { Text("清空后无法恢复。") },
            confirmButton = {
                TextButton(onClick = { AppLog.clear(); refresh++; confirmClear = false }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}
