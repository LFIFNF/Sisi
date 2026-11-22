package app.sishi.ui.projects

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.di.AppContainer
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.shell.MainPageHeader
import app.sishi.ui.sheet.NodeEditSheet
import app.sishi.ui.sheet.StandaloneRecurrenceSheet
import app.sishi.domain.allowsRecurrence
import app.sishi.domain.effectiveStatus
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Spend


@Composable
fun ProjectsScreen(container: AppContainer, shellVm: AppShellViewModel, menu: @Composable () -> Unit) {
    val vm: ProjectsViewModel = viewModel { ProjectsViewModel(container.repository, shellVm) }
    val nodes by vm.nodes.collectAsState()
    val recurrences by vm.recurrences.collectAsState()
    val selectedDate by shellVm.selectedDate.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏：项目标题 + 添加主题
        MainPageHeader(menu) {
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                if (vm.segment == 0) vm.onMenuAddTopic() else vm.openAddRecurrence()
            }) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = if (vm.segment == 0) "添加主题" else "添加重复性活动",
                    tint = Accent
                )
            }
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            listOf("主题", "重复").forEachIndexed { i, text ->
                SegmentedButton(
                    selected = vm.segment == i,
                    onClick = { vm.segment = i },
                    shape = SegmentedButtonDefaults.itemShape(i, 2)
                ) { Text(text) }
            }
        }

        if (vm.segment == 0) {
            Text(
                text = "左侧箭头折叠；点中间编辑（排进日程／同级／子级／重复）。抓手长按拖动：灰线跟手，末尾空白升顶层。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        } else {
            Text(
                text = "重复任务会出现在「今日 → 添加安排」的提醒里，点选填入名称；不会自动写入日程。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }


        if (vm.segment == 0) {
            ProjectTreeSection(vm, nodes)
        } else {
            ProjectRecurrenceSection(vm, shellVm, nodes, recurrences)
        }
    }

    // Sheet：排进日程 / 添加 / 改名 / 移动
    when (val s = vm.sheet) {
        ProjectsViewModel.Sheet.Hidden -> Unit
        is ProjectsViewModel.Sheet.Edit -> NodeEditSheet(
            nodeId = s.node.id,
            nodeName = s.node.name,
            defaultDate = selectedDate,
            existing = recurrences.firstOrNull { it.nodeId == s.node.id },
            recurrenceAllowed = effectiveStatus(nodes, s.node.id)?.allowsRecurrence() != false,
            onSave = { title, schedule, recurrence -> vm.saveNodeEdit(s.node, title, schedule, recurrence) },
            onAddSibling = {
                vm.dismissSheet()
                vm.onMenuAddSibling(s.node)
            },
            onAddChild = {
                vm.dismissSheet()
                vm.onMenuAddChild(s.node)
            },
            onClearRecurrence = { vm.clearNodeRecurrence(s.node.id) },
            onMarkComplete = { vm.markComplete(s.node.id) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddRecurrence -> StandaloneRecurrenceSheet(
            onSave = { title, config, existingId ->
                vm.saveStandaloneRecurrence(title, config, existingId)
            },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.EditRecurrence -> StandaloneRecurrenceSheet(
            existing = s.entity,
            onSave = { title, config, existingId ->
                vm.saveStandaloneRecurrence(title, config, existingId, s.entity.nodeId)
            },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.AddNode -> NameInputSheet(
            title = s.title,
            initial = "",
            onConfirm = { name -> vm.saveAddNode(s.parentId, name, s.insertFirst) },
            onContinue = { name -> vm.saveAddNodeAndContinue(s.parentId, name, s.insertFirst) },
            onDismiss = { vm.dismissSheet() }
        )
        is ProjectsViewModel.Sheet.Rename -> NameInputSheet(
            title = "编辑名称",
            initial = s.node.name,
            onConfirm = { name -> vm.saveRename(s.node, name) },
            onDelete = { vm.deleteNodeFromRename(s.node) },
            onDismiss = { vm.dismissSheet() }
        )
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NameInputSheet(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onContinue: (suspend (String) -> Boolean)? = null,
    onDelete: (() -> Unit)? = null, // 编辑态显示「删除」
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val submitScope = androidx.compose.runtime.rememberCoroutineScope()
    val snackbarState = app.sishi.ui.shell.LocalActionSnackbarHostState.current
    // 自动聚焦并弹出输入法
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    ModalBottomSheet(
        onDismissRequest = {
            // 关闭即保存：名称非空才保存，否则直接关闭
            if (!saving) {
                if (name.isNotBlank()) onConfirm(name.trim())
                onDismiss()
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            error?.let { Text(it, color = Spend) }
            if (snackbarState != null) SnackbarHost(snackbarState)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                enabled = !saving,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("名称") },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
            Spacer(Modifier.height(16.dp))
            // 「关闭且不保存」（暗橙）+ 编辑态「删除」（暗红），并排
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                if (onContinue != null) {
                    Button(
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.isNotEmpty() && !saving) {
                                saving = true; error = null
                                submitScope.launch {
                                    try { if (onContinue(trimmed)) name = "" }
                                    catch (e: Exception) { error = e.message ?: "保存失败，请重试" }
                                    finally { saving = false }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (saving) "正在保存…" else "继续添加")
                    }
                }
                if (onDelete != null) {
                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = Spend),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("删除")
                    }
                }
            }
        }
    }
}
