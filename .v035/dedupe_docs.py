# -*- coding: utf-8 -*-
from pathlib import Path
import re

docs = Path(r"E:\sisi\docs")
arch_p = docs / "系统架构与设计.md"
guide_p = docs / "开发指南.md"
readme_p = docs / "README.md"

arch = arch_p.read_text(encoding="utf-8")
guide = guide_p.read_text(encoding="utf-8")
readme = readme_p.read_text(encoding="utf-8")

# ---------- ARCH: replace sections 7-9 with slim versions ----------
# Also tighten intro blurb about guide, and section 0 if needed.

new_tail = """## 7. 持久化与兼容（摘要）

- Room 为业务事实源；schema／迁移、备份协议、模式隔离的**细则与版本数字**见 [开发指南 · 配置与数据兼容](开发指南.md#配置与数据兼容)。
- 无 DB 外键：树与安排一致性由 `domain/Rules` + Repository 维护（防环、删除时保留有历史价值的安排等）。
- 失败迁移应保留原库并报错，禁止「清空当升级」。

## 8. 验证（摘要）

在仓库根执行编译与 JVM 单测（Windows：`.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest`）。  
命令变体、已有测试覆盖边界、设备验收提醒见 [开发指南 · 开发验证入口](开发指南.md#开发验证入口) 与 [已知陷阱](开发指南.md#已知陷阱与待核实项)。

## 9. 维护约定

| 文档 | 何时更新 |
| --- | --- |
| 本文 | 包搬迁、数据流变更、或「改某功能该看哪」入口变化时 |
| [开发指南](开发指南.md) | 所有权、生命周期、兼容或验证方式发生**重要边界**变化时（不要求每版迭代） |
| [功能与业务规则](功能与业务规则.md) | 用户可见行为／判定变化时 |
| `docs/v0.3/*` | 该版本需求／施工／验收／开发日志 |

本文保持可扫读（表格 + 路径）。约束长文与陷阱清单放开发指南；需求故事放版本资料。
"""

# Cut from ## 7. to end
m = re.search(r"^## 7\.\s", arch, re.M)
if not m:
    raise SystemExit("arch ## 7 not found")
arch2 = arch[: m.start()] + new_tail

# Update opening quote if it still says long things - keep pointer to guide
# Ensure section 1 mentions guide owns constraints
if "持久化／验证各留短摘要" not in arch2:
    # lightly patch section 1 table row for 开发指南 if present
    arch2 = arch2.replace(
        "| [开发指南](开发指南.md) | 数据所有权、生命周期陷阱、兼容与验证命令 | 完整需求叙述、验收清单 |",
        "| [开发指南](开发指南.md) | **所有权、生命周期、兼容、验证、陷阱**（重大边界才更新） | 包地图、改功能入口（见本文） |",
    )
    # older wording variants
    arch2 = arch2.replace(
        "| [开发指南](开发指南.md) | 数据所有权、生命周期陷阱、兼容与验证命令 | 逐版需求正文 |",
        "| [开发指南](开发指南.md) | **所有权、生命周期、兼容、验证、陷阱**（重大边界才更新） | 包地图、改功能入口（见本文） |",
    )

# Soften any long persistence prose left in §4 if it duplicates - leave §4 as is (data flow is arch's job)

arch_p.write_text(arch2, encoding="utf-8")
print("arch updated", len(arch), "->", len(arch2))

# ---------- GUIDE: replace 「从哪里开始」 ----------
# Find section 从哪里开始 through next ##
m1 = re.search(r"^## 从哪里开始\s*$", guide, re.M)
m2 = re.search(r"^## 数据所有权", guide, re.M)
if not m1 or not m2:
    raise SystemExit(f"guide markers {m1} {m2}")

new_start_section = """## 从哪里开始

环境与构建见[项目 README](../README.md)；**用户可见行为**见[功能与业务规则](功能与业务规则.md)；**包分层、文件地图、数据流、改某功能该看哪**见[系统架构与设计](系统架构与设计.md)。

本文**不重复**路径速查表。只保留影响开发决策的约束：数据所有权、生命周期边界、配置兼容、验证入口与已知陷阱。  
维护节奏：**仅在这些边界或验证方式发生重要变化时更新**，不要求每次版本迭代改本文。

| 你想… | 去哪 |
| --- | --- |
| 打开哪个包／文件、Session→Repository→UI | [系统架构与设计](系统架构与设计.md) |
| 完成／取消／拖拽等业务判定 | [功能与业务规则](功能与业务规则.md) |
| 所有权、跨日／小部件／表单语义陷阱 | 本文下列各节 |
| 某版怎么验收／怎么演进 | [文档索引](README.md) 里的版本资料 |

工程是单 `app` 模块、单 Activity、手动依赖注入（无 Hilt）。入口类名与路径以架构文档为准（`SishiApp`／`AppContainer`／`MainActivity`／`ui/shell` 等）。

"""

guide2 = guide[: m1.start()] + new_start_section + guide[m2.start():]

# Update intro paragraph at top
old_intro = """# 开发指南

本文是当前项目的简洁导航；环境和运行步骤见[项目 README](../README.md)，需求演进见[文档索引](README.md)。本文描述静态核对到的实现与约束，不是完整需求清单或验收报告。仅在重要边界或开发方式变化时维护，不要求每次版本迭代更新。
"""
new_intro = """# 开发指南

本文记录**实现约束与陷阱**：数据所有权、生命周期、配置兼容、验证入口。不是需求清单，也不是文件地图。

- 行为「做什么」→ [功能与业务规则](功能与业务规则.md)
- 改代码「看哪」→ [系统架构与设计](系统架构与设计.md)
- 环境构建 → [项目 README](../README.md)；版本演进 → [文档索引](README.md)

仅在重要边界或开发验证方式变化时维护，**不要求**每次版本迭代更新。
"""
if guide2.startswith("# 开发指南"):
    # replace first block until first ##
    m = re.search(r"^## ", guide2, re.M)
    guide2 = new_intro + "\n" + guide2[m.start():]
else:
    raise SystemExit("guide title missing")

# Add a short cross-link under 配置与数据兼容 header if not present
if "细节数字以源码为准" not in guide2:
    guide2 = guide2.replace(
        "## 配置与数据兼容\n",
        "## 配置与数据兼容\n\n（架构文档此处仅保留摘要并链到本节。）\n",
        1,
    )

guide_p.write_text(guide2, encoding="utf-8")
print("guide updated", len(guide), "->", len(guide2))

# ---------- README ----------
# Reading order lines 3 and 4
readme2 = readme
readme2 = readme2.replace(
    "3. [系统架构与设计](系统架构与设计.md)：给 AI／开发的分层、路径、数据流与「改某功能看哪」；与规则文档分工明确。",
    "3. [系统架构与设计](系统架构与设计.md)：地图、数据流、「改某功能看哪」；与规则文档配对。持久化／验证只留摘要，细则见开发指南。",
)
readme2 = readme2.replace(
    "4. [开发指南](开发指南.md)：定位源码职责，理解数据、生命周期和兼容边界，再开始修改。",
    "4. [开发指南](开发指南.md)：所有权、生命周期、兼容、验证与陷阱（重大边界才更新）；路径速查见系统架构，不在此重复。",
)

# Table rows
readme2 = readme2.replace(
    "| [系统架构与设计](系统架构与设计.md) | 分层、关键路径、Session／Repository／UI 数据流、改功能入口；面向 AI | 与规则文档配对；实现指路，非需求正文 |",
    "| [系统架构与设计](系统架构与设计.md) | 分层／路径／数据流／改功能入口；面向 AI | 地图文档；持久化与验证细则见开发指南 |",
)

# Add or update 开发指南 table row — may be missing from table
if "| [开发指南]" not in readme2:
    # insert after 系统架构 row
    key = "| [系统架构与设计]"
    i = readme2.find(key)
    if i < 0:
        raise SystemExit("arch table row missing")
    nl = readme2.find("\n", i)
    row = "| [开发指南](开发指南.md) | 数据所有权、生命周期、兼容、验证、已知陷阱 | 重大边界才更新；不重复包地图 |\n"
    readme2 = readme2[: nl + 1] + row + readme2[nl + 1 :]
else:
    # refresh existing row if it's a long old one - find line
    lines = readme2.splitlines(True)
    out = []
    for line in lines:
        if line.startswith("| [开发指南]"):
            out.append("| [开发指南](开发指南.md) | 数据所有权、生命周期、兼容、验证、已知陷阱 | 重大边界才更新；不重复包地图 |\n")
        else:
            out.append(line)
    readme2 = "".join(out)

# Maintenance bullet about 开发指南 — keep consistent
readme2 = readme2.replace(
    "**开发指南仅在模块边界、数据所有权、架构/生命周期约束、配置兼容或开发验证方式发生重要变化时维护，不要求每次版本迭代更新。** 界面细节、临时施工步骤和逐次验收结果放在相应版本资料中。",
    "**开发指南**仅在数据所有权、生命周期、配置兼容或验证方式发生重要变化时维护（不跟每版 UI 迭代）。**系统架构与设计**在包搬迁或「改功能入口」变化时更新。界面细节与逐次验收放版本资料；用户可见行为放《功能与业务规则》。",
)

readme_p.write_text(readme2, encoding="utf-8")
print("readme updated")

# sanity
for p in (arch_p, guide_p):
    t = p.read_text(encoding="utf-8")
    print(p.name, "系统架构" in t or True, "开发指南" in t)
print("arch has short persist", "细则与版本数字" in arch_p.read_text(encoding="utf-8"))
print("guide points to arch", "系统架构与设计" in guide_p.read_text(encoding="utf-8"))
print("guide has path table removed?", "AppContainer" in guide_p.read_text(encoding="utf-8")[:1200])
