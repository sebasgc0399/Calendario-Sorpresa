package com.calendariosorpresas.app.sound

import java.util.Collections
import java.util.IdentityHashMap

/**
 * Whether any of the surprises' own players is playing now (U4.2's third
 * condition). Each player reports its playing changes and its disposal; a
 * player is told apart from another by identity.
 */
class MediaPlaying {
    private val playing: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())

    /** Whether at least one player plays. */
    val any: Boolean
        @Synchronized get() = playing.isNotEmpty()

    /** [player] started or stopped playing. */
    @Synchronized
    fun changed(player: Any, isPlaying: Boolean) {
        if (isPlaying) playing.add(player) else playing.remove(player)
    }

    /** [player] left the screen: it no longer plays, whatever it last said. */
    @Synchronized
    fun disposed(player: Any) {
        playing.remove(player)
    }

    companion object {
        /** The app's one state, set by the players in `MediaViews.kt` and read by [AppSounds]. */
        val app = MediaPlaying()
    }
}
