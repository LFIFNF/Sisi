package app.sishi.data.log

import java.io.File

/** 日志级别，按严重程度升序。 */
enum class LogLevel(val tag: Char) {
    DEBUG('D'), INFO('I'), WARN('W'), ERROR('E');

    companion object {
        fun fromTag(c: Char): LogLevel? = entries.firstOrNull { it.tag == c }
    }
}

/**
 * 轮转文本日志：当前文件超过 [maxBytes] 后转为 .1 备份，只保留当前与一个备份。
 * 每行格式：`时间 级别/标签: 内容`，多行内容（堆栈）以制表符缩进行续接。
 */
class LogStore(private val dir: File, private val maxBytes: Long = 512 * 1024L) {
    private val current get() = File(dir, "sishi-log.txt")
    private val backup get() = File(dir, "sishi-log.1.txt")
    private val lock = Any()

    fun append(time: String, level: LogLevel, tag: String, message: String) {
        val body = message.replace("\r", "").lines().joinToString("\n\t")
        synchronized(lock) {
            runCatching {
                dir.mkdirs()
                if (current.length() >= maxBytes) {
                    backup.delete()
                    current.renameTo(backup)
                }
                current.appendText("$time ${level.tag}/$tag: $body\n", Charsets.UTF_8)
            }
        }
    }

    /** 读取全部日志条目，最新在前；[minLevel] 过滤低于该级别的条目。 */
    fun read(minLevel: LogLevel = LogLevel.DEBUG): List<String> = synchronized(lock) {
        val entries = ArrayList<String>()
        for (f in listOf(backup, current)) {
            if (!f.exists()) continue
            f.readLines(Charsets.UTF_8).forEach { line ->
                if (line.startsWith("\t") && entries.isNotEmpty()) entries[entries.lastIndex] += "\n" + line
                else entries.add(line)
            }
        }
        entries.filter { levelOf(it).ordinal >= minLevel.ordinal }.asReversed()
    }

    fun clear() {
        synchronized(lock) {
            current.delete()
            backup.delete()
        }
    }

    /** 完整正文（时间正序），用于导出。 */
    fun readAllText(): String = read().asReversed().joinToString("\n")

    private fun levelOf(entry: String): LogLevel {
        val slash = entry.indexOf('/')
        return if (slash > 0) LogLevel.fromTag(entry[slash - 1]) ?: LogLevel.DEBUG else LogLevel.DEBUG
    }
}
