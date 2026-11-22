package app.sishi.domain

import app.sishi.data.backup.*
import app.sishi.data.db.*
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class BackupTest {
    @Test fun historicalExporterSampleRoundTripsAndRejectsTampering() = withFile { old ->
        requireNotNull(javaClass.getResourceAsStream("/backups/v0.4.27-export.sishi-backup")).use { input ->
            old.outputStream().use { input.copyTo(it) }
        }
        val decoded = BackupCodec.decode(old)
        assertEquals("0.4.27", decoded.manifest.getString("appVersionName"))
        assertEquals(11L, decoded.data.revision)
        assertTrue(decoded.data.settings.nightBelongsToPrevious)
        assertFalse(decoded.data.settings.advanceSlotHighlight)
        val record = decoded.data.arrangements.single()
        assertEquals("historical-arrangement", record.id)
        assertEquals("第一行\n第二行", record.record)
        withFile { current ->
            BackupCodec.encode(current, decoded.data, "test", "manual", "0.4.37", 93L)
            assertEquals(decoded.data, BackupCodec.decode(current).data)
        }
        ZipFile(old).use { archive ->
            withFile { changed ->
                ZipOutputStream(changed.outputStream()).use { zip ->
                    for (name in listOf("manifest.json", "payload.json")) {
                        zip.putNextEntry(ZipEntry(name))
                        val bytes = archive.getInputStream(archive.getEntry(name)).use { it.readBytes() }
                        if (name == "payload.json") bytes[0] = ' '.code.toByte()
                        zip.write(bytes)
                        zip.closeEntry()
                    }
                }
                assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(changed) }
            }
        }
    }

    private fun fixture(today: LocalDate = LocalDate.of(2026,9,29)) = TestDataService.fixture(
        File("src/main/assets/v0.3-fixture.json").readText(), today, ModeSettings())
    private fun withFile(block: (File) -> Unit) { val file=File("sishi-test-${UUID.randomUUID()}.zip"); try { block(file) } finally { file.delete() } }
    @Test fun fixtureCountsAndScoresMatchSpecification() {
        val s=fixture(); val groups=groupRecords(s.arrangements)
        assertEquals(4,s.nodes.size); assertEquals(15,s.arrangements.size)
        assertEquals(12,s.arrangements.count { it.record.isNotBlank() }); assertEquals(6,groups.size)
        val reading=groups.first { it.name == "阅读" }; assertEquals(7,reading.months.sumOf { it.entries.size }); assertEquals(4,reading.months.size)
        assertEquals(12,balance(s.arrangements,s.spends))
    }
    @Test fun fixtureDatesWorkAcrossYearAndLeapBoundaries() {
        listOf(LocalDate.of(2026,1,1),LocalDate.of(2024,2,29),LocalDate.of(2026,12,31)).forEach { today ->
            val s=fixture(today); assertEquals(today.plusDays(3).toString(), s.arrangements.first { it.id=="test_arr_07" }.date)
            assertEquals(4,groupRecords(s.arrangements).first { it.name=="阅读" }.months.size)
        }
    }
    @Test fun fullBackupRoundTripPreservesEveryFieldAndMultilineBody() = withFile { file ->
        val s=fixture().copy(revision=42,settings=ModeSettings(widgetFontPercent=125,autoBackupEnabled=true,advanceSlotHighlight=true))
        BackupCodec.encode(file,s,"test","manual","0.3",45)
        val read=BackupCodec.decode(file)
        assertEquals(s,read.data); assertEquals("test",read.manifest.getString("mode"))
    }
    @Test fun recurrenceRulesRoundTripAndValidateReferencesAndConfiguration() = withFile { file ->
        val base=fixture()
        val nodeId=base.nodes.first().id
        val rule=RecurrenceEntity("r1","复习",nodeId,"WEEKLY",1,"DAY","1,3","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z", isPaused = true, reminderAnchorSource = "SCHEDULED",
            reminderWaitingSince = "2026-10-01", reminderResetPending = true)
        val data=base.copy(recurrences=listOf(rule))
        BackupCodec.encode(file,data,"test","manual","0.4.6",62)
        val backup=BackupCodec.decode(file)
        assertEquals(data.recurrences,backup.data.recurrences)
        assertEquals(1,backup.manifest.getInt("recurrences"))
        assertEquals(13,backup.manifest.getInt("schemaVersion"))

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule,rule.copy(id="r2"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(nodeId=null),rule.copy(nodeId=null))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(nodeId="missing"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(weekdays="1,not-a-day"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(weekdays=""))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(kind="UNKNOWN"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(intervalUnit="FORTNIGHT"))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(intervalCount=100))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(reminderAnchorSource="INVALID"))))
        }
        assertThrows(java.time.format.DateTimeParseException::class.java) {
            BackupCodec.validate(data.copy(recurrences=listOf(rule.copy(reminderWaitingSince="not-a-date"))))
        }
    }
    @Test fun schemaTwelveEncodesAndRestoresIgnoredState() = withFile { file ->
        val rule=RecurrenceEntity("r","复习",null,"INTERVAL",2,"DAY","","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z",
            lastReminderAnchorDate="2026-10-02", reminderAnchorSource="IGNORED")
        val data=fixture().copy(recurrences=listOf(rule))
        BackupCodec.encode(file,data,"test","manual","0.4.28",84)
        val decoded=BackupCodec.decode(file)
        assertEquals(1,decoded.manifest.getInt("formatVersion"))
        assertEquals(13,decoded.manifest.getInt("schemaVersion"))
        assertEquals(2,decoded.manifest.getInt("settingsVersion"))
        assertEquals(data,decoded.data)
        val manifest=decoded.manifest.put("schemaVersion",11)
        val bytes=BackupCodec.payload(decoded.data).toString().toByteArray(Charsets.UTF_8)
        manifest.put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
    }

    @Test fun schemaTwelveIgnoredWithoutSnapshotRemainsReversible() = withFile { file ->
        val rule=RecurrenceEntity("r","复习",null,"INTERVAL",2,"DAY","","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z",
            lastReminderAnchorDate="2026-10-02", reminderAnchorSource="IGNORED")
        val data=fixture().copy(recurrences=listOf(rule))
        BackupCodec.encode(file,data,"test","manual","0.4.28",84)
        val backup=BackupCodec.decode(file)
        val payload=BackupCodec.payload(data)
        payload.getJSONArray("recurrences").getJSONObject(0).remove("reminderIgnoreSnapshot")
        val bytes=payload.toString().toByteArray(Charsets.UTF_8)
        val manifest=backup.manifest.put("schemaVersion",12).put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
        }
        val restored=BackupCodec.decode(file).data.recurrences.single()
        assertNull(restored.reminderIgnoreSnapshot)
        assertEquals("2026-10-02", restored.cancelIgnoredReminder(LocalDate.parse("2026-10-02")).reminderWaitingSince)
    }

    @Test fun schemaElevenDecodesOldAnchorSources() = withFile { file ->
        val rules=listOf(null, "SCHEDULED", "DISMISSED").mapIndexed { i, source ->
            RecurrenceEntity("r$i","复习",null,"INTERVAL",2,"DAY","","","",
                "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z",
                lastReminderAnchorDate="2026-10-02", reminderAnchorSource=source)
        }
        val data=fixture().copy(recurrences=rules)
        BackupCodec.encode(file,data,"test","manual","0.4.27",83)
        val backup=BackupCodec.decode(file)
        val manifest=backup.manifest.put("schemaVersion",11)
        val bytes=BackupCodec.payload(data).toString().toByteArray(Charsets.UTF_8)
        manifest.put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
        }
        assertEquals(data,BackupCodec.decode(file).data)
    }

    @Test fun backupPreservesArrangementWaitingSnapshot() = withFile { file ->
        val data=fixture().let { s -> s.copy(arrangements=s.arrangements.mapIndexed { i, a ->
            if (i == 0) a.copy(reminderWaitingSinceBefore="2026-09-10") else a
        }) }
        BackupCodec.encode(file,data,"test","manual","0.4.23",79)
        assertEquals(data,BackupCodec.decode(file).data)
    }
    @Test fun oldRecurrenceBackupWithoutAnchorSourceKeepsUnknown() = withFile { file ->
        val rule=RecurrenceEntity("r1","复习",null,"INTERVAL",2,"DAY","","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z", reminderAnchorSource = "SCHEDULED")
        BackupCodec.encode(file,fixture().copy(recurrences=listOf(rule)),"test","manual","0.4.22",78)
        val backup=BackupCodec.decode(file)
        val payload=BackupCodec.payload(backup.data)
        payload.getJSONArray("recurrences").getJSONObject(0).remove("reminderAnchorSource")
        val bytes=payload.toString().toByteArray(Charsets.UTF_8)
        val manifest=backup.manifest.put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
        fun write() {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
            }
        }
        write()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
        manifest.put("schemaVersion",9)
        write()
        assertNull(BackupCodec.decode(file).data.recurrences.single().reminderAnchorSource)
    }
    @Test fun schemaTenBackupWithoutWaitingFieldsDecodesWithoutInventingDates() = withFile { file ->
        val rule=RecurrenceEntity("r1","复习",null,"INTERVAL",2,"DAY","","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z", reminderWaitingSince="2026-10-01")
        BackupCodec.encode(file,fixture().copy(recurrences=listOf(rule)),"test","manual","0.4.23",79)
        val backup=BackupCodec.decode(file)
        val payload=BackupCodec.payload(backup.data)
        val recurrence=payload.getJSONArray("recurrences").getJSONObject(0)
        listOf("reminderWaitingSince","reminderResetPending","reminderWaitingUnknown").forEach { recurrence.remove(it) }
        val arrangements=payload.getJSONArray("arrangements")
        for (i in 0 until arrangements.length()) arrangements.getJSONObject(i).remove("reminderWaitingSinceBefore")
        val bytes=payload.toString().toByteArray(Charsets.UTF_8)
        val manifest=backup.manifest.put("payloadBytes",bytes.size).put("payloadSha256",BackupCodec.hash(bytes))
        fun write() {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
                zip.putNextEntry(ZipEntry("payload.json")); zip.write(bytes); zip.closeEntry()
            }
        }
        write()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
        manifest.put("schemaVersion",10)
        write()
        val decoded=BackupCodec.decode(file).data
        assertNull(decoded.recurrences.single().reminderWaitingSince)
        assertFalse(decoded.recurrences.single().reminderResetPending)
        assertTrue(decoded.arrangements.all { it.reminderWaitingSinceBefore == null })
    }
    @Test fun recurrenceManifestCountMismatchIsRejected() = withFile { file ->
        val base=fixture()
        val rule=RecurrenceEntity("r1","复习",base.nodes.first().id,"INTERVAL",2,"DAY","","","",
            "2026-10-01T00:00:00Z","2026-10-02T00:00:00Z")
        BackupCodec.encode(file,base.copy(recurrences=listOf(rule)),"test","manual","0.4.6",62)
        val backup=BackupCodec.decode(file)
        val payload=BackupCodec.payload(backup.data).toString().toByteArray(Charsets.UTF_8)
        val manifest=backup.manifest.put("recurrences",2)
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload.json")); zip.write(payload); zip.closeEntry()
        }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
    }
    @Test fun emptyDatabaseRoundTrip() = withFile { file ->
        val s=DataSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),ModeSettings(),0)
        BackupCodec.encode(file,s,"normal","before_restore","0.3",45);assertEquals(s,BackupCodec.decode(file).data)
    }
    @Test fun missingArrangementSourceAllowedButMissingNodeParentRejected() {
        val s=fixture(); BackupCodec.validate(s)
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(nodes=s.nodes.map { it.copy(parentId="missing") })) }
    }
    @Test fun duplicateIdsAndCyclesRejected() {
        val s=fixture()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(arrangements=s.arrangements+s.arrangements.first())) }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(nodes=s.nodes.map { it.copy(parentId=it.id) })) }
    }
    @Test fun invalidSettingsAndSlotRejected() {
        val s=fixture()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(settings=ModeSettings(widgetFontPercent=200))) }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(s.copy(arrangements=listOf(s.arrangements.first().copy(slot="invalid")))) }
    }
    @Test fun corruptAndIncompleteZipRejected() = withFile { file ->
        file.writeText("not a backup")
        assertThrows(Exception::class.java) { BackupCodec.decode(file) }
        ZipOutputStream(file.outputStream()).use { z -> z.putNextEntry(ZipEntry("../payload.json"));z.write("{}".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
    }
    @Test fun wrongChecksumAndFutureVersionRejected() = withFile { file ->
        BackupCodec.encode(file,fixture(),"test","manual","0.3",45)
        val backup=BackupCodec.decode(file)
        val payload=BackupCodec.payload(backup.data).toString().toByteArray()
        fun write() { ZipOutputStream(file.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("manifest.json"));z.write(backup.manifest.toString().toByteArray());z.closeEntry()
            z.putNextEntry(ZipEntry("payload.json"));z.write(payload);z.closeEntry()
        } }
        backup.manifest.put("payloadSha256","bad");write()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
        backup.manifest.put("payloadSha256",BackupCodec.hash(payload)).put("formatVersion",2);write()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(file) }
    }
    @Test fun strictFieldTypesRejectCoercionAndOverflow() {
        val p=BackupCodec.payload(fixture())
        p.getJSONArray("arrangements").getJSONObject(0).put("score", "3")
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.parse(p) }
        p.getJSONArray("arrangements").getJSONObject(0).put("score", Long.MAX_VALUE)
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.parse(p) }
    }
}
