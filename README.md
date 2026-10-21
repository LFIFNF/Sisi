# 四时（sishi）

四时是一个 Android 本地日程与项目管理应用：按早、午、晚、夜安排任务，组织项目树、记录进度，查看历史和积分收支，并通过桌面小部件浏览今日及次日安排。新安装从空库开始，没有种子数据。

## 当前状态

- 当前工程只有一个 `app` 模块，使用 Kotlin、Jetpack Compose、Room 和 Glance；未发现 Web 应用或服务端源码。
- [应用构建配置](app/build.gradle.kts)中的 `versionName` 为 `0.4.6`、`versionCode` 为 `62`，尚未发布。
- **当前：v0.4.6** — 质量审查整改，修复设备测试编译、仓储并发写、删除撤销重复规则、备份校验、写入扫描和 Widget Lint/广播边界。实施与验收状态见 [v0.4.6 技术设计](docs/v0.4/v0.4.6-技术设计.md)；此前 UI 变更见 [v0.4.5 开发日志](docs/v0.4/v0.4.5-开发日志.md)；更早变更见 [文档索引](docs/README.md)。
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

第一条构建调试 APK，默认输出为 `app/build/outputs/apk/debug/app-debug.apk`；第二条在已连接、允许调试的设备或已启动模拟器上安装。安装后从启动器打开“四时”，桌面小部件需在系统桌面的小部件选择器中手动添加。设备端测试也需要连接设备或模拟器；若无设备，测试 APK 可以编译但 instrumentation tests 不会执行。

macOS / Linux 使用对应的 `./gradlew` 入口，例如：

```sh
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

若脚本没有执行权限，可用 `sh ./gradlew` 运行相同任务。工程未配置 release 签名，不将 release 构建描述为可直接发布的安装包。

当前 Room schema 为 8，提供 v2→v3→v4→v5→v6→v7→v8 保留数据迁移，无破坏性回退；未知旧版本升级会保留原文件并提示错误。自动化设备测试需连接设备或模拟器，真实用户旧库升级仍需人工验收。数据兼容和备份边界见[开发指南](docs/开发指南.md)。

## 开发与文档入口

- [文档索引](docs/README.md)：阅读顺序、版本资料表与维护约定。
- [功能与业务规则](docs/功能与业务规则.md)：用户可见行为与业务判定（不含实现）。
- [系统架构与设计](docs/系统架构与设计.md)：分层、路径、数据流、「改某功能看哪」。
- [开发指南](docs/开发指南.md)：数据所有权、生命周期、兼容、验证入口与已知陷阱（重大边界才更新；路径速查见系统架构）。
- [单元测试源码](app/src/test/java/app/sishi/domain)：领域规则、日期和小部件快照测试。

快速验证入口（Windows PowerShell）：

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
```

编译和领域单测不等于 UI、小部件或数据库升级验收；具体覆盖边界见开发指南。
