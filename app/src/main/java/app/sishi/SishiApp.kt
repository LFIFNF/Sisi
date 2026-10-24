package app.sishi

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import app.sishi.di.AppContainer
import app.sishi.widget.ScreenStateRefreshReceiver

class SishiApp : Application() {
    var startupError: String? = null
        private set

    lateinit var container: AppContainer
        private set
    private val screenStateReceiver = ScreenStateRefreshReceiver()

    override fun onCreate() {
        super.onCreate()
        app.sishi.data.log.AppLog.init(this)
        app.sishi.data.log.AppLog.i("App", "启动")
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        try { container = AppContainer(this) }
        catch (e: Exception) {
            app.sishi.data.log.AppLog.e("App", "数据初始化失败", e)
            startupError = e.message ?: "数据初始化失败，原数据已保留"
        }
        // 无任何预留/种子数据：新安装即为空库，由用户自行录入
    }
}
