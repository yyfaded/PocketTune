package com.pocket.tune.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.pocket.tune.R
import com.pocket.tune.ui.profile.FlClashPopupMotion
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

private enum class SongMenuLevel { ROOT, DELETE }

/**
 * 歌曲行的 FlClash 菜单（2026-11-06，用户要求把歌单菜单搬到歌曲列表）。
 *
 * 与 [PlaylistFlClashMenu] 同一套动效（胶囊→盘面 handoff、二级层展开、水滴箭头交接）
 * 与材质（全局玻璃 + 锚点逐帧直通 + 外部收尾计数），内容四项：
 * **编辑音乐 / 歌曲置顶 / 音乐顺序 / 彻底删除音乐**（删除展开确认子弹，与歌单菜单同款双丸）。
 * 锚点是歌曲行右侧的小箭头矩形；列表滚动 / 横滑时菜单钉在箭头上一起走，
 * 箭头整枚滑出屏幕后由宿主 dismissTick 收尾。拖动穿透给底下列表，展开到底部时不被底栏遮挡。
 */
@Composable
fun SongFlClashMenu(
    uiMaterialMode: Int,
    anchorState: State<Rect>,
    showEdit: Boolean = true,
    showPin: Boolean = true,
    isPinned: Boolean = false,
    showReorder: Boolean = true,
    showDelete: Boolean = true,
    bottomDockHeight: Dp = 96.dp,
    topNavHeight: Dp = 96.dp,
    onScroll: ((Float) -> Float)? = null,
    scrollState: androidx.compose.foundation.gestures.ScrollableState? = null,
    overscrollEffect: androidx.compose.foundation.OverscrollEffect? = null,
    onGestureActive: ((Boolean) -> Unit)? = null,
    // 用户 2026-11-07（任务5）：与歌单菜单同款 —— 菜单展开期间横滑换页照常可用。
    onHorizontalScroll: ((Float) -> Unit)? = null,
    onDragEnded: (() -> Unit)? = null,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    onEnterReorder: () -> Unit = {},
    onDelete: () -> Unit = {},
    onAnchorReady: () -> Unit = {},
    dismissTick: Int = 0,
    modifier: Modifier = Modifier,
    onAddToPlaylist: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    // 用户 2026-11-07（任务3）：与歌单菜单同一套 —— 展开瞬间冻结锚点基准；冻结后
    // 组合期不读实时锚点（滚动期间零重组），跟随增量下沉到 offset/graphicsLayer
    // 的延迟读取，与列表同一布局帧完成位移，像素级焊死、零可感知延迟。
    var followBaseAnchor by remember { mutableStateOf(Rect.Zero) }
    var followBaseOrigin by remember { mutableStateOf(Offset.Zero) }
    var followBaseAxrPx by remember { mutableStateOf(Float.NaN) }
    var followBaseAytPx by remember { mutableStateOf(Float.NaN) }
    var followBaseLeftPx by remember { mutableStateOf(Float.NaN) }
    var followBaseTopPx by remember { mutableStateOf(Float.NaN) }
    val followBaseReady = !followBaseLeftPx.isNaN() && !followBaseTopPx.isNaN()
    val anchor = if (followBaseReady) followBaseAnchor else anchorState.value
    val editLabel = stringResource(R.string.song_menu_edit)
    val pinLabel = stringResource(if (isPinned) R.string.playlist_menu_unpin else R.string.song_menu_pin)
    val orderLabel = stringResource(R.string.song_menu_order)
    val deleteLabel = stringResource(R.string.song_menu_delete)
    val addLabel = stringResource(R.string.search_song_add)
    val infoLabel = stringResource(R.string.search_song_info)
    val labels = listOfNotNull(
        addLabel.takeIf { onAddToPlaylist != null },
        infoLabel.takeIf { onShowInfo != null },
        if (showEdit) editLabel else null,
        if (showPin) pinLabel else null,
        if (showReorder) orderLabel else null,
        if (showDelete) deleteLabel else null
    )
    val textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        fontFamily = aospCjkFontFamily())
    // 用户 2026-11-07（任务8）：与歌单菜单同款 —— 文本测量 memo 化，跟随逐帧重组
    // 不再每帧做文本布局。
    val measuredWidth = remember(labels) {
        labels.maxOfOrNull { textMeasurer.measure(AnnotatedString(it), style = textStyle).size.width } ?: 0
    }
    val desiredWidth = with(density) { measuredWidth.toDp() + 44.dp }.coerceIn(150.dp, 216.dp)
    var level by remember { mutableStateOf(SongMenuLevel.ROOT) }
    var child by remember { mutableStateOf(SongMenuLevel.DELETE) }
    var closing by remember { mutableStateOf(false) }
    val open = remember { Animatable(0f) }
    val unfold = remember { Animatable(0f) }
    val dismissal = remember { Animatable(0f) }
    var closingClock by remember { mutableFloatStateOf(1f) }
    // The overlay is inside the home page, so its root position is not necessarily zero.
    // Do not draw or start the opening motion until that position has been measured.
    var origin by remember { mutableStateOf<Offset?>(null) }
    var originMeasured by remember { mutableStateOf(false) }
    fun dismiss(after: () -> Unit = onDismiss) {
        if (closing) return
        closingClock = open.value
        closing = true
        scope.launch {
            open.stop()
            unfold.animateTo(0f, MenuFold)
            level = SongMenuLevel.ROOT
            dismissal.animateTo(1f, tween(FlClashPopupMotion.DISMISS_DURATION_MS, easing = LinearEasing))
            after()
        }
    }
    fun back() {
        if (closing) return
        if (level != SongMenuLevel.ROOT) level = SongMenuLevel.ROOT else dismiss()
    }
    fun expand(target: SongMenuLevel) {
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
        unfold.animateTo(if (level == SongMenuLevel.ROOT) 0f else 1f,
            if (level == SongMenuLevel.ROOT) MenuFold else MenuUnfold)
    }
    LaunchedEffect(dismissTick) {
        if (dismissTick > 0) dismiss()
    }
    BoxWithConstraints(modifier.fillMaxSize()
        .onGloballyPositioned {
            origin = it.positionInRoot()
            originMeasured = true
        }
        .forwardMenuDrag(onScroll, scrollState, onHorizontalScroll, onDragEnded, onGestureActive, overscrollEffect)) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { back() } })
        val measuredOrigin = if (followBaseReady) followBaseOrigin
            else origin ?: return@BoxWithConstraints
        val width = minOf(desiredWidth, (maxWidth - 24.dp) / 1.12f)
        val rootHeight = MenuItemHeight * labels.size + (if (showDelete) 1.dp else 0.dp)
        val childHeight = 132.dp
        // 删除行在分隔线之后（与歌单菜单同款结构），二级头部要回到同一位置。
        val childTop = if (child == SongMenuLevel.DELETE)
            rootHeight - MenuItemHeight
        else 0.dp
        val totalHeight = maxOf(rootHeight, if (showDelete) childTop + childHeight else 0.dp)
        // 锚点跟随：锚点被列表带出屏幕多少，就放开多少钳制余量（与歌单菜单逐像素同款）。
        val axr = anchor.right - measuredOrigin.x
        val axl = anchor.left - measuredOrigin.x
        val ayt = anchor.top - measuredOrigin.y
        val ayb = anchor.bottom - measuredOrigin.y
        // —— 定位策略（用户 2026-11-07 任务3/4/6/7，与歌单菜单同一套）——
        // 钳制只发生在「展开瞬间」：首帧按导航栏/底栏夹出基准位并冻结；冻结后
        // 组合期不读实时锚点，跟随增量由下方各 offset/graphicsLayer 延迟读取，
        // 与列表同一布局帧完成位移（像素级焊死）。唯一动态约束：删除确认区下展
        // 时菜单自身变高，按动画进度同步上移让位（连续，不瞬移）。跟随中不受
        // 任何约束，一路跟卡直到完整滑出屏幕（出屏自收见下方 snapshotFlow）。
        val left: Float
        val top: Float
        if (followBaseReady) {
            left = followBaseLeftPx
            // 任务3：确认面板高度与下展动画同一时钟连续变化，逼近底栏才上移让位。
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
            // 展开瞬间的唯一一次钳制：只保留底栏让位。用户 2026-11-07（甲3·任务2
            // 根因修复，与歌单菜单同一套）—— 旧版的 minTopPx 下推（导航栏避让）
            // 会把列表顶部高锚点的菜单整体推到锚点下方；置顶歌曲行恰是最顶部那批，
            // 按最新验收标准移除下推，菜单精确钉在锚点上，底栏上限保留。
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
        // 任务6：整枚菜单完全滑出屏幕后自动收起（锚点出屏 ≠ 菜单出屏）。
        // 以「实时跟随位置 + 菜单自身下边缘」为准，条件放 snapshotFlow 里求值，
        // 滚动期间不触发重组。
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
        val cardSize = with(density) { Size(width.toPx(), rootHeight.toPx()) }
        val source = Rect(axl - left, ayt - top, axr - left, ayb - top)
        val opening = FlClashPopupMotion.openingFrame(
            (if (closing) closingClock else open.value) * FlClashPopupMotion.OPEN_DURATION_MS / 1000f,
            cardSize, source, density.density)
        val frame = if (closing) FlClashPopupMotion.returnFrame(
            dismissal.value * FlClashPopupMotion.DISMISS_DURATION_MS / 1000f,
            cardSize, source, density.density, opening) else opening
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
            }.pointerInput(Unit) { detectTapGestures { if (level != SongMenuLevel.ROOT) back() } }) {
                if (onAddToPlaylist != null) MenuRow(addLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { dismiss(onAddToPlaylist) })
                if (onShowInfo != null) MenuRow(infoLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { dismiss(onShowInfo) })
                if (showEdit) MenuRow(editLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == SongMenuLevel.ROOT) dismiss(onEdit) else back() })
                if (showPin) MenuRow(pinLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == SongMenuLevel.ROOT) dismiss(onTogglePin) else back() })
                if (showReorder) MenuRow(orderLabel, 1f, 0f, hasChildren = false,
                    enabled = frame.progress >= .9f && !closing, onClick = { if (level == SongMenuLevel.ROOT) dismiss(onEnterReorder) else back() })
                if (showDelete) {
                    SectionDivider(1f)
                    MenuRow(deleteLabel, 1f, if (child == SongMenuLevel.DELETE) depth else 0f,
                        danger = true, enabled = frame.progress >= .9f && !closing, onClick = { if (level == SongMenuLevel.ROOT) expand(SongMenuLevel.DELETE) else back() })
                }
            }
        }
        val drop = frame.dropletRect
        if (drop != null && frame.dropletAlpha > .01f) {
            val sourceWidth = source.width.coerceAtLeast(1f)
            val sourceHeight = source.height.coerceAtLeast(1f)
            // 收起终点与锚点中心居中重合（修复偏右跳变 bug：从 CenterEnd 改为 Center）
            Box(Modifier.graphicsLayer {
                    val follow = if (!followBaseReady) Offset.Zero else menuFollowOffset(followBaseAnchor, anchorState.value,
                        followBaseOrigin, origin ?: followBaseOrigin)
                    translationX = left + follow.x + drop.center.x - sourceWidth / 2f
                    translationY = top + follow.y + drop.center.y - sourceHeight / 2f
                    scaleX = (drop.width / sourceWidth).coerceIn(.01f, 3f)
                    scaleY = (drop.height / sourceHeight).coerceIn(.01f, 3f)
                    alpha = frame.dropletAlpha
                }
                .size(with(density) { sourceWidth.toDp() }, with(density) { sourceHeight.toDp() }),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ChevronRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .34f), modifier = Modifier.size(20.dp))
            }
        }
        if (unfold.value > .001f) {
            val u = unfold.value
            val widthEnd = if (level == SongMenuLevel.ROOT || closing) .3f else .65f
            // 用户 2026-11-07（任务2b）：确认面板加宽一档（本菜单二级只有删除确认）
            // —— 旧宽度下两颗胶囊可用空间为负（互相顶住），加宽后拉开真实间距。
            val w = width * (1f + .2f * span(u, 0f, widthEnd))
            val h = MenuItemHeight + (childHeight - MenuItemHeight) * u.coerceAtLeast(0f)
            // Shorten only the visible background; keep the content layout unchanged.
            val visualHeight = h - (3.dp * u.coerceIn(0f, 1f))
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
                .playlistMenuShadow(childRect, childRadius, if (closing || level == SongMenuLevel.ROOT) 0f else u.coerceIn(0f, 1f), dark)
                .pointerInput(Unit) { detectTapGestures { } }) {
                MenuGlass(uiMaterialMode, backdrop, shape, Modifier.fillMaxWidth().height(visualHeight), rimAlpha = span(u, 0f, .35f))
                Column(Modifier.fillMaxSize().clip(shape).verticalScroll(rememberScrollState())) {
                    MenuRow(deleteLabel, 1f, depth, danger = true, onClick = { back() })
                    Column(Modifier.graphicsLayer { alpha = span(u, .05f, .4f) }) {
                        SectionDivider(1f)
                        Text(
                            text = stringResource(R.string.playlist_cloud_delete_local_note),
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            // 与歌单菜单同款双丸：取消=浅灰（原样不动）。
                            // 用户 2026-11-07（甲3·任务5a/5b）：胶囊上移贴近说明文字；
                            // 确认删除红色与行文字同源（#E5484D）、肉眼可见半透明。
                            val pillAlpha = 0.60f
                            MenuPill(stringResource(R.string.action_cancel), Color(0xFFC2C2C8).copy(alpha = pillAlpha),
                                MaterialTheme.colorScheme.onSurface, enabled = u >= .9f && !closing) { back() }
                            MenuPill(stringResource(R.string.song_menu_confirm_delete), Color(0xFFE5484D).copy(alpha = 0.60f),
                                Color.White, enabled = u >= .9f && !closing) { dismiss(onDelete) }
                        }
                    }
                }
            }
        }
    }
}
