package app.sishi.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.sishi.data.log.AppLog

/** Application 注册的动态接收器：熄屏和解锁时刷新桌面小部件。 */
class ScreenStateRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reason = refreshReason(intent.action) ?: return
        AppLog.i("ScreenState", "收到设备状态事件 reason=$reason")
        TodayWidgetUpdater.refreshFromBroadcast(context, reason, goAsync())
    }

    companion object {
        internal fun refreshReason(action: String?): String? = when (action) {
            Intent.ACTION_SCREEN_OFF -> "设备熄屏"
            Intent.ACTION_USER_PRESENT -> "用户解锁"
            else -> null
        }
    }
}
