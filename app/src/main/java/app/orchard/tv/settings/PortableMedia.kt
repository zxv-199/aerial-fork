package app.orchard.tv.settings

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import app.orchard.tv.wallpaper.MediaFiles
import app.orchard.tv.wallpaper.ScreensaverVideos
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import org.json.JSONObject

/** Stage and verify every byte before publishing. Never replace unrelated files on the receiver. */
internal class PortableMedia(private val context: Context, private val root: File) {
    companion object {
        const val LIMIT = 32L * 1024 * 1024 * 1024
        private val photo = Regex("""photos/(?:saver-)?[a-z0-9]{1,64}\.jpg""")
        private val film = Regex("""screensaver-videos/[0-9a-f]{32}/(?:video\.mp4|info\.json)""")
        fun validPath(name: String) = photo.matches(name) || film.matches(name)
    }

    private var remaining = LIMIT
    private val pending = mutableListOf<Pair<File, File>>()
    private val installed = mutableListOf<File>()

    fun stage(zip: ZipFile, entry: ZipEntry) {
        val limit = when {
            entry.name.endsWith(".json") -> 8192L
            entry.name.endsWith(".jpg") -> 64L * 1024 * 1024
            else -> ScreensaverVideos.MAX_FILE_BYTES
        }
        require(validPath(entry.name) && entry.size in 1..minOf(remaining, limit))
        remaining -= entry.size
        require(entry.size + 128L * 1024 * 1024 < context.filesDir.usableSpace)
        val file = File(root, entry.name)
        file.parentFile!!.mkdirs()
        require(file.createNewFile())
        val crc = CRC32()
        zip.getInputStream(entry).use { input ->
            file.outputStream().use { out ->
                val buffer = ByteArray(65536)
                var left = entry.size
                while (left > 0) {
                    val n = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                    require(n > 0)
                    crc.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                    left -= n
                }
                require(input.read() == -1 && crc.value == entry.crc)
            }
        }
    }

    fun validate() {
        val prefs = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)
        for (photo in File(root, "photos").listFiles().orEmpty()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(photo.path, bounds)
            require(bounds.outMimeType == "image/jpeg" && bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192)
            require(!prefs.contains("trash:photo:" + photo.nameWithoutExtension))
            include(photo, photo)
        }
        val videos = File(root, "screensaver-videos").listFiles().orEmpty()
        require(videos.size <= 64)
        for (dir in videos) {
            val info = JSONObject(File(dir, "info.json").readText())
            require(info.getString("name").length in 1..512)
            require(!prefs.contains("trash:video:" + dir.name))
            val file = File(dir, "video.mp4")
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(file.path)
                require((0 until extractor.trackCount).any {
                    extractor.getTrackFormat(it).getString("mime")?.startsWith("video/") == true
                })
            } finally { extractor.release() }
            include(dir, file)
        }
    }

    private fun include(unit: File, bytes: File) {
        val target = File(context.filesDir, unit.relativeTo(root).path)
        if (!target.exists()) pending.add(unit to target)
        else {
            val existing = File(context.filesDir, bytes.relativeTo(root).path)
            require(existing.isFile && existing.length() == bytes.length() && MediaFiles.digest(existing) == MediaFiles.digest(bytes))
        }
    }

    fun install() {
        for ((source, dest) in pending) {
            dest.parentFile!!.mkdirs()
            check(!dest.exists() && source.renameTo(dest))
            installed.add(dest)
        }
    }

    fun rollback() = installed.forEach { it.deleteRecursively() }
    fun clear() = root.deleteRecursively()
}
