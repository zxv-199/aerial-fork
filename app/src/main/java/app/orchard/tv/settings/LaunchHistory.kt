package app.orchard.tv.settings

/** Small, private usage history. Store keys only, never labels or timestamps. */
internal data class LaunchHistory(val keys: List<String>) {
    fun record(key: String) = LaunchHistory((listOf(key) + keys).take(64))
    fun recent() = keys.distinct().take(12)

    fun frequent(): List<String> = keys.groupingBy { it }.eachCount().entries
        .filter { it.value >= 2 }.sortedByDescending { it.value }.map { it.key }

    companion object {
        fun read(raw: String?) = LaunchHistory(raw.orEmpty().lineSequence().filter { it.isNotBlank() }.take(64).toList())
    }
}

internal object BreakReminder {
    val intervals = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)
    fun remaining(deadlineMs: Long, nowMs: Long): Int =
        ((deadlineMs - nowMs).coerceAtLeast(0) + 59_999L).div(60_000L).coerceAtMost(120).toInt()
}
