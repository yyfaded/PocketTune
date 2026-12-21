package com.pocket.tune

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.hakim.liquify.liquify
import com.hakim.liquify.isRenderEffectSupported
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.material.LocalGlassMaterial
import com.pocket.tune.ui.profile.LocalUIGlassPresence
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import com.pocket.tune.ui.home.RadioMode
import com.pocket.tune.ui.home.RadioModeIcon
import com.pocket.tune.ui.home.RadioCardPreview
import com.pocket.tune.player.CoverRotationState
import com.pocket.tune.player.coverRailSelection
import com.pocket.tune.player.coverOccurrenceOwnsClock
import com.pocket.tune.player.PlaybackOrderBus
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.player.QueueCover
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.songCoverPlaceholderVariant
import com.pocket.tune.ui.components.defaultCoverCount
import com.pocket.tune.ui.components.defaultCoverTintFor
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/** A single deleted local song, preserving the order of the surviving queue. */
internal fun removedLocalCoverIndex(oldIds: List<Long>, newIds: List<Long>): Int? {
    if (oldIds.size != newIds.size + 1) return null
    val removed = oldIds.indices.firstOrNull { oldIds[it] > 0L && oldIds[it] !in newIds } ?: return null
    return removed.takeIf { index -> oldIds.filterIndexed { i, _ -> i != index } == newIds }
}

private data class CoverRemoval(
    val removedIndex: Int,
    val queueSize: Int,
    val slot: Int,
    val fillFromLeft: Boolean
)

private val GlassCoverSize = 136.dp
private val GlassCoverGap = 14.dp
private val GlassCoverStart = 88.dp

/** Only the two visible records on a normal phone need a bitmap at rest. Keep
 * the original two left buffers and right overscan for drag, removal and fling. */
internal fun radioCoverSlots(base: Int, spanInSteps: Float, moving: Boolean): IntRange {
    val visible = ceil(spanInSteps).toInt().coerceAtLeast(2)
    return if (moving) (base - 2)..(base + visible + 1) else base until (base + visible)
}

// The layout and its origin must be one snapshot. Reordering the playback queue
// (preview → committed radio, remote prefetch, true reorder) never moves the viewport.
internal data class RadioRailLayout(val covers: List<QueueCover>, val origin: Int = 0) {
    fun at(slot: Int): QueueCover? =
        if (covers.isEmpty()) null else covers[Math.floorMod(slot - origin, covers.size)]

    fun indexOf(id: Long?): Int = covers.indexOfFirst { it.songId == id }

    fun reanchor(incoming: List<QueueCover>, slot: Int, songId: Long?): RadioRailLayout {
        val index = incoming.indexOfFirst { it.songId == songId }.coerceAtLeast(0)
        return RadioRailLayout(incoming, slot - index)
    }

    fun selection(songIndex: Int, targetSlot: Int, position: Float): com.pocket.tune.player.CoverRailSelection {
        val local = coverRailSelection(covers.size, targetSlot - origin, position - origin, songIndex)
        return local.copy(slot = local.slot + origin)
    }
}

/** Hit the artwork currently under the finger, not the destination of the active animation. */
internal fun radioCoverTapSlot(position: Float, x: Float, firstCenterX: Float, stepPx: Float): Int =
    (position + (x - firstCenterX) / stepPx).roundToInt()

private data class RadioRailFrame(val layout: RadioRailLayout, val preview: RadioCardPreview?)
private data class RadioRailIntent(val songId: Long, val failureSeq: Long, val playbackRevision: Long, val serial: Int)

/**
 * Port of ShiYin's home cover rail. A 136dp circular cover starts 92dp into the 152dp card,
 * so the card overlays about 60dp of it. Absolute slots wrap through the real queue or five
 * theme-aware default covers when the queue is empty.
 */
@Composable
internal fun RadioCoverCarousel(
    state: PlayerUiState,
    backdrop: Backdrop,
    preview: RadioCardPreview? = null,
    confirmedSongId: Long? = state.songId,
    onSelectSong: (Long) -> Unit,
    /**
     * 2026-11-07 用户（全局播放/暂停状态一致性）：**拖动落位**切歌走这里 —— 暂停状态下
     * 只换歌、不自动起播；null 时退回 [onSelectSong]。点卡仍是主动点播，继续走 [onSelectSong]。
     */
    onSelectSongFromDrag: ((Long) -> Unit)? = null,
    /** Invalidates a delayed cover tap when another playback selection wins first. */
    playbackRevision: () -> Long = { 0L },
    /** 用户 2026-10-31：单曲队列点/滑补位封面 = 这首歌从头重播（MusicPlayer.restartTrack）。 */
    onRestartCurrent: () -> Unit = {},
    onDefaultCoverChanged: (Int) -> Unit = {},
    onCoverBottomChanged: (Float) -> Unit = {},
    onOpenPlayer: (ContainerSourceSpec) -> Unit,
    onTogglePlayPause: () -> Unit = {},
    playlistName: String = "全部音乐",
    modifier: Modifier = Modifier,
    activeSourceId: String? = null,
    transitionProgress: Float = 0f,
    /** 共享旋转钟（旧版 ShiYin 同款）：停在正中的当前封面跟着它转。为 null（预览）时不转。 */
    coverRotation: CoverRotationState? = null,
    isSwitchMode: Boolean = false,
    onToggleSwitchMode: () -> Unit = {},
    onCloseSwitchMode: () -> Unit = {},
    /** 8 宫格面板手势打标（根层总拦截豁免用，见 RadioSwitchOverlay）。 */
    onPanelGesture: (Boolean) -> Unit = {},
    activeRadioMode: RadioMode? = null,
    onSelectRadioMode: (RadioMode) -> Unit = {},
    /**
     * 是否允许弹出 8 宫格场景面板。用户 2026-10-23：这些场景是酷狗账号专属的，
     * 没登录时点切换按钮只应该让下面的歌单晃一晃，不能弹面板、更不能真的播歌。
     */
    switchPanelEnabled: Boolean = true,
    /** 上次退出时有队列，恢复还没完成 —— 透传给卡片，避免空态闪一下。 */
    expectQueueRestore: Boolean = false,
    /**
     * 用户 2026-10-24：冷启动正在装电台（红心/上次模式）时透传给卡片，
     * 队列还没到第一首的这段时间不闪「添加音乐」空态。
     */
    radioLoading: Boolean = false
) {
    // The card samples the moving cover rail as well as the wallpaper. The rail is captured
    // separately so the glass never records itself into its own backdrop.
    val coverBackdrop = rememberLayerBackdrop()
    val cardBackdrop = rememberCombinedBackdrop(backdrop, coverBackdrop)
    val panel = remember { MutableTransitionState(false) }
    panel.targetState = isSwitchMode && switchPanelEnabled
    val panelDrawn = panel.targetState || panel.currentState || !panel.isIdle
    // Only a visible glass picker (including both fades) needs the extra layer. Capture
    // its sibling, never the parent carousel: that would feed the picker back into itself.
    val renderedCard = if (panelDrawn && isRenderEffectSupported() && LocalUIGlassPresence.current > 0f) {
        rememberLayerBackdrop()
    } else null
    val pickerBackdrop = if (renderedCard != null) {
        rememberCombinedBackdrop(cardBackdrop, renderedCard)
    } else backdrop
    val hiddenFromAccessibility = if (panelDrawn) Modifier.clearAndSetSemantics { } else Modifier
    val latestPlayerState = rememberUpdatedState(state)
    val latestConfirmedSongId = rememberUpdatedState(confirmedSongId)
    val coverContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val songSwitchFailure = remember(coverContext) {
        (coverContext as? PocketTuneApp)?.musicPlayer?.songSwitchFailure
    }
    var rail by remember { mutableStateOf(RadioRailFrame(RadioRailLayout(state.queueCovers), preview)) }
    var coverRemoval by remember { mutableStateOf<CoverRemoval?>(null) }
    val coverRemovalProgress = remember { Animatable(0f) }
    val defaultCovers = remember { List(defaultCoverCount) { QueueCover(-1L, "PocketTune", null) } }
    val initialIndex = state.queueCovers.indexOfFirst { it.songId == state.songId }.coerceAtLeast(0)
    val position = remember {
        Animatable(initialIndex.toFloat(), visibilityThreshold = 0.0001f)
    }
    var targetSlot by remember { mutableIntStateOf(initialIndex) }
    // 最近一次"动画完成"的槽位：旋转盘只认它（视觉到位才算落位，照搬 ShiYin 0.9.100）。
    var settledSlot by remember { mutableIntStateOf(initialIndex) }
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(initialIndex.toFloat()) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<RadioRailIntent?>(null) }
    var intentSerial by remember { mutableIntStateOf(0) }
    // 用户 2026-11-02（修「停在原版渐变上，过一秒樱粉自己滑进正中」）：
    // 用户亲手停在一个**不会切歌**的槽位（空库默认封面 / 短队列补位克隆 / 拖回原位）=
    // 持久「别拽」锁：之后无论队列到位、恢复完成还是电台重拉，只要还没在放音乐，
    // 自动同步一律不许移动轨道。旧版 suppressNextAutoSync 只豁免紧接着的第一次同步 ——
    // 冷启动电台队列分多次到达（先装队列、songId 随后到、后台续杯再改队列）时，
    // 第二次同步照样把用户停着的封面抽走（樱粉从第二格自己滑进正中就是它）。
    // 解除时机：用户真正切歌（shouldSwitch）或开始播放（isPlaying=true），解除后
    // 「播完自动换下一首」照常跟随，不受影响。
    var parkedWithoutSwitch by remember { mutableStateOf(false) }
    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying) parkedWithoutSwitch = false
    }
    var animationJob by remember { mutableStateOf<Job?>(null) }
    var carouselPosInRoot by remember { mutableStateOf<Offset?>(null) }
    val scope = rememberCoroutineScope()
    // 用户 2026-10-31：state.queueCovers 队列同步效应下移到 fadeSwitchCover 之后 ——
    // 跨模块整队替换现在要直接调用 fadeSwitchCover 做「淡出 → 无形帧换轨 → 淡入」，
    // Kotlin 局部函数必须先声明后引用（见下方带 swapTo 参数的版本）。
    // 正值表示封面向左移动：卡片横向收窄、纵向伸长；负值则反过来。
    // 拖动跟手，松手沿用原有弹簧；相邻切歌的自动位移另按动画进度产生同等形变。
    val cardStretch = remember { Animatable(0f) }
    val dragStretch = remember { mutableFloatStateOf(0f) }
    val cardSlideStretch = remember { mutableFloatStateOf(0f) }
    var cardStretchGeneration by remember { mutableIntStateOf(0) }
    LaunchedEffect(dragging) {
        if (!dragging) {
            cardStretch.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f))
        }
    }
    // 「同一首歌整圈重播」节拍（服务发）：歌没变也要让轨道滚一格（见下方效应）。
    val trackRepeat by PlaybackOrderBus.trackRepeat.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val step = GlassCoverSize + GlassCoverGap
    val stepPx = with(density) { step.toPx() }
    val scroll = remember(position) {
        derivedStateOf { if (dragging) dragPosition else position.value }
    }
    val baseDefaultAccent = defaultCoverAccentColor()
    val defaultAccent = remember(scroll, baseDefaultAccent) {
        derivedStateOf {
            val leftSlot = floor(scroll.value).toInt()
            val fraction = (scroll.value - leftSlot).coerceIn(0f, 1f)
            fun slotAccent(slot: Int): Color {
                val id = rail.layout.at(slot)?.songId
                val variant = if (id != null && id != 0L && id != -1L) {
                    songCoverPlaceholderVariant(id)
                } else Math.floorMod(slot, defaultCoverCount)
                val tint = defaultCoverTintFor(variant)
                return if (tint == null) baseDefaultAccent else lerp(baseDefaultAccent, tint, 0.65f)
            }
            lerp(slotAccent(leftSlot), slotAccent(leftSlot + 1), fraction)
        }
    }
    val latestDefaultCoverCallback = rememberUpdatedState(onDefaultCoverChanged)
    LaunchedEffect(Unit) {
        snapshotFlow {
            val id = rail.layout.at(settledSlot)?.songId
            if (id != null && id != 0L && id != -1L) songCoverPlaceholderVariant(id)
            else Math.floorMod(settledSlot, defaultCoverCount)
        }.collect { latestDefaultCoverCallback.value(it) }
    }
    val firstSlot by remember(scroll) {
        derivedStateOf { floor(scroll.value).toInt() }
    }

    val railAlpha = remember { Animatable(1f) }
    var railFadeActive by remember { mutableStateOf(false) }

    fun fadeSwitchCover(slot: Int, swapTo: RadioRailFrame? = null) {
        cardStretchGeneration++
        cardSlideStretch.floatValue = 0f
        targetSlot = slot
        railFadeActive = true
        busy = true
        animationJob?.cancel()
        animationJob = scope.launch {
            try {
                railAlpha.animateTo(0f, tween(110, easing = FastOutLinearInEasing))
                // Queue and its origin are published in one snapshot while the rail is hidden.
                if (swapTo != null) rail = swapTo
                position.snapTo(slot.toFloat())
                dragPosition = slot.toFloat()
                settledSlot = slot
                railAlpha.animateTo(1f, tween(160, easing = LinearOutSlowInEasing))
            } finally {
                if (animationJob === currentCoroutineContext()[Job]) {
                    railFadeActive = false
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(state.queueCovers, preview) {
        val incoming = state.queueCovers
        // Do not let a refresh, append, or a playback commit turn the cover underneath
        // a finger/slide into a different song. Only the latest batch is applied after landing.
        snapshotFlow { !busy && !dragging }.first { it }
        val old = rail.layout
        val center = settledSlot
        val centeredId = old.at(center)?.songId
        val current = latestPlayerState.value
        if (incoming.isEmpty() && (current.hasQueue || current.songId?.let { it != 0L && it != -1L } == true)) {
            return@LaunchedEffect // intermediate controller snapshot, not a cleared queue
        }
        val removalIndex = removedLocalCoverIndex(
            old.covers.map { it.songId }, incoming.map { it.songId }
        )
        if (removalIndex != null && old.covers.size > 1) {
            val count = old.covers.size
            val removedSlot = (center - count..center + count)
                .filter { Math.floorMod(it - old.origin, count) == removalIndex }
                .minByOrNull { abs(it - center) } ?: center
            val id = centeredId.takeIf { id -> incoming.any { it.songId == id } }
                ?: current.songId.takeIf { id -> incoming.any { it.songId == id } }
                ?: incoming[removalIndex.coerceAtMost(incoming.lastIndex)].songId
            val oldIndex = old.indexOf(id)
            val oldTargetSlot = if (oldIndex >= 0) old.selection(oldIndex, center, center.toFloat()).slot else center
            val fillFromLeft = removedSlot < center || (removedSlot == center && oldTargetSlot < center)
            busy = true
            try {
                coverRemovalProgress.snapTo(0f)
                coverRemoval = CoverRemoval(removalIndex, count, removedSlot, fillFromLeft)
                coverRemovalProgress.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
                rail = RadioRailFrame(old.reanchor(incoming, center, id), preview)
            } finally {
                coverRemoval = null
                busy = false
            }
            return@LaunchedEffect
        }
        val centerSurvives = centeredId != null && incoming.any { it.songId == centeredId }
        val parked = parkedWithoutSwitch && !current.isPlaying
        val preserve = centerSurvives || parked ||
            (old.covers.isEmpty() && (incoming.isEmpty() || current.songId == null))
        val anchorSong = if (centerSurvives) centeredId
            else current.songId.takeUnless { parked } ?: incoming.firstOrNull()?.songId
        val replacement = RadioRailFrame(old.reanchor(incoming, center, anchorSong), preview)
        if (preserve || incoming.isEmpty()) rail = replacement
        else fadeSwitchCover(center, replacement)
    }

    fun settleCover(
        slot: Int,
        fromDrag: Boolean = false,
        commit: Boolean = true,
        dragOrigin: Int? = null,
        /** 用户 2026-10-25：自动推进（歌曲播完 / 整圈重播）传 false —— 不许归零旋转盘。 */
        fromUser: Boolean = true,
        initialFlingVelocity: Float = 0f
    ) {
        val stretchGeneration = ++cardStretchGeneration
        cardSlideStretch.floatValue = 0f
        val selected = rail.layout.at(slot)
        val frozenPreview = rail.preview
        val carryVelocity = position.velocity
        val snappedBackToOrigin = fromDrag && dragOrigin != null && slot == dragOrigin
        val selectedId = selected?.songId?.takeIf { it != 0L && it != -1L }
        val singleQueueReplay = rail.layout.covers.size == 1 && selectedId == latestPlayerState.value.songId
        val shouldSwitch = selectedId != null && commit && !snappedBackToOrigin
        targetSlot = slot
        busy = true
        animationJob?.cancel()
        if (fromUser) {
            parkedWithoutSwitch = !shouldSwitch
            pending = null
        }

        // Submit the exact artwork hit NOW. The player and spring can finish in either
        // order; neither completion is allowed to move this same visual slot again.
        if (shouldSwitch && selectedId != null) {
            val failureSeq = songSwitchFailure?.value?.seq ?: 0L
            when {
                frozenPreview != null && fromDrag -> frozenPreview.browse(selectedId)
                frozenPreview != null -> frozenPreview.play(selectedId)
                singleQueueReplay -> onRestartCurrent()
                fromDrag -> (onSelectSongFromDrag ?: onSelectSong)(selectedId)
                else -> onSelectSong(selectedId)
            }
            if (!(frozenPreview != null && fromDrag) && !singleQueueReplay) {
                pending = RadioRailIntent(selectedId, failureSeq, playbackRevision(), ++intentSerial)
            }
        }
        val job = scope.launch {
            try {
                if (fromDrag) {
                    position.snapTo(dragPosition)
                    cardStretch.snapTo(dragStretch.floatValue)
                }
                dragging = false
                val distance = slot - position.value
                // 用户 2026-10-23：快速点第二张封面时，上一段动画还在飞、只剩零点几格，
                // 旧逻辑照样给 260ms —— 点下去要等半秒才到位，感觉"点了不跟手"。
                // 时长按**剩余距离**算：连点越来越快，松手回弹也不拖泥带水。
                val remaining = abs(distance)
                val duration = if (fromDrag) {
                    (90f + 140f * remaining).toInt().coerceIn(90, 240)
                } else {
                    (140f + 160f * remaining).toInt().coerceIn(140, 330)
                }
                val slope = if (remaining < 0.0001f) 0f
                    else if (fromDrag) {
                        val dragVelocityUnitsPerSec = -initialFlingVelocity / stepPx
                        if (distance != 0f && (dragVelocityUnitsPerSec / distance) > 0f) {
                            ((dragVelocityUnitsPerSec / distance) * (duration / 1000f)).coerceIn(0f, 1.2f)
                        } else {
                            0f
                        }
                    } else (carryVelocity * duration / 1000f / distance).coerceIn(0f, 1.2f)
                val slideStart = position.value
                try {
                    position.animateTo(
                        slot.toFloat(),
                        tween(duration, easing = Easing { radioSettleProgress(it, slope) })
                    ) {
                        if (!fromDrag && abs(distance) > 0.0001f &&
                            stretchGeneration == cardStretchGeneration
                        ) {
                            val progress = ((value - slideStart) / distance).coerceIn(0f, 1f)
                            val direction = if (distance > 0f) 1f else -1f
                            cardSlideStretch.floatValue = direction * 0.035f *
                                sin(Math.PI.toFloat() * progress)
                        }
                    }
                } finally {
                    if (stretchGeneration == cardStretchGeneration) cardSlideStretch.floatValue = 0f
                }
                settledSlot = slot
                if (shouldSwitch && singleQueueReplay && frozenPreview == null) {
                    coverRotation?.restart(selectedId)
                }
            } finally {
                // 用户 2026-10-29：旧代码写的是 if (isActive) busy = false —— onDragStart 第一行
                // 会 cancel 正在飞的落位动画，取消分支里 isActive 已经是 false，busy 就永久卡在
                // true；此后所有「等 !busy」的闸门（队列刷新、旋转钟交接、落位判定）全部死锁，
                // 表现就是「手指按住封面时，角度被冻在正角不动」。这里改成只在「自己仍是最后
                // 一段动画」时收尾，既不会漏清，也不会把新动画刚置起的 busy 误清掉。
                if (animationJob === currentCoroutineContext()[Job]) {
                    busy = false
                }
            }
        }
        animationJob = job
    }
    val currentSettleCover = rememberUpdatedState<(Int, Boolean, Boolean, Int?, Float) -> Unit>(
        { slot, fromDrag, commit, origin, vx -> settleCover(slot, fromDrag, commit, origin, fromUser = true, initialFlingVelocity = vx) }
    )
    val currentAutoSettle = rememberUpdatedState<(Int) -> Unit>(
        { slot -> settleCover(slot, commit = false, fromUser = false) }
    )

    // 玻璃卡折射的是 layerBackdrop 录制的内容：录制**不含挂在该修饰符外层的 alpha**。
    // railAlpha 若挂在 layerBackdrop 外面，远跳淡出淡入时玻璃里的倒影不跟着淡 ——
    // 封面还没淡入出现，玻璃卡底下已经先映出下一张（用户 2026-10-29 慢放实测）。
    // 修法（纯 App 层，不动引擎）：把 alpha 层挪到 layerBackdrop **内侧**，录制的内容
    // 本身就带着淡出淡入，倒影与封面同拍（ HWUI 的 RenderNode 属性损伤会向上传播，
    // 玻璃离屏层无需重录即可取到新 alpha —— 底部导航栏折射 homeCarouselBackdrop 时
    // 一直是这条通路）。
    val currentFadeSwitch = rememberUpdatedState<(Int) -> Unit> { slot -> fadeSwitchCover(slot) }

    LaunchedEffect(pending) {
        val intent = pending ?: return@LaunchedEffect
        // A slow remote request is not an animation stall. New gestures can run
        // while Media3 resolves the previous one; only this intent can retire itself.
        withTimeoutOrNull(8000L) {
            val confirmed = snapshotFlow { latestConfirmedSongId.value }.filter { it == intent.songId }.map { Unit }
            val failure = songSwitchFailure
            if (failure == null) confirmed.first() else merge(
                confirmed,
                failure.filter { it != null && it.seq > intent.failureSeq && it.songId == intent.songId }.map { Unit }
            ).first()
        }
        if (pending == intent) pending = null
    }

    LaunchedEffect(state.songId, pending, state.isPlaying && parkedWithoutSwitch) {
        val songId = state.songId?.takeIf { it != 0L && it != -1L } ?: return@LaunchedEffect
        val latestIntent = pending
        if (latestIntent != null && latestIntent.songId != songId &&
            latestIntent.playbackRevision == playbackRevision()
        ) return@LaunchedEffect
        snapshotFlow { !busy && !dragging && rail.layout.indexOf(songId) >= 0 }.first { it }
        val layout = rail.layout
        if (parkedWithoutSwitch && !latestPlayerState.value.isPlaying) {
            coverRotation?.start(songId)
            return@LaunchedEffect
        }
        // If the requested/confirmed track already occupies this absolute slot,
        // do not reinterpret the slot using a new queue modulus or run a second slide.
        if (layout.at(targetSlot)?.songId != songId && layout.covers.size > 1) {
            val selection = layout.selection(layout.indexOf(songId), targetSlot, position.value)
            if (selection.adjacent) currentAutoSettle.value(selection.slot)
            else currentFadeSwitch.value(selection.slot)
            snapshotFlow { !busy && !dragging }.first { it }
        }
        if (latestPlayerState.value.songId == songId) coverRotation?.start(songId)
    }

    // 「同一首歌整圈重播」节拍：队列只有一首（或单曲循环）时歌播完还是它，songId 不变，
    // 上面的效应不会动 —— 这里让轨道照样往左滚一格（music 已从头开始，只差这个滚动）。
    val trackRepeatTick = trackRepeat
    // 用户 2026-10-25（修「切我的↔首页时封面左右跳一下」）：首页整块是条件组合，
    // 切走即销毁、切回全量重建。重建时下面这条效应会带着**离开前最后一条节拍**重新启动，
    // 把已经滚过的那一格再滚一次 —— 轨道在转场动画里自己多动一下，就是看到的跳动。
    // 首次组合先把基线记成当前 seq：老节拍一律不回放，只有待在首页期间新到的节拍才滚。
    var handledRepeatSeq by remember { mutableLongStateOf(trackRepeat?.seq ?: 0L) }
    LaunchedEffect(trackRepeatTick?.seq) {
        val tick = trackRepeat ?: return@LaunchedEffect
        if (tick.seq <= 0L || tick.seq <= handledRepeatSeq) return@LaunchedEffect
        // 换了歌的整圈重播（多歌队列尾→首）由上面的 songId 效应负责，这里只认"同一首歌"。
        if (tick.songId != state.songId) {
            handledRepeatSeq = tick.seq
            return@LaunchedEffect
        }
        handledRepeatSeq = tick.seq
        if (rail.layout.covers.isEmpty() || dragging || busy) return@LaunchedEffect
        // 有动画在飞（用户刚滑了一下等）时不抢：等它落位后再照常。
        if (abs(scroll.value - targetSlot) > 0.05f) return@LaunchedEffect
        // 整圈重播同样是自动推进：fromUser = false，不归零旋转盘。
        settleCover(targetSlot + 1, commit = false, fromUser = false)
    }

    // 登记"首页封面条在用这个旋转钟"（导航圆盘据此决定要不要代管 start）。
    DisposableEffect(coverRotation) {
        if (coverRotation != null) {
            coverRotation.homeAttached = true
            val initialSong = state.songId
            if (initialSong != null && initialSong != 0L) coverRotation.start(initialSong)
        }
        onDispose {
            if (coverRotation != null) coverRotation.homeAttached = false
        }
    }

    BoxWithConstraints(
        modifier
            .onGloballyPositioned { coords ->
                carouselPosInRoot = coords.positionInRoot()
                // The cover is 136dp and vertically centered in the 152dp rail.
                onCoverBottomChanged(coords.positionInRoot().y + with(density) { 144.dp.toPx() })
            }
            .pointerInput(stepPx, panelDrawn) {
                if (panelDrawn) return@pointerInput
                // 任何队列长度都能按住任意封面左右拖 —— 队列只有一首时也保持手感
                // （2026-10-16 用户反馈：一首歌时按住封面应该能左右滑，哪怕内容相同）。
                val velocity = VelocityTracker()
                // 按下时所在的槽位：松手落回这里 = 没换歌（只弹回收缩），
                // 落到任何别的槽位 = 换歌（含单曲队列里的上一首 / 下一首）。
                var dragOrigin = 0
                var ignoreGesture = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        ignoreGesture = railFadeActive || coverRemoval != null
                        if (ignoreGesture) return@detectHorizontalDragGestures
                        val visiblePosition = scroll.value
                        dragStretch.floatValue = (cardStretch.value + cardSlideStretch.floatValue)
                            .coerceIn(-0.035f, 0.035f)
                        cardStretchGeneration++
                        cardSlideStretch.floatValue = 0f
                        animationJob?.cancel()
                        animationJob = null
                        // The cancelled job no longer owns animationJob, so its finally block
                        // cannot clear these flags. Release them before starting the gesture.
                        busy = false
                        // 用户重新抓住轨道 = 收回控制权：旧停靠锁解除，落位时按新手势重新判定。
                        parkedWithoutSwitch = false
                        dragPosition = visiblePosition
                        dragOrigin = visiblePosition.roundToInt()
                        dragging = true
                        velocity.resetTracking()
                    },
                    onHorizontalDrag = { change, delta ->
                        if (ignoreGesture) return@detectHorizontalDragGestures
                        velocity.addPosition(change.uptimeMillis, change.position)
                        dragPosition -= delta / stepPx
                        val dev = (dragPosition - settledSlot).coerceIn(-1f, 1f)
                        dragStretch.floatValue = dev * 0.035f
                    },
                    onDragEnd = {
                        if (ignoreGesture) return@detectHorizontalDragGestures
                        val vx = velocity.calculateVelocity().x
                        val projected = dragPosition - vx / stepPx * 0.12f
                        val target = projected.roundToInt().coerceIn(
                            floor(dragPosition).toInt() - 1,
                            ceil(dragPosition).toInt() + 1
                        )
                        currentSettleCover.value(target, true, true, dragOrigin, vx)
                    },
                    onDragCancel = {
                        if (ignoreGesture) return@detectHorizontalDragGestures
                        // 手势被抢走：音乐没有换，落位也不许重启唱片。
                        currentSettleCover.value(dragOrigin, true, false, dragOrigin, 0f)
                    }
                )
            }
    ) {
        val startPx = with(density) { GlassCoverStart.toPx() }
        val coverPx = with(density) { GlassCoverSize.toPx() }
        val fadeStartPx = with(density) { 120.dp.toPx() }
        val fadeEndPx = with(density) { 80.dp.toPx() }
        val slots = radioCoverSlots(
            firstSlot, (maxWidth - GlassCoverStart) / step,
            dragging || busy || coverRemoval != null
        )

        // The left fade swallows covers into the card. The right fade dissolves the next
        // cover before the carousel viewport clips its outer edge into a vertical line.
        // Record the masked rail so Regular glass blurs the moving artwork live.
        Box(Modifier.fillMaxSize()
            // 远跳换封面时的整体淡出淡入（railAlpha）：只作用于封面轨，玻璃卡本体不跟着淡。
            // alpha 层必须在 layerBackdrop **内侧**（见上方 railAlpha 注释）：录制内容自带
            // 淡出淡入，玻璃卡里的倒影才会与封面同拍；edgeBlur 在它外侧，取样到的已是
            // 淡化后的内容，右侧模糊带也同步淡。
            .edgeBlur(horizontal = true, extent = 36.dp, rightOnly = true, bandOptimized = true)
            .layerBackdrop(coverBackdrop, reuseRecordedLayer = true)
            .graphicsLayer { alpha = railAlpha.value }
            .radioSwallowMask(1.12f)) {
            val layout = rail.layout
            val bestSlotOfSong = if (layout.covers.size >= 6) HashMap<Long, Int>() else null
            if (bestSlotOfSong != null) {
                for (slot in slots) {
                    val id = layout.at(slot)?.songId ?: continue
                    val previous = bestSlotOfSong[id]
                    if (previous == null || abs(slot - settledSlot) < abs(previous - settledSlot)) {
                        bestSlotOfSong[id] = slot
                    }
                }
            }
            for (slot in slots) {
                val cover = layout.at(slot) ?: defaultCovers[Math.floorMod(slot, defaultCovers.size)]
                val isRealCover = cover.songId != 0L && cover.songId != -1L
                if (bestSlotOfSong != null && isRealCover && bestSlotOfSong[cover.songId] != slot) continue
                val placeholderVar = if (isRealCover) songCoverPlaceholderVariant(cover.songId)
                    else Math.floorMod(slot, defaultCoverCount)
                // Hold the same keyed visual record when the song's *queue index*
                // changes but its absolute screen slot stays put.
                key(slot, cover.songId) {
                    val spin: State<Float> = if (coverRotation != null && isRealCover) {
                        rememberCoverSpin(
                            slot = slot,
                            songId = cover.songId,
                            targetSlot = targetSlot,
                            dragging = dragging,
                            rotation = coverRotation,
                            ownsClock = coverOccurrenceOwnsClock(slot, settledSlot),
                            suppressStraighten = railFadeActive
                        )
                    } else {
                        remember { mutableFloatStateOf(0f) }
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .size(GlassCoverSize)
                            .graphicsLayer {
                                val removal = coverRemoval
                                val removalAmount = if (removal != null) coverRemovalProgress.value.coerceIn(0f, 1f) else 0f
                                val removingThisCover = removal != null &&
                                    Math.floorMod(slot - layout.origin, removal.queueSize) == removal.removedIndex
                                val shiftSlots = if (removal == null || removingThisCover) 0f else when {
                                    removal.fillFromLeft && slot < removal.slot -> removalAmount
                                    !removal.fillFromLeft && slot > removal.slot -> -removalAmount
                                    else -> 0f
                                }
                                val circleCenter = startPx + coverPx / 2f +
                                    (slot - scroll.value + shiftSlots) * stepPx
                                translationX = circleCenter - coverPx / 2f
                                // ShiYin fades the outgoing cover over this same 80–120dp
                                // center band. Apply the broad curve to the live backdrop source;
                                // this avoids the narrow, visibly banded mask previously added here.
                                val fadeProgress = ((circleCenter - fadeEndPx) /
                                    (fadeStartPx - fadeEndPx)).coerceIn(0f, 1f)
                                val baseAlpha = fadeProgress * fadeProgress * (3f - 2f * fadeProgress)
                                val isCover1 = (slot == targetSlot)
                                val hideAlpha = if (isCover1 && activeSourceId == "cover_1" && transitionProgress > 0f) {
                                    (1f - (transitionProgress / 0.15f)).coerceIn(0f, 1f)
                                } else 1f
                                // Ease both ends so the outgoing artwork dissolves into the card
                                // instead of reading as a sharp opacity cutoff while moving left.
                                alpha = baseAlpha * hideAlpha * if (removingThisCover) 1f - removalAmount else 1f
                            }
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    ) {
                        // 只在里层转：圆的外圈/描边不跟着转，看起来就是唱片在盘上转。
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = spin.value }
                        ) {
                            CoverImage(
                                path = cover.artworkPath,
                                modifier = Modifier.fillMaxSize(),
                                corner = 0.dp,
                                // 用户 2026-10-22：热门→专注等换模式时两张封面是"直接跳变"，
                                // 要求像播放页一样淡出淡入，所以打开 260ms 交叉淡入。
                                animateSwitch = true,
                                fadeWhenReady = true,
                                // 默认装饰封面严格循环0/1/2三款，真歌按唯一id取款，绝不坍塌成单一色
                                placeholderVariant = placeholderVar,
                                // 用户 2026-10-23：136dp 的圆盘上音符只有 20dp 太小，放大到 40dp。
                                noteSize = 40.dp
                            )
                        }
                    }
                }
            }
        }

        // Cover 1（当前播放，左侧露出部分）：从卡片边缘 152dp 开始，点击 → 进入播放器页面。
        // Cover 2（下一首，右侧区域）：点击 → 平滑切换到下一首。
        val cover1Start = 152.dp
        val cover2Start = GlassCoverStart + GlassCoverSize + GlassCoverGap / 2f
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = cover1Start)
                .width((cover2Start - cover1Start).coerceAtLeast(0.dp))
                .fillMaxHeight()
                .then(hiddenFromAccessibility)
                .semantics { contentDescription = "当前播放封面" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !panelDrawn
                ) {
                    val rootPos = carouselPosInRoot ?: Offset.Zero
                    val circleCenterX = startPx + coverPx / 2f + (targetSlot - scroll.value) * stepPx
                    val coverCenterY = with(density) { 152.dp.toPx() / 2f }
                    val coverBounds = Rect(
                        left = rootPos.x + circleCenterX - coverPx / 2f,
                        top = rootPos.y + coverCenterY - coverPx / 2f,
                        right = rootPos.x + circleCenterX + coverPx / 2f,
                        bottom = rootPos.y + coverCenterY + coverPx / 2f
                    )
                    onOpenPlayer(
                        ContainerSourceSpec(
                            bounds = coverBounds,
                            cornerRadiusDp = GlassCoverSize / 2f,
                            isCircle = true,
                            sourceId = "cover_1"
                        )
                    )
                }
        )
        val cover2StartPx = with(density) { cover2Start.toPx() }
        val selectVisibleCover = rememberUpdatedState<(Float) -> Unit> { x ->
            if (!railFadeActive && coverRemoval == null) {
                val hit = radioCoverTapSlot(scroll.value, x, startPx + coverPx * 0.5f, stepPx)
                settleCover(hit, fromUser = true)
            }
        }
        val accessibilityHit = with(density) {
            (GlassCoverStart + step + GlassCoverSize / 2f).coerceAtMost(maxWidth - 1.dp).toPx()
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = cover2Start)
                .width((maxWidth - cover2Start).coerceAtLeast(0.dp))
                .fillMaxHeight()
                .then(hiddenFromAccessibility)
                .semantics {
                    contentDescription = "下一张音乐封面"
                    if (!panelDrawn) onClick("播放这张封面对应的歌曲") {
                        selectVisibleCover.value(accessibilityHit)
                        true
                    }
                }
                .pointerInput(panelDrawn, cover2StartPx) {
                    if (!panelDrawn) awaitEachGesture {
                        // Leave the down and all moves to the parent drag detector.
                        // A consumed move cancels the tap; an unconsumed up selects the artwork.
                        awaitFirstDown(requireUnconsumed = false)
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        up.consume()
                        selectVisibleCover.value(cover2StartPx + up.position.x)
                    }
                }
        )

        RadioCard(
            backdrop = cardBackdrop,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .then(hiddenFromAccessibility)
                .then(
                    if (renderedCard != null) {
                        Modifier.layerBackdrop(renderedCard, reuseRecordedLayer = true)
                    } else Modifier
                )
                .graphicsLayer {
                    val activeStretch = if (dragging) dragStretch.floatValue else cardStretch.value
                    val s = (activeStretch + cardSlideStretch.floatValue).coerceIn(-0.035f, 0.035f)
                    scaleX = 1f - s
                    scaleY = 1f + s * 0.3f
                    // Keep the left edge fixed while the card stretches.
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
            onOpenPlayer = onOpenPlayer,
            state = state,
            playlistName = playlistName,
            isPlaying = state.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            activeSourceId = activeSourceId,
            transitionProgress = transitionProgress,
            onToggleSwitchMode = onToggleSwitchMode,
            isSwitchMode = isSwitchMode,
            activeRadioMode = activeRadioMode,
            expectQueueRestore = expectQueueRestore,
            radioLoading = radioLoading,
            // 槽位淡色仍要往上传：队列里有歌但这一首**根本没有封面**（云端歌常见）时，
            // RadioCard 会退回到它，卡片才会跟着封面轨换色；有真封面时仍走真取色。
            defaultAccent = defaultAccent,
            switchPanelEnabled = switchPanelEnabled
        )

        // 8 大场景 Radio 切换弹层卡片（严格还原用户设计图 2：2 行 4 列高精度矢量布局）
        AnimatedVisibility(
            visibleState = panel,
            enter = fadeIn(tween(235, easing = LinearOutSlowInEasing)),
            exit = fadeOut(tween(175, easing = FastOutLinearInEasing)),
            // 用户 2026-10-22：面板左侧本来就有 20dp 边距、右侧却贴着屏幕，
            // 这里补同样的 20dp，让 8 宫格卡片左右对称。
            modifier = Modifier.fillMaxSize().padding(end = 20.dp)
        ) {
            RadioSwitchOverlay(
                onPanelGesture = onPanelGesture,
                activeMode = activeRadioMode,
                onSelectMode = onSelectRadioMode,
                onClose = onCloseSwitchMode,
                interactive = panel.targetState,
                backdrop = pickerBackdrop
            )
        }
    }
}

/** Fade the rail into the card on the left and into the viewport edge on the right. */
private fun Modifier.radioSwallowMask(fullyVisibleAtCardFraction: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val cardWidth = 152.dp.toPx()
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.25f to Color.White.copy(alpha = 0.156f),
                    0.5f to Color.White.copy(alpha = 0.5f),
                    0.75f to Color.White.copy(alpha = 0.844f),
                    1f to Color.White,
                    startX = cardWidth * 0.30f,
                    endX = cardWidth * fullyVisibleAtCardFraction
                ),
                blendMode = BlendMode.DstIn
            )
            // 右侧渐隐淡化带：向右轻微微调，在可视区域右边缘与截断处形成细腻平滑的边缘消融带
            if (android.os.Build.VERSION.SDK_INT >= 33) return@drawWithContent
            val fadeEnd = size.width + 4.dp.toPx()
            val fadeStart = (size.width - 32.dp.toPx()).coerceAtLeast(0f)
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.White,
                    0.25f to Color.White.copy(alpha = 0.844f),
                    0.5f to Color.White.copy(alpha = 0.5f),
                    0.75f to Color.White.copy(alpha = 0.156f),
                    1f to Color.Transparent,
                    startX = fadeStart,
                    endX = fadeEnd
                ),
                blendMode = BlendMode.DstIn
            )
        }

/** Same finite, velocity-aware settle curve used by ShiYin's home cover rail. */
private fun radioSettleProgress(fraction: Float, initialSlope: Float): Float {
    val t = fraction.coerceIn(0f, 1f)
    val m = initialSlope.coerceIn(0f, 3f)
    return (t * t * t - 2f * t * t + t) * m + (-2f * t * t * t + 3f * t * t)
}

/**
 * 单张封面的旋转角度。判据只有一个：**这一格是不是目标正中（targetSlot）**。
 *
 * - 正中（target == 本槽）：跟着共享旋转钟 [rotation] 一直转 ——
 *   手指按住左右拖动也照转。
 * - 一离开中心（点卡切歌 / 列表切歌 / 拖动落到别的格）：从**当前可见角度**
 *   起步，弹簧转正到最近的 0° 倍数，并以这个角度停住 ——
 *   于是「边转边往右移、转正之后就不动」。
 * - 又回到正中：把旋转钟的相位基准重对齐到当前可见角度，交接处不跳。
 *
 * 2026-10-29 重写：上一版把 dragging / fading / fadeEpoch 全塞进状态机，各槽位在拖动、
 * 淡出淡入、落位之间反复重启回正弹簧 —— 表现就是用户看到的「一按下去角度瞬间归正」
 * 和「落位之后角度还在来回动」。
 *
 * 2026-10-29 第二轮（用户：按住拖动角度会瞬间归正、拖回原位置又自动归正，
 * 要求「只有松手才自然归位」）：回正弹簧现在被 [dragging] 显式拦住 ——
 * 手指没松开时任何槽位都不启动回正、只跟旋转钟；松手那一帧才按落位结果决定谁转正。
 *
 * 2026-10-29 第三轮（用户：拖一小段松手弹回原槽，归位瞬间旋转像停了一下/往回一丝）：
 * dragging 是本效应的 key，拖动起止各重启一次；正中格子旧代码无条件把 clockOrigin
 * 置 NaN，下一帧只能按「上一帧可见角度」重对齐，等于冻结一帧旋转 ——
 * 现在只有回正后回中（returning=true）才重置相位，正中跟钟的格子全程连续。
 *
 * 2026-10-31（用户：点上一首，正中正在转的封面「角度瞬间变成直的」然后才向右滑，
 * 应该像往左消失那样旋转着滑走 —— 别的 AI 修过几遍都没修好）：离场回正的触发判据
 * 相邻切歌时，离场封面从上一帧的角度开始边移动边回正；远距离淡出期间则保持原角度。
 */
@Composable
private fun rememberCoverSpin(
    slot: Int,
    songId: Long,
    targetSlot: Int,
    dragging: Boolean,
    rotation: CoverRotationState,
    ownsClock: Boolean = true,
    /** 远距离淡出期间不回正；普通滑动需要同时回正。 */
    suppressStraighten: Boolean = false
): State<Float> {
    // 这一格「上一帧真正画出来的角度」。普通 float：不进快照、不引起重组，只在绘制时刷新。
    val lastVisible = remember(songId) { floatArrayOf(0f) }
    // 旋转钟的相位基准：接管时让「钟的度数 − 基准」恰好等于上一帧可见角度，交接不跳。
    val clockOrigin = remember(songId) { floatArrayOf(Float.NaN) }
    // 这一格是不是「刚被重建」的。
    // 用户 2026-10-29：封面轨只按窗口（scroll 前后各两三格）compose，把正中那张拖出窗口
    // 再拖回来时 key(slot) 会销毁重建，lastVisible 归零；旧代码拿「钟的角度 − 0」当相位基准，
    // 算出来正好是 raw = 0 → 封面瞬间立正。重建后的第一帧改成直接对齐钟的**绝对角度**。
    val rebuilt = remember(songId) { booleanArrayOf(true) }
    // 离场回正：初值必须为 false，避免初始帧直接读取 0f 导致「角度瞬间变正」；
    // 离开正中时由 snapTo(from) 对齐上一帧角度后再置 true 启动弹簧，实现边滑边转自然归正。
    var returning by remember(songId) { mutableStateOf(false) }
    val uprightAngle = remember(songId) { Animatable(0f) }

    // 判据只用 targetSlot（「这一格是不是目标正中」），**不再看 settledSlot**：
    // settledSlot 是「视觉已落定」，比 targetSlot 晚一整个 90–330ms 的滑动动画。
    // 旧判据把两者 && 在一起，于是 onDragStart 取消在飞的落位动画时
    // （targetSlot 已写、settledSlot 还没写）整个拖动期间都判成「不在中心」，
    // 弹簧立刻把封面转到最近的 0° 倍数并冻住 —— 就是用户说的「手指一按上去角度瞬间归正」。
    // targetSlot 只在松手 / 点卡那一帧被写，天然满足「松手才归位、滑动过程中边滑边转」。
    val isCenter = targetSlot == slot
    LaunchedEffect(isCenter, songId, dragging, suppressStraighten) {
        if (isCenter) {
            // 回到正中：重新对齐相位，接着跟钟转，不重演上一轮的回正。
            // 2026-10-29 第三轮（用户：拖一小段松手，归位瞬间旋转像停了一下/往回一丝）：
            // 一直在正中的格子拖动起止各重启一次本效应，但它的相位基准 clockOrigin
            // 本来就是准的 —— 无条件置 NaN 会让下一帧绘制按「上一帧可见角度」重新
            // 对齐，白白冻结一帧旋转（24°/s × 一帧 ≈ 0.2~0.4°，盘边约 1px），就是
            // 归位瞬间的细微停顿/回抽。只有离场回正（returning=true）后回到正中，
            // 相位才真的需要重对。
            if (returning) clockOrigin[0] = Float.NaN
            returning = false
        } else if (!dragging && !suppressStraighten) {
            // 离开正中：从当前可见角度弹簧转正（取最近的 0° 倍数），到位后停住。
            // 手指还按着时不启动 —— 用户要求「只有松手才自然归位」。
            // 用户 2026-10-29：远跳切歌的淡出淡入（railFadeActive）也不启动 ——
            // fadeSwitchCover 先写 targetSlot 再淡出，这格立刻判成离场；若照旧回正，
            // 用户看到的就是「封面边淡出边往回转」。淡出期间这格保持本来面目。
            val from = lastVisible[0]
            val target = (from / 360f).roundToInt() * 360f
            uprightAngle.snapTo(from)
            returning = true
            if (abs(target - from) > 0.01f) {
                uprightAngle.animateTo(target, spring(dampingRatio = 1f, stiffness = 360f))
            }
        }
    }

    return remember(songId, rotation, ownsClock) {
        derivedStateOf {
            val clock = rotation.current
            val owns = ownsClock && clock.songId == songId
            val angle = when {
                returning -> uprightAngle.value
                owns -> {
                    if (clockOrigin[0].isNaN()) {
                        // 刚重建的格子对齐绝对角度（见 rebuilt 的注释），否则按上一帧可见角度对齐。
                        clockOrigin[0] = if (rebuilt[0]) 0f else clock.degrees - lastVisible[0]
                    }
                    var raw = clock.degrees - clockOrigin[0]
                    // 旋转钟被 restart() 归零、或自然绕完一圈回到 0 时，这一帧把相位基准
                    // 重新对齐 —— 画面上角度永远连续，不会出现「瞬间变成正的」。
                    if (raw < lastVisible[0] - 1f) {
                        clockOrigin[0] = clock.degrees - lastVisible[0]
                        raw = lastVisible[0]
                    }
                    raw
                }
                // 钟还没交给本格（歌刚要换）：停在上一帧角度，绝不硬跳回 0。
                else -> lastVisible[0]
            }
            lastVisible[0] = angle
            rebuilt[0] = false
            angle
        }
    }
}


/**
 * 8 大场景 Radio 切换弹层卡片
 * 严格按照用户图 2 布局：
 * 行 1：红心Radio、热门、运动、出行
 * 行 2：小众Radio、专注、睡前、宅家
 */
@Composable
private fun RadioSwitchOverlay(
    activeMode: RadioMode?,
    interactive: Boolean,
    onSelectMode: (RadioMode) -> Unit,
    onClose: () -> Unit,
    // 用户 2026-10-31：面板手势打标 —— 根层总拦截层据此豁免「始于面板」的点击
    //（选台/点面板空白照常），只吞面板与歌单卡以外的点击。
    onPanelGesture: (Boolean) -> Unit = {},
    backdrop: Backdrop
) {
    val modes = remember {
        listOf(
            listOf(RadioMode.RED_HEART, RadioMode.HOT, RadioMode.SPORT, RadioMode.TRIP),
            listOf(RadioMode.NICHE, RadioMode.FOCUS, RadioMode.SLEEP, RadioMode.HOME)
        )
    }

    val panelShape = remember { RoundedCornerShape(24.dp) }
    val glassPresence = LocalUIGlassPresence.current
    val interaction = rememberInteractiveHighlight()
    // Keep glyph edges clean on every material; give the selected ink extra contrast
    // against its tinted tile rather than drawing a glow around each character.
    val labelStyle = LocalTextStyle.current.copy(shadow = null)
    val labelInk = MaterialTheme.colorScheme.onSurface
    val selectedInk = lerp(MaterialTheme.colorScheme.primary, labelInk, 0.2f)
    val panelGestureMarker = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPanelGesture(true)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                onPanelGesture(false)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(panelGestureMarker)
            .liquify(
                shape = panelShape,
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                highlight = if (glassPresence > 0f) Highlight.Default.copy(alpha = glassPresence) else null,
                shadow = null,
                interaction = interaction,
                dragging = true,
                stretching = true,
                scaleOnPress = false,
                interactiveHighlight = false,
                // Liquify waits for touch slop before taking a drag. Taps still select the
                // station; a drag must not select one or move the list under the picker.
                consumesDrag = interactive,
                tracksConsumedDrags = false,
                layerBlock = {
                    // Follow the same spring as the square card. Keep 2dp clear in each
                    // 20dp gutter even at full travel (15dp offset + 3dp stretch per edge).
                    val travel = 15.dp.toPx()
                    translationX = travel * tanh(translationX / travel)
                    translationY = travel * tanh(translationY / travel)
                    // Ease into the width limit so a press alone cannot exhaust the stretch.
                    val maxGrowth = 6.dp.toPx() / size.width.coerceAtLeast(1f)
                    scaleX = 1f + maxGrowth * tanh((scaleX - 1f) * 0.25f / maxGrowth)
                    scaleY = 1f + ((scaleY - 1f) * 0.4f).coerceAtMost(0.04f)
                }
            )
            .clickable(
                enabled = interactive,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                // 用户 2026-10-31（修）：点面板/歌单以外的任意空白 = 关闭面板 + 停止摇晃。
                // 旧版这里是纯点击吞噬，面板一旦打开就再也没法取消。
                onClick = onClose
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // 用户 2026-10-22：右上角那个 × 会和「出行」重合，直接删掉——点面板以外的
        // 任意空白处就会收起（MainActivity 的全屏空白点击层负责关闭 isRadioSwitchMode）。
        // 网格：2 行 × 4 列，整块上提（去掉原来给 × 预留的 26dp 顶部带）。
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            modes.forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowModes.forEach { mode ->
                        val isSelected = mode == activeMode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isSelected) Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        RoundedCornerShape(12.dp)
                                    ) else Modifier
                                )
                                .semantics { selected = isSelected }
                                .clickable(
                                    enabled = interactive,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectMode(mode) }
                                )
                                .padding(vertical = 5.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            RadioModeIcon(
                                mode = mode,
                                // 去掉 × 之后竖向空间变宽裕，图标从 26dp 放大到 30dp，
                                // 8 个模式整体更醒目（用户 2026-10-22 要求）。
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = mode.title,
                                style = labelStyle,
                                fontSize = 12.sp,
                                // 用户 2026-10-31：8 宫格面板文字统一 650（选中态靠蓝框/蓝底/蓝字区分）。
                                fontWeight = FontWeight(650),
                                color = if (isSelected) selectedInk else labelInk,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
