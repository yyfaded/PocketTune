package com.pocket.tune.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import android.os.Build
import android.graphics.BlurMaskFilter
import android.graphics.Paint as FrameworkPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.pocket.tune.ui.navigation.suppressDockScrollCollapse
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.liquify
import com.pocket.tune.R
import com.pocket.tune.ui.profile.FlClashPopupMotion
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

// FlClash lib/ui/popup.dart: withDurationAndBounce(420ms, .15) / (340ms, 0).
// Flutter converts duration to stiffness = (2*pi/duration)^2, ratio = 1-bounce.
internal val MenuUnfold = spring<Float>(dampingRatio = 0.85f, stiffness = 223.80055f)
internal val MenuFold = spring<Float>(dampingRatio = 1f, stiffness = 341.16278f)
internal val MenuItemHeight = 44.dp
internal fun span(t: Float, begin: Float, end: Float) = ((t - begin) / (end - begin)).coerceIn(0f, 1f)
private enum class PlaylistMenuLevel { ROOT, EDIT, INCLUDE, DELETE }

/**
 * 轻点手势（拖动穿透版）：手指没滑出 touch slop 就抬起才算「点」，消费抬起并回调；
 * 拖动一律不消费，事件穿透给底下的列表 / pager。
 *
 * 2026-11-06（修「菜单打开时列表不能滚动」）：菜单盘面与二级面板旧版用
 * detectTapGestures —— 它会把 down/move 全部消费掉，手指按在菜单上想滑动列表时
 * 事件全被吃掉。这里改为与全屏拦截层同一套「自己量 touch slop」的写法：
 * 滑动放行、轻点才收菜单。
 */
internal suspend fun androidx.compose.ui.input.pointer.PointerInputScope.slopTapGesture(
    onTap: () -> Unit
) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var travel = 0f
        loop@ while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            when {
                change.isConsumed -> break@loop
                change.changedToUp() -> {
                    if (travel <= touchSlop) {
                        change.consume()
                        onTap()
                    }
                    break@loop
                }
                else -> {
                    travel += change.positionChange().getDistance()
                    if (travel > touchSlop) break@loop
                }
            }
        }
    }
}

/** In-window overlay: the sampled list is a sibling, never an ancestor containing this menu. */
@Composable
fun PlaylistFlClashMenu(
    uiMaterialMode: Int,
    // 用户 2026-11-04：锚点改为 State 直通 —— 菜单展开期间，宿主把歌单卡上菜单
    // 按钮的最新位置逐帧回传进来（列表上下滚动 / 横滑换页时它一直在动），菜单
    // 就钉在卡片上跟走。宿主侧不读 .value，逐帧重组只发生在本组件内。
    anchorState: State<Rect>,
    playlistName: String,
    showEdit: Boolean,
    showDelete: Boolean,
    isCloud: Boolean = false,
    isPinned: Boolean = false,
    canPin: Boolean = true,
    onTogglePin: () -> Unit = {},
    hasCustomCover: Boolean = false,
    onClearCover: () -> Unit = {},
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onPickCover: () -> Unit,
    onRename: (String) -> Unit,
    onEnterReorder: () -> Unit,
    onDelete: () -> Unit,
    onAnchorReady: () -> Unit,
    // 用户 2026-11-04：外部收尾计数 —— 锚点卡片滚出视口 / 横滑落定到别的页时 +1，
    // 菜单收到后走自身收起动画收尾，不在组合里瞬间拔掉。
    dismissTick: Int = 0,
    // 用户 2026-10-31：「全部音乐」专属 —— 包含歌单子菜单（勾选哪些歌单计入全部音乐）。
    canInclude: Boolean = false,
    includeOptions: List<Pair<String, String>> = emptyList(),
    excludedKeys: Set<String> = emptySet(),
    onToggleInclude: (String) -> Unit = {},
    bottomDockHeight: Dp = 96.dp,
    topNavHeight: Dp = 96.dp,
    onScroll: ((Float) -> Float)? = null,
    scrollState: androidx.compose.foundation.gestures.ScrollableState? = null,
    overscrollEffect: androidx.compose.foundation.OverscrollEffect? = null,
    onGestureActive: ((Boolean) -> Unit)? = null,
    // 用户 2026-11-07（任务5）：菜单展开期间横滑换页照常可用 —— 覆盖层把水平拖动
    // 原样转发给 pager；拖动结束由宿主让 pager 自行吸附落页。
    onHorizontalScroll: ((Float) -> Unit)? = null,
    onDragEnded: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    // 用户 2026-11-07（任务3）：展开瞬间冻结锚点基准；冻结后组合期不再读实时锚点
    // —— 滚动期间菜单零重组，跟随增量全部下沉到 offset/graphicsLayer 的延迟读取，
    // 与列表同一布局帧完成位移，像素级焊死、零可感知延迟。
    var followBaseAnchor by remember { mutableStateOf(Rect.Zero) }
    var followBaseOrigin by remember { mutableStateOf(Offset.Zero) }
    var followBaseAxrPx by remember { mutableStateOf(Float.NaN) }
    var followBaseAytPx by remember { mutableStateOf(Float.NaN) }
    var followBaseLeftPx by remember { mutableStateOf(Float.NaN) }
    var followBaseTopPx by remember { mutableStateOf(Float.NaN) }
    val followBaseReady = !followBaseLeftPx.isNaN() && !followBaseTopPx.isNaN()
    val anchor = if (followBaseReady) followBaseAnchor else anchorState.value
    val editLabel = stringResource(R.string.playlist_menu_edit)
    val orderLabel = stringResource(R.string.playlist_menu_order)
    val pinLabel = stringResource(if (isPinned) R.string.playlist_menu_unpin else R.string.playlist_menu_pin)
    val deleteLabel = stringResource(R.string.playlist_menu_delete)
    val labels = listOfNotNull(if (showEdit) editLabel else null, if (canPin) pinLabel else null, orderLabel,
        if (showDelete) deleteLabel else null)
    val textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        fontFamily = aospCjkFontFamily())
    // 用户 2026-11-07（任务8）：文本测量按 labels 内容 memo 化 —— 跟随期间菜单逐帧
    // 重组，旧版每帧都做 4 次文本布局，是无谓的开销放大器。
    val measuredWidth = remember(labels) {
        labels.maxOf { textMeasurer.measure(AnnotatedString(it), style = textStyle).size.width }
    }
    // 用户 2026-11-07（任务2a）：宽度余量 44→48dp —— 行内结构是 28dp 左右内边距 +
    // 18dp 行尾箭头 = 46dp，旧余量连最长行（彻底删除歌单/彻底删除音乐）都差 2dp，
    // 大字号下尾部字被挤掉行。48dp 保证一行完整放下。
    val desiredWidth = with(density) { measuredWidth.toDp() + 48.dp }.coerceIn(150.dp, 216.dp)
    var level by remember { mutableStateOf(PlaylistMenuLevel.ROOT) }
    var child by remember { mutableStateOf(PlaylistMenuLevel.EDIT) }
    var closing by remember { mutableStateOf(false) }
    val open = remember { Animatable(0f) }
    val unfold = remember { Animatable(0f) }
    val dismissal = remember { Animatable(0f) }
    var closingClock by remember { mutableFloatStateOf(1f) }
    var renameValue by remember(playlistName) { mutableStateOf(TextFieldValue(playlistName)) }
    var savedName by remember(playlistName) { mutableStateOf(playlistName) }
    // 用户 2026-11-07（任务8）：改名横滑淡化带的状态 —— 文本布局与输入框宽度，
    // 用于推算内部滚动量：滚到起点时左带熄灭、滚到终点时右带熄灭，静止不盖字。
    var renameLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var renameFieldWidthPx by remember { mutableIntStateOf(0) }
    // The overlay is inside the home page, so its root position is not necessarily zero.
    // Do not draw or start the opening motion until that position has been measured.
    var origin by remember { mutableStateOf<Offset?>(null) }
    var originMeasured by remember { mutableStateOf(false) }
    fun saveName() {
        val trimmed = renameValue.text.trim()
        if (trimmed.isNotEmpty() && trimmed != savedName) {
            onRename(trimmed)
            savedName = trimmed
        }
        focus.clearFocus()
    }
    fun dismiss(after: () -> Unit = onDismiss) {
        if (closing) return
        closingClock = open.value
        closing = true
        saveName()
        scope.launch {
            open.stop()
            unfold.animateTo(0f, MenuFold)
            level = PlaylistMenuLevel.ROOT
            dismissal.animateTo(1f, tween(FlClashPopupMotion.DISMISS_DURATION_MS, easing = LinearEasing))
            after()
        }
    }
    fun back() {
        if (closing) return
        if (level != PlaylistMenuLevel.ROOT) {
            saveName()
            level = PlaylistMenuLevel.ROOT
        } else dismiss()
    }
    fun expand(target: PlaylistMenuLevel) {
        if (closing) return
        if (level == target) back() else {
            child = target
            level = target
        }
    }
    BackHandler { back() }
    LaunchedEffect(originMeasured) {
        if (originMeasured && !closing) {
            // Handoff only after the overlay can draw the arrow at its real location.
            onAnchorReady()
            open.animateTo(1f, tween(FlClashPopupMotion.OPEN_DURATION_MS, easing = LinearEasing))
        }
    }
    LaunchedEffect(level) {
        unfold.animateTo(if (level == PlaylistMenuLevel.ROOT) 0f else 1f,
            if (level == PlaylistMenuLevel.ROOT) MenuFold else MenuUnfold)
    }
    // 用户 2026-11-04：外部收尾请求（锚点卡片被列表回收 / 横滑落定到别的页）——
    // 复用下面 dismiss() 的既有收起动画，从当前进度平滑收回。
    LaunchedEffect(dismissTick) {
        if (dismissTick > 0) dismiss()
    }
    val includeOpen = level == PlaylistMenuLevel.INCLUDE
    val blockedIncludeScroll = rememberScrollableState { delta -> delta }
    BoxWithConstraints(modifier.fillMaxSize().imePadding()
        .onGloballyPositioned {
            origin = it.positionInRoot()
            originMeasured = true
        }
        .forwardMenuDrag(
            onScroll = if (includeOpen) { _ -> 0f } else onScroll,
            sharedScrollState = if (includeOpen) blockedIncludeScroll else scrollState,
            onHorizontalScroll = onHorizontalScroll,
            onHorizontalDragEnd = onDragEnded,
            onGestureActive = onGestureActive,
            overscrollEffect = if (includeOpen) null else overscrollEffect
        )) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { back() } })
        val measuredOrigin = if (followBaseReady) followBaseOrigin
            else origin ?: return@BoxWithConstraints
        val width = minOf(desiredWidth, (maxWidth - 24.dp) / 1.12f)
        val rootHeight = MenuItemHeight * (1 + (if (canPin) 1 else 0) + (if (showEdit) 1 else 0) +
            (if (canInclude) 1 else 0) + (if (showDelete) 1 else 0)) +
            if (showDelete) 1.dp else 0.dp
        val childHeight = when (child) {
            PlaylistMenuLevel.EDIT -> 133.dp
            PlaylistMenuLevel.INCLUDE ->
                MenuItemHeight + (MenuItemHeight * minOf(includeOptions.size, 5)) +
                    (if (includeOptions.size > 5) 8.dp else 6.dp)
            else -> 131.dp
        }
        // The delete row starts after the 1dp section divider. Its submenu header
        // must return to that same position, including the divider.
        val childTop = when (child) {
            PlaylistMenuLevel.EDIT -> 0.dp
            PlaylistMenuLevel.INCLUDE -> if (showEdit) MenuItemHeight else 0.dp
            else -> MenuItemHeight * ((if (showEdit) 2 else 1) + (if (canInclude) 1 else 0) + (if (canPin) 1 else 0)) + 1.dp
        }
        // Reserve both levels before opening: switching to Delete near the bottom must
        // not suddenly move the whole root card upward when the child is measured.
        val totalHeight = maxOf(rootHeight, if (showEdit) 133.dp else 0.dp,
            if (showDelete) MenuItemHeight * ((if (showEdit) 2 else 1) + (if (canPin) 1 else 0)) + (if (isCloud) 132.dp else 106.dp) else 0.dp)
        // FlClash aligns both levels at the right edge as the child widens.
        // 用户 2026-11-04：锚点跟随 —— 把锚点换算到本层坐标后，锚点被滚动/换页
        // 带出屏幕多少，就放开多少钳制余量：菜单跟着歌单卡一起滑出屏幕（而不是
        // 被 coerceIn 钉死在屏幕边缘），滑回来时原样跟回。锚点仍在屏内时，钳制
        // 行为与原版逐像素一致（边界随溢出量连续过渡，不会跳变）。
        val axr = anchor.right - measuredOrigin.x
        val axl = anchor.left - measuredOrigin.x
        val ayt = anchor.top - measuredOrigin.y
        val ayb = anchor.bottom - measuredOrigin.y
        // —— 定位策略（用户 2026-11-07 任务3/4/6/7）——
        // 钳制只发生在「展开瞬间」：首帧按导航栏/底栏夹出基准位并冻结；冻结后
        // 组合期不读实时锚点，跟随增量由下方各 offset/graphicsLayer 延迟读取，
        // 与列表同一布局帧完成位移（任务3/4，像素级焊死）。
        // 唯一的动态约束：二级面板下展时菜单自身变高，按动画进度连续上移让位
        //（任务3：长一块、就让一格，不再瞬移）。跟随中不受任何约束（任务7），
        // 一路跟卡直到完整滑出屏幕（出屏自收见下方 snapshotFlow）。
        val left: Float
        val top: Float
        if (followBaseReady) {
            left = followBaseLeftPx
            // 任务3：面板高度与下展动画同一时钟连续变化，只有真的逼近底栏才让位。
            val panelHeightPx = with(density) {
                (childTop + MenuItemHeight + (childHeight - MenuItemHeight) * unfold.value.coerceIn(0f, 1f)).toPx()
            }
            val rootHeightPx = androidx.compose.ui.platform.LocalView.current.height.toFloat()
            val visibleHeightPx = minOf(with(density) { maxHeight.toPx() }, (rootHeightPx - measuredOrigin.y).coerceAtLeast(0f))
            val dockLimitPx = visibleHeightPx - panelHeightPx -
                with(density) { (bottomDockHeight + 21.dp).toPx() }
            top = minOf(followBaseTopPx, dockLimitPx)
        } else {
            left = with(density) {
                val minLeft = (12.dp + width * .12f).toPx()
                val maxLeft = (maxWidth - width - 12.dp).toPx().coerceAtLeast(minLeft)
                (axr - width.toPx()).coerceIn(minLeft - max(0f, -axl),
                    maxLeft + max(0f, axr - maxWidth.toPx()))
            }
            // 展开瞬间的唯一一次钳制：只保留底栏让位（向下拉开不越底栏）。
            // 用户 2026-11-07（甲3·任务2 根因修复）：旧版还有一条 minTopPx 下推
            //（导航栏避让）—— 置顶条目恰是位于列表最顶部、锚点最高的那批，锚点
            // 一旦落入导航栏避让带，菜单就被整体推到锚点下方某处（「飞到锚点下方」
            // 且只有置顶条目可见）。按最新验收标准，菜单必须精确钉在锚点上：
            // 移除该下推，只以锚点为唯一垂直基准、底栏上限保留。
            top = with(density) {
                val dockAvoidancePx = (bottomDockHeight + 21.dp).toPx()
                val rootHeightPx = androidx.compose.ui.platform.LocalView.current.height.toFloat()
                val visibleHeightPx = minOf(maxHeight.toPx(), (rootHeightPx - measuredOrigin.y).coerceAtLeast(0f))
                val maxTopPx = (visibleHeightPx - rootHeight.toPx() - dockAvoidancePx).coerceAtLeast(0f)
                kotlin.math.min(ayt, maxTopPx)
            }
            SideEffect {
                if (!followBaseLeftPx.isNaN()) return@SideEffect
                followBaseAnchor = anchor
                followBaseOrigin = measuredOrigin
                followBaseAxrPx = axr
                followBaseAytPx = ayt
                followBaseLeftPx = left
                followBaseTopPx = top
            }
        }
        // 任务6：整枚菜单完全滑出屏幕后，带着自身收起动画自动收尾。锚点出屏 ≠
        // 菜单出屏 —— 以「实时跟随位置 + 菜单自身画出的下边缘」为准；条件放
        // snapshotFlow 里求值，滚动期间不触发重组。
        val drawnMenuHeight = if (unfold.value > .01f) maxOf(rootHeight, childTop + childHeight) else rootHeight
        val screenHeightPx = androidx.compose.ui.platform.LocalView.current.height.toFloat()
        LaunchedEffect(followBaseReady, drawnMenuHeight, top, screenHeightPx) {
            if (!followBaseReady) return@LaunchedEffect
            val drawnMenuHeightPx = with(density) { drawnMenuHeight.toPx() }
            val overlayHeightPx = with(density) { maxHeight.toPx() }
            snapshotFlow {
                val live = anchorState.value
                val liveOrigin = origin ?: followBaseOrigin
                val follow = menuFollowOffset(followBaseAnchor, live, followBaseOrigin, liveOrigin)
                val liveTopInRoot = liveOrigin.y + top + follow.y
                val visibleTop = maxOf(0f, liveOrigin.y)
                val visibleBottom = minOf(screenHeightPx, liveOrigin.y + overlayHeightPx)
                liveTopInRoot + drawnMenuHeightPx <= visibleTop || liveTopInRoot >= visibleBottom
            }.collect { offscreen -> if (offscreen) dismiss() }
        }



        // Reuse the same platter and return motion used by the profile option menus.
        val cardSize = with(density) { Size(width.toPx(), rootHeight.toPx()) }
        val source = Rect(anchor.left - measuredOrigin.x - left, anchor.top - measuredOrigin.y - top,
            anchor.right - measuredOrigin.x - left, anchor.bottom - measuredOrigin.y - top)
        val opening = FlClashPopupMotion.openingFrame(
            (if (closing) closingClock else open.value) * FlClashPopupMotion.OPEN_DURATION_MS / 1000f,
            cardSize, source, density.density)
        val frame = if (closing) FlClashPopupMotion.returnFrame(
            dismissal.value * FlClashPopupMotion.DISMISS_DURATION_MS / 1000f,
            cardSize, source, density.density, opening) else opening
        // Closing uses the profile menu's return frame directly. The capsule
        // handoff below is only used when opening the arrow-only anchor.
        val handoff = span(open.value, 0f, .25f)
        val r = frame.platterRect
        val rect = if (closing) r else Rect(
            source.left + (r.left - source.left) * handoff,
            source.top + (r.top - source.top) * handoff,
            source.right + (r.right - source.right) * handoff,
            source.bottom + (r.bottom - source.bottom) * handoff
        )
        val startRadius = minOf(source.width, source.height) / 2f
        val motionRadius = if (closing) frame.platterRadius
            else startRadius + (frame.platterRadius - startRadius) * handoff
        val radius = motionRadius.coerceIn(0f, minOf(rect.width, rect.height).coerceAtLeast(0f) / 2f)
        val platterShape = GenericShape { _, _ -> addRoundRect(RoundRect(rect, CornerRadius(radius))) }
        val depth = unfold.value.coerceIn(0f, 1f)
        val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
        Box(Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .width(width).height(rootHeight).graphicsLayer {
                val follow = if (!followBaseReady) Offset.Zero else menuFollowOffset(followBaseAnchor, anchorState.value,
                    followBaseOrigin, origin ?: followBaseOrigin)
                translationX = follow.x
                translationY = follow.y
                scaleX = 1f - .05f * depth; scaleY = scaleX
                transformOrigin = TransformOrigin(1f, (childTop / rootHeight).coerceIn(0f, 1f))
            }.playlistMenuShadow(rect, radius, if (closing) 0f else frame.progress.coerceIn(0f, 1f), dark)) {
            val bodyFade = if (closing) ((.45f - dismissal.value) / .20f).coerceIn(0f, 1f) else 1f
            if (closing && bodyFade > .001f) {
                MenuGlass(uiMaterialMode, backdrop, platterShape, Modifier.fillMaxSize(), rimAlpha = 0f, bodyAlpha = bodyFade)
            } else if (!closing && rect.width > 0f && rect.height > 0f) {
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(with(density) { radius.toDp() })
                MenuGlass(uiMaterialMode, backdrop, shape, Modifier.offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() }),
                    rimAlpha = bodyFade, bodyAlpha = bodyFade)
            }
            Column(Modifier.fillMaxSize().clip(platterShape).graphicsLayer {
                translationX = rect.center.x - cardSize.width / 2f
                translationY = rect.center.y - cardSize.height / 2f
                scaleX = frame.scale; scaleY = frame.scale
                alpha = frame.contentAlpha * (1f - .2f * depth)
            }.pointerInput(Unit) { slopTapGesture { if (level != PlaylistMenuLevel.ROOT) back() } }) {
                if (showEdit) MenuRow(stringResource(R.string.playlist_menu_edit), 1f, if (child == PlaylistMenuLevel.EDIT) depth else 0f,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == PlaylistMenuLevel.ROOT) expand(PlaylistMenuLevel.EDIT) else back() })
                if (canInclude) MenuRow("包含歌单", 1f, if (child == PlaylistMenuLevel.INCLUDE) depth else 0f,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == PlaylistMenuLevel.ROOT) expand(PlaylistMenuLevel.INCLUDE) else back() })
                if (canPin) MenuRow(pinLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == PlaylistMenuLevel.ROOT) dismiss(onTogglePin) else back() })
                MenuRow(stringResource(R.string.playlist_menu_order), 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == PlaylistMenuLevel.ROOT) dismiss(onEnterReorder) else back() })
                if (showDelete) {
                    SectionDivider(1f)
                    MenuRow(stringResource(R.string.playlist_menu_delete), 1f, if (child == PlaylistMenuLevel.DELETE) depth else 0f,
                        danger = true, enabled = frame.progress >= .9f && !closing, onClick = { if (level == PlaylistMenuLevel.ROOT) expand(PlaylistMenuLevel.DELETE) else back() })
                }
            }
        }
        val drop = frame.dropletRect
        if (drop != null && frame.dropletAlpha > .01f) {
            val sourceWidth = source.width.coerceAtLeast(1f)
            val sourceHeight = source.height.coerceAtLeast(1f)
            // 用户 2026-10-31（侦查修复）：收起最后一瞬箭头"卡一下再归位"的根因 =
            // 位置用 IntOffset(roundToInt) 取整定位，与底下真箭头的浮点布局位置最多差
            // 半像素；是否错位取决于滚动带来的亚像素坐标，所以时有时无。改用
            // graphicsLayer 浮点平移 —— 收起终点与锚点中心逐亚像素重合，交接无感。
            Box(Modifier.graphicsLayer {
                    // 甲3·任务3：增量同坐标系（root vs root）—— 返回全程的箭头路径
                    // 与终点都精确落在实时锚点上，不再有常数偏下与末端跳回。
                    val follow = if (!followBaseReady) Offset.Zero else menuFollowOffset(followBaseAnchor, anchorState.value,
                        followBaseOrigin, origin ?: followBaseOrigin)
                    translationX = left + follow.x + drop.center.x - sourceWidth / 2f
                    translationY = top + follow.y + drop.center.y - sourceHeight / 2f
                    scaleX = (drop.width / sourceWidth).coerceIn(.01f, 3f)
                    scaleY = (drop.height / sourceHeight).coerceIn(.01f, 3f)
                    alpha = frame.dropletAlpha
                }
                .size(with(density) { sourceWidth.toDp() }, with(density) { sourceHeight.toDp() }),
                contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Default.ChevronRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .34f), modifier = Modifier.size(20.dp))
            }
        }
        if (unfold.value > .001f) {
            val u = unfold.value
            val widthEnd = if (level == PlaylistMenuLevel.ROOT || closing) .3f else .65f
            // 用户 2026-11-07（任务2b）：删除确认面板加宽一档 —— 旧宽度下两颗胶囊
            // 可用空间为负（互相顶住），加宽后拉开真实间距。
            val widthGrow = if (child == PlaylistMenuLevel.DELETE) .2f else .12f
            val w = width * (1f + widthGrow * span(u, 0f, widthEnd))
            val h = MenuItemHeight + (childHeight - MenuItemHeight) * u.coerceAtLeast(0f)
            // Shorten only the visible background; keep the content layout unchanged.
            val visualHeight = h - (if (child == PlaylistMenuLevel.DELETE) 3.dp * u.coerceIn(0f, 1f) else 0.dp)
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            val childRect = with(density) { Rect(0f, 0f, w.toPx(), visualHeight.toPx()) }
            val childRadius = with(density) { 24.dp.toPx() }
            Box(Modifier.offset {
                    IntOffset(
                        (left - (w - width).toPx()).roundToInt(),
                        (top + childTop.toPx()).roundToInt()
                    )
                }
                .graphicsLayer {
                    // 甲4·任务3/4：同主体 —— 增量在绘制阶段消费，零帧差。
                    val follow = if (!followBaseReady) Offset.Zero else menuFollowOffset(followBaseAnchor, anchorState.value,
                        followBaseOrigin, origin ?: followBaseOrigin)
                    translationX = follow.x
                    translationY = follow.y
                }
                .width(w).height(h)
                .playlistMenuShadow(childRect, childRadius, if (closing || level == PlaylistMenuLevel.ROOT) 0f else u.coerceIn(0f, 1f), dark)
                .pointerInput(Unit) { slopTapGesture { } }) {
                MenuGlass(uiMaterialMode, backdrop, shape, Modifier.fillMaxWidth().height(visualHeight), rimAlpha = span(u, 0f, .35f))
                Column(Modifier.fillMaxSize().clip(shape)) {
                    MenuRow(
                        when (child) {
                            PlaylistMenuLevel.EDIT -> stringResource(R.string.playlist_menu_edit)
                            PlaylistMenuLevel.INCLUDE -> "包含歌单"
                            else -> stringResource(R.string.playlist_menu_delete)
                        },
                        1f, depth, danger = child == PlaylistMenuLevel.DELETE, onClick = { back() })
                    Column(Modifier.graphicsLayer { alpha = span(u, .05f, .4f) }) {
                        SectionDivider(1f)
                        if (child == PlaylistMenuLevel.INCLUDE) {
                            // 用户 2026-10-31：勾选哪些歌单计入「全部音乐」（默认全选）。
                            val includeScrollState = rememberScrollState()
                            val fadeRampPx = with(density) { 12.dp.toPx() }
                            val includeOverscrollConsumer = remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource
                                    ): Offset = Offset(0f, available.y)

                                    override suspend fun onPostFling(
                                        consumed: Velocity,
                                        available: Velocity
                                    ): Velocity = Velocity(0f, available.y)
                                }
                            }
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = MenuItemHeight * 5)
                                    .suppressDockScrollCollapse(
                                        enabled = true,
                                        scrollState = includeScrollState
                                    )
                                    .nestedScroll(includeOverscrollConsumer)
                                    .clipToBounds()
                                    .edgeBlur(
                                        horizontal = false,
                                        extent = 24.dp,
                                        topExtent = 24.dp,
                                        topStrength = { (includeScrollState.value.toFloat() / fadeRampPx).coerceIn(0f, 1f) },
                                        bottomStrength = {
                                            ((includeScrollState.maxValue - includeScrollState.value).toFloat() / fadeRampPx)
                                                .coerceIn(0f, 1f)
                                        }
                                    )
                                    .verticalScroll(includeScrollState)
                            ) {
                                includeOptions.forEach { (key, name) ->
                                    key(key) {
                                        val checked = key !in excludedKeys
                                        val checkProgress by animateFloatAsState(
                                            targetValue = if (checked) 1f else 0f,
                                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                                            label = "includeCheckFade"
                                        )
                                        val boxShape = androidx.compose.foundation.shape.RoundedCornerShape(5.5.dp)
                                        val boxFill = lerp(
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                            MaterialTheme.colorScheme.primary,
                                            checkProgress
                                        )
                                        val boxBorder = lerp(
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                                            MaterialTheme.colorScheme.primary,
                                            checkProgress
                                        )
                                        val checkTint = MaterialTheme.colorScheme.onPrimary
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(MenuItemHeight)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    enabled = u >= .9f && !closing,
                                                    onClick = { onToggleInclude(key) }
                                                )
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = aospCjkFontFamily(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Box(
                                                Modifier
                                                    .size(18.dp)
                                                    .clip(boxShape)
                                                    .background(boxFill)
                                                    .border(1.dp, boxBorder, boxShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (checkProgress > 0.005f) {
                                                    Canvas(
                                                        Modifier
                                                            .size(11.dp)
                                                            .graphicsLayer { alpha = checkProgress }
                                                    ) {
                                                        val w = size.width
                                                        val h = size.height
                                                        val checkPath = Path().apply {
                                                            moveTo(w * 0.16f, h * 0.53f)
                                                            lineTo(w * 0.43f, h * 0.78f)
                                                            lineTo(w * 0.85f, h * 0.23f)
                                                        }
                                                        drawPath(
                                                            path = checkPath,
                                                            color = checkTint,
                                                            style = Stroke(
                                                                width = 2.25.dp.toPx(),
                                                                cap = StrokeCap.Round,
                                                                join = StrokeJoin.Round
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                        } else if (child == PlaylistMenuLevel.EDIT) {
                            val coverLabel = stringResource(R.string.playlist_menu_icon)
                            val nameLabel = stringResource(R.string.playlist_menu_rename)
                            val editLabelStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = aospCjkFontFamily()
                            )
                            val editLabelWidthDp = remember(coverLabel, nameLabel, editLabelStyle, density) {
                                with(density) {
                                    max(
                                        textMeasurer.measure(AnnotatedString(coverLabel), editLabelStyle, softWrap = false, maxLines = 1).size.width,
                                        textMeasurer.measure(AnnotatedString(nameLabel), editLabelStyle, softWrap = false, maxLines = 1).size.width
                                    ).toDp() + 1.dp
                                }
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(MenuItemHeight)
                                    .clickable(
                                        enabled = u >= .9f && !closing,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { dismiss(onPickCover) }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = coverLabel,
                                    modifier = Modifier.width(editLabelWidthDp),
                                    style = editLabelStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.playlist_menu_choose_cover),
                                    modifier = Modifier.weight(1f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = aospCjkFontFamily(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasCustomCover) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                enabled = u >= .9f && !closing,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = onClearCover
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().height(MenuItemHeight).padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = nameLabel,
                                    modifier = Modifier.width(editLabelWidthDp),
                                    style = editLabelStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(12.dp))
                                // 用户 2026-11-07（任务8）：长名横滑的两侧改成固定模糊淡化带
                                //（与「私人专属好歌」歌曲轨同款质感）—— 带子钉在输入框两端
                                // 不随内容滚；用光标位置估算内部滚动量，静止在起点时左带熄灭、
                                // 滚到终点时右带熄灭，绝不盖住第一个字，只有字滚到边缘下才淡化。
                                val renameTextWidthPx = renameLayout?.multiParagraph?.width ?: 0f
                                val renameCursorX = renameLayout?.getCursorRect(renameValue.selection.start)?.left ?: 0f
                                val renameMaxScroll = (renameTextWidthPx - renameFieldWidthPx).coerceAtLeast(0f)
                                val renameScrollEst = (renameCursorX - renameFieldWidthPx).coerceAtLeast(0f)
                                    .coerceAtMost(renameMaxScroll)
                                val renameLeftBand = if (renameScrollEst > 1f) 1f else 0f
                                val renameRightBand = if (renameScrollEst < renameMaxScroll - 1f) 1f else 0f
                                BasicTextField(renameValue, { renameValue = it },
                                    Modifier.weight(1f)
                                        .onSizeChanged { renameFieldWidthPx = it.width }
                                        .edgeBlur(horizontal = true, extent = 14.dp,
                                            leftStrength = { renameLeftBand },
                                            rightStrength = { renameRightBand }),
                                    singleLine = true,
                                    enabled = u >= .9f && !closing,
                                    // 用户 2026-11-04：输入框里的歌单名（如「全部音乐」）跟左侧
                                    // 「改名」标签同字号、同粗细、同字体；颜色保持原样不动。
                                    // 用户 2026-11-07（任务7）：当前名字改回按第一个字对齐（左对齐）。
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                        fontFamily = aospCjkFontFamily(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Start),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { saveName(); back() }),
                                    onTextLayout = { renameLayout = it })
                            }
                        } else {
                            Text(stringResource(R.string.playlist_cloud_delete_local_note),
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = aospCjkFontFamily(),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                // 用户 2026-11-04：两个操作丸改同透明度的半透明底 —— 取消=浅灰、
                                // 确认删除=红，玻璃质感下透出底下折射，不再用实色。
                                // 用户 2026-11-07（甲3·任务5a）：两颗胶囊整体上移，贴近说明文字。
                                val pillAlpha = 0.60f
                                MenuPill(stringResource(R.string.action_cancel), Color(0xFFC2C2C8).copy(alpha = pillAlpha),
                                    MaterialTheme.colorScheme.onSurface, enabled = u >= .9f && !closing) { back() }
                                // 用户 2026-11-07（甲3·任务5b）：红色与「彻底删除歌单」行文字同源
                                //（#E5484D），透明度肉眼可见（又红又透，透出玻璃折射）。
                                MenuPill(stringResource(R.string.playlist_menu_confirm_delete), Color(0xFFE5484D).copy(alpha = 0.60f),
                                    Color.White, enabled = u >= .9f && !closing) { dismiss(onDelete) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** FlClash menu shadow; the caller removes it as soon as the level starts closing. */
internal fun Modifier.playlistMenuShadow(rect: Rect, radius: Float, strength: Float, dark: Boolean): Modifier =
    drawBehind {
        val alpha = .118f * (if (dark) 1.5f else 1f) * strength.coerceIn(0f, 1f)
        if (alpha > .001f && rect.width > 0f && rect.height > 0f) {
            val corner = radius.coerceIn(0f, minOf(rect.width, rect.height) / 2f)
            val outline = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(corner))) }
            drawIntoCanvas { canvas ->
                canvas.save()
                canvas.clipPath(outline, ClipOp.Difference)
                val paint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color.Black.copy(alpha = alpha).toArgb()
                    maskFilter = BlurMaskFilter((29f * .57735f + .5f) * density, BlurMaskFilter.Blur.NORMAL)
                }
                val dy = 8.dp.toPx()
                canvas.nativeCanvas.drawRoundRect(rect.left, rect.top + dy, rect.right,
                    rect.bottom + dy, corner, corner, paint)
                canvas.restore()
            }
        }
    }

/**
 * Surface wash keeps labels legible while the selected material supplies blur and refraction.
 *
 * @param wash 0..1 淡出系数：默认 1f 保留原版 wash 强度（水滴胶囊底色等场景）；
 *   菜单玻璃面板传入 0.25f —— 用户 2026-10-30 反馈玻璃菜单像蒙了层雾，原版
 *   0.36~0.62 的半透明底色把底下折射内容几乎全盖住，降淡后材质 blur/折射真实透出。
 */
internal fun menuSurfaceTint(
    material: com.hakim.liquify.material.GlassMaterial,
    surface: Color,
    wash: Float = 1f
): Color {
    val alpha = when {
        material.blurRadius.value >= 20f -> 0.62f
        material.blurRadius.value >= 12f -> 0.55f
        material.blurRadius.value > 0f -> 0.48f
        else -> 0.36f
    }
    return surface.copy(alpha = (alpha * wash).coerceIn(0f, 1f))
}

@Composable
internal fun MenuGlass(uiMaterialMode: Int, backdrop: Backdrop?, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier, rimAlpha: Float = 1f, bodyAlpha: Float = 1f) {
    val material = LocalGlassMaterial.current
    val colors = MaterialTheme.colorScheme
    val solid = uiMaterialMode == 4 || backdrop == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    if (solid) {
        val fill = if (colors.surface.luminance() < .5f) colors.surfaceContainerHigh else colors.surfaceBright
        Box(modifier.background(fill.copy(alpha = bodyAlpha), shape).border(1.dp, colors.onSurface.copy(alpha = .08f * rimAlpha), shape))
    } else {
        val surf = colors.surface
        val fallback = com.hakim.liquify.backdrops.rememberCanvasBackdrop(remember(surf) { { drawRect(surf) } })
        val sampled = com.hakim.liquify.backdrops.rememberCombinedBackdrop(fallback, backdrop!!)
        // Match the playlist card: preserve the selected global glass recipe instead of
        // covering it with a separate opaque wash. The underlying list stays the backdrop.
        Box(modifier.clip(shape).liquify(shape = shape, material = material.copy(opacity = material.opacity * bodyAlpha), backdrop = sampled,
            highlight = com.hakim.liquify.highlight.Highlight.Default.copy(alpha = rimAlpha),
            shadow = null, dragging = false, stretching = false, scaleOnPress = false,
            interactiveHighlight = false))
    }
}

@Composable
internal fun MenuPill(label: String, fill: Color, ink: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier = Modifier.clip(CircleShape).background(fill).clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick
        ).height(34.dp).padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = ink,
            // 用户 2026-11-04：跟随应用内选定的字体（如思源黑体），不再用系统默认字体。
            fontFamily = aospCjkFontFamily(),
            style = TextStyle(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)))
    }
}

/** 菜单行：左标签 +（可选）行尾说明 /（可选）下展箭头；透明度随时钟区间走。 */
@Composable
internal fun MenuRow(
    label: String,
    visible: Float,
    arrowTurn: Float,
    danger: Boolean = false,
    hasChildren: Boolean = true,
    trailingText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MenuItemHeight)
            .graphicsLayer {
                alpha = visible
                translationY = (1f - visible) * 12f
            }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = aospCjkFontFamily(),
            color = if (danger) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingText != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingText,
                // 用户 2026-11-04：「相册自选」等行尾说明跟左侧标签（图标/改名）同字号同粗细；
                // 颜色保持原有的次级灰不变。
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = aospCjkFontFamily(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (hasChildren) Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = arrowTurn * 90f }
        )
    }
}

/** 分组横线：FlClash 菜单里分隔小节的细线（用户点名要的那条横线）。 */
@Composable
internal fun SectionDivider(visible: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .graphicsLayer { alpha = visible }
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
    )
}

