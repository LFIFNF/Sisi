package app.sishi.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.Index

/** 项目树节点，对应 Web `node` 表。 */
@Entity(tableName = "node")
data class NodeEntity(
    @PrimaryKey val id: String,          // n_…
    val parentId: String?,               // 主题为 null
    val name: String,                    // 非空
    val collapsed: Int,                  // 0/1，仅 UI
    val completedAt: String?,            // 逻辑日 YYYY-MM-DD，未完成 null
    val createdAt: String,               // ISO-8601
    val sortIndex: Int,                  // 同级顺序
    /** 项目状态（ProjectStatus 名称）；仅顶层主题有意义，子级随主题。 */
    @ColumnInfo(defaultValue = "'ACTIVE'") val status: String = "ACTIVE",
    /** 优先进行标记；仅作展示，不参与业务计算。 */
    @ColumnInfo(defaultValue = "0") val isPriority: Boolean = false
)

/** 某日某时段的安排。 */
@Entity(tableName = "arrangement")
data class ArrangementEntity(
    @PrimaryKey val id: String,          // a_…
    val date: String,                    // 逻辑日 YYYY-MM-DD
    val slot: String,                    // morning/afternoon/evening/night
    val title: String,                   // 展示名；挂项目时等于节点名
    val nodeId: String?,                 // null = 临时安排；来源删除后保留 ID，展示使用 title 快照
    val score: Int?,                     // 可空；正负都允许
    val completedAt: String?,            // 完成日
    val createdAt: String,               // ISO-8601
    val isProgress: Int = 0,              // 0=普通/原始任务，1=已由「添加进度」生成或替换
    @ColumnInfo(defaultValue = "''") val record: String = "",
    @ColumnInfo(defaultValue = "''") val sourcePath: String = "",
    val sourceRecurrenceId: String? = null,
    @ColumnInfo(defaultValue = "NULL") val reminderWaitingSinceBefore: String? = null
)


/** 花掉的积分。 */
@Entity(tableName = "spend")
data class SpendEntity(
    @PrimaryKey val id: String,          // s_…
    val date: String,                    // 逻辑日
    val amount: Int,                     // ≥ 1
    val note: String,                    // 必填
    val createdAt: String
)

/** 临时安排常用名。 */
@Entity(tableName = "name_use")
data class NameUseEntity(
    @PrimaryKey val name: String,
    val count: Int,
    val lastUsedAt: String
)

@Entity(tableName = "mode_settings")
data class ModeSettings(
    @PrimaryKey val id: Int = 1,
    val widgetFontPercent: Int = 100,
    val widgetBaseSp: Int = 27,
    val nightBelongsToPrevious: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0") val recordScoringEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0") val singleSlotScoreLimitEnabled: Boolean = false,
    /** 优先高亮颜色：GREEN／ORANGE（默认，v0.4.27 起）。 */
    @ColumnInfo(defaultValue = "'GREEN'") val priorityHighlight: String = "ORANGE",
    @ColumnInfo(defaultValue = "0") val advanceSlotHighlight: Boolean = false
)

@Entity(tableName = "dataset_meta")
data class DatasetMeta(@PrimaryKey val id: Int = 1, val revision: Long = 0, val settingsInitialized: Boolean = false)

@Entity(tableName = "slot_score_policy", primaryKeys = ["date", "slot"])
data class SlotScorePolicy(val date: String, val slot: String, val rule: String)

@Entity(tableName = "history_suppression")
data class HistorySuppression(@PrimaryKey val scopeKey: String, val scopeType: String, val scopeValue: String,
    val state: String, val labelSnapshot: String, val hiddenAt: String, val updatedAt: String)

@Entity(tableName = "history_suppression_member", primaryKeys = ["scopeKey", "memberType", "memberId"])
data class HistorySuppressionMember(val scopeKey: String, val memberType: String, val memberId: String)

@Entity(tableName = "history_expansion")
data class HistoryExpansion(@PrimaryKey val rowKey: String, val expanded: Boolean, val updatedAt: String)

/** A durable completion event, including nodes with no arrangement. */
@Entity(tableName = "node_completion")
data class NodeCompletionEntity(
    @PrimaryKey val id: String,
    val nodeId: String,
    val name: String,
    val date: String,
    val completedAt: String?,
    val createdAt: String,
    val sourcePath: String
)

/** 重复性任务／活动提醒（不自动写入日程）。 */
@Entity(
    tableName = "recurrence",
    indices = [Index(value = ["nodeId"], unique = true)]
)
data class RecurrenceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val nodeId: String?,
    val kind: String,
    @ColumnInfo(defaultValue = "1") val intervalCount: Int = 1,
    @ColumnInfo(defaultValue = "'DAY'") val intervalUnit: String = "DAY",
    @ColumnInfo(defaultValue = "''") val weekdays: String = "",
    @ColumnInfo(defaultValue = "''") val monthDays: String = "",
    @ColumnInfo(defaultValue = "''") val months: String = "",
    val createdAt: String,
    val updatedAt: String,
    /** 重复提醒周期锚点日（ISO）；安排后用于计算下一次提醒日期 */
    @ColumnInfo(defaultValue = "NULL") val lastReminderAnchorDate: String? = null,
    @ColumnInfo(defaultValue = "0") val isPaused: Boolean = false,
    /** 锚点来源：SCHEDULED、DISMISSED（旧数据）、IGNORED；null 表示旧数据来源未知。 */
    @ColumnInfo(defaultValue = "NULL") val reminderAnchorSource: String? = null,
    @ColumnInfo(defaultValue = "NULL") val reminderWaitingSince: String? = null,
    @ColumnInfo(defaultValue = "0") val reminderResetPending: Boolean = false,
    @ColumnInfo(defaultValue = "0") val reminderWaitingUnknown: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val reminderIgnoreSnapshot: String? = null
)
