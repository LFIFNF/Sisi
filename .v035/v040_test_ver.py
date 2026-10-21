from pathlib import Path

# Test
test_p = Path(r"E:\sisi\app\src\test\java\app\sishi\domain\V040RecurrenceTest.kt")
test_p.parent.mkdir(parents=True, exist_ok=True)
test_p.write_text('''package app.sishi.domain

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
''', encoding="utf-8")

# version
g = Path(r"E:\sisi\app\build.gradle.kts")
gt = g.read_text(encoding="utf-8")
gt = gt.replace("versionCode = 55", "versionCode = 56").replace('versionName = "0.3.10"', 'versionName = "0.4.0"')
g.write_text(gt, encoding="utf-8")
print("version", "0.4.0" in gt, "56" in gt)

# Check schemas folder
schemas = list(Path(r"E:\sisi\app\schemas").rglob("*") if Path(r"E:\sisi\app\schemas").exists() else [])
print("schemas", [str(p.relative_to(r"E:\sisi")) for p in schemas][:20] if schemas else "none or missing")
# alternate location
for cand in [r"E:\sisi\app\schemas", r"E:\sisi\schemas"]:
    p = Path(cand)
    if p.exists():
        print(cand, list(p.rglob("*.json"))[-5:])
