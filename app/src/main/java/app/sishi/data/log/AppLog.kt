package app.sishi.data.log

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 应用内日志：同时写 logcat 与私有目录文件，供开发者入口查看/导出。
 * 约定：日志只记录类型、数量、日期、错误信息，不记录任务标题、备注等用户内容。
 */
object AppLog {
    @Volatile private var store: LogStore? = null
    private val timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun init(context: Context) {
        if (store != null) return
        store = LogStore(File(context.applicationContext.filesDir, "logs"))
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { e("Crash", "未捕获异常 thread=${thread.name}", error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun d(tag: String, msg: String) = write(LogLevel.DEBUG, tag, msg, null)
    fun i(tag: String, msg: String) = write(LogLevel.INFO, tag, msg, null)
    fun w(tag: String, msg: String) = write(LogLevel.WARN, tag, msg, null)
    fun e(tag: String, msg: String, t: Throwable? = null) = write(LogLevel.ERROR, tag, msg, t)

    private fun write(level: LogLevel, tag: String, msg: String, t: Throwable?) {
        when (level) {
            LogLevel.DEBUG -> Log.d(tag, msg)
            LogLevel.INFO -> Log.i(tag, msg)
            LogLevel.WARN -> Log.w(tag, msg)
            LogLevel.ERROR -> Log.e(tag, msg, t)
        }
        val text = if (t == null) msg else msg + "\n" + Log.getStackTraceString(t).trimEnd()
        store?.append(LocalDateTime.now().format(timeFormat), level, tag, text)
    }

    fun read(minLevel: LogLevel = LogLevel.DEBUG): List<String> = store?.read(minLevel).orEmpty()

    fun clear() { store?.clear() }

    /** 生成带版本和设备信息的导出文件，返回分享用的 Intent。 */
    fun buildShareIntent(context: Context): Intent? {
        val s = store ?: return null
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val header = buildString {
            appendLine("四时日志")
            appendLine("版本: ${info?.versionName} (${info?.let { PackageInfoCompat.getLongVersionCode(it) }})")
            appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("导出时间: ${LocalDateTime.now().format(timeFormat)}")
            appendLine()
        }
        val dir = File(context.cacheDir, "log-export").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val name = "sishi-log-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.txt"
        val file = File(dir, name)
        file.writeText(header + s.readAllText().ifBlank { "（暂无日志）" } + "\n", Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
