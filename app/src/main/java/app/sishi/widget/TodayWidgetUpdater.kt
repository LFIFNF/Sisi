package app.sishi.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import app.sishi.data.log.AppLog
import app.sishi.SishiApp
import app.sishi.domain.buildWidgetSnapshot
import app.sishi.domain.slotHighlight
import app.sishi.domain.logicalToday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/**
 * 写库后 / 时段边界闹钟 / 系统时间变化时刷新小部件。
 * 记录刷新原因与结果；协程取消照常抛出，其他异常记日志后静默（下次写库/闹钟再试）。
 */
object TodayWidgetUpdater {

    private const val TAG = "TodayWidgetUpdater"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    fun refresh(context: Context, reason: String = "数据变更") {
        scope.launch {
            refreshNow(context.applicationContext, reason)
        }
    }

    /** 广播触发的刷新持有 PendingResult，直到 RemoteViews 更新完成，避免接收器提前结束。 */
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
        refreshMutex.withLock {
            refreshLocked(context, reason, notifyFailure)
        }
    }

    private suspend fun refreshLocked(context: Context, reason: String, notifyFailure: Boolean) {
        try {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TodayWidgetReceiver::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) {
                AppLog.d(TAG, "刷新跳过 reason=$reason 无已放置部件")
                return
            }
            val app = context.applicationContext as SishiApp
            val startupError = app.startupError
            if (startupError != null) {
                widgetIds.forEach { manager.updateAppWidget(it, TodayWidgetRenderer.loadingError(context, it)) }
                AppLog.w(TAG, "部件显示启动错误 reason=$reason")
                return
            }

            val session = app.container.session
            val token = session.state.value
            session.access(token) {
                val dao = session.database(token.mode).sishiDao()
                val arrangements = dao.allArrangements()
                val settings = requireNotNull(dao.settings()) { "小部件数据设置尚未初始化" }
                val now = ZonedDateTime.now()
                val date = logicalToday(now, settings.nightBelongsToPrevious)
                val target = slotHighlight(now, settings.nightBelongsToPrevious, settings.advanceSlotHighlight)
                val snapshot = buildWidgetSnapshot(date, arrangements, now, target)
                TodayWidgetScheduler.scheduleNext(context)
                val fontScale = context.resources.configuration.fontScale
                val densityDpi = context.resources.displayMetrics.densityDpi
                widgetIds.forEach { widgetId ->
                    val options = manager.getAppWidgetOptions(widgetId)
                    val views = TodayWidgetRenderer.render(
                        context = context,
                        appWidgetId = widgetId,
                        snapshot = snapshot,
                        mode = token.mode,
                        epoch = token.epoch,
                        fontPercent = settings.widgetFontPercent,
                        baseSp = settings.widgetBaseSp,
                        fontScale = fontScale,
                        densityDpi = densityDpi,
                        options = options
                    )
                    manager.updateAppWidget(widgetId, views)
                }
                AppLog.d(TAG, "刷新成功 reason=$reason widgetCount=${widgetIds.size}")
            }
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
