package app.sishi.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.sishi.MainActivity
import app.sishi.SishiApp
import app.sishi.data.log.AppLog

class AddFromWidgetReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? SishiApp
        if (app == null) {
            AppLog.e("AddFromWidget", "无法获取应用容器")
            return
        }
        if (app.startupError != null) return
        val session = app.container.session
        val epoch = intent.getStringExtra(EXTRA_SESSION_EPOCH)
        if (epoch != session.state.value.epoch) {
            TodayWidgetUpdater.refresh(context, "旧小部件请求已失效")
            return
        }
        val activityIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_WIDGET_ADD, true)
            putExtra(EXTRA_SESSION_EPOCH, epoch)
        }
        context.startActivity(activityIntent)
    }

    companion object {
        const val ACTION_ADD = "app.sishi.action.ADD_FROM_WIDGET"
        const val EXTRA_SESSION_EPOCH = "session_epoch"
    }
}
