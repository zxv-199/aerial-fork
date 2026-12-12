package app.orchard.tv.wallpaper

import org.json.JSONObject
import org.json.JSONTokener
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal const val MAX_LOOK_IMPORT_BYTES = 16 * 1024

/** Reject unknown, oversized, truncated and malformed bodies before saving anything. */
internal fun readLookImport(input: InputStream, length: Long?): JSONObject? {
    if (length == null || length <= 0 || length > MAX_LOOK_IMPORT_BYTES) return null
    return runCatching {
        val bytes = ByteArray(length.toInt())
        var read = 0
        while (read < bytes.size) {
            val count = input.read(bytes, read, bytes.size - read)
            if (count <= 0) return null
            read += count
        }
        val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val tokener = JSONTokener(decoder.decode(ByteBuffer.wrap(bytes)).toString())
        val json = tokener.nextValue() as? JSONObject ?: return null
        if (tokener.nextClean() != '\u0000') return null
        json
    }.getOrNull()
}
