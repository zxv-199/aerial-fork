package app.orchard.tv.wallpaper

import org.junit.Assert.*
import org.junit.Test

class SaverPlanTest {
    private val photo = Wallpaper("photo:saver-01", WallpaperKind.Photo, "One", saverOnly = true)
    private val video = Wallpaper("video:02", WallpaperKind.Video, "Two", saverOnly = true)
    private val art = Wallpaper("edition:pine", WallpaperKind.Builtin, "Pine")
    private val plan = SaverPlan(null, emptySet(), SaverOptions(), 5, 18, time = true, caption = false)

    @Test fun choosingOneMediaTypeKeepsTheOtherListAndCanResumeFromFollow() {
        val photos = plan.toggleMedia(photo).toggleMedia(art)
        assertEquals(ScreensaverMode.Photos, photos.mode)
        val films = photos.toggleMedia(video)
        assertEquals(ScreensaverMode.Videos, films.mode)
        assertEquals(setOf(photo.id, video.id, art.id), films.picks)
        val again = films.copy(mode = null).toggleMedia(photo)
        assertEquals(ScreensaverMode.Photos, again.mode)
        assertEquals(films.picks, again.picks)
        assertEquals(setOf(video.id, art.id), again.toggleMedia(photo).picks)
        assertTrue(plan.picks.isEmpty())
    }

    @Test fun deletedItemsCannotReturnThroughAStaleDraft() {
        val dirty = plan.toggleMedia(photo).toggleMedia(video).favorite(photo.id).favorite(art.id)
        val saved = dirty.retained(listOf(video, art))
        assertEquals(setOf(art.id), saved.options.favorites)
        assertEquals(setOf(video.id), saved.picks)
        assertSame(plan, plan.toggleMedia(Wallpaper("live", WallpaperKind.Live, "Live")))
    }

    @Test fun nightScheduleWrapsAtMidnightAndEndsExactlyOnTime() {
        val hours = 0..23
        assertEquals((0..6).toList() + (21..23).toList(), hours.filter(NightHours.Evening::active))
        assertEquals((0..5).toList() + 23, hours.filter(NightHours.Late::active))
        assertEquals((0..7).toList(), hours.filter(NightHours.Midnight::active))
        assertTrue(hours.none(NightHours.Off::active))
        assertEquals(listOf(3, 1, 2), listOf(3, 1, 2).inPlayOrder(false))
    }
}
