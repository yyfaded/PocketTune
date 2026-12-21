package com.pocket.tune.island

import android.graphics.Matrix
import android.graphics.PathMeasure
import android.graphics.SweepGradient
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.currentRecomposeScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket.tune.ColorRhythmWave
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.deriveWaveColors
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.player.SpectrumBus
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.components.rememberCoverAccentColor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val defaultAccent = Color(0xFFADC6FF)
private val expandedSweepHighlightGray = Color(0xFF8E8E93)

@Composable
internal fun MusicIslandCard(
    track: IslandTrack,
    settings: MusicIslandSettings,
    power: IslandPowerPolicy,
    geometry: IslandGeometry,
    window: IslandBounds,
    expanded: Boolean,
    animate: Boolean,
    routeName: String?,
    modifier: Modifier = Modifier,
    onGesture: (IslandGesture) -> Unit,
    onAction: (IslandAction) -> Unit,
    onSeek: (Long) -> Unit,
    onSettled: () -> Unit = {},
    motion: State<IslandFrame>? = null,
    preview: Boolean = false,
    favoritePreview: Boolean? = null,
    interactive: Boolean = true,
    onHitAreaChanged: ((IslandHitArea) -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    compactCornerOverride: Float? = null,
    expandedCornerOverride: Float? = null
) {
    val local = track.packageName == LocalContext.current.packageName
    var artFlipDirection by remember { mutableFloatStateOf(1f) }
    val latestGesture by rememberUpdatedState<(IslandGesture) -> Unit>({ gesture ->
        when (musicIslandGestureAction(settings, gesture, expanded, track.idle)) {
            IslandAction.PREVIOUS -> artFlipDirection = -1f
            IslandAction.NEXT -> artFlipDirection = 1f
            else -> Unit
        }
        onGesture(gesture)
    })
    val playerAction: (IslandAction) -> Unit = { action ->
        when (action) {
            IslandAction.PREVIOUS -> artFlipDirection = -1f
            IslandAction.NEXT -> artFlipDirection = 1f
            else -> Unit
        }
        onAction(action)
    }
    val motionState = motion ?: rememberIslandMotion(
        settings, expanded, animate, geometry, fps = power.fps, onSettled = onSettled
    )
    val frame by motionState

    val artwork by rememberIslandArtwork(track, preview)
    val accent = rememberCoverAccentColor(track.path, defaultAccent, artwork = track.bitmap)
    val spectrumTint = remember(accent) {
        val (light, deep) = deriveWaveColors(accent)
        Brush.verticalGradient(listOf(light, deep))
    }
    val useSpectrum = !track.idle && settings[IslandToggle.SHOW_SPECTRUM] && settings.design != IslandDesign.MINIMAL
    val playerLightVisible = (expanded || animate || frame.content > 0f) && !power.oled
    val musicLight = playerLightVisible && !track.idle && settings[IslandToggle.BOTTOM_LIGHT] &&
        settings[IslandToggle.MUSIC_LIGHT_ENABLED] && power.dynamicLight
    val useSoftWave = playerLightVisible && musicIslandSoftWaveEnabled(settings, power, track.idle)
    val useLayeredWave = playerLightVisible && musicIslandLayeredWaveEnabled(settings, power, track.idle)
    val showIndicatorMotion = interactive && track.playing && power.visualizer && useSpectrum &&
        !(power.frozenCompact && !expanded)
    val readSpectrum = useSpectrum && local && power.visualizer && settings[IslandToggle.REAL_SPECTRUM]
    val appleSpectrum = settings[IslandToggle.APPLE_SPECTRUM]
    val levels = remember { mutableStateOf(FloatArray(0)) }
    LaunchedEffect(showIndicatorMotion, readSpectrum, appleSpectrum, power.fps, expanded, track.key) {
        if (showIndicatorMotion) {
            // Cap compact capsule visualizer to 30fps (expanded 45fps) so the overlay window
            // doesn't contend with the main app's 120Hz scroll pipeline.
            val targetFps = min(power.fps, if (expanded) 45 else 30).coerceAtLeast(15)
            val frameInterval = ((1000 + targetFps - 1) / targetFps).toLong()
            val start = SystemClock.elapsedRealtime()
            while (isActive) {
                val time = (SystemClock.elapsedRealtime() - start) / 1000.0
                val live = if (readSpectrum) musicIslandLiveSpectrum(SpectrumBus.levels.value, appleSpectrum) else FloatArray(0)
                levels.value = if (live.isNotEmpty()) live else musicIslandSimulatedSpectrum(time, appleSpectrum)
                delay(frameInterval)
            }
        }
    }

    val compact = geometry.compact
    val big = geometry.expanded
    val compactVisible = !expanded || animate || frame.content < 1f || frame.header < 1f
    val expandedVisible = expanded || animate || frame.content > 0f || frame.header > 0f
    val playerReady by remember(motionState) { derivedStateOf { frame.height >= .9f && frame.content >= .8f } }
    val controlsEnabled = interactive && expanded && (!animate || playerReady)
    val notificationStyle = settings.playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER
    val gesturesEnabled = !preview && settings[IslandToggle.GESTURES] &&
        (!settings[IslandToggle.GESTURES_ONLY_IDLE] || track.idle)
    fun hasGestureAction(gesture: IslandGesture): Boolean =
        when (musicIslandGestureAction(settings, gesture, expanded, track.idle)) {
            IslandAction.NONE, IslandAction.DISMISS_NOTIFICATION -> false
            else -> true
        }
    val acceptsDoubleTap = gesturesEnabled && hasGestureAction(IslandGesture.DOUBLE_TAP)
    val acceptsLongPress = gesturesEnabled && hasGestureAction(IslandGesture.LONG_PRESS)
    val base = if (power.oled) Color.Black else Color(settings.resolvedColorArgb)
    val opacity = if (power.oled) 1f else settings[IslandNumber.OPACITY]
    val showLens = settings[IslandToggle.LENS] && power.materialEffects && !power.oled &&
        (base != Color.Black || opacity < 1f)
    val smallCorner = compactCornerOverride ?: geometry.compactCorner(settings)
    val largeCorner = expandedCornerOverride ?: settings[IslandNumber.EXPANDED_RADIUS]
    val currentBounds = frame.bounds(geometry, window)
    val radius = interpolateIsland(smallCorner, largeCorner, frame.corner)
        .coerceIn(0f, min(currentBounds.width, currentBounds.height) / 2f)
    val upperRadius = radius
    val drawnScale = frame.squash
    val hitBounds = IslandBounds(
        currentBounds.x + currentBounds.width * (1f - drawnScale) / 2f,
        currentBounds.y + currentBounds.height * (1f - drawnScale) / 2f,
        currentBounds.width * drawnScale,
        currentBounds.height * drawnScale
    )
    val hitArea = IslandHitArea(hitBounds, upperRadius * drawnScale, radius * drawnScale)
    val lastReportedHitArea = remember { mutableStateOf<IslandHitArea?>(null) }
    if (onHitAreaChanged != null) SideEffect {
        if (lastReportedHitArea.value != hitArea) {
            lastReportedHitArea.value = hitArea
            onHitAreaChanged(hitArea)
        }
    }
    val useMinimalBorder = settings[IslandToggle.BORDER] && !power.oled
    val useBorderAccent = settings[IslandToggle.ACCENT_BORDER] && !power.oled
    val borderColor by animateColorAsState(
        targetValue = if (track.idle) Color.White else accent,
        animationSpec = tween(500),
        label = "islandBorderColor"
    )
    val sweepHighlightColor by animateColorAsState(
        targetValue = if (expanded) expandedSweepHighlightGray else Color.White,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "islandSweepHighlightColor"
    )
    val sweep = if (useBorderAccent && settings.borderStyle == IslandBorderStyle.SWEEP) {
        remember { IslandBorderSweep() }
    } else null
    val sweepPhase = if (sweep != null && interactive) {
        rememberInfiniteTransition(label = "islandBorderSweep").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
            label = "islandBorderSweepPhase"
        )
    } else null

    val input = Modifier
        .semantics {
            onClick(if (expanded) "收起灵动岛" else "展开灵动岛") {
                latestGesture(IslandGesture.TAP)
                true
            }
        }
        .pointerInput(acceptsDoubleTap, acceptsLongPress) {
            fun contains(point: Offset) =
                point.x >= 0f && point.x < size.width && point.y >= 0f && point.y < size.height
            detectTapGestures(
                onTap = { point ->
                    if (contains(point)) latestGesture(IslandGesture.TAP)
                },
                onDoubleTap = if (acceptsDoubleTap) ({ point ->
                    if (contains(point)) latestGesture(IslandGesture.DOUBLE_TAP)
                }) else null,
                onLongPress = if (acceptsLongPress) ({ point ->
                    if (contains(point)) latestGesture(IslandGesture.LONG_PRESS)
                }) else null
            )
        }
        .pointerInput(gesturesEnabled) {
            if (!gesturesEnabled) return@pointerInput
            var movement = Offset.Zero
            detectDragGestures(
                onDragStart = { movement = Offset.Zero },
                onDrag = { change, delta ->
                    movement += delta
                    change.consume()
                },
                onDragEnd = {
                    if (max(abs(movement.x), abs(movement.y)) >= 20.dp.toPx()) {
                        latestGesture(
                            if (abs(movement.x) > abs(movement.y)) {
                                if (movement.x > 0) IslandGesture.RIGHT else IslandGesture.LEFT
                            } else if (movement.y > 0) IslandGesture.DOWN else IslandGesture.UP
                        )
                    }
                }
            )
        }
    val width = interpolateIsland(compact.width, big.width, frame.shape)
    val height = interpolateIsland(compact.height, big.height, frame.height)
    val sampler = remember { IslandBlurSampler(width, height) }
    val blurEnabled = Build.VERSION.SDK_INT >= 31 && power.motionBlur && animate
    // Recomposition for artwork or playback can redraw the same animation frame.
    val blurRadii = remember(frame, width, height, blurEnabled) {
        if (blurEnabled) sampler.radii(width, height) else null
    }
    SideEffect { sampler.recordFrame(width, height) }
    // Keep one layer and a fixed transparent perimeter during both springs. With
    // a layer exactly as large as the card, DECAL blurs inward but crops the trail.
    val blurEffect = if (blurRadii != null) {
        remember((blurRadii.x * 2f).toInt(), (blurRadii.y * 2f).toInt()) {
            BlurEffect(blurRadii.x, blurRadii.y, TileMode.Decal)
        }
    } else null
    val blurPad = if (blurEnabled) with(LocalDensity.current) { 30f.toDp() } else 0.dp

    val headerProgress = frame.header.coerceIn(0f, 1f)
    val expandedContentShift = expandedIslandContentShift(headerProgress).dp
    val availableCompactH = (compact.height - geometry.cutoutContentInset).coerceAtLeast(10f)
    val minCompactArt = min(16f, (availableCompactH - 2f).coerceAtLeast(10f))
    val compactArtSize = (availableCompactH * .68f).coerceIn(minCompactArt, 36f)
    val artSize = interpolateIsland(compactArtSize, settings.playerStyle.artworkSize, headerProgress)
    val compactHeaderPad = min(6f, ((availableCompactH - compactArtSize) / 2f).coerceAtLeast(1f))
    val headerTop = interpolateIsland(compactHeaderPad, settings.playerStyle.headerInset, headerProgress)
    val headerPaddingBottom = interpolateIsland(compactHeaderPad, if (notificationStyle) 4f else 12f, headerProgress)
    Box(
        modifier.fillMaxSize().wrapContentSize(AbsoluteAlignment.TopLeft)
            .absoluteOffset((currentBounds.x - window.x).dp - blurPad, (currentBounds.y - window.y).dp - blurPad)
            .size(currentBounds.width.dp + blurPad * 2, currentBounds.height.dp + blurPad * 2)
            .graphicsLayer {
                scaleX = drawnScale
                scaleY = drawnScale
                renderEffect = blurEffect
            }
            .padding(blurPad)
            .drawWithContent {
                val w = size.width
                val h = size.height
                val at = Offset.Zero
                val area = size
                val lower = CornerRadius(radius.dp.toPx())
                val upper = CornerRadius(upperRadius.dp.toPx())
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(Rect(at, area), upper, upper, lower, lower),
                        Path.Direction.Clockwise
                    )
                }
                val light = settings[IslandNumber.LIGHT_STRENGTH] / 100f
                val glowProgress = frame.content.coerceIn(0f, 1f)
                val content = this@drawWithContent
                clipPath(path) {
                    drawRect(base.copy(alpha = opacity), at, area)
                    if (musicLight && settings[IslandToggle.DYNAMIC_ACCENT] && glowProgress > 0f) {
                        drawRect(Brush.radialGradient(
                            0f to accent.copy(alpha = .52f * glowProgress),
                            .45f to accent.copy(alpha = .22f * glowProgress),
                            .85f to accent.copy(alpha = .05f * glowProgress), 1f to Color.Transparent,
                            center = Offset(110f, 95f), radius = 420f
                        ), topLeft = at, size = area)
                    }
                    if (showLens) {
                        val refraction = settings[IslandNumber.REFRACTION].coerceIn(0f, 2f)
                        val tension = (settings[IslandNumber.SURFACE_TENSION] / 5f).coerceIn(0f, 1f)
                        val softHeight = (0.25f + settings[IslandNumber.BLUR_RADIUS] / 52f).coerceAtMost(0.8f)
                        val highlight = Color.White.copy(alpha = 0.08f + refraction * 0.30f)
                        drawRect(
                            Brush.verticalGradient(
                                0f to highlight,
                                tension * 0.65f + 0.24f to Color.Transparent,
                                1f to accent.copy(alpha = 0.13f * light),
                                startY = 0f, endY = h
                            ), topLeft = at, size = area
                        )
                        drawRect(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = refraction * 0.31f), Color.Transparent),
                                center = Offset(w * (0.30f + tension * 0.34f), 0f),
                                radius = max(w * 0.62f, h * softHeight)
                            ), topLeft = at, size = Size(w, h * softHeight)
                        )
                    }
                    content.drawContent()
                }
                if (useBorderAccent) {
                    val center = Offset(w / 2f, h / 2f)
                    val highlight = sweep?.let {
                        // Follow the visible height through reversals. Ease into the endpoints
                        // so the size spring can overshoot without making the highlight jump.
                        val progress = frame.height.coerceIn(0f, 1f)
                        val eased = progress * progress * (3f - 2f * progress)
                        val length = interpolateIsland(100f, 140f, eased).dp.toPx() / drawnScale
                        it.brush(path, center, length, sweepPhase?.value ?: 0f, sweepHighlightColor)
                    }
                    drawIslandAccentBorder(path, settings.borderStyle, borderColor, center, highlight)
                } else if (useMinimalBorder) {
                    drawPath(path, color = Color.White.copy(alpha = .10f), style = Stroke(.5.dp.toPx()))
                }
            }
    ) {
        if (useSoftWave) {
            ColorRhythmWave(
                accent = accent,
                isPlaying = interactive && track.playing,
                fillWidth = true,
                fps = power.fps,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { alpha = frame.content }
            )
        } else if (useLayeredWave) {
            IslandLayeredWave(
                accent = accent,
                isPlaying = interactive && track.playing,
                alpha = frame.content,
                fps = power.fps,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (interactive) {
            // The player controls receive taps above the island gesture target.
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(upperRadius.dp, upperRadius.dp, radius.dp, radius.dp))
                    .then(input)
            )
        }
        if (compactVisible && !track.idle && settings.design != IslandDesign.COVER) Box(
            Modifier.align(Alignment.TopCenter).size(compact.width.dp, compact.height.dp)
                .graphicsLayer { alpha = 1f - frame.content }
                .padding(top = geometry.cutoutContentInset.dp)
        ) {
            CompactMusicIsland(track, settings, artwork, accent, spectrumTint, { levels.value }, power, geometry.compactGap, availableCompactH)
        }
        // Translate the original centered layout as one group, without placing
        // any scrolling gesture layer over the tap target or altering the frame.
        if (!track.idle) Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .clipToBounds().layout { measurable, constraints ->
                val height = currentBounds.height.dp.roundToPx().coerceIn(0, constraints.maxHeight)
                val shift = expandedContentShift.roundToPx()
                val measureHeight = expandedIslandContentMeasureHeight(
                    viewportHeight = height,
                    restingHeight = big.height.dp.roundToPx(),
                    referenceHeight = IslandNumber.EXPANDED_HEIGHT.default.dp.roundToPx(),
                    shift = shift
                )
                val original = measurable.measure(constraints.copy(minHeight = 0, maxHeight = measureHeight))
                val top = expandedIslandContentTop(measureHeight, original.height, shift)
                layout(original.width, height) { original.placeRelative(0, top) }
            }) {
            if (settings.design == IslandDesign.COVER) {
                Box(Modifier.fillMaxWidth().padding(top = headerTop.dp, bottom = headerPaddingBottom.dp)
                    .height(artSize.dp)) {
                    MorphingMusicHeader(track, settings, artwork, power, spectrumTint, { levels.value }, headerProgress, frame.content, artSize,
                        min(16f, (availableCompactH - 4f).coerceAtLeast(8f)),
                        controlsEnabled, expanded, artFlipDirection, { artFlipDirection = 1f }, playerAction)
                }
            }
            if (expandedVisible && (frame.content > 0f || headerProgress > 0f)) Box(
                Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                    // n5.e1 measures the body at its final height minus what the header
                    // used in the current frame, then reveals that body from the top.
                    val used = (currentBounds.height.dp.roundToPx() - constraints.maxHeight).coerceAtLeast(0)
                    val maxHeight = (big.height.dp.roundToPx() - used).coerceAtLeast(0)
                    val body = measurable.measure(constraints.copy(minHeight = 0, maxHeight = maxHeight))
                    val height = constraints.constrainHeight((body.height * headerProgress).roundToInt())
                    layout(body.width, height) { body.placeRelative(0, 0) }
                }
                .graphicsLayer { alpha = frame.content }
            ) {
                ExpandedMusicIsland(track, settings, artwork, accent, spectrumTint, routeName, power, { levels.value },
                    settings.design == IslandDesign.COVER, big.height, controlsEnabled, favoritePreview, playerAction, onSeek,
                    onAddToPlaylist)
            }
        }
    }
}

private fun DrawScope.drawIslandAccentBorder(
    path: Path, style: IslandBorderStyle, accent: Color, center: Offset, sweepHighlight: Brush?
) {
    // g0.c.y and s5.b use a 0.5 dp solid edge, 1 dp for the shader styles.
    val alpha = .25f
    val width = 1.dp.toPx()
    val edge = accent.copy(alpha = alpha)
    fun gradient(opacity: Float): Brush {
        val light = lerp(accent, Color.White, .55f).copy(alpha = opacity)
        val dark = Color(accent.red * .65f, accent.green * .65f, accent.blue * .65f, opacity)
        val base = accent.copy(alpha = opacity)
        return Brush.sweepGradient(listOf(base, light, dark, light, base), center)
    }
    when (style) {
        IslandBorderStyle.SWEEP -> {
            drawPath(path, color = edge, style = Stroke(width))
            if (sweepHighlight != null) drawPath(path, brush = sweepHighlight, style = Stroke(width))
        }
        IslandBorderStyle.GLOW -> {
            drawPath(path, color = accent.copy(alpha = alpha * .14f), style = Stroke(width * 4.6f))
            drawPath(path, color = accent.copy(alpha = alpha * .26f), style = Stroke(width * 2.6f))
            drawPath(path, brush = gradient(alpha * 1.5f), style = Stroke(width))
        }
    }
}

private class IslandBorderSweep {
    private val measure = PathMeasure()
    private val point = FloatArray(2)
    private val matrix = Matrix()
    private val colors = IntArray(17)
    private var cachedColorArgb = Int.MIN_VALUE

    private fun ensureColors(baseColor: Color) {
        val argb = baseColor.toArgb()
        if (argb == cachedColorArgb) return
        cachedColorArgb = argb
        for (index in colors.indices) {
            val opacity = .60f * (1f - abs(index / 8f - 1f))
            colors[index] = baseColor.copy(alpha = opacity).toArgb()
        }
    }

    fun brush(path: Path, center: Offset, length: Float, phase: Float, baseColor: Color = Color.White): Brush? {
        measure.setPath(path.asAndroidPath(), true)
        val perimeter = measure.length
        if (perimeter <= 0f) return null
        ensureColors(baseColor)

        val span = length.coerceAtMost(perimeter)
        val start = (phase * perimeter + perimeter - span / 2f) % perimeter
        fun angleAt(distance: Float): Float {
            measure.getPosTan(distance % perimeter, point, null)
            return atan2(point[1] - center.y, point[0] - center.x) / (2f * PI.toFloat())
        }

        // Sample the stops in arc-length space so both transparent ends stay
        // the same distance apart on straight sections and around the corners.
        val startAngle = angleAt(start)
        val stops = FloatArray(colors.size) { index ->
            when {
                index == 0 -> 0f
                index == colors.lastIndex && span == perimeter -> 1f
                else -> {
                    val angle = angleAt(start + span * index / colors.lastIndex) - startAngle
                    if (angle < 0f) angle + 1f else angle
                }
            }
        }
        val shader = SweepGradient(center.x, center.y, colors, stops)
        matrix.setRotate(startAngle * 360f, center.x, center.y)
        shader.setLocalMatrix(matrix)
        return ShaderBrush(shader)
    }
}

private data class IslandArtwork(val trackKey: String, val image: ImageBitmap?)

@Composable
private fun rememberIslandArtwork(track: IslandTrack, preview: Boolean): State<IslandArtwork> {
    if (preview && track.bitmap != null) {
        return rememberUpdatedState(remember(track.key, track.bitmap) {
            IslandArtwork(track.key, track.bitmap.asImageBitmap())
        })
    }
    val context = LocalContext.current.applicationContext
    return produceState(IslandArtwork(track.key, null), track.key, track.path, track.bitmap) {
        val bitmap = track.bitmap?.takeUnless { it.isRecycled }?.asImageBitmap()
            ?: track.path?.takeIf { it.isNotBlank() }?.let { CoverBitmapCache.load(context, it) }
        value = IslandArtwork(track.key, bitmap)
    }
}

@Composable
private fun CompactMusicIsland(
    track: IslandTrack, settings: MusicIslandSettings, art: IslandArtwork, accent: Color,
    spectrumTint: Brush, levels: () -> FloatArray, power: IslandPowerPolicy, cutoutGap: Float,
    compactHeight: Float
) {
    val minCompactArt = min(16f, (compactHeight - 2f).coerceAtLeast(10f))
    val compactSpectrumH = min(16f, (compactHeight - 4f).coerceAtLeast(8f))
    Row(
        Modifier.fillMaxSize().padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when {
            settings.design != IslandDesign.MINIMAL -> Arrangement.spacedBy(8.dp)
            cutoutGap > 0f -> Arrangement.End
            else -> Arrangement.Center
        }
    ) {
        when (settings.design) {
            IslandDesign.COVER -> {
                IslandAlbumArt(art.trackKey, art.image, settings, power,
                    Modifier.size((compactHeight * .68f).coerceIn(minCompactArt, 36f).dp), compact = true)
                Spacer(Modifier.weight(1f))
            }
            IslandDesign.TITLE -> {
                Text(track.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold)
                if (cutoutGap > 0f) Spacer(Modifier.width((cutoutGap / 2f).dp))
            }
            IslandDesign.MINIMAL -> Icon(Icons.Rounded.MusicNote, track.title, tint = accent, modifier = Modifier.size(min(15f, (compactHeight - 2f).coerceAtLeast(10f)).dp))
        }
        if (settings.design != IslandDesign.MINIMAL) {
            if (settings[IslandToggle.SHOW_SPECTRUM] && power.visualizer) {
                IslandSpectrum(levels, track.playing, settings[IslandToggle.APPLE_SPECTRUM], spectrumTint, Modifier.size(25.dp, compactSpectrumH.dp))
            } else if (track.playing) {
                Box(Modifier.size(5.dp).background(accent, RoundedCornerShape(50)))
            }
        }
    }
}

@Composable
private fun IslandSpectrum(levels: () -> FloatArray, playing: Boolean, symmetric: Boolean, tint: Brush, modifier: Modifier) {
    val active by animateFloatAsState(if (playing) 1f else 0f,
        animationSpec = tween(400), label = "islandSpectrumActive")
    Canvas(modifier) {
        val sampled = levels()
        val count = if (symmetric) 6 else 5
        val desiredStroke = (if (symmetric) 2.6f else 3f).dp.toPx()
        val desiredGap = (if (symmetric) 1.8f else 2f).dp.toPx()
        val scale = min(1f, size.width / (count * desiredStroke + (count - 1) * desiredGap))
        val stroke = desiredStroke * scale
        val gap = desiredGap * scale
        val left = (size.width - (count * stroke + (count - 1) * gap)) / 2f
        for (i in 0 until count) {
            val rest = musicIslandRestingSpectrumLevel(i, symmetric)
            val signal = sampled.getOrNull(i)?.coerceIn(0f, 1f) ?: rest
            val value = interpolateIsland(rest, signal, active)
            val h = if (symmetric) stroke + (size.height - stroke) * value else size.height * value
            drawRoundRect(tint, Offset(left + i * (stroke + gap), (size.height - h) / 2),
                Size(stroke, h), CornerRadius(stroke / 2))
        }
    }
}

@Composable
private fun IslandAlbumArt(
    key: String,
    art: ImageBitmap?,
    settings: MusicIslandSettings,
    power: IslandPowerPolicy,
    modifier: Modifier,
    compact: Boolean = false,
    cornerPercent: Float? = null,
    pressZoomEnabled: Boolean = false,
    expanded: Boolean = false,
    flipDirection: Float = 1f,
    onFlipSettled: () -> Unit = {}
) {
    var artPressed by remember { mutableStateOf(false) }
    val flip = settings[IslandToggle.ART_FLIP]
    val rotation = remember { Animatable(0f) }
    val flipScale = remember { Animatable(1f) }
    var displayed by remember { mutableStateOf(IslandArtwork(key, art)) }
    val latestArtwork by rememberUpdatedState(IslandArtwork(key, art))
    val latestSettled by rememberUpdatedState(onFlipSettled)
    val pressedScale by animateFloatAsState(
        if (pressZoomEnabled && artPressed) 0.9f else 1f,
        label = "albumArtPressScale"
    )
    val corner = cornerPercent ?: settings[if (compact) IslandNumber.COMPACT_ART_RADIUS else IslandNumber.EXPANDED_ART_RADIUS]
    val artShape = remember(corner) {
        val fraction = corner.coerceIn(0f, 50f) / 100f
        RoundedCornerShape(object : CornerSize {
            override fun toPx(shapeSize: Size, density: Density): Float = shapeSize.minDimension * fraction
        })
    }
    LaunchedEffect(key, expanded, flip, power.frozenCompact) {
        if (displayed.trackKey == key) {
            displayed = latestArtwork
            rotation.snapTo(0f)
            flipScale.snapTo(1f)
            return@LaunchedEffect
        }
        if (expanded && flip && !power.frozenCompact) {
            // Reference: turn the old cover to the edge, exchange it, then spring the new cover into place.
            val out = tween<Float>(210, easing = CubicBezierEasing(.4f, 0f, .65f, .7f))
            coroutineScope {
                launch { flipScale.animateTo(.86f, out) }
                rotation.animateTo(-90f * flipDirection, out)
            }
            displayed = latestArtwork
            rotation.snapTo(90f * flipDirection)
            coroutineScope {
                launch { flipScale.animateTo(1f, spring(dampingRatio = .5f, stiffness = 75f)) }
                rotation.animateTo(0f, spring(dampingRatio = .29f, stiffness = 75f))
            }
            latestSettled()
        } else {
            displayed = latestArtwork
            rotation.snapTo(0f)
            flipScale.snapTo(1f)
        }
    }
    LaunchedEffect(key, art) {
        if (displayed.trackKey == key) displayed = latestArtwork
    }
    Box(
        modifier.then(
            if (pressZoomEnabled) Modifier.pointerInput(Unit) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            artPressed = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                        }
                    }
                } finally { artPressed = false }
            } else Modifier
        ).graphicsLayer {
            rotationY = rotation.value
            cameraDistance = 10.dp.toPx()
            scaleX = settings[IslandNumber.ART_SCALE] / 100f * pressedScale * flipScale.value
            scaleY = scaleX
        }.clip(artShape)
            .background(Color.White.copy(alpha = 0.08f))
            .then(if (!compact && cornerPercent == null && settings.playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER) {
                Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), artShape)
            } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(targetState = displayed, contentKey = { it.trackKey },
            transitionSpec = {
                when {
                    power.frozenCompact || (expanded && flip) -> EnterTransition.None togetherWith ExitTransition.None
                    expanded -> fadeIn(tween(280)) togetherWith fadeOut(tween(260, delayMillis = 40))
                    else -> (fadeIn(tween(380)) + scaleIn(spring(dampingRatio = .75f, stiffness = 180f), initialScale = .84f)) togetherWith
                        (fadeOut(tween(260)) + scaleOut(tween(260), targetScale = .92f))
                }
            }, label = "compactAlbumArt") { item ->
            if (item.image != null) Image(item.image, null, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(0.63f), tint = Color.White.copy(alpha = 0.85f))
        }
    }
}

private class IslandTrackTextMetrics {
    var titleHeight by mutableIntStateOf(0)
    var artistHeight by mutableIntStateOf(0)

    // A centered text block's gap is half the difference between its two line heights.
    fun spectrumOffset(hasArtist: Boolean): Float =
        if (hasArtist && titleHeight > 0 && artistHeight > 0) (titleHeight - artistHeight) / 2f else 0f
}

@Composable
private fun MorphingMusicHeader(
    track: IslandTrack,
    settings: MusicIslandSettings,
    art: IslandArtwork,
    power: IslandPowerPolicy,
    spectrumTint: Brush,
    levels: () -> FloatArray,
    progress: Float,
    titleAlpha: Float,
    artSize: Float,
    compactSpectrumHeight: Float,
    controlsEnabled: Boolean,
    expanded: Boolean,
    flipDirection: Float,
    onFlipSettled: () -> Unit,
    onAction: (IslandAction) -> Unit
) {
    val textMetrics = remember { IslandTrackTextMetrics() }
    val notificationStyle = settings.playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER
    val horizontalPadding = interpolateIsland(10f, 16f, progress)
    val textSlide = with(LocalDensity.current) { 24.dp.toPx() }
    val artworkCorner = interpolateIsland(
        settings[IslandNumber.COMPACT_ART_RADIUS], settings[IslandNumber.EXPANDED_ART_RADIUS], progress
    )
    Row(Modifier.fillMaxSize().padding(horizontal = horizontalPadding.dp), verticalAlignment = Alignment.CenterVertically) {
        IslandAlbumArt(art.trackKey, art.image, settings, power,
            Modifier.size(artSize.dp)
                .then(if (controlsEnabled) Modifier.clickable { onAction(IslandAction.OPEN_PLAYER) } else Modifier),
            cornerPercent = artworkCorner, pressZoomEnabled = controlsEnabled, expanded = expanded,
            flipDirection = flipDirection, onFlipSettled = onFlipSettled)
        val marqueeLead = (8f * progress).dp
        Spacer(Modifier.width((8f * progress).dp))
        val textFadePad = (8f * progress).dp
        val textFadePadPx = with(LocalDensity.current) { textFadePad.roundToPx() }
        Box(Modifier.weight(1f).padding(end = ((if (notificationStyle) 9f else 4f) * progress).dp)
            .layout { measurable, constraints ->
                val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                if (text.height == 0) return@layout layout(text.width, 0) {}
                val coreHeight = (text.height - 2 * textFadePadPx).coerceAtLeast(0)
                val reportedHeight = if (constraints.hasBoundedHeight) minOf(coreHeight, constraints.maxHeight) else coreHeight
                val topOffset = ((reportedHeight - coreHeight) / 2f).roundToInt()
                layout(text.width, reportedHeight) { text.placeRelative(0, topOffset - textFadePadPx) }
            }) {
            if (titleAlpha > .005f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .softVerticalEdges(edgeHeight = textFadePad, blurRadius = 2.dp)
                ) {
                    AnimatedContent(
                        targetState = track.title to track.artist,
                        modifier = Modifier.graphicsLayer { alpha = titleAlpha },
                        transitionSpec = {
                            if (settings[IslandToggle.ART_FLIP] && expanded) {
                                val distance = (textSlide * flipDirection).toInt()
                                ((slideInVertically(tween(280)) { distance } + fadeIn(tween(260))) togetherWith
                                    (slideOutVertically(tween(180)) { -distance } + fadeOut(tween(160))))
                                    .using(SizeTransform(clip = false))
                            } else (fadeIn(tween(180)) togetherWith fadeOut(tween(180)))
                                .using(SizeTransform(clip = false))
                        },
                        label = "islandTrackText"
                    ) { (title, artist) ->
                        IslandTrackText(
                            title,
                            artist,
                            notificationStyle,
                            scrolling = track.playing,
                            visible = expanded,
                            modifier = Modifier.padding(start = marqueeLead, top = textFadePad, bottom = textFadePad),
                            metrics = textMetrics.takeIf { title == track.title && artist == track.artist }
                        )
                    }
                }
            }
        }
        if (settings[IslandToggle.SHOW_SPECTRUM] && power.visualizer) {
            IslandSpectrum(levels, track.playing, settings[IslandToggle.APPLE_SPECTRUM], spectrumTint,
                Modifier.size(25.dp, interpolateIsland(compactSpectrumHeight, 18f, progress).dp).graphicsLayer {
                    translationX = ((if (notificationStyle) -4f else -8f) * progress).dp.toPx()
                    translationY = textMetrics.spectrumOffset(track.artist.isNotBlank()) * progress
                })
        }
    }
}

@Composable
private fun IslandTrackText(
    title: String,
    artist: String,
    notificationStyle: Boolean,
    scrolling: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier,
    metrics: IslandTrackTextMetrics? = null
) {
    androidx.compose.runtime.CompositionLocalProvider(com.pocket.tune.LocalHomeHeaderActive provides visible) {
    Column(modifier) {
        RadioSongTitle(
            text = title,
            style = TextStyle(
                fontSize = if (notificationStyle) 17.sp else 18.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White,
            modifier = Modifier.fillMaxWidth(),
            holdMs = 2_000L,
            marqueeGutter = 8.dp,
            softVerticalEdges = false,
            scrolling = scrolling,
            finishCycleOnPause = true,
            onTextLayout = { metrics?.titleHeight = it.size.height }
        )
        if (artist.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            RadioSongTitle(
                text = artist,
                style = TextStyle(
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = if (notificationStyle) .58f else .60f),
                modifier = Modifier.fillMaxWidth(),
                holdMs = 2_000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                scrolling = scrolling,
                finishCycleOnPause = true,
                onTextLayout = { metrics?.artistHeight = it.size.height }
            )
        }
    }
    }
}

@Composable
private fun IslandSkipButton(
    next: Boolean,
    notificationStyle: Boolean,
    controlsEnabled: Boolean,
    canSkip: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(if (notificationStyle) 48.dp else 52.dp)
            .semantics { contentDescription = if (next) "下一首" else "上一首" }
            .clickable(
                enabled = controlsEnabled && canSkip,
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        IslandSkipGlyph(
            next = next,
            playIconSize = if (notificationStyle) 28.dp else 36.dp,
            modifier = Modifier.size(if (notificationStyle) 23.dp else 30.dp).graphicsLayer {
                alpha = if (canSkip) 1f else .32f
            }
        )
    }
}

@Composable
private fun ExpandedMusicIsland(
    track: IslandTrack,
    settings: MusicIslandSettings,
    art: IslandArtwork,
    accent: Color,
    spectrumTint: Brush,
    routeName: String?,
    power: IslandPowerPolicy,
    levels: () -> FloatArray,
    separateHeader: Boolean,
    expandedHeight: Float,
    controlsEnabled: Boolean,
    favoritePreview: Boolean?,
    onAction: (IslandAction) -> Unit,
    onSeek: (Long) -> Unit,
    onAddToPlaylist: (() -> Unit)?
) {
    val notificationStyle = settings.playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER
    val context = LocalContext.current
    val appContext = context.applicationContext
    val app = appContext as? PocketTuneApp
    val isLocalTrack = track.packageName == context.packageName
    // The media metadata can momentarily lag behind the player's own state; fall back
    // to the live local player id so the heart and the add-to-playlist dialog still
    // bind to the song that is actually playing.
    val favoriteSongId = if (isLocalTrack) {
        track.songId ?: app?.musicPlayer?.state?.value?.songId
    } else null
    val cloudFavVersion by com.pocket.tune.data.repo.CloudFavoriteStore.version.collectAsState()
    val cloudRemoteFavorite = remember(isLocalTrack, track.title, track.artist, cloudFavVersion) {
        isLocalTrack && com.pocket.tune.data.repo.CloudFavoriteStore.isRemoteFavorite(
            context, track.title, track.artist
        )
    }
    val cloudRemoved = remember(isLocalTrack, track.title, track.artist, cloudFavVersion) {
        isLocalTrack && com.pocket.tune.data.repo.CloudFavoriteStore.isRemoved(
            context, track.title, track.artist
        )
    }
    val roomFavorite by produceState<Boolean?>(null, favoriteSongId, track.title, track.artist, track.packageName) {
        val id = favoriteSongId
        when {
            app == null || !isLocalTrack -> value = null
            id != null && id > 0 -> app.repository.observeIsFavoriteSong(id).collect { value = it }
            track.title.isNotBlank() -> app.repository.observeIsFavoriteByTitleArtist(track.title, track.artist)
                .collect { value = it }
            else -> value = null
        }
    }
    val savedFavorite = when {
        !isLocalTrack -> null
        cloudRemoved -> false
        roomFavorite == true || cloudRemoteFavorite -> true
        roomFavorite == false -> false
        else -> null
    }
    val favorite = favoritePreview ?: savedFavorite
    // The heart used to be disabled until Room delivered the song row. An empty
    // result (cloud id, metadata race) left it dead, so the button now stays usable
    // for local tracks and paints optimistically until the database answers.
    var optimisticFavorite by remember(track.key) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(savedFavorite) {
        if (savedFavorite != null && savedFavorite == optimisticFavorite) optimisticFavorite = null
    }
    LaunchedEffect(optimisticFavorite) {
        if (optimisticFavorite != null) {
            delay(1_200L)
            optimisticFavorite = null
        }
    }
    val shownFavorite = optimisticFavorite ?: favorite ?: false
    val canFavoriteTrack = favorite != null || isLocalTrack
    val canFavorite = controlsEnabled && canFavoriteTrack
    val scope = rememberCoroutineScope()
    val showTransport = expandedHeight > 110f
    val fillExpandedBody = (notificationStyle && separateHeader) || (!notificationStyle && showTransport)
    Column(
        Modifier.then(if (fillExpandedBody) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(horizontal = if (notificationStyle) 16.dp else 12.dp)
    ) {
        val artworkSize = settings.playerStyle.artworkSize.dp
        if (!separateHeader) Row(Modifier.fillMaxWidth().padding(top = settings.playerStyle.headerInset.dp,
            bottom = if (notificationStyle) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (settings.design != IslandDesign.MINIMAL) {
                IslandAlbumArt(art.trackKey, art.image, settings, power, Modifier.size(artworkSize))
            }
            val textMetrics = remember { IslandTrackTextMetrics() }
            IslandTrackText(
                track.title, track.artist, notificationStyle,
                scrolling = track.playing, visible = true, modifier = Modifier.weight(1f), metrics = textMetrics
            )
            if (settings[IslandToggle.SHOW_SPECTRUM] && power.visualizer) {
                IslandSpectrum(levels, track.playing, settings[IslandToggle.APPLE_SPECTRUM], spectrumTint,
                    Modifier.size(25.dp, 18.dp).graphicsLayer {
                        translationY = textMetrics.spectrumOffset(track.artist.isNotBlank())
                    })
            } else if (settings[IslandToggle.SHOW_ROUTE] && routeName != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Headphones, "蓝牙音频设备", tint = accent, modifier = Modifier.size(16.dp))
                    Text(routeName, Modifier.widthIn(max = 54.dp), color = accent, fontSize = 9.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val showTimeline = expandedHeight > 80f && settings[IslandToggle.SHOW_PROGRESS] && track.durationMs > 0L
        val transportHeight = if (notificationStyle) 40.dp else 52.dp
        val timelineGap = if (notificationStyle) 12.5.dp else 20.dp
        val transportGap = when {
            !notificationStyle -> 18.dp
            showTimeline -> 10.5.dp
            else -> 12.0.dp
        }
        val transportBottom = when {
            !notificationStyle -> 0.dp
            showTimeline -> 17.5.dp
            else -> 11.5.dp
        }
        if (showTimeline) {
            Spacer(Modifier.height(timelineGap))
            IslandTimeline(
                track, notificationStyle, controlsEnabled, power.fps, onSeek,
                modifier = Modifier.offset(y = if (notificationStyle) (-3).dp else (-13).dp)
            )
        }
        if (!showTransport) return@Column
        val transportRow: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth()
                .offset { IntOffset(0, expandedIslandTransportOffsetPx(settings.playerStyle, density)) }
                .padding(horizontal = if (notificationStyle) 4.dp else 0.dp)
                .height(transportHeight),
                horizontalArrangement = if (notificationStyle) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                if (notificationStyle) {
                    val heartFill by animateFloatAsState(if (shownFavorite) 1f else 0f,
                        tween(220), label = "islandHeartFill")
                    val heartColor by animateColorAsState(
                        if (shownFavorite) IslandLikedHeartColor else Color.White.copy(alpha = .88f),
                        tween(220), label = "islandHeartColor")
                    val heartScale = remember { Animatable(1f) }
                    val heartBorderAlpha = (if (canFavoriteTrack) .88f else .3f) * (1f - heartFill).coerceIn(0f, 1f)
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(50))
                        .clickable(interactionSource = remember { MutableInteractionSource() },
                            indication = null, enabled = canFavorite) {
                            optimisticFavorite = !shownFavorite
                            onAction(IslandAction.FAVORITE)
                            scope.launch {
                                heartScale.animateTo(1.12f, spring(dampingRatio = .35f, stiffness = 700f))
                                heartScale.animateTo(1f, spring(dampingRatio = .55f, stiffness = 500f))
                            }
                        }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(23.dp).graphicsLayer {
                            scaleX = heartScale.value
                            scaleY = heartScale.value
                        }) {
                            Icon(Icons.Rounded.FavoriteBorder, "收藏", Modifier.fillMaxSize(),
                                tint = Color.White.copy(alpha = heartBorderAlpha))
                            IslandFilledHeartGlyph(Modifier.fillMaxSize().graphicsLayer {
                                alpha = heartFill.coerceIn(0f, 1f)
                            }, tint = heartColor)
                        }
                    }
                }
                IslandSkipButton(false, notificationStyle, controlsEnabled, track.canSkipBack) {
                    onAction(IslandAction.PREVIOUS)
                }
                val togglePlayback = { onAction(IslandAction.PLAY_PAUSE) }
                val playbackButton = Modifier.requiredSize(if (notificationStyle) 44.dp else 52.dp)
                FlClashElasticPress(
                    enabled = controlsEnabled,
                    modifier = if (controlsEnabled) playbackButton.semantics {
                        role = Role.Button
                        onClick {
                            togglePlayback()
                            true
                        }
                    } else playbackButton,
                    onClick = togglePlayback
                ) {
                    FlClashPlayPauseGlyph(
                        isPlaying = track.playing,
                        color = Color.White,
                        contentDescription = if (track.playing) "暂停" else "播放",
                        modifier = Modifier.size(if (notificationStyle) 28.dp else 36.dp)
                    )
                }
                IslandSkipButton(true, notificationStyle, controlsEnabled, track.canSkipForward) {
                    onAction(IslandAction.NEXT)
                }
                if (notificationStyle) {
                    val plusInteraction = remember { MutableInteractionSource() }
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable(
                            interactionSource = plusInteraction, indication = null,
                            enabled = controlsEnabled && onAddToPlaylist != null
                        ) { onAddToPlaylist?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        IslandPlusGlyph(Color.White.copy(alpha = .90f),
                            Modifier.size(23.dp))
                    }
                }
            }
        }
        if (notificationStyle && separateHeader) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                transportRow()
            }
        } else if (!notificationStyle) {
            Box(
                Modifier.fillMaxWidth().weight(1f).layout { measurable, constraints ->
                    val rowHeight = transportHeight.roundToPx()
                    val child = measurable.measure(
                        constraints.copy(
                            minHeight = rowHeight.coerceAtMost(constraints.maxHeight),
                            maxHeight = rowHeight.coerceAtLeast(constraints.minHeight)
                        )
                    )
                    // Use the seek bar's visual inset when calculating the row's base position.
                    // The style-specific offset is applied to the row on top of this layout.
                    val bottomBiasPx = if (showTimeline) 6.5.dp.toPx() else 0f
                    val y = ((constraints.maxHeight - child.height - bottomBiasPx) / 2f)
                        .roundToInt()
                        .coerceAtLeast((-6).dp.roundToPx())
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        child.placeRelative(0, y)
                    }
                }
            ) {
                transportRow()
            }
        } else {
            Spacer(Modifier.height(transportGap))
            transportRow()
            if (transportBottom > 0.dp) Spacer(Modifier.height(transportBottom))
        }
    }
}

@Composable
private fun IslandTimeline(
    track: IslandTrack,
    notificationStyle: Boolean,
    controlsEnabled: Boolean,
    fps: Int,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val duration = track.durationMs.coerceAtLeast(1L)
    val scope = rememberCoroutineScope()
    val clock = remember(track.key, duration) {
        val now = maxOf(SystemClock.elapsedRealtime(), track.sampledAt)
        IslandTimelineClock(
            anchorPosMs = track.position(now).coerceIn(0L, duration),
            anchorTimeMs = now,
            wasPlaying = track.playing,
            lastSpeed = track.speed,
            lastTrackPosMs = track.positionMs,
            lastTrackSampledAt = track.sampledAt
        )
    }
    val liveClockMs = remember(track.key, duration) { mutableLongStateOf(clock.anchorTimeMs) }
    var drag by remember(track.key, duration) { mutableStateOf<Float?>(null) }
    var pendingSeek by remember(track.key, duration) { mutableStateOf<IslandTimelineSeek?>(null) }
    val seekSlide = remember(track.key, duration) { Animatable(0f) }
    val latestTrack by rememberUpdatedState(track)
    val seek by rememberUpdatedState(onSeek)

    val stateChanged = track.playing != clock.wasPlaying || track.speed != clock.lastSpeed
    val sampleChanged = track.positionMs != clock.lastTrackPosMs || track.sampledAt != clock.lastTrackSampledAt
    if (stateChanged || sampleChanged) {
        val nowMs = maxOf(SystemClock.elapsedRealtime(), track.sampledAt)
        val targetPos = track.positionMs.coerceIn(0L, duration)
        if (stateChanged) {
            val currentDisplayed = clock.displayedPosAt(nowMs, duration)
            val diff = targetPos - currentDisplayed
            val basePos = if (abs(diff) <= 450L) currentDisplayed else targetPos
            clock.anchorPosMs = basePos
            clock.anchorTimeMs = nowMs
            clock.rateScale = if (track.playing && track.speed != 0f && abs(diff) <= 450L) {
                when {
                    diff < -30L -> 0.85f
                    diff > 30L -> 1.15f
                    else -> 1f
                }
            } else 1f
            liveClockMs.longValue = nowMs
        } else if (!track.playing || track.speed == 0f) {
            if (abs(targetPos - clock.anchorPosMs) > 450L) {
                clock.anchorPosMs = targetPos
            }
            clock.anchorTimeMs = nowMs
            clock.rateScale = 1f
            liveClockMs.longValue = nowMs
        } else {
            val predicted = clock.displayedPosAt(nowMs, duration)
            val drift = targetPos - predicted
            if (abs(drift) > 450L) {
                clock.anchorPosMs = targetPos
                clock.anchorTimeMs = nowMs
                clock.rateScale = 1f
                liveClockMs.longValue = nowMs
            } else {
                clock.anchorPosMs = predicted
                clock.anchorTimeMs = nowMs
                clock.rateScale = when {
                    drift < -40L -> 0.85f
                    drift > 40L -> 1.15f
                    else -> 1f
                }
                liveClockMs.longValue = maxOf(liveClockMs.longValue, nowMs)
            }
        }
        clock.wasPlaying = track.playing
        clock.lastSpeed = track.speed
        clock.lastTrackPosMs = track.positionMs
        clock.lastTrackSampledAt = track.sampledAt
    }

    fun livePlaybackFraction(): Float {
        val nowMs = maxOf(liveClockMs.longValue, clock.anchorTimeMs)
        val pos = clock.displayedPosAt(nowMs, duration)
        return (pos.toDouble() / duration).toFloat().coerceIn(0f, 1f)
    }

    fun currentFraction(): Float {
        drag?.let { return it }
        val pending = pendingSeek
        if (pending != null) return if (pending.animated) seekSlide.value else pending.fraction
        return livePlaybackFraction()
    }

    fun requestSeek(fraction: Float, animated: Boolean) {
        val target = fraction.coerceIn(0f, 1f)
        val position = (target.toDouble() * duration).toLong()
        val nowMs = SystemClock.elapsedRealtime()
        val startFraction = currentFraction()
        pendingSeek = IslandTimelineSeek(target, position, nowMs, animated)
        clock.anchorPosMs = position.coerceIn(0L, duration)
        clock.anchorTimeMs = nowMs
        clock.rateScale = 1f
        liveClockMs.longValue = nowMs
        if (animated) {
            scope.launch {
                seekSlide.snapTo(startFraction)
                seekSlide.animateTo(target, tween(islandSeekSlideMs))
            }
        }
        seek(position)
    }

    LaunchedEffect(track.key, duration, track.playing, track.speed, fps) {
        if (track.playing && track.speed != 0f) {
            val stepMs = if (fps in 1..59) (1000L / fps).coerceAtLeast(16L) else 0L
            while (isActive) {
                if (stepMs > 0L) {
                    liveClockMs.longValue = SystemClock.elapsedRealtime()
                    delay(stepMs)
                } else {
                    withFrameNanos {
                        liveClockMs.longValue = SystemClock.elapsedRealtime()
                    }
                }
            }
        }
    }

    val pending = pendingSeek
    LaunchedEffect(track.key, pending) {
        if (pending == null) return@LaunchedEffect
        if (pending.animated) delay(islandSeekSlideMs.toLong())
        // External sessions may keep publishing the old position while processing a seek.
        withTimeoutOrNull(750L) {
            snapshotFlow { latestTrack }.first { sample ->
                val afterRequest = sample.sampledAt >= pending.requestedAt
                val playbackOffset = if (sample.playing) {
                    ((sample.sampledAt - pending.requestedAt).coerceAtLeast(0L) * sample.speed).toLong()
                } else 0L
                val expected = (pending.positionMs + playbackOffset).coerceIn(0L, duration)
                afterRequest && abs(sample.positionMs - expected) <= 750L
            }
        }
        val latest = latestTrack
        val settledNow = maxOf(SystemClock.elapsedRealtime(), latest.sampledAt)
        clock.anchorPosMs = latest.positionMs.coerceIn(0L, duration)
        clock.anchorTimeMs = settledNow
        clock.rateScale = 1f
        clock.wasPlaying = latest.playing
        clock.lastSpeed = latest.speed
        clock.lastTrackPosMs = latest.positionMs
        clock.lastTrackSampledAt = latest.sampledAt
        liveClockMs.longValue = settledNow
        pendingSeek = null
    }

    val elapsedSec by remember(track.key, duration) {
        derivedStateOf {
            ((currentFraction() * duration).toLong().coerceIn(0L, duration)) / 1000L
        }
    }
    val remainingSec by remember(track.key, duration) {
        derivedStateOf {
            val elapsedMs = (currentFraction() * duration).toLong().coerceIn(0L, duration)
            (duration - elapsedMs) / 1000L
        }
    }
    val semanticsFraction = drag ?: (elapsedSec * 1000f / duration).coerceIn(0f, 1f)
    val restingHeight = if (notificationStyle) 6f else 5f
    val trackHeight by animateFloatAsState(if (drag == null) restingHeight else maxOf(8f, restingHeight * 2),
        spring(dampingRatio = .75f, stiffness = 400f), label = "track_height")
    val enabled = controlsEnabled && track.canSeek
    val latestRequestSeek by rememberUpdatedState<(Float, Boolean) -> Unit>(::requestSeek)
    val bar: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.height(if (notificationStyle) 28.dp else 18.dp)
            .semantics {
                contentDescription = "播放进度"
                progressBarRangeInfo = ProgressBarRangeInfo(semanticsFraction, 0f..1f)
                if (enabled) setProgress { fraction ->
                    requestSeek(fraction, true)
                    true
                }
            }
            .then(if (enabled) {
                Modifier.pointerInput(track.key, duration) {
                    detectTapGestures { offset ->
                        latestRequestSeek(offset.x / size.width.coerceAtLeast(1), true)
                    }
                }.pointerInput(track.key, duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> drag = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        onDragCancel = { drag = null },
                        onDragEnd = {
                            drag?.let { latestRequestSeek(it, false) }
                            drag = null
                        },
                        onHorizontalDrag = { change, _ ->
                            drag = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            change.consume()
                        }
                    )
                }
            } else Modifier), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().height(trackHeight.dp)) {
                val fraction = currentFraction().coerceIn(0f, 1f)
                val radius = CornerRadius(size.height / 2f)
                drawRoundRect(Color.White.copy(alpha = 0.20f), cornerRadius = radius)
                if (fraction > 0f) drawRoundRect(Color.White,
                    size = Size(size.width * fraction, size.height), cornerRadius = radius)
            }
        }
    }
    val clockColor = Color.White.copy(alpha = if (notificationStyle) .52f else .60f)
    val longTrack = duration >= 3_600_000
    val leftWidth = if (longTrack) 46.dp else if (notificationStyle) 34.dp else 32.dp
    val rightWidth = if (longTrack) (if (notificationStyle) 52.dp else 50.dp) else if (notificationStyle) 38.dp else 36.dp
    val size = if (notificationStyle) 11.5.sp else 11.sp
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (notificationStyle) 8.dp else 6.dp)) {
        Text(formatTime(elapsedSec * 1000L), Modifier.width(leftWidth), color = clockColor, fontSize = size,
            textAlign = androidx.compose.ui.text.style.TextAlign.Start, maxLines = 1)
        bar(Modifier.weight(1f))
        Text("-" + formatTime(remainingSec * 1000L), Modifier.width(rightWidth), color = clockColor, fontSize = size,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1)
    }
}

private const val islandSeekSlideMs = 240

private data class IslandTimelineSeek(
    val fraction: Float, val positionMs: Long, val requestedAt: Long, val animated: Boolean
)

private class IslandTimelineClock(
    var anchorPosMs: Long,
    var anchorTimeMs: Long,
    var wasPlaying: Boolean,
    var lastSpeed: Float,
    var lastTrackPosMs: Long,
    var lastTrackSampledAt: Long,
    var rateScale: Float = 1f
) {
    fun displayedPosAt(nowMs: Long, duration: Long): Long {
        val elapsed = if (wasPlaying && anchorTimeMs > 0L && nowMs > anchorTimeMs) {
            ((nowMs - anchorTimeMs) * lastSpeed * rateScale).toLong()
        } else 0L
        return (anchorPosMs + elapsed).coerceIn(0L, duration)
    }
}

/**
 * Original Liquid Island 3-layer sine-cubic wave effect (ported 1:1 from g0.a.t / j5.bg / j5.vg / g0.a.y).
 */
@Composable
private fun IslandLayeredWave(
    accent: Color,
    isPlaying: Boolean,
    alpha: Float,
    fps: Int,
    modifier: Modifier = Modifier
) {
    val phase = remember { mutableFloatStateOf(0f) }
    val wavePath = remember { Path() }
    val stateProgress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "islandLayeredWaveState"
    )
    val latestStateProgress by rememberUpdatedState(stateProgress)
    val visible = alpha > 0.01f
    LaunchedEffect(isPlaying, visible, fps) {
        if (!visible) return@LaunchedEffect
        val minStepNanos = maxOf(22_000_000L, if (fps in 1..59) 1_000_000_000L / fps else 0L)
        var lastNanos = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val deltaNanos = now - lastNanos
            if (deltaNanos >= minStepNanos) {
                val p = latestStateProgress
                if (!isPlaying && p <= 0.02f) break
                val dtMs = (deltaNanos / 1_000_000f).coerceAtMost(50f)
                val speed = 0.15f + p * 0.85f
                phase.floatValue += (dtMs / 1000f) * speed
                lastNanos = now
            }
        }
    }
    val brush = remember(accent) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.4f to accent.copy(alpha = 0.25f),
            1f to accent.copy(alpha = 0.70f)
        )
    }
    Canvas(modifier.graphicsLayer { this.alpha = (alpha * 0.45f).coerceIn(0f, 1f) }) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val scale = 0.15f + stateProgress * 0.85f
        val t = phase.floatValue
        drawLayeredWaveBand(wavePath, brush, w, h, t, scale, 0f, 0.25f, 0.8f, 0.70f)
        drawLayeredWaveBand(wavePath, brush, w, h, t, scale, (PI / 2.0).toFloat(), 0.35f, 1.0f, 0.78f)
        drawLayeredWaveBand(wavePath, brush, w, h, t, scale, PI.toFloat(), 0.15f, 0.6f, 0.62f)
    }
}

private fun DrawScope.drawLayeredWaveBand(
    path: Path,
    brush: Brush,
    width: Float,
    height: Float,
    phase: Float,
    stateScale: Float,
    phaseOffset: Float,
    speed: Float,
    ampRatio: Float,
    baseYRatio: Float
) {
    path.reset()
    val amp = 0.12f * height * ampRatio * stateScale
    val baseY = height * baseYRatio
    val twoPi = (2.0 * PI).toFloat()
    val theta0 = phase * speed * twoPi + phaseOffset
    path.moveTo(0f, height)
    path.lineTo(0f, sin(theta0) * amp + baseY)
    val segments = 12
    val step = width / segments
    for (i in 1..segments) {
        val x0 = (i - 1) * step
        val x1 = i * step
        val y0 = sin((x0 / width) * twoPi + theta0) * amp + baseY
        val y1 = sin((x1 / width) * twoPi + theta0) * amp + baseY
        val midX = x0 + step / 2f
        path.cubicTo(midX, y0, midX, y1, x1, y1)
    }
    path.lineTo(width, height)
    path.close()
    drawPath(path, brush)
}
