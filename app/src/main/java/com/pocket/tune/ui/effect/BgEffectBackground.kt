package com.pocket.tune.ui.effect

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun BgEffectBackground(
    dynamicBackground: Boolean,
    modifier: Modifier = Modifier,
    bgModifier: Modifier = Modifier,
    effectBackground: Boolean = true,
    isDarkTheme: Boolean? = null,
    isOs3: Boolean = true,
    alpha: () -> Float = { 1f },
    content: @Composable (BoxScope.() -> Unit),
) {
    val colors = MaterialTheme.colorScheme
    val isDark = isDarkTheme ?: (colors.background.luminance() < 0.5f)
    // Match the app's themed page surface (profilePageColor): surfaceContainer in light themes
    // so theme accent + color style tints carry through cleanly when scrolling past the OS3 effect.
    val surface = if (isDark) colors.surface else colors.surfaceContainer

    // OS1 或非流光模式：纯净静态底色
    if (!effectBackground) {
        // 底色画在独立的一层里：bgModifier 通常是页面取样层的 layerBackdrop，
        // 若挂在包住 content 的外层 Box 上，玻璃控件就会把自己录进自己采样的图层
        // （同帧既 record 又 draw —— 进页即卡死/闪退）。
        Box(modifier = modifier) {
            Box(Modifier.fillMaxSize().background(surface).then(bgModifier))
            content()
        }
        return
    }

    val shaderSupported = remember { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }
    if (!shaderSupported) {
        // 低版本保底优雅柔和光晕
        val fallbackGradient = remember(isDark) {
            if (isDark) {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1E1E2C),
                        Color(0xFF161622),
                        surface
                    )
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFEFF3FF),
                        Color(0xFFF6F8FD),
                        surface
                    )
                )
            }
        }
        Box(modifier = modifier) {
            Box(modifier = Modifier.fillMaxSize().then(bgModifier)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(surface)
                    drawRect(fallbackGradient, alpha = alpha())
                }
            }
            content()
        }
        return
    }

    Box(modifier = modifier) {
        val painter = remember(isOs3) { BgEffectPainter(isOs3 = isOs3) }
        val animTime = rememberFrameTimeSeconds(dynamicBackground)
        val time = animTime()
        val deviceType = DeviceType.PHONE
        val preset = remember(isDark, deviceType, isOs3) { BgEffectConfig.get(deviceType, isDark, isOs3) }
        val colorStage = remember { Animatable(0f) }

        LaunchedEffect(dynamicBackground, preset, isOs3) {
            if (!dynamicBackground) return@LaunchedEffect
            var targetStage = 1f
            while (isActive) {
                val delayMs = (preset.colorInterpPeriod * 500).toLong().coerceAtLeast(1000L)
                delay(delayMs)
                colorStage.animateTo(
                    targetValue = targetStage,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 35f),
                )
                targetStage += 1f
            }
        }

        Box(modifier = Modifier.fillMaxSize().then(bgModifier)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(surface)
                if (effectBackground) {
                    val drawHeight = size.height * 0.78f
                    val stage = colorStage.value
                    val base = stage.toInt()
                    val fraction = stage - base
                    val getColors = { index: Int ->
                        when (index % 4) {
                            0 -> preset.colors2
                            1 -> preset.colors1
                            2 -> preset.colors2
                            3 -> preset.colors3
                            else -> preset.colors2
                        }
                    }
                    val start = getColors(base)
                    val end = getColors(base + 1)
                    val currentColors = FloatArray(16) { i -> start[i] + (end[i] - start[i]) * fraction }
                    painter.updateResolution(size.width, size.height)
                    painter.updatePresetIfNeeded(drawHeight, size.height, size.width, isDark)
                    painter.updateColors(currentColors)
                    painter.updateAnimTime(time)
                    drawRect(painter.brush, alpha = alpha())
                }
            }
        }
        content()
    }
}
