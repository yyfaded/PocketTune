package com.pocket.tune.ui.player

import android.os.SystemClock
import android.content.res.Configuration
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.media3.common.VideoSize
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.player.styles.AppleMusicPlayerPage
import com.pocket.tune.ui.player.styles.HalcyonPlayerPage
import com.pocket.tune.ui.player.styles.ImmersiveLyricsPage
import com.pocket.tune.ui.player.styles.PlayerStyleAppleMusic
import com.pocket.tune.ui.player.styles.PlayerStyleHalcyon
import com.pocket.tune.ui.player.styles.PlayerStyleImmersiveLyrics

/** Non-null only inside a style card; its background owns the first-frame signal. */
internal val LocalStylePreviewBackgroundReady = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Offscreen cards retain renderers but need no continuous animation work. */
internal val LocalStylePreviewActive = androidx.compose.runtime.compositionLocalOf { true }

// One interpolated transport position per picker. Consumers read it in drawing or layer updates.
internal class StylePreviewPlayback(
    val position: LongState,
    val sample: State<Long>,
    private val playingState: State<Boolean>,
    val scrubMs: State<Long?>? = null
) {
    val playing: Boolean get() = playingState.value
}

internal val LocalStylePreviewPlayback = staticCompositionLocalOf<StylePreviewPlayback?> { null }

@Composable
internal fun rememberInterpolatedPlaybackPosition(
    key: Any?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    active: Boolean = true
): LongState {
    val position = remember(key) { mutableLongStateOf(positionMs) }
    val clock = remember(key) { LetterPlaybackClock(positionMs, SystemClock.elapsedRealtime()) }
    val latestDuration by rememberUpdatedState(durationMs)
    SideEffect {
        clock.update(positionMs, isPlaying, SystemClock.elapsedRealtime())
        val limit = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        position.longValue = clock.positionAt(SystemClock.elapsedRealtime()).toLong().coerceIn(0L, limit)
    }
    LaunchedEffect(clock, isPlaying, active) {
        if (!isPlaying || !active) return@LaunchedEffect
        while (true) {
            delay(33L)
            val limit = latestDuration.takeIf { it > 0L } ?: Long.MAX_VALUE
            position.longValue = clock.positionAt(SystemClock.elapsedRealtime()).toLong().coerceIn(0L, limit)
        }
    }
    return position
}

/** Render the real page at thumbnail pixel density while preserving its screen-sized layout. */
@Composable
internal fun PlayerStyleLivePreview(
    style: Int,
    state: PlayerState,
    playback: StylePreviewPlayback,
    vm: PlayerViewModel,
    videoSize: VideoSize?,
    appearance: AppAppearanceSettings,
    defaultCoverVariant: Int,
    playlistName: String?,
    queueTitle: String?,
    lyrics: List<LyricLine>,
    onAttachVideo: (Any, TextureView?) -> Unit,
    enabled: Boolean = true,
    isSelected: Boolean = true
) {
    val configuration = LocalConfiguration.current
    val shortSide = minOf(configuration.screenWidthDp, configuration.screenHeightDp).coerceAtLeast(1)
    val longSide = maxOf(configuration.screenWidthDp, configuration.screenHeightDp).coerceAtLeast(shortSide)
    val landscape = isLandscapePlayerStyle(style)
    val virtualWidth = if (landscape) longSide else shortSide
    val virtualHeight = if (landscape) shortSide else longSide
    val previewConfiguration = remember(configuration, landscape, virtualWidth, virtualHeight) {
        Configuration(configuration).apply {
            orientation = if (landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
            screenWidthDp = virtualWidth
            screenHeightDp = virtualHeight
        }
    }
    val videoOwner = remember { Any() }
    val active = LocalStylePreviewActive.current
    var videoView by remember { mutableStateOf<TextureView?>(null) }
    val attachVideo: (TextureView?) -> Unit = remember { { videoView = it } }
    if (style == PlayerStyleVideo || style == PlayerStyleMusicVideo) {
        val output = videoView.takeIf { active }
        DisposableEffect(videoOwner, output) {
            onAttachVideo(videoOwner, output)
            onDispose { onAttachVideo(videoOwner, null) }
        }
    }
    val noop = remember { {} }
    val noopLong: (Long) -> Unit = remember { { _ -> } }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
            .aspectRatio(virtualWidth.toFloat() / virtualHeight)
            .clip(RoundedCornerShape(14.dp))
    ) {
            // Reserve the final size; the picker staggers mounting and first-frame reveal.
            if (!enabled) return@BoxWithConstraints
            val cardPos = remember { mutableLongStateOf(playback.position.longValue) }
            val cardSample = remember { mutableLongStateOf(playback.sample.value) }
            val cardPlaying = rememberUpdatedState(active && playback.playing)
            val cardPlayback = remember { StylePreviewPlayback(cardPos, cardSample, cardPlaying) }
            val latestDurationMs by rememberUpdatedState(state.durationMs)
            var lastCardSongId by remember { mutableStateOf(state.songId) }

            // Song switch resets inactive cards to the new track's position; seeking on the same
            // track never touches inactive cards.
            LaunchedEffect(state.songId) {
                if (state.songId != lastCardSongId) {
                    lastCardSongId = state.songId
                    cardPos.longValue = playback.position.longValue
                    cardSample.longValue = playback.sample.value
                }
            }

            LaunchedEffect(active, playback, state.songId) {
                if (!active) return@LaunchedEffect
                if (state.songId != lastCardSongId) {
                    lastCardSongId = state.songId
                    cardPos.longValue = playback.position.longValue
                    cardSample.longValue = playback.sample.value
                }

                fun liveSampleTargetMs(): Long {
                    playback.scrubMs?.value?.let { return it }
                    return if (playback.playing) playback.position.longValue else playback.sample.value
                }

                val sampleCatchupAnim = Animatable(0f)
                var catchupGoalMs = liveSampleTargetMs()

                suspend fun runSampleCatchup(fromMs: Long, initialGoalMs: Long) {
                    catchupGoalMs = initialGoalMs
                    val delta = abs(initialGoalMs - fromMs)
                    val dur = latestDurationMs
                    val fraction = if (dur > 0L) (delta.toFloat() / dur).coerceIn(0f, 1f) else 0.5f
                    val animDurationMs = (360f + 480f * sqrt(fraction))
                        .roundToInt().coerceIn(360, 840)
                    sampleCatchupAnim.snapTo(0f)
                    sampleCatchupAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(animDurationMs, easing = FastOutSlowInEasing)
                    ) {
                        val liveGoal = liveSampleTargetMs()
                        cardSample.longValue = (fromMs + (liveGoal - fromMs) * value)
                            .roundToLong().coerceAtLeast(0L)
                    }
                    cardSample.longValue = liveSampleTargetMs()
                }

                coroutineScope {
                    var activeCatchupJob: Job? = null

                    // 1. Interpolated clock for lyrics & karaoke: jump directly to live playback so
                    //    scrolling lyric views know the exact target line and glide smoothly to it.
                    launch {
                        cardPos.longValue = playback.position.longValue
                        snapshotFlow { playback.position.longValue }.collect {
                            cardPos.longValue = it
                        }
                    }

                    // 2. Progress bar & time display: smoothly glide from frozen position to live
                    //    playback on card activation or seek jumps, and track live drag on active card only.
                    launch {
                        val initialTarget = liveSampleTargetMs()
                        val initialDelta = abs(initialTarget - cardSample.longValue)
                        val initialMinGap = if (latestDurationMs > 0L) {
                            minOf(400L, (latestDurationMs * 0.006f).toLong().coerceAtLeast(150L))
                        } else 400L
                        if (initialDelta >= initialMinGap) {
                            catchupGoalMs = initialTarget
                            activeCatchupJob = launch(start = CoroutineStart.UNDISPATCHED) {
                                runSampleCatchup(cardSample.longValue, initialTarget)
                            }
                        } else {
                            cardSample.longValue = initialTarget
                        }

                        var lastObservedTarget = initialTarget
                        var wasScrubbing = playback.scrubMs?.value != null
                        snapshotFlow {
                            val scrub = playback.scrubMs?.value
                            (scrub != null) to (scrub ?: playback.sample.value)
                        }.collect { (isScrubbing, reported) ->
                            val jumpFromCurrent = abs(reported - cardSample.longValue)
                            val jumpFromLast = abs(reported - lastObservedTarget)
                            val scrubJustStarted = isScrubbing && !wasScrubbing
                            lastObservedTarget = reported
                            wasScrubbing = isScrubbing

                            if (activeCatchupJob?.isActive == true) {
                                if (isScrubbing) {
                                    // Keep gliding smoothly into the moving finger without restarting.
                                    catchupGoalMs = reported
                                } else if (abs(reported - catchupGoalMs) > 1_200L) {
                                    catchupGoalMs = reported
                                    activeCatchupJob?.cancel()
                                    activeCatchupJob = launch(start = CoroutineStart.UNDISPATCHED) {
                                        runSampleCatchup(cardSample.longValue, reported)
                                    }
                                }
                                return@collect
                            }

                            val shouldAnimateJump = if (isScrubbing) {
                                scrubJustStarted && jumpFromCurrent > 1_200L
                            } else {
                                jumpFromLast > 1_200L && jumpFromCurrent > 400L
                            }
                            if (shouldAnimateJump) {
                                catchupGoalMs = reported
                                activeCatchupJob?.cancel()
                                activeCatchupJob = launch(start = CoroutineStart.UNDISPATCHED) {
                                    runSampleCatchup(cardSample.longValue, reported)
                                }
                            } else if (isScrubbing || !playback.playing || reported >= cardSample.longValue || (cardSample.longValue - reported) > 800L) {
                                cardSample.longValue = reported
                            }
                        }
                    }
                }
            }
            val showPlaying = isSelected && state.isPlaying
            val normalizedState = state.copy(
                isPlaying = showPlaying,
                isActuallyPlaying = showPlaying,
                positionMs = 0L
            )
            val renderState = remember(normalizedState) { normalizedState }
            val parentReady = LocalStylePreviewBackgroundReady.current
            var bgReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(650L)
                bgReady = true
            }
            val onBgReady: () -> Unit = remember(parentReady) {
                {
                    bgReady = true
                    parentReady?.invoke()
                }
            }
            val contentKey = remember(
                bgReady, state.songId, state.artworkPath, state.title, state.artist,
                state.mode, showPlaying, appearance, defaultCoverVariant,
                playlistName, queueTitle, lyrics
            ) { Any() }
            var settledKey by remember { mutableStateOf<Any?>(null) }
            var prevSongPair by remember { mutableStateOf(state.songId to state.artworkPath) }
            LaunchedEffect(contentKey) {
                if (!bgReady) return@LaunchedEffect
                val currentSongPair = state.songId to state.artworkPath
                val songChanged = currentSongPair != prevSongPair
                prevSongPair = currentSongPair
                val waitMs = when {
                    settledKey == null -> 340L
                    songChanged -> 760L
                    else -> 120L
                }
                delay(waitMs)
                withFrameNanos { }
                settledKey = contentKey
            }
            val isSettled = settledKey === contentKey
            val snapshotLayer = rememberGraphicsLayer()
            var cachedKey by remember { mutableStateOf<Any?>(null) }
            var cachedSize by remember { mutableStateOf(IntSize.Zero) }
            val scale = (maxWidth.value / virtualWidth).coerceIn(0.01f, 1f)
            val parentDensity = LocalDensity.current
            val previewDensity = remember(parentDensity, scale) {
                Density(parentDensity.density * scale, parentDensity.fontScale)
            }
            CompositionLocalProvider(
                LocalConfiguration provides previewConfiguration,
                LocalStylePreviewPlayback provides cardPlayback,
                LocalStylePreviewBackgroundReady provides onBgReady,
                LocalStylePreviewLyrics provides lyrics,
                LocalDensity provides previewDensity,
                LocalStylePreviewScale provides scale
            ) {
                val backdrop = rememberLayerBackdrop()
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val intSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                            if (active || !isSettled || intSize.width <= 0 || intSize.height <= 0) {
                                cachedKey = null
                                drawContent()
                            } else {
                                if (cachedKey !== contentKey || cachedSize != intSize) {
                                    snapshotLayer.record(intSize) {
                                        this@drawWithContent.drawContent()
                                    }
                                    cachedKey = contentKey
                                    cachedSize = intSize
                                }
                                drawLayer(snapshotLayer)
                            }
                        }
                ) {
                    when (style) {
                        PlayerStyleClassic -> PlayerScreen(
                            appearance = appearance, onClose = noop, onOpenEdit = noopLong,
                            defaultCoverVariant = defaultCoverVariant, previewOnly = true, previewState = renderState
                        )
                        PlayerStyleVideo -> VideoPlayerScreen(
                            backgroundBackdrop = backdrop, state = renderState, videoSize = videoSize,
                            appearance = appearance, defaultCoverVariant = defaultCoverVariant,
                            onClose = noop, onToggle = noop, onNext = noop, onPrevious = noop,
                            onSeek = noopLong, onScrubStart = noop, onScrubEnd = noop,
                            onCycleMode = noop, onPlaySong = noopLong, onSwitchToSong = noopLong,
                            onAttachVideo = attachVideo,
                            playlistName = playlistName, queueTitle = queueTitle, previewOnly = true
                        )
                        PlayerStyleHalcyon -> HalcyonPlayerPage(
                            state = renderState, appearance = appearance, defaultCoverVariant = defaultCoverVariant,
                            backgroundProgress = 1f, contentAlpha = 1f, transitionProgress = 1f,
                            playlistName = playlistName, queueTitle = queueTitle, onClose = noop,
                            onToggle = noop, onNext = noop, onPrevious = noop, onSeek = noopLong,
                            onScrubStart = noop, onScrubEnd = noop, onCycleMode = noop,
                            onPlaySong = noopLong, backgroundBackdrop = backdrop
                        )
                        PlayerStyleAppleMusic -> AppleMusicPlayerPage(
                            state = renderState, appearance = appearance, defaultCoverVariant = defaultCoverVariant,
                            backgroundProgress = 1f, contentAlpha = 1f, transitionProgress = 1f,
                            playlistName = playlistName, queueTitle = queueTitle, onClose = noop,
                            onToggle = noop, onNext = noop, onPrevious = noop, onSeek = noopLong,
                            onScrubStart = noop, onScrubEnd = noop, onCycleMode = noop,
                            onPlaySong = noopLong, backgroundBackdrop = backdrop
                        )
                        PlayerStyleImmersiveLyrics -> ImmersiveLyricsPage(
                            state = renderState, appearance = appearance, defaultCoverVariant = defaultCoverVariant,
                            backgroundProgress = 1f, contentAlpha = 1f, transitionProgress = 1f,
                            playlistName = playlistName, queueTitle = queueTitle, onClose = noop,
                            onToggle = noop, onNext = noop, onPrevious = noop, onSeek = noopLong,
                            onScrubStart = noop, onScrubEnd = noop, onCycleMode = noop,
                            onPlaySong = noopLong, backgroundBackdrop = backdrop
                        )
                        else -> LandscapePlayerHost(
                            style = style, state = renderState, appearance = appearance, vm = vm,
                            videoSize = videoSize, onClose = noop, onOpenStylePage = noop,
                            contentAlpha = 1f, backgroundProgress = 1f,
                            defaultCoverVariant = defaultCoverVariant, backgroundBackdrop = backdrop,
                            onAttachVideo = attachVideo, previewOnly = true
                        )
                    }
                }
            }
    }
}
