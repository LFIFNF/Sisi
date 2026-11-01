package app.sishi.ui.projects

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.espresso.Espresso
import app.sishi.ui.shell.LocalActionSnackbarHostState
import app.sishi.ui.sheet.ArrangementSheet
import app.sishi.ui.theme.SishiTheme
import app.sishi.ui.theme.Accent
import app.sishi.ui.theme.Faint
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.domain.Slot
import kotlinx.coroutines.launch
import org.junit.*
import org.junit.Assert.*
import java.time.LocalDate

class V033ProjectUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun reminderLabelsRemainClickableAndOnlyOriginalTitleIsSelected() {
        val today = LocalDate.of(2026, 10, 28)
        val waiting = RecurrenceEntity("waiting", "等待任务", null, "INTERVAL", 30, "DAY", "", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00", reminderWaitingSince = "2026-10-18")
        val scheduled = waiting.copy(id = "scheduled", title = "已排任务", reminderWaitingSince = null,
            lastReminderAnchorDate = today.toString(), reminderAnchorSource = "SCHEDULED")
        compose.setContent { SishiTheme {
            ArrangementSheet(
                initial = null, initialDate = today, nodes = emptyList(),
                recurrences = listOf(waiting, scheduled), consumedRecurrenceIds = setOf("scheduled"),
                logicalToday = today, defaultSlot = Slot.Morning,
                onSave = { _, _, _, _, _, _, _ -> }, onDismiss = {}
            )
        } }
        fun textColor(label: String): androidx.compose.ui.graphics.Color {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts.single().layoutInput.style.color
        }
        assertEquals(Accent, textColor("等待任务（已过10天）"))
        assertEquals(Faint, textColor("已排任务（已安排）"))
        compose.onNodeWithText("等待任务（已过10天）").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithText("等待任务", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("已排任务（已安排）").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithText("已排任务", useUnmergedTree = true).assertExists()
    }

    @Test fun dismissingFixedReminderRemainsSelectableWithoutUndoOrTitleSuffix() {
        val today = LocalDate.of(2026, 10, 28)
        val waiting = RecurrenceEntity("waiting", "等待任务", null, "WEEKLY", 1, "DAY", "1", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00", reminderWaitingSince = "2026-10-18")
        var dismissed: String? = null
        var closed = false
        var savedTitle: String? = null
        var savedRecurrenceId: String? = null
        compose.setContent { SishiTheme {
            var reminders by remember { mutableStateOf(listOf(waiting)) }
            ArrangementSheet(
                initial = null, initialDate = today, nodes = emptyList(),
                recurrences = reminders, logicalToday = today, defaultSlot = Slot.Morning,
                onSave = { _, title, _, _, _, _, recurrenceId ->
                    savedTitle = title
                    savedRecurrenceId = recurrenceId
                },
                onReminderDismiss = {
                    dismissed = it.id
                    reminders = listOf(it.copy(lastReminderAnchorDate = today.toString(),
                        reminderAnchorSource = "IGNORED", reminderWaitingSince = null))
                },
                onDismiss = { closed = true }
            )
        } }
        compose.onNodeWithText("等待任务（已过10天）").performScrollTo().assertExists()
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.waitUntil(5000) { dismissed == "waiting" }
        compose.onNodeWithText("撤回").assertDoesNotExist()
        compose.onNodeWithText("等待任务（下次一定）").performScrollTo().performClick()
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals("waiting", dismissed)
        assertEquals("等待任务", savedTitle)
        assertEquals("waiting", savedRecurrenceId)
    }

    @Test fun failedReminderDismissalShowsErrorAndKeepsReminder() {
        val today = LocalDate.of(2026, 10, 28)
        val reminder = RecurrenceEntity("waiting", "等待任务", null, "INTERVAL", 1, "DAY", "", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00")
        compose.setContent { SishiTheme {
            ArrangementSheet(
                initial = null, initialDate = today, nodes = emptyList(),
                recurrences = listOf(reminder), logicalToday = today, defaultSlot = Slot.Morning,
                onSave = { _, _, _, _, _, _, _ -> },
                onReminderDismiss = { error("测试忽略失败") },
                onDismiss = {}
            )
        } }
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.onNodeWithText("测试忽略失败").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("等待任务").performScrollTo().assertExists()
        compose.onNodeWithText("等待任务（下次一定）").assertDoesNotExist()
    }

    @Test fun clickingIgnoredReminderAgainRestoresOriginalLabel() {
        val today = LocalDate.of(2026, 10, 28)
        val waiting = RecurrenceEntity("waiting", "等待任务", null, "WEEKLY", 1, "DAY", "1", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00", reminderWaitingSince = "2026-10-18")
        var clicks = 0
        compose.setContent { SishiTheme {
            var reminder by remember { mutableStateOf(waiting) }
            ArrangementSheet(
                initial = null, initialDate = today, nodes = emptyList(),
                recurrences = listOf(reminder), logicalToday = today, defaultSlot = Slot.Morning,
                onSave = { _, _, _, _, _, _, _ -> },
                onReminderDismiss = {
                    clicks++
                    reminder = if (clicks % 2 == 1) it.copy(
                        lastReminderAnchorDate = today.toString(),
                        reminderAnchorSource = "IGNORED",
                        reminderWaitingSince = null
                    ) else waiting
                },
                onDismiss = {}
            )
        } }
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.onNodeWithText("等待任务（下次一定）").performScrollTo().assertExists()
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.onNodeWithText("等待任务（已过10天）").performScrollTo().assertExists()
        compose.onNodeWithText("撤回").assertDoesNotExist()
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.onNodeWithText("等待任务（下次一定）").performScrollTo().assertExists()
        compose.runOnIdle { assertEquals(3, clicks) }
    }

    @Test fun failedReminderUndoShowsCancelError() {
        val today = LocalDate.of(2026, 10, 28)
        val ignored = RecurrenceEntity("waiting", "等待任务", null, "INTERVAL", 3, "DAY", "", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00",
            lastReminderAnchorDate = today.toString(), reminderAnchorSource = "IGNORED")
        compose.setContent { SishiTheme {
            ArrangementSheet(
                initial = null, initialDate = today, nodes = emptyList(),
                recurrences = listOf(ignored), logicalToday = today, defaultSlot = Slot.Morning,
                onSave = { _, _, _, _, _, _, _ -> },
                onReminderDismiss = { throw IllegalStateException() },
                onDismiss = {}
            )
        } }
        compose.onNodeWithText("×").performScrollTo().performClick()
        compose.onNodeWithText("取消忽略失败，请重试").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("等待任务（下次一定）").performScrollTo().assertExists()
    }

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
