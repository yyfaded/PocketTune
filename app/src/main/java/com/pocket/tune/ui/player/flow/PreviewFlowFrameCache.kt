package com.pocket.tune.ui.player.flow

import android.graphics.Bitmap
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class PreviewFlowFrameKey(
    val artwork: String,
    val width: Int,
    val height: Int,
    val phase: Long,
    val density: Int,
    val blur: Float,
    val scale: Float,
    val primary: Int,
    val secondary: Int
)

internal data class PreviewArtwork(val path: String, val bitmap: Bitmap)

/** Only used by picker previews: identical flow backgrounds share generated frames. */
internal class PreviewFlowFrameCache {
    private val mutex = Mutex()
    private val frames = LinkedHashMap<PreviewFlowFrameKey, Bitmap>()
    private val artworkMutex = Mutex()
    private val artworks = LinkedHashMap<String, PreviewArtwork>()
    private val palettes = LinkedHashMap<Pair<Bitmap, Boolean>, PlayerPalette>()

    /** One decode/software conversion/downsample for all cards displaying this cover. */
    suspend fun artwork(key: String, load: suspend () -> PreviewArtwork): PreviewArtwork = artworkMutex.withLock {
        artworks[key] ?: load().also {
            artworks[key] = it
            while (artworks.size > 6) artworks.remove(artworks.keys.first())
        }
    }

    /** Called during composition on the UI thread; the expensive cover sampling is shared. */
    fun palette(bitmap: Bitmap, light: Boolean): PlayerPalette =
        palettes.getOrPut(bitmap to light) { PlayerPalette.from(bitmap, light) }.also {
            while (palettes.size > 10) palettes.remove(palettes.keys.first())
        }

    suspend fun frame(key: PreviewFlowFrameKey, render: () -> Bitmap): Bitmap = mutex.withLock {
        frames[key] ?: withContext(Dispatchers.Default) { render() }.also { bitmap ->
            frames[key] = bitmap
            while (frames.size > 36) frames.remove(frames.keys.first())
        }
    }
}

internal val LocalPreviewFlowFrameCache = staticCompositionLocalOf<PreviewFlowFrameCache?> { null }
