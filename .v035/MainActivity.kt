package app.sishi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.launch
import app.sishi.data.backup.AutoBackup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.sishi.data.SettingsStore
import app.sishi.domain.Slot
import app.sishi.domain.logicalToday
import app.sishi.ui.shell.AppShell
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.theme.SishiTheme
import app.sishi.widget.TodayWidgetScheduler
import app.sishi.widget.TodayWidgetUpdater
import java.time.LocalDate

/** Retain the session-scoped models across Activity recreation, clear only on epoch change or final exit. */
class SessionOwnerViewModel : androidx.lifecycle.ViewModel() {
    private var epoch: String? = null
    private var owner: ViewModelStoreOwner? = null
    fun get(value: String): ViewModelStoreOwner {
        if (epoch != value) {
            owner?.viewModelStore?.clear()
            owner = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
            epoch = value
        }
        return owner!!
    }
    override fun onCleared() { owner?.viewModelStore?.clear() }
}

class MainActivity : ComponentActivity() {
    private val sessionOwners by viewModels<SessionOwnerViewModel>()

    companion object {
        /** 小部件「+」点击传来的请求：打开 App 后自动弹出添加安排。 */
        const val EXTRA_WIDGET_ADD = "widget_add"
    }

    private var activeShellVm: AppShellViewModel? = null

    private val timeTickReceiver = object : BroadcastReceiver() {
        private var lastRefreshIso: String? = null

        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_TIME_TICK) return
            // 节流：TIME_TICK 每分钟一次，只在逻辑日变化时刷新
            val iso = logicalToday(nightBelongsToPrevious = SettingsStore.nightBelongsToPrevious(context)).toString()
            if (lastRefreshIso != iso) {
                lastRefreshIso = iso
                TodayWidgetScheduler.scheduleNext(context)
                TodayWidgetUpdater.refresh(context, "逻辑日切换")
            }
        }
    }

    private val foregroundObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_START) {
            val container = (application as SishiApp).container
            AutoBackup.schedule(this)
            container.session.scope.launch { container.backup.automatic() }
            // App 回到前台：防 06:00 闹钟被杀，补刷一次
            TodayWidgetScheduler.scheduleNext(this)
            TodayWidgetUpdater.refresh(this, "回到前台")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as SishiApp).startupError?.let { message ->
            setContent { SishiTheme { Text("无法打开数据，原文件已保留。\n$message") } }
            return
        }
        enableEdgeToEdge()
        setContent {
            val container = (application as SishiApp).container
            val session by container.session.state.collectAsState()
            val busy by container.session.busy.collectAsState()
            val failure by container.session.error.collectAsState()
            val owner = remember(session.epoch) { sessionOwners.get(session.epoch) }
            val shellVm = remember(owner) { ViewModelProvider(owner, viewModelFactory { initializer {
                AppShellViewModel(container.repository, container.session.settings.value.nightBelongsToPrevious)
            } })[AppShellViewModel::class.java] }
            SideEffect { activeShellVm = shellVm }
            LaunchedEffect(session.epoch) { handleDeepLink(intent); handleWidgetAdd(intent) }
            SishiTheme {
                key(session.epoch) { CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    Column {
                        if (session.mode == "test") Text("测试数据模式", color = MaterialTheme.colorScheme.error)
                        AppShell(container, shellVm)
                    }
                }
                }
                if (busy) AlertDialog(onDismissRequest = {}, title = { Text("正在处理数据") },
                    text = { LinearProgressIndicator() }, confirmButton = {})
                failure?.let { message -> AlertDialog(onDismissRequest = { container.session.error.value = null },
                    title = { Text("操作失败") }, text = { Text(message) },
                    confirmButton = { TextButton(onClick = { container.session.error.value = null }) { Text("关闭") } }) }
            }
        }
        TodayWidgetScheduler.scheduleNext(this)
        registerTimeTick()
        ProcessLifecycleOwner.get().lifecycle.addObserver(foregroundObserver)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // singleTask：小部件深链再次打开时走这里
        handleDeepLink(intent)
        handleWidgetAdd(intent)
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(foregroundObserver)
        runCatching { unregisterReceiver(timeTickReceiver) }
        super.onDestroy()
    }

    /** sishi://today?date=YYYY-MM-DD&slot=morning|afternoon|evening|night */
    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "sishi" || data.host != "today") return
        val date = data.getQueryParameter("date")
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: logicalToday(
                java.time.ZonedDateTime.now(),
                SettingsStore.nightBelongsToPrevious(this)
            )
        val slot = data.getQueryParameter("slot")?.let { Slot.fromStorage(it) }
        activeShellVm?.onDeepLink(date, slot)
    }

    /** 小部件「+」：请求今日 Tab 弹出添加安排。 */
    private fun handleWidgetAdd(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_WIDGET_ADD, false) == true && activeShellVm != null) {
            val token = (application as SishiApp).container.session.state.value
            if (intent.getStringExtra("session_epoch") != token.epoch) {
                intent.removeExtra(EXTRA_WIDGET_ADD)
                TodayWidgetUpdater.refresh(this, "旧小部件请求已失效")
                return
            }
            intent.removeExtra(EXTRA_WIDGET_ADD)
            activeShellVm?.requestAdd()
        }
    }

    private fun registerTimeTick() {
        ContextCompat.registerReceiver(
            this,
            timeTickReceiver,
            IntentFilter(Intent.ACTION_TIME_TICK),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}
