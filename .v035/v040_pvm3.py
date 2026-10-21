from pathlib import Path
import re

vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
# collapse excessive blank lines (keep at most one)
vm = re.sub(r"\n{3,}", "\n\n", vm)
# also lines that are only blank between every code line from \r\n\r\n pattern
# If every line doubled: "\n\n" between all - convert "\n\n" to "\n" when too many
lines = vm.splitlines()
# Detect if majority of odd lines empty
if sum(1 for i,l in enumerate(lines) if i%2==1 and l.strip()=="") > len(lines)//3:
    lines = [l for i,l in enumerate(lines) if not (i%2==1 and l.strip()=="")]
    vm = "\n".join(lines) + "\n"
    print("undoubled lines", len(lines))
else:
    vm = "\n".join(lines) + "\n"
    print("no undouble needed", len(lines))

if "import app.sishi.data.db.RecurrenceEntity" not in vm:
    vm = vm.replace(
        "import app.sishi.data.db.NodeEntity",
        "import app.sishi.data.db.NodeEntity\nimport app.sishi.data.db.RecurrenceEntity",
    )

if "var segment" not in vm:
    vm = vm.replace(
        """.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    sealed interface Sheet {""",
        """.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 0=主题 1=重复 */
    var segment by mutableStateOf(0)

    val recurrences: StateFlow<List<RecurrenceEntity>> = repository.recurrences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    sealed interface Sheet {""",
    )

# onMenuSchedule -> onMenuEditNode
vm = vm.replace("fun onMenuSchedule(node: NodeEntity)", "fun onMenuEditNode(node: NodeEntity)")
vm = vm.replace("sheet = Sheet.Schedule(node)", "sheet = Sheet.Edit(node)")
vm = vm.replace("Sheet.Schedule", "Sheet.Edit")

if "fun saveStandaloneRecurrence" not in vm:
    insert = '''
    fun openAddRecurrence() { sheet = Sheet.AddRecurrence }

    fun recurrenceFor(nodeId: String): RecurrenceEntity? =
        recurrences.value.firstOrNull { it.nodeId == nodeId }

    fun saveNodeRecurrence(nodeId: String, entity: RecurrenceEntity) {
        viewModelScope.launch { repository.saveRecurrence(entity.copy(nodeId = nodeId)) }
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
                    id = uid("r_"),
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

'''
    vm = vm.replace("    fun dismissSheet()", insert + "    fun dismissSheet()")

vm_p.write_text(vm, encoding="utf-8")
print("segment", "var segment" in vm)
print("recurrences", "val recurrences" in vm)
print("EditNode", "onMenuEditNode" in vm)
print("standalone", "saveStandaloneRecurrence" in vm)
print("brace", vm.count("{")-vm.count("}"))
