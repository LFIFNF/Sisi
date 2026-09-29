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
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(1,
        "3614eb518363a0c9b1009e6058106814", "dc07fbb2af2496a425a2ae6475eb947b") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `node` (`id` TEXT NOT NULL, `parentId` TEXT, `name` TEXT NOT NULL, `collapsed` INTEGER NOT NULL, `completedAt` TEXT, `createdAt` TEXT NOT NULL, `sortIndex` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `arrangement` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `slot` TEXT NOT NULL, `title` TEXT NOT NULL, `nodeId` TEXT, `score` INTEGER, `completedAt` TEXT, `createdAt` TEXT NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `spend` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` TEXT NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `name_use` (`name` TEXT NOT NULL, `count` INTEGER NOT NULL, `lastUsedAt` TEXT NOT NULL, PRIMARY KEY(`name`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '3614eb518363a0c9b1009e6058106814')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `node`")
        connection.execSQL("DROP TABLE IF EXISTS `arrangement`")
        connection.execSQL("DROP TABLE IF EXISTS `spend`")
        connection.execSQL("DROP TABLE IF EXISTS `name_use`")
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
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "node", "arrangement", "spend",
        "name_use")
  }

  public override fun clearAllTables() {
    super.performClear(false, "node", "arrangement", "spend", "name_use")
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
