package app.orchard.tv.ui.control

import android.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.orchard.tv.HomeViewModel
import app.orchard.tv.R
import app.orchard.tv.settings.*
import app.orchard.tv.ui.home.appliedLook
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import kotlin.math.roundToInt

private val Scene.label get() = when (this) {
    Scene.Daily -> R.string.scene_daily
    Scene.Cinema -> R.string.scene_film
    Scene.Night -> R.string.scene_night
    Scene.Game -> R.string.scene_play
    Scene.Immersive -> R.string.scene_quiet
    Scene.Showcase -> R.string.scene_show
}

private val Scene.symbol get() = when (this) {
    Scene.Daily -> Glyph.Home
    Scene.Cinema -> Glyph.Play
    Scene.Night -> Glyph.Moon
    Scene.Game -> Glyph.CloudBolt
    Scene.Immersive -> Glyph.CloudSun
    Scene.Showcase -> Glyph.Photo
}

private fun wallpaperHue(): Int? = runCatching {
    val image = (Wallpapers.frosted ?: Wallpapers.backdrop)?.asAndroidBitmap() ?: return null
    val hsv = FloatArray(3)
    var best = .05f
    var hue: Int? = null
    for (x in 1..7) for (y in 1..4) {
        Color.colorToHSV(image.getPixel(image.width * x / 8, image.height * y / 5), hsv)
        val score = hsv[1] * hsv[2]
        if (score > best) {
            best = score
            hue = hsv[0].toInt().coerceIn(0, 359)
        }
    }
    hue
}.getOrNull()

@Composable
private fun TuneSurface(back: () -> Unit) {
    val first = remember { FocusRequester() }
    var ring by remember { mutableStateOf(false) }
    val f = SceneProfiles.finish
    val before = remember { f }
    val hue = remember(Wallpapers.backdrop) { wallpaperHue() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelHeader(stringResource(R.string.scene_adjust), back) {
            DashboardButton(stringResource(if (ring) R.string.scene_plate else R.string.scene_ring),
                Glyph.Switches, Modifier.width(178.dp), first, compact = true) { ring = !ring }
        }
        @Composable
        fun setting(label: Int, current: Int, range: IntRange, increment: Int, update: (Int) -> Finish) {
            fun set(n: Int) = SceneProfiles.adjust(update(n.coerceIn(range)))
            DashboardButton(stringResource(label), Glyph.Switches, Modifier.fillMaxWidth(), compact = true,
                value = if (label == R.string.scene_hue) "$current°" else "$current%",
                step = { set(current + it * increment) }) { set(if (current == range.last) range.first else current + increment) }
        }
        if (ring) {
            setting(R.string.scene_width, f.weight, 70..125, 5) { f.copy(weight = it) }
            setting(R.string.scene_speed, f.speed, 50..180, 5) { f.copy(speed = it) }
            setting(R.string.scene_glow, f.glow, 55..100, 5) { f.copy(glow = it) }
        } else {
            setting(R.string.scene_opacity, f.opacity, 20..100, 5) { f.copy(opacity = it) }
            setting(R.string.scene_reflect, f.reflection, 0..150, 5) { f.copy(reflection = it) }
            setting(R.string.scene_frost, f.frost, 0..150, 5) { f.copy(frost = it) }
            setting(R.string.scene_hue, f.hue, 0..359, 10) { f.copy(hue = it, blend = f.blend.takeIf { b -> b > 0 } ?: 30) }
            setting(R.string.scene_gradient, f.blend, 0..80, 5) { f.copy(blend = it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!ring && hue != null) DashboardButton(stringResource(R.string.scene_match), Glyph.Photo,
                Modifier.weight(1.4f), compact = true) { SceneProfiles.adjust(f.copy(hue = hue, blend = 35)) }
            DashboardButton(stringResource(R.string.scene_reset), Glyph.Switches, Modifier.weight(1f), compact = true) {
                SceneProfiles.adjust(Finish())
            }
            DashboardButton(stringResource(R.string.scene_undo), Glyph.ChevronLeft, Modifier.weight(1f), compact = true) {
                SceneProfiles.adjust(before)
            }
        }
        BasicText(stringResource(R.string.scene_info), style = Type.Caption.copy(color = Palette.SecondaryLabel))
    }
}

private data class RevertScene(val profile: SceneProfile, val manual: String?)

private fun available(id: String): Boolean = when (id) {
    Wallpapers.LIVE -> false
    Wallpapers.AUTO, Wallpapers.LATEST_DAILY -> true
    else -> Wallpapers.resolve(id) != null
}

@Composable
internal fun ScenePanel(vm: HomeViewModel, iconMax: Int, shelfMax: Int, back: () -> Unit) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    val current = appliedLook()
    var chosen by remember { mutableStateOf(Scene.Daily) }
    var tune by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var appearance by remember { mutableStateOf(true) }
    var scale by remember { mutableStateOf(true) }
    var wallpaper by remember { mutableStateOf(false) }
    var brightness by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf<RevertScene?>(null) }
    val canAdjust = vm.brightness != null && vm.brightnessBoost != true
    BackHandler(tune) { tune = false }
    if (tune) {
        TuneSurface { tune = false }
        return
    }
    fun capture(look: LookSelection) = SceneProfile(look, SceneProfiles.finish, SofaSettings.idle,
        AerialSettings.iconSizePercent, AerialSettings.shelfSizePercent,
        Wallpapers.selectedId.takeIf { wallpaper },
        vm.brightness?.takeIf { brightness && canAdjust }?.let { (100 * it).roundToInt() })
    fun apply(profile: SceneProfile, restore: RevertScene? = null) {
        val before = capture(LookSelection.capture())
        val changeWall = profile.wallpaper?.takeIf { (wallpaper || restore != null) && available(it) && it != Wallpapers.selectedId }
        val changeLight = profile.light?.takeIf { (brightness || restore != null) && canAdjust }
        if (restore == null) {
            undo = RevertScene(before.copy(wallpaper = before.wallpaper.takeIf { changeWall != null },
                light = before.light.takeIf { changeLight != null }), SceneProfiles.manualWallpaper)
        }
        if (changeWall != null && before.wallpaper != null) Wallpapers.select(changeWall)
        if (appearance || restore != null) {
            profile.look.apply()
            SofaSettings.chooseIdle(profile.idle)
            SceneProfiles.adjust(profile.finish)
            SceneProfiles.setManual(if (restore != null) restore.manual else Wallpapers.selectedId)
        }
        if (scale || restore != null) {
            AerialSettings.chooseIconSize(if (restore == null) minOf(profile.icon, iconMax) else profile.icon)
            AerialSettings.chooseShelfSize(if (restore == null) minOf(profile.shelf, shelfMax) else profile.shelf)
        }
        if (changeLight != null) vm.applySceneBrightness(changeLight)
    }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        PanelHeader(stringResource(R.string.scene_title), back) {
            DashboardButton(stringResource(R.string.scene_adjust), Glyph.Switches, Modifier.width(181.dp),
                compact = true) { tune = true }
        }
        for (group in Scene.entries.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for (scene in group) {
                val title = stringResource(scene.label)
                DashboardButton(title, scene.symbol, Modifier.weight(1f),
                    first.takeIf { scene == Scene.Daily }, tile = true) {
                    chosen = scene
                    apply(SceneProfiles.profile(scene, current))
                    message = context.getString(R.string.scene_applied, title)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            @Composable
            fun choice(label: Int, on: Boolean, click: () -> Unit) {
                DashboardButton(stringResource(label), if (on) Glyph.Check else Glyph.EyeSlash,
                    Modifier.weight(1f), compact = true, click = click)
            }
            choice(R.string.scene_look, appearance) { appearance = !appearance }
            choice(R.string.scene_size, scale) { scale = !scale }
            choice(R.string.scene_wallpaper, wallpaper) { wallpaper = !wallpaper }
            if (canAdjust) choice(R.string.scene_light, brightness) { brightness = !brightness }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val title = stringResource(chosen.label)
            DashboardButton(title, Glyph.Switches, Modifier.weight(1f), compact = true) {
                chosen = Scene.entries[(chosen.ordinal + 1) % Scene.entries.size]
                message = null
            }
            DashboardButton(stringResource(R.string.scene_save, title), Glyph.Download,
                Modifier.weight(1.6f), compact = true) {
                SceneProfiles.save(chosen, capture(current))
                message = context.getString(R.string.scene_saved, title)
            }
            DashboardButton(stringResource(R.string.scene_undo), Glyph.ChevronLeft, Modifier.weight(1f),
                enabled = undo != null, compact = true) {
                undo?.let { apply(it.profile, it) }
                undo = null
                message = null
            }
        }
        BasicText(message ?: stringResource(R.string.scene_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
    }
}
