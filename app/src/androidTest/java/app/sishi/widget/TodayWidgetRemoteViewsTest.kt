package app.sishi.widget

import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.R
import app.sishi.data.db.ArrangementEntity
import app.sishi.domain.buildWidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayWidgetRemoteViewsTest {

    @Test
    fun rendersDynamicTasksWithDipSizesAndClickActions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val date = LocalDate.of(2026, 10, 26)
        val now = ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, 10, 0, 0, 0, ZoneId.systemDefault())
        val arrangements = listOf(
            arrangement("first", date, "morning", "第一项", score = 4, createdAt = "1"),
            arrangement("second", date, "morning", "第二项", score = null, done = true, createdAt = "2"),
            arrangement("tomorrow", date.plusDays(1), "morning", "明日安排", createdAt = "3")
        )
        val snapshot = buildWidgetSnapshot(date, arrangements, now)
        val views = TodayWidgetRenderer.render(
            context = context,
            appWidgetId = 1201,
            snapshot = snapshot,
            mode = "normal",
            epoch = "test-epoch",
            fontPercent = 100,
            baseSp = 27,
            fontScale = 1.5f,
            densityDpi = context.resources.displayMetrics.densityDpi,
            options = Bundle()
        )
        val root = views.apply(context, null)
        val todaySlots = root.findViewById<LinearLayout>(R.id.widget_today_slots)
        val morning = childWithId(todaySlots, R.id.widget_slot_root)
        val taskRows = morning.findViewById<LinearLayout>(R.id.widget_slot_tasks)
        val firstTitle = taskRows.getChildAt(0).findViewById<TextView>(R.id.widget_task_title)
        val secondTitle = taskRows.getChildAt(1).findViewById<TextView>(R.id.widget_task_title)

        assertEquals(2, taskRows.childCount)
        assertEquals("第一项", firstTitle.text.toString())
        assertEquals("第二项", secondTitle.text.toString())
        assertEquals(
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                widgetTextSizes(100, 27).titleDp,
                context.resources.displayMetrics
            ),
            firstTitle.textSize,
            0.1f
        )
        assertEquals("明天 27日", root.findViewById<TextView>(R.id.widget_tomorrow).text.toString())
        assertTrue(root.findViewById<TextView>(R.id.widget_date).hasOnClickListeners())
        assertTrue(root.findViewById<TextView>(R.id.widget_add).hasOnClickListeners())
        assertTrue(firstTitle.hasOnClickListeners())
    }

    @Test
    fun providerIdentityAndMetadataRemainStable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val component = ComponentName(context, TodayWidgetReceiver::class.java)
        val receiver = context.packageManager.getReceiverInfo(component, PackageManager.GET_META_DATA)

        assertEquals(TodayWidgetReceiver::class.java.name, receiver.name)
        assertTrue(receiver.exported)
        assertNotNull(receiver.metaData)
        assertEquals(R.xml.today_widget_info, receiver.metaData.getInt("android.appwidget.provider"))
    }

    @Test
    fun reapplyReplacesTodayAndTomorrowWithoutDuplicatingRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val date = LocalDate.of(2026, 10, 26)
        val now = date.atTime(10, 0).atZone(ZoneId.systemDefault())
        fun render(arrangements: List<ArrangementEntity>) = TodayWidgetRenderer.render(
            context, 1202, buildWidgetSnapshot(date, arrangements, now), "normal", "test-epoch",
            100, 27, 1f, context.resources.displayMetrics.densityDpi, Bundle()
        )
        val first = render(listOf(
            arrangement("today", date, "morning", "旧标题", createdAt = "1"),
            arrangement("next", date.plusDays(1), "morning", "明日安排", createdAt = "2")
        ))
        val root = first.apply(context, null)
        val updated = render(listOf(
            arrangement("today", date, "morning", "新标题", score = 5, createdAt = "1"),
            arrangement("next", date.plusDays(1), "morning", "明日安排", createdAt = "2")
        ))
        repeat(3) { updated.reapply(context, root) }

        val todaySlots = root.findViewById<LinearLayout>(R.id.widget_today_slots)
        val nextSlots = root.findViewById<LinearLayout>(R.id.widget_next_slots)
        assertEquals(4, countSlots(todaySlots))
        assertEquals(1, countSlots(nextSlots))
        val task = childWithId(todaySlots, R.id.widget_slot_root)
            .findViewById<LinearLayout>(R.id.widget_slot_tasks).getChildAt(0)
        assertEquals("新标题", task.findViewById<TextView>(R.id.widget_task_title).text.toString())
        assertEquals("+5", task.findViewById<TextView>(R.id.widget_task_score).text.toString())
        assertEquals("明日安排", childWithId(nextSlots, R.id.widget_slot_root)
            .findViewById<LinearLayout>(R.id.widget_slot_tasks).getChildAt(0)
            .findViewById<TextView>(R.id.widget_task_title).text.toString())
        assertEquals(View.GONE, root.findViewById<TextView>(R.id.widget_next_empty).visibility)

        render(emptyList()).reapply(context, root)
        assertEquals(4, countSlots(todaySlots))
        assertEquals(0, countSlots(nextSlots))
        assertEquals(View.VISIBLE, root.findViewById<TextView>(R.id.widget_next_empty).visibility)
        val add = root.findViewById<TextView>(R.id.widget_add)
        assertEquals(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, widgetTextSizes(100, 27).slotDp, context.resources.displayMetrics), add.textSize, 0.1f)
        assertTrue(add.hasOnClickListeners())
    }

    @Test
    fun headerHeightMatchesSingleTaskSlotAcrossFontSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val date = LocalDate.of(2026, 10, 26)
        val now = date.atTime(10, 0).atZone(ZoneId.systemDefault())
        val snapshot = buildWidgetSnapshot(date, listOf(
            arrangement("task", date, "afternoon", "任务", createdAt = "1")
        ), now)
        for ((percent, base) in listOf(80 to 8, 100 to 27, 150 to 60)) {
            val root = TodayWidgetRenderer.render(
                context, 1203, snapshot, "normal", "test-epoch", percent, base,
                1f, context.resources.displayMetrics.densityDpi, Bundle()
            ).apply(context, null)
            val width = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 400f, context.resources.displayMetrics).toInt()
            root.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val slots = root.findViewById<LinearLayout>(R.id.widget_today_slots)
            val afternoon = (0 until slots.childCount).map { slots.getChildAt(it) }
                .filterIsInstance<ViewGroup>()
                .first { it.id == R.id.widget_slot_root &&
                    it.findViewById<TextView>(R.id.widget_slot_label).text.toString() == "午" }
            val header = root.findViewById<View>(R.id.widget_header)
            assertEquals("fontPercent=$percent baseSp=$base", afternoon.measuredHeight, header.measuredHeight)
        }
    }

    private fun countSlots(parent: ViewGroup): Int =
        (0 until parent.childCount).count { parent.getChildAt(it).id == R.id.widget_slot_root }

    private fun childWithId(parent: ViewGroup, id: Int): ViewGroup {
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            if (child.id == id && child is ViewGroup) return child
        }
        throw AssertionError("No child with id $id")
    }

    private fun arrangement(
        id: String,
        date: LocalDate,
        slot: String,
        title: String,
        score: Int? = null,
        done: Boolean = false,
        createdAt: String
    ) = ArrangementEntity(
        id = id,
        date = date.toString(),
        slot = slot,
        title = title,
        nodeId = null,
        score = score,
        completedAt = if (done) date.toString() else null,
        createdAt = createdAt
    )
}
