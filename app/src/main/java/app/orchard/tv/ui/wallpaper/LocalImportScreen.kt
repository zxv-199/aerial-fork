package app.orchard.tv.ui.wallpaper

import android.media.MediaMetadataRetriever
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.actionFace
import app.orchard.tv.ui.control.floatingSurface
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.GalleryImport
import app.orchard.tv.wallpaper.LocalMedia
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The TV's own folders, browsed on the TV: pictures become wallpapers, films become the videos that
 * play or sleep behind Home, in the same places the phone page fills. Everything picked is copied
 * into the app's own storage, as a stick is not there the next morning.
 */
@Composable
fun LocalImportScreen(onDismiss: () -> Unit, saver: Boolean, onAdded: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(LocalMedia.granted(context)) }
    var dir by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    // Android 10 and earlier ask in the app's own dialog; 11 and later in the system's own screen.
    val askLegacy = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted = LocalMedia.granted(context) }

    BackHandler(onBack = onDismiss)

    // Granted in the system's own screen, the picker comes back to a TV that may open its folders.
    LaunchedEffect(Unit) {
        while (!granted) {
            withContext(Dispatchers.IO) { Thread.sleep(600) }
            granted = LocalMedia.granted(context)
        }
    }

    val entries by produceState(emptyList<File>(), dir, granted) {
        value = withContext(Dispatchers.IO) {
            if (!granted) emptyList()
            else {
                val here = dir
                if (here == null) LocalMedia.roots(context)
                else (here.listFiles() ?: emptyArray()).filter { LocalMedia.shows(it) }
                    .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            }
        }
    }

    // Folders first, then the pictures and films; the parent first of all inside a folder.
    val cells = remember(entries, dir) {
        buildList {
            val here = dir
            if (here != null) add(Cell.Up(here.parentFile))
            entries.forEach { add(if (it.isDirectory) Cell.Folder(it) else Cell.Media(it)) }
        }
    }

    val first = remember { FocusRequester() }
    LaunchedEffect(cells) {
        kotlinx.coroutines.delay(60)
        runCatching { first.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Panel)
            .padding(TvUi.inset)
            .floatingSurface()
            .consumeTaps()
            .padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = TvUi.gutter),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(R.string.li_title), style = Type.LargeTitle)
                Spacer(Modifier.width(24.dp))
                BasicText(
                    dir?.absolutePath ?: stringResource(R.string.li_roots),
                    style = Type.Caption.copy(color = Palette.TertiaryLabel),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(24.dp))
                BasicText(
                    (busy ?: note) ?: stringResource(R.string.li_hint),
                    style = Type.Caption.copy(color = Palette.SecondaryLabel),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(18.dp))

            if (!granted) {
                BasicText(stringResource(R.string.li_need_access), style = Type.Body.copy(color = Palette.SecondaryLabel))
                Spacer(Modifier.height(16.dp))
                Pressable(
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= 30) {
                            runCatching { context.startActivity(LocalMedia.grantIntent(context)) }
                        } else {
                            askLegacy.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                        note = null
                    },
                    focusRequester = first,
                ) { state ->
                    val face = actionFace(state.focused)
                    Row(face.paint(Modifier).padding(horizontal = TvUi.inset, vertical = TvUi.gutter)) {
                        BasicText(stringResource(R.string.li_grant), style = Type.Body.copy(color = face.ink))
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = rememberLazyGridState(),
                    horizontalArrangement = Arrangement.spacedBy(TvUi.inset),
                    verticalArrangement = Arrangement.spacedBy(TvUi.inset),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(cells, key = { it.key }) { cell ->
                        LocalCell(
                            cell = cell,
                            focusRequester = if (cell === cells.firstOrNull()) first else null,
                            onOpen = { target -> dir = target },
                            onImport = { file ->
                                if (busy != null) return@LocalCell
                                busy = file.name
                                note = null
                                scope.launch {
                                    val result = importMedia(context, asWallpaper = !saver) {
                                        GalleryImport.fromFile(context, file, asWallpaper = !saver)
                                    }
                                    busy = null
                                    note = result.text
                                    // Taken: back to the wallpapers, where it now is, rather than
                                    // left standing in the folders.
                                    if (result.ok) {
                                        result.id?.let(onAdded)
                                        android.widget.Toast.makeText(context, result.text, android.widget.Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private sealed class Cell(val key: String) {
    class Up(parent: File?) : Cell("up:" + (parent?.absolutePath ?: "")) {
        val target: File? = parent
    }

    class Folder(val file: File) : Cell("dir:" + file.absolutePath)

    class Media(val file: File) : Cell("file:" + file.absolutePath)
}

@Composable
private fun LocalCell(
    cell: Cell,
    focusRequester: FocusRequester?,
    onOpen: (File?) -> Unit,
    onImport: (File) -> Unit,
) {
    val context = LocalContext.current
    val image = when (cell) {
        is Cell.Media -> produceState<ImageBitmap?>(null, cell.key) {
            value = withContext(Dispatchers.IO) { thumbOf(cell.file) }
        }.value
        else -> null
    }
    val title = when (cell) {
        is Cell.Up -> stringResource(R.string.li_up)
        is Cell.Folder -> cell.file.name
        is Cell.Media -> cell.file.name
    }
    val sub = when (cell) {
        is Cell.Up -> ""
        is Cell.Folder -> ""
        is Cell.Media -> LocalMedia.readableSize(cell.file.length())
    }
    Pressable(
        onClick = {
            when (cell) {
                is Cell.Up -> onOpen(cell.target)
                is Cell.Folder -> onOpen(cell.file)
                is Cell.Media -> onImport(cell.file)
            }
        },
        focusRequester = focusRequester,
        focusedScale = TvUi.buttonScale,
        label = title,
    ) { state ->
        val shape = RoundedCornerShape(TvUi.control)
        Column(Modifier.width(240.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(135.dp)
                    .clip(shape)
                    .background(Palette.Fill)
                    .border(if (state.focused) 3.dp else TvUi.hairline,
                        if (state.focused) Palette.Accent else Palette.Hairline, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    BasicText(
                        when (cell) {
                            is Cell.Up -> stringResource(R.string.li_up)
                            is Cell.Folder -> stringResource(R.string.li_folder)
                            else -> stringResource(R.string.li_video)
                        },
                        style = Type.Body.copy(color = Palette.SecondaryLabel),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                title,
                style = Type.Callout.copy(color = if (state.focused) Palette.Accent else Palette.Label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub.isNotEmpty()) BasicText(sub, style = Type.Caption.copy(color = Palette.TertiaryLabel), maxLines = 1)
        }
    }
}

/** A small picture for the cell: the picture itself, or the film's first frame. */
private fun thumbOf(file: File): ImageBitmap? = runCatching {
    if (LocalMedia.isVideo(file)) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.getFrameAtTime(0)
        } finally {
            runCatching { retriever.release() }
        }?.let {
            val scaled = if (it.width > 480) {
                android.graphics.Bitmap.createScaledBitmap(it, 480, (it.height * 480f / it.width).toInt().coerceAtLeast(1), true)
            } else it
            scaled.asImageBitmap()
        }
    } else {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 480) sample *= 2
        android.graphics.BitmapFactory.decodeFile(
            file.absolutePath,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
        )?.asImageBitmap()
    }
}.getOrNull()

/** What came of one pick: taken (the picker then closes) or not, and the line to say. */
internal class Imported(val ok: Boolean, val text: String, val id: String? = null)

/** A word for a film whose bitrate may stutter behind Home; empty when it is fine. */
internal fun bitrateWarning(file: File): String {
    val bps = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(0L)
    if (bps <= LocalMedia.BUSY_VIDEO_BPS) return ""
    val mbps = bps / 1_000_000
    return if (java.util.Locale.getDefault().language == "zh") "（码率约 ${mbps}Mbps，可能卡顿）"
    else " (about ${mbps} Mbps, may stutter)"
}
