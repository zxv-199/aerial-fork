package app.orchard.tv.wallpaper

import android.content.Context
import android.net.Uri
import android.os.Build
import java.net.URLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import javax.net.ssl.HttpsURLConnection

/** The phone can suggest a link only while the TV shows the form. The TV confirms the download. */
internal object SaverInbox {
    var receiver: ((String) -> Unit)? = null

    fun offer(text: String): Boolean {
        val send = receiver ?: return false
        val valid = saverLink(text) ?: return false
        send(valid.toExternalForm())
        return true
    }
}

private fun httpsMediaUri(value: String): URI? {
    if (value.length !in 9..2048) return null
    val uri = URI(value)
    if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || uri.rawUserInfo != null ||
        uri.port !in -1..65535 || uri.port == 0 || uri.rawFragment != null) return null
    return uri
}

internal fun saverLink(text: String): URL? = runCatching {
    val uri = httpsMediaUri(text.trim()) ?: return null
    // A Baidu image detail link can carry the original media URL. Show its actual host
    // before confirmation and apply the same restrictions as for a pasted direct link.
    if (uri.host.equals("image.baidu.com", true) && uri.path.trimEnd('/') == "/search/detail") {
        val raw = uri.rawQuery?.splitToSequence('&')
            ?.firstOrNull { it.substringBefore('=').equals("objurl", ignoreCase = true) }
            ?.substringAfter('=', "") ?: return null
        httpsMediaUri(URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8"))?.toURL()
    } else uri.toURL()
}.getOrNull()

internal enum class ImportError { Link, Format, Space, Transfer }

internal class SaverImportFailure(val reason: ImportError) : IOException()

private const val PHOTO_LIMIT = 48L * 1024 * 1024

/** Enforce the limit while reading, including providers without a length and chunked HTTP. */
internal suspend fun copySaverMedia(
    input: InputStream, output: OutputStream, length: Long, limit: Long, progress: (Long, Long) -> Unit,
) {
    if (length > limit || limit <= 0) throw SaverImportFailure(ImportError.Space)
    val buffer = ByteArray(128 * 1024)
    var total = 0L
    var reported = -1L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        if (total > limit) throw SaverImportFailure(ImportError.Space)
        output.write(buffer, 0, count)
        if (total - reported >= 1024 * 1024 || total == length) {
            reported = total
            progress(total, length)
        }
    }
    if (total == 0L || length >= 0 && total != length) throw SaverImportFailure(ImportError.Transfer)
}

internal object GalleryImport {
    /** Each source is read once. Only media accepted by the normal library enters a playlist. */
    suspend fun fromFile(context: Context, file: File, asWallpaper: Boolean): String = withContext(Dispatchers.IO) {
        file.inputStream().use { save(context, it, file.name, "", file.length(), asWallpaper) { _, _ -> } }
    }

    suspend fun fromDocument(
        context: Context, uri: Uri, asWallpaper: Boolean, progress: (Long, Long) -> Unit = { _, _ -> },
    ): String =
        withContext(Dispatchers.IO) {
            // VIDAA Android 11: a provider recursively queries itself for metadata and Android
            // kills its clients. Read the descriptor without a query or a stable dependency.
            val provider = context.contentResolver.acquireUnstableContentProviderClient(uri)
                ?: throw SaverImportFailure(ImportError.Transfer)
            try {
                val asset = provider.openAssetFile(uri, "r", null) ?: throw SaverImportFailure(ImportError.Transfer)
                asset.use {
                    val name = uri.lastPathSegment.orEmpty().substringAfterLast('/')
                    val length = asset.length
                    asset.createInputStream().buffered().use { stream ->
                        val type = URLConnection.guessContentTypeFromStream(stream)
                            ?: if (LocalMedia.isImage(File(name)) || LocalMedia.isVideo(File(name))) ""
                            else provider.getType(uri).orEmpty()
                        save(context, stream, name, type, length, asWallpaper, progress)
                    }
                }
            } finally {
                if (Build.VERSION.SDK_INT >= 24) provider.close() else {
                    @Suppress("DEPRECATION")
                    provider.release()
                }
            }
        }

    suspend fun fromLink(context: Context, link: String, asWallpaper: Boolean, progress: (Long, Long) -> Unit): String =
        withContext(Dispatchers.IO) {
            var target = saverLink(link) ?: throw SaverImportFailure(ImportError.Link)
            repeat(5) {
                currentCoroutineContext().ensureActive()
                val connection = target.openConnection() as HttpsURLConnection
                try {
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 15_000
                    connection.useCaches = false
                    connection.setRequestProperty("Accept-Encoding", "identity")
                    when (connection.responseCode) {
                        301, 302, 303, 307, 308 -> {
                            val next = connection.getHeaderField("Location") ?: throw SaverImportFailure(ImportError.Link)
                            target = saverLink(URL(target, next).toExternalForm()) ?: throw SaverImportFailure(ImportError.Link)
                        }
                        200 -> {
                            val name = Uri.decode(target.path.substringAfterLast('/'))
                            val type = connection.contentType.orEmpty().substringBefore(';').trim().lowercase()
                            val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                            if (type.startsWith("text/")) throw SaverImportFailure(ImportError.Format)
                            return@withContext connection.inputStream.use { save(context, it, name, type, length, asWallpaper, progress) }
                        }
                        else -> throw SaverImportFailure(ImportError.Transfer)
                    }
                } finally {
                    connection.disconnect()
                }
            }
            throw SaverImportFailure(ImportError.Link)
        }

    private suspend fun save(
        context: Context, input: InputStream, name: String, type: String, size: Long,
        asWallpaper: Boolean, progress: (Long, Long) -> Unit,
    ): String {
        val leaf = name.substringAfterLast('/').substringAfterLast('\\').filterNot(Char::isISOControl)
        val file = File(leaf)
        val photo = when {
            type.startsWith("image/") -> true
            type.startsWith("video/") -> false
            LocalMedia.isImage(file) -> true
            LocalMedia.isVideo(file) -> false
            else -> throw SaverImportFailure(ImportError.Format)
        }
        val limit = when {
            photo && asWallpaper -> context.cacheDir.usableSpace / 3
            photo -> minOf(PHOTO_LIMIT, context.cacheDir.usableSpace / 3)
            asWallpaper -> minOf(ScreensaverVideos.room(context), LocalMedia.MAX_VIDEO_BYTES)
            else -> ScreensaverVideos.room(context)
        }
        val tmp = File.createTempFile("upload-saver-", ".part", context.cacheDir)
        try {
            tmp.outputStream().use { copySaverMedia(input, it, size, limit, progress) }
            currentCoroutineContext().ensureActive()
            val id = if (photo) {
                withContext(Dispatchers.Main) { Wallpapers.addPhotoFile(tmp, asWallpaper, selectNow = false) }
            } else {
                val title = if (LocalMedia.isVideo(file)) leaf else leaf.ifBlank { "Video" } + when (type) {
                    "video/webm" -> ".webm"
                    "video/quicktime" -> ".mov"
                    "video/x-matroska" -> ".mkv"
                    else -> ".mp4"
                }
                ScreensaverVideos.add(context, tmp, title, saverOnly = !asWallpaper, findExisting = MediaFiles::duplicateVideo)?.let { Wallpapers.VIDEO_PREFIX + it.id }
            } ?: throw SaverImportFailure(ImportError.Format)
            if (!photo) withContext(Dispatchers.Main) {
                Wallpapers.videoImported(id, asWallpaper)
            }
            return id
        } finally {
            tmp.delete()
        }
    }
}
