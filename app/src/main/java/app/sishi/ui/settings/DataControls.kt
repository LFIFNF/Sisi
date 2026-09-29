package app.sishi.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.sishi.SishiApp
import app.sishi.data.backup.*
import app.sishi.widget.TodayWidgetUpdater
import kotlinx.coroutines.*
import java.io.File

class DataControlsState : androidx.lifecycle.ViewModel() {
    var running by mutableStateOf(false)
    var message by mutableStateOf("")
    var restore by mutableStateOf<Pair<File, Backup>?>(null)
    var restoreFingerprint by mutableStateOf("")
    var exportFile by mutableStateOf<File?>(null)
    var showFiles by mutableStateOf(false)
    var clear by mutableStateOf(false)
    var requestToken: app.sishi.data.session.Session? = null
    override fun onCleared() { restore?.first?.delete() }
}

@Composable
fun DataControls(developer: Boolean = false) {
    val context = LocalContext.current
    val container = (context.applicationContext as SishiApp).container
    val session = container.session
    val token by session.state.collectAsState()
    val settings by session.settings.collectAsState()
    val busy by session.busy.collectAsState()
    val operation: DataControlsState = androidx.lifecycle.viewmodel.compose.viewModel(key = "data-controls-$developer") { DataControlsState() }
    var running by operation::running
    var message by operation::message
    var restore by operation::restore
    var restoreFingerprint by operation::restoreFingerprint
    var exportFile by operation::exportFile
    var showFiles by operation::showFiles
    var clear by operation::clear
    fun execute(work: suspend () -> String) {
        if (running || busy) return
        running = true
        session.scope.launch(Dispatchers.Main) {
            try { message = withContext(Dispatchers.IO) { work() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "操作失败，请重试" }
            finally { running = false }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null && (operation.requestToken != token || session.state.value != token)) { message = "数据会话已改变，请重新操作"; return@rememberLauncherForActivityResult }
        if (uri != null) execute { container.backup.export(token, uri, exportFile); "备份成功：${java.time.LocalDateTime.now()}\n位置：$uri" }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && (operation.requestToken != token || session.state.value != token)) { message = "数据会话已改变，请重新操作"; return@rememberLauncherForActivityResult }
        if (uri != null) execute {
            val file = container.backup.stage(uri)
            val backup = BackupCodec.decode(file)
            if (backup.manifest.getString("mode") != token.mode) { file.delete(); error("备份模式不匹配，请先切换数据模式") }
            val fingerprint = BackupCodec.hash(file.readBytes())
            withContext(Dispatchers.Main) { restoreFingerprint = fingerprint; restore = file to backup }
            "校验成功，请确认恢复范围"
        }
    }
    val directory = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && (operation.requestToken != token || session.state.value != token)) { message = "数据会话已改变，请重新操作"; return@rememberLauncherForActivityResult }
        if (uri != null) execute {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            session.access(token) {
                check(session.device.edit().putString("auto-dir-${token.mode}", uri.toString()).commit())
                session.updateSettings(token) { it.copy(autoBackupEnabled = true) }
            }
            AutoBackup.schedule(context)
            container.backup.automatic()
            container.backup.status(token.mode)
        }
    }
    fun launchCreate(name: String) { operation.requestToken = token; create.launch(name) }
    fun launchOpen() { operation.requestToken = token; open.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
    fun launchDirectory() { operation.requestToken = token; directory.launch(null) }
    val enabled = !running && !busy
    if (developer) {
        Text(if (token.mode == "test") "当前：测试数据" else "当前：正常数据")
        ModeSwitch(enabled, if (token.mode == "normal") "切换为测试数据" else "切换回正常数据",
            onClick = { message = "长按切换" }, onLongClick = { execute { container.backup.switch(token); "数据模式已切换" } })
        if (token.mode == "test") {
            TextButton(enabled = enabled, onClick = { clear = true }) { Text("清空测试数据") }
            TextButton(enabled = enabled, onClick = { execute {
                TestDataService.inject(session, token); TodayWidgetUpdater.refresh(context, "注入测试数据"); "已注入 37 条测试安排，含 11／10 条门槛组及往年记录；重复注入不增加副本"
            } }) { Text("注入测试数据") }
        }
    } else {
        TextButton(enabled = enabled, onClick = { exportFile = null; launchCreate("sishi-${token.mode}-${System.currentTimeMillis()}.sishi-backup") }) { Text("备份数据") }
        TextButton(enabled = enabled, onClick = { launchOpen() }) { Text("恢复数据") }
        Row {
            Checkbox(checked = settings.autoBackupEnabled, enabled = enabled, onCheckedChange = { checked ->
                if (checked) launchDirectory() else execute {
                    session.updateSettings(token) { it.copy(autoBackupEnabled = false) }; AutoBackup.schedule(context); "自动备份已关闭"
                }
            })
            Text("自动备份", modifier = Modifier.padding(top = 12.dp))
        }
        Text(container.backup.status(token.mode), style = MaterialTheme.typography.labelSmall)
        TextButton(enabled = enabled, onClick = { launchDirectory() }) { Text("选择备份目录") }
        TextButton(enabled = enabled, onClick = { execute { container.backup.automatic(); container.backup.status(token.mode) } }) { Text("重试自动备份") }
        TextButton(enabled = enabled, onClick = { showFiles = true }) { Text("查看／导出切换及恢复前备份") }
    }
    if (running || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
    restore?.let { (file, backup) ->
        AlertDialog(onDismissRequest = { file.delete(); restore = null }, title = { Text("完整替换当前数据？") },
            text = { Text("${backup.manifest.getString("createdAt")}\n模式：${token.mode}\n项目 ${backup.data.nodes.size}，安排 ${backup.data.arrangements.size}，消费 ${backup.data.spends.size}，常用名称 ${backup.data.names.size}。\n将覆盖当前模式的全部业务数据和设置，覆盖前会先备份。") },
            confirmButton = { TextButton(enabled = enabled, onClick = { execute {
                try { container.backup.restore(token, file, restoreFingerprint); "恢复成功" }
                finally { file.delete(); withContext(Dispatchers.Main) { restore = null } }
            } }) { Text("恢复") } },
            dismissButton = { TextButton(onClick = { file.delete(); restore = null }) { Text("取消") } })
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("清空测试数据？") },
        text = { Text("删除全部测试项目、安排、消费、常用名称、时段计分规则及历史展示状态。保留设置、正常数据和备份。") },
        confirmButton = { TextButton(onClick = { clear = false; execute { session.clearTest(token); TodayWidgetUpdater.refresh(context,"清空测试数据"); "测试数据已清空" } }) { Text("清空") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("取消") } })
    if (showFiles) AlertDialog(onDismissRequest = { showFiles = false }, title = { Text("安全备份（卸载会删除）") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            val files = container.backup.safetyFiles(token.mode)
            if (files.isEmpty()) Text("暂无安全备份")
            files.forEach { file -> TextButton(onClick = { exportFile = file; showFiles = false; launchCreate(file.name) }) { Text(file.name) } }
        } }, confirmButton = { TextButton(onClick = { showFiles = false }) { Text("关闭") } })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModeSwitch(enabled: Boolean, text: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Text(text, Modifier.fillMaxWidth().combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick).padding(vertical = 16.dp), color = MaterialTheme.colorScheme.primary)
}
