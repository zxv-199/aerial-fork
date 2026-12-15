package app.orchard.tv.wallpaper

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

data class Crop(val x: Float = .5f, val y: Float = .5f, val zoom: Float = 1f) {
    init { require(x in 0f..1f && y in 0f..1f && zoom in 1f..4f) }
    fun encode() = "$x,$y,$zoom"

    companion object {
        fun parse(data: String?): Crop? = data?.let {
            runCatching {
                val parts = it.split(',')
                require(parts.size == 3)
                Crop(parts[0].toFloat(), parts[1].toFloat(), parts[2].toFloat())
            }.getOrNull()
        }
    }
}

internal val Wallpaper.personal get() = id.startsWith("photo:") || id.startsWith(Wallpapers.VIDEO_PREFIX)

internal data class MediaEntry(
    val item: Wallpaper, val file: File, val favorite: Boolean, val crop: Crop, val deleted: Long,
) {
    val usage get() = when {
        item.saverOnly && item.wallpaperOnly -> "library"
        item.saverOnly -> "saver"
        item.wallpaperOnly -> "wall"
        else -> "both"
    }

    fun describe(context: Context): JSONObject = JSONObject()
        .put("id", item.id).put("title", item.title).put("bytes", file.length())
        .put("resolution", MediaFiles.resolution(context, file, item.kind == WallpaperKind.Video))
        .put("favorite", favorite).put("usage", usage).put("deleted", deleted)
        .put("crop", crop.encode())
}

/** Keep derived data outside portable settings. Original and normalized JPEGs can both be re-imported. */
internal object MediaFiles {
    private fun index(context: Context) = context.getSharedPreferences("media_index", Context.MODE_PRIVATE)
    private fun File.key() = "$name:${parentFile?.name}:${length()}:${lastModified()}"

    fun digest(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                hash.update(buffer, 0, n)
            }
        }
        return java.math.BigInteger(1, hash.digest()).toString(16).padStart(64, '0')
    }

    fun remember(context: Context, file: File, source: String, stored: String) {
        val key = file.key()
        index(context).edit().putString("source:$key", source).putString("hash:$key", stored).apply()
    }

    fun duplicate(context: Context, file: File, hash: String): Boolean {
        val cache = index(context)
        val key = file.key()
        if (cache.getString("source:$key", null) == hash) return true
        val stored = cache.getString("hash:$key", null) ?: digest(file).also {
            cache.edit().putString("hash:$key", it).apply()
        }
        return stored == hash
    }

    fun duplicateVideo(context: Context, file: File): ScreensaverVideo? {
        val candidates = ScreensaverVideos.all(context).filter { it.file.length() == file.length() }
        if (candidates.isEmpty()) return null
        val hash = digest(file)
        return candidates.firstOrNull { duplicate(context, it.file, hash) }
    }

    fun forget(context: Context, file: File) {
        val key = file.key()
        index(context).edit().remove("source:$key").remove("hash:$key").remove("size:$key").apply()
    }

    fun resolution(context: Context, file: File, video: Boolean): String {
        val cache = index(context)
        val key = "size:" + file.key()
        cache.getString(key, null)?.let { return it }
        return runCatching {
            val size = if (video) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.path)
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: error("width")
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: error("height")
                    val angle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    if (angle == "90" || angle == "270") "$height × $width" else "$width × $height"
                } finally { retriever.release() }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                "${bounds.outWidth} × ${bounds.outHeight}"
            }
            cache.edit().putString(key, size).apply()
            size
        }.getOrDefault("—")
    }
}
