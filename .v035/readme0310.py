from pathlib import Path

docs = Path(r"E:\sisi\docs\README.md")
t = docs.read_text(encoding="utf-8")
row = "| [v0.3.10 开发日志](v0.3/v0.3.10-开发日志.md) | 拖拽：原项半透明留位 + 跟手灰线 + 实时落点预览 | 已实施；124 项 JVM 通过；APK 见日志 |\n"
if "v0.3.10-开发日志" not in t:
    idx = t.find("| [v0.3.9 ")
    if idx < 0:
        raise SystemExit("v0.3.9 row missing in docs/README")
    docs.write_text(t[:idx] + row + t[idx:], encoding="utf-8")
    print("docs README: inserted")
else:
    print("docs README: already")

root = Path(r"E:\sisi\README.md")
t = root.read_text(encoding="utf-8")
changed = False
if "`0.3.9`" in t:
    t = t.replace("`0.3.9`", "`0.3.10`", 1)
    changed = True
if "`54`" in t:
    t = t.replace("`54`", "`55`", 1)
    changed = True
bullet = "- v0.3.10：拖拽原项留位半透明；跟手灰线；列表实时预览落点。详见 [开发日志](docs/v0.3/v0.3.10-开发日志.md)。\n"
if "跟手灰线" not in t:
    needle = "- v0.3.9"
    idx = t.find(needle)
    if idx < 0:
        raise SystemExit("v0.3.9 bullet missing in root README")
    t = t[:idx] + bullet + t[idx:]
    changed = True
if changed:
    root.write_text(t, encoding="utf-8")
    print("root README: updated")
else:
    print("root README: no change")

print("verify docs", "0.3.10" in docs.read_text(encoding="utf-8"))
print("verify root", "0.3.10" in root.read_text(encoding="utf-8"))
