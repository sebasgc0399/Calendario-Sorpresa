package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The day fill readings kept for the app process (L69, FAIL 3; F1 across
 * recreation): a page recreated by a configuration change starts from the last
 * complete reading of each source, so a switch shows its states at once while
 * it reads them again. Only complete readings, per signed-in user, and none
 * after a sign-out.
 */
class FillCacheTest {
    private val building = FillSource("cal-a", isBuilder = true)
    private val opening = FillSource("cal-b", isBuilder = false)

    private fun reading(type: SurpriseType, complete: Boolean = true) =
        DayFillReading(mapOf("08" to DayFill(type, filled = true)), complete)

    @Test
    fun `a recreated page starts from each source's last complete reading`() {
        val cache = FillCache()
        val message = reading(SurpriseType.MESSAGE)
        val photo = reading(SurpriseType.PHOTO)
        val page = cache.screen("ana")
        page.keep(building, message)
        page.keep(opening, photo)
        // The configuration change: the page is composed again, in the same process.
        val recreated = cache.screen("ana").first
        assertEquals(message, recreated.of(building))
        assertEquals(photo, recreated.of(opening))
    }

    @Test
    fun `before a source's first complete reading a recreated page keeps the neutral look`() {
        val cache = FillCache()
        assertNull(cache.screen("ana").first.of(building))
        cache.screen("ana").keep(opening, reading(SurpriseType.PHOTO))
        assertNull(cache.screen("ana").first.of(building))
    }

    @Test
    fun `a reading only partly read is never shown by a recreated page`() {
        val cache = FillCache()
        cache.screen("ana").keep(building, reading(SurpriseType.MESSAGE, complete = false))
        assertNull(cache.screen("ana").first.of(building))
    }

    @Test
    fun `a partly read reading after a complete one leaves the neutral look, not the older reading`() {
        val cache = FillCache()
        val page = cache.screen("ana")
        page.keep(building, reading(SurpriseType.MESSAGE))
        page.keep(building, reading(SurpriseType.PHOTO, complete = false))
        assertNull(cache.screen("ana").first.of(building))
    }

    @Test
    fun `a newer complete reading replaces the kept one`() {
        val cache = FillCache()
        val photo = reading(SurpriseType.PHOTO)
        val page = cache.screen("ana")
        page.keep(building, reading(SurpriseType.MESSAGE))
        page.keep(building, photo)
        assertEquals(photo, cache.screen("ana").first.of(building))
    }

    @Test
    fun `the readings a page starts from are those kept when it opened`() {
        val cache = FillCache()
        val page = cache.screen("ana")
        page.keep(building, reading(SurpriseType.MESSAGE))
        // The page's own later readings are its in-screen ones (ShownFills), not its first.
        assertNull(page.first.of(building))
    }

    @Test
    fun `one user's readings never show on another user's page`() {
        val cache = FillCache()
        val message = reading(SurpriseType.MESSAGE)
        cache.screen("ana").keep(building, message)
        assertNull(cache.screen("bea").first.of(building))
        assertEquals(message, cache.screen("ana").first.of(building))
    }

    @Test
    fun `signing out forgets every user's readings`() {
        val cache = FillCache()
        cache.screen("ana").keep(building, reading(SurpriseType.MESSAGE))
        cache.screen("bea").keep(opening, reading(SurpriseType.PHOTO))
        cache.clear()
        assertNull(cache.screen("ana").first.of(building))
        assertNull(cache.screen("bea").first.of(opening))
    }

    @Test
    fun `a page opened before the sign-out keeps nothing after it`() {
        val cache = FillCache()
        val signedOut = cache.screen("ana")
        cache.clear()
        // A read that was still running when the user signed out.
        signedOut.keep(building, reading(SurpriseType.MESSAGE))
        assertNull(cache.screen("ana").first.of(building))
        // The next sign-in's page keeps its readings again.
        val message = reading(SurpriseType.MESSAGE)
        cache.screen("ana").keep(building, message)
        assertEquals(message, cache.screen("ana").first.of(building))
    }

    @Test
    fun `the process's cache is the one sign-out clears`() {
        FillCache.process.screen("ana").keep(building, reading(SurpriseType.MESSAGE))
        FillCache.process.clear()
        assertNull(FillCache.process.screen("ana").first.of(building))
    }
}
