package app.sishi.widget

import android.content.BroadcastReceiver
import android.content.Context
import app.sishi.data.log.AppLog
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 写库后 / 时段边界闹钟 / 系统时间变化时刷新小部件。
 * 记录刷新原因与结果；协程取消照常抛出，其他异常记日志后静默（下次写库/闹钟再试）。
 * updateAll 是挂起函数：放在 IO 协程里异步执行，不阻塞主线程。
 */
object TodayWidgetUpdater {

    private const val TAG = "TodayWidgetUpdater"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refresh(context: Context, reason: String = "数据变更") {
        scope.launch {
            refreshNow(context.applicationContext, reason)
        }
    }

    /** 广播触发的刷新持有 PendingResult，直到 Glance 更新完成，避免接收器提前结束。 */
    fun refreshFromBroadcast(
        context: Context,
        reason: String,
        pendingResult: BroadcastReceiver.PendingResult
    ) {
        scope.launch {
            try {
                refreshNow(context.applicationContext, reason, notifyFailure = false)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun refreshNow(context: Context, reason: String, notifyFailure: Boolean = true) {
        try {
            TodayWidget().updateAll(context)
            AppLog.d(TAG, "刷新成功 reason=$reason")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "刷新失败 reason=$reason", e)
            if (notifyFailure) {
                (context as? app.sishi.SishiApp)?.let { app ->
                    if (app.startupError == null) app.container.session.error.value = "数据已保存，小部件刷新失败。请重新打开应用重试。"
                }
            }
        }
    }
}
