package app.sishi.ui.projects

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import app.sishi.ui.shell.LocalActionSnackbarHostState
import app.sishi.ui.sheet.ArrangementSheet
import app.sishi.ui.theme.SishiTheme
import app.sishi.data.db.ArrangementEntity
import app.sishi.domain.Slot
import kotlinx.coroutines.launch
import org.junit.*
import org.junit.Assert.*
import java.time.LocalDate

class V033ProjectUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun continueKeepsSheetAndShowsClickableUndoWithoutClearingNextInput() {
        var count = 0
        compose.setContent { SishiTheme {
            val host = remember { SnackbarHostState() }; val scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalActionSnackbarHostState provides host) {
                NameInputSheet("添加主题", "", {}, onContinue = {
                    count++
                    scope.launch { if (host.showSnackbar("添加成功", "撤销", duration = SnackbarDuration.Indefinite) == SnackbarResult.ActionPerformed) count-- }
                    true
                }, onDismiss = {})
            }
        } }
        compose.onNode(hasSetTextAction()).performTextInput("第一个")
        compose.onNodeWithText("继续添加").performClick()
        compose.onNodeWithText("添加成功").assertIsDisplayed()
        compose.onNodeWithText("撤销").assertIsDisplayed()
        val screenshot = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "v033-continue.png")
        screenshot.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        compose.onNode(hasSetTextAction()).performTextInput("尚未提交")
        compose.onNodeWithText("撤销").performClick()
        compose.runOnIdle { assertEquals(0, count) }
        compose.onNode(hasSetTextAction()).assertTextContains("尚未提交")
        compose.onNodeWithText("继续添加").assertIsDisplayed()
    }
    @Test fun failedContinueKeepsInputAndAllowsRetry() {
        var attempts = 0
        compose.setContent { SishiTheme { NameInputSheet("添加主题", "", {}, onContinue = {
            attempts++; if (attempts == 1) throw IllegalStateException("测试写入失败")
            true
        }, onDismiss = {}) } }
        compose.onNode(hasSetTextAction()).performTextInput("保留输入")
        compose.onNodeWithText("继续添加").performClick()
        compose.onNodeWithText("测试写入失败").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertTextContains("保留输入")
        compose.onNodeWithText("继续添加").performClick()
        compose.runOnIdle { assertEquals(2, attempts) }
        compose.onNode(hasSetTextAction()).assertTextEquals("名称", "")
    }
    @Test fun editingLegacySixOffersOnlyFiveChoicesAndPreservesSixOnSave() {
        var saved: Int? = null; var closed = false
        val old = ArrangementEntity("ui-six", "2026-10-07", "morning", "旧任务", null, 6, null, "2026-10-07T10:00:00", record = "旧正文")
        compose.setContent { SishiTheme {
            var visible by remember { mutableStateOf(true) }
            if (visible) ArrangementSheet(
                initial = old,
                initialDate = LocalDate.parse(old.date),
                nodes = emptyList(),
                recurrences = emptyList(),
                consumedRecurrenceIds = emptySet(),
                blockedRecurrenceNodeIds = emptySet(),
                logicalToday = LocalDate.parse(old.date),
                defaultSlot = Slot.Morning,
                onSave = { _, _, _, score, _, _, _ -> saved = score }, onDismiss = { closed = true; visible = false })
        } }
        compose.onNodeWithText("+6").assertDoesNotExist()
        (1..5).forEach { compose.onNodeWithText("+$it").assertExists() }
        compose.onNodeWithText("当前分数：6（原有记录）").assertExists()
        compose.onNodeWithText("旧正文").performTextReplacement("修改正文")
        Espresso.pressBack() // Hide input method before dismissing the sheet.
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals(6, saved)
    }
}
