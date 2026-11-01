package app.sishi.`data`.db

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.getTotalChangedRows
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class SishiDao_Impl(
  __db: RoomDatabase,
) : SishiDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfSlotScorePolicy: EntityInsertAdapter<SlotScorePolicy>

  private val __insertAdapterOfHistorySuppression: EntityInsertAdapter<HistorySuppression>

  private val __insertAdapterOfHistorySuppressionMember:
      EntityInsertAdapter<HistorySuppressionMember>

  private val __insertAdapterOfHistoryExpansion: EntityInsertAdapter<HistoryExpansion>

  private val __insertAdapterOfModeSettings: EntityInsertAdapter<ModeSettings>

  private val __insertAdapterOfDatasetMeta: EntityInsertAdapter<DatasetMeta>

  private val __insertAdapterOfNodeCompletionEntity: EntityInsertAdapter<NodeCompletionEntity>

  private val __insertAdapterOfNodeEntity: EntityInsertAdapter<NodeEntity>

  private val __insertAdapterOfArrangementEntity: EntityInsertAdapter<ArrangementEntity>

  private val __insertAdapterOfSpendEntity: EntityInsertAdapter<SpendEntity>

  private val __insertAdapterOfNameUseEntity: EntityInsertAdapter<NameUseEntity>

  private val __insertAdapterOfRecurrenceEntity: EntityInsertAdapter<RecurrenceEntity>

  private val __updateAdapterOfNodeEntity: EntityDeleteOrUpdateAdapter<NodeEntity>

  private val __updateAdapterOfArrangementEntity: EntityDeleteOrUpdateAdapter<ArrangementEntity>

  private val __updateAdapterOfSpendEntity: EntityDeleteOrUpdateAdapter<SpendEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfSlotScorePolicy = object : EntityInsertAdapter<SlotScorePolicy>() {
      protected override fun createQuery(): String =
          "INSERT OR IGNORE INTO `slot_score_policy` (`date`,`slot`,`rule`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: SlotScorePolicy) {
        statement.bindText(1, entity.date)
        statement.bindText(2, entity.slot)
        statement.bindText(3, entity.rule)
      }
    }
    this.__insertAdapterOfHistorySuppression = object : EntityInsertAdapter<HistorySuppression>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `history_suppression` (`scopeKey`,`scopeType`,`scopeValue`,`state`,`labelSnapshot`,`hiddenAt`,`updatedAt`) VALUES (?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: HistorySuppression) {
        statement.bindText(1, entity.scopeKey)
        statement.bindText(2, entity.scopeType)
        statement.bindText(3, entity.scopeValue)
        statement.bindText(4, entity.state)
        statement.bindText(5, entity.labelSnapshot)
        statement.bindText(6, entity.hiddenAt)
        statement.bindText(7, entity.updatedAt)
      }
    }
    this.__insertAdapterOfHistorySuppressionMember = object :
        EntityInsertAdapter<HistorySuppressionMember>() {
      protected override fun createQuery(): String =
          "INSERT OR IGNORE INTO `history_suppression_member` (`scopeKey`,`memberType`,`memberId`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: HistorySuppressionMember) {
        statement.bindText(1, entity.scopeKey)
        statement.bindText(2, entity.memberType)
        statement.bindText(3, entity.memberId)
      }
    }
    this.__insertAdapterOfHistoryExpansion = object : EntityInsertAdapter<HistoryExpansion>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `history_expansion` (`rowKey`,`expanded`,`updatedAt`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: HistoryExpansion) {
        statement.bindText(1, entity.rowKey)
        val _tmp: Int = if (entity.expanded) 1 else 0
        statement.bindLong(2, _tmp.toLong())
        statement.bindText(3, entity.updatedAt)
      }
    }
    this.__insertAdapterOfModeSettings = object : EntityInsertAdapter<ModeSettings>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `mode_settings` (`id`,`widgetFontPercent`,`widgetBaseSp`,`nightBelongsToPrevious`,`autoBackupEnabled`,`recordScoringEnabled`,`singleSlotScoreLimitEnabled`,`priorityHighlight`) VALUES (?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ModeSettings) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.widgetFontPercent.toLong())
        statement.bindLong(3, entity.widgetBaseSp.toLong())
        val _tmp: Int = if (entity.nightBelongsToPrevious) 1 else 0
        statement.bindLong(4, _tmp.toLong())
        val _tmp_1: Int = if (entity.autoBackupEnabled) 1 else 0
        statement.bindLong(5, _tmp_1.toLong())
        val _tmp_2: Int = if (entity.recordScoringEnabled) 1 else 0
        statement.bindLong(6, _tmp_2.toLong())
        val _tmp_3: Int = if (entity.singleSlotScoreLimitEnabled) 1 else 0
        statement.bindLong(7, _tmp_3.toLong())
        statement.bindText(8, entity.priorityHighlight)
      }
    }
    this.__insertAdapterOfDatasetMeta = object : EntityInsertAdapter<DatasetMeta>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `dataset_meta` (`id`,`revision`,`settingsInitialized`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: DatasetMeta) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.revision)
        val _tmp: Int = if (entity.settingsInitialized) 1 else 0
        statement.bindLong(3, _tmp.toLong())
      }
    }
    this.__insertAdapterOfNodeCompletionEntity = object :
        EntityInsertAdapter<NodeCompletionEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `node_completion` (`id`,`nodeId`,`name`,`date`,`completedAt`,`createdAt`,`sourcePath`) VALUES (?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: NodeCompletionEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.nodeId)
        statement.bindText(3, entity.name)
        statement.bindText(4, entity.date)
        val _tmpCompletedAt: String? = entity.completedAt
        if (_tmpCompletedAt == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpCompletedAt)
        }
        statement.bindText(6, entity.createdAt)
        statement.bindText(7, entity.sourcePath)
      }
    }
    this.__insertAdapterOfNodeEntity = object : EntityInsertAdapter<NodeEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `node` (`id`,`parentId`,`name`,`collapsed`,`completedAt`,`createdAt`,`sortIndex`,`status`,`isPriority`) VALUES (?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: NodeEntity) {
        statement.bindText(1, entity.id)
        val _tmpParentId: String? = entity.parentId
        if (_tmpParentId == null) {
          statement.bindNull(2)
        } else {
          statement.bindText(2, _tmpParentId)
        }
        statement.bindText(3, entity.name)
        statement.bindLong(4, entity.collapsed.toLong())
        val _tmpCompletedAt: String? = entity.completedAt
        if (_tmpCompletedAt == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpCompletedAt)
        }
        statement.bindText(6, entity.createdAt)
        statement.bindLong(7, entity.sortIndex.toLong())
        statement.bindText(8, entity.status)
        val _tmp: Int = if (entity.isPriority) 1 else 0
        statement.bindLong(9, _tmp.toLong())
      }
    }
    this.__insertAdapterOfArrangementEntity = object : EntityInsertAdapter<ArrangementEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `arrangement` (`id`,`date`,`slot`,`title`,`nodeId`,`score`,`completedAt`,`createdAt`,`isProgress`,`record`,`sourcePath`,`sourceRecurrenceId`,`reminderWaitingSinceBefore`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ArrangementEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.date)
        statement.bindText(3, entity.slot)
        statement.bindText(4, entity.title)
        val _tmpNodeId: String? = entity.nodeId
        if (_tmpNodeId == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpNodeId)
        }
        val _tmpScore: Int? = entity.score
        if (_tmpScore == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpScore.toLong())
        }
        val _tmpCompletedAt: String? = entity.completedAt
        if (_tmpCompletedAt == null) {
          statement.bindNull(7)
        } else {
          statement.bindText(7, _tmpCompletedAt)
        }
        statement.bindText(8, entity.createdAt)
        statement.bindLong(9, entity.isProgress.toLong())
        statement.bindText(10, entity.record)
        statement.bindText(11, entity.sourcePath)
        val _tmpSourceRecurrenceId: String? = entity.sourceRecurrenceId
        if (_tmpSourceRecurrenceId == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpSourceRecurrenceId)
        }
        val _tmpReminderWaitingSinceBefore: String? = entity.reminderWaitingSinceBefore
        if (_tmpReminderWaitingSinceBefore == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpReminderWaitingSinceBefore)
        }
      }
    }
    this.__insertAdapterOfSpendEntity = object : EntityInsertAdapter<SpendEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `spend` (`id`,`date`,`amount`,`note`,`createdAt`) VALUES (?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: SpendEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.date)
        statement.bindLong(3, entity.amount.toLong())
        statement.bindText(4, entity.note)
        statement.bindText(5, entity.createdAt)
      }
    }
    this.__insertAdapterOfNameUseEntity = object : EntityInsertAdapter<NameUseEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `name_use` (`name`,`count`,`lastUsedAt`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: NameUseEntity) {
        statement.bindText(1, entity.name)
        statement.bindLong(2, entity.count.toLong())
        statement.bindText(3, entity.lastUsedAt)
      }
    }
    this.__insertAdapterOfRecurrenceEntity = object : EntityInsertAdapter<RecurrenceEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `recurrence` (`id`,`title`,`nodeId`,`kind`,`intervalCount`,`intervalUnit`,`weekdays`,`monthDays`,`months`,`createdAt`,`updatedAt`,`lastReminderAnchorDate`,`isPaused`,`reminderAnchorSource`,`reminderWaitingSince`,`reminderResetPending`,`reminderWaitingUnknown`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: RecurrenceEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.title)
        val _tmpNodeId: String? = entity.nodeId
        if (_tmpNodeId == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpNodeId)
        }
        statement.bindText(4, entity.kind)
        statement.bindLong(5, entity.intervalCount.toLong())
        statement.bindText(6, entity.intervalUnit)
        statement.bindText(7, entity.weekdays)
        statement.bindText(8, entity.monthDays)
        statement.bindText(9, entity.months)
        statement.bindText(10, entity.createdAt)
        statement.bindText(11, entity.updatedAt)
        val _tmpLastReminderAnchorDate: String? = entity.lastReminderAnchorDate
        if (_tmpLastReminderAnchorDate == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpLastReminderAnchorDate)
        }
        val _tmp: Int = if (entity.isPaused) 1 else 0
        statement.bindLong(13, _tmp.toLong())
        val _tmpReminderAnchorSource: String? = entity.reminderAnchorSource
        if (_tmpReminderAnchorSource == null) {
          statement.bindNull(14)
        } else {
          statement.bindText(14, _tmpReminderAnchorSource)
        }
        val _tmpReminderWaitingSince: String? = entity.reminderWaitingSince
        if (_tmpReminderWaitingSince == null) {
          statement.bindNull(15)
        } else {
          statement.bindText(15, _tmpReminderWaitingSince)
        }
        val _tmp_1: Int = if (entity.reminderResetPending) 1 else 0
        statement.bindLong(16, _tmp_1.toLong())
        val _tmp_2: Int = if (entity.reminderWaitingUnknown) 1 else 0
        statement.bindLong(17, _tmp_2.toLong())
      }
    }
    this.__updateAdapterOfNodeEntity = object : EntityDeleteOrUpdateAdapter<NodeEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `node` SET `id` = ?,`parentId` = ?,`name` = ?,`collapsed` = ?,`completedAt` = ?,`createdAt` = ?,`sortIndex` = ?,`status` = ?,`isPriority` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: NodeEntity) {
        statement.bindText(1, entity.id)
        val _tmpParentId: String? = entity.parentId
        if (_tmpParentId == null) {
          statement.bindNull(2)
        } else {
          statement.bindText(2, _tmpParentId)
        }
        statement.bindText(3, entity.name)
        statement.bindLong(4, entity.collapsed.toLong())
        val _tmpCompletedAt: String? = entity.completedAt
        if (_tmpCompletedAt == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpCompletedAt)
        }
        statement.bindText(6, entity.createdAt)
        statement.bindLong(7, entity.sortIndex.toLong())
        statement.bindText(8, entity.status)
        val _tmp: Int = if (entity.isPriority) 1 else 0
        statement.bindLong(9, _tmp.toLong())
        statement.bindText(10, entity.id)
      }
    }
    this.__updateAdapterOfArrangementEntity = object :
        EntityDeleteOrUpdateAdapter<ArrangementEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `arrangement` SET `id` = ?,`date` = ?,`slot` = ?,`title` = ?,`nodeId` = ?,`score` = ?,`completedAt` = ?,`createdAt` = ?,`isProgress` = ?,`record` = ?,`sourcePath` = ?,`sourceRecurrenceId` = ?,`reminderWaitingSinceBefore` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ArrangementEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.date)
        statement.bindText(3, entity.slot)
        statement.bindText(4, entity.title)
        val _tmpNodeId: String? = entity.nodeId
        if (_tmpNodeId == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpNodeId)
        }
        val _tmpScore: Int? = entity.score
        if (_tmpScore == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpScore.toLong())
        }
        val _tmpCompletedAt: String? = entity.completedAt
        if (_tmpCompletedAt == null) {
          statement.bindNull(7)
        } else {
          statement.bindText(7, _tmpCompletedAt)
        }
        statement.bindText(8, entity.createdAt)
        statement.bindLong(9, entity.isProgress.toLong())
        statement.bindText(10, entity.record)
        statement.bindText(11, entity.sourcePath)
        val _tmpSourceRecurrenceId: String? = entity.sourceRecurrenceId
        if (_tmpSourceRecurrenceId == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpSourceRecurrenceId)
        }
        val _tmpReminderWaitingSinceBefore: String? = entity.reminderWaitingSinceBefore
        if (_tmpReminderWaitingSinceBefore == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpReminderWaitingSinceBefore)
        }
        statement.bindText(14, entity.id)
      }
    }
    this.__updateAdapterOfSpendEntity = object : EntityDeleteOrUpdateAdapter<SpendEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `spend` SET `id` = ?,`date` = ?,`amount` = ?,`note` = ?,`createdAt` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: SpendEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.date)
        statement.bindLong(3, entity.amount.toLong())
        statement.bindText(4, entity.note)
        statement.bindText(5, entity.createdAt)
        statement.bindText(6, entity.id)
      }
    }
  }

  public override suspend fun insertPolicies(rows: List<SlotScorePolicy>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfSlotScorePolicy.insert(_connection, rows)
  }

  public override suspend fun saveSuppressions(rows: List<HistorySuppression>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfHistorySuppression.insert(_connection, rows)
  }

  public override suspend fun insertMembers(rows: List<HistorySuppressionMember>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfHistorySuppressionMember.insert(_connection, rows)
  }

  public override suspend fun saveExpansions(rows: List<HistoryExpansion>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfHistoryExpansion.insert(_connection, rows)
  }

  public override suspend fun saveSettings(`value`: ModeSettings): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfModeSettings.insert(_connection, value)
  }

  public override suspend fun saveMeta(`value`: DatasetMeta): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfDatasetMeta.insert(_connection, value)
  }

  public override suspend fun saveCompletions(rows: List<NodeCompletionEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfNodeCompletionEntity.insert(_connection, rows)
  }

  public override suspend fun insertNode(node: NodeEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfNodeEntity.insert(_connection, node)
  }

  public override suspend fun insertNodes(nodes: List<NodeEntity>): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfNodeEntity.insert(_connection, nodes)
  }

  public override suspend fun insertArrangement(a: ArrangementEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfArrangementEntity.insert(_connection, a)
  }

  public override suspend fun insertArrangements(list: List<ArrangementEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfArrangementEntity.insert(_connection, list)
  }

  public override suspend fun insertSpend(s: SpendEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfSpendEntity.insert(_connection, s)
  }

  public override suspend fun insertSpends(list: List<SpendEntity>): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfSpendEntity.insert(_connection, list)
  }

  public override suspend fun upsertNameUse(n: NameUseEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfNameUseEntity.insert(_connection, n)
  }

  public override suspend fun upsertRecurrence(r: RecurrenceEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfRecurrenceEntity.insert(_connection, r)
  }

  public override suspend fun updateNode(node: NodeEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __updateAdapterOfNodeEntity.handle(_connection, node)
  }

  public override suspend fun updateNodes(nodes: List<NodeEntity>): Unit = performSuspending(__db,
      false, true) { _connection ->
    __updateAdapterOfNodeEntity.handleMultiple(_connection, nodes)
  }

  public override suspend fun updateArrangement(a: ArrangementEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfArrangementEntity.handle(_connection, a)
  }

  public override suspend fun updateArrangements(list: List<ArrangementEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfArrangementEntity.handleMultiple(_connection, list)
  }

  public override suspend fun updateSpend(s: SpendEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __updateAdapterOfSpendEntity.handle(_connection, s)
  }

  public override fun observeMeta(): Flow<DatasetMeta?> {
    val _sql: String = "SELECT * FROM dataset_meta WHERE id = 1"
    return createFlow(__db, false, arrayOf("dataset_meta")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRevision: Int = getColumnIndexOrThrow(_stmt, "revision")
        val _columnIndexOfSettingsInitialized: Int = getColumnIndexOrThrow(_stmt,
            "settingsInitialized")
        val _result: DatasetMeta?
        if (_stmt.step()) {
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpRevision: Long
          _tmpRevision = _stmt.getLong(_columnIndexOfRevision)
          val _tmpSettingsInitialized: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSettingsInitialized).toInt()
          _tmpSettingsInitialized = _tmp != 0
          _result = DatasetMeta(_tmpId,_tmpRevision,_tmpSettingsInitialized)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun policies(): List<SlotScorePolicy> {
    val _sql: String = "SELECT * FROM slot_score_policy ORDER BY date, slot"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfSlot: Int = getColumnIndexOrThrow(_stmt, "slot")
        val _columnIndexOfRule: Int = getColumnIndexOrThrow(_stmt, "rule")
        val _result: MutableList<SlotScorePolicy> = mutableListOf()
        while (_stmt.step()) {
          val _item: SlotScorePolicy
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpSlot: String
          _tmpSlot = _stmt.getText(_columnIndexOfSlot)
          val _tmpRule: String
          _tmpRule = _stmt.getText(_columnIndexOfRule)
          _item = SlotScorePolicy(_tmpDate,_tmpSlot,_tmpRule)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun suppressions(): List<HistorySuppression> {
    val _sql: String = "SELECT * FROM history_suppression ORDER BY scopeKey"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfScopeKey: Int = getColumnIndexOrThrow(_stmt, "scopeKey")
        val _columnIndexOfScopeType: Int = getColumnIndexOrThrow(_stmt, "scopeType")
        val _columnIndexOfScopeValue: Int = getColumnIndexOrThrow(_stmt, "scopeValue")
        val _columnIndexOfState: Int = getColumnIndexOrThrow(_stmt, "state")
        val _columnIndexOfLabelSnapshot: Int = getColumnIndexOrThrow(_stmt, "labelSnapshot")
        val _columnIndexOfHiddenAt: Int = getColumnIndexOrThrow(_stmt, "hiddenAt")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: MutableList<HistorySuppression> = mutableListOf()
        while (_stmt.step()) {
          val _item: HistorySuppression
          val _tmpScopeKey: String
          _tmpScopeKey = _stmt.getText(_columnIndexOfScopeKey)
          val _tmpScopeType: String
          _tmpScopeType = _stmt.getText(_columnIndexOfScopeType)
          val _tmpScopeValue: String
          _tmpScopeValue = _stmt.getText(_columnIndexOfScopeValue)
          val _tmpState: String
          _tmpState = _stmt.getText(_columnIndexOfState)
          val _tmpLabelSnapshot: String
          _tmpLabelSnapshot = _stmt.getText(_columnIndexOfLabelSnapshot)
          val _tmpHiddenAt: String
          _tmpHiddenAt = _stmt.getText(_columnIndexOfHiddenAt)
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          _item =
              HistorySuppression(_tmpScopeKey,_tmpScopeType,_tmpScopeValue,_tmpState,_tmpLabelSnapshot,_tmpHiddenAt,_tmpUpdatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun suppressionMembers(): List<HistorySuppressionMember> {
    val _sql: String =
        "SELECT * FROM history_suppression_member ORDER BY scopeKey, memberType, memberId"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfScopeKey: Int = getColumnIndexOrThrow(_stmt, "scopeKey")
        val _columnIndexOfMemberType: Int = getColumnIndexOrThrow(_stmt, "memberType")
        val _columnIndexOfMemberId: Int = getColumnIndexOrThrow(_stmt, "memberId")
        val _result: MutableList<HistorySuppressionMember> = mutableListOf()
        while (_stmt.step()) {
          val _item: HistorySuppressionMember
          val _tmpScopeKey: String
          _tmpScopeKey = _stmt.getText(_columnIndexOfScopeKey)
          val _tmpMemberType: String
          _tmpMemberType = _stmt.getText(_columnIndexOfMemberType)
          val _tmpMemberId: String
          _tmpMemberId = _stmt.getText(_columnIndexOfMemberId)
          _item = HistorySuppressionMember(_tmpScopeKey,_tmpMemberType,_tmpMemberId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun expansions(): List<HistoryExpansion> {
    val _sql: String = "SELECT * FROM history_expansion ORDER BY rowKey"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfRowKey: Int = getColumnIndexOrThrow(_stmt, "rowKey")
        val _columnIndexOfExpanded: Int = getColumnIndexOrThrow(_stmt, "expanded")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: MutableList<HistoryExpansion> = mutableListOf()
        while (_stmt.step()) {
          val _item: HistoryExpansion
          val _tmpRowKey: String
          _tmpRowKey = _stmt.getText(_columnIndexOfRowKey)
          val _tmpExpanded: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfExpanded).toInt()
          _tmpExpanded = _tmp != 0
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          _item = HistoryExpansion(_tmpRowKey,_tmpExpanded,_tmpUpdatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun settings(): ModeSettings? {
    val _sql: String = "SELECT * FROM mode_settings WHERE id = 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfWidgetFontPercent: Int = getColumnIndexOrThrow(_stmt, "widgetFontPercent")
        val _columnIndexOfWidgetBaseSp: Int = getColumnIndexOrThrow(_stmt, "widgetBaseSp")
        val _columnIndexOfNightBelongsToPrevious: Int = getColumnIndexOrThrow(_stmt,
            "nightBelongsToPrevious")
        val _columnIndexOfAutoBackupEnabled: Int = getColumnIndexOrThrow(_stmt, "autoBackupEnabled")
        val _columnIndexOfRecordScoringEnabled: Int = getColumnIndexOrThrow(_stmt,
            "recordScoringEnabled")
        val _columnIndexOfSingleSlotScoreLimitEnabled: Int = getColumnIndexOrThrow(_stmt,
            "singleSlotScoreLimitEnabled")
        val _columnIndexOfPriorityHighlight: Int = getColumnIndexOrThrow(_stmt, "priorityHighlight")
        val _result: ModeSettings?
        if (_stmt.step()) {
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpWidgetFontPercent: Int
          _tmpWidgetFontPercent = _stmt.getLong(_columnIndexOfWidgetFontPercent).toInt()
          val _tmpWidgetBaseSp: Int
          _tmpWidgetBaseSp = _stmt.getLong(_columnIndexOfWidgetBaseSp).toInt()
          val _tmpNightBelongsToPrevious: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfNightBelongsToPrevious).toInt()
          _tmpNightBelongsToPrevious = _tmp != 0
          val _tmpAutoBackupEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfAutoBackupEnabled).toInt()
          _tmpAutoBackupEnabled = _tmp_1 != 0
          val _tmpRecordScoringEnabled: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfRecordScoringEnabled).toInt()
          _tmpRecordScoringEnabled = _tmp_2 != 0
          val _tmpSingleSlotScoreLimitEnabled: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfSingleSlotScoreLimitEnabled).toInt()
          _tmpSingleSlotScoreLimitEnabled = _tmp_3 != 0
          val _tmpPriorityHighlight: String
          _tmpPriorityHighlight = _stmt.getText(_columnIndexOfPriorityHighlight)
          _result =
              ModeSettings(_tmpId,_tmpWidgetFontPercent,_tmpWidgetBaseSp,_tmpNightBelongsToPrevious,_tmpAutoBackupEnabled,_tmpRecordScoringEnabled,_tmpSingleSlotScoreLimitEnabled,_tmpPriorityHighlight)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeSettings(): Flow<ModeSettings?> {
    val _sql: String = "SELECT * FROM mode_settings WHERE id = 1"
    return createFlow(__db, false, arrayOf("mode_settings")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfWidgetFontPercent: Int = getColumnIndexOrThrow(_stmt, "widgetFontPercent")
        val _columnIndexOfWidgetBaseSp: Int = getColumnIndexOrThrow(_stmt, "widgetBaseSp")
        val _columnIndexOfNightBelongsToPrevious: Int = getColumnIndexOrThrow(_stmt,
            "nightBelongsToPrevious")
        val _columnIndexOfAutoBackupEnabled: Int = getColumnIndexOrThrow(_stmt, "autoBackupEnabled")
        val _columnIndexOfRecordScoringEnabled: Int = getColumnIndexOrThrow(_stmt,
            "recordScoringEnabled")
        val _columnIndexOfSingleSlotScoreLimitEnabled: Int = getColumnIndexOrThrow(_stmt,
            "singleSlotScoreLimitEnabled")
        val _columnIndexOfPriorityHighlight: Int = getColumnIndexOrThrow(_stmt, "priorityHighlight")
        val _result: ModeSettings?
        if (_stmt.step()) {
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpWidgetFontPercent: Int
          _tmpWidgetFontPercent = _stmt.getLong(_columnIndexOfWidgetFontPercent).toInt()
          val _tmpWidgetBaseSp: Int
          _tmpWidgetBaseSp = _stmt.getLong(_columnIndexOfWidgetBaseSp).toInt()
          val _tmpNightBelongsToPrevious: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfNightBelongsToPrevious).toInt()
          _tmpNightBelongsToPrevious = _tmp != 0
          val _tmpAutoBackupEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfAutoBackupEnabled).toInt()
          _tmpAutoBackupEnabled = _tmp_1 != 0
          val _tmpRecordScoringEnabled: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfRecordScoringEnabled).toInt()
          _tmpRecordScoringEnabled = _tmp_2 != 0
          val _tmpSingleSlotScoreLimitEnabled: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfSingleSlotScoreLimitEnabled).toInt()
          _tmpSingleSlotScoreLimitEnabled = _tmp_3 != 0
          val _tmpPriorityHighlight: String
          _tmpPriorityHighlight = _stmt.getText(_columnIndexOfPriorityHighlight)
          _result =
              ModeSettings(_tmpId,_tmpWidgetFontPercent,_tmpWidgetBaseSp,_tmpNightBelongsToPrevious,_tmpAutoBackupEnabled,_tmpRecordScoringEnabled,_tmpSingleSlotScoreLimitEnabled,_tmpPriorityHighlight)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun meta(): DatasetMeta? {
    val _sql: String = "SELECT * FROM dataset_meta WHERE id = 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRevision: Int = getColumnIndexOrThrow(_stmt, "revision")
        val _columnIndexOfSettingsInitialized: Int = getColumnIndexOrThrow(_stmt,
            "settingsInitialized")
        val _result: DatasetMeta?
        if (_stmt.step()) {
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpRevision: Long
          _tmpRevision = _stmt.getLong(_columnIndexOfRevision)
          val _tmpSettingsInitialized: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSettingsInitialized).toInt()
          _tmpSettingsInitialized = _tmp != 0
          _result = DatasetMeta(_tmpId,_tmpRevision,_tmpSettingsInitialized)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun completions(): List<NodeCompletionEntity> {
    val _sql: String = "SELECT * FROM node_completion ORDER BY date, id"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSourcePath: Int = getColumnIndexOrThrow(_stmt, "sourcePath")
        val _result: MutableList<NodeCompletionEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: NodeCompletionEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpNodeId: String
          _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpSourcePath: String
          _tmpSourcePath = _stmt.getText(_columnIndexOfSourcePath)
          _item =
              NodeCompletionEntity(_tmpId,_tmpNodeId,_tmpName,_tmpDate,_tmpCompletedAt,_tmpCreatedAt,_tmpSourcePath)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun allNodes(): List<NodeEntity> {
    val _sql: String = "SELECT * FROM node ORDER BY sortIndex"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfParentId: Int = getColumnIndexOrThrow(_stmt, "parentId")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCollapsed: Int = getColumnIndexOrThrow(_stmt, "collapsed")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSortIndex: Int = getColumnIndexOrThrow(_stmt, "sortIndex")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsPriority: Int = getColumnIndexOrThrow(_stmt, "isPriority")
        val _result: MutableList<NodeEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: NodeEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpParentId: String?
          if (_stmt.isNull(_columnIndexOfParentId)) {
            _tmpParentId = null
          } else {
            _tmpParentId = _stmt.getText(_columnIndexOfParentId)
          }
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCollapsed: Int
          _tmpCollapsed = _stmt.getLong(_columnIndexOfCollapsed).toInt()
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpSortIndex: Int
          _tmpSortIndex = _stmt.getLong(_columnIndexOfSortIndex).toInt()
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsPriority: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPriority).toInt()
          _tmpIsPriority = _tmp != 0
          _item =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex,_tmpStatus,_tmpIsPriority)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeNodes(): Flow<List<NodeEntity>> {
    val _sql: String = "SELECT * FROM node ORDER BY sortIndex"
    return createFlow(__db, false, arrayOf("node")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfParentId: Int = getColumnIndexOrThrow(_stmt, "parentId")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCollapsed: Int = getColumnIndexOrThrow(_stmt, "collapsed")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSortIndex: Int = getColumnIndexOrThrow(_stmt, "sortIndex")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsPriority: Int = getColumnIndexOrThrow(_stmt, "isPriority")
        val _result: MutableList<NodeEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: NodeEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpParentId: String?
          if (_stmt.isNull(_columnIndexOfParentId)) {
            _tmpParentId = null
          } else {
            _tmpParentId = _stmt.getText(_columnIndexOfParentId)
          }
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCollapsed: Int
          _tmpCollapsed = _stmt.getLong(_columnIndexOfCollapsed).toInt()
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpSortIndex: Int
          _tmpSortIndex = _stmt.getLong(_columnIndexOfSortIndex).toInt()
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsPriority: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPriority).toInt()
          _tmpIsPriority = _tmp != 0
          _item =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex,_tmpStatus,_tmpIsPriority)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun nodeById(id: String): NodeEntity? {
    val _sql: String = "SELECT * FROM node WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfParentId: Int = getColumnIndexOrThrow(_stmt, "parentId")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCollapsed: Int = getColumnIndexOrThrow(_stmt, "collapsed")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfSortIndex: Int = getColumnIndexOrThrow(_stmt, "sortIndex")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsPriority: Int = getColumnIndexOrThrow(_stmt, "isPriority")
        val _result: NodeEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpParentId: String?
          if (_stmt.isNull(_columnIndexOfParentId)) {
            _tmpParentId = null
          } else {
            _tmpParentId = _stmt.getText(_columnIndexOfParentId)
          }
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCollapsed: Int
          _tmpCollapsed = _stmt.getLong(_columnIndexOfCollapsed).toInt()
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpSortIndex: Int
          _tmpSortIndex = _stmt.getLong(_columnIndexOfSortIndex).toInt()
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsPriority: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPriority).toInt()
          _tmpIsPriority = _tmp != 0
          _result =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex,_tmpStatus,_tmpIsPriority)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun nodeCount(): Int {
    val _sql: String = "SELECT COUNT(*) FROM node"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun allArrangements(): List<ArrangementEntity> {
    val _sql: String = "SELECT * FROM arrangement ORDER BY date, slot, createdAt"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfSlot: Int = getColumnIndexOrThrow(_stmt, "slot")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfScore: Int = getColumnIndexOrThrow(_stmt, "score")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfIsProgress: Int = getColumnIndexOrThrow(_stmt, "isProgress")
        val _columnIndexOfRecord: Int = getColumnIndexOrThrow(_stmt, "record")
        val _columnIndexOfSourcePath: Int = getColumnIndexOrThrow(_stmt, "sourcePath")
        val _columnIndexOfSourceRecurrenceId: Int = getColumnIndexOrThrow(_stmt,
            "sourceRecurrenceId")
        val _columnIndexOfReminderWaitingSinceBefore: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSinceBefore")
        val _result: MutableList<ArrangementEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ArrangementEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpSlot: String
          _tmpSlot = _stmt.getText(_columnIndexOfSlot)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpScore: Int?
          if (_stmt.isNull(_columnIndexOfScore)) {
            _tmpScore = null
          } else {
            _tmpScore = _stmt.getLong(_columnIndexOfScore).toInt()
          }
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpIsProgress: Int
          _tmpIsProgress = _stmt.getLong(_columnIndexOfIsProgress).toInt()
          val _tmpRecord: String
          _tmpRecord = _stmt.getText(_columnIndexOfRecord)
          val _tmpSourcePath: String
          _tmpSourcePath = _stmt.getText(_columnIndexOfSourcePath)
          val _tmpSourceRecurrenceId: String?
          if (_stmt.isNull(_columnIndexOfSourceRecurrenceId)) {
            _tmpSourceRecurrenceId = null
          } else {
            _tmpSourceRecurrenceId = _stmt.getText(_columnIndexOfSourceRecurrenceId)
          }
          val _tmpReminderWaitingSinceBefore: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSinceBefore)) {
            _tmpReminderWaitingSinceBefore = null
          } else {
            _tmpReminderWaitingSinceBefore = _stmt.getText(_columnIndexOfReminderWaitingSinceBefore)
          }
          _item =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt,_tmpIsProgress,_tmpRecord,_tmpSourcePath,_tmpSourceRecurrenceId,_tmpReminderWaitingSinceBefore)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeArrangements(): Flow<List<ArrangementEntity>> {
    val _sql: String = "SELECT * FROM arrangement ORDER BY date, slot, createdAt"
    return createFlow(__db, false, arrayOf("arrangement")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfSlot: Int = getColumnIndexOrThrow(_stmt, "slot")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfScore: Int = getColumnIndexOrThrow(_stmt, "score")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfIsProgress: Int = getColumnIndexOrThrow(_stmt, "isProgress")
        val _columnIndexOfRecord: Int = getColumnIndexOrThrow(_stmt, "record")
        val _columnIndexOfSourcePath: Int = getColumnIndexOrThrow(_stmt, "sourcePath")
        val _columnIndexOfSourceRecurrenceId: Int = getColumnIndexOrThrow(_stmt,
            "sourceRecurrenceId")
        val _columnIndexOfReminderWaitingSinceBefore: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSinceBefore")
        val _result: MutableList<ArrangementEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ArrangementEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpSlot: String
          _tmpSlot = _stmt.getText(_columnIndexOfSlot)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpScore: Int?
          if (_stmt.isNull(_columnIndexOfScore)) {
            _tmpScore = null
          } else {
            _tmpScore = _stmt.getLong(_columnIndexOfScore).toInt()
          }
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpIsProgress: Int
          _tmpIsProgress = _stmt.getLong(_columnIndexOfIsProgress).toInt()
          val _tmpRecord: String
          _tmpRecord = _stmt.getText(_columnIndexOfRecord)
          val _tmpSourcePath: String
          _tmpSourcePath = _stmt.getText(_columnIndexOfSourcePath)
          val _tmpSourceRecurrenceId: String?
          if (_stmt.isNull(_columnIndexOfSourceRecurrenceId)) {
            _tmpSourceRecurrenceId = null
          } else {
            _tmpSourceRecurrenceId = _stmt.getText(_columnIndexOfSourceRecurrenceId)
          }
          val _tmpReminderWaitingSinceBefore: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSinceBefore)) {
            _tmpReminderWaitingSinceBefore = null
          } else {
            _tmpReminderWaitingSinceBefore = _stmt.getText(_columnIndexOfReminderWaitingSinceBefore)
          }
          _item =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt,_tmpIsProgress,_tmpRecord,_tmpSourcePath,_tmpSourceRecurrenceId,_tmpReminderWaitingSinceBefore)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun arrangementById(id: String): ArrangementEntity? {
    val _sql: String = "SELECT * FROM arrangement WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfSlot: Int = getColumnIndexOrThrow(_stmt, "slot")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfScore: Int = getColumnIndexOrThrow(_stmt, "score")
        val _columnIndexOfCompletedAt: Int = getColumnIndexOrThrow(_stmt, "completedAt")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfIsProgress: Int = getColumnIndexOrThrow(_stmt, "isProgress")
        val _columnIndexOfRecord: Int = getColumnIndexOrThrow(_stmt, "record")
        val _columnIndexOfSourcePath: Int = getColumnIndexOrThrow(_stmt, "sourcePath")
        val _columnIndexOfSourceRecurrenceId: Int = getColumnIndexOrThrow(_stmt,
            "sourceRecurrenceId")
        val _columnIndexOfReminderWaitingSinceBefore: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSinceBefore")
        val _result: ArrangementEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpSlot: String
          _tmpSlot = _stmt.getText(_columnIndexOfSlot)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpScore: Int?
          if (_stmt.isNull(_columnIndexOfScore)) {
            _tmpScore = null
          } else {
            _tmpScore = _stmt.getLong(_columnIndexOfScore).toInt()
          }
          val _tmpCompletedAt: String?
          if (_stmt.isNull(_columnIndexOfCompletedAt)) {
            _tmpCompletedAt = null
          } else {
            _tmpCompletedAt = _stmt.getText(_columnIndexOfCompletedAt)
          }
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpIsProgress: Int
          _tmpIsProgress = _stmt.getLong(_columnIndexOfIsProgress).toInt()
          val _tmpRecord: String
          _tmpRecord = _stmt.getText(_columnIndexOfRecord)
          val _tmpSourcePath: String
          _tmpSourcePath = _stmt.getText(_columnIndexOfSourcePath)
          val _tmpSourceRecurrenceId: String?
          if (_stmt.isNull(_columnIndexOfSourceRecurrenceId)) {
            _tmpSourceRecurrenceId = null
          } else {
            _tmpSourceRecurrenceId = _stmt.getText(_columnIndexOfSourceRecurrenceId)
          }
          val _tmpReminderWaitingSinceBefore: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSinceBefore)) {
            _tmpReminderWaitingSinceBefore = null
          } else {
            _tmpReminderWaitingSinceBefore = _stmt.getText(_columnIndexOfReminderWaitingSinceBefore)
          }
          _result =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt,_tmpIsProgress,_tmpRecord,_tmpSourcePath,_tmpSourceRecurrenceId,_tmpReminderWaitingSinceBefore)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun allSpends(): List<SpendEntity> {
    val _sql: String = "SELECT * FROM spend ORDER BY date, createdAt"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfNote: Int = getColumnIndexOrThrow(_stmt, "note")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _result: MutableList<SpendEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SpendEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpAmount: Int
          _tmpAmount = _stmt.getLong(_columnIndexOfAmount).toInt()
          val _tmpNote: String
          _tmpNote = _stmt.getText(_columnIndexOfNote)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          _item = SpendEntity(_tmpId,_tmpDate,_tmpAmount,_tmpNote,_tmpCreatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeSpends(): Flow<List<SpendEntity>> {
    val _sql: String = "SELECT * FROM spend ORDER BY date, createdAt"
    return createFlow(__db, false, arrayOf("spend")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfDate: Int = getColumnIndexOrThrow(_stmt, "date")
        val _columnIndexOfAmount: Int = getColumnIndexOrThrow(_stmt, "amount")
        val _columnIndexOfNote: Int = getColumnIndexOrThrow(_stmt, "note")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _result: MutableList<SpendEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SpendEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpDate: String
          _tmpDate = _stmt.getText(_columnIndexOfDate)
          val _tmpAmount: Int
          _tmpAmount = _stmt.getLong(_columnIndexOfAmount).toInt()
          val _tmpNote: String
          _tmpNote = _stmt.getText(_columnIndexOfNote)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          _item = SpendEntity(_tmpId,_tmpDate,_tmpAmount,_tmpNote,_tmpCreatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun allNameUses(): List<NameUseEntity> {
    val _sql: String = "SELECT * FROM name_use ORDER BY count DESC, lastUsedAt DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCount: Int = getColumnIndexOrThrow(_stmt, "count")
        val _columnIndexOfLastUsedAt: Int = getColumnIndexOrThrow(_stmt, "lastUsedAt")
        val _result: MutableList<NameUseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: NameUseEntity
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCount: Int
          _tmpCount = _stmt.getLong(_columnIndexOfCount).toInt()
          val _tmpLastUsedAt: String
          _tmpLastUsedAt = _stmt.getText(_columnIndexOfLastUsedAt)
          _item = NameUseEntity(_tmpName,_tmpCount,_tmpLastUsedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeNameUses(): Flow<List<NameUseEntity>> {
    val _sql: String = "SELECT * FROM name_use ORDER BY count DESC, lastUsedAt DESC"
    return createFlow(__db, false, arrayOf("name_use")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCount: Int = getColumnIndexOrThrow(_stmt, "count")
        val _columnIndexOfLastUsedAt: Int = getColumnIndexOrThrow(_stmt, "lastUsedAt")
        val _result: MutableList<NameUseEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: NameUseEntity
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCount: Int
          _tmpCount = _stmt.getLong(_columnIndexOfCount).toInt()
          val _tmpLastUsedAt: String
          _tmpLastUsedAt = _stmt.getText(_columnIndexOfLastUsedAt)
          _item = NameUseEntity(_tmpName,_tmpCount,_tmpLastUsedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun nameUse(name: String): NameUseEntity? {
    val _sql: String = "SELECT * FROM name_use WHERE name = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, name)
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCount: Int = getColumnIndexOrThrow(_stmt, "count")
        val _columnIndexOfLastUsedAt: Int = getColumnIndexOrThrow(_stmt, "lastUsedAt")
        val _result: NameUseEntity?
        if (_stmt.step()) {
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCount: Int
          _tmpCount = _stmt.getLong(_columnIndexOfCount).toInt()
          val _tmpLastUsedAt: String
          _tmpLastUsedAt = _stmt.getText(_columnIndexOfLastUsedAt)
          _result = NameUseEntity(_tmpName,_tmpCount,_tmpLastUsedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun allRecurrences(): List<RecurrenceEntity> {
    val _sql: String = "SELECT * FROM recurrence ORDER BY updatedAt DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfIntervalCount: Int = getColumnIndexOrThrow(_stmt, "intervalCount")
        val _columnIndexOfIntervalUnit: Int = getColumnIndexOrThrow(_stmt, "intervalUnit")
        val _columnIndexOfWeekdays: Int = getColumnIndexOrThrow(_stmt, "weekdays")
        val _columnIndexOfMonthDays: Int = getColumnIndexOrThrow(_stmt, "monthDays")
        val _columnIndexOfMonths: Int = getColumnIndexOrThrow(_stmt, "months")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _columnIndexOfLastReminderAnchorDate: Int = getColumnIndexOrThrow(_stmt,
            "lastReminderAnchorDate")
        val _columnIndexOfIsPaused: Int = getColumnIndexOrThrow(_stmt, "isPaused")
        val _columnIndexOfReminderAnchorSource: Int = getColumnIndexOrThrow(_stmt,
            "reminderAnchorSource")
        val _columnIndexOfReminderWaitingSince: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSince")
        val _columnIndexOfReminderResetPending: Int = getColumnIndexOrThrow(_stmt,
            "reminderResetPending")
        val _columnIndexOfReminderWaitingUnknown: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingUnknown")
        val _result: MutableList<RecurrenceEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RecurrenceEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpIntervalCount: Int
          _tmpIntervalCount = _stmt.getLong(_columnIndexOfIntervalCount).toInt()
          val _tmpIntervalUnit: String
          _tmpIntervalUnit = _stmt.getText(_columnIndexOfIntervalUnit)
          val _tmpWeekdays: String
          _tmpWeekdays = _stmt.getText(_columnIndexOfWeekdays)
          val _tmpMonthDays: String
          _tmpMonthDays = _stmt.getText(_columnIndexOfMonthDays)
          val _tmpMonths: String
          _tmpMonths = _stmt.getText(_columnIndexOfMonths)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          val _tmpLastReminderAnchorDate: String?
          if (_stmt.isNull(_columnIndexOfLastReminderAnchorDate)) {
            _tmpLastReminderAnchorDate = null
          } else {
            _tmpLastReminderAnchorDate = _stmt.getText(_columnIndexOfLastReminderAnchorDate)
          }
          val _tmpIsPaused: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPaused).toInt()
          _tmpIsPaused = _tmp != 0
          val _tmpReminderAnchorSource: String?
          if (_stmt.isNull(_columnIndexOfReminderAnchorSource)) {
            _tmpReminderAnchorSource = null
          } else {
            _tmpReminderAnchorSource = _stmt.getText(_columnIndexOfReminderAnchorSource)
          }
          val _tmpReminderWaitingSince: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSince)) {
            _tmpReminderWaitingSince = null
          } else {
            _tmpReminderWaitingSince = _stmt.getText(_columnIndexOfReminderWaitingSince)
          }
          val _tmpReminderResetPending: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfReminderResetPending).toInt()
          _tmpReminderResetPending = _tmp_1 != 0
          val _tmpReminderWaitingUnknown: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfReminderWaitingUnknown).toInt()
          _tmpReminderWaitingUnknown = _tmp_2 != 0
          _item =
              RecurrenceEntity(_tmpId,_tmpTitle,_tmpNodeId,_tmpKind,_tmpIntervalCount,_tmpIntervalUnit,_tmpWeekdays,_tmpMonthDays,_tmpMonths,_tmpCreatedAt,_tmpUpdatedAt,_tmpLastReminderAnchorDate,_tmpIsPaused,_tmpReminderAnchorSource,_tmpReminderWaitingSince,_tmpReminderResetPending,_tmpReminderWaitingUnknown)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRecurrences(): Flow<List<RecurrenceEntity>> {
    val _sql: String = "SELECT * FROM recurrence ORDER BY updatedAt DESC"
    return createFlow(__db, false, arrayOf("recurrence")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfIntervalCount: Int = getColumnIndexOrThrow(_stmt, "intervalCount")
        val _columnIndexOfIntervalUnit: Int = getColumnIndexOrThrow(_stmt, "intervalUnit")
        val _columnIndexOfWeekdays: Int = getColumnIndexOrThrow(_stmt, "weekdays")
        val _columnIndexOfMonthDays: Int = getColumnIndexOrThrow(_stmt, "monthDays")
        val _columnIndexOfMonths: Int = getColumnIndexOrThrow(_stmt, "months")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _columnIndexOfLastReminderAnchorDate: Int = getColumnIndexOrThrow(_stmt,
            "lastReminderAnchorDate")
        val _columnIndexOfIsPaused: Int = getColumnIndexOrThrow(_stmt, "isPaused")
        val _columnIndexOfReminderAnchorSource: Int = getColumnIndexOrThrow(_stmt,
            "reminderAnchorSource")
        val _columnIndexOfReminderWaitingSince: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSince")
        val _columnIndexOfReminderResetPending: Int = getColumnIndexOrThrow(_stmt,
            "reminderResetPending")
        val _columnIndexOfReminderWaitingUnknown: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingUnknown")
        val _result: MutableList<RecurrenceEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RecurrenceEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpIntervalCount: Int
          _tmpIntervalCount = _stmt.getLong(_columnIndexOfIntervalCount).toInt()
          val _tmpIntervalUnit: String
          _tmpIntervalUnit = _stmt.getText(_columnIndexOfIntervalUnit)
          val _tmpWeekdays: String
          _tmpWeekdays = _stmt.getText(_columnIndexOfWeekdays)
          val _tmpMonthDays: String
          _tmpMonthDays = _stmt.getText(_columnIndexOfMonthDays)
          val _tmpMonths: String
          _tmpMonths = _stmt.getText(_columnIndexOfMonths)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          val _tmpLastReminderAnchorDate: String?
          if (_stmt.isNull(_columnIndexOfLastReminderAnchorDate)) {
            _tmpLastReminderAnchorDate = null
          } else {
            _tmpLastReminderAnchorDate = _stmt.getText(_columnIndexOfLastReminderAnchorDate)
          }
          val _tmpIsPaused: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPaused).toInt()
          _tmpIsPaused = _tmp != 0
          val _tmpReminderAnchorSource: String?
          if (_stmt.isNull(_columnIndexOfReminderAnchorSource)) {
            _tmpReminderAnchorSource = null
          } else {
            _tmpReminderAnchorSource = _stmt.getText(_columnIndexOfReminderAnchorSource)
          }
          val _tmpReminderWaitingSince: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSince)) {
            _tmpReminderWaitingSince = null
          } else {
            _tmpReminderWaitingSince = _stmt.getText(_columnIndexOfReminderWaitingSince)
          }
          val _tmpReminderResetPending: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfReminderResetPending).toInt()
          _tmpReminderResetPending = _tmp_1 != 0
          val _tmpReminderWaitingUnknown: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfReminderWaitingUnknown).toInt()
          _tmpReminderWaitingUnknown = _tmp_2 != 0
          _item =
              RecurrenceEntity(_tmpId,_tmpTitle,_tmpNodeId,_tmpKind,_tmpIntervalCount,_tmpIntervalUnit,_tmpWeekdays,_tmpMonthDays,_tmpMonths,_tmpCreatedAt,_tmpUpdatedAt,_tmpLastReminderAnchorDate,_tmpIsPaused,_tmpReminderAnchorSource,_tmpReminderWaitingSince,_tmpReminderResetPending,_tmpReminderWaitingUnknown)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun recurrence(id: String): RecurrenceEntity? {
    val _sql: String = "SELECT * FROM recurrence WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfIntervalCount: Int = getColumnIndexOrThrow(_stmt, "intervalCount")
        val _columnIndexOfIntervalUnit: Int = getColumnIndexOrThrow(_stmt, "intervalUnit")
        val _columnIndexOfWeekdays: Int = getColumnIndexOrThrow(_stmt, "weekdays")
        val _columnIndexOfMonthDays: Int = getColumnIndexOrThrow(_stmt, "monthDays")
        val _columnIndexOfMonths: Int = getColumnIndexOrThrow(_stmt, "months")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _columnIndexOfLastReminderAnchorDate: Int = getColumnIndexOrThrow(_stmt,
            "lastReminderAnchorDate")
        val _columnIndexOfIsPaused: Int = getColumnIndexOrThrow(_stmt, "isPaused")
        val _columnIndexOfReminderAnchorSource: Int = getColumnIndexOrThrow(_stmt,
            "reminderAnchorSource")
        val _columnIndexOfReminderWaitingSince: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSince")
        val _columnIndexOfReminderResetPending: Int = getColumnIndexOrThrow(_stmt,
            "reminderResetPending")
        val _columnIndexOfReminderWaitingUnknown: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingUnknown")
        val _result: RecurrenceEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpIntervalCount: Int
          _tmpIntervalCount = _stmt.getLong(_columnIndexOfIntervalCount).toInt()
          val _tmpIntervalUnit: String
          _tmpIntervalUnit = _stmt.getText(_columnIndexOfIntervalUnit)
          val _tmpWeekdays: String
          _tmpWeekdays = _stmt.getText(_columnIndexOfWeekdays)
          val _tmpMonthDays: String
          _tmpMonthDays = _stmt.getText(_columnIndexOfMonthDays)
          val _tmpMonths: String
          _tmpMonths = _stmt.getText(_columnIndexOfMonths)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          val _tmpLastReminderAnchorDate: String?
          if (_stmt.isNull(_columnIndexOfLastReminderAnchorDate)) {
            _tmpLastReminderAnchorDate = null
          } else {
            _tmpLastReminderAnchorDate = _stmt.getText(_columnIndexOfLastReminderAnchorDate)
          }
          val _tmpIsPaused: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPaused).toInt()
          _tmpIsPaused = _tmp != 0
          val _tmpReminderAnchorSource: String?
          if (_stmt.isNull(_columnIndexOfReminderAnchorSource)) {
            _tmpReminderAnchorSource = null
          } else {
            _tmpReminderAnchorSource = _stmt.getText(_columnIndexOfReminderAnchorSource)
          }
          val _tmpReminderWaitingSince: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSince)) {
            _tmpReminderWaitingSince = null
          } else {
            _tmpReminderWaitingSince = _stmt.getText(_columnIndexOfReminderWaitingSince)
          }
          val _tmpReminderResetPending: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfReminderResetPending).toInt()
          _tmpReminderResetPending = _tmp_1 != 0
          val _tmpReminderWaitingUnknown: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfReminderWaitingUnknown).toInt()
          _tmpReminderWaitingUnknown = _tmp_2 != 0
          _result =
              RecurrenceEntity(_tmpId,_tmpTitle,_tmpNodeId,_tmpKind,_tmpIntervalCount,_tmpIntervalUnit,_tmpWeekdays,_tmpMonthDays,_tmpMonths,_tmpCreatedAt,_tmpUpdatedAt,_tmpLastReminderAnchorDate,_tmpIsPaused,_tmpReminderAnchorSource,_tmpReminderWaitingSince,_tmpReminderResetPending,_tmpReminderWaitingUnknown)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun recurrenceForNode(nodeId: String): RecurrenceEntity? {
    val _sql: String = "SELECT * FROM recurrence WHERE nodeId = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, nodeId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfNodeId: Int = getColumnIndexOrThrow(_stmt, "nodeId")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfIntervalCount: Int = getColumnIndexOrThrow(_stmt, "intervalCount")
        val _columnIndexOfIntervalUnit: Int = getColumnIndexOrThrow(_stmt, "intervalUnit")
        val _columnIndexOfWeekdays: Int = getColumnIndexOrThrow(_stmt, "weekdays")
        val _columnIndexOfMonthDays: Int = getColumnIndexOrThrow(_stmt, "monthDays")
        val _columnIndexOfMonths: Int = getColumnIndexOrThrow(_stmt, "months")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _columnIndexOfLastReminderAnchorDate: Int = getColumnIndexOrThrow(_stmt,
            "lastReminderAnchorDate")
        val _columnIndexOfIsPaused: Int = getColumnIndexOrThrow(_stmt, "isPaused")
        val _columnIndexOfReminderAnchorSource: Int = getColumnIndexOrThrow(_stmt,
            "reminderAnchorSource")
        val _columnIndexOfReminderWaitingSince: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingSince")
        val _columnIndexOfReminderResetPending: Int = getColumnIndexOrThrow(_stmt,
            "reminderResetPending")
        val _columnIndexOfReminderWaitingUnknown: Int = getColumnIndexOrThrow(_stmt,
            "reminderWaitingUnknown")
        val _result: RecurrenceEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpNodeId: String?
          if (_stmt.isNull(_columnIndexOfNodeId)) {
            _tmpNodeId = null
          } else {
            _tmpNodeId = _stmt.getText(_columnIndexOfNodeId)
          }
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpIntervalCount: Int
          _tmpIntervalCount = _stmt.getLong(_columnIndexOfIntervalCount).toInt()
          val _tmpIntervalUnit: String
          _tmpIntervalUnit = _stmt.getText(_columnIndexOfIntervalUnit)
          val _tmpWeekdays: String
          _tmpWeekdays = _stmt.getText(_columnIndexOfWeekdays)
          val _tmpMonthDays: String
          _tmpMonthDays = _stmt.getText(_columnIndexOfMonthDays)
          val _tmpMonths: String
          _tmpMonths = _stmt.getText(_columnIndexOfMonths)
          val _tmpCreatedAt: String
          _tmpCreatedAt = _stmt.getText(_columnIndexOfCreatedAt)
          val _tmpUpdatedAt: String
          _tmpUpdatedAt = _stmt.getText(_columnIndexOfUpdatedAt)
          val _tmpLastReminderAnchorDate: String?
          if (_stmt.isNull(_columnIndexOfLastReminderAnchorDate)) {
            _tmpLastReminderAnchorDate = null
          } else {
            _tmpLastReminderAnchorDate = _stmt.getText(_columnIndexOfLastReminderAnchorDate)
          }
          val _tmpIsPaused: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsPaused).toInt()
          _tmpIsPaused = _tmp != 0
          val _tmpReminderAnchorSource: String?
          if (_stmt.isNull(_columnIndexOfReminderAnchorSource)) {
            _tmpReminderAnchorSource = null
          } else {
            _tmpReminderAnchorSource = _stmt.getText(_columnIndexOfReminderAnchorSource)
          }
          val _tmpReminderWaitingSince: String?
          if (_stmt.isNull(_columnIndexOfReminderWaitingSince)) {
            _tmpReminderWaitingSince = null
          } else {
            _tmpReminderWaitingSince = _stmt.getText(_columnIndexOfReminderWaitingSince)
          }
          val _tmpReminderResetPending: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfReminderResetPending).toInt()
          _tmpReminderResetPending = _tmp_1 != 0
          val _tmpReminderWaitingUnknown: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfReminderWaitingUnknown).toInt()
          _tmpReminderWaitingUnknown = _tmp_2 != 0
          _result =
              RecurrenceEntity(_tmpId,_tmpTitle,_tmpNodeId,_tmpKind,_tmpIntervalCount,_tmpIntervalUnit,_tmpWeekdays,_tmpMonthDays,_tmpMonths,_tmpCreatedAt,_tmpUpdatedAt,_tmpLastReminderAnchorDate,_tmpIsPaused,_tmpReminderAnchorSource,_tmpReminderWaitingSince,_tmpReminderResetPending,_tmpReminderWaitingUnknown)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearPolicies() {
    val _sql: String = "DELETE FROM slot_score_policy"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun removeSuppression(key: String) {
    val _sql: String = "DELETE FROM history_suppression WHERE scopeKey = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, key)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearSuppressions() {
    val _sql: String = "DELETE FROM history_suppression"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun removeMembers(key: String) {
    val _sql: String = "DELETE FROM history_suppression_member WHERE scopeKey = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, key)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearMembers() {
    val _sql: String = "DELETE FROM history_suppression_member"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearExpansions() {
    val _sql: String = "DELETE FROM history_expansion"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun changed() {
    val _sql: String = "UPDATE dataset_meta SET revision = revision + 1 WHERE id = 1"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearArrangements() {
    val _sql: String = "DELETE FROM arrangement"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearNodes() {
    val _sql: String = "DELETE FROM node"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearSpends() {
    val _sql: String = "DELETE FROM spend"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearNames() {
    val _sql: String = "DELETE FROM name_use"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearRecurrences() {
    val _sql: String = "DELETE FROM recurrence"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteCompletions(ids: List<String>) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("DELETE FROM node_completion WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearCompletions() {
    val _sql: String = "DELETE FROM node_completion"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateNodeCollapsed(id: String, collapsed: Int): Int {
    val _sql: String = "UPDATE node SET collapsed = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, collapsed.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, id)
        _stmt.step()
        getTotalChangedRows(_connection)
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateNodePriority(id: String, priority: Boolean): Int {
    val _sql: String = "UPDATE node SET isPriority = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (priority) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, id)
        _stmt.step()
        getTotalChangedRows(_connection)
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteNodes(ids: List<String>) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("DELETE FROM node WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteArrangements(ids: List<String>) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("DELETE FROM arrangement WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteSpend(id: String) {
    val _sql: String = "DELETE FROM spend WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteNameUse(name: String) {
    val _sql: String = "DELETE FROM name_use WHERE name = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, name)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun trimNameUse() {
    val _sql: String =
        "DELETE FROM name_use WHERE name NOT IN (SELECT name FROM name_use ORDER BY count DESC, lastUsedAt DESC LIMIT 40)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteRecurrence(id: String) {
    val _sql: String = "DELETE FROM recurrence WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteRecurrenceForNode(nodeId: String) {
    val _sql: String = "DELETE FROM recurrence WHERE nodeId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, nodeId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
