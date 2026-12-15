# Installing FastTV (for AI agents)

Install or update [FastTV Standard](https://github.com/zxv-199/aerial-fork) on Android 5.0 or later, using the TV address supplied by its owner.

## Rules

1. **Run the commands yourself on the user's computer.** Don't just list steps for the user. If you can't run commands (for example, you are a phone or web chat, including Doubao on a phone), say so and ask the user to switch to a desktop agent that can (Doubao for desktop or Doubao Work, WorkBuddy, Qwen for desktop, Claude Code, Codex, Cursor, Trae and similar), and to allow it to run commands and use the network the first time it asks.
2. **Don't claim success you haven't seen.** Read the real output of every command, and finish with "Check" below, pasting the raw output to the user, including the home screen `resolve-activity` finds and what `enabled_accessibility_services` contains. Without those outputs, don't say it is installed.
3. Preserve the stock launcher, other apps and user data. Never disable or uninstall system apps, delete TV files or reset the device.
4. Install only FastTV Standard (`app.fasttv.launcher`) from [this repository’s releases](https://github.com/zxv-199/aerial-fork/releases). Do not install any other apps.
5. Ask the user before rebooting the TV (`adb reboot`).
6. When the user has to do something on the TV (allow debugging, accept an install), tell them exactly which remote buttons to press.
7. If something fails, show the user the command and its exact output, then check "Common cases" below.

## Step 1: Get adb

Run `adb version`. If it prints a version, go to step 2.

Otherwise download Google's platform-tools and use the adb inside:

- **Windows** (PowerShell):
  ```powershell
  cd $env:USERPROFILE
  curl.exe -fL -o platform-tools.zip https://dl.google.com/android/repository/platform-tools-latest-windows.zip
  Expand-Archive -Force platform-tools.zip .
  $env:Path = "$env:USERPROFILE\platform-tools;$env:Path"
  adb version
  ```
- **macOS**: `brew install android-platform-tools`.
- **Linux**: install `adb` or `android-tools` from the package manager.

## Step 2: Connect to the TV

The computer and the TV must be on the same network. The TV's IP address from the user is `<IP>` below.

```
adb connect <IP>:5555
adb devices
```

The TV is connected once `adb devices` lists it as `device`.

- **`unauthorized`**: the TV is asking "Allow USB debugging?". Ask the user to choose Allow and check Always allow, then run `adb devices` again. Android 4.0-4.2.1 has no such prompt; don't wait for it.
- **`failed to connect`, `Connection refused` or a timeout**: ADB debugging is off on the TV, or the IP is wrong. Ask the user to turn it on as below, then try again. Menus on Chinese firmware are in Chinese, so their names are in brackets.
- **Wireless debugging**: select Pair device with pairing code, run `adb pair IP:PAIR_PORT` and enter the code when asked. Then use `adb connect IP:CONNECT_PORT` with the address on the main debugging screen. The ports may differ.

| TV | How to turn on ADB |
|---|---|
| Xiaomi / Redmi | Settings (设置) → About (关于) → press OK on **Model** (产品型号) until it says developer mode is on. Then Settings → Account & Security (账号与安全): turn on **ADB debugging** (ADB 调试) and **Install unknown apps** (安装未知来源的应用) |
| TCL / FFALCON | Settings (设置) → About (关于) → **Device info** (本机信息), then press **Up, Down, Left, Right**, less than a second apart. A **More** (更多) group appears at the bottom; turn on **ADB** there |
| OPPO TVs (S1 included) | Settings (设置) → System (系统) → About (关于本机) → **Model** (设备型号), press **Up, Up, Right, Right**, then OK. Then Settings → System → **Developer options** (开发者选项) and turn on **USB debugging** (USB 调试, sometimes called ADB debugging). From user reports; verified on the ColorOS TV in OPPO K9 |
| Haier / MOOKA | Press the **Input/Source button on the TV itself**; while the source menu is open, press **Left, Left, Up, Right** on the remote. In the factory menu (海尔工厂菜单) set **ADB 调试开关** (ADB debugging) to on (some models: second page, Other Option → adb debug). Change nothing else, and never pick 工厂复位 (factory reset). (User reports, e.g. MOOKA U65H3; not verified) |
| Android TV / Google TV, Sony and others | Settings → Device Preferences → About → press **Build** 7 times (not Android version, which shows an Easter egg; press Back to leave it), then turn on **USB debugging** in Developer options (sometimes called Network debugging) |

The TV's IP address is usually under Settings → Network → the connected network (at the bottom of that page on OPPO S1).

**TVs that cannot open ADB**: old LeTV sets, Honor Vision, old Konka models (no version number to tap) and similar. There is no way yet; tell the user it is not supported and don't keep trying.

Without a computer, copy the standard APK to a USB drive and install it from the system file manager.

## Step 2½: Check the Android version (required)

```
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.version.release
```

Stop if the SDK is below 21. If multiple devices are connected, add `-s IP:PORT` after `adb` in each subsequent command to target the correct TV.

## Step 3: Install or update

[Download fastTv-standard.apk from GitHub Releases](https://github.com/zxv-199/aerial-fork/releases/latest/download/fastTv-standard.apk). Check the source and version, then run these commands from the download folder.

```sh
adb install -r fastTv-standard.apk
adb shell am start -n app.fasttv.launcher/app.orchard.tv.MainActivity
```

If signatures differ or Android refuses a downgrade, stop and keep the original installation and data. Keep existing settings on update. On first install press Home and choose FastTV and Always. If the original launcher opens, follow the Home Guard steps in FastTV. Explain any extra permissions before using the [setup instructions](https://github.com/zxv-199/aerial-fork/blob/main/README.en.md#install). Preserve other accessibility services.

## Check (required)

Run each of these and paste the **raw output** to the user:

```
adb shell "dumpsys package app.fasttv.launcher | grep versionName"
adb shell "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME -c android.intent.category.DEFAULT"
adb shell settings get secure enabled_accessibility_services
adb shell "dumpsys accessibility | grep -c -E '(fastTv|FastTV|app.fasttv.launcher/app.orchard.tv.guard.HomeGuardService)'"
adb shell input keyevent KEYCODE_HOME
adb shell "sleep 8; dumpsys window | grep mCurrentFocus"
```

- Line 1 shows a `versionName`: installed.
- Line 2 is the home screen the system resolves to. It is fine for Xiaomi to still name PatchWall (`com.mitv.tvhome`) or TCL its own launcher; Home Guard takes over. `app.fasttv.launcher` is better still.
- Line 3 includes `app.fasttv.launcher/app.orchard.tv.guard.HomeGuardService`: Home Guard is on. (On stock Android TV, where FastTV is already the default home screen, it may not be; line 6 decides.)
- Line 4 is a hint. Check Home Guard in the TV accessibility settings.
- **Line 6 includes `app.fasttv.launcher`: Home leads to FastTV and the install worked.** Don't tell the user it's installed until it does. On some firmwares the stock launcher stays a few seconds after Home before Home Guard brings FastTV back (about 5 s on OPPO ColorOS TV, #664): if line 6 shows the stock launcher, run `adb shell "sleep 5; dumpsys window | grep mCurrentFocus"` once more, and only call it a failure when neither shows `app.fasttv.launcher`.
- Paste the raw output of lines 2, 3 and 6 to the user, not just "success". If line 2 errors on an old system without `cmd`, run `adb shell pm resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME -c android.intent.category.DEFAULT` instead. On Android 6 neither may exist (`cmd: not found`, `pm` says `unknown command`; issues #1127 #1145): then skip line 2 and go by lines 3, 4 and 6. On some old firmwares `input keyevent KEYCODE_HOME` does not pass the guard; if line 6 looks wrong, ask the user to press Home once on the real remote and look again.

## Undo

Turn off FastTV Home Guard and its notification access in TV settings, clear FastTV’s Home defaults, then press Home and select the original launcher. Verify the other accessibility services are intact. Keep FastTV installed and preserve its data.

## Common cases

- Approve the debugging request on the TV if unauthorized. If offline, check the address and port again.
- If the firmware rejects Home apps, record the error. Keep the stock launcher and stop the installation.
- For problems with Home, standby, startup or inputs, see the [device guide](adapt.md). Review the report with the owner before posting to [FastTV Issues](https://github.com/zxv-199/aerial-fork/issues).
