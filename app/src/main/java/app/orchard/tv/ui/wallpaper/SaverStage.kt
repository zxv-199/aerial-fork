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

private data class Poster(val id: String, val image: ImageBitmap)

@Composable
internal fun SaverStage(
    mode: ScreensaverMode, item: Wallpaper?, plan: SaverPlan, now: LocalDateTime,
    active: Boolean, full: Boolean = false,
) {
    val reduced = LocalReducedMotion.current
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && state.isAtLeast(Lifecycle.State.RESUMED)
    val film = mode == ScreensaverMode.Videos
    val id = item?.id
    val poster by produceState<Poster?>(null, id, running) {
        if (id == null) {
            value = null
            return@produceState
        }
        if (!running || value?.id == id) return@produceState
        delay(if (full) 0 else 105)
        value = withContext(Dispatchers.IO) {
            val media = Wallpapers.resolve(id)
            val width = if (full) Wallpapers.screenW else minOf(Wallpapers.screenW, 1440)
            val height = if (full) Wallpapers.screenH else width * 9 / 16
            val bitmap = if (media != null && !film) Wallpapers.saverPicture(media, width, height)
                else Wallpapers.thumbnail(id)
            bitmap?.let { Poster(id, it.asImageBitmap()) }
        }
    }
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
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(dateText(now), style = Type.Title.copy(color = Color.White))
                    ClockDigits(timeText(now), plan.options.face, Type.Clock.copy(fontSize = 84.sp, color = Color.White))
                }
            }
        } else {
            Dissolve(targetState = poster, durationMs = if (reduced) 0 else 320,
                easing = LinearEasing, label = "gallery-poster") { current ->
                if (current != null) {
                    val zoom = remember { Animatable(1f) }
                    LaunchedEffect(running, reduced) {
                        if (running && !reduced && !film) zoom.animateTo(1.08f, tween(plan.seconds * 1000, easing = LinearEasing))
                    }
                    Image(current.image, null, Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom.value
                        scaleY = scaleX
                    }, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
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
