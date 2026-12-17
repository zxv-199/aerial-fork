package app.orchard.tv.wallpaper

import app.orchard.tv.R
import app.orchard.tv.settings.Cover
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.SceneProfiles
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import app.orchard.tv.ui.components.UhdCanvas
import app.orchard.tv.BuildConfig
import app.orchard.tv.guard.GuardSetup
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.system.DiagLog
import app.orchard.tv.ui.home.fileFramesJam
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class WallpaperKind { Daily, Builtin, Photo, Auto, Live, Video, Source }

data class Wallpaper(
    val id: String,
    val kind: WallpaperKind,
    val title: String,
    /** Where the picture was taken, or who took it; shown in the screensaver. */
    val caption: String? = null,
    val saverOnly: Boolean = false,
    val wallpaperOnly: Boolean = false,
)

/** System: none of Aerial's; the TV's own screensaver starts as the firmware has it (SystemScreensaver). */
enum class ScreensaverMode(val key: String) {
    Aerial("aerial"), Photos("photos"), Clock("clock"), Videos("videos"), System("system"),

    /**
     * No screensaver: when the time comes the TV goes to sleep, through the guard
     * (HomeGuardService.sleep, issue #1436). Offered only where the guard can; where it cannot
     * when the time comes, the clock shows instead.
     */
    Sleep("sleep");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: Aerial
    }
}

/**
 * Everything behind the home screen: which wallpaper is chosen, where pictures come from, and what
 * the screensaver shows. Sources:
 *
 * - Built-in: Aerial's own Mac-style pictures, drawn on the TV ([Gradients]).
 * - Daily: Bing's photo of the day (cn.bing.com, reachable from China without a proxy). The last
 *   eight are kept; "daily:latest" always follows the newest.
 * - Photos: pictures uploaded from a phone through the setup page ([PhoneServer]). "photos:rotate"
 *   shows a different one of them each day (issue #27).
 * - Auto: the previous behaviour, light taken from the focused app's artwork.
 * - Live: Apple's aerial films, moving once Home has sat still a while (ui/home/LiveWallpaper.kt).
 *   Its picture is the frame the film last stopped on, so the glass and the grid match it.
 * - Video: the owner's own films, sent from the phone (ScreensaverVideos), moving the same way
 *   (ui/home/VideoWallpaper.kt), with the frame they stopped on as the picture (issues #410, #583).
 *   "videos:mine" plays all of them in turn; "video:<id>" just that one, on a loop (issue #762).
 * - Source: a TV input's picture behind Home, a set-top box on HDMI (ui/home/SourceWallpaper.kt,
 *   issue #267). Only inputs Android lists can be shown; its picture is a dark built-in one.
 *
 * State is Compose snapshot state, written on the main thread only.
 */
object Wallpapers {
    private const val TAG = "AerialWallpaper"
    const val LATEST_DAILY = "daily:latest"
    private const val DAILY_RETRY_MS = 30 * 60 * 1000L
    /** A video's poster (#1158): sharp enough for its card, small to keep (about 60 KB). */
    private const val POSTER_W = 960
    private const val POSTER_H = 540
    const val AUTO = "auto"
    const val ROTATE_PHOTOS = "photos:rotate"
    const val LIVE = "aerial:live"
    const val VIDEOS = "videos:mine"
    const val VIDEO_PREFIX = "video:"
    const val SOURCE_PREFIX = "source:"
    /** The picture under a TV input's, for the glass and while the input has nothing to show. */
    private const val SOURCE_PICTURE = "hills_night"
    private const val FOLLOW = "follow"
    private val defaultBackdrop get() = Cover.Ocean.id

    /** Let go this close to where the picture was taken: the film did not move on from it. */
    private const val SAME_SPOT_MS = 2_000L

    /** Legacy screensaver picks stay playable after the Featured tab is retired. */
    val FEATURED_BUILTINS = setOf("grad:hills_dawn", "grad:hills_night", "grad:dunes_gold", "grad:sea_sunset", "grad:waves_blue", "grad:aurora")

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val io = Mutex()
    private val prefs by lazy { app.getSharedPreferences("wallpaper", Context.MODE_PRIVATE) }
    private val dailyDir by lazy { File(app.filesDir, "daily").apply { mkdirs() } }
    private val photoDir by lazy { File(app.filesDir, "photos").apply { mkdirs() } }
    private val liveFrame by lazy { File(app.filesDir, "live-frame.jpg") }
    private val videoFrame by lazy { File(app.filesDir, "video-frame.jpg") }

    /** TV inputs that can play behind Home, by TvInputInfo id and name; set as Home lists inputs. */
    private var sources: List<Pair<String, String>> = emptyList()
    private val bakedDir by lazy { File(app.filesDir, "backdrop").apply { mkdirs() } }
    // The gallery may contain hundreds of photos. Retain a few screens of full-quality cards;
    // an evicted bitmap may still belong to a visible card, so let its last owner release it.
    @Volatile internal var thumbnailLimit = 24
    private val thumbs = object : LinkedHashMap<String, FutureTask<Bitmap?>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FutureTask<Bitmap?>>?) = size > thumbnailLimit
    }

    var items by mutableStateOf<List<Wallpaper>>(emptyList()); private set
    private var personalId by mutableStateOf(defaultBackdrop)
    // Old backups and edition overrides can still contain the retired aerial wallpaper.
    internal fun desktopId(id: String) = if (id == LIVE) defaultBackdrop else id
    val selectedId: String get() = desktopId(Editions.wallpaper ?: personalId)
    /** The screensaver the owner chose; null while it follows the wallpaper ([screensaver]). */
    internal var saverOptions by mutableStateOf(SaverOptions())
        private set
    private var chosenScreensaver by mutableStateOf<ScreensaverMode?>(ScreensaverMode.Aerial)

    /** Keep the owner's dedicated screensaver independent of the desktop wallpaper catalogue. */
    val screensaver: ScreensaverMode
        get() = chosenScreensaver ?: followingMode()

    internal fun followingMode() = when {
            isVideo(selectedId) -> ScreensaverMode.Videos
            selectedId == AUTO || isSource(selectedId) -> ScreensaverMode.Aerial
            else -> ScreensaverMode.Photos
        }

    /** A moving wallpaper has a still frame for browsing the grid. */
    fun moves(id: String = selectedId) = isVideo(id)

    /** The owner's videos, all in turn or one of them. */
    fun isVideo(id: String = selectedId) = id == VIDEOS || id.startsWith(VIDEO_PREFIX)

    /** The films [id] plays behind Home: all the owner's videos, or the one chosen. Call off the main thread. */
    fun videoFilms(id: String = selectedId): List<ScreensaverVideo> {
        val visible = items.filter { !it.saverOnly }.map { it.id }.toSet()
        val all = ScreensaverVideos.all(app).filter { VIDEO_PREFIX + it.id in visible }
        return if (id.startsWith(VIDEO_PREFIX)) all.filter { it.id == id.removePrefix(VIDEO_PREFIX) }
        else all
    }

    /** Whether the frame the videos last stopped on is one of [id]'s films. */
    private fun videoFrameIsOf(id: String): Boolean {
        if (!videoFrame.exists()) return false
        if (!id.startsWith(VIDEO_PREFIX)) return true
        return prefs.getString("video_film", null) == id.removePrefix(VIDEO_PREFIX)
    }

    /**
     * Plays as soon as Home shows it and keys do not stop it: the aerial wallpaper always; the
     * owner's videos when set to (issue #360).
     */
    val keepsMoving: Boolean get() = AerialSettings.wallpaperAlwaysMoves

    fun isSource(id: String = selectedId) = id.startsWith(SOURCE_PREFIX)

    /**
     * True when the picture behind Home stays the same by itself: a still wallpaper, not a film,
     * not a TV input. A baked plate is then the same picture as a live one, and cheaper.
     */
    val still: Boolean get() = !moves() && !isSource()

    /** The TV input whose picture is the wallpaper, or null. */
    val sourceInput: String? get() = selectedId.takeIf(::isSource)?.removePrefix(SOURCE_PREFIX)

    /** No screensaver chosen: it follows the wallpaper. */
    val screensaverFollows: Boolean get() = chosenScreensaver == null

    /** The home backdrop for the selection, shading baked in; null while loading or in Auto. */
    var backdrop by mutableStateOf<ImageBitmap?>(null); private set

    /**
     * The same picture frosted: blurred small. The glass under the top row, the grid and the
     * panels sample it.
     */
    var frosted by mutableStateOf<ImageBitmap?>(null); private set

    /**
     * The same picture small, for the window's own background: the frames of a start before Compose
     * has the sharp one show the wallpaper soft rather than black, and it stays under Home afterwards
     * (MainActivity, as Luncher keeps its wallpaper as the window background). Null in "Follow App",
     * which has no picture. Small on purpose: the window draws it stretched, so each frame reads a
     * small texture rather than a full-screen bitmap.
     */
    var windowBackdrop by mutableStateOf<ImageBitmap?>(null); private set

    /**
     * Whether the moving wallpaper's frames cannot be had for its glass on this TV: PixelCopy reads
     * the film too slowly to use and its file is not read (TCL MT5879), or the file's frames stuck
     * since the TV started (LiveWallpaper). Then the top row's plate is the smoke alone over the
     * film and panels are one solid colour, rather than the frosted frame of minutes before.
     */
    var filmGlassless by mutableStateOf(false)


    /** Goes up when a moving wallpaper's picture changes, so its card in Personalize is made again. */
    var pictureVersion by mutableIntStateOf(0); private set

    private var backdropJob: Job? = null
    // Native decodes and JPEG writes cannot be cancelled mid-call. Bound peak memory on
    // rapid selections and keep the three files of a saved backdrop from interleaving.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val backdropDecoder = Dispatchers.Default.limitedParallelism(1)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val backdropWriter = Dispatchers.IO.limitedParallelism(1)
    private var started = false

    /**
     * The UI's size in pixels. Pictures are decoded to it: 1080p on most TVs, 4K where the UI is.
     * Portrait where the window is: a monitor stood on end, its box turned to portrait, gives Aerial
     * a 1080×1920 window though it asks for landscape, and a 16:9 picture drawn into it was
     * stretched to three times its height (HK1RBOX-X50, Android 14, #1416 #1255).
     */
    var screenW = 1920; private set
    var screenH = 1080; private set

    fun init(context: Context) {
        if (started) return
        // A dream or receiver may start the loader before MainActivity. Resolve the
        // paired cover before choosing the first frame, including on a cold start.
        AerialSettings.init(context)
        started = true
        app = context.applicationContext
        measure(context).let { (w, h) -> screenW = w; screenH = h }
        saverOptions = SaverOptions.read(prefs)
        saverPicks = prefs.getStringSet("saver_picks", null).orEmpty().toSet()
        personalId = (prefs.getString("selected", defaultBackdrop) ?: defaultBackdrop)
            // A built-in wallpaper from before the Mac-style set: its nearest one now.
            .let { if (it.startsWith("grad:")) "grad:" + Gradients.currentKey(it.removePrefix("grad:")) else it }
        chosenScreensaver = when (val key = prefs.getString("screensaver", null)) {
            null -> firstScreensaver()
            // "wallpaper" was a fourth kind in test builds of 1.38, for what following now is.
            FOLLOW, "wallpaper" -> null
            else -> ScreensaverMode.of(key)
        }
        rebuildList()
        schedulePurge()
        loadBaked()
        rebuildBackdrop()
        scope.launch(Dispatchers.IO) { clearStaleUploads() }
        // Installs from before 1.42 have a baked picture but no copy yet.
        scope.launch(Dispatchers.IO) { keepForLockedBoot() }
    }

    /** [context]'s window in pixels, times the panel's scale where Home is drawn at 4K (UhdCanvas). */
    private fun measure(context: Context): Pair<Int, Int> {
        val scale = UhdCanvas.scale(context)
        val m = context.resources.displayMetrics
        return (m.widthPixels * scale).roundToInt() to (m.heightPixels * scale).roundToInt()
    }

    /**
     * Pictures sized for [context]'s window, which is Home's or the screensaver's: [init] may have
     * come from a receiver first, and the box may be turned while Aerial runs. A new size bakes
     * the backdrop again (its key has the size in it).
     */
    fun fitScreen(context: Context) {
        if (!started) return
        val (w, h) = measure(context)
        if (w <= 0 || h <= 0 || (w == screenW && h == screenH)) return
        DiagLog.i("wallpaper size ${screenW}x$screenH -> ${w}x$h")
        screenW = w
        screenH = h
        rebuildBackdrop()
    }

    /**
     * Uploads pass through temp files in the cache folder (ours, CustomIcons', and NanoHTTPD's for
     * each part), deleted when the upload ends. One cut off midway, or the process dying, leaves
     * its file behind, and those piled up (#193). Only those, and only an hour old: the aerial
     * cache beside them keeps itself under 48 MB.
     */
    private fun clearStaleUploads() {
        val before = System.currentTimeMillis() - 60 * 60 * 1000L
        app.cacheDir.listFiles { f ->
            f.isFile && f.lastModified() < before &&
                (f.name.startsWith("upload") || f.name.startsWith("icon") || f.name.startsWith("NanoHTTPD-"))
        }?.forEach { val kb = it.length() / 1024; if (it.delete()) Log.i(TAG, "removed a stale upload, $kb KB") }
    }

    internal fun reloadSelection() {
        saverOptions = SaverOptions.read(prefs)
        saverPicks = prefs.getStringSet("saver_picks", null).orEmpty().toSet()
        rebuildList()
        schedulePurge()
        cropRevision++
        synchronized(thumbs) { thumbs.clear() }
        pictureVersion++
        val id = prefs.getString("selected", null) ?: defaultBackdrop
        val valid = id == LIVE || id == LATEST_DAILY || id == AUTO || resolve(id)?.saverOnly == false
        personalId = if (valid) id else defaultBackdrop
        chosenScreensaver = when (val mode = prefs.getString("screensaver", null)) {
            null, FOLLOW, "wallpaper" -> null
            else -> ScreensaverMode.of(mode)
        }
        rebuildBackdrop()
    }

    fun select(id: String) {
        if (id == LIVE) return
        if ((id.startsWith("photo:") || isVideo(id)) && items.none { it.id == id && !it.saverOnly }) return
        if (SceneProfiles.manualWallpaper != null) {
            SceneProfiles.setManual(null)
        }
        if (Editions.current.custom) {
            Editions.chooseWallpaper(id)
        } else {
            personalId = id
            prefs.edit { putString("selected", id) }
        }
        rebuildBackdrop()
    }

    /**
     * A new install's screensaver follows the wallpaper. One that was already in use when that came
     * (1.38) keeps what it showed, aerial films, until the owner chooses. Kept either way, so it
     * does not change with a later update.
     */
    private fun firstScreensaver(): ScreensaverMode? {
        val fresh = runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime }
        }.getOrDefault(false)
        prefs.edit { putString("screensaver", if (fresh) FOLLOW else ScreensaverMode.Aerial.key) }
        return if (fresh) null else ScreensaverMode.Aerial
    }

    /** The wallpaper's picture, when the photo screensaver starts from it: a picture wallpaper, not the aerial one. */
    fun screensaverPicture(): Wallpaper? {
        if (screensaver != ScreensaverMode.Photos || moves() || isSource() || selectedId == AUTO) return null
        val photos = pickedMedia(WallpaperKind.Photo)
        return resolve()?.takeIf { !it.wallpaperOnly && (photos.isEmpty() || it in photos) }
    }

    /** The two playlists share the media library, never the active wallpaper selection. */
    internal var saverPicks by mutableStateOf<Set<String>>(emptySet())
        private set

    internal fun pickedMedia(kind: WallpaperKind): List<Wallpaper> = if (screensaverFollows) emptyList() else items.filter {
        it.id in saverPicks && it.isSaverMedia && (it.kind == kind || kind == WallpaperKind.Photo && it.kind == WallpaperKind.Builtin)
    }

    internal fun applySaver(plan: SaverPlan) {
        val next = plan.retained(items)
        val changedMode = chosenScreensaver != next.mode
        saverPicks = next.picks
        saverOptions = next.options
        library = library.map { it.copy(favorite = it.item.id in next.options.favorites) }
        chosenScreensaver = next.mode
        prefs.edit {
            putStringSet("saver_picks", next.picks)
            putString("screensaver", next.mode?.key ?: FOLLOW)
            next.options.write(this)
        }
        if (next.time != AerialSettings.screensaverClock) AerialSettings.chooseScreensaverClock(next.time)
        if (next.caption != AerialSettings.screensaverCaption) AerialSettings.chooseScreensaverCaption(next.caption)
        if (next.seconds != AerialSettings.slideDuration) AerialSettings.chooseSlideDuration(next.seconds)
        if (next.minutes != AerialSettings.screensaverMinutes) AerialSettings.chooseScreensaverMinutes(next.minutes)
        if (changedMode) GuardSetup.screensaverModeChanged(app)
    }

    internal fun canRemoveFromSaver(item: Wallpaper) =
        item.saverOnly && selectedId != item.id && personalId != item.id && !Editions.usesWallpaper(item.id)

    internal fun desktopItems(): List<Wallpaper> = items.filter {
        when (it.kind) {
            WallpaperKind.Builtin -> false
            WallpaperKind.Live -> false
            else -> !it.saverOnly || it.id == selectedId
        }
    }

    internal fun canPick(id: String) = id == LATEST_DAILY || id == ROTATE_PHOTOS ||
        id in Cover.desktop || desktopItems().any { it.id == id }

    fun chooseScreensaver(mode: ScreensaverMode?) {
        chosenScreensaver = mode
        prefs.edit { putString("screensaver", mode?.key ?: FOLLOW) }
        GuardSetup.screensaverModeChanged(app)
    }

    /** Only desktop photos participate in automatic wallpaper changes. */
    internal fun rotatingPhotos(library: List<Wallpaper>): List<Wallpaper> {
        val photos = library.filter { it.kind == WallpaperKind.Photo }
        return photos.filterNot { it.saverOnly }.sortedBy { it.id }
    }

    /** The concrete wallpaper the selection points at today. */
    fun resolve(id: String = selectedId): Wallpaper? = when (id) {
        LATEST_DAILY -> items.firstOrNull { it.kind == WallpaperKind.Daily } ?: resolve(defaultBackdrop)
        ROTATE_PHOTOS -> rotatingPhotos(items).let { photos ->
            if (photos.isEmpty()) resolve(defaultBackdrop) else photos[Math.floorMod(photoSlot(), photos.size)]
        }
        // Inputs are listed after Home starts; until then the input is taken on trust.
        else -> items.firstOrNull { it.id == id }
            ?: if (isSource(id)) Wallpaper(id, WallpaperKind.Source, id.substringAfterLast('/')) else null
    }

    /**
     * Which turn "My Photos, in turn" is on: the day, or with a shorter interval chosen
     * (AerialSettings.photoMinutes, #1314), the count of such intervals in local time.
     */
    private fun photoSlot(): Long {
        val minutes = AerialSettings.photoMinutes
        if (minutes >= AerialSettings.DAY_MINUTES) return java.time.LocalDate.now().toEpochDay()
        val now = System.currentTimeMillis()
        return (now + java.util.TimeZone.getDefault().getOffset(now)) / 60_000L / minutes
    }

    /** The turn the rotating photo was last picked for; a new one picks the next photo. */
    private var rotatedOn = Long.MIN_VALUE

    /**
     * Moves "My Photos, in turn" on to the photo for now; Aerial calls it whenever Home comes back,
     * and each minute while Home is in front.
     */
    fun rotateIfDue() {
        if (!started || selectedId != ROTATE_PHOTOS || rotatedOn == photoSlot()) return
        rebuildBackdrop()
    }

    // ---- pictures ----

    private fun fileFor(w: Wallpaper): File? = when (w.kind) {
        WallpaperKind.Daily -> File(dailyDir, w.id.removePrefix("daily:") + ".jpg")
        WallpaperKind.Photo -> File(photoDir, w.id.removePrefix("photo:") + ".jpg")
        else -> null
    }

    // Compute the exact crop/fit identity without opening a file on the input thread.
    private fun displayKey(wp: Wallpaper, w: Int, h: Int, saver: Boolean, revision: Int): DisplayPictures.Key? {
        val photo = wp.kind == WallpaperKind.Photo
        val whole = if (saver && photo) {
            val portrait = DisplayPictures.isPortrait(wp.id, revision) ?: return null
            portrait != (h > w)
        } else false
        return DisplayPictures.Key(wp.id, w, h, revision, if (photo && !saver) crop(wp.id) else Crop(), whole)
    }

    internal fun cachedDisplay(wp: Wallpaper, w: Int, h: Int, saver: Boolean): ImageBitmap? =
        displayKey(wp, w, h, saver, pictureVersion)?.let(DisplayPictures::find)

    /** The same photo can be shared unless the wallpaper was reframed or the saver must fit it whole. */
    internal suspend fun displayPicture(wp: Wallpaper, w: Int, h: Int, saver: Boolean): ImageBitmap? {
        val revision = pictureVersion
        val file = if (wp.kind == WallpaperKind.Photo) fileFor(wp) else null
        val key = displayKey(wp, w, h, saver, revision) ?: run {
            if (file == null) return null
            // Library files are upright. Cache only a valid orientation, never a failed probe.
            val portrait = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                if (bounds.outHeight <= 0 || bounds.outWidth <= 0) return@withContext null
                bounds.outHeight > bounds.outWidth
            } ?: return null
            DisplayPictures.orientation(wp.id, revision, portrait)
            DisplayPictures.Key(wp.id, w, h, revision, Crop(), portrait != (h > w))
        }
        return DisplayPictures.load(key) {
            when {
                file == null -> picture(wp, w, h)
                key.whole -> Images.decodeWhole(file, w, h)
                else -> Images.decodeCover(file, w, h, crop = key.crop)
            }
        }
    }

    /** Full picture at [w]×[h] without shading, for the photo screensaver. Call off the main thread. */
    fun picture(wp: Wallpaper, w: Int, h: Int, forShading: Boolean = false): Bitmap? = when (wp.kind) {
        WallpaperKind.Builtin -> builtinPicture(app.resources, wp.id, w, h)
        WallpaperKind.Daily, WallpaperKind.Photo -> fileFor(wp)?.takeIf { it.exists() }?.let { Images.decodeCover(it, w, h, forShading, crop(wp.id)) }
        WallpaperKind.Auto -> null
        // Until a film has stopped on a frame, the first built-in stands in.
        WallpaperKind.Live -> liveFrame.takeIf { it.exists() }?.let { Images.decodeCover(it, w, h) }
            ?: Gradients.render(Gradients.presets.first(), w, h)
        WallpaperKind.Video -> videoPicture(wp.id, w, h) ?: Gradients.render(Gradients.presets.first(), w, h)
        WallpaperKind.Source -> Gradients.byKey(SOURCE_PICTURE)?.let { Gradients.render(it, w, h) }
    }

    /** The frame one of [id]'s films last stopped on, else the first film's poster or opening frame. */
    private fun videoPicture(id: String, w: Int, h: Int): Bitmap? =
        videoFrame.takeIf { videoFrameIsOf(id) }?.let { Images.decodeCover(it, w, h) } ?: firstVideoFrame(id, w, h)

    /** A film's own picture for its card, kept beside it, so it goes when the film is deleted. */
    private fun posterOf(film: ScreensaverVideo) = File(film.file.parentFile, "poster.jpg")

    /** The poster kept for the owner's video [film], if one was; never read from the film itself. */
    fun videoPoster(film: String, w: Int, h: Int): Bitmap? =
        videoFilms(VIDEOS).firstOrNull { it.id == film }?.let(::posterOf)?.takeIf { it.exists() }?.let { Images.decodeCover(it, w, h) }

    private fun keepPoster(film: ScreensaverVideo, frame: Bitmap) {
        val poster = posterOf(film)
        if (poster.exists()) return
        val part = File(poster.path + ".part")
        runCatching {
            val cover = Images.cover(frame, POSTER_W, POSTER_H)
            try {
                part.outputStream().use { cover.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            } finally {
                if (cover !== frame) cover.recycle()
            }
            check(part.renameTo(poster))
        }.onFailure { part.delete(); Log.w(TAG, "could not keep a video's poster", it) }
    }

    /**
     * The first film's poster, else its opening frame, kept as the poster once read. The read gave
     * nothing at times on TCL MT9655 (issue #1158, 4K films, perhaps while one played behind Home),
     * and the card then showed the first built-in picture until Aerial restarted. Not read where
     * the media server would jam on the file (TCL's extractor, TCL MT5879; issue #1188).
     */
    private fun firstVideoFrame(id: String, w: Int, h: Int): Bitmap? {
        val film = if (id.startsWith(VIDEO_PREFIX) && w <= POSTER_W) {
            ScreensaverVideos.all(app).firstOrNull { VIDEO_PREFIX + it.id == id }
        } else videoFilms(id).firstOrNull()
        film ?: return null
        val poster = posterOf(film)
        if (w <= POSTER_W && poster.exists()) Images.decodeCover(poster, w, h)?.let { return it }
        if (filmGlassless || fileFramesJam(app)) return keyFrameInApp(film, w, h)
        val mmr = android.media.MediaMetadataRetriever()
        return try {
            mmr.setDataSource(film.file.path)
            val frame = mmr.getFrameAtTime(0) ?: return null.also { DiagLog.i("video poster: no frame of ${film.id}") }
            try {
                keepPoster(film, frame)
                Images.cover(frame, w, h).also { if (it !== frame) frame.recycle() }
            } catch (e: Exception) {
                frame.recycle()
                throw e
            }
        } catch (e: Exception) {
            DiagLog.i("video poster: ${film.id} not read (${e.javaClass.simpleName})")
            null
        } finally { runCatching { mmr.release() } }
    }

    /** Films whose key frame could not be read in this process, not tried again until a restart. */
    private val keyFrameFailed = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * Where the media server's retriever is not used: the film's first key frame read and decoded
     * in this process (FilmKeyFrame), kept as the poster. Without it Home's picture under a video
     * wallpaper stayed the first built-in gradient on TCL MT5879, the retriever shut out by TCL's
     * extractor (issue #1622, TCL 75Q9K). Once per film; a failure is remembered until a restart.
     */
    private fun keyFrameInApp(film: ScreensaverVideo, w: Int, h: Int): Bitmap? {
        if (film.id in keyFrameFailed) return null
        return runCatching {
            val frame = kotlinx.coroutines.runBlocking {
                AerialStream.keyFrameOfFile(film.file, "poster:${film.id}", 0, maxOf(w, POSTER_W), maxOf(h, POSTER_H))
            }
            DiagLog.i("video poster: ${film.id} read in the app (${frame.codec}, ${frame.readMs + frame.decodeMs + frame.convertMs} ms)")
            keepPoster(film, frame.bitmap)
            Images.cover(frame.bitmap, w, h).also { if (it !== frame.bitmap) frame.bitmap.recycle() }
        }.onFailure {
            keyFrameFailed += film.id
            DiagLog.i("video poster: ${film.id} not read in the app (${it.javaClass.simpleName} ${it.message.orEmpty().take(60)})")
        }.getOrNull()
    }

    /** Drops the thumbnails (about 330 KB each); the picker makes them again when it opens. */
    fun trimMemory() {
        DisplayPictures.clear()
        synchronized(thumbs) { thumbs.clear() }
    }

    /** Keep the last few picker cards hot without holding a whole gallery on Home. */
    internal fun coolThumbnails(limit: Int = 4) = synchronized(thumbs) {
        val oldest = thumbs.keys.iterator()
        while (thumbs.size > limit && oldest.hasNext()) {
            oldest.next()
            oldest.remove()
        }
    }

    // A rotation card and the photo it resolves to must share the same pixels.
    private fun thumbnailKey(id: String): String? =
        if (id == LATEST_DAILY || id == ROTATE_PHOTOS) resolve(id)?.id else id

    /** Preview handoff runs on the UI thread. Never wait for a pending decode here. */
    internal fun cachedThumbnail(id: String): Bitmap? {
        val key = thumbnailKey(id) ?: return null
        val task = synchronized(thumbs) { thumbs[key] } ?: return null
        return if (task.isDone) runCatching { task.get() }.getOrNull() else null
    }

    /** The gallery and phone page can request a card concurrently. Only the first worker
     * decodes it. Removing a task during a trim or film change prevents stale re-insertion. */
    fun thumbnail(id: String): Bitmap? {
        val key = thumbnailKey(id) ?: return null
        val task = synchronized(thumbs) {
            thumbs.getOrPut(key) {
                val wp = items.firstOrNull { it.id == key } ?: library.firstOrNull { it.item.id == key }?.item ?: return null
                FutureTask<Bitmap?> {
                    when (wp.kind) {
                        WallpaperKind.Auto -> Gradients.render(Gradients.autoThumb, 384, 216)
                        WallpaperKind.Video -> videoPicture(key, 384, 216)
                        else -> picture(wp, 384, 216)
                    }
                }
            }
        }
        task.run()
        try {
            task.get()?.let { return it }
        } catch (e: ExecutionException) {
            forgetFailedCard(key, task)
            throw e.cause ?: e
        }
        forgetFailedCard(key, task)
        return if (isVideo(key)) Gradients.render(Gradients.presets.first(), 384, 216) else null
    }

    private fun forgetFailedCard(key: String, task: FutureTask<Bitmap?>) {
        synchronized(thumbs) { if (thumbs[key] === task) thumbs.remove(key) }
    }

    fun rebuildBackdrop() {
        if (!started) return
        if (selectedId == LATEST_DAILY) refreshDailyIfStale() else dailyRetry?.cancel()
        backdropJob?.cancel()
        val id = selectedId
        backdropJob = scope.launch {
            if (id == AUTO) {
                backdrop = null
                frosted = null
                windowBackdrop = null
                return@launch
            }
            rotatedOn = photoSlot()
            val wp = resolve(id) ?: resolve(defaultBackdrop)
            val key = wp?.let(::bakedKey)
            // The picture read back at init() is the whole one, so there is nothing to upgrade:
            // swapping it again for a second decode only made the first frame change under the
            // owner's eyes (2026-12-04).
            if (key != null && key == bakedKey && backdrop != null) return@launch
            val shade = wp?.kind != WallpaperKind.Live && wp?.kind != WallpaperKind.Video && Cover.find(wp?.id) == null
            val baked = bakeBackdrop(backdropDecoder, shade, window = true) {
                wp?.let { picture(it, screenW, screenH, forShading = true) }
            }
            backdrop = baked.first?.asImageBitmap()
            frosted = baked.second?.asImageBitmap()
            windowBackdrop = baked.third?.asImageBitmap()
            if (key != null && baked.first != null && baked.second != null) {
                saveBaked(key, baked.first!!, baked.second!!, baked.third)
            }
        }
    }

    // ---- the baked backdrop, kept for the next start ----

    /**
     * What the backdrop on disk was baked from; null when there is none. Baking takes a cold start
     * about two seconds on Xiaomi MiTV-MFTR0 (decoding, or drawing a built-in picture pixel by pixel,
     * then shading and frosting), and Home showed black, then the focused app's light, meanwhile
     * (issues #277, #294). Reading the baked pair back takes tens of milliseconds.
     */
    private var bakedKey: String? = null

    /** While a new wallpaper loads, Home can still be showing the previous selection. */
    internal fun currentBackdrop(item: Wallpaper?): ImageBitmap? =
        backdrop?.takeIf { item != null && bakedKey?.startsWith(item.id + "|") == true }

    /** Changes with the picture behind [wp], the screen size, and Aerial's version (the baking may change). */
    private fun bakedKey(wp: Wallpaper): String {
        val stamp = when (wp.kind) {
            WallpaperKind.Daily, WallpaperKind.Photo -> fileFor(wp)?.lastModified() ?: 0L
            WallpaperKind.Live -> liveFrame.lastModified()
            WallpaperKind.Video -> if (videoFrameIsOf(wp.id)) videoFrame.lastModified() else 0L
            else -> 0L
        }
        // "clear": a film's picture baked unshaded, not one kept from when it was shaded.
        val film = if (wp.kind == WallpaperKind.Live || wp.kind == WallpaperKind.Video) "|clear" else ""
        return "${wp.id}|$stamp|${screenW}x$screenH|${BuildConfig.VERSION_CODE}$film|${crop(wp.id).encode()}"
    }

    /**
     * Puts the last baked backdrop up at once, on the main thread, so Home's first frame has it. Even
     * one that is out of date (a new day's photo): it is the picture Home last showed, and the fresh
     * one crossfades in once baked. Not in "Follow App", which has no backdrop.
     *
     * The whole picture, not a small stand-in: a scaled-down copy on the first frames and the full
     * one swapped in a moment later was the same picture drawn twice, and read as a flash (the
     * owner, 2026-12-04). Decoding it here costs tens of milliseconds, against a second for one
     * baked cold.
     */
    private fun loadBaked() {
        if (selectedId == AUTO) return
        runCatching {
            val key = File(bakedDir, "key").takeIf { it.exists() }?.readText() ?: return
            val home = BitmapFactory.decodeFile(File(bakedDir, "home.jpg").path) ?: return
            // The glass, kept small (320×180): a read of a few milliseconds either way.
            val frost = File(bakedDir, "frost.jpg").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
                ?: BitmapFactory.decodeFile(File(bakedDir, "frost.png").path) ?: return
            if (home.width != screenW || home.height != screenH) return
            // The window's own copy: kept beside them, made here once for an install that has none
            // yet (an update, or the first bake of a size), so the window never starts on black.
            val window = File(bakedDir, "window.jpg").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
                ?: Images.windowCopy(home)
            windowBackdrop = window.asImageBitmap()
            backdrop = home.asImageBitmap()
            frosted = frost.asImageBitmap()
            bakedKey = key
        }.onFailure { Log.w(TAG, "could not read the baked backdrop", it) }
    }

    private suspend fun saveBaked(key: String, home: Bitmap, frost: Bitmap, window: Bitmap? = null) {
        bakedKey = key
        withContext(backdropWriter) {
            runCatching {
                // The key last, so a write cut short is never taken for a good one.
                File(bakedDir, "key").delete()
                File(bakedDir, "home.jpg").outputStream().use { home.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                // The glass is only ever seen blurred: JPEG keeps it as good to the eye as PNG did,
                // at a sixth of the bytes and a read that costs a few milliseconds less.
                File(bakedDir, "frost.jpg").outputStream().use { frost.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                // The window's copy: 320×180, a few KB, read first at the next start.
                File(bakedDir, "window.jpg").outputStream().use { (window ?: Images.windowCopy(home)).compress(Bitmap.CompressFormat.JPEG, 88, it) }
                // Installs from before this kept the glass as a PNG, and 0.49 a stand-in: nothing reads them now.
                File(bakedDir, "frost.png").delete()
                File(bakedDir, "preview.jpg").delete()
                File(bakedDir, "key").writeText(key)
            }.onFailure { Log.w(TAG, "could not keep the baked backdrop", it) }
            keepForLockedBoot()
        }
    }

    /**
     * Before the user is unlocked at power-on, Home can read only device-protected storage, so the
     * baked picture is copied there and MainActivity shows it until the rest can be read. Only
     * that picture: settings, the parental PIN, photos and icons stay in credential storage. Not
     * in "Follow App", which has no picture of its own.
     */
    fun lockedBootBackdrop(context: Context): File? =
        if (Build.VERSION.SDK_INT >= 24) File(context.createDeviceProtectedStorageContext().filesDir, "boot-backdrop.jpg") else null

    private fun keepForLockedBoot() {
        val copy = lockedBootBackdrop(app) ?: return
        runCatching {
            val source = File(bakedDir, "home.jpg")
            if (selectedId == AUTO || !source.exists()) { copy.delete(); return }
            if (copy.exists() && copy.lastModified() >= source.lastModified()) return
            val part = File(copy.parentFile, copy.name + ".part")
            source.copyTo(part, overwrite = true)
            check(part.renameTo(copy))
        }.onFailure { Log.w(TAG, "could not keep the backdrop for a locked boot", it) }
    }

    /**
     * The frame a moving wallpaper film stopped on becomes the wallpaper's picture: frosted
     * and kept for the next start. Returns once Home has it. [frame] is screen-sized and is used up.
     * It was [atMs] into [film], where the film picks up when it next moves ([liveSpot]).
     */
    /**
     * [frame] shows as the picture at once, before [useLiveFrame] has kept and frosted it: the
     * aerial film let go into an app shows its last frame rather than black (LiveWallpaper).
     */
    // A captured frame may be shown immediately, then persisted with its glass.
    // Keep the same Compose identity to avoid blending a bitmap with itself.
    private fun displayFrame(frame: Bitmap) {
        if (backdrop?.asAndroidBitmap() !== frame) backdrop = frame.asImageBitmap()
    }

    fun showLiveFrame(frame: Bitmap) {
        if (!moves()) return
        backdropJob?.cancel()
        displayFrame(frame)
    }

    /** A frame of the aerial film made ready to be the picture ([prepareLiveFrame]), its glass made. */
    class PreparedFrame(val frame: Bitmap, val frost: Bitmap)

    /** The slow part of a picture ahead of time, off the main thread: its glass (Images.frost). */
    suspend fun prepareLiveFrame(frame: Bitmap): PreparedFrame =
        withContext(Dispatchers.Default) { PreparedFrame(frame, Images.frost(frame)) }

    /**
     * [prepared] becomes the moving wallpaper's picture at once, as film [film] at [atMs]; its file
     * and the baked Home are written after, apart, so Home coming back on it does not wait for them
     * (the screensaver's pictures: LiveWallpaper.SaverFrames for the aerials, VideoSaverFrames for
     * the owner's videos). Not a film the wallpaper does not play (another video than the one chosen).
     */
    fun applyLiveFrame(prepared: PreparedFrame, film: String, atMs: Long): Boolean {
        val id = selectedId
        if (!moves()) return false
        val video = isVideo(id)
        if (id.startsWith(VIDEO_PREFIX) && film != id.removePrefix(VIDEO_PREFIX)) return false
        backdropJob?.cancel()
        if (video) videoLeftHere = null else leftHere = null
        val key = if (video) "video" else "live"
        prefs.edit { putString("${key}_film", film).putLong("${key}_at", atMs).remove("${key}_left_film").remove("${key}_left_at") }
        // The frame is both the film's own card and the card that plays them all in turn (useLiveFrame).
        synchronized(thumbs) { thumbs.remove(id); if (video) { thumbs.remove(VIDEOS); thumbs.remove(VIDEO_PREFIX + film) } }
        displayFrame(prepared.frame)
        frosted = prepared.frost.asImageBitmap()
        pictureVersion++
        val target = if (video) videoFrame else liveFrame
        scope.launch(Dispatchers.IO) {
            val part = File(target.path + ".part")
            runCatching { part.outputStream().use { prepared.frame.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
                .onFailure { Log.w(TAG, "could not keep the film's frame", it) }
            if (part.exists() && !part.renameTo(target)) part.delete()
            if (video) videoFilms(VIDEOS).firstOrNull { it.id == film }?.let { keepPoster(it, prepared.frame) }
            if (selectedId == id) resolve(id)?.let { saveBaked(bakedKey(it), prepared.frame, prepared.frost) }
        }
        return true
    }

    suspend fun useLiveFrame(frame: Bitmap, film: String, atMs: Long, wanted: () -> Boolean = { true }): Boolean {
        if (!moves()) return false
        val id = selectedId
        val key = if (isVideo(id)) "video" else "live"
        val target = if (isVideo(id)) videoFrame else liveFrame
        // A cancelled poster and the final paused frame can overlap. Never share a
        // staging file or publish an old poster after the decoder has moved on.
        val part = File(target.path + "." + java.util.UUID.randomUUID() + ".part")
        var pending: Bitmap? = null
        val frost = try {
            val glass = withContext(Dispatchers.Default) {
                runCatching { part.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
                    .onFailure { Log.w(TAG, "could not keep the film's frame", it) }
                ensureActive()
                Images.frost(frame).also { pending = it }
            }
            if (!wanted() || selectedId != id) return false
            if (isVideo(id)) withContext(Dispatchers.IO) {
                videoFilms(VIDEOS).firstOrNull { it.id == film }?.let { keepPoster(it, frame) }
            }
            if (!wanted() || selectedId != id) return false
            backdropJob?.cancel()
            if (part.exists()) part.renameTo(target)
            if (isVideo(id)) videoLeftHere = null else leftHere = null
            prefs.edit { putString("${key}_film", film).putLong("${key}_at", atMs).remove("${key}_left_film").remove("${key}_left_at") }
            pending = null
            glass
        } finally {
            pending?.recycle()
            part.delete()
        }
        // The frame is both the film's own card and the card that plays them all in turn.
        synchronized(thumbs) { thumbs.remove(id); if (isVideo(id)) { thumbs.remove(VIDEOS); thumbs.remove(VIDEO_PREFIX + film) } }
        displayFrame(frame)
        frosted = frost.asImageBitmap()
        pictureVersion++
        resolve(id)?.let { saveBaked(bakedKey(it), frame, frost) }
        return true
    }

    /**
     * Where the aerial film goes on from: where it was let go without a frame taken ([leftLiveSpot]),
     * else the moment the wallpaper's picture was taken from, so the film starts again on the
     * picture on screen rather than cutting to another place. Null until one has stopped on a frame.
     */
    fun liveSpot(): Pair<String, Long>? = leftLiveSpot() ?: livePictureSpot()

    /** The film and moment the wallpaper's picture was taken from. */
    fun livePictureSpot(): Pair<String, Long>? {
        val film = prefs.getString("live_film", null)?.takeIf { it.isNotEmpty() } ?: return null
        return film to prefs.getLong("live_at", 0L)
    }

    /**
     * Where the aerial film was let go with no frame taken, past the picture: Home went behind an
     * app, or a screensaver of aerials played on from the wallpaper's film. Without it the film
     * started again from the same picture every time, and the wallpaper never changed (Weibo
     * report, 2026-10-28). Null once the picture has caught up ([useLiveFrame]).
     */
    fun leftLiveSpot(): Pair<String, Long>? {
        leftHere?.let { return it }
        val film = prefs.getString("live_left_film", null)?.takeIf { it.isNotEmpty() } ?: return null
        return film to prefs.getLong("live_left_at", 0L)
    }

    /**
     * The newest left spot, ahead of prefs: the screensaver moves it on every second, so Home comes
     * back on its film and moment, and writes it to prefs only now and then ([leaveLiveFilm]).
     */
    @Volatile
    private var leftHere: Pair<String, Long>? = null

    /**
     * The aerial film was let go at [atMs] into [film] with no frame taken: it goes on from there.
     * Not [persist]ed: kept in memory only, for a screensaver that reports where it is every second.
     */
    /** Forgets where the film was let go: it goes on from the picture's own moment ([liveSpot]). */
    fun dropLeftLiveSpot() {
        leftHere = null
        prefs.edit { remove("live_left_film").remove("live_left_at") }
    }

    fun leaveLiveFilm(film: String, atMs: Long, persist: Boolean = true) {
        // Kept whatever the wallpaper: a screensaver of aerials over another one leaves its film
        // here too, so the aerial wallpaper chosen later begins on it (AerialSet).
        if (!persist) { leftHere = film to atMs; return }
        val picture = livePictureSpot()
        // Let go where the picture is (stopped there, or never moved): nothing to catch up.
        if (picture != null && picture.first == film && abs(picture.second - atMs) < SAME_SPOT_MS) {
            leftHere = null
            prefs.edit { remove("live_left_film").remove("live_left_at") }
        } else {
            leftHere = film to atMs
            prefs.edit { putString("live_left_film", film).putLong("live_left_at", atMs) }
        }
    }

    /**
     * Where the owner's video wallpaper was let go (into an app, or a screensaver of its own), held
     * in memory until a frame of it, or a later one, is the picture: a screensaver of their videos
     * starts from here (HomeVideo.start), as the picture behind the app may still be on its way.
     */
    @Volatile
    private var videoLeftHere: Pair<String, Long>? = null

    fun leaveVideo(film: String, atMs: Long) { videoLeftHere = film to atMs }

    fun videoLeftSpot(): Pair<String, Long>? = videoLeftHere

    /** The same for the owner's videos: which one and where it last stopped. */
    fun videoSpot(): Pair<String, Long>? {
        val film = prefs.getString("video_film", null)?.takeIf { it.isNotEmpty() } ?: return null
        return film to prefs.getLong("video_at", 0L)
    }

    /** The owner's videos changed (sent or deleted from the phone): their cards come or go. */
    internal fun saverVideosChanged() {
        synchronized(thumbs) { thumbs.keys.removeAll { key -> isVideo(key) && items.any { it.id == key && it.saverOnly } } }
        rebuildList()
    }

    fun videosChanged() {
        synchronized(thumbs) { thumbs.keys.removeAll { isVideo(it) } }
        rebuildList()
        // The film the frame was taken from gone: so is the frame.
        val spot = prefs.getString("video_film", null)
        if (spot != null && items.none { it.id == VIDEO_PREFIX + spot && !it.saverOnly }) {
            videoFrame.delete()
            prefs.edit { remove("video_film").remove("video_at") }
        }
        // The chosen one deleted: the others in turn, if any are left.
        if (isVideo() && items.none { it.id == selectedId && !it.saverOnly }) {
            select(if (items.any { it.id == VIDEOS && !it.saverOnly }) VIDEOS else defaultBackdrop)
        }
        else if (isVideo()) rebuildBackdrop()
    }

    /** The TV inputs Home lists that can play behind it, as (TvInputInfo id, name). */
    fun setSources(list: List<Pair<String, String>>) {
        if (list == sources) return
        sources = list
        rebuildList()
    }

    /**
     * The glass for a moving wallpaper film that has just stopped, from a small frame near it: the
     * plate can stand over the paused film at once, before the exact frame is decoded for
     * [useLiveFrame]. [frame] is used up.
     */
    suspend fun useLiveFrost(frame: Bitmap) {
        if (selectedId != LIVE) return
        backdropJob?.cancel()
        // The frame the plate's glass was made from while the film moved: that glass, at once.
        frosted = filmFrost?.takeIf { frame === filmFrostOf }
            ?: withContext(Dispatchers.Default) { Images.frost(frame) }.asImageBitmap()
    }

    /**
     * The glass for a moving film: a small frame of it taken every few seconds while it plays
     * (LiveWallpaper, VideoWallpaper), frosted. Null until the first, when [frosted] (the frame
     * the film started from) stands in.
     */
    var filmFrost by mutableStateOf<ImageBitmap?>(null); private set
    private var filmFrostOf: Bitmap? = null

    suspend fun useFilmFrost(frame: Bitmap) {
        if (!moves()) return
        filmFrost = withContext(Dispatchers.Default) { Images.frost(frame) }.asImageBitmap()
        filmFrostOf = frame
    }

    /**
     * Where no frame can be taken while the film moves (LiveWallpaper.sampleGlass): the glass of the
     * frame it started from ([frosted]), blurred down to its broad colours, so the shapes that move
     * on behind the plate do not show twice through it.
     */
    suspend fun useStillFilmFrost() {
        val start = frosted ?: return
        if (!moves()) return
        filmFrostOf = null
        filmFrost = withContext(Dispatchers.Default) {
            val src = start.asAndroidBitmap()
            val quarter = Bitmap.createScaledBitmap(src, src.width / 4, src.height / 4, true)
            Images.frost(Bitmap.createScaledBitmap(quarter, 16, 9, true))
        }.asImageBitmap()
    }

    fun dropFilmFrost() {
        filmFrost = null
        filmFrostOf = null
    }

    private val clipGlassDir by lazy { File(app.filesDir, "clip-glass").apply { mkdirs() } }
    private val clipGlassMade = mutableSetOf<String>()

    /**
     * The grid's glass while the aerial wallpaper shows [clip][showClipGlass]: one for each film,
     * made once from the first frame taken of it ([keepClipGlass]) and kept on disk, so the grid
     * comes in on the same glass wherever the film stopped, and a film met again has it at once
     * (issue #727: a glass made where the film stopped came in seconds late, or changed in sight).
     */
    var clipGlass by mutableStateOf<Pair<String, ImageBitmap>?>(null); private set

    /** Shows [clip]'s glass if it has one: from memory, else from disk. */
    suspend fun showClipGlass(clip: String?) {
        if (clip == null || clipGlass?.first == clip) return
        val file = File(clipGlassDir, "$clip.png")
        val bmp = withContext(Dispatchers.IO) { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }
        if (bmp != null) clipGlass = clip to bmp.asImageBitmap()
    }

    /** [frame], a small frame of [clip], becomes its glass unless it has one already. */
    suspend fun keepClipGlass(clip: String, frame: Bitmap, showing: () -> String?) {
        if (clip in clipGlassMade) return
        clipGlassMade += clip
        val file = File(clipGlassDir, "$clip.png")
        val bmp = withContext(Dispatchers.IO) {
            if (file.exists()) return@withContext BitmapFactory.decodeFile(file.path)
            val started = System.nanoTime()
            val frost = Images.frost(frame)
            DiagLog.i("clip glass made in ${(System.nanoTime() - started) / 1_000_000} ms")
            runCatching { file.outputStream().use { frost.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                .onFailure { Log.w(TAG, "could not keep the clip's glass", it) }
            frost
        } ?: return
        if (showing() == clip) clipGlass = clip to bmp.asImageBitmap()
    }

    /** Puts back the glass from before [useLiveFrost] when the exact frame could not be had. */
    fun restoreFrost(before: ImageBitmap?) {
        if (selectedId == LIVE && before != null) frosted = before
    }

    private val illustrated = mapOf(
        "set:bamboo" to (R.drawable.set_bamboo to R.string.rim_bamboo),
        "set:wisteria" to (R.drawable.set_wisteria to R.string.rim_wisteria),
    )

    internal fun builtinPicture(resources: Resources, id: String, w: Int, h: Int): Bitmap? {
        if (id.startsWith("grad:")) return Gradients.byKey(id.removePrefix("grad:"))?.let { Gradients.render(it, w, h) }
        val cover = Cover.find(id)
        val res = cover?.drawable ?: illustrated[id]?.first ?: return null
        if (cover != null && cover.cell >= 0) {
            // Decode one 16:9 tile from the atlas without allocating the full image.
            @Suppress("DEPRECATION")
            val decoder = resources.openRawResource(res).use { android.graphics.BitmapRegionDecoder.newInstance(it, false) } ?: return null
            try {
                val x = cover.cell % 4
                val y = cover.cell / 4
                val area = android.graphics.Rect(x * decoder.width / 4 + 2, y * decoder.height / 4 + 2,
                    (x + 1) * decoder.width / 4 - 2, (y + 1) * decoder.height / 4 - 2)
                val part = decoder.decodeRegion(area, BitmapFactory.Options().apply { inMutable = true }) ?: return null
                return Bitmap.createScaledBitmap(part, w, h, true).also { if (it !== part) part.recycle() }
            } finally {
                decoder.recycle()
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, res, options)
        options.inJustDecodeBounds = false
        options.inMutable = true
        options.inSampleSize = 1
        while (options.outWidth / (2 * options.inSampleSize) >= w.coerceAtLeast(1) &&
            options.outHeight / (2 * options.inSampleSize) >= h.coerceAtLeast(1)) options.inSampleSize *= 2
        val bitmap = BitmapFactory.decodeResource(resources, res, options) ?: return null
        if (w == bitmap.width && h == bitmap.height || cover == null && w >= bitmap.width && h >= bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, w, h, true).also { if (it !== bitmap) bitmap.recycle() }
    }

    private fun rebuildList() {
        val daily = readDailyIndex().map { Wallpaper("daily:${it.first}", WallpaperKind.Daily, it.second, it.third) }
        val zh = Locale.getDefault().language == "zh"
        val builtins = Gradients.presets.map { Wallpaper("grad:${it.key}", WallpaperKind.Builtin, if (zh) it.nameZh else it.nameEn) } +
            illustrated.map { (id, art) -> Wallpaper(id, WallpaperKind.Builtin, app.getString(art.second)) } +
            Cover.entries.map { Wallpaper(it.id, WallpaperKind.Builtin, app.getString(it.label)) }
        val photos = (photoDir.listFiles { f -> f.extension == "jpg" } ?: emptyArray())
            .sortedByDescending { it.lastModified() }
            .map { Wallpaper("photo:${it.nameWithoutExtension}", WallpaperKind.Photo, if (zh) "我的照片" else "My Photo", saverOnly = it.name.startsWith("saver-")) }
        val auto = Wallpaper(AUTO, WallpaperKind.Auto, app.getString(R.string.wg_follow_app))
        val live = Wallpaper(LIVE, WallpaperKind.Live, if (zh) "航拍" else "Scenic flights")
        // All of them in turn, then each on its own (#762); the pickers show the first only for two or more.
        val localVideos = ScreensaverVideos.all(app)
        val films = localVideos.map {
            Wallpaper(VIDEO_PREFIX + it.id, WallpaperKind.Video, it.name.substringBeforeLast('.').ifBlank { it.name }, saverOnly = it.saverOnly)
        }
        val catalog = (photos + films).map { item ->
            when (prefs.getString("scope:" + item.id, null)) {
                "both" -> item.copy(saverOnly = false)
                "wall" -> item.copy(saverOnly = false, wallpaperOnly = true)
                "saver" -> item.copy(saverOnly = true)
                "library" -> item.copy(saverOnly = true, wallpaperOnly = true)
                else -> item
            }
        }
        val available = catalog.filter { !prefs.contains("trash:" + it.id) }
        val videoItems = available.filter { it.kind == WallpaperKind.Video }
        val videos = if (videoItems.isEmpty()) emptyList() else
            listOf(Wallpaper(VIDEOS, WallpaperKind.Video, if (zh) "我的视频 · 轮播" else "My Videos, In Turn", saverOnly = videoItems.all { it.saverOnly })) +
                videoItems
        val inputs = sources.map { (id, name) -> Wallpaper(SOURCE_PREFIX + id, WallpaperKind.Source, name) }
        items = listOf(live) + videos + daily + builtins + available.filter { it.kind == WallpaperKind.Photo } + auto + inputs
        if (saverPicks.isNotEmpty() || saverOptions.favorites.isNotEmpty()) {
            val valid = items.filter { it.isSaverMedia }.map { it.id }.toSet()
            val collectible = items.filter { it.isCollectible }.map { it.id }.toSet()
            if (!valid.containsAll(saverPicks) || !collectible.containsAll(saverOptions.favorites)) {
                saverPicks = saverPicks.intersect(valid)
                saverOptions = saverOptions.copy(favorites = saverOptions.favorites.intersect(collectible))
                prefs.edit {
                    putStringSet("saver_picks", saverPicks)
                    putStringSet("saver_favorites", saverOptions.favorites)
                }
            }
        }
        val files = localVideos.associate { VIDEO_PREFIX + it.id to it.file }
        library = catalog.mapNotNull { item ->
            if (item.id in purging) return@mapNotNull null
            val file = files[item.id] ?: fileFor(item) ?: return@mapNotNull null
            MediaEntry(item, file, item.id in saverOptions.favorites, crop(item.id), prefs.getLong("trash:" + item.id, 0L))
        }
    }

    private fun readDailyIndex(): List<Triple<String, String, String>> = runCatching {
        val arr = JSONArray(File(dailyDir, "index.json").readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Triple(o.getString("date"), o.getString("title"), o.getString("caption"))
        }.filter { File(dailyDir, it.first + ".jpg").exists() }
    }.getOrDefault(emptyList())

    private var lastDailyRefresh = 0L
    private var dailyFailed = false

    /**
     * Bing publishes one photo a day, at midnight in China; checking a few times a day is plenty,
     * plus once the day has turned (the date-change broadcast, or the first look after it), retried
     * every half hour until the new photo is out: a TV left on Home overnight kept yesterday's
     * photo for up to six hours (issue #286). A check that failed, usually because the TV was on
     * before its network was, is retried as soon as the network connects ([networkCameUp]), or
     * else a few minutes later (issue #129).
     */
    fun refreshDailyIfStale(networkCameUp: Boolean = false) {
        if (!started || selectedId != LATEST_DAILY || refreshingDaily) return
        val since = System.currentTimeMillis() - lastDailyRefresh
        // A clock set back (a TV that booted ahead of the time) makes since negative: due as well.
        val due = since < 0 || since >= 6 * 60 * 60 * 1000L ||
            (dailyFailed && (networkCameUp || since >= 10 * 60 * 1000L)) ||
            (!hasTodaysDaily() && since >= DAILY_RETRY_MS)
        if (due) scope.launch { refreshDaily() }
    }

    /**
     * Whether the newest photo on hand is still the current one. Bing's `startdate` is not the day
     * the photo is shown in China: the one up from 00:00 on the 20th (China time) is dated the 19th,
     * its `fullstartdate` 202611191600 being UTC (checked against cn.bing.com 2026-11-20). Compared
     * with China's date, today's photo never seemed to be there: the half-hourly retry ran all day,
     * and a Home coming back after midnight within half an hour of one did not look again, so the
     * new photo waited for the next round (Sony BRAVIA 2015, Android 7, issue #1630). The next photo
     * is due a day after the newest one's start; an index from before has no start and is fetched.
     */
    private fun hasTodaysDaily(): Boolean = runCatching {
        val arr = JSONArray(File(dailyDir, "index.json").readText())
        dailyIsCurrent((0 until arr.length()).map { arr.getJSONObject(it).optString("start") }, System.currentTimeMillis())
    }.getOrDefault(false)

    private var dailyRetry: Job? = null

    /** Looks again in half an hour while today's photo is not out; Home may stay up all night. */
    private fun retryDailyLater() {
        dailyRetry?.cancel()
        if (selectedId != LATEST_DAILY || hasTodaysDaily()) return
        dailyRetry = scope.launch {
            kotlinx.coroutines.delay(DAILY_RETRY_MS)
            refreshDailyIfStale()
        }
    }

    private var refreshingDaily = false
    @Volatile private var browsingDaily = false

    internal fun browseDaily(open: Boolean) {
        browsingDaily = open
        if (!started || !open || refreshingDaily) return
        val age = System.currentTimeMillis() - lastDailyRefresh
        if (lastDailyRefresh == 0L || age < 0 || age >= DAILY_RETRY_MS) {
            scope.launch { refreshDaily() }
        }
    }

    internal fun favoriteWallpaper(id: String) {
        val current = saverOptions.favorites
        val next = if (id in current) current - id else current + id
        saverOptions = saverOptions.copy(favorites = next)
        prefs.edit { putStringSet("saver_favorites", next) }
        library = library.map { if (it.item.id == id) it.copy(favorite = id in next) else it }
    }

    private fun keepDaily(id: String) = id == personalId || Editions.usesWallpaper(id) ||
        id in saverOptions.favorites

    private suspend fun refreshDaily() {
        if (refreshingDaily || !started) return
        refreshingDaily = true
        try {
            // The feed owns only the daily directory. Never hold the user import mutex across network I/O.
            fetchDaily()
        } finally {
            refreshingDaily = false
        }
    }

    private fun dailyWanted() = selectedId == LATEST_DAILY || browsingDaily

    private suspend fun fetchDaily() {
        if (!dailyWanted()) return
        lastDailyRefresh = System.currentTimeMillis()
        val added = withContext(Dispatchers.IO) {
            val pending = mutableListOf<File>()
            fun stage(name: String) = File(dailyDir, "$name.part").also { pending.add(it) }
            try {
                runCatching {
                    // The market sets the language of the captions; Bing has no Russian or Ukrainian ones
                    // (it answers those markets in English), so everything but Chinese asks for English.
                    val market = if (Locale.getDefault().language == "zh") "zh-CN" else "en-US"
                    // Each market has its own photo for a given date, and the files are named by date.
                    val marketFile = File(dailyDir, "market")
                    // No file: kept before markets were told apart, which was always zh-CN.
                    val before = marketFile.takeIf { it.exists() }?.readText() ?: "zh-CN"
                    val feed = "https://cn.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=$market"
                    val json = readDaily(feed) { JSONObject(it.bufferedReader().readText()) } ?: return@withContext false
                    // Only once the new market's list is here: offline, the photos on hand stay.
                    if (!dailyWanted()) return@withContext false
                    val previous = runCatching { JSONArray(File(dailyDir, "index.json").readText()) }.getOrNull()
                    // Retain the last usable index and photos until all downloads have succeeded.
                    val replacements = mutableMapOf<File, File>()
                    val images = json.getJSONArray("images")
                    val index = JSONArray()
                    for (i in 0 until images.length()) {
                        if (!dailyWanted()) return@withContext false
                        val img = images.getJSONObject(i)
                        val date = img.getString("startdate")
                        check(date.length == 8 && date.all { it in '0'..'9' })
                        val file = File(dailyDir, "$date.jpg")
                        if (!file.exists() || (before != market && !keepDaily("daily:$date"))) {
                            // url is the 1920×1080 picture; a UI drawn above 1080p gets the UHD one, and
                            // so does a portrait one, which shows only its middle, 1080 px tall in the small one.
                            val path = if (screenW > 1920 || screenH > 1080) img.getString("urlbase") + "_UHD.jpg" else img.getString("url")
                            val staging = stage(date)
                            // Stream to disk so a UHD photo never needs a second in-memory copy.
                            val complete = readDaily("https://cn.bing.com" + path) { input ->
                                staging.outputStream().use { out ->
                                    val buffer = ByteArray(32 * 1024)
                                    while (dailyWanted()) {
                                        val count = input.read(buffer)
                                        if (count == -1) return@readDaily true
                                        out.write(buffer, 0, count)
                                    }
                                    false
                                }
                            }
                            if (complete != true || !dailyWanted()) return@withContext false
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(staging.path, bounds)
                            check(bounds.outWidth > 0 && bounds.outHeight > 0)
                            replacements[staging] = file
                        }
                        val copyright = img.optString("copyright")
                        val title = img.optString("title").ifBlank { copyright.substringBefore(" (").ifBlank { date } }
                        index.put(
                            JSONObject().put("date", date).put("title", title).put("caption", copyright)
                                .put("start", img.optString("fullstartdate")),
                        )
                    }
                    if (index.length() == 0) return@withContext false
                    // A pinned/favorite date can outlive Bing's rolling eight-day index.
                    val incoming = (0 until index.length()).map { index.getJSONObject(it).getString("date") }.toSet()
                    if (previous != null) for (i in 0 until previous.length()) {
                        val old = previous.getJSONObject(i)
                        val date = old.getString("date")
                        if (date !in incoming && keepDaily("daily:" + date)) index.put(old)
                    }
                    if (!dailyWanted()) return@withContext false
                    val staging = stage("index")
                    staging.writeText(index.toString())
                    for ((part, image) in replacements) {
                        check(part.renameTo(image))
                        synchronized(thumbs) { thumbs.remove("daily:" + image.nameWithoutExtension) }
                    }
                    check(staging.renameTo(File(dailyDir, "index.json")))
                    if (before != market || !marketFile.exists()) marketFile.writeText(market)
                    val keep = (0 until index.length()).map { index.getJSONObject(it).getString("date") + ".jpg" }.toSet()
                    dailyDir.listFiles { f -> f.extension == "jpg" && f.name !in keep }?.forEach { it.delete() }
                    true
                }.onFailure { Log.w(TAG, "daily photos unavailable", it) }.isSuccess
            } finally {
                pending.forEach { it.delete() }
            }
        }
        dailyFailed = !added && dailyWanted()
        if (!added && !dailyFailed) lastDailyRefresh = 0L
        retryDailyLater()
        if (added) {
            val latest = resolve(LATEST_DAILY)?.id
            rebuildList()
            if (latest != resolve(LATEST_DAILY)?.id) pictureVersion++
            if (selectedId.startsWith("daily:")) rebuildBackdrop()
        }
    }

    private fun <T> readDaily(url: String, read: (InputStream) -> T): T? {
        if (!dailyWanted()) return null
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        return try { c.inputStream.use(read) } finally { c.disconnect() }
    }

    // ---- uploads ----

    /** Stores an uploaded picture, halved until its longer side is under 5120 px, and returns its id. */
    suspend fun addPhoto(input: InputStream, selectNow: Boolean = true): String? {
        val staged = withContext(Dispatchers.IO) {
            val tmp = File.createTempFile("upload", ".bin", app.cacheDir)
            try {
                tmp.outputStream().use { input.copyTo(it) }
                tmp
            } catch (e: Throwable) {
                tmp.delete()
                throw e
            }
        }
        return try {
            addPhotoFile(staged, asWallpaper = true, selectNow = selectNow)
        } finally {
            staged.delete()
        }
    }

    /** Reuse the importer's staged file. Only complete, upright JPEGs enter the shared library. */
    internal suspend fun addPhotoFile(tmp: File, asWallpaper: Boolean, selectNow: Boolean = asWallpaper): String? = io.withLock {
        val id = withContext(Dispatchers.IO) {
            val digest = MediaFiles.digest(tmp)
            val candidates = library.filter { it.item.kind == WallpaperKind.Photo && it.file.exists() }
            candidates.firstOrNull { MediaFiles.duplicate(app, it.file, digest) }?.let { return@withContext it.item.id }
            val output = File.createTempFile("photo-", ".part", photoDir)
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmp.path, bounds)
                if (bounds.outWidth <= 0) return@withContext null
                // Stored upright: the JPEG written below keeps no EXIF, so the turn is applied now.
                val orientation = Images.exifOrientation(tmp)
                // By the longer side, turned or not: by the width alone a tall, narrow picture (a long
                // screenshot, a portrait panorama) was decoded whole, tens of MB on a TV with little memory
                // (issue #1651, Null9797's review).
                val longest = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (longest / (sample * 2) >= 2560) sample *= 2
                val decoded = BitmapFactory.decodeFile(tmp.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
                val bmp = Images.upright(decoded, orientation)
                val name = (if (asWallpaper) "" else "saver-") + System.currentTimeMillis().toString(36)
                try {
                    if (!output.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }) return@withContext null
                } finally {
                    bmp.recycle()
                }
                val normalized = MediaFiles.digest(output)
                candidates.firstOrNull { it.file.length() == output.length() && MediaFiles.duplicate(app, it.file, normalized) }
                    ?.let { return@withContext it.item.id }
                val dest = File(photoDir, "$name.jpg")
                if (dest.exists() || !output.renameTo(dest)) return@withContext null
                MediaFiles.remember(app, dest, digest, normalized)
                "photo:$name"
            } finally {
                output.delete()
            }
        }
        if (id != null) {
            if (!reuse(id, asWallpaper)) rebuildList()
            if (asWallpaper && selectNow) select(id)
        }
        id
    }

    internal var library by mutableStateOf<List<MediaEntry>>(emptyList())
        private set

    private fun crop(id: String) = Crop.parse(prefs.getString("crop:$id", null)) ?: Crop()

    internal var cropRevision by mutableIntStateOf(0)
        private set

    internal fun setCrop(id: String, next: Crop): Boolean {
        if (items.none { it.id == id && it.kind == WallpaperKind.Photo }) return false
        prefs.edit { putString("crop:$id", next.encode()) }
        synchronized(thumbs) { thumbs.remove(id) }
        pictureVersion++
        cropRevision++
        library = library.map { if (it.item.id == id) it.copy(crop = next) else it }
        if (resolve()?.id == id) rebuildBackdrop()
        return true
    }

    internal fun videoImported(id: String, asWallpaper: Boolean) {
        if (!reuse(id, asWallpaper)) {
            if (asWallpaper) videosChanged() else saverVideosChanged()
        }
    }

    private fun reuse(id: String, asWallpaper: Boolean): Boolean {
        val old = library.firstOrNull { it.item.id == id } ?: return false
        if (old.deleted != 0L) changeMedia(setOf(id), "restore", restoreSelection = false)
        if (if (asWallpaper) old.item.saverOnly else old.item.wallpaperOnly) {
            changeMedia(setOf(id), if (old.usage != "library") "both" else if (asWallpaper) "wall" else "saver")
        }
        return true
    }

    fun deletePhoto(id: String) {
        if (id.startsWith("photo:")) changeMedia(setOf(id), "delete")
    }

    /** One main-thread transaction per batch. Tombstones keep originals and crops recoverable. */
    internal fun changeMedia(ids: Set<String>, action: String, restoreSelection: Boolean = true): Boolean {
        val rows = library.filter {
            it.item.id in ids && (it.deleted != 0L) == (action == "restore") && it.item.id !in purging
        }
        if (rows.isEmpty() || rows.size != ids.size) return false
        val now = System.currentTimeMillis()
        val edit = prefs.edit()
        val favorites = saverOptions.favorites.toMutableSet()
        val picks = saverPicks.toMutableSet()
        val removed = mutableSetOf<String>()
        var reactivate: String? = null
        for (row in rows) {
            val id = row.item.id
            when (action) {
                "like" -> favorites.add(id)
                "unlike" -> favorites.remove(id)
                "restore" -> {
                    edit.remove("trash:$id").remove("undo:$id")
                    val previous = prefs.getString("undo:$id", "").orEmpty()
                    if ('p' in previous) picks.add(id)
                    if ('f' in previous) favorites.add(id)
                    if (restoreSelection && 'a' in previous && selectedId == defaultBackdrop) reactivate = id
                }
                "delete" -> {
                    edit.putLong("trash:$id", now).putString("undo:$id", buildString {
                        if (picks.remove(id)) append('p')
                        if (favorites.remove(id)) append('f')
                        if (selectedId == id) append('a')
                    })
                    removed.add(id)
                }
                "removeWall", "removeSaver", "wall", "saver", "both" -> {
                    val usage = when (action) {
                        "removeWall" -> if (row.item.wallpaperOnly) "library" else "saver"
                        "removeSaver" -> if (row.item.saverOnly) "library" else "wall"
                        else -> action
                    }
                    if (usage == "saver" || usage == "library") removed.add(id)
                    if (usage == "wall" || usage == "library") picks.remove(id)
                    edit.putString("scope:$id", usage)
                }
                else -> return false
            }
        }
        saverPicks = picks.toSet()
        saverOptions = saverOptions.copy(favorites = favorites.toSet())
        edit.putStringSet("saver_picks", saverPicks).putStringSet("saver_favorites", saverOptions.favorites).apply()
        val active = selectedId
        removed.forEach { Editions.forgetWallpaper(it) }
        if (personalId in removed) {
            personalId = defaultBackdrop
            prefs.edit { putString("selected", personalId) }
        }
        synchronized(thumbs) { removed.forEach { thumbs.remove(it) } }
        if (action == "like" || action == "unlike") {
            library = library.map { it.copy(favorite = it.item.id in favorites) }
        } else {
            pictureVersion++
            if (rows.any { it.item.kind == WallpaperKind.Video }) videosChanged() else rebuildList()
            if (reactivate != null) select(reactivate)
            else if (active in removed || active == ROTATE_PHOTOS) rebuildBackdrop()
            schedulePurge()
        }
        return true
    }

    private var purge: Job? = null
    private var purging = emptySet<String>()

    private fun schedulePurge() {
        if (purging.isNotEmpty()) return
        purge?.cancel()
        val lifetime = 24 * 60 * 60 * 1000L
        val oldest = library.filter { it.deleted > 0 }.minOfOrNull { it.deleted } ?: return
        purge = scope.launch {
            kotlinx.coroutines.delay((oldest + lifetime - System.currentTimeMillis()).coerceIn(60_000L, lifetime))
            val cutoff = System.currentTimeMillis() - lifetime
            val expired = library.filter { it.deleted in 1..cutoff }
            purge = null
            if (expired.isEmpty()) schedulePurge() else emptyTrash(expired.associate { it.item.id to it.deleted })
        }
    }

    /** Reject stale confirmations, even if an item was restored and then deleted again. */
    internal suspend fun emptyTrash(request: Map<String, Long>): Boolean {
        if (request.isEmpty() || purging.isNotEmpty()) return false
        val expired = library.filter { it.deleted > 0 && request[it.item.id] == it.deleted }
        if (expired.size != request.size) return false
        purge?.cancel()
        purging = request.keys.toSet()
        library = library - expired.toSet()
        try {
            withContext(Dispatchers.IO) {
                for (entry in expired) runCatching {
                    val id = entry.item.id
                    MediaFiles.forget(app, entry.file)
                    val done = if (entry.item.kind == WallpaperKind.Photo) entry.file.delete()
                        else ScreensaverVideos.delete(app, id.removePrefix(VIDEO_PREFIX))
                    if (done || !entry.file.exists()) prefs.edit {
                        remove("trash:$id").remove("undo:$id").remove("scope:$id").remove("crop:$id")
                    }
                }.onFailure { Log.w(TAG, "Could not empty expired media", it) }
            }
        } finally {
            synchronized(thumbs) { purging.forEach { thumbs.remove(it) } }
            purging = emptySet()
            rebuildList()
            schedulePurge()
        }
        return library.none { it.item.id in request }
    }
}
