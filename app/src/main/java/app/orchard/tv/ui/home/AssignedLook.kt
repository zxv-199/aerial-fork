package app.orchard.tv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.LookAssignments
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.wallpaper.Wallpapers
import java.time.LocalDateTime

/** Automatic selection is a display override. A rotation never rewrites the manual look. */
internal class AssignedLook(val library: LookLibrary, val assignments: LookAssignments) {
    private val effective get() = LookStudioState.preview ?: assignments.selection

    // Keep the reads separate. Browsing only materials must not invalidate every app tile.
    val outline by derivedStateOf { effective?.outline ?: AerialSettings.plateBorder }
    val material by derivedStateOf { effective?.material ?: AerialSettings.plateStyle }
    val icon by derivedStateOf { effective?.iconStyle ?: AerialSettings.iconStyle }
    val focus by derivedStateOf { effective?.focusStyle ?: AerialSettings.focusStyle }
    val accent by derivedStateOf { effective?.focusAccent ?: AerialSettings.focusAccent }
    val status by derivedStateOf { effective?.statusStyle ?: SofaSettings.statusStyle }
}

internal val LocalAssignedLook = compositionLocalOf<AssignedLook> { error("Missing home look") }

@Composable
internal fun appliedLook() = LocalAssignedLook.current.assignments.selection ?: LookSelection.capture()

@Composable
internal fun WithAssignedLook(now: LocalDateTime, restricted: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val library = remember(context) { LookLibrary(context) }
    val selected = Wallpapers.selectedId
    val id = when (selected) {
        Wallpapers.ROTATE_PHOTOS, Wallpapers.LATEST_DAILY -> Wallpapers.resolve()?.id ?: selected
        else -> selected
    }
    val current = remember(library, id, now.hour in 7..18, library.revision, app.orchard.tv.settings.SceneProfiles.manualWallpaper, restricted) {
        val assignment = if (restricted) LookAssignments(id, false, emptyMap()) else library.assignments(id, now.hour)
        AssignedLook(library, assignment)
    }
    CompositionLocalProvider(LocalAssignedLook provides current, content = content)
}
