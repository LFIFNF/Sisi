package app.sishi.ui.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.sishi.data.db.SpendEntity
import app.sishi.ui.theme.DarkOrange
import app.sishi.ui.theme.Spend

/** 添加 / 编辑支出：金额整数 ≥ 1，备注必填。关闭即保存（内容无效则不保存、直接关闭）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendSheet(
    initial: SpendEntity?,
    error: String?,
    onSave: (amount: Int, note: String) -> Unit,
    onDelete: (() -> Unit)? = null, // 编辑态显示「删除」
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = {
            // 关闭即保存：金额有效（≥1）且备注非空才保存，否则直接关闭
            val n = amount.toIntOrNull()
            if (n != null && n >= 1 && note.isNotBlank()) {
                onSave(n, note.trim())
            }
            onDismiss()
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                text = if (initial == null) "记一笔支出" else "编辑支出",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { c -> c.isDigit() } },
                label = { Text("金额（≥ 1）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（必填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Spend, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(16.dp))
            // 「关闭且不保存」（暗橙）+ 编辑态「删除」（暗红），并排
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("关闭且不保存")
                }
                if (initial != null) {
                    Button(
                        onClick = { onDelete?.invoke() },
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
