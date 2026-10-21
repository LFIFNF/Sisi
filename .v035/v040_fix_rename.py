from pathlib import Path
vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
vm = vm.replace(
    """        if (title.isNotBlank() && title != node.name) {
            repository.renameNode(node.id, title)
        }""",
    """        if (title.isNotBlank() && title != node.name) {
            repository.updateNode(node.copy(name = title))
        }""",
)
vm_p.write_text(vm, encoding="utf-8")
print("fixed rename in scheduleNode")
