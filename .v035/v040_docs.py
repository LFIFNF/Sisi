from pathlib import Path
import re

docs = Path(r"E:\sisi\docs")

# Business rules - update sections 3.2, 4
br_p = docs / "功能与业务规则.md"
br = br_p.read_text(encoding="utf-8")
br = br.replace("对照版本：`0.3.10`", "对照版本：`0.4.0`")
br = br.replace("与 v0.3.10 行为对齐", "与 v0.4.0 行为对齐")

# Replace 3.2 save + add reminders
old_32 = """### 3.2 安排表单（要点）

字段顺序：**名称 → 记录 → 分数（可空）**。  
记录可多行，回车只换行、不提交。记录可空；纯空白视为无记录。  
分数为可选档位（常见为 +1～+6，再点可取消）；未选则该安排不计分贡献。  

保存约定（当前行为）：

- 非空有效内容在关闭表单时一般会保存；「关闭且不保存」放弃本次修改。  
- **保存**与**标记完成**是不同动作：未显式「完成并保存」时，保存不等于完成。  
- 打开另一条安排时，不沿用上一条的记录草稿。
"""

new_32 = """### 3.2 安排表单（要点）

字段顺序（新增临时安排）：**名称 → 重复性任务提醒 → 选择项目 → …**；编辑态仍为名称／记录／分数等。  
记录可多行，回车只换行、不提交。记录可空；纯空白视为无记录。  
分数为可选档位（常见为 +1～+5，旧数据可能仍有 +6）；未选则该安排不计分贡献。  

**重复性任务提醒**（取代原「常用名称」）：

- 列出已设置重复的任务／活动；**较新的重复排在前面**。  
- 点一条：把名称写入安排（若关联主题则一并关联）；**不会自动生成日程**，只是填表。  
- 右侧 **×**：删除该条重复提醒（去掉该重复设置）。  

保存约定：

- 已输入非空名称后，**下滑／点外部关闭必须保存**安排；「关闭且不保存」才放弃。  
- **保存**与**标记完成**是不同动作。  
- 打开另一条安排时，不沿用上一条的记录草稿。
"""
if old_32 not in br:
    print("WARN 3.2 block mismatch")
else:
    br = br.replace(old_32, new_32)
    print("3.2 ok")

# Replace section 4 heavily
old_4_start = br.find("## 4. 项目")
old_5 = br.find("## 5. 完成与取消完成")
if old_4_start < 0 or old_5 < 0:
    raise SystemExit("section 4/5 markers")
new_4 = """## 4. 项目

项目页顶部分页：**主题 | 重复**（交互参考历史页分段）。

### 4.1 主题页（原项目树）

- 只展示**未完成**节点；完成后从主题页消失。  
- 说明文案仅在主题页展示（精简：左侧箭头折叠；点中间编辑；抓手拖动与末尾升顶层等）。  
- **折叠**：仅点左侧折叠符号；**不再**点整行折叠。  
- **点中间（标题区）**：打开「编辑」表单（见 4.2）。  
- **长按标题区**：完成／改名／删除等（同级／子级改在编辑里）。  
- **右侧抓手**：长按拖拽；不弹长按菜单。拖拽视觉与落点规则见下。

#### 拖拽落点（含灰线预览）

长按抓手后：原行半透明留位、不跟手；跟手灰线；列表按灰线实时预览 BEFORE／INTO／AFTER／末尾升根（规则同前版）。

### 4.2 编辑表单（原「排进日程」）

标题为「编辑」，含：

1. **排进日程**（默认折叠）：展开后选日期／时段（默认仍按原规则）；**确定**保存并关闭；**直接关闭窗口也保存**排期。  
2. **添加同级**／**添加子级**。  
3. **设置重复**：  
   - **间隔重复**：每（最多两位数）+ 日／周／月／年；  
   - **固定重复**：周（周一…日多选）；月（1…当月天数，整齐换行多选）；年（1…12 月多选）。

### 4.3 重复页

- 提示：重复任务会在「今日 → 添加安排」里作为提醒出现，**不会自动写入日程**。  
- 列出主题中所有已设重复的任务，以及独立「重复性活动」，并显示方式与间隔明细。  
- 右上角 **+**：添加重复性活动（标题 + 重复方式）。  
- 条目可 × 删除该重复。

### 4.4 删除与改名（主题）

- 删除节点：自己与子孙移出树；有历史价值的安排仍可在历史中看到。  
- 未完成节点改名可同步相关未完成安排标题。

"""
br = br[:old_4_start] + new_4 + br[old_5:]

# Update quick reference table rows for 项目
br = br.replace(
    "| 项目拖拽 | 原项半透明留位 + 灰线跟手 + 实时预览；末尾空白升顶层 |",
    "| 项目 | 主题｜重复分页；编辑含排进日程／同级／子级／设置重复；拖拽灰线预览；末尾升顶层 |\n| 重复提醒 | 添加安排里展示；点选填入；× 删除；不自动排日程 |",
)
br = br.replace(
    "| 抓手长按 | 只拖拽，不弹长按菜单 |",
    "| 主题点击 | 仅箭头折叠；中间打开编辑；抓手只拖拽 |",
)

br_p.write_text(br, encoding="utf-8")
print("business rules updated", "0.4.0" in br)

# Architecture - update projects entry
arch_p = docs / "系统架构与设计.md"
arch = arch_p.read_text(encoding="utf-8")
arch = arch.replace("撰写时约 `0.3.10` / `55`", "撰写时约 `0.4.0` / `56`")
if "Recurrence" not in arch and "重复" not in arch[arch.find("改某功能"):arch.find("改某功能")+800]:
    # patch projects row in 改某功能 table
    arch = arch.replace(
        "| 项目树展示／折叠 | 规则文档 §4 | `ProjectsScreen`／`ProjectsViewModel`；折叠用 UI 写路径 | 项目相关单测 |",
        "| 项目树／主题｜重复／编辑／重复规则 | 规则文档 §4 | `ProjectsScreen`／`ProjectsViewModel`；`NodeEditSheet`；`domain/Recurrence.kt`；`RecurrenceEntity` | `V040RecurrenceTest` |",
    )
    arch = arch.replace(
        "| 拖拽落点／灰线／升根 | 规则文档 §4.3 | `ProjectsScreen.kt`（手势与预览）；`ProjectsViewModel.resolveDropTarget`／`quickMove*`；`Repository.reorderNode` | `V039*`／`V0310*` |",
        "| 拖拽落点／灰线／升根 | 规则文档 §4.1 | `ProjectsScreen.kt`；`resolveDropTarget`／`quickMove*`；`reorderNode` | `V039*`／`V0310*` |\n| 安排表单提醒／关闭保存 | 规则文档 §3.2 | `ArrangementSheet`；`TodayViewModel`；`RecurrenceEntity` | 关闭保存与提醒单测／手工 |",
    )
    # data layer mention
    if "RecurrenceEntity" not in arch:
        arch = arch.replace(
            "| `data/db/Entities.kt` | 节点、安排、支出、完成事件、策略、设置等实体 |",
            "| `data/db/Entities.kt` | 节点、安排、支出、完成事件、**重复（recurrence）**、策略、设置等实体 |",
        )
arch_p.write_text(arch, encoding="utf-8")
print("arch updated")

# changelog
log = docs / "v0.3" / "v0.4.0-开发日志.md"
# put under v0.3 folder as other logs or create v0.4? User said docs and 开发日志 - previous were under v0.3. I'll use docs/v0.4/ or docs/v0.3/ for consistency with index. Create docs/v0.4/
log.parent.mkdir(parents=True, exist_ok=True)
# Actually put in docs/v0.4/
v04 = docs / "v0.4"
v04.mkdir(exist_ok=True)
log = v04 / "v0.4.0-开发日志.md"
log.write_text("""# v0.4.0 开发日志

日期：2026-10-22（Asia/Shanghai）  
版本：`versionName 0.4.0` / `versionCode 56`  
前置：`0.3.10`（versionCode 55）

## 动机

今日添加安排关闭未可靠保存；需要用「重复性任务提醒」替代常用名称，并在项目中支持主题／重复分页与重复规则设置。

## 改动摘要

- **今日安排**：下滑关闭在已输入名称时强制保存（`NonCancellable`）；常用名称 → 重复性任务提醒（新在前，× 可删；点选填入）。  
- **项目页**：顶部分页「主题｜重复」；说明只在主题页；主题树仅箭头折叠，点中间打开「编辑」。  
- **编辑**：排进日程默认可折叠，确定／关闭均保存排期；含添加同级／子级、设置间隔／周／月／年重复。  
- **重复页**：列表展示已设重复 + 独立重复性活动；+ 添加；提示不会自动写入日程。  
- **数据**：`recurrence` 表，Room schema 6；备份编解码兼容。  
- **产品约定不变**：完成整树／取消只还原当前。

## 验证

- JVM 单测见构建记录（含 `V040RecurrenceTest`）  
- APK：`app/build/outputs/apk/debug/sishi-0.4.0-debug.apk`
""", encoding="utf-8")

# docs README
idx = docs / "README.md"
t = idx.read_text(encoding="utf-8")
row = "| [v0.4.0 开发日志](v0.4/v0.4.0-开发日志.md) | 重复提醒与项目主题｜重复；安排关闭保存；编辑／设置重复 | 已实施；APK 见日志 |\n"
if "v0.4.0-开发日志" not in t:
    key = "| [功能与业务规则]"
    # insert after 开发指南 row or at top of version logs after arch/guide
    key2 = "| [v0.3.10 "
    i = t.find(key2)
    if i >= 0:
        t = t[:i] + row + t[i:]
    # update business rules boundary
    t = t.replace("与 v0.3.10 行为对齐", "与 v0.4.0 行为对齐")
idx.write_text(t, encoding="utf-8")

# root README
root = Path(r"E:\sisi\README.md")
rt = root.read_text(encoding="utf-8")
rt = rt.replace("`0.3.10`", "`0.4.0`").replace("`55`", "`56`")
rt = re.sub(
    r"\*\*最新：v0\.3\.10\*\*[^\n]+",
    "**最新：v0.4.0** — 重复性任务提醒与项目「主题｜重复」；安排关闭必存；编辑可设重复。详见 [v0.4.0 开发日志](docs/v0.4/v0.4.0-开发日志.md)；更早变更见 [文档索引](docs/README.md)。",
    rt,
    count=1,
)
root.write_text(rt, encoding="utf-8")
print("docs+readme ok")
