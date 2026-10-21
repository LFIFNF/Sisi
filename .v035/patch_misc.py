from pathlib import Path
import re

# HistoryViewModel - clock only on day change
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\history\HistoryViewModel.kt")
t = p.read_text(encoding="utf-8-sig")
old = '''    private val clock = flow { while (true) { emit(java.time.ZonedDateTime.now()); delay(1000) } }
    private var cachedInput: DataSnapshot? = null
    private var cachedDay: java.time.LocalDate? = null
    private var cachedProjection = HistoryProjection(emptyList(), emptyList())
    val state = combine(repository.historyData, clock) { snapshot, now ->
        val day = logicalToday(now, snapshot.settings.nightBelongsToPrevious)
        val input = snapshot.copy(expansions = emptyList(), revision = 0)
        if (cachedInput != input || cachedDay != day) {
            cachedProjection = withContext(Dispatchers.Default) { projectHistory(snapshot, day) }
            cachedInput = input; cachedDay = day
        }
        State(snapshot, cachedProjection)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), State())'''

new = '''    /** Tick near minute boundaries so logical day can flip without 1Hz recomposition. */
    private val dayTick = flow {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            emit(now)
            val sec = 60 - now.second
            delay(((sec.coerceIn(1, 60)) * 1000L))
        }
    }
    private var cachedInput: DataSnapshot? = null
    private var cachedDay: java.time.LocalDate? = null
    private var cachedProjection = HistoryProjection(emptyList(), emptyList())
    val state = combine(repository.historyData, dayTick) { snapshot, now ->
        val day = logicalToday(now, snapshot.settings.nightBelongsToPrevious)
        val input = snapshot.copy(expansions = emptyList(), revision = 0)
        if (cachedInput != input || cachedDay != day) {
            cachedProjection = withContext(Dispatchers.Default) { projectHistory(snapshot, day) }
            cachedInput = input; cachedDay = day
        }
        State(snapshot, cachedProjection)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), State())'''

if old in t:
    t = t.replace(old, new)
    print("history clock exact")
else:
    t2, n = re.subn(
        r"private val clock = flow \{ while \(true\) \{ emit\(java\.time\.ZonedDateTime\.now\(\)\); delay\(1000\) \} \}",
        '''private val dayTick = flow {
        while (true) {
            val now = java.time.ZonedDateTime.now()
            emit(now)
            val sec = 60 - now.second
            delay(((sec.coerceIn(1, 60)) * 1000L))
        }
    }''',
        t,
        count=1,
    )
    t2 = t2.replace("combine(repository.historyData, clock)", "combine(repository.historyData, dayTick)")
    if ".distinctUntilChanged().stateIn" not in t2:
        t2 = t2.replace(
            "}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), State())",
            "}.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), State())",
        )
    print("history clock regex", n)
    t = t2

if "import kotlinx.coroutines.flow.*" not in t and "distinctUntilChanged" not in t.split("val state")[0]:
    # star import already there via flow.*
    pass
p.write_text(t, encoding="utf-8")
print("HistoryViewModel", "dayTick" in t, "delay(1000)" in t)

# AppShell snackbar comment + keep 2s (or align comment)
p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\shell\AppShell.kt")
t = p.read_text(encoding="utf-8-sig")
t = t.replace("Snackbar 挂在 Scaffold（底部 Tab 栏上方），5 秒自动隐藏", "Snackbar 挂在 Scaffold（底部 Tab 栏上方），约 2 秒自动隐藏")
t = t.replace("全局操作结果提示：保存/删除成功 + 撤销；5 秒后自动隐藏", "全局操作结果提示：保存/删除成功 + 撤销；约 2 秒后自动隐藏")
# also catch encoding variants - replace if comment still says 5
t = t.replace("5 秒", "2 秒")
p.write_text(t, encoding="utf-8")
print("AppShell snackbar comment updated")

# version bump
p = Path(r"E:\sisi\app\build.gradle.kts")
t = p.read_text(encoding="utf-8-sig")
t = t.replace("versionCode = 49", "versionCode = 50")
t = t.replace('versionName = "0.3.4"', 'versionName = "0.3.5"')
p.write_text(t, encoding="utf-8")
print("version", "0.3.5" in t, "50" in t)
