package app.sishi.di

import android.content.Context
import app.sishi.data.db.SishiDatabase
import app.sishi.data.repo.SishiRepository
import app.sishi.data.session.DataSession
import app.sishi.data.backup.BackupService

/** 手动注入即可，不必上 Hilt。 */
class AppContainer(app: Context) {
    val session = DataSession(app.applicationContext)
    val repository: SishiRepository get() = session.repository()
    val backup by lazy { BackupService(session) }
}
