from pathlib import Path
import re
p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")
t2, n = re.subn(
    r"`versionName` 为 `0\.3\.\d+`，`versionCode` 为 `\d+`",
    "`versionName` 为 `0.3.5`，`versionCode` 为 `50`",
    t,
    count=1,
)
print("version replace", n)
if "v0.3.5" not in t2:
    needle = "- v0.3.3"
    bullet = "- v0.3.5：性能与隐形问题（共享快照、折叠少刷全局、拖拽 rowY、列表预分组/虚拟化等）；不改完成/取消产品语义。详见 [开发日志](docs/v0.3/v0.3.5-开发日志.md)。\n"
    if needle in t2:
        t2 = t2.replace(needle, bullet + needle, 1)
        print("bullet added")
    else:
        print("needle missing")
p.write_text(t2, encoding="utf-8")
print("done")
