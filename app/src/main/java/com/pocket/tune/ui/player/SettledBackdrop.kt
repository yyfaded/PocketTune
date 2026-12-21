package com.pocket.tune.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Slot rebases during motion are bookkeeping, not background/song selections. */
internal class SettledBackdrop(initialPath: String?) {
    var path by mutableStateOf(initialPath)
        private set

    fun update(candidate: String?, moving: Boolean) {
        if (!moving || path == null) path = candidate
    }
}
