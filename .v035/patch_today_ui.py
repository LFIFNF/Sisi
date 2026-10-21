from pathlib import Path
import re

p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\today\TodayScreen.kt")
t = p.read_text(encoding="utf-8-sig")

# DayCell call: remove dayScore, use statusesOf
t2, n = re.subn(
    r"DayCell\(\s*date = d,\s*today = state\.today,\s*selected = d == state\.selectedDate,\s*isToday = d == state\.today,\s*dayScore = state\.dayScore\(d\),\s*statuses = Slot\.entries\.map \{ slotStatus\(state\.arrangements, d\.toString\(\), it\) \},",
    """DayCell(
                            date = d,
                            today = state.today,
                            selected = d == state.selectedDate,
                            isToday = d == state.today,
                            statuses = state.statusesOf(d),""",
    t,
    count=1,
)
print("DayCell call", n)
t = t2 if n else t

# highlight use state.currentSlot
t, n2 = re.subn(
    r"highlight = \(d == state\.today && slot == currentSlot\(\)\)",
    "highlight = (d == state.today && slot == state.currentSlot)",
    t,
)
print("highlight", n2)

# DayCell signature remove dayScore
t, n3 = re.subn(
    r"private fun DayCell\(\s*date: LocalDate,\s*today: LocalDate,\s*selected: Boolean,\s*isToday: Boolean,\s*dayScore: Int,\s*statuses: List<SlotStatus>,",
    """private fun DayCell(
    date: LocalDate,
    today: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    statuses: List<SlotStatus>,""",
    t,
    count=1,
)
print("DayCell sig", n3)

p.write_text(t, encoding="utf-8")
print("TodayScreen patched")
