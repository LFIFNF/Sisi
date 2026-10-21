from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayViewModel.kt")
t = p.read_text(encoding="utf-8-sig")

# Enhance UiState with grouped arrangements
old_ui = '''    data class UiState(
        val selectedDate: LocalDate = logicalToday(),
        val today: LocalDate = logicalToday(),
        val arrangements: List<ArrangementEntity> = emptyList(),
        val nodes: List<NodeEntity> = emptyList(),
        val nameUses: List<NameUseEntity> = emptyList(),
        val policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList()
    ) {
        fun dayScore(date: LocalDate): Int =
            app.sishi.domain.dayScore(arrangements, date.toString(), policies)

        fun arrangementsOf(date: LocalDate, slot: Slot): List<ArrangementEntity> =
            arrangements
                .filter { it.date == date.toString() && it.slot == slot.storage }
                .sortedBy { it.createdAt }
    }'''

new_ui = '''    data class UiState(
        val selectedDate: LocalDate = logicalToday(),
        val today: LocalDate = logicalToday(),
        val arrangements: List<ArrangementEntity> = emptyList(),
        val nodes: List<NodeEntity> = emptyList(),
        val nameUses: List<NameUseEntity> = emptyList(),
        val policies: List<app.sishi.data.db.SlotScorePolicy> = emptyList(),
        val arrangementsBySlot: Map<Pair<String, String>, List<ArrangementEntity>> = emptyMap(),
        val currentSlot: Slot = app.sishi.domain.currentSlot()
    ) {
        fun dayScore(date: LocalDate): Int =
            app.sishi.domain.dayScore(arrangements, date.toString(), policies)

        fun arrangementsOf(date: LocalDate, slot: Slot): List<ArrangementEntity> =
            arrangementsBySlot[date.toString() to slot.storage].orEmpty()

        fun statusesOf(date: LocalDate): List<app.sishi.domain.SlotStatus> =
            Slot.entries.map { slot ->
                val list = arrangementsOf(date, slot)
                when {
                    list.isEmpty() -> app.sishi.domain.SlotStatus.Empty
                    list.all { it.completedAt != null } -> app.sishi.domain.SlotStatus.Done
                    else -> app.sishi.domain.SlotStatus.Open
                }
            }
    }'''

if old_ui in t:
    t = t.replace(old_ui, new_ui)
    print("UiState exact")
else:
    print("UiState NOT FOUND")
    print(repr(t[t.find("data class UiState"):t.find("data class UiState")+400]))

old_combine = '''    val state: StateFlow<UiState> = combine(
        shellVm.selectedDate,
        repository.historyData,
        shellVm.nightBelongsToPrevious
    ) { date, snapshot, nightPrev ->
        UiState(
            selectedDate = date,
            today = logicalToday(now = java.time.ZonedDateTime.now(), nightBelongsToPrevious = nightPrev),
            arrangements = snapshot.arrangements,
            nodes = snapshot.nodes,
            nameUses = snapshot.names,
            policies = snapshot.policies
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())'''

new_combine = '''    /** Minute-aligned tick: refresh logical today / current slot without 1Hz recomposition. */
    private val clockTick = kotlinx.coroutines.flow.flow {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            emit(now)
            delay(((60 - now.second).coerceIn(1, 60)) * 1000L)
        }
    }

    val state: StateFlow<UiState> = combine(
        shellVm.selectedDate,
        repository.historyData,
        shellVm.nightBelongsToPrevious,
        clockTick
    ) { date, snapshot, nightPrev, now ->
        val arrangements = snapshot.arrangements
        UiState(
            selectedDate = date,
            today = logicalToday(now = now, nightBelongsToPrevious = nightPrev),
            arrangements = arrangements,
            nodes = snapshot.nodes,
            nameUses = snapshot.names,
            policies = snapshot.policies,
            arrangementsBySlot = arrangements.groupBy { it.date to it.slot }
                .mapValues { (_, rows) -> rows.sortedBy { it.createdAt } },
            currentSlot = app.sishi.domain.currentSlot(now)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())'''

if old_combine in t:
    t = t.replace(old_combine, new_combine)
    print("combine exact")
else:
    print("combine NOT FOUND")

# ensure delay import
if "import kotlinx.coroutines.delay" not in t:
    t = t.replace("import kotlinx.coroutines.launch", "import kotlinx.coroutines.delay\nimport kotlinx.coroutines.launch")

p.write_text(t, encoding="utf-8")
print("TodayViewModel done")
