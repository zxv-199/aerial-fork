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
import androidx.compose.ui.focus.focusProperties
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
import app.orchard.tv.ui.home.MediaTone
import app.orchard.tv.ui.home.wallpaperSpeed
import app.orchard.tv.ui.control.*
import app.orchard.tv.ui.theme.*
import app.orchard.tv.wallpaper.*

private enum class Album(val label: Int) {
    Daily(R.string.wg_daily), Photos(R.string.ui_photos), Videos(R.string.ui_videos), Favorites(R.string.sg_likes)
}

private val Wallpaper.album get() = when (kind) {
    WallpaperKind.Video -> Album.Videos
    WallpaperKind.Photo -> Album.Photos
    WallpaperKind.Daily -> Album.Daily
    else -> null
}

private val Wallpaper.removable get() = !saverOnly && when (kind) {
    WallpaperKind.Photo -> id != Wallpapers.ROTATE_PHOTOS
    WallpaperKind.Video -> id != Wallpapers.VIDEOS
    else -> false
}

private data class DisplayDraft(
    val sharp: Boolean = Settings.sharpBackdrop,
    val light: Int = Settings.wallpaperLight,
    val blur: Int = Settings.wallpaperBlur,
    val play: Boolean = Settings.wallpaperAlwaysMoves,
    val interval: Int = Settings.photoMinutes,
    val frame: Int = Settings.filmFrame,
) {
    fun commit(id: String) {
        if (light != Settings.wallpaperLight || blur != Settings.wallpaperBlur) Settings.wallpaperTone(light, blur)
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
    val selected = Wallpapers.selectedId
    return remember(Wallpapers.items, selected, daily, rotate, films) {
        val pool = Wallpapers.desktopItems()
        buildList {
            add(Wallpaper(Wallpapers.LATEST_DAILY, WallpaperKind.Daily, daily))
            addAll(pool.filter { it.album == Album.Daily })
            val photos = pool.filter { it.album == Album.Photos && it.id != Wallpapers.ROTATE_PHOTOS }
            addAll(photos)
            if (photos.size > 1 || selected == Wallpapers.ROTATE_PHOTOS)
                add(Wallpaper(Wallpapers.ROTATE_PHOTOS, WallpaperKind.Photo, rotate))
            val videos = pool.filter { it.kind == WallpaperKind.Video && it.id != Wallpapers.VIDEOS }
            addAll(videos)
            if (videos.size > 1 || selected == Wallpapers.VIDEOS)
                add(Wallpaper(Wallpapers.VIDEOS, WallpaperKind.Video, films))
        }
    }
}

@Composable
internal fun WallpaperGallery(
    imported: String?, consumed: () -> Unit, active: Boolean, anchor: String?, rememberAnchor: (String) -> Unit,
    onRemove: (Wallpaper) -> Unit, browse: () -> Unit, fromLink: () -> Unit, close: () -> Unit,
) {
    val focus = remember { GalleryFocus() }
    var adding by remember { mutableStateOf(false) }
    var importedCard by remember { mutableStateOf<String?>(null) }
    var navigating by remember { mutableStateOf(false) }
    val catalog = desktopCatalog()
    val current = Wallpapers.selectedId
    val original = remember { catalog.find { it.id == anchor } ?: catalog.find { it.id == current } }
    var album by remember { mutableStateOf(original?.album ?: Album.Daily) }
    var chosen by remember { mutableStateOf(current) }
    val positions = remember { mutableStateMapOf<Album, String>() }
    val selected = catalog.find { it.id == chosen } ?: Wallpapers.resolve(chosen)
    val favorites = Wallpapers.saverOptions.favorites
    val cards = remember(album, catalog, favorites) {
        catalog.filter { if (album == Album.Favorites) it.id in favorites else it.album == album }
    }
    val pictures = remember(cards) {
        cards.filterNot { it.id == Wallpapers.ROTATE_PHOTOS || it.id == Wallpapers.VIDEOS || it.id == Wallpapers.LATEST_DAILY }
    }
    val id = positions[album] ?: original?.id
    val item = cards.find { it.id == id } ?: cards.find { it.id == chosen } ?: cards.firstOrNull()
    val star = when (item?.id) {
        Wallpapers.LATEST_DAILY -> Wallpapers.resolve(Wallpapers.LATEST_DAILY)?.takeIf { it.kind == WallpaperKind.Daily }
        Wallpapers.ROTATE_PHOTOS, Wallpapers.VIDEOS -> null
        else -> item?.takeIf { it.isCollectible }
    }
    val design = Editions.current
    val tabs = remember { Album.entries.associateWith { FocusRequester() } }
    var enter by remember { mutableStateOf(false) }
    LaunchedEffect(enter) {
        if (enter) {
            focus.enter(item != null, tabs.getValue(album))
            enter = false
        }
    }
    val settings = remember { FocusRequester() }
    val surface = if (design.custom) Modifier.editionPanel(design, solid = true) else Modifier.controlSurface()
    var expanded by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    var display by remember { mutableStateOf(DisplayDraft()) }
    var restore by remember { mutableStateOf<FocusRequester?>(null) }
    val browsing = active && !expanded && !controls && !adding
    val poster = rememberGalleryImage(item, expanded, saver = false, active = active && !controls)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val loadDaily = active && album == Album.Daily && !adding && !controls && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(loadDaily) {
        if (loadDaily) Wallpapers.browseDaily(true)
        onDispose { if (loadDaily) Wallpapers.browseDaily(false) }
    }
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
        val destination = added?.album
        if (added != null && destination != null) {
            album = destination
            positions[destination] = added.id
            rememberAnchor(added.id)
            importedCard = added.id
            restore = focus.card
        }
        repeat(2) { withFrameNanos { } }
        val dest = restore ?: focus.card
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
            else -> focus.back(tabs.getValue(album), close)
        }
    }
    Box(Modifier.fillMaxSize().consumeTaps(), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalControlsFocusable provides browsing) {
            Column(Modifier.width(900.dp).height(488.dp).then(surface).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().then(focus.header), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicText(stringResource(R.string.wg_title), Modifier.weight(1f),
                        style = Type.Title.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Album.entries.forEach { tab ->
                        GalleryAction(tab.label, Modifier.width(if (tab == Album.Daily) 133.dp else 97.dp)
                            .focusProperties { if (tab == album) down = if (item != null) focus.card else focus.add }
                            .onFocusChanged { if (navigating && it.isFocused) album = tab }, tabs.getValue(tab), selected = tab == album) {
                            album = tab
                            enter = true
                        }
                    }
                    AddMediaButton(focus, item != null) { restore = focus.add; adding = true }
                    GalleryAction(R.string.wp_cancel, Modifier.width(76.dp).focusProperties { down = focus.light }, click = close)
                }
                val detail = when {
                    item == null -> stringResource(R.string.wg_empty)
                    item.id == Wallpapers.LATEST_DAILY -> stringResource(R.string.wp_daily_note)
                    else -> {
                        val count = pictures.size
                        if (item.id == Wallpapers.ROTATE_PHOTOS || item.id == Wallpapers.VIDEOS)
                            stringResource(album.label) + "  ·  " + count
                        else item.caption?.takeIf { it.isNotBlank() } ?: stringResource(album.label) +
                            "   ·   " + (pictures.indexOf(item) + 1) + " / " + count
                    }
                }
                GalleryPreview(Modifier.weight(1f).fillMaxWidth(), item?.title ?: stringResource(album.label),
                    detail, focus,
                    adjustments = {
                        GalleryAdjustments(focus, display.light, display.blur, saver = false) { light, blur ->
                            display = display.copy(light = light, blur = blur)
                        }
                    },
                    onFull = if (item == null) null else ({ restore = focus.full; expanded = true }),
                ) {
                    if (item != null && !expanded) WallpaperStage(item, poster, display, browsing, false)
                    else if (item == null) GlyphIcon(if (album == Album.Videos) Glyph.Play else Glyph.Photo,
                        Palette.SecondaryLabel, 38.dp, Modifier.align(Alignment.Center))
                }
                Row(Modifier.fillMaxWidth().height(78.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cards.isNotEmpty()) key(album, importedCard) {
                        val scroll = rememberLazyListState(cards.indexOf(item).coerceAtLeast(0))
                        LaunchedEffect(expanded, item?.id) {
                            if (expanded && item != null) scroll.scrollToItem(cards.indexOf(item))
                        }
                        LazyRow(Modifier.weight(1f), state = scroll, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(4.dp)) {
                            items(cards, key = { it.id }) { card ->
                                val modeIcon = when (card.id) {
                                    Wallpapers.LATEST_DAILY -> Glyph.Calendar
                                    Wallpapers.ROTATE_PHOTOS -> Glyph.Photo
                                    Wallpapers.VIDEOS -> Glyph.Play
                                    else -> null
                                }
                                GalleryTile(Modifier.width(128.dp).then(focus.tile)
                                    .then(if (card.id == item?.id) Modifier.focusRequester(focus.card) else Modifier)
                                    .onFocusChanged {
                                        if (navigating && it.isFocused) {
                                            positions[album] = card.id
                                            rememberAnchor(card.id)
                                        }
                                    }, selected?.id == card.id, card.title, click = {
                                        positions[album] = card.id
                                        rememberAnchor(card.id)
                                        chosen = card.id
                                    }, liked = card.id in favorites, imageId = card.id.takeIf { modeIcon == null }, remove = if (card.removable) ({ onRemove(card) }) else null) {
                                    if (modeIcon != null) GlyphIcon(modeIcon, Color.White, 23.dp,
                                        Modifier.align(Alignment.Center).padding(bottom = 16.dp))
                                    else if (card.album == Album.Videos)
                                        GlyphIcon(Glyph.Play,
                                            Color.White, 18.dp, Modifier.align(Alignment.Center))
                                }
                            }
                        }
                    } else Spacer(Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (star != null) GalleryAction(if (star.id in favorites) R.string.ml_unlike else R.string.ml_like,
                        Modifier.width(114.dp), selected = star.id in favorites,
                        glyph = Glyph.Heart) {
                        if (album == Album.Favorites && cards.size == 1) tabs.getValue(album).requestFocus()
                        Wallpapers.favoriteWallpaper(star.id)
                    }
                    if (item?.removable == true) GalleryAction(R.string.wp_remove, Modifier.width(94.dp), glyph = Glyph.Trash) {
                        onRemove(item)
                    }
                    Column(Modifier.weight(1f)) {
                        BasicText(stringResource(R.string.sg_mode) + "  ·  " + selected?.title.orEmpty(),
                            style = Type.Headline.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(stringResource(R.string.wg_controls), style = Type.Callout.copy(color = Palette.SecondaryLabel),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    GalleryAction(R.string.wg_view, Modifier.width(132.dp)
                        .focusProperties { up = if (item != null) focus.full else focus.light }, settings, glyph = Glyph.Switches) {
                        restore = settings
                        controls = true
                    }
                    GalleryAction(R.string.wg_apply, Modifier.width(134.dp)
                        .focusProperties { if (item != null) up = focus.card }, focus.apply, primary = true) {
                        display.commit(selected?.id ?: current)
                        close()
                    }
                }
            }
        }
        if (expanded && item != null) {
            fun pageIndex(): Int {
                val currentId = positions[album] ?: item.id
                val source = if (currentId == Wallpapers.ROTATE_PHOTOS || currentId == Wallpapers.LATEST_DAILY)
                    Wallpapers.resolve(currentId)?.id else currentId
                return pictures.indexOfFirst { it.id == source }.coerceAtLeast(0)
            }
            Pressable({ expanded = false }, Modifier.fillMaxSize().background(Palette.Card),
                focusRequester = fullScreenFocus(), focusedScale = 1f,
                onKey = { event -> event.browseMedia(pageIndex(), pictures.size) { nextIndex ->
                    val next = pictures[nextIndex].id
                    positions[album] = next
                    rememberAnchor(next)
                } }) {
                WallpaperStage(item, poster, display, active, true)
                GalleryPageHint(item.title, pageIndex(), pictures.size)
            }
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
        if (controls) DisplayControls(selected, display, { display = it }, { chosen = it }) { controls = false }
    }
}

@Composable
private fun DisplayControls(
    pick: Wallpaper?, draft: DisplayDraft, change: (DisplayDraft) -> Unit, choose: (String) -> Unit, close: () -> Unit,
) {
    val sources = remember(Wallpapers.items) {
        Wallpapers.items.filter { it.kind == WallpaperKind.Auto || it.kind == WallpaperKind.Source }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.54f)).consumeTaps(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(696.dp).floatingSurface().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(R.string.wg_view), Modifier.weight(1f), style = Type.Title)
                GalleryAction(R.string.wg_close, Modifier.width(180.dp), fullScreenFocus(), glyph = Glyph.ChevronLeft, click = close)
            }
            if (sources.isNotEmpty()) {
                GalleryOptions(R.string.wg_source, pick?.id, sources.map { it.id to it.title }) { id ->
                    if (id != null) {
                        choose(id)
                        close()
                    }
                }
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
private fun WallpaperStage(item: Wallpaper, image: ImageBitmap?, display: DisplayDraft, active: Boolean, full: Boolean) {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val video = item.kind == WallpaperKind.Video && item.id != Wallpapers.VIDEOS
    Box(Modifier.fillMaxSize()) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium) }
        if (video && active && state.isAtLeast(Lifecycle.State.RESUMED))
            key(item.id) { PreviewFilm(item.id, full, wallpaperSpeed(display.frame)) }
        MediaTone(image, display.light, display.blur, video = video)
    }
}
