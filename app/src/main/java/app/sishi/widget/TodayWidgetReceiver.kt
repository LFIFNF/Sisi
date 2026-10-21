package app.sishi.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = TodayWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent) // 处理 APPWIDGET_UPDATE / onEnabled
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> TodayWidgetScheduler.scheduleNext(context)
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                TodayWidgetScheduler.scheduleNext(context)
                TodayWidgetUpdater.refresh(context, "系统时间/时区变化")
            }
        }
    }
}

class WidgetRefreshReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodayWidgetScheduler.ACTION_REFRESH) return
        TodayWidgetScheduler.scheduleNext(context)
        TodayWidgetUpdater.refresh(context, "时段边界闹钟")
    }
}
