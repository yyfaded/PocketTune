package com.pocket.tune

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 声波图标（6 根圆角线条，逆时针 45°）——代码版矢量，替换导航栏耳机图标。
 *
 * 参数由 icon_light_45.png 像素分析得出（内容区域归一化）：
 * - 6 根线条，宽度全部相同（约占内容宽 10.9%）
 * - 等间距（线宽+间隙 = 中心距，间隙约占 6.9%）
 * - 长度比例（最长=1）：0.306 / 0.681 / 1.0 / 0.493 / 0.772 / 0.306
 * - 线条上下端为半圆（胶囊形）
 * - 整体逆时针旋转 45°
 */
@Composable
fun SoundWaveIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.graphicsLayer { rotationZ = 0f }) {
        drawWave(tint)
    }
}

/** 声波线条的纯绘制逻辑（竖直、居中），供画布调用 */
private fun DrawScope.drawWave(tint: Color) {
    val lineW = size.minDimension * 0.10000f
    val gap = size.minDimension * 0.06867f
    val centerStep = lineW + gap
    val heights = floatArrayOf(0.306f, 0.681f, 1f, 0.493f, 0.772f, 0.306f)
    val maxH = size.minDimension * 0.80f

    val totalW = lineW * 6 + gap * 5
    val startX = (size.width - totalW) / 2f + lineW / 2f
    heights.forEachIndexed { i, h ->
        val hh = maxH * h
        val left = startX + i * centerStep - lineW / 2f
        val top = size.height / 2f - hh / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(lineW, hh),
            cornerRadius = CornerRadius(lineW / 2f, lineW / 2f)
        )
    }
}
