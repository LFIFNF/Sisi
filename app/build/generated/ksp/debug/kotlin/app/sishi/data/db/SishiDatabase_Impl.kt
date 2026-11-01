package app.sishi.`data`.db

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class SishiDatabase_Impl : SishiDatabase() {
  private val _sishiDao: Lazy<SishiDao> = lazy {
    SishiDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(15,
        "20eb4ff58b05a31d9df9ab4017fb52ec", "4ceaaf7a14dab2952ea97b9db34ed751") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `node` (`id` TEXT NOT NULL, `parentId` TEXT, `name` TEXT NOT NULL, `collapsed` INTEGER NOT NULL, `completedAt` TEXT, `createdAt` TEXT NOT NULL, `sortIndex` INTEGER NOT NULL, `status` TEXT NOT NULL DEFAULT 'ACTIVE', `isPriority` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `arrangement` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `slot` TEXT NOT NULL, `title` TEXT NOT NULL, `nodeId` TEXT, `score` INTEGER, `completedAt` TEXT, `createdAt` TEXT NOT NULL, `isProgress` INTEGER NOT NULL, `record` TEXT NOT NULL DEFAULT '', `sourcePath` TEXT NOT NULL DEFAULT '', `sourceRecurrenceId` TEXT, `reminderWaitingSinceBefore` TEXT DEFAULT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `spend` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` TEXT NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `name_use` (`name` TEXT NOT NULL, `count` INTEGER NOT NULL, `lastUsedAt` TEXT NOT NULL, PRIMARY KEY(`name`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `recurrence` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `nodeId` TEXT, `kind` TEXT NOT NULL, `intervalCount` INTEGER NOT NULL DEFAULT 1, `intervalUnit` TEXT NOT NULL DEFAULT 'DAY', `weekdays` TEXT NOT NULL DEFAULT '', `monthDays` TEXT NOT NULL DEFAULT '', `months` TEXT NOT NULL DEFAULT '', `createdAt` TEXT NOT NULL, `updatedAt` TEXT NOT NULL, `lastReminderAnchorDate` TEXT DEFAULT NULL, `isPaused` INTEGER NOT NULL DEFAULT 0, `reminderAnchorSource` TEXT DEFAULT NULL, `reminderWaitingSince` TEXT DEFAULT NULL, `reminderResetPending` INTEGER NOT NULL DEFAULT 0, `reminderWaitingUnknown` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_recurrence_nodeId` ON `recurrence` (`nodeId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `mode_settings` (`id` INTEGER NOT NULL, `widgetFontPercent` INTEGER NOT NULL, `widgetBaseSp` INTEGER NOT NULL, `nightBelongsToPrevious` INTEGER NOT NULL, `autoBackupEnabled` INTEGER NOT NULL, `recordScoringEnabled` INTEGER NOT NULL DEFAULT 0, `singleSlotScoreLimitEnabled` INTEGER NOT NULL DEFAULT 0, `priorityHighlight` TEXT NOT NULL DEFAULT 'GREEN', PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `dataset_meta` (`id` INTEGER NOT NULL, `revision` INTEGER NOT NULL, `settingsInitialized` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `slot_score_policy` (`date` TEXT NOT NULL, `slot` TEXT NOT NULL, `rule` TEXT NOT NULL, PRIMARY KEY(`date`, `slot`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `history_suppression` (`scopeKey` TEXT NOT NULL, `scopeType` TEXT NOT NULL, `scopeValue` TEXT NOT NULL, `state` TEXT NOT NULL, `labelSnapshot` TEXT NOT NULL, `hiddenAt` TEXT NOT NULL, `updatedAt` TEXT NOT NULL, PRIMARY KEY(`scopeKey`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `history_suppression_member` (`scopeKey` TEXT NOT NULL, `memberType` TEXT NOT NULL, `memberId` TEXT NOT NULL, PRIMARY KEY(`scopeKey`, `memberType`, `memberId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `history_expansion` (`rowKey` TEXT NOT NULL, `expanded` INTEGER NOT NULL, `updatedAt` TEXT NOT NULL, PRIMARY KEY(`rowKey`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `node_completion` (`id` TEXT NOT NULL, `nodeId` TEXT NOT NULL, `name` TEXT NOT NULL, `date` TEXT NOT NULL, `completedAt` TEXT, `createdAt` TEXT NOT NULL, `sourcePath` TEXT NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '20eb4ff58b05a31d9df9ab4017fb52ec')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `node`")
        connection.execSQL("DROP TABLE IF EXISTS `arrangement`")
        connection.execSQL("DROP TABLE IF EXISTS `spend`")
        connection.execSQL("DROP TABLE IF EXISTS `name_use`")
        connection.execSQL("DROP TABLE IF EXISTS `recurrence`")
        connection.execSQL("DROP TABLE IF EXISTS `mode_settings`")
        connection.execSQL("DROP TABLE IF EXISTS `dataset_meta`")
        connection.execSQL("DROP TABLE IF EXISTS `slot_score_policy`")
        connection.execSQL("DROP TABLE IF EXISTS `history_suppression`")
        connection.execSQL("DROP TABLE IF EXISTS `history_suppression_member`")
        connection.execSQL("DROP TABLE IF EXISTS `history_expansion`")
        connection.execSQL("DROP TABLE IF EXISTS `node_completion`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection):
          RoomOpenDelegate.ValidationResult {
        val _columnsNode: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsNode.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("parentId", TableInfo.Column("parentId", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("collapsed", TableInfo.Column("collapsed", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("completedAt", TableInfo.Column("completedAt", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("createdAt", TableInfo.Column("createdAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("sortIndex", TableInfo.Column("sortIndex", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("status", TableInfo.Column("status", "TEXT", true, 0, "'ACTIVE'",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNode.put("isPriority", TableInfo.Column("isPriority", "INTEGER", true, 0, "0",
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysNode: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesNode: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoNode: TableInfo = TableInfo("node", _columnsNode, _foreignKeysNode, _indicesNode)
        val _existingNode: TableInfo = read(connection, "node")
        if (!_infoNode.equals(_existingNode)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |node(app.sishi.data.db.NodeEntity).
              | Expected:
              |""".trimMargin() + _infoNode + """
              |
              | Found:
              |""".trimMargin() + _existingNode)
        }
        val _columnsArrangement: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsArrangement.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("date", TableInfo.Column("date", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("slot", TableInfo.Column("slot", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("title", TableInfo.Column("title", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("nodeId", TableInfo.Column("nodeId", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("score", TableInfo.Column("score", "INTEGER", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("completedAt", TableInfo.Column("completedAt", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("createdAt", TableInfo.Column("createdAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("isProgress", TableInfo.Column("isProgress", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("record", TableInfo.Column("record", "TEXT", true, 0, "''",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("sourcePath", TableInfo.Column("sourcePath", "TEXT", true, 0, "''",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("sourceRecurrenceId", TableInfo.Column("sourceRecurrenceId", "TEXT",
            false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsArrangement.put("reminderWaitingSinceBefore",
            TableInfo.Column("reminderWaitingSinceBefore", "TEXT", false, 0, "NULL",
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysArrangement: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesArrangement: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoArrangement: TableInfo = TableInfo("arrangement", _columnsArrangement,
            _foreignKeysArrangement, _indicesArrangement)
        val _existingArrangement: TableInfo = read(connection, "arrangement")
        if (!_infoArrangement.equals(_existingArrangement)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |arrangement(app.sishi.data.db.ArrangementEntity).
              | Expected:
              |""".trimMargin() + _infoArrangement + """
              |
              | Found:
              |""".trimMargin() + _existingArrangement)
        }
        val _columnsSpend: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsSpend.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSpend.put("date", TableInfo.Column("date", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSpend.put("amount", TableInfo.Column("amount", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSpend.put("note", TableInfo.Column("note", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSpend.put("createdAt", TableInfo.Column("createdAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysSpend: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesSpend: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoSpend: TableInfo = TableInfo("spend", _columnsSpend, _foreignKeysSpend,
            _indicesSpend)
        val _existingSpend: TableInfo = read(connection, "spend")
        if (!_infoSpend.equals(_existingSpend)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |spend(app.sishi.data.db.SpendEntity).
              | Expected:
              |""".trimMargin() + _infoSpend + """
              |
              | Found:
              |""".trimMargin() + _existingSpend)
        }
        val _columnsNameUse: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsNameUse.put("name", TableInfo.Column("name", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNameUse.put("count", TableInfo.Column("count", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNameUse.put("lastUsedAt", TableInfo.Column("lastUsedAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysNameUse: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesNameUse: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoNameUse: TableInfo = TableInfo("name_use", _columnsNameUse, _foreignKeysNameUse,
            _indicesNameUse)
        val _existingNameUse: TableInfo = read(connection, "name_use")
        if (!_infoNameUse.equals(_existingNameUse)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |name_use(app.sishi.data.db.NameUseEntity).
              | Expected:
              |""".trimMargin() + _infoNameUse + """
              |
              | Found:
              |""".trimMargin() + _existingNameUse)
        }
        val _columnsRecurrence: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsRecurrence.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("title", TableInfo.Column("title", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("nodeId", TableInfo.Column("nodeId", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("kind", TableInfo.Column("kind", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("intervalCount", TableInfo.Column("intervalCount", "INTEGER", true,
            0, "1", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("intervalUnit", TableInfo.Column("intervalUnit", "TEXT", true, 0,
            "'DAY'", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("weekdays", TableInfo.Column("weekdays", "TEXT", true, 0, "''",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("monthDays", TableInfo.Column("monthDays", "TEXT", true, 0, "''",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("months", TableInfo.Column("months", "TEXT", true, 0, "''",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("createdAt", TableInfo.Column("createdAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("updatedAt", TableInfo.Column("updatedAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("lastReminderAnchorDate", TableInfo.Column("lastReminderAnchorDate",
            "TEXT", false, 0, "NULL", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("isPaused", TableInfo.Column("isPaused", "INTEGER", true, 0, "0",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("reminderAnchorSource", TableInfo.Column("reminderAnchorSource",
            "TEXT", false, 0, "NULL", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("reminderWaitingSince", TableInfo.Column("reminderWaitingSince",
            "TEXT", false, 0, "NULL", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("reminderResetPending", TableInfo.Column("reminderResetPending",
            "INTEGER", true, 0, "0", TableInfo.CREATED_FROM_ENTITY))
        _columnsRecurrence.put("reminderWaitingUnknown", TableInfo.Column("reminderWaitingUnknown",
            "INTEGER", true, 0, "0", TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysRecurrence: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesRecurrence: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesRecurrence.add(TableInfo.Index("index_recurrence_nodeId", true, listOf("nodeId"),
            listOf("ASC")))
        val _infoRecurrence: TableInfo = TableInfo("recurrence", _columnsRecurrence,
            _foreignKeysRecurrence, _indicesRecurrence)
        val _existingRecurrence: TableInfo = read(connection, "recurrence")
        if (!_infoRecurrence.equals(_existingRecurrence)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |recurrence(app.sishi.data.db.RecurrenceEntity).
              | Expected:
              |""".trimMargin() + _infoRecurrence + """
              |
              | Found:
              |""".trimMargin() + _existingRecurrence)
        }
        val _columnsModeSettings: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsModeSettings.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("widgetFontPercent", TableInfo.Column("widgetFontPercent",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("widgetBaseSp", TableInfo.Column("widgetBaseSp", "INTEGER", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("nightBelongsToPrevious",
            TableInfo.Column("nightBelongsToPrevious", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("autoBackupEnabled", TableInfo.Column("autoBackupEnabled",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("recordScoringEnabled", TableInfo.Column("recordScoringEnabled",
            "INTEGER", true, 0, "0", TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("singleSlotScoreLimitEnabled",
            TableInfo.Column("singleSlotScoreLimitEnabled", "INTEGER", true, 0, "0",
            TableInfo.CREATED_FROM_ENTITY))
        _columnsModeSettings.put("priorityHighlight", TableInfo.Column("priorityHighlight", "TEXT",
            true, 0, "'GREEN'", TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysModeSettings: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesModeSettings: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoModeSettings: TableInfo = TableInfo("mode_settings", _columnsModeSettings,
            _foreignKeysModeSettings, _indicesModeSettings)
        val _existingModeSettings: TableInfo = read(connection, "mode_settings")
        if (!_infoModeSettings.equals(_existingModeSettings)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |mode_settings(app.sishi.data.db.ModeSettings).
              | Expected:
              |""".trimMargin() + _infoModeSettings + """
              |
              | Found:
              |""".trimMargin() + _existingModeSettings)
        }
        val _columnsDatasetMeta: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsDatasetMeta.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsDatasetMeta.put("revision", TableInfo.Column("revision", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsDatasetMeta.put("settingsInitialized", TableInfo.Column("settingsInitialized",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysDatasetMeta: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesDatasetMeta: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoDatasetMeta: TableInfo = TableInfo("dataset_meta", _columnsDatasetMeta,
            _foreignKeysDatasetMeta, _indicesDatasetMeta)
        val _existingDatasetMeta: TableInfo = read(connection, "dataset_meta")
        if (!_infoDatasetMeta.equals(_existingDatasetMeta)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |dataset_meta(app.sishi.data.db.DatasetMeta).
              | Expected:
              |""".trimMargin() + _infoDatasetMeta + """
              |
              | Found:
              |""".trimMargin() + _existingDatasetMeta)
        }
        val _columnsSlotScorePolicy: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsSlotScorePolicy.put("date", TableInfo.Column("date", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSlotScorePolicy.put("slot", TableInfo.Column("slot", "TEXT", true, 2, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSlotScorePolicy.put("rule", TableInfo.Column("rule", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysSlotScorePolicy: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesSlotScorePolicy: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoSlotScorePolicy: TableInfo = TableInfo("slot_score_policy",
            _columnsSlotScorePolicy, _foreignKeysSlotScorePolicy, _indicesSlotScorePolicy)
        val _existingSlotScorePolicy: TableInfo = read(connection, "slot_score_policy")
        if (!_infoSlotScorePolicy.equals(_existingSlotScorePolicy)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |slot_score_policy(app.sishi.data.db.SlotScorePolicy).
              | Expected:
              |""".trimMargin() + _infoSlotScorePolicy + """
              |
              | Found:
              |""".trimMargin() + _existingSlotScorePolicy)
        }
        val _columnsHistorySuppression: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHistorySuppression.put("scopeKey", TableInfo.Column("scopeKey", "TEXT", true, 1,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("scopeType", TableInfo.Column("scopeType", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("scopeValue", TableInfo.Column("scopeValue", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("state", TableInfo.Column("state", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("labelSnapshot", TableInfo.Column("labelSnapshot", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("hiddenAt", TableInfo.Column("hiddenAt", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppression.put("updatedAt", TableInfo.Column("updatedAt", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHistorySuppression: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHistorySuppression: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoHistorySuppression: TableInfo = TableInfo("history_suppression",
            _columnsHistorySuppression, _foreignKeysHistorySuppression, _indicesHistorySuppression)
        val _existingHistorySuppression: TableInfo = read(connection, "history_suppression")
        if (!_infoHistorySuppression.equals(_existingHistorySuppression)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |history_suppression(app.sishi.data.db.HistorySuppression).
              | Expected:
              |""".trimMargin() + _infoHistorySuppression + """
              |
              | Found:
              |""".trimMargin() + _existingHistorySuppression)
        }
        val _columnsHistorySuppressionMember: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHistorySuppressionMember.put("scopeKey", TableInfo.Column("scopeKey", "TEXT", true,
            1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppressionMember.put("memberType", TableInfo.Column("memberType", "TEXT",
            true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistorySuppressionMember.put("memberId", TableInfo.Column("memberId", "TEXT", true,
            3, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHistorySuppressionMember: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHistorySuppressionMember: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoHistorySuppressionMember: TableInfo = TableInfo("history_suppression_member",
            _columnsHistorySuppressionMember, _foreignKeysHistorySuppressionMember,
            _indicesHistorySuppressionMember)
        val _existingHistorySuppressionMember: TableInfo = read(connection,
            "history_suppression_member")
        if (!_infoHistorySuppressionMember.equals(_existingHistorySuppressionMember)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |history_suppression_member(app.sishi.data.db.HistorySuppressionMember).
              | Expected:
              |""".trimMargin() + _infoHistorySuppressionMember + """
              |
              | Found:
              |""".trimMargin() + _existingHistorySuppressionMember)
        }
        val _columnsHistoryExpansion: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHistoryExpansion.put("rowKey", TableInfo.Column("rowKey", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistoryExpansion.put("expanded", TableInfo.Column("expanded", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHistoryExpansion.put("updatedAt", TableInfo.Column("updatedAt", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHistoryExpansion: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHistoryExpansion: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoHistoryExpansion: TableInfo = TableInfo("history_expansion",
            _columnsHistoryExpansion, _foreignKeysHistoryExpansion, _indicesHistoryExpansion)
        val _existingHistoryExpansion: TableInfo = read(connection, "history_expansion")
        if (!_infoHistoryExpansion.equals(_existingHistoryExpansion)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |history_expansion(app.sishi.data.db.HistoryExpansion).
              | Expected:
              |""".trimMargin() + _infoHistoryExpansion + """
              |
              | Found:
              |""".trimMargin() + _existingHistoryExpansion)
        }
        val _columnsNodeCompletion: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsNodeCompletion.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("nodeId", TableInfo.Column("nodeId", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("date", TableInfo.Column("date", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("completedAt", TableInfo.Column("completedAt", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("createdAt", TableInfo.Column("createdAt", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsNodeCompletion.put("sourcePath", TableInfo.Column("sourcePath", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysNodeCompletion: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesNodeCompletion: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoNodeCompletion: TableInfo = TableInfo("node_completion", _columnsNodeCompletion,
            _foreignKeysNodeCompletion, _indicesNodeCompletion)
        val _existingNodeCompletion: TableInfo = read(connection, "node_completion")
        if (!_infoNodeCompletion.equals(_existingNodeCompletion)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |node_completion(app.sishi.data.db.NodeCompletionEntity).
              | Expected:
              |""".trimMargin() + _infoNodeCompletion + """
              |
              | Found:
              |""".trimMargin() + _existingNodeCompletion)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "node", "arrangement", "spend",
        "name_use", "recurrence", "mode_settings", "dataset_meta", "slot_score_policy",
        "history_suppression", "history_suppression_member", "history_expansion", "node_completion")
  }

  public override fun clearAllTables() {
    super.performClear(false, "node", "arrangement", "spend", "name_use", "recurrence",
        "mode_settings", "dataset_meta", "slot_score_policy", "history_suppression",
        "history_suppression_member", "history_expansion", "node_completion")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(SishiDao::class, SishiDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override
      fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>):
      List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun sishiDao(): SishiDao = _sishiDao.value
}
