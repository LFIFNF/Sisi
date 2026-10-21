from pathlib import Path
vm_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsViewModel.kt")
lines = vm_p.read_text(encoding="utf-8").splitlines()
# Remove blank lines that sit between two non-blank? No - that would remove intentional blanks.
# Pattern: odd indices are always empty when doubled from CRLF write
# Safer: if line i is empty and i-1 and i+1 are non-empty code-ish, keep one blank max via collapse
out = []
for l in lines:
    if not l.strip():
        if out and out[-1] != "":
            out.append("")
        # skip consecutive blanks / skip if previous was content and this is the "double"
    else:
        out.append(l)
# That only collapses multiples. For interleaved blank after EVERY line:
out2 = []
i = 0
while i < len(lines):
    out2.append(lines[i])
    if i + 1 < len(lines) and lines[i].strip() and not lines[i+1].strip():
        # peek if i+2 is also content -> skip the blank (doubled file)
        if i + 2 < len(lines) and lines[i+2].strip():
            i += 2
            continue
    i += 1
text = "\n".join(out2) + "\n"
# collapse 3+ blanks to 1
import re
text = re.sub(r"\n{3,}", "\n\n", text)
vm_p.write_text(text, encoding="utf-8")
lines2 = text.splitlines()
print("lines", len(lines2), "empty", sum(1 for l in lines2 if not l.strip()))
print(lines2[0:15])
