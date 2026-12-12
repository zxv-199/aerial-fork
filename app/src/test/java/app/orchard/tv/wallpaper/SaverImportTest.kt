package app.orchard.tv.wallpaper

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SaverImportTest {
    @Test fun linkIsAcceptedOnlyByAnOpenForm() {
        val valid = "https://example.org/media%20file?v=1&next=%2F"
        assertFalse(SaverInbox.offer(valid))
        var received: String? = null
        SaverInbox.receiver = { received = it }
        try {
            for (bad in listOf("", "bad", "http://example.org", "file:///img.png", "//host/a",
                "https://user@example.org", "https://example.org:70000", "https://example.org/a#b",
                "https://example.org/\nb", "https://example.org/" + "x".repeat(2048))) {
                assertFalse(bad, SaverInbox.offer(bad))
            }
            assertNull(received)
            assertTrue(SaverInbox.offer("  $valid  "))
            assertEquals(valid, received)
        } finally {
            SaverInbox.receiver = null
        }
        assertFalse(SaverInbox.offer(valid))
    }

    @Test fun readWithOrWithoutLengthAndReportProgress() = runBlocking {
        val bytes = ByteArray(1100000) { it.toByte() }
        for (length in listOf(-1L, bytes.size.toLong())) {
            val out = ByteArrayOutputStream()
            var last = 0L
            copySaverMedia(bytes.inputStream(), out, length, bytes.size.toLong()) { done, size ->
                assertTrue(done > last)
                assertEquals(length, size)
                last = done
            }
            assertArrayEquals(bytes, out.toByteArray())
            assertTrue(last > 0)
            if (length > 0) assertEquals(length, last)
        }
    }

    @Test fun refuseEmptyIncompleteAndOversizedTransfers() = runBlocking {
        suspend fun failure(bytes: Int, length: Long, limit: Long) = (runCatching {
            copySaverMedia(ByteArray(bytes).inputStream(), ByteArrayOutputStream(), length, limit) { _, _ -> }
        }.exceptionOrNull() as SaverImportFailure).reason
        assertEquals(ImportError.Transfer, failure(0, -1, 2))
        assertEquals(ImportError.Transfer, failure(1, 2, 2))
        assertEquals(ImportError.Space, failure(1, 3, 2))
        assertEquals(ImportError.Space, failure(3, -1, 2))
        assertEquals(ImportError.Space, failure(1, 1, 0))
    }

    @Test fun cancellingAnImportStopsFurtherWrites() = runBlocking {
        val bytes = ByteArray(2000000)
        val out = ByteArrayOutputStream()
        val error = runCatching {
            coroutineScope {
                copySaverMedia(bytes.inputStream(), out, -1, bytes.size.toLong()) { _, _ -> cancel() }
            }
        }.exceptionOrNull()
        assertTrue(error is CancellationException)
        assertTrue(out.size() in 1 until bytes.size)
    }
}
