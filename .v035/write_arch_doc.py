from pathlib import Path

doc = r'''# 系统架构与设计

> **给 AI／开发的快速指路图**：改哪里、数据怎么走、和别的文档怎么分工。  
> 产品「做什么／怎么判定」见 [功能与业务规则](功能与业务规则.md)。环境构建见 [根 README](../README.md)。边界陷阱与验证入口见 [开发指南](开发指南.md)。

当前应用版本以 `app/build.gradle.kts` 的 `versionName` / `versionCode` 为准（撰写时约 `0.3.10` / `55`）。

---

## 0. 两分钟结论

| 问题 | 答案 |
| --- | --- |
| 工程形态 | 单模块 `app`，单 Activity，Compose UI，Room 持久化，Glance 小部件；**手动 DI**（无 Hilt） |
| 包根 | `app/src/main/java/app/sishi/` |
| 业务事实源 | Room（经 `DataSession` → `SishiRepository`） |
| UI 怎么拿数据 | 多页共享 `DataSession` 的 snapshot `StateFlow`；折叠等 UI-only 写走 `writeUi`，不抬 revision |
| 规则放哪 | 可单测纯函数在 `domain/`；真正落库在 `SishiRepository` 事务里 |
| 改产品语义先看 | [功能与业务规则](功能与业务规则.md) |
| 改代码落点先看 | 本文「改某功能该看哪」 |

---

## 1. 与《功能与业务规则》的分工

| 文档 | 写什么 | 不写什么 |
| --- | --- | --- |
| [功能与业务规则](功能与业务规则.md) | 用户可见行为、业务判定、不对称规则（如完成整树／取消当前） | 类名、包路径、库表、架构 |
| **本文（系统架构与设计）** | 分层、路径、数据流、改功能入口、协作约定 | 完整需求叙述、验收清单 |
| [开发指南](开发指南.md) | 数据所有权、生命周期陷阱、兼容与验证命令 | 逐版需求正文 |
| `docs/v0.3/*` | 某版本需求／施工／验收／开发日志 | 当作「当前唯一真相」（以源码 + 规则文档为准） |

**AI 默认工作流：**

1. 用户说清要改的行为 → 对照《功能与业务规则》是否已有约定。  
2. 用本文定位包／文件 → 改 `domain` 规则与／或 `Repository`／对应 `*ViewModel`／`*Screen`。  
3. 跑 `compileDebugKotlin` + `testDebugUnitTest`；需要则 `assembleDebug`、写 `docs/v0.3/v0.x.y-开发日志.md`、更新索引；**commit 勿 push**（除非用户明确要求 push）。

---

## 2. 模块分层（逻辑层，非 Gradle 多模块）

```
┌─────────────────────────────────────────────────────────┐
│  widget/     Glance 小部件、闹钟调度、点击回 App          │
├─────────────────────────────────────────────────────────┤
│  ui/         Compose 页面 + ViewModel + sheet + theme   │
│              shell 持有四 Tab 与共享选中日期               │
├─────────────────────────────────────────────────────────┤
│  domain/     纯规则与投影（Dates/Slot/Rules/Scoring/…） │
│              直接使用 Room 实体类型，但尽量无 Android UI  │
├─────────────────────────────────────────────────────────┤
│  data/       session 门闩、Repository、Room、backup、设置 │
├─────────────────────────────────────────────────────────┤
│  di/         AppContainer 组装依赖                        │
└─────────────────────────────────────────────────────────┘
入口：SishiApp → AppContainer；MainActivity → AppShell（Compose）
```

测试：

- JVM：`app/src/test/java/app/sishi/`（大量 `domain/*Test`、页面规则如 `ui/projects/V039*`）  
- 设备：`app/src/androidTest/java/app/sishi/`（数据层等）

---

## 3. 关键包与文件地图

路径均相对 `app/src/main/java/app/sishi/`。

### 3.1 启动与壳

| 路径 | 职责 |
| --- | --- |
| `SishiApp.kt` | Application；建 `AppContainer`；不灌演示数据 |
| `MainActivity.kt` | Compose 宿主；`singleTask`；深链／小部件 Intent；时间接收与前台补刷 |
| `di/AppContainer.kt` | 手动注入：DB／Session／Repository／设置等 |
| `ui/shell/AppShell.kt` | 四 Tab 导航 |
| `ui/shell/AppShellViewModel.kt` | **共享** `selectedDate`、夜归属相关状态、Snackbar、一次性请求 |

### 3.2 UI 按功能

| 路径 | 职责 |
| --- | --- |
| `ui/today/TodayScreen.kt` + `TodayViewModel.kt` | 今日日期条、时段列表、安排编辑入口 |
| `ui/projects/ProjectsScreen.kt` + `ProjectsViewModel.kt` | 项目树、折叠、拖拽落点（灰线预览／升根） |
| `ui/points/PointsScreen.kt` + `PointsViewModel.kt` | 余额、月账、支出 |
| `ui/history/HistoryScreen.kt` + `HistoryViewModel.kt` + `HistoryItem.kt` | 历史两种视图、折叠、菜单 |
| `ui/sheet/*` | `ScheduleSheet`／`ArrangementSheet`／`SpendSheet`／`ActionMenuSheet` 等表单与菜单 |
| `ui/settings/DataControls.kt` | 备份／恢复／模式切换等设置向控件 |
| `ui/components/RecordSummary.kt` | 记录一行摘要展示 |
| `ui/theme/Theme.kt` | 颜色字号等 |

### 3.3 Domain（先改规则再落库）

| 路径 | 职责 |
| --- | --- |
| `domain/Dates.kt` | 逻辑今日、当前时段、日期条／月份框辅助（含 `monthFromStripLeft`） |
| `domain/Slot.kt` | 早／午／晚／夜存储值与文案 |
| `domain/Rules.kt` | 完成整树、取消当前、删除树、移动防环、支出校验、常用名等 **计划** |
| `domain/Scoring.kt` | 按日时段 SUM／MAX 汇总 |
| `domain/HistoryProjection.kt` | 历史树／日期投影与同日时段排序 |
| `domain/HistoryVisibility.kt` | 隐藏成员匹配 |
| `domain/Records.kt` / `SourceSnapshots.kt` | 记录与来源路径快照 |
| `domain/OperationUndo.kt` | 撤销相关结构 |
| `domain/WidgetSnapshot.kt` | 小部件展示用快照 |
| `domain/BackupPolicy.kt` | 备份策略纯逻辑 |

### 3.4 Data

| 路径 | 职责 |
| --- | --- |
| `data/session/DataSession.kt` | **会话门闩**；共享 `DataSnapshot`；`write` vs `writeUi`；按 mode 换库 |
| `data/repo/SishiRepository.kt` | **唯一业务写入口**；调 domain 计划 + DAO 事务；写后刷新小部件 |
| `data/db/Entities.kt` | 节点、安排、支出、完成事件、策略、设置等实体 |
| `data/db/Dao.kt` / `SishiDatabase.kt` | 查询与 schema／迁移 |
| `data/SettingsStore.kt` | 设置观察与兼容入口 |
| `data/backup/*` | 编解码、备份服务、自动备份、测试数据注入 |

### 3.5 小部件

| 路径 | 职责 |
| --- | --- |
| `widget/TodayWidget.kt` | Glance UI |
| `widget/TodayWidgetUpdater.kt` / `TodayWidgetScheduler.kt` | 刷新与边界闹钟 |
| `widget/TodayWidgetReceiver.kt` / `AddFromWidgetCallback.kt` | 系统回调与添加入口 |

---

## 4. 数据流（Session → Repository → UI）

```
                    ┌──────────────┐
  正常/测试 mode ──►│ DataSession  │◄── epoch 校验（防串模/过期写）
                    │  snapshot SF │
                    └──────┬───────┘
                           │ repository(token)
                           ▼
                    ┌──────────────┐
                    │ SishiRepository│──事务──► Room DAO
                    │ + domain 计划  │──成功──► revision↑、widget 刷新、发布 snapshot
                    └──────┬───────┘
                           │ StateFlow / 映射
           ┌───────────────┼───────────────┐
           ▼               ▼               ▼
     TodayViewModel  ProjectsViewModel  HistoryViewModel …
           ▼               ▼               ▼
        *Screen         *Screen          *Screen
```

要点（实现约束，改写时必须遵守）：

1. **新写入口必须经 Session 校验**，不要直接拿 DAO 写业务表。  
2. **业务写**走 Session 正式写路径：维护元数据、抬 revision、刷新小部件、更新共享 snapshot。  
3. **仅 UI 状态**（典型：项目／历史折叠）走 `writeUi`（或等价路径）：**不**抬 revision、不刷小部件、不把折叠当成业务变更。  
4. ViewModel 优先 **collect 共享 snapshot** 再 `map`／过滤，避免每页各自全表订阅导致重复重算（v0.3.5 起今日／项目等已按此减负）。  
5. 跨页日期、Snackbar：用 `AppShellViewModel`，不要在四个页各造一套「当前日」。  
6. 正常库 `sishi.db` 与测试库 `sishi_test.db` 隔离；切换模式换 Session／Repository 绑定。

实体关系（概念，细节见 `Entities.kt`）：

- **Node**：项目树（parentId、sortIndex、collapsed、completedAt…）  
- **Arrangement**：某日某时段的一条安排（可挂 nodeId；含 record、score、完成时刻、来源快照字段）  
- **Spend**／**NameUse**／**NodeCompletion**／**SlotScorePolicy**／设置与展示用表  

历史、余额、小部件都是**派生视图**，不是第二套业务真相。

---

## 5. 改某功能该看哪（速查）

| 你要改的事 | 先读业务 | 再改代码（常见落点） | 常见测试 |
| --- | --- | --- | --- |
| 逻辑日／夜归属／时段 | 规则文档 §2 | `domain/Dates.kt`、`Slot.kt`；设置读写；`AppShellViewModel`；今日／小部件消费处 | `DatesTest` |
| 今日日期条／列表跟随／月份框 | 规则文档 §2.3 | `TodayScreen.kt`、`TodayViewModel.kt`、`Dates.monthFromStripLeft` | 相关 `Dates*`／今日测试 |
| 安排保存／记录／分数 UI | 规则文档 §3 | `ui/sheet/ArrangementSheet` 或 `ScheduleSheet`；`TodayViewModel`；`Repository` 增改安排 | 数据／规则测试 |
| 完成／取消完成语义 | 规则文档 §5（**勿对称化**） | `domain/Rules.kt` → `SishiRepository` 对应 API → 今日／项目／历史菜单 | `RulesTest`、数据测试 |
| 项目树展示／折叠 | 规则文档 §4 | `ProjectsScreen`／`ProjectsViewModel`；折叠用 UI 写路径 | 项目相关单测 |
| 拖拽落点／灰线／升根 | 规则文档 §4.3 | `ProjectsScreen.kt`（手势与预览）；`ProjectsViewModel.resolveDropTarget`／`quickMove*`；`Repository.reorderNode` | `V039*`／`V0310*` |
| 积分余额／支出 | 规则文档 §6 | `Scoring.kt`、`Rules.validateSpend`；`Points*`；`Repository` 支出 API | `RulesTest` |
| 历史排序／分组／隐藏 | 规则文档 §7 | `HistoryProjection.kt`、`HistoryVisibility.kt`；`History*` | 历史／投影测试 |
| 备份／恢复／测试模式 | 规则文档 §8 | `data/backup/*`、`DataControls`、`DataSession` mode | 备份／数据仪器测试 |
| 小部件 | 规则文档 §9 | `widget/*`、`WidgetSnapshot.kt`；Repository 写后刷新 | `WidgetSnapshotTest` |

**硬约束提醒（产品设计，实现不得擅自改）：**  
「完成整树／取消只还原当前」——见规则文档 §5；性能优化（如 v0.3.5）也不许借机改成对称。

---

## 6. UI 交互落点（项目拖拽为例）

便于对照最近版本：

1. **手势分区**：行左侧 `combinedClickable`（点击／长按菜单）；右侧抓手 `detectDragGesturesAfterLongPress`（只拖拽）。  
2. **拖拽视觉**：被拖行 `alpha` 半透明且 **不** `translationY` 跟手；列表上方叠加跟手灰线；`resolveDropTarget(dragY, others)` 驱动 BEFORE／AFTER 插入条、INTO 高亮、Root 底条。  
3. **提交**：松手同一套 `resolveDropTarget` → `quickMove`／`quickMoveToRoot` → `repository.reorderNode`。

今日日期条／月份框：列表与 strip 的滚动状态在 `TodayScreen`／`TodayViewModel`；月份文案用左缘可见日的 `YearMonth`。

---

## 7. 持久化与兼容（实现侧摘要）

- Schema 版本与迁移：`data/db/SishiDatabase.kt`（撰写时 schema 5；保留既有 Migration）。  
- 失败迁移应保留原库文件并报错，禁止「清空当升级」。  
- 备份协议与模式隔离：见 `data/backup/*` 与开发指南「配置与数据兼容」。  
- 无 DB 外键：树与安排一致性由 `Rules` + Repository 维护（移动防环、删除保留有历史价值的安排等）。

---

## 8. 验证命令（Windows）

在仓库根 `E:\sisi\`：

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

改规则优先补／改 `app/src/test/java/app/sishi/domain/` 或对应 `ui/...` 单测；不要只改 UI 就宣称语义已变。

---

## 9. 维护约定

- 新增包或搬迁入口：更新本文 §3／§5。  
- 行为变更：先更新《功能与业务规则》，再改代码与测试，再写 `v0.x.y-开发日志`，最后改 `docs/README.md` 索引。  
- 本文保持「可扫读」：表格 + 路径；细节陷阱放开发指南，需求故事放 v0.3 文档。
'''

path = Path(r"E:\sisi\docs\系统架构与设计.md")
path.write_text(doc.lstrip("\n"), encoding="utf-8")
print("wrote", path.name, path.stat().st_size)

# Update README
idx = Path(r"E:\sisi\docs\README.md")
t = idx.read_text(encoding="utf-8")

# Reading order: insert as 3, bump 开发指南 to 4, version list to 5
old = """2. [功能与业务规则](功能与业务规则.md)：当前产品功能与业务判定（今日／项目／积分／历史、完成与取消、拖拽落点等）；**不写**架构与实现。
3. [开发指南](开发指南.md)：定位源码职责，理解数据、生命周期和兼容边界，再开始修改。
4. 按任务阅读以下版本资料；研究行为演进时按 v0.2.40 → v0.2.41 → v0.2.42 顺序阅读，并回到源码确认当前行为。"""

new = """2. [功能与业务规则](功能与业务规则.md)：当前产品功能与业务判定（今日／项目／积分／历史、完成与取消、拖拽落点等）；**不写**架构与实现。
3. [系统架构与设计](系统架构与设计.md)：给 AI／开发的分层、路径、数据流与「改某功能看哪」；与规则文档分工明确。
4. [开发指南](开发指南.md)：定位源码职责，理解数据、生命周期和兼容边界，再开始修改。
5. 按任务阅读以下版本资料；研究行为演进时按 v0.2.40 → v0.2.41 → v0.2.42 顺序阅读，并回到源码确认当前行为。"""

if "系统架构与设计.md" not in t:
    if old not in t:
        raise SystemExit("README reading-order block not found")
    t = t.replace(old, new, 1)
else:
    print("reading order already has arch doc")

row = "| [系统架构与设计](系统架构与设计.md) | 分层、关键路径、Session／Repository／UI 数据流、改功能入口；面向 AI | 与规则文档配对；实现指路，非需求正文 |\n"
if "| [系统架构与设计]" not in t:
    # Prefer after 功能与业务规则 row
    key = "| [功能与业务规则]"
    i = t.find(key)
    if i < 0:
        raise SystemExit("business rules table row missing")
    # insert after that full line
    nl = t.find("\n", i)
    t = t[: nl + 1] + row + t[nl + 1 :]

idx.write_text(t, encoding="utf-8")
print("README updated")
# show head
print(t[:1100])
