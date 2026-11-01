package app.sishi.ui.projects

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.NodeEntity
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.db.SishiDatabase
import app.sishi.data.session.DataSession
import app.sishi.domain.Slot
import app.sishi.ui.sheet.ArrangementSheet
import app.sishi.ui.shell.AppShellViewModel
import app.sishi.ui.theme.SishiTheme
import app.sishi.ui.today.TodayViewModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.io.File
import java.util.UUID

class ArrangementSheetDismissTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 1)
    private val node = NodeEntity("node", null, "项目节点", 0, null, "2026-11-01T10:00:00", 0)
    private var saves = 0
    private var savedTitle: String? = null
    private var savedNodeId: String? = null
    private var savedRecord: String? = null
    private var savedRecurrenceId: String? = null
    private var closed = false

    private fun showSheet(
        initial: ArrangementEntity? = null,
        failSave: Boolean = false,
        recurrences: List<RecurrenceEntity> = emptyList()
    ) {
        compose.setContent {
            SishiTheme {
                var visible by androidx.compose.runtime.remember { mutableStateOf(true) }
                if (visible) {
                    ArrangementSheet(
                        initial = initial,
                        initialDate = today,
                        nodes = listOf(node),
                        recurrences = recurrences,
                        logicalToday = today,
                        defaultSlot = Slot.Morning,
                        onSave = { _, title, _, _, nodeId, record, recurrenceId, _ ->
                            saves++
                            if (failSave) error("测试保存失败")
                            savedTitle = title
                            savedNodeId = nodeId
                            savedRecord = record
                            savedRecurrenceId = recurrenceId
                        },
                        onDismiss = { closed = true; visible = false }
                    )
                }
            }
        }
    }

    private fun swipeContentDown(label: String = "选择项目") {
        compose.onNodeWithText(label).performTouchInput {
            swipeDown(startY = center.y, endY = center.y + 400f, durationMillis = 250)
        }
    }

    @Test fun selectingNodeAndSwipingContentSavesLatestSelectionOnce() {
        showSheet()
        compose.onNodeWithText("项目节点").performClick()
        swipeContentDown()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("项目节点", savedTitle)
        assertEquals("node", savedNodeId)
    }

    @Test fun typingNameAndSwipingContentSavesLatestInput() {
        showSheet()
        compose.onNode(hasSetTextAction()).performTextInput("手动安排")
        Espresso.pressBack()
        swipeContentDown()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("手动安排", savedTitle)
    }

    @Test fun selectingReminderAndSwipingPreservesItsSource() {
        val reminder = RecurrenceEntity(
            "recurrence", "重复任务", null, "INTERVAL", 1, "DAY", "", "", "",
            "2026-10-01T10:00:00", "2026-10-01T10:00:00"
        )
        showSheet(recurrences = listOf(reminder))
        compose.onNodeWithText("重复任务").performClick()
        swipeContentDown()
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("重复任务", savedTitle)
        assertEquals("recurrence", savedRecurrenceId)
    }

    @Test fun shortDragDoesNotCloseOrSave() {
        showSheet()
        compose.onNodeWithText("项目节点").performClick()
        compose.onNodeWithText("选择项目").performTouchInput {
            down(center)
            moveBy(Offset(0f, 20f))
            up()
        }
        compose.waitForIdle()
        assertFalse(closed)
        assertEquals(0, saves)
    }

    @Test fun failedSaveKeepsSheetVisible() {
        showSheet(failSave = true)
        compose.onNodeWithText("项目节点").performClick()
        swipeContentDown()
        compose.waitUntil(5000) { saves == 1 }
        compose.onNodeWithText("测试保存失败").assertIsDisplayed()
        assertFalse(closed)
    }

    @Test fun editingThenSwipingContentSavesUpdatedRecord() {
        val initial = ArrangementEntity("id", today.toString(), "morning", "原名称", null, null, null,
            "2026-11-01T10:00:00", record = "原记录")
        showSheet(initial)
        compose.onNodeWithText("原记录").performTextReplacement("新记录")
        Espresso.pressBack()
        swipeContentDown("日期")
        compose.waitUntil(5000) { closed }
        assertEquals(1, saves)
        assertEquals("新记录", savedRecord)
    }

    @Test fun emptyNameSwipesClosedWithoutSaving() {
        showSheet()
        swipeContentDown()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun explicitDiscardDoesNotSaveSelection() {
        showSheet()
        compose.onNodeWithText("项目节点").performClick()
        compose.onNodeWithText("关闭且不保存").performScrollTo().performClick()
        compose.waitUntil(5000) { closed }
        assertEquals(0, saves)
    }

    @Test fun swipePersistsSelectionThroughTodayViewModel() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "dismiss-${UUID.randomUUID()}"
        val dir = File(app.cacheDir, prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("$prefix-$name", mode)
        }
        val dbs = mutableMapOf<String, SishiDatabase>()
        val session = DataSession(context) { mode ->
            dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app, SishiDatabase::class.java).build() }
        }
        try {
            val token = session.state.value
            runBlocking { session.transaction(token) { session.database(token.mode).sishiDao().insertNode(node) } }
            val repository = session.repository(token)
            val vm = TodayViewModel(repository, AppShellViewModel(repository))
            compose.setContent {
                SishiTheme {
                    if (vm.sheetState is TodayViewModel.SheetState.Add) {
                        ArrangementSheet(
                            initial = null, initialDate = today, nodes = listOf(node),
                            recurrences = emptyList(), logicalToday = today, defaultSlot = Slot.Morning,
                            onSave = { date, title, slot, score, nodeId, record, recurrenceId, dismissed ->
                                vm.saveArrangement(date, title, slot, score, nodeId, record, recurrenceId, dismissed)
                            },
                            onDismiss = { vm.dismissSheet(); closed = true }
                        )
                    }
                }
            }
            compose.runOnIdle { vm.showAdd(today, Slot.Morning) }
            compose.onNodeWithText("项目节点").performClick()
            swipeContentDown()
            compose.waitUntil(5000) { closed }
            val saved = runBlocking { session.snapshot(token).arrangements }
            assertEquals(1, saved.size)
            assertEquals("项目节点", saved.single().title)
            assertEquals("node", saved.single().nodeId)
        } finally {
            session.scope.cancel()
            dbs.values.forEach { it.close() }
            dir.deleteRecursively()
        }
    }
}
