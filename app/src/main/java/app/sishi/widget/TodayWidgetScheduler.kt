package app.sishi.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/**
 * 小部件刷新闹钟：在**下一个时段边界**触发（0:00 / 6:00 / 12:00 / 18:00）。
 * 0:00、6:00 覆盖逻辑日切换（逻辑日 06:00 切），四个边界都覆盖「当前时段」高亮切换，
 * 保证早/午/晚/夜高亮不会停留在旧时段。
 * 用 AlarmManager.setExactAndAllowWhileIdle 对准下一边界；开机、时区/时间改变后重新排。
 */
object TodayWidgetScheduler {

    const val ACTION_REFRESH = "app.sishi.action.REFRESH_WIDGET"

    private val BOUNDARY_HOURS = intArrayOf(0, 6, 12, 18)

    fun scheduleNext(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = ZonedDateTime.now()
        val app = context.applicationContext as? app.sishi.SishiApp
        val advance = app != null && app.startupError == null && app.container.session.settings.value.advanceSlotHighlight
        val hours = if (advance) BOUNDARY_HOURS + intArrayOf(5, 11, 17, 23) else BOUNDARY_HOURS
        val triggerAt = hours
            .map { hour ->
                val day = if (now.hour < hour) now.toLocalDate() else now.toLocalDate().plusDays(1)
                day.atTime(hour, 0).atZone(now.zone).toInstant().toEpochMilli()
            }
            .min()

        val pi = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, WidgetRefreshReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        try {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: SecurityException) {
            // 部分 ROM 拒绝精确闹钟：退化为 setAndAllowWhileIdle
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
}
