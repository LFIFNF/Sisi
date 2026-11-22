package app.sishi.ui.shell

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.MainActivity
import app.sishi.data.SettingsStore
import app.sishi.domain.dayLabelPlain
import app.sishi.domain.dayLabelSelected
import app.sishi.domain.logicalToday
import app.sishi.ui.today.TodayViewportDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun draggingTheTaskListTakesOverAnInFlightFollowAnimation() {
        val list = compose.onNodeWithTag("today-task-list")
        val strip = compose.onNodeWithTag("today-date-strip")
        fun listDay() = list.fetchSemanticsNode().config[TodayViewportDate]
        fun stripDay() = strip.fetchSemanticsNode().config[TodayViewportDate]
        val start = listDay()
        var interruptedTarget: java.time.LocalDate? = null
        compose.mainClock.autoAdvance = false
        try {
            strip.performTouchInput { swipeLeft(durationMillis = 600) }
            repeat(120) {
                if (interruptedTarget == null) {
                    compose.mainClock.advanceTimeBy(16)
                    val current = listDay()
                    val target = stripDay()
                    if (current > start && current < target) {
                        interruptedTarget = target
                        list.performTouchInput { swipeDown(durationMillis = 300) }
                    }
                }
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        val originalTarget = requireNotNull(interruptedTarget) { "未捕获动画中间日期" }
        org.junit.Assert.assertTrue("用户下滑应覆盖原跟随目标", listDay() < originalTarget)
        assertEquals(listDay(), stripDay())
    }

    @Test fun todayTaskListAnimatesWhenFollowingTheDateStrip() {
        val list = compose.onNodeWithTag("today-task-list")
        val strip = compose.onNodeWithTag("today-date-strip")
        fun listDay() = list.fetchSemanticsNode().config[TodayViewportDate]
        fun stripDay() = strip.fetchSemanticsNode().config[TodayViewportDate]
        val start = listDay()
        val observed = mutableSetOf<java.time.LocalDate>()
        var arrived = false
        compose.mainClock.autoAdvance = false
        try {
            strip.performTouchInput { swipeLeft(durationMillis = 600) }
            for (frame in 0 until 120) {
                compose.mainClock.advanceTimeBy(32)
                val current = listDay()
                observed += current
                if (current > start && current == stripDay()) {
                    arrived = true
                    break
                }
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        val end = stripDay()
        org.junit.Assert.assertTrue("task list reached the strip", arrived)
        org.junit.Assert.assertTrue("task list passed through an intermediate day", observed.any { it > start && it < end })
        assertEquals(end, listDay())
    }

    @Test fun todayListsStayAlignedPastFormerPagingBoundariesInBothDirections() {
        val list = compose.onNodeWithTag("today-task-list")
        val strip = compose.onNodeWithTag("today-date-strip")
        fun listDay() = list.fetchSemanticsNode().config[TodayViewportDate]
        fun stripDay() = strip.fetchSemanticsNode().config[TodayViewportDate]

        val initial = listDay()
        assertEquals(initial, stripDay())
        repeat(8) {
            list.performTouchInput { swipeUp() }
            org.junit.Assert.assertTrue(listDay() > initial)
            assertEquals(listDay(), stripDay())
        }
        val afterList = listDay()

        repeat(12) { strip.performTouchInput { swipeLeft() } }
        val afterStrip = stripDay()
        org.junit.Assert.assertTrue(afterStrip > afterList.plusDays(45))
        assertEquals(afterStrip, listDay())

        list.performTouchInput { swipeDown() }
        org.junit.Assert.assertTrue(listDay() < afterStrip)
        assertEquals(listDay(), stripDay())
    }

    @Test fun todayDateSelectionSurvivesSettingsAndCanReturnToToday() {
        val today = logicalToday(nightBelongsToPrevious = SettingsStore.nightBelongsToPrevious(compose.activity))
        val next = today.plusDays(1)
        compose.onNodeWithText(dayLabelPlain(next)).performClick()
        compose.onNodeWithText(dayLabelSelected(next)).assertIsDisplayed()
        compose.onNodeWithContentDescription("打开菜单").performClick()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText(dayLabelSelected(next)).assertIsDisplayed()
        compose.onNodeWithText("回到今天").performClick()
        compose.onNodeWithText(dayLabelSelected(today)).assertIsDisplayed()
    }

    @Test fun menuAlignsAcrossTabsAndPagesReturnToTheActiveTab() {
        val menu = compose.onNodeWithContentDescription("打开菜单")
        val origin = menu.getUnclippedBoundsInRoot()
        for (tab in listOf("积分", "项目", "历史", "今日")) {
            compose.onNodeWithText(tab).performClick()
            assertEquals(origin, menu.getUnclippedBoundsInRoot())
            menu.performClick()
            compose.onNodeWithText("设置").assertIsDisplayed()
            compose.onNodeWithText("备份").assertIsDisplayed()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            compose.onNodeWithText(tab).assertIsSelected()
        }
        compose.onNodeWithText("历史").performClick()
        menu.performClick()
        compose.onNodeWithText("设置").performClick()
        compose.onNodeWithContentDescription("夜时段归属前一天").assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("历史").assertIsSelected()
        menu.performClick()
        compose.onNodeWithText("备份").performClick()
        compose.onNodeWithText("恢复数据").assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("历史").assertIsSelected()
    }

    @Test fun developerEntryAppearsAfterFiveClicksAndCanBeHiddenAgain() {
        val wasEnabled = SettingsStore.developerEnabled(compose.activity)
        try {
            val menu = compose.onNodeWithContentDescription("打开菜单")
            menu.performClick()
            if (wasEnabled) {
                compose.onNodeWithText("开发者选项").performClick()
                compose.onNodeWithText("关闭开发者入口").performScrollTo().performClick()
                menu.performClick()
            }
            compose.onNodeWithText("开发者选项").assertDoesNotExist()
            compose.onNodeWithText("设置").performClick()
            repeat(5) { compose.onNodeWithText("设置").performClick() }
            compose.onNodeWithContentDescription("返回").performClick()
            menu.performClick()
            compose.onNodeWithText("开发者选项").performClick()
            compose.onNodeWithText("关闭开发者入口").performScrollTo().performClick()
            menu.performClick()
            compose.onNodeWithText("开发者选项").assertDoesNotExist()
        } finally {
            SettingsStore.setDeveloperEnabled(compose.activity, wasEnabled)
        }
    }
}
