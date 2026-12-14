package com.calendariosorpresas.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * S6's display style (Alfa 36/40, auto-shrinking to 24) as [DisplayText]
 * sizes it, and the guard that keeps every display title and code on it.
 */
class DisplayTextTest {

    /** Words [widthAt36] wide at 36 sp, in a box [box] wide, wrapping at most to [maxLines]. */
    private fun fitter(widthAt36: Float, box: Float, maxLines: Int): (Int) -> DisplayFit = { sp ->
        val width = widthAt36 * sp / 36f
        val lines = kotlin.math.ceil(width / box).toInt()
        DisplayFit(lines = minOf(lines, maxLines), overflows = lines > maxLines)
    }

    @Test
    fun `words that fit on one line at 36 stay at 36`() {
        assertEquals(36, displaySizeSp(36, 24, fitter(widthAt36 = 250f, box = 284f, maxLines = 2)))
    }

    @Test
    fun `a title too wide at 36 shrinks to the largest size that keeps it on one line, not wrapping`() {
        // «San Valentín 2027», 353 dp at 36 sp, in the calendar header's 284 dp: one line at 28 sp.
        assertEquals(28, displaySizeSp(36, 24, fitter(widthAt36 = 353f, box = 284f, maxLines = 2)))
    }

    @Test
    fun `words too wide for one line even at 24 take the largest size that fits their lines`() {
        // «Calendario de Sorpresas», 463 dp at 36 sp: 309 dp at 24, still past 284, so it wraps at 36.
        assertEquals(36, displaySizeSp(36, 24, fitter(widthAt36 = 463f, box = 284f, maxLines = 2)))
    }

    @Test
    fun `words that fit nowhere take 24 and end in an ellipsis`() {
        assertEquals(24, displaySizeSp(36, 24, fitter(widthAt36 = 900f, box = 284f, maxLines = 1)))
    }

    // ── A title that is never cut (UX 1.1.0, item b) ──

    /** Words [widthAt36] wide at 36 sp in a box [box] wide, wrapping freely; [splitsAt] sizes split a word. */
    private fun titleFitter(widthAt36: Float, box: Float, splitsAt: Set<Int> = emptySet()): (Int) -> DisplayFit = { sp ->
        DisplayFit(lines = kotlin.math.ceil(widthAt36 * sp / 36f / box).toInt(), overflows = sp in splitsAt)
    }

    @Test
    fun `a title keeps the display's one line first, then its two lines down to 24`() {
        assertEquals(28, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 353f, box = 284f)))
        assertEquals(36, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 463f, box = 284f)))
    }

    @Test
    fun `a title that needs three lines at 24 takes them there, instead of «…»`() {
        // Past two lines at every size down to 24: three lines at 24.
        assertEquals(24, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 1100f, box = 284f)))
    }

    @Test
    fun `only past three lines at 24 does the title step down, to 20 at most`() {
        // 867 dp at 24, four lines; 831 dp at 23, three: the largest size within three lines.
        assertEquals(23, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 1300f, box = 284f)))
        // Past three lines even at 20: 20, wrapping further, never cut.
        assertEquals(20, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 3000f, box = 284f)))
    }

    @Test
    fun `a size that splits a word never counts`() {
        // One line at 36 would split a word: the next size down that doesn't.
        assertEquals(35, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 200f, box = 284f, splitsAt = setOf(36))))
        // Every size from 36 to 24 splits one: three lines at 23.
        assertEquals(23, titleSizeSp(36, 24, 20, titleFitter(widthAt36 = 1100f, box = 284f, splitsAt = (24..36).toSet())))
    }

    private val plainDisplay = Regex("""style\s*=\s*(MaterialTheme\.)?typography\.(displaySmall|displayMedium|headlineLarge)\s*[,)]""")

    private fun plainDisplayLines(text: String): List<Int> =
        text.lines().mapIndexedNotNull { index, line -> (index + 1).takeIf { plainDisplay.containsMatchIn(line) } }

    @Test
    fun `the guard finds the display style used whole and nothing else`() {
        val sample = """
            style = MaterialTheme.typography.displaySmall,
            style = typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 40.sp),
            style = MaterialTheme.typography.headlineLarge)
            val codeLine = MaterialTheme.typography.displaySmall.lineHeight
        """.trimIndent()
        assertEquals(listOf(1, 3), plainDisplayLines(sample))
    }

    @Test
    fun `every display title and code shrinks through DisplayText`() {
        // Unit tests run from the module's directory (android/app); the theme defines the style itself.
        val sources = File("src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.parentFile.name != "theme" }
            .toList()
        assertTrue("no main sources found from ${File(".").absolutePath}", sources.isNotEmpty())
        val offenders = sources.flatMap { file -> plainDisplayLines(file.readText()).map { "${file.path}:$it" } }
        assertEquals(emptyList<String>(), offenders)
    }
}
