package app.sishi.data.backup

import android.net.Uri
import android.provider.DocumentsContract
import app.sishi.data.session.*
import app.sishi.widget.TodayWidgetUpdater
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONArray

class BackupService(private val session: DataSession) {
    private val context = session.context
    private val prefs = session.device
    private val resolver = context.contentResolver
    fun safetyFiles(mode: String): List<File> = File(context.noBackupFilesDir, "safety-backups/$mode").listFiles()
        ?.filter { it.extension == "sishi-backup" && (it.name.contains("before_restore") || it.name.contains("before_mode_switch")) }
        ?.sortedByDescending { it.lastModified() } ?: emptyList()
    private suspend fun make(token: Session, kind: String): File {
        val snapshot = session.snapshot(token)
        val dir = File(context.noBackupFilesDir, "safety-backups/${token.mode}").apply { mkdirs() }
        val temp = File.createTempFile("backup-", ".pending", dir)
        try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            BackupCodec.encode(temp, snapshot, token.mode, kind, info.versionName ?: "", androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info))
            BackupCodec.decode(temp)
            val target = File(dir, "sishi-${token.mode}-$kind-${System.currentTimeMillis()}-${UUID.randomUUID()}.sishi-backup")
            java.io.RandomAccessFile(temp, "rw").use { it.fd.sync() }
            require(temp.renameTo(target)) { "备份文件提交失败" }
            return target
        } finally { temp.delete() }
    }
    suspend fun safety(token: Session, kind: String): File = session.access(token) { make(token, kind) }
    suspend fun export(token: Session, uri: Uri, existing: File? = null) = session.exclusive(token) {
        if (existing != null) require(BackupCodec.decode(existing).manifest.getString("mode") == token.mode) { "备份模式不匹配" }
        val file = existing ?: make(token, "manual")
        try { copyVerified(file, uri) } finally { if (existing == null) file.delete() }
    }
    private fun copyVerified(file: File, uri: Uri) {
        resolver.openOutputStream(uri, "wt")?.use { output -> file.inputStream().use { it.copyTo(output) } } ?: error("无法写入备份位置")
        val check = File.createTempFile("verify-", ".zip", context.cacheDir)
        try {
            resolver.openInputStream(uri)?.use { input -> check.writeBytes(BackupCodec.readLimited(input, BackupCodec.MAX_FILE)) } ?: error("无法校验备份文件")
            require(BackupCodec.hash(check.readBytes()) == BackupCodec.hash(file.readBytes())) { "写入后校验失败" }
            BackupCodec.decode(check)
        } finally { check.delete() }
    }
    suspend fun stage(uri: Uri): File = withContext(Dispatchers.IO) {
        val file = File.createTempFile("restore-", ".zip", context.cacheDir)
        try {
            resolver.openInputStream(uri)?.use { file.writeBytes(BackupCodec.readLimited(it, BackupCodec.MAX_FILE)) } ?: error("无法读取文件")
            BackupCodec.decode(file); file
        } catch (e: Exception) { file.delete(); throw e }
    }
    suspend fun restore(token: Session, file: File, fingerprint: String) = session.exclusive(token) {
        require(BackupCodec.hash(file.readBytes()) == fingerprint) { "备份内容已改变" }
        val backup = BackupCodec.decode(file)
        require(backup.manifest.getString("mode") == token.mode) { "备份模式不匹配，请先切换数据模式" }
        make(token, "before_restore")
        session.replace(token, backup.data)
        TodayWidgetUpdater.refresh(context, "恢复数据")
        AutoBackup.schedule(context)
    }
    suspend fun switch(token: Session) {
        try { session.switch(token) { make(token, "before_mode_switch") } }
        finally { TodayWidgetUpdater.refresh(context, "切换数据模式"); AutoBackup.schedule(context) }
    }
    fun status(mode: String): String = buildString {
        val last = prefs.getLong("auto-time-$mode", 0)
        append(if (last == 0L) "尚无自动备份" else "最近成功：${Instant.ofEpochMilli(last)}")
        prefs.getString("auto-dir-$mode", null)?.let { append("\n位置：$it") }
        prefs.getString("auto-error-$mode", null)?.let { append("\n$it") }
    }
    suspend fun automatic(expectedMode: String? = null): Boolean {
        val token = session.state.value
        if (expectedMode != null && expectedMode != token.mode) return true
        var done = true
        session.access(token) {
            val snapshot = session.snapshot(token)
            if (!snapshot.settings.autoBackupEnabled) return@access
            val mode = token.mode
            cleanup(mode)
            val last = prefs.getLong("auto-time-$mode", 0)
            if (System.currentTimeMillis() < last) prefs.edit().putString("auto-error-$mode", "系统时间早于最近备份，请检查时间或手动备份").commit()
            if (!app.sishi.domain.automaticBackupDue(true, snapshot.revision, prefs.getLong("auto-revision-$mode", 0), last, System.currentTimeMillis())) return@access
            if (prefs.getString("auto-dir-$mode", null) == null) {
                prefs.edit().putString("auto-error-$mode", "请选择自动备份目录").commit()
                return@access
            }
            try {
                val tree = prefs.getString("auto-dir-$mode", null)?.let(Uri::parse) ?: error("请选择自动备份目录")
                val parent = modeDirectory(tree, mode)
                val file = make(token, "auto")
                try {
                    val uri = DocumentsContract.createDocument(resolver, parent, "application/zip", file.name) ?: error("无法创建备份文件")
                    try { copyVerified(file, uri) } catch (e: Exception) { runCatching { DocumentsContract.deleteDocument(resolver, uri) }; throw e }
                    val index = JSONArray(prefs.getString("auto-files-$mode", "[]"))
                    index.put(uri.toString())
                    // Register the successful file before attempting retention cleanup.
                    check(prefs.edit().putLong("auto-time-$mode", System.currentTimeMillis()).putLong("auto-revision-$mode", snapshot.revision)
                        .putString("auto-files-$mode", index.toString()).remove("auto-error-$mode").commit())
                    cleanup(mode)
                } finally { file.delete() }
            } catch (e: CancellationException) { throw e }
            catch (e: SecurityException) { prefs.edit().putString("auto-error-$mode", "备份目录授权已失效，请重新选择目录").commit() }
            catch (e: Exception) { prefs.edit().putString("auto-error-$mode", e.message ?: "自动备份失败").commit(); done = false }
        }
        return done
    }
    private fun cleanup(mode: String) {
        val index = JSONArray(prefs.getString("auto-files-$mode", "[]"))
        if (index.length() <= 30) return
        val keep = mutableListOf<String>()
        for (i in 0 until index.length()) {
            val uri = index.getString(i)
            if (i < index.length()-30 && runCatching { DocumentsContract.deleteDocument(resolver, Uri.parse(uri)) }.getOrDefault(false)) continue
            keep.add(uri)
        }
        prefs.edit().putString("auto-files-$mode", JSONArray(keep).toString())
            .putString("auto-error-$mode", if (keep.size > 30) "备份成功；旧文件清理待重试" else null).commit()
    }
    private fun modeDirectory(tree: Uri, mode: String): Uri {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        resolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) if (cursor.getString(1) == "sishi-$mode" && cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                return DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
            }
        }
        return DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, "sishi-$mode") ?: error("无法创建模式备份目录")
    }
}
