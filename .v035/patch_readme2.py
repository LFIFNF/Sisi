from pathlib import Path
import re
p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")
t2, n = re.subn(r"`0\.3\.3`", "`0.3.5`", t, count=1)
t2, n2 = re.subn(r"`48`", "`50`", t2, count=1)
print("replacements", n, n2)
p.write_text(t2, encoding="utf-8")
print(p.read_text(encoding="utf-8").splitlines()[7])
