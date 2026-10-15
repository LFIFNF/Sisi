package app.sishi.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.sishi.data.db.*
import app.sishi.data.session.*
import app.sishi.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID

class V031DataTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SishiDatabase::class.java)
    private fun arrangement(id: String, score: Int? = null, nodeId: String? = null) = ArrangementEntity(id,"2026-09-29","morning","任务",nodeId,score,null,"2026-09-29T10:00:00",record="记录")
    private suspend fun isolated(block: suspend (DataSession) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "v031-${UUID.randomUUID()}"
        val dir = File(app.cacheDir,prefix).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir() = dir
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences = app.getSharedPreferences("$prefix-$name",mode)
        }
        val dbs = mutableMapOf<String,SishiDatabase>()
        val s = DataSession(context) { mode -> dbs.getOrPut(mode) { Room.inMemoryDatabaseBuilder(app,SishiDatabase::class.java).build() } }
        try { block(s) } finally { s.scope.cancel(); dbs.values.forEach { it.close() }; dir.deleteRecursively() }
    }
    @Test fun migratesThreeAndLocksLegacyZeroAndNegativeScoresToSum() {
        val name="v031-migration-three"
        migration.createDatabase(name,3).apply {
            execSQL("INSERT INTO mode_settings VALUES(1,100,27,1,0)")
            execSQL("INSERT INTO arrangement VALUES('a','2026-09-29','morning','任务',NULL,0,NULL,'2026-09-29T10:00:00',0,'正文')")
            execSQL("INSERT INTO arrangement VALUES('b','2026-09-29','morning','任务',NULL,-2,NULL,'2026-09-29T10:00:00',0,'正文')")
            close()
        }
        migration.runMigrationsAndValidate(name,4,true,SishiDatabase.MIGRATION_3_4).apply {
            query("SELECT rule FROM slot_score_policy").use { assertTrue(it.moveToFirst()); assertEquals("SUM",it.getString(0)); assertEquals(1,it.count) }
            query("SELECT recordScoringEnabled,singleSlotScoreLimitEnabled FROM mode_settings").use { it.moveToFirst(); assertEquals(0,it.getInt(0)); assertEquals(0,it.getInt(1)) }
            query("SELECT sum(score) FROM arrangement").use { it.moveToFirst(); assertEquals(-2,it.getInt(0)) }; close()
        }
    }
    @Test fun migratesTwoThroughFourWithoutDroppingRecords() {
        val name="v031-migration-two"
        migration.createDatabase(name,2).apply {
            execSQL("INSERT INTO arrangement VALUES('a','2026-09-29','night','任务','missing',3,NULL,'2026-09-29T10:00:00',1)"); close()
        }
        migration.runMigrationsAndValidate(name,4,true,SishiDatabase.MIGRATION_2_3,SishiDatabase.MIGRATION_3_4).apply {
            query("SELECT record,score,nodeId FROM arrangement").use { assertTrue(it.moveToFirst());assertEquals("",it.getString(0));assertEquals(3,it.getInt(1));assertEquals("missing",it.getString(2)) }; close()
        }
    }
    @Test fun firstScorePolicySurvivesSwitchesClearingAndMoves() = runBlocking { isolated { s ->
        val t=s.state.value; val r=s.repository(t)
        r.addArrangement(arrangement("a",2)); r.addArrangement(arrangement("b",4))
        assertEquals(6,r.snapshotBalance())
        s.updateSettings(t) { it.copy(singleSlotScoreLimitEnabled=true) }
        assertEquals(6,r.snapshotBalance())
        r.updateArrangement(arrangement("a",2).copy(slot="night"))
        r.addArrangement(arrangement("c",4).copy(slot="night"))
        assertEquals(8,r.snapshotBalance())
        r.deleteArrangement("a"); r.deleteArrangement("c")
        s.updateSettings(t) { it.copy(singleSlotScoreLimitEnabled=false) }
        r.addArrangement(arrangement("d",2).copy(slot="night")); r.addArrangement(arrangement("e",4).copy(slot="night"))
        assertEquals(8,r.snapshotBalance()); assertEquals("MAX",s.snapshot(t).policies.first { it.slot=="night" }.rule)
    } }
    @Test fun hidingPurgingAndRestoringOnlyChangeDisplayData() = runBlocking { isolated { s ->
        val t=s.state.value; val r=s.repository(t)
        r.addNode(NodeEntity("n",null,"项目",0,null,"2026-09-29T10:00:00",0)); r.addArrangement(arrangement("a",4,"n"))
        val before=s.snapshot(t)
        r.hideHistory("PROJECT","n","项目"); val hidden=s.snapshot(t)
        assertEquals(before.nodes,hidden.nodes); assertEquals(before.arrangements,hidden.arrangements); assertEquals(before.policies,hidden.policies)
        val key=hidden.suppressions.single().scopeKey
        r.expandHistory("test-key",false); r.purgeHistory(key)
        assertEquals("PURGED",s.snapshot(t).suppressions.single().state)
        r.restoreHistory(key); assertEquals("PURGED",s.snapshot(t).suppressions.single().state)
        assertTrue(projectHistory(s.snapshot(t),java.time.LocalDate.of(2026,9,29)).dates.isEmpty())
        assertEquals(4,r.snapshotBalance())
    } }
    @Test fun capturedNewMemberSurvivesRenameAndSourceDeletion() = runBlocking { isolated { s ->
        val t=s.state.value; val r=s.repository(t)
        val node=NodeEntity("n",null,"项目",0,null,"2026-09-29T10:00:00",0)
        r.addNode(node); r.hideHistory("PROJECT","n","项目")
        r.addArrangement(arrangement("a",4,"n"))
        r.updateArrangement(arrangement("a",4).copy(title="更名"))
        r.deleteNode("n")
        assertTrue(projectHistory(s.snapshot(t),java.time.LocalDate.of(2026,9,29)).dates.isEmpty())
        r.restoreHistory(historyKey("PROJECT","n"))
        assertTrue(projectHistory(s.snapshot(t),java.time.LocalDate.of(2026,9,29)).dates.isNotEmpty())
        assertTrue(s.snapshot(t).nodes.isEmpty()); assertEquals(4,r.snapshotBalance())
    } }
    @Test fun scoringGuardPreservesOldScoreAndPolicyRollbackIsAtomic() = runBlocking { isolated { s ->
        val t=s.state.value; val r=s.repository(t)
        val old=arrangement("a",3).copy(record="")
        r.addArrangement(old); s.updateSettings(t) { it.copy(recordScoringEnabled=true,singleSlotScoreLimitEnabled=true) }
        r.editArrangement(old.copy(score=6),old); assertEquals(3,s.snapshot(t).arrangements.single().score)
        val before=s.snapshot(t)
        try { s.transaction(t) { r.addArrangement(arrangement("b",4).copy(slot="night"));error("fail") } } catch (_:IllegalStateException) {}
        assertEquals(before,s.snapshot(t))
    } }
    @Test fun cancelCompleteRetainsNodeAndSingleArrangementScopes() = runBlocking { isolated { s ->
        val r=s.repository(); val t=s.state.value
        r.addNode(NodeEntity("n",null,"项目",0,"2026-09-29","2026-09-29T10:00:00",0))
        r.addNode(NodeEntity("child","n","子级",0,"2026-09-29","2026-09-29T10:00:00",0))
        listOf(arrangement("a",2,"n"),arrangement("b",4,"n"),arrangement("c",3,"child")).forEach { r.addArrangement(it.copy(completedAt="2026-09-29")) }
        r.cancelArrangementComplete("a")
        assertNotNull(s.snapshot(t).nodes.first { it.id=="n" }.completedAt)
        assertNotNull(s.snapshot(t).arrangements.first { it.id=="b" }.completedAt)
        r.cancelNodeComplete("n")
        assertNull(s.snapshot(t).arrangements.first { it.id=="b" }.completedAt)
        assertNotNull(s.snapshot(t).nodes.first { it.id=="child" }.completedAt)
        assertEquals(9,r.snapshotBalance())
    } }
    @Test fun dateFoldingIsMemoryOnlyAndIgnoresLegacyPersistedChoices() = runBlocking { isolated { s ->
        val t = s.state.value
        val r = s.repository(t)
        r.addArrangement(arrangement("date-fold"))
        val key = historyKey("date-month", "2026-09")
        r.expandHistory(key, false)
        val before = s.snapshot(t)
        val month = projectHistory(before, java.time.LocalDate.of(2026, 9, 29)).dates.single().children.single()
        val store = androidx.lifecycle.ViewModelStore()
        val vm = app.sishi.ui.history.HistoryViewModel(r)
        store.put("history", vm)
        try {
            assertTrue(vm.dateExpansions.isEmpty())
            assertTrue(month.defaultExpanded)
            vm.toggle(month)
            assertEquals(false, vm.dateExpansions[key])
            vm.toggle(month)
            assertEquals(true, vm.dateExpansions[key])
            assertEquals(before, s.snapshot(t))
            val recreated = app.sishi.ui.history.HistoryViewModel(r)
            store.put("history", recreated)
            assertTrue(recreated.dateExpansions.isEmpty())
        } finally { store.clear() }
    } }

    @Test fun restoredMetadataAndPolicyRollBackTogether() = runBlocking { isolated { s ->
        val t=s.state.value; val r=s.repository(t); r.addArrangement(arrangement("a",3))
        r.hideHistory("LOOSE","任务","任务"); r.expandHistory("key",false)
        val before=s.snapshot(t)
        try { s.replace(t,before.copy(suppressions=emptyList(),members=emptyList(),expansions=emptyList(),settings=ModeSettings(singleSlotScoreLimitEnabled=true))) { error("fail") } } catch (_:IllegalStateException) {}
        assertEquals(before,s.snapshot(t))
        s.switch(t) {}; val test=s.state.value
        assertTrue(s.snapshot(test).suppressions.isEmpty()); assertTrue(s.snapshot(test).policies.isEmpty())
        try { r.expandHistory("key",true);fail() } catch (_:CancellationException) {}
    } }
}
