package app.sishi.ui.points

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sishi.di.AppContainer
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.sheet.ActionMenuSheet
import app.sishi.ui.sheet.MenuAction
import app.sishi.ui.sheet.SpendSheet
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.Faint
import app.sishi.ui.theme.Fg
import app.sishi.ui.theme.Muted
import app.sishi.ui.theme.Paper
import app.sishi.ui.theme.Spend
import app.sishi.ui.theme.TabularNumbers
import java.time.LocalDate

@Composable
fun PointsScreen(container: AppContainer, shellVm: AppShellViewModel) {
    val vm: PointsViewModel = viewModel { PointsViewModel(container.repository, shellVm) }
    val state by vm.state.collectAsState()
    val haptic = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "积分",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.showAddSpend() }) {
                Icon(Icons.Outlined.Add, contentDescription = "记一笔支出", tint = Accent)
            }
        }

        // 现有积分 = balance，不能为负（花的时候拦）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "现有积分",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = state.balance.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = if (state.balance >= 0) Accent else Spend
                )
            )
        }

        // 月账：每月一行 +得分 -支出；日行：短日期 + 当日得分；其下每条支出 备注 -金额
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(state.months.size) { index ->
                val month = state.months[index]
                val expanded = month.yearMonth in vm.expandedMonths
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Paper, RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { vm.toggleMonth(month.yearMonth) },
                                onLongClick = { vm.toggleMonth(month.yearMonth) }
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${month.yearMonth.substringAfter('-')}月",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "+${month.gain}  -${month.loss}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = TabularNumbers.fontFeatureSettings
                            )
                        )
                    }

                    if (expanded) {
                        month.days.forEach { day ->
                            Column(modifier = Modifier.padding(start = 12.dp, top = 8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = shortLabel(day.date),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Muted
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (day.gain != 0) {
                                        Text(
                                            text = if (day.gain > 0) "+${day.gain}" else day.gain.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFeatureSettings = TabularNumbers.fontFeatureSettings,
                                                color = if (day.gain > 0) Accent else Spend
                                            )
                                        )
                                    }
                                }
                                day.spends.forEach { spend ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { vm.showEditSpend(spend) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    vm.openMenu(spend)
                                                }
                                            )
                                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = spend.note,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Fg,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "-${spend.amount}",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFeatureSettings = TabularNumbers.fontFeatureSettings,
                                                color = Spend
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            if (state.months.isEmpty()) {
                item {
                    Text(
                        text = "还没有账目",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Faint,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
    }

    // 支出 Sheet
    when (val s = vm.spendSheet) {
        PointsViewModel.SpendSheetState.Hidden -> Unit
        PointsViewModel.SpendSheetState.Add -> SpendSheet(
            initial = null,
            error = vm.spendError,
            onSave = { amount, note -> vm.saveSpend(amount, note) },
            onDismiss = { vm.dismissSpendSheet() }
        )
        is PointsViewModel.SpendSheetState.Edit -> SpendSheet(
            initial = s.spend,
            error = vm.spendError,
            onSave = { amount, note -> vm.saveSpend(amount, note) },
            onDelete = { vm.deleteSpendFromEdit(s.spend) },
            onDismiss = { vm.dismissSpendSheet() }
        )
    }

    // 长按支出 → 删除
    vm.menuTarget?.let { target ->
        ActionMenuSheet(
            actions = listOf(
                MenuAction("删除这笔支出", danger = true) { vm.deleteSpend(target.id) }
            ),
            onDismiss = { vm.dismissMenu() }
        )
    }
}

private fun shortLabel(iso: String): String {
    val d = LocalDate.parse(iso)
    return "${d.monthValue}.${d.dayOfMonth}"
}
