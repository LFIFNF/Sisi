package app.sishi.ui.sheet

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import app.sishi.data.db.RecurrenceEntity
import app.sishi.domain.*
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.AccentFg
import app.sishi.ui.theme.Bg
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import java.time.LocalDate
import java.time.Instant
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 项目「编辑」：主选项平级；排进日程/设置重复米色并排；添加同级/子级米色；
 * 关闭左侧「标记完成」。展开关闭才保存排期/重复（无重复开关）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NodeEditSheet(
    nodeId: String,
    nodeName: String,
    defaultDate: LocalDate,
    existing: RecurrenceEntity?,
    recurrenceAllowed: Boolean = true,
    onSave: suspend (title: String, schedule: Pair<LocalDate, Slot>?, recurrence: RecurrenceEntity?) -> Unit,
    onAddSibling: () -> Unit,
    onAddChild: () -> Unit,
    onClearRecurrence: suspend () -> Unit,
    onMarkComplete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(nodeName) }
    var date by remember { mutableStateOf(defaultDate) }
    var slot by remember { mutableStateOf(currentSlot()) }
    var scheduleExpanded by remember { mutableStateOf(false) }
    var recurrenceExpanded by remember { mutableStateOf(false) }
    var config by remember {
        mutableStateOf(existing?.toConfig() ?: RecurrenceConfig(RecurrenceKind.INTERVAL))
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val existingId = existing?.id
    val existingCreated = existing?.createdAt
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val beigeColors = ButtonDefaults.buttonColors(containerColor = Bg, contentColor = Fg)
    val actionColors = ButtonDefaults.buttonColors(containerColor = DarkOrange, contentColor = AccentFg)

    fun persistAndClose(forceSchedule: Boolean, onSuccess: () -> Unit = onDismiss) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) {
                    val trimmed = if (title == nodeName) nodeName else title.trim().ifBlank { nodeName }
                    val schedule = if (forceSchedule || scheduleExpanded) date to slot else null
                    val recurrenceChanged = existing == null || trimmed != nodeName ||
                        !isRecurrenceUnchanged(existing, existing.title, config)
                    val recurrence = if (recurrenceExpanded && config.isValid() && recurrenceChanged) {
                        val now = Instant.now().toString()
                        RecurrenceEntity(
                            id = existingId ?: uid("r_"),
                            title = trimmed,
                            nodeId = nodeId,
                            kind = config.kind.name,
                            intervalCount = clampIntervalCount(config.intervalCount),
                            intervalUnit = config.intervalUnit.storage,
                            weekdays = formatIntCsv(config.weekdays),
                            monthDays = formatIntCsv(config.monthDays),
                            months = formatIntCsv(config.months),
                            createdAt = existingCreated ?: now,
                            updatedAt = now,
                            lastReminderAnchorDate = existing?.lastReminderAnchorDate,
                            isPaused = existing?.isPaused ?: false
                        )
                    } else null
                    if (trimmed != nodeName || schedule != null || recurrence != null) {
                        onSave(trimmed, schedule, recurrence)
                    }
                }
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "保存失败"
                if (!sheetState.isVisible) sheetState.show()
            } finally {
                saving = false
            }
        }
    }

    val currentDismiss by rememberUpdatedState<() -> Unit> { persistAndClose(forceSchedule = false) }
    val dismissWithSave = remember { { currentDismiss() } }
    ModalBottomSheet(
        onDismissRequest = dismissWithSave,
        sheetState = sheetState
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("编辑", style = MaterialTheme.typography.titleLarge)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (saving) Text("正在保存…", color = Faint)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { if (!saving) title = it },
                label = { Text("标题") },
                singleLine = true,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            )

            val showingPanel = scheduleExpanded || recurrenceExpanded

            if (!showingPanel) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { scheduleExpanded = true; recurrenceExpanded = false },
                        colors = beigeColors,
                        modifier = Modifier.weight(1f)
                    ) { Text("排进日程") }
                    Button(
                        onClick = { recurrenceExpanded = true; scheduleExpanded = false },
                        enabled = recurrenceAllowed || existing != null,
                        colors = beigeColors,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (recurrenceAllowed || existing != null) "设置重复" else "设置重复（项目未在进行）") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { persistAndClose(false, onAddSibling) }, enabled = !saving, colors = beigeColors, modifier = Modifier.weight(1f)) {
                        Text("添加同级")
                    }
                    Button(onClick = { persistAndClose(false, onAddChild) }, enabled = !saving, colors = beigeColors, modifier = Modifier.weight(1f)) {
                        Text("添加子级")
                    }
                }
            }

            if (scheduleExpanded) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { scheduleExpanded = false },
                    colors = beigeColors,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("排进日程（点击收起）") }
                Text("选择日期", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    (-2..2).map { date.plusDays(it.toLong()) }.forEach { d ->
                        FilterChip(
                            selected = date == d,
                            onClick = { date = d },
                            label = { Text(dayLabelSelected(d)) }
                        )
                    }
                }
                Text("时段", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Slot.entries.asReversed().forEach { s ->
                        FilterChip(
                            selected = slot == s,
                            onClick = { slot = s },
                            label = { Text(s.label) }
                        )
                    }
                }
                Button(
                    onClick = { persistAndClose(forceSchedule = true) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    enabled = !saving
                ) { Text("确定") }
            }

            if (recurrenceExpanded) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { recurrenceExpanded = false },
                    colors = beigeColors,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("设置重复（点击收起）") }
                RecurrenceEditor(
                    config = config,
                    onChange = { config = it }
                )
                Text(config.summaryLabel(), color = Accent, modifier = Modifier.padding(top = 8.dp))
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        persistAndClose(false) {
                            onMarkComplete()
                            onDismiss()
                        }
                    },
                    colors = actionColors,
                    modifier = Modifier.weight(1f),
                    enabled = !saving
                ) { Text("标记完成") }
                Button(
                    onClick = onDismiss,
                    colors = actionColors,
                    modifier = Modifier.weight(1f),
                    enabled = !saving
                ) { Text("关闭且不保存") }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StandaloneRecurrenceSheet(
    initialTitle: String = "",
    existing: RecurrenceEntity? = null,
    onSave: suspend (title: String, config: RecurrenceConfig, existingId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: initialTitle) }
    var config by remember {
        mutableStateOf(existing?.toConfig() ?: RecurrenceConfig(RecurrenceKind.INTERVAL))
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun save() {
        val t = title.trim()
        if (t.isEmpty() || !config.isValid() || saving) {
            if (t.isEmpty()) onDismiss()
            return
        }
        if (existing != null && isRecurrenceUnchanged(existing, t, config)) {
            onDismiss()
            return
        }
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) { onSave(t, config, existing?.id) }
                onDismiss()
            } catch (e: Exception) {
                error = e.message ?: "保存失败"
            } finally {
                saving = false
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { save() }, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(20.dp)
        ) {
            Text(if (existing == null) "添加重复性活动" else "编辑重复", style = MaterialTheme.typography.titleLarge)
            error?.let { Text(it) }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                singleLine = true
            )
            RecurrenceEditor(config = config, onChange = { config = it })
            Text(config.summaryLabel(), color = Accent, modifier = Modifier.padding(top = 8.dp))
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), enabled = !saving) {
                Text("确定")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecurrenceEditor(config: RecurrenceConfig, onChange: (RecurrenceConfig) -> Unit) {
    val intervalBringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var intervalText by remember { mutableStateOf(config.intervalCount.toString()) }
    var intervalFocused by remember { mutableStateOf(false) }
    LaunchedEffect(config.intervalCount) {
        if (!intervalFocused) intervalText = config.intervalCount.toString()
    }
    fun commitIntervalText() {
        val n = intervalText.filter { it.isDigit() }.toIntOrNull() ?: 1
        val clamped = clampIntervalCount(n)
        intervalText = clamped.toString()
        if (clamped != config.intervalCount) {
            onChange(config.copy(intervalCount = clamped))
        }
    }
    Text("方式", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        FilterChip(
            selected = config.kind == RecurrenceKind.INTERVAL,
            onClick = { onChange(config.changeKind(RecurrenceKind.INTERVAL)) },
            label = { Text("间隔") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.WEEKLY,
            onClick = { onChange(config.changeKind(RecurrenceKind.WEEKLY)) },
            label = { Text("周") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.MONTHLY,
            onClick = { onChange(config.changeKind(RecurrenceKind.MONTHLY)) },
            label = { Text("月") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.YEARLY,
            onClick = { onChange(config.changeKind(RecurrenceKind.YEARLY)) },
            label = { Text("年") }
        )
    }
    when (config.kind) {
        RecurrenceKind.INTERVAL -> {
            Text("每", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { raw ->
                        // 输入过程不纠正；仅保留数字，失焦后再 clamp 到 1..99
                        intervalText = raw.filter { it.isDigit() }.take(2)
                        // 点「确定」不会让输入框失焦，所以有效数值需即时写回
                        val n = intervalText.toIntOrNull()
                        if (n != null && n >= 1 && n != config.intervalCount) {
                            onChange(config.copy(intervalCount = clampIntervalCount(n)))
                        }
                    },
                    modifier = Modifier
                        .width(88.dp)
                        .bringIntoViewRequester(intervalBringIntoView)
                        .onFocusChanged { state ->
                            val wasFocused = intervalFocused
                            intervalFocused = state.isFocused
                            if (state.isFocused) {
                                scope.launch { intervalBringIntoView.bringIntoView() }
                            } else if (wasFocused) {
                                commitIntervalText()
                            }
                        },
                    singleLine = true,
                    label = { Text("数值") }
                )
                IntervalUnit.entries.forEach { u ->
                    FilterChip(
                        selected = config.intervalUnit == u,
                        onClick = { onChange(config.copy(intervalUnit = u)) },
                        label = { Text(u.label) }
                    )
                }
            }
            Text(
                "安排或从提醒去掉后，按间隔再出现。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        RecurrenceKind.WEEKLY -> {
            Text(
                "到勾选的星期才提醒；至少保留一天。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(top = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                weekdayNames.forEach { (d, label) ->
                    FilterChip(
                        selected = d in config.weekdays,
                        onClick = {
                            val next = config.weekdays.toMutableSet()
                            if (d in next) {
                                if (next.size <= 1) return@FilterChip // 至少保留一项
                                next.remove(d)
                            } else next.add(d)
                            onChange(config.copy(weekdays = next))
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        RecurrenceKind.MONTHLY -> {
            Text(
                "到勾选的日期才提醒；至少保留一天。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(top = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                (1..31).forEach { d ->
                    FilterChip(
                        selected = d in config.monthDays,
                        onClick = {
                            val next = config.monthDays.toMutableSet()
                            if (d in next) {
                                if (next.size <= 1) return@FilterChip
                                next.remove(d)
                            } else next.add(d)
                            onChange(config.copy(monthDays = next))
                        },
                        label = { Text("$d") }
                    )
                }
            }
        }
        RecurrenceKind.YEARLY -> {
            Text(
                "到勾选的月份才提醒；至少保留一月。",
                style = MaterialTheme.typography.labelSmall,
                color = Faint,
                modifier = Modifier.padding(top = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                (1..12).forEach { m ->
                    FilterChip(
                        selected = m in config.months,
                        onClick = {
                            val next = config.months.toMutableSet()
                            if (m in next) {
                                if (next.size <= 1) return@FilterChip
                                next.remove(m)
                            } else next.add(m)
                            onChange(config.copy(months = next))
                        },
                        label = { Text("${m}月") }
                    )
                }
            }
        }
    }
}
