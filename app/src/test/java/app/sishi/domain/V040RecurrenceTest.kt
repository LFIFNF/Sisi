package app.sishi.domain

import org.junit.Assert.*
import org.junit.Test

class V040RecurrenceTest {
    @Test
    fun `interval summary and clamp`() {
        val c = RecurrenceConfig(RecurrenceKind.INTERVAL, intervalCount = 3, intervalUnit = IntervalUnit.WEEK)
        assertTrue(c.isValid())
        assertEquals("每3周", c.summaryLabel())
        assertEquals(99, clampIntervalCount(200))
        assertEquals(1, clampIntervalCount(0))
    }

    @Test
    fun `weekly requires weekday`() {
        assertFalse(RecurrenceConfig(RecurrenceKind.WEEKLY).isValid())
        val c = RecurrenceConfig(RecurrenceKind.WEEKLY, weekdays = setOf(1, 7))
        assertTrue(c.isValid())
        assertTrue(c.summaryLabel().contains("周一"))
        assertTrue(c.summaryLabel().contains("周日"))
    }

    @Test
    fun `monthly and yearly`() {
        val m = RecurrenceConfig(RecurrenceKind.MONTHLY, monthDays = setOf(1, 15))
        assertEquals("每月1日、15日", m.summaryLabel())
        val y = RecurrenceConfig(RecurrenceKind.YEARLY, months = setOf(1, 12))
        assertEquals("每年1月、12月", y.summaryLabel())
    }

    @Test
    fun `csv roundtrip`() {
        assertEquals(setOf(1, 3, 5), parseIntCsv("5,1,3"))
        assertEquals("1,3,5", formatIntCsv(setOf(5, 1, 3)))
    }
}
