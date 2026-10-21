from pathlib import Path
import re
p = Path(r"E:\sisi\docs\README.md")
t = p.read_text(encoding="utf-8")
row = "| [v0.3.8 开发日志](v0.3/v0.3.8-开发日志.md) | 月份框年月直接取日期条左缘可见日 | 已实施；JVM 通过；APK 见日志 |\n"
if "v0.3.8-开发日志" not in t:
    for needle in ("| [v0.3.7 开发日志]", "| [v0.3.6 开发日志]", "| [v0.3.5"):
        if needle in t:
            t = t.replace(needle, row + needle, 1)
            break
    p.write_text(t, encoding="utf-8")
p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")
t2, _ = re.subn(r"`0\.3\.7`", "`0.3.8`", t, count=1)
t2, _ = re.subn(r"`52`", "`53`", t2, count=1)
if "v0.3.8" not in t2 or "左缘" not in t2:
    needle = "- v0.3.7"
    bullet = "- v0.3.8：月份框年月直接取日期条左侧可见日。详见 [开发日志](docs/v0.3/v0.3.8-开发日志.md)。\n"
    if needle in t2:
        t2 = t2.replace(needle, bullet + needle, 1)
p.write_text(t2, encoding="utf-8")
print("docs ok")
