import sys, pathlib

def patch(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    n = s.count(old)
    if n != count:
        print(f"FAIL {path}: found {n}, expected {count}")
        print(old[:200])
        sys.exit(1)
    p.write_text(s.replace(old, new, count), encoding='utf-8')
    print("ok", path)

AS = 'app/src/main/java/app/orchard/tv/settings/AerialSettings.kt'
HS = 'app/src/main/java/app/orchard/tv/ui/home/HomeScreen.kt'
WS = 'app/src/main/java/app/orchard/tv/ui/wallpaper/WallpaperSheet.kt'

# 1) 时钟：关 / 左上 / 右上
patch(AS,
'''    /** The clock, with the date and weather, in the top right instead of the top left. */
    var clockRight by mutableStateOf(false); private set''',
'''    /** Where the clock sits on Home. */
    const val CLOCK_OFF = 0
    const val CLOCK_LEFT = 1
    const val CLOCK_RIGHT = 2

    /** Off, top left, or top right. */
    var clockSide by mutableStateOf(CLOCK_LEFT); private set

    /** The clock, with the date and weather, in the top right instead of the top left. */
    val clockRight: Boolean get() = clockSide == CLOCK_RIGHT

    /** False hides the clock on Home; the status pill carries the time instead. */
    val clockOn: Boolean get() = clockSide != CLOCK_OFF''')

patch(AS,
'''        clockRight = prefs.getBoolean("clock_right", false)''',
'''        clockSide = prefs.getInt(
            "clock_side",
            if (prefs.getBoolean("clock_right", false)) CLOCK_RIGHT else CLOCK_LEFT,
        )''')

patch(AS,
'''    fun chooseClockRight(on: Boolean) {
        clockRight = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("clock_right", on) }
    }''',
'''    fun chooseClockSide(side: Int) {
        clockSide = side
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("clock_side", side) }
    }

    /** The phone page's switch: top right or top left, as it was before the clock could be hidden. */
    fun chooseClockRight(on: Boolean) {
        chooseClockSide(if (on) CLOCK_RIGHT else CLOCK_LEFT)
    }''')

# 2) 设置页：三个选项
patch(WS,
'''                        listOf(false to R.string.st_clock_left, true to R.string.st_clock_right),
                        AerialSettings.clockRight, AerialSettings::chooseClockRight, first = true,''',
'''                        listOf(
                            AerialSettings.CLOCK_LEFT to R.string.st_clock_left,
                            AerialSettings.CLOCK_RIGHT to R.string.st_clock_right,
                            AerialSettings.CLOCK_OFF to R.string.st_clock_off,
                        ),
                        AerialSettings.clockSide, AerialSettings::chooseClockSide, first = true,''')

# 3) 文案
patch('app/src/main/res/values/strings.xml',
'''    <string name="st_clock_right">Top Right</string>''',
'''    <string name="st_clock_right">Top Right</string>
    <string name="st_clock_off">Off</string>''')
patch('app/src/main/res/values/strings.xml',
'''    <string name="st_clock_hint">Where the clock, date and weather sit.</string>''',
'''    <string name="st_clock_hint">Where the clock, date and weather sit. Off hides them on Home; the time then shows in the status pill.</string>''')

patch('app/src/main/res/values-zh/strings.xml',
'''    <string name="st_clock_right">右上</string>''',
'''    <string name="st_clock_right">右上</string>
    <string name="st_clock_off">关</string>''')
patch('app/src/main/res/values-zh/strings.xml',
'''    <string name="st_clock_hint">时钟、日期和天气显示的位置。</string>''',
'''    <string name="st_clock_hint">时钟、日期和天气显示的位置。选「关」则主页不显示时钟，时间改显示在右上角的状态栏里。</string>''')

# 4) 主页：关了就都不画，时间交给状态胶囊
patch(HS,
'''                if (AerialSettings.largeClock) {
                    ShelfClock(''',
'''                if (AerialSettings.clockOn && AerialSettings.largeClock) {
                    ShelfClock(''')

patch(HS,
'''                } else if (!clockRight) {
                    CornerClock(''',
'''                } else if (AerialSettings.clockOn && !clockRight) {
                    CornerClock(''')

patch(HS,
'''            if (!AerialSettings.largeClock && AerialSettings.clockRight) {''',
'''            if (AerialSettings.clockOn && !AerialSettings.largeClock && AerialSettings.clockRight) {''')

patch(HS,
'''                showTime = if (dragged) pastShelf else inGrid,''',
'''                showTime = !AerialSettings.clockOn || (if (dragged) pastShelf else inGrid),''')

print("ALL PATCHES APPLIED")
