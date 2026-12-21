package com.pocket.tune

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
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
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.components.softHorizontalEdges
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * 右上角可展开的消息输入框（三成员版）：点击下载按钮 → 从左到右依次长出
 * 消息框(最左) + 粘贴圆形按钮(中间) + 下载按钮(最右)；再点一下 → 缩回。
 *
 * 链接导入（用户 2026-10-16 要求）：展开状态下把链接/分享文案粘进来，再点下载按钮
 * 不再缩回，而是把内容交给 [onSubmit]（链接提取流程）；提取进行中重复点按会被忽略。
 *
 * 三个成员在折叠端保持与下载按钮相同的 50dp 几何尺寸和中心，避免成员在动画末尾
 * 变成零尺寸后退出合并组。折叠时隐藏成员跟随下载按钮拖动，避免原位残留玻璃；
 * 按压缩放交给 Liquify 处理，使成员轮廓和按钮内容保持同步。
 */
@Composable
fun GlassMessageInput(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    /** 提取流程是否正在跑（跑的时候下载键只做收起/展开，不再提交）。 */
    importWorking: Boolean = false,
    /** 点下载键且输入框有内容时回调（参数为输入框全文，提取端自己抠链接）。 */
    onSubmit: (String) -> Unit = {},
    /** 外部点击空白处的收起信号（每次自增都触发一次收起；0=不触发）。 */
    collapseSignal: Int = 0,
    onExpandedChange: (Boolean) -> Unit = {},
    onControlGesture: (Boolean) -> Unit = {}
) {
    // 默认收起：只有点击下载按钮才展开
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) { onExpandedChange(expanded) }
    DisposableEffect(Unit) {
        onDispose {
            onExpandedChange(false)
            onControlGesture(false)
        }
    }
    val memberGestureMarker = if (expanded) {
        Modifier.pointerInput(expanded) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onControlGesture(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onControlGesture(false)
                }
            }
        }
    } else {
        Modifier
    }
    val messageFieldState = rememberTextFieldState()
    val messageScrollState = rememberScrollState()
    var messageFieldFocused by remember { mutableStateOf(false) }
    val message = messageFieldState.text.toString()
    var clearMessageAfterCollapse by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        // Keep endpoint progress precise: a 0.01f spring visibility threshold used to snap the
        // 120dp member offset by about 1.2dp on the last frame.
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = 180f,
            visibilityThreshold = 0.0001f
        ),
        label = "messageInput"
    )
    // Geometry stays inside its endpoints; the spring cannot push members past the button or
    // briefly produce negative sizes at the collapsed end.
    val geometryProgress = progress.coerceIn(0f, 1f)
    // Fade both the hint and entered text before the shrinking field becomes too narrow.
    val hintProgress = ((geometryProgress - 0.55f) / 0.35f).coerceIn(0f, 1f)

    LaunchedEffect(clearMessageAfterCollapse) {
        if (clearMessageAfterCollapse) {
            // Clear as soon as the entered text is fully hidden. Keep observing if the user
            // reverses the animation before that point, so a later collapse still clears it.
            snapshotFlow { progress }.first { it <= 0.55f }
            messageFieldState.clearText()
            messageScrollState.scrollTo(0)
            clearMessageAfterCollapse = false
        }
    }

    // 2026-11-05 用户：下载键 / 粘贴圆的图标之前被改成几乎恒白，跟加号、搜索圆钮不一致。
    // 现在统一成同一支笔：与 GlassAddButton / GlassSearchInput 完全同一套 tint 公式
    // （浅目录深墨 0xFF2E2E2E，深目录浅灰 0xFFD6D6D6），不再按 UI 材质分支。
    val iconTint = if (LocalCatalogColors.current.isLight) Color(0xFF2E2E2E) else Color(0xFFD6D6D6)
    // ⚠️ 2026-10-22 修「右上角三个控件不跟 UI 材质走」：
    // 这里原来把整套效果写死成 `GlassMaterial.Regular`，于是在「我的 → 主题 → UI 材质」
    // 里切成液态玻璃/磨砂/原生模糊时，消息框 + 粘贴圆 + 下载键永远还是模糊玻璃那一档。
    // 改用 `rememberGlassEffects()`：效果栈直接取自 ProvideGlassMaterial 提供的当前材质
    // （也就是全 App 其它玻璃控件共用的那一份，带 380ms 过渡），不再有第二套写死的配方。
    val glassEffects = rememberGlassEffects()

    val density = LocalDensity.current
    val buttonSize = 50.dp        // 下载按钮 & 粘贴圆形按钮 的直径
    val expandedWidth = 150.dp
    val gap = 10.dp               // 三段之间的液态脖子间隙

    // offset 移动的是右边缘（CenterEnd 对齐，默认右边缘贴组右缘）。
    // 粘贴圆右边缘 = 组右 - (buttonSize + gap)
    // 消息框右边缘 = 粘贴圆左边缘 - gap = 组右 - (buttonSize + gap + buttonSize + gap)
    val msgCenterOffset = lerp(0.dp, -(buttonSize + gap + buttonSize + gap), geometryProgress)
    // 粘贴圆：右边缘 = 组右 - (buttonSize + gap)
    val circleCenterOffset = lerp(0.dp, -(buttonSize + gap), geometryProgress)
    // At rest all three shapes exactly overlap the download button. They remain registered in
    // the group throughout both directions of the animation.
    val msgWidth = lerp(buttonSize, expandedWidth, geometryProgress)
    val circleSize = buttonSize
    // Keep every visible member in the same group for the whole transition. The tiny floor is
    // visually zero, but avoids swapping between the group's shader and each button's shader.
    // Peak the blend while the shapes are separating; near either endpoint they overlap and need
    // almost no smoothing, otherwise repeated distance fields inflate into an oversized circle.
    val splitT = ((geometryProgress - 0.001f) / (0.95f - 0.001f)).coerceIn(0f, 1f)
    val mergeFloor = 0.002f
    val transitionMergeAmount = mergeFloor + (0.48f - mergeFloor) *
        kotlin.math.sin(splitT * Math.PI.toFloat())

    // Let Liquify stretch each member and its merged glass outline from the same touch state.
    val messageInteraction = rememberInteractiveHighlight()
    val pasteInteraction = rememberInteractiveHighlight()
    val downloadInteraction = rememberInteractiveHighlight()
    // The transition blend intentionally falls back near both endpoints so collapsed members
    // cannot swell into one oversized disk. When open, only a pull toward a neighbour restores
    // the blend; cap it close to the animation peak so distant controls do not fuse together.
    val horizontalPullPx = maxOf(
        messageInteraction.offset.x.coerceAtLeast(0f),
        kotlin.math.abs(pasteInteraction.offset.x),
        (-downloadInteraction.offset.x).coerceAtLeast(0f)
    )
    val pullStartPx = with(density) { 4.dp.toPx() }
    val pullFullPx = with(density) { 28.dp.toPx() }
    val pullProgress = ((horizontalPullPx - pullStartPx) / (pullFullPx - pullStartPx))
        .coerceIn(0f, 1f)
    val easedPull = pullProgress * pullProgress * (3f - 2f * pullProgress)
    val dragMergeAmount = 0.56f * easedPull
    val mergeAmount = maxOf(transitionMergeAmount, dragMergeAmount)
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(collapseSignal) {
        // 点屏幕空白处：展开的输入组收起（键盘/焦点一并清理，同点下载键收起的路径）。
        if (collapseSignal > 0 && expanded) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            clearMessageAfterCollapse = true
            expanded = false
        }
    }

    LiquidGlassGroup(
        backdrop = backdrop,
        modifier = modifier,
        effects = glassEffects,
        merge = mergeAmount,
        // 用户 2026-10-22：滚动淡出时控件周围会先浮出一圈阴影再慢慢消失，
        // 很脏 —— 直接关掉整组投影，玻璃只靠折射和高光立住。
        shadow = { null },
        contentAlignment = Alignment.CenterEnd
    ) {
        // 折叠态完全不注册多余成员，杜绝未展开时在下载按钮底下残留两个暗藏控件导致按压双层轮廓
        if (progress > 0.001f) {
            // ① 消息输入框成员（从下载按钮向左液态水滴拉伸分裂）
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            msgCenterOffset.toPx().roundToInt(),
                            0
                        )
                    }
                    .size(msgWidth, buttonSize)
                    .then(memberGestureMarker)
                    .liquify(
                        shape = Capsule(),
                        dragging = !messageFieldFocused,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        interaction = messageInteraction
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 25.dp, end = 18.dp)
                        .softHorizontalEdges(
                            edgeWidth = 6.dp,
                            blurRadius = 2.dp,
                            fadeLeft = messageScrollState.value > 0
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
                            state = messageFieldState,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (message.isEmpty()) 1f else hintProgress)
                                .onFocusChanged { messageFieldFocused = it.isFocused },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            scrollState = messageScrollState,
                            textStyle = TextStyle(
                                color = iconTint,
                                fontSize = 14.sp,
                                fontWeight = FontWeight(550),
                                fontFamily = FontFamily.Default
                            ),
                            cursorBrush = SolidColor(Color.Black),
                            decorator = { innerTextField ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (message.isEmpty()) {
                                        Text(
                                            "粘贴链接",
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

            // ② 粘贴圆形按钮成员（从下载按钮向左液态水滴拉伸分裂）
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            circleCenterOffset.toPx().roundToInt(),
                            0
                        )
                    }
                    .size(circleSize)
                    .then(memberGestureMarker)
                    .liquify(
                        shape = CircleShape,
                        dragging = true,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        interaction = pasteInteraction
                    )
                    .pointerInput(context, messageFieldState) {
                        detectTapGestures {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as? ClipboardManager
                            val copiedText = clipboard?.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                            if (!copiedText.isNullOrEmpty()) {
                                messageFieldState.edit {
                                    val insertAt = selection.min
                                    replace(insertAt, selection.max, copiedText)
                                    selection = TextRange(insertAt + copiedText.length)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    PasteIcon,
                    contentDescription = "粘贴剪贴板内容",
                    tint = iconTint,
                    modifier = Modifier.size(22.dp).alpha(progress)
                )
            }
        }

        // ③ 原始下载圆形按钮成员（严格锚定在原地）
        Box(
            modifier = Modifier
                .size(buttonSize)
                .then(memberGestureMarker)
                .liquify(
                    shape = CircleShape,
                    dragging = true,
                    stretching = false,
                    scaleOnPress = false,
                    interactiveHighlight = false,
                    highlightInGroup = false,
                    interaction = downloadInteraction
                )
                .pointerInput(expanded, importWorking) {
                    detectTapGestures {
                        // 注意：必须在这里实时读输入框内容（闭包里 capture 的 composition 值可能过期）
                        val currentText = messageFieldState.text.toString().trim()
                        when {
                            // 展开 + 有内容 + 不在提取中 → 提交链接（导入完成/失败由状态胶囊反馈）
                            expanded && !importWorking && currentText.isNotEmpty() -> {
                                keyboardController?.hide()
                                focusManager.clearFocus(force = true)
                                messageFieldState.clearText()
                                expanded = false
                                onSubmit(currentText)
                            }
                            expanded && importWorking && currentText.isNotEmpty() -> {
                                // 导入进行中又粘贴了新链接：保留输入框内容、不收起不清空，
                                // 只收键盘；等当前导入结束后再点一次即可提交。
                                // （之前会走到收起分支把这条链接静默清掉，用户以为提交了其实没提交。）
                                keyboardController?.hide()
                            }
                            expanded && importWorking && currentText.isEmpty() -> {
                                // 提取中且输入框为空：允许收起面板，不打断提取
                                keyboardController?.hide()
                                focusManager.clearFocus(force = true)
                                expanded = false
                            }
                            expanded -> {
                                // Closing the field also ends the editing session. Reopening starts
                                // blank and the IME cannot remain stranded on screen.
                                keyboardController?.hide()
                                focusManager.clearFocus(force = true)
                                clearMessageAfterCollapse = true
                                expanded = false
                            }
                            else -> expanded = true
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                DownloadIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
