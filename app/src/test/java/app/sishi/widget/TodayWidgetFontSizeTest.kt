package app.sishi.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class TodayWidgetFontSizeTest {

    @Test
    fun `font settings map to fixed dip sizes`() {
        val sizes = widgetTextSizes(fontPercent = 100, baseSp = 27)

        assertEquals(28f * (27 / 26f), sizes.headerDp, 0.001f)
        assertEquals(24f * (27 / 26f), sizes.slotDp, 0.001f)
        assertEquals(26f * (27 / 26f), sizes.titleDp, 0.001f)
        assertEquals(sizes.slotDp, sizes.scoreDp, 0f)
    }

    @Test
    fun `configured font percentage and base size scale all dip sizes`() {
        val standard = widgetTextSizes(fontPercent = 100, baseSp = 27)
        val larger = widgetTextSizes(fontPercent = 125, baseSp = 30)

        assertEquals(standard.headerDp * 1.25f * (30f / 27f), larger.headerDp, 0.001f)
        assertEquals(standard.titleDp * 1.25f * (30f / 27f), larger.titleDp, 0.001f)
    }
}
