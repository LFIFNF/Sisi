package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.NodeEntity
import app.sishi.data.session.DataSnapshot
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class V036RulesTest {
    private val today = LocalDate.of(2026, 9, 29)
    private fun node(id: String = "n") =
        NodeEntity(id, null, "主题", 0, null, "2026-01-01T00:00:00", 0)
    private fun a(id: String, date: String = "2026-09-29", slot: String = "morning", nodeId: String? = "n") =
        ArrangementEntity(id, date, slot, "阅读", nodeId, null, null, "2026-01-01T10:00:00", record = "正文$id")
    private fun snapshot(vararg rows: ArrangementEntity) = DataSnapshot(
        nodes = listOf(node()), arrangements = rows.toList(), spends = emptyList(), names = emptyList(),
        settings = ModeSettings(), revision = 1
    )

    @Test
    fun `project view same day slots are night to morning`() {
        val rows = arrayOf(
            a("m", slot = "morning"),
            a("n", slot = "night"),
            a("e", slot = "evening"),
            a("a", slot = "afternoon"),
        )
        val leaves = projectHistory(snapshot(*rows), today).projects.single().children
            .filter { it.arrangement != null }
        assertEquals(listOf("n", "e", "a", "m"), leaves.map { it.arrangement!!.id })
    }

    @Test
    fun `display month switches to new month only when day1 fully left`() {
        val sep = YearMonth.of(2026, 9)
        assertEquals(sep, nextDisplayMonth(sep, LocalDate.of(2026, 10, 2), fullyLeft = true))
        assertEquals(
            YearMonth.of(2026, 10),
            nextDisplayMonth(sep, LocalDate.of(2026, 10, 1), fullyLeft = true)
        )
        assertEquals(sep, nextDisplayMonth(sep, LocalDate.of(2026, 10, 1), fullyLeft = false))
    }

    @Test
    fun `display month reverts only after day1 leaves left edge`() {
        val oct = YearMonth.of(2026, 10)
        // 仍停在 10 月 1 日（未完全离开左边）→ 保持 10 月
        assertEquals(oct, nextDisplayMonth(oct, LocalDate.of(2026, 10, 1), fullyLeft = false))
        assertEquals(oct, nextDisplayMonth(oct, LocalDate.of(2026, 10, 1), fullyLeft = true))
        // 左缘已到 9 月 30 → 1 号完全在右边 → 切回 9 月
        assertEquals(
            YearMonth.of(2026, 9),
            nextDisplayMonth(oct, LocalDate.of(2026, 9, 30), fullyLeft = true)
        )
    }
}
