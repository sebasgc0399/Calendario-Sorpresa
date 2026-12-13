package com.calendariosorpresas.app.sound

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** U4.2's third condition: whether any surprise player plays now, app-wide. */
class MediaPlayingTest {

    @Test
    fun `nothing plays until a player says it does`() {
        assertFalse(MediaPlaying().any)
    }

    @Test
    fun `a player playing counts until it pauses`() {
        val media = MediaPlaying()
        val player = Any()

        media.changed(player, isPlaying = true)
        assertTrue(media.any)

        media.changed(player, isPlaying = false)
        assertFalse(media.any)
    }

    @Test
    fun `one player pausing leaves another one playing`() {
        val media = MediaPlaying()
        val video = Any()
        val audio = Any()
        media.changed(video, isPlaying = true)
        media.changed(audio, isPlaying = true)

        media.changed(video, isPlaying = false)

        assertTrue(media.any)
    }

    @Test
    fun `a player that leaves the screen while playing no longer counts`() {
        val media = MediaPlaying()
        val player = Any()
        media.changed(player, isPlaying = true)

        media.disposed(player)

        assertFalse(media.any)
    }

    @Test
    fun `players are told apart by identity, not by equality`() {
        val media = MediaPlaying()
        val first = EqualPlayer()
        val second = EqualPlayer()
        media.changed(first, isPlaying = true)
        media.changed(second, isPlaying = true)

        media.disposed(first)

        assertTrue(media.any)
    }

    /** Two of these are equal, as two players could be under a value equality. */
    private class EqualPlayer {
        override fun equals(other: Any?): Boolean = other is EqualPlayer
        override fun hashCode(): Int = 1
    }
}
