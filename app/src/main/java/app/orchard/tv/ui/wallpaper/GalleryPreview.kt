package app.orchard.tv.ui.wallpaper

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import app.orchard.tv.ui.control.SliderRow
import app.orchard.tv.ui.home.MediaTone
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.ui.home.horizon
import app.orchard.tv.ui.home.rememberNow
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*

private const val TV_ASPECT = 16f / 9f

/** Keep the current picture intact in both the tall settings rail and the short landscape panels. */
@Composable
internal fun MediaSummary(page: SheetSection, first: FocusRequester, open: () -> Unit) {
    val wallpaper = page == SheetSection.Wallpaper
    val mode = Wallpapers.screensaver
    val current = Wallpapers.resolve()
    val plan = SaverPlan.current()
    val title = if (wallpaper) current?.title ?: stringResource(R.string.wp_wallpaper)
        else stringResource(if (Wallpapers.screensaverFollows) R.string.sg_follow else mode.title)
    val detail = if (wallpaper) {
        val photos = Wallpapers.items.count { it.personal && !it.saverOnly && it.kind == WallpaperKind.Photo }
        val videos = Wallpapers.items.count { it.personal && !it.saverOnly && it.kind == WallpaperKind.Video }
        stringResource(R.string.sg_selection, photos, videos)
    } else {
        val delay = if (plan.minutes == AerialSettings.NEVER) stringResource(R.string.ss_never)
            else stringResource(R.string.ss_minutes, plan.minutes)
        stringResource(R.string.ss_delay) + "  ·  " + delay
    }
    val visual: @Composable () -> Unit = {
        val now by rememberNow()
        Box(Modifier.aspectRatio(TV_ASPECT).clip(RoundedCornerShape(16.dp))
            .then(if (!wallpaper && mode == ScreensaverMode.Clock) Modifier else Modifier.horizon(now))) {
            if (wallpaper) {
                val background = Wallpapers.currentBackdrop(current)
                    ?.takeIf { it.width * 9 == it.height * 16 }
                    ?: rememberGalleryImage(current, full = false, saver = false, active = true)
                if (background != null) Image(background, null, Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
                MediaTone(background, AerialSettings.wallpaperLight, AerialSettings.wallpaperBlur)
            } else {
                val item = when (mode) {
                    ScreensaverMode.Photos -> Wallpapers.screensaverPicture()
                        ?: Wallpapers.pickedMedia(WallpaperKind.Photo).firstOrNull()
                        ?: Wallpapers.items.firstOrNull { it.kind == WallpaperKind.Photo && !it.wallpaperOnly }
                        ?: Wallpapers.items.firstOrNull { it.kind == WallpaperKind.Daily }
                    ScreensaverMode.Videos -> Wallpapers.pickedMedia(WallpaperKind.Video).firstOrNull()
                        ?: current?.takeIf { it.kind == WallpaperKind.Video && !it.wallpaperOnly }
                        ?: Wallpapers.items.firstOrNull { it.personal && it.kind == WallpaperKind.Video && !it.wallpaperOnly }
                    ScreensaverMode.Aerial -> Wallpapers.resolve(Wallpapers.LIVE)
                    else -> null
                }
                val poster = rememberGalleryImage(item, full = false, saver = true, active = true)
                if (item != null || mode == ScreensaverMode.Clock)
                    SaverStage(mode, item, plan, now, active = false, poster = poster)
                else BasicText(title, Modifier.align(Alignment.Center), style = Type.Title.copy(color = Color.White))
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(vertical = 9.dp)) {
        if (maxWidth >= maxHeight * TV_ASPECT + 172.dp) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                visual()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(17.dp)) {
                    PreviewLabel(title, detail)
                    GalleryAction(R.string.clock_edit, Modifier.fillMaxWidth(), first, primary = true, click = open)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { visual() }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreviewLabel(title, detail, Modifier.weight(1f))
                    GalleryAction(R.string.clock_edit, Modifier.width(154.dp), first, primary = true, click = open)
                }
            }
        }
    }
}

@Composable
private fun PreviewLabel(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        BasicText(title, style = Type.Headline.copy(fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(detail, style = Type.Callout.copy(color = Palette.SecondaryLabel),
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Both galleries use the same remote hierarchy, independently of how far the strip has scrolled. */
@Stable
internal class GalleryFocus {
    val add = FocusRequester()
    val full = FocusRequester()
    val light = FocusRequester()
    val apply = FocusRequester()
    val card = FocusRequester()
    private var atTop = false

    val header = Modifier.onFocusChanged { atTop = it.hasFocus }.focusGroup()
    val tile = Modifier.focusProperties { up = full; down = apply }

    // A newly selected album may still be attaching the lazy row's first item.
    fun enter(hasCard: Boolean, tab: FocusRequester) {
        val destination = if (hasCard) card else add
        if (!runCatching { destination.requestFocus() }.getOrDefault(false)) tab.requestFocus()
    }

    fun back(tab: FocusRequester, close: () -> Unit) {
        if (atTop) close() else tab.requestFocus()
    }
}

@Composable
internal fun AddMediaButton(focus: GalleryFocus, hasCard: Boolean, click: () -> Unit) {
    GalleryAction(R.string.sg_add, Modifier.width(134.dp).focusProperties {
        if (hasCard) down = focus.card
    }, focus.add, glyph = Glyph.Download, click = click)
}

@Composable
internal fun GalleryPreview(
    modifier: Modifier, title: String, detail: String, focus: GalleryFocus,
    onFull: (() -> Unit)?, adjustments: @Composable ColumnScope.() -> Unit = {}, content: @Composable BoxScope.() -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.aspectRatio(TV_ASPECT, matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(18.dp)).background(Palette.Card), content = content)
        Column(Modifier.weight(1f).fillMaxHeight()
            .background(Palette.Card, RoundedCornerShape(18.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                PreviewLabel(title, detail)
            }
            adjustments()
            if (onFull != null) GalleryAction(R.string.sg_preview, Modifier.fillMaxWidth()
                .focusProperties { down = focus.card }, focus.full, glyph = Glyph.Play, click = onFull)
        }
    }
}

@Composable
internal fun GalleryAdjustments(
    focus: GalleryFocus, light: Int, blur: Int, saver: Boolean, change: (Int, Int) -> Unit,
) {
    SliderRow(Glyph.Sun, stringResource(if (saver) R.string.sg_light else R.string.ui_wall_light),
        (light - 10) / 90f, light.toString() + "%", 90,
        { change((light + it).coerceIn(10, 100), blur) }, modifier = Modifier.focusProperties { up = focus.add },
        focusRequester = focus.light) { change(100, blur) }
    SliderRow(Glyph.Photo, stringResource(if (saver) R.string.sg_blur else R.string.ui_wall_blur),
        blur / 100f, blur.toString() + "%", 100,
        { change(light, (blur + it).coerceIn(0, 100)) }) { change(light, 0) }
}

/** Full screen is another view of the hovered card. Changing pages never checks or saves it. */
internal fun KeyEvent.browseMedia(index: Int, size: Int, show: (Int) -> Unit): Boolean {
    val step = when (nativeKeyEvent.keyCode) {
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> -1
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 1
        else -> return false
    }
    if (index < 0) return false
    if (nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && index + step in 0 until size)
        show(index + step)
    return true
}

@Composable
internal fun BoxScope.GalleryPageHint(title: String, index: Int, size: Int) {
    if (index !in 0 until size) return
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(index) {
        visible = true
        delay(1850)
        visible = false
    }
    AnimatedVisibility(visible = visible, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
        .clearAndSetSemantics { }, enter = fadeIn(), exit = fadeOut()) {
        Row(Modifier.background(Color(0xd409111f), RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, Modifier.widthIn(max = 330.dp), style = Type.Headline.copy(color = Color.White),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (size > 1) BasicText((if (index > 0) "‹   " else "") + (index + 1) + " / " + size +
                (if (index < size - 1) "   ›" else ""), style = Type.Headline.copy(color = Color(0xff99eaff)))
            BasicText(stringResource(R.string.wg_back), style = Type.Callout.copy(color = Color.White))
        }
    }
}
