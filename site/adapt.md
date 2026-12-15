# FastTV 机型适配（给 AI Agent）

如果 FastTV 的主页键、待机唤醒、信号源或亮度调节出现问题，先记录设备和现象，再逐项检查。

还没装好 FastTV 时，先按 https://github.com/zxv-199/aerial-fork/blob/main/site/agent.md 安装，并完成那里的「验收」。

## 规则

1. **亲自在用户电脑上运行命令**，每一步都看真实输出，不要假装成功。不能执行命令的聊天版 Agent，请用户换成电脑版（WorkBuddy、豆包电脑版、千问电脑版、Trae、Claude Code、Codex 等）。
2. **不要卸载、停用任何系统应用**（包括原来的桌面），不要删除电视上的文件，不要恢复出厂设置，不要改下面没有列出的系统设置。
3. 只使用本仓库发布的 FastTV 标准版，不要安装其他应用。
4. 待机或重启测试前先征得用户同意。
5. 每试一个开关，都记下试之前和试之后的结果；没有帮助的开关要改回去。
6. 需要用户看电视或按遥控器时，明确告诉用户看什么、按哪个键。
7. 提交到 GitHub 前，先把要提交的全文给用户看，用户同意后再提交。

## 第 1 步：连接电视

```
adb connect <IP>:5555
adb devices
```

后面是 `device` 才算连上。连不上、显示 `unauthorized` 时，按 https://github.com/zxv-199/aerial-fork/blob/main/site/agent.md 的第 1、2 步处理。

## 第 2 步：收集诊断信息

在电视上打开手机管理，扫码后在手机上选择「反馈问题 → 显示诊断信息」。也可以在电脑上执行以下命令。请记录操作前后的状态，分享前检查并隐去私人信息。

```sh
adb shell dumpsys activity app.fasttv.launcher/app.orchard.tv.MainActivity report
adb shell "dumpsys window | grep mCurrentFocus"
```

## 第 3 步：按失败项处理

所有开关都通过 FastTV 的 ADB 接口设置（只有 ADB shell 能发，电视上的其他 App 发不了）：

```
adb shell am broadcast -a app.fasttv.launcher.CONFIG -n app.fasttv.launcher/app.orchard.tv.guard.ConfigReceiver <参数>
```

下文把它简写为 `CONFIG <参数>`。

### 信号源不对（打开的口不对、列出不存在的口、名字不对）

这类问题可以当场改好，不用等作者发版。FastTV 把每台电视的修正存成一小段 JSON（device profile），以信号源的硬件编号（`.../HW5` 就是 5）为键：

| 字段 | 作用 |
|---|---|
| `"hidden": [8]` | 不显示 HW8（这台电视没有这个口） |
| `"labels": {"6": "HDMI 1"}` | HW6 显示为 HDMI 1 |
| `"xiaomiSources": {"6": 23}` | 小米电视：HW6 用播放器的信号源编号 23 打开（HDMI 一般在 19–32 之间） |
| `"ignoresPictureBacklight": true` | 电视有 `picture_backlight` 设置但不跟着变（亮度条没反应的小米），改用电视自己的亮度条 |
| `"ignoresScreenBrightness": true` | 电视没有 `picture_backlight`，系统的 `screen_brightness` 写得进去但画面不变（海信 VIDAA 等），亮度一行改为打开电视自己的图像设置 |
| `"filterHomeAlways": true` | 固件的主页键会强停前台的 App（每按一次闪一下黑或原桌面，红米投影仪 mt5873 #684）：守护在屏幕亮着时一直拦主页键。代价：按住音量只走一格。只在户主同意这个取舍时加。先 `adb shell "ps -A | grep app.fasttv.launcher"` 确认按主页键那一刻 FastTV 的进程还活着：进程被固件杀了（酷开 7S72_A4 的 SkyLowMem，#1845），这项没用 |
| `"neverFilterKeys": true` | 按一次方向键跳好几格、连系统设置的列表也跳（乐视安卓 6，#115）：守护完全不过滤按键。代价：按主页键先闪一下原桌面，有的电视回 FastTV 要等 5 秒。只在户主同意这个取舍时加 |

步骤：

1. 列出信号源：`CONFIG --ez list_sources true`。输出的 `data=` 后面是 JSON：`id`、`label`、`hw`、`firmwareLabel`（固件自己的名字）、`xiaomiInput`（小米播放器编号），以及 `shown`（主屏幕上是否显示）。
2. 逐个打开：`CONFIG --es open_source '<id>'`，请用户看电视切到了机身上的哪个口（或者没有画面），记下来。然后 `adb shell input keyevent KEYCODE_HOME` 回到 FastTV。
3. 写入修正。JSON 里有引号和空格，要把整条命令放进一对双引号，JSON 用单引号括起来、里面的双引号写成 `\"`（macOS / Linux 的终端，Windows 用 Git Bash），否则电视那边的 shell 会吃掉引号：
   ```
   adb shell "am broadcast -a app.fasttv.launcher.CONFIG -n app.fasttv.launcher/app.orchard.tv.guard.ConfigReceiver --es device_profile '{\"hidden\":[8],\"labels\":{\"6\":\"HDMI 1\"},\"xiaomiSources\":{\"6\":23,\"5\":24}}'"
   ```
   输出里的 `device_profile=...` 是保存下来的内容，要和你写的一致。这段 JSON 会**整段替换**这台电视的修正，所以要在当前值（诊断报告「Device profile」一节）的基础上改。写错了不会保存，输出会说 `not valid JSON`。
4. 重复第 2 步确认每个口都对。小米换编号时，一次只改一个口，从 23 开始往上试。
5. 都对了以后，`adb shell dumpsys activity app.fasttv.launcher/app.orchard.tv.MainActivity report` 末尾的 **Device profile** 一节就是要交给作者的修正（来源显示为 `ThisTv`）。
6. 想撤销：`CONFIG --es device_profile default`，回到 FastTV 内置的修正。

### 主页键和待机唤醒

按主页键，等待桌面稳定，检查当前窗口。确认默认桌面或 FastTV 桌面守护设置。检查开机和唤醒时，记录前台应用与回到桌面所需的时间。请保留系统应用。

### 亮度条没反应

先确认亮度条确实动不了面板：`adb shell settings get global picture_backlight`，拖动亮度条后再读一次。数字变了、画面没变：在 device profile 里加 `"ignoresPictureBacklight": true`。读出来是 `null`（没有这个设置）时，看 `adb shell settings get system screen_brightness`：拖动后数字变了、画面没变，加 `"ignoresScreenBrightness": true`。

## 第 4 步：提交反馈

把电视型号、系统与 FastTV 版本、复现步骤、调整前后的结果及诊断信息整理成报告。列出已撤回的改动，若有设备专用配置，附上最终的 JSON。先给用户核对，经同意后提交到 [FastTV 机型适配](https://github.com/zxv-199/aerial-fork/issues/new?template=device.yml)。
