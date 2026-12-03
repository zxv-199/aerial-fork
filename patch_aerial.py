import sys, pathlib

def patch(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    n = s.count(old)
    if n != count:
        print(f"FAIL {path}: found {n}, expected {count}")
        print(old[:160])
        sys.exit(1)
    p.write_text(s.replace(old, new, count), encoding='utf-8')
    print("ok", path)

AS = 'app/src/main/java/app/orchard/tv/settings/AerialSettings.kt'
HS = 'app/src/main/java/app/orchard/tv/ui/home/HomeScreen.kt'
WS = 'app/src/main/java/app/orchard/tv/ui/wallpaper/WallpaperSheet.kt'

# 1) 返回键三态：常量 + 状态
patch(AS,
'''    /** Back on Home's top row starts the screensaver, as on tvOS; off for homes where it gets pressed by accident (issue #94). */
    var backStartsScreensaver by mutableStateOf(true); private set''',
'''    /** Back on Home's top row starts the screensaver, as on tvOS. */
    const val BACK_STARTS_SCREENSAVER = 0
    /** Back on Home's top row does nothing, for homes where it gets pressed by accident. */
    const val BACK_DOES_NOTHING = 1
    /** Back on Home's top row puts focus on the row's first app. */
    const val BACK_FIRST_APP = 2

    /** What Back does on Home's top row (issue #94). */
    var backChoice by mutableStateOf(BACK_STARTS_SCREENSAVER); private set

    val backStartsScreensaver: Boolean get() = backChoice == BACK_STARTS_SCREENSAVER''')

patch(AS,
'''        backStartsScreensaver = prefs.getBoolean("back_starts_screensaver", true)''',
'''        backChoice = prefs.getInt(
            "back_choice",
            if (prefs.getBoolean("back_starts_screensaver", true)) BACK_STARTS_SCREENSAVER else BACK_DOES_NOTHING,
        )''')

patch(AS,
'''    fun chooseBackStartsScreensaver(on: Boolean) {
        backStartsScreensaver = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("back_starts_screensaver", on) }
    }''',
'''    fun chooseBackChoice(choice: Int) {
        backChoice = choice
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("back_choice", choice) }
    }''')

# 2) 文案
patch('app/src/main/res/values/strings.xml',
'''    <string name="ss_back_off">Does Nothing</string>''',
'''    <string name="ss_back_off">Does Nothing</string>
    <string name="ss_back_first">Selects First</string>''')
patch('app/src/main/res/values/strings.xml',
'''    <string name="ss_back_choice_hint">What Back does on the top row of Home. Turn it off if it gets pressed by accident; the screensaver still starts on its own.</string>''',
'''    <string name="ss_back_choice_hint">What Back does on the top row of Home: start the screensaver, do nothing, or select the row's first app. The screensaver still starts on its own.</string>''')

patch('app/src/main/res/values-zh/strings.xml',
'''    <string name="ss_back_off">不响应</string>''',
'''    <string name="ss_back_off">不响应</string>
    <string name="ss_back_first">选中第一个</string>''')
patch('app/src/main/res/values-zh/strings.xml',
'''    <string name="ss_back_choice_hint">在主页第一行按返回键时做什么。容易误按的话可以关掉，屏保仍会按时自动开始。</string>''',
'''    <string name="ss_back_choice_hint">在主页第一行按返回键时做什么：开始屏保、不响应，或者选中本行第一个 App。屏保仍会按时自动开始。</string>''')

# 3) 设置页三个选项
patch(WS,
'''                        listOf(true to R.string.ss_back_on, false to R.string.ss_back_off),
                        AerialSettings.backStartsScreensaver, AerialSettings::chooseBackStartsScreensaver,''',
'''                        listOf(
                            AerialSettings.BACK_STARTS_SCREENSAVER to R.string.ss_back_on,
                            AerialSettings.BACK_DOES_NOTHING to R.string.ss_back_off,
                            AerialSettings.BACK_FIRST_APP to R.string.ss_back_first,
                        ),
                        AerialSettings.backChoice, AerialSettings::chooseBackChoice,''')

# 4) 返回键行为
patch(HS,
'''        if (focusedRow > 0 || scrolled) focusApp(focusedIndex.coerceAtLeast(0) % columns)
        else if (AerialSettings.backStartsScreensaver) onStartScreensaver()''',
'''        if (focusedRow > 0 || scrolled) focusApp(focusedIndex.coerceAtLeast(0) % columns)
        else when (AerialSettings.backChoice) {
            AerialSettings.BACK_STARTS_SCREENSAVER -> onStartScreensaver()
            // Straight back to the shelf's first app, for homes where Back is the way up.
            AerialSettings.BACK_FIRST_APP -> { pillFocused = false; focusApp(0) }
        }''')

# 5) 横向滑动：同一个 Box 上加水平手势
patch(HS,
'''        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    dragState,
                    Orientation.Vertical,
                    enabled = gridEnabled && rows > 1,
                    onDragStopped = { velocity ->
                        if (!reduced) scroll.animateDecay(-velocity, decay)
                    },
                )''',
'''        // A swipe across the shelf walks the focus along it, either way: on touch screens and air
        // mice the remote's keys were the only way from one app to the next.
        val pitchXPx = with(density) { metrics.pitchX.toPx() }
        val appsNow by rememberUpdatedState(apps)
        val focusedKeyNow by rememberUpdatedState(focusedKey)
        var hDragAcc by remember { mutableStateOf(0f) }
        fun stepFocus(delta: Int) {
            val list = appsNow
            if (list.isEmpty()) return
            val from = focusedKeyNow?.let { key -> list.indexOfFirst { it.key == key } }?.takeIf { it >= 0 } ?: 0
            runCatching { requester(list[(from + delta).coerceIn(0, list.lastIndex)].key).requestFocus() }
        }

        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    dragState,
                    Orientation.Vertical,
                    enabled = gridEnabled && rows > 1,
                    onDragStopped = { velocity ->
                        if (!reduced) scroll.animateDecay(-velocity, decay)
                    },
                )
                .pointerInput(pitchXPx) {
                    // Horizontal only: a vertical drag is the grid's scroll above.
                    detectHorizontalDragGestures(
                        onDragEnd = { hDragAcc = 0f },
                        onDragCancel = { hDragAcc = 0f },
                    ) { change, delta ->
                        if (!gridEnabled || appsNow.size < 2 || movingNow != null) return@detectHorizontalDragGestures
                        change.consume()
                        hDragAcc += delta
                        while (hDragAcc <= -pitchXPx) { hDragAcc += pitchXPx; stepFocus(1) }
                        while (hDragAcc >= pitchXPx) { hDragAcc -= pitchXPx; stepFocus(-1) }
                    }
                }''')

patch(HS,
'''import androidx.compose.foundation.gestures.detectTapGestures''',
'''import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures''')

print("ALL PATCHES APPLIED")
