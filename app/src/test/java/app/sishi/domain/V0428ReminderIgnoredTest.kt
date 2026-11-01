package app.sishi.domain

import app.sishi.data.backup.BackupCodec
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.RecurrenceEntity
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class V0428ReminderIgnoredTest {
    private val today = LocalDate.of(2026, 11, 2)
    private val stamp = "2026-11-02T10:00:00"
    private fun recurrence(id: String, kind: String = "INTERVAL", count: Int = 3, unit: String = "DAY") =
        RecurrenceEntity(id, id, null, kind, count, unit, "1,3", "2,15", "1,12", stamp, stamp,
            reminderWaitingSince = "2026-10-25")

    @Test fun ignoredTodayPersistsThroughBackupAndReturnsAtNextCycleForEveryKind() {
        val rules = listOf(recurrence("day"), recurrence("weekly", "WEEKLY"),
            recurrence("monthly", "MONTHLY"), recurrence("yearly", "YEARLY"))
        for (rule in rules) {
            val ignored = rule.ignoreReminder(today)
            assertEquals(today.toString(), ignored.lastReminderAnchorDate)
            assertEquals("IGNORED", ignored.reminderAnchorSource)
            assertNull(ignored.reminderWaitingSince)
            assertEquals("${rule.title}（下次一定）", ignored.reminderLabel(setOf(rule.id), today))
            assertEquals(listOf(ignored), visibleRecurrenceReminders(listOf(ignored), emptySet(), setOf(rule.id), today))
            val snapshot = DataSnapshot(emptyList(), emptyList(), emptyList(), emptyList(),
                ModeSettings(), 0, recurrences = listOf(ignored))
            BackupCodec.validate(snapshot)
            val restored = BackupCodec.parse(BackupCodec.payload(snapshot)).recurrences.single()
            assertEquals(ignored, restored)
            val due = requireNotNull(restored.nextReminderDate())
            if (due.isAfter(today.plusDays(1))) {
                assertTrue(visibleRecurrenceReminders(listOf(restored), emptySet(), emptySet(), today.plusDays(1)).isEmpty())
            }
            assertEquals(rule.title, restored.reminderLabel(emptySet(), due))
            assertEquals(listOf(restored), visibleRecurrenceReminders(listOf(restored), emptySet(), emptySet(), due))
        }
    }

    @Test fun dailyIsNormalTomorrowAndOldDismissedIsNeverNewIgnored() {
        val daily = recurrence("daily", count = 1).ignoreReminder(today)
        assertEquals("daily", daily.reminderLabel(emptySet(), today.plusDays(1)))
        val old = daily.copy(reminderAnchorSource = "DISMISSED")
        assertEquals("daily", old.reminderLabel(emptySet(), today))
        assertTrue(visibleRecurrenceReminders(listOf(old), emptySet(), emptySet(), today).isEmpty())
        val unknown = daily.copy(reminderAnchorSource = null)
        assertEquals("daily", unknown.reminderLabel(emptySet(), today))
    }

    @Test fun backupRejectsIgnoredStateWithoutValidAnchor() {
        val rule = recurrence("r").ignoreReminder(today)
        val snapshot = DataSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), ModeSettings(), 0,
            recurrences = listOf(rule))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(snapshot.copy(recurrences = listOf(rule.copy(lastReminderAnchorDate = null))))
        }
        assertThrows(java.time.format.DateTimeParseException::class.java) {
            BackupCodec.validate(snapshot.copy(recurrences = listOf(rule.copy(lastReminderAnchorDate = "bad"))))
        }
    }

    @Test fun orderIsNormalIgnoredScheduledWithoutChangingReminderValueSorting() {
        val normal = recurrence("normal", count = 1)
        val ignored = recurrence("ignored", count = 9).ignoreReminder(today)
        val scheduled = recurrence("scheduled", count = 50).copy(lastReminderAnchorDate = today.toString(),
            reminderWaitingSince = null, reminderAnchorSource = "SCHEDULED")
        assertEquals(listOf("normal", "ignored", "scheduled"),
            visibleRecurrenceReminders(listOf(scheduled, ignored, normal), emptySet(), setOf("scheduled"), today).map { it.id })
        assertEquals("提醒已被忽略，下次将在11月11日添加提醒", ignored.reminderStatus(emptySet(), today, false))
        val nowScheduled = ignored.copy(reminderAnchorSource = "SCHEDULED")
        assertEquals("ignored（已安排）", nowScheduled.reminderLabel(emptySet(), today))
    }

    @Test fun ignoredAnchorSurvivesDeletingOldArrangementOnSameDate() {
        val ignored = recurrence("r").ignoreReminder(today)
        assertEquals(ignored, ignored.afterArrangementRemoved(today.toString(), emptyList(), null))
        val scheduled = ignored.copy(reminderAnchorSource = "SCHEDULED")
        val deleted = scheduled.afterArrangementRemoved(today.toString(), emptyList(), "2026-10-25")
        assertNull(deleted.lastReminderAnchorDate)
        assertEquals("DISMISSED", deleted.reminderAnchorSource)
        assertEquals("2026-10-25", deleted.reminderWaitingSince)
    }

    @Test fun legacyDismissedRetainsPreviousArrangementRemovalSemantics() {
        val legacy = recurrence("r").copy(lastReminderAnchorDate = today.toString(),
            reminderAnchorSource = "DISMISSED", reminderWaitingSince = "2026-10-25")
        val removed = legacy.afterArrangementRemoved(today.toString(), emptyList(), null)
        assertEquals(legacy.copy(lastReminderAnchorDate = null), removed)
        val remaining = legacy.afterArrangementRemoved(today.toString(), listOf("2026-10-29", "2026-11-01"), null)
        assertEquals(legacy.copy(lastReminderAnchorDate = "2026-11-01"), remaining)
        assertEquals(legacy, legacy.afterArrangementRemoved("2026-11-01", emptyList(), null))
    }

    @Test fun toggleRestoresAllPriorCycleStateAndScheduledState() {
        val states = listOf(
            recurrence("waiting"),
            recurrence("scheduled").copy(lastReminderAnchorDate = today.toString(),
                reminderAnchorSource = "SCHEDULED", reminderWaitingSince = null),
            recurrence("unknown").copy(reminderWaitingSince = null, reminderWaitingUnknown = true),
            recurrence("reset").copy(reminderResetPending = true)
        )
        states.forEach { original ->
            val ignored = original.ignoreReminder(today)
            val restored = ignored.cancelIgnoredReminder(today)
            assertEquals(original, restored)
            assertEquals(original.isScheduledForCurrentCycle(setOf(original.id), today),
                restored.isScheduledForCurrentCycle(setOf(original.id), today))
            assertEquals(original.reminderLabel(setOf(original.id), today), restored.reminderLabel(setOf(original.id), today))
        }
    }

    @Test fun legacyToggleAndConflictingSnapshot() {
        val legacy = recurrence("legacy").ignoreReminder(today).copy(reminderIgnoreSnapshot = null)
        val restored = legacy.cancelIgnoredReminder(today)
        assertNull(restored.lastReminderAnchorDate)
        assertEquals("DISMISSED", restored.reminderAnchorSource)
        assertEquals(today.toString(), restored.reminderWaitingSince)
        assertFalse(restored.isScheduledForCurrentCycle(setOf("legacy"), today))
        val snapshot = IgnoreReminderSnapshot.decode(recurrence("r").ignoreReminder(today).reminderIgnoreSnapshot!!)
        val conflicted = recurrence("r").ignoreReminder(today).copy(reminderIgnoreSnapshot = snapshot.copy(conflict = true).encode())
        assertThrows(IllegalStateException::class.java) { conflicted.cancelIgnoredReminder(today) }
        assertThrows(IllegalStateException::class.java) { legacy.cancelIgnoredReminder(today.plusDays(1)) }
    }

    @Test fun backupRoundTripKeepsSnapshotAndRejectsTampering() {
        val rule = recurrence("r").ignoreReminder(today)
        val data = DataSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), ModeSettings(), 0, recurrences = listOf(rule))
        val restored = BackupCodec.parse(BackupCodec.payload(data)).recurrences.single()
        assertEquals(recurrence("r"), restored.cancelIgnoredReminder(today))
        assertThrows(Exception::class.java) {
            BackupCodec.validate(data.copy(recurrences = listOf(rule.copy(reminderIgnoreSnapshot = "{}"))))
        }

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(data.copy(recurrences = listOf(rule.copy(reminderWaitingSince = today.toString()))))
        }
    }

    @Test fun undoComparisonAllowsOnlyMonotonicIgnoreConflict() {
        val ignored = recurrence("r").ignoreReminder(today)
        val conflict = ignored.invalidateIgnoreAfterDeletion()
        assertTrue(sameRecurrenceExceptIgnoreConflict(ignored, conflict))
        assertFalse(sameRecurrenceExceptIgnoreConflict(ignored, conflict.copy(intervalCount = 8)))
        assertFalse(sameRecurrenceExceptIgnoreConflict(conflict, ignored))
        val legacy = ignored.copy(reminderIgnoreSnapshot = null)
        assertTrue(sameRecurrenceExceptIgnoreConflict(legacy, legacy.invalidateIgnoreAfterDeletion()))
    }

    @Test fun projectIntervalOrderingConvertsUnitsButReminderOrderingDoesNot() {
        val day = recurrence("day", count = 8)
        val week = recurrence("week", count = 1, unit = "WEEK")
        val month = recurrence("month", count = 1, unit = "MONTH")
        val year = recurrence("year", count = 1, unit = "YEAR")
        val rules = listOf(year, day, month, week)
        assertEquals(listOf("week", "day", "month", "year"), recurrenceDisplayOrder(rules).map { it.id })
        assertEquals(listOf("day", "year", "month", "week"),
            visibleRecurrenceReminders(rules, emptySet(), emptySet(), today).map { it.id })
    }

    @Test fun projectIntervalEqualConvertedValuesUseUpdatedAt() {
        val sevenDays = recurrence("days", count = 7).copy(updatedAt = "2026-11-02T10:01:00")
        val oneWeek = recurrence("week", count = 1, unit = "WEEK")
        assertEquals(listOf("week", "days"), recurrenceDisplayOrder(listOf(sevenDays, oneWeek)).map { it.id })
    }

    @Test fun projectSortsTwoDaysBeforeWeekAndMonthEqualsThirtyDays() {
        val twoDays = recurrence("twoDays", count = 2)
        val week = recurrence("week", count = 1, unit = "WEEK")
        val month = recurrence("month", count = 1, unit = "MONTH").copy(updatedAt = "2026-11-02T10:01:00")
        val thirtyDays = recurrence("thirtyDays", count = 30)
        assertEquals(listOf("twoDays", "week", "thirtyDays", "month"),
            recurrenceDisplayOrder(listOf(month, week, thirtyDays, twoDays)).map { it.id })
    }
}
