package com.pocket.tune.ui.profile

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.R
import com.pocket.tune.island.IslandAction
import com.pocket.tune.island.IslandBorderStyle
import com.pocket.tune.island.IslandDevicePower
import com.pocket.tune.island.IslandGeometry
import com.pocket.tune.island.IslandGesture
import com.pocket.tune.island.IslandNumber
import com.pocket.tune.island.IslandPlayerStyle
import com.pocket.tune.island.IslandPowerPolicy
import com.pocket.tune.island.IslandToggle
import com.pocket.tune.island.IslandTrack
import com.pocket.tune.island.MusicIslandCameraDetector
import com.pocket.tune.island.MusicIslandCard
import com.pocket.tune.island.MusicIslandPlatform
import com.pocket.tune.island.MusicIslandSettings
import com.pocket.tune.island.musicIslandLandscapeLayout
import com.pocket.tune.island.rememberAnimatedIslandGeometry
import com.pocket.tune.island.rememberIslandMotion
import com.pocket.tune.island.toggleIslandTrackFavorite
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.home.LocalProfileBackdropCoordinator
import com.pocket.tune.ui.home.RegisterProfileBackdropAnimation
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private const val previewDuration = 214_000L
private const val previewDotsTimeoutMs = 2_000L
internal val musicIslandSettingsHorizontalInset = 16.dp

internal val LocalIslandPreviewAddToPlaylist = compositionLocalOf<((IslandTrack) -> Unit)?> { null }

internal class MusicIslandPreviewState(initiallyExpanded: Boolean = false) {
    var expanded by mutableStateOf(initiallyExpanded)
        private set
    var expansionVersion by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
    var favorite by mutableStateOf(false)
    var sampleIndex by mutableIntStateOf(0)
    var position by mutableLongStateOf(52_000L)
    var sampledAt by mutableLongStateOf(SystemClock.elapsedRealtime())

    fun toggleExpanded() {
        expanded = !expanded
        expansionVersion++
    }
}

@Composable
internal fun MusicIslandStylePreviews(settings: MusicIslandSettings, device: IslandDevicePower) {
    var fraction by remember { mutableFloatStateOf(0f) }
    var draggingHorizontally by remember { mutableStateOf(false) }
    var dotsHideAt by rememberSaveable {
        mutableLongStateOf(SystemClock.elapsedRealtime() + previewDotsTimeoutMs)
    }
    var dotsVisible by remember { mutableStateOf(dotsHideAt > SystemClock.elapsedRealtime()) }
    val sliding by remember { derivedStateOf { draggingHorizontally || fraction != 0f } }
    LaunchedEffect(sliding) {
        if (sliding) {
            dotsVisible = true
            dotsHideAt = 0L
        } else {
            val now = SystemClock.elapsedRealtime()
            if (dotsHideAt == 0L) dotsHideAt = now + previewDotsTimeoutMs
            delay((dotsHideAt - now).coerceIn(0L, previewDotsTimeoutMs))
            dotsVisible = false
        }
    }
    val dotsAlpha = animateFloatAsState(
        if (dotsVisible) 1f else 0f, animationSpec = tween(200), label = "islandPreviewDotsAlpha"
    )
    RegisterProfileBackdropAnimation(active = sliding || dotsVisible)

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val inset = with(density) { musicIslandSettingsHorizontalInset.roundToPx() }
        val edgeWidth = with(density) { inset.toDp() }
        val stride = with(density) { maxWidth.roundToPx() } + 2 * inset
        val flingThreshold = with(density) { 500.dp.toPx() }
        // Leave room for GroupCard's shadows in the offscreen edge-blur layer.
        val shadowTop = with(density) { 12.dp.roundToPx() }
        val shadowSpace = shadowTop + with(density) { 32.dp.roundToPx() }
        val previewState = remember { MusicIslandPreviewState() }
        var page by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(settings.playerStyle) {
            page = 0
            fraction = 0f
        }
        val alternateStyle = if (settings.playerStyle == IslandPlayerStyle.STANDARD) {
            IslandPlayerStyle.NOTIFICATION_CENTER
        } else IslandPlayerStyle.STANDARD
        val styles = listOf(settings.playerStyle, alternateStyle)
        val activeIndex = page and 1
        val dragState = rememberDraggableState { delta ->
            fraction = (fraction - delta / stride.coerceAtLeast(1)).coerceIn(-1f, 1f)
        }
        fun switchPage(direction: Int): Boolean {
            if (fraction != 0f) return false
            page += direction
            return true
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .semantics {
                    stateDescription = styles[activeIndex].title
                    customActions = listOf(
                        CustomAccessibilityAction("预览左侧样式") { switchPage(-1) },
                        CustomAccessibilityAction("预览右侧样式") { switchPage(1) }
                    )
                }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { draggingHorizontally = true },
                    onDragStopped = { velocity ->
                        draggingHorizontally = false
                        if (fraction != 0f) {
                            val direction = if (fraction > 0f) 1 else -1
                            val advance = abs(fraction) >= .28f || direction * velocity < -flingThreshold
                            val target = if (advance) direction else 0
                            dragState.drag {
                                animate(
                                    initialValue = fraction,
                                    targetValue = target.toFloat(),
                                    animationSpec = tween(210)
                                ) { value, _ -> fraction = value }
                                page += target
                                fraction = 0f
                            }
                        }
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Layout(
                modifier = Modifier.fillMaxWidth()
                    // The list still measures this item within its 16dp gutters. Only the
                    // drawing viewport extends across them to the physical screen edges.
                    .layout { measurable, constraints ->
                        val track = measurable.measure(
                            constraints.offset(horizontal = 2 * inset, vertical = shadowSpace)
                        )
                        layout(constraints.maxWidth, track.height - shadowSpace) {
                            track.place(-inset, -shadowTop)
                        }
                    }
                    .drawWithContent {
                        clipRect(top = -size.height, bottom = size.height * 2f) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .islandPreviewEdgeFade(edgeWidth) { fraction != 0f },
                content = {
                    styles.forEachIndexed { index, style ->
                        val active = index == activeIndex
                        key(style) {
                            Box(if (active) Modifier else Modifier.clearAndSetSemantics {}) {
                                GroupCard {
                                    MusicIslandPreview(settings.copy(playerStyle = style), device,
                                        sharedState = previewState, interactive = active)
                                }
                            }
                        }
                    }
                }
            ) { measurables, constraints ->
                val pageConstraints = constraints
                    .offset(horizontal = -2 * inset, vertical = -shadowSpace)
                    .copy(minHeight = 0)
                val pages = measurables.map { it.measure(pageConstraints) }
                val centeredIndex = page and 1
                val active = pages[centeredIndex]
                val alternate = pages[1 - centeredIndex]
                val height = if (active.height == alternate.height) active.height
                    else (active.height + (alternate.height - active.height) * abs(fraction)).roundToInt()
                layout(constraints.maxWidth, constraints.constrainHeight(height + shadowSpace)) {
                    val offset = (fraction * constraints.maxWidth).roundToInt()
                    active.place(inset - offset, shadowTop)
                    if (offset != 0) {
                        val direction = if (offset > 0) 1 else -1
                        alternate.place(inset + constraints.maxWidth * direction - offset, shadowTop)
                    }
                }
            }

            val activeDot = if (MaterialTheme.colorScheme.surface.luminance() < .5f) Color.White else Color.Black
            val inactiveDot = activeDot.copy(alpha = .28f)
            Canvas(Modifier.padding(top = 8.dp).size(width = 34.dp, height = 7.dp)
                .graphicsLayer { alpha = dotsAlpha.value }) {
                val current = Math.floorMod(page + 1, 3)
                val direction = if (fraction < 0f) -1 else 1
                val target = Math.floorMod(current + direction, 3)
                val progress = abs(fraction)
                repeat(3) { index ->
                    val selected = when (index) {
                        current -> 1f - progress
                        target -> progress
                        else -> 0f
                    }
                    drawCircle(
                        color = lerp(inactiveDot, activeDot, selected),
                        radius = (2.5f + .5f * selected).dp.toPx(),
                        center = Offset(center.x + (index - 1) * 10.dp.toPx(), center.y)
                    )
                }
            }
        }
    }
}

private fun Modifier.islandPreviewEdgeFade(edgeWidth: Dp, moving: () -> Boolean): Modifier =
    if (Build.VERSION.SDK_INT >= 33) {
        edgeBlur(
            horizontal = true,
            extent = edgeWidth,
            leftInset = 0.dp,
            edgeFeather = edgeWidth,
            leftStrength = { if (moving()) 1f else 0f },
            rightStrength = { if (moving()) 1f else 0f }
        )
    } else {
        graphicsLayer {
            compositingStrategy = if (moving()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }.drawWithContent {
            drawContent()
            val inset = edgeWidth.toPx()
            if (!moving() || inset <= 0f || size.width <= 2f * inset) return@drawWithContent
            val fraction = inset / size.width
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    fraction to Color.Black,
                    (1f - fraction) to Color.Black,
                    1f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }

@Composable
private fun rememberPreviewCover(): Bitmap? {
    val resources = LocalContext.current.resources
    return remember(resources) { BitmapFactory.decodeResource(resources, R.drawable.ic_app_pockettune) }
}

@Composable
internal fun MusicIslandPreview(
    settings: MusicIslandSettings,
    device: IslandDevicePower,
    modifier: Modifier = Modifier,
    highlightCutout: Boolean = false,
    initiallyExpanded: Boolean = false,
    demoSquash: Boolean = false,
    sharedState: MusicIslandPreviewState? = null,
    interactive: Boolean = true
) {
    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp
    val scope = rememberCoroutineScope()
    val openAddToPlaylist = LocalIslandPreviewAddToPlaylist.current
    val playerState by (app?.musicPlayer?.state?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(PlayerState()) })
    val liveSampledAt = remember(
        playerState.songId,
        playerState.isPlaying,
        playerState.isActuallyPlaying,
        playerState.positionMs
    ) { SystemClock.elapsedRealtime() }
    val liveTrack = remember(playerState, context.packageName, liveSampledAt) {
        IslandTrack.local(playerState, context.packageName, liveSampledAt)
    }
    val routeName = remember(liveTrack?.key, settings[IslandToggle.SHOW_ROUTE]) {
        if (liveTrack != null && settings[IslandToggle.SHOW_ROUTE]) {
            MusicIslandPlatform.connectedAudioName(context)
        } else null
    }
    val previewState = sharedState ?: remember(initiallyExpanded) { MusicIslandPreviewState(initiallyExpanded) }
    val expanded = previewState.expanded
    val expansionVersion = previewState.expansionVersion
    var settledVersion by remember(previewState) { mutableIntStateOf(expansionVersion) }
    val animating = settledVersion != expansionVersion
    val sampleIndex = previewState.sampleIndex
    val policy = IslandPowerPolicy.resolve(settings, device)
    val cover = rememberPreviewCover()
    val sample = IslandTrack(
        key = "preview/$sampleIndex", packageName = "",
        title = if (sampleIndex == 0) "随听概念版" else "城市漫游",
        artist = "PocketTune", playing = previewState.playing, positionMs = previewState.position,
        durationMs = previewDuration, sampledAt = previewState.sampledAt, speed = 1f, bitmap = cover
    )
    val activeTrack = liveTrack ?: sample
    val configuration = LocalConfiguration.current
    val view = LocalView.current
    val density = LocalDensity.current
    val referenceWidth = configuration.screenWidthDp.toFloat().coerceAtLeast(1f)
    val referenceHeight = configuration.screenHeightDp.toFloat().coerceAtLeast(1f)
    val physicalLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val cutout = MusicIslandPlatform.frontCutout(view)
    val detectedCamera = remember(view, configuration.orientation) {
        MusicIslandCameraDetector.detect(context, view, view.rootWindowInsets)
    }
    LaunchedEffect(detectedCamera, interactive) {
        if (interactive && detectedCamera != null && app != null && detectedCamera != settings.frontCamera) {
            app.musicIslandStore.applyDetectedCamera(detectedCamera)
        }
    }
    val camera = detectedCamera ?: settings.frontCamera
    val targetGeometry = IslandGeometry.resolve(
        settings, referenceWidth, referenceHeight,
        landscape = musicIslandLandscapeLayout(settings, physicalLandscape),
        cutoutCenter = camera?.centerX ?: cutout?.exactCenterX()?.div(density.density),
        cutoutBottom = camera?.cutoutBottom ?: ((cutout?.bottom ?: 0) / density.density),
        cutoutWidth = camera?.width ?: ((cutout?.width() ?: 0) / density.density),
        cutoutTop = camera?.top ?: ((cutout?.top ?: 0) / density.density)
    )
    val animatedGeo by rememberAnimatedIslandGeometry(targetGeometry, settings)
    val geometry = animatedGeo.geometry
    val motion = rememberIslandMotion(settings, expanded, animating, geometry, demoSquash, fps = policy.fps) {
        settledVersion = expansionVersion
    }
    val borderSweepActive = settings[IslandToggle.ACCENT_BORDER] && !policy.oled &&
        settings.borderStyle == IslandBorderStyle.SWEEP
    val backdropCoordinator = LocalProfileBackdropCoordinator.current
    RegisterProfileBackdropAnimation(
        active = interactive && (activeTrack.playing || animating || animatedGeo.isAnimating || borderSweepActive)
    )
    LaunchedEffect(
        interactive,
        previewState.expanded,
        previewState.playing,
        previewState.sampleIndex,
        previewState.favorite,
        backdropCoordinator
    ) {
        if (interactive) backdropCoordinator?.bump(1400L)
        Unit
    }
    val stage = geometry.animationWindow.pixelAligned(density.density)
    val closeFromBlank = if (interactive && expanded) {
        Modifier.pointerInput(previewState) { detectTapGestures { previewState.toggleExpanded() } }
    } else Modifier
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Layout(
            modifier = Modifier.fillMaxWidth().clipToBounds().then(closeFromBlank),
            content = {
                Box(Modifier.fillMaxSize()) {
                    MusicIslandCard(
                        activeTrack, settings, policy, geometry, stage, expanded, animating, routeName,
                        onGesture = { if (it == IslandGesture.TAP) previewState.toggleExpanded() },
                        onAction = { action ->
                            if (liveTrack != null && app != null) {
                                when (action) {
                                    IslandAction.PLAY_PAUSE -> app.musicPlayer.togglePlayPause()
                                    IslandAction.NEXT -> app.musicPlayer.next()
                                    IslandAction.PREVIOUS -> app.musicPlayer.previousTrack()
                                    IslandAction.FAVORITE -> toggleIslandTrackFavorite(context, app, scope, liveTrack)
                                    IslandAction.OPEN_PLAYER -> if (expanded) previewState.toggleExpanded()
                                    else -> Unit
                                }
                            } else {
                                when (action) {
                                    IslandAction.PLAY_PAUSE -> {
                                        previewState.sampledAt = SystemClock.elapsedRealtime()
                                        previewState.position = sample.position(previewState.sampledAt)
                                        previewState.playing = !previewState.playing
                                    }
                                    IslandAction.NEXT, IslandAction.PREVIOUS -> {
                                        previewState.sampleIndex = 1 - previewState.sampleIndex
                                        previewState.position = 0L
                                        previewState.sampledAt = SystemClock.elapsedRealtime()
                                        previewState.favorite = false
                                    }
                                    IslandAction.FAVORITE -> previewState.favorite = !previewState.favorite
                                    IslandAction.OPEN_PLAYER -> if (expanded) previewState.toggleExpanded()
                                    else -> Unit
                                }
                            }
                        },
                        onSeek = { target ->
                            if (liveTrack != null && app != null) {
                                app.musicPlayer.seekTo(target)
                            } else {
                                previewState.position = target
                                previewState.sampledAt = SystemClock.elapsedRealtime()
                            }
                        },
                        motion = motion,
                        preview = true,
                        favoritePreview = if (liveTrack != null) null else previewState.favorite,
                        interactive = interactive,
                        onAddToPlaylist = {
                            if (liveTrack != null) {
                                openAddToPlaylist?.invoke(liveTrack)
                            } else {
                                Toast.makeText(context, "当前没有正在播放的歌曲", Toast.LENGTH_SHORT).show()
                            }
                        },
                        compactCornerOverride = animatedGeo.compactCorner,
                        expandedCornerOverride = animatedGeo.expandedCorner
                    )
                    if (highlightCutout) geometry.cutout?.let { camera ->
                        Box(Modifier.absoluteOffset((camera.x - stage.x).dp, (camera.y - stage.y).dp)
                            .size(camera.width.dp, camera.height.dp)
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)))
                    }
                }
            }
        ) { measurables, constraints ->
            val referencePx = referenceWidth.dp.toPx().coerceAtLeast(1f)
            val scale = (constraints.maxWidth / referencePx).coerceAtMost(1f)
            val placeable = measurables.single().measure(Constraints.fixed(
                stage.width.dp.roundToPx().coerceAtLeast(1), stage.height.dp.roundToPx().coerceAtLeast(1)
            ))
            val visible = motion.value.bounds(geometry, stage)
            val bottom = if (highlightCutout) maxOf(visible.bottom, geometry.cutout?.bottom ?: 0f) else visible.bottom
            val height = constraints.constrainHeight(((bottom - stage.y).dp.toPx() * scale + 24.dp.toPx()).roundToInt())
            val left = (constraints.maxWidth - referencePx * scale) / 2f + stage.x.dp.toPx() * scale
            layout(constraints.maxWidth, height) {
                placeable.placeWithLayer(left.roundToInt(), 12.dp.roundToPx()) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                }
            }
        }
    }
}

// IOSLDD c.j paints the sample record sleeve on a 160 px canvas.
private fun originalStyleCover(): Bitmap {
    val bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.shader = android.graphics.LinearGradient(0f, 0f, 160f, 160f, -12045178, -1210724,
        android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, 160f, 160f, paint)
    paint.shader = null
    paint.color = 1157627903
    canvas.drawCircle(126f, 28f, 60f, paint)
    paint.color = -14081729
    canvas.drawCircle(78f, 86f, 48f, paint)
    paint.color = -805687
    canvas.drawCircle(78f, 86f, 17f, paint)
    paint.color = -14081729
    canvas.drawCircle(78f, 86f, 5f, paint)
    return bitmap
}

@Composable
internal fun IslandPlayerStyleImage(style: IslandPlayerStyle, modifier: Modifier = Modifier) {
    val settings = remember(style) {
        MusicIslandSettings(
            playerStyle = style,
            numbers = mapOf(IslandNumber.EXPANDED_WIDTH to 360f, IslandNumber.EXPANDED_HEIGHT to 190f,
                IslandNumber.EXPANDED_RADIUS to 30f, IslandNumber.COMPACT_ART_RADIUS to 0f),
            toggles = mapOf(IslandToggle.BORDER to false, IslandToggle.LENS to false, IslandToggle.BOTTOM_LIGHT to false)
        )
    }
    val geometry = remember(settings) { IslandGeometry.resolve(settings, 372f, 220f, false) }
    val track = remember { IslandTrack("original-style-preview", "", "午夜城市", "灵动电台",
        true, 78_000L, 224_000L, 0L, 0f, bitmap = originalStyleCover()) }
    val density = LocalDensity.current.density
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(density, 1f)) {
        Layout(modifier = modifier.fillMaxWidth().aspectRatio(360f / 190f).clearAndSetSemantics {}, content = {
            MusicIslandCard(track, settings, IslandPowerPolicy.resolve(settings, IslandDevicePower()),
                geometry, geometry.expanded, expanded = true, animate = false, routeName = null,
                onGesture = {}, onAction = {}, onSeek = {}, preview = true, favoritePreview = false, interactive = false)
        }) { measurables, constraints ->
            val width = 360.dp.roundToPx()
            val child = measurables.single().measure(Constraints.fixed(width, 190.dp.roundToPx()))
            val factor = constraints.maxWidth.toFloat() / width
            layout(constraints.maxWidth, constraints.maxHeight) {
                child.placeWithLayer(0, 0) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = factor
                    scaleY = factor
                }
            }
        }
    }
}
