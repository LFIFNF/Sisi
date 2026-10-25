// ColorProvider(resId) 是 Glance 官方向 App 提供的标准用法（官方示例即 ColorProvider(R.color.xx)），
// 库端误标 RestrictedApi；本文件按官方文档使用并抑制该 lint。
@file:SuppressLint("RestrictedApi")

package app.sishi.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.sishi.MainActivity
import app.sishi.data.SettingsStore
import app.sishi.SishiApp
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.combine
import androidx.glance.action.actionParametersOf
import androidx.glance.action.ActionParameters
import app.sishi.domain.SlotCell
import app.sishi.domain.TodayWidgetSnapshot
import app.sishi.domain.WidgetTask
import app.sishi.domain.buildWidgetSnapshot
import app.sishi.domain.label
import app.sishi.domain.logicalToday
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.ModeSettings
import java.time.ZonedDateTime

/**
 * 桌面小部件：只读逻辑今日四个时段的安排，列表模式，**每个时段显示全部任务**。
 * 结构（自上而下）：顶栏（日期 + 「+」添加任务）→ 早/午/晚/夜 四段，
 * 每段一行时段名（当前时段 accent 高亮 + 左侧竖条），下面逐条列出该时段全部任务
 * （已完成灰字，未完成黑字；有分数则行尾显示）。
 * 布局紧凑但任务增多时高度会增加，建议把部件拉大（桌面长按调整尺寸）。
 *
 * 数据订阅（Glance 官方推荐）：组合内 collectAsState 观察 Room Flow 与字号设置，
 * 数据变化即时重绘，不依赖 updateAll 重开会话。
 */

/** 时段名固定宽与任务间距：首条任务与后续任务共用同一水平基准。 */
private val SlotLabelWidth = 24.dp
private val SlotTaskGap = 4.dp
private val HighlightGroupGap = 6.dp

private data class TodayWidgetData(
    val arrangements: List<ArrangementEntity>,
    val settings: ModeSettings
)

class TodayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if ((context.applicationContext as SishiApp).startupError != null) {
            provideContent { Text("无法打开数据，请进入应用查看") }
            return
        }
        val session = (context.applicationContext as SishiApp).container.session
        val initialToken = session.state.value
        val initialDao = session.database(initialToken.mode).sishiDao()
        val initialData = TodayWidgetData(
            arrangements = initialDao.allArrangements(),
            settings = requireNotNull(initialDao.settings()) {
                "小部件数据集设置尚未初始化"
            }
        )
        val fontScale = context.resources.configuration.fontScale
        val optionsInfo = runCatching {
            val appWidgetId = androidx.glance.appwidget.GlanceAppWidgetManager(context).getAppWidgetId(id)
            val o = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
            "id=$appWidgetId min=${o.getInt("appWidgetMinWidth")}x${o.getInt("appWidgetMinHeight")} " +
                "max=${o.getInt("appWidgetMaxWidth")}x${o.getInt("appWidgetMaxHeight")}"
        }.getOrDefault("unknown")
        provideContent {
            val token by session.state.collectAsState()
            key(token.epoch) {
                val snapshots = remember(token) {
                    val dao = session.database(token.mode).sishiDao()
                    combine(dao.observeArrangements(), dao.observeSettings()) { arrangements, settings ->
                        settings?.let { TodayWidgetData(arrangements, it) }
                    }
                }
                val data by snapshots.collectAsState(
                    initial = initialData.takeIf { token.epoch == initialToken.epoch }
                )
                val loaded = data
                if (loaded == null) {
                    Text("正在加载数据…")
                } else {
                    val arrangements = loaded.arrangements
                    val fontLevel = loaded.settings.widgetFontPercent
                    val baseSp = loaded.settings.widgetBaseSp
                    val nightPrev = loaded.settings.nightBelongsToPrevious
                    val now = ZonedDateTime.now()
                    val today = logicalToday(now, nightPrev)
                    val snapshot = buildWidgetSnapshot(
                        date = today,
                        arrangements = arrangements,
                        now = now
                    )
                    TodayWidgetContent(snapshot, fontLevel, baseSp, token, fontScale, optionsInfo)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TodayWidgetContent(
    snapshot: TodayWidgetSnapshot,
    fontLevel: Int,
    baseSp: Int,
    token: app.sishi.data.session.Session,
    fontScale: Float,
    optionsInfo: String
) {
    val widgetSize = androidx.glance.LocalSize.current
    val densityDpi = androidx.glance.LocalContext.current.resources.displayMetrics.densityDpi
    val headerSp = SettingsStore.fontSp(28, fontLevel, baseSp)
    val slotSp = SettingsStore.fontSp(24, fontLevel, baseSp)
    val titleSp = SettingsStore.fontSp(26, fontLevel, baseSp)
    val scoreSp = SettingsStore.fontSp(24, fontLevel, baseSp)

    // 排查「桌面字体偶发突然变大」：记录每次绘制使用的字号参数，出现时对照 logcat tag=TodayWidgetFont
    app.sishi.data.log.AppLog.d(
        "TodayWidgetFont",
        "draw mode=${token.mode} epoch=${token.epoch} percent=$fontLevel baseSp=$baseSp " +
            "systemFontScale=$fontScale titleSp=$titleSp headerSp=$headerSp slotSp=$slotSp " +
            "size=${widgetSize.width.value.toInt()}x${widgetSize.height.value.toInt()}dp " +
            "densityDpi=$densityDpi options=$optionsInfo"
    )
    if (titleSp > 40f || fontScale > 1.3f) {
        app.sishi.data.log.AppLog.w(
            "TodayWidgetFont",
            "字号异常偏大 titleSp=$titleSp percent=$fontLevel baseSp=$baseSp systemFontScale=$fontScale"
        )
    }

    val bg = ImageProvider(app.sishi.R.drawable.widget_bg)
    val root = GlanceModifier
        .fillMaxSize()
        .background(bg)
        .padding(6.dp)
        .semantics {
            contentDescription = buildString {
                append("四时，${snapshot.dateLabel}。")
                for (cell in snapshot.cells) {
                    append(cell.slot.label)
                    if (cell.tasks.isEmpty()) {
                        append("无，")
                    } else {
                        for (t in cell.tasks) {
                            append(t.title)
                            if (t.done) append("（已完成）")
                            t.score?.let {
                                append(if (it > 0) "+$it" else it.toString())
                            }
                            append("，")
                        }
                    }
                }
                append("明天${snapshot.nextLabel}：")
                if (snapshot.nextCells.isEmpty()) {
                    append("暂无安排。")
                } else {
                    for (cell in snapshot.nextCells) {
                        append(cell.slot.label)
                        for (t in cell.tasks) {
                            append(t.title)
                            if (t.done) append("（已完成）")
                            t.score?.let {
                                append(if (it > 0) "+$it" else it.toString())
                            }
                            append("，")
                        }
                    }
                }
            }
        }

    Column(modifier = root, verticalAlignment = Alignment.Vertical.Top) {
        // 顶栏：日期（左） + 「+」添加任务（右）
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = (if (token.mode == "test") "测试数据 " else "") + snapshot.dateLabel,
                style = TextStyle(
                    fontSize = headerSp.sp,
                    fontWeight = FontWeight.Medium,
                    color = ColorProvider(app.sishi.R.color.fg)
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openToday())
            )
            Text(
                text = "+",
                style = TextStyle(
                    fontSize = headerSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColorProvider(app.sishi.R.color.accent)
                ),
                modifier = GlanceModifier
                    .padding(start = 6.dp)
                    .clickable(
                        actionRunCallback(AddFromWidgetCallback::class.java, actionParametersOf(ActionParameters.Key<String>("epoch") to token.epoch))
                    )
            )
        }

        divider()

        // 早 / 午 / 晚 / 夜 四段：时段行 + 该时段全部任务
        snapshot.cells.forEachIndexed { index, cell ->
            // 每段含间距和分隔线仅占外层一项，外层最多 7 项，低于 Glance 的 10 项上限。
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                if (cell.current) Spacer(modifier = GlanceModifier.height(HighlightGroupGap))
                SlotBlock(cell, slotSp, titleSp, scoreSp)
                if (cell.current) Spacer(modifier = GlanceModifier.height(HighlightGroupGap))
                if (index < snapshot.cells.lastIndex) divider()
            }
        }

        // 次日预览始终显示；无任务时显示「暂无安排」，标题带日期避免与今日混淆。
        // 注意：Glance 普通 Column 最多 10 个直接子元素，超出的会被截断。
        // 明日预览（含预览前的分隔线）整体包进独立 Column，保证外层不超限。
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            divider()
            // 与今日任务之间留一整行空白隔开（两倍间距）
            Spacer(modifier = GlanceModifier.height(16.dp))
            Text(
                text = "明天 ${snapshot.nextLabel}",
                style = TextStyle(
                    fontSize = slotSp.sp,
                    fontWeight = FontWeight.Medium,
                    color = ColorProvider(app.sishi.R.color.muted)
                ),
                modifier = GlanceModifier.padding(vertical = 2.dp)
            )
            if (snapshot.nextCells.isEmpty()) {
                Text(
                    text = "暂无安排",
                    style = TextStyle(
                        fontSize = titleSp.sp,
                        color = ColorProvider(app.sishi.R.color.muted)
                    )
                )
            }
            snapshot.nextCells.forEachIndexed { index, cell ->
                SlotBlock(
                    cell = cell,
                    slotSp = slotSp,
                    titleSp = titleSp,
                    scoreSp = scoreSp
                )
                if (index < snapshot.nextCells.lastIndex) {
                    divider()
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun SlotBlock(
    cell: SlotCell,
    slotSp: Float,
    titleSp: Float,
    scoreSp: Float
) {
    // 标签宽度按 dp 固定换算，不再乘系统字体缩放（避免 sp/dp 混用）
    val slotLabelWidth = slotSp.dp
        .coerceAtLeast(SlotLabelWidth)
    // 当前时段：整块铺「深灰底」背景（圆角），高度由右侧内容自然决定
    // （一行任务=一行高，多条任务=覆盖全部；非当前时段不设背景，不占额外空间）
    val bar = if (cell.current) {
        GlanceModifier.background(ImageProvider(app.sishi.R.drawable.widget_slot_highlight))
    } else {
        GlanceModifier
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(openToday())
            .then(bar), // 高亮背景作用在最外层 Row
        verticalAlignment = Alignment.Vertical.Top
    ) {
        // 内容统一内边距放内部
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp)
        ) {
            // 首行：时段名（固定宽居中）+ 第一条任务同排（无任务则只有时段名）
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                androidx.glance.layout.Box(
                    modifier = GlanceModifier.width(slotLabelWidth),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = cell.slot.label,
                        style = TextStyle(
                            fontSize = slotSp.sp,
                            fontWeight = if (cell.current) FontWeight.Bold else FontWeight.Normal,
                            color = ColorProvider(
                                // 当前时段：浅黄加粗（背景深灰）；其他（含明日预览）一律灰色
                                if (cell.current) app.sishi.R.color.widget_hl_fg else app.sishi.R.color.muted
                            )
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(SlotTaskGap))
                cell.tasks.firstOrNull()?.let { first ->
                    TaskLine(
                        task = first,
                        current = cell.current,
                        titleSp = titleSp,
                        scoreSp = scoreSp
                    )
                }
            }
            // 其余任务行：与首行任务同一起点往下排
            cell.tasks.drop(1).forEach { t ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Spacer(modifier = GlanceModifier.width(slotLabelWidth + SlotTaskGap))
                    TaskLine(
                        task = t,
                        current = cell.current,
                        titleSp = titleSp,
                        scoreSp = scoreSp
                    )
                }
            }
        }
    }
}

/**
 * 任务行：样式随所属时段传递。
 * 当前时段：文字与分数一律浅黄加粗（背景深灰）；其他时段（含明日预览）：一律灰色。
 * 当前时段整体作为一个高亮视觉组，组内任务行不单独叠加额外间距。
 */
@androidx.compose.runtime.Composable
private fun RowScope.TaskLine(
    task: WidgetTask,
    current: Boolean,
    titleSp: Float,
    scoreSp: Float
) {
    val fgColor = if (current) app.sishi.R.color.widget_hl_fg else app.sishi.R.color.muted
    Text(
        text = task.title,
        style = TextStyle(
            fontSize = titleSp.sp,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            color = ColorProvider(fgColor)
        ),
        maxLines = 1,
        modifier = GlanceModifier.defaultWeight()
    )
    if (task.score != null) {
        Spacer(modifier = GlanceModifier.width(4.dp))
        Text(
            text = scoreText(task.score),
            style = TextStyle(
                fontSize = scoreSp.sp,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                color = ColorProvider(fgColor)
            ),
            // 右侧留 6dp，避免贴到当前时段深灰背景的右边缘
            modifier = GlanceModifier.padding(end = 6.dp)
        )
    }
}

@androidx.compose.runtime.Composable
private fun divider() {
    Spacer(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ColorProvider(app.sishi.R.color.line))
    )
}

/**
 * 点行 / 日期 → 打开 App 落到今日 Tab（selectedDate = 逻辑今日）。
 * 说明：Glance 1.1 内建 actionStartActivity 无法携带 intent extra / 深链 data，
 * 故按文档 8.3「做不到至少落到今日」降级处理；slot 滚动能力保留在 AppShell 深链通道。
 */
private fun openToday(): androidx.glance.action.Action =
    actionStartActivity<MainActivity>()

private fun scoreText(score: Int): String =
    if (score > 0) "+$score" else score.toString()
