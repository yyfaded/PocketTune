package com.pocket.tune.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.pocket.tune.auth.MusicAccountKey

/** Match both the selected row and the scroll position captured before playback starts. */
internal data class SearchViewportAnchor(
    val itemKey: Any,
    val itemIndex: Int,
    val rowTopPx: Int,
    val firstVisibleIndex: Int,
    val firstVisibleOffset: Int
) {
    // Preserve the viewport even if progressive results inserted rows above the selected song.
    fun restoredFirstVisibleIndex(currentItemIndex: Int): Int =
        (currentItemIndex - (itemIndex - firstVisibleIndex)).coerceAtLeast(0)

    fun matchesRow(topPx: Int): Boolean = kotlin.math.abs(topPx - rowTopPx) <= 1
}

internal fun LazyListState.captureSearchViewport(itemKey: Any): SearchViewportAnchor? {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return null
    return SearchViewportAnchor(itemKey, row.index, row.offset, firstVisibleItemIndex, firstVisibleItemScrollOffset)
}

/** A remembered selection carries its source and viewport, even after leaving that source. */
internal data class SongLocation(
    val songId: Long,
    val page: Int,
    val itemKey: Any,
    val itemIndex: Int,
    val scrollIndex: Int,
    val scrollOffset: Int,
    val rowOffset: Int = 0,
    val rowHeight: Int = 0,
    val horizontalIndex: Int? = null,
    val horizontalOffset: Int = 0,
    val horizontalItemIndex: Int? = null,
    /**
     * 非 0 表示这个播放源**不是列表里的某一行**，而是首页顶部那块毛玻璃电台卡（含右侧
     * 两张封面）或 QQ 音乐顶部 5 张推荐卡。
     */
    val headerAnchorPx: Int = 0,
    /**
     * 非 null：播放源关闭后（如歌单详情退回列表）「原位」退化为这张**歌单卡**。
     */
    val closedAnchorKey: String? = null,
    /** 瀑布流内具体卡片 ID（用于单卡精准可见性判定、精准落位与单卡放大回弹高亮）。 */
    val highlightCardId: String? = null,
    /** 顶部折叠吸顶区遮挡像素高度（用于判定瀑布流卡片是否真正露出在可视区内）。 */
    val minVisibleTopPx: Int = 0,
    /** 动态读取合并布局（如双列瀑布流）内目标子卡的 (topPx, heightPx)。 */
    val dynamicRowBounds: (() -> Pair<Int, Int>?)? = null,
    /** Current index within a refreshable discovery rail, or -1 if it disappeared. */
    val currentSourceIndex: (() -> Int)? = null,
    val fallbackWhenMissing: (() -> SongLocation)? = null,
    val isSearchResult: Boolean = false,
    val searchViewportAnchor: SearchViewportAnchor? = null,
    val searchResultIndex: (() -> Int)? = null,
    val discoveryAccount: MusicAccountKey? = null,
    /** Tapped child top inside the viewport, including its offset in a multi-row rail/grid. */
    val tapTopPx: Int? = null,
    val isSourceOpen: () -> Boolean,
    val restoreSource: suspend () -> Unit
)

internal fun rowVisibilityDirection(top: Int, bottom: Int, viewportStart: Int, viewportEnd: Int): Int = when {
    bottom <= viewportStart -> -1
    top >= viewportEnd -> 1
    else -> 0
}

internal fun isHomeListAtTop(index: Int, offset: Int): Boolean = index == 0 && offset in 0..120

internal fun homeHeaderCoverAlpha(exitPx: Float, travelPx: Float): Float {
    val progress = if (travelPx > 0f) (exitPx / travelPx).coerceIn(0f, 1f) else 0f
    return (1f - progress).times(5f).coerceIn(0f, 1f)
}

internal fun keepHeaderForPlayingJump(sourceAtTop: Boolean, destinationAtTop: Boolean): Boolean =
    sourceAtTop && destinationAtTop

/**
 * 「我的」页及其全部设置二级页（灵动岛、UI材质、主题、显示、关于等）统一的置顶与滚动跟踪控制器。
 */
class ProfileScrollTopController {
    internal class Target(
        val canScrollUp: () -> Boolean,
        val scrollToTop: suspend () -> Unit,
        val isScrolling: () -> Boolean,
        val scrollSignature: () -> Long
    )

    private val targets = mutableStateListOf<Target>()
    private val activeTarget: Target? get() = targets.lastOrNull()

    val canScrollUp: () -> Boolean = { activeTarget?.canScrollUp?.invoke() == true }
    val scrollToTop: (suspend () -> Unit)?
        get() = activeTarget?.let { target -> { target.scrollToTop() } }

    fun isScrolling(): Boolean = activeTarget?.isScrolling?.invoke() == true

    fun scrollSignature(): Long = activeTarget?.scrollSignature?.invoke() ?: 0L

    internal fun push(target: Target) {
        targets.remove(target)
        targets.add(target)
    }

    internal fun remove(target: Target) {
        targets.remove(target)
    }
}

val LocalProfileScrollController = compositionLocalOf<ProfileScrollTopController?> { null }

/**
 * 协调「我的」页及其全部 2/3/4 级子页面在任意动画、滚动或交互期间驱动底部导航栏与左右悬浮按钮实时折射采样。
 */
class ProfileBackdropCoordinator {
    var drawTick by mutableIntStateOf(0)
        private set
    private val continuousTokens = mutableStateMapOf<Any, Boolean>()
    private var isBurstActive by mutableStateOf(false)
    private var burstDeadlineNanos = 0L

    fun registerContinuous(token: Any) {
        continuousTokens[token] = true
    }

    fun unregisterContinuous(token: Any) {
        if (continuousTokens.remove(token) != null) {
            bump(120L)
        }
    }

    fun bump(durationMs: Long = 900L) {
        val target = System.nanoTime() + durationMs.coerceAtLeast(0L) * 1_000_000L
        if (target > burstDeadlineNanos) burstDeadlineNanos = target
        isBurstActive = true
    }

    fun hasActiveWork(): Boolean = continuousTokens.isNotEmpty() || isBurstActive

    fun onFrame() {
        drawTick++
        if (isBurstActive && System.nanoTime() >= burstDeadlineNanos) {
            isBurstActive = false
        }
    }
}

val LocalProfileBackdropCoordinator = compositionLocalOf<ProfileBackdropCoordinator?> { null }

@Composable
fun RegisterProfileBackdropAnimation(active: Boolean = true) {
    val coordinator = LocalProfileBackdropCoordinator.current ?: return
    val token = remember { Any() }
    DisposableEffect(coordinator, token, active) {
        if (active) {
            coordinator.registerContinuous(token)
            onDispose { coordinator.unregisterContinuous(token) }
        } else {
            onDispose { }
        }
    }
}

@Composable
fun RegisterProfileScrollTarget(listState: LazyListState, active: Boolean = true) {
    val controller = LocalProfileScrollController.current ?: return
    val target = remember(listState) {
        ProfileScrollTopController.Target(
            canScrollUp = {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
            },
            scrollToTop = { listState.scrollToItem(0) },
            isScrolling = { listState.isScrollInProgress },
            scrollSignature = {
                (listState.firstVisibleItemIndex.toLong() shl 32) xor
                    (listState.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
            }
        )
    }
    DisposableEffect(controller, target, active) {
        if (!active) return@DisposableEffect onDispose { }
        controller.push(target)
        onDispose { controller.remove(target) }
    }
}

@Composable
fun RegisterProfileScrollTarget(scrollState: ScrollState, active: Boolean = true) {
    val controller = LocalProfileScrollController.current ?: return
    val target = remember(scrollState) {
        ProfileScrollTopController.Target(
            canScrollUp = { scrollState.value > 8 },
            scrollToTop = { scrollState.scrollTo(0) },
            isScrolling = { scrollState.isScrollInProgress },
            scrollSignature = { scrollState.value.toLong() }
        )
    }
    DisposableEffect(controller, target, active) {
        if (!active) return@DisposableEffect onDispose { }
        controller.push(target)
        onDispose { controller.remove(target) }
    }
}

class HomeScrollNavigation {
    internal var location by mutableStateOf<SongLocation?>(null)
    internal var horizontalRestore by mutableStateOf<Triple<Any, Int, Int>?>(null)
    internal val railStates = mutableStateMapOf<String, LazyListState>()
    internal var sharedHeaderVisible by mutableStateOf(false)
    internal var sharedHeaderAvailable by mutableStateOf(false)
    internal var listTopClearPx by mutableIntStateOf(0)
    internal var listBottomHiddenPx by mutableIntStateOf(0)
    val listAlpha = Animatable(1f)
    /** While true, page-specific chrome below the cover joins the list fade. */
    var contentOnlyJump by mutableStateOf(false)
        internal set

    /** 返回定位落位后的高亮脉冲动画目标（歌曲 ID / 顶部卡片标记 / 瀑布流单卡 ID / 递增触发序号 + 一次性消费防重复脉冲）。 */
    var highlightSongId by mutableStateOf<Long?>(null)
        private set
    var highlightIsHeader by mutableStateOf(false)
        private set
    var highlightQQCard by mutableStateOf<QQHeroCardType?>(null)
        private set
    var highlightCardId by mutableStateOf<String?>(null)
        private set
    var highlightNonce by mutableIntStateOf(0)
        private set
    private var consumedHighlightNonce: Int = 0
    private var highlightIssuedAtMs: Long = 0L

    /** 缓存 QQ「专属乐流」双列瀑布流内各卡片相对于瀑布流顶部的 (topPx, heightPx)，跨详情页进出持久保留。 */
    internal val waterfallCardBounds = HashMap<String, Pair<Int, Int>>()

    fun triggerHighlight(
        songId: Long?,
        isHeader: Boolean = false,
        qqCard: QQHeroCardType? = null,
        cardId: String? = null
    ) {
        if (songId == null && !isHeader && cardId == null) return
        highlightSongId = songId
        highlightIsHeader = isHeader
        highlightQQCard = qqCard
        highlightCardId = cardId
        highlightIssuedAtMs = android.os.SystemClock.elapsedRealtime()
        highlightNonce++
    }

    internal fun consumeHighlight(nonce: Int): Boolean {
        if (nonce <= 0 || nonce <= consumedHighlightNonce) return false
        if (android.os.SystemClock.elapsedRealtime() - highlightIssuedAtMs > 1600L) return false
        consumedHighlightNonce = nonce
        return true
    }

    /** QQ 顶部 5 卡横滑轨道的可见性判定与自动滚回回调。 */
    internal var isQQHeroCardVisible: ((QQHeroCardType) -> Boolean)? = null
    internal var scrollQQHeroToCard: (suspend (QQHeroCardType) -> Unit)? = null

    internal var mountedHome by mutableStateOf<CloudHomeState?>(null)
    internal var mountedSearch by mutableStateOf(false)
    internal var qqHeroScrollState by mutableStateOf<ScrollState?>(null)
    internal var locationResolver: ((Long) -> SongLocation?)? = null
    internal var openLocalPlaylistById: ((Long) -> Unit)? = null
    internal var isLocalPlaylistOpen: ((Long) -> Boolean)? = null

    internal fun parseQQHeroCard(itemKey: Any): QQHeroCardType? {
        val key = itemKey as? String ?: return null
        if (!key.startsWith("qq:hero:")) return null
        return runCatching { QQHeroCardType.valueOf(key.removePrefix("qq:hero:")) }.getOrNull()
    }

    internal fun resolveLocation(songId: Long?): SongLocation? {
        if (songId == null) return null
        val home = mountedHome
        val committed = home?.playingTap?.takeIf { home.isPlaybackOwner && it.songId == songId }
        val cur = committed ?: location?.takeIf {
            it.discoveryAccount == null || (it.discoveryAccount == home?.account?.key && home?.isPlaybackOwner == true)
        }
        if (cur != null && cur.songId == songId && cur.currentSourceIndex != null && cur.fallbackWhenMissing != null) {
            val currentIndex = cur.currentSourceIndex.invoke()
            if (currentIndex < 0) return cur.fallbackWhenMissing.invoke()
            val rows = if (cur.rowHeight > 0) 3 else 1
            val currentColumn = currentIndex / rows
            return cur.copy(
                rowOffset = if (rows == 3) (currentIndex % rows) * cur.rowHeight else 0,
                // A tapped column can be the *second* partially visible column.
                horizontalIndex = if (currentColumn == cur.horizontalItemIndex) cur.horizontalIndex ?: currentColumn else currentColumn,
                horizontalItemIndex = currentColumn,
                horizontalOffset = if (currentColumn == cur.horizontalItemIndex) cur.horizontalOffset else 0
            )
        }
        if (cur != null && cur.songId == songId &&
            (cur.page == 1 || cur.searchViewportAnchor != null || cur.discoveryAccount != null)) {
            return cur
        }
        if (cur != null && cur.songId == songId && cur.page == 0 && cur.isSourceOpen()) {
            return cur
        }
        val resolved = locationResolver?.invoke(songId)
        if (resolved != null) {
            // A visibility probe must not write into snapshot state or replace the last tap.
            return if (cur != null && cur.songId == songId && cur.itemKey == resolved.itemKey) {
                resolved.copy(scrollIndex = cur.scrollIndex, scrollOffset = cur.scrollOffset)
            } else {
                resolved
            }
        }
        if (cur != null && cur.songId == songId) return cur
        return null
    }

    internal fun canRestoreAtTop(target: SongLocation, state: LazyListState): Boolean {
        if (!target.isSourceOpen()) {
            return isHomeListAtTop(target.scrollIndex, target.scrollOffset) || target.itemIndex <= 4
        }
        if (isHomeListAtTop(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) &&
            state.layoutInfo.visibleItemsInfo.isNotEmpty()) {
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.key == target.itemKey } ?: return false
            val top = item.offset + target.rowOffset
            val bottom = if (target.rowHeight > 0) top + target.rowHeight else item.offset + item.size
            return rowVisibilityDirection(top, bottom, layout.viewportStartOffset, layout.viewportEndOffset) == 0
        }
        return isHomeListAtTop(target.scrollIndex, target.scrollOffset) || target.itemIndex <= 4
    }

    internal fun destinationPage(target: SongLocation, currentPage: Int): Int =
        if (target.headerAnchorPx > 0 && sharedHeaderAvailable) currentPage else target.page

    /** -1 is above, 1 below/off-screen, 0 means the playing target is currently visible on screen. */
    internal fun direction(page: Int, songId: Long?, state: LazyListState): Int {
        if (songId == null) return 0
        val target = resolveLocation(songId) ?: return 0
        if (target.songId != songId) return 0
        if (target.headerAnchorPx > 0) {
            if (!target.isSourceOpen()) return 1
            if (!sharedHeaderVisible) return -1
            val qqCard = parseQQHeroCard(target.itemKey)
            if (qqCard != null) {
                val visible = isQQHeroCardVisible?.invoke(qqCard) ?: false
                if (!visible) return 1
            }
            return 0
        }
        if (page != target.page || !target.isSourceOpen()) {
            return 1
        }
        val layout = state.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == target.itemKey }
        if (item != null) {
            val dyn = target.dynamicRowBounds?.invoke()
            val rOff = dyn?.first ?: target.rowOffset
            val rH = dyn?.second ?: target.rowHeight
            val top = item.offset + rOff
            val bottom = if (rH > 0) top + rH else item.offset + item.size
            val topClear = maxOf(layout.viewportStartOffset, listTopClearPx, target.minVisibleTopPx)
            val bottomClear = (layout.viewportEndOffset - listBottomHiddenPx).coerceAtLeast(topClear + 1)
            val visibleTop = maxOf(top, topClear)
            val visibleBottom = minOf(bottom, bottomClear)
            val visibleH = (visibleBottom - visibleTop).coerceAtLeast(0)
            if (target.highlightCardId != null) {
                if (dyn == null || rH <= 0) return 1
                // 露出严格超过 50% 视为已在屏内（只原位放大）；50% 及以下触发淡出淡入返回。
                if (visibleH * 2 <= rH) {
                    val cardCenter = (top + bottom) / 2
                    val viewCenter = (topClear + bottomClear) / 2
                    return if (cardCenter < viewCenter) -1 else 1
                }
                return 0
            }
            val effH = if (rH > 0) rH else item.size
            if (effH > 0 && visibleH * 2 <= effH) {
                val rowCenter = (top + bottom) / 2
                val viewCenter = (topClear + bottomClear) / 2
                return if (rowCenter < viewCenter) -1 else 1
            }
            val column = target.horizontalItemIndex
            val rail = (target.itemKey as? String)?.let { railStates[it] }
            if (column != null && rail != null) {
                val railLayout = rail.layoutInfo
                val visible = if (railLayout.visibleItemsInfo.isEmpty()) {
                    column == rail.firstVisibleItemIndex
                } else {
                    val railItem = railLayout.visibleItemsInfo.firstOrNull { it.index == column }
                    if (railItem == null || railItem.size <= 0) {
                        false
                    } else {
                        val hVis = (minOf(railItem.offset + railItem.size, railLayout.viewportEndOffset) -
                            maxOf(railItem.offset, railLayout.viewportStartOffset)).coerceAtLeast(0)
                        hVis * 2 > railItem.size
                    }
                }
                if (!visible) return 1
            }
            return 0
        }
        val first = layout.visibleItemsInfo.firstOrNull()?.index ?: state.firstVisibleItemIndex
        return if (target.itemIndex < first) -1 else 1
    }
}

/**
 * 导航栏右侧「返回正在播放歌曲」落位后的柔顺单次放大脉冲提示动画（1.0 → peakScale → 1.0）。
 * 通过 [HomeScrollNavigation.consumeHighlight] 保证每次返回定位严格仅放大缩回一次，
 * 杜绝列表复用/切页重载导致的二次放大与欠阻尼回弹抖动。
 */
@Composable
internal fun Modifier.songReturnHighlight(
    scrollNavigation: HomeScrollNavigation?,
    matches: Boolean,
    peakScale: Float = 1.07f
): Modifier {
    if (scrollNavigation == null) return this
    val scale = remember { Animatable(1f) }
    val nonce = scrollNavigation.highlightNonce
    LaunchedEffect(nonce, matches) {
        if (nonce > 0 && matches && scrollNavigation.consumeHighlight(nonce)) {
            scale.animateTo(
                targetValue = peakScale,
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        } else if (!matches && scale.value != 1f) {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
        }
        Unit
    }
    return this.graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}

@Composable
internal fun TrackScrollRail(navigation: HomeScrollNavigation?, key: String?, state: LazyListState) {
    DisposableEffect(navigation, key, state) {
        if (navigation != null && key != null) navigation.railStates[key] = state
        onDispose {
            if (navigation != null && key != null && navigation.railStates[key] === state) navigation.railStates.remove(key)
        }
    }
    val request = navigation?.horizontalRestore
    LaunchedEffect(request, key) {
        if (navigation != null && request != null && request.first == key) {
            state.scrollToItem(request.second.coerceAtLeast(0), request.third.coerceAtLeast(0))
            if (navigation.horizontalRestore == request) navigation.horizontalRestore = null
        }
        Unit
    }
}
