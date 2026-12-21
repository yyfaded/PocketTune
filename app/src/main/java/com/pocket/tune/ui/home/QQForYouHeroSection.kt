package com.pocket.tune.ui.home

import android.graphics.Bitmap
import android.graphics.BlendMode as AndroidBlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.ColorUtils
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.runtime.snapshotFlow
import com.pocket.tune.LocalHomeHeaderActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.auth.QQSceneCatalog
import com.pocket.tune.auth.QQSceneMode
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.ui.components.RemoteCover
import com.pocket.tune.ui.player.FlClashCutoutCirclePlayPause
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.theme.SourceHanSansFamily
import com.pocket.tune.ui.theme.SourceHanSansFamilyWithMedium
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// QQ Music V21 核心缓动曲线：
// 1. 主展开/收起协调器时钟曲线（800ms）
private val QQExpandEasing = CubicBezierEasing(0.57f, -0.01f, 0.37f, 1.0f)
// 2. 标题缩放位移动画 & Daily 30 扇形轨迹曲线
private val QQFanEasing = CubicBezierEasing(0.71f, 0.0f, 0.29f, 1.0f)
// 3. 推荐语扫光揭示 / 羽化扫入 / 切歌洗牌曲线
private val QQRevealEasing = CubicBezierEasing(0.70f, 0.0f, 0.30f, 1.0f)
// 4. For You 切歌径向光圈扩散曲线
private val QQRadialSwitchEasing = CubicBezierEasing(0.33333334f, 0.0f, 0.6666667f, 1.0f)

private val QQCardCorner = 18.dp
private val QQCardGap = 10.dp

// For You 顶部羽化 13 段平滑 S 曲线采样点
private val GUESS_TOP_FEATHER_WEIGHTS = floatArrayOf(
    0.0f, 0.0196759f, 0.0740741f, 0.15625f, 0.259259f, 0.376157f, 0.5f,
    0.623843f, 0.740741f, 0.84375f, 0.925926f, 0.980324f, 1.0f
)
private val GUESS_TOP_FEATHER_STOPS = floatArrayOf(
    0.0f, 1.67f / 20f, 3.33f / 20f, 5.0f / 20f, 6.67f / 20f, 8.33f / 20f, 10.0f / 20f,
    11.67f / 20f, 13.33f / 20f, 15.0f / 20f, 16.67f / 20f, 18.33f / 20f, 1.0f
)
private val GUESS_TOP_FEATHER_COLORS = IntArray(13) { i ->
    AndroidColor.argb((255 - (GUESS_TOP_FEATHER_WEIGHTS[i] * 255f).roundToInt()).coerceIn(0, 255), 255, 255, 255)
}

// Daily 30 3D 封面栈关键姿态参数（672 × 430 基准坐标系，单卡 300 × 300，透视焦距 1500f）
private data class Daily3DPose(
    val x: Float,
    val y: Float,
    val scale: Float,
    val rz: Float,
    val rx: Float = 0f,
    val ry: Float = 0f,
    val alpha: Float = 1f,
    val skewX: Float = 0f
)

private val DAILY_BEZIER_MID = Daily3DPose(249.5f, 215.0f, 0.70f, 0f, 0f, 0f, 1f, 0f)

// 收起态 3 卡散列姿态（slot 0 居中主卡，slot 1 右下卡，slot 2 左上卡）
private val DAILY_SMALL_0 = Daily3DPose(178.844f, 242.6288f, 0.6807148f, 1.0f, 0f, 0f, 1f, 3.0f)
private val DAILY_SMALL_1 = Daily3DPose(321.1418f, 338.3764f, 0.5925065f, 14.0f, 0f, 0f, 1f, 3.0f)
private val DAILY_SMALL_2 = Daily3DPose(28.4287f, 193.4217f, 0.5925065f, -14.0f, 0f, 0f, 1f, 3.0f)

// 展开态右侧 3 卡 3D 扇形姿态（slot 0 右上前景，slot 1 中层，slot 2 底层）
private val DAILY_LARGE_0 = Daily3DPose(543.7f, 122.4f, 0.6411f, -12.42f, 22.26f, 25.03f, 1f, 0f)
private val DAILY_LARGE_1 = Daily3DPose(490.7f, 218.7f, 0.6468f, -33.25f, 25.97f, 33.81f, 1f, 0f)
private val DAILY_LARGE_2 = Daily3DPose(485.0f, 307.3f, 0.6502f, -51.46f, 30.14f, 36.97f, 1f, 0f)

private fun extrapolateDailyPose(edge: Daily3DPose, neighbor: Daily3DPose): Daily3DPose = Daily3DPose(
    x = edge.x * 2f - neighbor.x,
    y = edge.y * 2f - neighbor.y,
    scale = edge.scale * 0.95f,
    rz = edge.rz + (edge.rz - neighbor.rz) * 0.35f,
    rx = edge.rx + (edge.rx - neighbor.rx) * 0.35f,
    ry = edge.ry + (edge.ry - neighbor.ry) * 0.35f,
    alpha = 0f,
    skewX = 0f
)

private val DAILY_LARGE_FLY_TOP = extrapolateDailyPose(DAILY_LARGE_0, DAILY_LARGE_1)
private val DAILY_LARGE_FLY_BOTTOM = extrapolateDailyPose(DAILY_LARGE_2, DAILY_LARGE_1)

private fun dailySmallPose(slot: Int): Daily3DPose = when (slot) {
    0 -> DAILY_SMALL_0
    1 -> DAILY_SMALL_1
    else -> DAILY_SMALL_2
}

private fun dailyLargePose(slot: Int): Daily3DPose = when (slot) {
    -1 -> DAILY_LARGE_FLY_TOP
    0 -> DAILY_LARGE_0
    1 -> DAILY_LARGE_1
    2 -> DAILY_LARGE_2
    else -> DAILY_LARGE_FLY_BOTTOM
}

private fun quadBezierPassThrough(start: Float, mid: Float, end: Float, t: Float): Float {
    val u = 1f - t
    val ctrl = mid * 2f - (start + end) * 0.5f
    return u * u * start + 2f * u * t * ctrl + t * t * end
}

/** 穿过中间姿态 b 的二次贝塞尔姿态插值（跳两首时封面经由中间槽位顺滑飞过，无折角） */
private fun bezierDailyPose(a: Daily3DPose, b: Daily3DPose, c: Daily3DPose, tRaw: Float): Daily3DPose {
    val t = tRaw.coerceIn(0f, 1f)
    return Daily3DPose(
        x = quadBezierPassThrough(a.x, b.x, c.x, t),
        y = quadBezierPassThrough(a.y, b.y, c.y, t),
        scale = quadBezierPassThrough(a.scale, b.scale, c.scale, t),
        rz = quadBezierPassThrough(a.rz, b.rz, c.rz, t),
        rx = quadBezierPassThrough(a.rx, b.rx, c.rx, t),
        ry = quadBezierPassThrough(a.ry, b.ry, c.ry, t),
        alpha = 1f,
        skewX = quadBezierPassThrough(a.skewX, b.skewX, c.skewX, t)
    )
}

/**
 * 展开态右侧 3 张 3D 封面的点击命中判定：按绘制层级（slot 0 最前）对真实透视投影后的四边形做点内测试；
 * 均未命中（点在封面外空白处）返回 -1，以便外层收起卡片。坐标为卡片内像素坐标。
 */
private fun hitDailyLargeCard(xPx: Float, yPx: Float, cardHeightPx: Float): Int {
    if (cardHeightPx <= 1f) return -1
    val s = cardHeightPx / 430f
    // 略放宽 4px（154 vs 150）提升边缘点按容错，同时保持空白背景精准判定
    val base = floatArrayOf(-154f, -154f, 154f, -154f, 154f, 154f, -154f, 154f)
    val qx = FloatArray(4)
    val qy = FloatArray(4)
    for (slot in 0..2) {
        val pose = dailyLargePose(slot)
        val rx = pose.rx * (PI.toFloat() / 180f)
        val ry = pose.ry * (PI.toFloat() / 180f)
        val sk = pose.skewX * (PI.toFloat() / 180f)
        val rz = pose.rz * (PI.toFloat() / 180f)
        val cosX = cos(rx); val sinX = sin(rx)
        val cosY = cos(ry); val sinY = sin(ry)
        val cosSk = cos(sk); val sinSk = sin(sk)
        val cosZ = cos(rz); val sinZ = sin(rz)
        for (i in 0 until 4) {
            val oy = base[i * 2 + 1]
            val px = base[i * 2] - oy * sinSk
            val py = oy * cosSk
            val x1 = cosY * px
            val z1 = -sinY * px
            val y2 = cosX * py - sinX * z1
            val z2 = sinX * py + cosX * z1
            val persp = 1500f / max(1500f - z2, 1f)
            val lx = x1 * persp * pose.scale
            val ly = y2 * persp * pose.scale
            qx[i] = (pose.x + lx * cosZ - ly * sinZ) * s
            qy[i] = (pose.y + lx * sinZ + ly * cosZ) * s
        }
        var inside = false
        var j = 3
        for (i in 0 until 4) {
            if ((qy[i] > yPx) != (qy[j] > yPx) &&
                xPx < (qx[j] - qx[i]) * (yPx - qy[i]) / (qy[j] - qy[i]) + qx[i]
            ) inside = !inside
            j = i
        }
        if (inside) return slot
    }
    return -1
}

private fun morphDailyPose(slot: Int, tRaw: Float): Daily3DPose {
    val t = tRaw.coerceIn(0f, 1f)
    val a = dailySmallPose(slot)
    val c = dailyLargePose(slot)
    val b = DAILY_BEZIER_MID
    return Daily3DPose(
        x = quadBezierPassThrough(a.x, b.x, c.x, t),
        y = quadBezierPassThrough(a.y, b.y, c.y, t),
        scale = quadBezierPassThrough(a.scale, b.scale, c.scale, t),
        rz = quadBezierPassThrough(a.rz, b.rz, c.rz, t),
        rx = quadBezierPassThrough(a.rx, b.rx, c.rx, t),
        ry = quadBezierPassThrough(a.ry, b.ry, c.ry, t),
        alpha = 1f,
        skewX = quadBezierPassThrough(a.skewX, b.skewX, c.skewX, t)
    )
}

private fun lerpDailyPose(a: Daily3DPose, b: Daily3DPose, t: Float): Daily3DPose = Daily3DPose(
    x = lerpFloat(a.x, b.x, t),
    y = lerpFloat(a.y, b.y, t),
    scale = lerpFloat(a.scale, b.scale, t),
    rz = lerpFloat(a.rz, b.rz, t),
    rx = lerpFloat(a.rx, b.rx, t),
    ry = lerpFloat(a.ry, b.ry, t),
    alpha = lerpFloat(a.alpha, b.alpha, t),
    skewX = lerpFloat(a.skewX, b.skewX, t)
)

// Daily 30 卡片共享 400×400 柔边阴影贴图（懒加载一次，避免重复 BlurMaskFilter 开销）
private object DailyCardShadowPool {
    @Volatile
    private var bitmap: Bitmap? = null

    fun get(): Bitmap? {
        bitmap?.takeIf { !it.isRecycled }?.let { return it }
        return synchronized(this) {
            bitmap?.takeIf { !it.isRecycled }?.let { return it }
            runCatching {
                val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x85000000.toInt()
                    maskFilter = BlurMaskFilter(26.8468f, BlurMaskFilter.Blur.NORMAL)
                }
                android.graphics.Canvas(bmp).drawRoundRect(60f, 60f, 340f, 340f, 10f, 10f, p)
                bitmap = bmp
                bmp
            }.getOrNull()
        }
    }
}

private fun phaseRange(progress: Float, start: Float, end: Float): Float {
    if (end <= start) return 0f
    return ((progress - start) / (end - start)).coerceIn(0f, 1f)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** 按屏幕宽度计算 QQ V21 第一行卡片高度（与 326:430 比例一致）。 */
fun computeQQHeroCardHeight(screenWidthDp: Float): Dp {
    val collapsedW = ((screenWidthDp - 40f) * 0.468f).coerceIn(146f, 184f)
    return (collapsedW * (430f / 326f)).dp
}

/**
 * 推荐语 15dp 柔边水平渐变遮罩自左向右擦出揭示。
 */
private fun Modifier.qqRevealMask(revealProgress: Float, featherDp: Dp = 15.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        val p = revealProgress.coerceIn(0f, 1f)
        if (p <= 0.001f) return@drawWithContent
        drawContent()
        if (p < 0.999f && size.width > 1f) {
            val revealRight = size.width * p
            val feather = featherDp.toPx().coerceAtMost(revealRight).coerceAtLeast(1f)
            val solidEnd = ((revealRight - feather) / size.width).coerceIn(0f, 1f)
            val fadeEnd = (revealRight / size.width).coerceIn(solidEnd + 0.0001f, 1f)
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Black,
                    solidEnd to Color.Black,
                    fadeEnd to Color.Transparent,
                    1f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }

/**
 * 1:1 复刻 QQ 音乐 V21 `ic_recommend_for_you_v21_recommendation_white`（22:13 紧凑双引号图标，零额外字体上下留白）。
 */
@Composable
private fun QQQuoteMarkIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.58f)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 22f
        val sy = size.height / 13f
        fun drawComma(offsetX: Float) {
            val path = Path().apply {
                moveTo((offsetX + 0.5f) * sx, 8.2f * sy)
                cubicTo(
                    (offsetX + 0.5f) * sx, 3.8f * sy,
                    (offsetX + 3.2f) * sx, 1.0f * sy,
                    (offsetX + 7.4f) * sx, 0.6f * sy
                )
                lineTo((offsetX + 8.3f) * sx, 2.7f * sy)
                cubicTo(
                    (offsetX + 5.7f) * sx, 3.2f * sy,
                    (offsetX + 4.3f) * sx, 4.6f * sy,
                    (offsetX + 4.0f) * sx, 6.4f * sy
                )
                lineTo((offsetX + 5.6f) * sx, 6.4f * sy)
                cubicTo(
                    (offsetX + 7.5f) * sx, 6.4f * sy,
                    (offsetX + 8.7f) * sx, 7.6f * sy,
                    (offsetX + 8.7f) * sx, 9.5f * sy
                )
                cubicTo(
                    (offsetX + 8.7f) * sx, 11.4f * sy,
                    (offsetX + 7.3f) * sx, 12.6f * sy,
                    (offsetX + 5.1f) * sx, 12.6f * sy
                )
                cubicTo(
                    (offsetX + 2.1f) * sx, 12.6f * sy,
                    (offsetX + 0.5f) * sx, 10.9f * sy,
                    (offsetX + 0.5f) * sx, 8.2f * sy
                )
                close()
            }
            drawPath(path = path, color = color)
        }
        drawComma(0.5f)
        drawComma(11.3f)
    }
}

/**
 * QQ 音乐 V21 首页第一模块 5 张横滑大卡：
 * - Card 1：For You（猜你喜欢，点击展开/收起，播放/暂停绝不自动展开收起，绝不跳播放页）
 * - Card 2：Daily 30（每日30首，点击展开/收起，右侧 3 张 3D 透视封面丝滑展开与上下切歌洗牌）
 * - Card 3：TOP Fav（百万收藏，不展开，霓虹粉色 1000000 / Million Favorites 周期闪光特效 + 服务端动画视频叠层）
 * - Card 4：Star MiX（歌手漫游，不展开，纯黑底 + 歌手静态高对比人像无缝羽化）
 * - Card 5：New Songs（新歌推荐，不展开，1:1 3D 悬浮与 6.2 秒周期 360° 翻转 CD 圆盘）
 */
@Composable
fun QQForYouHeroSection(
    state: QQForYouState,
    cloudHome: CloudHomeState?,
    playerState: PlayerUiState,
    startPadding: Dp,
    endPadding: Dp,
    onOpenCardDetail: (String, List<RemoteSong>) -> Unit,
    onOpenMoreModes: () -> Unit = {},
    onOpenPlayer: () -> Unit = {},
    scrollNavigation: HomeScrollNavigation? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // 展开态完全独立于播放器播放/暂停状态：只有主动点击 For You / Daily 30 卡片才切换展开或收起
    val expandedCard = state.expandedCard
    var forYouExpansion by remember { mutableFloatStateOf(if (expandedCard == QQHeroCardType.FOR_YOU) 1f else 0f) }
    var daily30Expansion by remember { mutableFloatStateOf(if (expandedCard == QQHeroCardType.DAILY_30) 1f else 0f) }
    var forYouCollapsing by remember { mutableStateOf(false) }
    var daily30Collapsing by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val screenW = maxWidth
        val collapsedWidth = ((screenW.value - startPadding.value - endPadding.value) * 0.468f)
            .coerceIn(146f, 184f).dp
        val expandedWidth = collapsedWidth * 2 + QQCardGap
        val cardHeight = collapsedWidth * (430f / 326f)
        val playBtnSize = (cardHeight * (60f / 430f)).coerceIn(30.dp, 34.dp)

        val collapsedPx = with(density) { collapsedWidth.toPx() }
        val expandedPx = with(density) { expandedWidth.toPx() }
        val gapPx = with(density) { QQCardGap.toPx() }
        val startPadPx = with(density) { startPadding.toPx() }
        val viewportWidthPx = with(density) { screenW.toPx() }
        // 与三行式歌单轨同款尾部补齐：令「歌手漫游」也能精准左吸附对齐 startPadding，同时右侧完整同屏露出「新歌推荐」
        val effectiveEndPadding = (screenW - startPadding - collapsedWidth * 2 - QQCardGap).coerceAtLeast(endPadding)
        val effectiveEndPadPx = with(density) { effectiveEndPadding.toPx() }

        DisposableEffect(scrollNavigation, collapsedPx, expandedPx, gapPx, startPadPx, effectiveEndPadPx, viewportWidthPx) {
            if (scrollNavigation != null) {
                fun cardRangePx(card: QQHeroCardType): Pair<Float, Float> {
                    val w0 = collapsedPx + (expandedPx - collapsedPx) * forYouExpansion
                    val w1 = collapsedPx + (expandedPx - collapsedPx) * daily30Expansion
                    return when (card) {
                        QQHeroCardType.FOR_YOU -> 0f to w0
                        QQHeroCardType.DAILY_30 -> (w0 + gapPx) to (w0 + gapPx + w1)
                        QQHeroCardType.TOP_FAV -> (w0 + w1 + 2f * gapPx) to (w0 + w1 + 2f * gapPx + collapsedPx)
                        QQHeroCardType.STAR_MIX -> (w0 + w1 + collapsedPx + 3f * gapPx) to (w0 + w1 + 2f * collapsedPx + 3f * gapPx)
                        QQHeroCardType.NEW_SONGS -> (w0 + w1 + 2f * collapsedPx + 4f * gapPx) to (w0 + w1 + 3f * collapsedPx + 4f * gapPx)
                        QQHeroCardType.NONE -> 0f to w0
                    }
                }
                val visibleCheck: (QQHeroCardType) -> Boolean = { card ->
                    val (left, right) = cardRangePx(card)
                    val cardW = (right - left).coerceAtLeast(1f)
                    val viewLeft = scrollState.value.toFloat() - startPadPx
                    val viewRight = viewLeft + viewportWidthPx
                    val overlap = (min(right, viewRight) - max(left, viewLeft)).coerceAtLeast(0f)
                    overlap > cardW * 0.50f
                }
                val scrollToCard: suspend (QQHeroCardType) -> Unit = { card ->
                    val (left, _) = cardRangePx(card)
                    val targetScroll = when (card) {
                        QQHeroCardType.FOR_YOU, QQHeroCardType.NONE -> 0
                        QQHeroCardType.NEW_SONGS -> scrollState.maxValue
                        else -> left.roundToInt().coerceIn(0, scrollState.maxValue)
                    }
                    scrollState.scrollTo(targetScroll)
                }
                scrollNavigation.isQQHeroCardVisible = visibleCheck
                scrollNavigation.scrollQQHeroToCard = scrollToCard
                scrollNavigation.qqHeroScrollState = scrollState
            }
            onDispose {
                if (scrollNavigation != null) {
                    scrollNavigation.isQQHeroCardVisible = null
                    scrollNavigation.scrollQQHeroToCard = null
                    scrollNavigation.qqHeroScrollState = null
                }
            }
        }

        // 单时钟 800ms 协调器：同步驱动旧卡收起 + 新卡展开 + 视口逐帧平滑对齐，末尾显式 Unit 规避 Kotlin 2.4 ClassCastException
        LaunchedEffect(expandedCard) {
            val targetForYou = if (expandedCard == QQHeroCardType.FOR_YOU) 1f else 0f
            val targetDaily30 = if (expandedCard == QQHeroCardType.DAILY_30) 1f else 0f
            val startForYou = forYouExpansion
            val startDaily30 = daily30Expansion
            if (abs(targetForYou - startForYou) < 0.0005f && abs(targetDaily30 - startDaily30) < 0.0005f) {
                return@LaunchedEffect
            }

            forYouCollapsing = targetForYou < startForYou
            daily30Collapsing = targetDaily30 < startDaily30

            val startScroll = scrollState.value.toFloat()
            val startCardViewportLeft = when (expandedCard) {
                QQHeroCardType.FOR_YOU -> -startScroll
                QQHeroCardType.DAILY_30 -> {
                    val forYouCurW = collapsedPx + (expandedPx - collapsedPx) * startForYou
                    (forYouCurW + gapPx) - startScroll
                }
                else -> -startScroll
            }
            val collapsingFromDaily30 = expandedCard == QQHeroCardType.NONE && startDaily30 > 0.05f
            val involvesDaily30 = expandedCard == QQHeroCardType.DAILY_30 || startDaily30 > 0.05f
            val animDurationMs = if (involvesDaily30) 750 else 650

            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = animDurationMs, easing = QQExpandEasing)
            ) { eased, _ ->
                val nextForYou = lerpFloat(startForYou, targetForYou, eased).coerceIn(0f, 1f)
                val nextDaily30 = lerpFloat(startDaily30, targetDaily30, eased).coerceIn(0f, 1f)
                forYouExpansion = nextForYou
                daily30Expansion = nextDaily30

                val desiredScroll = when (expandedCard) {
                    QQHeroCardType.FOR_YOU -> {
                        val desiredViewportLeft = lerpFloat(startCardViewportLeft, 0f, eased)
                        -desiredViewportLeft
                    }
                    QQHeroCardType.DAILY_30 -> {
                        val forYouCurW = collapsedPx + (expandedPx - collapsedPx) * nextForYou
                        val cardContentLeft = forYouCurW + gapPx
                        val desiredViewportLeft = lerpFloat(startCardViewportLeft, 0f, eased)
                        cardContentLeft - desiredViewportLeft
                    }
                    else -> {
                        if (collapsingFromDaily30) lerpFloat(startScroll, 0f, eased) else Float.NaN
                    }
                }
                if (!desiredScroll.isNaN()) {
                    val delta = desiredScroll - scrollState.value.toFloat()
                    if (abs(delta) >= 0.5f) {
                        scrollState.dispatchRawDelta(delta)
                    }
                }
            }

            forYouExpansion = targetForYou
            daily30Expansion = targetDaily30
            forYouCollapsing = false
            daily30Collapsing = false

            val finalScrollPx = when (expandedCard) {
                QQHeroCardType.FOR_YOU -> 0
                QQHeroCardType.DAILY_30 -> (collapsedPx + gapPx).roundToInt()
                else -> if (collapsingFromDaily30) 0 else -1
            }
            if (finalScrollPx >= 0 && abs(scrollState.value - finalScrollPx) > 1) {
                scrollState.scrollTo(finalScrollPx)
            }
            Unit
        }

        // 对齐三行式歌曲轨（RemoteSongRail）的左边缘吸附手感：
        // 手指松开瞬间承接初速度直接平滑吸附到「猜你喜欢 / 每日30首 / 百万收藏 / 歌手漫游」卡片左边缘，一气呵成无二次顿挫
        val snapVelThresholdPx = with(density) { 240.dp.toPx() }
        val heroSnapFling = remember(scrollState, collapsedPx, expandedPx, gapPx, snapVelThresholdPx) {
            object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                    val maxScroll = scrollState.maxValue.toFloat()
                    if (maxScroll <= 1f || forYouCollapsing || daily30Collapsing) return 0f
                    val w0 = collapsedPx + (expandedPx - collapsedPx) * forYouExpansion
                    val w1 = collapsedPx + (expandedPx - collapsedPx) * daily30Expansion
                    val stops = listOf(
                        0f,
                        (w0 + gapPx).coerceIn(0f, maxScroll),
                        (w0 + w1 + 2f * gapPx).coerceIn(0f, maxScroll),
                        (w0 + w1 + collapsedPx + 3f * gapPx).coerceIn(0f, maxScroll),
                        maxScroll
                    ).distinct().sorted()
                    val cur = scrollState.value.toFloat()
                    val target = when {
                        initialVelocity > snapVelThresholdPx -> {
                            val nextStop = stops.firstOrNull { it > cur + 4f } ?: stops.last()
                            if (initialVelocity >= snapVelThresholdPx * 4.2f) {
                                val projected = (cur + initialVelocity * 0.22f).coerceIn(nextStop, maxScroll)
                                stops.minByOrNull { abs(it - projected) } ?: nextStop
                            } else {
                                nextStop
                            }
                        }
                        initialVelocity < -snapVelThresholdPx -> {
                            val prevStop = stops.lastOrNull { it < cur - 4f } ?: stops.first()
                            if (initialVelocity <= -snapVelThresholdPx * 4.2f) {
                                val projected = (cur + initialVelocity * 0.22f).coerceIn(0f, prevStop)
                                stops.minByOrNull { abs(it - projected) } ?: prevStop
                            } else {
                                prevStop
                            }
                        }
                        else -> stops.minByOrNull { abs(it - cur) } ?: cur
                    }
                    var lastVal = cur
                    AnimationState(
                        initialValue = cur,
                        initialVelocity = initialVelocity.coerceIn(-4800f, 4800f)
                    ).animateTo(
                        targetValue = target,
                        animationSpec = spring(dampingRatio = 0.92f, stiffness = 380f)
                    ) {
                        val delta = value - lastVal
                        lastVal = value
                        if (abs(delta) > 0.05f) {
                            scrollBy(delta)
                        }
                    }
                    return 0f
                }
            }
        }

        val isPlayingForYou = playerState.isPlaying && state.activeCard == QQHeroCardType.FOR_YOU
        val isPlayingDaily30 = playerState.isPlaying && state.activeCard == QQHeroCardType.DAILY_30
        val isPlayingTopFav = playerState.isPlaying && state.activeCard == QQHeroCardType.TOP_FAV
        val isPlayingStarMix = playerState.isPlaying && state.activeCard == QQHeroCardType.STAR_MIX
        val isPlayingNewSongs = playerState.isPlaying && state.activeCard == QQHeroCardType.NEW_SONGS
        val card3Visible by remember(scrollState, collapsedPx, expandedPx, gapPx, startPadPx, viewportWidthPx) {
            derivedStateOf {
                val w0 = collapsedPx + (expandedPx - collapsedPx) * forYouExpansion
                val w1 = collapsedPx + (expandedPx - collapsedPx) * daily30Expansion
                val left = w0 + w1 + 2f * gapPx
                val right = left + collapsedPx
                val viewLeft = scrollState.value.toFloat() - startPadPx
                val viewRight = viewLeft + viewportWidthPx
                right > viewLeft && left < viewRight
            }
        }
        val card5Visible by remember(scrollState, collapsedPx, expandedPx, gapPx, startPadPx, viewportWidthPx) {
            derivedStateOf {
                val w0 = collapsedPx + (expandedPx - collapsedPx) * forYouExpansion
                val w1 = collapsedPx + (expandedPx - collapsedPx) * daily30Expansion
                val left = w0 + w1 + 2f * collapsedPx + 4f * gapPx
                val right = left + collapsedPx
                val viewLeft = scrollState.value.toFloat() - startPadPx
                val viewRight = viewLeft + viewportWidthPx
                right > viewLeft && left < viewRight
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(state = scrollState, flingBehavior = heroSnapFling)
                .padding(start = startPadding, end = effectiveEndPadding),
            horizontalArrangement = Arrangement.spacedBy(QQCardGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Card 1: For You（猜你喜欢，点击卡片展开/收起）
            val forYouWidth = collapsedWidth + (expandedWidth - collapsedWidth) * forYouExpansion
            QQForYouExpandableCard(
                state = state,
                expansion = forYouExpansion,
                isCollapsing = forYouCollapsing,
                isPlayingThis = isPlayingForYou,
                width = forYouWidth,
                height = cardHeight,
                expandedWidth = expandedWidth,
                playBtnSize = playBtnSize,
                onTogglePlay = { state.toggleForYouPlayPause(cloudHome, playerState) },
                onSelectMode = { mode -> state.selectSceneMode(mode, cloudHome) },
                onOpenMoreModes = onOpenMoreModes,
                onCardBodyClick = { state.toggleExpandCard(QQHeroCardType.FOR_YOU) },
                onOpenCoverPlayer = {
                    if (!playerState.hasQueue && state.currentForYouSong != null) {
                        state.toggleForYouPlayPause(cloudHome, playerState)
                    }
                    onOpenPlayer()
                },
                modifier = Modifier.songReturnHighlight(
                    scrollNavigation = scrollNavigation,
                    matches = scrollNavigation?.highlightIsHeader == true && scrollNavigation.highlightQQCard == QQHeroCardType.FOR_YOU,
                    peakScale = 1.065f
                )
            )

            // Card 2: Daily 30（每日30首，点击卡片展开/收起）
            val daily30Width = collapsedWidth + (expandedWidth - collapsedWidth) * daily30Expansion
            QQDaily30ExpandableCard(
                state = state,
                expansion = daily30Expansion,
                isPlayingThis = isPlayingDaily30,
                width = daily30Width,
                height = cardHeight,
                expandedWidth = expandedWidth,
                playBtnSize = playBtnSize,
                onTogglePlay = { state.toggleDaily30PlayPause(cloudHome, playerState) },
                onSkipSong = { delta -> state.stepDaily30(delta, cloudHome, playerState) },
                onOpenDaily30Detail = {
                    if (state.daily30Songs.isNotEmpty()) {
                        onOpenCardDetail("每日30首", state.daily30Songs)
                    } else {
                        state.ensurePeekCardsLoaded()
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context,
                            "每日30首加载中，请稍候",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                    }
                },
                onCardBodyClick = { state.toggleExpandCard(QQHeroCardType.DAILY_30) },
                onOpenCoverPlayer = {
                    if (!playerState.hasQueue && state.currentDaily30Song != null) {
                        state.toggleDaily30PlayPause(cloudHome, playerState)
                    }
                    onOpenPlayer()
                },
                modifier = Modifier.songReturnHighlight(
                    scrollNavigation = scrollNavigation,
                    matches = scrollNavigation?.highlightIsHeader == true && scrollNavigation.highlightQQCard == QQHeroCardType.DAILY_30,
                    peakScale = 1.065f
                )
            )

            // Card 3: TOP Fav（百万收藏，点击卡片进入三行式歌曲列表详情页）
            QQTopFavCard(
                song = state.currentTopFavSong,
                videoUrl = state.topFavVideoUrl,
                isPlayingThis = isPlayingTopFav,
                isCardVisible = card3Visible,
                width = collapsedWidth,
                height = cardHeight,
                playBtnSize = playBtnSize,
                onTogglePlay = { state.togglePeekCardPlayPause(QQHeroCardType.TOP_FAV, cloudHome, playerState) },
                onCardClick = {
                    if (state.topFavSongs.isNotEmpty()) {
                        onOpenCardDetail("百万收藏", state.topFavSongs)
                    } else {
                        state.ensurePeekCardsLoaded()
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context,
                            "百万收藏加载中，请稍候",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.songReturnHighlight(
                    scrollNavigation = scrollNavigation,
                    matches = scrollNavigation?.highlightIsHeader == true && scrollNavigation.highlightQQCard == QQHeroCardType.TOP_FAV,
                    peakScale = 1.065f
                )
            )

            // Card 4: Star MiX（歌手漫游，点击卡片进入三行式歌曲列表详情页）
            QQStarMixCard(
                song = state.currentStarMixSong,
                coverUrl = state.resolvedStarMixPortraitUrl,
                isPlayingThis = isPlayingStarMix,
                width = collapsedWidth,
                height = cardHeight,
                playBtnSize = playBtnSize,
                onTogglePlay = { state.togglePeekCardPlayPause(QQHeroCardType.STAR_MIX, cloudHome, playerState) },
                onCardClick = {
                    if (state.starMixSongs.isNotEmpty()) {
                        onOpenCardDetail("歌手漫游", state.starMixSongs)
                    } else {
                        state.ensurePeekCardsLoaded()
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context,
                            "歌手漫游加载中，请稍候",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.songReturnHighlight(
                    scrollNavigation = scrollNavigation,
                    matches = scrollNavigation?.highlightIsHeader == true && scrollNavigation.highlightQQCard == QQHeroCardType.STAR_MIX,
                    peakScale = 1.065f
                )
            )

            // Card 5: New Songs（新歌推荐，点击卡片进入三行式歌曲列表详情页）
            QQNewSongsDiscCard(
                state = state,
                isPlayingThis = isPlayingNewSongs,
                isCardVisible = card5Visible,
                width = collapsedWidth,
                height = cardHeight,
                playBtnSize = playBtnSize,
                onTogglePlay = { state.togglePeekCardPlayPause(QQHeroCardType.NEW_SONGS, cloudHome, playerState) },
                onCardClick = {
                    if (state.newSongs.isNotEmpty()) {
                        onOpenCardDetail("新歌推荐", state.newSongs)
                    } else {
                        state.ensurePeekCardsLoaded()
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context,
                            "新歌推荐加载中，请稍候",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.songReturnHighlight(
                    scrollNavigation = scrollNavigation,
                    matches = scrollNavigation?.highlightIsHeader == true && scrollNavigation.highlightQQCard == QQHeroCardType.NEW_SONGS,
                    peakScale = 1.065f
                )
            )
        }
    }
}

/**
 * 卡片 1：For You（猜你喜欢）
 */
@Composable
private fun QQForYouExpandableCard(
    state: QQForYouState,
    expansion: Float,
    isCollapsing: Boolean,
    isPlayingThis: Boolean,
    width: Dp,
    height: Dp,
    expandedWidth: Dp,
    playBtnSize: Dp,
    onTogglePlay: () -> Unit,
    onSelectMode: (QQSceneMode) -> Unit,
    onOpenMoreModes: () -> Unit,
    onCardBodyClick: () -> Unit,
    onOpenCoverPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentForYouSong
    val coverUrl = song?.coverUrl
    LaunchedEffect(coverUrl) {
        if (!coverUrl.isNullOrBlank()) state.preloadVisual(coverUrl)
        Unit
    }
    LaunchedEffect(song?.songId) {
        if (song != null) state.ensureSongBlurb(song)
        Unit
    }

    val headerActive = LocalHomeHeaderActive.current
    val canAutoPreview = headerActive &&
        expansion <= 0.001f &&
        state.activeCard != QQHeroCardType.FOR_YOU &&
        state.forYouSongs.size > 1

    // 1:1 复刻 QQ 音乐 V21 `GuessYouLikeV21ViewHolder` 自动轮播逻辑：
    // 未播放且未暂停于 For You（activeCard != FOR_YOU）时，延迟 3 秒启动，每 5 秒丝滑轮播下一首封面；
    // 一旦播放过 For You，即使暂停（activeCard 仍为 FOR_YOU）也不再轮播，切到其它卡片/歌单后恢复。
    LaunchedEffect(canAutoPreview, state.forYouSongs) {
        if (!canAutoPreview) return@LaunchedEffect
        delay(10_000L)
        while (true) {
            val nextUrl = state.peekNextForYouSong()?.coverUrl
            if (!nextUrl.isNullOrBlank()) {
                state.preloadVisual(nextUrl)
                withTimeoutOrNull(1800L) {
                    snapshotFlow {
                        state.visualAssets[nextUrl] != null || QQVisualAssetCache.get(nextUrl) != null
                    }.first { it }
                }
            }
            if (state.activeCard == QQHeroCardType.FOR_YOU) break
            state.advanceForYouPreview()
            delay(10_000L)
        }
        Unit
    }

    val currentAsset = coverUrl?.let { state.visualAssets[it] ?: QQVisualAssetCache.get(it) }
    val blurbText = state.forYouBlurbText()

    var outgoingAsset by remember { mutableStateOf<QQCoverVisualAsset?>(null) }
    var activeAsset by remember { mutableStateOf(currentAsset) }
    var outgoingSong by remember { mutableStateOf<RemoteSong?>(null) }
    var lastCommittedSong by remember { mutableStateOf(song) }
    var switchIsLarge by remember { mutableStateOf(expansion >= 0.5f) }
    val switchProgress = remember { Animatable(1f) }

    // 同步捕获首帧切歌状态：在 LaunchedEffect 触发前即锁死在 0f 并继续显示旧歌名与旧封面，
    // 彻底消除换歌首帧歌名瞬间抽搐跳变/闪烁再淡出淡入的 1 帧滞后 bug。
    val pendingVisualSwitch = currentAsset != null && activeAsset != null && currentAsset !== activeAsset
    val effectiveCurrentAsset = if (pendingVisualSwitch) currentAsset else activeAsset
    val effectiveOutgoingAsset = if (pendingVisualSwitch) activeAsset else outgoingAsset
    val effectiveSwitchIsLarge = if (pendingVisualSwitch) (expansion >= 0.5f) else switchIsLarge
    val effectiveSwitchProgress = if (pendingVisualSwitch) 0f else switchProgress.value
    val effectiveOutgoingSong = if (pendingVisualSwitch) lastCommittedSong else outgoingSong

    LaunchedEffect(currentAsset) {
        if (currentAsset != null && currentAsset !== activeAsset) {
            val largeNow = expansion >= 0.5f
            // 先把 switchProgress 归零，再原子切换 activeAsset，彻底消除 pendingVisualSwitch 退出瞬间 1 帧回到 1f 的可能
            switchProgress.snapTo(0f)
            outgoingAsset = activeAsset
            outgoingSong = lastCommittedSong
            lastCommittedSong = song
            switchIsLarge = largeNow
            activeAsset = currentAsset
            switchProgress.animateTo(1f, tween(if (largeNow) 1000 else 1033, easing = LinearEasing))
            outgoingAsset = null
            outgoingSong = null
        } else if (activeAsset == null && currentAsset != null) {
            activeAsset = currentAsset
            lastCommittedSong = song
        }
        Unit
    }
    LaunchedEffect(song?.songId, currentAsset) {
        // 同封面不同歌（或封面尚未变化但已无切换动画）时静默同步 lastCommittedSong
        if (!pendingVisualSwitch && outgoingAsset == null && song != null && (currentAsset == null || currentAsset === activeAsset)) {
            if (activeAsset == null || currentAsset === activeAsset) {
                lastCommittedSong = song
            }
        }
        Unit
    }

    val ambientColor by animateColorAsState(
        targetValue = (effectiveCurrentAsset ?: currentAsset)?.ambientColor ?: Color(0xFF475752),
        animationSpec = tween(550),
        label = "forYouAmbient"
    )

    val titleInterp = QQFanEasing.transform(expansion)
    val smallAlpha = 1f - phaseRange(expansion, 0f, 0.26666668f)
    val largeSongAlpha = phaseRange(expansion, 0.26666668f, 1f)
    val revealProgress = QQRevealEasing.transform(expansion)
    val blurbAlpha = phaseRange(expansion, 0.13333334f, 0.8666667f)
    val quoteAndModesAlpha = phaseRange(expansion, 0.26666668f, 1f)

    val modesFixedWidth = (expandedWidth * 0.62f).coerceAtLeast(184.dp)
    val blurbFixedWidth = (expandedWidth * 0.55f).coerceAtLeast(164.dp)

    val noPadTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(QQCardCorner))
            .background(ambientColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCardBodyClick
            )
    ) {
        ForYouVisualCanvas(
            currentAsset = effectiveCurrentAsset,
            outgoingAsset = effectiveOutgoingAsset,
            switchProgress = effectiveSwitchProgress,
            switchIsLarge = effectiveSwitchIsLarge,
            expansion = expansion,
            isCollapsing = isCollapsing,
            ambientColor = ambientColor,
            modifier = Modifier.fillMaxSize()
        )

        // 展开态右半边音乐封面热区：点击进入音乐播放器页面；仅左半边模糊区域点击收起小卡
        if (expansion > 0.75f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(expandedWidth * 0.46f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenCoverPlayer
                    )
            )
        }

        // 顶部主标题「For You」
        Text(
            text = "For You",
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            style = noPadTextStyle,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 11.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    val s = lerpFloat(1f, 0.84f, titleInterp)
                    scaleX = s
                    scaleY = s
                    translationY = 4.dp.toPx() * titleInterp
                }
        )

        // 副标题槽位：收起态为场景模式，展开态为走马灯「歌名 - 歌手」（复用酷狗毛玻璃卡无遮首字模糊淡化带）
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 36.dp)
                .width(blurbFixedWidth)
                .graphicsLayer { translationY = 2.dp.toPx() * titleInterp }
        ) {
            if (smallAlpha > 0.005f) {
                Text(
                    text = state.forYouCollapsedSubtitle,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = aospCjkFontFamily(),
                    style = noPadTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = smallAlpha }
                )
            }
            if (largeSongAlpha > 0.005f) {
                val songLine = if (song != null) "${song.title} - ${song.artist}" else state.forYouCollapsedSubtitle
                AnimatedContent(
                    targetState = songLine,
                    transitionSpec = {
                        ((fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 }))
                            .using(SizeTransform(clip = false))
                    },
                    modifier = Modifier.graphicsLayer { alpha = largeSongAlpha },
                    label = "forYouSongSubtitle"
                ) { line ->
                    RadioSongTitle(
                        text = line,
                        style = noPadTextStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = aospCjkFontFamily()
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        holdMs = 2000L,
                        marqueeGutter = 8.dp,
                        softVerticalEdges = false,
                        scrolling = isPlayingThis,
                        finishCycleOnPause = true
                    )
                }
            }
        }

        // 展开态中左区：严格约束在副标题下方(56dp)与底部 4 模块上方(49dp)之间居中，永不重合；引号 20×12dp + 5dp 间距
        if (blurbAlpha > 0.005f || quoteAndModesAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 13.dp, top = 56.dp, bottom = 49.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(modifier = Modifier.width(blurbFixedWidth)) {
                    QQQuoteMarkIcon(
                        modifier = Modifier
                            .size(width = 20.dp, height = 12.dp)
                            .graphicsLayer { alpha = quoteAndModesAlpha }
                    )
                    Spacer(Modifier.height(5.dp))
                    AnimatedContent(
                        targetState = blurbText,
                        transitionSpec = {
                            (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .qqRevealMask(revealProgress)
                            .graphicsLayer { alpha = blurbAlpha },
                        label = "forYouBlurb"
                    ) { text ->
                        Text(
                            text = text,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.92f),
                            fontFamily = aospCjkFontFamily(),
                            style = noPadTextStyle,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 收起态底部左侧：酷狗毛玻璃卡同款双端透明模糊淡化带走马灯（左淡化带不遮首字）
        // 同步复刻 QQ 音乐 V21 `GuessYouLikeV21ViewHolder.updateSongSwitchContent` 中点淡出淡入换歌名，
        // 结合 pendingVisualSwitch 首帧锁死旧歌名，彻底杜绝切换前 1 帧闪跳/抽搐。
        if (smallAlpha > 0.005f) {
            val isSwitchingVisual = effectiveOutgoingAsset != null && effectiveCurrentAsset != null && effectiveSwitchProgress < 1f
            val waitingNewCover = !isSwitchingVisual && activeAsset != null && currentAsset == null && lastCommittedSong != null
            val textMid = if (effectiveSwitchIsLarge) 0.5f else 0.516129f
            val shownBottomSong = when {
                isSwitchingVisual && effectiveSwitchProgress < textMid -> effectiveOutgoingSong ?: lastCommittedSong ?: song
                waitingNewCover -> lastCommittedSong ?: song
                else -> song
            }
            val textFadeAlpha = if (!isSwitchingVisual) {
                1f
            } else if (effectiveSwitchProgress < textMid) {
                (1f - effectiveSwitchProgress / textMid).coerceIn(0f, 1f)
            } else {
                ((effectiveSwitchProgress - textMid) / (1f - textMid)).coerceIn(0f, 1f)
            }
            val bottomLabel = if (shownBottomSong != null) "${shownBottomSong.title} - ${shownBottomSong.artist}" else "加载中..."
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 13.dp, bottom = 10.dp, end = playBtnSize + 18.dp)
                    .height(playBtnSize),
                contentAlignment = Alignment.CenterStart
            ) {
                RadioSongTitle(
                    text = bottomLabel,
                    style = noPadTextStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = aospCjkFontFamily()
                    ),
                    color = Color.White.copy(alpha = 0.94f * smallAlpha * textFadeAlpha),
                    holdMs = 2000L,
                    marqueeGutter = 8.dp,
                    softVerticalEdges = false,
                    scrolling = isPlayingThis,
                    finishCycleOnPause = true
                )
            }
        }

        // 展开态底部左侧：4 个听歌模式文字底边与右侧圆形暂停按钮底边保持完全平行（同为 bottom = 10.dp）
        if (quoteAndModesAlpha > 0.005f) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 13.dp, bottom = 10.dp)
                    .width(modesFixedWidth)
                    .graphicsLayer { alpha = quoteAndModesAlpha },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                state.quickModes.forEach { mode ->
                    val selected = state.selectedMode.id == mode.id
                    QQModeBarItem(
                        icon = sceneModeIcon(mode.id),
                        label = mode.name,
                        selected = selected,
                        enabled = expansion >= 0.85f,
                        onClick = { onSelectMode(mode) }
                    )
                }
                QQModeBarItem(
                    icon = Icons.Rounded.GridView,
                    label = "更多",
                    selected = false,
                    enabled = expansion >= 0.85f,
                    onClick = onOpenMoreModes
                )
            }
        }

        // 右下角透明挖孔 FlClash 形变播放/暂停按钮
        QQHeroPlayButton(
            isPlaying = isPlayingThis,
            size = playBtnSize,
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

/**
 * For You 专属视觉渲染层（1x/2x 镜像模糊 + 呼吸缩放 + 三向矩阵扫入羽化 + 切歌径向光圈扩散）
 */
@Composable
private fun ForYouVisualCanvas(
    currentAsset: QQCoverVisualAsset?,
    outgoingAsset: QQCoverVisualAsset?,
    switchProgress: Float,
    switchIsLarge: Boolean,
    expansion: Float,
    isCollapsing: Boolean,
    ambientColor: Color,
    modifier: Modifier = Modifier
) {
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val topMaskPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) } }
    val leftMaskPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) } }
    val bottomMaskPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) } }
    val radialMaskPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) } }
    val scrimPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    val topMatrix = remember { Matrix() }
    val leftMatrix = remember { Matrix() }
    val bottomMatrix = remember { Matrix() }

    val cardRect = remember { RectF() }
    val coverRect = remember { RectF() }
    val layerRect = remember { RectF() }

    var cachedSide by remember { mutableFloatStateOf(-1f) }
    var cachedHeight by remember { mutableFloatStateOf(-1f) }
    var topScrimShader by remember { mutableStateOf<LinearGradient?>(null) }
    var bottomScrimShader by remember { mutableStateOf<LinearGradient?>(null) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val nc = drawContext.canvas.nativeCanvas
        cardRect.set(0f, 0f, w, h)

        scrimPaint.shader = null
        scrimPaint.color = ambientColor.toArgb()
        scrimPaint.alpha = 255
        nc.drawRect(cardRect, scrimPaint)

        if (abs(cachedHeight - h) > 0.5f) {
            cachedHeight = h
            topScrimShader = LinearGradient(0f, 0f, 0f, h * (102f / 430f), 0x26000000, 0x00000000, Shader.TileMode.CLAMP)
            bottomScrimShader = LinearGradient(0f, h * (339f / 430f), 0f, h, 0x00000000, 0x1A000000, Shader.TileMode.CLAMP)
        }

        val side = h * (326f / 430f)
        if (abs(cachedSide - side) > 0.5f) {
            cachedSide = side
            topMaskPaint.shader = LinearGradient(
                0f, 0f, 0f, side * 0.20f,
                GUESS_TOP_FEATHER_COLORS, GUESS_TOP_FEATHER_STOPS, Shader.TileMode.CLAMP
            )
            leftMaskPaint.shader = LinearGradient(
                0f, 0f, side * 0.40f, 0f,
                0xFFFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP
            )
            bottomMaskPaint.shader = LinearGradient(
                0f, side * 0.65f, 0f, side,
                0x00FFFFFF, 0xFFFFFFFF.toInt(), Shader.TileMode.CLAMP
            )
        }

        fun drawBlurredBg(asset: QQCoverVisualAsset, alphaFrac: Float) {
            if (alphaFrac <= 0.005f) return
            val bgScale = 1f + 0.04f * QQFanEasing.transform(expansion)
            nc.save()
            nc.scale(bgScale, bgScale, w * 0.5f, h * 0.5f)
            if (expansion < 1f && !asset.smallBlurred.isRecycled) {
                bmpPaint.alpha = (255f * alphaFrac).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(asset.smallBlurred, null, cardRect, bmpPaint)
            }
            if (expansion > 0f && !asset.largeBlurred.isRecycled) {
                bmpPaint.alpha = (255f * expansion * alphaFrac).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(asset.largeBlurred, null, cardRect, bmpPaint)
            }
            bmpPaint.alpha = 255
            nc.restore()
        }

        val coverLeft = max(w - side, 0f)
        val coverTop = h * (104f / 430f) * (1f - expansion)
        coverRect.set(coverLeft, coverTop, coverLeft + side, coverTop + side)
        layerRect.set(coverLeft - 2f, coverTop - 2f, coverLeft + side + 2f, coverTop + side + 2f)

        fun applyFeatherMasks() {
            val sweepRaw = if (isCollapsing) {
                (((1f - expansion) - 0.73f) / 0.27f).coerceIn(0f, 1f)
            } else {
                (1f - (expansion / 0.26666668f)).coerceIn(0f, 1f)
            }
            val sweepInterp = QQRevealEasing.transform(sweepRaw)

            topMatrix.setTranslate(coverLeft, coverTop)
            leftMatrix.setTranslate(coverLeft - (0.40f * side * sweepInterp), coverTop)
            bottomMatrix.setTranslate(coverLeft, coverTop + (0.35f * side * sweepInterp))
            topMaskPaint.shader?.setLocalMatrix(topMatrix)
            leftMaskPaint.shader?.setLocalMatrix(leftMatrix)
            bottomMaskPaint.shader?.setLocalMatrix(bottomMatrix)

            val topFadeOut = ((expansion - 0.97f) / 0.03f).coerceIn(0f, 1f)
            val topAlpha = ((1f - topFadeOut) * 255f).roundToInt().coerceIn(0, 255)
            if (topAlpha > 0) {
                topMaskPaint.alpha = topAlpha
                nc.drawRect(layerRect, topMaskPaint)
            }
            if (expansion > 0f) {
                leftMaskPaint.alpha = 255
                nc.drawRect(layerRect, leftMaskPaint)
                bottomMaskPaint.alpha = 255
                nc.drawRect(layerRect, bottomMaskPaint)
            }
        }

        val isSwitching = outgoingAsset != null && currentAsset != null && switchProgress < 1f
        if (isSwitching) {
            val outA = outgoingAsset!!
            val curA = currentAsset!!
            val switchDurationMs = if (switchIsLarge) 1000f else 1033f
            val bgDenom = if (switchIsLarge) 29f / 30f else 29f / 31f
            val bgMix = QQRevealEasing.transform((switchProgress / bgDenom).coerceIn(0f, 1f))
            drawBlurredBg(outA, 1f)
            drawBlurredBg(curA, bgMix)

            val outerLayer = nc.saveLayer(layerRect, null)
            if (!outA.cover.isRecycled) {
                bmpPaint.alpha = 255
                nc.drawBitmap(outA.cover, null, coverRect, bmpPaint)
            }
            val innerLayer = nc.saveLayer(layerRect, null)
            if (!curA.cover.isRecycled) {
                bmpPaint.alpha = 255
                nc.drawBitmap(curA.cover, null, coverRect, bmpPaint)
            }
            val tMs = switchProgress * switchDurationMs
            if (tMs < 900f) {
                val p1 = QQRadialSwitchEasing.transform((tMs / 794.8242f).coerceIn(0f, 1f))
                val p2 = QQRadialSwitchEasing.transform(((tMs - 433.3333f) / 466.6667f).coerceIn(0f, 1f))
                val startCx = (324f * expansion + 167.01f) / 326f
                val startCy = (43f * expansion - 209.35f) / 326f
                val cx = coverLeft + lerpFloat(startCx, 0.51386505f, p1) * side
                val cy = coverTop + lerpFloat(startCy, 0.5353988f, p1) * side
                val radius = ((p1 * 90.82999f) + 165.6f) * side / 326f
                val featherHalf = ((side * 92f / 326f) * (1f - p2)) * 0.5f
                val outerR = max(radius + featherHalf, 1f)
                val innerStop = (max(radius - featherHalf, 0f) / outerR).coerceAtMost(0.9999f)
                radialMaskPaint.shader = RadialGradient(
                    cx, cy, outerR,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0x00FFFFFF),
                    floatArrayOf(0f, innerStop, 1f),
                    Shader.TileMode.CLAMP
                )
                nc.drawRect(layerRect, radialMaskPaint)
                radialMaskPaint.shader = null
            }
            nc.restoreToCount(innerLayer)
            applyFeatherMasks()
            nc.restoreToCount(outerLayer)
        } else if (currentAsset != null) {
            drawBlurredBg(currentAsset, 1f)
            if (!currentAsset.cover.isRecycled) {
                val outerLayer = nc.saveLayer(layerRect, null)
                bmpPaint.alpha = 255
                nc.drawBitmap(currentAsset.cover, null, coverRect, bmpPaint)
                applyFeatherMasks()
                nc.restoreToCount(outerLayer)
            }
        }

        val scrimAlpha = ((1f - expansion) * 255f).roundToInt().coerceIn(0, 255)
        if (scrimAlpha > 0) {
            scrimPaint.shader = topScrimShader
            scrimPaint.alpha = scrimAlpha
            nc.drawRect(0f, 0f, w, h * (102f / 430f), scrimPaint)

            scrimPaint.shader = bottomScrimShader
            scrimPaint.alpha = scrimAlpha
            nc.drawRect(0f, h * (339f / 430f), w, h, scrimPaint)
        }

        val expandedScrim = (expansion * 255f).roundToInt().coerceIn(0, 255)
        if (expandedScrim > 0) {
            scrimPaint.shader = LinearGradient(0f, 0f, w * 0.58f, 0f, 0x33000000, 0x00000000, Shader.TileMode.CLAMP)
            scrimPaint.alpha = expandedScrim
            nc.drawRect(0f, 0f, w * 0.58f, h, scrimPaint)

            scrimPaint.shader = LinearGradient(0f, h * 0.72f, 0f, h, 0x00000000, 0x42000000, Shader.TileMode.CLAMP)
            scrimPaint.alpha = expandedScrim
            nc.drawRect(0f, h * 0.72f, w, h, scrimPaint)
        }
        scrimPaint.shader = null
    }
}

@Composable
private fun QQModeBarItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tightStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = if (selected) 1f else 0.78f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            lineHeight = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = Color.White.copy(alpha = if (selected) 1f else 0.80f),
            fontFamily = aospCjkFontFamily(),
            style = tightStyle,
            maxLines = 1
        )
    }
}

/**
 * 卡片 2：Daily 30（每日30首）—— 1:1 复刻右侧 3 卡 3D 透视栈、二次贝塞尔丝滑展开与上下切歌 3D 洗牌动画
 */
@Composable
private fun QQDaily30ExpandableCard(
    state: QQForYouState,
    expansion: Float,
    isPlayingThis: Boolean,
    width: Dp,
    height: Dp,
    expandedWidth: Dp,
    playBtnSize: Dp,
    onTogglePlay: () -> Unit,
    onSkipSong: (Int) -> Unit,
    onOpenDaily30Detail: () -> Unit,
    onCardBodyClick: () -> Unit,
    onOpenCoverPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stackSongs = state.daily30StackSongs()
    val currentSong = stackSongs.getOrNull(0)
    LaunchedEffect(stackSongs) {
        stackSongs.forEach { s -> s.coverUrl?.let { state.preloadVisual(it) } }
    }
    LaunchedEffect(currentSong?.songId) {
        if (currentSong != null) state.ensureSongBlurb(currentSong)
    }

    val currentAsset = currentSong?.coverUrl?.let { state.visualAssets[it] ?: QQVisualAssetCache.get(it) }
    // 同步追踪上一曲视觉资源，确保切歌首帧立即从旧底图平滑过渡，杜绝 1 帧背景跳闪
    val assetTrack = remember {
        object {
            var current: QQCoverVisualAsset? = null
            var previous: QQCoverVisualAsset? = null
        }
    }
    if (currentAsset != null && currentAsset !== assetTrack.current) {
        assetTrack.previous = assetTrack.current
        assetTrack.current = currentAsset
    }

    val ambientColor by animateColorAsState(
        targetValue = (assetTrack.current ?: currentAsset)?.ambientColor ?: Color(0xFF2D2E4E),
        animationSpec = tween(550),
        label = "daily30Ambient"
    )

    // 切歌 3D 洗牌动画驱动（同步捕获 pendingSwitch 首帧即锁在 0f，彻底消除 1 帧闪烁跳回 bug）
    val shuffleAnim = remember { Animatable(1f) }
    var activeShuffleDir by remember { mutableStateOf(QQDailySwitchDir.NONE) }
    var activeShuffleSteps by remember { mutableIntStateOf(1) }
    var lastSeq by remember { mutableIntStateOf(state.dailySwitchSeq) }

    val stackBitmaps: List<Bitmap?> = stackSongs.map { s ->
        s.coverUrl?.let { (state.visualAssets[it] ?: QQVisualAssetCache.get(it))?.cover }
    }
    val stackTrack = remember {
        object {
            var songId: String? = null
            var bitmaps: List<Bitmap?> = emptyList()
            var previousBitmaps: List<Bitmap?> = emptyList()
        }
    }
    val curSongKey = currentSong?.songId
    if (curSongKey != null && curSongKey != stackTrack.songId) {
        if (stackTrack.songId != null) {
            stackTrack.previousBitmaps = stackTrack.bitmaps
        }
        stackTrack.songId = curSongKey
        stackTrack.bitmaps = stackBitmaps
    } else if (curSongKey == stackTrack.songId) {
        stackTrack.bitmaps = stackBitmaps
    }

    val pendingSwitch = state.dailySwitchSeq != lastSeq
    val effectiveShuffleDir = if (pendingSwitch) state.dailySwitchDir else activeShuffleDir
    val effectiveShuffleSteps = if (pendingSwitch) state.dailySwitchSteps else activeShuffleSteps
    val effectiveShuffleProgress = if (pendingSwitch) 0f else shuffleAnim.value
    val effectiveOutgoingAsset = if (effectiveShuffleDir != QQDailySwitchDir.NONE) assetTrack.previous else null

    LaunchedEffect(state.dailySwitchSeq) {
        if (state.dailySwitchSeq != lastSeq) {
            activeShuffleDir = state.dailySwitchDir
            activeShuffleSteps = state.dailySwitchSteps
            shuffleAnim.snapTo(0f)
            lastSeq = state.dailySwitchSeq
            val dur = when {
                activeShuffleDir == QQDailySwitchDir.FADE -> 480
                activeShuffleSteps == 2 -> 880
                else -> 700
            }
            val easing = if (activeShuffleDir == QQDailySwitchDir.FADE) FastOutSlowInEasing else QQRevealEasing
            shuffleAnim.animateTo(1f, tween(dur, easing = easing))
            activeShuffleDir = QQDailySwitchDir.NONE
            activeShuffleSteps = 1
            assetTrack.previous = null
            stackTrack.previousBitmaps = emptyList()
        }
        Unit
    }

    val contentProgress = (expansion / 0.8333333f).coerceIn(0f, 1f)
    val titleInterp = QQFanEasing.transform(contentProgress)
    val smallAlpha = 1f - phaseRange(contentProgress, 0f, 0.26666668f)
    val largeSongAlpha = phaseRange(contentProgress, 0.26666668f, 1f)
    val revealProgress = QQRevealEasing.transform(contentProgress)
    val blurbAlpha = phaseRange(contentProgress, 0.13333334f, 0.8666667f)
    val quoteAndGuideAlpha = phaseRange(contentProgress, 0.26666668f, 1f)

    val blurbText = state.daily30BlurbText()
    val blurbFixedWidth = (expandedWidth * 0.45f).coerceAtLeast(142.dp)
    val noPadTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    val latestOnSkip by rememberUpdatedState(onSkipSong)
    val latestOnCardBodyClick by rememberUpdatedState(onCardBodyClick)
    val latestOnOpenCoverPlayer by rememberUpdatedState(onOpenCoverPlayer)
    val cardWidthPx = with(LocalDensity.current) { width.toPx() }
    val latestCardWidthPx by rememberUpdatedState(cardWidthPx)

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(QQCardCorner))
            .background(ambientColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCardBodyClick
            )
    ) {
        Daily30VisualCanvas(
            currentAsset = assetTrack.current ?: currentAsset,
            outgoingAsset = effectiveOutgoingAsset,
            stackBitmaps = stackBitmaps,
            outgoingStackBitmaps = if (effectiveShuffleDir == QQDailySwitchDir.FADE) stackTrack.previousBitmaps else emptyList(),
            expansion = expansion,
            shuffleDir = effectiveShuffleDir,
            shuffleSteps = effectiveShuffleSteps,
            shuffleProgress = effectiveShuffleProgress,
            ambientColor = ambientColor,
            modifier = Modifier.fillMaxSize()
        )

        // 右侧 3D 封面区交互热区：上下滑动切换上/下一首；
        // 轻点封面精准命中 3 张 3D 封面：第 1 张进播放器、第 2 张下一首、第 3 张下下首；
        // 点到封面外空白处（未命中 3 张封面/解读歌单/暂停钮）则收起卡片；横向滑动不拦截。
        if (expansion > 0.75f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(expandedWidth * 0.47f)
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalDx = 0f
                            var totalDy = 0f
                            var verticalDrag = false
                            var horizontalDrag = false
                            var pointerUpClean = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUp()) {
                                    if (!verticalDrag && !horizontalDrag && !change.isConsumed) {
                                        change.consume()
                                        pointerUpClean = true
                                    } else if (verticalDrag) {
                                        change.consume()
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y
                                if (!verticalDrag && !horizontalDrag) {
                                    if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx)) {
                                        verticalDrag = true
                                    } else if (abs(totalDx) > slop && abs(totalDx) >= abs(totalDy)) {
                                        horizontalDrag = true
                                        break
                                    }
                                }
                                if (verticalDrag) {
                                    change.consume()
                                }
                            }
                            if (verticalDrag && abs(totalDy) > 28f) {
                                latestOnSkip(if (totalDy < 0f) 1 else -1)
                            } else if (pointerUpClean) {
                                val offsetX = latestCardWidthPx - size.width
                                val slot = hitDailyLargeCard(
                                    xPx = down.position.x + offsetX,
                                    yPx = down.position.y,
                                    cardHeightPx = size.height.toFloat()
                                )
                                when (slot) {
                                    0 -> latestOnOpenCoverPlayer()
                                    1, 2 -> latestOnSkip(slot)
                                    else -> latestOnCardBodyClick()
                                }
                            }
                        }
                    }
            )
        }

        // 顶部主标题「Daily 30」
        Text(
            text = "Daily 30",
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            style = noPadTextStyle,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 11.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    val s = lerpFloat(1f, 0.84f, titleInterp)
                    scaleX = s
                    scaleY = s
                    translationY = 4.dp.toPx() * titleInterp
                }
        )

        // 副标题槽位：「每日30首」↔ 展开态走马灯「歌名 - 歌手」（复用无遮首字模糊淡化带）
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 36.dp)
                .width(blurbFixedWidth)
                .graphicsLayer { translationY = 2.dp.toPx() * titleInterp }
        ) {
            if (smallAlpha > 0.005f) {
                Text(
                    text = "每日30首",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = aospCjkFontFamily(),
                    style = noPadTextStyle,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer { alpha = smallAlpha }
                )
            }
            if (largeSongAlpha > 0.005f) {
                val songHeader = if (currentSong != null) "${currentSong.title} - ${currentSong.artist}" else "每日30首"
                AnimatedContent(
                    targetState = songHeader,
                    transitionSpec = {
                        (fadeIn(tween(280)) togetherWith fadeOut(tween(180)))
                            .using(SizeTransform(clip = false))
                    },
                    modifier = Modifier.graphicsLayer { alpha = largeSongAlpha },
                    label = "daily30Header"
                ) { line ->
                    RadioSongTitle(
                        text = line,
                        style = noPadTextStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = aospCjkFontFamily()
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        holdMs = 2000L,
                        marqueeGutter = 8.dp,
                        softVerticalEdges = false,
                        scrolling = isPlayingThis,
                        finishCycleOnPause = true
                    )
                }
            }
        }

        // 展开态中左区：20×12dp 引号 + 5dp 间距 + 3 行简介，严格约束在底部链接上方永不重合
        if (blurbAlpha > 0.005f || quoteAndGuideAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 13.dp, top = 56.dp, bottom = 44.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(modifier = Modifier.width(blurbFixedWidth)) {
                    QQQuoteMarkIcon(
                        modifier = Modifier
                            .size(width = 20.dp, height = 12.dp)
                            .graphicsLayer { alpha = quoteAndGuideAlpha }
                    )
                    Spacer(Modifier.height(5.dp))
                    AnimatedContent(
                        targetState = blurbText,
                        transitionSpec = {
                            fadeIn(tween(300)) togetherWith fadeOut(tween(180))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .qqRevealMask(revealProgress)
                            .graphicsLayer { alpha = blurbAlpha },
                        label = "daily30Blurb"
                    ) { text ->
                        Text(
                            text = text,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.92f),
                            fontFamily = aospCjkFontFamily(),
                            style = noPadTextStyle,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 收起态底部左侧：酷狗同款双端模糊淡化带走马灯
        if (smallAlpha > 0.005f) {
            val bottomLabel = if (currentSong != null) "${currentSong.title} - ${currentSong.artist}" else "加载每日推荐..."
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 13.dp, bottom = 10.dp, end = playBtnSize + 18.dp)
                    .height(playBtnSize)
                    .graphicsLayer { alpha = smallAlpha },
                contentAlignment = Alignment.CenterStart
            ) {
                RadioSongTitle(
                    text = bottomLabel,
                    style = noPadTextStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = aospCjkFontFamily()
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    holdMs = 2000L,
                    marqueeGutter = 8.dp,
                    softVerticalEdges = false,
                    scrolling = isPlayingThis,
                    finishCycleOnPause = true
                )
            }
        }

        // 展开态左下角：「解读你的今日歌单 >」
        if (quoteAndGuideAlpha > 0.005f) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 13.dp, bottom = 14.dp)
                    .graphicsLayer { alpha = quoteAndGuideAlpha }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        enabled = expansion >= 0.85f,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenDaily30Detail
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "解读你的今日歌单",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = aospCjkFontFamily(),
                    style = noPadTextStyle
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // 右下角透明挖孔 FlClash 形变播放/暂停按钮
        QQHeroPlayButton(
            isPlaying = isPlayingThis,
            size = playBtnSize,
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

/**
 * Daily 30 3D 透视 3 卡视觉渲染层（1:1 复刻 `RecommendForYouV21DailySmallStackMotion` + `Renderer`）：
 * - 收起态：3 张倾斜悬浮小卡（c/d/e）自带柔影、斜向光泽高光与 20% 白细边；
 * - 展开/收起：3 张卡沿精确二次贝塞尔轨道（经由中控点 b）流畅旋入展开态 3D 透视扇形栈（f/g/h）；
 * - 切歌洗牌：展开态上下切歌时 4 张卡在 f(-1)..f(3) 之间做真实 3D 透视飞入/飞出洗牌并伴随背景柔淡切换。
 */
@Composable
private fun Daily30VisualCanvas(
    currentAsset: QQCoverVisualAsset?,
    outgoingAsset: QQCoverVisualAsset?,
    stackBitmaps: List<Bitmap?>,
    outgoingStackBitmaps: List<Bitmap?> = emptyList(),
    expansion: Float,
    shuffleDir: QQDailySwitchDir,
    shuffleProgress: Float,
    ambientColor: Color,
    modifier: Modifier = Modifier,
    shuffleSteps: Int = 1
) {
    val density = LocalDensity.current
    val coverCornerDpPx = with(density) { 5.dp.toPx() }
    val borderStrokeDpPx = with(density) { 1.dp.toPx() }

    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val borderPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.STROKE
        }
    }
    val scrimPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val sheenShader = remember {
        LinearGradient(
            -21.128458f, 30.174564f, 321.12845f, 269.82544f,
            intArrayOf(0x8DFFFFFF.toInt(), 0x15FFFFFF, 0x00FFFFFF, 0x40000000),
            floatArrayOf(0.0f, 0.34f, 0.52f, 1.0f),
            Shader.TileMode.CLAMP
        )
    }
    val baseCorners3D = remember {
        floatArrayOf(-150f, -150f, 0f, 150f, -150f, 0f, 150f, 150f, 0f, -150f, 150f, 0f)
    }
    val srcPts = remember { floatArrayOf(0f, 0f, 300f, 0f, 300f, 300f, 0f, 300f) }
    val dstPts = remember { FloatArray(8) }
    val polyMatrix = remember { Matrix() }
    val unitRect = remember { RectF(0f, 0f, 300f, 300f) }
    val shadowRect = remember { RectF(-200f, -200f, 200f, 200f) }
    val unitPath = remember { AndroidPath() }
    val transformedPath = remember { AndroidPath() }
    val cardRect = remember { RectF() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val scale = h / 430f
        val nc = drawContext.canvas.nativeCanvas
        cardRect.set(0f, 0f, w, h)

        scrimPaint.shader = null
        scrimPaint.color = ambientColor.toArgb()
        scrimPaint.alpha = 255
        nc.drawRect(cardRect, scrimPaint)

        val pB = (expansion / 0.8333333f).coerceIn(0f, 1f)
        val pA = QQRevealEasing.transform(pB)
        val bgScale = 1f + 0.04f * QQFanEasing.transform(pB)

        fun drawBlurredBackdrop(asset: QQCoverVisualAsset?, alphaFrac: Float) {
            if (asset == null || alphaFrac <= 0.005f) return
            nc.save()
            nc.scale(bgScale, bgScale, w * 0.5f, h * 0.5f)
            if (pA < 1f && !asset.smallBlurred.isRecycled) {
                bmpPaint.alpha = (255f * alphaFrac).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(asset.smallBlurred, null, cardRect, bmpPaint)
            }
            if (pA > 0f && !asset.largeBlurred.isRecycled) {
                bmpPaint.alpha = (pA * 255f * alphaFrac).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(asset.largeBlurred, null, cardRect, bmpPaint)
            }
            bmpPaint.alpha = 255
            nc.restore()
        }

        val isFading = shuffleDir == QQDailySwitchDir.FADE && shuffleProgress < 1f
        val isShuffling = shuffleDir != QQDailySwitchDir.NONE && shuffleDir != QQDailySwitchDir.FADE && shuffleProgress < 1f && expansion > 0.75f
        if ((isFading || isShuffling) && outgoingAsset != null && currentAsset != null) {
            drawBlurredBackdrop(outgoingAsset, 1f)
            drawBlurredBackdrop(currentAsset, shuffleProgress.coerceIn(0f, 1f))
        } else {
            drawBlurredBackdrop(currentAsset, 1f)
        }

        // 氛围色柔和统一层
        scrimPaint.shader = null
        scrimPaint.color = ambientColor.toArgb()
        scrimPaint.alpha = (lerpFloat(0.42f, 0.54f, pA) * 255f).roundToInt().coerceIn(0, 255)
        nc.drawRect(cardRect, scrimPaint)

        fun project3D(rxDeg: Float, ryDeg: Float, lift: Float, skewXDeg: Float) {
            val rx = rxDeg * (PI.toFloat() / 180f)
            val ry = ryDeg * (PI.toFloat() / 180f)
            val sk = skewXDeg * (PI.toFloat() / 180f)
            val cosX = cos(rx); val sinX = sin(rx)
            val cosY = cos(ry); val sinY = sin(ry)
            val cosSk = cos(sk); val sinSk = sin(sk)
            for (i in 0 until 4) {
                val i3 = i * 3
                val oy = baseCorners3D[i3 + 1]
                val px = baseCorners3D[i3] - oy * sinSk
                val py = oy * cosSk
                val pz = baseCorners3D[i3 + 2] + lift
                val x1 = cosY * px + sinY * pz
                val z1 = -sinY * px + cosY * pz
                val y2 = cosX * py - sinX * z1
                val z2 = sinX * py + cosX * z1
                val persp = 1500f / max(1500f - z2, 1f)
                dstPts[i * 2] = x1 * persp
                dstPts[i * 2 + 1] = y2 * persp
            }
        }

        val shadowBmp = DailyCardShadowPool.get()

        fun draw3DCard(bitmap: Bitmap?, pose: Daily3DPose, lift: Float = 0f) {
            if (bitmap == null || bitmap.isRecycled || pose.alpha <= 0.005f) return
            val alpha = pose.alpha.coerceIn(0f, 1f)
            val a255 = (alpha * 255f).roundToInt().coerceIn(0, 255)

            nc.save()
            nc.scale(scale, scale)
            nc.translate(pose.x, pose.y)
            nc.rotate(pose.rz)
            nc.scale(pose.scale, pose.scale)

            // 1. 柔和投影（随 lift 动态拉开与淡化，增强 3D 悬浮景深）
            if (shadowBmp != null) {
                nc.save()
                val ox = lift * 0.3f + 4f
                val oy = lift * 0.5f + 8f
                val rad = pose.rz * (PI.toFloat() / 180f)
                val cosR = cos(rad); val sinR = sin(rad)
                nc.translate((cosR * ox + sinR * oy) / pose.scale, (-ox * sinR + oy * cosR) / pose.scale)
                val sScale = 1f + lift * 0.0015f
                nc.scale(sScale, sScale)
                bmpPaint.shader = null
                bmpPaint.color = AndroidColor.WHITE
                bmpPaint.alpha = (alpha * (0.30f - 0.004f * lift).coerceIn(0.12f, 0.34f) * 255f).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(shadowBmp, null, shadowRect, bmpPaint)
                nc.restore()
            }

            // 2. 真实 3D 透视投影映射（rx / ry / skewX / focal = 1500f）
            project3D(pose.rx, pose.ry, lift, pose.skewX)
            if (polyMatrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) {
                val effScale = (scale * pose.scale).coerceAtLeast(0.05f)
                val cornerR = (coverCornerDpPx / effScale).coerceIn(4f, 38f)
                unitPath.reset()
                unitPath.addRoundRect(unitRect, cornerR, cornerR, AndroidPath.Direction.CW)
                transformedPath.reset()
                unitPath.transform(polyMatrix, transformedPath)

                nc.save()
                nc.clipPath(transformedPath)
                nc.save()
                nc.concat(polyMatrix)

                bmpPaint.shader = null
                bmpPaint.color = AndroidColor.WHITE
                bmpPaint.alpha = a255
                nc.drawBitmap(bitmap, null, unitRect, bmpPaint)

                // 3. 斜向柔光光泽层（与 QQ Music V21 DailySmallStackRenderer 一致）
                bmpPaint.shader = sheenShader
                bmpPaint.alpha = (alpha * 0.35f * 255f).roundToInt().coerceIn(0, 255)
                if (Build.VERSION.SDK_INT >= 29) {
                    bmpPaint.blendMode = AndroidBlendMode.SOFT_LIGHT
                }
                nc.drawRect(unitRect, bmpPaint)
                if (Build.VERSION.SDK_INT >= 29) {
                    bmpPaint.blendMode = null
                }
                bmpPaint.shader = null
                nc.restore()

                // 4. 1dp 20% 透明白玻璃描边
                borderPaint.alpha = (alpha * 0.20f * 255f).roundToInt().coerceIn(0, 255)
                borderPaint.strokeWidth = (borderStrokeDpPx * 2f) / effScale
                nc.drawPath(transformedPath, borderPaint)
                nc.restore()
            }
            nc.restore()
        }

        if (stackBitmaps.isNotEmpty()) {
            val b0 = stackBitmaps.getOrNull(0)
            val b1 = stackBitmaps.getOrNull(1) ?: b0
            val b2 = stackBitmaps.getOrNull(2) ?: b1
            val bNext3 = stackBitmaps.getOrNull(3) ?: b0
            val bPrev = stackBitmaps.getOrNull(4) ?: b2
            val bPrev2 = stackBitmaps.getOrNull(5) ?: bPrev

            if (isShuffling && shuffleDir == QQDailySwitchDir.NEXT && shuffleSteps == 2) {
                // 点第 3 张封面直接跳到下下首：相当于两次连续洗牌压缩成一段连贯动画，
                // 第 3 张经由中层槽位顺滑飞到最前，原前两张依次向上飞出淡去，后两张依次从底部飞入。
                val p = shuffleProgress.coerceIn(0f, 1f)
                val liftWave = sin(p * PI.toFloat()) * 14f
                val firstHalf = phaseRange(p, 0f, 0.5f)
                val secondHalf = phaseRange(p, 0.5f, 1f)
                draw3DCard(
                    b2,
                    lerpDailyPose(DAILY_LARGE_FLY_BOTTOM, DAILY_LARGE_2, secondHalf)
                        .copy(alpha = phaseRange(p, 0.55f, 0.95f)),
                    liftWave * 0.4f
                )
                draw3DCard(
                    b1,
                    bezierDailyPose(DAILY_LARGE_FLY_BOTTOM, DAILY_LARGE_2, DAILY_LARGE_1, p)
                        .copy(alpha = phaseRange(p, 0.08f, 0.5f)),
                    liftWave * 0.6f
                )
                draw3DCard(b0, bezierDailyPose(DAILY_LARGE_2, DAILY_LARGE_1, DAILY_LARGE_0, p), liftWave)
                draw3DCard(
                    bPrev,
                    bezierDailyPose(DAILY_LARGE_1, DAILY_LARGE_0, DAILY_LARGE_FLY_TOP, p)
                        .copy(alpha = 1f - phaseRange(p, 0.55f, 0.95f)),
                    liftWave * 0.7f
                )
                draw3DCard(
                    bPrev2,
                    lerpDailyPose(DAILY_LARGE_0, DAILY_LARGE_FLY_TOP, firstHalf)
                        .copy(alpha = 1f - phaseRange(p, 0.05f, 0.45f)),
                    liftWave * 0.6f
                )
            } else if (isShuffling) {
                val p = shuffleProgress.coerceIn(0f, 1f)
                val edgeFade = phaseRange(p, 0.20f, 0.78f)
                val liftWave = sin(p * PI.toFloat()) * 12f
                if (shuffleDir == QQDailySwitchDir.NEXT) {
                    draw3DCard(b2, lerpDailyPose(DAILY_LARGE_FLY_BOTTOM, DAILY_LARGE_2, p).copy(alpha = edgeFade), liftWave * 0.5f)
                    draw3DCard(b1, lerpDailyPose(DAILY_LARGE_2, DAILY_LARGE_1, p).copy(alpha = 1f), liftWave * 0.75f)
                    draw3DCard(b0, lerpDailyPose(DAILY_LARGE_1, DAILY_LARGE_0, p).copy(alpha = 1f), liftWave)
                    draw3DCard(bPrev, lerpDailyPose(DAILY_LARGE_0, DAILY_LARGE_FLY_TOP, p).copy(alpha = 1f - edgeFade), liftWave * 0.6f)
                } else {
                    draw3DCard(bNext3, lerpDailyPose(DAILY_LARGE_2, DAILY_LARGE_FLY_BOTTOM, p).copy(alpha = 1f - edgeFade), liftWave * 0.5f)
                    draw3DCard(b2, lerpDailyPose(DAILY_LARGE_1, DAILY_LARGE_2, p).copy(alpha = 1f), liftWave * 0.75f)
                    draw3DCard(b1, lerpDailyPose(DAILY_LARGE_0, DAILY_LARGE_1, p).copy(alpha = 1f), liftWave)
                    draw3DCard(b0, lerpDailyPose(DAILY_LARGE_FLY_TOP, DAILY_LARGE_0, p).copy(alpha = edgeFade), liftWave * 0.8f)
                }
            } else if (isFading) {
                val p = shuffleProgress.coerceIn(0f, 1f)
                val morphT = QQFanEasing.transform(expansion.coerceIn(0f, 1f))
                val expandLift = sin(morphT * PI.toFloat()) * 10f
                val ob0 = outgoingStackBitmaps.getOrNull(0)
                val ob1 = outgoingStackBitmaps.getOrNull(1) ?: ob0
                val ob2 = outgoingStackBitmaps.getOrNull(2) ?: ob1
                if (ob0 != null || ob1 != null || ob2 != null) {
                    val outAlpha = (1f - p).coerceIn(0f, 1f)
                    draw3DCard(ob2, morphDailyPose(2, morphT).let { it.copy(alpha = it.alpha * outAlpha) }, expandLift * 0.5f)
                    draw3DCard(ob1, morphDailyPose(1, morphT).let { it.copy(alpha = it.alpha * outAlpha) }, expandLift * 0.75f)
                    draw3DCard(ob0, morphDailyPose(0, morphT).let { it.copy(alpha = it.alpha * outAlpha) }, expandLift)
                }
                val inAlpha = p.coerceIn(0f, 1f)
                draw3DCard(b2, morphDailyPose(2, morphT).let { it.copy(alpha = it.alpha * inAlpha) }, expandLift * 0.5f)
                draw3DCard(b1, morphDailyPose(1, morphT).let { it.copy(alpha = it.alpha * inAlpha) }, expandLift * 0.75f)
                draw3DCard(b0, morphDailyPose(0, morphT).let { it.copy(alpha = it.alpha * inAlpha) }, expandLift)
            } else {
                // 收起态 → 展开态：3 卡沿二次贝塞尔经由中控点 b 丝滑旋入，全程保持 slot 0 主卡在最前零层叠跳变
                val morphT = QQFanEasing.transform(expansion.coerceIn(0f, 1f))
                val expandLift = sin(morphT * PI.toFloat()) * 10f
                draw3DCard(b2, morphDailyPose(2, morphT), expandLift * 0.5f)
                draw3DCard(b1, morphDailyPose(1, morphT), expandLift * 0.75f)
                draw3DCard(b0, morphDailyPose(0, morphT), expandLift)
            }
        }

        // 收起态顶底护航暗幕，保证收起态白字标题/底栏歌名高对比清晰
        val scrimAlpha = ((1f - phaseRange(expansion, 0f, 0.44444445f)) * 255f).roundToInt().coerceIn(0, 255)
        if (scrimAlpha > 0) {
            scrimPaint.shader = LinearGradient(0f, 0f, 0f, h * (112f / 430f), 0x45000000, 0x00000000, Shader.TileMode.CLAMP)
            scrimPaint.alpha = scrimAlpha
            nc.drawRect(0f, 0f, w, h * (112f / 430f), scrimPaint)

            scrimPaint.shader = LinearGradient(0f, h * (320f / 430f), 0f, h, 0x00000000, 0x52000000, Shader.TileMode.CLAMP)
            scrimPaint.alpha = scrimAlpha
            nc.drawRect(0f, h * (320f / 430f), w, h, scrimPaint)
            scrimPaint.shader = null
        }

        // 展开态左侧柔和暗幕，确保引号/简介清晰可读
        val expScrim = (expansion * 255f).roundToInt().coerceIn(0, 255)
        if (expScrim > 0) {
            scrimPaint.shader = LinearGradient(0f, 0f, w * 0.52f, 0f, 0x26000000, 0x00000000, Shader.TileMode.CLAMP)
            scrimPaint.alpha = expScrim
            nc.drawRect(0f, 0f, w * 0.52f, h, scrimPaint)
            scrimPaint.shader = null
        }
    }
}

/**
 * 卡片 3：TOP Fav（百万收藏，不展开）
 * - 默认呈现 1:1 粉色霓虹灯管「1000000 / Million Favorites」带真实周期性霓虹闪光与柔光呼吸；
 * - 若服务端 Shelf 301 下发了官方 `animated_image` MP4 视频，自动通过 Media3 ExoPlayer + TextureView 静音循环叠层播放。
 */
@Composable
private fun QQTopFavCard(
    song: RemoteSong?,
    videoUrl: String?,
    isPlayingThis: Boolean,
    isCardVisible: Boolean = true,
    width: Dp,
    height: Dp,
    playBtnSize: Dp,
    onTogglePlay: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerActive = LocalHomeHeaderActive.current
    val cardActive = headerActive && isCardVisible
    var videoReady by remember(videoUrl) { mutableStateOf(false) }
    val noPadTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(QQCardCorner))
            .background(Color(0xFF140411))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCardClick
            )
    ) {
        // 1. 高还原粉色霓虹灯牌（1000000 + Million Favorites + 周期闪光特效），始终作为底层/无视频时的主体；
        // 视频已盖满时或卡片滑出视口后自动暂停心跳，避免白耗帧。
        QQTopFavNeonBackdrop(
            active = cardActive && !videoReady,
            modifier = Modifier.fillMaxSize()
        )

        // 2. 若 QQ 音乐服务端下发了官方 animated_image MP4 视频，则首帧就绪后丝滑淡入覆盖播放
        if (!videoUrl.isNullOrBlank()) {
            QQVideoCoverOverlay(
                videoUrl = videoUrl,
                active = cardActive,
                onVideoVisibleChanged = { videoReady = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 顶部标题 + 副标题
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 11.dp, end = 12.dp)
        ) {
            Text(
                text = "TOP Fav",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = (-0.2).sp,
                style = noPadTextStyle,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "百万收藏",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = aospCjkFontFamily(),
                style = noPadTextStyle,
                maxLines = 1
            )
        }

        // 底部左侧滚动歌名（酷狗毛玻璃卡同款透明模糊淡化带，左淡化带不遮首字）
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 13.dp, bottom = 10.dp, end = playBtnSize + 18.dp)
                .height(playBtnSize),
            contentAlignment = Alignment.CenterStart
        ) {
            val label = if (song != null) "${song.title} - ${song.artist}" else "百万收藏精选"
            RadioSongTitle(
                text = label,
                style = noPadTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = aospCjkFontFamily()
                ),
                color = Color.White.copy(alpha = 0.94f),
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                scrolling = isPlayingThis,
                finishCycleOnPause = true
            )
        }

        // 右下角透明挖孔 FlClash 形变播放/暂停按钮
        QQHeroPlayButton(
            isPlaying = isPlayingThis,
            size = playBtnSize,
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

private class NeonLayerCache {
    var w = 0
    var h = 0
    var baseBmp: Bitmap? = null
    var haloBmp: Bitmap? = null
    var mainGlowBmp: Bitmap? = null
    var digit5Bmp: Bitmap? = null
    var digit6Bmp: Bitmap? = null

    fun recycle() {
        baseBmp?.let { if (!it.isRecycled) it.recycle() }
        haloBmp?.let { if (!it.isRecycled) it.recycle() }
        mainGlowBmp?.let { if (!it.isRecycled) it.recycle() }
        digit5Bmp?.let { if (!it.isRecycled) it.recycle() }
        digit6Bmp?.let { if (!it.isRecycled) it.recycle() }
        baseBmp = null
        haloBmp = null
        mainGlowBmp = null
        digit5Bmp = null
        digit6Bmp = null
        w = 0
        h = 0
    }
}

/**
 * 百万收藏粉色霓虹灯管动画层（1000000 + 手写草书 Million Favorites + 周期闪光与霓虹闪烁脉冲）
 * 将静态 BlurMaskFilter 霓虹路径与文字预烘进尺寸绑定离屏缓存，每帧只做轻量 Bitmap alpha 混合，消除首屏逐帧模糊重绘掉帧。
 */
@Composable
private fun QQTopFavNeonBackdrop(
    active: Boolean,
    modifier: Modifier = Modifier
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    elapsedSec += ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                }
                lastNanos = now
            }
        }
    }

    val cache = remember { NeonLayerCache() }
    DisposableEffect(cache) {
        onDispose { cache.recycle() }
    }
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val bgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val wirePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val glowOuterPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val glowMidPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val corePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val cursiveTypeface = remember { Typeface.create("cursive", Typeface.BOLD) }
    val scriptOuterPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cursiveTypeface
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL_AND_STROKE
        }
    }
    val scriptMidPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cursiveTypeface
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL_AND_STROKE
        }
    }
    val scriptCorePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cursiveTypeface
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL
        }
    }
    val sparklePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val digitPath = remember { AndroidPath() }
    val wirePath = remember { AndroidPath() }
    val rectF = remember { RectF() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val iw = w.roundToInt().coerceAtLeast(1)
        val ih = h.roundToInt().coerceAtLeast(1)
        val scale = min(w / 326f, h / 430f)
        val nc = drawContext.canvas.nativeCanvas

        val rowTop = h * 0.365f
        val digitH = h * 0.205f
        val rowBottom = rowTop + digitH
        val marginX = w * 0.055f
        val usableW = w - marginX * 2f
        val oneW = usableW * 0.095f
        val gapX = usableW * 0.017f
        val zeroW = (usableW - oneW - gapX * 6f) / 6f

        if (cache.w != iw || cache.h != ih || cache.baseBmp?.isRecycled != false) {
            cache.recycle()
            cache.w = iw
            cache.h = ih

            val base = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            val baseC = android.graphics.Canvas(base)
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0xFF21071B.toInt(), 0xFF140411.toInt(), 0xFF0A0209.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            baseC.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null
            wirePaint.color = 0x558A2864
            wirePaint.strokeWidth = 2.2f * scale
            wirePath.reset()
            wirePath.moveTo(marginX + oneW * 0.5f, rowBottom + 3f * scale)
            for (i in 0 until 6) {
                val zx = marginX + oneW + gapX + i * (zeroW + gapX) + zeroW * 0.5f
                wirePath.quadTo(zx - zeroW * 0.4f, rowBottom + 12f * scale, zx, rowBottom + 2f * scale)
            }
            baseC.drawPath(wirePath, wirePaint)
            cache.baseBmp = base

            val halo = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            val haloC = android.graphics.Canvas(halo)
            bgPaint.shader = RadialGradient(
                w * 0.50f, h * 0.55f, w * 0.72f,
                intArrayOf(
                    AndroidColor.argb(255, 255, 52, 168),
                    AndroidColor.argb(107, 184, 24, 118),
                    0x00000000
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            haloC.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null
            cache.haloBmp = halo

            fun buildDigit1(left: Float, right: Float) {
                val cx = (left + right) * 0.54f
                val bodyW = (right - left) * 0.34f
                digitPath.reset()
                digitPath.moveTo(left + (right - left) * 0.14f, rowTop + digitH * 0.22f)
                digitPath.lineTo(cx - bodyW * 0.4f, rowTop + digitH * 0.04f)
                digitPath.lineTo(cx + bodyW * 0.55f, rowTop + digitH * 0.04f)
                digitPath.lineTo(cx + bodyW * 0.55f, rowBottom)
                digitPath.lineTo(cx - bodyW * 0.45f, rowBottom)
                digitPath.lineTo(cx - bodyW * 0.45f, rowTop + digitH * 0.26f)
                digitPath.lineTo(left + (right - left) * 0.14f, rowTop + digitH * 0.32f)
                digitPath.close()
            }

            fun buildDigit0(left: Float, right: Float) {
                digitPath.reset()
                val outerR = (right - left) * 0.46f
                rectF.set(left, rowTop, right, rowBottom)
                digitPath.addRoundRect(rectF, outerR, outerR, AndroidPath.Direction.CW)
                val insetX = (right - left) * 0.26f
                val insetY = digitH * 0.14f
                val innerR = ((right - left) - insetX * 2f) * 0.46f
                rectF.set(left + insetX, rowTop + insetY, right - insetX, rowBottom - insetY)
                digitPath.addRoundRect(rectF, innerR, innerR, AndroidPath.Direction.CW)
            }

            glowOuterPaint.maskFilter = BlurMaskFilter(11f * scale, BlurMaskFilter.Blur.NORMAL)
            glowOuterPaint.strokeWidth = 6.2f * scale
            glowOuterPaint.color = AndroidColor.argb(184, 255, 42, 162)
            glowMidPaint.maskFilter = BlurMaskFilter(4.2f * scale, BlurMaskFilter.Blur.NORMAL)
            glowMidPaint.strokeWidth = 3.2f * scale
            glowMidPaint.color = AndroidColor.argb(235, 255, 114, 206)
            corePaint.maskFilter = BlurMaskFilter(1.2f * scale, BlurMaskFilter.Blur.NORMAL)
            corePaint.strokeWidth = 1.45f * scale
            corePaint.color = AndroidColor.argb(242, 255, 224, 245)

            val mainGlow = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            val mainC = android.graphics.Canvas(mainGlow)
            for (idx in 0..4) {
                if (idx == 0) {
                    buildDigit1(marginX, marginX + oneW)
                } else {
                    val lx = marginX + oneW + gapX + (idx - 1) * (zeroW + gapX)
                    buildDigit0(lx, lx + zeroW)
                }
                mainC.drawPath(digitPath, glowOuterPaint)
                mainC.drawPath(digitPath, glowMidPaint)
                mainC.drawPath(digitPath, corePaint)
            }

            mainC.save()
            mainC.rotate(-5.5f, w * 0.5f, h * 0.64f)
            val millionSize = 54f * scale
            val favSize = 51f * scale
            fun drawNeonWord(word: String, cx: Float, baselineY: Float, textSizePx: Float) {
                scriptOuterPaint.textSize = textSizePx
                scriptOuterPaint.strokeWidth = 7.5f * scale
                scriptOuterPaint.maskFilter = BlurMaskFilter(12f * scale, BlurMaskFilter.Blur.NORMAL)
                scriptOuterPaint.color = AndroidColor.argb(194, 255, 34, 158)
                mainC.drawText(word, cx, baselineY, scriptOuterPaint)

                scriptMidPaint.textSize = textSizePx
                scriptMidPaint.strokeWidth = 3.2f * scale
                scriptMidPaint.maskFilter = BlurMaskFilter(3.5f * scale, BlurMaskFilter.Blur.NORMAL)
                scriptMidPaint.color = AndroidColor.argb(242, 255, 128, 214)
                mainC.drawText(word, cx, baselineY, scriptMidPaint)

                scriptCorePaint.textSize = textSizePx
                scriptCorePaint.color = AndroidColor.argb(245, 255, 236, 250)
                mainC.drawText(word, cx, baselineY, scriptCorePaint)
            }
            drawNeonWord("Million", w * 0.50f, h * 0.625f, millionSize)
            drawNeonWord("Favorites", w * 0.50f, h * 0.728f, favSize)
            mainC.restore()
            cache.mainGlowBmp = mainGlow

            val d5 = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            val d5C = android.graphics.Canvas(d5)
            val lx5 = marginX + oneW + gapX + 4 * (zeroW + gapX)
            buildDigit0(lx5, lx5 + zeroW)
            d5C.drawPath(digitPath, glowOuterPaint)
            d5C.drawPath(digitPath, glowMidPaint)
            d5C.drawPath(digitPath, corePaint)
            cache.digit5Bmp = d5

            val d6 = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            val d6C = android.graphics.Canvas(d6)
            val lx6 = marginX + oneW + gapX + 5 * (zeroW + gapX)
            buildDigit0(lx6, lx6 + zeroW)
            d6C.drawPath(digitPath, glowOuterPaint)
            d6C.drawPath(digitPath, glowMidPaint)
            d6C.drawPath(digitPath, corePaint)
            cache.digit6Bmp = d6
        }

        // 4.4s 周期：柔光呼吸 + 第 3.2s..4.05s 真实霓虹双闪与高光闪耀脉冲
        val cycle = elapsedSec % 4.4f
        val breathe = 0.86f + 0.14f * sin(elapsedSec * 2.1f)
        val flashBurst = when {
            cycle in 3.20f..3.30f -> 0.42f
            cycle in 3.30f..3.42f -> 1.38f
            cycle in 3.42f..3.50f -> 0.62f
            cycle in 3.50f..3.74f -> 1.48f - ((cycle - 3.50f) / 0.24f) * 0.22f
            cycle in 3.74f..4.10f -> lerpFloat(1.26f, breathe, (cycle - 3.74f) / 0.36f)
            else -> breathe
        }
        val extraFlare = ((flashBurst - 1.0f).coerceAtLeast(0f) / 0.48f).coerceIn(0f, 1f)

        cache.baseBmp?.takeIf { !it.isRecycled }?.let {
            bmpPaint.alpha = 255
            nc.drawBitmap(it, 0f, 0f, bmpPaint)
        }
        cache.haloBmp?.takeIf { !it.isRecycled }?.let {
            bmpPaint.alpha = ((0.30f + 0.28f * extraFlare) * 255f).roundToInt().coerceIn(0, 255)
            nc.drawBitmap(it, 0f, 0f, bmpPaint)
        }

        fun drawNeonIntensity(bmp: Bitmap?, intensity: Float) {
            if (bmp == null || bmp.isRecycled) return
            val clamped = intensity.coerceIn(0.32f, 1.45f)
            bmpPaint.alpha = (clamped.coerceAtMost(1f) * 255f).roundToInt().coerceIn(0, 255)
            nc.drawBitmap(bmp, 0f, 0f, bmpPaint)
            if (clamped > 1f) {
                bmpPaint.alpha = ((clamped - 1f) * 0.55f * 255f).roundToInt().coerceIn(0, 255)
                nc.drawBitmap(bmp, 0f, 0f, bmpPaint)
            }
        }

        drawNeonIntensity(cache.mainGlowBmp, flashBurst)
        drawNeonIntensity(cache.digit5Bmp, flashBurst * lerpFloat(0.72f, 1.0f, extraFlare))
        drawNeonIntensity(cache.digit6Bmp, flashBurst * lerpFloat(0.56f, 0.96f, extraFlare))
        bmpPaint.alpha = 255

        if (extraFlare > 0.08f) {
            fun drawGlint(gx: Float, gy: Float, radius: Float, strength: Float) {
                val a = (extraFlare * strength * 255f).roundToInt().coerceIn(0, 255)
                if (a <= 2) return
                sparklePaint.shader = RadialGradient(
                    gx, gy, radius,
                    intArrayOf(
                        AndroidColor.argb(a, 255, 245, 252),
                        AndroidColor.argb((a * 0.55f).roundToInt(), 255, 108, 206),
                        0x00FF42A8
                    ),
                    floatArrayOf(0f, 0.35f, 1f),
                    Shader.TileMode.CLAMP
                )
                nc.drawCircle(gx, gy, radius, sparklePaint)
                sparklePaint.shader = null
            }
            drawGlint(marginX + oneW + gapX + zeroW * 0.7f, rowTop + digitH * 0.18f, 26f * scale, 0.95f)
            drawGlint(w * 0.67f, h * 0.56f, 22f * scale, 0.85f)
            drawGlint(w * 0.28f, h * 0.67f, 18f * scale, 0.70f)
        }
    }
}

/**
 * 轻量静音循环视频封面层（对应 QQ Music V21 `RecommendForYouV21VideoCoverView`）：
 * 使用 Media3 ExoPlayer + TextureView，首帧渲染前完全透明（露出底层霓虹画布），首帧到达后平滑淡入，离开首页自动暂停省电。
 */
@Composable
private fun QQVideoCoverOverlay(
    videoUrl: String,
    active: Boolean,
    onVideoVisibleChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var firstFrameRendered by remember(videoUrl) { mutableStateOf(false) }
    var failed by remember(videoUrl) { mutableStateOf(false) }
    var videoW by remember(videoUrl) { mutableIntStateOf(0) }
    var videoH by remember(videoUrl) { mutableIntStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(firstFrameRendered, failed) {
        onVideoVisibleChanged(firstFrameRendered && !failed)
        Unit
    }
    DisposableEffect(videoUrl) {
        onDispose { onVideoVisibleChanged(false) }
    }

    if (failed) return

    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
        }
    }

    LaunchedEffect(exoPlayer, active) {
        exoPlayer.playWhenReady = active
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoW = videoSize.width
                videoH = videoSize.height
                textureViewRef?.let { tv ->
                    applyCenterCropTransform(tv, videoW, videoH)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 1f else 0f,
        animationSpec = tween(260),
        label = "topFavVideoFade"
    )

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                textureViewRef = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var boundSurface: Surface? = null
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        boundSurface?.release()
                        val surface = Surface(st)
                        boundSurface = surface
                        exoPlayer.setVideoSurface(surface)
                        applyCenterCropTransform(this@apply, videoW, videoH)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        applyCenterCropTransform(this@apply, videoW, videoH)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        exoPlayer.setVideoSurface(null)
                        boundSurface?.release()
                        boundSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha }
    )
}

private fun applyCenterCropTransform(tv: TextureView, videoW: Int, videoH: Int) {
    val viewW = tv.width.toFloat()
    val viewH = tv.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return
    val scaleX = videoW / viewW
    val scaleY = videoH / viewH
    val maxScale = max(scaleX, scaleY)
    val sx = if (scaleX < scaleY) maxScale / scaleX else 1f
    val sy = if (scaleY < scaleX) maxScale / scaleY else 1f
    val matrix = Matrix()
    matrix.setScale(sx, sy, viewW * 0.5f, viewH * 0.5f)
    tv.setTransform(matrix)
}

/**
 * 卡片 4：Star MiX（歌手漫游，不展开，展示当前曲目的音乐封面）
 */
@Composable
private fun QQStarMixCard(
    song: RemoteSong?,
    coverUrl: String?,
    isPlayingThis: Boolean,
    width: Dp,
    height: Dp,
    playBtnSize: Dp,
    onTogglePlay: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val noPadTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(QQCardCorner))
            .background(Color(0xFF121318))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCardClick
            )
    ) {
        // 跟随当前歌曲的音乐封面铺满卡片，切歌时平滑交叉淡入淡出，顶底柔和暗幕保障白字清晰高对比
        Crossfade(
            targetState = coverUrl,
            animationSpec = tween(420, easing = FastOutSlowInEasing),
            label = "starMixCoverFade"
        ) { targetCoverUrl ->
            if (!targetCoverUrl.isNullOrBlank()) {
                RemoteCover(
                    path = targetCoverUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.56f),
                        0.32f to Color.Black.copy(alpha = 0.14f),
                        0.66f to Color.Black.copy(alpha = 0.10f),
                        1.00f to Color.Black.copy(alpha = 0.68f)
                    )
                )
        )

        // 顶部主标题「Star MiX」+ 副标题「歌手漫游」
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 11.dp, end = 12.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    append("Star Mi")
                    withStyle(SpanStyle(fontWeight = FontWeight.Black, letterSpacing = 0.sp)) {
                        append("X")
                    }
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = (-0.2).sp,
                style = noPadTextStyle,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "歌手漫游",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = aospCjkFontFamily(),
                style = noPadTextStyle,
                maxLines = 1
            )
        }

        // 底部左侧滚动歌名（酷狗同款双端模糊淡化带）
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 13.dp, bottom = 10.dp, end = playBtnSize + 18.dp)
                .height(playBtnSize),
            contentAlignment = Alignment.CenterStart
        ) {
            val label = if (song != null) "${song.title} - ${song.artist}" else "歌手精选漫游"
            RadioSongTitle(
                text = label,
                style = noPadTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = aospCjkFontFamily()
                ),
                color = Color.White.copy(alpha = 0.94f),
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                scrolling = isPlayingThis,
                finishCycleOnPause = true
            )
        }

        // 右下角透明挖孔 FlClash 形变播放/暂停按钮
        QQHeroPlayButton(
            isPlaying = isPlayingThis,
            size = playBtnSize,
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

/**
 * 卡片 5：New Songs（新歌推荐，不展开，1:1 复刻 QQ 音乐 V21 `RecommendForYouV21DiscView` + `q0` 3D 翻转圆盘）
 */
@Composable
private fun QQNewSongsDiscCard(
    state: QQForYouState,
    isPlayingThis: Boolean,
    isCardVisible: Boolean = true,
    width: Dp,
    height: Dp,
    playBtnSize: Dp,
    onTogglePlay: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentNewSong
    val coverUrl = state.resolvedNewSongsDiscUrl
    LaunchedEffect(coverUrl) {
        if (!coverUrl.isNullOrBlank()) state.preloadDiscAsset(coverUrl)
        Unit
    }

    val discAsset = coverUrl?.let { state.discAssets[it] ?: QQVisualAssetCache.getDiscAsset(it) }
    val headerActive = LocalHomeHeaderActive.current && isCardVisible
    val noPadTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(QQCardCorner))
            .background(Color(0xFF9E5F6E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCardClick
            )
    ) {
        // 1:1 3D 悬浮 + 6.2 秒周期 360° 翻转 CD 唱片
        QQNewSongsDiscCanvas(
            discAsset = discAsset,
            discBack = state.discBackBitmap,
            discCenter = state.discCenterBitmap,
            active = headerActive,
            modifier = Modifier.fillMaxSize()
        )

        // 顶部主标题「New Songs」+ 副标题「新歌推荐」
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 11.dp, end = 12.dp)
        ) {
            Text(
                text = "New Songs",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = (-0.3).sp,
                style = noPadTextStyle,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "新歌推荐",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = aospCjkFontFamily(),
                style = noPadTextStyle,
                maxLines = 1
            )
        }

        // 底部左侧滚动歌名（酷狗同款双端模糊淡化带）
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 13.dp, bottom = 10.dp, end = playBtnSize + 18.dp)
                .height(playBtnSize),
            contentAlignment = Alignment.CenterStart
        ) {
            val label = if (song != null) "${song.title} - ${song.artist}" else "最新上架单曲"
            RadioSongTitle(
                text = label,
                style = noPadTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = aospCjkFontFamily()
                ),
                color = Color.White.copy(alpha = 0.94f),
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                scrolling = isPlayingThis,
                finishCycleOnPause = true
            )
        }

        // 右下角透明挖孔 FlClash 形变播放/暂停按钮
        QQHeroPlayButton(
            isPlaying = isPlayingThis,
            size = playBtnSize,
            onClick = onTogglePlay,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

/**
 * 1:1 复刻 QQ 音乐 V21 `RecommendForYouV21DiscView` + `q0` 3D 唱片运动学与绘制：
 * - 持续微幅 3D 悬浮呼吸（4.4s / 5.8s / 4.9s / 7.3s 复合正弦）
 * - 每 6.2 秒在第 5.0..6.2 秒执行一次三次缓入缓出 360° 翻转，翻面瞬间呈现虹彩 CD 背面（12930072.png）与 6 层金属边缘厚度
 * - 正面叠绘动态移动对角反光扫光与半透明 CD 中心孔环（12930574.png）
 */
@Composable
private fun QQNewSongsDiscCanvas(
    discAsset: QQDiscVisualAsset?,
    discBack: Bitmap?,
    discCenter: Bitmap?,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var elapsedMs by remember { mutableDoubleStateOf(0.0) }

    var activeAsset by remember { mutableStateOf(discAsset) }
    var outgoingAsset by remember { mutableStateOf<QQDiscVisualAsset?>(null) }
    val switchProgress = remember { Animatable(1f) }

    // 同步捕获首帧切歌，在 LaunchedEffect 启动前即把旧封面与旧背景保持在 0f 起点，杜绝 1 帧硬跳闪烁。
    val pendingSwitch = discAsset != null && discAsset !== activeAsset
    val effectiveCurrent = if (pendingSwitch) discAsset else activeAsset
    val effectiveOutgoing = if (pendingSwitch) activeAsset else outgoingAsset
    val effectiveProgress = if (pendingSwitch) 0f else switchProgress.value

    LaunchedEffect(discAsset) {
        if (discAsset != null && discAsset !== activeAsset) {
            switchProgress.snapTo(0f)
            outgoingAsset = activeAsset
            activeAsset = discAsset
            switchProgress.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
            outgoingAsset = null
        }
        Unit
    }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaMs = ((now - lastNanos) / 1_000_000.0).coerceAtMost(50.0)
                    elapsedMs += deltaMs
                }
                lastNanos = now
            }
        }
    }

    val rot = remember { FloatArray(9) }
    val projPts = remember { FloatArray(8) }
    val frontQuadSrc = remember { floatArrayOf(-0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f) }
    val shadowQuadSrc = remember { floatArrayOf(-0.7f, -0.7f, 0.7f, -0.7f, 0.7f, 0.7f, -0.7f, 0.7f) }
    val frontRect = remember { RectF(-0.5f, -0.5f, 0.5f, 0.5f) }
    val centerRect = remember { RectF(-0.155f, -0.155f, 0.155f, 0.155f) }
    val shadowRect = remember { RectF(-0.7f, -0.7f, 0.7f, 0.7f) }
    val discClipPath = remember {
        AndroidPath().apply { addCircle(0f, 0f, 0.5f, AndroidPath.Direction.CW) }
    }
    val polyMatrix = remember { Matrix() }
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val rimPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x1A000000
        }
    }
    val bgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val glarePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -1.14086f, -0.20116f, 1.14086f, 0.20116f,
                intArrayOf(0x00FFFFFF, 0x2AFFFFFF, 0x0EFFFFFF, 0x00FFFFFF),
                floatArrayOf(0.41f, 0.48f, 0.53f, 0.60f),
                Shader.TileMode.CLAMP
            )
        }
    }
    val fallbackBackPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = SweepGradient(
                0f, 0f,
                intArrayOf(
                    0xFFE7ECF2.toInt(), 0xFFD9C6F8.toInt(), 0xFFBAE8FF.toInt(),
                    0xFFF8E8C8.toInt(), 0xFFF3C6E4.toInt(), 0xFFE7ECF2.toInt()
                ),
                null
            )
        }
    }
    val fallbackRingPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val nc = drawContext.canvas.nativeCanvas

        // 1. 垂直渐变背景（切歌时旧→新背景颜色平滑交叉淡出淡入）
        val mix = effectiveProgress.coerceIn(0f, 1f)
        val isCrossfading = effectiveCurrent != null && mix < 1f
        val curTop = effectiveCurrent?.bgTopColor ?: 0xFFB06D7C.toInt()
        val curBot = effectiveCurrent?.bgBottomColor ?: 0xFF965161.toInt()
        val outTop = effectiveOutgoing?.bgTopColor ?: 0xFFB06D7C.toInt()
        val outBot = effectiveOutgoing?.bgBottomColor ?: 0xFF965161.toInt()
        val topCol = if (isCrossfading) ColorUtils.blendARGB(outTop, curTop, mix) else curTop
        val botCol = if (isCrossfading) ColorUtils.blendARGB(outBot, curBot, mix) else curBot
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, topCol, botCol, Shader.TileMode.CLAMP)
        nc.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val minScale = min(w / 326f, h / 430f)
        val discDiameter = 277f * minScale * 0.95f
        if (discDiameter <= 1f) return@Canvas
        val centerX = w * 0.5f - 3f * minScale
        val centerY = h * 0.5f + 15f * minScale - with(density) { 2.dp.toPx() }
        rimPaint.strokeWidth = with(density) { 1.dp.toPx() } / discDiameter

        // 2. q0.k(elapsedMs) 3D 姿态矩阵解算
        val sec = elapsedMs / 1000.0
        val twoPiT = sec * 2.0 * PI
        val floatY = sin(twoPiT / 4.4) * 0.022
        val wob1 = sin(twoPiT / 5.8 + 0.6) * 3.2
        val wob2 = sin(twoPiT / 4.9 + 1.7) * 4.2
        val wob3 = sin(twoPiT / 7.3 + 0.3) * 1.4
        val flipRaw = (((sec % 6.2) - 5.0) / 1.2).coerceIn(0.0, 1.0)
        val flipEase = if (flipRaw < 0.5) {
            4.0 * flipRaw * flipRaw * flipRaw
        } else {
            val k = -2.0 * flipRaw + 2.0
            1.0 - (k * k * k) / 2.0
        }
        val flipArc = sin(flipRaw * PI)

        val a1 = Math.toRadians(31.0 + wob1 + flipEase * 360.0)
        val a2 = Math.toRadians(wob2)
        val a3 = Math.toRadians(-45.0 + wob3)
        val c1 = cos(a1); val s1 = sin(a1)
        val c2 = cos(a2); val s2 = sin(a2)
        val c3 = cos(a3); val s3 = sin(a3)
        val c45 = cos(0.7853981633974483)
        val s45 = sin(0.7853981633974483)

        val s1s2 = s1 * s2
        val m8 = c1 * s45 + s1s2 * c45
        val m9 = c1 * c45 - s1s2 * s45
        val s2c1 = s2 * c1
        rot[0] = (c3 * c2 * c45 - s3 * m8).toFloat()
        rot[1] = ((-c3) * c2 * s45 - s3 * m9).toFloat()
        rot[2] = (c3 * s2 + s3 * s1 * c2).toFloat()
        rot[3] = (s3 * c2 * c45 + m8 * c3).toFloat()
        rot[4] = ((-s3) * c2 * s45 + m9 * c3).toFloat()
        rot[5] = (s3 * s2 - c3 * s1 * c2).toFloat()
        rot[6] = (s1 * s45 - s2c1 * c45).toFloat()
        rot[7] = (s1 * c45 + s2c1 * s45).toFloat()
        rot[8] = (c1 * c2).toFloat()

        val lift = 0.05 * flipArc
        val offsetY = (floatY - lift).toFloat()
        val discScale = (1.0 + flipArc * 0.035).toFloat()
        val depthDiff = lift - floatY
        val shadowOx = (0.35 * depthDiff + 0.2).toFloat()
        val shadowOy = (0.45 * depthDiff + 0.27).toFloat()
        val shadowScale = ((1.0 - 0.15 * depthDiff) * 0.76 * discScale).toFloat()
        val shadowAlpha = (0.72 - depthDiff * 1.4).coerceIn(0.1, 0.9).toFloat()
        val glareShift = (((wob2 * 2.2 + wob1 * 1.6 + sin(a1) * 22.0) - 10.0) * 0.02).toFloat()
        val isFront = rot[8] >= 0f

        fun projectPlane(zPlane: Float, sc: Float, ox: Float, oy: Float, flipBack: Boolean, halfSize: Float) {
            for (i in 0 until 4) {
                val ux = (if (i == 0 || i == 3) -halfSize else halfSize) * (if (flipBack) -1f else 1f)
                val uy = if (i < 2) -halfSize else halfSize
                val uz = if (flipBack) -zPlane else zPlane
                val px = (rot[0] * ux + rot[1] * uy + rot[2] * uz) * sc
                val py = (rot[3] * ux + rot[4] * uy + rot[5] * uz) * sc
                val pz = (rot[6] * ux + rot[7] * uy + rot[8] * uz) * sc
                val persp = 4.2f / (4.2f - pz)
                projPts[i * 2] = (px + ox) * persp
                projPts[i * 2 + 1] = (py + oy) * persp
            }
        }

        nc.save()
        nc.translate(centerX, centerY)
        nc.scale(discDiameter, discDiameter)

        // 3. 彩色柔边底影（切歌时同步交叉淡出淡入）
        val outShadow = effectiveOutgoing?.shadow?.takeIf { !it.isRecycled }
        val curShadow = effectiveCurrent?.shadow?.takeIf { !it.isRecycled }
        if (outShadow != null || curShadow != null) {
            projectPlane(0f, shadowScale, shadowOx, shadowOy, false, 0.7f)
            if (polyMatrix.setPolyToPoly(shadowQuadSrc, 0, projPts, 0, 4)) {
                nc.save()
                nc.concat(polyMatrix)
                if (isCrossfading && outShadow != null) {
                    bmpPaint.alpha = (shadowAlpha * (1f - mix) * 255f).roundToInt().coerceIn(0, 255)
                    nc.drawBitmap(outShadow, null, shadowRect, bmpPaint)
                }
                if (curShadow != null) {
                    val curFrac = if (isCrossfading) mix else 1f
                    bmpPaint.alpha = (shadowAlpha * curFrac * 255f).roundToInt().coerceIn(0, 255)
                    nc.drawBitmap(curShadow, null, shadowRect, bmpPaint)
                }
                bmpPaint.alpha = 255
                nc.restore()
            }
        }

        // 4. 6 层 3D CD 金属侧边厚度片
        bmpPaint.color = 0xB3ECCACA.toInt()
        bmpPaint.alpha = 0xB3
        for (slice in 0 until 6) {
            val zOff = (((if (isFront) slice else 5 - slice) * 0.008f) / 5f) - 0.004f
            projectPlane(zOff, discScale, 0f, offsetY, false, 0.5f)
            if (polyMatrix.setPolyToPoly(frontQuadSrc, 0, projPts, 0, 4)) {
                nc.save()
                nc.concat(polyMatrix)
                nc.drawCircle(0f, 0f, 0.5f, bmpPaint)
                nc.restore()
            }
        }
        bmpPaint.alpha = 255

        // 5. 唱片正面（专辑封面切歌淡出淡入 + 流动反光 + CD 中心孔环）或翻转虹彩背面
        projectPlane(0.004f, discScale, 0f, offsetY, !isFront, 0.5f)
        if (polyMatrix.setPolyToPoly(frontQuadSrc, 0, projPts, 0, 4)) {
            nc.concat(polyMatrix)
            bmpPaint.color = AndroidColor.WHITE
            bmpPaint.alpha = 255
            val curFront = effectiveCurrent?.frontDisc?.takeIf { !it.isRecycled }
            val outFront = effectiveOutgoing?.frontDisc?.takeIf { !it.isRecycled }
            if (curFront == null) {
                bmpPaint.color = 0xFFCFD6DE.toInt()
                nc.drawCircle(0f, 0f, 0.5f, bmpPaint)
            } else if (isFront) {
                if (isCrossfading) {
                    if (outFront != null) {
                        bmpPaint.alpha = 255
                        nc.drawBitmap(outFront, null, frontRect, bmpPaint)
                    } else {
                        bmpPaint.color = 0xFFCFD6DE.toInt()
                        nc.drawCircle(0f, 0f, 0.5f, bmpPaint)
                        bmpPaint.color = AndroidColor.WHITE
                    }
                    bmpPaint.alpha = (mix * 255f).roundToInt().coerceIn(0, 255)
                    nc.drawBitmap(curFront, null, frontRect, bmpPaint)
                    bmpPaint.alpha = 255
                } else {
                    nc.drawBitmap(curFront, null, frontRect, bmpPaint)
                }
                nc.save()
                nc.clipPath(discClipPath)
                nc.translate(glareShift, 0f)
                nc.drawRect(-1f, -1f, 1f, 1f, glarePaint)
                nc.restore()
                if (discCenter != null && !discCenter.isRecycled) {
                    nc.drawBitmap(discCenter, null, centerRect, bmpPaint)
                } else {
                    // 官方中心环下载前的轻量半透明 CD 中心孔回退
                    fallbackRingPaint.style = Paint.Style.STROKE
                    fallbackRingPaint.strokeWidth = 0.045f
                    fallbackRingPaint.color = 0x66FFFFFF
                    nc.drawCircle(0f, 0f, 0.12f, fallbackRingPaint)
                    fallbackRingPaint.style = Paint.Style.FILL
                    fallbackRingPaint.color = 0x55201018
                    nc.drawCircle(0f, 0f, 0.068f, fallbackRingPaint)
                }
            } else {
                nc.save()
                nc.clipPath(discClipPath)
                if (discBack != null && !discBack.isRecycled) {
                    nc.drawBitmap(discBack, null, frontRect, bmpPaint)
                } else {
                    // 官方虹彩光盘背面下载前的虹彩回退
                    nc.drawCircle(0f, 0f, 0.5f, fallbackBackPaint)
                    fallbackRingPaint.style = Paint.Style.FILL
                    fallbackRingPaint.color = 0x88FFFFFF.toInt()
                    nc.drawCircle(0f, 0f, 0.145f, fallbackRingPaint)
                    fallbackRingPaint.color = 0x66221820
                    nc.drawCircle(0f, 0f, 0.07f, fallbackRingPaint)
                }
                nc.restore()
            }
            nc.drawCircle(0f, 0f, (rimPaint.strokeWidth * 0.5f) + 0.5f, rimPaint)
        }
        nc.restore()
    }
}

/**
 * 全部 5 张 QQ 卡片共用的右下角透明挖孔播放/暂停按钮：
 * 直接复用竖屏/横屏播放器同款 [FlClashCutoutCirclePlayPause] 450ms EaseOutBack 形变 + [FlClashElasticPress] 按压缩放。
 */
@Composable
private fun QQHeroPlayButton(
    isPlaying: Boolean,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlClashElasticPress(
        modifier = modifier.size(size),
        onClick = onClick
    ) {
        FlClashCutoutCirclePlayPause(
            isPlaying = isPlaying,
            circleColor = Color.White.copy(alpha = 0.94f),
            glyphScale = 0.48f,
            modifier = Modifier.fillMaxSize(),
            contentDescription = if (isPlaying) "暂停" else "播放"
        )
    }
}

private fun TextStyle.withSceneDrawerMinimumWeight(): TextStyle = copy(
    fontWeight = (fontWeight ?: FontWeight.Medium).coerceAtLeast(FontWeight.Medium),
    fontFamily = if (fontFamily == SourceHanSansFamily) SourceHanSansFamilyWithMedium else fontFamily
)

/**
 * 全量 27 种听歌场景模式选择抽屉（直接复用音乐灵动岛设置同款 [com.pocket.tune.ui.profile.MusicIslandSettingsDrawer] 与 ≥500 字重排版规范）
 */
@Composable
internal fun QQSceneModeDrawerOverlay(
    allModes: List<QQSceneMode>,
    selectedMode: QQSceneMode,
    statusBar: Dp,
    navigationBar: Dp,
    onDismiss: () -> Unit,
    onSelectMode: (QQSceneMode) -> Unit
) {
    val core = remember(allModes) { allModes.filter { it.category == com.pocket.tune.auth.QQSceneCategory.CORE } }
    val styles = remember(allModes) { allModes.filter { it.category == com.pocket.tune.auth.QQSceneCategory.STYLE } }
    val life = remember(allModes) { allModes.filter { it.category == com.pocket.tune.auth.QQSceneCategory.LIFE } }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var closeRequest by remember { mutableIntStateOf(0) }
    val handleSelect: (QQSceneMode) -> Unit = { mode ->
        onSelectMode(mode)
        closeRequest++
    }
    val typography = MaterialTheme.typography
    val drawerTypography = remember(typography) {
        typography.copy(
            displayLarge = typography.displayLarge.withSceneDrawerMinimumWeight(),
            displayMedium = typography.displayMedium.withSceneDrawerMinimumWeight(),
            displaySmall = typography.displaySmall.withSceneDrawerMinimumWeight(),
            headlineLarge = typography.headlineLarge.withSceneDrawerMinimumWeight(),
            headlineMedium = typography.headlineMedium.withSceneDrawerMinimumWeight(),
            headlineSmall = typography.headlineSmall.withSceneDrawerMinimumWeight(),
            titleLarge = typography.titleLarge.withSceneDrawerMinimumWeight(),
            titleMedium = typography.titleMedium.withSceneDrawerMinimumWeight(),
            titleSmall = typography.titleSmall.withSceneDrawerMinimumWeight(),
            bodyLarge = typography.bodyLarge.withSceneDrawerMinimumWeight(),
            bodyMedium = typography.bodyMedium.withSceneDrawerMinimumWeight(),
            bodySmall = typography.bodySmall.withSceneDrawerMinimumWeight(),
            labelLarge = typography.labelLarge.withSceneDrawerMinimumWeight(),
            labelMedium = typography.labelMedium.withSceneDrawerMinimumWeight(),
            labelSmall = typography.labelSmall.withSceneDrawerMinimumWeight()
        )
    }

    MaterialTheme(typography = drawerTypography) {
        com.pocket.tune.ui.profile.MusicIslandSettingsDrawer(
            title = "听歌场景模式",
            statusBar = statusBar,
            navigationBar = navigationBar,
            listState = listState,
            onDismiss = onDismiss,
            zIndex = 110f,
            requestClose = closeRequest
        ) {
            item(key = "currentModeHint") {
                Text(
                    text = "当前：${if (selectedMode.id == QQSceneCatalog.DEFAULT.id) "默认模式" else "${selectedMode.name}模式"}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            item(key = "coreModes") {
                SceneModeGrid3(modes = core, selectedId = selectedMode.id, onSelect = handleSelect)
            }
            item(key = "styleHeader") {
                Text(
                    text = "音乐风格",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                )
            }
            item(key = "styleModes") {
                SceneModeGrid3(modes = styles, selectedId = selectedMode.id, onSelect = handleSelect)
            }
            item(key = "lifeHeader") {
                Text(
                    text = "生活场景",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                )
            }
            item(key = "lifeModes") {
                SceneModeGrid3(modes = life, selectedId = selectedMode.id, onSelect = handleSelect)
            }
        }
    }
}

@Composable
private fun SceneModeGrid3(
    modes: List<QQSceneMode>,
    selectedId: String,
    onSelect: (QQSceneMode) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val tileBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val selectedBg = accent.copy(alpha = 0.14f)

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        modes.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowItems.forEach { mode ->
                    val isSelected = mode.id == selectedId
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (isSelected) selectedBg else tileBg)
                            .clickable { onSelect(mode) }
                            .padding(start = 10.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Icon(
                            imageVector = sceneModeIcon(mode.id),
                            contentDescription = null,
                            tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            RadioSongTitle(
                                text = mode.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                holdMs = 1600L,
                                marqueeGutter = 7.dp,
                                softVerticalEdges = false,
                                alwaysActive = true
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun sceneModeIcon(modeId: String): ImageVector = when (modeId) {
    "default" -> Icons.Rounded.MusicNote
    "explore" -> Icons.Rounded.AutoAwesome
    "familiar" -> Icons.Rounded.Favorite
    "hot" -> Icons.Rounded.LocalFireDepartment
    "cantonese" -> Icons.Rounded.LibraryMusic
    "niche" -> Icons.Rounded.Explore
    "dj" -> Icons.Rounded.Album
    "new_song" -> Icons.Rounded.NewReleases
    "kpop" -> Icons.Rounded.GraphicEq
    "rnb" -> Icons.Rounded.Headphones
    "era_classic" -> Icons.AutoMirrored.Rounded.QueueMusic
    "lofi" -> Icons.Rounded.Coffee
    "music_video" -> Icons.Rounded.VideoLibrary
    "ai_sing" -> Icons.Rounded.SmartToy
    "classic_reborn" -> Icons.Rounded.SwapHoriz
    "vacation" -> Icons.Rounded.Weekend
    "sleep" -> Icons.Rounded.Bedtime
    "workout" -> Icons.Rounded.FitnessCenter
    "focus" -> Icons.AutoMirrored.Rounded.MenuBook
    "walk" -> Icons.AutoMirrored.Rounded.DirectionsWalk
    "travel" -> Icons.Rounded.FlightTakeoff
    "home" -> Icons.Rounded.Home
    "wakeup" -> Icons.Rounded.WbSunny
    "late_night_emo" -> Icons.Rounded.NightlightRound
    "commute" -> Icons.Rounded.DirectionsCar
    "refresh" -> Icons.AutoMirrored.Rounded.DirectionsRun
    "relax" -> Icons.Rounded.Spa
    else -> Icons.Rounded.SelfImprovement
}
