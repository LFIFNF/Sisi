package app.sishi.widget

import android.content.Context
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import app.sishi.MainActivity

/**
 * 小部件顶栏「+」：打开 App 并请求弹出「添加安排」（今日）。
 * Glance 内建 actionStartActivity 无法携带 intent extra，改用 ActionCallback 直接 startActivity 传参。
 */
class AddFromWidgetCallback : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if ((context.applicationContext as app.sishi.SishiApp).startupError != null) return
        val session = (context.applicationContext as app.sishi.SishiApp).container.session
        val epoch = parameters[ActionParameters.Key<String>("epoch")]
        if (epoch != session.state.value.epoch) {
            TodayWidgetUpdater.refresh(context, "旧小部件请求已失效")
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_WIDGET_ADD, true)
            putExtra("session_epoch", epoch)
        }
        context.startActivity(intent)
    }
}
