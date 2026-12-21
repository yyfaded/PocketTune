package com.pocket.tune.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * 酷狗 8 大核心场景与电台模式
 *
 * 排版顺序严格对应用户图 2：
 * 行 1：红心Radio、热门、运动、出行
 * 行 2：小众Radio、专注、睡前、宅家
 */
enum class RadioMode(
    val id: String,
    val title: String,
    val rankIdFallback: String
) {
    RED_HEART("red_heart", "红心Radio", "8888"),
    HOT("hot", "热门", "6666"),
    SPORT("sport", "运动", "33162"),
    TRIP("trip", "出行", "33163"),
    NICHE("niche", "小众Radio", "33161"),
    FOCUS("focus", "专注", "33160"),
    SLEEP("sleep", "睡前", "33164"),
    HOME("home", "宅家", "33165");

    companion object {
        fun fromId(id: String?): RadioMode = entries.firstOrNull { it.id == id } ?: RED_HEART
    }
}

/**
 * The card (19dp) and the picker (30dp) share one 100-unit drawing grid.
 * Keep paths, shaders and stroke styles out of the carousel's per-frame draw pass.
 */
@Composable
fun RadioModeIcon(
    mode: RadioMode,
    modifier: Modifier = Modifier.size(36.dp),
    cardHeader: Boolean = false
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val paint = remember(mode, dark, cardHeader) { stationArtwork(mode, dark, cardHeader) }
    // 19dp 小图标以实心红心为基准补偿留白。仅在固定槽内围绕中心缩放，面板沿用原图。
    val opticalScale = if (!cardHeader) 1f else when (mode) {
        RadioMode.RED_HEART -> 1.10f
        RadioMode.SPORT -> 1.12f
        RadioMode.HOME -> 1.10f
        RadioMode.HOT -> 1.08f
        RadioMode.TRIP -> 1.12f
        RadioMode.NICHE -> 1.22f
        RadioMode.FOCUS -> 1.15f
        RadioMode.SLEEP -> 1.10f
    }
    Spacer(modifier.drawBehind {
        val side = size.minDimension * opticalScale
        if (side <= 0f) return@drawBehind
        withTransform({
            translate((size.width - side) / 2f, (size.height - side) / 2f)
            scale(side / 100f, side / 100f, pivot = Offset.Zero)
        }) { paint() }
    })
}

private fun stationArtwork(mode: RadioMode, dark: Boolean, cardHeader: Boolean): DrawScope.() -> Unit {
    fun tint(color: Color) = if (dark) lerp(color, Color.White, 0.16f) else color
    fun wash(top: Color, base: Color) = Brush.linearGradient(
        listOf(tint(top), tint(base)), start = Offset(23f, 12f), end = Offset(74f, 88f)
    )
    when (mode) {
        RadioMode.RED_HEART -> {
            // One soft, short accent instead of glossy hotspots on both lobes and the rim.
            val heart = Path().apply {
                moveTo(50f, 88f)
                cubicTo(46f, 88f, 8f, 60f, 8f, 36f)
                cubicTo(8f, 22f, 18f, 12f, 32f, 12f)
                cubicTo(40f, 12f, 46f, 16f, 50f, 22f)
                cubicTo(54f, 16f, 60f, 12f, 68f, 12f)
                cubicTo(82f, 12f, 92f, 22f, 92f, 36f)
                cubicTo(92f, 60f, 54f, 88f, 50f, 88f)
                close()
            }
            val accent = Path().apply {
                moveTo(19f, 34f)
                cubicTo(20f, 28f, 24f, 23f, 31f, 23f)
            }
            val red = wash(Color(0xFFFF5266), Color(0xFFD91C3F))
            val stroke = Stroke(width = 4f, cap = StrokeCap.Round)
            return {
                drawPath(heart, red)
                drawPath(accent, Color(0x46FFFFFF), style = stroke)
            }
        }
        RadioMode.HOT -> {
            val flame = Path().apply {
                moveTo(48f, 7f)
                cubicTo(62f, 15f, 70f, 28f, 69f, 42f)
                cubicTo(74f, 39f, 77f, 33f, 78f, 29f)
                cubicTo(85f, 39f, 89f, 52f, 85f, 66f)
                cubicTo(81f, 83f, 67f, 93f, 49f, 93f)
                cubicTo(27f, 93f, 13f, 79f, 13f, 59f)
                cubicTo(13f, 46f, 20f, 37f, 28f, 30f)
                cubicTo(27f, 39f, 30f, 44f, 34f, 46f)
                cubicTo(32f, 33f, 49f, 23f, 45f, 9f)
                quadraticTo(45f, 5f, 48f, 7f)
                close()
            }
            val ember = Path().apply {
                moveTo(53f, 42f)
                cubicTo(52f, 56f, 67f, 59f, 67f, 71f)
                cubicTo(67f, 80f, 60f, 86f, 50f, 86f)
                cubicTo(40f, 86f, 33f, 80f, 33f, 70f)
                cubicTo(33f, 58f, 44f, 57f, 53f, 42f)
                close()
            }
            val heat = wash(Color(0xFFFF8424), Color(0xFFEA421A))
            return {
                drawPath(flame, heat)
                drawPath(ember, Color(0xFFFFDC77))
            }
        }
        RadioMode.SPORT -> {
            // All four basketball seams stay within the same tilted silhouette.
            val ball = Path().apply { addOval(Rect(11f, 11f, 89f, 89f)) }
            val seams = Path().apply {
                moveTo(50f, 7f); lineTo(50f, 93f)
                moveTo(7f, 50f); lineTo(93f, 50f)
                moveTo(16f, 22f)
                cubicTo(41f, 31f, 41f, 69f, 16f, 78f)
                moveTo(84f, 22f)
                cubicTo(59f, 31f, 59f, 69f, 84f, 78f)
            }
            val blue = wash(Color(0xFF459FFA), Color(0xFF2355D8))
            val stroke = Stroke(width = 5.2f)
            return {
                drawPath(ball, blue)
                clipPath(ball) {
                    withTransform({ rotate(-27f, Offset(50f, 50f)) }) {
                        drawPath(seams, Color(0xD4EDFCFF), style = stroke)
                    }
                }
            }
        }
        RadioMode.TRIP -> {
            // A folded paper plane: the crease also separates the wing from the tail.
            val plane = Path().apply {
                moveTo(10f, 41f)
                lineTo(84f, 10f)
                cubicTo(89f, 8f, 93f, 11f, 91f, 17f)
                lineTo(68f, 87f)
                quadraticTo(66f, 94f, 60f, 89f)
                lineTo(44f, 73f)
                lineTo(33f, 80f)
                quadraticTo(29f, 84f, 28f, 78f)
                lineTo(26f, 57f)
                lineTo(10f, 50f)
                quadraticTo(2f, 46f, 10f, 41f)
                close()
            }
            val fold = Path().apply {
                moveTo(26f, 57f)
                lineTo(76f, 25f)
                quadraticTo(78f, 24f, 77f, 26f)
                lineTo(38f, 63f)
                lineTo(28f, 78f)
                close()
            }
            val tail = Path().apply {
                moveTo(38f, 63f); lineTo(44f, 73f); lineTo(33f, 80f)
                quadraticTo(29f, 84f, 28f, 78f)
                close()
            }
            val sky = wash(Color(0xFF1CB7CA), Color(0xFF036DAA))
            return {
                drawPath(plane, sky)
                drawPath(fold, Color(0xFFC7F7FF))
                drawPath(tail, tint(Color(0xFF115492)))
            }
        }
        RadioMode.NICHE -> {
            val violet = wash(Color(0xFFAA75F5), Color(0xFF663BC5))
            val orbit = Stroke(width = 7f, cap = StrokeCap.Round)
            val start = Offset(5f, 36f)
            val span = Size(90f, 28f)
            val center = Offset(50f, 50f)
            val gold = tint(Color(0xFFF3A644))
            return {
                withTransform({ rotate(-29f, center) }) {
                    drawArc(gold, 180f, 180f, false, start, span, style = orbit)
                }
                drawCircle(violet, radius = if (cardHeader) 34f else 32f, center = center)
                withTransform({ rotate(-29f, center) }) {
                    drawArc(gold, 0f, 180f, false, start, span, style = orbit)
                }
                drawCircle(Color(0xC8F6DEFF), radius = 5.5f, center = Offset(40f, 36f))
            }
        }
        RadioMode.FOCUS -> {
            val headphones = Path().apply {
                moveTo(14f, 62f)
                lineTo(14f, 51f)
                cubicTo(14f, 1f, 86f, 1f, 86f, 51f)
                lineTo(86f, 62f)
            }
            // 耳机中空，小尺寸只放大轮廓还显轻，略加粗头梁、耳垫和波形。
            val band = Stroke(width = if (cardHeader) 12f else 10f, cap = StrokeCap.Round)
            val pads = wash(Color(0xFFF27995), Color(0xFFC43F85))
            val padSize = if (cardHeader) Size(23.5f, 40f) else Size(22f, 38f)
            val corner = CornerRadius(10f, 10f)
            val pulse = Path().apply {
                moveTo(40f, 56f); lineTo(40f, 65f)
                moveTo(50f, 48f); lineTo(50f, 73f)
                moveTo(60f, 56f); lineTo(60f, 65f)
            }
            val wave = Stroke(width = if (cardHeader) 6.4f else 5.6f, cap = StrokeCap.Round)
            val plum = tint(Color(0xFF984491))
            return {
                drawPath(headphones, plum, style = band)
                drawRoundRect(pads, Offset(8f, 47f), padSize, corner)
                drawRoundRect(pads, Offset(92f - padSize.width, 47f), padSize, corner)
                drawPath(pulse, plum, style = wave)
            }
        }
        RadioMode.SLEEP -> {
            val crescent = Path().apply {
                moveTo(46f, 11f)
                cubicTo(24f, 12f, 10f, 30f, 10f, 50f)
                cubicTo(10f, 73f, 27f, 90f, 50f, 90f)
                cubicTo(69f, 90f, 83f, 79f, 89f, 62f)
                quadraticTo(90f, 57f, 85f, 59f)
                cubicTo(56f, 69f, 33f, 42f, 49f, 15f)
                quadraticTo(52f, 10f, 46f, 11f)
                close()
            }
            val star = Path().apply {
                moveTo(71f, 11f)
                cubicTo(74f, 25f, 76f, 27f, 90f, 31f)
                cubicTo(76f, 34f, 74f, 37f, 71f, 50f)
                cubicTo(68f, 37f, 66f, 34f, 52f, 31f)
                cubicTo(66f, 27f, 68f, 25f, 71f, 11f)
                close()
            }
            val dusk = wash(Color(0xFF8586F7), Color(0xFF4446BF))
            val gold = tint(Color(0xFFF5AA32))
            return {
                drawPath(crescent, dusk)
                drawPath(star, gold)
            }
        }
        RadioMode.HOME -> {
            val cottage = Path().apply {
                moveTo(17f, 44f); lineTo(50f, 16f); lineTo(83f, 44f)
                lineTo(83f, 77f)
                quadraticTo(83f, 88f, 72f, 88f)
                lineTo(28f, 88f)
                quadraticTo(17f, 88f, 17f, 77f)
                close()
            }
            val roof = Path().apply {
                moveTo(12f, 48f); lineTo(44f, 18f)
                quadraticTo(50f, 12f, 56f, 18f)
                lineTo(88f, 48f)
            }
            val door = Path().apply {
                moveTo(39f, 88f); lineTo(39f, 67f)
                cubicTo(39f, 52f, 61f, 52f, 61f, 67f)
                lineTo(61f, 88f)
                close()
            }
            val roofStroke = Stroke(width = 11f, cap = StrokeCap.Round)
            val mint = wash(Color(0xFF2ABF93), Color(0xFF098363))
            val pine = tint(Color(0xFF076D61))
            return {
                drawPath(cottage, mint)
                drawPath(roof, pine, style = roofStroke)
                drawPath(door, Color(0xFFFFE19B))
            }
        }
    }
}
