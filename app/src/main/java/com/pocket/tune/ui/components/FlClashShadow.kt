package com.pocket.tune.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as FrameworkPaint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * FlClash 官方仪表盘卡片阴影系统，100% 逐参数照搬自 FlClash v0.9.2 源码：
 * `lib/views/dashboard/style.dart` -> `DashboardShadows`
 *
 * FlClash 阴影规格：
 * - e1 静置状态（DashboardShadows.e1）：
 *   浅色（_e1Light）：
 *     1) α0x0D (3.9%~5.1%), dy: 0.5, cssBlur: 1 (blur 0)
 *     2) α0x0A (3.9%), dy: 2, cssBlur: 6 (blur: (3 - 0.5) / 0.57735 = 4.33)
 *     3) α0x17 (9.0%), dy: 12, cssBlur: 32 (blur: (16 - 0.5) / 0.57735 = 26.84), spread: -6
 *   深色（_e1Dark）：
 *     1) α0x80 (50.2%), dy: 1, cssBlur: 2 (blur: (1 - 0.5) / 0.57735 = 0.866)
 *     2) α0x8C (54.9%), dy: 10, cssBlur: 28 (blur: (14 - 0.5) / 0.57735 = 23.38), spread: -6
 *
 * - e2 按压 / 浮起 / 编辑状态（DashboardShadows.e2）：
 *   浅色（_e2Light）：
 *     1) α0x0F (5.9%), dy: 1, cssBlur: 3 (blur: (1.5 - 0.5) / 0.57735 = 1.732)
 *     2) α0x14 (7.8%), dy: 10, cssBlur: 24 (blur: (12 - 0.5) / 0.57735 = 19.92)
 *     3) α0x38 (22.0%), dy: 32, cssBlur: 64 (blur: (32 - 0.5) / 0.57735 = 54.56), spread: -12
 *   深色（_e2Dark）：
 *     1) α0x80 (50.2%), dy: 2, cssBlur: 6 (blur: (3 - 0.5) / 0.57735 = 4.33)
 *     2) α0xB3 (70.2%), dy: 32, cssBlur: 64 (blur: (32 - 0.5) / 0.57735 = 54.56), spread: -12
 *
 * - 按压弹性浮起动力学（FlClash `lib/views/dashboard/edit.dart`）：
 *   _liftGrowth = 0.03（按压缩放 +3%）
 *   SpringDescription(mass = 1, stiffness = 400, damping = 0.754)
 *   zIndex 抬高至 10f，阴影由 e1 平滑插值提升至 e2。
 *
 * 绘制核心：通过 Android nativeCanvas 的 BlurMaskFilter（与 Flutter 引擎一致的 Skia 高斯模糊），
 * 彻底消除分段九宫格引起的接缝和断阶，达到与原版 100% 相同的高斯羽化质感。
 */
data class ClashShadowLayer(
    val alpha: Float,
    val dy: Float,
    val blur: Float,
    val spread: Float
)

fun clashShadowLayers(dark: Boolean, elevated: Boolean): List<ClashShadowLayer> {
    if (dark) {
        return if (elevated) {
            listOf(
                ClashShadowLayer(0.502f, 2f, 4.33f, 0f),
                ClashShadowLayer(0.702f, 32f, 54.56f, -12f)
            )
        } else {
            listOf(
                ClashShadowLayer(0.502f, 1f, 0.866f, 0f),
                ClashShadowLayer(0.549f, 10f, 23.38f, -6f)
            )
        }
    }
    return if (elevated) {
        listOf(
            ClashShadowLayer(0.059f, 1f, 1.732f, 0f),
            ClashShadowLayer(0.078f, 10f, 19.92f, 0f),
            ClashShadowLayer(0.220f, 32f, 54.56f, -12f)
        )
    } else {
        listOf(
            ClashShadowLayer(0.051f, 0.5f, 0.5f, 0f),
            ClashShadowLayer(0.039f, 2f, 4.33f, 0f),
            ClashShadowLayer(0.090f, 12f, 26.84f, -6f)
        )
    }
}

/**
 * 绘制 FlClash 官方卡片阴影，支持从 e1（静置）到 e2（浮起/按压）平滑连续过渡。
 */
fun Modifier.flClashCardShadow(
    corner: Dp,
    dark: Boolean,
    elevationProgress: Float = 0f
): Modifier = drawBehind {
    // 防御瞬态未测量/正方形异常帧（卡片全宽均在 200dp 以上，若宽 < 100dp 绝不画正方形阴影）
    if (size.width < 100.dp.toPx() || size.height <= 0f) return@drawBehind
    val cornerPx = corner.toPx()
    val progress = elevationProgress.coerceIn(0f, 1f)

    drawIntoCanvas { canvas ->
        val nativeCanvas = canvas.nativeCanvas

        // 当 progress = 0 时绘制 e1，当 progress = 1 时绘制 e2；中间状态进行优雅渐变
        val e1Layers = clashShadowLayers(dark, false)
        val e2Layers = clashShadowLayers(dark, true)

        fun drawLayer(layer: ClashShadowLayer, alphaScale: Float) {
            val a = (layer.alpha * alphaScale).coerceIn(0f, 1f)
            if (a <= 0.003f) return
            val blurPx = layer.blur.dp.toPx()
            val dyPx = layer.dy.dp.toPx()
            val spreadPx = layer.spread.dp.toPx()

            val left = -spreadPx
            val top = dyPx - spreadPx
            val right = size.width + spreadPx
            val bottom = size.height + dyPx + spreadPx
            val c = (cornerPx + spreadPx).coerceAtLeast(0f)

            if (right <= left || bottom <= top) return

            val paint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((a * 255f).toInt(), 0, 0, 0)
                if (blurPx > 0.5f) {
                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                } else {
                    maskFilter = null
                }
            }
            nativeCanvas.drawRoundRect(left, top, right, bottom, c, c, paint)
        }

        if (progress <= 0.001f) {
            for (layer in e1Layers) {
                drawLayer(layer, 1f)
            }
        } else if (progress >= 0.999f) {
            for (layer in e2Layers) {
                drawLayer(layer, 1f)
            }
        } else {
            // 平滑交叉淡入淡出插值
            val w1 = 1f - progress
            val w2 = progress
            for (layer in e1Layers) {
                drawLayer(layer, w1)
            }
            for (layer in e2Layers) {
                drawLayer(layer, w2)
            }
        }
    }
}

/** 兼容布尔值的重载 */
fun Modifier.flClashCardShadow(corner: Dp, dark: Boolean, elevated: Boolean): Modifier =
    flClashCardShadow(corner = corner, dark = dark, elevationProgress = if (elevated) 1f else 0f)

/**
 * FlClash 官方按压弹性浮起卡片修饰符：
 * - 静置：e1 柔和阴影，原大 1.0x
 * - 按压：Q 弹膨胀至 1.03x（FlClash `_liftGrowth = 0.03`），阴影平滑升至 e2 浮起档，zIndex 升高至 10f
 * - 松手：根据原版 spring(mass = 1, stiffness = 400, ratio = 0.754) 弹性回弹
 */
@Composable
fun Modifier.flClashPressableCard(
    corner: Dp,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    isElevatedOverride: Boolean = false,
    onClick: (() -> Unit)? = null
): Modifier {
    val dark = isDarkCardTheme(MaterialTheme.colorScheme.surface)
    val isPressed by interactionSource.collectIsPressedAsState()
    val elevated = isPressed || isElevatedOverride

    val elevationProgress by animateFloatAsState(
        targetValue = if (elevated) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.754f, stiffness = 400f),
        label = "flClashCardElevation"
    )

    return this
        .zIndex(if (elevated) 10f else 0f)
        .graphicsLayer {
            val scale = 1f + 0.03f * elevationProgress
            scaleX = scale
            scaleY = scale
        }
        .flClashCardShadow(
            corner = corner,
            dark = dark,
            elevationProgress = elevationProgress
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
            } else Modifier
        )
}

/** 与「我的」页同款深浅判定（profileCardColor 同源）：surface 亮度 < 0.5 视为深色 */
fun isDarkCardTheme(surface: Color): Boolean = surface.luminance() < 0.5f
