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
- **Control Center** opens when you press Up from the top row and then OK. Select Icon size or Dock size and press OK. Use Left and Right to adjust, Up and Down to switch, and OK to reset to 100%. Wallpaper and system settings are in Personalize.
- **Screensavers** lets you import photos and videos from the TV, USB storage or a direct HTTPS link. Scan the QR code to send a link from your phone. Open Personalize → Screensavers to choose media, adjust the slide interval or preview the new clock.
- **Wallpaper**: Bing daily picks, built-in wallpapers, photos and videos from the phone, or aerial footage playing behind the tiles while you sit on home.
- **Personalisation**: A single centred shelf with 3 to 7 apps per row. Choose the outline, material, labels, focus style and key sounds. Resize icons and the shelf independently in Control Center.

## Using FastTV 1.0

**Scenes** — Press Up from the first row, then OK. In Scenes, choose one of six presets or use the lower left selector to pick a slot and save your setup. Wallpaper and brightness are opt-in. Panel colours remain independent. Fine tune adjusts the shelf finish and focus effects.

**Control Center** — Use the lower right button to reorder shortcuts or hide rows. Recent apps includes menu key shortcuts, launch history controls and an optional break reminder. Reminders appear on Home only and expire when the launcher process exits.

**Phone management** — Scan the QR code under Settings → System → Phone from the same local network. Keep the URL private. Name icon files after the package or unique app label and check the matches before uploading. Directional controls work only while the unlocked launcher is in front.

**Backups** — Use the wallpaper tab on your phone to save a ZIP of the layout, folders, hidden list, styles, scenes and custom icons. Importing it replaces these items and leaves a downloadable rollback copy. Keep your photos and videos separately. The archive excludes installed app binaries, PINs, media and launch history.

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

Grab [fastTv-standard.apk](https://github.com/zxv-199/aerial-fork/releases/latest/download/fastTv-standard.apk), or pick a version from [Releases](https://github.com/zxv-199/aerial-fork/releases).

```bash
adb connect 192.168.1.20:5555
adb install -r fastTv-standard.apk
adb shell pm grant app.fasttv.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell cmd notification allow_listener app.fasttv.launcher/app.orchard.tv.guard.RevivalListener
adb shell appops set app.fasttv.launcher SYSTEM_ALERT_WINDOW allow
adb shell am start -n app.fasttv.launcher/app.orchard.tv.MainActivity
adb shell cmd package compile -m speed -f app.fasttv.launcher
```

The last line speeds fastTv up on the TV; run it about 5 seconds after the UI appears, and expect it to take a while.

**USB stick**: copy the APK, open it with the TV's file manager.

Then press Home: on stock Android TV pick fastTv and "Always". On most Chinese TVs you land back on the stock launcher, so open fastTv from the app drawer — it will prompt to become the home app and point you to the accessibility and notification-access toggles.

**Updates**: when a new version is out, Control Center shows "new version"; tap through and confirm in the TV's own installer — settings survive.

### Restore

TV Settings → Apps → fastTv → clear default, then pick your old launcher on Home; or `adb uninstall app.fasttv.launcher`.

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
| [1.0.5](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.5) | 12 redesigned docks with matching materials and four animated focus styles. Applying a set keeps the wallpaper, and Back returns to the current category in Personalize. |
| [1.0.4](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.4) | Four designs with matching controls and live previews, individual appearance and shortcut preferences, and panels that fit the dock |
| [1.0.3](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.3) | Glass Control Center, pop-up size controls, live outline previews, animated dock edges and matching wallpapers |
| [1.0.2](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.2) | Animated weather icons, a clock that changes with the time of day, local and online screensaver imports, and a fix for focus after wallpaper removal |
| [1.0.1](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0.1) | Smoother grid navigation, priority caching for focused icons and reuse of shadows and focus outlines |
| [1.0](https://github.com/zxv-199/aerial-fork/releases/tag/v1.0) | Custom control rows, frequent apps, break reminders and shortcuts |
| [0.96](https://github.com/zxv-199/aerial-fork/releases/tag/v0.96) | Shelf prewarming, background memory management and display compatibility |
| [0.95](https://github.com/zxv-199/aerial-fork/releases/tag/v0.95) | Phone remote, batch icons and desktop backup and restore |
| [0.94](https://github.com/zxv-199/aerial-fork/releases/tag/v0.94) | Six scenes, wallpaper colour sampling, shelf and focus controls |
| [0.93](https://github.com/zxv-199/aerial-fork/releases/tag/v0.93) | Folder and scroll motion, glass highlights and reflections |
| [0.92](https://github.com/zxv-199/aerial-fork/releases/tag/v0.92) | Update checks, package verification and pre-update backups |

Full history on [Releases](https://github.com/zxv-199/aerial-fork/releases).

## License

[MIT](LICENSE). The Inter font is under the [SIL Open Font License](FONT-LICENSE-OFL.txt). Tile artwork belongs to its authors: the le5inioo set (MIT), tvOS icons of the apps themselves, and Dangbei launcher. City data comes from [GeoNames](https://www.geonames.org) (CC BY 4.0) and weather from [Open-Meteo](https://open-meteo.com).

Upstream is [pengchujin/aerial-tv](https://github.com/pengchujin/aerial-tv) (MIT); this fork rebuilds the branding and the look on top of it. fastTv is not affiliated with Apple, Mi, TCL or Hisense. Aerial footage is Apple's, streamed from Apple's servers; daily images come from Bing.
