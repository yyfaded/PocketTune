package com.pocket.tune.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.player.PlayerUiState

internal class RadioCardPreview(
    val state: PlayerUiState,
    val browse: (Long) -> Unit,
    private val start: (Long?) -> Unit
) {
    fun play(songId: Long? = state.songId) = start(songId)
}

internal fun canShowRadioPreview(player: PlayerUiState, isPlaybackOwner: Boolean): Boolean =
    !player.hasQueue || (!isPlaybackOwner && player.queuePlaylistId == null && (player.songId ?: 0L) <= 0L)

@Composable
internal fun rememberRadioCardPreview(
    previews: KugouRadioPreviews?,
    cloud: CloudHomeState?,
    mode: RadioMode?,
    player: PlayerUiState
): RadioCardPreview? {
    if (cloud == null || previews == null || mode == null || cloud.account.platform != MusicPlatform.KUGOU) return null
    // A still-playing old station belongs to the capsule. The reset card must show
    // and start its new mix, not toggle the old queue under a different label.
    val ownsCard = cloud.isPlaybackOwner && (cloud.activeRadioMode == null || cloud.activeRadioMode == mode)
    if (!canShowRadioPreview(player, ownsCard)) return null
    // Pin the exact batch the user touched if a fresh feed arrives while they browse cached covers.
    var pinned by remember(cloud, mode) { mutableStateOf<KugouRadioPreview?>(null) }
    var selected by remember(cloud, mode) { mutableStateOf<Long?>(null) }
    val shown = pinned ?: previews.visible(cloud.account.key, mode)
    return remember(cloud, mode, shown, selected) {
        RadioCardPreview(
            state = shown?.cardState(selected) ?: PlayerUiState(),
            browse = { id ->
                pinned = shown
                selected = id
            },
            start = { id ->
                pinned = shown
                selected = id
                cloud.playRadio(mode, shown, id)
            }
        )
    }
}
