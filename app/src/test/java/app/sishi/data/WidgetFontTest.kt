package app.sishi.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetFontTest {
    @Test
    fun `default baseline is 27sp with original text proportions`() {
        listOf(28, 24, 26).forEach {
            assertEquals(it * 27f / 26f, SettingsStore.fontSp(it, 100), 0.001f)
        }
        assertEquals(listOf(80, 90, 100, 125, 150), SettingsStore.fontPercentages)
        val expected = listOf(21.6f, 24.3f, 27f, 33.75f, 40.5f)
        SettingsStore.fontPercentages.zip(expected).forEach { (percent, size) ->
            assertEquals(size, SettingsStore.fontSp(26, percent), 0.001f)
        }
    }

    @Test
    fun `custom baseline scales every percentage and text role`() {
        val expected = listOf(24f, 27f, 30f, 37.5f, 45f)
        SettingsStore.fontPercentages.zip(expected).forEach { (percent, title) ->
            assertEquals(title, SettingsStore.fontSp(26, percent, 30), 0.001f)
            assertEquals(title * 28f / 26f, SettingsStore.fontSp(28, percent, 30), 0.001f)
            assertEquals(title * 24f / 26f, SettingsStore.fontSp(24, percent, 30), 0.001f)
        }
    }

    @Test
    fun `upgrade preserves supported settings and maps removed defaults`() {
        listOf(80, 90, 100, 125, 150).forEach {
            assertEquals(it, SettingsStore.migratedFontPercent(it))
        }
        assertEquals(150, SettingsStore.migratedFontPercent(200))
        assertEquals(100, SettingsStore.migratedFontPercent(110))
        assertEquals(27, SettingsStore.migratedBaseSp(26))
        listOf(8, 27, 30, 60).forEach {
            assertEquals(it, SettingsStore.migratedBaseSp(it))
        }
        assertEquals(27, SettingsStore.migratedBaseSp(0))
        assertEquals(27, SettingsStore.migratedBaseSp(61))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `removed 200 percent is rejected`() {
        SettingsStore.fontSp(26, 200)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unsupported percentage is rejected`() {
        SettingsStore.fontSp(26, 110)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `out of range baseline is rejected`() {
        SettingsStore.fontSp(26, 100, 61)
    }
}
