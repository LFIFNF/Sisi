from pathlib import Path
import re
# docs README
p = Path(r"E:\sisi\docs\README.md")
t = p.read_text(encoding="utf-8")
row = "| [v0.3.6 开发日志](v0.3/v0.3.6-开发日志.md) | 历史按项目同日时段倒序；今日日期条跨月滑动与月份滞后；今日分页/订阅减负 | 已实施；118 项 JVM 通过；APK 见日志 |\n"
if "v0.3.6-开发日志" not in t:
    needle = "| [v0.3.5 开发日志]"
    if needle in t:
        t = t.replace(needle, row + needle, 1)
    else:
        needle2 = "| [v0.3.3"
        t = t.replace(needle2, row + needle2, 1)
    p.write_text(t, encoding="utf-8")
    print("docs index ok")
# root README
p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")
t2, n = re.subn(r"`0\.3\.5`", "`0.3.6`", t, count=1)
t2, n2 = re.subn(r"`50`", "`51`", t2, count=1)
if "v0.3.6" not in t2 or "日期条" not in t2:
    needle = "- v0.3.5"
    bullet = "- v0.3.6：历史按项目同日时段倒序；今日日期条可跨月，月份按 1 号滞后切换。详见 [开发日志](docs/v0.3/v0.3.6-开发日志.md)。\n"
    if needle in t2:
        t2 = t2.replace(needle, bullet + needle, 1)
p.write_text(t2, encoding="utf-8")
print("readme", n, n2)
