# 四时（sishi）

四时是一个 Android 本地日程与项目管理应用：按早、午、晚、夜安排任务，组织项目树、记录进度，查看历史和积分收支，并通过桌面小部件浏览今日及次日安排。新安装从空库开始，没有种子数据。

## 当前状态

- 当前工程只有一个 `app` 模块，使用 Kotlin、Jetpack Compose、Room 和 Glance；未发现 Web 应用或服务端源码。
- [应用构建配置](app/build.gradle.kts)中的 `versionName` 为 `0.3.10`、`versionCode` 为 `55`，尚未发布。
- v0.3.10：拖拽原项留位半透明；跟手灰线；列表实时预览落点。详见 [开发日志](docs/v0.3/v0.3.10-开发日志.md)。
- v0.3.9：抓手长按不弹菜单；拖到列表末尾空白升为顶层。详见 [开发日志](docs/v0.3/v0.3.9-开发日志.md)。
- v0.3.8：月份框年月直接取日期条左侧可见日。详见 [开发日志](docs/v0.3/v0.3.8-开发日志.md)。
- v0.3.7：日期条向右滑月份切换、任务列表解锁日期、条↔列表动画跟随。详见 [开发日志](docs/v0.3/v0.3.7-开发日志.md)。
- v0.3.6：历史按项目同日时段倒序；今日日期条可跨月，月份按 1 号滞后切换。详见 [开发日志](docs/v0.3/v0.3.6-开发日志.md)。
- v0.3.5：性能与隐形问题（共享快照、折叠少刷全局、拖拽 rowY、列表预分组/虚拟化等）；不改完成/取消产品语义。详见 [开发日志](docs/v0.3/v0.3.5-开发日志.md)。
- v0.3.3 已实现来源快照与删除后历史保留、今日 +1～+5 正分选项及旧 6 分兼容、项目继续添加／标记完成的提示和事务撤销。112 项 JVM、29 项模拟器测试及调试 APK 构建通过；lint 剩余 1 项既有错误，完整实施与验收边界见 [v0.3.3 文档](docs/v0.3/v0.3.3-需求描述.md)。
- v0.3.1 已实现历史隐藏与回收站、项目树融合、TXT 导出、折叠记忆、独立节点操作、记录评分及首次评分锁定的单时段最高分规则。正常新安装仍为空库，测试样例只通过开发者选项主动注入。
- v0.3.2 已实现历史新排版、按日期年／月／日折叠与时间分组导出，历史导出升级为可选字段的 Markdown 表格；按日期折叠仅保留当前会话内存状态。编译、100 项 JVM 单元测试及 Debug APK 构建通过；设备验证结果见验收文档；lint 存在 3 个既有错误，完整人工验收范围见 [v0.3.2 需求、实施与验收](docs/v0.3/v0.3.2-需求描述.md)。
- 本机已配置 [VS Code Android 模拟器任务](docs/VSCode-Android.md)，可按 `Ctrl+Shift+B` 构建并运行。

## 环境与构建

从项目根目录打开 Android Studio，或使用自带 Gradle Wrapper。准备 JDK 17、Android SDK Platform 36，以及用于运行的 Android 8.0 / API 26 或更高版本设备或模拟器。Android Studio 具体版本及整套工具链在新环境上的兼容性待核实。

工具版本由 [版本目录](gradle/libs.versions.toml)和 [Wrapper 配置](gradle/wrapper/gradle-wrapper.properties)锁定：当前为 AGP 8.13.0、Kotlin 2.2.0、Gradle 9.1.0；Java/Kotlin 编译目标为 17，`compileSdk` / `targetSdk` 为 36。优先沿用工程配置，不单独替换其中一项来解决同步问题。

将本机 SDK 路径配置到根目录 `local.properties` 的 `sdk.dir`（可由 Android Studio 生成）；当前文件是本机绝对路径，不能直接复用到其他电脑。命令行需能找到 JDK，例如配置 `JAVA_HOME`。首次构建需能下载 Wrapper 和 Google Maven / Maven Central 等配置仓库中的依赖。

Windows PowerShell，在项目根目录执行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

第一条构建调试 APK，默认输出为 `app/build/outputs/apk/debug/app-debug.apk`；第二条在已连接、允许调试的设备或已启动模拟器上安装。安装后从启动器打开“四时”，桌面小部件需在系统桌面的小部件选择器中手动添加。也可在 Android Studio 选择 `app` 和目标设备后运行。

macOS / Linux 使用对应的 `./gradlew` 入口，例如：

```sh
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

若脚本没有执行权限，可用 `sh ./gradlew` 运行相同任务。本次已构建 Debug APK 并安装到 Android 模拟器验证。工程未配置 release 签名，不将 release 构建描述为可直接发布的安装包。

当前 Room schema 为 5，已提供 v2→v3→v4→v5 保留数据迁移，无破坏性回退；未知旧版本升级会保留原文件并提示错误。自动迁移测试已在模拟器通过，真实用户旧库升级仍需人工验收。数据兼容和备份边界见[开发指南](docs/开发指南.md)。

## 开发与文档入口

- [文档索引](docs/README.md)：现有资料、阅读顺序和维护约定。
- [开发指南](docs/开发指南.md)：模块导航、数据所有权、架构约束、验证入口与已知陷阱。
- [单元测试源码](app/src/test/java/app/sishi/domain)：领域规则、日期和小部件快照测试。

快速验证入口（Windows PowerShell）：

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
```

编译和领域单测不等于 UI、小部件或数据库升级验收；具体覆盖边界见开发指南。
