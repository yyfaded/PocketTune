// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Gaussian sampling adapted from miuix v0.9.4:
// https://github.com/compose-miuix-ui/miuix/blob/v0.9.4/miuix-blur/src/commonMain/kotlin/top/yukonga/miuix/kmp/blur/internal/Shaders.kt
package com.pocket.tune.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// Two Gaussian passes, with their radius easing to zero away from the edge.
// Out-of-bounds pixels stay transparent instead of stretching the last pixel.
private const val EDGE_SHADER = """
uniform shader child;
uniform float2 in_size;
uniform float2 in_step;
uniform float in_extent;
uniform float in_rightExtent;
uniform float in_rightStrength;
uniform float in_leftStrength;
uniform float in_topExtent;
uniform float in_maxRadius;
uniform float in_horizontal;
uniform float in_leftInset;
uniform float in_rightOnly;
uniform float in_bottomShift;
uniform float in_topStrength;
uniform float in_bottomStrength;
uniform float in_edgeFeather;

half4 sampleContent(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x >= in_size.x || p.y >= in_size.y) return half4(0.0);
    return child.eval(p);
}

float edgeIntensity(float distance, float extent) {
    float raw = clamp(distance / max(extent, 0.001), 0.0, 1.0);
    return 1.0 - raw * raw * (3.0 - 2.0 * raw);
}

half4 main(float2 xy) {
    float intensity;
    float coverage = 1.0;
    if (in_horizontal > 0.5) {
        float right = edgeIntensity(in_size.x - xy.x, in_rightExtent) * in_rightStrength;
        float left = edgeIntensity(xy.x + in_leftInset, in_extent) * in_leftStrength;
        intensity = in_rightOnly > 0.5 ? right : max(left, right);
        if (in_edgeFeather > 0.0 && in_step.y > 0.5) {
            coverage = smoothstep(0.0, in_edgeFeather, min(xy.x, in_size.x - xy.x));
        }
    } else {
        float top = edgeIntensity(xy.y, in_topExtent) * in_topStrength;
        float bottom = edgeIntensity(in_size.y + in_bottomShift - xy.y, in_extent) * in_bottomStrength;
        intensity = max(top, bottom);
        if (in_edgeFeather > 0.0 && in_step.y > 0.5 && in_topStrength > 0.001) {
            coverage = mix(1.0, smoothstep(0.0, in_edgeFeather, xy.y), in_topStrength);
        }
    }
    float radius = in_maxRadius * intensity;
    if (radius <= 0.001) return child.eval(xy) * half(coverage);
    float sigma = radius * 0.5 + 0.5;
    float inv2s2 = -1.0 / (2.0 * sigma * sigma);
    half4 color = sampleContent(xy);
    float total = 1.0;
    for (int j = 0; j < 12; j++) {
        float a = float(2 * j + 1);
        float ra = clamp(radius - a + 1.0, 0.0, 1.0);
        if (ra <= 0.0) break;
        float b = a + 1.0;
        float wa = exp(a * a * inv2s2) * ra;
        float wb = exp(b * b * inv2s2) * clamp(radius - b + 1.0, 0.0, 1.0);
        float wsum = wa + wb;
        float2 o = ((a * wa + b * wb) / max(wsum, 0.00001)) * in_step;
        color += (sampleContent(xy + o) + sampleContent(xy - o)) * half(wsum);
        total += 2.0 * wsum;
    }
    return (color / half(max(total, 0.0001))) * half(coverage);
}
"""

private class EdgeEffectCache {
    var w = 0f
    var h = 0f
    var extent = 0f
    var rightExtent = 0f
    var rightStrength = 0f
    var leftStrength = 0f
    var topExtent = 0f
    var maxRadius = 0f
    var horizontal = false
    var shift = 0f
    var top = 0f
    var bottom = 0f
    var rightOnly = false
    var effect: ComposeRenderEffect? = null

    fun matches(
        w: Float, h: Float, extent: Float, topExtent: Float, maxRadius: Float,
        horizontal: Boolean, shift: Float, top: Float, bottom: Float, rightOnly: Boolean,
        rightExtent: Float, rightStrength: Float, leftStrength: Float
    ): Boolean {
        return this.effect != null &&
            this.w == w && this.h == h && this.extent == extent &&
            this.topExtent == topExtent && this.maxRadius == maxRadius &&
            this.horizontal == horizontal && this.shift == shift &&
            this.top == top && this.bottom == bottom && this.rightOnly == rightOnly &&
            this.rightExtent == rightExtent && this.rightStrength == rightStrength &&
            this.leftStrength == leftStrength
    }

    fun update(
        w: Float, h: Float, extent: Float, topExtent: Float, maxRadius: Float,
        horizontal: Boolean, shift: Float, top: Float, bottom: Float, rightOnly: Boolean,
        rightExtent: Float, rightStrength: Float, leftStrength: Float,
        effect: ComposeRenderEffect
    ) {
        this.w = w
        this.h = h
        this.extent = extent
        this.topExtent = topExtent
        this.maxRadius = maxRadius
        this.horizontal = horizontal
        this.shift = shift
        this.top = top
        this.bottom = bottom
        this.rightOnly = rightOnly
        this.rightExtent = rightExtent
        this.rightStrength = rightStrength
        this.leftStrength = leftStrength
        this.effect = effect
    }
}

fun Modifier.edgeBlur(
    horizontal: Boolean,
    extent: Dp,
    topExtent: Dp = extent,
    bottomShiftPx: () -> Float = { 0f },
    topStrength: () -> Float = { 1f },
    bottomStrength: () -> Float = { 1f },
    rightOnly: Boolean = false,
    rightExtent: Dp = extent,
    // 2026-11-05：左右淡化强度改成绘制期取值的 lambda（0=该侧完全不糊，1=全强度），
    // 供「滚动感知淡化带」用 —— 静止在起点时左带强度为 0，第一个字绝不模糊。
    // 默认恒 1，既有调用方行为不变。
    rightStrength: () -> Float = { 1f },
    leftStrength: () -> Float = { 1f },
    leftInset: Dp = 9.dp,
    useManagedLayer: Boolean = false,
    // Softens the last few pixels where the rendering layer clips the blurred artwork.
    edgeFeather: Dp = 0.dp,
    // 2026-12-10：按带分区绘制（默认关闭，仅首页大节点开启）。整层只录一次，中间区域直接绘制，
    // 只有上/下（或左/右）淡化带各走一遍离屏着色器 —— 原先整层每帧两遍全屏 pass，
    // 中间那些根本不糊的像素也在白算。视觉结果与整层模糊一致（淡化带内含一圈余量，
    // 保证着色器取样不越界）。edgeFeather > 0 时仍走整层。
    bandOptimized: Boolean = false
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed this
    val density = LocalDensity.current
    val inset = with(density) { if (horizontal) leftInset.toPx() else 0f }
    val feather = with(density) { edgeFeather.toPx() }
    val (shaderH, shaderV) = remember {
        runCatching { RuntimeShader(EDGE_SHADER) to RuntimeShader(EDGE_SHADER) }.getOrNull()
    } ?: return@composed this
    val cache = remember(inset, feather) { EdgeEffectCache() }
    fun effectFor(width: Float, height: Float): ComposeRenderEffect? {
        if (width <= 1f || height <= 1f) return null
        val shift = bottomShiftPx().coerceAtLeast(0f).roundToInt().toFloat()
        val top = if (horizontal) 1f else (topStrength().coerceIn(0f, 1f) * 48f).roundToInt() / 48f
        val bottom = if (horizontal) 1f else (bottomStrength().coerceIn(0f, 1f) * 48f).roundToInt() / 48f
        val right = if (horizontal) (rightStrength().coerceIn(0f, 1f) * 48f).roundToInt() / 48f else 1f
        val left = if (horizontal) (leftStrength().coerceIn(0f, 1f) * 48f).roundToInt() / 48f else 1f
        if (if (horizontal) right <= 0.001f && (rightOnly || left <= 0.001f) else top <= 0.001f && bottom <= 0.001f) {
            return null
        }
        val maxRadius = with(density) { (6.dp.toPx() * 0.9f - 1f).coerceIn(0f, 24f) }
        val extentPx = with(density) { extent.toPx() }
        val rightExtentPx = with(density) { rightExtent.toPx() }
        val topExtentPx = with(density) { topExtent.toPx() }
        if (!cache.matches(width, height, extentPx, topExtentPx, maxRadius, horizontal, shift, top, bottom, rightOnly, rightExtentPx, right, left)) {
            for ((shader, x, y) in listOf(Triple(shaderH, 1f, 0f), Triple(shaderV, 0f, 1f))) {
                shader.setFloatUniform("in_size", width, height)
                shader.setFloatUniform("in_extent", extentPx)
                shader.setFloatUniform("in_rightExtent", rightExtentPx)
                shader.setFloatUniform("in_rightStrength", right)
                shader.setFloatUniform("in_leftStrength", left)
                shader.setFloatUniform("in_topExtent", topExtentPx)
                shader.setFloatUniform("in_maxRadius", maxRadius)
                shader.setFloatUniform("in_horizontal", if (horizontal) 1f else 0f)
                shader.setFloatUniform("in_leftInset", inset)
                shader.setFloatUniform("in_rightOnly", if (rightOnly) 1f else 0f)
                shader.setFloatUniform("in_bottomShift", shift)
                shader.setFloatUniform("in_topStrength", top)
                shader.setFloatUniform("in_bottomStrength", bottom)
                shader.setFloatUniform("in_edgeFeather", feather)
                shader.setFloatUniform("in_step", x, y)
            }
            // Android effects can snapshot uniforms, so construct only after setting them.
            val h = RenderEffect.createRuntimeShaderEffect(shaderH, "child")
            val v = RenderEffect.createRuntimeShaderEffect(shaderV, "child")
            val eff = RenderEffect.createChainEffect(v, h).asComposeRenderEffect()
            cache.update(width, height, extentPx, topExtentPx, maxRadius, horizontal, shift, top, bottom, rightOnly, rightExtentPx, right, left, eff)
        }
        return cache.effect
    }
    if (useManagedLayer) return@composed this.graphicsLayer {
        renderEffect = effectFor(size.width, size.height)
    }

    val layer = rememberGraphicsLayer()
    val bandLayer = rememberGraphicsLayer()
    this.drawWithContent {
        val effect = effectFor(size.width, size.height)
        if (effect == null) {
            drawContent()
            return@drawWithContent
        }
        layer.record { this@drawWithContent.drawContent() }
        if (!bandOptimized || feather > 0f) {
            layer.renderEffect = effect
            drawLayer(layer)
            return@drawWithContent
        }
        // 按带分区：沿模糊轴算出两条淡化带 [0, firstEnd) 与 [secondStart, 轴长)，
        // 强度为 0 的那一侧不设带；两条带重叠（节点太矮/太窄）时退回整层。
        val w = size.width
        val h = size.height
        val margin = cache.maxRadius + 8f
        var firstEnd = 0f
        var secondStart: Float
        if (cache.horizontal) {
            val leftReach = cache.extent - inset
            if (!cache.rightOnly && cache.leftStrength > 0.001f && leftReach > 0f) {
                firstEnd = (leftReach + margin).coerceAtMost(w)
            }
            secondStart = w
            if (cache.rightStrength > 0.001f) {
                secondStart = (w - cache.rightExtent - margin).coerceAtLeast(0f)
            }
        } else {
            if (cache.top > 0.001f) {
                firstEnd = (cache.topExtent + margin).coerceAtMost(h)
            }
            secondStart = h
            if (cache.bottom > 0.001f && cache.shift < cache.extent) {
                secondStart = (h + cache.shift - cache.extent - margin).coerceAtLeast(0f)
            }
        }
        if (firstEnd > secondStart) {
            layer.renderEffect = effect
            drawLayer(layer)
            return@drawWithContent
        }
        // 中间：不带效果的直绘（没有离屏层，也没有着色器）。
        if (secondStart > firstEnd) {
            if (cache.horizontal) {
                clipRect(firstEnd, 0f, secondStart, h) { drawLayer(layer) }
            } else {
                clipRect(0f, firstEnd, w, secondStart) { drawLayer(layer) }
            }
        }
        // 淡化带：同一张带效果的层，分别裁到两条带里各画一次；离屏与着色器只覆盖带内区域。
        val hasFirst = firstEnd > 0f
        val hasSecond = secondStart < (if (cache.horizontal) w else h)
        if (hasFirst || hasSecond) {
            bandLayer.record { drawLayer(layer) }
            bandLayer.renderEffect = effect
            if (hasFirst) {
                if (cache.horizontal) {
                    clipRect(0f, 0f, firstEnd, h) { drawLayer(bandLayer) }
                } else {
                    clipRect(0f, 0f, w, firstEnd) { drawLayer(bandLayer) }
                }
            }
            if (hasSecond) {
                if (cache.horizontal) {
                    clipRect(secondStart, 0f, w, h) { drawLayer(bandLayer) }
                } else {
                    clipRect(0f, secondStart, w, h) { drawLayer(bandLayer) }
                }
            }
        }
    }
}
