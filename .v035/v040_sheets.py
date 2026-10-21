from pathlib import Path

sheet = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet")

(sheet / "NodeEditSheet.kt").write_text(r'''package app.sishi.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.sishi.data.db.RecurrenceEntity
import app.sishi.domain.*
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Faint
import java.time.LocalDate
import java.time.Instant
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 项目「编辑」：排进日程（默认可折叠）、添加同级／子级、设置重复。
 * 排进日程：确定或关闭窗口均保存（若曾展开或点过确定意图）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NodeEditSheet(
    nodeName: String,
    defaultDate: LocalDate,
    existing: RecurrenceEntity?,
    onSchedule: suspend (title: String, date: LocalDate, slot: Slot) -> Unit,
    onAddSibling: () -> Unit,
    onAddChild: () -> Unit,
    onSaveRecurrence: suspend (RecurrenceEntity) -> Unit,
    onClearRecurrence: suspend () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(nodeName) }
    var date by remember { mutableStateOf(defaultDate) }
    var slot by remember { mutableStateOf(currentSlot()) }
    var scheduleExpanded by remember { mutableStateOf(false) }
    var scheduleTouched by remember { mutableStateOf(false) }
    var recurrenceExpanded by remember { mutableStateOf(existing != null) }
    var config by remember {
        mutableStateOf(existing?.toConfig() ?: RecurrenceConfig(RecurrenceKind.INTERVAL))
    }
    var recurrenceEnabled by remember { mutableStateOf(existing != null) }
    var recurrenceTouched by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val existingId = existing?.id
    val existingCreated = existing?.createdAt

    fun persistAndClose(forceSchedule: Boolean) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) {
                    val trimmed = title.trim().ifBlank { nodeName }
                    if (forceSchedule || scheduleTouched || scheduleExpanded) {
                        onSchedule(trimmed, date, slot)
                    }
                    if (recurrenceTouched || recurrenceExpanded) {
                        if (recurrenceEnabled && config.isValid()) {
                            val now = Instant.now().toString()
                            onSaveRecurrence(
                                RecurrenceEntity(
                                    id = existingId ?: uid("r_"),
                                    title = trimmed,
                                    nodeId = null, // caller fills nodeId
                                    kind = config.kind.name,
                                    intervalCount = clampIntervalCount(config.intervalCount),
                                    intervalUnit = config.intervalUnit.storage,
                                    weekdays = formatIntCsv(config.weekdays),
                                    monthDays = formatIntCsv(config.monthDays),
                                    months = formatIntCsv(config.months),
                                    createdAt = existingCreated ?: now,
                                    updatedAt = now
                                )
                            )
                        } else if (existingId != null && !recurrenceEnabled) {
                            onClearRecurrence()
                        }
                    }
                }
                onDismiss()
            } catch (e: Exception) {
                error = e.message ?: "保存失败"
            } finally {
                saving = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { persistAndClose(forceSchedule = scheduleTouched || scheduleExpanded) }) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("编辑", style = MaterialTheme.typography.titleLarge)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (saving) Text("正在保存…", color = Faint)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        scheduleExpanded = !scheduleExpanded
                        if (scheduleExpanded) scheduleTouched = true
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (scheduleExpanded) Icons.Outlined.KeyboardArrowDown
                    else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Faint
                )
                Text("排进日程", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
            }
            if (scheduleExpanded) {
                Text("选择日期", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    (-2..2).map { date.plusDays(it.toLong()) }.forEach { d ->
                        FilterChip(
                            selected = date == d,
                            onClick = { date = d; scheduleTouched = true },
                            label = { Text(dayLabelSelected(d)) }
                        )
                    }
                }
                Text("时段", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Slot.entries.asReversed().forEach { s ->
                        FilterChip(
                            selected = slot == s,
                            onClick = { slot = s; scheduleTouched = true },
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

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onAddSibling, modifier = Modifier.weight(1f)) { Text("添加同级") }
                OutlinedButton(onClick = onAddChild, modifier = Modifier.weight(1f)) { Text("添加子级") }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { recurrenceExpanded = !recurrenceExpanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (recurrenceExpanded) Icons.Outlined.KeyboardArrowDown
                    else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Faint
                )
                Text("设置重复", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
            }
            if (recurrenceExpanded) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Switch(
                        checked = recurrenceEnabled,
                        onCheckedChange = {
                            recurrenceEnabled = it
                            recurrenceTouched = true
                        }
                    )
                    Text(if (recurrenceEnabled) "已开启重复" else "未设置重复", modifier = Modifier.padding(start = 8.dp))
                }
                if (recurrenceEnabled) {
                    RecurrenceEditor(
                        config = config,
                        onChange = { config = it; recurrenceTouched = true }
                    )
                    Text(config.summaryLabel(), color = Accent, modifier = Modifier.padding(top = 8.dp))
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { persistAndClose(forceSchedule = false) },
                colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving
            ) { Text("关闭") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecurrenceEditor(config: RecurrenceConfig, onChange: (RecurrenceConfig) -> Unit) {
    Text("方式", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        FilterChip(
            selected = config.kind == RecurrenceKind.INTERVAL,
            onClick = { onChange(config.copy(kind = RecurrenceKind.INTERVAL)) },
            label = { Text("间隔") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.WEEKLY,
            onClick = { onChange(config.copy(kind = RecurrenceKind.WEEKLY)) },
            label = { Text("周") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.MONTHLY,
            onClick = { onChange(config.copy(kind = RecurrenceKind.MONTHLY)) },
            label = { Text("月") }
        )
        FilterChip(
            selected = config.kind == RecurrenceKind.YEARLY,
            onClick = { onChange(config.copy(kind = RecurrenceKind.YEARLY)) },
            label = { Text("年") }
        )
    }
    when (config.kind) {
        RecurrenceKind.INTERVAL -> {
            Text("每", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.intervalCount.toString(),
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        val n = digits.toIntOrNull() ?: 1
                        onChange(config.copy(intervalCount = clampIntervalCount(n)))
                    },
                    modifier = Modifier.width(88.dp),
                    singleLine = true,
                    label = { Text("次数") }
                )
                IntervalUnit.entries.forEach { u ->
                    FilterChip(
                        selected = config.intervalUnit == u,
                        onClick = { onChange(config.copy(intervalUnit = u)) },
                        label = { Text(u.label) }
                    )
                }
            }
        }
        RecurrenceKind.WEEKLY -> {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                weekdayNames.forEach { (d, label) ->
                    FilterChip(
                        selected = d in config.weekdays,
                        onClick = {
                            val next = config.weekdays.toMutableSet()
                            if (d in next) next.remove(d) else next.add(d)
                            onChange(config.copy(weekdays = next))
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        RecurrenceKind.MONTHLY -> {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                (1..31).forEach { d ->
                    FilterChip(
                        selected = d in config.monthDays,
                        onClick = {
                            val next = config.monthDays.toMutableSet()
                            if (d in next) next.remove(d) else next.add(d)
                            onChange(config.copy(monthDays = next))
                        },
                        label = { Text("$d") }
                    )
                }
            }
        }
        RecurrenceKind.YEARLY -> {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                (1..12).forEach { m ->
                    FilterChip(
                        selected = m in config.months,
                        onClick = {
                            val next = config.months.toMutableSet()
                            if (m in next) next.remove(m) else next.add(m)
                            onChange(config.copy(months = next))
                        },
                        label = { Text("${m}月") }
                    )
                }
            }
        }
    }
}

@Composable
fun StandaloneRecurrenceSheet(
    initialTitle: String = "",
    onSave: suspend (title: String, config: RecurrenceConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var config by remember { mutableStateOf(RecurrenceConfig(RecurrenceKind.INTERVAL)) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun save() {
        val t = title.trim()
        if (t.isEmpty() || !config.isValid() || saving) {
            if (t.isEmpty()) onDismiss()
            return
        }
        saving = true
        scope.launch {
            try {
                withContext(NonCancellable) { onSave(t, config) }
                onDismiss()
            } catch (e: Exception) {
                error = e.message ?: "保存失败"
            } finally {
                saving = false
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { save() }) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("添加重复性活动", style = MaterialTheme.typography.titleLarge)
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
''', encoding="utf-8")
print("NodeEditSheet written", (sheet / "NodeEditSheet.kt").stat().st_size)
