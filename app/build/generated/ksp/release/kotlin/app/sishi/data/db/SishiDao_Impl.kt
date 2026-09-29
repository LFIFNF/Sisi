package app.sishi.`data`.db

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Int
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

  private val __insertAdapterOfNodeEntity: EntityInsertAdapter<NodeEntity>

  private val __insertAdapterOfArrangementEntity: EntityInsertAdapter<ArrangementEntity>

  private val __insertAdapterOfSpendEntity: EntityInsertAdapter<SpendEntity>

  private val __insertAdapterOfNameUseEntity: EntityInsertAdapter<NameUseEntity>

  private val __updateAdapterOfNodeEntity: EntityDeleteOrUpdateAdapter<NodeEntity>

  private val __updateAdapterOfArrangementEntity: EntityDeleteOrUpdateAdapter<ArrangementEntity>

  private val __updateAdapterOfSpendEntity: EntityDeleteOrUpdateAdapter<SpendEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfNodeEntity = object : EntityInsertAdapter<NodeEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `node` (`id`,`parentId`,`name`,`collapsed`,`completedAt`,`createdAt`,`sortIndex`) VALUES (?,?,?,?,?,?,?)"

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
      }
    }
    this.__insertAdapterOfArrangementEntity = object : EntityInsertAdapter<ArrangementEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `arrangement` (`id`,`date`,`slot`,`title`,`nodeId`,`score`,`completedAt`,`createdAt`) VALUES (?,?,?,?,?,?,?,?)"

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
    this.__updateAdapterOfNodeEntity = object : EntityDeleteOrUpdateAdapter<NodeEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `node` SET `id` = ?,`parentId` = ?,`name` = ?,`collapsed` = ?,`completedAt` = ?,`createdAt` = ?,`sortIndex` = ? WHERE `id` = ?"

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
        statement.bindText(8, entity.id)
      }
    }
    this.__updateAdapterOfArrangementEntity = object :
        EntityDeleteOrUpdateAdapter<ArrangementEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `arrangement` SET `id` = ?,`date` = ?,`slot` = ?,`title` = ?,`nodeId` = ?,`score` = ?,`completedAt` = ?,`createdAt` = ? WHERE `id` = ?"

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
        statement.bindText(9, entity.id)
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
          _item =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex)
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
          _item =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex)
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
          _result =
              NodeEntity(_tmpId,_tmpParentId,_tmpName,_tmpCollapsed,_tmpCompletedAt,_tmpCreatedAt,_tmpSortIndex)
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
          _item =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt)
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
          _item =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt)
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
          _result =
              ArrangementEntity(_tmpId,_tmpDate,_tmpSlot,_tmpTitle,_tmpNodeId,_tmpScore,_tmpCompletedAt,_tmpCreatedAt)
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

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
