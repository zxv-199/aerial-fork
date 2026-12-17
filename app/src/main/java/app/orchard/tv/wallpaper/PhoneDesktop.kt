package app.orchard.tv.wallpaper

import android.view.KeyEvent
import app.orchard.tv.MainActivity
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.Restricted
import java.lang.ref.WeakReference
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import org.json.JSONArray
import org.json.JSONObject

/** A foreground launcher bridge. Never send global keys or retain a paused activity. */
internal object PhoneDesktop {
    private var foreground = WeakReference<MainActivity>(null)

    private var pendingReload = false

    fun attach(activity: MainActivity) {
        foreground = WeakReference(activity)
        if (pendingReload) reload()
    }
    fun detach(activity: MainActivity) {
        if (foreground.get() === activity) {
            cancel()
            foreground.clear()
        }
    }

    fun permitted() = !Restricted.active && !AerialSettings.locked && !AerialSettings.homeLocked

    fun ready(): Boolean = permitted() && foreground.get()?.hasWindowFocus() == true

    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val owner = Any()
    private val expire = Runnable { cancel() }
    private var pending: LookSelection? = null

    private fun cancel() {
        main.removeCallbacks(expire)
        LookStudioState.end(owner)
        pending = null
    }

    private fun assignments(library: LookLibrary) = library.assignments(
        Wallpapers.resolve()?.id ?: Wallpapers.selectedId, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
    )

    fun options(context: Context): JSONObject {
        fun option(id: Any, label: Int) = JSONObject().put("key", id).put("label", context.getString(label))
        return JSONObject()
            .put("current", (assignments(LookLibrary(context)).selection ?: LookSelection.capture()).toJson())
            .put("outlines", JSONArray(PlateOutline.entries.map { option(it.id, it.label) }))
            .put("materials", JSONArray(PlateMaterial.entries.map { option(it.id, it.label) }))
            .put("focus", JSONArray(FocusStyle.entries.map { option(it.key, it.label) }))
    }

    fun edit(action: String, fields: Map<String, String>): Boolean {
        if (action == "cancel") { cancel(); return true }
        val activity = foreground.get() ?: return false
        if (!ready() || !activity.showingDesktop()) return false
        if (LookStudioState.preview == null) pending = null
        if (LookStudioState.preview !== pending) return false
        val library = LookLibrary(activity)
        val active = assignments(library)
        val selection = (active.selection ?: LookSelection.capture()).copy(
            outline = PlateOutline.entries.firstOrNull { it.id.toString() == fields["outline"] } ?: return false,
            material = PlateMaterial.entries.firstOrNull { it.id.toString() == fields["material"] } ?: return false,
            focusStyle = FocusStyle.entries.firstOrNull { it.key == fields["focusStyle"] } ?: return false,
            dock = null,
        )
        if (action == "apply") {
            library.apply(selection, active)
            cancel()
        } else {
            LookStudioState.begin(owner, selection)
            pending = LookStudioState.preview
            main.removeCallbacks(expire)
            main.postDelayed(expire, 60_000L)
        }
        return true
    }

    /** Read only the launcher's unobscured home window, never dialogs or another app. */
    @Synchronized
    fun frame(): Bitmap? = runBlocking(Dispatchers.Main) {
        val activity = foreground.get() ?: return@runBlocking null
        if (!ready() || !activity.showingDesktop()) return@runBlocking null
        val view = activity.window.decorView
        if (view.width <= 0 || view.height <= 0) return@runBlocking null
        val width = minOf(960, view.width)
        val height = (width * view.height / view.width).coerceIn(1, 960)
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 26) {
                withTimeoutOrNull(1500) {
                    suspendCancellableCoroutine<Boolean> { reply ->
                        PixelCopy.request(activity.window, image, { result ->
                            if (reply.isActive) reply.resume(result == PixelCopy.SUCCESS) else image.recycle()
                        }, main)
                    }
                }
            } else {
                val canvas = android.graphics.Canvas(image)
                canvas.scale(width.toFloat() / view.width, height.toFloat() / view.height)
                view.draw(canvas)
                true
            }
        }.getOrDefault(false)
        if (ok == null) return@runBlocking null
        if (ok && foreground.get() === activity && ready() && activity.showingDesktop()) image
        else { image.recycle(); null }
    }

    fun command(key: String): Boolean {
        if (!ready()) return false
        val activity = foreground.get() ?: return false
        val code = when (key) {
            "up" -> KeyEvent.KEYCODE_DPAD_UP
            "down" -> KeyEvent.KEYCODE_DPAD_DOWN
            "left" -> KeyEvent.KEYCODE_DPAD_LEFT
            "right" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "ok" -> KeyEvent.KEYCODE_DPAD_CENTER
            "back" -> KeyEvent.KEYCODE_BACK
            else -> return false
        }
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }

    fun wear(name: String): Boolean {
        if (!ready() || LookStudioState.preview != null) return false
        val set = LookSet.entries.firstOrNull { it.name == name } ?: return false
        val activity = foreground.get() ?: return false
        val library = LookLibrary(activity)
        val active = assignments(library)
        val base = active.selection ?: LookSelection.capture()
        library.apply(library.options.combine(base, set.wearing(base)), active)
        return true
    }

    fun reload() {
        cancel()
        // The owner may have left Home while a large backup was being committed.
        val activity = foreground.get()
        pendingReload = activity == null
        activity?.reloadDesktop()
    }
}
