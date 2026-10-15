package app.sishi.ui.history

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import app.sishi.domain.*
import app.sishi.ui.theme.SishiTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

class V032HistoryUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun exportFieldsRequireSelectionAndSubmitOnlyChosenFields() {
        var submitted: Set<HistoryExportField>? = null
        compose.setContent { SishiTheme {
            var selected by remember { mutableStateOf(HistoryExportField.entries.toSet()) }
            HistoryExportFieldsDialog(selected, { selected = it }, {}, { submitted = selected })
        } }
        compose.onNodeWithText("选择保存位置").assertIsEnabled()
        compose.onNodeWithText("清空").performClick()
        compose.onNodeWithText("选择保存位置").assertIsNotEnabled()
        compose.onNodeWithText("标题").performClick()
        compose.onNodeWithText("选择保存位置").performClick()
        compose.runOnIdle { assertEquals(setOf(HistoryExportField.TITLE), submitted) }
        compose.onNodeWithText("全选").performClick()
        compose.onNodeWithText("选择保存位置").performClick()
        compose.runOnIdle { assertEquals(HistoryExportField.entries.toSet(), submitted) }
    }
    private val today = LocalDate.of(2026, 9, 29)
    private val arrangement = ArrangementEntity("a", "2026-09-29", "morning", "阅读", "n", null,
        null, "2026-09-29T10:00:00", record = "阅读第一章，整理本章知识点与读书笔记，记录需要进一步复习的内容。\n第二行完整正文")
    private val snapshot = DataSnapshot(listOf(NodeEntity("n", null, "学习", 0, null, "2026-09-29T10:00:00", 0)),
        listOf(arrangement), emptyList(), emptyList(), ModeSettings(), 0)

    private fun capture(name: String) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "$name.png")
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun projectRecordAndTimeAreOneVisibleNonExpandableItem() {
        val rows = projectHistory(snapshot, today).projects
        val leaf = rows.single().children.single()
        var details = 0; var toggles = 0; var menus = 0
        compose.setContent { SishiTheme { Surface(Modifier.fillMaxSize(), color = app.sishi.ui.theme.Bg) { Column {
            val visible = flattenHistory(rows, mapOf(leaf.key to false))
            visible.forEach { (row, depth) ->
                HistoryItem(row, depth, true, { toggles++ }, { details++ }, { menus++ })
            }
        } } } }
        compose.onNodeWithContentDescription("260929早 ${arrangement.record}", useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("260929早 ", substring = true, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(2, layouts.single().lineCount)
        assertEquals(14f, layouts.single().layoutInput.style.fontSize.value)
        compose.onAllNodesWithContentDescription("折叠").assertCountEquals(1)
        compose.onNodeWithTag("history-item-${leaf.key}").performClick()
        compose.runOnIdle { assertEquals(1, details) }
        compose.onNodeWithTag("history-item-${leaf.key}").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(0, toggles); assertEquals(0, menus) }
        capture("v032-project")
    }

    @Test fun dateYearMonthAndDayFoldWithSlotBesideTitleAndSummaryAligned() {
        val roots = projectHistory(snapshot, today).dates
        val month = roots.single().children.single()
        val day = month.children.single()
        val entry = day.children.single()
        var menus = 0
        compose.setContent {
            var expanded by remember { mutableStateOf(mapOf(entry.key to false)) }
            SishiTheme { Surface(Modifier.fillMaxSize(), color = app.sishi.ui.theme.Bg) { Column {
                val visible = flattenHistory(roots, expanded)
                visible.forEach { (row, depth) ->
                    HistoryItem(row, depth, expanded[row.key] ?: row.defaultExpanded,
                        { expanded = expanded + (row.key to !(expanded[row.key] ?: row.defaultExpanded)) }, {}, { menus++ })
                }
            } } }
        }
        val summary = "[ 学习 ] ${arrangement.record}"
        compose.onNodeWithContentDescription(summary, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("阅读", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("折叠").assertCountEquals(3)
        compose.onNodeWithText("29日", useUnmergedTree = true).assertIsDisplayed()
        val slot = compose.onNodeWithText("早", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("阅读", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val record = compose.onNodeWithContentDescription(summary, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(title.bottom <= record.top)
        assertEquals(title.left, record.left, 1f)
        assertEquals((title.top + record.bottom) / 2f, slot.center.y, 1f)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("[ 学习 ] ", substring = true, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        compose.onNodeWithText("29日早", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("history-item-${month.key}").performClick()
        compose.onNodeWithContentDescription(summary, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("history-item-${month.key}").performClick()
        compose.onNodeWithContentDescription(summary, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("history-item-${day.key}").performClick()
        compose.onNodeWithContentDescription(summary, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("history-item-${day.key}").performClick()
        compose.onNodeWithTag("history-item-${day.key}").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(1, menus); assertTrue(day.canExport) }
        capture("v032-date")
    }

    @Test fun largeFontLimitsProjectSummaryToTwoLinesAndKeepsCompletedEntryMenu() {
        val leaf = projectHistory(snapshot.copy(arrangements = listOf(arrangement.copy(completedAt = arrangement.date))), today)
            .projects.single().children.single()
        var menus = 0
        val dateEntry = projectHistory(snapshot, today).dates.single().children.single().children.single().children.single()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                SishiTheme { Surface(Modifier.fillMaxSize(), color = app.sishi.ui.theme.Bg) {
                    Column {
                        HistoryItem(leaf, 3, false, {}, {}, { menus++ })
                        HistoryItem(dateEntry, 2, false, {}, {}, {})
                    }
                } }
            }
        }
        compose.onNodeWithContentDescription("260929早 ${arrangement.record}", useUnmergedTree = true).assertIsDisplayed()
        val projectLayouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("260929早 ", substring = true, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(projectLayouts) }
        assertEquals(2, projectLayouts.single().lineCount)
        compose.onAllNodesWithContentDescription("折叠").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("展开").assertCountEquals(0)
        compose.onNodeWithContentDescription("[ 学习 ] ${arrangement.record}", useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText("[ 学习 ] ", substring = true) and
            hasAnyAncestor(hasTestTag("history-item-${dateEntry.key}")), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        compose.onNodeWithTag("history-item-${leaf.key}").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(1, menus) }
        capture("v032-large-font")
    }
}
