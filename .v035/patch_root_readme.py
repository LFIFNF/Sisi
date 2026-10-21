# -*- coding: utf-8 -*-
from pathlib import Path

p = Path(r"E:\sisi\README.md")
t = p.read_text(encoding="utf-8")

old_status_start = t.find("## 当前状态")
old_env = t.find("## 环境与构建")
if old_status_start < 0 or old_env < 0:
    raise SystemExit("status/env markers missing")

new_status = """## 当前状态

- 当前工程只有一个 `app` 模块，使用 Kotlin、Jetpack Compose、Room 和 Glance；未发现 Web 应用或服务端源码。
- [应用构建配置](app/build.gradle.kts)中的 `versionName` 为 `0.3.10`、`versionCode` 为 `55`，尚未发布。
- **最新：v0.3.10** — 拖拽时原项半透明留位、跟手灰线、列表按灰线实时预览落点。详见 [v0.3.10 开发日志](docs/v0.3/v0.3.10-开发日志.md)；更早版本变更见 [文档索引](docs/README.md)。
- 本机已配置 [VS Code Android 模拟器任务](docs/VSCode-Android.md)，可按 `Ctrl+Shift+B` 构建并运行。

"""

t2 = t[:old_status_start] + new_status + t[old_env:]

old_docs_start = t2.find("## 开发与文档入口")
if old_docs_start < 0:
    raise SystemExit("docs section missing")
rest = t2[old_docs_start:]
idx = rest.find("快速验证入口")
if idx < 0:
    raise SystemExit("quick verify missing")

new_docs = """## 开发与文档入口

- [文档索引](docs/README.md)：阅读顺序、版本资料表与维护约定。
- [功能与业务规则](docs/功能与业务规则.md)：用户可见行为与业务判定（不含实现）。
- [系统架构与设计](docs/系统架构与设计.md)：分层、路径、数据流、「改某功能看哪」。
- [开发指南](docs/开发指南.md)：数据所有权、生命周期、兼容、验证入口与已知陷阱（重大边界才更新；路径速查见系统架构）。
- [单元测试源码](app/src/test/java/app/sishi/domain)：领域规则、日期和小部件快照测试。

"""

t3 = t2[:old_docs_start] + new_docs + rest[idx:]
p.write_text(t3, encoding="utf-8")
print("ok", len(t), "->", len(t3))
