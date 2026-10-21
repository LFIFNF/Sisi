from pathlib import Path
vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
vm = vm_p.read_text(encoding="utf-8")
# make saveStandaloneRecurrence suspend and not use launch
import re
vm2, n = re.subn(
    r"fun saveStandaloneRecurrence\(title: String, config: app\.sishi\.domain\.RecurrenceConfig\) \{\n        viewModelScope\.launch \{\n([\s\S]*?)sheet = Sheet\.Hidden\n        \}\n    \}",
    r"suspend fun saveStandaloneRecurrence(title: String, config: app.sishi.domain.RecurrenceConfig) {\n\1sheet = Sheet.Hidden\n    }",
    vm,
    count=1,
)
print("standalone suspend", n)
vm_p.write_text(vm2, encoding="utf-8")

# NodeEditSheet - add ExperimentalLayoutApi import if missing
ne = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet\NodeEditSheet.kt")
t = ne.read_text(encoding="utf-8")
if "ExperimentalLayoutApi" not in t.split("@OptIn")[0]:
    t = t.replace(
        "import androidx.compose.foundation.layout.*",
        "import androidx.compose.foundation.layout.*\nimport androidx.compose.foundation.layout.ExperimentalLayoutApi",
    )
    ne.write_text(t, encoding="utf-8")
print("layout api")
