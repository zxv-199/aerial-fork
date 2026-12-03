import sys, pathlib

def patch(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    n = s.count(old)
    if n != count:
        print(f"FAIL {path}: found {n}, expected {count}")
        print(old[:220])
        sys.exit(1)
    p.write_text(s.replace(old, new, count), encoding='utf-8')
    print("ok", path)

HC = 'app/src/main/java/app/orchard/tv/ui/home/HomeChrome.kt'
HS = 'app/src/main/java/app/orchard/tv/ui/home/HomeScreen.kt'

# --- ShelfClock: 只藏时间，天气留着 ---
patch(HC,
'''    /** The screensaver is carrying Home's wallpaper on: the date and weather go before the time moves. */
    away: Boolean = false,
) {''',
'''    /** The screensaver is carrying Home's wallpaper on: the date and weather go before the time moves. */
    away: Boolean = false,
    /** False with the clock's position set to Off: the date and time go, the weather stays. */
    showTime: Boolean = true,
) {''')

patch(HC,
'''        BasicText(
            buildAnnotatedString {
                append(dateText(now))
                if (lunar != null) withStyle(second) { append("  $lunar") }
            },
            style = Type.ClockDate.copy(shadow = shadow),
            modifier = aside.capBox(Type.ClockDate.fontSize),
        )
        val context = LocalContext.current
        val softDigits = remember { DiagLog.softClock(context) }
        var timeLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
        BasicText(
            timeText(now),
            style = Type.Clock.copy(shadow = shadow),
            modifier = Modifier.padding(top = 16.dp)
                .toSaverClock(toSaver, Type.Clock.fontSize, 0.dp, drift)
                .capBox(Type.Clock.fontSize)
                .then(if (softDigits) Modifier.softwareText({ timeLayout }, toSaver) else Modifier),
            onTextLayout = { timeLayout = it },
        )''',
'''        if (showTime) {
            BasicText(
                buildAnnotatedString {
                    append(dateText(now))
                    if (lunar != null) withStyle(second) { append("  $lunar") }
                },
                style = Type.ClockDate.copy(shadow = shadow),
                modifier = aside.capBox(Type.ClockDate.fontSize),
            )
            val context = LocalContext.current
            val softDigits = remember { DiagLog.softClock(context) }
            var timeLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
            BasicText(
                timeText(now),
                style = Type.Clock.copy(shadow = shadow),
                modifier = Modifier.padding(top = 16.dp)
                    .toSaverClock(toSaver, Type.Clock.fontSize, 0.dp, drift)
                    .capBox(Type.Clock.fontSize)
                    .then(if (softDigits) Modifier.softwareText({ timeLayout }, toSaver) else Modifier),
                onTextLayout = { timeLayout = it },
            )
        }''')

# --- CornerClock: 同上 ---
patch(HC,
'''fun CornerClock(now: LocalDateTime, modifier: Modifier = Modifier, toSaver: () -> Float = { 0f }, saving: Boolean = false) {''',
'''fun CornerClock(
    now: LocalDateTime,
    modifier: Modifier = Modifier,
    toSaver: () -> Float = { 0f },
    saving: Boolean = false,
    /** False with the clock's position set to Off: the weather stays, the time goes. */
    showTime: Boolean = true,
) {''')

patch(HC,
'''        BasicText(
            timeText(now), style = Type.SmallClock.copy(fontSize = Type.Title.fontSize, color = dim, shadow = shadow),
            modifier = Modifier.toSaverClock(toSaver, Type.Title.fontSize, Type.Title.fontSize.value.dp * CAP_TOP, drift),
        )''',
'''        if (showTime) {
            BasicText(
                timeText(now), style = Type.SmallClock.copy(fontSize = Type.Title.fontSize, color = dim, shadow = shadow),
                modifier = Modifier.toSaverClock(toSaver, Type.Title.fontSize, Type.Title.fontSize.value.dp * CAP_TOP, drift),
            )
        }''')

# --- HomeScreen: 时钟关了但天气开着，仍画天气那行 ---
patch(HS,
'''                if (AerialSettings.clockOn && AerialSettings.largeClock) {
                    ShelfClock(
                        now = now,
                        alignEnd = clockRight,''',
'''                if ((AerialSettings.clockOn || AerialSettings.showWeather) && AerialSettings.largeClock) {
                    ShelfClock(
                        now = now,
                        alignEnd = clockRight,
                        showTime = AerialSettings.clockOn,''')

patch(HS,
'''                } else if (AerialSettings.clockOn && !clockRight) {
                    CornerClock(
                        now = now,''',
'''                } else if ((AerialSettings.clockOn || AerialSettings.showWeather) && !clockRight) {
                    CornerClock(
                        now = now,
                        showTime = AerialSettings.clockOn,''')

patch(HS,
'''            if (AerialSettings.clockOn && !AerialSettings.largeClock && AerialSettings.clockRight) {
                CornerClock(
                    now = now,''',
'''            if ((AerialSettings.clockOn || AerialSettings.showWeather) && !AerialSettings.largeClock && AerialSettings.clockRight) {
                CornerClock(
                    now = now,
                    showTime = AerialSettings.clockOn,''')

print("ALL PATCHES APPLIED")
