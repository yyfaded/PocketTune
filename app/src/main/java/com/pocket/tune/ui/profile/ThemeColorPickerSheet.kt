package com.pocket.tune.ui.profile

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.utilities.Hct
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pocket.tune.R
import com.pocket.tune.ui.home.RegisterProfileScrollTarget
import kotlin.math.roundToInt

/** The three pickers follow FlClash's Palette in lib/widgets/palette.dart. */
@Composable
internal fun ThemeColorPickerSheet(
    initialColor: Color,
    statusBar: Dp,
    navigationBar: Dp,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    zIndex: Float = 110f
) {
    var colorArgb by rememberSaveable { mutableIntStateOf(initialColor.toArgb()) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var hexInput by rememberSaveable { mutableStateOf("%06X".format(colorArgb and 0xFFFFFF)) }
    val selectedArgb = colorArgb
    val color = Color(selectedArgb)
    fun pickColor(picked: Color) {
        colorArgb = picked.toArgb()
        hexInput = "%06X".format(colorArgb and 0xFFFFFF)
    }

    val sheetListState = rememberLazyListState()
    RegisterProfileScrollTarget(sheetListState, active = true)
    MusicIslandSettingsDrawer(
        title = stringResource(R.string.theme_custom_color),
        statusBar = statusBar,
        navigationBar = navigationBar,
        listState = sheetListState,
        onDismiss = onDismiss,
        headerConfirmation = stringResource(R.string.theme_color_confirm) to { onConfirm(selectedArgb) },
        zIndex = zIndex
    ) {
        item("colorValue") {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(color))
                Spacer(Modifier.width(16.dp))
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val next = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                        hexInput = next
                        if (next.length == 6) next.toIntOrNull(16)?.let { colorArgb = 0xFF000000.toInt() or it }
                    },
                    modifier = Modifier.weight(1f),
                    prefix = { Text("#") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    label = { Text("HEX") }
                )
            }
        }
        item("colorModes") {
            SettingsSegmentedControl(
                labels = listOf(R.string.theme_color_grid, R.string.theme_color_spectrum, R.string.theme_color_sliders),
                selectedIndex = mode,
                onSelect = { mode = it },
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        }
        item("colorPicker") {
            AnimatedContent(
                targetState = mode,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    (fadeIn(tween(180, delayMillis = 65)) togetherWith fadeOut(tween(130)))
                        .using(SizeTransform { _, _ -> tween(250, easing = FastOutSlowInEasing) })
                },
                label = "themeColorPickerMode"
            ) { panel ->
                val onPick: (Color) -> Unit = { if (panel == mode) pickColor(it) }
                when (panel) {
                    0 -> ColorGrid(color, onPick)
                    1 -> ColorSpectrum(color, onPick)
                    else -> ColorSliders(color, onPick)
                }
            }
        }
    }
}

private val gridHues = floatArrayOf(230f, 262f, 285f, 310f, 340f, 20f,
    40f, 60f, 80f, 100f, 120f, 145f)
private val gridTones = floatArrayOf(25f, 33f, 41f, 49f, 57f, 65f, 73f, 81f, 89f)
private val gridColors = List(10) { row ->
    List(12) { col ->
        if (row == 0) {
            Color(Hct.from(0.0, 0.0, 100.0 - col * 100.0 / 11.0).toInt())
        } else {
            Color(Hct.from(gridHues[col].toDouble(), 200.0, gridTones[row - 1].toDouble()).toInt())
        }
    }
}

private fun gridColor(row: Int, col: Int): Color = gridColors[row][col]

@Composable
private fun ColorGrid(selected: Color, onPick: (Color) -> Unit) {
    val currentPick by rememberUpdatedState(onPick)
    Canvas(Modifier.fillMaxWidth().aspectRatio(12f / 10f)
        .clip(RoundedCornerShape(12.dp))
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                fun pick(position: Offset) {
                    val col = (position.x / size.width * 12).toInt().coerceIn(0, 11)
                    val row = (position.y / size.height * 10).toInt().coerceIn(0, 9)
                    currentPick(gridColor(row, col))
                }
                pick(down.position)
                do {
                    val event = awaitPointerEvent()
                    event.changes.firstOrNull { it.pressed }?.let { pick(it.position); it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }) {
        val cellWidth = size.width / 12f
        val cellHeight = size.height / 10f
        for (row in 0 until 10) for (col in 0 until 12) {
            val tile = gridColor(row, col)
            drawRect(tile, topLeft = Offset(col * cellWidth, row * cellHeight),
                size = androidx.compose.ui.geometry.Size(cellWidth + 0.5f, cellHeight + 0.5f))
            if (tile == selected) {
                drawRect(if (tile.red + tile.green + tile.blue < 1.5f) Color.White else Color.Black,
                    topLeft = Offset(col * cellWidth + 2.dp.toPx(), row * cellHeight + 2.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(cellWidth - 4.dp.toPx(), cellHeight - 4.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun ColorSpectrum(selected: Color, onPick: (Color) -> Unit) {
    val currentPick by rememberUpdatedState(onPick)
    val hsl = remember(selected) {
        FloatArray(3).also {
            val argb = selected.toArgb()
            ColorUtils.RGBToHSL(AndroidColor.red(argb), AndroidColor.green(argb), AndroidColor.blue(argb), it)
        }
    }
    val selectedPoint = Offset(hsl[0] / 360f, 1f - hsl[2])
    var marker by remember { mutableStateOf(selectedPoint) }
    var lastPicked by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(selectedPoint, selected) {
        if (selected != lastPicked) marker = selectedPoint
    }
    val hues = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
        Color(ColorUtils.HSLToColor(floatArrayOf(it % 360f, 1f, 0.5f)))
    }
    Canvas(Modifier.fillMaxWidth().aspectRatio(6f / 5f)
        .clip(RoundedCornerShape(12.dp))
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                fun pick(position: Offset) {
                    val x = (position.x / size.width).coerceIn(0f, 0.9999f)
                    val y = (position.y / size.height).coerceIn(0f, 1f)
                    marker = Offset(x, y)
                    val picked = Color(ColorUtils.HSLToColor(floatArrayOf(x * 360f, 1f, 1f - y)))
                    lastPicked = picked
                    currentPick(picked)
                }
                pick(down.position)
                do {
                    val event = awaitPointerEvent()
                    event.changes.firstOrNull { it.pressed }?.let { pick(it.position); it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }) {
        drawRect(Brush.horizontalGradient(hues))
        drawRect(Brush.verticalGradient(0f to Color.White, 0.5f to Color.Transparent,
            0.5001f to Color.Transparent, 1f to Color.Black))
        drawCircle(Color.White, radius = 13.dp.toPx(),
            center = Offset(marker.x * size.width, marker.y * size.height),
            style = Stroke(width = 3.dp.toPx()))
        drawCircle(Color.Black.copy(alpha = 0.45f), radius = 15.dp.toPx(),
            center = Offset(marker.x * size.width, marker.y * size.height),
            style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
private fun ColorSliders(color: Color, onPick: (Color) -> Unit) {
    val hsv = remember(color) { FloatArray(3).also { AndroidColor.colorToHSV(color.toArgb(), it) } }
    fun set(component: Int, value: Float) {
        val next = hsv.copyOf()
        next[component] = value
        onPick(Color(AndroidColor.HSVToColor(next)))
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${stringResource(R.string.theme_color_hue)}  ${hsv[0].roundToInt()}°", fontWeight = FontWeight(550))
        GradientColorSlider(
            value = hsv[0] / 360f,
            colors = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
                Color(AndroidColor.HSVToColor(floatArrayOf(it % 360f, 1f, 1f)))
            },
            onValueChange = { set(0, it * 360f) }
        )
        Text("${stringResource(R.string.theme_color_saturation)}  ${(hsv[1] * 100).roundToInt()}%", fontWeight = FontWeight(550))
        GradientColorSlider(
            value = hsv[1],
            colors = listOf(Color(AndroidColor.HSVToColor(floatArrayOf(hsv[0], 0f, hsv[2]))), color),
            onValueChange = { set(1, it) }
        )
        Text("${stringResource(R.string.theme_color_brightness)}  ${(hsv[2] * 100).roundToInt()}%", fontWeight = FontWeight(550))
        GradientColorSlider(
            value = hsv[2],
            colors = listOf(Color.Black, Color(AndroidColor.HSVToColor(floatArrayOf(hsv[0], hsv[1], 1f)))),
            onValueChange = { set(2, it) }
        )
    }
}

@Composable
private fun GradientColorSlider(
    value: Float,
    colors: List<Color>,
    onValueChange: (Float) -> Unit
) {
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val trackBrush = remember(colors, isLtr) {
        Brush.horizontalGradient(if (isLtr) colors else colors.asReversed())
    }
    SettingsLiquidSlider(
        value = value,
        range = 0f..1f,
        onValueChange = onValueChange,
        trackBrush = trackBrush,
        surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    )
}
