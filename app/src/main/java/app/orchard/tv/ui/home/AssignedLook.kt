package app.orchard.tv.ui.home

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Cover
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.LookAssignments
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.wallpaper.bakeBackdrop
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime

/** Automatic selection is a display override. A rotation never rewrites the manual look. */
internal class AssignedLook(val library: LookLibrary, val assignments: LookAssignments) {
    private val effective get() = LookStudioState.preview ?: assignments.selection

    // Keep the reads separate. Browsing only materials must not invalidate every app tile.
    val outline by derivedStateOf {
        effective?.outline ?: AerialSettings.plateBorder
    }
    val material by derivedStateOf { effective?.material ?: AerialSettings.plateStyle }
    val icon by derivedStateOf { effective?.iconStyle ?: Editions.nativeIcon ?: AerialSettings.iconStyle }
    val focus by derivedStateOf { effective?.focusStyle ?: AerialSettings.focusStyle }
    val accent by derivedStateOf { effective?.focusAccent ?: AerialSettings.focusAccent }
    val status by derivedStateOf { effective?.statusStyle ?: SofaSettings.statusStyle }
    val display by derivedStateOf {
        val base = AerialSettings.display
        effective?.display(base) ?: base
    }
}

internal val LocalAssignedLook = compositionLocalOf<AssignedLook> { error("Missing home look") }

@Composable
internal fun appliedLook() = LocalAssignedLook.current.assignments.selection ?: LookSelection.capture()

@Composable
internal fun WithAssignedLook(now: LocalDateTime, restricted: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val library = remember(context, Editions.current) { LookLibrary(context) }
    val selected = Wallpapers.selectedId
    val id = when (selected) {
        Wallpapers.ROTATE_PHOTOS, Wallpapers.LATEST_DAILY -> Wallpapers.resolve()?.id ?: selected
        else -> selected
    }
    val current = remember(library, id, now.hour in 7..18, library.revision, app.orchard.tv.settings.SceneProfiles.manualWallpaper, restricted) {
        val assignment = if (restricted) LookAssignments(id, false, emptyMap()) else library.assignments(id, now.hour)
        AssignedLook(library, assignment)
    }
    CompositionLocalProvider(LocalAssignedLook provides current) {
        app.orchard.tv.ui.control.EditionArtHost(content)
    }
}

internal data class StudioWallpaper(val id: String, val home: ImageBitmap, val frost: ImageBitmap)

/** One bounded, cancellable render. No change to the wallpaper picker, film or boot cache. */
@Composable
internal fun rememberStudioWallpaper(): StudioWallpaper? {
    val requested by remember { derivedStateOf { LookStudioState.preview?.wallpaperId } }
    val id = requested?.takeUnless { it == Wallpapers.selectedId }
    val renderer = remember { Mutex() }
    val result by produceState<StudioWallpaper?>(null, id) {
        val item = id?.let { Wallpapers.resolve(it) }
        if (item == null || item.kind == WallpaperKind.Auto || item.kind == WallpaperKind.Source) {
            // A commit starts the full-resolution bake asynchronously. Bridge it with the
            // matching preview, but always reveal the original immediately on cancel.
            if (value?.id == Wallpapers.selectedId) {
                val previous = Wallpapers.backdrop
                withTimeoutOrNull(800) { snapshotFlow { Wallpapers.backdrop }.first { it !== previous } }
            }
            value = null
            return@produceState
        }
        delay(48)
        renderer.withLock {
            val shade = item.kind != WallpaperKind.Video && item.kind != WallpaperKind.Live && Cover.find(id) == null
            renderStudioWallpaper(id, shade, decode = {
                Wallpapers.picture(item, 960, 540, forShading = true)
            }) { value = it }
        }
    }
    return result?.takeIf { id != null || it.id == Wallpapers.selectedId }
}

/** Own the decoded pixels until the main thread accepts them, even if dispatch back is cancelled. */
internal suspend fun renderStudioWallpaper(
    id: String, shade: Boolean, decode: () -> Bitmap?, publish: (StudioWallpaper?) -> Unit,
) {
    val (home, frost) = bakeBackdrop(Dispatchers.Default, shade, window = false, decode)
    publish(if (home != null && frost != null) StudioWallpaper(id, home.asImageBitmap(), frost.asImageBitmap()) else null)
}
