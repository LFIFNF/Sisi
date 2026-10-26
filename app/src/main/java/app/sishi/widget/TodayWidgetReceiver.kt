package app.sishi.widget

import android.content.Context
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider

class TodayWidgetReceiver : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> TodayWidgetScheduler.scheduleNext(context)
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                TodayWidgetScheduler.scheduleNext(context)
                TodayWidgetUpdater.refreshFromBroadcast(context, "系统时间/时区变化", goAsync())
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isNotEmpty()) {
            TodayWidgetUpdater.refreshFromBroadcast(context, "系统请求更新", goAsync())
        }
    }
}

class WidgetRefreshReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodayWidgetScheduler.ACTION_REFRESH) return
        TodayWidgetScheduler.scheduleNext(context)
        TodayWidgetUpdater.refreshFromBroadcast(context, "时段边界闹钟", goAsync())
    }
}
