package com.calendariosorpresas.app.surprises

import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The surprise types' glyphs ([glyph]), shared by the roulette, the day header and the other screens. */
class RouletteGlyphTest {

    @Test
    fun `every surprise type has its own glyph`() {
        val glyphs = SurpriseType.entries.map { it.glyph }

        glyphs.forEach { assertNotEquals(0, it) }
        assertEquals(SurpriseType.entries.size, glyphs.toSet().size)
    }

    @Test
    fun `every glyph's path reads as Compose reads a vector drawable`() {
        for (type in SurpriseType.entries) {
            // Unit tests run from the module's directory.
            val file = File("src/main/res/drawable/surprise_type_${type.id}.xml")
            assertTrue("${file.path} is missing", file.isFile)
            val pathData = Regex("android:pathData=\"([^\"]+)\"").find(file.readText())?.groupValues?.get(1)
            assertNotNull("${file.path} has no pathData", pathData)
            val nodes = PathParser().pathStringToNodes(pathData!!)
            assertTrue("${file.path} draws nothing", nodes.size > 1)
        }
    }
}
