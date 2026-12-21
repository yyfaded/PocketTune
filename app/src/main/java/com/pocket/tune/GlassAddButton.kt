package com.pocket.tune

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.layout.layout

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hakim.liquify.Backdrop
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.material.material
import com.hakim.liquify.shadow.Shadow
import com.kyant.shapes.Capsule
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.softHorizontalEdges
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class AddMenuStage {
    COLLAPSED,
    ACTION_BAR,
    CREATE_FORM
}

/**
 * 首页加号按钮与液态展开菜单：
 * - 点击加号 → 向左分裂出两枚胶囊：「创建歌单」+「视频提取」+ 右侧叉叉；
 * - 点击「视频提取」→ 跳转相册选视频提取封面与音频，再由歌单多选逻辑加入歌单；
 * - 点击「创建歌单」→ 中间「视频提取」胶囊向右吸回叉叉内，左胶囊向右顺滑展开为上下结构创建面板；
 * - 歌单名称输入框使用带直边耳角的圆角边框，输入文字后「创建歌单」字重与颜色平滑动画过渡并与之左对齐。
 */
@Composable
fun GlassAddButton(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    collapseSignal: Int = 0,
    panelTopOffset: Dp = 0.dp,
    enabled: Boolean = true,
    onExpandedChange: (Boolean) -> Unit = {},
    /** 链接/视频导入完成后的"多选加入歌单"模式：按钮不再展开菜单，而是变成确认勾。 */
    selectMode: Boolean = false,
    selectionCount: Int = 0,
    onConfirmSelection: () -> Unit = {},
    onCancelSelection: () -> Unit = {},
    reorderMode: Boolean = false,
    onConfirmReorder: () -> Unit = {},
    onConfirmControlGesture: (Boolean) -> Unit = {},
    /** 菜单或胶囊展开期间的手势标记：避免根拦截层把对胶囊的点按当成空白关闭。 */
    onMenuControlGesture: (Boolean) -> Unit = {},
    /** 从相册勾选视频后交给宿主导入提取封面与音画。 */
    onImportVideo: (Uri) -> Unit = {},
    /** During a home-page swipe, keep one glass body and crossfade only its glyph. */
    searchGlyphProgress: Float = 0f
) {
    var stage by remember { mutableStateOf(AddMenuStage.COLLAPSED) }
    val expanded = stage != AddMenuStage.COLLAPSED
    var nameText by remember { mutableStateOf("") }
    var selectedCoverUri by remember { mutableStateOf<Uri?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    var clearAfterCollapse by remember { mutableStateOf(false) }

    val buttonSize = 50.dp
    val capsuleWidth = 96.dp
    val actionGap = 10.dp
    val panelWidth = 176.dp
    val panelHeight = 280.dp
    val formGap = 16.dp

    val plusProgress by animateFloatAsState(
        targetValue = if (expanded || selectMode) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = if (expanded || selectMode) 207.36f else 259.2f,
            visibilityThreshold = 0.0001f
        ),
        label = "addPlusRotation"
    )
    val showConfirmSplit = selectMode && selectionCount > 0
    val confirmProgress by animateFloatAsState(
        targetValue = if (showConfirmSplit) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = if (showConfirmSplit) 200f else 260f,
            visibilityThreshold = 0.0001f
        ),
        label = "addConfirmSplit"
    )
    val midProgress by animateFloatAsState(
        targetValue = if (stage == AddMenuStage.ACTION_BAR) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = if (stage == AddMenuStage.ACTION_BAR) 200f else 280f,
            visibilityThreshold = 0.0001f
        ),
        label = "addMidCapsule"
    )
    val mainSpec = spring<Dp>(
        dampingRatio = 1f,
        stiffness = when (stage) {
            AddMenuStage.CREATE_FORM -> 207.36f
            AddMenuStage.ACTION_BAR -> 200f
            AddMenuStage.COLLAPSED -> 259.2f
        },
        visibilityThreshold = 0.01.dp
    )
    val mainOffsetX by animateDpAsState(
        targetValue = when (stage) {
            AddMenuStage.COLLAPSED -> 0.dp
            AddMenuStage.ACTION_BAR -> -(buttonSize + actionGap + capsuleWidth + actionGap)
            AddMenuStage.CREATE_FORM -> -(buttonSize + formGap)
        },
        animationSpec = mainSpec,
        label = "addMainX"
    )
    val mainOffsetY by animateDpAsState(
        targetValue = if (stage == AddMenuStage.CREATE_FORM) panelTopOffset else 0.dp,
        animationSpec = mainSpec,
        label = "addMainY"
    )
    val mainWidth by animateDpAsState(
        targetValue = when (stage) {
            AddMenuStage.COLLAPSED -> buttonSize
            AddMenuStage.ACTION_BAR -> capsuleWidth
            AddMenuStage.CREATE_FORM -> panelWidth
        },
        animationSpec = mainSpec,
        label = "addMainW"
    )
    val mainHeightState = animateDpAsState(
        targetValue = if (stage == AddMenuStage.CREATE_FORM) panelHeight else buttonSize,
        animationSpec = mainSpec,
        label = "addMainH"
    )
    val mainHeight = mainHeightState.value
    val mainCorner by animateDpAsState(
        targetValue = if (stage == AddMenuStage.CREATE_FORM) 20.dp else buttonSize / 2f,
        animationSpec = mainSpec,
        label = "addMainCorner"
    )

    val actionLabelAlpha by animateFloatAsState(
        targetValue = if (stage == AddMenuStage.ACTION_BAR) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (stage == AddMenuStage.ACTION_BAR) 180 else 110,
            delayMillis = if (stage == AddMenuStage.ACTION_BAR) 90 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "addActionLabelAlpha"
    )
    val formContentAlpha by animateFloatAsState(
        targetValue = if (stage == AddMenuStage.CREATE_FORM) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (stage == AddMenuStage.CREATE_FORM) 220 else 100,
            delayMillis = if (stage == AddMenuStage.CREATE_FORM) 110 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "addFormContentAlpha"
    )

    // 展开态立即同步给宿主，收缩时立刻释放全局拦截，避免关闭过程中动画/Snapshot 未落稳导致全屏点击锁死。
    LaunchedEffect(expanded) {
        onExpandedChange(expanded)
        Unit
    }

    DisposableEffect(Unit) {
        onDispose {
            onExpandedChange(false)
            onMenuControlGesture(false)
        }
    }
    DisposableEffect(expanded) {
        if (!expanded) onMenuControlGesture(false)
        onDispose { }
    }

    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    fun collapseToIdle(clearInput: Boolean = true) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        if (clearInput && (nameText.isNotEmpty() || selectedCoverUri != null)) {
            clearAfterCollapse = true
        }
        stage = AddMenuStage.COLLAPSED
    }

    // 点击空白处收起
    LaunchedEffect(collapseSignal) {
        if (collapseSignal > 0 && stage != AddMenuStage.COLLAPSED) {
            collapseToIdle()
        }
        Unit
    }

    // 参考 GlassMessageInput：收起动画过半后清空文字与所选封面
    LaunchedEffect(clearAfterCollapse) {
        if (clearAfterCollapse) {
            snapshotFlow { mainHeightState.value.value <= buttonSize.value + (panelHeight.value - buttonSize.value) * 0.55f }
                .first { it }
            nameText = ""
            selectedCoverUri = null
            clearAfterCollapse = false
        }
        Unit
    }

    // 进入"选歌单"或"排序"模式时，把可能已经展开的菜单收起来（语义互斥）。
    LaunchedEffect(selectMode, reorderMode) {
        if ((selectMode || reorderMode) && stage != AddMenuStage.COLLAPSED) {
            collapseToIdle()
        }
        Unit
    }

    // A page swipe changes the button's meaning. Do not carry an open menu
    // into the search page while its glass body is reused for the glyph swap.
    LaunchedEffect(searchGlyphProgress) {
        if (searchGlyphProgress > 0f && stage != AddMenuStage.COLLAPSED) {
            collapseToIdle()
        }
        Unit
    }

    val iconTint = if (LocalCatalogColors.current.isLight) Color(0xFF2E2E2E) else Color(0xFFD6D6D6)
    val activeTint = iconTint
    val readyToConfirm = reorderMode
    val glyphTransition = updateTransition(targetState = readyToConfirm, label = "addButtonGlyph")
    val plusGlyphAlpha by glyphTransition.animateFloat(
        transitionSpec = {
            if (targetState) tween(140, easing = FastOutLinearInEasing)
            else tween(200, easing = FastOutSlowInEasing)
        },
        label = "plusGlyphAlpha"
    ) { if (it) 0f else 1f }
    val plusGlyphScale by glyphTransition.animateFloat(
        transitionSpec = { tween(220, easing = FastOutSlowInEasing) },
        label = "plusGlyphScale"
    ) { if (it) 0.72f else 1f }
    val checkGlyphAlpha by glyphTransition.animateFloat(
        transitionSpec = {
            if (targetState) tween(200, easing = FastOutSlowInEasing)
            else tween(140, easing = FastOutLinearInEasing)
        },
        label = "checkGlyphAlpha"
    ) { if (it) 1f else 0f }
    val checkGlyphScale by glyphTransition.animateFloat(
        transitionSpec = { tween(220, easing = FastOutSlowInEasing) },
        label = "checkGlyphScale"
    ) { if (it) 1f else 0.72f }

    val midTravelX = lerp(0.dp, -(buttonSize + actionGap), midProgress.coerceIn(0f, 1f))
    val midWidth = lerp(buttonSize, capsuleWidth, midProgress.coerceIn(0f, 1f))
    val midVisible = stage == AddMenuStage.ACTION_BAR || midProgress > 0.001f
    val confirmTravelX = lerp(0.dp, -(buttonSize + actionGap), confirmProgress.coerceIn(0f, 1f))
    val confirmVisible = showConfirmSplit || confirmProgress > 0.001f
    val confirmGlyphAlpha = ((confirmProgress.coerceIn(0f, 1f) - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val mainVisible = stage != AddMenuStage.COLLAPSED ||
        abs(mainWidth.value - buttonSize.value) > 0.05f ||
        abs(mainHeightState.value.value - buttonSize.value) > 0.05f ||
        abs(mainOffsetX.value) > 0.05f

    val actionSplitT = ((midProgress.coerceIn(0f, 1f) - 0.001f) / (0.95f - 0.001f)).coerceIn(0f, 1f)
    val confirmSplitT = ((confirmProgress.coerceIn(0f, 1f) - 0.001f) / (0.95f - 0.001f)).coerceIn(0f, 1f)
    val mainSplitFraction = ((abs(mainWidth.value - buttonSize.value) /
        (panelWidth.value - buttonSize.value).coerceAtLeast(1f))).coerceIn(0f, 1f)
    val mainSplitT = ((mainSplitFraction - 0.001f) / (0.999f - 0.001f)).coerceIn(0f, 1f)
    val mergeFloor = 0.002f
    val transitionMergeAmount = mergeFloor + (0.48f - mergeFloor) * maxOf(
        sin(actionSplitT * Math.PI.toFloat()),
        sin(confirmSplitT * Math.PI.toFloat()),
        if (stage == AddMenuStage.CREATE_FORM || mainHeight > buttonSize + 4.dp) sin(mainSplitT * Math.PI.toFloat()) else 0f
    )

    val glassMaterial = LocalGlassMaterial.current
    val glassEffects = remember(glassMaterial) {
        val e: BackdropEffectScope.() -> Unit = { material(glassMaterial) }
        e
    }

    val panelInteraction = rememberInteractiveHighlight()
    val midInteraction = rememberInteractiveHighlight()
    val confirmInteraction = rememberInteractiveHighlight()
    val buttonInteraction = rememberInteractiveHighlight()
    val horizontalPullPx = maxOf(
        panelInteraction.offset.x.coerceAtLeast(0f),
        abs(midInteraction.offset.x),
        confirmInteraction.offset.x.coerceAtLeast(0f),
        (-buttonInteraction.offset.x).coerceAtLeast(0f)
    )
    val pullStartPx = with(density) { 4.dp.toPx() }
    val pullFullPx = with(density) { 40.dp.toPx() }
    val pullProgress = ((horizontalPullPx - pullStartPx) / (pullFullPx - pullStartPx))
        .coerceIn(0f, 1f)
    val easedPull = pullProgress * pullProgress * (3f - 2f * pullProgress)
    val dragMergeAmount = 0.62f * easedPull
    val mergeAmount = maxOf(transitionMergeAmount, dragMergeAmount)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedCoverUri = uri
        }
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportVideo(uri)
        }
    }

    fun submitCreate() {
        val validName = nameText.trim()
        if (validName.isNotEmpty() && !isCreating) {
            scope.launch {
                isCreating = true
                try {
                    app?.repository?.createPlaylistWithCover(validName, selectedCoverUri)
                    nameText = ""
                    selectedCoverUri = null
                    collapseToIdle(clearInput = false)
                } catch (_: Exception) {
                } finally {
                    isCreating = false
                }
            }
        }
    }

    val menuGestureMarker = if (expanded) {
        Modifier.pointerInput(expanded) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onMenuControlGesture(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onMenuControlGesture(false)
                }
            }
        }
    } else Modifier

    val confirmActive = selectMode || reorderMode
    DisposableEffect(confirmActive) {
        if (!confirmActive) onConfirmControlGesture(false)
        onDispose { onConfirmControlGesture(false) }
    }
    val confirmGestureMarker = if (confirmActive) {
        Modifier.pointerInput(confirmActive) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onConfirmControlGesture(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onConfirmControlGesture(false)
                }
            }
        }
    } else Modifier

    LiquidGlassGroup(
        modifier = modifier,
        backdrop = backdrop,
        effects = glassEffects,
        merge = mergeAmount,
        // 滚动淡出时避免阴影层残留正方形脏线框，玻璃纯靠折射和高光立住
        shadow = { null },
        contentAlignment = Alignment.TopEnd
    ) {
        // ① 主形变胶囊：「创建歌单」胶囊 ↔ 创建歌单大卡片面板
        if (mainVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            mainOffsetX.toPx().roundToInt(),
                            mainOffsetY.toPx().roundToInt()
                        )
                    }
                    .size(mainWidth, mainHeight)
                    .then(menuGestureMarker)
                    .liquify(
                        shape = RoundedCornerShape(mainCorner),
                        dragging = true,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        shadow = null,
                        interaction = panelInteraction
                    )
                    .then(
                        if (stage == AddMenuStage.ACTION_BAR) {
                            Modifier.pointerInput(stage) {
                                detectTapGestures {
                                    stage = AddMenuStage.CREATE_FORM
                                }
                            }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (actionLabelAlpha > 0.01f && formContentAlpha < 0.5f) {
                    Text(
                        text = "创建歌单",
                        color = iconTint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight(550),
                        fontFamily = aospCjkFontFamily(),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.alpha(actionLabelAlpha * (1f - formContentAlpha))
                    )
                }
                if (formContentAlpha > 0.01f && mainHeight > 120.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(formContentAlpha)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // ① 最上：音乐封面（148dp × 148dp，与输入框同宽对齐，圆角 16dp，默认封面/点击相册自选）
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            CoverImage(
                                path = selectedCoverUri?.toString(),
                                corner = 16.dp,
                                modifier = Modifier.fillMaxSize(),
                                noteSize = 32.dp
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "更换封面",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // ② 中间：歌单名称输入框（带直边耳角的平滑开槽边框）
                        val isLight = LocalCatalogColors.current.isLight
                        PlaylistNameInputField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            onSubmit = { submitCreate() },
                            isLight = isLight
                        )

                        // ③ 最下：创建歌单（与上方「歌单名称」左对齐；输入后字重与颜色平滑动画变粗变黑/白）
                        val unselectedTabGray = if (isLight) Color(0xFF6E6E6E) else Color(0xFFC4C4C4)
                        val selectedColor = if (isLight) Color.Black else Color.White
                        val canCreate = nameText.isNotBlank() && !isCreating
                        val createLabelProgress by animateFloatAsState(
                            targetValue = if (canCreate) 1f else 0f,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                            label = "createPlaylistProgress"
                        )
                        val btnTextColor = lerp(unselectedTabGray, selectedColor, createLabelProgress)
                        val actionLabel = if (isCreating) "创建中…" else "创建歌单"

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled = canCreate,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    submitCreate()
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier.padding(start = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (createLabelProgress < 0.999f) {
                                    Text(
                                        text = actionLabel,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = btnTextColor,
                                        fontFamily = aospCjkFontFamily(),
                                        modifier = Modifier.alpha((1f - createLabelProgress).coerceIn(0f, 1f))
                                    )
                                }
                                if (createLabelProgress > 0.001f) {
                                    Text(
                                        text = actionLabel,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = btnTextColor,
                                        fontFamily = aospCjkFontFamily(),
                                        modifier = Modifier.alpha(createLabelProgress.coerceIn(0f, 1f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ② 中间胶囊：「视频提取」（点「创建歌单」时向右原样缩回叉叉圆内）
        if (midVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(midTravelX.toPx().roundToInt(), 0)
                    }
                    .size(midWidth, buttonSize)
                    .then(menuGestureMarker)
                    .liquify(
                        shape = Capsule(),
                        dragging = true,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        shadow = null,
                        interaction = midInteraction
                    )
                    .then(
                        if (stage == AddMenuStage.ACTION_BAR) {
                            Modifier.pointerInput(stage) {
                                detectTapGestures {
                                    collapseToIdle()
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (actionLabelAlpha > 0.01f) {
                    Text(
                        text = "视频提取",
                        color = iconTint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight(550),
                        fontFamily = aospCjkFontFamily(),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.alpha(actionLabelAlpha)
                    )
                }
            }
        }

        // ②-b 多选歌单模式选中歌单后，从右侧叉叉分身向左伸出圆形确认勾
        if (confirmVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(confirmTravelX.toPx().roundToInt(), 0) }
                    .size(buttonSize)
                    .then(confirmGestureMarker)
                    .liquify(
                        shape = CircleShape,
                        dragging = true,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        shadow = null,
                        interaction = confirmInteraction
                    )
                    .pointerInput(selectMode, selectionCount) {
                        if (selectMode && selectionCount > 0) {
                            detectTapGestures { onConfirmSelection() }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "确认加入歌单",
                    tint = activeTint,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            alpha = confirmGlyphAlpha * (1f - searchGlyphProgress)
                            val s = 0.72f + 0.28f * confirmGlyphAlpha
                            scaleX = s
                            scaleY = s
                        }
                )
            }
        }

        // ③ 原始加号圆钮：严格锚定在原地，原地逆时针旋转 45° 变叉叉（多选模式下点击取消加入并退出晃动）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(buttonSize)
                .then(menuGestureMarker)
                .then(confirmGestureMarker)
                .liquify(
                    shape = CircleShape,
                    dragging = true,
                    stretching = false,
                    scaleOnPress = false,
                    interactiveHighlight = false,
                    highlightInGroup = false,
                    shadow = null,
                    interaction = buttonInteraction
                )
                .pointerInput(stage, enabled, selectMode, reorderMode) {
                    if (enabled) {
                        detectTapGestures {
                            when {
                                selectMode -> onCancelSelection()
                                reorderMode -> onConfirmReorder()
                                stage == AddMenuStage.COLLAPSED -> stage = AddMenuStage.ACTION_BAR
                                else -> collapseToIdle()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PlusIcon,
                contentDescription = when {
                    reorderMode -> "完成排序"
                    selectMode -> "取消添加歌单"
                    expanded -> "关闭"
                    else -> "新建或导入"
                },
                tint = activeTint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        alpha = plusGlyphAlpha * (1f - searchGlyphProgress)
                        scaleX = plusGlyphScale
                        scaleY = plusGlyphScale
                        rotationZ = if (reorderMode) 0f else -45f * plusProgress
                    }
            )
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "完成排序",
                tint = activeTint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        alpha = checkGlyphAlpha * (1f - searchGlyphProgress)
                        scaleX = checkGlyphScale
                        scaleY = checkGlyphScale
                    }
            )
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = activeTint,
                modifier = Modifier.size(22.dp).graphicsLayer { alpha = searchGlyphProgress }
            )
        }
    }
}

/**
 * 歌单名称定制输入框：
 * - 边框粗细恒定 1.2dp（聚焦时不增粗，仅平滑变黑/变白）；
 * - 顶部开槽随着标签上浮平滑展开/收拢，无突兀跳变与黑线穿透；
 * - 标签"歌单名称"上浮过程中字体从 13sp 平滑缩放至 10.5sp，颜色逐渐由未选中灰平滑变黑/白；
 * - 输入文字基于 BasicTextField 严格垂直绝对居中；
 * - 超长文字支持水平柔化遮罩边缘。
 */
@Composable
private fun PlaylistNameInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    isLight: Boolean = true
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val hasText = value.isNotEmpty()
    val isFloating = isFocused || hasText

    val floatProgress by animateFloatAsState(
        targetValue = if (isFloating) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 300f
        ),
        label = "labelFloat"
    )

    val labelColorUnfocused = if (isLight) Color(0xFF757575) else Color(0xFFAAAAAA)
    val labelColorFocused = if (isLight) Color.Black else Color.White
    val currentLabelColor = lerp(labelColorUnfocused, labelColorFocused, floatProgress)

    val borderColorUnfocused = if (isLight) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.45f)
    val borderColorFocused = if (isLight) Color.Black else Color.White
    val currentBorderColor = lerp(borderColorUnfocused, borderColorFocused, floatProgress)

    val strokeWidthDp = 1.2.dp
    val heightDp = 46.dp
    val cornerRadiusDp = 12.dp
    val floatingLabelStart = 14.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
    ) {
        // 自定义绘制开槽边框（带直边耳角，线条恒定 1.2dp，文字与缺口平滑渐变）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidthDp.toPx()
            val w = size.width
            val h = size.height
            val inset = strokePx / 2f
            val rPx = minOf(cornerRadiusDp.toPx(), minOf(w, h) / 2f - inset).coerceAtLeast(0f)
            val left = inset
            val top = inset
            val right = w - inset
            val bottom = h - inset

            // Keep the floating label and its gap on the straight portion above the rounded corner.
            val gapCenterPx = (floatingLabelStart + 21.dp).toPx()
            val fullHalfGapPx = 23.dp.toPx()
            val currentHalfGapPx = fullHalfGapPx * floatProgress

            val gapLeftPx = (gapCenterPx - currentHalfGapPx).coerceAtLeast(left + rPx)
            val gapRightPx = (gapCenterPx + currentHalfGapPx).coerceAtMost(right - rPx)

            val path = Path().apply {
                moveTo(gapRightPx, top)
                lineTo(right - rPx, top)
                arcTo(
                    rect = Rect(right - 2 * rPx, top, right, top + 2 * rPx),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(right, bottom - rPx)
                arcTo(
                    rect = Rect(right - 2 * rPx, bottom - 2 * rPx, right, bottom),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(left + rPx, bottom)
                arcTo(
                    rect = Rect(left, bottom - 2 * rPx, left + 2 * rPx, bottom),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(left, top + rPx)
                arcTo(
                    rect = Rect(left, top, left + 2 * rPx, top + 2 * rPx),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(gapLeftPx, top)
            }

            drawPath(
                path = path,
                color = currentBorderColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round
                )
            )
        }

        // 浮动标签 "歌单名称"：未聚焦时在 46dp 外框中绝对几何居中，聚焦/有内容时平滑上浮到左上角开槽处
        // 上浮过程中字体平滑缩放 13sp -> 10.5sp，颜色逐渐变黑
        val labelCenter = lerp(heightDp / 2, strokeWidthDp / 2, floatProgress) - 1.dp
        val labelFontSizeSp = 13.sp * (1f - 0.18f * floatProgress)

        Text(
            text = "歌单名称",
            color = currentLabelColor,
            fontSize = labelFontSizeSp,
            fontFamily = aospCjkFontFamily(),
            fontWeight = FontWeight.Normal,
            modifier = Modifier.offset(x = lerp(14.dp, floatingLabelStart, floatProgress)).layout { measurable, constraints ->
                val label = measurable.measure(constraints)
                layout(label.width, label.height) {
                    label.placeRelative(0, (labelCenter.toPx() - label.height / 2f).roundToInt())
                }
            }
        )

        // 真实文本输入区（BasicTextField）：垂直严格绝对居中
        val currentSelectionColors = LocalTextSelectionColors.current
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = if (isLight) Color.Black else Color.White,
                backgroundColor = (if (isLight) Color.Black else Color.White).copy(alpha = 0.25f)
            )
        ) {
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= 20) onValueChange(it) },
                singleLine = true,
                textStyle = TextStyle(
                    color = if (isLight) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = aospCjkFontFamily()
                ),
                cursorBrush = SolidColor(if (isLight) Color.Black else Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSubmit()
                }),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused },
                decorationBox = { innerTextField ->
                    // 淡化带往两侧移：外层贴边 4dp 处放置 6dp 宽淡化带，关闭左侧静态淡化；
                    // 内部输入文字从 14dp 起始，彻底消除对首字和尾字的任何遮挡。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp)
                            .softHorizontalEdges(
                                edgeWidth = 6.dp,
                                blurRadius = 2.dp,
                                fadeLeft = false
                            ),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            innerTextField()
                        }
                    }
                }
            )
        }
    }
}

