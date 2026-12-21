package com.pocket.tune

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.rememberGlassEffects
import com.pocket.tune.ui.components.softHorizontalEdges
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 「为你推荐」页右边的搜索入口。
 *
 * 用户 2026-10-22：滑到后两页时，右边那个加号要交叉淡化成一个搜索按钮；点搜索按钮
 * 会像右上角的「粘贴链接」一样往左长出一段胶囊输入框（提示「搜索歌曲」），
 * 输入后回车/再点按钮提交，整页内容按关键字过滤。
 *
 * 几何与 [GlassMessageInput] 完全同一套：50dp 圆钮、150dp 胶囊、10dp 间隙、
 * 同一个 spring(180, 1f) 与液化合并量，所以两个控件的手感一致。
 */
@Composable
fun GlassSearchInput(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索歌曲",
    onSubmit: (String) -> Unit = {},
    collapseSignal: Int = 0,
    /** 已经提交了关键字：圆钮从放大镜淡入淡出成「叉叉」，点一下退出搜索。 */
    searchActive: Boolean = false,
    onClear: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val fieldState = rememberTextFieldState()
    val scrollState = rememberScrollState()
    var fieldFocused by remember { mutableStateOf(false) }
    val text = fieldState.text.toString()
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = 180f,
            visibilityThreshold = 0.0001f
        ),
        label = "searchInput"
    )
    val geometryProgress = progress.coerceIn(0f, 1f)
    val hintProgress = ((geometryProgress - 0.55f) / 0.35f).coerceIn(0f, 1f)

    val iconTint = if (LocalCatalogColors.current.isLight) Color(0xFF2E2E2E) else Color(0xFFD6D6D6)
    val glassEffects = rememberGlassEffects()
    val density = LocalDensity.current
    val buttonSize = 50.dp
    val expandedWidth = 150.dp
    val gap = 10.dp

    val fieldOffset = lerp(0.dp, -(buttonSize + gap), geometryProgress)
    val fieldWidth = lerp(buttonSize, expandedWidth, geometryProgress)
    val splitT = ((geometryProgress - 0.001f) / (0.95f - 0.001f)).coerceIn(0f, 1f)
    val mergeFloor = 0.002f
    val transitionMergeAmount = mergeFloor + (0.48f - mergeFloor) * sin(splitT * Math.PI.toFloat())

    val fieldInteraction = rememberInteractiveHighlight()
    val buttonInteraction = rememberInteractiveHighlight()
    val horizontalPullPx = maxOf(
        fieldInteraction.offset.x.coerceAtLeast(0f),
        (-buttonInteraction.offset.x).coerceAtLeast(0f)
    )
    val pullStartPx = with(density) { 4.dp.toPx() }
    val pullFullPx = with(density) { 28.dp.toPx() }
    val pullProgress = ((horizontalPullPx - pullStartPx) / (pullFullPx - pullStartPx))
        .coerceIn(0f, 1f)
    val easedPull = pullProgress * pullProgress * (3f - 2f * pullProgress)
    val mergeAmount = maxOf(transitionMergeAmount, 0.56f * easedPull)

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    fun collapse(clear: Boolean) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        if (clear) {
            fieldState.clearText()
            scope.launch { scrollState.scrollTo(0) }
        }
        expanded = false
    }

    fun submit() {
        val query = fieldState.text.toString().trim()
        if (query.isNotEmpty()) {
            onSubmit(query)
            collapse(clear = true)
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            // 展开后自动聚焦、弹键盘，用户不用再点一下输入框
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(collapseSignal) {
        if (collapseSignal > 0 && expanded) collapse(clear = true)
    }

    LiquidGlassGroup(
        backdrop = backdrop,
        modifier = modifier,
        effects = glassEffects,
        merge = mergeAmount,
        shadow = { null },
        contentAlignment = Alignment.CenterEnd
    ) {
        if (progress > 0.001f) {
            // ① 搜索输入胶囊（从圆钮向左液态分裂）
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(fieldOffset.toPx().roundToInt(), 0)
                    }
                    .size(fieldWidth, buttonSize)
                    .liquify(
                        shape = Capsule(),
                        dragging = !fieldFocused,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        interaction = fieldInteraction
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 22.dp, end = 16.dp)
                        .softHorizontalEdges(
                            edgeWidth = 6.dp,
                            blurRadius = 2.dp,
                            fadeLeft = scrollState.value > 0
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val currentSelectionColors = LocalTextSelectionColors.current
                    CompositionLocalProvider(
                        LocalTextSelectionColors provides TextSelectionColors(
                            handleColor = Color.Black,
                            backgroundColor = currentSelectionColors.backgroundColor
                        )
                    ) {
                        BasicTextField(
                            state = fieldState,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (text.isEmpty()) 1f else hintProgress)
                                .focusRequester(focusRequester)
                                .onFocusChanged { fieldFocused = it.isFocused },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            scrollState = scrollState,
                            textStyle = TextStyle(
                                color = iconTint,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Default
                            ),
                            cursorBrush = SolidColor(Color.Black),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            onKeyboardAction = KeyboardActionHandler { submit() },
                            decorator = { innerTextField ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (text.isEmpty()) {
                                        Text(
                                            placeholder,
                                            modifier = Modifier.alpha(hintProgress),
                                            color = iconTint.copy(alpha = 0.45f),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight(550),
                                            fontFamily = aospCjkFontFamily(),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }
            }
        }

        // ② 搜索圆钮（锚定在原地，展开/收起与提交都在这里）
        Box(
            modifier = Modifier
                .size(buttonSize)
                .liquify(
                    shape = CircleShape,
                    dragging = true,
                    stretching = false,
                    scaleOnPress = false,
                    interactiveHighlight = false,
                    highlightInGroup = false,
                    interaction = buttonInteraction
                )
                .pointerInput(expanded, searchActive) {
                    detectTapGestures {
                        when {
                            expanded && fieldState.text.toString().isNotBlank() -> submit()
                            expanded -> collapse(clear = true)
                            // 已经在搜索结果里：叉叉 → 清空关键字、回到「为你推荐」。
                            searchActive -> {
                                collapse(clear = true)
                                onClear()
                            }
                            else -> expanded = true
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // 用户 2026-10-24：展开、还没输入时应该是「叉叉」，输入了文字才回到放大镜；
            // 两个图形之间做淡出淡入，不要硬切。
            val closeAlpha by animateFloatAsState(
                targetValue = if (searchActive || (expanded && fieldState.text.isBlank())) 1f else 0f,
                animationSpec = tween(160),
                label = "searchGlyphSwap"
            )
            Box(Modifier.size(22.dp)) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = placeholder,
                    tint = iconTint,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { alpha = 1f - closeAlpha }
                )
                // 用户 2026-10-25（修正）：清除叉 = 加号按钮同款 PlusIcon **固定旋转 45°** 的叉，
                // 只随 closeAlpha 淡入淡出，没有旋转动画 —— 45° 旋转是加号按钮自己的
                // 点击动作，这里只需要那个叉的形状。
                Icon(
                    PlusIcon,
                    contentDescription = "退出搜索",
                    tint = iconTint,
                    modifier = Modifier
                        .size(22.dp)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            alpha = closeAlpha
                            rotationZ = -45f
                        }
                )
            }
        }
    }
}
