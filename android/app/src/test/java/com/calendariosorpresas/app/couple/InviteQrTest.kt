package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The invitation's QR (U3.7): encode-only, the same https link, drawn module
 * by module with its quiet zone.
 */
class InviteQrTest {
    private val modules = inviteQrModules(inviteLink("K7P4QX2M"))

    @Test
    fun `the link's QR is version 4 at level M with a 4-module quiet zone on every side`() {
        // 46 bytes of link need version 4 (33 modules) at level M, plus 4 + 4 of quiet zone.
        assertEquals(41, modules.size)
        assertEquals(4, QR_QUIET_ZONE)
    }

    @Test
    fun `the quiet zone is all light`() {
        for (i in 0 until modules.size) {
            for (band in 0 until QR_QUIET_ZONE) {
                assertFalse("top $i,$band", modules.isDark(i, band))
                assertFalse("bottom $i,$band", modules.isDark(i, modules.size - 1 - band))
                assertFalse("left $band,$i", modules.isDark(band, i))
                assertFalse("right $band,$i", modules.isDark(modules.size - 1 - band, i))
            }
        }
    }

    @Test
    fun `the three finder patterns sit just inside the quiet zone`() {
        val far = modules.size - QR_QUIET_ZONE - 1
        val near = QR_QUIET_ZONE
        for ((x, y) in listOf(near to near, far to near, near to far)) {
            // A finder's outer corner is dark, its ring of light one module in, and its centre dark.
            assertTrue(modules.isDark(x, y))
            val inward = if (x == near) 1 else -1
            val down = if (y == near) 1 else -1
            assertFalse(modules.isDark(x + inward, y + down))
            assertTrue(modules.isDark(x + 3 * inward, y + 3 * down))
        }
        // No finder in the fourth corner.
        assertFalse((0..6).all { modules.isDark(far - it, far) })
    }

    @Test
    fun `the same code always draws the same modules, and another code others`() {
        assertEquals(modules, inviteQrModules(inviteLink("K7P4QX2M")))
        assertNotEquals(modules, inviteQrModules(inviteLink("0123ABCD")))
    }

    @Test
    fun `a module is a whole number of pixels, at least one`() {
        assertEquals(7f, qrModulePx(300f, 41))
        assertEquals(10f, qrModulePx(410f, 41))
        assertEquals(1f, qrModulePx(20f, 41))
    }
}
