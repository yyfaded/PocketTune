package com.pocket.tune.ui.home

import com.pocket.tune.player.PlayerState

/** One request per playing track, not per queue update, buffer transition or position tick. */
internal class RadioTailGate(private val initialSongs: Set<Long>) {
    private var entered = false
    private var playing: Long? = null
    private var requested = false

    fun take(state: PlayerState): Boolean {
        val id = state.songId ?: return false
        if (!state.isActuallyPlaying) return false
        // Installing the observer can briefly replay the previous station's state.
        if (!entered && id !in initialSongs) return false
        entered = true
        if (playing != id) {
            playing = id
            requested = false
        }
        if (requested) return false
        val covers = state.queueCovers
        if ((maxOf(0, covers.size - 3) until covers.size).none { covers[it].songId == id }) return false
        requested = true
        return true
    }
}
