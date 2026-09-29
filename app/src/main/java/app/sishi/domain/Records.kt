package app.sishi.domain

import app.sishi.data.db.ArrangementEntity

fun normalizeRecord(value: String): String = if (value.isBlank()) "" else value
fun recordSummary(value: String): String = value.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')

data class RecordMonth(val month: String, val entries: List<ArrangementEntity>)
data class RecordGroup(val name: String, val months: List<RecordMonth>)

fun groupRecords(arrangements: List<ArrangementEntity>): List<RecordGroup> = arrangements
    .filter { it.record.isNotBlank() }
    .groupBy { it.title.trim() }
    .entries.sortedWith(compareByDescending<Map.Entry<String, List<ArrangementEntity>>> {
        it.value.maxOf { a -> a.date }
    }.thenBy { it.key })
    .map { (name, entries) ->
        RecordGroup(name, entries.groupBy { it.date.take(7) }.toSortedMap(reverseOrder()).map { (month, values) ->
            RecordMonth(month, values.sortedWith(compareByDescending<ArrangementEntity> { it.date }
                .thenBy { Slot.fromStorage(it.slot).ordinal }.thenBy { it.createdAt }.thenBy { it.id }))
        })
    }
