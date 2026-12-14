package app.orchard.tv.ui.wallpaper

import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.DashboardButton
import app.orchard.tv.ui.control.controlAccent
import app.orchard.tv.ui.control.controlInk
import app.orchard.tv.ui.control.floatingSurface
import app.orchard.tv.ui.home.horizon
import app.orchard.tv.ui.home.rememberNow
import app.orchard.tv.ui.home.timeText
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val ScreensaverMode.title: Int get() = when (this) {
    ScreensaverMode.Clock -> R.string.ss_clock
    ScreensaverMode.Aerial -> R.string.ss_aerial
    ScreensaverMode.Photos -> R.string.ss_photos
    ScreensaverMode.Videos -> R.string.ss_videos
    ScreensaverMode.Sleep -> R.string.ss_sleep
    ScreensaverMode.System -> R.string.ss_system
}

@Composable
internal fun SaverGallery(
    first: FocusRequester, rail: FocusRequester?, local: FocusRequester, online: FocusRequester,
    browse: () -> Unit, fromLink: () -> Unit, start: () -> Unit,
) {
    val now by rememberNow()
    val mode = Wallpapers.screensaver
    val accent = controlAccent()
    val media = remember(Wallpapers.items) {
        Wallpapers.items.filter { it.kind == WallpaperKind.Photo || it.kind == WallpaperKind.Video && it.id != Wallpapers.VIDEOS }
    }
    val photos = Wallpapers.pickedMedia(WallpaperKind.Photo)
    val videos = Wallpapers.pickedMedia(WallpaperKind.Video)
    val preview = when (mode) {
        ScreensaverMode.Photos -> photos.firstOrNull()?.id ?: Wallpapers.screensaverPicture()?.id
            ?: media.firstOrNull { it.kind == WallpaperKind.Photo }?.id ?: Wallpapers.LATEST_DAILY
        ScreensaverMode.Videos -> videos.firstOrNull()?.id
            ?: Wallpapers.selectedId.takeIf { Wallpapers.isVideo(it) && it != Wallpapers.VIDEOS }
            ?: media.firstOrNull { it.kind == WallpaperKind.Video }?.id
        ScreensaverMode.Clock -> if (AerialSettings.horizonClock) null else Wallpapers.selectedId
        ScreensaverMode.Aerial -> Wallpapers.LIVE
        else -> null
    }
    val canPreview = mode != ScreensaverMode.Sleep
    val pickedCount = photos.size + videos.size
    val compact = Editions.current.custom
    val shallow = Editions.current == Edition.Coast
    Spacer(Modifier.height(if (compact) 4.dp else 18.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gutter)) {
        Pressable(
            onClick = start, enabled = canPreview, focusedScale = 1.015f,
            focusRequester = if (canPreview) first else null,
            modifier = Modifier.weight(if (compact) 1.55f else 2f).height(76.dp).focusProperties {
                left = rail ?: FocusRequester.Cancel
                right = local
            },
        ) { state ->
            val shape = RoundedCornerShape(15.dp)
            Box(Modifier.fillMaxSize().clip(shape).horizon(now)
                .border(if (state.focused) 2.dp else 1.dp, if (state.focused) accent else Palette.Hairline, shape)) {
                if (preview != null) GalleryImage(preview, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    listOf(Color(0xEB071124), Color(0xA0071124), Color(0x20071124)))))
                Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    val fill = if (state.focused) accent else Color.White.copy(.20f)
                    Box(Modifier.size(38.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                        GlyphIcon(if (canPreview) Glyph.Play else Glyph.Moon,
                            if (state.focused) controlInk(accent) else Color.White, 20.dp)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BasicText(stringResource(if (canPreview) R.string.sg_preview else mode.title),
                            style = Type.Title.copy(color = Color.White), maxLines = 1)
                        val subtitle = when {
                            !canPreview -> stringResource(R.string.sg_gallery)
                            pickedCount > 0 && (mode == ScreensaverMode.Photos || mode == ScreensaverMode.Videos) ->
                                stringResource(R.string.sg_picked, pickedCount, media.size)
                            mode == ScreensaverMode.Photos || mode == ScreensaverMode.Videos ->
                                stringResource(R.string.sg_selection, media.count { it.kind == WallpaperKind.Photo },
                                    media.count { it.kind == WallpaperKind.Video })
                            else -> stringResource(if (Wallpapers.screensaverFollows) R.string.sg_follow else mode.title)
                        }
                        BasicText(subtitle, style = Type.Callout.copy(color = Color.White.copy(.88f)),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (mode == ScreensaverMode.Clock) {
                        BasicText(timeText(now), style = Type.Clock.copy(fontSize = 32.sp, color = Color.White))
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DashboardButton(stringResource(R.string.sg_local), Glyph.Usb,
                Modifier.fillMaxWidth().then(if (canPreview) Modifier else Modifier.focusRequester(first))
                    .focusProperties {
                        left = if (canPreview) first else rail ?: FocusRequester.Cancel
                        right = FocusRequester.Cancel
                        down = online
                    }, local, compact = true, click = browse)
            DashboardButton(stringResource(R.string.sg_online), Glyph.Globe,
                Modifier.fillMaxWidth().focusProperties {
                    left = if (canPreview) first else rail ?: FocusRequester.Cancel
                    right = FocusRequester.Cancel
                    up = local
                }, online, compact = true, click = fromLink)
        }
    }
    if (media.isEmpty()) {
        BasicText(stringResource(R.string.sg_empty), Modifier.padding(top = 14.dp, bottom = 4.dp),
            style = Type.Callout, maxLines = 2, overflow = TextOverflow.Ellipsis)
    } else {
        // Four complete cards on the TV canvas, with room for the focus scale on both edges.
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(4.dp)) {
            itemsIndexed(media, key = { _, item -> item.id }) { i, item ->
                val picked = !Wallpapers.screensaverFollows && item.id in Wallpapers.saverPicks
                Pressable(
                    onClick = { Wallpapers.pickForSaver(item.id, !picked) },
                    // The horizontal panel keeps a complete row of mode controls below the filmstrip.
                    modifier = Modifier.width(if (shallow) 104.dp else 156.dp)
                        .height(if (shallow) 46.dp else 70.dp).focusProperties {
                            if (i == 0) left = rail ?: FocusRequester.Cancel
                            if (i == media.lastIndex) right = FocusRequester.Cancel
                        },
                    focusedScale = 1.04f, label = item.title,
                ) { state ->
                    val shape = RoundedCornerShape(TvUi.control)
                    Box(Modifier.fillMaxSize().clip(shape).background(Palette.Card)
                        .border(if (state.focused) 3.dp else 1.dp, if (state.focused) accent else Palette.Hairline, shape)) {
                        GalleryImage(item.id, Modifier.fillMaxSize())
                        if (item.kind == WallpaperKind.Video) {
                            GlyphIcon(Glyph.Play, Color.White, 20.dp, Modifier.align(Alignment.Center))
                        }
                        if (picked) Box(Modifier.align(Alignment.TopEnd).padding(6.dp)
                            .background(accent, RoundedCornerShape(10.dp)).padding(3.dp)) {
                            GlyphIcon(Glyph.Check, controlInk(accent), 13.dp)
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(7.dp))
}

@Composable
private fun GalleryImage(id: String, modifier: Modifier) = key(id) {
    val image by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) { Wallpapers.thumbnail(id)?.asImageBitmap() }
    }
    image?.let { Image(it, null, modifier, contentScale = ContentScale.Crop) }
}

internal suspend fun importSaver(context: Context, load: suspend () -> String): Imported = try {
    load()
    Imported(true, context.getString(R.string.sg_saved))
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val resource = when ((e as? SaverImportFailure)?.reason) {
        ImportError.Link -> R.string.sg_invalid
        ImportError.Format -> R.string.sg_format
        ImportError.Space -> R.string.sg_space
        else -> R.string.sg_transfer
    }
    Imported(false, context.getString(resource))
}

/** Null closes the form, an empty list asks for a link, documents import in order. */
@Composable
internal fun SaverImportPanel(files: List<Uri>, phone: String?, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val field = remember { FocusRequester() }
    val confirm = remember { FocusRequester() }
    val cancel = remember { FocusRequester() }
    val accent = controlAccent()
    var text by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(files.isNotEmpty()) }
    var message by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var index by remember { mutableIntStateOf(0) }
    val qr by produceState<ImageBitmap?>(null, phone) {
        if (files.isEmpty() && phone != null) value = withContext(Dispatchers.Default) {
            PhoneServer.qr("$phone#screensaver").asImageBitmap()
        }
    }

    suspend fun transfer() {
        val update: (Long, Long) -> Unit = { bytes, length ->
            if (length > 0) progress = (bytes.toFloat() / length).coerceIn(0f, 1f)
        }
        var saved = 0
        val total = files.size.coerceAtLeast(1)
        repeat(total) { i ->
            index = i
            progress = 0f
            val result = importSaver(context) {
                if (files.isEmpty()) SaverImport.fromLink(context, text, update)
                else SaverImport.fromDocument(context, files[i], update)
            }
            if (result.ok) saved++ else message = result.text
        }
        if (saved > 0 || files.isNotEmpty()) {
            val note = if (total > 1) context.getString(R.string.sg_result, saved, total - saved)
                else if (saved == 1) context.getString(R.string.sg_saved) else message
            Toast.makeText(context, note, Toast.LENGTH_LONG).show()
            dismiss()
        } else busy = false
    }

    BackHandler(onBack = dismiss)
    LaunchedEffect(Unit) { if (files.isNotEmpty()) transfer() }
    LaunchedEffect(busy) {
        withFrameNanos { }
        if (busy) cancel.requestFocus() else confirm.requestFocus()
    }
    DisposableEffect(busy, text.isBlank()) {
        if (!busy && text.isBlank()) SaverInbox.receiver = { link ->
            text = link
            message = ""
            confirm.requestFocus()
        }
        onDispose { SaverInbox.receiver = null }
    }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(.65f)).consumeTaps(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(612.dp).floatingSurface().padding(TvUi.dialogInset), verticalArrangement = Arrangement.spacedBy(TvUi.inset)) {
            if (busy) {
                val part = if (files.size > 1) "  ${index + 1} / ${files.size}" else ""
                val percent = if (progress > 0f) "  ${(100 * progress).toInt()}%" else ""
                BasicText(stringResource(R.string.sg_loading) + part + percent, style = Type.Title)
                Box(Modifier.fillMaxWidth().height(5.dp).background(Palette.Hairline)) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(accent))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText(stringResource(R.string.sg_online), style = Type.LargeTitle)
                        BasicText(stringResource(R.string.sg_link_hint), style = Type.Body.copy(color = Palette.SecondaryLabel))
                    }
                    qr?.let { Image(it, null, Modifier.size(130.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(TvUi.gap),
                        filterQuality = FilterQuality.None) }
                }
                BasicTextField(
                    text, { text = it.take(2048); message = "" }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(field).onFocusChanged { editing = it.hasFocus }
                        .onPreviewKeyEvent {
                            if (it.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) false
                            else { if (it.type == KeyEventType.KeyDown) confirm.requestFocus(); true }
                        }
                        .border(1.dp, if (editing) accent else Palette.Hairline, RoundedCornerShape(TvUi.control)).padding(13.dp),
                    textStyle = Type.Body.copy(color = Palette.Label), cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm.requestFocus() }),
                    decorationBox = { inner ->
                        Box { if (text.isEmpty()) BasicText(stringResource(R.string.sg_link), style = Type.Callout); inner() }
                    },
                )
                if (message.isNotBlank()) BasicText(message, style = Type.Callout.copy(color = Palette.Red))
                else saverLink(text)?.host?.let { BasicText(it, style = Type.Headline.copy(color = accent), maxLines = 1) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TvUi.gutter)) {
                if (!busy) DashboardButton(stringResource(R.string.sg_confirm), Glyph.Download,
                    Modifier.weight(1f).focusProperties { up = field }, confirm) {
                    if (saverLink(text) == null) {
                        message = context.getString(R.string.sg_invalid)
                        field.requestFocus()
                    } else {
                        busy = true
                        scope.launch { transfer() }
                    }
                }
                DashboardButton(stringResource(R.string.wp_cancel), Glyph.ChevronLeft, Modifier.weight(1f), cancel, click = dismiss)
            }
        }
    }
}
