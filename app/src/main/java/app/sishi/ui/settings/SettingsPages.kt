package app.sishi.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.sishi.data.SettingsStore
import app.sishi.data.db.ModeSettings
import app.sishi.ui.theme.Bg
import kotlin.math.roundToInt

internal enum class SettingsPage(val title: String) {
    Settings("设置"), Backup("备份"), Developer("开发者选项")
}

@Composable
internal fun SettingsPageScreen(
    page: SettingsPage,
    settings: ModeSettings,
    developerEnabled: Boolean,
    onDeveloperEnabled: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    var titleClicks by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(containerColor = Bg) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                }
                val titleModifier = if (page == SettingsPage.Settings && !developerEnabled) {
                    Modifier.clickable {
                        titleClicks++
                        if (titleClicks >= 5) onDeveloperEnabled(true)
                    }
                } else Modifier
                Text(page.title, titleModifier.padding(4.dp), style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider()
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (page) {
                    SettingsPage.Settings -> GeneralSettings(settings)
                    SettingsPage.Backup -> DataControls()
                    SettingsPage.Developer -> DeveloperSettings(settings.widgetBaseSp, onBack) {
                        onDeveloperEnabled(false)
                        onBack()
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralSettings(settings: ModeSettings) {
    val context = LocalContext.current
    SettingsGroup("日期与时段") {
        SettingSwitch("时段提前一小时高亮", settings.advanceSlotHighlight, "适用于今日页和桌面小部件。") {
            SettingsStore.setAdvanceSlotHighlight(context, it)
        }
        SettingSwitch("夜时段归属前一天", settings.nightBelongsToPrevious, "开启后，凌晨 0:00–5:59 归前一天。") {
            SettingsStore.setNightBelongsToPrevious(context, it)
        }
    }
    SettingsGroup("桌面小部件") {
        val levels = SettingsStore.fontPercentages
        Text("小部件字体大小 · ${settings.widgetFontPercent}%")
        Slider(
            value = levels.indexOf(settings.widgetFontPercent).coerceAtLeast(0).toFloat(),
            onValueChange = { value ->
                val level = levels[value.roundToInt().coerceIn(levels.indices)]
                if (level != settings.widgetFontPercent) SettingsStore.setWidgetFontLevel(context, level)
            },
            valueRange = 0f..levels.lastIndex.toFloat(),
            steps = levels.size - 2
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            levels.forEach { Text("$it%", style = MaterialTheme.typography.labelSmall) }
        }
    }
    SettingsGroup("积分") {
        SettingSwitch("记录评分模式", settings.recordScoringEnabled) {
            SettingsStore.setRecordScoring(context, it)
        }
        SettingSwitch("单时段分数限制", settings.singleSlotScoreLimitEnabled,
            "新时段首次评分时启用最高分计分；已评分时段沿用原规则。") {
            SettingsStore.setSlotScoreLimit(context, it)
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content)
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = checked, onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun DeveloperSettings(widgetBaseSp: Int, onBack: () -> Unit, onCloseEntry: () -> Unit) {
    val context = LocalContext.current
    var input by rememberSaveable(widgetBaseSp) { mutableStateOf(widgetBaseSp.toString()) }
    val base = input.toIntOrNull()?.takeIf { it in 8..60 }
    SettingsGroup("桌面小部件") {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("小部件 100% 基准字号（sp）") },
            supportingText = { Text("请输入 8–60 的整数") },
            isError = base == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Row {
            TextButton(onClick = { SettingsStore.setWidgetBaseSp(context, SettingsStore.DEFAULT_BASE_SP) }) {
                Text("恢复默认")
            }
            TextButton(enabled = base != null, onClick = {
                base?.let { SettingsStore.setWidgetBaseSp(context, it) }
                onBack()
            }) { Text("保存字号") }
        }
    }
    SettingsGroup("日志") { LogControls() }
    SettingsGroup("数据与测试") { DataControls(developer = true) }
    TextButton(onClick = onCloseEntry) { Text("关闭开发者入口") }
}
