from pathlib import Path

vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")

if "import app.sishi.data.db.RecurrenceEntity" not in vm:
    vm = vm.replace(
        "import app.sishi.data.db.NodeEntity",
        "import app.sishi.data.db.NodeEntity\nimport app.sishi.data.db.RecurrenceEntity",
    )

# Add segment + recurrences flow after nodes StateFlow
if "var segment" not in vm:
    vm = vm.replace(
        """    val nodes: StateFlow<List<NodeEntity>> = repository.nodes
        .map { list -> list.filter { it.completedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
""",
        """    val nodes: StateFlow<List<NodeEntity>> = repository.nodes
        .map { list -> list.filter { it.completedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 0=主题 1=重复 */
    var segment by mutableStateOf(0)

    val recurrences: StateFlow<List<RecurrenceEntity>> = repository.data
        .map { it?.recurrences.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
""",
    )
    # check repository.data exists - might be session.data via different API
    print("added segment - check repository.data")

# Fix: SishiRepository might expose nodes flow but not data - check
