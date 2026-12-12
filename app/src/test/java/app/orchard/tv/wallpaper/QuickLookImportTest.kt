package app.orchard.tv.wallpaper

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class QuickLookImportTest {
    private fun parse(body: String, length: Long? = body.toByteArray().size.toLong()) =
        readLookImport(ByteArrayInputStream(body.toByteArray()), length)

    @Test fun acceptsOneJsonObjectOnly() {
        assertEquals(1, parse("{\"version\":1,\"schemes\":[]}")?.getInt("version"))
        assertNull(parse("{\"version\":1} trailing"))
        assertNull(parse("[]"))
        assertNull(parse("{"))
    }

    @Test fun rejectsUnknownOversizedAndTruncatedBodies() {
        assertNull(parse("{}", null))
        assertNull(parse("{}", MAX_LOOK_IMPORT_BYTES.toLong() + 1))
        assertNull(parse("{}", 3))
        assertNull(readLookImport(ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)), 2))
    }
}
