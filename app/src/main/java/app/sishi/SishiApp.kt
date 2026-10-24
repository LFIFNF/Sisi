package app.sishi

import android.app.Application
import app.sishi.di.AppContainer

class SishiApp : Application() {
    var startupError: String? = null
        private set

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        app.sishi.data.log.AppLog.init(this)
        app.sishi.data.log.AppLog.i("App", "启动")
        try { container = AppContainer(this) }
        catch (e: Exception) {
            app.sishi.data.log.AppLog.e("App", "数据初始化失败", e)
            startupError = e.message ?: "数据初始化失败，原数据已保留"
        }
        // 无任何预留/种子数据：新安装即为空库，由用户自行录入
    }
}
