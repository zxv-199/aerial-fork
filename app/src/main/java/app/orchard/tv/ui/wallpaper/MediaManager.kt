package app.orchard.tv.ui.wallpaper

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Filter(val label: Int) {
    Photos(R.string.ml_photos), Videos(R.string.ml_videos), Likes(R.string.ml_likes), Trash(R.string.ml_trash);

    fun accepts(row: MediaEntry) = if (this == Trash) row.deleted != 0L else row.deleted == 0L && when (this) {
        Photos -> row.item.kind == WallpaperKind.Photo
        Videos -> row.item.kind == WallpaperKind.Video
        else -> row.favorite
    }
}

@Composable
internal fun MediaManager(first: FocusRequester, close: () -> Unit) {
    val context = LocalContext.current
    val library = Wallpapers.library
    var filter by remember { mutableStateOf(Filter.Photos) }
    val rows = remember(library, filter) { library.filter(filter::accepts) }
    val targets = remember { Filter.entries.associateWith { if (it == Filter.Photos) first else FocusRequester() } }
    var page by remember(filter) { mutableIntStateOf(0) }
    var marked by remember(filter) { mutableStateOf(emptySet<String>()) }
    var pending by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf(emptySet<String>()) }
    val selection = rows.filter { it.item.id in marked }
    val ids = selection.map { it.item.id }.toSet()
    val pages = maxOf(1, (rows.size + 3) / 4)
    val visible = rows.drop(page.coerceAtMost(pages - 1) * 4).take(4)
    var current by remember(visible) { mutableStateOf(visible.firstOrNull()) }
    val text by produceState("", current, library) {
        value = withContext(Dispatchers.IO) {
            val total = Formatter.formatShortFileSize(context, library.sumOf { it.file.length() })
            val detail = current?.let { row ->
                val size = Formatter.formatShortFileSize(context, row.file.length())
                val resolution = MediaFiles.resolution(context, row.file, row.item.kind == WallpaperKind.Video)
                val usage = when (row.usage) {
                    "wall" -> R.string.ml_wall
                    "saver" -> R.string.ml_saver
                    "both" -> R.string.ml_both
                    else -> R.string.ml_library
                }
                "  ·  $resolution  ·  $size  ·  " + context.getString(usage)
            }.orEmpty()
            context.getString(R.string.ml_space) + " " + total + detail
        }
    }
    val cancel = remember { FocusRequester() }
    fun back() {
        when {
            pending -> { pending = false; targets.getValue(filter).requestFocus() }
            marked.isNotEmpty() -> { targets.getValue(filter).requestFocus(); marked = emptySet() }
            else -> close()
        }
    }
    BackHandler { back() }
    LaunchedEffect(pending) {
        withFrameNanos { }
        if (pending) cancel.requestFocus() else targets.getValue(filter).requestFocus()
    }
    fun change(action: String, batch: Set<String> = ids) {
        targets.getValue(filter).requestFocus()
        if (Wallpapers.changeMedia(batch, action)) {
            if (action == "delete") undo = batch
            if (action == "restore") undo = undo - batch
            marked = emptySet()
        }
        pending = false
    }
    BasicText(stringResource(R.string.ml_library) + "    " + text, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Filter.entries.forEach { tab ->
            GalleryAction(tab.label, Modifier.weight(if (tab == Filter.Trash) 1.6f else 1f), targets.getValue(tab), tab == filter) {
                pending = false
                filter = tab
            }
        }
    }
    if (rows.isEmpty()) BasicText(stringResource(R.string.ml_empty), style = Type.Body)
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        visible.forEach { row ->
            key(row.item.id) {
                val id = row.item.id
                GalleryTile(Modifier.width(156.dp).onFocusChanged { if (it.isFocused) current = row },
                    id in ids, row.item.title, click = {
                        pending = false
                        marked = if (id in marked) marked - id else marked + id
                    }, liked = row.favorite, imageId = id) {}
            }
        }
    }
    if (pending) {
        BasicText(stringResource(R.string.ml_confirm), style = Type.Body)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GalleryAction(R.string.ml_cancel, Modifier.weight(1f), cancel, click = ::back)
            GalleryAction(R.string.ml_delete, Modifier.weight(1f)) { change("delete") }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (pages > 1) {
                GalleryAction(R.string.ml_prev, Modifier.weight(1f)) { page = (page + pages - 1) % pages }
                GalleryAction(R.string.ml_next, Modifier.weight(1f)) { page = (page + 1) % pages }
            }
            if (rows.isNotEmpty()) GalleryAction(if (ids.isEmpty()) R.string.ml_all else R.string.ml_clear, Modifier.weight(1f)) {
                marked = if (ids.isEmpty()) rows.map { it.item.id }.toSet() else emptySet()
            }
            if (undo.isNotEmpty()) GalleryAction(R.string.ml_undo, Modifier.weight(1f)) { change("restore", undo) }
            GalleryAction(R.string.ml_cancel, Modifier.weight(1f), click = close)
        }
        BasicText("${page.coerceAtMost(pages - 1) + 1} / $pages    ·    " +
            stringResource(R.string.ml_selected) + " ${ids.size} / ${rows.size}", style = Type.Callout)
        if (ids.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (filter == Filter.Trash) GalleryAction(R.string.ml_restore, Modifier.weight(1f)) { change("restore") }
            else {
                val liked = selection.all { it.favorite }
                GalleryAction(if (liked) R.string.ml_unlike else R.string.ml_like, Modifier.weight(1f)) {
                    change(if (liked) "unlike" else "like")
                }
                GalleryAction(R.string.ml_removewall, Modifier.weight(1.14f)) { change("removeWall") }
                GalleryAction(R.string.ml_removesaver, Modifier.weight(1.14f)) { change("removeSaver") }
                GalleryAction(R.string.ml_both, Modifier.weight(1f)) { change("both") }
                GalleryAction(R.string.ml_delete, Modifier.weight(.8f)) { pending = true }
            }
        }
    }
}
