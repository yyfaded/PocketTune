package com.pocket.tune.ui.player.styles

/** Cover/lyrics navigation and the explicitly controlled lyrics transport panel. */
internal data class AppleMusicUiState(
    val showLyrics: Boolean = false,
    val controlsVisible: Boolean = true
) {
    fun enterLyrics() = copy(showLyrics = true, controlsVisible = true)
    fun leaveLyrics() = copy(showLyrics = false, controlsVisible = true)
    fun toggleControls() = if (showLyrics) copy(controlsVisible = !controlsVisible) else this
    fun revealControls() = copy(controlsVisible = true)
}
