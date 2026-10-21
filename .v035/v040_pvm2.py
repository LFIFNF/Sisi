from pathlib import Path

repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
if "observeRecurrences" not in repo.split("val recurrences")[0] if False else True:
    if "val recurrences: Flow" not in repo:
        repo = repo.replace(
            "val nameUses: Flow<List<NameUseEntity>> = dao.observeNameUses()",
            "val nameUses: Flow<List<NameUseEntity>> = dao.observeNameUses()\n"
            "    val recurrences: Flow<List<app.sishi.data.db.RecurrenceEntity>> = dao.observeRecurrences()",
        )
        repo_p.write_text(repo, encoding="utf-8")
        print("repo flow ok")

vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
# Fix bad repository.data if present
vm = vm.replace(
    """    val recurrences: StateFlow<List<RecurrenceEntity>> = repository.data
        .map { it?.recurrences.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
""",
    """    val recurrences: StateFlow<List<RecurrenceEntity>> = repository.recurrences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
""",
)

# Sheet types
if "data class Edit(" not in vm:
    vm = vm.replace(
        "data class Schedule(val node: NodeEntity) : Sheet",
        "data class Edit(val node: NodeEntity) : Sheet\n        data object AddRecurrence : Sheet",
    )
vm = vm.replace(
    """    fun onMenuSchedule(node: NodeEntity) {
        sheet = Sheet.Schedule(node)
""",
    """    fun onMenuEditNode(node: NodeEntity) {
        sheet = Sheet.Edit(node)
""",
)
# also any remaining Schedule
vm = vm.replace("Sheet.Schedule", "Sheet.Edit")

# Recurrence helpers
if "fun saveNodeRecurrence" not in vm:
    insert = """
    fun openAddRecurrence() {
        sheet = Sheet.AddRecurrence
    }

    fun recurrenceFor(nodeId: String): RecurrenceEntity? =
        recurrences.value.firstOrNull { it.nodeId == nodeId }

    fun saveNodeRecurrence(nodeId: String, entity: RecurrenceEntity) {
        viewModelScope.launch {
            repository.saveRecurrence(entity.copy(nodeId = nodeId))
        }
    }

    fun clearNodeRecurrence(nodeId: String) {
        viewModelScope.launch { repository.deleteRecurrenceForNode(nodeId) }
    }

    fun deleteRecurrence(id: String) {
        viewModelScope.launch { repository.deleteRecurrence(id) }
    }

    fun saveStandaloneRecurrence(title: String, config: app.sishi.domain.RecurrenceConfig) {
        viewModelScope.launch {
            val now = java.time.Instant.now().toString()
            repository.saveRecurrence(
                RecurrenceEntity(
                    id = app.sishi.domain.uid("r_"),
                    title = title,
                    nodeId = null,
                    kind = config.kind.name,
                    intervalCount = app.sishi.domain.clampIntervalCount(config.intervalCount),
                    intervalUnit = config.intervalUnit.storage,
                    weekdays = app.sishi.domain.formatIntCsv(config.weekdays),
                    monthDays = app.sishi.domain.formatIntCsv(config.monthDays),
                    months = app.sishi.domain.formatIntCsv(config.months),
                    createdAt = now,
                    updatedAt = now
                )
            )
            sheet = Sheet.Hidden
        }
    }

"""
    # before dismissSheet
    if "fun dismissSheet" in vm and "saveStandaloneRecurrence" not in vm:
        vm = vm.replace("    fun dismissSheet()", insert + "    fun dismissSheet()")

vm_p.write_text(vm, encoding="utf-8")
print("VM ok", "AddRecurrence" in vm, "repository.recurrences" in vm, "repository.data" in vm)
