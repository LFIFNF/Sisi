package app.sishi.ui.projects

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.room.Room
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import app.sishi.domain.Slot
import app.sishi.ui.sheet.NodeEditSheet
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.theme.SishiTheme
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class NodeEditSheetDismissTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 2)
    private val node = NodeEntity("node", null, "项目节点", 0, null, "2026-11-02T10:00:00", 0)
    @Volatile private var saves = 0
    @Volatile private var savedTitle: String? = null
    @Volatile private var savedSchedule: Pair<LocalDate, Slot>? = null
    @Volatile private var savedRecurrence: RecurrenceEntity? = null
    @Volatile private var closed = false
    @Volatile private var action: String? = null

    private fun showSheet(
        name: String = node.name,
        existing: RecurrenceEntity? = null,
        failSave: Boolean = false,
        save: suspend (String, Pair<LocalDate, Slot>?, RecurrenceEntity?) -> Unit = { _, _, _ -> }
    ) {
        compose.setContent {
            SishiTheme {
                var visible by androidx.compose.runtime.remember { mutableStateOf(true) }
                if (visible) NodeEditSheet(
                    nodeId = node.id, nodeName = name, defaultDate = today, existing = existing,
                    onSave = { title, schedule, recurrence ->
                        saves++
                        if (failSave) error("测试保存失败")
                        save(title, schedule, recurrence)
                        savedTitle = title
                        savedSchedule = schedule
                        savedRecurrence = recurrence
                    },
                    onAddSibling = { action = "sibling"; closed = true; visible = false },
                    onAddChild = { action = "child"; closed = true; visible = false },
                    onClearRecurrence = {},
                    onMarkComplete = { action = "complete" },
                    onDismiss = { closed = true; visible = false }
                )
            }
        }
    }

    private fun replaceTitle(value: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(value)
        Espresso.closeSoftKeyboard()
    }

    private fun swipeDown() {
        compose.onNodeWithText("排进日程").performTouchInput {
            swipeDown(startY = center.y, endY = center.y + 400f, durationMillis = 250)
        }
    }

    @Test fun editedTitleIsSavedOnceWhenSwipingDown() {
        showSheet()
        replaceTitle("新项目")
        swipeDown()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("新项目", savedTitle)
    }

    @Test fun swipingWithKeyboardVisibleSavesEditedTitle() {
        showSheet()
        compose.onNode(hasSetTextAction()).performTextReplacement("输入时下滑")
        compose.onNodeWithText("排进日程").performScrollTo().performTouchInput {
            swipeDown(startY = center.y, endY = center.y + 400f, durationMillis = 250)
        }
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("输入时下滑", savedTitle)
    }

    @Test fun editedTitleIsSavedOnSystemBack() {
        showSheet()
        replaceTitle("返回保存")
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("返回保存", savedTitle)
    }

    @Test fun editedTitleIsSavedWhenTappingOutside() {
        showSheet()
        replaceTitle("点击外部保存")
        val metrics = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics
        val time = SystemClock.uptimeMillis()
        val x = metrics.widthPixels / 2f
        val y = metrics.heightPixels * 0.1f
        val down = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(time, time + 30, MotionEvent.ACTION_UP, x, y, 0)
        try {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            assertTrue(automation.injectInputEvent(down, true))
            assertTrue(automation.injectInputEvent(up, true))
        } finally {
            down.recycle()
            up.recycle()
        }
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("点击外部保存", savedTitle)
    }

    @Test fun unchangedTitleClosesWithoutWriting() {
        showSheet(name = " 原始名称 ")
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun discardButtonDoesNotSaveEditedTitle() {
        showSheet()
        replaceTitle("不应保存")
        compose.onNodeWithText("关闭且不保存").performScrollTo().performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun discardButtonDoesNotSaveExpandedRecurrence() {
        showSheet()
        compose.onNodeWithText("设置重复").performClick()
        compose.onNodeWithText("关闭且不保存").performScrollTo().performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun unchangedExistingRecurrenceClosesWithoutWriting() {
        val rule = RecurrenceEntity("r", "旧规则标题", node.id, "INTERVAL", 1, "DAY", "", "", "",
            "2026-11-02T10:00:00", "2026-11-02T10:00:00")
        showSheet(existing = rule)
        compose.onNodeWithText("设置重复").performClick()
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun editedExistingRecurrenceStillSavesOnDismiss() {
        val rule = RecurrenceEntity("r", node.name, node.id, "INTERVAL", 1, "DAY", "", "", "",
            "2026-11-02T10:00:00", "2026-11-02T10:00:00")
        showSheet(existing = rule)
        compose.onNodeWithText("设置重复").performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("3")
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals(3, savedRecurrence?.intervalCount)
        assertEquals("r", savedRecurrence?.id)
    }

    @Test fun savingFailureKeepsTheSheetVisible() {
        showSheet(failSave = true)
        replaceTitle("保存失败")
        swipeDown()
        compose.waitUntil(5000) { saves == 1 }
        compose.onNodeWithText("测试保存失败").assertIsDisplayed()
        assertFalse(closed)
    }

    @Test fun titleCannotChangeWhileSaveIsInFlight() {
        val gate = CompletableDeferred<Unit>()
        showSheet(save = { _, _, _ -> gate.await() })
        replaceTitle("正在保存")
        compose.onNodeWithText("标记完成").performScrollTo().performClick()
        compose.waitUntil(5000) { saves == 1 }
        compose.onNodeWithText("正在保存").assertIsNotEnabled()
        gate.complete(Unit)
        compose.waitUntil(5000) { closed }
        assertEquals("正在保存", savedTitle)
        assertEquals(1, saves)
    }

    @Test fun navigationAndCompletionSaveTitleBeforeTheirActions() {
        showSheet()
        replaceTitle("同级之前")
        compose.onNodeWithText("添加同级").performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("同级之前", savedTitle)
        assertEquals("sibling", action)
    }

    @Test fun completionSavesTitleBeforeClosing() {
        showSheet()
        replaceTitle("完成之前")
        compose.onNodeWithText("标记完成").performScrollTo().performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("完成之前", savedTitle)
        assertEquals("complete", action)
    }

    @Test fun failedRenameDoesNotNavigateToChild() {
        showSheet(failSave = true)
        replaceTitle("不能丢失的修改")
        compose.onNodeWithText("添加子级").performClick()
        compose.waitUntil(5000) { saves == 1 }
        compose.onNodeWithText("测试保存失败").assertIsDisplayed()
        assertNull(action)
        assertFalse(closed)
    }

    @Test fun scheduleConfirmationSavesTitleAndScheduleTogether() {
        showSheet()
        replaceTitle("安排标题")
        compose.onNodeWithText("排进日程").performClick()
        compose.onNodeWithText("确定").performScrollTo().performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("安排标题", savedTitle)
        assertEquals(today, savedSchedule?.first)
    }

    @Test fun swipePersistsRenameThroughProjectViewModel() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "node-edit-${UUID.randomUUID()}"
        val directory = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = directory
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build()
        val session = DataSession(context) { db }
        try {
            val token = session.state.value
            runBlocking { session.transaction(token) { db.sishiDao().insertNode(node) } }
            val repository = session.repository(token)
            val vm = ProjectsViewModel(repository, AppShellViewModel(repository))
            showSheet { title, schedule, recurrence -> vm.saveNodeEdit(node, title, schedule, recurrence) }
            replaceTitle("持久化名称")
            swipeDown()
            compose.waitUntil(5000) { closed }
            val snapshot = runBlocking { session.snapshot(token) }
            assertEquals("持久化名称", snapshot.nodes.single().name)
            assertEquals(1, saves)
        } finally {
            session.scope.cancel()
            db.close()
            app.deleteSharedPreferences("$prefix-sishi_prefs")
            app.deleteSharedPreferences("$prefix-sishi_device")
            directory.deleteRecursively()
        }
    }
}
