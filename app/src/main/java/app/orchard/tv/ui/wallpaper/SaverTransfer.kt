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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.DashboardButton
import app.orchard.tv.ui.control.controlAccent
import app.orchard.tv.ui.control.floatingSurface
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal suspend fun importMedia(context: Context, asWallpaper: Boolean, load: suspend () -> String): Imported = try {
    val id = load()
    val warning = if (asWallpaper && Wallpapers.isVideo(id)) withContext(Dispatchers.IO) {
        Wallpapers.videoFilms(id).firstOrNull()?.let { bitrateWarning(it.file) }.orEmpty()
    } else ""
    Imported(true, context.getString(R.string.sg_saved) + warning, id)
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
internal fun GalleryImportPanel(
    files: List<Uri>, phone: String?, asWallpaper: Boolean, onAdded: (String) -> Unit, dismiss: () -> Unit,
) {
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
    val qr by produceState<ImageBitmap?>(null, phone, asWallpaper) {
        if (files.isEmpty() && phone != null) value = withContext(Dispatchers.Default) {
            val section = if (asWallpaper) "wallpaper" else "screensaver"
            PhoneServer.qr("$phone#$section").asImageBitmap()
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
            val result = importMedia(context, asWallpaper) {
                if (files.isEmpty()) GalleryImport.fromLink(context, text, asWallpaper, update)
                else GalleryImport.fromDocument(context, files[i], asWallpaper, update)
            }
            if (result.ok) {
                saved++
                if (total == 1) message = result.text
                result.id?.let(onAdded)
            } else message = result.text
        }
        if (saved > 0 || files.isNotEmpty()) {
            val note = if (total > 1) context.getString(R.string.sg_result, saved, total - saved)
                else message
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
                        BasicText(stringResource(if (asWallpaper) R.string.wg_title else R.string.sg_gallery) +
                            " · " + stringResource(R.string.sg_online), style = Type.Title)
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
                else remember(text) { saverLink(text)?.host }?.let {
                    BasicText(it, style = Type.Headline.copy(color = accent), maxLines = 1)
                }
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
