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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
