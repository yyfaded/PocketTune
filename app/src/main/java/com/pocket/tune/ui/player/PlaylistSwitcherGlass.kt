package com.pocket.tune.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pocket.tune.ui.components.GlassSpec
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.effects.blur
import com.hakim.liquify.liquify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** A fixed-size live blur, clipped by the current morph path in the draw phase. */
@Composable
internal fun PlaylistSwitcherGlass(
    backdrop: Backdrop,
    shape: Shape,
    progress: State<Float>,
    sampleBackdrop: Boolean,
    onLightBackdropChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val surface = rememberLayerBackdrop()
    val contrastProbe = rememberGraphicsLayer()
    val probeSize = remember { IntSize(24, 32) }
    var probeReady by remember { mutableStateOf(false) }
    val latestOnLightBackdropChanged by rememberUpdatedState(onLightBackdropChanged)
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Read only 768 pixels, only while this menu exists and the app is in the foreground.
    // This samples the rendered blur + fixed tint, including crossfades and scrims. Album
    // dominant colors cannot describe this region, and would switch ahead of the background.
    LaunchedEffect(contrastProbe, probeReady, sampleBackdrop, lifecycle) {
        if (!probeReady || !sampleBackdrop) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var light: Boolean? = null
            var reportedFailure = false
            while (isActive) {
                withFrameNanos { }
                try {
                    val pixels = contrastProbe.toImageBitmap().toPixelMap()
                    var luminanceSum = 0f
                    var count = 0
                    for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                        val color = pixels[x, y]
                        // A not-yet-recorded source must not be interpreted as a black frame.
                        if (color.alpha >= 0.95f) {
                            luminanceSum += color.luminance()
                            count++
                        }
                    }
                    if (count >= pixels.width * pixels.height * 0.9f) {
                        val luminance = luminanceSum / count
                        val next = when (light) {
                            true -> luminance > 0.19f
                            false -> luminance > 0.25f
                            null -> luminance > 0.22f
                        }
                        if (next != light) {
                            light = next
                            latestOnLightBackdropChanged(next)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    // A surface can disappear while the activity is backgrounded. Keep the
                    // last readable color, then retry; never change the glass material.
                    if (!reportedFailure) {
                        android.util.Log.w("PlaylistSwitcher", "Contrast sample unavailable", failure)
                        reportedFailure = true
                    }
                }
                delay(320)
            }
        }
    }

    Box(
        modifier
            .drawWithCache {
                val path = (shape.createOutline(size, layoutDirection, this) as Outline.Generic).path
                val surfaceSize = size
                val stroke = Stroke(1.dp.toPx())
                // The first frosted version had directional edge highlights. A uniform,
                // weak white outline flattened the surface in .131. Keep this independent
                // of the fixed rectangle used by the blur, so the old clipping bug stays fixed.
                val edgeLight = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.58f),
                    0.28f to Color.White.copy(alpha = 0.30f),
                    0.54f to Color.White.copy(alpha = 0.06f),
                    0.78f to Color.White.copy(alpha = 0.16f),
                    1f to Color.White.copy(alpha = 0.42f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawWithContent {
                    val morphProgress = progress.value
                    val materialProgress = (morphProgress / 0.22f).coerceIn(0f, 1f)
                        .let { it * it * (3f - 2f * it) }
                    clipPath(path) {
                        this@onDrawWithContent.drawContent()
                        // At the closed endpoint this is the original glyph's fill, on the
                        // same path. It dissolves into the glass rather than leaving a glyph.
                        drawPath(path, Color.White.copy(alpha = 0.88f * (1f - materialProgress)))
                        drawPath(path, edgeLight, alpha = materialProgress, style = stroke)
                    }
                    if (sampleBackdrop) {
                        contrastProbe.record(size = probeSize) {
                            scale(
                                probeSize.width / surfaceSize.width,
                                probeSize.height / surfaceSize.height,
                                pivot = Offset.Zero
                            ) { drawLayer(surface.graphicsLayer) }
                        }
                    }
                    if (!probeReady) probeReady = true
                }
            }
    ) {
        // Keep the blur's composition/effect chain independent of per-frame morph updates.
        PlaylistSwitcherBlurRectangle(backdrop, surface)
    }
}

@Composable
private fun PlaylistSwitcherBlurRectangle(backdrop: Backdrop, surface: LayerBackdrop) {
    val recipe = GlassSpec.FrostedMatte
    Box(Modifier.fillMaxSize().liquify(
        shape = { RectangleShape },
        effects = { blur(recipe.resolve(size.minDimension, density).blur) },
        backdrop = backdrop,
        // 纯毛玻璃：不要默认的高光/投影（原 drawPlainBackdrop 也是没有的）。
        highlight = null,
        shadow = null,
        exportedBackdrop = surface,
        onDrawSurface = { drawRect(recipe.tint) }
    ))
}
