package app.orchard.tv.update

import org.json.JSONObject

/** A mirror can be several releases behind. Never let one stale reply end the search. */
internal object ReleaseFeed {
    private val version = Regex("[0-9]{1,8}(?:\\.[0-9]{1,8}){1,3}")

    fun newest(replies: List<String?>): String? = replies.mapNotNull { reply ->
        val text = reply?.trim()?.removePrefix("\uFEFF") ?: return@mapNotNull null
        val tag = if (text.startsWith("{")) runCatching {
            val item = JSONObject(text)
            if (item.optBoolean("draft") || item.optBoolean("prerelease")) null else item.optString("tag_name")
        }.getOrNull() else text
        tag?.removePrefix("v")?.takeIf(version::matches)
    }.reduceOrNull { best, next -> if (Updates.newer(next, best)) next else best }

    fun matches(target: String, name: String?, code: Long, installed: Int): Boolean =
        version.matches(target) && name?.substringBefore('-') == target && code > installed.toLong()
}
