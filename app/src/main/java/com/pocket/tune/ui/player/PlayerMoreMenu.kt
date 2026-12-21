package com.pocket.tune.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import kotlin.math.roundToInt

private val MoreButtonSize = 40.dp
private val LocalPlayerMoreMenu = staticCompositionLocalOf<MoreMenuState?> { null }

private class MoreMenuState {
    var coordinates: LayoutCoordinates? = null
    var anchor by mutableStateOf<MenuAnchor?>(null)
    var expanded by mutableStateOf(false)

    fun open(source: LayoutCoordinates?, backdrop: Backdrop, color: Color) {
        val host = coordinates ?: return
        if (source == null || !source.isAttached || !host.isAttached) return
        anchor = MenuAnchor(Rect(host.localPositionOf(source, Offset.Zero), source.size.toSize()), backdrop, color)
        expanded = true
    }

    fun closeImmediately() {
        expanded = false
        anchor = null
    }
}

private data class MenuAnchor(val bounds: Rect, val backdrop: Backdrop, val color: Color)

/** The menu is a sibling of the player layer, so the page can blur without blurring the menu. */
@Composable
internal fun PortraitPlayerMenuHost(
    onOpenStylePage: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentAlpha: Float = 1f,
    onOpenInfo: () -> Unit = {},
    onOpenPlaylist: () -> Unit = {},
    dialogVisible: Boolean = false,
    dialog: @Composable BoxScope.(Backdrop, PlayerDialogProgress) -> Unit = { _, _ -> },
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    if (!enabled) {
        Box(Modifier.fillMaxSize().then(modifier), content = content)
        return
    }

    val menu = remember { MoreMenuState() }
    val pageBackdrop = rememberLayerBackdrop()
    val progress = remember { Animatable(0f) }
    val dialogProgress = remember { Animatable(0f) }
    val anchor = menu.anchor
    val visible = anchor != null
    var navigatingToStyle by remember { mutableStateOf(false) }

    LaunchedEffect(menu.expanded, visible, navigatingToStyle) {
        if (!visible) {
            progress.snapTo(0f)
        } else if (!navigatingToStyle) {
            progress.animateTo(
                if (menu.expanded) 1f else 0f,
                spring(dampingRatio = 0.92f, stiffness = 420f, visibilityThreshold = 0.001f)
            )
            if (!menu.expanded) menu.anchor = null
        }
    }

    // 进样式页时整个页面平滑淡出，菜单保持展开状态不缩成圆，随 contentAlpha 一起淡出；
    // 等完全淡出到 0 后再悄悄归位，杜绝圆圈残留与闪烁。
    LaunchedEffect(contentAlpha, navigatingToStyle) {
        if (navigatingToStyle && contentAlpha <= 0.01f) {
            progress.snapTo(0f)
            menu.closeImmediately()
            navigatingToStyle = false
        }
    }

    BackHandler(visible) {
        if (!dialogVisible) menu.expanded = false
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { menu.coordinates = it }) {
        CompositionLocalProvider(LocalPlayerMoreMenu provides menu) {
            Box(
                Modifier.fillMaxSize()
                    .then(modifier)
                    .then(if (visible) Modifier.clearAndSetSemantics {} else Modifier)
                    .layerBackdrop(pageBackdrop, captureEnabled = { visible })
                    .graphicsLayer {
                        // Keep the player blurred throughout the dialog. The sibling menu layer
                        // adds blur above it; it cannot blur content outside its own subtree.
                        val navigationFade = if (navigatingToStyle) contentAlpha.coerceIn(0f, 1f) else 1f
                        val radius = if (visible) 20.dp.toPx() * progress.value.coerceIn(0f, 1f) * navigationFade else 0f
                        renderEffect = if (android.os.Build.VERSION.SDK_INT >= 31 && radius >= 0.5f) {
                            BlurEffect(radius, radius, TileMode.Clamp)
                        } else null
                    },
                content = content
            )
        }
        if (anchor != null) {
            // 背景遮罩完全透明（取消黑底变暗，仅保留纯净模糊效果）
            if (!dialogVisible) {
                Box(
                    Modifier.fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = "收起菜单"
                        ) { menu.expanded = false }
                )
            }
            // Share the dialog's opening AND closing progress. The page stays blurred while
            // the menu softly loses/regains focus, with no boolean-driven blur jump.
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = if (navigatingToStyle) contentAlpha else 1f
                        val radius = 20.dp.toPx() * dialogProgress.value.coerceIn(0f, 1f)
                        renderEffect = if (android.os.Build.VERSION.SDK_INT >= 31 && radius >= 0.5f) {
                            BlurEffect(radius, radius, TileMode.Clamp)
                        } else null
                    }
            ) {
                PlayerMoreMenuSurface(
                    anchor = anchor,
                    progress = progress.value.coerceIn(0f, 1f),
                    expanded = menu.expanded && !dialogVisible && !navigatingToStyle,
                    backdrop = pageBackdrop,
                    onOpenStyle = {
                        navigatingToStyle = true
                        onOpenStylePage()
                    },
                    onOpenInfo = onOpenInfo,
                    onOpenPlaylist = onOpenPlaylist
                )
            }
            if (dialogVisible) {
                // 弹窗传入 pageBackdrop（未模糊的原始高保真层），
                // 由 Liquify 自带的单层玻璃着色器进行实时真实折射渲染，杜绝双重模糊泛白。
                dialog(pageBackdrop, dialogProgress)
            }
        }
        overlay()
    }
}

@Composable
internal fun PlayerMoreMenuButton(backdrop: Backdrop, contentColor: Color, interactive: Boolean = true) {
    val menu = LocalPlayerMoreMenu.current.takeIf { interactive }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val visible = menu?.anchor == null
    Box(
        Modifier.size(MoreButtonSize)
            .onGloballyPositioned { coordinates = it },
        contentAlignment = Alignment.Center
    ) {
        if (visible) {
            val press = rememberInteractiveHighlight()
            Box(
                Modifier.fillMaxSize()
                    .liquify(
                        shape = CircleShape, backdrop = backdrop,
                        interaction = press,
                        dragging = menu != null, stretching = false, interactiveHighlight = false,
                        layerBlock = {
                            val scale = 1f + 0.15f * press.pressProgress
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                    .then(if (menu == null) Modifier else Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) { menu.open(coordinates, backdrop, contentColor) }),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MoreHoriz, "更多操作", Modifier.size(22.dp), tint = contentColor)
            }
        }
    }
}

@Composable
private fun PlayerMoreMenuSurface(
    anchor: MenuAnchor,
    progress: Float,
    expanded: Boolean,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onOpenStyle: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenPlaylist: () -> Unit
) {
    val density = LocalDensity.current
    val width = with(density) { anchor.bounds.width.toDp() }
    val height = with(density) { anchor.bounds.height.toDp() }
    val availableWidth = with(density) { anchor.bounds.right.toDp() } - 16.dp
    val menuWidth = lerp(width, 132.dp.coerceAtMost(availableWidth).coerceAtLeast(width), progress)
    val menuHeight = lerp(height, 148.dp, progress)
    val corner = lerp(height / 2, 16.dp, progress)
    val glass = LocalGlassMaterial.current
    val stretch = rememberInteractiveHighlight()
    Box(
        Modifier
            // The right edge and top are shared with the original button throughout the morph.
            .offset {
                IntOffset((anchor.bounds.right - menuWidth.toPx()).roundToInt(), anchor.bounds.top.roundToInt())
            }
            .size(menuWidth, menuHeight)
            .then(modifier)
            .liquify(
                shape = RoundedCornerShape(corner),
                backdrop = backdrop,
                material = glass,
                interaction = stretch,
                dragging = true,
                stretching = true,
                interactiveHighlight = false
            )
    ) {
        if (progress < 0.48f) {
            Box(Modifier.align(Alignment.TopEnd).size(width, height), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.MoreHoriz, contentDescription = null,
                    modifier = Modifier.size(22.dp).graphicsLayer { alpha = 1f - progress / 0.48f },
                    tint = anchor.color
                )
            }
        }
        if (progress > 0.40f) {
            Column(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = ((progress - 0.40f) / 0.50f).coerceIn(0f, 1f) }
                    .padding(vertical = 8.dp)
            ) {
                listOf(
                    "播放器样式" to onOpenStyle,
                    "歌曲信息" to onOpenInfo,
                    "加入歌单" to onOpenPlaylist
                ).forEach { (label, action) ->
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = expanded && progress >= 0.78f,
                            role = Role.Button,
                            onClick = action
                        ).padding(start = 20.dp, end = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(label, color = anchor.color,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
