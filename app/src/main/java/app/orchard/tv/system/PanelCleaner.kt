package app.orchard.tv.system

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MemoryReading(val total: Long, val available: Long) {
    val percent get() = (available * 100.0 / total).toInt().coerceIn(0, 100)

    companion object {
        fun read(context: Context): MemoryReading? = Memory.read(context)?.let { (total, free) ->
            if (total > 0 && free in 0..total) MemoryReading(total, free) else null
        }
    }
}

internal sealed interface CleanupState {
    data object Idle : CleanupState
    data object Running : CleanupState
    data object Failed : CleanupState
    data class Done(val before: MemoryReading?, val after: MemoryReading?, val cacheBytes: Long) : CleanupState {
        // Free RAM fluctuates. A cache file removed from disk is not extra RAM.
        val gainedBytes: Long?
            get() = if (before != null && after != null && before.total == after.total)
                (after.available - before.available).coerceAtLeast(0) else null
    }
}

/** Scoped to Home so closing/reopening the panel cannot start two jobs or lose the result. */
internal class PanelCleaner(private val scope: CoroutineScope, private val context: Context) {
    var state by mutableStateOf<CleanupState>(CleanupState.Idle)
        private set

    fun start() {
        if (state == CleanupState.Running) return
        state = CleanupState.Running
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    val before = MemoryReading.read(context)
                    Memory.release(context)
                    val cache = Junk.clearOwn(context)
                    delay(1400)
                    CleanupState.Done(before, MemoryReading.read(context), cache)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CleanupState.Failed
            }
            state = result
            delay(5000)
            if (state === result) state = CleanupState.Idle
        }
    }
}
