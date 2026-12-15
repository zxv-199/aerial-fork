# Adapting FastTV to a TV (for AI agents)

For problems with Home, wake, inputs or brightness in FastTV, document the device and symptoms before testing.

If FastTV is not installed yet, install it first with https://github.com/zxv-199/aerial-fork/blob/main/site/en/agent.md and pass its acceptance check.

## Rules

1. **Run the commands yourself** on the user's computer and read their real output; never claim success you did not see. A chat-only agent should ask the user to switch to a desktop agent that can run commands.
2. **Do not uninstall or disable any system app** (the old launcher included), delete files on the TV, factory-reset it, or change system settings not listed below.
3. Use only FastTV Standard from this repository. Do not install any other apps.
4. Ask before standby or reboot tests.
5. Note the result before and after every switch you try; set back the ones that did not help.
6. When the user has to look at the TV or press a key, say exactly what and which.
7. Show the user the full text before posting anything to GitHub, and post only once they agree.

## Step 1: connect

```
adb connect <IP>:5555
adb devices
```

The TV must show as `device`. For `unauthorized` or a failed connection, see steps 1 and 2 of https://github.com/zxv-199/aerial-fork/blob/main/site/en/agent.md .

## Step 2: Collect diagnostics

Open the phone manager on the TV, scan the QR code and choose Report a Problem → Show Diagnostics. Alternatively use these commands on a computer. Record the result before and after changes, then redact private information before sharing.

```sh
adb shell dumpsys activity app.fasttv.launcher/app.orchard.tv.MainActivity report
adb shell "dumpsys window | grep mCurrentFocus"
```

## Step 3: what to do with a failed check

Every switch goes through FastTV's ADB receiver (only the ADB shell can send it):

```
adb shell am broadcast -a app.fasttv.launcher.CONFIG -n app.fasttv.launcher/app.orchard.tv.guard.ConfigReceiver <arguments>
```

written `CONFIG <arguments>` below.

### Wrong inputs (wrong port, a port that is not there, wrong name)

These are fixed on the spot, with no new release. FastTV keeps each TV's corrections as a small JSON (the device profile), keyed by the input's hardware id (`.../HW5` is 5):

| Field | Does |
|---|---|
| `"hidden": [8]` | Hide HW8 (no such port on this TV) |
| `"labels": {"6": "HDMI 1"}` | Show HW6 as HDMI 1 |
| `"xiaomiSources": {"6": 23}` | Xiaomi: open HW6 with tvplayer source id 23 (HDMI is usually 19-32) |
| `"ignoresPictureBacklight": true` | The TV has `picture_backlight` but does not follow it: leave brightness to the TV's own slider |
| `"ignoresScreenBrightness": true` | No `picture_backlight`, and the system's `screen_brightness` takes writes without the picture changing (Hisense VIDAA and others): the brightness row opens the TV's own picture settings |
| `"filterHomeAlways": true` | The firmware's Home force-stops the app in front (a black or stock-launcher flash on every press; Redmi Projector mt5873, #684): the guard takes Home whenever the screen is on. The cost: a held volume key moves one step only. Add it only if the owner accepts that. First check with `adb shell "ps -A | grep app.fasttv.launcher"` that FastTV's process is alive when Home is pressed: where the firmware has killed it (Coocaa 7S72_A4's SkyLowMem, #1845), this does nothing |
| `"neverFilterKeys": true` | One press of a direction key moves several places, in the system settings too (LeTV, Android 6, #115): the guard filters no keys. The cost: Home shows the stock launcher for a moment, and on some TVs FastTV takes 5 s to return. Add it only if the owner accepts that |

1. List the inputs: `CONFIG --ez list_sources true`; after `data=` is JSON with `id`, `label`, `hw`, `firmwareLabel`, `xiaomiInput` and `shown`.
2. Open each: `CONFIG --es open_source '<id>'`, ask the user which port on the TV it switched to (or none), then `adb shell input keyevent KEYCODE_HOME`.
3. Write the corrections. The JSON has quotes and spaces, so put the whole command in double quotes, the JSON in single quotes and its double quotes as `\"` (a macOS / Linux terminal; Git Bash on Windows), or the TV's shell eats the quotes:
   ```
   adb shell "am broadcast -a app.fasttv.launcher.CONFIG -n app.fasttv.launcher/app.orchard.tv.guard.ConfigReceiver --es device_profile '{\"hidden\":[8],\"labels\":{\"6\":\"HDMI 1\"},\"xiaomiSources\":{\"6\":23,\"5\":24}}'"
   ```
   The `device_profile=...` in the output is what was stored and should match. It **replaces** this TV's corrections whole, so start from the current one (the diagnostics' "Device profile"). Invalid JSON is not stored, and the output says `not valid JSON`.
4. Repeat step 2 until every port is right. On Xiaomi, change one port at a time, from 23 up.
5. The **Device profile** section at the end of `adb shell dumpsys activity app.fasttv.launcher/app.orchard.tv.MainActivity report` (origin `ThisTv`) is what goes to the maintainer.
6. To undo: `CONFIG --es device_profile default`.

### Home, boot and wake

Press Home and check the foreground window after it settles. Verify the selected Home app or FastTV Home Guard. For boot and wake checks, record the foreground app and time to reach Home. Keep all system apps installed.

### Brightness slider does nothing

Read `adb shell settings get global picture_backlight`, move the slider, read again. The number changes but the picture does not: add `"ignoresPictureBacklight": true` to the device profile. If it reads `null` (no such setting), do the same with `adb shell settings get system screen_brightness`; the number changes but the picture does not: add `"ignoresScreenBrightness": true`.

## Step 4: Report the results

Include the TV model, OS and FastTV versions, reproduction steps, before and after results and diagnostics. Document reverted changes and attach the final device profile JSON if applicable. Show the report to the owner and obtain approval before submitting it to [FastTV device support](https://github.com/zxv-199/aerial-fork/issues/new?template=device.yml).
