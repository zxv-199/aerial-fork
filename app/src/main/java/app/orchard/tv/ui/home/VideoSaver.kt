package app.orchard.tv.ui.home

import android.os.SystemClock
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.orchard.tv.wallpaper.Images
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import app.orchard.tv.ui.components.FilmSlot
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.system.DiagLog
import app.orchard.tv.wallpaper.ScreensaverVideo
import app.orchard.tv.wallpaper.ScreensaverVideos
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.wallpaper.inPlayOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

/**
 * A local, silent playlist, shared by Home and AerialDream. An empty or broken set falls back.
 * In Follow mode over a video wallpaper it continues from the wallpaper's films in its order, from the
 * film and moment it is at (HomeVideo.start), and Home comes back on where it got to
 * (VideoSaverFrames), so wallpaper and screensaver are one film, as with the aerials. Over any
 * other wallpaper, use the gallery selection and its playback order.
 */
@Composable
internal fun VideoSaver(steps: SharedFlow<Int>, leaving: Boolean = false, onUnavailable: () -> Unit) {
    val context = LocalContext.current
    val selected = remember { Wallpapers.pickedMedia(WallpaperKind.Video).map { it.id.removePrefix(Wallpapers.VIDEO_PREFIX) }.toSet() }
    val wallpaper = remember { Wallpapers.screensaverFollows && Wallpapers.isVideo() }
    val start = remember { if (wallpaper) HomeVideo.start() else null }
    val shuffle = Wallpapers.saverOptions.shuffle
    val films by produceState<List<ScreensaverVideo>?>(null) {
        value = withContext(Dispatchers.IO) {
            val available = Wallpapers.items.filter { !it.wallpaperOnly }.map { it.id }.toSet()
            val films = if (wallpaper) Wallpapers.videoFilms() else ScreensaverVideos.all(context)
            films.filter { Wallpapers.VIDEO_PREFIX + it.id in available && (selected.isEmpty() || it.id in selected) }
                .let { if (wallpaper) it else it.inPlayOrder(shuffle) }
        }
    }
    LocalFilms(films, start, follows = wallpaper, leaving, steps, onUnavailable)
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun LocalFilms(
    films: List<ScreensaverVideo>?,
    start: Pair<String, Long>?,
    /** Over the owner's video wallpaper: Home comes back on where this got to. */
    follows: Boolean,
    leaving: Boolean,
    steps: SharedFlow<Int>,
    onUnavailable: () -> Unit,
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).setLoadControl(localVideoLoadControl()).build().apply {
            volume = 0f
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
            repeatMode = Player.REPEAT_MODE_ALL
            if (follows) setPlaybackSpeed(wallpaperSpeed(AerialSettings.filmFrame))
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        }
    }
    val leavingNow by rememberUpdatedState(leaving)
    var attempt by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    var surface by remember { mutableStateOf<SurfaceView?>(null) }
    var activeFilm by remember { mutableStateOf<String?>(null) }
    // Films that have shown a frame this time: a pause in one of those is not a broken file.
    val shown = remember { HashSet<String>() }

    fun skip(step: Int) {
        if (player.mediaItemCount == 0) return
        if (step < 0) player.seekToPreviousMediaItem() else player.seekToNextMediaItem()
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }
    fun failed() {
        playing = false
        if (player.mediaItemCount <= 1) { onUnavailable(); return }
        // Only this session's queue changes. Never delete a film because one decoder rejected it.
        player.removeMediaItem(player.currentMediaItemIndex)
        player.prepare()
        attempt++
    }
    DisposableEffect(player) {
        // Release the wallpaper codec before prepare(), even when a dream starts in another window.
        VideoSaverFrames.active = true
        LiveFilm.onHome?.letDecoderGo()
        HomeVideo.onHome?.yieldDecoder(rememberPosition = false)
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                playing = true
                player.currentMediaItem?.mediaId?.let(shown::add)
                DiagLog.i("local screensaver first frame: ${player.currentMediaItem?.mediaId}")
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                activeFilm = mediaItem?.mediaId
                // A film that ended hands over without a gap, and a single film starting over
                // (REPEAT) may render no new first frame (it does on Xiaomi MiTV-MFTR0).
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) playing = false
                attempt++
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_BUFFERING) playing = false
                else if (playbackState == Player.STATE_READY && player.isPlaying) playing = true
            }
            override fun onPlayerError(error: PlaybackException) {
                DiagLog.i("local screensaver failed: ${error.errorCodeName}")
                failed()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            // The dream's window goes with no fade first: its last picture now, before Home is back.
            if (follows) VideoSaverFrames.apply()
            VideoSaverFrames.active = false
        }
    }
    // Over the owner's video wallpaper: every SAVER_PICTURE_EVERY_MS the key frame of where this is
    // becomes the picture Home comes back on (VideoSaverFrames). Ahead by half a beat and the
    // decoding's time, so the one kept is as often just ahead of where the screensaver is as just
    // behind; at once on another film (a skip, the next in turn). Less often after a while.
    if (follows) LaunchedEffect(Unit) {
        VideoSaverFrames.latest = null
        val began = SystemClock.uptimeMillis()
        var next = began + FIRST_PICTURE_MS
        var madeOf: String? = null
        while (true) {
            delay(FILM_LOOK_MS)
            if (!player.isPlaying) continue
            val film = player.currentMediaItem?.mediaId ?: continue
            val now = SystemClock.uptimeMillis()
            if (now < next && film == madeOf) continue
            val beat = if (now - began < PICTURE_FAST_FOR_MS) PICTURE_EVERY_MS else PICTURE_SLOW_MS
            next = maxOf(next + beat, now + beat / 2)
            madeOf = film
            val at = player.currentPosition + ((beat / 2 + PICTURE_DECODE_MS) * player.playbackParameters.speed).toLong()
            VideoSaverFrames.make(context, film, at)?.let { if (!leavingNow) VideoSaverFrames.latest = it }
        }
    }
    // Home's own screensaver fades out over Home: the picture is swapped as the fade begins, not
    // under the fading film once it is over.
    LaunchedEffect(leaving) { if (leaving && follows) VideoSaverFrames.apply() }
    // The list is read off the main thread, but the film's view is there from the first frame: a
    // SurfaceView added to the dream's window after its first frame never got a surface, and the
    // film played into nothing, a black screen (TCL MT5879, Android 11, issue #609). AerialSaver's
    // view is in the first frame, which is why the aerial screensaver showed.
    LaunchedEffect(films) {
        val list = films ?: return@LaunchedEffect
        DiagLog.i("local screensaver: ${list.size} films")
        if (list.isEmpty()) { onUnavailable(); return@LaunchedEffect }
        val first = list.indexOfFirst { it.id == start?.first }
        if (first >= 0) DiagLog.i("local screensaver goes on from the wallpaper: ${start?.first} at ${start?.second} ms")
        player.setMediaItems(
            list.map { MediaItem.Builder().setUri(it.file.toUri()).setMediaId(it.id).build() },
            first.coerceAtLeast(0),
            if (first >= 0) start?.second ?: 0L else 0L,
        )
        player.prepare()
        player.playWhenReady = true
    }
    LaunchedEffect(steps) { steps.collect { skip(it) } }
    LaunchedEffect(attempt, playing, films != null) {
        if (films == null || playing) return@LaunchedEffect
        delay(8_000)
        // Only a film that never showed is dropped. One that played once and was then taken for a
        // stall ended the owner's videos for the photos after one pass (Sony 85X95EK, issue #659).
        if (player.currentMediaItem?.mediaId in shown) DiagLog.i("local screensaver: no new frame for 8 s from a film that played; kept")
        else failed()
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.align(Alignment.Center).aspectRatio(aspect),
            factory = { ctx ->
                FilmSlot(ctx).also {
                    it.surface.holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = DiagLog.i("local screensaver surface created")
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                        override fun surfaceDestroyed(holder: SurfaceHolder) = DiagLog.i("local screensaver surface destroyed")
                    })
                    surface = it.surface
                    player.setVideoSurfaceView(it.surface)
                }
            },
            onRelease = { player.clearVideoSurfaceView(it.surface); surface = null },
        )
        val tone = Wallpapers.saverOptions
        // Reuse the small-plane capture without starting a second decoder.
        var haze by remember(activeFilm) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(surface, activeFilm, playing, leaving, tone.blur > 0) {
            if (tone.blur == 0 || leaving || !playing) return@LaunchedEffect
            val view = surface ?: return@LaunchedEffect
            while (copyGlassPossible) {
                delay(if (haze == null) 500 else 3000)
                val frame = copyGlass(view) ?: continue
                haze = withContext(Dispatchers.Default) { Images.frost(frame).asImageBitmap() }
            }
        }
        MediaTone(null, tone.light, tone.blur, video = true, frost = haze)
    }
}

/** The first picture of where the screensaver is, once its film has settled. */
private const val FIRST_PICTURE_MS = 1_500L
/** How often a picture of where the screensaver is, at first, then after a while (as SaverFrames). */
private const val PICTURE_EVERY_MS = 5_000L
private const val PICTURE_FAST_FOR_MS = 10 * 60_000L
private const val PICTURE_SLOW_MS = 15_000L
/** About what decoding a key frame in the app takes (1080p, TCL MT5879 and Xiaomi MiTV-MFTR0). */
private const val PICTURE_DECODE_MS = 800L
/** How often the loop looks for the screensaver going on to another film. */
private const val FILM_LOOK_MS = 500L
