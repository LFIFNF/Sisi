from pathlib import Path

# Update V036RulesTest for new nextDisplayMonth signature
p = Path(r"E:\sisi\app\src\test\java\app\sishi\domain\V036RulesTest.kt")
t = p.read_text(encoding="utf-8-sig")
t = t.replace(
'''    @Test
    fun `display month switches to new month only when day1 fully left`() {
        val sep = YearMonth.of(2026, 9)
        assertEquals(sep, nextDisplayMonth(sep, LocalDate.of(2026, 10, 2), true, towardFuture = true, towardPast = false))
        assertEquals(
            YearMonth.of(2026, 10),
            nextDisplayMonth(sep, LocalDate.of(2026, 10, 1), true, towardFuture = true, towardPast = false)
        )
        assertEquals(sep, nextDisplayMonth(sep, LocalDate.of(2026, 10, 1), false, towardFuture = true, towardPast = false))
    }

    @Test
    fun `display month reverts only after day1 leaves left edge`() {
        val oct = YearMonth.of(2026, 10)
        assertEquals(oct, nextDisplayMonth(oct, LocalDate.of(2026, 10, 1), false, towardFuture = false, towardPast = true))
        assertEquals(
            YearMonth.of(2026, 9),
            nextDisplayMonth(oct, LocalDate.of(2026, 9, 30), true, towardFuture = false, towardPast = true)
        )
    }
''',
'''    @Test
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
'''
)
p.write_text(t, encoding="utf-8")
print("V036 tests updated")

# Version bump
p = Path(r"E:\sisi\app\build.gradle.kts")
t = p.read_text(encoding="utf-8")
t = t.replace("versionCode = 51", "versionCode = 52")
t = t.replace('versionName = "0.3.6"', 'versionName = "0.3.7"')
p.write_text(t, encoding="utf-8")
print("version", [l for l in t.splitlines() if "version" in l])
