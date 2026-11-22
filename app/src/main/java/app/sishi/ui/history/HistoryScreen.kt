package app.sishi.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.di.AppContainer
import app.sishi.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(container: AppContainer, menu: @Composable () -> Unit) {
    val vm: HistoryViewModel = viewModel { HistoryViewModel(container.repository) }
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var confirmPurge by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val key = vm.exportKey; vm.exportKey = null
        val exportDate = vm.exportDate; vm.exportDate = null
        val fields = vm.pendingExportFields; vm.pendingExportFields = emptySet()
        if (uri != null && key == null) vm.message = "导出会话已失效，请重新选择导出范围"
        if (uri != null && key != null) vm.run {
            val snapshot = container.session.snapshot(vm.repository.token)
            val projection = withContext(Dispatchers.Default) { projectHistory(snapshot, logicalToday(nightBelongsToPrevious = snapshot.settings.nightBelongsToPrevious)) }
            fun find(rows: List<HistoryRow>): HistoryRow? { rows.forEach { if (it.key == key) return it; find(it.children)?.let { found -> return found } }; return null }
            val row = (find(projection.projects) ?: find(projection.dates)
                ?: error("目标已隐藏或不满足展示条件，请重新导出")).copy(exportDate = exportDate)
            val counts = withContext(Dispatchers.IO) {
                historyExport(row, snapshot, vm.repository.token.mode, object : java.io.Writer() {
                    override fun write(c: CharArray, offset: Int, length: Int) {}
                    override fun flush() {}
                    override fun close() {}
                }, fields)
                try {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                        historyExport(row, snapshot, vm.repository.token.mode, it, fields)
                    } ?: error("无法写入所选位置")
                } catch (e: java.io.IOException) { error("写入失败，目标位置可能存在不完整文件，请重试：${e.message}") }
            }
            vm.message = "已导出 ${counts.first} 条安排、${counts.second} 个节点完成事件\n$uri"
        }
    }
    val snapshot = state.snapshot
    val projectExpanded = remember(snapshot?.expansions) { snapshot?.expansions?.associate { it.rowKey to it.expanded }.orEmpty() }
    val expanded = if (vm.segment == 0) projectExpanded else vm.dateExpansions
    val roots = if (vm.segment == 0) state.projection.projects else state.projection.dates
    val rows = remember(roots, expanded) { flattenHistory(roots, expanded) }
    Column(Modifier.fillMaxSize()) {
        if (vm.recycle) {
            androidx.activity.compose.BackHandler { vm.recycle = false }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("历史回收站", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.recycle = false }) { Text("返回") }
            }
        } else {
            app.sishi.ui.shell.MainPageHeader(menu) {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { vm.recycle = true }) { Icon(Icons.Outlined.Delete, "历史回收站") }
            }
        }
        if (vm.message.isNotBlank()) TextButton(onClick = { vm.message = "" }) { Text(vm.message) }
        if (snapshot == null) { LinearProgressIndicator(Modifier.fillMaxWidth()); return@Column }
        if (vm.recycle) {
            Text("这里只管理历史展示。恢复、删除或清空不会修改项目、安排、记录、完成状态和积分；删除或清空后继续隐藏，不能再从回收站恢复。", Modifier.padding(16.dp))
            val trash = snapshot.suppressions.filter { it.state == "TRASH" }
            TextButton(enabled = trash.isNotEmpty(), onClick = { confirmPurge = "" }) { Text("清空回收站") }
            if (trash.isEmpty()) Text("暂无隐藏历史", Modifier.padding(16.dp))
            LazyColumn { items(trash, key = { it.scopeKey }) { item ->
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(item.labelSnapshot); Text(item.hiddenAt, style = MaterialTheme.typography.labelSmall)
                    Row { TextButton(onClick = { vm.restore(item.scopeKey) }) { Text("恢复") }
                        TextButton(onClick = { confirmPurge = item.scopeKey }) { Text("删除") } }
                }
            } }
        } else {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf("按项目", "按日期").forEachIndexed { i, text -> SegmentedButton(vm.segment == i, { vm.segment = i }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(text) } }
            }
            if (rows.isEmpty()) Text("暂无可展示历史", Modifier.padding(16.dp))
            LazyColumn(Modifier.weight(1f)) { items(rows, key = { it.first.key }) { (row, depth) ->
                if (row.kind == "DIVIDER") { HorizontalDivider(Modifier.padding(vertical = 12.dp)); Text("非项目", Modifier.padding(horizontal = 16.dp)) }
                else HistoryItem(row, depth, expanded[row.key] ?: row.defaultExpanded,
                    onToggle = { vm.toggle(row) }, onDetail = { vm.detail = row.arrangement },
                    onMenu = { vm.menu = row })
            } }
        }
    }
    vm.menu?.let { row ->
        AlertDialog(onDismissRequest = { vm.menu = null }, title = { Text(row.title.take(80)) }, text = { Column {
            if (row.hideType != null) TextButton(onClick = { vm.hide(row) }) { Text("隐藏该历史") }
            if (row.completion?.completedAt != null || row.node?.completedAt != null || row.arrangement?.completedAt != null) TextButton(onClick = { vm.cancel(row) }) { Text("取消标记完成") }
            if (row.canExport) TextButton(onClick = {
                vm.exportTarget = row; vm.menu = null
            }) { Text("导出") }
        } }, confirmButton = { TextButton(onClick = { vm.menu = null }) { Text("关闭") } })
    }
    vm.exportTarget?.let { row ->
        HistoryExportFieldsDialog(vm.selectedExportFields,
            onChange = { vm.selectedExportFields = it },
            onDismiss = { vm.exportTarget = null },
            onExport = {
                vm.exportKey = row.key; vm.exportDate = row.exportDate
                vm.pendingExportFields = vm.selectedExportFields.toSet()
                vm.exportTarget = null
                val name = row.title.replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]"), "_").take(60)
                fun dates(r: HistoryRow): List<String> = listOfNotNull(
                    r.arrangement?.let { if (it.record.isNotBlank()) it.date else it.completedAt },
                    r.completion?.completedAt, r.node?.completedAt) + r.children.flatMap { dates(it) }
                val values = dates(row)
                val range = row.exportDate ?: if (values.isEmpty()) "全部" else "${values.min()}_${values.max()}"
                export.launch("$name-$range-${System.currentTimeMillis()}.md")
            })
    }
    vm.detail?.let { a -> AlertDialog(onDismissRequest = { vm.detail = null }, title = { Text(a.title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text("${a.date} ${Slot.fromStorage(a.slot).label}\n分数：${a.score ?: "未评分"}\n${a.completedAt?.let { "完成于 $it" } ?: "未完成"}"); Text(a.record) } },
        confirmButton = { TextButton(onClick = { vm.detail = null }) { Text("关闭") } }) }
    confirmPurge?.let { key -> AlertDialog(onDismissRequest = { confirmPurge = null }, title = { Text(if (key.isEmpty()) "清空回收站？" else "删除此回收站条目？") },
        text = { Text("业务数据不变，历史继续隐藏；此后无法从回收站恢复。") },
        confirmButton = { TextButton(onClick = { confirmPurge = null; vm.purge(key.ifEmpty { null }) }) { Text("确认") } },
        dismissButton = { TextButton(onClick = { confirmPurge = null }) { Text("取消") } }) }
}

@Composable
internal fun HistoryExportFieldsDialog(
    selected: Set<HistoryExportField>, onChange: (Set<HistoryExportField>) -> Unit,
    onDismiss: () -> Unit, onExport: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("导出 Markdown 表格") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("选择导出字段（至少一项）")
            Row {
                TextButton(onClick = { onChange(HistoryExportField.entries.toSet()) }) { Text("全选") }
                TextButton(onClick = { onChange(emptySet()) }) { Text("清空") }
            }
            HistoryExportField.entries.forEach { field ->
                Row(Modifier.fillMaxWidth().toggleable(value = field in selected,
                    role = androidx.compose.ui.semantics.Role.Checkbox,
                    onValueChange = { onChange(if (it) selected + field else selected - field) }),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = field in selected, onCheckedChange = null)
                    Text(field.label)
                }
            }
        } },
        confirmButton = { TextButton(enabled = selected.isNotEmpty(), onClick = onExport) { Text("选择保存位置") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}
