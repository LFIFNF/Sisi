from pathlib import Path
vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
vm = vm.replace(
    """    fun saveNodeRecurrence(nodeId: String, entity: RecurrenceEntity) {
        viewModelScope.launch { repository.saveRecurrence(entity.copy(nodeId = nodeId)) }
    }

    fun clearNodeRecurrence(nodeId: String) {
        viewModelScope.launch { repository.deleteRecurrenceForNode(nodeId) }
    }""",
    """    suspend fun saveNodeRecurrence(nodeId: String, entity: RecurrenceEntity) {
        repository.saveRecurrence(entity.copy(nodeId = nodeId))
    }

    suspend fun clearNodeRecurrence(nodeId: String) {
        repository.deleteRecurrenceForNode(nodeId)
    }""",
)
vm_p.write_text(vm, encoding="utf-8")
print("suspend save/clear recurrence")
