package com.pocket.tune

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial

/**
 * 液态玻璃圆形按钮（右上角下载用）：
 * - 圆形液态玻璃（跟随全局材质）
 * - 拖动：使用 Liquify 内置的阻尼跟手与松手回弹，位移受控
 * - 不启用按压泛白/光晕特效
 * - 中间图标：下载（可随时换成别的图标）
 */
@Composable
fun GlassDownloadButton(backdrop: Backdrop, modifier: Modifier = Modifier) {
    val iconTint = if (LocalCatalogColors.current.isLight) Color(0xFF2E2E2E) else Color(0xFFD6D6D6)
    val interaction = rememberInteractiveHighlight()

    Box(
        modifier
            .size(50.dp)
            .liquify(
                shape = CircleShape,
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                shadow = null,
                interaction = interaction,
                dragging = true,
                stretching = false,
                interactiveHighlight = false,
                layerBlock = {
                    // A restrained 20% swell: 50 dp becomes about 60 dp while pressed.
                    val pressScale = 1f + 0.20f * interaction.pressProgress
                    scaleX = pressScale
                    scaleY = pressScale
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            DownloadIcon,
            contentDescription = "下载",
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}
