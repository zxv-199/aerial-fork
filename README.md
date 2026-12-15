<div align="center">

<img src="docs/brand/icon.png" width="96" alt="fastTv 图标">

# fastTv

**给电视的一块干净桌面。**

参照 Apple TV 做的 Android TV 桌面：没有广告，没有推荐流，只有你的 App、壁纸和航拍屏保。<br>
适合小米、TCL、创维、海信、索尼等国产电视，也能装在盒子和投影仪上。开机自动进入，待机也不会被清理。

本仓库是基于开源项目 [Aerial](https://github.com/pengchujin/aerial-tv) 的个人分支，外观、设置与发布节奏按自己的用法持续调整。

**中文** · [English](README.en.md)

<a href="https://github.com/zxv-199/aerial-fork/releases/latest"><img alt="下载 APK" src="https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD%20APK-34a853?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="#安装"><img alt="安装" src="https://img.shields.io/badge/%E5%AE%89%E8%A3%85-d97757?style=for-the-badge&logo=gnubash&logoColor=white"></a>
<a href="https://github.com/zxv-199/aerial-fork"><img alt="源码" src="https://img.shields.io/badge/%E6%BA%90%E7%A0%81-1f6feb?style=for-the-badge&logo=github&logoColor=white"></a>

<a href="https://github.com/zxv-199/aerial-fork/releases/latest"><img alt="版本" src="https://img.shields.io/github/v/release/zxv-199/aerial-fork?style=flat-square&label=%E7%89%88%E6%9C%AC&color=2997ff"></a>
<a href="LICENSE"><img alt="许可证 MIT" src="https://img.shields.io/badge/LICENSE-MIT-555555?style=flat-square"></a>
<img alt="Android TV 5.0+" src="https://img.shields.io/badge/Android%20TV-5.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white">

![fastTv 首页](site/img/home.jpg)

</div>

## 功能

<p align="center">
  <img src="site/img/focus.jpg" width="49%" alt="第一排的底板">
  <img src="site/img/grid.jpg" width="49%" alt="往下滚动后的应用网格">
</p>

- **首页**：常用的一排 App 放在屏幕下方的底板上，往下是全部 App。系统里藏起来的 App 也在。
- **整理**：长按 OK 键（或按菜单键）移动、放进文件夹、隐藏、卸载，或设成「开机时打开」。固定到主屏幕的 HDMI 可以选接的是 Apple TV、PlayStation、Switch、Xbox、电脑等。
- **用手机整理**：扫电视上的二维码，手机上就是和电视一样的图标网格：拖动排序，点一下改名、换图标、放进文件夹或隐藏。
- **控制中心** 在第一排按上键，再按确定打开。选中「图标大小」或「底板大小」后按确定，左右调节，上下切换，再按确定恢复 100%。壁纸和系统设置都在「个性化」中。
- **屏保画廊**支持从电视、U 盘或 HTTPS 直链导入照片和视频，也可以用手机扫码发送链接。打开「个性化 → 屏保画廊」选片、调整换片间隔或预览「晨昏」时钟。
- **壁纸**：必应每日精选、内置壁纸、手机扫上传的照片和视频，或者航拍：停在主屏幕后在磁贴后面播放。
- **个性化**：主屏幕单排显示，每排可选 3 到 7 个 App。底板居中加宽，轮廓、材质、App 名称和焦点样式可自由搭配。控制中心可分别调节图标和底板大小。

## 1.0 使用指南

**切换场景**　在桌面首排按上，再按确认打开控制中心。进入「场景」可选日常、影院、夜间、游戏、沉浸或展示。用左下角选定保存位置，再按「保存到…」即可记录当前搭配。切换时默认保留壁纸和电视亮度，控制中心与个性化的配色始终独立。

**精细调整**　在场景页右上角调节底板反射、透明度、磨砂与渐变色，或切换到焦点光效。左右键逐档微调，底部可撤销。电视可用的亮度功能取决于硬件。

**自定义控制中心**　右下角开关图标可调整快捷位顺序，隐藏不常用的调节行。「最近使用」里可设置长按或双击菜单键、休息提醒和本机历史记录。提醒只会在桌面显示，进程退出后失效。

**手机管理**　在「设置 → 系统设置 → 手机」扫码，用同一局域网内的手机打开。批量换图标时，将文件命名为应用包名或唯一显示名称，确认匹配结果后上传。方向键只在 FastTV 前台且桌面已解锁时生效。请勿分享二维码或网址。

**素材库**　在电视「个性化 → 壁纸 / 屏保画廊 → 添加素材 → 素材库」或手机「壁纸与屏保 → 素材库」中，按照片、视频和收藏浏览。电视通过「添加素材」里的本地文件选择器多选，手机可直接点「批量导入」。文件选择器是否支持多选取决于电视系统。重新导入相同文件会复用已有素材。

选中素材后，可以只从壁纸或屏保移除。「两处可用」会恢复两边的可见性。「删除」会把文件移到「最近删除」，24 小时内可恢复。到期清理前文件仍占用空间。手机端可在「最近删除」中选中素材并确认「彻底删除」，此操作无法撤销。手机选中单张照片后可用「裁剪与位置」缩放、拖动构图，屏保仍使用原图。

**桌面编辑器**　扫码后让电视回到已解锁的 FastTV 主屏幕，在手机「壁纸与屏保」中展开「桌面编辑器」。更换轮廓、材质和焦点时，电视会同步试搭，手机会刷新整屏预览。点「保存」应用，点「取消」或停止调整 60 秒会还原。点「分享搭配」可发送样式参数，浏览器不支持系统分享时会下载 JSON 文件，可从另一台电视的手机管理页导入方案。

**备份与迁移**　在手机「壁纸与屏保 → 桌面备份」选择下载方式。

- 「下载当前桌面备份」保存排序、文件夹、隐藏列表、四套界面风格的设置与方案、场景、自定义图标和素材显示设置。
- 「下载完整迁移包」还会打包电视中保存的照片与视频。压缩包包含个人素材，请妥善保管。迁移包上限为 32 GiB。接收电视需要同时容纳 ZIP 和解包后的文件，建议提前查看可用空间。

在接收电视上打开 FastTV，用手机扫描该电视的管理二维码，选择「从 ZIP 恢复」并确认。恢复会替换桌面配置和自定义图标，自动保留一份恢复前的轻量备份。若接收端已有同一素材编号但文件内容不同，恢复会停止。两类备份都不包含应用本体、PIN、最近删除的文件或使用记录。

## 安装

不用 root，不动系统应用，随时能还原。电脑和电视连同一个网络。

### 1. 打开电视的 ADB 调试

| 电视 | 怎么打开 |
|---|---|
| **小米 / Redmi** | 设置 → 关于 → 连续按「产品型号」进入开发者模式，再到 设置 → 账号与安全，打开「ADB 调试」和「安装未知来源的应用」 |
| **TCL / 雷鸟** | 设置 → 关于 → 本机信息，快速按遥控器「上下左右」，在底部的「更多」里打开 ADB |
| **海信 / Vidda** | 设置 → 声音关闭杜比全景声；专业音响设置 → 声音平衡 里交替按「确认」「菜单」进工厂菜单，把 To Fac 从 U 改成 M 后重启；再到 设置 → 全部设置 连按「菜单」打开原生设置，在开发者选项里开「USB 调试」和「无线调试」。工厂菜单按错有风险，只改一次 |
| **创维 / 酷开** | 设置 → 关于 → 连按版本号进开发者模式，打开「USB 调试」 |
| **索尼 / 原生 Android TV** | 设置 → 设备偏好设置 → 关于 → 连按「内部版本号」7 次，再在开发者选项里打开「USB 调试」 |

电视的 IP 在「设置 → 网络 → 已连接的网络」里。第一次连接时选「始终允许」。

### 2. 安装

下载 [fastTv-standard.apk](https://github.com/zxv-199/aerial-fork/releases/latest/download/fastTv-standard.apk)，或从 [Releases](https://github.com/zxv-199/aerial-fork/releases) 选版本。

```bash
adb connect 192.168.1.20:5555
adb install -r fastTv-standard.apk
adb shell pm grant app.fasttv.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell cmd notification allow_listener app.fasttv.launcher/app.orchard.tv.guard.RevivalListener
adb shell appops set app.fasttv.launcher SYSTEM_ALERT_WINDOW allow
adb shell am start -n app.fasttv.launcher/app.orchard.tv.MainActivity
adb shell cmd package compile -m speed -f app.fasttv.launcher
```

最后一条让 fastTv 在电视上更流畅：等界面出来、过 5 秒再运行，要几十秒。

**U 盘（不用电脑）**：下载 APK 拷进 U 盘，用电视的文件管理器打开安装。

装好后按主页键：系统问「使用哪个应用」时选 fastTv、再选「始终」就设好了（原生 Android TV 一般是这样）。直接回到原桌面、不问（国产电视大多这样）时，从「我的应用」打开 fastTv，它会弹出「设为主屏幕」，按里面的入口去电视设置里打开桌面守护（无障碍）和通知使用权。

**升级**：有新版本时控制中心会出现「有新版本」，点进去选「下载并安装」，在电视自己的安装界面确认，装完设置都保留。电视不让 App 安装应用时，再运行一次安装命令即可；覆盖安装不丢设置。

### 还原

在电视上 设置 → 应用 → fastTv → 清除默认设置，再按主页键选原来的桌面；或者 `adb uninstall app.fasttv.launcher`。

## 它怎么接管桌面

国产电视大多只认自家桌面，待机时还会清理第三方 App。所以 fastTv 用一个无障碍服务，原桌面一出现就切回来（只看哪个窗口在前台，不读屏幕内容）；被清理后再靠通知监听让系统把它拉起来（不读通知）。原生 Android TV 上不需要这些，直接设成默认桌面就行。

更多机型与适配记录见 [docs/devices/](docs/devices/)。

## 开发

需要 JDK 17、Android SDK 36。

```bash
./gradlew assembleStandardRelease
```

代码结构见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)，各机型笔记在 [docs/devices/](docs/devices/)。

## 版本

| 版本 | 内容 |
|---|---|
| [1.0.5](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.5) | 12 款全新底板与配套材质、4 款动态焦点。更换套装保留壁纸，个性化返回键优先回到当前分类 |
| [1.0.4](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.4) | 四种风格独立搭配控制中心、个性化和试搭，分别保存外观与快捷入口，面板适配底板大小 |
| [1.0.3](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.3) | 玻璃控制中心与尺寸调节浮窗，真实轮廓缩略图、底板动效和配套壁纸 |
| [1.0.2](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.2) | 动态天气图标、晨昏时钟、屏保画廊与本地和在线导入，修复删除壁纸后的焦点跳转 |
| [1.0.1](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.1) | 首页翻页与连按优化，优先缓存焦点图标，复用阴影和焦点轮廓 |
| [1.0](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0) | 控制中心显示项、常用应用、休息提醒及菜单键直达场景和试搭 |
| [0.96](https://github.com/zxv-199/aerial-fork/releases/tag/v0.96) | 首排图标预绘、后台缓存回收及显示尺寸兼容 |
| [0.95](https://github.com/zxv-199/aerial-fork/releases/tag/v0.95) | 手机遥控、批量图标、桌面备份与恢复 |
| [0.94](https://github.com/zxv-199/aerial-fork/releases/tag/v0.94) | 六种场景、壁纸取色、材质和焦点精细调整 |
| [0.93](https://github.com/zxv-199/aerial-fork/releases/tag/v0.93) | 文件夹展开动效、连续滚动和环境反射 |
| [0.92](https://github.com/zxv-199/aerial-fork/releases/tag/v0.92) | 更新源比对、安装包校验和升级前快照 |

完整记录见 [Releases](https://github.com/zxv-199/aerial-fork/releases)。

## 许可

[MIT](LICENSE)。Inter 字体使用 [SIL Open Font License](FONT-LICENSE-OFL.txt)。图标库里磁贴图归各自的作者：le5inioo 画的那套（MIT）、各 App 的 tvOS 版图标、当贝桌面。天气用的国内城市表来自 [GeoNames](https://www.geonames.org)（CC BY 4.0），天气数据来自 [Open-Meteo](https://open-meteo.com)。

上游项目是 [pengchujin/aerial-tv](https://github.com/pengchujin/aerial-tv)（MIT），本分支在其基础上重做品牌与外观体系。fastTv 与 Apple、小米、TCL、海信等公司无关。航拍影片版权归 Apple，由 Apple 的服务器直接播放；每日精选图片来自必应。
