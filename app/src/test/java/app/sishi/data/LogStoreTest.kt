package app.sishi.data

import app.sishi.data.log.LogLevel
import app.sishi.data.log.LogStore
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogStoreTest {
    private fun store(max: Long = 512 * 1024L) =
        LogStore(Files.createTempDirectory("sishi-log").toFile(), max)

    @Test
    fun readsNewestFirstAndFiltersByLevel() {
        val s = store()
        s.append("t1", LogLevel.DEBUG, "A", "draw")
        s.append("t2", LogLevel.WARN, "B", "warn")
        s.append("t3", LogLevel.ERROR, "C", "line1\nline2")
        assertEquals(listOf("t3 E/C: line1\n\tline2", "t2 W/B: warn", "t1 D/A: draw"), s.read())
        assertEquals(2, s.read(LogLevel.WARN).size)
    }

    @Test
    fun rotatesAndKeepsOnlyLatestTwoFiles() {
        val s = store(max = 200)
        repeat(60) { s.append("t$it", LogLevel.INFO, "T", "x".repeat(40)) }
        val all = s.read()
        assertTrue(all.size < 60)
        assertTrue(all.first().startsWith("t59 "))
    }

    @Test
    fun clearEmptiesLog() {
        val s = store()
        s.append("t", LogLevel.INFO, "T", "m")
        s.clear()
        assertTrue(s.read().isEmpty())
    }
}
