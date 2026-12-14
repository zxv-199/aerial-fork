package app.orchard.tv.ui.wallpaper

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings as Settings
import app.orchard.tv.settings.Editions
import app.orchard.tv.ui.components.*
import app.orchard.tv.ui.control.*
import app.orchard.tv.ui.theme.*
import app.orchard.tv.wallpaper.*

private enum class Album(val label: Int) {
    Featured(R.string.sg_featured), Daily(R.string.wp_daily_latest), Photos(R.string.ss_photos),
    Videos(R.string.ss_videos), More(R.string.wg_other)
}

private val Wallpaper.album get() = when (kind) {
    WallpaperKind.Live, WallpaperKind.Video -> Album.Videos
    WallpaperKind.Photo -> Album.Photos
    WallpaperKind.Daily -> Album.Daily
    WallpaperKind.Builtin -> Album.Featured
    else -> Album.More
}

private val Wallpaper.removable get() = !saverOnly && when (kind) {
    WallpaperKind.Photo -> id != Wallpapers.ROTATE_PHOTOS
    WallpaperKind.Video -> id != Wallpapers.VIDEOS
    else -> false
}

private data class DisplayDraft(
    val sharp: Boolean = Settings.sharpBackdrop,
    val play: Boolean = Settings.wallpaperAlwaysMoves,
    val interval: Int = Settings.photoMinutes,
    val frame: Int = Settings.filmFrame,
) {
    fun commit(id: String) {
        if (sharp != Settings.sharpBackdrop) Settings.chooseSharpBackdrop(sharp)
        if (play != Settings.wallpaperAlwaysMoves) Settings.chooseWallpaperAlwaysMoves(play)
        if (frame != Settings.filmFrame) Settings.chooseFilmFrame(frame)
        if (interval != Settings.photoMinutes) Settings.choosePhotoMinutes(interval)
        if (id != Wallpapers.selectedId) Wallpapers.select(id)
        else if (id == Wallpapers.ROTATE_PHOTOS) Wallpapers.rotateIfDue()
    }
}

@Composable
private fun desktopCatalog(): List<Wallpaper> {
    val daily = stringResource(R.string.wp_daily_latest)
    val rotate = stringResource(R.string.wp_photos_rotate)
    val films = stringResource(R.string.wp_videos_rotate)
    val covers = Editions.current.covers
    val selected = Wallpapers.selectedId
    return remember(Wallpapers.items, selected, covers, daily, rotate, films) {
        val pool = Wallpapers.desktopItems()
        buildList {
            val curated = covers.map { it.id }
            addAll(pool.filter { it.kind == WallpaperKind.Builtin &&
                (it.isSaverMedia || it.id == selected) }.sortedByDescending { it.id in curated })
            if (pool.any { it.album == Album.Daily } || selected == Wallpapers.LATEST_DAILY)
                add(Wallpaper(Wallpapers.LATEST_DAILY, WallpaperKind.Daily, daily))
            addAll(pool.filter { it.album == Album.Daily })
            val photos = pool.filter { it.album == Album.Photos }
            if (photos.size > 1 || selected == Wallpapers.ROTATE_PHOTOS)
                add(Wallpaper(Wallpapers.ROTATE_PHOTOS, WallpaperKind.Photo, rotate))
            addAll(photos)
            val videos = pool.filter { it.kind == WallpaperKind.Video && it.id != Wallpapers.VIDEOS }
            if (videos.size > 1 || selected == Wallpapers.VIDEOS)
                add(Wallpaper(Wallpapers.VIDEOS, WallpaperKind.Video, films))
            addAll(videos)
            addAll(pool.filter { it.kind == WallpaperKind.Live || it.album == Album.More })
        }
    }
}

@Composable
internal fun WallpaperSummary(first: FocusRequester, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(106.dp).clip(RoundedCornerShape(18.dp)).background(Palette.Card)) {
            GalleryImage(Wallpapers.selectedId, Modifier.fillMaxSize())
        }
        GalleryAction(R.string.clock_edit, Modifier.fillMaxWidth(), first, primary = true, click = open)
    }
}

@Composable
internal fun WallpaperGallery(
    imported: String?, consumed: () -> Unit, active: Boolean, anchor: String?, rememberAnchor: (String) -> Unit,
    onRemove: (Wallpaper) -> Unit, browse: () -> Unit, fromLink: () -> Unit, close: () -> Unit,
) {
    val add = remember { FocusRequester() }
    var adding by remember { mutableStateOf(false) }
    var importedCard by remember { mutableStateOf<String?>(null) }
    var navigating by remember { mutableStateOf(false) }
    val catalog = desktopCatalog()
    val current = Wallpapers.selectedId
    val original = remember { catalog.find { it.id == anchor } ?: catalog.find { it.id == current } }
    var album by remember { mutableStateOf(original?.album ?: Album.Featured) }
    var chosen by remember { mutableStateOf(current) }
    val positions = remember { mutableStateMapOf<Album, String>() }
    val selected = catalog.find { it.id == chosen } ?: catalog.find { it.id == current }
    val cards = remember(album, catalog) { catalog.filter { it.album == album } }
    val id = positions[album] ?: original?.id
    val item = cards.find { it.id == id } ?: cards.find { it.id == chosen } ?: cards.firstOrNull()
    val design = Editions.current
    val full = remember { FocusRequester() }
    val settings = remember { FocusRequester() }
    val firstCard = remember { FocusRequester() }
    val tabs = remember { Album.entries.associateWith { FocusRequester() } }
    val surface = if (design.custom) Modifier.editionPanel(design, solid = true) else Modifier.controlSurface()
    var expanded by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    var display by remember { mutableStateOf(DisplayDraft()) }
    var restore by remember { mutableStateOf<FocusRequester?>(null) }
    val browsing = active && !expanded && !controls && !adding
    val poster = rememberGalleryImage(item, expanded, saver = false, active = active && !controls)
    LaunchedEffect(catalog) {
        if (selected?.id != chosen) chosen = current
    }
    LaunchedEffect(browsing, imported) {
        if (!browsing) {
            navigating = false
            return@LaunchedEffect
        }
        if (navigating && imported == null) return@LaunchedEffect
        navigating = false
        val added = catalog.find { it.id == imported }
        if (added != null) {
            album = added.album
            positions[added.album] = added.id
            rememberAnchor(added.id)
            importedCard = added.id
            restore = firstCard
        }
        repeat(2) { withFrameNanos { } }
        val dest = restore ?: firstCard
        if (!runCatching { dest.requestFocus() }.getOrDefault(false)) tabs.getValue(album).requestFocus()
        restore = null
        navigating = true
        if (imported != null) consumed()
    }
    BackHandler(enabled = active) {
        when {
            adding -> adding = false
            controls -> controls = false
            expanded -> expanded = false
            else -> close()
        }
    }
    Box(Modifier.fillMaxSize().consumeTaps(), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalControlsFocusable provides browsing) {
            Column(Modifier.width(900.dp).height(488.dp).then(surface).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicText(stringResource(R.string.wg_title), Modifier.weight(1f),
                        style = Type.Title.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Album.entries.forEach { tab ->
                        GalleryAction(tab.label, Modifier.width(if (tab == Album.Daily) 133.dp else 97.dp)
                            .onFocusChanged { if (navigating && it.isFocused) album = tab }, tabs.getValue(tab), selected = tab == album) {
                            album = tab
                            if (cards.isEmpty()) add.requestFocus() else runCatching { firstCard.requestFocus() }
                        }
                    }
                    GalleryAction(R.string.wp_cancel, Modifier.width(88.dp), click = close)
                }
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(Palette.Card)) {
                    if (item != null && !expanded) WallpaperStage(item, poster, browsing, false)
                    else BasicText(stringResource(R.string.wg_empty), Modifier.align(Alignment.Center), style = Type.Body)
                }
                Row(Modifier.fillMaxWidth().height(78.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cards.isNotEmpty()) key(album, importedCard) {
                        val scroll = rememberLazyListState(cards.indexOf(item).coerceAtLeast(0))
                        LazyRow(Modifier.weight(1f), state = scroll, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(4.dp)) {
                            items(cards, key = { it.id }) { card ->
                                GalleryTile(Modifier.width(128.dp)
                                    .then(if (card.id == item?.id) Modifier.focusRequester(firstCard) else Modifier)
                                    .onFocusChanged {
                                        if (navigating && it.isFocused) {
                                            positions[album] = card.id
                                            rememberAnchor(card.id)
                                        }
                                    }, selected?.id == card.id, card.title, click = {
                                        positions[album] = card.id
                                        rememberAnchor(card.id)
                                        chosen = card.id
                                    }, imageId = card.id, remove = if (card.removable) ({ onRemove(card) }) else null) {
                                    if (card.album == Album.Videos || card.kind == WallpaperKind.Source)
                                        GlyphIcon(if (card.kind == WallpaperKind.Source) Glyph.Hdmi else Glyph.Play,
                                            Color.White, 18.dp, Modifier.align(Alignment.Center))
                                }
                            }
                        }
                    } else Spacer(Modifier.weight(1f))
                    GalleryAction(R.string.sg_add, Modifier.width(137.dp), add, glyph = Glyph.Download) {
                        restore = add
                        adding = true
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (item?.removable == true) GalleryAction(R.string.wp_remove, Modifier.width(94.dp), glyph = Glyph.Trash) {
                        onRemove(item)
                    }
                    Column(Modifier.weight(1f)) {
                        BasicText(stringResource(R.string.sg_mode) + "  ·  " + selected?.title.orEmpty(),
                            style = Type.Headline.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(stringResource(R.string.wg_hint), style = Type.Callout.copy(color = Palette.SecondaryLabel),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    GalleryAction(R.string.wg_view, Modifier.width(132.dp), settings, glyph = Glyph.Switches) {
                        restore = settings
                        controls = true
                    }
                    if (item != null) GalleryAction(R.string.sg_preview, Modifier.width(134.dp), full, glyph = Glyph.Play) {
                        restore = full
                        expanded = true
                    }
                    GalleryAction(R.string.wg_apply, Modifier.width(134.dp), primary = true) {
                        display.commit(selected?.id ?: current)
                        close()
                    }
                }
            }
        }
        if (expanded && item != null) {
            Pressable({ expanded = false }, Modifier.fillMaxSize().background(Palette.Card),
                focusRequester = fullScreenFocus(), focusedScale = 1f) { WallpaperStage(item, poster, active, true) }
        }
        if (adding) {
            val first = remember { FocusRequester() }
            LaunchedEffect(active) { if (active) { withFrameNanos { }; first.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.54f)).consumeTaps(), contentAlignment = Alignment.Center) {
                Column(Modifier.width(696.dp).floatingSurface().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    GallerySources(first, R.string.wg_library,
                        local = { adding = false; browse() },
                        online = { adding = false; fromLink() },
                    )
                }
            }
        }
        if (controls) DisplayControls(selected, display, { display = it }) { controls = false }
    }
}

@Composable
private fun DisplayControls(pick: Wallpaper?, draft: DisplayDraft, change: (DisplayDraft) -> Unit, close: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.54f)).consumeTaps(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(696.dp).floatingSurface().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(R.string.wg_view), Modifier.weight(1f), style = Type.Title)
                GalleryAction(R.string.wg_close, Modifier.width(180.dp), fullScreenFocus(), glyph = Glyph.ChevronLeft, click = close)
            }
            GalleryOptions(R.string.st_backdrop, draft.sharp, listOf(
                false to stringResource(R.string.st_backdrop_frosted), true to stringResource(R.string.st_backdrop_clear),
            )) { change(draft.copy(sharp = it)) }
            if (pick?.kind == WallpaperKind.Video) GalleryOptions(R.string.st_play, draft.play, listOf(
                false to stringResource(R.string.st_play_still), true to stringResource(R.string.st_play_always),
            )) { change(draft.copy(play = it)) }
            if (pick?.id == Wallpapers.ROTATE_PHOTOS) GalleryOptions(R.string.st_photo_every, draft.interval,
                Settings.PHOTO_MINUTES.map { m -> m to when {
                    m >= Settings.DAY_MINUTES -> stringResource(R.string.st_photo_every_day)
                    m >= 60 -> stringResource(R.string.kids_h, m / 60)
                    else -> stringResource(R.string.kids_m, m)
                } }) { change(draft.copy(interval = it)) }
            if (pick?.album == Album.Videos) GalleryOptions(R.string.st_frame, draft.frame, listOf(
                Settings.FRAME_30 to stringResource(R.string.st_frame_30),
                Settings.FRAME_60 to stringResource(R.string.st_frame_60),
            )) { change(draft.copy(frame = it)) }
            BasicText(stringResource(if (draft.sharp) R.string.st_backdrop_clear_hint else R.string.st_backdrop_frosted_hint),
                style = Type.Callout.copy(color = Palette.SecondaryLabel))
        }
    }
}

@Composable
private fun WallpaperStage(item: Wallpaper, image: ImageBitmap?, active: Boolean, full: Boolean) {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val video = item.kind == WallpaperKind.Video && item.id != Wallpapers.VIDEOS
    Box(Modifier.fillMaxSize()) {
        Dissolve(targetState = image, durationMs = if (LocalReducedMotion.current) 0 else 300,
            easing = Motion.Glide, label = "wallpaper-preview", fadeFromNothing = false) { current ->
            current?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium) }
        }
        if (video && active && state.isAtLeast(Lifecycle.State.RESUMED)) key(item.id) { PreviewFilm(item.id, full) }
        if (!full) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0x99020b20)))))
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                BasicText(item.title, style = Type.Title.copy(color = Color.White), maxLines = 1)
                val hint = when {
                    item.kind == WallpaperKind.Live -> stringResource(R.string.wp_live)
                    item.kind == WallpaperKind.Auto -> stringResource(R.string.wp_auto_note)
                    item.kind == WallpaperKind.Source -> stringResource(R.string.wp_source_note)
                    item.id == Wallpapers.LATEST_DAILY -> stringResource(R.string.wp_daily_note)
                    else -> item.caption
                }
                if (!hint.isNullOrEmpty()) BasicText(hint, style = Type.Callout.copy(color = Color.White.copy(.88f)),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
