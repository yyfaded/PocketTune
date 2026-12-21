package com.pocket.tune

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.kyant.shapes.Capsule
import com.pocket.tune.extract.LinkImporter
import com.pocket.tune.ui.components.softHorizontalEdges
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 链接导入状态玻璃（统一紧凑 50dp 胶囊）：
 * - 出现时：从右上角下载按钮向左下方分裂出一个 50dp 玻璃圆球，在向左下延伸过程中
 *   向两侧展开成 120dp × 50dp 的圆角胶囊（高度与右上角三控件严格一致）。
 * - 纯净状态：仅展示核心四字状态（解析链接… / 下载中… xx% / 解析成功 / 导入失败）。
 *   失败时：前 0.8 秒显示「导入失败」，接着平滑淡入淡出切换为失败原因（网络错误 / 链接无效 / 稍后尝试）显示 0.7 秒，
 *   合计 1.5 秒后自动收起。
 * - 交互：支持拖拽（物理阻尼跟手 + 松手弹回）、按压等比放大，以及点击立即收起。
 * - 消失：任务完成/重置或点击时，平滑收回成圆球并缩回到下载按钮。
 */
@Composable
fun GlassImportStatus(
    status: LinkImporter.Status,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {}
) {
    val isActive = status !is LinkImporter.Status.Idle
    val animatable = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 200f
                )
            )
        } else {
            animatable.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 260f
                )
            )
        }
    }

    val p = animatable.value.coerceIn(0f, 1f)
    if (p <= 0.001f && !isActive) {
        return
    }

    // 记录最新非空状态，确保退出动画期间文字不突兀空白
    var stageType by remember { mutableStateOf(StageType.Parsing) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    var failedStep by remember { mutableIntStateOf(0) }
    var secondaryFailureText by remember { mutableStateOf("稍后尝试") }
    // 用户 2026-10-24：解析阶段的真实文案（自动重试提示等长文案）直接上胶囊，
    // 超宽走马灯滚动；这条只记 Working(progress=null) 的 stage 字符串。
    var workingStageText by remember { mutableStateOf("解析链接…") }

    LaunchedEffect(status) {
        if (status is LinkImporter.Status.Failed) {
            val msg = status.message.lowercase()
            secondaryFailureText = when {
                msg.contains("网络") || msg.contains("timeout") || msg.contains("超时") ||
                msg.contains("connect") || msg.contains("host") || msg.contains("ioexception") ||
                msg.contains("unknownhost") || msg.contains("timed out") || msg.contains("connection") -> "网络错误"

                msg.contains("没有识别到链接") || msg.contains("链接") || msg.contains("文案") ||
                msg.contains("url") || msg.contains("404") || msg.contains("not found") ||
                msg.contains("无效") || msg.contains("不完整") || msg.contains("格式") -> "链接无效"

                else -> "稍后尝试"
            }
            failedStep = 0
            delay(800)
            failedStep = 1
        }
    }

    when (status) {
        is LinkImporter.Status.Working -> {
            if (status.progress == null) {
                stageType = StageType.Parsing
                workingStageText = status.stage
            } else {
                stageType = StageType.Downloading
                downloadPercent = (status.progress * 100f).roundToInt().coerceIn(0, 100)
            }
        }
        is LinkImporter.Status.Done -> {
            stageType = StageType.Done
        }
        is LinkImporter.Status.Failed -> {
            stageType = StageType.Failed
        }
        is LinkImporter.Status.Idle -> {
            // 退出收起阶段沿用上次状态
        }
    }

    val targetWidth = 120.dp
    val height = 50.dp

    // 几何轨迹：
    // 起点：位于下载按钮（直径 50dp，右对齐，中心在 (-25dp, 25dp)）
    // 终点：沉降在下载按钮正下方 58dp 处，右对齐，宽度 120dp，中心在 (-60dp, 83dp)
    // 过程：先分裂成 50dp 圆球向左下方位移，接着向两侧延展变宽为 120dp 胶囊
    val centerProgress = (p / 0.6f).coerceIn(0f, 1f)
    val cx = lerp((-25).dp, (-60).dp, centerProgress)
    val cy = lerp(25.dp, 83.dp, p)

    val widthProgress = ((p - 0.22f) / 0.78f).coerceIn(0f, 1f)
    val currentWidth = lerp(50.dp, targetWidth, widthProgress)

    val offsetX = cx + currentWidth / 2f
    val offsetY = cy - height / 2f

    val overallAlpha = (p / 0.2f).coerceIn(0f, 1f)
    val textAlpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)

    val interaction = rememberInteractiveHighlight()

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    offsetX.roundToPx(),
                    offsetY.roundToPx()
                )
            }
            .size(currentWidth, height)
            .alpha(overallAlpha)
            .liquify(
                shape = Capsule(),
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                dragging = true,
                stretching = false,
                scaleOnPress = true,
                interactiveHighlight = false,
                interaction = interaction,
                shadow = null
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .alpha(textAlpha)
                .padding(horizontal = 8.dp)
                // 用户 2026-10-24：走马灯两端不要分割线 —— 照搬「粘贴链接」输入框的
                // 柔边淡化 softHorizontalEdges（6dp 边宽 + 2dp 边缘模糊，中间全清晰），
                // 同时它把滚动中的文字裁回胶囊内部，长文案不会越出玻璃。
                ,
            contentAlignment = Alignment.Center
        ) {
            val displayKey = when (stageType) {
                StageType.Parsing -> "parsing_$workingStageText"
                StageType.Downloading -> "downloading_$downloadPercent"
                StageType.Done -> "done"
                StageType.Failed -> if (failedStep == 0) "failed_0" else "failed_1"
            }

            AnimatedContent(
                targetState = displayKey,
                transitionSpec = {
                    fadeIn(tween(durationMillis = 220)) togetherWith fadeOut(tween(durationMillis = 180))
                },
                contentAlignment = Alignment.Center,
                label = "importStatusStage"
            ) { targetKey ->
                when {
                    targetKey.startsWith("parsing") -> {
                        // 用户 2026-10-24：解析/重试文案可能超过胶囊可视宽度（92dp）——
                        // 套走马灯循环滚动（basicMarquee 只有真溢出才会滚，短文案不动），
                        // 胶囊尺寸维持 120×50 不变。
                        // 2026-11-05 修复「解析链接…⇄正在重试 瞬切」：这里原来直接读实时的
                        // workingStageText —— 新文案一到位，交叉淡出的**新旧两层**同时变成
                        // 同一段新文字，淡出层失去旧内容，肉眼就是硬切。现在从 displayKey
                        // 解出本次过渡触发时刻的快照文案，两层各自显示各自的，220/180ms
                        // 的淡入淡出才真正可见。
                        Text(
                            text = targetKey.removePrefix("parsing_").ifBlank { workingStageText },
                            color = statusTextColor(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                        )
                    }
                    targetKey.startsWith("downloading") -> {
                        Text(
                            text = "下载中… $downloadPercent%",
                            color = statusTextColor(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    targetKey == "done" -> {
                        Text(
                            text = "解析成功",
                            color = statusTextColor(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    targetKey == "failed_0" -> {
                        Text(
                            text = "导入失败",
                            color = statusTextColor(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    else -> {
                        Text(
                            text = secondaryFailureText,
                            color = statusTextColor(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun statusTextColor(): Color =
    if (LocalCatalogColors.current.isLight) Color(0xFF2E2E2E) else Color(0xFFD6D6D6)

private enum class StageType {
    Parsing,
    Downloading,
    Done,
    Failed
}
