package com.pocket.tune.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * FlClash 播放/暂停形变图标 + 按压缩放，逐行移植，勿按 Compose 习惯改写。
 *
 * 来源：
 *  · `lib/ui/icons/app_glyphs.dart` → `AppGlyphs.playPause(progress)` / `_turnedVertex`
 *  · `lib/ui/icons/glyph.dart` → `GlyphPolyline.path` 的圆角折线算法
 *  · `lib/ui/icons/glyph_painter.dart` → `GlyphPainter.paint` 的绘制顺序
 *  · `lib/views/dashboard/widgets/current_outbound.dart` → `_StartToggle` 的动画
 *  · `lib/ui/navigation_dock.dart` → `ElasticPress` / `_Spring` / `_RenderPressTransform`
 *
 * 四个不能改的细节：
 *
 * 1. **body 画两遍**：GlyphPainter 先对 body 调 `_paintFill`（fill=1 时纯填充），
 *    随后那个 `role != detail` 的收尾循环又用 `Paint(style=stroke, strokeWidth=1.8,
 *    cap=round, join=round)` 描一次边。所以暂停条的真实宽度是 2.2 + 1.8 = 4.0 网格单位，
 *    不是 2.2。少了这层描边，两根竖线会细掉将近一半——这正是之前的手感差。
 *
 * 2. **形变双向都用 easeOutBack**：`_StartToggle` 里的图标是
 *    `TweenAnimationBuilder(curve: Curves.easeOutBack)`，正着反着都是这条曲线。
 *    `easeInCubic` 只属于外层背景 Morph 的 `CurvedAnimation.reverseCurve`，跟图标无关。
 *
 * 3. **折角夹取 0~1，旋转角度不夹取**：easeOutBack 的过冲让图标多转约 9° 再回弹，
 *    这就是那个「弹一下」的来源。
 *
 * 4. **按压缩放**：ElasticPress 用 stiffness=311 / ratio=0.593 的弹簧把 lift 推到 1，
 *    放大系数 = min(1/8 * 2, 16 / 边长)；点一下（还没鼓到 0.975 就松手）也会先鼓到
 *    0.975 再回弹，和 iOS 抬起 tab bar 的镜头一样。
 */

/** Flutter `Curves.easeOutBack`，允许过冲（不做任何 clamp）。 */
private val EaseOutBack = CubicBezierEasing(0.175f, 0.885f, 0.32f, 1.275f)

/** `_morphDuration`。 */
private const val MorphDurationMs = 450

/** `Glyph.size`。 */
private const val Grid = 24f

/** 字形网格中心，旋转支点。 */
private const val Pivot = 12f

/** `_turnedVertex` 里写死的顶点圆角。 */
private const val CornerRadius = 1.2f

/** `Glyph.strokeWidth`：body 在填充之后还要按这个宽度再描一遍。 */
private const val GlyphStrokeWidth = 1.8f

/**
 * 字形内容在 24 网格里只占中间一小块（暂停条连描边 14.0 单位宽），
 * 原样铺进去会比原来的 ic_nowplaying_pause 小一圈，这里放大到网格能容下的上限。
 *
 * 上限由播放态三角决定：它离网格中心最远的顶点半径 7.39，加上描边外扩 0.9 得 8.29，
 * 画布半宽只有 12 单位，所以 12 / 8.29 = 1.447 —— 取 1.44，再大三角的圆角就会被切平。
 */
private const val ContentScale = 1.44f

/** `_liftSnap`：松手时还没鼓到这个值就先鼓满。 */
private const val LiftSnap = 0.975f

/** `_pressSpring`：SpringDescription.withDampingRatio(mass = 1, stiffness = 311, ratio = 0.593)。 */
private val PressSpring = spring<Float>(
    dampingRatio = 0.593f,
    stiffness = 311f,
    visibilityThreshold = 0.001f
)

/** 播放态：一个闭合三角。 */
private val PlayCorners = listOf(
    Offset(8.3f, 5.6f),
    Offset(18.8f, 12f),
    Offset(8.3f, 18.4f)
)

/**
 * 中间态：上半 / 下半各一组「三角半片 → 横条」的对应顶点。
 * 顺序与 `_playHalves` 完全一致（第 2、3 点是重复顶点，折角在这里退化成尖角）。
 */
private val PlayHalves: List<Pair<List<Offset>, List<Offset>>> = listOf(
    listOf(
        Offset(8.3f, 5.6f), Offset(18.8f, 12f), Offset(18.8f, 12f), Offset(8.3f, 12f)
    ) to listOf(
        Offset(5.9f, 6.9f), Offset(18.1f, 6.9f), Offset(18.1f, 9.1f), Offset(5.9f, 9.1f)
    ),
    listOf(
        Offset(8.3f, 12f), Offset(18.8f, 12f), Offset(18.8f, 12f), Offset(8.3f, 18.4f)
    ) to listOf(
        Offset(5.9f, 14.9f), Offset(18.1f, 14.9f), Offset(18.1f, 17.1f), Offset(5.9f, 17.1f)
    )
)

/**
 * FlClash 同款播放/暂停图标。[modifier] 决定画布大小，内部自带 450ms 形变动画，
 * 不带点击——点击与按压缩放交给 [FlClashElasticPress]。
 */
@Composable
internal fun FlClashPlayPauseGlyph(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    blendMode: BlendMode = BlendMode.SrcOver
) {
    val morph = remember { Animatable(if (isPlaying) 1f else 0f) }
    // 2026-11-07 用户（切歌控件动画修复）：视频页上下滑落位时，播放钮是**新组合**出来的
    // —— 首帧必须直接 snap 到当前状态。旧版每次新建组件都从 0（三角）开始跑一遍
    // 450ms 形变：若此刻 isPlaying 又很快翻回 true，用户看到的就是「异常偏小的三角形
    // 闪一下、瞬间跳成双竖线」。首帧 snap 之后，只有真正的播放/暂停切换才走形变动画。
    var morphInited by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (!morphInited) {
            morph.snapTo(if (isPlaying) 1f else 0f)
            morphInited = true
        } else {
            morph.animateTo(
                targetValue = if (isPlaying) 1f else 0f,
                // 双向同一条 easeOutBack —— 原版 TweenAnimationBuilder 只有一个 curve。
                animationSpec = tween(durationMillis = MorphDurationMs, easing = EaseOutBack)
            )
        }
    }
    val semanticsModifier = if (contentDescription == null) {
        modifier
    } else {
        modifier.semantics { this.contentDescription = contentDescription }
    }
    val geometry = remember { PlayPauseGeometry() }
    Canvas(semanticsModifier) {
        drawFlClashPlayPause(morph.value, color, geometry, blendMode)
    }
}

/**
 * 圆形实体底 + 内部透明挖孔的 FlClash 播放/暂停形变按钮。
 *
 * 与竖屏 / 横屏播放器完全共用一套 [drawFlClashPlayPause] 形变几何与 [EaseOutBack] 450ms 曲线、
 * [FlClashElasticPress] 按压缩放；使用单层 [CompositingStrategy.Offscreen] + [BlendMode.DstOut]
 * 直接在圆形底上挖出透明镂空，透出下方卡片背景。
 */
@Composable
internal fun FlClashCutoutCirclePlayPause(
    isPlaying: Boolean,
    circleColor: Color = Color.White.copy(alpha = 0.94f),
    glyphScale: Float = 0.48f,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val morph = remember { Animatable(if (isPlaying) 1f else 0f) }
    var morphInited by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (!morphInited) {
            morph.snapTo(if (isPlaying) 1f else 0f)
            morphInited = true
        } else {
            morph.animateTo(
                targetValue = if (isPlaying) 1f else 0f,
                animationSpec = tween(durationMillis = MorphDurationMs, easing = EaseOutBack)
            )
        }
    }
    val semanticsModifier = if (contentDescription == null) {
        modifier
    } else {
        modifier.semantics { this.contentDescription = contentDescription }
    }
    val geometry = remember { PlayPauseGeometry() }
    Canvas(
        semanticsModifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
    ) {
        drawCircle(color = circleColor)
        val glyphBox = size.minDimension * glyphScale
        val insetX = (size.width - glyphBox) / 2f
        val insetY = (size.height - glyphBox) / 2f
        val unit = glyphBox / Grid * ContentScale
        val left = insetX + (glyphBox - Grid * unit) / 2f
        val top = insetY + (glyphBox - Grid * unit) / 2f
        drawFlClashPlayPauseAt(
            progress = morph.value,
            color = Color.Black,
            geometry = geometry,
            left = left,
            top = top,
            unit = unit,
            blendMode = BlendMode.DstOut
        )
    }
}

private class PlayPauseGeometry {
    val path = Path()
    var progress = Float.NaN
}

private fun DrawScope.drawFlClashPlayPause(
    progress: Float,
    color: Color,
    geometry: PlayPauseGeometry,
    blendMode: BlendMode = BlendMode.SrcOver
) {
    val unit = size.minDimension / Grid * ContentScale
    val left = (size.width - Grid * unit) / 2f
    val top = (size.height - Grid * unit) / 2f
    drawFlClashPlayPauseAt(progress, color, geometry, left, top, unit, blendMode)
}

private fun DrawScope.drawFlClashPlayPauseAt(
    progress: Float,
    color: Color,
    geometry: PlayPauseGeometry,
    left: Float,
    top: Float,
    unit: Float,
    blendMode: BlendMode = BlendMode.SrcOver
) {
    // 折角夹取，旋转不夹取 —— 过冲手感全靠后者。
    val fold = progress.coerceIn(0f, 1f)
    val turn = (PI / 2f).toFloat() * progress

    val path = geometry.path
    // Flow/background redraws must not rebuild unchanged rounded-polygon geometry.
    // During the morph reuse the Path storage while preserving the original curves.
    if (geometry.progress != progress) {
    geometry.progress = progress
    path.reset()
    if (fold == 0f) {
        // 恰好回到播放态时用整块三角：两半各自圆角会在 y=12 接缝处留下缺口。
        appendRoundedPolygon(path, PlayCorners, turn)
    } else {
        PlayHalves.forEach { (half, bar) ->
            val blended = List(half.size) { index ->
                val from = half[index]
                val to = bar[index]
                Offset(from.x + (to.x - from.x) * fold, from.y + (to.y - from.y) * fold)
            }
            appendRoundedPolygon(path, blended, turn)
        }
    }

    }
    withTransform({
        translate(left, top)
        scale(unit, unit, Offset.Zero)
    }) {
        drawFlClashGlyph(path, color, GlyphStrokeWidth, blendMode)
    }
}

private fun DrawScope.drawFlClashGlyph(
    path: Path,
    color: Color,
    strokeWidth: Float,
    blendMode: BlendMode = BlendMode.SrcOver
) {
    drawPath(path, color, blendMode = blendMode)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = blendMode
    )
}

internal fun DrawScope.drawTrackSkipTriangle(
    baseX: Float,
    tipX: Float,
    centerY: Float,
    halfHeight: Float,
    playIconSize: Dp,
    color: Color
) {
    val unit = playIconSize.toPx() / Grid * ContentScale
    val stroke = GlyphStrokeWidth * unit
    // Fit an equilateral triangle and its outline inside each control's existing bounds.
    val inset = stroke / 2f
    val altitudeRatio = sqrt(3f)
    val availableDepth = abs(tipX - baseX) - stroke
    val halfSide = minOf(halfHeight - inset, availableDepth / altitudeRatio)
    if (halfSide <= 0f) return
    val direction = if (tipX > baseX) 1f else -1f
    val tip = tipX - direction * inset
    val base = tip - direction * halfSide * altitudeRatio
    val path = Path()
    appendRoundedPolygon(
        path,
        listOf(
            Offset(base, centerY - halfSide),
            Offset(tip, centerY),
            Offset(base, centerY + halfSide)
        ),
        radius = CornerRadius * unit
    )
    drawFlClashGlyph(path, color, stroke)
}

/**
 * Draws a skip previous/next glyph (bar + rounded triangle) scaled strictly to [glyphHeight]
 * so each player style matches the visual weight of its FlClash play/pause icon.
 */
internal fun DrawScope.drawMatchedSkipGlyph(
    previous: Boolean,
    glyphHeight: Dp,
    color: Color
) {
    val h = glyphHeight.toPx().coerceAtMost(size.height)
    if (h <= 0f) return
    val stroke = h * (GlyphStrokeWidth / 14.6f)
    val inset = stroke / 2f
    val corner = h * (CornerRadius / 14.6f)
    val triOuterW = h * (12.3f / 14.6f)
    val barW = h * 0.165f
    val barH = h * 0.96f
    val gap = h * 0.08f
    val totalW = barW + gap + triOuterW
    val scale = if (totalW > size.width && totalW > 0f) size.width / totalW else 1f

    val scaledH = h * scale
    val scaledStroke = stroke * scale
    val scaledInset = inset * scale
    val scaledCorner = corner * scale
    val scaledTriW = triOuterW * scale
    val scaledBarW = barW * scale
    val scaledBarH = barH * scale
    val scaledGap = gap * scale
    val scaledTotalW = totalW * scale

    val startX = (size.width - scaledTotalW) / 2f
    val centerY = size.height / 2f

    val barLeft = if (previous) startX else startX + scaledTriW + scaledGap
    drawRoundRect(
        color = color,
        topLeft = Offset(barLeft, centerY - scaledBarH / 2f),
        size = androidx.compose.ui.geometry.Size(scaledBarW, scaledBarH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(scaledBarW / 2f, scaledBarW / 2f)
    )

    val triLeft = if (previous) startX + scaledBarW + scaledGap else startX
    val triRight = triLeft + scaledTriW
    val tipX = if (previous) triLeft + scaledInset else triRight - scaledInset
    val baseX = if (previous) triRight - scaledInset else triLeft + scaledInset
    val halfTriH = (scaledH / 2f - scaledInset).coerceAtLeast(0.5f)
    val path = Path()
    appendRoundedPolygon(
        path = path,
        vertices = listOf(
            Offset(baseX, centerY - halfTriH),
            Offset(tipX, centerY),
            Offset(baseX, centerY + halfTriH)
        ),
        radius = scaledCorner
    )
    drawFlClashGlyph(path, color, scaledStroke)
}

/**
 * 照搬 FlClash `GlyphPolyline.path`：闭合折线 + 每个顶点按半径收进去做二次贝塞尔圆角。
 * 顶点半径取 `min(半径, 相邻边长/2)`；重合顶点（长度为 0）直接退化成尖角。
 */
private fun appendRoundedPolygon(
    path: Path,
    vertices: List<Offset>,
    turn: Float = 0f,
    radius: Float = CornerRadius
) {
    val count = vertices.size
    val points = if (turn == 0f) vertices else {
        val cosTurn = cos(turn)
        val sinTurn = sin(turn)
        vertices.map { vertex ->
            val dx = vertex.x - Pivot
            val dy = vertex.y - Pivot
            Offset(Pivot + dx * cosTurn - dy * sinTurn, Pivot + dx * sinTurn + dy * cosTurn)
        }
    }

    fun corner(index: Int): Pair<Offset, Offset> {
        val vertex = points[index]
        val toPrevious = points[(index - 1 + count) % count] - vertex
        val toNext = points[(index + 1) % count] - vertex
        val previousLength = toPrevious.getDistance()
        val nextLength = toNext.getDistance()
        val enter = if (previousLength > 1e-4f) {
            vertex + toPrevious / previousLength * min(radius, previousLength / 2f)
        } else {
            vertex
        }
        val exit = if (nextLength > 1e-4f) {
            vertex + toNext / nextLength * min(radius, nextLength / 2f)
        } else {
            vertex
        }
        return enter to exit
    }

    val start = corner(0).second
    path.moveTo(start.x, start.y)
    for (index in 1..count) {
        val vertex = points[index % count]
        val (enter, exit) = corner(index % count)
        path.lineTo(enter.x, enter.y)
        path.quadraticTo(vertex.x, vertex.y, exit.x, exit.y)
    }
    path.close()
}

/**
 * FlClash `ElasticPress`：按下时整个按钮按弹簧鼓起来，松手回弹。
 *
 * 放大系数 `ElasticPress.growthOf(side)` = `min(1/8 * 2, 16 / side)`，
 * 变换中心是按钮中心，跟 `_RenderPressTransform` 一致。
 */
@Composable
internal fun FlClashElasticPress(
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val lift = remember { Animatable(0f) }
    val latestClick by rememberUpdatedState(onClick)
    var pressed by remember { mutableStateOf(false) }

    LaunchedEffect(pressed, enabled) {
        if (pressed && enabled) {
            lift.animateTo(1f, PressSpring)
        } else {
            // 一次轻点会在鼓起来之前就松手：先让它涨到 _liftSnap，再整体回弹。
            if (lift.value > 0f && lift.value < LiftSnap) {
                val rise = launch { lift.animateTo(1f, PressSpring) }
                snapshotFlow { lift.value }.first { it >= LiftSnap }
                rise.cancel()
            }
            lift.animateTo(0f, PressSpring)
        }
    }

    val touch = if (enabled) Modifier.pointerInput(Unit) {
        detectTapGestures(
            onPress = {
                pressed = true
                try {
                    tryAwaitRelease()
                } finally {
                    pressed = false
                }
            },
            onTap = { latestClick() }
        )
    } else Modifier
    BoxWithConstraints(modifier.then(touch)) {
        val side = when {
            maxWidth.value.isFinite() && maxWidth.value > 0f -> maxWidth.value
            maxHeight.value.isFinite() && maxHeight.value > 0f -> maxHeight.value
            else -> 0f
        }
        val growth = if (side > 0f) min(0.25f, 16f / side) else 0.25f
        // 缩放的 panel 就是整个按钮，支点取按钮中心 —— 同 _RenderPressTransform。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val swell = 1f + lift.value * growth
                    scaleX = swell
                    scaleY = swell
                },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
