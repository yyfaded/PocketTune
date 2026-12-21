package com.pocket.tune.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.CompositingStrategy
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.pocket.tune.ui.player.styles.PlayerProgressRow
import com.hakim.liquify.effects.blur
import com.hakim.liquify.effects.lens
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import androidx.compose.ui.graphics.toArgb
import com.kyant.shapes.Capsule
import com.pocket.tune.PlayPauseMorphIcon
import com.pocket.tune.R
import com.pocket.tune.SequentialIcon
import com.pocket.tune.ShuffleIcon
import com.pocket.tune.data.db.Song
import com.pocket.tune.player.PlayMode
import com.pocket.tune.player.PlaybackOrderBus
import com.pocket.tune.player.PlaybackWindow
import com.pocket.tune.player.QueueCover
import com.pocket.tune.player.ShufflePlaybackState
import com.pocket.tune.ui.components.AddToPlaylistSheet
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.coverPlaceholderVariant
import com.pocket.tune.ui.components.brandCoverGradient
import com.pocket.tune.ui.components.defaultCoverCount
import com.pocket.tune.ui.components.defaultCoverGradient
import com.pocket.tune.ui.components.decodeCoverBitmap
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.components.rememberCoverAccentColor
import com.pocket.tune.ContainerSourceSpec
import com.pocket.tune.MusicNoteIcon
import com.pocket.tune.ui.components.brandCoverNoteTint
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.ui.player.styles.AppleMusicPlayerPage
import com.pocket.tune.ui.player.styles.FadeThroughSongMeta
import com.pocket.tune.ui.player.styles.HalcyonPlayerPage
import com.pocket.tune.ui.player.styles.ImmersiveLyricsPage
import com.pocket.tune.ui.player.styles.isPortraitHalcyonStyle
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val CoverWallClickEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private const val WallRadius = 4

/** A published shuffle window is a slice of an infinite stream, never a circular queue. */
internal fun boundedShuffleWallStep(center: Int, step: Int, count: Int, radius: Int = WallRadius): Int {
    if (count < radius * 2 + 1) return 0
    return (center + step).coerceIn(radius, count - radius - 1) - center
}

/** Preserve an absolute occurrence, or wait until plan and controller agree on the current one. */
internal fun resolveShuffleWallCenter(
    oldWindow: PlaybackWindow?,
    oldCenter: Int,
    incomingWindow: PlaybackWindow,
    playback: ShufflePlaybackState?,
    controllerSongId: Long?
): Int? {
    val safe = WallRadius..(incomingWindow.ids.lastIndex - WallRadius)
    val carried = oldWindow?.takeIf { it.epoch == incomingWindow.epoch }
        ?.let { it.firstSlot + oldCenter - incomingWindow.firstSlot }
        ?.takeIf { it in safe }
    return carried ?: incomingWindow.playingIndex(playback, controllerSongId).takeIf { it in safe }
}

/** Built only when the controller actually replaces its queue cover list. */
internal class QueueCoverLookup {
    private var source: List<QueueCover>? = null
    val byId = HashMap<Long, QueueCover>()
    val firstIndexById = HashMap<Long, Int>()
    private val positionsById = HashMap<Long, MutableList<Int>>()

    fun update(covers: List<QueueCover>) {
        if (source === covers) return
        source = covers
        byId.clear()
        firstIndexById.clear()
        positionsById.clear()
        covers.forEachIndexed { index, cover ->
            byId[cover.songId] = cover
            val first = firstIndexById[cover.songId]
            if (first == null) firstIndexById[cover.songId] = index
            else positionsById.getOrPut(cover.songId) { arrayListOf(first) }.add(index)
        }
    }

    fun nearestIndex(songId: Long?, near: Int): Int {
        if (songId == null) return -1
        val positions = positionsById[songId] ?: return firstIndexById[songId] ?: -1
        val found = positions.binarySearch(near)
        if (found >= 0) return positions[found]
        val right = -found - 1
        val before = positions.getOrNull(right - 1)
        val after = positions.getOrNull(right)
        return when {
            before == null -> after ?: -1
            after == null -> before
            near - before <= after - near -> before
            else -> after
        }
    }
}

/** Round half slots symmetrically so forward and backward layer changes happen on the same frame. */
private fun roundWallSlot(value: Float): Int =
    if (value >= 0f) floor(value + 0.5f).toInt() else ceil(value - 0.5f).toInt()

@Composable
private fun ReorderingCover(
    path: String?,
    previous: QueueCover?,
    blend: State<Float>,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    placeholderIcon: (@Composable () -> Unit)? = null,
    /** 没有封面时的默认款式（0..5）：封面墙上每张卡各不相同。 */
    placeholderVariant: Int = 0,
    /** 占位封面里音符的大小（用户要求播放页封面墙放大到 48dp）。 */
    noteSize: Dp = 20.dp
) {
    Box(modifier) {
        if (previous != null && previous.artworkPath != path) {
            CoverImage(
                previous.artworkPath,
                Modifier.fillMaxSize(),
                corner = corner,
                animateSwitch = false,
                placeholderIcon = placeholderIcon,
                placeholderVariant = placeholderVariant,
                noteSize = noteSize
            )
        }
        CoverImage(
            path,
            Modifier.fillMaxSize().graphicsLayer {
                alpha = if (previous != null && previous.artworkPath != path) blend.value else 1f
            },
            corner = corner,
            animateSwitch = false,
            placeholderIcon = placeholderIcon,
            placeholderVariant = placeholderVariant,
            noteSize = noteSize
        )
    }
}

/**
 * ★★★ 播放页「封面墙」五张封面的参数总表（唯一真源）★★★
 *
 * **想改五张封面的大小 / 位置 / 角度 / 透明度 / 圆角，只改下面 `covers` 这张表。**
 *
 * 五张按"离当前播放那首几格"编号，[Cover.off] 就是编号：
 *
 * ```
 *      -2          -1            0            +1          +2
 *   （最左）    （左边）     （正中间）     （右边）    （最右）
 * ```
 *
 * 每一行能单独调（字段含义见 [Cover] 的注释）：
 * - [Cover.xFactor]  横向位置（屏宽倍数，0 = 正中，负 = 往左）
 * - [Cover.yDp]      往下沉多少 dp（越大越靠下）
 * - [Cover.scale]    大小倍数（1f = 原始大小）
 * - [Cover.rotation] 角度（正 = 顺时针）
 * - [Cover.alpha]    透明度
 * - [Cover.cornerDp] 圆角
 *
 * ⚠️ 动画原理（改了不要慌）：每张封面的实时位置 p = 它自己的编号 + 手指/动画位移，
 *    上面这些参数是通过 **按 p 在表里线性插值** 取出来的 ——
 *    所以你在表里改一个数，**静止观感和"滑一格"的全过程会一起变**，不用另外找动画代码。
 *    也正因为按 p 插值，切歌那一帧"内容挪一格 + 位移挪一格"正好抵消，画面是无缝的。
 */
object CoverWallSpec {

    /** 一张封面的全部可调参数。 */
    data class Cover(
        /** 位置编号：-2 / -1 / 0 / +1 / +2。**别改**，它要和 `covers` 的顺序对应。 */
        val off: Int,
        /** 横向位置 = 屏幕宽度 × 这个数。0 = 正中间，负 = 往左，正 = 往右。 */
        val xFactor: Float,
        /** 纵向下沉：从顶部基准往下多少 dp（越大越靠下）。 */
        val yDp: Float,
        /** 大小倍数：1f = 原始大小（原始尺寸 = 屏宽 × [sizeFactor]）。 */
        val scale: Float,
        /** 角度：正数 = 顺时针倾斜。 */
        val rotation: Float,
        /** 透明度：1f = 完全不透明。 */
        val alpha: Float,
        /** 圆角（dp）。 */
        val cornerDp: Float
    )

    /** 原始封面尺寸 = 屏宽 × 这个数（想整体变大变小就改它）。 */
    const val sizeFactor = 0.38f

    /** 封面墙容器高度 = 屏宽 × 这个数（太矮会把下面的歌名挤走）。 */
    const val wallHeightFactor = 0.84f

    /**
     * 封面的参数表（**7 行**）。中间 5 行 = 看得见的那五张（-2 上上一首 / -1 上一首 /
     * 0 当前播放 / +1 下一首 / +2 下下一首）；
     * 最外面的 **-3 / +3 两行是切歌动画专用的"隐形位"**（透明度 0）：
     * 滑向下一首时，最左那张顺着滑到 -3、边滑边淡出消失；新的"下下一首"从 +3 滑进来、
     * 边滑边淡入 —— 就是这两行在演。**别删这两行**，但可以像其他行一样调它们的参数。
     *
     * 当前值：透明度按用户定的 **100% / 95% / 80%**（第一层 100、第二层 95、第三层 80，
     * 2026-10-04 从 100/85/70 调高：1/5 号 0.80、2/4 号 0.95）。
     * 倾斜方向：**朝外**（扇形向外张开）—— 左边几张的 rotation 是负数、右边是正数；
     *   想换成"朝内"就把两侧 rotation 的正负号反过来。
     * 纵向下沉：第二层 38dp、第三层 76dp（用户要求"第二三层往上收一点"，原来是 46 / 92）。
     * 调参示例：想更铺开 → 加大两侧的 |xFactor|；想更斜 → 加大 |rotation|；想更淡 → 减小 alpha。
     */
    val covers = listOf(
        // 隐藏位（-3）：按"1 号 → 2 号 → 中心"这条弧线的斜率继续往外延伸，
        //   这样切歌时最外那张滑出/滑入的轨迹是连续的（它平时 alpha=0 看不见）。
        Cover(off = -3, xFactor = -0.57f, yDp = 80f, scale = 0.47f, rotation = -20f, alpha = 0.00f, cornerDp = 26f),
        // 1 号 · 最左（用户 2026-10-03 手调：x -0.34→-0.40、yDp 76→…→55、scale 0.72→0.57、
        //   角度再往外一点：-12° → -16°）
        Cover(off = -2, xFactor = -0.40f, yDp = 55f, scale = 0.57f, rotation = -16f, alpha = 0.80f, cornerDp = 26f),
        // 2 号 · 左边（用户手调：xFactor -0.17→-0.23、yDp 38→30→25、scale 0.86→0.80→0.84→0.78）
        Cover(off = -1, xFactor = -0.23f, yDp = 25f, scale = 0.78f, rotation = -6f, alpha = 0.95f, cornerDp = 26f),
        // 3 号 · 正中间 = 当前播放（用户 2026-10-05：整体下移 3px，yDp 3→4；
        //  0.9.72 再下移 2px，yDp 4→4.67，底边 740→742px）
        Cover(off = 0, xFactor = 0.00f, yDp = 4.67f, scale = 1.00f, rotation = 0f, alpha = 1.00f, cornerDp = 26f),
        // 4 号 · 右边 = **2 号的镜像**（2 号 yDp 25 / scale 0.78 → 这里照抄，xFactor/rotation 取正号）
        Cover(off = +1, xFactor = 0.23f, yDp = 25f, scale = 0.78f, rotation = 6f, alpha = 0.95f, cornerDp = 26f),
        // 5 号 · 最右 = **1 号的镜像**（1 号 x -0.40 / yDp 55 / scale 0.57 / rotation -16°
        //   → 这里 +0.40 / 55 / 0.57 / +16°）
        Cover(off = +2, xFactor = 0.40f, yDp = 55f, scale = 0.57f, rotation = 16f, alpha = 0.80f, cornerDp = 26f),
        // 隐藏位（+3）= -3 的镜像
        Cover(off = +3, xFactor = 0.57f, yDp = 80f, scale = 0.47f, rotation = 20f, alpha = 0.00f, cornerDp = 26f)
    )

    /**
     * 绘制顺序（**层级**）：越靠后画的越在上面。
     * 现在 = 两个隐形位（最下）→ 最外两张 → 相邻两张 → 中间的当前封面最后画（所以在最上层）。
     * （实际层级由 zIndex = -|p| 动态决定，这里只是同 zIndex 时的兜底顺序。）
     */
    val drawOrder = listOf(-4, 4, -3, 3, -2, 2, -1, 1, 0)

    /**
     * 整排封面**整体往下挪**多少 dp（用户要求"这五张 + 隐藏的那几张，整体都往下移一点点"）。
     * 只改这一个数，七张一起动、相对关系不变。
     */
    const val baseYDp = 34f

    /** "一格"的名义横向距离（屏宽倍数）：手指位移换算成"格"、以及切歌滑一格的距离。 */
    val stepFactor: Float
        get() = abs(covers[3].xFactor - covers[2].xFactor)

    // ---- 下面是把表转成数组 + 按 p 插值取值，**不用手改**（数组长度跟表的行数走） ----
    private val xs = FloatArray(covers.size) { covers[it].xFactor }
    private val ys = FloatArray(covers.size) { covers[it].yDp }
    private val ss = FloatArray(covers.size) { covers[it].scale }
    private val rs = FloatArray(covers.size) { covers[it].rotation }
    private val alphas = FloatArray(covers.size) { covers[it].alpha }
    private val corners = FloatArray(covers.size) { covers[it].cornerDp }

    /** Monotone cubic interpolation keeps speed continuous at the middle card and slot seams. */
    private fun at(p: Float, v: FloatArray): Float {
        val t = (p + 3f).coerceIn(0f, 6f)
        val i = if (t >= 6f) 5 else t.toInt()
        val f = t - i
        fun slope(index: Int): Float {
            if (index == 0 || index == v.lastIndex) return 0f
            val left = v[index] - v[index - 1]
            val right = v[index + 1] - v[index]
            return if (left * right <= 0f) 0f else 2f * left * right / (left + right)
        }
        val f2 = f * f
        val f3 = f2 * f
        return (2f * f3 - 3f * f2 + 1f) * v[i] +
            (f3 - 2f * f2 + f) * slope(i) +
            (-2f * f3 + 3f * f2) * v[i + 1] +
            (f3 - f2) * slope(i + 1)
    }

    fun xAt(p: Float) = at(p, xs)
    fun yAt(p: Float) = at(p, ys)
    fun scaleAt(p: Float) = at(p, ss)
    fun rotationAt(p: Float) = at(p, rs)
    fun alphaAt(p: Float) = at(p, alphas)
    fun cornerAt(p: Float) = at(p, corners)

    /** 某一格静止时的圆角（给描边用；描边不参与逐帧插值）。 */
    fun cornerOf(off: Int): Float = covers.firstOrNull { it.off == off }?.cornerDp ?: 26f
}

/**
 * 双击暂停分界线 —— **用户 2026-10-05 定义的折线**（不是直线也不是弧线）。
 *
 * 基于模拟器实测的五张卡最低点（px，1080×2340，density=3）：
 *   1/5号卡最低点 833、2/4号卡最低点 774、3号卡底边（下移 3px + 2px 后）742。
 * 分界线 y = 最低点 + 余量：
 *   1/5号线 = 843（833+10）、2/4号线 = 779（774+5）、3号线 = 747（742+5）。
 *
 * 形状（从左到右，右侧沿对称轴 x=540 镜像）：
 *   - 1号线（水平）：屏幕左缘 → 2号卡左缘 x=116，y=843
 *   - 斜线：2号线左端 (116,779) 向右下连到 1号线右端 (253,843)
 *   - 2号线（水平）：y=779
 *   - 斜线：3号线左端 (335,745) 向右下连到 2号线右端 (467,779)
 *   - 3号线（水平）：y=745，过对称轴后镜像到 4/5 号
 *
 * 每段 = (xStartNorm, yStartDp, xEndNorm, yEndDp)：
 *   xNorm = x ÷ 屏宽（0~0.5，>0.5 自动镜像）；yDp = 分界线相对封面墙顶部的 dp 下沉量。
 *   （px → dp 换算：(yPx − 216px) ÷ 3）
 */
private class PauseSeg(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

private val pauseBoundaryShape = listOf(
    // 1号线（水平 y=843px → 209.0dp）：屏幕左缘 → 2号卡左缘
    PauseSeg(0.000f, 209.0f, 0.107f, 209.0f),
    // 斜线：2号线左端 (116,779 → 187.7dp) → 1号线右端 (253,843 → 209.0dp)
    PauseSeg(0.107f, 187.7f, 0.234f, 209.0f),
    // 2号线（水平 y=779px → 187.7dp）
    PauseSeg(0.234f, 187.7f, 0.310f, 187.7f),
    // 斜线：3号线左端 (335,747 → 177.0dp) → 2号线右端 (467,779 → 187.7dp)
    PauseSeg(0.310f, 177.0f, 0.432f, 187.7f),
    // 3号线（水平 y=747px → 177.0dp，3号卡下移 2px 后跟随），延伸到对称轴 x=0.5
    PauseSeg(0.432f, 177.0f, 0.500f, 177.0f),
)

/** 分界线 y（相对墙顶 dp）：xNorm 0~1，右侧自动镜像到左半，按段线性插值。 */
private fun pauseBoundaryY(xNorm: Float): Float {
    val xn = (if (xNorm > 0.5f) 1f - xNorm else xNorm).coerceIn(0f, 0.5f)
    val seg = pauseBoundaryShape.firstOrNull { xn >= it.x0 && xn <= it.x1 } ?: pauseBoundaryShape.last()
    val denom = seg.x1 - seg.x0
    val t = if (denom != 0f) ((xn - seg.x0) / denom).coerceIn(0f, 1f) else 0f
    return seg.y0 + (seg.y1 - seg.y0) * t
}

/** 模式切换/随机常驻的固定模糊半径（kernel 恒定，只动透明度 —— 见 modeBlur）。 */
private val ModeBlurRadius = 22.dp

/** Only an interrupted startup should trigger the legacy crash recovery on next launch. */
@Composable
private fun PlayerStyleStartupGuard(key: String) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val prefs = remember(context) { context.getSharedPreferences("pocket_tune_state", android.content.Context.MODE_PRIVATE) }
    DisposableEffect(prefs, lifecycle, key) {
        prefs.edit().putBoolean(key, true).apply()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) prefs.edit().putBoolean(key, false).apply()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            prefs.edit().putBoolean(key, false).apply()
        }
    }
    LaunchedEffect(prefs, key) {
        delay(3000)
        prefs.edit().putBoolean(key, false).apply()
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    kotlinx.coroutines.ExperimentalCoroutinesApi::class
)
@Composable
fun PlayerScreen(
    appearance: com.pocket.tune.data.repo.AppAppearanceSettings = com.pocket.tune.data.repo.AppAppearanceSettings(),
    onClose: () -> Unit,
    onOpenEdit: (Long) -> Unit,
    transitionProgress: Float = 1f,
    entranceProgress: Float = 1f,
    // 背景层自己的透明度（0→1 进场、1→0 退场）。页面内容与背景是两条独立时间线：
    // 内容用 entranceProgress（先等首页 UI 让位再淡淡出现），背景用这个。
    backgroundProgress: Float = entranceProgress,
    /**
     * 空库时"当前这张默认封面"的款号（0..defaultCoverCount-1），由首页封面轨报上来。
     *
     * 用户 2026-10-30：首页拨到哪张默认封面，进播放页正中那张就得是同一张，
     * 氛围背景也要按它取色。旧版这里恒等于"墙的中心下标"，永远是 0 号品牌渐变。
     */
    defaultCoverVariant: Int = 0,
    onDefaultCoverChanged: (Int) -> Unit = {},
    sourceSpec: ContainerSourceSpec? = null,
    bottomBadgeBounds: Rect? = null,
    isClosing: Boolean = false,
    homeContentBackdrop: com.hakim.liquify.backdrops.LayerBackdrop? = null,
    previewOnly: Boolean = false,
    cloudPlaylists: List<com.pocket.tune.auth.RemotePlaylist> = emptyList(),
    cloudUserId: String? = null,
    previewState: com.pocket.tune.player.PlayerState? = null,
    onStylePickerOpaqueChanged: (Boolean) -> Unit = {}
) {
    val vm: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)
    val storedPlayerStyle by vm.playerStyle.collectAsStateWithLifecycle()
    // Never compose a placeholder player while the saved choice is still loading.
    if (!previewOnly && storedPlayerStyle == null) return
    val playerStyle = if (previewOnly) PlayerStyleClassic else requireNotNull(storedPlayerStyle)
    // 用户 2026-11-02：去掉 remember(defaultCoverVariant) 的 key —— 款号只在进页那一刻
    // 采纳首页报来的值，此后以本页会话为准。带 key 时，播放页开着期间首页封面轨若因
    // 队列到位重新上报款号（首页常驻组合、只是被盖住），会把本页正中的款号当场顶掉：
    // 封面墙五张卡的花色与背景一起跳变，循环顺序也就"乱"了。播放页关闭即整页销毁，
    // 下次进来自然重新采纳最新值，进页取值行为不受影响。
    var currentDefaultVariant by remember { mutableIntStateOf(defaultCoverVariant) }
    val cs = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val latestReduceMotion by rememberUpdatedState(reduceMotion)
    val appContext = LocalContext.current.applicationContext

    val state = previewState ?: vm.state.collectAsStateWithLifecycle().value
    // Long-lived effects below can outlive many recompositions. Keep their playback
    // checks pointed at the newest controller state, especially while a shuffle cycle
    // publishes its new order just before ExoPlayer transitions to the next song.
    val latestPlaybackState by rememberUpdatedState(state)
    val song by vm.song.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    // 0.9.122：顶栏三角按钮切歌单需要的"当前歌所属歌单 id"。
    val currentPlaylistId by vm.currentPlaylistId.collectAsStateWithLifecycle()
    val playlistName by vm.playlistName.collectAsStateWithLifecycle()
    val queueTitle by vm.queueTitle.collectAsStateWithLifecycle()
    val actionBusy by vm.actionBusy.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    // ---- 进入播放页（2026-11-07 用户铁律：全局播放/暂停状态一致性） ----
    // 首页暂停时进入播放页必须依然保持暂停 —— 旧版这里有一个「队列在就绪后自动起播」
    // 的 LaunchedEffect（autoPlayOnOpen 开关 + positionMs < 1000 判定），会在首页暂停、
    // 队列刚装载就停在第 0 秒这两种情况下，把用户没有点播放的歌自己响起来。
    // 现在进页只刷新状态，绝不代用户按播放；起播只能来自用户主动点击播放键。
    LaunchedEffect(previewOnly) {
        if (!previewOnly) vm.refreshState()
    }

    val dominant = rememberCoverAccentColor(state.artworkPath, cs.primaryContainer)
    var showAddTo by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showMenuInfo by remember { mutableStateOf(false) }
    var showMenuPlaylists by remember { mutableStateOf(false) }
    val playerMenuDialog: @Composable androidx.compose.foundation.layout.BoxScope.(com.hakim.liquify.Backdrop, PlayerDialogProgress) -> Unit = { backdrop, dialogProgress ->
        if (showMenuInfo) {
            val remoteEntry = remember(song?.id, com.pocket.tune.data.repo.RemotePlayStore.version) {
                if ((song?.id ?: 0L) < 0) com.pocket.tune.data.repo.RemotePlayStore.entries(appContext)
                    .firstOrNull { it.displayId == song?.id } else null
            }
            val count = if ((song?.id ?: 0L) < 0) remoteEntry?.count else song?.playCount
            val duration = (state.durationMs.takeIf { it > 0 } ?: song?.durationMs ?: 0L) / 1000L
            PlayerActionDialog("歌曲信息", appearance.glassMaterialMode, backdrop, { showMenuInfo = false }, dialogProgress) { dismiss ->
                val details = buildList {
                    add("歌曲：${state.title.ifBlank { song?.title ?: "未知" }}")
                    add("歌手：${state.artist.ifBlank { song?.artist?.ifBlank { "未知" } ?: "未知" }}")
                    add("时长：${duration / 60}:${(duration % 60).toString().padStart(2, '0')}")
                    add("播放次数：${count?.toString() ?: "暂无记录"}")
                    remoteEntry?.song?.album?.takeIf { it.isNotBlank() }?.let { add("专辑：$it") }
                }
                Text(details.joinToString("\n"),
                    Modifier.padding(start = 30.dp, top = 6.dp, end = 30.dp, bottom = 20.dp),
                    style = playerDialogTextStyle(MaterialTheme.typography.bodyMedium).copy(fontSize = 15.sp, lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                PlayerDialogActions(onCancel = dismiss, onConfirm = dismiss, confirmText = "完成")
            }
        }
        if (showMenuPlaylists) {
            val effectiveCloudUserId = remember(cloudUserId) {
                cloudUserId ?: runCatching {
                    com.pocket.tune.auth.AccountStorage(appContext).getAllAccounts().values.firstOrNull()?.userId
                }.getOrNull()
            }
            val effectiveCloudPlaylists = remember(cloudPlaylists, effectiveCloudUserId) {
                if (cloudPlaylists.isNotEmpty()) cloudPlaylists
                else if (effectiveCloudUserId.isNullOrBlank()) emptyList()
                else runCatching {
                    val safeDir = java.io.File(appContext.filesDir, "cloud_ui_cache")
                    val files = safeDir.listFiles { _, name -> name.startsWith("playlists_") && name.endsWith(".json") }
                    files.orEmpty().flatMap { f ->
                        val arr = org.json.JSONArray(f.readText())
                        (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            com.pocket.tune.auth.RemotePlaylist(
                                platform = com.pocket.tune.auth.MusicPlatform.fromId(o.optString("platform", "kugou")),
                                playlistId = o.optString("id"),
                                collectionId = o.optString("cid").takeIf { it.isNotEmpty() },
                                name = o.optString("name"),
                                coverUrl = o.optString("cover").takeIf { it.isNotEmpty() },
                                songCount = o.optInt("count"),
                                playCount = o.optLong("play"),
                                description = o.optString("desc"),
                                creatorNickname = o.optString("creator"),
                                isFavoriteList = o.optBoolean("fav")
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }
            var defaultId by remember { mutableStateOf<Long?>(null) }
            LaunchedEffect(Unit) { defaultId = vm.defaultPlaylistId() }
            PlayerAddToPlaylistsDialog(
                playlists = playlists,
                cloudPlaylists = effectiveCloudPlaylists,
                cloudUserId = effectiveCloudUserId,
                defaultPlaylistId = defaultId,
                uiMaterialMode = appearance.glassMaterialMode,
                backdrop = backdrop,
                progress = dialogProgress,
                busy = actionBusy,
                canAdd = song != null,
                error = actionError ?: if (song == null) "没有正在播放的歌曲" else null,
                onDismiss = { showMenuPlaylists = false },
                onAdd = { localIds, cloudKeys, onDone ->
                    val current = song
                    if (current != null) {
                        if (localIds.isNotEmpty()) {
                            vm.addToPlaylists(localIds, current.id) {
                                if (cloudKeys.isNotEmpty()) {
                                    val prefs = appContext.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
                                    val edit = prefs.edit()
                                    cloudKeys.forEach { key ->
                                        edit.putStringSet(key, prefs.getStringSet(key, emptySet()).orEmpty() + current.id.toString())
                                    }
                                    edit.apply()
                                }
                                val count = localIds.size + cloudKeys.size
                                Toast.makeText(appContext, "已加入 ${count} 个歌单", Toast.LENGTH_SHORT).show()
                                onDone()
                            }
                        } else if (cloudKeys.isNotEmpty()) {
                            vm.addToPlaylist(defaultId ?: 1L, current.id) {
                                val prefs = appContext.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
                                val edit = prefs.edit()
                                cloudKeys.forEach { key ->
                                    edit.putStringSet(key, prefs.getStringSet(key, emptySet()).orEmpty() + current.id.toString())
                                }
                                edit.apply()
                                val count = cloudKeys.size
                                Toast.makeText(appContext, "已加入 ${count} 个歌单", Toast.LENGTH_SHORT).show()
                                onDone()
                            }
                        }
                    }
                }
            )
        }
    }

    // ---- 播放器样式（0 经典封面墙 / 1 竖屏视频版）+ 样式选择页 ----
    var displayedPlayerStyle by remember { mutableIntStateOf(playerStyle) }
    var pendingPlayerStyle by remember { mutableStateOf<Int?>(null) }
    val latestRequestedStyle by rememberUpdatedState(pendingPlayerStyle ?: playerStyle)
    val confirmPlayerStyle: (Int) -> Unit = { style ->
        pendingPlayerStyle = style
        vm.setPlayerStyle(style)
    }
    LaunchedEffect(playerStyle) {
        if (pendingPlayerStyle == playerStyle) pendingPlayerStyle = null
    }
    val videoSize by vm.videoSize.collectAsStateWithLifecycle()
    var showStylePage by remember { mutableStateOf(false) }
    val styleVideoOutput = remember(vm) { StylePreviewVideoOutput(vm::attachVideoOutput) }
    val playerVideoOwner = remember(displayedPlayerStyle) { Any() }
    val attachPlayerVideo: (android.view.TextureView?) -> Unit = {
        styleVideoOutput.setPlayerView(playerVideoOwner, it)
    }
    SideEffect { styleVideoOutput.setPreviewVisible(showStylePage && !previewOnly) }
    // 样式页的滚动位置提到这一层：换样式会让 PlayerScreen 走进另一个分支，
    // 样式页在组合树里的位置一变，它内部的 rememberScrollState 就会被重建 → 跳回顶部。
    val stylePickerScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    // 用户 2026-10-31（本轮）：进「播放器样式」页不再瞬间跳页，编排完全照搬
    // MainActivity.openPlayerAction「首页 → 播放页」的定稿时间线：
    //   ① 本页 UI 180ms 淡淡消失（= homeUiAlpha 的 180ms、FastOutSlowIn、纯 alpha 无位移）；
    //   ② 等满 180ms 后样式页内容 260ms 淡淡出现（= playerTransition 的 260ms；
    //      内容层沿用同一套 (x-0.28)/0.72 晚起映射，见 PlayerStylePickerPage.reveal）。
    // 背景三层（本页静止模糊封面 / 根层流光 / 绚丽歌词）**不参与**：样式页透明地盖在
    // 背景上，歌曲自动切下一首时背景照常按既有链路交叉淡切，样式页不管这件事。
    // styleHide = 本页 UI 的「消失度」（1 = 全消失）；styleReveal = 样式页内容「出现度」。
    // 关闭方向对称：样式页内容 180ms 淡出，等满 180ms 后本页 UI 260ms 淡回。
    val styleHide = remember { Animatable(if (showStylePage) 1f else 0f) }
    val styleReveal = remember { Animatable(if (showStylePage) 1f else 0f) }
    LaunchedEffect(showStylePage, if (showStylePage) null else latestRequestedStyle) {
        if (showStylePage) {
            launch { styleHide.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
            styleReveal.snapTo(0f)
            delay(180)
            styleReveal.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        } else if (styleHide.value > 0f || styleReveal.value > 0f || displayedPlayerStyle != latestRequestedStyle) {
            // Finish hiding the picker and keep the outgoing player fully invisible.
            // Commit the confirmed selection before starting the player's entrance animation.
            styleReveal.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            styleHide.snapTo(1f)
            displayedPlayerStyle = latestRequestedStyle
            // Let the new branch compose and measure while alpha is still zero.
            withFrameNanos { }
            withFrameNanos { }
            styleHide.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        }
    }
    val pickerOpaque = !previewOnly && showStylePage && styleReveal.value >= 0.999f && styleHide.value >= 0.999f
    if (!previewOnly) {
        LaunchedEffect(pickerOpaque) {
            onStylePickerOpaqueChanged(pickerOpaque)
        }
        DisposableEffect(Unit) {
            onDispose { onStylePickerOpaqueChanged(false) }
        }
    }

    // Let Android rotate the window as well as the player, so system gestures follow
    // the visible landscape edges. The picker and the home screen stay portrait.
    val landscapeStyleActive = isLandscapePlayerStyle(displayedPlayerStyle)
    val orientationView = LocalView.current
    LaunchedEffect(landscapeStyleActive, showStylePage, isClosing) {
        if (previewOnly) return@LaunchedEffect
        val act = orientationView.context as? Activity ?: return@LaunchedEffect
        val landscapeWindow = landscapeStyleActive && !showStylePage && !isClosing
        val target = if (landscapeWindow) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (act.requestedOrientation != target) {
            // Wait for the outgoing home/player UI to fade before resizing its window.
            if (landscapeWindow) {
                // A selected new style is committed only after the picker fades out.
                snapshotFlow { styleReveal.value <= 0.001f && displayedPlayerStyle == latestRequestedStyle }
                    .first { it }
                delay(60)
            } else if (isClosing) delay(110)
        }
        if (act.requestedOrientation != target) act.requestedOrientation = target
        val insetsController = androidx.core.view.WindowCompat.getInsetsController(act.window, act.window.decorView)
        if (landscapeStyleActive && !showStylePage && !isClosing) {
            insetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            // Keep the navigation gesture area active for an ordinary bottom-edge Home
            // swipe; the status bar remains transient and can be revealed from the top.
            insetsController.show(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
            insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        } else {
            insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    if (!previewOnly) DisposableEffect(orientationView) {
        onDispose {
            val act = orientationView.context as? Activity
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            act?.let {
                val insetsController = androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView)
                insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // ---- 沉浸式：隐藏系统导航条，让渐变与律动条铺到屏幕最底，消除底部"分隔杆" ----
    val rootView = LocalView.current
    val activity = rootView.context as? Activity
    if (!previewOnly) DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, rootView) }
        controller?.hide(WindowInsetsCompat.Type.navigationBars())
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller?.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    BackHandler(enabled = !previewOnly) { onClose() }

    // ---- 横屏播放器样式（2–8） ----
    // 背景层在 LandscapePlayerHost 内部自绘（跟随播放器三档背景），不参与样式选择页转场的
    // 淡出；内容层沿用竖屏进退场与样式页的淡出。横屏时窗口和内容一起旋转。
    if (isLandscapePlayerStyle(displayedPlayerStyle)) {
        // 自检 2026-10-31：MV 样式同样给 ExoPlayer 挂 TextureView，与视频样式同类的原生
        // 崩溃风险 —— 复用同一条安全网标记：进程死在 MV 里（正常离开会清标记），下次
        // 启动 PocketTuneApp 自动退回经典样式，不把用户锁死在「进播放页就崩」的死循环里。
        if (displayedPlayerStyle == PlayerStyleMusicVideo) {
            PlayerStyleStartupGuard("video_style_pending")
        }
        if (displayedPlayerStyle == PlayerStyleCoverFlow) {
            PlayerStyleStartupGuard("cover_flow_style_pending")
        }
        Box(Modifier.fillMaxSize()) {
            LandscapePlayerViewport(onBack = if (showStylePage || isClosing) null else onClose) {
                val landscapeBackdrop = rememberLayerBackdrop()
                val rawAlpha = if (isClosing) ((entranceProgress - 0.28f) / 0.72f).coerceIn(0f, 1f) else entranceProgress.coerceIn(0f, 1f)
                LandscapePlayerHost(
                    backgroundBackdrop = landscapeBackdrop,
                    style = displayedPlayerStyle,
                    state = state,
                    appearance = appearance,
                    vm = vm,
                    videoSize = videoSize,
                    onClose = onClose,
                    onOpenStylePage = { showStylePage = true },
                    contentAlpha = rawAlpha * (1f - styleHide.value).coerceIn(0f, 1f),
                    backgroundProgress = backgroundProgress,
                    defaultCoverVariant = currentDefaultVariant,
                    onAttachVideo = attachPlayerVideo,
                    backgroundPaused = pickerOpaque
                )
            }
            if (showStylePage || styleReveal.value > 0f) {
                PlayerStylePickerPage(
                    current = playerStyle,
                    reveal = styleReveal.value,
                    scrollState = stylePickerScroll,
                    state = state, vm = vm, videoSize = videoSize, appearance = appearance,
                    defaultCoverVariant = currentDefaultVariant, playlistName = playlistName,
                    queueTitle = queueTitle, onAttachPreviewVideo = styleVideoOutput::setPreviewView,
                    onBack = { showStylePage = false },
                    onConfirm = confirmPlayerStyle
                )
            }
        }
        return
    }

    val playerControlsBackdrop = rememberLayerBackdrop()

    // 播放提示弹窗控制：3秒冷却、持续1秒、防快速重复连击、退出/收起立即清除
    var activeToast by remember { mutableStateOf<Toast?>(null) }
    var lastToastTime by remember { mutableLongStateOf(0L) }
    var toastJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            toastJob?.cancel()
            activeToast?.cancel()
            activeToast = null
        }
    }

    LaunchedEffect(transitionProgress) {
        if (transitionProgress < 0.1f) {
            toastJob?.cancel()
            activeToast?.cancel()
            activeToast = null
        }
    }

    // ---- 封面墙：左右滑动 / 点击切换 ----
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val threshold = with(density) { 88.dp.toPx() }
    // 一格 = 相邻两张封面的横向间距（读 CoverWallSpec 表里的"一格"值）。
    // 切歌动效"滑一格"、手指位移换算成"格"，用的都是它。
    val spacing = with(density) { (config.screenWidthDp * CoverWallSpec.stepFactor).dp.toPx() }
    // Drag settle easing; click-to-switch uses one continuous trajectory below.
    val switchSpec = tween<Float>(durationMillis = 120, easing = LinearEasing)
    // 一次手势/动画只允许一个进行中，避免快速滑动时累积跳歌
    var switching by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    // 自己发出的切歌命令是否还在路上（动画结束并提交前 = true）—— 播放器状态验证用它跳过，
    // 避免"命令还没生效、播放器状态先变"被误判成外部跳歌（2026-10-04 架构重写）。
    var visualPending by remember { mutableStateOf(false) }
    // 切歌动画串行锁（2026-10-06）：点卡 / 甩动 / 拖动落位共用一把 Mutex，绝不允许两个
    // 切歌动画同时驱动 coverOffset。旧版用 `while (switching) delay(16)` 自旋 + 先查后置
    // 的非原子判断，两个协程可以同时过闸；而 Animatable 的互斥抢占会把先到的动画**连同
    // 其协程**以取消异常杀掉 —— 左手点卡右手切模式的暴力测试就是这么把点击队列协程
    // 弄死的（点卡从此永久没反应）。
    val slideMutex = remember { Mutex() }

    // ---- 封面墙的数据（排列跟播放模式走）----
    // - 顺序：时间线原序（墙的左右 = 播放方向的上一首/下一首）
    // - 单曲循环：跟顺序一样的时间线原序 —— 当前这首播完由服务端 REPEAT_MODE_ONE 原地重播，
    //   封面墙/背景完全不动；手动上一首/下一首仍沿队列走（2026-10-04 倒序播放已删除）。
    // - 随机：按服务广播的【真实相邻播放顺序】摆 —— 模糊卡片上的"下一首"就是真下一首，
    //   不会出现"点红色的下一首、放出来的却是别的"（2026-10-04 反馈）。
    //   总线还没就绪（服务刚起/队列没恢复完）时退回时间线序，反正有模糊遮着。
    val shufflePlayback by PlaybackOrderBus.shuffle.collectAsStateWithLifecycle()
    val appliedMode by PlaybackOrderBus.appliedMode.collectAsStateWithLifecycle()
    // The icon changes optimistically, but the wall must wait for the service to install the
    // matching shuffle plan. Otherwise rapid mode taps can pair a new mode with an old window.
    val modeReady = state.modeRequestId == 0L ||
        (appliedMode?.requestId == state.modeRequestId && appliedMode?.mode == state.mode &&
            (state.mode != PlayMode.SHUFFLE ||
                shufflePlayback?.window?.epoch == appliedMode?.shuffleEpoch))
    val latestModeReady by rememberUpdatedState(modeReady)
    val latestShufflePlayback by rememberUpdatedState(shufflePlayback)
    val queueLookup = remember { QueueCoverLookup() }
    queueLookup.update(state.queueCovers)
    val effectiveWindow = shufflePlayback?.window?.takeIf {
        modeReady && state.mode == PlayMode.SHUFFLE && queueLookup.byId.size > 1 &&
            it.ids.size >= WallRadius * 2 + 1 && it.ids.all(queueLookup.byId::containsKey)
    }
    val latestEffectiveWindow by rememberUpdatedState(effectiveWindow)
    val arrangedCovers = remember(state.queueCovers, effectiveWindow) {
        effectiveWindow?.ids?.mapNotNull(queueLookup.byId::get)
            ?.takeIf { it.size == effectiveWindow.ids.size } ?: state.queueCovers
    }

    // ---- 切播放模式的「糊一下再清晰」统一动画状态（2026-10-04 修"一抖一抖"）----
    // 单一 Animatable 驱动模糊层透明度，kernel 恒定（ModeBlurRadius），不会抖。
    val modeBlur = remember { Animatable(0f) }
    val reorderBlend = remember { Animatable(1f) }
    var previousSlotCovers by remember { mutableStateOf<List<QueueCover>?>(null) }
    var reordering by remember { mutableStateOf(false) }

    // 空队列时没有"当前歌"：索引归 0，让封面墙走"五张默认封面"分支。
    val currentIdx = if (arrangedCovers.isEmpty()) 0 else {
        val index = if (effectiveWindow != null) {
            // The plan's absolute occurrence is authoritative. The controller song may lag
            // behind this bus update, so never guess a duplicate song's historical slot.
            shufflePlayback!!.currentSlot - effectiveWindow.firstSlot
        } else state.songId?.let(queueLookup.firstIndexById::get) ?: -1
        if (index >= 0) index else 0
    }

    // 空队列的"3张默认封面"：品牌渐变占位卡（artworkPath=null → CoverPlaceholder），
    // 循环播放 —— 添加音乐后由 arrangedCovers 顶掉。滑动/点击照常工作
    // （播放命令发到空队列被服务端忽略，只是把动画走完）。
    val defaultCovers = remember {
        List(defaultCoverCount) { QueueCover(-1L, "", null) }
    }
    // 封面墙、拖动、点击统一读这一份：没歌时摆默认封面，有歌时摆真实封面。
    val effectiveCovers = if (arrangedCovers.isEmpty()) defaultCovers else arrangedCovers
    val latestEffectiveCovers by rememberUpdatedState(effectiveCovers)

    // ════════════════════════════════════════════════════════════════════
    // ⚠️ wallCovers —— 墙【实际读取】的列表（2026-10-04 修"切模式闪一帧反序"）
    //
    // slotBound 里存的是【索引】，索引只能解释"墙正在读的这份列表"。
    // 旧版墙直接读 arrangedCovers：换排列时（单曲循环→随机，顺序 [B,R]→[R,B]），
    // arrangedCovers 在数据变化那一帧就换了，而模糊脉冲要 140ms 才升到顶、
    // rebuildSlotsAt 在峰值才执行 —— 这 140ms 里"旧索引 × 新列表"，
    // 两首歌时整排反色（红蓝红蓝红 → 蓝红蓝红蓝闪一下再恢复），这就是根因。
    //
    // 现在：墙的一切读取（渲染 / 槽位轮转 / 背景 / 预加载 / 手势）都走 wallCovers；
    // 换排列时 wallCovers 不跟数据第一帧换，而是等模糊升到顶那一帧，
    // 和 rebuildSlotsAt【同一帧原子地】换 —— 内容永远在模糊遮罩底下换，
    // 且换之前"索引 × 列表"永远一致，任何队列长度下都不会闪反色。
    // ════════════════════════════════════════════════════════════════════
    var wallCovers by remember { mutableStateOf(effectiveCovers) }
    var wallWindow by remember { mutableStateOf(effectiveWindow) }

    // ════════════════════════════════════════════════════════════════════
    // 封面墙【唯一视觉状态】（2026-10-04 架构重写 —— 解决整排闪帧/错位/卡顿）
    //
    // 这三个状态构成"当前画面"的唯一真源，全部由【提交点】统一推进：
    //   · centerIdx —— 视觉中心在队列中的索引。只允许在提交点变化（切歌动画完成瞬间 /
    //     模式切换提交 / 播放器异常纠正），动画中途绝不变。
    //   · coverOffset —— 连续几何位移（拖动/切歌动画用）。槽位内容绑定与它【解耦】：
    //     动画期间只动它（graphicsLayer 是 draw-phase 依赖，零重组、零换内容）。
    //   · slotBound —— 7 个物理槽位（-3..+3）当前绑定的队列索引。
    //     ⚠️【动画期间恒定】：切歌/拖动过程中没有任何一张卡换内容（旧版每跨半格就
    //     按 displayIdx+off 重算 srcIdx → 5~7 张卡同时换 → 整排闪/卡，这就是根因）。
    //     内容只在提交点整体轮转（邻居搬 + 边界重绑定），与几何归位同一帧原子完成，
    //     屏幕上每个位置的图没变 → 无缝。
    //  ⚠️ 播放器真实状态（state.songId）只做【验证】，正常切歌流程绝不改上面三个状态
    //    （旧版 LaunchedEffect(state.songId, shownCovers) 在动画完成后再次改 displayIdx、
    //    awaitPlayerCatchUp 也拉回 —— 造成"蓝到中心后闪一下红再恢复"）。
    // ════════════════════════════════════════════════════════════════════
    var centerIdx by remember { mutableIntStateOf(currentIdx) }
    var centerSlot by remember { mutableIntStateOf(0) }
    val coverOffset = remember { Animatable(0f) }
    var clickAnimating by remember { mutableStateOf(false) }
    var clickOffset by remember { mutableFloatStateOf(0f) }
    val wallOffset by remember { derivedStateOf { if (clickAnimating) clickOffset else coverOffset.value } }
    val slotBound = remember {
        val qn = wallCovers.size
        mutableStateListOf<Int>().apply {
            for (slot in -WallRadius..WallRadius) add(((currentIdx + slot) % qn + qn) % qn)
        }
    }
    // 甩动速度（px/s，负数 = 往左甩 = 下一首）与上次拖动事件时间，用来支持"快甩切歌"。
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var lastDragAt by remember { mutableLongStateOf(0L) }
    // 拖动中累计的净步数（正 = 下一首）。拖动中跨半格就内容跟一格 + 几何归位（同一帧），
    // 步数先记着，松手时一次性发给播放器 —— 免得拖动过程中把歌一首首"点"过去。
    var pendingSteps by remember { mutableIntStateOf(0) }

    // Latest user-selected playback target. A generation prevents an older verifier's finally
    // block from clearing a newer tap, including when both taps select the same song.
    var pendingPlaybackSongId by remember { mutableStateOf<Long?>(null) }
    var playbackCommandGeneration by remember { mutableLongStateOf(0L) }
    var clickInputPending by remember { mutableStateOf(false) }
    val verifyJob = remember { mutableStateOf<Job?>(null) }

    fun boundedStep(step: Int): Int = if (wallWindow == null) step else
        boundedShuffleWallStep(centerIdx, step, wallCovers.size)

    fun cancelPendingPlaybackCheck() {
        playbackCommandGeneration += 1L
        pendingPlaybackSongId = null
        verifyJob.value?.cancel()
    }

    /**
     * 槽位内容轮转 ——【内容变化的唯一入口】（动画期间禁止调用）。
     *
     * [steps] > 0 = 下一首（内容左移一格），< 0 = 上一首。
     * 轮转 = 邻居搬（内容整体平移 steps 格）+ 边界槽位从队列补算（新歌进入窗口），
     * 调用方负责在【同一帧】把 coverOffset 归位 —— 屏幕位置上显示的图不变，视觉无缝。
     *
     * 例（三首歌 [红,蓝,绿]，中心红）：slotBound=[绿,红,蓝,绿,红,蓝,绿]（slot -3..+3）
     * 切下一首（steps=1）→ centerIdx=蓝，slotBound=[红,蓝,绿,红,蓝,绿,红]
     * —— 只有滑出窗口的边界槽位（+3）是新算的，其余 6 个从邻居搬。     */
    fun rotateSlots(steps: Int) {
        val qn = wallCovers.size
        if (qn <= 0) return
        // Shuffle windows contain only a portion of the planned stream. Crossing an endpoint
        // must wait for a newer window; modulo would show a distant historical occurrence.
        if (wallWindow != null && boundedStep(steps) != steps) return
        centerSlot += steps
        centerIdx = ((centerIdx + steps) % qn + qn) % qn
        val newBound = IntArray(WallRadius * 2 + 1)
        for (slot in -WallRadius..WallRadius) {
            val fromSlot = slot + steps
            newBound[slot + WallRadius] = if (fromSlot in -WallRadius..WallRadius) slotBound[fromSlot + WallRadius]
            else ((centerIdx + slot) % qn + qn) % qn
        }
        for (i in newBound.indices) slotBound[i] = newBound[i]
        if (arrangedCovers.isEmpty() && steps != 0) {
            currentDefaultVariant = Math.floorMod(currentDefaultVariant + steps, defaultCoverCount)
            onDefaultCoverChanged(currentDefaultVariant)
        }
    }

    /** 按给定队列索引重建槽位绑定（模式切换提交 / 播放器异常纠正用），并归位几何。 */
    suspend fun rebuildSlotsAt(idx: Int) {
        val qn = wallCovers.size
        if (qn <= 0) return
        val previousCenter = centerIdx
        centerIdx = if (wallWindow == null) Math.floorMod(idx, qn)
            else idx.coerceIn(WallRadius, qn - WallRadius - 1)
        for (slot in -WallRadius..WallRadius) {
            slotBound[slot + WallRadius] = if (wallWindow == null)
                Math.floorMod(centerIdx + slot, qn) else centerIdx + slot
        }
        if (arrangedCovers.isEmpty()) {
            // 用户 2026-11-02：款号跟着中心实际挪动的格数走（与 rotateSlots 同一套增量），
            // 不再读首页报来的 defaultCoverVariant —— 旧实现把用户在本页拨出来的款号
            // 一脚踩回进页时的旧值，重建一次循环顺序就错一次。
            currentDefaultVariant = Math.floorMod(
                currentDefaultVariant + (centerIdx - previousCenter), defaultCoverCount
            )
            onDefaultCoverChanged(currentDefaultVariant)
        }
        coverOffset.snapTo(0f)
    }

    /**
     * 远距对齐的「糊一下」纠正（0.9.119）：与 [rebuildSlotsAt] 的瞬间重建不同，这里
     * 先发布旧槽位内容快照、交叉淡化 360ms 换内容。
     * 随机模式下常驻模糊已在（modeBlur=1），淡化直接在模糊下完成；顺序/单曲循环不再
     * 额外脉冲整排模糊，避免纠正时五张封面一起糊一下再清晰。连点把视觉中心漂到窗口边缘后，任何残留的远距对齐都不再
     * "封面直接变了"。调用方必须持有 [slideMutex]。
     */
    suspend fun blurSwapRecenter(idx: Int) {
        if (idx == centerIdx) return
        previousSlotCovers = slotBound.mapNotNull { wallCovers.getOrNull(it) ?: wallCovers.firstOrNull() }
        reorderBlend.snapTo(0f)
        try {
            rebuildSlotsAt(idx)
            val steady = if (latestPlaybackState.mode == PlayMode.SHUFFLE) 1f else 0f
            coroutineScope {
                launch {
                    if (latestReduceMotion || steady == 0f) modeBlur.snapTo(steady)
                    else modeBlur.animateTo(steady, tween(360))
                }
                reorderBlend.animateTo(1f, tween(if (latestReduceMotion) 0 else 360))
            }
        } finally {
            // ⚠️ 必须在 finally 清快照：连点/切歌随时会取消本协程（collectLatest /
            // verifyJob.cancel），不清会永久残留旧封面垫底 + 混合度冻在半路 = 重影。
            // 取消时视为"换完"：快照清掉 = 新内容全显。
            previousSlotCovers = null
        }
    }

    // Match occurrences, not song IDs: the same song can appear in adjacent shuffled rounds.
    // The order and MediaController flows may arrive in either order; wait until they agree.
    // 0.9.116：不一致（songId 与游标还没对齐的过渡帧）时的兜底从 indexOfFirst 改为
    // 「最近场次」。0.9.118 再进一步：窗口在场时【只认精确场次】，songId 与游标未对齐
    // （seek 在途）一律返回 -1 = "先别动"。旧兜底会拿"旧歌离中心最近的场次"猜位置 ——
    // 那正是刚被点走的左边那张，于是墙先往回滑一格（用户看到的"点了 4 号卡，
    // 3 号卡又跳回来"），等 ack 到了再滑回去 = 来回乱跳。真命令失败（游标没动、
    // 两边一致指向旧歌）时仍会正确拉回；窗口不在场（总线未就绪）与非随机模式
    // 的兜底保持最近场次解析。
    fun playingWallIndex(): Int {
        val window = wallWindow
        if (window != null) {
            return window.playingIndex(latestShufflePlayback, latestPlaybackState.songId)
        }
        return queueLookup.nearestIndex(latestPlaybackState.songId, centerIdx)
    }

    // ---- 切播放模式的「糊一下再清晰」（key = 相邻排列【内容】本身，不只是 size）----
    // ⚠️ 随机模式下相邻窗口内容变了但数量一样也必须触发 ——
    //    用 arrangedCovers 列表做 key（至多 129 张），不用 size。
    //    随机顺序在模式切换动画期间被冻结：动画期间不读总线，提交时才用最新排列。
    fun coverPathsNear(covers: List<QueueCover>, center: Int, radius: Int, circular: Boolean): List<String> {
        if (covers.isEmpty()) return emptyList()
        val offsets = listOf(0) + (1..radius).flatMap { listOf(it, -it) }
        return offsets.mapNotNull { offset ->
            val index = if (circular) Math.floorMod(center + offset, covers.size) else center + offset
            covers.getOrNull(index)?.artworkPath
        }.distinct()
    }

    suspend fun warmCovers(
        covers: List<QueueCover>, center: Int, radius: Int = WallRadius, circular: Boolean = true,
        stillCurrent: () -> Boolean = { true }
    ) {
        val paths = coverPathsNear(covers, center, radius, circular)
        // Two decodes at a time; keep the UI thread free without flooding IO/memory.
        for (batch in paths.chunked(2)) {
            if (!stillCurrent()) return
            coroutineScope {
            batch.map { path -> async(Dispatchers.IO) {
                if (CoverBitmapCache.get(path) == null) {
                    CoverBitmapCache.load(appContext, path)
                }
            } }.awaitAll()
            }
        }
    }

    // 用户 2026-10-25：云端队列的封面是 http URL —— 上面的预热门槛要等这些 URL 逐张
    // 下载完才放行换卡，云歌切换等于在等网络（本地歌毫秒级解码所以丝滑）。这里在队列
    // 就位时把**整条队列**的封面按 2 张一批后台预热，不参与任何发布门槛；等用户切卡时
    // 绝大多数封面已经在位图缓存里，门槛秒过 —— 云歌切换恢复跟本地歌一样的丝滑。
    LaunchedEffect(effectiveCovers) {
        if (previewOnly) return@LaunchedEffect
        val covers = effectiveCovers
        if (covers.isEmpty()) return@LaunchedEffect
        val paths = covers.mapNotNull { it.artworkPath }
            .filter { it.isNotBlank() }
            .distinct()
        for (batch in paths.chunked(2)) {
            batch.map { path ->
                async(Dispatchers.IO) {
                    if (CoverBitmapCache.get(path) == null) {
                        CoverBitmapCache.load(appContext, path)
                    }
                }
            }.awaitAll()
        }
    }

    LaunchedEffect(Unit) {
        // Finish the visible blend before applying the latest mode. Cancellation halfway through
        // a blend would drop its old image and produce exactly the hard cut we are avoiding.
        snapshotFlow {
            Triple(
                latestModeReady to if (
                    wallCovers !== latestEffectiveCovers || wallWindow != latestEffectiveWindow
                ) centerIdx else null,
                latestPlaybackState.songId,
                Triple(latestPlaybackState.mode, latestEffectiveCovers, latestEffectiveWindow)
            )
        }.conflate().collect { (readyAndPendingCenter, observedSongId, update) ->
            val (ready, _) = readyAndPendingCenter
            if (!ready) return@collect
            val (mode, incoming, incomingWindow) = update
            if (mode == PlayMode.SHUFFLE && queueLookup.byId.size > 1 && incomingWindow == null) {
                return@collect
            }
            try {
                fun targetCenter(): Int? {
                    val visibleId = wallCovers.getOrNull(centerIdx)?.songId
                    return if (incomingWindow != null) {
                        resolveShuffleWallCenter(
                            wallWindow, centerIdx, incomingWindow,
                            latestShufflePlayback, observedSongId
                        )
                    } else {
                        queueLookup.nearestIndex(visibleId, centerIdx).takeIf { it >= 0 }
                            ?: queueLookup.nearestIndex(observedSongId, centerIdx).coerceAtLeast(0)
                    }
                }

                // Decode the target's visible cards before taking the animation lock. While
                // storage is busy, the old wall remains interactive. If a tap moves its center,
                // repeat prefetch around the newer center before publishing any new cards.
                // Bound each snapshot's work. If taps keep moving the center, their latest
                // center is part of the flow key and will be retried after this pass yields.
                for (attempt in 0 until 3) {
                    if (!latestModeReady || mode != latestPlaybackState.mode ||
                        observedSongId != latestPlaybackState.songId ||
                        latestEffectiveWindow != incomingWindow || latestEffectiveCovers !== incoming) break
                    val preparedCenter = targetCenter() ?: break
                    val circular = incomingWindow == null
                    val preparedPaths = coverPathsNear(incoming, preparedCenter, WallRadius, circular).toSet()
                    warmCovers(incoming, preparedCenter, radius = WallRadius, circular = circular) {
                        latestModeReady && mode == latestPlaybackState.mode &&
                            observedSongId == latestPlaybackState.songId &&
                            latestEffectiveWindow == incomingWindow && latestEffectiveCovers === incoming
                    }
                    if (!latestModeReady || mode != latestPlaybackState.mode ||
                        observedSongId != latestPlaybackState.songId ||
                        latestEffectiveWindow != incomingWindow || latestEffectiveCovers !== incoming) break
                    snapshotFlow { !dragging }.first { it }
                    var retryPrefetch = false
                    slideMutex.withLock {
                        if (!latestModeReady || mode != latestPlaybackState.mode ||
                            observedSongId != latestPlaybackState.songId ||
                            latestEffectiveWindow != incomingWindow || latestEffectiveCovers !== incoming) return@withLock
                        val visibleId = wallCovers.getOrNull(centerIdx)?.songId
                        val carriedRaw = wallWindow?.takeIf { it.epoch == incomingWindow?.epoch }
                            ?.let { it.firstSlot + centerIdx - incomingWindow!!.firstSlot }
                        val nextCenterRaw = targetCenter() ?: return@withLock
                        val nextCenter = if (incomingWindow == null) nextCenterRaw else
                            nextCenterRaw.coerceIn(WallRadius, incoming.size - WallRadius - 1)
                        if (!preparedPaths.containsAll(
                                coverPathsNear(incoming, nextCenter, WallRadius, circular)
                            )) {
                            retryPrefetch = true
                            return@withLock
                        }
                        reordering = true
                        switching = true
                    if (wallCovers != incoming || wallWindow != incomingWindow) {
                        // Extending the planned stream changes only offscreen entries. Retain
                        // every visible occurrence and its geometry across the round boundary.
                        val continuous = carriedRaw == nextCenter &&
                            (-WallRadius..WallRadius).all { off ->
                                incoming.getOrNull(nextCenter + off) == wallCovers.getOrNull(slotBound[off + WallRadius])
                            }
                        if (!continuous) {
                            // Reset the shared crossfade before publishing its old-image
                            // snapshot. Otherwise Compose can draw one frame with the new
                            // snapshot and the previous completed blend value (1f), making
                            // some keyed side cards appear to switch without fading.
                            reorderBlend.snapTo(0f)
                            previousSlotCovers = slotBound.mapNotNull { wallCovers.getOrNull(it) ?: wallCovers.firstOrNull() }
                        }
                        wallCovers = incoming
                        wallWindow = incomingWindow
                        rebuildSlotsAt(nextCenter)
                        if (!continuous) coroutineScope {
                            launch { modeBlur.animateTo(if (mode == PlayMode.SHUFFLE) 1f else 0f,
                                tween(if (latestReduceMotion) 0 else 360)) }
                            reorderBlend.animateTo(1f, tween(if (latestReduceMotion) 0 else 360))
                        }
                        previousSlotCovers = null
                    } else if (modeBlur.value != if (mode == PlayMode.SHUFFLE) 1f else 0f) {
                        modeBlur.animateTo(if (mode == PlayMode.SHUFFLE) 1f else 0f,
                            tween(if (latestReduceMotion) 0 else 300))
                    }

                    // The order bus can publish a shuffle cycle before state.songId changes.
                    // Recheck after the crossfade so either event ordering still animates the
                    // newly playing song into the center instead of snapping to its new index.
                    if (!latestModeReady || mode != latestPlaybackState.mode) return@withLock
                    val playingIndex = playingWallIndex()
                    if (playingIndex >= 0 && playingIndex != centerIdx) {
                        val step = externalShiftStep(centerIdx, playingIndex, wallCovers.size)
                        if (step != 0) {
                            coverOffset.animateTo(
                                coverOffset.value - step * spacing,
                                tween(if (latestReduceMotion) 0 else 200, easing = CoverWallClickEasing)
                            )
                            rotateSlots(step)
                            coverOffset.snapTo(0f)
                        } else {
                            // 0.9.119：远距对齐改「糊一下」，不再瞬间重建（封面直接变）。
                            blurSwapRecenter(playingIndex)
                        }
                    }
                    }
                    if (!retryPrefetch) break
                }
            } finally {
                previousSlotCovers = null
                switching = false
                reordering = false
            }
        }
    }

    // ---- 播放器真实状态【只验证，不夺权】（2026-10-04 架构重写）----
    // 正常切歌：视觉先走（动画 → 提交 → 发命令），播放器状态回来后与视觉中心一致 → 什么都不做。
    // 这里只负责**外部**跳歌（通知栏 / 耳机 / 播放失败 / 队列变化）的跟随纠正。
    //
    // ⚠️ 2026-10-06 重写为「沉降式」：songId 变化后必须**稳定 200ms**（collectLatest：期间
    //    又来新变化就推倒重来）才允许纠正。快速连点时播放器逐条消化命令产生的中间 songId、
    //    ExoPlayer 切歌瞬间"先回发一次旧 songId"的闪回，全部在这 200ms 里被吸收 ——
    //    旧版只等 120ms 且拿"那一次的值"判断，积压序列稍慢一步就会把墙纠到中间状态。
    //    自己发的切歌命令由 [verifyPlayerCatchUp] 全权校验（校验在跑时这里让路），
    //    两边绝不同时纠错，墙不会被拉来拉去。
    LaunchedEffect(Unit) {
        snapshotFlow { latestPlaybackState.songId to latestShufflePlayback?.let { it.window.epoch to it.currentSlot } }
            .collectLatest { (sid, _) ->
            delay(200)
            // 自己的切歌校验在跑时让它全权处理（它超时也会纠错）。⚠️ 2026-10-06：
            // 旧版直接 return —— 校验窗口里跳过这一次后，若 songId 不再有新变化，
            // 这里永远不会再被触发 = 墙永久停在错位上（暴力连点+切模式后"卡死"的根因之一）。
            // Keep the latest target pending until the command verification finishes.
            while (verifyJob.value?.isActive == true) delay(40)
            // Shuffle-order updates and the player's song transition arrive on separate flows.
            // Keep this target until the blurred order transition has completed.
            snapshotFlow {
                !visualPending && !switching && !dragging && !reordering &&
                    pendingPlaybackSongId == null && !clickInputPending
            }.first { it }
            if (sid == null || wallCovers.isEmpty()) return@collectLatest
            // 0.9.109 修"播完自动切下一首没有动画，封面直接变了"：外部相邻切歌
            // （自动下一首/上一首、通知栏/耳机切歌）与手动切歌同款 —— 滑一格落位，
            // 不发命令（播放器已经在放这首了，墙只是视觉跟随）。远距跳歌仍瞬时重建。
                slideMutex.withLock {
                    // Recalculate under the lock: a round-window update may have changed indices
                    // while this coroutine waited. A forward occurrence always stays forward.
                    // The idle snapshot can become stale while this coroutine waits for the lock.
                    // Revalidate the captured song and the latest user intent at the write point.
                    if (sid != latestPlaybackState.songId || clickInputPending ||
                        pendingPlaybackSongId != null || visualPending || switching || dragging || reordering
                    ) return@withLock
                    val idx = playingWallIndex()
                    if (idx < 0 || idx == centerIdx) return@withLock
                    val step = externalShiftStep(centerIdx, idx, wallCovers.size)
                    if (step != 0) {
                        switching = true
                        visualPending = true
                        try {
                            coverOffset.animateTo(
                                coverOffset.value - step * spacing,
                                tween(if (latestReduceMotion) 0 else 200, easing = CoverWallClickEasing)
                            )
                            rotateSlots(step)
                            coverOffset.snapTo(0f)
                        } finally {
                            switching = false
                            visualPending = false
                        }
                    } else {
                        // 0.9.119：远距对齐改「糊一下」，不再瞬间重建。
                        switching = true
                        visualPending = true
                        try {
                            blurSwapRecenter(idx)
                        } finally {
                            switching = false
                            visualPending = false
                        }
                    }
                }
        }
    }

    // ---- 单曲队列「整圈重播」：卡片也要真往前走一格（2026-10-22 用户要求）----
    //
    // 只有一首歌时 songId 永远不变，上面那条 songId 效应一次都不会触发 —— 歌播完从头再放，
    // 五张卡却纹丝不动。服务端在「REPEAT 过渡 / 同项位置回到 0」时发 trackRepeat 节拍
    // （见 MusicService，首页封面条已经在消费它），这里补上播放页同款「滑一格」：
    // 内容仍然全是同一张封面，视觉上就是整排往左推一格、下一张卡接管中心。
    //
    // ⚠️ 只在队列 == 1 时做：多歌队列的整圈是**换歌**（尾→首，songId 会变），由上面的
    //    songId 效应驱动；若在这里也滑，就会和那条效应叠成两格。单曲循环多歌时也不动 ——
    //    墙的中心必须始终是正在放的那首，滑走就会显示错歌。
    LaunchedEffect(Unit) {
        var lastRepeatSeq = PlaybackOrderBus.trackRepeat.value?.seq ?: 0L
        PlaybackOrderBus.trackRepeat.collect { tick ->
            if (tick == null || tick.seq == lastRepeatSeq) return@collect
            lastRepeatSeq = tick.seq
            if (wallCovers.size != 1) return@collect
            if (tick.songId != latestPlaybackState.songId) return@collect
            slideMutex.withLock {
                if (switching || dragging || reordering || visualPending ||
                    clickInputPending || pendingPlaybackSongId != null
                ) return@withLock
                switching = true
                visualPending = true
                try {
                    coverOffset.animateTo(
                        coverOffset.value - spacing,
                        tween(if (latestReduceMotion) 0 else 200, easing = CoverWallClickEasing)
                    )
                    // 只有一首歌，槽位索引全是 0：不需要 rotateSlots（轮转在此处纯属空操作，
                    // 还会白改 centerSlot 把五张卡的 key 全换一遍）。走完整格后画面与起点
                    // 完全相同，直接 snap 回 0，视觉上就是「下一张卡接管中心」。
                    coverOffset.snapTo(0f)
                } finally {
                    switching = false
                    visualPending = false
                }
            }
        }
    }

    // Automatic shuffle advances carry an explicit occurrence-to-occurrence event from the
    // service. In particular, the sixth-song boundary changes the window and seeks the player
    // in separate steps; do not guess its direction from a song ID after those updates race.
    LaunchedEffect(Unit) {
        PlaybackOrderBus.shuffleTransitions.collect { transition ->
            if (!transition.automatic) return@collect
            val ready = withTimeoutOrNull(3500) {
                snapshotFlow {
                    val planned = latestShufflePlayback
                    val visible = wallWindow
                    planned != null && visible != null &&
                        planned.window.epoch == transition.epoch &&
                        planned.currentSlot >= transition.toSlot &&
                        planned.songId == latestPlaybackState.songId &&
                        planned.window.containsSlot(transition.fromSlot) &&
                        planned.window.containsSlot(transition.toSlot) &&
                        visible.epoch == transition.epoch &&
                        visible.containsSlot(transition.fromSlot) &&
                        visible.containsSlot(transition.toSlot) &&
                        !visualPending && !switching && !dragging && !reordering &&
                            pendingPlaybackSongId == null && !clickInputPending
                }.first { it }
            } ?: false
            if (!ready) return@collect

            slideMutex.withLock {
                if (clickInputPending || pendingPlaybackSongId != null || visualPending ||
                    switching || dragging || reordering
                ) return@withLock
                val visible = wallWindow ?: return@withLock
                if (visible.epoch != transition.epoch || wallCovers.isEmpty()) return@withLock
                val targetIndex = transition.toSlot - visible.firstSlot
                if (targetIndex !in WallRadius..(wallCovers.lastIndex - WallRadius)) return@withLock
                var remaining = targetIndex - centerIdx
                if (remaining == 0) return@withLock

                switching = true
                visualPending = true
                try {
                    // A delayed transition may be many songs behind the controller. Do not hold
                    // card input for dozens of 200ms animations; crossfade to the exact slot.
                    if (abs(remaining) > 2) {
                        blurSwapRecenter(targetIndex)
                        return@withLock
                    }
                    val steps = abs(remaining).coerceAtMost(wallCovers.size)
                    val direction = if (remaining > 0) 1 else -1
                    repeat(steps) {
                        coverOffset.animateTo(
                            coverOffset.value - direction * spacing,
                            tween(if (latestReduceMotion) 0 else 200, easing = CoverWallClickEasing)
                        )
                        rotateSlots(direction)
                        coverOffset.snapTo(0f)
                    }
                    remaining = targetIndex - centerIdx
                    if (remaining != 0) rebuildSlotsAt(targetIndex)
                } finally {
                    switching = false
                    visualPending = false
                }
            }
        }
    }

    // ---- 封面位图预加载（2026-10-04 架构重写）----
    // 进入播放页就预先把"当前可见 7 个槽位"的封面解码进共享缓存（CoverBitmapCache），
    // 切歌/拖动时新进入窗口的图【早已在内存】→ Image(bitmap) 同步显示，零加载帧；
    // 背景也读同一份缓存，视觉中心一变背景立即交叉淡化（不再等 AsyncImage 2~3 秒）。
    // 视觉中心变化（提交/模式切换/外部跳歌）后重新预加载下一窗口。
    // Start decoding the incoming order as soon as it is published. The mode transition must
    // never await disk IO while holding slideMutex, which also serializes rapid card taps.
    LaunchedEffect(effectiveCovers, currentIdx) {
        if (effectiveCovers !== wallCovers) {
            warmCovers(effectiveCovers, currentIdx, circular = effectiveWindow == null)
        }
    }
    LaunchedEffect(centerIdx, wallCovers) {
        warmCovers(wallCovers, centerIdx, circular = wallWindow == null)
    }

    /**
     * 把位移**归一化**到半格以内，并返回本次净挪了几格（正 = 往下一首）。
     *
     * 【为什么必须这样做】手指能一次拖三首、五首，但屏幕上只有固定几个槽位。
     * 所以只要位移**跨过半格**，就在同一帧里做两件互相抵消的事：
     *   视觉索引 ±1（内容整体挪一格） + 位移补回一整格
     * —— 同一屏幕位置上显示的图完全没变（所以画面连续、一帧不跳），
     * 但槽位永远够用：拖多远都不会出现"槽位用完、后面空白"，而且
     * 每张封面的缩放/下沉/角度/透明度/层级都会**一路跟着位置连续变**（这就是"层级渐渐往下"）。
     */
    suspend fun normalizeOffset(): Int {
        val n = wallCovers.size
        // 理论上不会为 0（effectiveCovers 至少是 5 张默认封面），兜底防除零。
        if (n <= 0) return 0
        // ⚠️ 单曲（n=1）：7 个槽位全绑同一条封面，没有"内容跟一格"可做 —— 旧版照样每跨
        //    半格 snap 回一格，内容不变、只有几何瞬移，拖动全程反复"一抽一抽"
        //    （用户 2026-10-05 反馈）。现在单曲不归一化：自由跟手（p 超界由 CoverWallSpec.at
        //    钳到端点，安全），松手由 settleDrag/落位分支弹回正中。
        if (n == 1) return 0
        // 多首：正常环绕 —— rotateSlots 内部内容跟一格（中心 + 槽位绑定，原子），
        // 几何照样平移/回弹 —— 用户要求"只有一首也要能左右滑动切换"（2026-10-04）。
        val half = spacing * 0.5f
        var steps = 0
        while (coverOffset.value <= -half) {
            if (boundedStep(1) != 1) {
                coverOffset.snapTo(-half + 0.01f)
                break
            }
            rotateSlots(1)                       // 内容跟一格（中心 + 槽位绑定，原子）
            steps += 1
            coverOffset.snapTo(coverOffset.value + spacing)   // 几何归位（同一帧）
        }
        while (coverOffset.value > half) {
            if (boundedStep(-1) != -1) {
                coverOffset.snapTo(half)
                break
            }
            rotateSlots(-1)
            steps -= 1
            coverOffset.snapTo(coverOffset.value - spacing)
        }
        return steps
    }

    /**
     * 切歌【提交点】后的播放器一致性确认 —— 只纠正，不夺权：
     * 等【视觉中心这首歌】真的开始播（命令生效）→ 什么都不做；
     * 最多等 1500ms 还没到（命令失败 / 服务没连上）→ 把视觉拉回**真实那一首**，
     * 免得出现"拖了、封面也变了，但放的还是原来那首"。
     *
     * ⚠️ 2026-10-06 重写：旧版靠【数 songId 变化次数】判定"命令生效"——快速连点后播放器
     * 还在逐条消化积压命令，中间 songId 就把计数凑满，随后拿"当时的真实歌"纠错会把墙
     * 纠到错的那格（连点后再点卡、红蓝乱跳的根因之一）。现在改成**确定性的等**：
     * 只认「songId == 期望的那首」，到达即通过、超时才纠错，中间状态一律无视。
     * 新的切歌提交会取消本协程（见 commitShift），纠错只属于"最后那次点击"。
     */
    suspend fun verifyPlayerCatchUp(expectedSongId: Long?, generation: Long, failureSeqBefore: Long) {
        if (!latestPlaybackState.hasQueue || expectedSongId == null ||
            expectedSongId == 0L || expectedSongId == -1L
        ) return
        // 云端歌曲 id 为负数（不可用 <= 0 过滤），且失败时应由 songSwitchFailure 立即唤醒回滚，
        // 避免封面墙与背景停留在播不了的那一首（音频/歌词仍在播上一首）。
        val reached = withTimeoutOrNull(6000) {
            merge(
                snapshotFlow { latestPlaybackState.songId }
                    .filter { it == expectedSongId }
                    .map { true },
                vm.songSwitchFailure
                    .filter { it != null && it.seq > failureSeqBefore && it.songId == expectedSongId }
                    .map { false }
            ).first()
        } ?: false
        if (reached) return
        // Wait until the latest visual gesture has committed. A timeout that lands during a
        // rapid tap burst must never roll the wall back to the previous MediaController value.
        snapshotFlow {
            generation != playbackCommandGeneration ||
                (!visualPending && !switching && !dragging && !reordering && !clickInputPending)
        }.first { it }
        if (generation != playbackCommandGeneration) return
        slideMutex.withLock {
            if (generation != playbackCommandGeneration || pendingPlaybackSongId != expectedSongId ||
                visualPending || switching || dragging || reordering || clickInputPending
            ) return@withLock
            val real = playingWallIndex()
            if (real >= 0 && real != centerIdx) {
                val n = wallCovers.size
                val delta = if (wallWindow != null) {
                    real - centerIdx
                } else {
                    val forward = Math.floorMod(real - centerIdx, n)
                    val backward = forward - n
                    if (abs(forward) <= abs(backward)) forward else backward
                }
                switching = true
                visualPending = true
                try {
                    if (abs(delta) in 1..2) {
                        val dir = if (delta > 0) 1 else -1
                        repeat(abs(delta)) {
                            coverOffset.animateTo(
                                coverOffset.value - dir * spacing,
                                tween(if (latestReduceMotion) 0 else 220, easing = CoverWallClickEasing)
                            )
                            rotateSlots(dir)
                            coverOffset.snapTo(0f)
                        }
                    } else {
                        blurSwapRecenter(real)
                    }
                } finally {
                    switching = false
                    visualPending = false
                }
            }
        }
    }

    /**
     * 切歌【提交点】（2026-10-04 架构重写）：动画已走完（coverOffset 在目标格），
     * 在这里一次性完成：centerIdx 更新 + slotBound 轮转 + 几何归位 + 发播放器命令 + 一致性确认。
     *
     * ⚠️ 提交之前（动画/拖动全程）槽位内容恒定 —— 这就是"动画期间视觉树稳定"：
     *    切歌过程没有任何一张卡换内容，只有提交这一帧内容轮转与几何归位原子完成，
     *    屏幕上每个位置的图不变 → 无缝、零闪帧。
     * ⚠️ 播放器命令在【动画结束】后才发（用户明确要求："动画结束：记录视觉最终 songId，
     *    然后把这个 command 发给播放器"），视觉从不被播放器状态倒推。
     */
    /** 把"切到视觉中心这首歌"发给播放器，并启动确定性校验（点卡 / 拖动落位两条提交路径共用）。 */
    fun sendSwitchCommandForCenter() {
        val expected = wallCovers.getOrNull(centerIdx)?.songId ?: return
        playbackCommandGeneration += 1L
        val generation = playbackCommandGeneration
        val failureSeqBefore = vm.songSwitchFailure.value?.seq ?: 0L
        pendingPlaybackSongId = expected
        verifyJob.value?.cancel()
        // 2026-11-07 用户：暂停状态下切歌（拖动落位 / 点卡）严禁自动起播，保持原状态。
        vm.playFromQueue(
            expected,
            wallWindow?.let { it.firstSlot + centerIdx },
            wallWindow?.epoch,
            preservePause = true
        )
        // ⚠️ 校验**异步**跑（用户 2026-10-05"快速连点一秒点不动"）：verify 最长等 6000ms
        //    或立即收到 songSwitchFailure 失败信号；旧校验由 generation 作废。
        verifyJob.value = scope.launch {
            try {
                verifyPlayerCatchUp(expected, generation, failureSeqBefore)
            } finally {
                if (playbackCommandGeneration == generation) pendingPlaybackSongId = null
            }
        }
    }

    suspend fun commitShift(steps: Int) {
        val qn = wallCovers.size
        if (qn <= 1) {
            // 单曲 / 空队列：无内容可换，几何直接回中，不发命令
            coverOffset.snapTo(0f)
            visualPending = false
            return
        }
        val normalized = ((steps % qn) + qn) % qn
        rotateSlots(steps)          // centerIdx + slotBound 轮转（邻居搬 + 边界补新歌）
        coverOffset.snapTo(0f)      // 几何归位 —— 与轮转同一帧原子
        visualPending = false
        if (normalized != 0) {
            // ⚠️ 2026-10-06：不再 repeat { vm.next()/previous() }。那两个命令带着**按钮语义**的
            //    边界规则 —— previous 在当前歌播过 3 秒时只重播本曲不换歌（MusicPlayer.previous）、
            //    随机模式轮首 previous 被钳在原地、轮尾 next 开新一轮 —— 命令一旦没换歌，
            //    下面的校验等不到期望歌曲就会把墙拉回原位，正是用户
            //    "连点后点蓝卡滑到中间、到位瞬间又弹回红卡"的根因（任何模式都会踩）。
            //    改成直接播放**视觉中心这一首**：点哪张、放哪张，一步到位；
            //    跨多格也只有一条命令，快速连点不在服务端积压。
            sendSwitchCommandForCenter()
        }
    }

    /**
     * 松手落位：把位移滑回 0（让"当前这一首"正中），再把本次手势累计的步数提交给播放器。
     *
     * ⚠️ 2026-10-06 修"松手多走一倍"：拖动中 [normalizeOffset] 每跨半格**已经**
     * `rotateSlots` 跟过内容、centerIdx 已经是落位那首 —— 这里绝不能再 rotateSlots
     * （旧版走 commitShift 又整转一遍 = 慢拖过半格必多走一倍、拖 1.6 格放第 4 首）。
     * 只归位几何 + 按 centerIdx 发命令。切歌动画统一由 [slideMutex] 串行。
     */
    suspend fun settleDrag() {
        val steps = pendingSteps
        pendingSteps = 0
        slideMutex.lock()
        try {
            switching = true
            visualPending = true
            coverOffset.animateTo(0f, switchSpec)
            coverOffset.snapTo(0f)
            visualPending = false
            val qn = wallCovers.size
            if (qn > 1 && steps != 0) {
                val normalized = ((steps % qn) + qn) % qn
                if (normalized != 0) sendSwitchCommandForCenter()
            }
        } finally {
            switching = false
            visualPending = false
            slideMutex.unlock()
        }
    }

    /**
     * 点击两侧封面 = 把它滑到正中间（2026-10-04 架构重写版）。
     *
     * ⚠️ 点击一号/五号不拆段：整段用一条快速起步、靠近中心逐渐减速的曲线，
     *    避免中间格交接停顿；一格约 130ms，两格约 220ms。
     * ⚠️ 动画期间槽位内容【恒定】：不像旧版每半格就换一次内容（整排闪），
     *    内容只在动画结束的提交点轮转一次。
     * ⚠️ 连点全部进 [clickQueue] 串行执行（快速连点也一次一次全部响应）。
     */
    suspend fun slideBy(step: Int) {
        if (step == 0) return
        // ⚠️ 2026-10-06：旧版 `while (switching) delay(16)` 自旋是先查后置、非原子，
        //    两个切歌动画可以同时过闸互抢 coverOffset。统一改 Mutex 串行。
        slideMutex.lock()
        try {
            switching = true
            visualPending = true
            val safeStep = boundedStep(step)
            if (safeStep == 0) {
                coverOffset.animateTo(0f, switchSpec)
                return
            }
            val qn = wallCovers.size
            if (qn <= 1) {
                // 单曲 / 空队列：不切歌，但滑动照走 —— 到位后【原子归位】：snapTo(0) 这一帧
                // 7 个槽位绑的全是同一条封面，画面逐像素不变 → 点哪张、哪张就"停在"正中间。
                // ⚠️ 旧版这里 animateTo(0f, spring) 把整排又弹回原位：五张卡长得一样，
                //    看起来就是"滑过去又被拽回来"，连点几下整面墙一抽一抽（用户 2026-10-05 反馈）。
                val duration = if (reduceMotion) 0 else if (abs(safeStep) > 1) 420 else 300
                // 拖动松手可能停在两格中间：先把位移吸到**最近的整格**（单曲所有格同图，
                // 整格位移逐像素不变），再走这一格。否则从 -0.6 格直接跑到 -1.6 格再
                // snap 回 0，最后一下会横跳 0.6 格。
                val base = if (spacing > 0f) {
                    (coverOffset.value / spacing).roundToInt() * spacing
                } else 0f
                if (base != coverOffset.value) coverOffset.snapTo(base)
                coverOffset.animateTo(
                    base - safeStep * spacing,
                    tween(duration, easing = CoverWallClickEasing)
                )
                coverOffset.snapTo(0f)
                visualPending = false
                // 2026-10-22 用户要求：卡片滚了一格就是"换了一首" —— 哪怕还是同一首，
                // 音乐也得从头开始，不能接着往下放。
                vm.restartTrack()
                return
            }
            val duration = if (reduceMotion) 0 else if (abs(safeStep) > 1) 420 else 300
            coverOffset.animateTo(
                coverOffset.value - safeStep * spacing,
                tween(duration, easing = CoverWallClickEasing)
            )
            commitShift(safeStep)
        } finally {
            // ⚠️ finally 里同时清两个旗标：动画若被 rebuildSlotsAt 的 snapTo 抢占
            //   （以取消异常冒出），没有这一行 visualPending 会永远 true，
            //    外部纠错从此全部失效（2026-10-06 修"卡死在错位"）。
            switching = false
            visualPending = false
            slideMutex.unlock()
        }
    }

    // 点击切歌串行队列：所有点击进队，单协程逐个执行 slideBy —— 快速连点全部响应、
    // 永不并发打架。容量 1 + DROP_OLDEST（2026-10-04）：手速比动画快时（每次 ~250ms），
    // 队列里**永远只留最新一次点击**，旧的直接被挤掉 —— 松手后最多再切一次，
    // 不会"松手了它还在切换切换切换"（用户 2026-10-04 反馈）。
    //
    // ⚠️ 2026-10-06：这条协程是**点击系统的命根子**，任何异常都不许杀死它 ——
    // 旧版 slideBy 里 animateTo 被 rebuildSlotsAt 的 snapTo 抢占时抛取消异常，
    // 一路冒到这里把协程取消 = 之后所有点卡永久没反应（左手点卡右手切模式的
    // 暴力测试必现）。现在：只有"本协程自己被取消（离开页面）"才往外抛，
    // 其余异常一律吞掉、清好旗标、继续处理下一次点击。
    val clickQueue = remember {
        Channel<Int>(capacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    LaunchedEffect(spacing) {
        for (step in clickQueue) {
            try {
                snapshotFlow { !dragging }.first { it }
                slideMutex.withLock {
                    switching = true
                    visualPending = true
                    val motion = CoverWallMotion(-coverOffset.value / spacing)
                    val startingCenter = centerIdx
                    fun retargetWithinWindow(requested: Int) {
                        if (wallWindow == null) {
                            motion.retarget(requested)
                            return
                        }
                        val minimum = WallRadius - startingCenter
                        val maximum = wallCovers.lastIndex - WallRadius - startingCenter
                        val wanted = (motion.target + requested).coerceIn(minimum.toFloat(), maximum.toFloat())
                        val allowed = (wanted - motion.target).toInt()
                        if (allowed != 0) motion.retarget(allowed)
                    }
                    retargetWithinWindow(step)
                    var committed = 0
                    clickOffset = coverOffset.value
                    clickAnimating = true
                    var previousFrame = withFrameNanos { it }
                    while (true) {
                        val frame = withFrameNanos { it }
                        // New taps extend the same running motion, never a stop/start tween.
                        if (!reordering) {
                            while (true) {
                                val tap = clickQueue.tryReceive().getOrNull() ?: break
                                retargetWithinWindow(tap)
                            }
                        }
                        val finished = if (latestReduceMotion) true
                            else motion.advance((frame - previousFrame) / 1_000_000_000f)
                        previousFrame = frame
                        val rawPosition = if (latestReduceMotion) motion.target else motion.position
                        val position = if (wallWindow == null) rawPosition else rawPosition.coerceIn(
                            (WallRadius - startingCenter).toFloat(),
                            (wallCovers.lastIndex - WallRadius - startingCenter).toFloat()
                        )
                        val shift = (position - committed).toInt()
                        Snapshot.withMutableSnapshot {
                            if (shift != 0) {
                                rotateSlots(shift)
                                committed += shift
                            }
                            clickOffset = -(position - committed) * spacing
                        }
                        if (finished) break
                    }
                    coverOffset.snapTo(0f)
                    clickAnimating = false
                    visualPending = false
                    if (wallCovers.size > 1 && Math.floorMod(committed, wallCovers.size) != 0) {
                        sendSwitchCommandForCenter()
                    } else if (wallCovers.size <= 1 && committed != 0) {
                        // 单曲队列：点两侧卡片同样算"换了一首"，从头播（见 slideBy 同名分支）。
                        vm.restartTrack()
                    }
                }
            } catch (e: CancellationException) {
                if (!currentCoroutineContext().isActive) throw e
                // 动画被抢占：旗标已在 slideBy 的 finally 复位，吞掉继续
            } catch (e: Exception) {
                // 防御：任何别的异常也不许弄死点击队列
            } finally {
                clickAnimating = false
                switching = false
                visualPending = false
                if (clickQueue.isEmpty) clickInputPending = false
            }
        }
    }

    // ---- 视频播放器样式：整页换成竖屏视频版，下面的封面墙布局整段跳过 ----
    // ⚠️ 这里必须用"提前 return"，而不是把两种样式都组合出来再隐藏其中一个：
    //    经典版的封面墙/律动条是每秒重绘的重活，藏在下面白烧 GPU。
    if (displayedPlayerStyle == PlayerStyleVideo) {
        PlayerStyleStartupGuard("video_style_pending")
        Box(Modifier.fillMaxSize()) {
            PortraitPlayerMenuHost(
                onOpenStylePage = { showStylePage = true },
                onOpenInfo = { showMenuInfo = true },
                onOpenPlaylist = { vm.clearActionError(); showMenuPlaylists = true },
                dialogVisible = showMenuInfo || showMenuPlaylists,
                contentAlpha = (1f - styleHide.value).coerceIn(0f, 1f),
                dialog = playerMenuDialog
            ) {
                VideoPlayerScreen(
                    backgroundBackdrop = playerControlsBackdrop,
                    state = state,
                    videoSize = videoSize,
                    // 2026-11-05：背景接入流光四档（跟随外观里播放器背景的选择），需要这份设置与默认封面。
                    appearance = appearance,
                    defaultCoverVariant = currentDefaultVariant,
                    onClose = onClose,
                    onToggle = vm::toggle,
                    onNext = vm::next,
                    onPrevious = vm::previous,
                    onSeek = vm::seekTo,
                    onScrubStart = vm::beginScrub,
                    onScrubEnd = vm::endScrub,
                    // 播放列表里点歌 = 用户主动点播，照常播放
                    onPlaySong = { songId -> vm.playFromQueue(songId) },
                    // 上下滑动落位切歌 = 切歌手势。
                    // 2026-11-07（丙3 任务3）：「滑走滑回接着放」方案整体作废 —— 滑回来该曲
                    // 从头开始（进度归零、从头播、封面回到初始封面），不再保留每首歌的位置。
                    // 2026-11-07（丙4 任务1，用户拍板）：本页落位切歌一律自动播放 —— 暂停中
                    // 滑动落定也直接开播（下一首/上一首/滑回的从头首都在内）；不再带保暂停标记。
                    // 只改本入口：封面墙点卡、播放列表点歌等其他切歌途径行为不变。
                    onSwitchToSong = { songId ->
                        vm.playFromQueue(songId)
                    },
                    onAttachVideo = attachPlayerVideo,
                    // 用户 2026-10-31（本轮）：进样式页时视频页 UI 跟经典页一起淡出；
                    // 每页自己的渐变底色（背景）不参与淡出，见 VideoPlayerScreen.contentAlpha。
                    contentAlpha = (1f - styleHide.value).coerceIn(0f, 1f),
                    // 2026-11-05：顶栏中间的模块胶囊 + 进出播放页的淡入淡出。
                    playlistName = playlistName,
                    queueTitle = queueTitle,
                    // 进出播放页用的是 MainActivity 统一时间线的 entranceProgress /
                    // backgroundProgress（transitionProgress 在这一层恒为 1f，接它等于没有动画）。
                    entranceProgress = entranceProgress,
                    backgroundProgress = backgroundProgress,
                    isClosing = isClosing,
                    // 2026-11-07（丙2 任务3）：视频页模式钮 = 顺序 / 单曲循环 / 随机 三态循环，
                    // 不再带倒序档（本页用户要求三态；倒序档仍是经典页自己的能力）。
                    onCycleMode = { vm.cycleMode(includeReverse = false) },
                    backgroundPaused = pickerOpaque,
                    songSwitchFailure = vm.songSwitchFailure
                )
            }
            // 用户 2026-10-31（本轮）：`showStylePage ||` 让样式页在淡入的第一帧就组合
            // （内容还是全透明，但手势屏蔽当场生效）；关闭动画期间 styleReveal > 0 保持
            // 组合，内容淡出完才卸载 —— 不能再用 if (showStylePage) 瞬间摘掉。
            if (showStylePage || styleReveal.value > 0f) {
                PlayerStylePickerPage(
                    current = playerStyle,
                    reveal = styleReveal.value,
                    scrollState = stylePickerScroll,
                    state = state, vm = vm, videoSize = videoSize, appearance = appearance,
                    defaultCoverVariant = currentDefaultVariant, playlistName = playlistName,
                    queueTitle = queueTitle, onAttachPreviewVideo = styleVideoOutput::setPreviewView,
                    onBack = { showStylePage = false },
                    onConfirm = confirmPlayerStyle
                )
            }
        }
        return
    }

    // ---- 竖屏播放页样式（9-11，从 Halcyon 移植，见 ui/player/styles/）：
    //      HALCYON / Apple Music / 沉浸歌词。结构与横屏分支同款：
    //      背景在各页内部自绘（StylePageBackground），内容随 styleHide 淡出。
    if (isPortraitHalcyonStyle(displayedPlayerStyle)) {
        PlayerStyleStartupGuard("halcyon_styles_pending")
        Box(Modifier.fillMaxSize()) {
            val rawAlpha = if (isClosing) ((entranceProgress - 0.28f) / 0.72f).coerceIn(0f, 1f) else entranceProgress.coerceIn(0f, 1f)
            val pageContentAlpha = rawAlpha * (1f - styleHide.value).coerceIn(0f, 1f)
            PortraitPlayerMenuHost(
                onOpenStylePage = { showStylePage = true },
                onOpenInfo = { showMenuInfo = true },
                onOpenPlaylist = { vm.clearActionError(); showMenuPlaylists = true },
                dialogVisible = showMenuInfo || showMenuPlaylists,
                contentAlpha = (1f - styleHide.value).coerceIn(0f, 1f),
                dialog = playerMenuDialog
            ) {
                when (displayedPlayerStyle) {
                    com.pocket.tune.ui.player.styles.PlayerStyleHalcyon -> HalcyonPlayerPage(
                        backgroundBackdrop = homeContentBackdrop ?: playerControlsBackdrop,
                        state = state,
                        appearance = appearance,
                        defaultCoverVariant = currentDefaultVariant,
                        backgroundProgress = backgroundProgress,
                        contentAlpha = pageContentAlpha,
                        transitionProgress = transitionProgress,
                        playlistName = playlistName,
                        queueTitle = queueTitle,
                        onClose = onClose,
                        onToggle = vm::toggle,
                        onNext = vm::next,
                        onPrevious = vm::previous,
                        onSeek = vm::seekTo,
                        onScrubStart = vm::beginScrub,
                        onScrubEnd = vm::endScrub,
                        onCycleMode = { vm.cycleMode(includeReverse = false) },
                        onPlaySong = { songId -> vm.playFromQueue(songId) },
                        backgroundPaused = pickerOpaque
                    )
                    com.pocket.tune.ui.player.styles.PlayerStyleAppleMusic -> AppleMusicPlayerPage(
                        backgroundBackdrop = homeContentBackdrop ?: playerControlsBackdrop,
                        state = state,
                        appearance = appearance,
                        defaultCoverVariant = currentDefaultVariant,
                        backgroundProgress = backgroundProgress,
                        contentAlpha = pageContentAlpha,
                        transitionProgress = transitionProgress,
                        playlistName = playlistName,
                        queueTitle = queueTitle,
                        onClose = onClose,
                        onToggle = vm::toggle,
                        onNext = vm::next,
                        onPrevious = vm::previous,
                        onSeek = vm::seekTo,
                        onScrubStart = vm::beginScrub,
                        onScrubEnd = vm::endScrub,
                        onCycleMode = { vm.cycleMode(includeReverse = false) },
                        onPlaySong = { songId -> vm.playFromQueue(songId) },
                        backgroundPaused = pickerOpaque
                    )
                    else -> ImmersiveLyricsPage(
                        backgroundBackdrop = homeContentBackdrop ?: playerControlsBackdrop,
                        state = state,
                        appearance = appearance,
                        defaultCoverVariant = currentDefaultVariant,
                        backgroundProgress = backgroundProgress,
                        contentAlpha = pageContentAlpha,
                        transitionProgress = transitionProgress,
                        playlistName = playlistName,
                        queueTitle = queueTitle,
                        onClose = onClose,
                        onToggle = vm::toggle,
                        onNext = vm::next,
                        onPrevious = vm::previous,
                        onSeek = vm::seekTo,
                        onScrubStart = vm::beginScrub,
                        onScrubEnd = vm::endScrub,
                        onCycleMode = { vm.cycleMode(includeReverse = false) },
                        onPlaySong = { songId -> vm.playFromQueue(songId) },
                        backgroundPaused = pickerOpaque
                    )
                }
            }
            if (showStylePage || styleReveal.value > 0f) {
                PlayerStylePickerPage(
                    current = playerStyle,
                    reveal = styleReveal.value,
                    scrollState = stylePickerScroll,
                    state = state, vm = vm, videoSize = videoSize, appearance = appearance,
                    defaultCoverVariant = currentDefaultVariant, playlistName = playlistName,
                    queueTitle = queueTitle, onAttachPreviewVideo = styleVideoOutput::setPreviewView,
                    onBack = { showStylePage = false },
                    onConfirm = confirmPlayerStyle
                )
            }
        }
        return
    }

    // 用户 2026-10-23：「倒序」只在视频播放页保留，经典页不要这一档。
    // 从视频页带着倒序切回经典时，这里顺手归位到顺序，否则模式按钮会显示
    // 一个用户以为已经删掉的状态。
    LaunchedEffect(state.mode) {
        if (!previewOnly && state.mode == PlayMode.REVERSE) vm.cycleMode(includeReverse = false)
    }

    // 封面墙容器顶边 y（root 坐标）—— 双击暂停的分界线 = 墙顶 + 用户手画的弧线形状（pauseBoundaryShape）。
    var coverWallTopY by remember { mutableFloatStateOf(0f) }

    // 左右切歌手势的下边界跟随底部控制栏顶部；上方留一点间隔，不移动控制栏本身。
    var swipeGestureBoundaryY by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    val latestSwipeGestureBoundaryY by rememberUpdatedState(swipeGestureBoundaryY)

    PortraitPlayerMenuHost(
        onOpenStylePage = { showStylePage = true },
        onOpenInfo = { showMenuInfo = true },
        onOpenPlaylist = { vm.clearActionError(); showMenuPlaylists = true },
        dialogVisible = showMenuInfo || showMenuPlaylists,
        contentAlpha = (1f - styleHide.value).coerceIn(0f, 1f),
        dialog = playerMenuDialog,
        enabled = !previewOnly,
        overlay = {
            if (showStylePage || styleReveal.value > 0f) {
                PlayerStylePickerPage(
                    current = playerStyle,
                    reveal = styleReveal.value,
                    state = state, vm = vm, videoSize = videoSize, appearance = appearance,
                    defaultCoverVariant = currentDefaultVariant, playlistName = playlistName,
                    queueTitle = queueTitle, onAttachPreviewVideo = styleVideoOutput::setPreviewView,
                    scrollState = stylePickerScroll,
                    onBack = { showStylePage = false },
                    onConfirm = confirmPlayerStyle
                )
            }
        },
        modifier = Modifier
            .pointerInput(Unit) {
                // 双击屏幕空白处 = 播放/暂停（用户 2026-10-04 要求）。
                // ⚠️ 2026-10-05 收窄双击区域：**只有封面墙下方**才允许双击暂停，
                //    封面墙区域及其上方双击一律不响应 —— 快速连点两侧卡片切歌时，
                //    手指偶尔落在卡片之间的空隙/还没补位的槽位上（卡片缩放后彼此之间有空隙，
                //    且 ±3 号隐形槽不画内容），两次这样的点击落进双击窗口就会误触发暂停，
                //    表现就是"连点一两秒突然卡一下（其实是暂停了）"。
                // 点在封面/按钮/进度条上时子组件自己消费事件，这里不会触发，互不打架；
                // 也和下面的左右滑切歌不冲突（双击没有位移，进不了拖动判定）。
                detectTapGestures(onDoubleTap = { pos ->
                    // 用户 2026-10-31（本轮）：样式页开着或正在淡入淡出时，底下的播放页 UI
                    // 已在淡出/还没淡回 —— 双击暂停不许隔空触发（styleReveal 一动即拦）。
                    if (transitionProgress >= 0.99f && styleHide.value <= 0.001f && styleReveal.value <= 0.001f) {
                        // 2026-10-05 用户定义的折线分界线：不同 x 用不同 y 判定，
                        // 按 pauseBoundaryShape 的段线性插值（1/5号线低、2/4号线中、3号线高，斜线过渡）。
                        val xNorm = pos.x / with(density) { config.screenWidthDp.dp.toPx() }
                        val boundaryY = coverWallTopY + with(density) { pauseBoundaryY(xNorm).dp.toPx() }
                        if (pos.y > boundaryY) vm.toggle()
                    }
                })
            }
            // ⚠️ key 不放 wallCovers（2026-10-06）：旧版墙列表一变（切模式/队列刷新）整个
            //    手势检测协程就被取消重建，**进行中的拖动**被腰斩 —— onDragEnd 永远不触发、
            //    coverOffset 停在半路、pendingSteps 残留。手势体内只读状态（coverOffset /
            //    pendingSteps / wallCovers.size 都在调用时现读），key 放几何参数即可：
            //    只有旋转屏幕这类真正改 spacing 的变化才值得重启检测。
            .pointerInput(threshold, spacing) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 用户 2026-10-31（本轮）：样式页开着或转场中不许隔空切歌（左右滑换歌被挡）。
                    if (transitionProgress < 0.99f || down.position.y >= latestSwipeGestureBoundaryY ||
                        styleHide.value > 0.001f || styleReveal.value > 0.001f
                    ) {
                        // Leave events below the boundary to the seek bar and controls.
                        return@awaitEachGesture
                    }

                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        if (!switching && !reordering) {
                            dragging = true
                            pendingSteps = 0
                            dragVelocity = 0f
                            lastDragAt = 0L
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { coverOffset.stop() }
                            change.consume()
                            lastDragAt = System.currentTimeMillis()
                            if (overSlop != 0f) scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                coverOffset.snapTo(coverOffset.value + overSlop)
                                pendingSteps += normalizeOffset()
                            }
                        }
                    }

                    if (drag != null && dragging) {
                        horizontalDrag(drag.id) { change ->
                            val amount = change.position.x - change.previousPosition.x
                            val now = System.currentTimeMillis()
                            if (lastDragAt != 0L) {
                                val dt = (now - lastDragAt).coerceAtLeast(1L)
                                dragVelocity = amount / dt * 1000f
                            }
                            lastDragAt = now
                            if (!switching) scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                coverOffset.snapTo(coverOffset.value + amount)
                                // Rebase content whenever the drag crosses half a card.
                                pendingSteps += normalizeOffset()
                            }
                            change.consume()
                        }

                        dragging = false
                        val v = coverOffset.value
                        val flung = abs(dragVelocity) > 650f && abs(v) > spacing * 0.06f
                        // 单曲队列没有「半格归一化」，慢慢拖也不会累积 pendingSteps；
                        // 只要真的拖过半张卡，就按"换了一格"提交 —— 否则慢慢拖一整张再松手，
                        // 卡片弹回原位、歌也不重播，等于这次滑动完全没发生。
                        val singleCommit = wallCovers.size <= 1 && abs(v) >= spacing * 0.5f
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val already = pendingSteps
                            try {
                                when {
                                    already != 0 -> settleDrag()
                                    singleCommit -> slideBy(if (v < 0f) 1 else -1)
                                    flung -> slideBy(if (dragVelocity < 0f) 1 else -1)
                                    else -> settleDrag()
                                }
                            } catch (e: CancellationException) {
                                visualPending = false
                            } catch (e: Exception) {
                                visualPending = false
                            }
                        }
                    }
                }
            }
    ) {
        // ---- 动态氛围背景：封面模糊铺满全屏 + 压暗，换歌 Crossfade 平滑过渡 ----
        // 2026-10-03 用户拍板：回到"封面模糊铺满"，但更模糊（100dp）、换歌平滑过渡。
        // 参数集中在 PlayerBackdrop.kt 顶部的 PlayerBackdropSpec。
        // ⚠️ 背景目标封面 = **视觉中心槽位**（slotBound[3] = slot 0 绑定的歌）的封面路径。
        //    它与封面墙读同一份绑定（centerIdx + slotBound），在提交点同步变化 →
        //    背景与视觉墙同帧响应，不再有"墙已经换了、背景还停 2~3 秒"（2026-10-04）。
        //    ⚠️ 空队列：视觉中心是默认封面（artworkPath=null）→ 背景走 emptyGradient 渐变，保持原样。
        val nCenter = wallCovers.size
        val visualCenterPath =
            if (nCenter <= 0) null
            else wallCovers[slotBound[WallRadius].coerceIn(0, nCenter - 1)].artworkPath
        // 用户 2026-11-02：背景要跟的是「正中那张卡此刻画的花色」。空库走会话款号；
        // 队列非空但正中那首还没有封面（云端歌 / 电台预载常见，画面上就是默认花色）时，
        // 正中卡画的是 coverPlaceholderVariant(boundIdx) —— 背景必须用同一个映射取色。
        // 旧版恒读 currentDefaultVariant，而它只在空库时被 rotateSlots 推进，队列一到位
        // 就冻结：用户怎么切卡，静止/流光/歌词三档背景都纹丝不动。
        val liveCenterVariant = if (arrangedCovers.isEmpty()) currentDefaultVariant
        else coverPlaceholderVariant(slotBound[WallRadius].coerceIn(0, nCenter - 1))
        // 队列非空且正中没有真封面时，把实时款号报给 Activity 层（根层流光 / 底栏徽章跟随）。
        LaunchedEffect(liveCenterVariant, arrangedCovers) {
            if (arrangedCovers.isEmpty()) return@LaunchedEffect
            val center = wallCovers.getOrNull(slotBound[WallRadius]) ?: return@LaunchedEffect
            if (center.artworkPath.isNullOrBlank()) onDefaultCoverChanged(liveCenterVariant)
        }
        val backdrop = remember { SettledBackdrop(visualCenterPath) }
        SideEffect {
            backdrop.update(visualCenterPath, switching || clickAnimating || dragging || visualPending || reordering)
        }
        // ---- 背景 ----
        // 用户 2026-10-30（第十四轮）：进出场只允许"淡淡的淡入淡出"，动作只有 alpha、没有位移。
        // 照搬「云端每日推荐」的节奏（HomePagerSection 的 DiscoverFocusPanel：进 260ms / 出 180ms、
        // FastOutSlowIn），时间线由 MainActivity 统一驱动：
        //   ① 首页 UI 150ms 淡淡消失 → ② 本页背景 200ms 升起 → ③ 本页 UI 260ms 淡淡出现。
        // 背景用 backgroundProgress，内容和背景分开，避免"控件整块啪一下冒出来"。
        val backdropAlpha = backgroundProgress.coerceIn(0f, 1f)
        // 内容：比背景晚 28% 才开始淡入，纯 alpha 铺满整段，没有任何平移/缩放。
        // 用户 2026-10-31（本轮）：再乘 (1 - styleHide) —— 进「播放器样式」页时本页 UI
        // 用「首页 UI 消失」同款 180ms 淡出（见 styleHide 注释）。这层 Column 只有 UI：
        // 上面那个背景 Box（静止模糊封面 / 流光 / 绚丽歌词）不在这个 alpha 里，背景不动。
        val rawAlpha = if (isClosing) ((entranceProgress - 0.28f) / 0.72f).coerceIn(0f, 1f) else entranceProgress.coerceIn(0f, 1f)
        val contentAlpha = rawAlpha * (1f - styleHide.value)
        // 用户 2026-10-30：首页与我的、播放器页面各有一组背景设置。
        // 两边选同一档时，本页背景和首页根层那张「像素完全重合」——同一个 SharedFlowClock、
        // 同一套 light 配色、同一张封面，所以这里老老实实跟着 backgroundProgress 淡入淡出，
        // 屏幕上看到的就是"背景压根没动"；两档不同时，这一步自然成了交叉淡入淡出。
        // ⚠️ 之前这里漏传 light：首页按浅色取色、播放器按深色取色，同一档苹果流光在两边
        //    颜色不同，看着就像"不是同一个背景"。
        // ⚠️ 背景必须跟着 backgroundProgress 走，不能在同档时写死 1f —— 退出时这块不透明背景会
        //    把正在淡入的首页 UI 盖住，用户看到的就是"首页啪一下出现"。
        val playerFlowStyle = com.pocket.tune.data.repo.playerFlowKind(appearance.flowPlayerStyle)
        val playerLight = MaterialTheme.colorScheme.surface.luminance() >= 0.5f
        val hasRealMusic = state.hasQueue && state.songId != null && state.songId != 0L
        val flowInk = remember(backdrop.path, playerFlowStyle) { mutableStateOf<Boolean?>(null) }
        val reportLuma: (Float) -> Unit = remember(flowInk) {
            { luma ->
                val darkInk = useDarkSpectrumInk(luma, flowInk.value)
                if (flowInk.value != darkInk) flowInk.value = darkInk
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(
                    playerControlsBackdrop,
                    captureEnabled = { !pickerOpaque },
                    reuseRecordedLayer = true
                )
        ) {
            if (previewOnly) {
                com.pocket.tune.ui.player.styles.StylePageBackground(
                    artworkPath = backdrop.path, hasQueue = state.hasQueue,
                    defaultCoverVariant = liveCenterVariant, appearance = appearance,
                    isPlaying = state.isPlaying, positionMs = state.positionMs,
                    backgroundAlpha = 1f, modifier = Modifier.fillMaxSize()
                )
            } else {
                PlayerAmbientBackdrop(
                    artworkPath = backdrop.path,
                    fallbackBase = Color(0xFF1C1B1F),
                    // 无封面或使用默认封面时：背景采用与默认封面同款的品牌渐变，和默认封面色彩呼应，不再黑底
                    // 用户 2026-10-30（本轮）：渐变要跟着"首页正中那张默认封面"的款号走 ——
                    // 以前恒传 brandCoverGradient()（永远蓝青），用户在首页拨到粉色/蜜桃那张，
                    // 进播放页背景还是蓝的，看着就是"背景没有取色"。
                    emptyGradient = com.pocket.tune.ui.components.defaultCoverGradient(liveCenterVariant),
                    blurSupported = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // 选了流光背景时这张「静止的模糊封面」必须彻底让位：它原本压在流光
                            // 底下，流光渐入的那几百毫秒以及流光未就绪时会透出来，用户看到的就是
                            // "进播放器还是那张静止背景"。
                            // 用户 2026-11-03：只有真正有音乐时才让位；装饰态（无歌）下必须由 PlayerAmbientBackdrop 显示当前默认封面的渐变底色
                            alpha = if (hasRealMusic && playerFlowStyle != 0) 0f else backdropAlpha
                        }
                )
                // 用户 2026-10-30（第十六轮）：流光背景已经搬到根层（MainActivity.PlayerFlowBackground），
                // 由 playerBgAlpha 统一驱动"进也它、出也它"。本页这层是玻璃采样源（playerControlsBackdrop
                // 录的就是这个 Box），流光档下玻璃折射靠它，所以必须常驻。
                //
                // 2026-11-07（丙5 任务4 根因）：旧版 backgroundProgress > 0.999 才组合这一层 ——
                // 全部 UI 浮现完约 0.2~0.3 秒后它才瞬间出现（FlowBackdrop 的 opacity 首组合直接
                // 吸附到 1），而新实例的苹果渲染器还没产出第一帧 CPU 流光画面，先显示的是「静态
                // 模糊源封面」，与根层正在播的动态流光瞬时互换，第一帧生成完再瞬时切回 —— 就是
                // 用户实测的「模糊层瞬间消失又瞬间恢复」。现在改为**全程组合 + alpha 跟
                // backdropAlpha**：预热（静态源→第一帧）发生在 alpha≈0 的进场时段，落定时这层
                // 已经是动态流光帧、与根层像素重合；退场时 alpha 随背景进度淡出，让位给根层的
                // 交叉淡化（等效旧版「>0.999 才在场」的意图，但不再有任何瞬时切换）。
                // 配套 FlowBackdrop 新增 waitRendererReady：首个 base 也要等渲染器第一帧才淡入，
                // 静态模糊源永远不会被看见。
                // 用户 2026-11-03：装饰态（无歌）绝不触发 FlowBackdrop，只有真正有音乐时才触发！
                if (hasRealMusic) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.pocket.tune.ui.player.flow.LocalFlowBottomLumaSink provides reportLuma
                    ) {
                        com.pocket.tune.ui.player.flow.FlowBackdrop(
                            path = backdrop.path.takeIf { state.hasQueue }, settings = appearance,
                            style = playerFlowStyle, isPlaying = state.isPlaying,
                            positionMs = state.positionMs, light = playerLight,
                            // 用户 2026-10-30：没播音乐时流光/歌词也按当前默认封面款式渲染。
                            // 用户 2026-11-02：改读实时正中款号 —— 队列非空但无封面时也跟着切卡变。
                            defaultCoverVariant = liveCenterVariant,
                            appleSpeed = appearance.flowPlayerAppleSpeed,
                            beautifulSpeed = appearance.flowPlayerBeautifulSpeed,
                            waitRendererReady = true,
                            paused = pickerOpaque,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = backdropAlpha }
                        )
                    }
                }
            }
        }

        if (!pickerOpaque && contentAlpha > 0.001f) Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // 用户 2026-10-30（第十四轮）：只要淡入淡出，不要位移。
                    // 上一版这里挂了 translationY = -(1-alpha)*28dp（照抄 DiscoverFocusPanel 的
                    // "从上方落位"），用户看到的就是"控件像从某个地方瞬间移出来"。已删掉。
                    alpha = contentAlpha
                }
                .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBars))
        ) {
            // ---- 顶栏：收起 · 歌单名胶囊 · 三个点 ----
            val topGlassMaterial = LocalGlassMaterial.current
            val isTopCardMode = topGlassMaterial.blurRadius == 0.dp && topGlassMaterial.refractionHeight == 0.dp
            val topControlContentColor = if (isTopCardMode && LocalCatalogColors.current.isLight) Color(0xFF1C1B1F) else Color.White

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .graphicsLayer {
                        alpha = ((transitionProgress - 0.25f) / 0.75f).coerceIn(0f, 1f)
                        translationY = -24.dp.toPx() * (1f - transitionProgress)
                    }
            ) {
                // 顶栏液态玻璃控件交互（参考首页右上角三个控件）：按压温和膨大 1.15 倍 + 受控拖动（松手回弹）
                val collapseInteraction = rememberInteractiveHighlight()
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .liquify(
                            shape = CircleShape,
                            material = topGlassMaterial,
                            backdrop = playerControlsBackdrop,
                            interaction = collapseInteraction,
                            dragging = true,
                            stretching = false,
                            interactiveHighlight = false,
                            shadow = null,
                            layerBlock = {
                                val pressScale = 1f + 0.15f * collapseInteraction.pressProgress
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowLeft,
                        contentDescription = "收起播放器",
                        tint = topControlContentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val maxCapsuleWidth = (maxWidth - 24.dp).coerceAtLeast(60.dp).coerceAtMost(208.dp)
                    com.pocket.tune.ui.player.styles.PlayerTopCaptionCapsule(
                        // 2026-11-05：胶囊只留模块名，结尾的「10.06-11.04」这类日期区间
                        // 一律剥掉（与 Halcyon / Apple / 沉浸歌词三页共用 queueCaption）。
                        caption = com.pocket.tune.ui.player.styles.queueCaption(playlistName, queueTitle),
                        isPlaying = state.isPlaying,
                        backdrop = playerControlsBackdrop,
                        contentColor = topControlContentColor,
                        maxCapsuleWidth = maxCapsuleWidth,
                        material = topGlassMaterial
                    )
                }

                PlayerMoreMenuButton(playerControlsBackdrop, topControlContentColor)
            }

            // ---- 封面墙：五张的位置/大小/角度/透明度/圆角**全部读 [CoverWallSpec] 那张表** ----
            val coverSize = with(density) { (config.screenWidthDp * CoverWallSpec.sizeFactor).dp.toPx() }
            val screenWpx = with(density) { config.screenWidthDp.dp.toPx() }
            val screenHpx = with(density) { config.screenHeightDp.dp.toPx() }
            // ⚠️ 空队列时也要摆五张（默认封面），所以读 wallCovers（墙实际读取的那份列表，
            //    换排列时它在模糊峰值才和槽位重建同帧原子地换，杜绝"旧索引 × 新列表"闪帧）。
            val n = wallCovers.size

            // 容器变换几何计算：以 sourceSpec 或 bottomBadgeBounds 为起点，以封面墙中心卡为终点
            val defaultSource = remember(screenWpx, screenHpx) {
                ContainerSourceSpec.fallback(screenWpx, screenHpx, density.density)
            }
            val activeSource = sourceSpec ?: bottomBadgeBounds?.let {
                ContainerSourceSpec(it, cornerRadiusDp = (it.width / 2f / density.density).dp, isCircle = true, sourceId = "bottom_badge")
            } ?: defaultSource

            val startCenterX = activeSource.bounds.center.x
            val startCenterY = activeSource.bounds.center.y
            val startSize = maxOf(activeSource.bounds.width, activeSource.bounds.height)
            val startScale = (startSize / coverSize).coerceIn(0.05f, 2f)
            val targetCenterXInRoot = screenWpx / 2f
            val targetCenterYInRoot = coverWallTopY + with(density) { (CoverWallSpec.yAt(0f) + CoverWallSpec.baseYDp).dp.toPx() } + coverSize / 2f
            val deltaX = startCenterX - targetCenterXInRoot
            val deltaY = startCenterY - targetCenterYInRoot

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { (config.screenWidthDp * CoverWallSpec.wallHeightFactor).dp })
                    .onGloballyPositioned { coords ->
                        // 分界线形状的基准 = 封面墙顶边；具体每一点的 y 由 pauseBoundaryY(xNorm)
                        // 查用户手画的弧线得到（2026-10-05 用户手画，替代原来的水平直线）。
                        coverWallTopY = coords.positionInRoot().y
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                if (n > 0 && centerIdx >= 0) {
                    // 固定铺开5张；超出队列就环绕取另一头的歌，保证任何时候左右都有封面。
                    //
                    // ⚠️ 槽位内容 = slotBound 绑定缓存（动画期间恒定，不随几何重算）：
                    //    切歌动画/拖动全程没有任何一张卡换内容（零重组、零闪帧），
                    //    内容只在提交点（rotateSlots/rebuildSlotsAt）整体轮转。
                    //
                    // ⚠️ 层级 = zIndex 跟随【实时位置 p】：zIndex = -|p|，越靠近中心（p→0）
                    //    越顶 —— 动画中途"正在进中心的那张"自然压过"正在退出的那张"，
                    //    停稳后新中心 = 最顶。（Compose 的 GraphicsLayerScope 没有 zIndex，
                    //    须用布局级 Modifier.zIndex；p 只依赖 coverOffset 一个状态，动画期间
                    //    仅这几张卡的层级重算，内容零重绑。）
                    //
                    // 卡片本身 = 外层 Box（几何/透明度/描边/点击）+ 内层两层画面：
                    //   - 清晰层：CoverImage 已是【同步位图缓存】（切歌换内容那帧立即显示新图，
                    //     不残留旧封面 —— 修"闪一帧上一首"）；
                    //   - 模糊层（仅非中心卡、且 modeBlur>0 时存在）：固定 ModeBlurRadius
                    //     kernel + alpha=modeBlur —— 顺序/单曲循环稳态没有模糊层，切歌轮转内容时
                    //     不重建 blur 离屏渲染 → 不闪（Haze #732 同类问题）。
                    //     模糊层 = **先整图模糊、后卡片圆角裁剪**（0.9.73 修复四角模糊不完整，
                    //     原 `.blur().clip()` 实际是先裁后糊，圆角外采样被裁掉 → 四角缺模糊）。
                    CoverWallSpec.drawOrder.forEach { off ->
                        // This is a circular queue; clamping a stale edge index duplicates the
                        // first/last cover and can create a visible sliver during a queue resize.
                        val boundIdx = Math.floorMod(slotBound[off + WallRadius], n)
                        val cover = wallCovers.getOrNull(boundIdx) ?: return@forEach
                        // ⚠️ key 里不能再带 cover.songId（用户 2026-10-23：随机播放切换时闪、
                        //    停下后封面还变）。带动 songId 意味着每次随机换排列、每格内容一变，
                        //    这一格就整棵重建：新 CoverImage 重新绑定、ReorderingCover 的
                        //    「旧图垫底 + blend 交叉淡化」直接作废 —— 看到的就是硬闪一下。
                        //    只按槽位 key，内容变化交给 ReorderingCover 的 previous/blend 去淡。
                        key(centerSlot + off) {
                        // The cover becomes the front layer only after crossing the midpoint.
                        // Whole-slot quantization avoids the old half-slot bias that swapped
                        // side layers at the start of a tap animation.
                        val layerOrder by remember(off) { derivedStateOf {
                            -abs((off + roundWallSlot(wallOffset / spacing)).toFloat())
                        } }
                        val isCenter = (off == 0)
                        val circleCornerDp = with(density) { (coverSize / 2f).toDp() }
                        val targetCornerDp = CoverWallSpec.cornerOf(off).dp
                        val startCornerDp = if (activeSource.isCircle) {
                            circleCornerDp
                        } else {
                            activeSource.cornerRadiusDp / startScale
                        }
                        val cardCornerDp = lerp(startCornerDp, targetCornerDp, transitionProgress)
                        val cardShape = RoundedCornerShape(cardCornerDp)
                        Box(
                            modifier = Modifier
                                .size(with(density) { coverSize.toDp() })
                                .zIndex(layerOrder)
                                .graphicsLayer {
                                    val p = off + wallOffset / spacing
                                    val baseScale = CoverWallSpec.scaleAt(p)
                                    val targetX = CoverWallSpec.xAt(p) * screenWpx
                                    val targetY = (CoverWallSpec.yAt(p) + CoverWallSpec.baseYDp).dp.toPx()

                                    if (isCenter) {
                                        val scaleProg = startScale + (1f - startScale) * transitionProgress
                                        scaleX = baseScale * scaleProg
                                        scaleY = baseScale * scaleProg
                                        translationX = targetX + deltaX * (1f - transitionProgress)
                                        translationY = targetY + deltaY * (1f - transitionProgress)
                                        rotationZ = CoverWallSpec.rotationAt(p)
                                        alpha = CoverWallSpec.alphaAt(p)
                                    } else {
                                        val slideProgress = ((transitionProgress - 0.15f) / 0.85f).coerceIn(0f, 1f)
                                        val easedSlide = FastOutSlowInEasing.transform(slideProgress)
                                        val scaleProg = startScale + (1f - startScale) * transitionProgress
                                        scaleX = baseScale * scaleProg
                                        scaleY = baseScale * scaleProg
                                        translationX = targetX * easedSlide + deltaX * (1f - transitionProgress)
                                        translationY = targetY + deltaY * (1f - transitionProgress)
                                        rotationZ = CoverWallSpec.rotationAt(p) * easedSlide
                                        alpha = CoverWallSpec.alphaAt(p) * easedSlide
                                    }
                                }
                                .clip(cardShape)
                                .drawWithContent {
                                    drawContent()
                                    val stroke = 1.dp.toPx()
                                    val cornerPx = with(density) { cardCornerDp.toPx() }
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.22f * transitionProgress),
                                        topLeft = Offset(stroke / 2f, stroke / 2f),
                                        size = Size(size.width - stroke, size.height - stroke),
                                        cornerRadius = CornerRadius(
                                            (cornerPx - stroke / 2f).coerceAtLeast(0f)
                                        ),
                                        style = Stroke(width = stroke)
                                    )
                                }
                        ) {
                            ReorderingCover(
                                path = cover.artworkPath,
                                // 拖动/点击切歌：瞬时换图 —— 那一帧几何正好挪一格，屏幕上的图本来就一样，
                                // 交叉淡入反而会"滑完再糊一下"（见 CoverImage 注释）。
                                // 切播放模式的换排列走的是「先糊一下、糊着换内容、再变清晰」的脉冲，
                                // 也不需要 AnimatedContent。
                                previous = previousSlotCovers?.getOrNull(off + WallRadius),
                                blend = reorderBlend.asState(),
                                modifier = Modifier.fillMaxSize(),
                                // 款式按队列下标取（boundIdx 就是源队列下标）：相邻两卡必不重样，
                                // 同一首歌在墙/轨/底栏三处同一款（用户 2026-10-29）。
                                // 用户 2026-10-30（本轮）：空库时改用首页封面轨报上来的款号，
                                // 正中那张 = 首页正中那张（以前恒按中心下标 0 取，永远是蓝青）。
                                placeholderVariant = if (arrangedCovers.isEmpty()) {
                                    Math.floorMod(currentDefaultVariant + off, defaultCoverCount)
                                } else {
                                    coverPlaceholderVariant(boundIdx)
                                },
                                placeholderIcon = {
                                    // 音符作独立层：1/scaleProg 反向补偿，抵消外层卡片缩放，
                                    // 保证形变全程音符像素大小恒定（中心卡/侧卡都适用）
                                    val scaleProg = startScale + (1f - startScale) * transitionProgress
                                    Icon(
                                        imageVector = MusicNoteIcon,
                                        contentDescription = null,
                                        tint = brandCoverNoteTint().copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .graphicsLayer {
                                                val counter = if (scaleProg > 0.001f) 1f / scaleProg else 1f
                                                scaleX = counter
                                                scaleY = counter
                                            }
                                    )
                                }
                            )
                            // 模糊层：固定 kernel，alpha = modeBlur × 位置权重（2026-10-04 重写）。
                            // ⚠️ 权重跟随【实时位置 p】而不是槽位号：|p|→0（滑进中心）渐清晰、
                            //    |p|→1（离开中心）渐模糊 —— 随机模式点下一首时，蓝卡"从模糊变清晰"
                            //    滑进中心、红卡"从清晰变模糊"退出去，切歌提交帧两侧权重连续，
                            //    不再有"到位瞬间糊/清突变"（旧版按槽位恒模糊，到位那帧才突然变清晰）。
                            //    权重在 graphicsLayer 的 draw 阶段读 coverOffset —— 只重绘不重组。
                            //    静止时中心卡 p=0 → 权重 0 → 中心卡永远清晰（和旧版一致）。
                            if (modeBlur.value > 0f) {
                                // 0.9.73 修复"四角模糊不完整"：
                                // 1) 顺序改成【先模糊整图、后裁剪圆角】——原 `.blur().clip()`
                                //    里 clip 在 modifier 链内层，实际绘制是"先裁后糊"，
                                //    模糊采样被圆角裁掉 → 四角模糊缺失/有清晰边；
                                // 2) corner = 0.dp：去掉 CoverImage 内部 12dp 圆角预裁剪
                                //    （它同样会在模糊前裁掉圆角外内容）。
                                //    现在 = 整图模糊 → 卡片圆角裁剪，四个角都有完整模糊。
                                ReorderingCover(
                                    path = cover.artworkPath,
                                    previous = previousSlotCovers?.getOrNull(off + WallRadius),
                                    blend = reorderBlend.asState(),
                                    corner = 0.dp,
                                    // 与清晰层同一套款号（空库跟着首页封面轨走）。
                                    placeholderVariant = if (arrangedCovers.isEmpty()) {
                                        Math.floorMod(currentDefaultVariant + off, defaultCoverCount)
                                    } else {
                                        coverPlaceholderVariant(boundIdx)
                                    },
                                    noteSize = 48.dp,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(cardShape)
                                        .blur(ModeBlurRadius)
                                        .graphicsLayer {
                                            val p = off + wallOffset / spacing
                                            val t = abs(p).coerceIn(0f, 1f)
                                            // smoothstep：中心附近变化平缓，离开中心后快速模糊
                                            val w = t * t * (3f - 2f * t)
                                            alpha = modeBlur.value * w
                                        }
                                )
                            }
                        }
                        }
                    }
                    // Fixed hit regions keep 1/5 responsive while their artwork is moving away.
                    for (off in listOf(-2, 2, -1, 1, 0)) {
                        Box(Modifier
                            .size(with(density) { (coverSize * CoverWallSpec.scaleAt(off.toFloat())).toDp() })
                            .zIndex(10f - abs(off))
                            .graphicsLayer {
                                translationX = CoverWallSpec.xAt(off.toFloat()) * screenWpx
                                translationY = (CoverWallSpec.yAt(off.toFloat()) + CoverWallSpec.baseYDp).dp.toPx() +
                                    coverSize * (1f - CoverWallSpec.scaleAt(off.toFloat())) / 2f
                                rotationZ = CoverWallSpec.rotationAt(off.toFloat())
                            }
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(
                                enabled = transitionProgress >= 0.99f,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (off != 0) {
                                    cancelPendingPlaybackCheck()
                                    clickInputPending = true
                                    clickQueue.trySend(off)
                                }
                            })
                    }
                } else {
                    CoverImage(
                        path = state.artworkPath,
                        modifier = Modifier
                            .size(with(density) { coverSize.toDp() })
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp)),
                        // 空库时正中这张就是首页封面轨那张（用户 2026-10-30）。
                        placeholderVariant = if (arrangedCovers.isEmpty()) {
                            Math.floorMod(currentDefaultVariant, defaultCoverCount)
                        } else {
                            coverPlaceholderVariant(centerIdx.coerceAtLeast(0))
                        },
                        noteSize = 48.dp
                    )
                }
            }

            // ---- 歌名 · 歌手 ----
            // 视口宽度 = 正中间那张（最大、正在播放）卡片的边长 + 它的 1/3：
            //   名字长度没超过这个宽度 → 原地不动；超过了才左右循环，两端用淡化带收边
            //   （照搬首页「粘贴链接」输入框那套淡化处理，不再有屏幕两侧的硬切边）。
            val nameViewportDp = config.screenWidthDp * CoverWallSpec.sizeFactor * (4f / 3f)
            // 上移量 = 中心卡底边 → 封面墙容器底边的那段空白，把名字顶边送到中心卡底边下方。
            // 歌词（远端曲目走歌词接口，本地曲目按歌名搜；无歌词则空列表）
            val lyricLines = rememberLyricLines(
                songId = state.songId,
                title = state.title,
                artist = state.artist,
                durationMs = state.durationMs
            )

            val centerCardBottomPx = with(density) {
                (CoverWallSpec.baseYDp + CoverWallSpec.yAt(0f)).dp.toPx()
            } + coverSize
            val nameRisePx = (
                with(density) { (config.screenWidthDp * CoverWallSpec.wallHeightFactor).dp.toPx() } -
                    centerCardBottomPx
                ).coerceAtLeast(0f)
            val titleNameStyle = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp,
                fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
            )
            val artistNameStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current)
            val nameMeasurer = rememberTextMeasurer()
            val titleName = state.title.ifBlank { if (state.hasQueue) "…" else "未在播放" }
            val viewportPx = with(density) { nameViewportDp.dp.toPx() }
            val titleWidth = remember(titleName, titleNameStyle) {
                nameMeasurer.measure(AnnotatedString(titleName), titleNameStyle, maxLines = 1, softWrap = false).size.width.toFloat()
            }
            val artistWidth = remember(state.artist, artistNameStyle) {
                nameMeasurer.measure(AnnotatedString(state.artist), artistNameStyle, maxLines = 1, softWrap = false).size.width.toFloat()
            }
            // Equal cycle durations keep both overflowing lines starting and stopping together.
            val bothOverflow = titleWidth > viewportPx && artistWidth > viewportPx
            val longestTravel = maxOf(titleWidth, artistWidth) + viewportPx / 3f
            fun nameVelocity(width: Float): Dp = if (bothOverflow && longestTravel > 0f)
                (30f * (width + viewportPx / 3f) / longestTravel).dp else 30.dp
            // 2026-11-07（丙3 任务1）：切歌时两行文字淡出→换内容→淡入（alpha 只叠加在
            // 原有 Column 上，字号/位置/内容规则零变化；走马灯测宽仍用实时文案，不影响）。
            FadeThroughSongMeta(key = state.songId, title = titleName, artist = state.artist) { alphaModifier, shownTitle, shownArtist ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        // 用户 2026-10-23：歌名再小一点，歌名+作者整体再往下一点点。
                        // 用户 2026-10-24：歌名和作者名整体再往下压一点，贴近歌词。
                        .offset { IntOffset(0, (-nameRisePx + 33.dp.toPx()).roundToInt()) }
                        .graphicsLayer {
                            alpha = ((transitionProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        }
                        .then(alphaModifier)
                ) {
                    ScrollingNameLine(
                        text = shownTitle,
                        // 用户 2026-10-23：歌名缩小一档（headlineSmall 24sp → 20sp），作者名不动。
                        style = titleNameStyle,
                        color = Color.White,
                        viewport = nameViewportDp.dp,
                        velocity = nameVelocity(titleWidth)
                    )
                    if (shownArtist.isNotBlank()) {
                        ScrollingNameLine(
                            text = shownArtist,
                            style = artistNameStyle,
                            color = Color.White.copy(alpha = 0.70f),
                            viewport = nameViewportDp.dp,
                            velocity = nameVelocity(artistWidth),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // ---- 歌词聚焦行：一句一句从上方落下，旧句先淡出 ----
            // 没有歌词时这块只是留白，不显示占位文案（播放页已经够满）。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    // 用户 2026-10-23：歌词整块再往上抬一点 —— 底部留出 88dp 后，居中点自然上移
                    // 约 44dp，正好落在作者名和进度条之间偏上的位置（原版就是这个观感）。
                    .padding(bottom = 88.dp),
                contentAlignment = Alignment.Center
            ) {
                if (styleHide.value < 1f) ArcLyricsView(
                    lines = lyricLines,
                    positionMs = state.positionMs,
                    isPlaying = state.isPlaying,
                    durationMs = state.durationMs,
                    // Use white for sung glyphs on every artwork background.
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ---- 底部：液态玻璃 dunk 栏（真折射 + 色散）+ 律动条 ----
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    // 0.9.73 用户要求：旋律条"贴近手机底部"（之前 bottom=24dp 悬空，
                    // 是 0.9.70 用户"往上移一点"加的；现在要求直接贴底，去掉上移余量）。
                    .padding(top = 8.dp, bottom = 0.dp)
                    .graphicsLayer {
                        alpha = ((transitionProgress - 0.3f) / 0.7f).coerceIn(0f, 1f)
                        translationY = 24.dp.toPx() * (1f - transitionProgress)
                    }
            ) {
                GlassDunkBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    // 2026-11-07（丙3 任务2）：切歌时滑条从原位置平滑归零。
                    songKey = state.songId ?: 0L,
                    isPlaying = state.isPlaying,
                    mode = state.mode,
                    backdrop = playerControlsBackdrop,
                    accent = dominant,
                    onToggle = {
                        // ⚠️ 无音乐时点播放：3秒限制一次，持续一秒，快速点击不堆叠，退出立即消失
                        if (!vm.toggle()) {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastToastTime >= 3000L) {
                                lastToastTime = now
                                toastJob?.cancel()
                                activeToast?.cancel()
                                val toast = Toast.makeText(rootView.context, "还没有添加音乐，先去添加一首吧", Toast.LENGTH_SHORT)
                                activeToast = toast
                                toast.show()
                                toastJob = scope.launch {
                                    delay(1000L)
                                    toast.cancel()
                                    if (activeToast === toast) {
                                        activeToast = null
                                    }
                                }
                            }
                        }
                    },
                    onSeek = { vm.seekTo(it) },
                    onScrubStart = vm::beginScrub,
                    onScrubEnd = vm::endScrub,
                    onMode = { vm.cycleMode(includeReverse = false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            swipeGestureBoundaryY = coordinates.positionInRoot().y - with(density) { 8.dp.toPx() }
                        }
                )

                state.error?.let {
                    Text(
                        it,
                        color = cs.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        textAlign = TextAlign.Center
                    )
                }

                // ---- 底部旋律律动条（颜色跟随封面）----
                // ⚠️ 2026-10-03 修复"分割感"：旧版这里有一个 44dp 高的"光晕"渐变块垫在条后面，
                //    那个块的底边是硬边，和下面露出的背景形成一条水平分界 —— 就是用户说的
                //    "音乐条导致最下面有分割感"。光晕块已删，律动条直接画在背景上，
                //    并加了**两侧 12% + 底部 25% 的淡出遮罩**（DstIn），整排条融化进背景，
                //    不再是一个有左右硬边的矩形块。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            // 左右两侧淡出：消除律动条矩形的左/右硬边
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.12f to Color.White,
                                        0.88f to Color.White,
                                        1f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                            // 底部淡出：条的下缘融进背景
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.White,
                                        0.75f to Color.White,
                                        1f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                            // 顶部淡出（2026-10-22 用户反馈"律动条顶上有一条看不见的线"）：
                            // 光晕层用 BlurEffect(Decal) 记录，图层上沿会被裁成一条极淡的硬边，
                            // 柱子在顶部齐平时抗锯齿边缘也会连成一条线。这里把上沿 12% 的行程
                            // 整体淡成透明，两种来源的硬边一起化掉，且不改变柱子的高度与节奏。
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.12f to Color.White,
                                        1f to Color.White
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (styleHide.value < 1f) {
                        val darkInk = flowInk.value ?: rememberSpectrumBackgroundLight(
                            backdrop.path,
                            com.pocket.tune.ui.components.defaultCoverGradient(liveCenterVariant).last(),
                            dimmed = !hasRealMusic || playerFlowStyle == 0
                        )
                        LetterSpectrumBars(
                            isPlaying = state.isPlaying,
                            tint = if (darkInk) Color.Black else Color.White,
                            maxHeight = 72.dp,
                            reduceMotion = reduceMotion
                        )
                    }
                }
            }
        }
    }

    if (showAddTo && song != null) {
        AddToPlaylistSheet(
            playlists = playlists,
            onDismiss = { if (!actionBusy) { showAddTo = false; vm.clearActionError() } },
            loading = actionBusy,
            error = actionError,
            onPick = { pl ->
                vm.addToPlaylist(pl.playlist.id, song!!.id) { showAddTo = false }
            },
            onCreateAndAdd = { name, uri ->
                vm.createPlaylistAndAdd(name, uri, song!!.id) { showAddTo = false }
            }
        )
    }

    if (showInfo && song != null) {
        val s = song!!
        AlertDialog(
            onDismissRequest = { showInfo = false },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("关闭") } },
            title = { Text(s.title) },
            text = {
                Column {
                    Text("歌手：${s.artist.ifBlank { "未设置" }}")
                    Text("时长：${formatTime(s.durationMs)}")
                    Text("播放次数：${s.playCount}")
                    Text("备注：${s.note.ifBlank { "无" }}")
                }
            }
        )
    }

    if (showDelete && song != null) {
        val s = song!!
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除歌曲") },
            text = { Text("将同时删除本地音频与封面文件，且无法恢复。确定删除「${s.title}」？") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    vm.deleteCurrent(s) { onClose() }
                }) { Text("删除", color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }
}

// ==================== 底部控制区（原 dunk 栏） ====================
//
// 2026-10-04 用户再次确认：**dunk 栏整个去掉**（不是换材质、更不是恢复液态玻璃）。
// 容器条不要 —— 时间 / 进度条 / 按钮 直接浮在背景上；进度条小圆点只留纯白小球（无半透明圈）。

/**
 * 播放进度条的已播放段填充（2026-10-22，第三轮：改成贴图水波冲击）。
 *
 * - 底色：封面主色横向渐变（本色 → 提亮），不再是主题蓝；
 * - 水波：**不再每帧画矢量圆环**，改为「提前生成的 alpha 贴图 + 横向滚动」——
 *   与首页毛玻璃卡片那条波浪（`ColorRhythmWave.kt`）完全同一套技术：形状是贴图，
 *   代码只负责滚动和换色。贴图里是一串竖直圆环的横切面（两侧主弧 + 环内两道细
 *   水纹，上下被条裁掉，弧线在中线处向右鼓出），滚起来就是一圈圈水纹往右推；
 * - 两层：锐波主层（快、亮）+ 宽雾副层（慢、淡）做景深，和首页那两层同构；
 * - 位移用 1-(1-f)³ 缓出，每推进一个环就"冲一下、顿一下"，不是匀速平移；
 * - 碎光颗粒数量跟随进度反比收缩：进度越短颗粒越少，一半以上固定 12 颗。
 */
private fun DrawScope.drawCoverWaveFill(
    accent: Color,
    width: Float,
    height: Float,
    progress: Float,
    phase: Float
) {
    if (width <= 0.5f || height <= 0f) return
    // 黑/灰封面：取色可能接近纯黑，直接把整条压没。给一个最低亮度，
    // 保证进度条在任何封面上都读得出来（只提这一档，不会把深色封面刷成浅色）。
    val base = if (accent.luminance() < 0.26f) lerp(accent, Color.White, 0.42f) else accent
    val lit = lerp(base, Color.White, 0.26f)
    val hot = lerp(base, Color.White, 0.58f)

    // 底色：横向渐变，越靠右越亮，避免"一根纯色条"的塑料感
    drawRect(
        brush = Brush.horizontalGradient(
            0f to base.copy(alpha = 0.94f),
            0.55f to lit,
            1f to hot
        ),
        size = Size(width, height)
    )

    val scale = height / ProgressWaveTextures.TEX_H.toFloat()
    val periodPx = ProgressWaveTextures.PERIOD * scale

    // 副层：宽雾，匀速慢滚，垫在下面提供"水一直在流"的底噪
    drawRippleStrip(
        texture = ProgressWaveTextures.soft,
        shiftPx = phase * periodPx,
        color = lit,
        alpha = 0.34f,
        width = width,
        height = height,
        scale = scale
    )
    // 主层：锐波，缓出脉冲 —— 冲一下、右移一点、再冲一下
    drawRippleStrip(
        texture = ProgressWaveTextures.sharp,
        shiftPx = pulseOffset(phase * 2f) * periodPx,
        color = hot,
        alpha = 0.62f,
        width = width,
        height = height,
        scale = scale
    )

    // ── 碎光：封面色的粉粒，密度跟随进度 ─────────────────────────────
    // 旧版固定 12 颗、位置按百分比铺满已播放宽度 —— 于是进度条越短，同样 12 颗
    // 被挤进越短的区间，看起来越密（5 秒时最明显）。现在改按进度反比取数量：
    // 50% 以上仍然是 12 颗（用户认为这个密度刚好），越短越少，下限 2 颗。
    val dustR = (height * 0.10f).coerceIn(1.0f, 2.4f)
    val dust = lerp(base, Color.White, 0.80f)
    val twoPi = (2.0 * PI).toFloat()
    val energy = 0.72f + 0.28f * progress.coerceIn(0f, 1f)
    val dustCount = (12f * (progress.coerceIn(0f, 1f) / 0.5f)).toInt().coerceIn(2, 12)
    for (i in 0 until dustCount) {
        val seed = (i * 0.618034f) % 1f
        val x = ((seed + phase * 1.6f) % 1f) * width
        val y = height * (0.24f + ((seed * 7.31f) % 1f) * 0.52f)
        val twinkle = 0.35f + 0.65f * abs(sin(phase * twoPi * (1.7f + i * 0.13f) + i * 2.1f))
        val a = 0.90f * twinkle * energy
        drawCircle(dust.copy(alpha = a * 0.22f), dustR * 2.4f, Offset(x, y))
        drawCircle(dust.copy(alpha = a), dustR, Offset(x, y))
    }
}

/**
 * 把「第几个环 + 环内进度」换成连续位移量（单位：环周期）。
 *
 * 环内用 1-(1-f)³：起步窜出去、尾段收住 —— 观感是"冲击一下挪一点"。
 * 跨环时 `floor` 加一、缓出量归零，两者正好抵消，位移连续，不会跳。
 */
private fun pulseOffset(cycles: Float): Float {
    val whole = floor(cycles)
    val f = cycles - whole
    val eased = 1f - (1f - f) * (1f - f) * (1f - f)
    return whole + eased
}

/**
 * 把一张水波 alpha 贴图横向平铺着刷过去。
 *
 * 每帧只是若干次 [drawImage]（一屏最多 4~5 次），不做路径、不算抗锯齿，
 * 这是拖动进度条时不掉帧的关键。贴图周期整除贴图宽度，所以永远没有接缝。
 */
private fun DrawScope.drawRippleStrip(
    texture: ImageBitmap,
    shiftPx: Float,
    color: Color,
    alpha: Float,
    width: Float,
    height: Float,
    scale: Float
) {
    val tileW = ProgressWaveTextures.TEX_W.toFloat() * scale
    if (tileW <= 1f || alpha <= 0f) return
    val filter = ColorFilter.tint(color, BlendMode.SrcIn)
    val dstW = tileW.roundToInt().coerceAtLeast(1)
    val dstH = height.roundToInt().coerceAtLeast(1)
    val srcSize = IntSize(ProgressWaveTextures.TEX_W, ProgressWaveTextures.TEX_H)
    var x = shiftPx % tileW - tileW
    while (x < width) {
        drawImage(
            image = texture,
            srcOffset = IntOffset.Zero,
            srcSize = srcSize,
            dstOffset = IntOffset(x.roundToInt(), 0),
            dstSize = IntSize(dstW, dstH),
            alpha = alpha,
            colorFilter = filter,
            filterQuality = FilterQuality.Low
        )
        x += tileW
    }
}

/**
 * 底部控制区（无容器条）：布局从左到右 ——
 * 当前时间 ｜ 共用发光进度条 ｜ 总时长 ｜ 播放/暂停 ｜ 播放模式
 */
@Composable
private fun GlassDunkBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    mode: PlayMode,
    backdrop: Backdrop,
    accent: Color,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onMode: () -> Unit,
    modifier: Modifier = Modifier,
    // 2026-11-07（丙3 任务2）：切歌时滑条平滑归零（时间数字即时切换不受影响）。
    songKey: Long = Long.MIN_VALUE
) {
    val sample = LocalStylePreviewPlayback.current?.sample?.value ?: positionMs
    var scrubTime by remember(songKey) { mutableStateOf<Long?>(null) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        // Transfer 10dp of the bottom gap to the top. The spectrum stays put.
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 20.dp)
    ) {
        Text(
            text = formatTime(scrubTime ?: sample),
            color = Color.White.copy(alpha = 0.94f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(10.dp))
        PlayerProgressRow(
            positionMs = positionMs,
            durationMs = durationMs,
            accent = accent,
            backdrop = backdrop,
            onSeek = onSeek,
            onScrubStart = onScrubStart,
            onScrubEnd = onScrubEnd,
            songKey = songKey,
            showTimes = false,
            onScrubPosition = { scrubTime = it },
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = formatTime(durationMs),
            color = Color.White.copy(alpha = 0.94f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(12.dp))
        GlassPlayButton(
            isPlaying = isPlaying,
            onClick = onToggle,
            backdrop = backdrop,
            modifier = Modifier.size(40.dp),
            useFlClashGlyph = true,
            showBackground = false
        )
        Spacer(Modifier.width(8.dp))
        GlassModeButton(
            mode = mode,
            onClick = onMode,
            backdrop = backdrop,
            modifier = Modifier.size(40.dp),
            showBackground = false
        )
    }
}

/**
 * 播放/暂停按钮：液态玻璃圆钮，内部复用弹性形变 PlayPauseMorphIcon。
 * useFlClashGlyph = true 时（2026-11-04 用户要求：经典页照搬 HALCYON 竖屏页那枚暂停钮），
 * 内部换成 FlClash 弹性按压 + 三角⇄双竖条 easeOutBack 形变 —— 与 HalcyonPlayerPage.PlainPlayButton
 * 同一套源码（FlClashElasticPress + FlClashPlayPauseGlyph）。
 */
@Composable
internal fun GlassPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    // 视频播放页的底是浅色主题底：图标必须跟底色走，否则白色图标在浅底上等于隐形
    contentColor: Color? = null,
    // 新竖屏样式页（styles/）的大号暂停钮用：默认 22dp 与经典页/视频页完全一致
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    // 视频页共用本组件但用户未点名，默认保持原 PlayPauseMorphIcon，仅经典页传入 true
    useFlClashGlyph: Boolean = false,
    showBackground: Boolean = true
) {
    val playGlassMaterial = LocalGlassMaterial.current
    val isPlayCardMode = playGlassMaterial.blurRadius == 0.dp && playGlassMaterial.refractionHeight == 0.dp
    val playIconColor = contentColor
        ?: if (isPlayCardMode && LocalCatalogColors.current.isLight) Color(0xFF1C1B1F) else Color.White
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(if (showBackground) Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (useFlClashGlyph) {
            FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = onClick) {
                FlClashPlayPauseGlyph(
                    isPlaying = isPlaying,
                    color = playIconColor,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(iconSize)
                )
            }
        } else {
            val playMorph by animateFloatAsState(
                targetValue = if (isPlaying) 1f else 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                label = "playMorph"
            )
            FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = onClick) {
                PlayPauseMorphIcon(
                    progress = playMorph,
                    color = playIconColor,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/** 播放模式切换按钮（顺序/单曲循环/随机）：轻量圆钮，手感与播放钮一致。 */
@Composable
internal fun GlassModeButton(
    mode: PlayMode,
    onClick: () -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    // 同 GlassPlayButton：视频页是浅色底，图标颜色由调用方给
    contentColor: Color? = null,
    showBackground: Boolean = true
) {
    val modeGlassMaterial = LocalGlassMaterial.current
    val isModeCardMode = modeGlassMaterial.blurRadius == 0.dp && modeGlassMaterial.refractionHeight == 0.dp
    val modeIconColor = contentColor
        ?: if (isModeCardMode && LocalCatalogColors.current.isLight) Color(0xFF1C1B1F) else Color.White
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.10f else 1f,
        animationSpec = if (pressed) tween(90) else spring(dampingRatio = 0.72f, stiffness = 430f),
        label = "playModePress"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(if (showBackground) Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.animation.Crossfade(
            targetState = mode,
            animationSpec = tween(220),
            modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            label = "playModeIcon"
        ) { PlayModeGlyph(it, modeIconColor) }
    }
}

@Composable
internal fun PlayModeGlyph(mode: PlayMode, color: Color) {
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = modeIcon(mode),
            contentDescription = mode.label,
            tint = color.copy(alpha = 0.92f),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = if (mode == PlayMode.REVERSE) -1f else 1f
            }
        )
        if (mode == PlayMode.REPEAT_ONE) {
            Text("1", color = color, fontSize = 8.sp, lineHeight = 8.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 歌名/歌手一行文字两端各留多宽的淡化带（照搬首页「粘贴链接」输入框那套处理）。 */
private val NameFadeWidth = 16.dp

/**
 * 歌名/歌手的一行：**只有真的超出 [viewport] 才左右循环**，没超宽就原地居中、一个字都不动。
 * 循环时两端用平滑淡化带收边（离屏层 + DstIn 渐变掩码），不会出现屏幕两侧那种硬切的分割线。
 */
@Composable
internal fun ScrollingNameLine(
    text: String,
    style: TextStyle,
    color: Color,
    viewport: Dp,
    velocity: Dp = 30.dp,
    contentAlignment: Alignment = Alignment.Center,
    textAlign: TextAlign = TextAlign.Center,
    modifier: Modifier = Modifier,
    keepFadesInside: Boolean = false
) {
    val density = LocalDensity.current
    val marqueeRunning = LocalStylePreviewPlayback.current?.playing != false && LocalStylePreviewActive.current
    val viewportPx = with(density) { viewport.toPx() }
    val textMeasurer = rememberTextMeasurer()
    // 先量一次真实宽度：短名字（绝大多数歌）不挂 marquee，也就不会平白多一层动画与离屏合成。
    val textWidthPx = remember(text, style, viewportPx) {
        if (viewportPx <= 0f) 0f else textMeasurer.measure(
            text = AnnotatedString(text),
            style = style,
            softWrap = false,
            maxLines = 1
        ).size.width.toFloat()
    }
    val overflows = viewportPx > 0f && textWidthPx > viewportPx
    val marqueeGutterPx = with(density) { 8.dp.toPx() }
    // Match basicMarquee's default one-third viewport gap between repeated lines.
    val extendedViewportPx = viewportPx + if (keepFadesInside) 0f else marqueeGutterPx
    val marqueeDistancePx = textWidthPx + marqueeGutterPx + extendedViewportPx / 3f
    // basicMarquee(iterations = 0) cancels its animation and snaps its offset to zero.
    // Keep our own offset so cancelling animateTo on pause preserves the current position.
    val marqueeOffset = remember(text, style, viewportPx, velocity) { Animatable(0f) }
    var marqueeHasStarted by remember(marqueeOffset) { mutableStateOf(false) }
    LaunchedEffect(marqueeOffset, overflows, marqueeRunning, marqueeDistancePx, velocity, density.density) {
        if (!overflows) {
            if (marqueeOffset.value != 0f) marqueeOffset.snapTo(0f)
            marqueeHasStarted = false
            return@LaunchedEffect
        }
        if (!marqueeRunning) return@LaunchedEffect

        val speedPxPerSecond = kotlin.math.abs(with(density) { velocity.toPx() })
        if (!speedPxPerSecond.isFinite() || speedPxPerSecond <= 0f) return@LaunchedEffect
        while (true) {
            if (!marqueeHasStarted) kotlinx.coroutines.delay(1200L)
            marqueeHasStarted = true
            val remainingPx = (marqueeDistancePx - marqueeOffset.value).coerceAtLeast(0f)
            if (remainingPx > 0.5f) {
                val durationMillis = (remainingPx / speedPxPerSecond * 1000f).roundToInt().coerceAtLeast(1)
                marqueeOffset.animateTo(
                    targetValue = marqueeDistancePx,
                    animationSpec = tween(durationMillis, easing = LinearEasing)
                )
            }
            marqueeOffset.snapTo(0f)
            marqueeHasStarted = false
        }
    }
    Box(
        modifier = modifier
            .width(viewport)
            .then(
                if (overflows) {
                    Modifier
                        // Expand the actual marquee viewport left, keeping the original right edge.
                        .then(if (keepFadesInside) Modifier else Modifier.layout { measurable, constraints ->
                            val gutter = 8.dp.roundToPx()
                            val extended = constraints.maxWidth + gutter
                            val child = measurable.measure(constraints.copy(minWidth = extended, maxWidth = extended))
                            layout(constraints.maxWidth, child.height) { child.placeRelative(-gutter, 0) }
                        })
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val edge = NameFadeWidth.toPx().coerceAtMost(size.width / 2f)
                            if (edge > 0f) {
                                val trailing = edge / size.width
                                val leading = (8.dp.toPx() / size.width).coerceIn(0f, 0.5f)
                                val mirror = keepFadesInside && layoutDirection == LayoutDirection.Rtl
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        (if (mirror) trailing else leading) to Color.White,
                                        (1f - if (mirror) leading else trailing) to Color.White,
                                        1f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                } else {
                    Modifier
                }
            ),
        contentAlignment = contentAlignment
    ) {
        if (overflows) {
            androidx.compose.ui.layout.Layout(
                modifier = Modifier.fillMaxWidth().clipToBounds(),
                content = {
                    Text(
                        text = text,
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = textAlign
                    )
                    Text(
                        text = text,
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = textAlign,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
            ) { measurables, constraints ->
                val first = measurables[0].measure(androidx.compose.ui.unit.Constraints())
                val second = measurables[1].measure(androidx.compose.ui.unit.Constraints())
                val lineHeight = maxOf(first.height, second.height)
                layout(constraints.maxWidth, lineHeight) {
                    val offset = marqueeOffset.value.roundToInt()
                    val gutter = marqueeGutterPx.roundToInt()
                    val distance = marqueeDistancePx.roundToInt()
                    if (layoutDirection == LayoutDirection.Ltr || keepFadesInside) {
                        first.placeRelative(gutter - offset, 0)
                        second.placeRelative(gutter + distance - offset, 0)
                    } else {
                        first.placeRelative(2 * gutter - offset, 0)
                        second.placeRelative(2 * gutter + distance - offset, 0)
                    }
                }
            }
        } else {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = textAlign
            )
        }
    }
}
