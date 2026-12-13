package com.calendariosorpresas.app.surprises

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RouletteDrawTest {

    /** Records what the screen was asked to do; [holdFirstLanding] keeps the first landing turning. */
    private class FakeStage(private val holdFirstLanding: Boolean = false) : RouletteStage {
        override var omega = 900f
        val landings = mutableListOf<Landed>()
        val events = mutableListOf<String>()

        override suspend fun land(omega: Float, dir: Float, target: SurpriseType) {
            landings += Landed(omega, dir, target)
            events += "land $target"
            if (holdFirstLanding && landings.size == 1) awaitCancellation()
        }

        override suspend fun reveal(type: SurpriseType) {
            events += "reveal $type"
        }

        override suspend fun failed(type: SurpriseType) {
            events += "failed $type"
        }
    }

    private data class Landed(val omega: Float, val dir: Float, val target: SurpriseType)

    private fun picks(vararg types: SurpriseType): () -> SurpriseType {
        val queue = ArrayDeque(types.toList())
        return { queue.removeFirst() }
    }

    @Test
    fun `a spin saves the outcome it lands on and reveals it`() {
        val saves = mutableListOf<SurpriseType>()
        val draw = RouletteDraw(save = { saves += it; it }, pick = picks(SurpriseType.VOUCHER))
        val stage = FakeStage()

        runBlocking { draw.spin(stage, omega = 900f, dir = 1f) }

        assertEquals(listOf(SurpriseType.VOUCHER), saves)
        assertEquals(listOf(Landed(900f, 1f, SurpriseType.VOUCHER)), stage.landings)
        assertEquals(listOf("land VOUCHER", "reveal VOUCHER"), stage.events)
    }

    @Test
    fun `a retry saves the same outcome again and leaves the wheel where it stopped`() {
        val saves = mutableListOf<SurpriseType>()
        var online = false
        val draw = RouletteDraw(
            save = { saves += it; if (online) it else null },
            pick = picks(SurpriseType.VOUCHER, SurpriseType.AUDIO),
        )
        val stage = FakeStage()

        runBlocking { draw.spin(stage, omega = 900f, dir = 1f) }
        assertEquals(listOf("land VOUCHER", "failed VOUCHER"), stage.events)

        online = true
        runBlocking { draw.retry(stage) }

        assertEquals(listOf(SurpriseType.VOUCHER, SurpriseType.VOUCHER), saves)
        assertEquals(1, stage.landings.size)
        assertEquals(listOf("land VOUCHER", "failed VOUCHER", "reveal VOUCHER"), stage.events)
        assertEquals(SurpriseType.VOUCHER, draw.outcome)
    }

    @Test
    fun `a retry that fails again keeps the error and does not move the wheel`() {
        val saves = mutableListOf<SurpriseType>()
        val draw = RouletteDraw(save = { saves += it; null }, pick = picks(SurpriseType.CHALLENGE))
        val stage = FakeStage()

        runBlocking {
            draw.spin(stage, omega = 0f, dir = -1f)
            draw.retry(stage)
        }

        assertEquals(listOf(SurpriseType.CHALLENGE, SurpriseType.CHALLENGE), saves)
        assertEquals(1, stage.landings.size)
        assertEquals(listOf("land CHALLENGE", "failed CHALLENGE", "failed CHALLENGE"), stage.events)
    }

    @Test
    fun `a type already stored wins and the wheel lands on it from its current speed`() {
        val draw = RouletteDraw(save = { SurpriseType.AUDIO }, pick = picks(SurpriseType.VOUCHER))
        val stage = FakeStage(holdFirstLanding = true).apply { omega = 640f }

        runBlocking { draw.spin(stage, omega = 900f, dir = 1f) }

        assertEquals(
            listOf(Landed(900f, 1f, SurpriseType.VOUCHER), Landed(640f, 1f, SurpriseType.AUDIO)),
            stage.landings,
        )
        assertEquals("reveal AUDIO", stage.events.last())
        assertEquals(SurpriseType.AUDIO, draw.outcome)
    }

    @Test
    fun `the outcome is decided once`() {
        val saves = mutableListOf<SurpriseType>()
        val draw = RouletteDraw(save = { saves += it; it }, pick = picks(SurpriseType.PHOTO, SurpriseType.VIDEO))
        val stage = FakeStage()

        runBlocking {
            draw.spin(stage, omega = 900f, dir = 1f)
            draw.spin(stage, omega = 900f, dir = 1f)
        }

        assertEquals(listOf(SurpriseType.PHOTO), saves)
        assertEquals(SurpriseType.PHOTO, draw.outcome)
    }
}
