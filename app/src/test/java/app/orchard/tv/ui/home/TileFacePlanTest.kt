package app.orchard.tv.ui.home

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.apps.TileArt
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.PlateOutline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TileFacePlanTest {
    private fun apps(count: Int): List<AppEntry> {
        val icon = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFF39539A.toInt())
        }.asImageBitmap()
        return List(count) { i ->
            AppEntry("test.$i", "App $i", ComponentName("test.$i", "Main"), true, true,
                TileArt(icon, null, Rect.Zero, Color.Blue, icon))
        }
    }

    private fun grid(columns: Int, count: Int) =
        GridMetrics(960.dp, 540.dp, columns, false, false, true, count, PlateOutline.Chain)

    @Test fun budgetsCoverOnlyReachableRowsAndPrioritizeTheFocusedRow() {
        val apps = apps(43)
        for (columns in 3..7) for (density in listOf(1f, 2f, 4f)) {
            val metrics = grid(columns, apps.size)
            val rows = (apps.size + columns - 1) / columns
            for (row in listOf(0, 1, rows - 1)) {
                val nearby = metrics.nearbyRows(metrics.scrollFor(row, rows), rows)
                for (mib in listOf(4, 6, 8)) {
                    val budget = mib * 1024 * 1024
                    val plan = metrics.facePlan(apps, nearby, row, density, IconStyle.AmberLens, 1f, 1f, false, budget)
                    assertSame(apps[row * columns].art, plan.first().art)
                    assertTrue(plan.sumOf { it.bytes } <= budget)
                    assertTrue(plan.all { face -> face.style == IconStyle.AmberLens &&
                        apps.indexOfFirst { it.art === face.art } / columns in nearby })
                }
            }
        }
    }

    @Test fun tightBudgetStartsAtTheSelectedColumnEvenInAShortLastRow() {
        val apps = apps(8)
        val grid = grid(3, apps.size)
        val budget = 4 * 1024 * 1024
        for (row in 0..2) {
            val plan = grid.facePlan(apps, 0..2, row, 4f, IconStyle.Rounded, 1f, 1f, false, budget, column = 2)
            val selected = plan.first()
            assertSame(apps[minOf(row * 3 + 2, apps.lastIndex)].art, selected.art)
            assertTrue(plan.sumOf { it.bytes } <= budget)
            if (row > 0) assertTrue(selected.w > grid.tileW.value * 4f)
        }
    }

    @Test fun lostDisplayOrPlaceholderDoesNotAllocateAnyFaces() {
        val original = apps(1).first()
        val metrics = grid(6, 1)
        val art = original.art
        val pending = original.copy(art = TileArt(art.back, null, Rect.Zero, art.tint, art.back, placeholder = true))
        fun plan(density: Float, app: AppEntry) =
            metrics.facePlan(listOf(app), 0..0, 0, density, IconStyle.Rounded, 1f, 1f, false, 4 * 1024 * 1024)
        for (density in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertTrue(plan(density, original).isEmpty())
        }
        assertTrue(plan(2f, pending).isEmpty())
        assertTrue(plan(2f, original).isNotEmpty())
    }

    @Test fun onlySizesThatTheScaleAnimationCanReachAreWarmed() {
        val apps = apps(22)
        val grid = grid(6, apps.size)
        fun plan(scale: Float, reduced: Boolean = false) =
            grid.facePlan(apps, 0..3, 0, 2f, IconStyle.Nacre, scale, 1f, reduced, 8 * 1024 * 1024)
                .filter { it.art === apps[6].art }
        val rest = plan(.6f).single()
        assertEquals(listOf(rest), plan(1f, reduced = true))
        assertEquals(listOf(rest, rest.enlarged()), plan(1f))
        assertEquals(listOf(rest.enlarged()), plan(1.1f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun firstDownAndReturnKeepTheSameBitmapsAt1080p() = runBlocking {
        val apps = apps(22)
        val grid = grid(6, apps.size)
        val rows = (apps.size + grid.columns - 1) / grid.columns
        val originalBudget = TileFaces.budget
        fun plan(row: Int) = grid.facePlan(
            apps, grid.nearbyRows(grid.scrollFor(row, rows), rows), row, 2f, IconStyle.AmberLens,
            1f, grid.shelfZoom(100).scale, false, TileFaces.budget, column = 5,
        )
        try {
            for (mib in listOf(4, 6, 8)) {
                TileFaces.trimMemory()
                TileFaces.resize(mib * 1024 * 1024)
                val shelf = plan(0)
                val gridRow = plan(1)
                assertEquals(shelf, gridRow)
                TileFaces.prepare(shelf)
                val first = shelf.associateWith { checkNotNull(TileFaces.ready(it)) }
                val version = TileFaces.revisionOf(apps.first().art)
                repeat(10) {
                    TileFaces.prepare(gridRow)
                    TileFaces.prepare(shelf)
                }
                assertEquals(version, TileFaces.revisionOf(apps.first().art))
                for ((face, image) in first) assertSame(image, TileFaces.ready(face))
            }
        } finally {
            TileFaces.trimMemory()
            TileFaces.resize(originalBudget)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun repeatedPreparationReusesPixelsWithoutRedrawingOrChangingTheStyle() = runBlocking {
        val apps = apps(22)
        val grid = grid(6, apps.size)
        val originalBudget = TileFaces.budget
        TileFaces.trimMemory()
        try {
            TileFaces.resize(4 * 1024 * 1024)
            val plan = grid.facePlan(apps, 0..3, 0, 2f, IconStyle.Enamel, 1f, 1f, false, TileFaces.budget)
            TileFaces.prepare(plan)
            val first = plan.associateWith { checkNotNull(TileFaces.ready(it)) }
            val version = TileFaces.revisionOf(apps.first().art)
            TileFaces.prepare(plan)
            assertEquals(version, TileFaces.revisionOf(apps.first().art))
            for ((key, image) in first) {
                assertSame(image, TileFaces.ready(key))
                assertNull(TileFaces.ready(key.copy(style = IconStyle.Titanium)))
                assertNull(TileFaces.ready(key.copy(unit = key.unit + .1f)))
                val direct = Bitmap.createBitmap(key.w, key.h, Bitmap.Config.ARGB_8888)
                key.painter().draw(Canvas(direct))
                assertTrue(direct.sameAs(image.asAndroidBitmap()))
            }
        } finally {
            TileFaces.trimMemory()
            TileFaces.resize(originalBudget)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun everySharedShellMatchesDirectRenderingAndKeepsBackgroundsSeparate() = runBlocking {
        val res = org.robolectric.RuntimeEnvironment.getApplication().resources
        val a = apps(1).first().art
        val logo = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xffe68722.toInt())
        }.asImageBitmap()
        val b = TileArt(logo, a.back, Rect.Zero, Color.Yellow, logo)
        val c = TileArt(a.back, logo, Rect.Zero, Color.Red, a.back)
        TileFaces.trimMemory()
        try {
            for (style in IconStyle.entries) {
                val x = TileFace(a, 180, 100, style, 1.5f)
                val y = x.copy(art = b)
                val z = x.copy(art = c)
                val version = TileFaces.revisionOf(z)
                TileFaces.prepare(setOf(x, y), res)
                val paired = style.pairedOutline != null
                val themed = paired || style !in listOf(IconStyle.Rounded, IconStyle.SoftGlass, IconStyle.Enamel)
                assertEquals(style.name, paired, TileFaces.ready(x) === TileFaces.ready(y))
                assertEquals(style.name, themed, TileFaces.ready(z) != null)
                if (themed) {
                    assertEquals(version + 1, TileFaces.revisionOf(z))
                    assertSame(TileFaces.ready(y), TileFaces.ready(z))
                }
                TileFaces.prepare(setOf(z), res)
                for (face in listOf(x, y, z)) {
                    val reference = Bitmap.createBitmap(face.w, face.h, Bitmap.Config.ARGB_8888)
                    face.painter(res).draw(Canvas(reference))
                    val direct = Bitmap.createBitmap(face.w, face.h, Bitmap.Config.ARGB_8888)
                    TileFaces.direct(face, res).draw(Canvas(direct))
                    assertTrue("direct " + style.name, reference.sameAs(direct))
                    direct.recycle()
                    val cached = checkNotNull(TileFaces.ready(face)).asAndroidBitmap()
                    assertTrue(style.name, reference.sameAs(cached))
                    assertFalse(cached.isMutable)
                    reference.recycle()
                }
                assertNull(TileFaces.ready(z.enlarged()))
                TileFaces.retain(setOf(z))
                assertEquals(themed, TileFaces.ready(y) != null)
            }
        } finally {
            TileFaces.trimMemory()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sixAppsShareTheShellAtEachSizeWithinTheExistingBudget() = runBlocking {
        val apps = apps(6)
        val metrics = grid(6, apps.size)
        val res = org.robolectric.RuntimeEnvironment.getApplication().resources
        val budget = 4 * 1024 * 1024
        val plan = metrics.facePlan(apps, 0..0, 0, 2f, IconStyle.Metropolis, 1f, 1f, false, budget)
        val before = plan.sumOf { it.bytes }
        val after = plan.distinctBy { it.pixels }.sumOf { it.bytes }
        assertTrue(before in 1..budget.toLong())
        assertEquals(before, after * 6)
        println("Six-column face plan: $before bytes per-app, $after bytes shared")
        TileFaces.trimMemory()
        try {
            TileFaces.prepare(plan, res)
            val images = plan.map { checkNotNull(TileFaces.ready(it)).asAndroidBitmap() }.distinct()
            assertEquals(after, images.sumOf { it.allocationByteCount.toLong() })
            TileFaces.trimMemory()
            assertTrue(images.none { it.isRecycled })
        } finally {
            TileFaces.trimMemory()
        }
    }

    @Test fun prefetchTracksDirectionWithoutExpandingTheCachePlan() {
        val apps = apps(38)
        val metrics = grid(6, apps.size)
        for (direction in listOf(-1, 1)) {
            val plan = metrics.facePlan(apps, 2..6, 5, 2f, IconStyle.Rounded, 1f, 1f, false,
                6 * 1024 * 1024, column = 4, direction = direction)
            val lead = metrics.leadingFaces(plan, apps, 5, direction, 4)
            assertTrue(plan.containsAll(lead))
            assertSame(apps[34].art, lead.first().art)
            val next = (5 + direction) * 6
            assertSame(apps[minOf(next + 4, apps.lastIndex)].art, lead.elementAt(1).art)
            assertTrue(lead.drop(1).all { face -> apps.indexOfFirst { it.art === face.art } / 6 == 5 + direction })
            assertTrue(metrics.leadingFaces(plan, apps, 5, 0, 4).isEmpty())
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onlyThePreparedArtInvalidatesAndIdlePruningDoesNotRecycleLiveTextures() = runBlocking {
        val apps = apps(2)
        val a = TileFace(apps[0].art, 180, 96, IconStyle.Rounded, 2f)
        val b = a.copy(art = apps[1].art)
        TileFaces.trimMemory()
        try {
            val before = TileFaces.revisionOf(b.art)
            TileFaces.revisionOf(a.art)
            TileFaces.prepare(setOf(a))
            assertEquals(before, TileFaces.revisionOf(b.art))
            assertEquals(1, TileFaces.revisionOf(a.art))
            TileFaces.prepare(setOf(a, b))
            val held = checkNotNull(TileFaces.ready(a))
            TileFaces.retain(setOf(b))
            assertNull(TileFaces.ready(a))
            assertFalse(held.asAndroidBitmap().isRecycled)
            assertNotNull(TileFaces.ready(b))
        } finally {
            TileFaces.trimMemory()
        }
    }
}
