package app.sishi.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SishiDao {
    @Query("SELECT * FROM dataset_meta WHERE id = 1") fun observeMeta(): Flow<DatasetMeta?>
    @Query("SELECT * FROM slot_score_policy ORDER BY date, slot") suspend fun policies(): List<SlotScorePolicy>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPolicies(rows: List<SlotScorePolicy>)
    @Query("DELETE FROM slot_score_policy") suspend fun clearPolicies()
    @Query("SELECT * FROM history_suppression ORDER BY scopeKey") suspend fun suppressions(): List<HistorySuppression>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveSuppressions(rows: List<HistorySuppression>)
    @Query("DELETE FROM history_suppression WHERE scopeKey = :key") suspend fun removeSuppression(key: String)
    @Query("DELETE FROM history_suppression") suspend fun clearSuppressions()
    @Query("SELECT * FROM history_suppression_member ORDER BY scopeKey, memberType, memberId") suspend fun suppressionMembers(): List<HistorySuppressionMember>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertMembers(rows: List<HistorySuppressionMember>)
    @Query("DELETE FROM history_suppression_member WHERE scopeKey = :key") suspend fun removeMembers(key: String)
    @Query("DELETE FROM history_suppression_member") suspend fun clearMembers()
    @Query("SELECT * FROM history_expansion ORDER BY rowKey") suspend fun expansions(): List<HistoryExpansion>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveExpansions(rows: List<HistoryExpansion>)
    @Query("DELETE FROM history_expansion") suspend fun clearExpansions()
    @Query("SELECT * FROM mode_settings WHERE id = 1") suspend fun settings(): ModeSettings?
    @Query("SELECT * FROM mode_settings WHERE id = 1") fun observeSettings(): Flow<ModeSettings?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveSettings(value: ModeSettings)
    @Query("SELECT * FROM dataset_meta WHERE id = 1") suspend fun meta(): DatasetMeta?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveMeta(value: DatasetMeta)
    @Query("UPDATE dataset_meta SET revision = revision + 1 WHERE id = 1") suspend fun changed()
    @Query("DELETE FROM arrangement") suspend fun clearArrangements()
    @Query("DELETE FROM node") suspend fun clearNodes()
    @Query("DELETE FROM spend") suspend fun clearSpends()
    @Query("DELETE FROM name_use") suspend fun clearNames()
    @Query("DELETE FROM recurrence") suspend fun clearRecurrences()

    @Query("SELECT * FROM node_completion ORDER BY date, id") suspend fun completions(): List<NodeCompletionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveCompletions(rows: List<NodeCompletionEntity>)
    @Query("DELETE FROM node_completion WHERE id IN (:ids)") suspend fun deleteCompletions(ids: List<String>)
    @Query("DELETE FROM node_completion") suspend fun clearCompletions()

    // ---------- node ----------
    @Query("SELECT * FROM node ORDER BY sortIndex")
    suspend fun allNodes(): List<NodeEntity>

    @Query("SELECT * FROM node ORDER BY sortIndex")
    fun observeNodes(): Flow<List<NodeEntity>>

    @Query("SELECT * FROM node WHERE id = :id")
    suspend fun nodeById(id: String): NodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: NodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<NodeEntity>)

    @Update
    suspend fun updateNode(node: NodeEntity)

    @Query("UPDATE node SET collapsed = :collapsed WHERE id = :id")
    suspend fun updateNodeCollapsed(id: String, collapsed: Int): Int

    @Query("UPDATE node SET isPriority = :priority WHERE id = :id")
    suspend fun updateNodePriority(id: String, priority: Boolean): Int

    @Update
    suspend fun updateNodes(nodes: List<NodeEntity>)

    @Query("DELETE FROM node WHERE id IN (:ids)")
    suspend fun deleteNodes(ids: List<String>)

    @Query("SELECT COUNT(*) FROM node")
    suspend fun nodeCount(): Int

    // ---------- arrangement ----------
    @Query("SELECT * FROM arrangement ORDER BY date, slot, createdAt")
    suspend fun allArrangements(): List<ArrangementEntity>

    @Query("SELECT * FROM arrangement ORDER BY date, slot, createdAt")
    fun observeArrangements(): Flow<List<ArrangementEntity>>

    @Query("SELECT * FROM arrangement WHERE id = :id")
    suspend fun arrangementById(id: String): ArrangementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArrangement(a: ArrangementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArrangements(list: List<ArrangementEntity>)

    @Update
    suspend fun updateArrangement(a: ArrangementEntity)

    @Update
    suspend fun updateArrangements(list: List<ArrangementEntity>)

    @Query("DELETE FROM arrangement WHERE id IN (:ids)")
    suspend fun deleteArrangements(ids: List<String>)

    // ---------- spend ----------
    @Query("SELECT * FROM spend ORDER BY date, createdAt")
    suspend fun allSpends(): List<SpendEntity>

    @Query("SELECT * FROM spend ORDER BY date, createdAt")
    fun observeSpends(): Flow<List<SpendEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpend(s: SpendEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpends(list: List<SpendEntity>)

    @Update
    suspend fun updateSpend(s: SpendEntity)

    @Query("DELETE FROM spend WHERE id = :id")
    suspend fun deleteSpend(id: String)

    // ---------- name_use ----------
    @Query("SELECT * FROM name_use ORDER BY count DESC, lastUsedAt DESC")
    suspend fun allNameUses(): List<NameUseEntity>

    @Query("SELECT * FROM name_use ORDER BY count DESC, lastUsedAt DESC")
    fun observeNameUses(): Flow<List<NameUseEntity>>

    @Query("SELECT * FROM name_use WHERE name = :name")
    suspend fun nameUse(name: String): NameUseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNameUse(n: NameUseEntity)

    @Query("DELETE FROM name_use WHERE name = :name")
    suspend fun deleteNameUse(name: String)

    @Query(
        "DELETE FROM name_use WHERE name NOT IN " +
            "(SELECT name FROM name_use ORDER BY count DESC, lastUsedAt DESC LIMIT 40)"
    )
    suspend fun trimNameUse()


    @Query("SELECT * FROM recurrence ORDER BY updatedAt DESC")
    suspend fun allRecurrences(): List<RecurrenceEntity>

    @Query("SELECT * FROM recurrence ORDER BY updatedAt DESC")
    fun observeRecurrences(): Flow<List<RecurrenceEntity>>

    @Query("SELECT * FROM recurrence WHERE id = :id")
    suspend fun recurrence(id: String): RecurrenceEntity?

    @Query("SELECT * FROM recurrence WHERE nodeId = :nodeId LIMIT 1")
    suspend fun recurrenceForNode(nodeId: String): RecurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurrence(r: RecurrenceEntity)

    @Query("DELETE FROM recurrence WHERE id = :id")
    suspend fun deleteRecurrence(id: String)

    @Query("DELETE FROM recurrence WHERE nodeId = :nodeId")
    suspend fun deleteRecurrenceForNode(nodeId: String)

}
