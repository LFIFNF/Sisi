from pathlib import Path
vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
old = '''    fun scheduleNode(node: NodeEntity, title: String, date: LocalDate, slot: Slot) {
        viewModelScope.launch {
            val entity = ArrangementEntity(
                id = uid("a_"),
                date = date.toString(),
                slot = slot.storage,
                title = title,
                nodeId = node.id,
                score = null,
                completedAt = null,
                createdAt = LocalDateTime.now().toString()
            )
            repository.addArrangement(entity)
            sheet = Sheet.Hidden
            shellVm.emitSnackbar("保存成功") {
                viewModelScope.launch { repository.deleteArrangement(entity.id) }
            }
        }
    }
}'''
new = '''    suspend fun scheduleNode(node: NodeEntity, title: String, date: LocalDate, slot: Slot) {
        if (title.isNotBlank() && title != node.name) {
            repository.renameNode(node.id, title)
        }
        val entity = ArrangementEntity(
            id = uid("a_"),
            date = date.toString(),
            slot = slot.storage,
            title = title.ifBlank { node.name },
            nodeId = node.id,
            score = null,
            completedAt = null,
            createdAt = LocalDateTime.now().toString()
        )
        repository.addArrangement(entity)
        shellVm.emitSnackbar("已排进日程") {
            viewModelScope.launch { repository.deleteArrangement(entity.id) }
        }
    }
}'''
# check renameNode API
if "repository.renameNode" not in vm:
    # find how rename works
    pass
if old not in vm:
    print("exact scheduleNode not found")
    i = vm.find("fun scheduleNode")
    print(repr(vm[i:i+600]))
else:
    vm_p.write_text(vm.replace(old, new), encoding="utf-8")
    print("scheduleNode updated")
