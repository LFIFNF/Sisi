package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import java.time.LocalDate
import java.time.ZonedDateTime

/** 小部件单条任务展示数据。 */
data class WidgetTask(
    val title: String,
    val score: Int?,      // null → 不显示分数
    val done: Boolean,
)

/** 小部件单个时段的展示数据。 */
data class SlotCell(
    val slot: Slot,
    val tasks: List<WidgetTask>, // 空 = 该时段无安排
    val current: Boolean,
)

data class TodayWidgetSnapshot(
    val dateLabel: String,   // "18日"
    val isoDate: String,
    val dayScore: Int,
    val cells: List<SlotCell>, // 长度 4，顺序 早午晚夜
    val nextLabel: String,        // 次日 "19日"；无任务时也保留日期，展示「暂无安排」
    val nextCells: List<SlotCell>, // 次日有任务的时段（按 早午晚夜 顺序）
)

/**
 * 小部件快照生成规则与今日页同一套查询：
 * arrangements.filter { it.date == today }，按时段分组，组内 createdAt 升序（与 Web 一致）。
 * 每个时段列出该时段全部任务（完成与否由 done 标记，不再只取第一条）。
 * 同时生成次日预览：只取有任务的时段（无任务时段不占用空间），用于小部件追加显示次日安排。
 */
fun buildWidgetSnapshot(
    date: LocalDate,
    arrangements: List<ArrangementEntity>,
    now: ZonedDateTime = ZonedDateTime.now(),
    highlightTarget: Pair<LocalDate, Slot> = date to currentSlot(now)
): TodayWidgetSnapshot {
    val iso = date.toString()
    val today = arrangements.filter { it.date == iso }.sortedBy { it.createdAt }
    val cells = Slot.entries.map { slot ->
        val list = today.filter { it.slot == slot.storage }
        SlotCell(
            slot = slot,
            tasks = list.map {
                WidgetTask(
                    title = it.title,
                    score = it.score,
                    done = it.completedAt != null
                )
            },
            current = highlightTarget == (date to slot)
        )
    }

    val next = date.plusDays(1)
    val nextArr = arrangements.filter { it.date == next.toString() }.sortedBy { it.createdAt }
    val nextCells = Slot.entries.mapNotNull { slot ->
        val list = nextArr.filter { it.slot == slot.storage }
        if (list.isEmpty()) null
        else SlotCell(
            slot = slot,
            tasks = list.map {
                WidgetTask(
                    title = it.title,
                    score = it.score,
                    done = it.completedAt != null
                )
            },
            current = highlightTarget == (next to slot)
        )
    }

    return TodayWidgetSnapshot(
        dateLabel = "${date.dayOfMonth}日",
        isoDate = iso,
        dayScore = dayScore(arrangements, iso),
        cells = cells,
        nextLabel = "${next.dayOfMonth}日",
        nextCells = nextCells
    )
}
