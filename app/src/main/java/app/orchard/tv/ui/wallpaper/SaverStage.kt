package app.orchard.tv.ui.wallpaper

import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import app.orchard.tv.R
import app.orchard.tv.ui.home.*
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private data class Poster(val width: Int, val image: ImageBitmap)

/** Keep one preview across inline/full-screen layout changes. Upgrade only once per selection. */
@Composable
internal fun rememberGalleryImage(item: Wallpaper?, full: Boolean, saver: Boolean, active: Boolean): ImageBitmap? {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val id = item?.id ?: return null
    val version = Wallpapers.pictureVersion
    val crop = Wallpapers.cropRevision
    val media = Wallpapers.resolve(id)
    val source = media?.id ?: id
    val screenWidth = Wallpapers.screenW
    val width = if (full) screenWidth else minOf(1440, screenWidth)
    val height = if (full) Wallpapers.screenH else width * 9 / 16
    // Never carry a bitmap across identities. Reuse it only for this card's full-screen upgrade.
    var poster by remember(source, version, crop, saver) {
        val cached = media?.let { Wallpapers.cachedDisplay(it, width, height, saver) }
        mutableStateOf(cached?.let { Poster(width, it) }
            ?: Wallpapers.cachedThumbnail(source)?.let { Poster(0, it.asImageBitmap()) })
    }
    LaunchedEffect(source, version, crop, width, height, running, saver) {
        if (!running || poster?.width == width) return@LaunchedEffect
        val cached = media?.let { Wallpapers.cachedDisplay(it, width, height, saver) }
        if (cached != null) {
            poster = Poster(width, cached)
            return@LaunchedEffect
        }
        if ((poster?.width ?: 0) > width) return@LaunchedEffect
        if (poster == null) {
            val seed = DisplayPictures.card(source)
            if (seed != null) poster = Poster(0, seed)
        }
        if (media == null || item.kind == WallpaperKind.Auto || item.kind == WallpaperKind.Video) return@LaunchedEffect
        if (!full) delay(90)
        val image = Wallpapers.displayPicture(media, width, height, saver)
        if (image != null) poster = Poster(width, image)
    }
    return poster?.image
}

@Composable
internal fun SaverStage(
    mode: ScreensaverMode, item: Wallpaper?, plan: SaverPlan, now: LocalDateTime,
    active: Boolean, poster: ImageBitmap?, full: Boolean = false,
) {
    val reduced = LocalReducedMotion.current
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && state.isAtLeast(Lifecycle.State.RESUMED)
    val film = mode == ScreensaverMode.Videos
    val id = item?.id
    Box(Modifier.fillMaxSize().saverNight(plan.options.night, now.hour)) {
        if (mode == ScreensaverMode.Clock) {
            SaverClock(now, plan.options, preview = !full)
        } else {
            key(id) {
                val zoom = remember { Animatable(1f) }
                LaunchedEffect(full, running, reduced, film) {
                    if (full && running && !reduced && !film)
                        zoom.animateTo(1.08f, tween(plan.seconds * 1000, easing = LinearEasing))
                }
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = scaleX }) {
                    val fit = if (full) ContentScale.Crop else ContentScale.Fit
                    poster?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = fit, filterQuality = FilterQuality.Medium) }
                    if (film && running && id != null) PreviewFilm(id, full)
                    MediaTone(poster, plan.options.light, plan.options.blur, fit, video = film)
                }
            }
            if (mode != ScreensaverMode.Videos) {
                val inset = if (full) 44.dp else 23.dp
                val ink = Type.Title.copy(fontSize = if (full) 31.sp else 23.sp, color = Color.White,
                    shadow = Shadow(Color.Black.copy(.8f), blurRadius = 10f))
                if (plan.time) BasicText(timeText(now), Modifier.align(Alignment.TopEnd).padding(inset), style = ink)
                if (plan.caption) item?.let(::stillCaption)?.let { caption ->
                    BasicText(caption, Modifier.align(Alignment.BottomStart).padding(inset), style = ink, maxLines = 1)
                }
            }
        }
    }
}

/** Only a playing preview needs the desktop's decoder. Stills and clocks leave it alone. */
internal val LocalGalleryDecoder = staticCompositionLocalOf<MutableState<Boolean>?> { null }

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PreviewFilm(id: String, full: Boolean, speed: Float = 1f) {
    if (VideoSaverFrames.active) return
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    val source by produceState<MediaItem?>(null, id) {
        delay(if (full) 120 else 540)
        value = withContext(Dispatchers.IO) {
            ScreensaverVideos.all(context).firstOrNull { Wallpapers.VIDEO_PREFIX + it.id == id }
                ?.let { MediaItem.fromUri(it.file.toUri()) }
        }
        if (value == null) failed = true
    }
    if (failed) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(stringResource(R.string.sg_unavailable), style = Type.Body.copy(color = Color.White))
        }
        return
    }
    val media = source ?: return
    val decoder = LocalGalleryDecoder.current
    DisposableEffect(decoder) {
        if (decoder != null) {
            HomeVideo.onHome?.yieldDecoder(rememberPosition = true)
            LiveFilm.onHome?.letDecoderGo()
            decoder.value = true
        }
        onDispose { decoder?.value = false }
    }
    // Let Home remove its player before requesting the hardware decoder on single-decoder TVs.
    var released by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        released = true
    }
    if (!released) return
    val view = remember { TextureView(context) }
    DisposableEffect(media, speed) {
        val player = runCatching {
            ExoPlayer.Builder(context).setLoadControl(localVideoLoadControl()).build()
        }.getOrNull()
        if (player == null) failed = true else runCatching {
            player.volume = 0f
            player.setPlaybackSpeed(speed)
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() { ready = true }
                override fun onPlayerError(error: PlaybackException) { failed = true }
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0)
                        aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            })
            player.setVideoTextureView(view)
            player.setMediaItem(media)
            player.prepare()
            player.play()
        }.onFailure { failed = true }
        onDispose { player?.release() }
    }
    LaunchedEffect(ready) {
        if (!ready) { delay(12_000); failed = true }
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (ready) 1f else 0f }
        .background(if (full) Color.Black else Color.Black.copy(.62f)),
        contentAlignment = Alignment.Center) {
        AndroidView(factory = { view }, modifier = Modifier.aspectRatio(aspect))
    }
}
