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
import app.orchard.tv.ui.components.Dissolve
import app.orchard.tv.ui.home.*
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private data class Poster(val id: String, val version: Int, val width: Int, val image: ImageBitmap)

/** Keep one preview across inline/full-screen layout changes. Upgrade only once per selection. */
@Composable
internal fun rememberGalleryImage(item: Wallpaper?, full: Boolean, saver: Boolean, active: Boolean): ImageBitmap? {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val id = item?.id
    val version = Wallpapers.pictureVersion
    val screenWidth = Wallpapers.screenW
    val width = if (full) screenWidth else minOf(1440, screenWidth)
    val height = if (full) Wallpapers.screenH else width * 9 / 16
    var poster by remember { mutableStateOf<Poster?>(null) }
    val seed = remember(id, version) { id?.let(Wallpapers::cachedThumbnail)?.asImageBitmap() }
    LaunchedEffect(id, version, width, height, running) {
        if (item == null) {
            poster = null
            return@LaunchedEffect
        }
        val previous = poster
        if (!running || previous != null && previous.id == item.id &&
            previous.version == version && previous.width >= width) return@LaunchedEffect
        if (!full) delay(90)
        val image = withContext(Dispatchers.IO) {
            val media = Wallpapers.resolve(item.id)
            val bitmap = when {
                media == null || item.kind == WallpaperKind.Auto || item.kind == WallpaperKind.Video ->
                    Wallpapers.thumbnail(item.id)
                saver -> Wallpapers.saverPicture(media, width, height)
                else -> Wallpapers.picture(media, width, height)
            }
            bitmap?.asImageBitmap()
        }
        poster = image?.let { Poster(item.id, version, width, it) }
    }
    val last = poster
    return if (full && last?.id != id && seed != null) seed else last?.image ?: seed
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
            if (full) SaverClock(now, plan.options) else {
                when (plan.options.ground) {
                    ClockGround.Horizon -> Unit
                    ClockGround.Black -> Box(Modifier.fillMaxSize().background(Color.Black))
                    ClockGround.Wallpaper -> {
                        Box(Modifier.fillMaxSize().background(Color.Black))
                        Wallpapers.backdrop?.let { Image(it, null, Modifier.fillMaxSize(), alpha = .7f, contentScale = ContentScale.Crop) }
                    }
                }
                // Match the full clock's left margin and leave the moving sun clear on compact panels.
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    val dateSize = (maxWidth.value * .042f).coerceIn(13f, 22f).sp
                    val timeSize = (maxWidth.value * .15f).coerceAtMost(84f).sp
                    val shadow = Shadow(Color.Black.copy(alpha = .45f), blurRadius = 6f)
                    Column(Modifier.padding(start = maxWidth * .09f).width(maxWidth * .5f)) {
                        BasicText(dateText(now), maxLines = 2,
                            style = Type.ClockDate.copy(fontSize = dateSize, color = Color.White, shadow = shadow))
                        ClockDigits(timeText(now), plan.options.face,
                            Type.Clock.copy(fontSize = timeSize, color = Color.White, shadow = shadow))
                    }
                }
            }
        } else {
            Dissolve(targetState = poster, durationMs = if (reduced) 0 else 320,
                easing = LinearEasing, label = "gallery-poster", fadeFromNothing = false) { current ->
                if (current != null) {
                    val zoom = remember { Animatable(1f) }
                    LaunchedEffect(running, reduced) {
                        if (full && running && !reduced && !film) zoom.animateTo(1.08f, tween(plan.seconds * 1000, easing = LinearEasing))
                    }
                    Image(current, null, Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom.value
                        scaleY = scaleX
                    }, contentScale = if (full) ContentScale.Crop else ContentScale.Fit, filterQuality = FilterQuality.Medium)
                }
            }
            if (film && running && id != null) key(id) {
                PreviewFilm(id, full)
            }
            if (mode != ScreensaverMode.Videos) {
                val inset = if (full) 44.dp else 23.dp
                val ink = Type.Title.copy(fontSize = if (full) 31.sp else 23.sp, color = Color.White,
                    shadow = Shadow(Color.Black.copy(.8f), blurRadius = 10f))
                if (plan.time) BasicText(timeText(now), Modifier.align(Alignment.TopEnd).padding(inset), style = ink)
                if (plan.caption && item != null) BasicText(stillCaption(item) ?: item.title,
                    Modifier.align(Alignment.BottomStart).padding(inset), style = ink, maxLines = 1)
            }
        }
    }
}

/** The desktop has released its decoder while this panel owns playback. No playlist or resume-point writes. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PreviewFilm(id: String, full: Boolean) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    val source by produceState<MediaItem?>(null) {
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
    val view = remember { TextureView(context) }
    DisposableEffect(media) {
        val player = runCatching {
            ExoPlayer.Builder(context).setLoadControl(localVideoLoadControl()).build()
        }.getOrNull()
        if (player == null) failed = true else runCatching {
            player.volume = 0f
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
