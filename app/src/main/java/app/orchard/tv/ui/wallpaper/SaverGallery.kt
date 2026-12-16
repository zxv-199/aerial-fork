package app.orchard.tv.ui.wallpaper

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import app.orchard.tv.ui.components.LocalControlsFocusable
import app.orchard.tv.ui.control.actionFace
import app.orchard.tv.ui.control.editionPanel
import app.orchard.tv.ui.control.controlSurface
import app.orchard.tv.ui.home.ClockDigits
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.controlAccent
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val ScreensaverMode.title: Int get() = when (this) {
    ScreensaverMode.Clock -> R.string.ss_clock
    ScreensaverMode.Aerial -> R.string.ss_aerial
    ScreensaverMode.Photos -> R.string.ss_photos
    ScreensaverMode.Videos -> R.string.ss_videos
    ScreensaverMode.Sleep -> R.string.ss_sleep
    ScreensaverMode.System -> R.string.ss_system
}

private enum class Shelf(val label: Int) {
    Photos(R.string.ss_photos), Videos(R.string.ss_videos), Clock(R.string.ss_clock), Favorites(R.string.sg_likes)
}

private enum class Dialog { Playback, Advanced, Add, Delete, Full }

private fun SaverPlan.shelf(): Shelf = when (mode ?: Wallpapers.followingMode()) {
    ScreensaverMode.Videos -> Shelf.Videos
    ScreensaverMode.Clock -> Shelf.Clock
    else -> Shelf.Photos
}

@Composable
internal fun GalleryAction(
    title: Int, modifier: Modifier, target: FocusRequester? = null,
    selected: Boolean = false, primary: Boolean = false, glyph: Glyph? = null, click: () -> Unit,
) {
    Pressable(click, modifier.height(37.dp).semantics { this.selected = selected },
        focusRequester = target, focusedScale = TvUi.buttonScale) { state ->
        val face = actionFace(state.focused, selected, primary = primary)
        Box(face.paint(Modifier.matchParentSize(), RoundedCornerShape(13.dp)))
        Row(Modifier.align(Alignment.Center).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) GlyphIcon(glyph, face.ink, 16.dp)
            BasicText(stringResource(title), style = Type.Headline.copy(color = face.ink, fontSize = 14.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun GallerySources(first: FocusRequester, hint: Int, local: () -> Unit, online: () -> Unit) {
    var manager by remember { mutableStateOf(false) }
    val open = remember { FocusRequester() }
    var returning by remember { mutableStateOf(false) }
    if (manager) {
        MediaManager(first) { manager = false; returning = true }
        return
    }
    LaunchedEffect(returning) {
        if (returning) { withFrameNanos { }; open.requestFocus(); returning = false }
    }
    BasicText(stringResource(R.string.sg_add), style = Type.Title)
    BasicText(stringResource(hint), style = Type.Body)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GalleryAction(R.string.ml_library, Modifier.weight(1f), open) { manager = true }
        GalleryAction(R.string.sg_local, Modifier.weight(1f), first, glyph = Glyph.Usb, click = local)
        GalleryAction(R.string.sg_online, Modifier.weight(1f), glyph = Glyph.Globe, click = online)
    }
}

@Composable
internal fun GalleryImage(id: String, modifier: Modifier) = key(id, Wallpapers.cropRevision,
    if (id == Wallpapers.LATEST_DAILY) Wallpapers.pictureVersion else 0,
) {
    val image by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) { Wallpapers.thumbnail(id)?.asImageBitmap() }
    }
    image?.let { Image(it, null, modifier, contentScale = ContentScale.Crop) }
}

@Composable
internal fun SaverGallery(
    imported: String?, consumed: () -> Unit, active: Boolean,
    browse: () -> Unit, fromLink: () -> Unit, close: () -> Unit,
) {
    val focus = remember { GalleryFocus() }
    var importedCard by remember { mutableStateOf<String?>(null) }
    var navigating by remember { mutableStateOf(false) }
    val initial = remember { SaverPlan.current() }
    var draft by remember { mutableStateOf(initial) }
    var shelf by remember { mutableStateOf(initial.shelf()) }
    val catalog = Wallpapers.items
    val favorites = draft.options.favorites
    val library = remember(catalog) { catalog.filter { it.isSaverMedia } }
    val tiles = remember(shelf, library, favorites) {
        library.filter { item -> when (shelf) {
            Shelf.Photos -> item.kind == WallpaperKind.Photo
            Shelf.Videos -> item.kind == WallpaperKind.Video
            Shelf.Favorites -> item.id in favorites
            else -> false
        } }
    }
    val context = LocalContext.current
    val now by rememberNow()
    val tabs = remember { Shelf.entries.associateWith { FocusRequester() } }
    val playback = remember { FocusRequester() }
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val positions = remember { mutableStateMapOf<Shelf, String>() }
    val hovered = positions[shelf] ?: tiles.firstOrNull { it.id in draft.picks }?.id
    var dial by remember(shelf) { mutableIntStateOf(
        draft.options.face.takeIf { value -> clockFaces.any { it.first == value } } ?: clockFaces.first().first
    ) }
    val item = tiles.find { it.id == hovered } ?: tiles.firstOrNull()
    val mode = when (shelf) {
        Shelf.Clock -> ScreensaverMode.Clock
        Shelf.Videos -> ScreensaverMode.Videos
        else -> if (item?.kind == WallpaperKind.Video) ScreensaverMode.Videos else ScreensaverMode.Photos
    }
    val canPreview = item != null || shelf == Shelf.Clock
    var enter by remember { mutableStateOf(false) }
    LaunchedEffect(enter) {
        if (enter) {
            if (canPreview && shelf != Shelf.Favorites) draft = draft.copy(mode = mode)
            focus.enter(canPreview, tabs.getValue(shelf))
            enter = false
        }
    }
    val checked = draft.mode == mode
    val browsing = dialog == null && active
    val poster = rememberGalleryImage(item, dialog == Dialog.Full, saver = true,
        active = active && (dialog == null || dialog == Dialog.Full))
    val design = Editions.current
    val surface = if (design.custom) Modifier.editionPanel(design, solid = true) else Modifier.controlSurface()
    val selectedMode = draft.mode
    val selectedLabel = stringResource(selectedMode?.title ?: R.string.sg_follow)
    val count = remember(catalog, draft.picks, selectedMode) {
        catalog.count { it.id in draft.picks && when (selectedMode) {
            ScreensaverMode.Photos -> it.kind == WallpaperKind.Photo || it.kind == WallpaperKind.Builtin
            ScreensaverMode.Videos -> it.kind == WallpaperKind.Video
            else -> false
        } }
    }
    var restore by remember { mutableStateOf<FocusRequester?>(null) }
    var deletion by remember { mutableStateOf<Wallpaper?>(null) }
    fun open(next: Dialog, from: FocusRequester) {
        restore = from
        dialog = next
    }
    fun back() {
        when (dialog) {
            Dialog.Advanced -> dialog = Dialog.Playback
            null -> focus.back(tabs.getValue(shelf), close)
            else -> dialog = null
        }
    }
    BackHandler(enabled = active, onBack = ::back)
    LaunchedEffect(browsing, imported) {
        if (!browsing) {
            navigating = false
            return@LaunchedEffect
        }
        if (navigating && imported == null) return@LaunchedEffect
        navigating = false
        val added = library.find { it.id == imported }
        if (added != null) {
            shelf = if (added.kind == WallpaperKind.Video) Shelf.Videos else Shelf.Photos
            positions[shelf] = added.id
            importedCard = added.id
            restore = focus.card
        }
        // A new import may be outside the previous row's viewport. Wait for its lazy item to attach.
        repeat(2) { withFrameNanos { } }
        val target = restore ?: tabs.getValue(shelf)
        if (!runCatching { target.requestFocus() }.getOrDefault(false)) tabs.getValue(shelf).requestFocus()
        restore = null
        navigating = true
        if (imported != null) consumed()
    }
    LaunchedEffect(catalog) { draft = draft.retained(catalog) }
    // Merge changes from the shared manager without discarding unsaved playback choices.
    val saved = SaverPlan.current()
    var previous by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) {
        val before = previous.options.favorites
        val after = saved.options.favorites
        draft = draft.copy(
            picks = draft.picks - (previous.picks - saved.picks) + (saved.picks - previous.picks),
            options = draft.options.copy(favorites = draft.options.favorites - (before - after) + (after - before)),
        ).retained(catalog)
        previous = saved
    }
    Box(Modifier.fillMaxSize().consumeTaps(), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalControlsFocusable provides browsing) {
            Column(Modifier.width(900.dp).height(488.dp).then(surface).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().then(focus.header), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicText(stringResource(R.string.sg_gallery), Modifier.weight(1f),
                        style = Type.Title.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Shelf.entries.forEach { tab ->
                        GalleryAction(tab.label, Modifier.width(if (tab == Shelf.Favorites) 121.dp else 97.dp)
                            .focusProperties { if (tab == shelf) down = if (canPreview) focus.card else focus.add }
                            .onFocusChanged { if (navigating && it.isFocused) shelf = tab }, tabs.getValue(tab), selected = shelf == tab) {
                            shelf = tab
                            enter = true
                        }
                    }
                    AddMediaButton(focus, canPreview) { open(Dialog.Add, focus.add) }
                    Pressable({ close() }, Modifier.size(37.dp).focusProperties {
                        down = if (canPreview) focus.full else playback
                    }, label = stringResource(R.string.wp_cancel)) { state ->
                        val face = actionFace(state.focused, false)
                        Box(face.paint(Modifier.matchParentSize(), CircleShape))
                        GlyphIcon(Glyph.Close, face.ink, 17.dp, Modifier.align(Alignment.Center))
                    }
                }
                val previewTitle = when {
                    shelf == Shelf.Clock -> stringResource(clockFaces.first { it.first == dial }.second)
                    item != null -> item.title
                    else -> stringResource(shelf.label)
                }
                val detail = when {
                    shelf == Shelf.Clock -> stringResource(R.string.ss_clock)
                    item != null -> stringResource(shelf.label) + "   ·   " + (tiles.indexOf(item) + 1) + " / " + tiles.size
                    shelf == Shelf.Favorites -> stringResource(R.string.sg_liked_empty)
                    else -> stringResource(R.string.sg_empty)
                }
                GalleryPreview(Modifier.weight(1f).fillMaxWidth(), previewTitle, detail, focus,
                    adjustments = {
                        GalleryAdjustments(focus, draft.options.light, draft.options.blur, saver = true) { light, blur ->
                            draft = draft.copy(options = draft.options.copy(light = light, blur = blur))
                        }
                    },
                    onFull = if (canPreview) ({ open(Dialog.Full, focus.full) }) else null,
                ) {
                    Box(Modifier.fillMaxSize().then(if (mode == ScreensaverMode.Clock) Modifier else Modifier.horizon(now))) {
                        if (canPreview && dialog != Dialog.Full) {
                            SaverStage(mode, item, draft.copy(options = draft.options.copy(face = dial)), now, browsing, poster)
                        } else if (!canPreview) {
                            GlyphIcon(if (shelf == Shelf.Favorites) Glyph.Heart else Glyph.Photo, Color.White, 38.dp,
                                Modifier.align(Alignment.Center))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(78.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    when (shelf) {
                        Shelf.Clock -> ClockFaceStrip(dial, paging = dialog == Dialog.Full) { face, label, card ->
                            GalleryTile(card.then(focus.tile)
                                .then(if (dial == face) Modifier.focusRequester(focus.card) else Modifier)
                                .onFocusChanged { if (navigating && it.isFocused) dial = face },
                                checked && draft.options.face == face, stringResource(label), click = {
                                    dial = face
                                    draft = draft.copy(mode = mode, options = draft.options.copy(face = face))
                                }) {
                                ClockDigits(timeText(now), face, Type.Title.copy(color = Color.White, fontSize = 24.sp),
                                    Modifier.align(Alignment.Center).padding(bottom = 17.dp), sample = true)
                            }
                        }
                        else -> {
                            if (tiles.isNotEmpty()) key(shelf, importedCard) {
                                val scroll = rememberLazyListState(tiles.indexOf(item).coerceAtLeast(0))
                                LaunchedEffect(dialog, item?.id) {
                                    if (dialog == Dialog.Full && item != null) scroll.scrollToItem(tiles.indexOf(item))
                                }
                                LazyRow(Modifier.weight(1f), state = scroll, horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(4.dp)) {
                                    itemsIndexed(tiles, key = { _, m -> m.id }) { _, tile ->
                                        GalleryTile(Modifier.width(128.dp).then(focus.tile)
                                            .then(if (tile.id == item?.id) Modifier.focusRequester(focus.card) else Modifier)
                                            .onFocusChanged { if (navigating && it.isFocused) positions[shelf] = tile.id },
                                            tile.id in draft.picks && draft.mode == if (tile.kind == WallpaperKind.Video)
                                                ScreensaverMode.Videos else ScreensaverMode.Photos,
                                            tile.title, click = { positions[shelf] = tile.id; draft = draft.toggleMedia(tile) },
                                            liked = tile.id in favorites, imageId = tile.id) {
                                            if (tile.kind == WallpaperKind.Video)
                                                GlyphIcon(Glyph.Play, Color.White, 18.dp, Modifier.align(Alignment.Center))
                                        }
                                    }
                                }
                            } else Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (item != null) GalleryAction(if (item.id in favorites) R.string.ml_unlike else R.string.ml_like,
                        Modifier.width(114.dp), selected = item.id in favorites,
                        glyph = Glyph.Heart) {
                        draft = draft.favorite(item.id)
                        if (shelf == Shelf.Favorites && favorites.size == 1) tabs.getValue(shelf).requestFocus()
                    }
                    if (item != null && Wallpapers.canRemoveFromSaver(item)) {
                        GalleryAction(R.string.wp_remove, Modifier.width(90.dp), glyph = Glyph.Trash) {
                            deletion = item
                            open(Dialog.Delete, tabs.getValue(shelf))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        BasicText(stringResource(R.string.sg_mode) + "  ·  " + selectedLabel +
                            if (count > 0) "  ·  $count" else if (selectedMode == ScreensaverMode.Photos ||
                                selectedMode == ScreensaverMode.Videos) "  ·  " + stringResource(R.string.sg_all) else "",
                            style = Type.Headline.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(stringResource(R.string.wg_controls), style = Type.Callout.copy(color = Palette.SecondaryLabel),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    GalleryAction(R.string.sg_playback, Modifier.width(132.dp)
                        .focusProperties { if (canPreview) up = focus.full }, playback, glyph = Glyph.Switches) {
                        open(Dialog.Playback, playback)
                    }
                    GalleryAction(R.string.sg_apply, Modifier.width(127.dp)
                        .focusProperties { if (canPreview) up = focus.card }, focus.apply, primary = true) {
                        Wallpapers.applySaver(draft)
                        close()
                    }
                }
            }
        }
        val page = dialog
        if (page == Dialog.Full) {
            val clock = shelf == Shelf.Clock
            // Read the live position on each event, even if more keys arrive before recomposition.
            fun pageIndex() = if (clock) clockFaces.indexOfFirst { it.first == dial }
                else tiles.indexOfFirst { it.id == (positions[shelf] ?: item?.id) }
            val size = if (clock) clockFaces.size else tiles.size
            val index = pageIndex()
            Pressable(::back, Modifier.fillMaxSize().then(if (clock) Modifier else Modifier.horizon(now)),
                focusRequester = fullScreenFocus(), focusedScale = 1f,
                onKey = { event -> event.browseMedia(pageIndex(), size) { next ->
                    if (clock) dial = clockFaces[next].first else positions[shelf] = tiles[next].id
                } }) {
                SaverStage(mode, item, draft.copy(options = draft.options.copy(face = dial)), now, active, poster, full = true)
                GalleryPageHint(if (clock && index >= 0) stringResource(clockFaces[index].second) else item?.title.orEmpty(), index, size)
            }
        } else if (page != null) {
            val first = remember(page) { FocusRequester() }
            LaunchedEffect(page, active) { if (active) { withFrameNanos { }; first.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.54f)).consumeTaps(), contentAlignment = Alignment.Center) {
                Column(Modifier.width(696.dp).floatingSurface().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    when (page) {
                        Dialog.Add -> GallerySources(first, R.string.sg_library,
                            local = { dialog = null; browse() },
                            online = { dialog = null; fromLink() },
                        )
                        Dialog.Delete -> {
                            BasicText(stringResource(R.string.sg_delete), style = Type.Title)
                            val target = deletion
                            BasicText(target?.title.orEmpty(), style = Type.Body)
                            BasicText(stringResource(R.string.ml_confirm), style = Type.Callout)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GalleryAction(R.string.wp_cancel, Modifier.weight(1f), first, click = ::back)
                                GalleryAction(R.string.wp_remove, Modifier.weight(1f)) {
                                    if (target != null && Wallpapers.canRemoveFromSaver(target)) {
                                        Wallpapers.changeMedia(setOf(target.id), "delete")
                                    }
                                    deletion = null
                                    back()
                                }
                            }
                        }
                        Dialog.Playback, Dialog.Advanced -> SaverControls(draft, { draft = it }, page == Dialog.Advanced, first,
                            advanced = { dialog = Dialog.Advanced }, back = ::back)
                        Dialog.Full -> Unit
                    }
                }
            }
        }
    }
}

@Composable
internal fun fullScreenFocus(): FocusRequester {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    return focus
}

@Composable
internal fun GalleryTile(
    modifier: Modifier, checked: Boolean, title: String, click: () -> Unit, liked: Boolean = false, imageId: String? = null,
    remove: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit,
) {
    val accent = if (Palette.lightPanels) Color(0xff0067f0) else controlAccent()
    var held by remember { mutableStateOf(false) }
    Pressable(click, modifier.height(70.dp).semantics { selected = checked }, focusedScale = 1.055f,
        label = title, onLongPress = remove, onKey = { event ->
            val key = event.nativeKeyEvent
            when {
                remove == null -> false
                key.keyCode == android.view.KeyEvent.KEYCODE_MENU -> {
                    if (key.action == android.view.KeyEvent.ACTION_UP) remove()
                    true
                }
                !event.isSelect() -> false
                key.action == android.view.KeyEvent.ACTION_DOWN -> {
                    if (key.repeatCount == 0) held = false
                    if (!held && key.eventTime - key.downTime >= 500) {
                        held = true
                        remove()
                    }
                    held
                }
                else -> held
            }
        }) { state ->
        val shape = RoundedCornerShape(13.dp)
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xff132139))) {
            if (imageId != null) GalleryImage(imageId, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xaa020513)))))
            content()
            BasicText(title, Modifier.align(Alignment.BottomCenter).padding(horizontal = 7.dp, vertical = 4.dp),
                style = Type.Callout.copy(color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (checked) GlyphIcon(Glyph.Check, Color.White, 16.dp, Modifier.align(Alignment.TopEnd)
                .padding(4.dp).background(Color(0xff1672de), CircleShape).padding(2.dp))
            if (liked) GlyphIcon(Glyph.Heart, Color.White, 14.dp, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        if (state.focused) Box(Modifier.matchParentSize().padding(3.dp)
            .border(1.5.dp, Color.White, RoundedCornerShape(10.dp)))
        Box(Modifier.matchParentSize().border(if (state.focused) 3.dp else 1.dp,
            if (state.focused) accent else Palette.Hairline, shape))
    }
}
