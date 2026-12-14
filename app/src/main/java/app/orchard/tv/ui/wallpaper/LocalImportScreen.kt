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
import app.orchard.tv.wallpaper.LocalMedia
import app.orchard.tv.wallpaper.ScreensaverVideos
import app.orchard.tv.wallpaper.Wallpapers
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
fun LocalImportScreen(onDismiss: () -> Unit, saver: Boolean = false) {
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
                                    val result = if (saver) importSaver(context) {
                                        app.orchard.tv.wallpaper.SaverImport.fromFile(context, file)
                                    } else withContext(Dispatchers.IO) { importFile(context, file) }
                                    busy = null
                                    note = result.text
                                    // Taken: back to the wallpapers, where it now is, rather than
                                    // left standing in the folders.
                                    if (result.ok) {
                                        if (saver) android.widget.Toast.makeText(context, result.text, android.widget.Toast.LENGTH_SHORT).show()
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
internal class Imported(val ok: Boolean, val text: String)

/** Copies one picture or film into the app, where the wallpapers and the films already live. */
private suspend fun importFile(context: android.content.Context, file: File): Imported {
    val zh = java.util.Locale.getDefault().language == "zh"
    if (LocalMedia.isImage(file)) {
        val id = Wallpapers.addPhoto(file.inputStream())
        return if (id != null) {
            Imported(true, if (zh) "已作为壁纸加入：${file.name}" else "Added as a wallpaper: ${file.name}")
        } else {
            Imported(false, if (zh) "这张图片读不了：${file.name}" else "Could not read that picture: ${file.name}")
        }
    }
    if (file.length() > LocalMedia.MAX_VIDEO_BYTES) {
        return Imported(
            false,
            if (zh) {
                "视频超过 ${LocalMedia.readableSize(LocalMedia.MAX_VIDEO_BYTES)}，没有导入：${file.name}"
            } else {
                "Larger than ${LocalMedia.readableSize(LocalMedia.MAX_VIDEO_BYTES)}, not taken: ${file.name}"
            },
        )
    }
    val cache = File(context.cacheDir, "local-import-" + System.currentTimeMillis() + "." + file.extension)
    return try {
        file.inputStream().use { input -> cache.outputStream().use { input.copyTo(it) } }
        val video = ScreensaverVideos.add(context, cache, file.name)
        if (video == null) {
            Imported(false, if (zh) "这段视频读不了，没有导入：${file.name}" else "Could not read that film: ${file.name}")
        } else {
            Wallpapers.videosChanged()
            // The film just taken is the one now behind Home: the picker closes onto it, not onto
            // whatever was there before.
            Wallpapers.select(Wallpapers.VIDEO_PREFIX + video.id)
            val busyLine = bitrateWarning(context, video.file)
            Imported(
                true,
                if (zh) "已作为视频壁纸加入：${video.name}$busyLine" else "Added as a video wallpaper: ${video.name}$busyLine",
            )
        }
    } finally {
        cache.delete()
    }
}

/** A word for a film whose bitrate may stutter behind Home; empty when it is fine. */
private fun bitrateWarning(context: android.content.Context, file: File): String {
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

/**
 * One picture or film from the system picker (a URI), taken in where the folders' own pick is:
 * pictures become wallpapers through the same [Wallpapers.addPhoto], films are copied to the cache
 * first, as a film picked in a folder is. Nothing is kept from the URI itself: what the picker
 * lends us is read once, here, and the file goes into the app's own storage.
 */
internal suspend fun importPicked(context: android.content.Context, uri: android.net.Uri): Imported {
    val zh = java.util.Locale.getDefault().language == "zh"
    val resolver = context.contentResolver
    var name = "import"
    var size = -1L
    runCatching {
        resolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (n >= 0) c.getString(n)?.let { name = it }
                val s = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
            }
        }
    }
    val mime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
    val leaf = name.substringAfterLast('/')
    if (mime.startsWith("image/") || LocalMedia.isImage(File(leaf))) {
        val read = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: return Imported(false, if (zh) "这个文件读不了：$name" else "Could not read that file: $name")
        val id = read.use { Wallpapers.addPhoto(it) }
        return if (id != null) {
            Imported(true, if (zh) "已作为壁纸加入：$name" else "Added as a wallpaper: $name")
        } else {
            Imported(false, if (zh) "这张图片读不了：$name" else "Could not read that picture: $name")
        }
    }
    val tooBig = if (zh) {
        "视频超过 ${LocalMedia.readableSize(LocalMedia.MAX_VIDEO_BYTES)}，没有导入：$name"
    } else {
        "Larger than ${LocalMedia.readableSize(LocalMedia.MAX_VIDEO_BYTES)}, not taken: $name"
    }
    if (size > LocalMedia.MAX_VIDEO_BYTES) return Imported(false, tooBig)
    val ext = leaf.substringAfterLast('.', "").ifEmpty { mime.substringAfter('/', "mp4") }
    val cache = File(context.cacheDir, "picked-" + System.currentTimeMillis() + "." + ext)
    return try {
        val input = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: return Imported(false, if (zh) "这个文件读不了：$name" else "Could not read that file: $name")
        input.use { i -> cache.outputStream().use { i.copyTo(it) } }
        if (cache.length() > LocalMedia.MAX_VIDEO_BYTES) return Imported(false, tooBig)
        val video = ScreensaverVideos.add(context, cache, name)
        if (video == null) {
            Imported(false, if (zh) "这段视频读不了，没有导入：$name" else "Could not read that film: $name")
        } else {
            Wallpapers.videosChanged()
            Wallpapers.select(Wallpapers.VIDEO_PREFIX + video.id)
            val busyLine = bitrateWarning(context, video.file)
            Imported(
                true,
                if (zh) "已作为视频壁纸加入：${video.name}$busyLine" else "Added as a video wallpaper: ${video.name}$busyLine",
            )
        }
    } finally {
        cache.delete()
    }
}
