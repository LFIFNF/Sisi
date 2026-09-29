package app.sishi.data.backup

import android.content.Context
import androidx.work.*
import app.sishi.SishiApp
import java.util.concurrent.TimeUnit

object AutoBackup {
    fun schedule(context: Context) {
        if ((context.applicationContext as SishiApp).startupError != null) return
        val session = (context.applicationContext as SishiApp).container.session
        val manager = WorkManager.getInstance(context)
        val mode = session.state.value.mode
        manager.cancelUniqueWork("sishi-auto-backup-${if (mode == "test") "normal" else "test"}")
        if (!session.settings.value.autoBackupEnabled) {
            manager.cancelUniqueWork("sishi-auto-backup-$mode"); return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setInputData(workDataOf("mode" to mode)).build()
        manager.enqueueUniquePeriodicWork("sishi-auto-backup-$mode", ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

class AutoBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if ((applicationContext as SishiApp).startupError != null) return Result.failure()
        val container = (applicationContext as SishiApp).container
        if (inputData.getString("mode") != container.session.state.value.mode) return Result.success()
        return if (container.backup.automatic(inputData.getString("mode"))) Result.success() else if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
