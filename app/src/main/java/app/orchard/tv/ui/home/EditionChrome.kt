package app.orchard.tv.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.ui.control.LocalPanelFrost
import java.time.LocalDateTime

/** Keep the full dial in open corners, with a single-line header above shallower panels. */
@Composable
internal fun EditionClock(design: Edition, now: LocalDateTime, weatherActive: () -> Boolean) {
    val display = LocalAssignedLook.current.display
    if (!display.on || (design.side && !display.right)) return
    val large = display.large && design.side
    val ink = brightCorner(LocalPanelFrost.current?.current, display.right, large)
    Box(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = if (large) 80.dp else 10.dp),
        contentAlignment = when {
            display.centered -> Alignment.TopCenter
            display.right -> Alignment.TopEnd
            else -> Alignment.TopStart
        }) {
        if (large) ShelfClock(display, now, Modifier.widthIn(max = 330.dp).heightIn(max = 274.dp).fitClock(), alignEnd = true,
            darkInk = ink, weatherActive = weatherActive)
        else CornerClock(display, now, ink, weatherActive, Modifier.widthIn(max = if (design.side) 300.dp else 560.dp).heightIn(max = 46.dp).fitClock())
    }
}
