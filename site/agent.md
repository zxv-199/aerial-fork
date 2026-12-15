# FastTV 安装说明（给 AI Agent）

为 Android 5.0 及以上设备安装或升级 [FastTV 标准版](https://github.com/zxv-199/aerial-fork)。使用用户指定的电视地址。

## 规则

1. **亲自在用户电脑上运行命令**，不要只把步骤列给用户。如果你不能执行命令（比如你是手机版或网页版聊天），直接告诉用户：请换成能执行命令的电脑版 Agent（WorkBuddy、豆包电脑版或豆包工作版、千问电脑版、Trae、Claude Code、Codex 等），并在第一次运行命令时允许它执行命令、访问网络。豆包手机版、网页版只会把步骤告诉用户，不会执行。
2. **不要假装成功。** 每一步都看命令的真实输出；最后必须完成「验收」，把原始输出原样贴给用户，包括 `resolve-activity` 解析到的桌面和 `enabled_accessibility_services` 的内容。没有看到这些输出，就不能说装好了。
3. 保留系统桌面、其他应用和用户数据。不要停用或卸载系统应用、删除电视文件或恢复出厂设置。
4. 只安装本仓库 [Releases](https://github.com/zxv-199/aerial-fork/releases) 的 FastTV 标准版（包名 `app.fasttv.launcher`）。不要安装其他应用。
5. 重启电视（`adb reboot`）前先征得用户同意。
6. 需要用户在电视上操作时（允许调试、同意安装），明确告诉用户按遥控器的哪个键。
7. 失败时把命令和输出原样给用户看，再对照下面的「常见情况」处理。

## 第 1 步：准备 adb

先运行 `adb version`。有输出就跳到第 2 步。

没有 adb 时，下载 Google 的 platform-tools（`dl.google.com` 在国内可以访问），解压后用里面的 adb：

- **Windows**（PowerShell）：
  ```powershell
  cd $env:USERPROFILE
  curl.exe -fL -o platform-tools.zip https://dl.google.com/android/repository/platform-tools-latest-windows.zip
  Expand-Archive -Force platform-tools.zip .
  $env:Path = "$env:USERPROFILE\platform-tools;$env:Path"
  adb version
  ```
- **macOS**：`brew install android-platform-tools`。
- **Linux**：用系统的包管理器装 `adb` 或 `android-tools`。

## 第 2 步：连接电视

电脑和电视要在同一个网络。用户给你的电视 IP 记为 `<IP>`。

```
adb connect <IP>:5555
adb devices
```

`adb devices` 里这台电视后面是 `device` 才算连上。

- **`unauthorized`**：电视上弹出了「允许 USB 调试吗？」，请用户选「允许」并勾选「始终允许」，再运行一次 `adb devices`。Android 4.0–4.2.1 没有这个弹窗，不用等。
- **`failed to connect` / `Connection refused` / 超时**：电视的 ADB 调试没打开，或 IP 不对。让用户按下表打开，再试：
- **无线调试**：在电视上打开「使用配对码配对设备」，执行 `adb pair IP:配对端口`，按提示输入配对码。然后用无线调试主页显示的地址执行 `adb connect IP:连接端口`。两个端口可能不同。

| 电视 | 怎么打开 ADB |
|---|---|
| 小米 / Redmi | 设置 → 关于 → **产品型号**，连续按确认键，直到提示进入开发者模式。再到 设置 → 账号与安全，打开 **ADB 调试** 和 **安装未知来源的应用** |
| TCL / 雷鸟 | 设置 → 关于 → **本机信息**，依次按遥控器 **上、下、左、右**（间隔不超过 1 秒），底部出现「更多」，在里面打开 **ADB** |
| OPPO 电视（含 S1） | 设置 → 系统 → 关于本机 → **设备型号**，依次按 **上、上、右、右**，再按确认；然后到 设置 → 系统 → **开发者选项**，打开 **USB 调试**（有的机型叫 ADB 调试）。用户反馈；ColorOS TV 在 OPPO K9 上验证过 |
| 海尔 / 模卡（MOOKA） | 按**电视机身**上的信号源键，弹出信号源菜单后，用遥控器依次按 **左、左、上、右**，进入「海尔工厂菜单」，把 **ADB 调试开关** 设为开（有的机型在第二页 Other Option → adb debug）。只改这一项，别动其他选项，尤其不要选「工厂复位」。（ZNDS 用户反馈，模卡 U65H3 等，未验证） |
| 原生 Android TV / Google TV、索尼等 | 设置 → 设备偏好设置 → 关于 → 连续按 **内部版本号**（Build，不是「Android 版本」，按错了会出彩蛋，按返回键退出即可）7 次，再到开发者选项打开 **USB 调试**（也可能叫「网络调试」） |

电视的 IP 一般在 设置 → 网络 → 已连接的网络 里（OPPO S1 在这一页最下面）。

**打不开 ADB 的机型**：老乐视、荣耀智慧屏、老康佳（看不到版本号）等，目前没有办法，直接告诉用户不支持，不要反复尝试。

没有电脑时，可用 U 盘将标准版 APK 拷到电视，通过系统文件管理器安装。

## 第 2½ 步：看系统版本（必须）

```
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.version.release
```

SDK 低于 21 时请停止。若连接了多台设备，在后续命令的 `adb` 后加 `-s IP:端口`，只操作目标电视。

## 第 3 步：安装或升级

从 [GitHub Releases 下载 fastTv-standard.apk](https://github.com/zxv-199/aerial-fork/releases/latest/download/fastTv-standard.apk)。确认文件来源和版本，在下载目录运行：

```sh
adb install -r fastTv-standard.apk
adb shell am start -n app.fasttv.launcher/app.orchard.tv.MainActivity
```

签名冲突或版本回退时停止，保留原应用与数据。升级时保留原设置。首次安装按主页键，选 FastTV 和「始终」。直接回到原桌面时，请在 FastTV 的「设为主屏幕」页按提示设置桌面守护。需要额外权限时，先说明影响，按 [安装说明](https://github.com/zxv-199/aerial-fork#安装) 操作。不要覆盖其他无障碍服务。

## 验收（必须做）

逐条运行，把**原始输出**贴给用户：

```
adb shell "dumpsys package app.fasttv.launcher | grep versionName"
adb shell "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME -c android.intent.category.DEFAULT"
adb shell settings get secure enabled_accessibility_services
adb shell "dumpsys accessibility | grep -c -E '(fastTv|FastTV|app.fasttv.launcher/app.orchard.tv.guard.HomeGuardService)'"
adb shell input keyevent KEYCODE_HOME
adb shell "sleep 8; dumpsys window | grep mCurrentFocus"
```

- 第 1 条有 `versionName`：已安装。
- 第 2 条是系统给出的默认桌面。小米仍然是 PatchWall（`com.mitv.tvhome`）、TCL 仍然是自己的桌面时正常，守护接管；是 `app.fasttv.launcher` 更好。
- 第 3 条有 `app.fasttv.launcher/app.orchard.tv.guard.HomeGuardService`：守护已打开（原生 Android TV 已是默认桌面时可能没有，看第 6 条即可）。
- 第 4 条只用于辅助定位，请在电视的无障碍设置里确认桌面守护状态。
- **第 6 条包含 `app.fasttv.launcher`：按主页键进入 FastTV，安装成功。** 这一条不满足，就不能告诉用户装好了。有的固件按主页键后自家桌面要停几秒，守护才把 FastTV 拉回来（OPPO ColorOS TV 约 5 秒，#664）：第 6 条是原桌面时，再运行一次 `adb shell "sleep 5; dumpsys window | grep mCurrentFocus"`，两次都不是 `app.fasttv.launcher` 才算失败。
- 第 2、3、6 条的原始输出必须贴给用户，不要只说「成功」。第 2 条报错（老系统没有 `cmd`）时，改用 `adb shell pm resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME -c android.intent.category.DEFAULT`。Android 6 上这两条都可能没有（`cmd: not found`、`pm` 报 `unknown command`，#1127 #1145），那就跳过第 2 条，以第 3、4 条和第 6 条为准；有的老固件上 `input keyevent KEYCODE_HOME` 不经过守护，第 6 条看着失败时请用户用实体遥控器按一次主页键再看。

## 还原

在电视上关闭 FastTV 的桌面守护和通知使用权，清除 FastTV 的默认设置，按主页键选择原桌面。核对其他无障碍服务是否保留。不要清除 FastTV 数据或卸载应用。

## 常见情况

- 设备未授权时在电视上确认调试请求。设备离线时重新核对地址和端口。
- 如果固件拒绝安装桌面应用，记录安装错误。请勿改装其他版本或停用原桌面。
- 如果主页键、待机、开机或信号源异常，参阅 [机型适配](adapt.md)。报告前核对内容，经用户确认后发到 [FastTV Issues](https://github.com/zxv-199/aerial-fork/issues)。
