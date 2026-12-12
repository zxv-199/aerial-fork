<div align="center">

<img src="docs/brand/icon.png" width="96" alt="fastTv icon">

# fastTv

**A clean home screen for your TV.**

An Android TV launcher in the spirit of Apple TV: no ads, no recommendation feed, just your apps, your wallpaper and an aerial screensaver.<br>
Runs on Mi, TCL, Skyworth, Hisense and Sony TVs, and on boxes and projectors too. Boots straight in, and survives being killed in standby.

This repository is a personal fork of the open-source project [Aerial](https://github.com/pengchujin/aerial-tv). Look, settings and release rhythm are tuned for my own use.

[中文](README.md) · **English**

<a href="https://github.com/zxv-199/aerial-fork/releases/latest"><img alt="Download APK" src="https://img.shields.io/badge/download%20APK-34a853?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="#install"><img alt="Install" src="https://img.shields.io/badge/install-d97757?style=for-the-badge&logo=gnubash&logoColor=white"></a>
<a href="https://github.com/zxv-199/aerial-fork"><img alt="Source" src="https://img.shields.io/badge/source-1f6feb?style=for-the-badge&logo=github&logoColor=white"></a>

<a href="https://github.com/zxv-199/aerial-fork/releases/latest"><img alt="Version" src="https://img.shields.io/github/v/release/zxv-199/aerial-fork?style=flat-square&label=version&color=2997ff"></a>
<a href="LICENSE"><img alt="License MIT" src="https://img.shields.io/badge/LICENSE-MIT-555555?style=flat-square"></a>
<img alt="Android TV 5.0+" src="https://img.shields.io/badge/Android%20TV-5.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white">

![fastTv home](site/img/home.jpg)

</div>

## Features

<p align="center">
  <img src="site/img/focus.jpg" width="49%" alt="The plate behind the top row">
  <img src="site/img/grid.jpg" width="49%" alt="The app grid below">
</p>

- **Home**: your favourite apps on a plate at the bottom, everything else below. System apps that are hidden from the stock launcher show up too.
- **Organise**: long-press OK (or the menu key) to move, group into folders, hide, uninstall or set "open on boot". HDMI tiles can carry an Apple TV, PlayStation, Switch, Xbox or PC icon.
- **Phone remote**: scan the QR code and get the same grid on your phone — drag to sort, tap to rename, change icon, group or hide.
- **Control Center**: press up from the top row. Inputs, network, settings, volume, brightness and personalisation.
- **Screensaver**: aerial films, photos, a clock, or your own videos pushed from the phone.
- **Wallpaper**: Bing daily picks, built-in wallpapers, photos and videos from the phone, or aerial footage playing behind the tiles while you sit on home.
- **Personalisation**: A single centred shelf with 3 to 7 apps per row. Choose the outline, material, labels, focus style and key sounds. Resize icons and the shelf independently in Control Center.

## What 0.16 added

<p align="center">
  <img src="site/img/control-center.jpg" width="49%" alt="Control Center">
  <img src="site/img/columns.jpg" width="49%" alt="Personalisation: apps per row">
</p>

- **Panel style** (Appearance, right under panel opacity): dark glass or warm white. Warm white swaps the whole surface of Control Center, Personalize and the status bar, and turns labels, icons, progress tracks and accents to dark tones; opacity stays separate.
- **Plate border** (Home, above plate finish): none, ice double line, aurora gradient, liquid metal, champagne, orbit points. Borders only — the plate material is unchanged.
- **App icon style** (Home, above app labels): native, rounded, glass, neon, porcelain, carbon. Applies to every app, changing only the corner radius and an overlay; the artwork stays.

All borders and glows are static vector drawing with no looping animation, so weak boxes keep up. Every new option defaults to the previous behaviour.

## Install

No root, no system apps touched, reversible at any time. The PC and the TV must be on the same network.

### 1. Turn on ADB on the TV

| TV | How |
|---|---|
| **Mi / Redmi** | Settings → About → tap the model repeatedly to unlock developer mode, then Settings → Account & security, enable "ADB debugging" and "Install unknown apps" |
| **TCL / FFALCON** | Settings → About → device info, press up/down/left/right quickly, then enable ADB under "More" |
| **Hisense / Vidda** | Sound settings → disable Dolby Atmos; in Pro sound → balance, alternate OK and Menu to enter the factory menu, flip To Fac from U to M and reboot; then in Settings → All settings press Menu to reach native settings and enable USB/wireless debugging. Be careful in the factory menu |
| **Skyworth / Coocaa** | Settings → About → tap the build number to unlock developer mode, enable USB debugging |
| **Sony / stock Android TV** | Settings → Device preferences → About → tap build 7 times, then enable USB debugging |

The TV's IP is under Settings → Network → connected network. Accept "always allow" the first time.

### 2. Install

Grab [aerial-standard.apk](https://github.com/zxv-199/aerial-fork/releases/latest/download/aerial-standard.apk), or pick a version from [Releases](https://github.com/zxv-199/aerial-fork/releases).

```bash
adb connect 192.168.1.20:5555
adb install -r aerial-standard.apk
adb shell pm grant app.fasttv.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell cmd notification allow_listener app.orchard.tv/app.orchard.tv.guard.RevivalListener
adb shell appops set app.fasttv.launcher SYSTEM_ALERT_WINDOW allow
adb shell am start -n app.fasttv.launcher/.MainActivity
adb shell cmd package compile -m speed -f app.orchard.tv
```

The last line speeds fastTv up on the TV; run it about 5 seconds after the UI appears, and expect it to take a while.

**USB stick**: copy the APK, open it with the TV's file manager.

Then press Home: on stock Android TV pick fastTv and "Always". On most Chinese TVs you land back on the stock launcher, so open fastTv from the app drawer — it will prompt to become the home app and point you to the accessibility and notification-access toggles.

**Updates**: when a new version is out, Control Center shows "new version"; tap through and confirm in the TV's own installer — settings survive.

### Restore

TV Settings → Apps → fastTv → clear default, then pick your old launcher on Home; or `adb uninstall app.orchard.tv`.

## How it keeps the home screen

Most Chinese TVs only trust their own launcher and kill third-party apps in standby. fastTv uses an accessibility service to switch back whenever the stock launcher appears (it only reads which window is in front, never screen content), and a notification listener to be revived after being killed (it never reads notifications). Stock Android TV needs none of this — just set it as the default home app.

More devices and notes live in [docs/devices/](docs/devices/).

## Build

JDK 17 and Android SDK 36.

```bash
./gradlew assembleStandardRelease
```

Architecture in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), per-device notes in [docs/devices/](docs/devices/).

## Versions

| Version | What |
|---|---|
| 0.16 | Panel style (dark glass / warm white), six plate borders, six app icon styles |
| 0.15 | Focus reduced to six light-bar styles, separate focus colour, status pill follows panel opacity |
| 0.14 | Personalize page rebuilt, accent themes, three panel opacity levels, full status bar mode |

Full history on [Releases](https://github.com/zxv-199/aerial-fork/releases).

## License

[MIT](LICENSE). The Inter font is under the [SIL Open Font License](FONT-LICENSE-OFL.txt). Tile artwork belongs to its authors: the le5inioo set (MIT), tvOS icons of the apps themselves, and Dangbei launcher. City data comes from [GeoNames](https://www.geonames.org) (CC BY 4.0) and weather from [Open-Meteo](https://open-meteo.com).

Upstream is [pengchujin/aerial-tv](https://github.com/pengchujin/aerial-tv) (MIT); this fork rebuilds the branding and the look on top of it. fastTv is not affiliated with Apple, Mi, TCL or Hisense. Aerial footage is Apple's, streamed from Apple's servers; daily images come from Bing.
