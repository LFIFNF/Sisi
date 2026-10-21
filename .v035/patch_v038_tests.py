from pathlib import Path

p = Path(r"E:\sisi\app\src\test\java\app\sishi\domain\V036RulesTest.kt")
t = p.read_text(encoding="utf-8-sig")
# Replace month tests
import re
t2, n = re.subn(
    r"    @Test\n    fun `display month switches[\s\S]*?\n    \}\n\n    @Test\n    fun `display month reverts[\s\S]*?\n    \}\n",
    """    @Test
    fun `month box follows strip left date year-month`() {
        assertEquals(YearMonth.of(2026, 9), monthFromStripLeft(LocalDate.of(2026, 9, 30)))
        assertEquals(YearMonth.of(2026, 10), monthFromStripLeft(LocalDate.of(2026, 10, 1)))
        assertEquals(YearMonth.of(2026, 10), monthFromStripLeft(LocalDate.of(2026, 10, 15)))
    }

""",
    t,
    count=1,
)
print("test replace", n)
if "monthFromStripLeft" not in t2 and n:
    pass
# ensure import not needed - same package domain
p.write_text(t2, encoding="utf-8")

# version
p = Path(r"E:\sisi\app\build.gradle.kts")
t = p.read_text(encoding="utf-8")
t = t.replace("versionCode = 52", "versionCode = 53")
t = t.replace('versionName = "0.3.7"', 'versionName = "0.3.8"')
p.write_text(t, encoding="utf-8")
print("ver", [l for l in t.splitlines() if "version" in l])
