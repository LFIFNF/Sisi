package app.sishi.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatesTest {

    private fun z(hour: Int, day: Int = 15): ZonedDateTime =
        ZonedDateTime.of(2026, 9, day, hour, 0, 0, 0, ZoneId.systemDefault())

    @Test
    fun `logicalToday 0到5点仍是昨天`() {
        assertEquals(LocalDate.of(2026, 9, 14), logicalToday(z(0), true))
        assertEquals(LocalDate.of(2026, 9, 14), logicalToday(z(5), true))
        assertEquals(LocalDate.of(2026, 9, 15), logicalToday(z(5)))
    }

    @Test
    fun `logicalToday 6点起是今天`() {
        assertEquals(LocalDate.of(2026, 9, 15), logicalToday(z(6)))
        assertEquals(LocalDate.of(2026, 9, 15), logicalToday(z(23)))
    }

    @Test
    fun `夜 0到5点属于昨晚的夜`() {
        // 0–5 点 currentSlot = Night，且逻辑日是昨天
        assertEquals(Slot.Night, currentSlot(z(0)))
        assertEquals(Slot.Night, currentSlot(z(5)))
        assertEquals(LocalDate.of(2026, 9, 14), logicalToday(z(1), true))
    }

    @Test fun advanceHighlightUsesTargetDateAndLeavesActualSlotIntact() {
        val date = z(0).toLocalDate()
        assertEquals(date to Slot.Morning, slotHighlight(z(11).minusMinutes(1), false, true))
        assertEquals(date to Slot.Afternoon, slotHighlight(z(11), false, true))
        assertEquals(date to Slot.Evening, slotHighlight(z(17), false, true))
        assertEquals(date.plusDays(1) to Slot.Night, slotHighlight(z(23), false, true))
        assertEquals(date to Slot.Night, slotHighlight(z(23), true, true))
        assertEquals(date to Slot.Morning, slotHighlight(z(5), true, true))
        assertEquals(date.minusDays(1) to Slot.Night, slotHighlight(z(5), true, false))
        assertEquals(Slot.Night, currentSlot(z(5)))
    }

    @Test
    fun `currentSlot 各时段`() {
        assertEquals(Slot.Morning, currentSlot(z(6)))
        assertEquals(Slot.Morning, currentSlot(z(11)))
        assertEquals(Slot.Afternoon, currentSlot(z(12)))
        assertEquals(Slot.Afternoon, currentSlot(z(17)))
        assertEquals(Slot.Evening, currentSlot(z(18)))
        assertEquals(Slot.Evening, currentSlot(z(23)))
    }

    @Test
    fun `weekWindow 7天居中`() {
        val selected = LocalDate.of(2026, 9, 15)
        val w = weekWindow(selected)
        assertEquals(7, w.size)
        assertEquals(LocalDate.of(2026, 9, 12), w.first())
        assertEquals(LocalDate.of(2026, 9, 18), w.last())
        assertEquals(selected, w[3])
    }

    @Test
    fun `monthTarget 新月含今日则落到今日`() {
        val today = LocalDate.of(2026, 9, 18)
        val selected = LocalDate.of(2026, 9, 5)
        assertEquals(today, monthTarget(selected, 0, today))
    }

    @Test
    fun `monthTarget 新月不含今日则落到1号`() {
        val today = LocalDate.of(2026, 9, 18)
        val selected = LocalDate.of(2026, 9, 5)
        assertEquals(LocalDate.of(2026, 10, 1), monthTarget(selected, 1, today))
        assertEquals(LocalDate.of(2026, 8, 1), monthTarget(selected, -1, today))
    }

    @Test
    fun `monthTarget 跨年`() {
        val today = LocalDate.of(2026, 9, 18)
        val dec = LocalDate.of(2026, 12, 10)
        assertEquals(LocalDate.of(2027, 1, 1), monthTarget(dec, 1, today))
        val jan = LocalDate.of(2026, 1, 10)
        assertEquals(LocalDate.of(2025, 12, 1), monthTarget(jan, -1, today))
    }

    @Test
    fun `isPast isFuture 字符串比较`() {
        val today = LocalDate.of(2026, 9, 18)
        assertTrue(isPast("2026-09-17", today))
        assertFalse(isPast("2026-09-18", today))
        assertTrue(isFuture("2026-09-19", today))
        assertFalse(isFuture("2026-09-18", today))
    }

    @Test
    fun `格式化`() {
        val d = LocalDate.of(2026, 9, 18)
        assertEquals("2026-09-18", toIsoDate(d))
        assertEquals("9月", monthTitle(d))
        assertEquals("9.18", shortDate(d))
        assertEquals("18日", dayLabelSelected(d))
        assertEquals("18", dayLabelPlain(d))
    }
}
