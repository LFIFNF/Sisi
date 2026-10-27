package app.sishi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import app.sishi.MainActivity
import app.sishi.R
import app.sishi.data.log.AppLog
import app.sishi.domain.TodayWidgetSnapshot
import app.sishi.domain.label

internal data class WidgetTextSizes(
    val headerDp: Float,
    val slotDp: Float,
    val titleDp: Float,
    val scoreDp: Float
)

internal fun widgetTextSizes(fontPercent: Int, baseSp: Int): WidgetTextSizes =
    WidgetTextSizes(
        headerDp = app.sishi.data.SettingsStore.fontSp(26, fontPercent, baseSp),
        slotDp = app.sishi.data.SettingsStore.fontSp(24, fontPercent, baseSp),
        titleDp = app.sishi.data.SettingsStore.fontSp(26, fontPercent, baseSp),
        scoreDp = app.sishi.data.SettingsStore.fontSp(24, fontPercent, baseSp)
    )

internal object TodayWidgetRenderer {

    fun render(
        context: Context,
        appWidgetId: Int,
        snapshot: TodayWidgetSnapshot,
        mode: String,
        epoch: String,
        fontPercent: Int,
        baseSp: Int,
        fontScale: Float,
        densityDpi: Int,
        options: Bundle
    ): RemoteViews {
        val sizes = widgetTextSizes(fontPercent, baseSp)
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        val openToday = openTodayPendingIntent(context, appWidgetId)

        views.setTextViewText(
            R.id.widget_date,
            (if (mode == "test") "测试数据 " else "") + snapshot.dateLabel
        )
        views.setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_DIP, sizes.headerDp)
        views.setTextViewTextSize(R.id.widget_add, TypedValue.COMPLEX_UNIT_DIP, sizes.slotDp)
        views.setOnClickPendingIntent(R.id.widget_date, openToday)
        views.setOnClickPendingIntent(R.id.widget_add, addPendingIntent(context, appWidgetId, epoch))
        views.setTextViewText(R.id.widget_tomorrow, "明天 ${snapshot.nextLabel}")

        views.removeAllViews(R.id.widget_today_slots)
        views.removeAllViews(R.id.widget_next_slots)
        snapshot.cells.forEachIndexed { index, cell ->
            if (cell.current) views.addView(R.id.widget_today_slots, spacer(context))
            views.addView(R.id.widget_today_slots, slot(context, cell, sizes, openToday))
            if (cell.current) views.addView(R.id.widget_today_slots, spacer(context))
            if (index < snapshot.cells.lastIndex) {
                views.addView(R.id.widget_today_slots, divider(context))
            }
        }

        if (snapshot.nextCells.isEmpty()) {
            views.setViewVisibility(R.id.widget_next_empty, android.view.View.VISIBLE)
            views.setTextViewTextSize(R.id.widget_next_empty, TypedValue.COMPLEX_UNIT_DIP, sizes.titleDp)
        } else {
            views.setViewVisibility(R.id.widget_next_empty, android.view.View.GONE)
            snapshot.nextCells.forEachIndexed { index, cell ->
                views.addView(R.id.widget_next_slots, slot(context, cell, sizes, openToday))
                if (index < snapshot.nextCells.lastIndex) {
                    views.addView(R.id.widget_next_slots, divider(context))
                }
            }
        }
        views.setTextViewTextSize(R.id.widget_tomorrow, TypedValue.COMPLEX_UNIT_DIP, sizes.slotDp)
        views.setContentDescription(R.id.widget_root, contentDescription(snapshot, mode))

        val optionsInfo = "min=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}x" +
            "${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)} " +
            "max=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)}x" +
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        AppLog.d(
            "TodayWidgetFont",
            "update id=$appWidgetId mode=$mode epoch=$epoch percent=$fontPercent baseSp=$baseSp " +
                "headerDp=${sizes.headerDp} slotDp=${sizes.slotDp} titleDp=${sizes.titleDp} scoreDp=${sizes.scoreDp} " +
                "fontScale=$fontScale densityDpi=$densityDpi options=$optionsInfo"
        )
        return views
    }

    fun loadingError(context: Context, appWidgetId: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_today_error).apply {
            setTextViewTextSize(R.id.widget_error_text, TypedValue.COMPLEX_UNIT_DIP, 16f)
            setOnClickPendingIntent(R.id.widget_error_text, openTodayPendingIntent(context, appWidgetId))
        }

    private fun slot(
        context: Context,
        cell: app.sishi.domain.SlotCell,
        sizes: WidgetTextSizes,
        openToday: PendingIntent
    ): RemoteViews {
        val isCurrent = cell.current
        val layout = if (isCurrent) R.layout.widget_today_slot_current else R.layout.widget_today_slot
        val slotView = RemoteViews(context.packageName, layout)
        val slotColor = if (isCurrent) R.color.widget_hl_fg else R.color.muted
        slotView.setTextViewText(R.id.widget_slot_label, cell.slot.label)
        slotView.setTextViewTextSize(R.id.widget_slot_label, TypedValue.COMPLEX_UNIT_DIP, sizes.slotDp)
        slotView.setTextColor(R.id.widget_slot_label, context.getColor(slotColor))
        slotView.setOnClickPendingIntent(R.id.widget_slot_root, openToday)

        val taskLayout = if (isCurrent) R.layout.widget_today_task_current else R.layout.widget_today_task
        cell.tasks.forEach { task ->
            val taskView = RemoteViews(context.packageName, taskLayout)
            val taskColor = context.getColor(slotColor)
            taskView.setTextViewText(R.id.widget_task_title, task.title)
            taskView.setTextViewTextSize(R.id.widget_task_title, TypedValue.COMPLEX_UNIT_DIP, sizes.titleDp)
            taskView.setTextColor(R.id.widget_task_title, taskColor)
            taskView.setOnClickPendingIntent(R.id.widget_task_title, openToday)
            if (task.score == null) {
                taskView.setViewVisibility(R.id.widget_task_score, android.view.View.GONE)
            } else {
                taskView.setViewVisibility(R.id.widget_task_score, android.view.View.VISIBLE)
                taskView.setTextViewText(R.id.widget_task_score, scoreText(task.score))
                taskView.setTextViewTextSize(R.id.widget_task_score, TypedValue.COMPLEX_UNIT_DIP, sizes.scoreDp)
                taskView.setTextColor(R.id.widget_task_score, taskColor)
                taskView.setOnClickPendingIntent(R.id.widget_task_score, openToday)
            }
            slotView.addView(R.id.widget_slot_tasks, taskView)
        }
        return slotView
    }

    private fun divider(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_today_divider)

    private fun spacer(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_today_spacer_6)

    private fun openTodayPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId * 2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun addPendingIntent(context: Context, appWidgetId: Int, epoch: String): PendingIntent {
        val intent = Intent(context, AddFromWidgetReceiver::class.java).apply {
            action = AddFromWidgetReceiver.ACTION_ADD
            putExtra(AddFromWidgetReceiver.EXTRA_SESSION_EPOCH, epoch)
        }
        return PendingIntent.getBroadcast(
            context,
            appWidgetId * 2 + 1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun contentDescription(snapshot: TodayWidgetSnapshot, mode: String): String = buildString {
        append("四时，")
        if (mode == "test") append("测试数据，")
        append("${snapshot.dateLabel}。")
        for (cell in snapshot.cells) {
            append(cell.slot.label)
            if (cell.tasks.isEmpty()) {
                append("无，")
            } else {
                for (task in cell.tasks) {
                    append(task.title)
                    if (task.done) append("（已完成）")
                    task.score?.let { append(if (it > 0) "+$it" else it.toString()) }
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
                for (task in cell.tasks) {
                    append(task.title)
                    if (task.done) append("（已完成）")
                    task.score?.let { append(if (it > 0) "+$it" else it.toString()) }
                    append("，")
                }
            }
        }
    }

    private fun scoreText(score: Int): String = if (score > 0) "+$score" else score.toString()
}
