package app.sishi.ui.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.sishi.domain.Slot
import app.sishi.domain.dayLabelSelected
import app.sishi.domain.currentSlot
import app.sishi.domain.label
import app.sishi.ui.theme.DarkOrange
import java.time.LocalDate

/**
 * 排进日程（项目页点按节点）：选日期 + 时段，标题 = 节点名，nodeId = 该节点，分数空。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleSheet(
    nodeName: String,
    defaultDate: LocalDate,
    onSchedule: (title: String, date: LocalDate, slot: Slot) -> Unit,
    onComplete: () -> Unit,
    onDismiss: (title: String) -> Unit
) {
    var date by remember { mutableStateOf(defaultDate) }
    var slot by remember { mutableStateOf(currentSlot()) }
    var title by remember { mutableStateOf(nodeName) }

    ModalBottomSheet(onDismissRequest = { onDismiss(title.trim()) }) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = "排进日程",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            Text(
                text = "选择日期",
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 16.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                // 5 个可选日期（选中日居中，±2），避免 6+ 个屏幕装不下
                (-2..2).map { date.plusDays(it.toLong()) }.forEach { d ->
                    FilterChip(
                        selected = date == d,
                        onClick = { date = d },
                        label = { Text(dayLabelSelected(d)) }
                    )
                }
            }
            Text(
                text = "时段",
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 16.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                // 与历史按日期一致：夜 → 晚 → 午 → 早
                Slot.entries.asReversed().forEach { s ->
                    FilterChip(
                        selected = slot == s,
                        onClick = { slot = s },
                        label = { Text(s.label) }
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
            ) {
                Button(
                    onClick = onComplete,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("标记完成")
                }
                Button(
                    onClick = { onSchedule(title.trim(), date, slot) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("排进 $date")
                }
            }
        }
    }
}
