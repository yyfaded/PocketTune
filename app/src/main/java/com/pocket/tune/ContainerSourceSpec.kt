package com.pocket.tune

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 容器变换（Container Transform）的源几何规格。
 *
 * 记录进入播放页时点击的源元素（底部导航栏圆形、首页歌单卡片、Cover 1 封面圆）
 * 在 root 坐标系下的真实位置、尺寸、形状和圆角半径，
 * 确保动画第一帧从源元素无缝接管展开，退出时原路缩回。
 */
data class ContainerSourceSpec(
    val bounds: Rect,
    val cornerRadiusDp: Dp,
    val isCircle: Boolean = false,
    val sourceId: String = ""
) {
    companion object {
        fun fallback(screenWidthPx: Float, screenHeightPx: Float, density: Float): ContainerSourceSpec {
            val sizePx = 42f * density
            val bottomPaddingPx = 20f * density
            val centerX = screenWidthPx / 2f
            val centerY = screenHeightPx - bottomPaddingPx - sizePx / 2f
            return ContainerSourceSpec(
                bounds = Rect(
                    left = centerX - sizePx / 2f,
                    top = centerY - sizePx / 2f,
                    right = centerX + sizePx / 2f,
                    bottom = centerY + sizePx / 2f
                ),
                cornerRadiusDp = 21.dp,
                isCircle = true,
                sourceId = "fallback"
            )
        }
    }
}
