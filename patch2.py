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

HS = 'app/src/main/java/app/orchard/tv/ui/home/HomeScreen.kt'
AT = 'app/src/main/java/app/orchard/tv/ui/home/AppTile.kt'

# 1) 撤掉上一步的“横向拖动走格”方案：用户要的是排内首尾循环
patch(HS,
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

        Box(''',
'''        Box(''')

patch(HS,
'''                )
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
                }
                // While moving an app, a tap on empty space ends the move, as OK does.''',
'''                )
                // While moving an app, a tap on empty space ends the move, as OK does.''')

patch(HS,
'''import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures''',
'''import androidx.compose.foundation.gestures.detectTapGestures''')

# 2) AppTile：行尾按右回到本行第一个，行首按左回到本行最后一个
patch(AT,
'''    /** Last tile of its row: Right stops here instead of finding the status pill above (#211). */
    rowEnd: Boolean = false,''',
'''    /** Last tile of its row: Right stops here instead of finding the status pill above (#211). */
    rowEnd: Boolean = false,
    /** Where Right goes on that last tile: the row's first, so the row cycles instead of stopping. */
    rightWrap: FocusRequester? = null,
    /** Where Left goes on a row's first tile: its last one. Null on every other tile. */
    leftWrap: FocusRequester? = null,''')

patch(AT,
'''                .focusProperties { if (rowEnd) right = FocusRequester.Cancel }''',
'''                .focusProperties {
                    // A row cycles: Right on its last tile comes round to its first, Left on its
                    // first to its last. Without a wrap it still stops there (#211).
                    if (rowEnd) right = rightWrap ?: FocusRequester.Cancel
                    if (leftWrap != null) left = leftWrap
                }''')

# 3) 调用处：把本行首/尾的 FocusRequester 传进去
patch(HS,
'''                            rowEnd = index % columns == columns - 1 || index == apps.lastIndex,''',
'''                            rowEnd = index % columns == columns - 1 || index == apps.lastIndex,
                            rightWrap = requester(apps[(index / columns) * columns].key),
                            leftWrap = if (index % columns == 0) {
                                val end = minOf((index / columns + 1) * columns, apps.size) - 1
                                if (end > index) requester(apps[end].key) else null
                            } else null,''')

print("ALL PATCHES APPLIED")
