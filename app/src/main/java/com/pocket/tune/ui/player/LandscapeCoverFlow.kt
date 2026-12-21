package com.pocket.tune.ui.player

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocket.tune.player.PlayMode
import com.pocket.tune.player.PlaybackOrderBus
import com.pocket.tune.player.PlayerState
import com.pocket.tune.player.QueueCover
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.coverPlaceholderVariant
import com.pocket.tune.ui.player.styles.FadeThroughSongMeta
import com.pocket.tune.ui.player.styles.KaraokeLineText
import com.pocket.tune.ui.player.styles.lyricIndexAt
import com.pocket.tune.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt

private const val VisibleCoverRadius = 2
private const val CoverBufferRadius = VisibleCoverRadius + 1
private const val PreparedCoverRadius = CoverBufferRadius + VisibleCoverRadius
private const val DragLimit = 2.1f
private val PageSidePadding = 16.dp

@Composable
internal fun LandscapeCoverFlow(
    state: PlayerState,
    vm: PlayerViewModel,
    previewOnly: Boolean
) {
    val reversed = state.mode == PlayMode.REVERSE
    val covers = if (state.queueCovers.isNotEmpty()) {
        remember(state.queueCovers, reversed) { if (reversed) state.queueCovers.asReversed() else state.queueCovers }
    } else {
        remember(state.songId, state.artworkPath, state.title, state.artist) {
            listOfNotNull(state.songId?.let { QueueCover(it, state.title, state.artworkPath, state.artist) })
        }
    }
    val lookup = remember(covers) { QueueCoverLookup().apply { update(covers) } }
    val shuffle by PlaybackOrderBus.shuffle.collectAsStateWithLifecycle()
    val appliedMode by PlaybackOrderBus.appliedMode.collectAsStateWithLifecycle()
    val candidateWindow = shuffle?.window
    val window = remember(candidateWindow, state.mode, state.modeRequestId, appliedMode, lookup) {
        candidateWindow?.takeIf { candidate ->
            state.mode == PlayMode.SHUFFLE && covers.size > 1 &&
                appliedMode?.mode == PlayMode.SHUFFLE && appliedMode?.shuffleEpoch == candidate.epoch &&
                appliedMode?.requestId == state.modeRequestId && candidate.ids.all(lookup.byId::containsKey)
        }
    }
    val playingSlot = if (window != null) {
        shuffle?.currentSlot ?: window.firstSlot
    } else {
        lookup.firstIndexById[state.songId] ?: 0
    }
    val cursor = remember(state.queuePlaylistId, reversed, window?.epoch, covers.isEmpty(), previewOnly) {
        CoverFlowCursor(playingSlot, prepareNeighbors = !previewOnly)
    }
    val reduceMotion = LocalReduceMotion.current
    val latestReduceMotion by rememberUpdatedState(reduceMotion)
    val currentSongId by rememberUpdatedState(state.songId)
    val currentPlayingSlot by rememberUpdatedState(playingSlot)
    val hasOccurrenceWindow by rememberUpdatedState(window != null)
    var selection by remember(cursor) { mutableStateOf<CoverSelection?>(null) }
    var confirmedSlot by remember(cursor) { mutableIntStateOf(playingSlot) }
    var centerControls by remember { mutableStateOf(false) }
    var controlsRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(playingSlot, state.songId, cursor, covers.size) {
        val requested = selection
        val acknowledged = requested?.takeIf { it.matches(state.songId, playingSlot, window != null) }
        val destination = when {
            acknowledged != null -> acknowledged.slot
            window != null || covers.isEmpty() -> playingSlot
            else -> nearestCoverFlowSlot(confirmedSlot, playingSlot, covers.size)
        }
        confirmedSlot = destination
        // Earlier commands can report back between consecutive taps. Keep the most recent target.
        if (requested != null && acknowledged == null) return@LaunchedEffect
        selection = null
        cursor.moveTo(
            destination,
            latestReduceMotion || (acknowledged == null && abs(cursor.position - destination) > CoverBufferRadius)
        )
    }
    LaunchedEffect(selection) {
        val request = selection ?: return@LaunchedEffect
        kotlinx.coroutines.withTimeoutOrNull(2200) {
            vm.songSwitchFailure.first {
                it != null && it.seq > request.failureSeqBefore && it.songId == request.songId
            }
        }
        if (selection === request) {
            if (request.matches(currentSongId, currentPlayingSlot, hasOccurrenceWindow)) {
                confirmedSlot = request.slot
            } else {
                confirmedSlot = if (hasOccurrenceWindow || covers.isEmpty()) {
                    currentPlayingSlot
                } else {
                    nearestCoverFlowSlot(confirmedSlot, currentPlayingSlot, covers.size)
                }
            }
            selection = null
            cursor.moveTo(confirmedSlot, latestReduceMotion)
        }
    }
    LaunchedEffect(cursor) {
        while (true) {
            snapshotFlow { cursor.isInMotion }.first { it }
            var frame = withFrameNanos { it }
            while (true) {
                val nextFrame = withFrameNanos { it }
                if (cursor.advance((nextFrame - frame) / 1_000_000_000f)) break
                frame = nextFrame
            }
        }
    }
    LaunchedEffect(centerControls, controlsRevision) {
        if (centerControls) {
            delay(2500)
            centerControls = false
        }
    }

    val coverAt: (Int) -> QueueCover? = remember(window, lookup, covers) {
        { slot ->
            if (window != null) window.songAt(slot)?.let(lookup.byId::get)
            else if (covers.isEmpty()) null
            else covers[Math.floorMod(slot, covers.size)]
        }
    }

    fun select(slot: Int) {
        val cover = coverAt(slot) ?: return
        if (previewOnly || slot == selection?.slot) return
        if (slot == confirmedSlot && selection == null) {
            cursor.moveTo(confirmedSlot, reduceMotion)
            return
        }
        cursor.moveTo(slot, reduceMotion)
        if (window == null && cover.songId == currentSongId && selection == null) {
            confirmedSlot = slot
            vm.restartTrack()
        } else {
            val failureSeqBefore = vm.songSwitchFailure.value?.seq ?: 0L
            selection = CoverSelection(slot, cover.songId, failureSeqBefore)
            vm.playFromQueue(cover.songId, slot.takeIf { window != null }, window?.epoch, preservePause = true)
        }
    }

    fun skip(step: Int) {
        val origin = selection?.slot ?: confirmedSlot
        val target = origin + step
        val center = cursor.position.roundToInt()
        if (abs(target - center) <= CoverBufferRadius) select(target)
    }

    val latestSelect by rememberUpdatedState(::select)
    val selectCover = remember { { slot: Int -> latestSelect(slot) } }
    val playing = state.isPlaying
    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = PageSidePadding), contentAlignment = Alignment.Center) {
            FadeThroughSongMeta(state.songId, state.title, state.artist) { alphaModifier, title, artist ->
                Column(
                    Modifier.widthIn(max = 600.dp).fillMaxWidth(0.8f).then(alphaModifier),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FadeMarqueeText(title.ifBlank { "PocketTune" }, Color.White, 24.sp, FontWeight.Bold)
                    FadeMarqueeText(artist, Color.White.copy(alpha = 0.65f), 12.sp, FontWeight.Medium)
                }
            }
        }
        CoverFlowStage(
            cursor = cursor,
            previewOnly = previewOnly,
            queueSize = covers.size,
            coverAt = coverAt,
            interactive = !previewOnly && covers.isNotEmpty(),
            onSelect = selectCover,
            onCenter = {
                centerControls = !centerControls
                controlsRevision++
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            AnimatedVisibility(centerControls, enter = fadeIn(tween(160)), exit = fadeOut(tween(180))) {
                CoverFlowPlayPause(
                    playing = playing,
                    modifier = Modifier.size(54.dp),
                    enabled = !previewOnly
                ) {
                    controlsRevision++
                    vm.toggle()
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = PageSidePadding), contentAlignment = Alignment.Center) {
            CoverFlowLyrics(state)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerSkipButton(true, Color.White, 22.dp, 15.dp, Modifier.size(48.dp),
                enabled = !previewOnly && covers.isNotEmpty()) { skip(-1) }
            CoverFlowPlayPause(playing, Modifier.size(48.dp), enabled = !previewOnly) { vm.toggle() }
            PlayerSkipButton(false, Color.White, 22.dp, 15.dp, Modifier.size(48.dp),
                enabled = !previewOnly && covers.isNotEmpty()) { skip(1) }
        }
    }
}

private class CoverSelection(val slot: Int, val songId: Long, val failureSeqBefore: Long) {
    fun matches(playingId: Long?, playingSlot: Int, occurrenceWindow: Boolean): Boolean =
        if (occurrenceWindow) playingSlot == slot else playingId == songId
}

/** Map a repeating queue to a stable slot so crossing either end keeps moving one card. */
internal fun nearestCoverFlowSlot(reference: Int, index: Int, count: Int): Int {
    if (count <= 0) return index
    val forward = Math.floorMod(index - Math.floorMod(reference, count), count)
    if (forward == 0) return reference
    val backward = count - forward
    return if (forward <= backward) reference + forward else reference - backward
}

internal class CoverFlowCursor(initialSlot: Int, prepareNeighbors: Boolean = true) {
    private val motion = CoverWallMotion(initialSlot.toFloat(), response = 18f, positionTolerance = 0.001f)
    private val preparedRadius = if (prepareNeighbors) PreparedCoverRadius else CoverBufferRadius
    var position by mutableFloatStateOf(initialSlot.toFloat())
        private set
    private var target by mutableIntStateOf(initialSlot)
    private var dragging by mutableStateOf(false)
    private var dragStart = initialSlot.toFloat()
    val isInMotion: Boolean get() = !dragging && (position != target.toFloat() || abs(motion.velocity) > 0.06f)
    val isSliding: Boolean get() = dragging || isInMotion
    var mountedSlots by mutableStateOf((initialSlot - preparedRadius)..(initialSlot + preparedRadius))
        private set

    fun moveTo(slot: Int, immediate: Boolean = false) {
        if (slot == target && !immediate) return
        target = slot
        if (immediate && !dragging) {
            motion.snapTo(slot.toFloat())
            position = motion.position
            prepareAround(slot)
        } else {
            val current = position.roundToInt()
            ensureMounted(minOf(current, slot), maxOf(current, slot))
            motion.moveTo(slot)
        }
    }

    fun startDrag() {
        dragStart = position
        ensureMounted((dragStart - DragLimit).roundToInt(), (dragStart + DragLimit).roundToInt())
        dragging = true
    }

    fun dragBy(delta: Float) {
        position = (position + delta).coerceIn(dragStart - DragLimit, dragStart + DragLimit)
        motion.snapTo(position)
    }

    fun releaseDrag(cancelled: Boolean): Int? {
        val travel = position - dragStart
        val startSlot = dragStart.roundToInt()
        val slot = when {
            cancelled || abs(travel) < 0.28f -> null
            travel > 0f -> maxOf(startSlot + 1, position.roundToInt())
            else -> minOf(startSlot - 1, position.roundToInt())
        }
        motion.moveTo(target)
        dragging = false
        return slot
    }

    fun advance(seconds: Float): Boolean {
        if (dragging) return true
        val finished = motion.advance(seconds)
        position = motion.position
        if (finished) prepareAround(target)
        return finished
    }

    private fun ensureMounted(first: Int, last: Int) {
        val low = first - CoverBufferRadius
        val high = last + CoverBufferRadius
        // A fresh tap or drag can reuse the covers already waiting just outside the rail.
        if (low !in mountedSlots || high !in mountedSlots) mountedSlots = low..high
    }

    private fun prepareAround(slot: Int) {
        mountedSlots = (slot - preparedRadius)..(slot + preparedRadius)
    }
}

internal data class CoverFlowStageSize(
    val face: Dp,
    val reflection: Dp,
    val step: Dp,
    val mirrorGap: Dp,
    val railWidth: Dp,
    val blurExtent: Dp
)

internal fun coverFlowStageSize(width: Dp, height: Dp): CoverFlowStageSize {
    val artworkWidth = (width - PageSidePadding * 2).coerceAtLeast(1.dp)
    val face = minOf(height / 1.31f, artworkWidth * 0.211f, 284.dp)
    val step = minOf(artworkWidth * 0.202f, face * 1.08f)
    val outerSpan = step * 4 + face * coverFlowScale(2f)
    val gapToBlur = minOf(4.dp, face * 0.04f)
    val blurExtent = minOf(27.dp, face * 0.18f, ((width - outerSpan) / 2 - gapToBlur).coerceAtLeast(0.dp))
    val railWidth = minOf(width, outerSpan + (gapToBlur + blurExtent) * 2)
    return CoverFlowStageSize(face, face * 0.26f, step, minOf(4.5.dp, face * 0.04f), railWidth, blurExtent)
}

internal fun coverFlowScale(relative: Float): Float {
    val distance = abs(relative).coerceAtMost(3f)
    val threshold = 0.32f
    val smoothed = if (distance < threshold) {
        val t = distance / threshold
        threshold * t * t * (2f - t)
    } else distance
    return 1f - smoothed * 0.16f
}

@Composable
private fun CoverFlowStage(
    cursor: CoverFlowCursor,
    previewOnly: Boolean,
    queueSize: Int,
    coverAt: (Int) -> QueueCover?,
    interactive: Boolean,
    onSelect: (Int) -> Unit,
    onCenter: () -> Unit,
    modifier: Modifier = Modifier,
    centerOverlay: @Composable () -> Unit
) {
    val latestSelect by rememberUpdatedState(onSelect)
    val density = LocalDensity.current
    val rotatingCanvas = LocalPlayerCanvasRotated.current
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val (face, reflection, step, mirrorGap, railWidth, blurExtent) = coverFlowStageSize(maxWidth, maxHeight)
        var stageReady by remember(rotatingCanvas, previewOnly) { mutableStateOf(previewOnly) }
        LaunchedEffect(rotatingCanvas, maxWidth, maxHeight) {
            if (!stageReady && face >= 2.dp) {
                // During rotation the simulated canvas uses different window insets. Allow it
                // only as a fallback if the system leaves the window in portrait.
                if (rotatingCanvas) delay(900)
                // Wait for landscape constraints and insets to reach the layout before drawing.
                withFrameNanos { }
                withFrameNanos { }
                stageReady = true
            }
        }
        if (!stageReady || face < 2.dp) return@BoxWithConstraints
        val stepPx = with(density) { step.toPx().coerceAtLeast(1f) }
        val cardHeight = face + mirrorGap + reflection
        val railHeight = minOf(maxHeight, cardHeight + 8.dp)
        val facePx = with(density) { face.toPx() }
        val railWidthPx = with(density) { railWidth.toPx() }
        val ripple = if (previewOnly) null else rememberCoverFlowRipple(face, reflection)
        val edgeEffect = if (previewOnly) null else rememberCoverFlowEdges(railWidth, blurExtent)
        val blurActive by remember(cursor) { derivedStateOf { cursor.isSliding } }
        Box(Modifier.fillMaxSize()
            .then(if (interactive) Modifier.pointerInput(cursor, stepPx) {
                detectHorizontalDragGestures(
                    onDragStart = { cursor.startDrag() },
                    onDragCancel = { cursor.releaseDrag(cancelled = true) },
                    onDragEnd = { cursor.releaseDrag(cancelled = false)?.let(latestSelect) },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        cursor.dragBy(-amount / stepPx)
                    }
                )
            } else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(railWidth, railHeight).graphicsLayer {
                    clip = true
                    renderEffect = if (edgeEffect != null && blurActive) edgeEffect else null
                },
                contentAlignment = Alignment.Center
            ) {
                for (slot in cursor.mountedSlots) {
                    key(slot) {
                        val cover = coverAt(slot)
                        CoverFlowArtwork(
                            cover = cover,
                            modifier = Modifier.size(face, cardHeight)
                                .graphicsLayer {
                                    val relative = slot - cursor.position
                                    val scale = coverFlowScale(relative)
                                    transformOrigin = TransformOrigin(0.5f, face.value / cardHeight.value)
                                    translationX = relative * stepPx
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = if (abs(translationX) - facePx * scale / 2f < railWidthPx / 2f) 1f else 0f
                                },
                            face = face,
                            reflection = reflection,
                            variant = coverPlaceholderVariant(Math.floorMod(slot, queueSize.takeIf { it > 0 } ?: 3)),
                            clickable = interactive && cover != null,
                            onClick = {
                                val distance = abs(slot - cursor.position.roundToInt())
                                if (distance == 0) onCenter()
                                else if (distance <= VisibleCoverRadius) onSelect(slot)
                            },
                            ripple = ripple,
                            compact = facePx <= 512f
                        )
                    }
                }
            }
            Box(Modifier.offset(y = -(reflection + mirrorGap) / 2f)) { centerOverlay() }
        }
    }
}

@Composable
internal fun CoverFlowArtwork(
    cover: QueueCover?,
    modifier: Modifier,
    face: Dp,
    reflection: Dp,
    variant: Int,
    clickable: Boolean,
    onClick: () -> Unit,
    ripple: RenderEffect? = null,
    compact: Boolean = false
) {
    val corner = 22.dp
    Box(modifier) {
        if (reflection > 0.dp) {
            Box(
                Modifier.align(Alignment.BottomCenter).size(face, reflection)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        renderEffect = ripple
                    }
                    .drawWithCache {
                        val fade = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.38f),
                            0.16f to Color.White.copy(alpha = 0.27f),
                            0.37f to Color.White.copy(alpha = 0.14f),
                            0.60f to Color.White.copy(alpha = 0.05f),
                            0.82f to Color.White.copy(alpha = 0.012f),
                            1f to Color.Transparent
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(fade, blendMode = BlendMode.DstIn)
                        }
                    }
            ) {
                CoverImage(
                    path = cover?.artworkPath,
                    modifier = Modifier.layout { measurable, constraints ->
                        val side = constraints.maxWidth
                        val image = measurable.measure(Constraints.fixed(side, side))
                        layout(side, constraints.maxHeight) {
                            image.placeRelativeWithLayer(0, 0) {
                                // Put the source's bottom edge at the seam. The mask's layer
                                // clips the mirror to its depth while retaining the image scale.
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                translationY = image.height.toFloat()
                                scaleY = -1f
                            }
                        }
                    },
                    corner = corner,
                    animateSwitch = false,
                    placeholderVariant = variant,
                    noteSize = face * 0.25f,
                    compact = compact
                )
            }
        }
        CoverImage(
            path = cover?.artworkPath,
            modifier = Modifier.size(face).then(if (clickable) {
                Modifier.semantics { contentDescription = cover?.title.orEmpty() }
                    .clickable(role = Role.Button, onClick = onClick)
            } else Modifier),
            corner = corner,
            animateSwitch = false,
            placeholderVariant = variant,
            noteSize = face * 0.25f,
            compact = compact
        )
    }
}

private const val COVER_FLOW_EDGES = """
uniform shader artwork;
uniform float width;
uniform float extent;
uniform float feather;
uniform float radius;

half4 main(float2 p) {
    float edge = min(p.x, width - p.x);
    half4 color = artwork.eval(p);
    if (edge >= extent) return color;
    float falloff = 1.0 - smoothstep(0.0, extent, edge);
    float2 tap = float2(radius * falloff, 0.0);
    color = color * 0.5 + (artwork.eval(p - tap) + artwork.eval(p + tap)) * 0.25;
    return color * half(smoothstep(0.0, feather, edge));
}
"""

@Composable
private fun rememberCoverFlowEdges(railWidth: Dp, blurExtent: Dp): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || blurExtent <= 0.dp) return null
    val density = LocalDensity.current
    val width = with(density) { railWidth.roundToPx().toFloat() }
    val extent = with(density) { blurExtent.toPx() }
    val feather = with(density) { minOf(9.dp, blurExtent * 0.45f).toPx() }
    val radius = with(density) { 2.5.dp.toPx() }
    return remember(width, extent, feather, radius) {
        // A single pass samples nearby pixels only in the narrow feathered edges.
        runCatching {
            val shader = RuntimeShader(COVER_FLOW_EDGES)
            shader.setFloatUniform("width", width)
            shader.setFloatUniform("extent", extent)
            shader.setFloatUniform("feather", feather)
            shader.setFloatUniform("radius", radius)
            AndroidRenderEffect.createRuntimeShaderEffect(shader, "artwork").asComposeRenderEffect()
        }.getOrNull()
    }
}

private const val COVER_FLOW_RIPPLE = """
uniform shader reflection;
uniform float2 mirrorSize;
uniform float displacement;

half4 main(float2 point) {
    float2 uv = point / mirrorSize;
    float envelope = smoothstep(0.02, 0.30, uv.y) * (1.0 - smoothstep(0.70, 1.0, uv.y));
    float edges = smoothstep(0.0, 0.08, uv.x) * (1.0 - smoothstep(0.92, 1.0, uv.x));
    float wave = sin(uv.y * 25.0 + uv.x * 4.5) * 0.75 +
                 sin(uv.y * 42.0 - uv.x * 6.0) * 0.25;
    float drift = displacement * wave * envelope * edges;
    half4 water = reflection.eval(point + float2(drift, drift * 0.16));
    half sheen = half(1.0 + 0.06 * envelope * sin(uv.y * 30.0 + uv.x * 5.0));
    return half4(min(water.rgb * sheen, half3(water.a)), water.a);
}
"""

@Composable
internal fun rememberCoverFlowRipple(face: Dp, reflection: Dp): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val density = LocalDensity.current
    val width = with(density) { face.roundToPx() }
    val height = with(density) { reflection.roundToPx() }
    val displacement = with(density) { 1.25.dp.toPx() }
    return remember(width, height, displacement) {
        if (width <= 1 || height <= 1) return@remember null
        runCatching {
            val shader = RuntimeShader(COVER_FLOW_RIPPLE)
            shader.setFloatUniform("mirrorSize", width.toFloat(), height.toFloat())
            shader.setFloatUniform("displacement", displacement)
            AndroidRenderEffect.createRuntimeShaderEffect(shader, "reflection").asComposeRenderEffect()
        }.getOrNull()
    }
}

@Composable
internal fun CoverFlowLyrics(state: PlayerState) {
    val lines = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    val clock = LocalStylePreviewPlayback.current?.position
        ?: rememberInterpolatedPlaybackPosition(state.songId, state.positionMs, state.durationMs, state.isPlaying)
    val index by remember(lines, clock) { derivedStateOf { lyricIndexAt(lines, clock.longValue) } }
    val cue = lines.getOrNull(index)?.let { it to lines.getOrNull(index + 1)?.startTimeMs }
    val paused = animateFloatAsState(if (state.isPlaying) 0f else 1f, tween(300), label = "coverFlowLyricsPaused")

    val inPreview = LocalStylePreviewPlayback.current != null
    Box(
        Modifier.fillMaxWidth(0.82f).height(44.dp).then(if (inPreview) Modifier.clipToBounds() else Modifier),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = cue,
            transitionSpec = {
                if (!inPreview) {
                    fadeIn(tween(230)) togetherWith fadeOut(tween(150))
                } else {
                    val fromMs = initialState?.first?.startTimeMs
                    val toMs = targetState?.first?.startTimeMs
                    if (fromMs != null && toMs != null && fromMs != toMs) {
                        val forward = toMs > fromMs
                        val enter = slideInVertically(tween(340, easing = FastOutSlowInEasing)) {
                            if (forward) it / 2 else -it / 2
                        } + fadeIn(tween(260))
                        val exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) {
                            if (forward) -it / 2 else it / 2
                        } + fadeOut(tween(180))
                        enter togetherWith exit
                    } else {
                        fadeIn(tween(230)) togetherWith fadeOut(tween(150))
                    }
                }
            },
            label = "coverFlowLyrics"
        ) { shown ->
            if (shown != null) {
                KaraokeLineText(
                    line = shown.first,
                    nextStartMs = shown.second,
                    positionMs = { clock.longValue },
                    focus = { 1f },
                    pausedEmphasis = { paused.value },
                    color = Color.White,
                    inactiveColor = Color.White.copy(alpha = 0.38f),
                    translationColor = Color.White.copy(alpha = 0.60f),
                    primaryTextSize = 16f,
                    secondaryTextSize = 11f,
                    showTranslation = true,
                    wordLiftEnabled = true,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    unsungScale = 0.94f
                )
            }
        }
    }
}

@Composable
private fun CoverFlowPlayPause(playing: Boolean, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier.clickable(
            interactionSource = null, indication = null,
            enabled = enabled, role = Role.Button, onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        FlClashPlayPauseGlyph(
            isPlaying = playing,
            color = Color.White,
            modifier = Modifier.size(24.dp),
            contentDescription = if (playing) "暂停" else "播放"
        )
    }
}
