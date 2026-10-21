from pathlib import Path
import re
p = Path(r"E:\sisi\docs\README.md")
t = p.read_text(encoding="utf-8")
row = "| [v0.3.7 开发日志](v0.3/v0.3.7-开发日志.md) | 月份向右滑切换修复；任务列表解锁日期；日期条↔列表动画跟随 | 已实施；118 项 JVM 通过；APK 见日志 |\n"
if "v0.3.7-开发日志" not in t:
    for needle in ("| [v0.3.6 开发日志]", "| [v0.3.5 开发日志]", "| [v0.3.3"):
        if needle in t:
            t = t.replace(needle, row + needle, 1)
            break
    p.write_text(t, encoding="utf-8")
    print("docs index")
p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")
t2, n = re.subn(r"`0\.3\.6`", "`0.3.7`", t, count=1)
t2, n2 = re.subn(r"`51`", "`52`", t2, count=1)
if "v0.3.7" not in t2 or "月份向右" not in t2:
    needle = "- v0.3.6"
    bullet = "- v0.3.7：日期条向右滑月份切换、任务列表解锁日期、条↔列表动画跟随。详见 [开发日志](docs/v0.3/v0.3.7-开发日志.md)。\n"
    if needle in t2:
        t2 = t2.replace(needle, bullet + needle, 1)
p.write_text(t2, encoding="utf-8")
print("readme", n, n2)
