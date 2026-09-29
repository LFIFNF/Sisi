# VS Code Android 模拟器

在 VS Code 中打开 `E:\sisi` 文件夹，通过菜单 **终端 → 运行任务** 选择：

- `Android: Start emulator`：启动 Android 36.1 模拟器并等待系统就绪。
- `Android: Build and run app`：自动启动模拟器、构建 Debug APK、安装并打开“四时”。也可按 `Ctrl+Shift+B`。
- `Android: List devices`：查看 ADB 设备。
- `Android: Stop emulator`：关闭项目模拟器。

模拟器显示为独立窗口。上述任务提供构建和运行功能，不提供 Kotlin 断点调试。

本机使用已有 Android SDK 和 `android-36.1/google_apis_playstore/x86_64` 镜像，虚拟设备名为 `Sishi_API_36_1`，设备序列号为 `emulator-5580`。脚本只向该设备安装应用。

虚拟设备数据及启动日志保存在项目的 `.android-local/` 目录，已加入 `.gitignore`。首次启动可能需要数分钟。日常启动保留应用数据；请勿在模拟器运行时删除该目录。

SDK 路径从 `local.properties` 读取。换电脑时需同时更新 `.vscode/settings.json` 中供新终端使用的 SDK 路径。修改设置后新建终端，可运行 `adb devices` 或 `emulator -list-avds`。

也可在项目根目录使用 PowerShell：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/android-dev.ps1 -Action Run
```

若启动超时，检查 `.android-local/emulator.log` 和 `emulator-error.log`。本机已检测到可用的 WHPX 硬件加速。

参考：[VS Code Tasks](https://code.visualstudio.com/docs/debugtest/tasks)、[Android 模拟器命令行](https://developer.android.com/studio/run/emulator-commandline)。
