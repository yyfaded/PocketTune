package com.pocket.tune.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

import androidx.compose.ui.graphics.isSpecified

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.content.Intent
import android.net.Uri
import com.pocket.tune.ui.components.PocketToast as Toast
import com.pocket.tune.ui.home.LocalProfileBackdropCoordinator
import com.pocket.tune.ui.home.RegisterProfileBackdropAnimation
import com.pocket.tune.ui.home.RegisterProfileScrollTarget
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.DialogProperties
import kotlin.math.absoluteValue
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import com.pocket.tune.RoundedPlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import com.pocket.tune.ui.effect.BgEffectBackground
import com.pocket.tune.ui.effect.rememberFrameTimeSeconds
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocket.tune.R
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.AppIconSwitchIcon
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.AuthStatus
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.homeFlowKind
import com.pocket.tune.data.repo.playerFlowKind
import com.pocket.tune.ui.components.ScreenCorners
import com.pocket.tune.ui.components.rememberScreenCornerRadiusDp
import com.pocket.tune.ui.components.SettingsSliderThumb
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.flClashCardShadow
import android.graphics.BlurMaskFilter
import android.graphics.Paint as FrameworkPaint
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.pocket.tune.ui.components.SettingsSliderTrackHeight
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.AndroidAospLatinFontFamily
import com.pocket.tune.ui.theme.pocketTuneAccentColor
import androidx.compose.ui.viewinterop.AndroidView
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.components.LiquidSlider
import com.hakim.liquify.catalog.ui.components.LiquidToggle
import com.hakim.liquify.backdrops.rememberCanvasBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.liquify
import com.hakim.liquify.shadow.Shadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class ProfileRoute { HOME, THEME, DISPLAY, DISCLAIMER, ABOUT, FEEDBACK, FONT, MATERIAL, MATERIAL_TUNING, NAV_MATERIAL_TUNING, OPEN_SOURCE, FLOW, ISLAND }
private data class ProfileEntry(val route: ProfileRoute, val title: String, val icon: ImageVector)
private data class ThemeSwatch(val index: Int, val color: Color)

private enum class AppearanceResetPage(@androidx.annotation.StringRes val title: Int) {
    DISPLAY(R.string.profile_display),
    THEME(R.string.profile_theme),
    MATERIAL(R.string.profile_glass),
    PLAYBACK_BACKGROUND(R.string.flow_title);

    fun restore(settings: AppAppearanceSettings): AppAppearanceSettings {
        val defaults = AppAppearanceSettings()
        return when (this) {
            DISPLAY -> settings.copy(
                languageTag = defaults.languageTag,
                fontFamily = defaults.fontFamily,
                textScale = defaults.textScale,
                customTextScaleEnabled = defaults.customTextScaleEnabled
            )
            THEME -> settings.copy(
                themeColorIndex = defaults.themeColorIndex,
                customThemeColors = defaults.customThemeColors,
                colorStyle = defaults.colorStyle,
                themeMode = defaults.themeMode,
                pureBlack = defaults.pureBlack,
                tabAnimation = defaults.tabAnimation,
                appIconStyle = defaults.appIconStyle
            )
            MATERIAL -> settings.copy(
                glassMaterialMode = defaults.glassMaterialMode,
                dockUiMaterialMode = defaults.dockUiMaterialMode,
                dockAutoCollapse = defaults.dockAutoCollapse
            )
            PLAYBACK_BACKGROUND -> settings.copy(
                flowHomeStyle = defaults.flowHomeStyle,
                flowPlayerStyle = defaults.flowPlayerStyle,
                flowHomeAppleSpeed = defaults.flowHomeAppleSpeed,
                flowHomeBeautifulSpeed = defaults.flowHomeBeautifulSpeed,
                flowPlayerAppleSpeed = defaults.flowPlayerAppleSpeed,
                flowPlayerBeautifulSpeed = defaults.flowPlayerBeautifulSpeed,
                flowBeautifulBlur = defaults.flowBeautifulBlur,
                flowBeautifulBrightness = defaults.flowBeautifulBrightness,
                flowPauseWithMusic = defaults.flowPauseWithMusic
            )
        }
    }
}

private val LocalProfileFlowActive = compositionLocalOf { false }
// FlClash's _Hideable leaves the source tile's layout in place while the route
// paints its moving copy. Without this, both copies are visible during push/pop.
private val LocalHiddenTransitionSource = compositionLocalOf<ProfileRoute?> { null }

@Composable
private fun Modifier.hideTransitionSource(route: ProfileRoute): Modifier {
    val hidden = LocalHiddenTransitionSource.current == route
    return this.graphicsLayer { alpha = if (hidden) 0f else 1f }
}

@Composable
internal fun profileFlowPageColor(colors: ColorScheme): Color =
    if (LocalProfileFlowActive.current) profilePageColor(colors).copy(alpha = 0f) else profilePageColor(colors)

internal val LocalUIMaterialMode = compositionLocalOf { 1 }
internal val LocalUIGlassPresence = compositionLocalOf { 1f }

/**
 * 宿主根层背景的录制层（只在「容器里真的画了这份背景」时才有值）。
 *
 * 用户 2026-10-30（第六轮）：二级页左上角那枚返回键"材质看着是透明的"。旧实现给它垫的取样层是
 * `rememberCanvasBackdrop { drawRect(pageBg) }` —— 一层纯色，玻璃折射纯色等于什么都不折射，
 * 只剩边缘高光，看上去就是块空玻璃。这里把转场容器里正在显示的那份背景层（流光 / 静止封面 /
 * 纯色）直接交给返回键当取样源，玻璃里才是真的在流的东西。
 */
internal val LocalProfileFlowBackdrop = compositionLocalOf<Backdrop?> { null }

private val LocalProfileMenuBackdrop = compositionLocalOf<Backdrop?> { null }
private val LocalProfileMenuCaptureActive = compositionLocalOf<MutableState<Boolean>?> { null }
private val LocalProfileMenuBottomClearance = compositionLocalOf<() -> Dp> { { 16.dp } }
private class ProfileMenuOverlayEntry(
    val owner: Any,
    val content: @Composable () -> Unit
)
private class ProfileMenuOverlayHost(
    val entry: MutableState<ProfileMenuOverlayEntry?>,
    val originInWindow: MutableState<Offset>,
    val size: MutableState<IntSize>,
    val backdrop: Backdrop
)
private val LocalProfileMenuOverlayHost = compositionLocalOf<ProfileMenuOverlayHost?> { null }

@Composable
internal fun ProfileDrawerOverlayContainer(
    materialMode: Int,
    flowBackdrop: Backdrop?,
    menuBottomClearance: Dp,
    extraBackdropActive: () -> Boolean = { false },
    content: @Composable (drawerBackdrop: Backdrop) -> Unit
) {
    val drawerBackdrop = rememberLayerBackdrop()
    val drawerMenuCaptureActive = remember { mutableStateOf(false) }
    val drawerMenuOverlayEntry = remember { mutableStateOf<ProfileMenuOverlayEntry?>(null) }
    val drawerMenuRootOrigin = remember { mutableStateOf(Offset.Zero) }
    val drawerMenuRootSize = remember { mutableStateOf(IntSize.Zero) }
    val drawerMenuOverlayHost = remember(drawerBackdrop) {
        ProfileMenuOverlayHost(drawerMenuOverlayEntry, drawerMenuRootOrigin, drawerMenuRootSize, drawerBackdrop)
    }
    CompositionLocalProvider(
        LocalProfileMenuBackdrop provides drawerBackdrop,
        LocalProfileMenuCaptureActive provides drawerMenuCaptureActive,
        LocalProfileMenuOverlayHost provides drawerMenuOverlayHost,
        LocalProfileMenuBottomClearance provides { menuBottomClearance },
        LocalUIMaterialMode provides materialMode,
        LocalProfileFlowBackdrop provides flowBackdrop,
        LocalProfileFlowActive provides false
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    drawerMenuRootOrigin.value = it.positionInWindow()
                    drawerMenuRootSize.value = it.size
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        drawerBackdrop,
                        captureEnabled = {
                            drawerMenuCaptureActive.value ||
                                drawerMenuOverlayEntry.value != null ||
                                extraBackdropActive()
                        }
                    )
            ) {
                content(drawerBackdrop)
            }
            drawerMenuOverlayEntry.value?.content?.invoke()
        }
    }
}

/**
 * Popup is hosted in its own Android window. Map its screen coordinates back to
 * the captured Profile page so the glass always refracts the page behind it.
 */
private class ProfileWindowBackdrop(
    private val graphicsLayer: GraphicsLayer,
    private val sourceOriginOnScreen: () -> Offset?
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    private var inverseLayerScope: com.hakim.liquify.internal.InverseLayerScope? = null

    override fun DrawScope.drawBackdrop(
        density: androidx.compose.ui.unit.Density,
        coordinates: androidx.compose.ui.layout.LayoutCoordinates?,
        layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?
    ) {
        val consumer = coordinates ?: return
        val sourceOrigin = sourceOriginOnScreen() ?: return
        val offset = sourceOrigin - consumer.positionOnScreen()
        withTransform({
            if (layerBlock != null) {
                val scope = inverseLayerScope
                    ?: com.hakim.liquify.internal.InverseLayerScope().also { inverseLayerScope = it }
                with(scope) { inverseTransform(density, layerBlock) }
            }
            translate(offset.x, offset.y)
        }) {
            drawLayer(graphicsLayer)
        }
    }
}

private val themeSwatches = listOf(
    ThemeSwatch(0, Color(0xFF007AFF)), ThemeSwatch(2, Color(0xFFAF52DE)),
    ThemeSwatch(7, Color(0xFFFF2D55)), ThemeSwatch(4, Color(0xFFFF3B30)),
    ThemeSwatch(3, Color(0xFFFF9500)), ThemeSwatch(8, Color(0xFFFFCC00)),
    ThemeSwatch(1, Color(0xFF34C759)), ThemeSwatch(9, Color(0xFF8E8E93))
)

/**
 * 设置页"从行展开成全屏"的时长 = FlClash `OpenContainer.transitionDuration`
 * （lib/ui/open_container.dart:151-152）= 300ms，进场与退场同长。
 *
 * 注意：**不是** `SharedXPageTransition.duration`（lib/ui/page_transition.dart 里是 450ms）——
 * 那条路线只属于 SharedXPageRouteMixin，主题行走的是 `ListItem.open` → `OpenContainer`
 * （lib/ui/list.dart 移动端分支），到不了 450ms 那套。
 */
private const val PageTransitionMillis = 300

/**
 * 进 / 退场各要素在 300ms 时钟上的位置（用户 2026-10-30：把所有进入动画的时长统一，
 * 并且要求「新页面的选项出现时，别的东西（关于、头像、底栏）必须已经消失」）。
 *
 * 全部换算成毫秒（× 300ms）：
 *  · `ParentFadeSpanOpen = 0.36` → 下层页（首页设置列表 + 头像 + 其它内容）在 **约 108ms** 内淡到 0；
 *    （2026-10-30 第十八轮：用户要求恢复这条 —— 点进主题/显示语言/UI材质/播放背景/关于时，
 *      "除了被点那一行（白板 + 图标），其它任何地方都要淡出淡入"。中间几轮为了让光圈里只剩
 *      ghost 一份白，把它压到 0.10≈30ms，等于没有淡出，所以现在改回来。）
 *  · `RevealStart = 0.20` → 新页面内容从 **约 60ms** 就开始淡入，`RevealSpan = 0.20`
 *    → 到 **约 120ms** 完全显示（与 2026-10-28 原版一致）。
 *  · 退场保持原样（用户说退出已经很丝滑，不要动）：`DismissStart = 0.6` / `DismissSpan = 0.2`
 *    → 新页面在 raw 0.6→0.4（约 120ms）内淡出；`ParentFadeSpanClose = 0.55` → 下层页约 165ms 淡回。
 */
private const val ParentFadeSpanOpen = 0.36f
private const val ParentFadeSpanClose = 0.55f
private const val RevealStart = 0.2f
private const val RevealSpan = 0.2f
private const val DismissStart = 0.6f
private const val DismissSpan = 0.2f

/**
 * `AppShape.full` for an alert action (lib/ui/shape.dart:89-91, :51-53): a
 * `RoundedSuperellipseBorder` at radius 1000, which clamps to half the shortest side, so a 48dp
 * action reads as a capsule with continuous curvature rather than a circle.
 */
private val AlertActionShape: Shape = RoundedRectangle(1000.dp, RoundedCornerStyle.Continuous)

/** Recreates FlClash's mobile OpenContainer: grow the tapped row to a page, then fade the page in. */
/** Modal content hosted above the root navigation bar, in the same window. */
data class PlatformPickerHost(
    val materialMode: Int,
    val backdrop: Backdrop?,
    val onDismiss: () -> Unit,
    val onPick: (LoginPlatform) -> Unit
)

@Composable
fun ProfileHubScreen(
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    appearance: AppAppearanceSettings,
    playerState: com.pocket.tune.player.PlayerUiState = com.pocket.tune.player.PlayerUiState(),
    defaultCoverVariant: Int = 0,
    coverRotation: com.pocket.tune.player.CoverRotationState? = null,
    onTogglePlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onUpdateAppearance: (AppAppearanceSettings) -> Unit,
    onDetailVisibilityChanged: (Boolean) -> Unit = {},
    onIslandDrawerVisibilityChanged: (Boolean) -> Unit = {},
    onIslandDrawerHostChanged: ((@Composable () -> Unit)?) -> Unit = {},
    /**
     * 用户 2026-11-01（修）：导航复位请求计数。竞态场景 —— 用户一只手点首页（Tab 切走）、
     * 另一只手点开二级页：Tab 切走后二级页才完成导航，宿主随即发来复位请求。这里硬退回
     * 「我的」首页（取消在飞动画、复位时钟、上报 false），二级页不会滞留。
     */
    navigationResetRequest: Int = 0,
    /**
     * 登录平台选择弹窗的显隐回调。
     *
     * 弹窗的遮罩画在本页内部，层级低于 MainActivity 的底部玻璃导航栏 ——
     * 于是整屏压暗时只有导航栏是亮的（用户 2026-10-22 反馈）。宿主需要这个信号
     * 在自己的根层再补一层同透明度的遮罩，盖住导航栏那条。
     * 用户 2026-10-31：宿主拿到信号后**只压暗、不再藏底栏**（藏掉就是"导航栏凭空消失"）。
     */
    onLoginPickerVisibilityChanged: (Boolean) -> Unit = {},
    onLoginPickerHostChanged: (PlatformPickerHost?) -> Unit = {},
    onAccountsHostChanged: ((@Composable () -> Unit)?) -> Unit = {},
    dismissLoginPickerRequest: Int = 0,
    loginPickerProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    /**
     * 全屏扫码登录页的显隐回调（用户 2026-10-31：与上面的弹窗信号拆开上报）——
     * 扫码页是整页内容，宿主要把底栏整个藏起来；平台选择弹窗只压暗、不藏。
     */
    onQrLoginVisibilityChanged: (Boolean) -> Unit = {},
    onLoginScreenHostChanged: ((@Composable () -> Unit)?) -> Unit = {},
    /**
     * 宿主根层那条背景（首页/我的那一档：流光 / 静止封面 / 纯色）的**录制层**。
     *
     * 用户 2026-10-30（第六十一轮）：点进主题、UI材质、播放背景这些二级页时，
     * 容器里必须**从一开始就是这一页自己的背景**（关于页就是"点开直接有 OS3 背景"），
     * 而不要先铺一层不透明的页面底色、等动画结束才"啪"地出现背景。
     * 有了这条录制层，就能把背景原封不动地画进容器里 —— 同一帧、同一份像素，
     * 不需要再起第二份流光渲染。
     */
    flowBackdrop: Backdrop? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val clock = remember { Animatable(1f) }
    // 转场容器里那份背景的坐标：把宿主背景录制层按屏幕原点对齐画进容器。
    var flowSheetCoordinates by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var themeListState by remember { mutableStateOf(LazyListState(0, 0)) }
    var displayListState by remember { mutableStateOf(LazyListState(0, 0)) }
    // 关于页列表状态提升到宿主层：进免责声明等二级页时 AboutPage 会离开组合，
    // 内部 remember 的列表状态会被丢弃，返回时关于页就"回到最顶上"了。
    var aboutListState by remember { mutableStateOf(LazyListState(0, 0)) }
    var feedbackListState by remember { mutableStateOf(LazyListState(0, 0)) }
    val homeListState = rememberLazyListState()
    var materialListState by remember { mutableStateOf(LazyListState(0, 0)) }
    var tuningListState by remember { mutableStateOf(LazyListState(0, 0)) }
    var navTuningListState by remember { mutableStateOf(LazyListState(0, 0)) }
    val pageBackdrop = rememberLayerBackdrop()
    val menuCaptureActive = remember { mutableStateOf(false) }
    val menuOverlayEntry = remember { mutableStateOf<ProfileMenuOverlayEntry?>(null) }
    val menuRootOrigin = remember { mutableStateOf(Offset.Zero) }
    val menuRootSize = remember { mutableStateOf(IntSize.Zero) }
    val menuBackdrop = if (flowBackdrop != null) rememberCombinedBackdrop(flowBackdrop, pageBackdrop) else pageBackdrop
    val menuOverlayHost = remember(menuBackdrop) {
        ProfileMenuOverlayHost(menuOverlayEntry, menuRootOrigin, menuRootSize, menuBackdrop)
    }
    var pageOriginOnScreen by remember { mutableStateOf<Offset?>(null) }
    var route by remember { mutableStateOf(ProfileRoute.HOME) }
    var routeVisitNonce by remember { mutableIntStateOf(0) }
    RegisterProfileScrollTarget(homeListState, active = route == ProfileRoute.HOME)
    RegisterProfileScrollTarget(themeListState, active = route == ProfileRoute.THEME)
    RegisterProfileScrollTarget(displayListState, active = route == ProfileRoute.DISPLAY)
    RegisterProfileScrollTarget(aboutListState, active = route == ProfileRoute.ABOUT)
    RegisterProfileScrollTarget(feedbackListState, active = route == ProfileRoute.FEEDBACK)
    RegisterProfileScrollTarget(materialListState, active = route == ProfileRoute.MATERIAL)
    RegisterProfileScrollTarget(tuningListState, active = route == ProfileRoute.MATERIAL_TUNING)
    RegisterProfileScrollTarget(navTuningListState, active = route == ProfileRoute.NAV_MATERIAL_TUNING)
    var transitioning by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(true) }
    var interruptedOpening by remember { mutableStateOf(false) }
    var sourceRoute by remember { mutableStateOf(ProfileRoute.THEME) }
    var sourceBounds by remember { mutableStateOf<Rect?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val rowBoundsInWindow = remember { mutableStateMapOf<ProfileRoute, Rect>() }
    val routeSourceBounds = remember { mutableStateMapOf<ProfileRoute, Rect>() }
    val parentRoutes = remember { mutableStateMapOf<ProfileRoute, ProfileRoute>() }
    var cacheSize by remember { mutableStateOf(0L) }

    // This tab stays composed behind Home. Only About displays the recursive cache scan;
    // do not compete with artwork and playback I/O during cold start.
    if (route == ProfileRoute.ABOUT) {
        LaunchedEffect(context) {
            cacheSize = withContext(Dispatchers.IO) { cacheDirSize(context) }
        }
    }

    var animationJob by remember { mutableStateOf<Job?>(null) }

    // 用户 2026-11-01（修）：宿主的导航复位请求（切 Tab 时二级页滞留的竞态兜底）。

    var resetPage by remember { mutableStateOf<AppearanceResetPage?>(null) }
    val capturePageBackdrop = remember {
        { menuCaptureActive.value || resetPage != null }
    }
    // 账号：登录平台弹窗 / 账号浮层 / 扫码登录页
    var showLoginPicker by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showAccounts by remember { mutableStateOf(false) }
    var loginPlatform by rememberSaveable { mutableStateOf<LoginPlatform?>(null) }

    LaunchedEffect(navigationResetRequest) {
        if (navigationResetRequest <= 0) return@LaunchedEffect
        animationJob?.cancel()
        animationJob = null
        route = ProfileRoute.HOME
        transitioning = false
        opening = false
        interruptedOpening = false
        clock.snapTo(0f)
        showLoginPicker = false
        loginPlatform = null
        showAccountMenu = false
        showAccounts = false
        menuCaptureActive.value = false
        resetPage = null
        onIslandDrawerVisibilityChanged(false)
        onIslandDrawerHostChanged(null)
        onDetailVisibilityChanged(false)
        Unit
    }
    // 弹窗显隐上报给宿主（MainActivity 要在导航栏那一层补遮罩）。
    val loginPickerReporter = rememberUpdatedState(onLoginPickerVisibilityChanged)
    val qrLoginReporter = rememberUpdatedState(onQrLoginVisibilityChanged)
    // 两个信号分开报（用户 2026-10-31）：平台选择弹窗 = 宿主把底栏压暗（不藏）；
    // 全屏扫码页 = 宿主把底栏藏掉（整页内容，底栏浮在上面会穿帮）。
    LaunchedEffect(showLoginPicker, loginPlatform) {
        loginPickerReporter.value(showLoginPicker && loginPlatform == null)
    }
    LaunchedEffect(dismissLoginPickerRequest) {
        if (dismissLoginPickerRequest > 0) showLoginPicker = false
    }
    fun setLoginTarget(platform: LoginPlatform?) {
        loginPlatform = platform
        qrLoginReporter.value(platform != null)
        loginPickerReporter.value(showLoginPicker && platform == null)
    }
    LaunchedEffect(loginPlatform) {
        qrLoginReporter.value(loginPlatform != null)
    }
    DisposableEffect(Unit) {
        onDispose {
            loginPickerReporter.value(false)
            qrLoginReporter.value(false)
        }
    }

    // 真实账号状态。AuthManager 是唯一数据源（已落 SharedPreferences 持久化），
    // 界面只从它派生展示模型 —— 不再有"内存里假装登录"的那一层。
    val tuneApp = remember(context) { context.applicationContext as? PocketTuneApp }
    val authManager = tuneApp?.authManager
    val noAccounts = remember { MutableStateFlow<Map<MusicAccountKey, MusicAccount>>(emptyMap()) }
    val noActiveAccountKey = remember { MutableStateFlow<MusicAccountKey?>(null) }
    val idleStatus = remember { MutableStateFlow<AuthStatus>(AuthStatus.Idle) }
    val accounts by (authManager?.loggedInAccounts ?: noAccounts).collectAsStateWithLifecycle()
    val activeAccountKey by (authManager?.activeAccountKey ?: noActiveAccountKey).collectAsStateWithLifecycle()
    val activeAccount: MusicAccount? = remember(accounts, activeAccountKey) {
        activeAccountKey?.let { accounts[it] } ?: accounts.values.minByOrNull { it.loginTimeMs }
    }
    val accountProfile: AccountProfile? = remember(activeAccount) { activeAccount?.toAccountProfile() }
    val backdropCoordinator = LocalProfileBackdropCoordinator.current
    RegisterProfileBackdropAnimation(
        active = transitioning ||
            menuOverlayEntry.value != null ||
            resetPage != null ||
            showAccountMenu
    )
    LaunchedEffect(route, accountProfile, cacheSize, showLoginPicker, showAccounts, backdropCoordinator) {
        backdropCoordinator?.bump(900L)
        Unit
    }

    fun navigateTo(entry: ProfileEntry, from: ProfileRoute) {
        if (route == entry.route && opening) return
        val measured = rowBoundsInWindow[entry.route]
        val source = measured?.let {
            Rect(it.left - rootOrigin.x, it.top - rootOrigin.y, it.right - rootOrigin.x, it.bottom - rootOrigin.y)
        }
        if (source != null) {
            routeSourceBounds[entry.route] = source
        }
        animationJob?.cancel()
        animationJob = scope.launch {
            // Initialise the clock before the new route enters composition.
            clock.snapTo(0f)
            // 退出二级/嵌套页后重进一律复位至顶部（同步重建全新 LazyListState(0, 0)，
            // 严禁在目标页尚未组合前调用挂起函数 scrollToItem —— 否则 waitForFirstLayout 会永久挂起导致点不进去）。
            when (entry.route) {
                ProfileRoute.THEME -> themeListState = LazyListState(0, 0)
                ProfileRoute.DISPLAY -> displayListState = LazyListState(0, 0)
                ProfileRoute.ABOUT -> aboutListState = LazyListState(0, 0)
                ProfileRoute.FEEDBACK -> feedbackListState = LazyListState(0, 0)
                ProfileRoute.MATERIAL -> materialListState = LazyListState(0, 0)
                ProfileRoute.MATERIAL_TUNING -> tuningListState = LazyListState(0, 0)
                ProfileRoute.NAV_MATERIAL_TUNING -> navTuningListState = LazyListState(0, 0)
                else -> Unit
            }
            routeVisitNonce++
            sourceRoute = entry.route
            sourceBounds = source ?: routeSourceBounds[entry.route]
            parentRoutes[entry.route] = from
            route = entry.route
            opening = true
            interruptedOpening = false
            transitioning = true
            onDetailVisibilityChanged(true)
            // Let the destination page compose, lay out and paint while the aperture is still
            // sitting exactly on the tapped row. That first composition is the one expensive frame
            // of a settings page — paying it before the clock starts is what keeps the expansion
            // itself smooth on the very first visit; later visits are already warm and these two
            // frames cost nothing visible.
            repeat(2) { withFrameNanos { } }
            clock.animateTo(1f, tween(PageTransitionMillis, easing = LinearEasing))
            transitioning = false
        }
    }

    fun closePage() {
        if (route == ProfileRoute.HOME) return
        if (!opening && transitioning) return
        val closingRoute = route
        val targetRoute = parentRoutes[closingRoute] ?: ProfileRoute.HOME
        val closingSource = routeSourceBounds[closingRoute] ?: rowBoundsInWindow[closingRoute]?.let {
            Rect(it.left - rootOrigin.x, it.top - rootOrigin.y, it.right - rootOrigin.x, it.bottom - rootOrigin.y)
        } ?: Rect(
            left = 20f,
            top = 300f,
            right = 20f + 360f * density.density,
            bottom = 300f + 56f * density.density
        )
        animationJob?.cancel()
        animationJob = scope.launch {
            val currentVal = clock.value.coerceIn(0f, 1f)
            // Keep the forward curve when Back interrupts an unfinished opening.
            interruptedOpening = transitioning && opening && currentVal < 1f
            sourceRoute = closingRoute
            sourceBounds = closingSource
            opening = false
            transitioning = true
            // 用户 2026-10-31：退出二级页时底栏必须和头像/「我的」大字**同步**淡入。
            // 旧实现把 onDetailVisibilityChanged 压在整段关闭动画【结束之后】才调用 ——
            // 父页内容随关闭动画本身淡回来了，底栏却要等动画全部跑完才开始自己那 260ms
            // 淡入，合起来就是「头像早就出现了，导航栏还慢一秒」。（第七轮怕它在父页重排
            // 时来回蹭才压到动画后；第九轮注释写着「关闭动画第一帧就放出来」，但代码一直
            // 没跟上，实际还是第七轮的行为。）现在真的在关闭动画第一帧放出来：底栏的
            // 260ms 淡入与父页淡入同时开始、同时结束；起始几帧底栏几乎还看不见，父页
            // 重排的任何抖动都发生在近透明段里，不会重现第七轮的「一抽一抽」。
            // 只在退回首页时放；退到别的二级页时底栏继续藏着（交给结尾那次统一判定）。
            if (targetRoute == ProfileRoute.HOME) {
                onDetailVisibilityChanged(false)
            }
            val remaining = (currentVal * PageTransitionMillis).toInt().coerceAtLeast(10)
            // The reverse trip composes the parent page again (it was dropped when the previous
            // transition settled), so it gets the same two quiet frames before the clock moves.
            repeat(2) { withFrameNanos { } }
            clock.animateTo(0f, tween(remaining, easing = LinearEasing))
            route = targetRoute
            transitioning = false
            onDetailVisibilityChanged(targetRoute != ProfileRoute.HOME)
            clock.snapTo(1f)
        }
    }

    // Reading the transition clock in composition would recompose this whole screen — and with it
    // the page being pushed, which is the expensive one — on every single frame of the animation.
    // Keying the handler on `transitioning` alone leaves the composition untouched and lets the
    // draw phase own the clock.
    BackHandler(enabled = route != ProfileRoute.HOME || transitioning) { closePage() }

    // 用户 2026-10-30（第六轮）：点「关于」时背景**不许瞬间变成纯色**（那是上一版把关于页
    // 也塞进「不启用流光」名单的副作用 —— 转场容器填的是不透明页面底色，一点就被纯色盖住）。
    // 关于页自己有 BgEffectBackground 全屏铺着（OS 3 流光呼吸 / OS 2 柔和光晕 / OS 1 纯净静态），
    // 到了之后完全盖住下面的流光，所以这里对 ABOUT 保持"流行为激活"（容器填充透明，转场
    // 过程中不出现纯色板）；只有真正的纯文字说明页（免责声明 / 开源许可）才压成不透明底色。
    val hasRealMusic = playerState.hasQueue && playerState.songId != null && playerState.songId != 0L && playerState.songId != -1L && playerState.queueCovers.isNotEmpty()
    // Let the root background complete its 720ms crossfade before this page
    // becomes opaque; otherwise it hides the outgoing flow in a single frame.
    var retainFlowBackground by remember { mutableStateOf(hasRealMusic) }
    LaunchedEffect(hasRealMusic) {
        if (hasRealMusic) retainFlowBackground = true
        else {
            delay(760)
            retainFlowBackground = false
        }
    }
    val flowActive = (hasRealMusic || retainFlowBackground) &&
        route != ProfileRoute.DISCLAIMER &&
        route != ProfileRoute.OPEN_SOURCE &&
        parentRoutes[route] != ProfileRoute.DISCLAIMER &&
        parentRoutes[route] != ProfileRoute.OPEN_SOURCE
    // 容器里要不要画"这一页自己的背景"（用户 2026-10-30 第六十一轮）：
    // 有宿主背景录制层、且当前路由启用流光（= 页面自身底色是透明的）时才需要 ——
    // 这时容器的填充改成透明，由容器内那句 Canvas 把背景层画进来。
    //
    // 关于页要排除：它自带 OS 3/2/1 效果背景，用户明确要求关于页不许出现流光，
    // 所以它继续用原来的不透明页面底色 + 自己的背景淡入。
    val flowSheetVisible = flowBackdrop != null && flowActive && route != ProfileRoute.ABOUT

    // 用户 2026-10-30：菜单玻璃要实时折射宿主流光 —— 页面落定后容器不再画
    // sheetBackdrop（只有转场动画期间才画），pageBackdrop 录制层里就只剩页面内容
    // 和纯色底，菜单底部因此是一层白雾而不是正在动的流光。这里把宿主根层那条
    // 流光背景（flowBackdrop，MainActivity 传入的同一份 LayerBackdrop）并进菜单
    // 采样源：开着流光时菜单底部折射的就是实时流光；没开流光或关于页（自带背景）
    // 保持原来的 pageBackdrop 采样。
    val pageWindowBackdrop = remember(pageBackdrop) {
        ProfileWindowBackdrop(pageBackdrop.graphicsLayer) { pageOriginOnScreen }
    }
    val flowWindowBackdrop = remember(flowBackdrop) {
        (flowBackdrop as? com.hakim.liquify.backdrops.LayerBackdrop)?.let {
            ProfileWindowBackdrop(it.graphicsLayer) { pageOriginOnScreen }
        }
    }
    val popupBackdrop = if (flowSheetVisible && flowWindowBackdrop != null) {
        rememberCombinedBackdrop(flowWindowBackdrop, pageWindowBackdrop)
    } else {
        pageWindowBackdrop
    }

    val dockOccupiedHeightProvider = com.pocket.tune.ui.navigation.LocalDockOccupiedHeight.current
    val fallbackDockTopFromBottom = systemBarsBottom + 142.dp
    val menuBottomClearanceProvider: () -> Dp = remember(dockOccupiedHeightProvider, fallbackDockTopFromBottom) {
        {
            val occupied = dockOccupiedHeightProvider()
            val base = if (occupied > 0.dp) occupied else fallbackDockTopFromBottom
            base + 12.dp
        }
    }

    CompositionLocalProvider(
        LocalProfileMenuBackdrop provides popupBackdrop,
        LocalProfileMenuCaptureActive provides menuCaptureActive,
        LocalProfileMenuOverlayHost provides menuOverlayHost,
        LocalProfileMenuBottomClearance provides menuBottomClearanceProvider,
        LocalUIMaterialMode provides appearance.glassMaterialMode,
        // 返回键的取样源：容器里正在画背景时把那份录制层交给它（见 LocalProfileFlowBackdrop 注释）。
        LocalProfileFlowBackdrop provides (if (flowSheetVisible) flowBackdrop else null),
        LocalHiddenTransitionSource provides (if (transitioning && sourceBounds != null) sourceRoute else null),
        LocalProfileFlowActive provides flowActive
    ) {
    Box(Modifier.fillMaxSize()
        .pointerInput(backdropCoordinator) {
            if (backdropCoordinator == null) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    backdropCoordinator.bump(1400L)
                }
            }
        }
        .onGloballyPositioned {
        menuRootOrigin.value = it.positionInWindow()
        menuRootSize.value = it.size
    }) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            // 节点保持常驻以避免弹窗开合时重排闪烁；只有弹窗需要采样时才录制整页。
            .layerBackdrop(pageBackdrop, captureEnabled = capturePageBackdrop)
            .onGloballyPositioned {
                rootOrigin = it.positionInWindow()
                pageOriginOnScreen = it.positionOnScreen()
            }
    ) {
        // The host owns the shared flowing background; this layer only provides the fallback.
        Box(Modifier.fillMaxSize().background(profileFlowPageColor(MaterialTheme.colorScheme)))
        // `fullWidth` is a layout constant; the clock itself is only ever read in the draw phase
        // below, so nothing in this composable depends on the animation value.
        val fullWidth = maxWidth
        val transitionParent = if (transitioning) parentRoutes[route] else null

        // ── 下层页 ──
        // 用户 2026-10-30（第十八轮）：点进二级页时，**除了被点那一行（白板 + 图标）之外，
        // 其它任何地方都要淡出淡入** —— 也就是这一整层（首页设置列表 / 头像 / 上一级页的列表）
        // 按转场时钟淡出，退回来时再淡回。必须用 `transitioning` 闸门：收尾 `clock.snapTo(1f)`
        // 之后 alpha 才会回到 1，否则它会永久停在透明。
        val subPageBottom = systemBarsBottom + 146.dp
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = if (transitioning) {
                (1f - clock.value / ParentFadeSpanOpen)
                    .coerceIn(0f, 1f)
            } else {
                1f
            }
        }) {
            if (route == ProfileRoute.HOME || transitionParent == ProfileRoute.HOME) {
                HomeSettingsPage(
                    systemBarsTop, systemBarsBottom, homeListState,
                    { entry -> navigateTo(entry, ProfileRoute.HOME) },
                    { page, bounds -> rowBoundsInWindow[page] = bounds },
                    account = accountProfile,
                    onLoginClick = {
                        menuCaptureActive.value = true
                        showLoginPicker = true
                    },
                    onAccountClick = {
                        menuCaptureActive.value = true
                        showAccountMenu = true
                    }
                )
            } else if (transitionParent == ProfileRoute.THEME) {
                ThemeSettingsPage(
                    systemBarsTop, subPageBottom, themeListState, appearance, onUpdateAppearance,
                    onMaterialRowPositioned = { rowBoundsInWindow[ProfileRoute.MATERIAL] = it },
                    onOpenMaterial = {
                        navigateTo(
                            ProfileEntry(ProfileRoute.MATERIAL, context.getString(R.string.profile_glass), Icons.Default.Layers),
                            ProfileRoute.THEME
                        )
                    },
                    onBack = ::closePage,
                    onRequestResetConfirm = { resetPage = AppearanceResetPage.THEME }
                )
            } else if (transitionParent == ProfileRoute.DISPLAY) {
                DisplaySettingsPage(
                    systemBarsTop, subPageBottom, displayListState, appearance, onUpdateAppearance,
                    onBack = ::closePage,
                    onRequestResetConfirm = { resetPage = AppearanceResetPage.DISPLAY }
                )
            } else if (transitionParent == ProfileRoute.MATERIAL) {
                MaterialSettingsPage(
                    systemBarsTop, subPageBottom, materialListState, appearance, onUpdateAppearance,
                    onTuningRowPositioned = { rowBoundsInWindow[ProfileRoute.MATERIAL_TUNING] = it },
                    onOpenTuning = {
                        navigateTo(
                            ProfileEntry(ProfileRoute.MATERIAL_TUNING, "UI材质调节", Icons.Default.Tune),
                            ProfileRoute.MATERIAL
                        )
                    },
                    onNavTuningRowPositioned = { rowBoundsInWindow[ProfileRoute.NAV_MATERIAL_TUNING] = it },
                    onOpenNavTuning = {
                        navigateTo(
                            ProfileEntry(
                                ProfileRoute.NAV_MATERIAL_TUNING,
                                context.getString(R.string.profile_navigation_ui_material_tuning),
                                Icons.Default.Tune
                            ),
                            ProfileRoute.MATERIAL
                        )
                    },
                    onBack = ::closePage,
                    onRequestResetConfirm = { resetPage = AppearanceResetPage.MATERIAL }
                )
            } else if (transitionParent == ProfileRoute.ABOUT) {
                AboutPage(
                    top = systemBarsTop,
                    bottom = subPageBottom,
                    cacheSize = cacheSize,
                    listState = aboutListState,
                    appIconStyle = appearance.appIconStyle,
                    onOpenSource = {
                        navigateTo(
                            ProfileEntry(ProfileRoute.OPEN_SOURCE, "开源项目与许可", Icons.Default.Security),
                            ProfileRoute.ABOUT
                        )
                    },
                    onDisclaimer = {
                        navigateTo(
                            ProfileEntry(ProfileRoute.DISCLAIMER, context.getString(R.string.profile_disclaimer), Icons.Default.Gavel),
                            ProfileRoute.ABOUT
                        )
                    },
                    onClearCache = {
                        scope.launch(Dispatchers.IO) {
                            clearCache(context)
                            val size = cacheDirSize(context)
                            withContext(Dispatchers.Main) {
                                cacheSize = size
                                toast(context, context.getString(R.string.profile_cache_cleared))
                            }
                        }
                    },
                    onBack = ::closePage,
                    onOpenSourceRowPositioned = { rowBoundsInWindow[ProfileRoute.OPEN_SOURCE] = it },
                    onDisclaimerRowPositioned = { rowBoundsInWindow[ProfileRoute.DISCLAIMER] = it },
                    menuMaterialMode = appearance.glassMaterialMode
                )
            }
        }

        if (route != ProfileRoute.HOME) {
            val detailPage: @Composable () -> Unit = {
                when (route) {
                    ProfileRoute.DISPLAY -> DisplaySettingsPage(
                        systemBarsTop, subPageBottom, displayListState, appearance, onUpdateAppearance,
                        onBack = ::closePage,
                        onRequestResetConfirm = { resetPage = AppearanceResetPage.DISPLAY }
                    )
                    ProfileRoute.THEME -> ThemeSettingsPage(
                        systemBarsTop, subPageBottom, themeListState, appearance, onUpdateAppearance,
                        onMaterialRowPositioned = { rowBoundsInWindow[ProfileRoute.MATERIAL] = it },
                        onOpenMaterial = {
                            navigateTo(
                                ProfileEntry(ProfileRoute.MATERIAL, context.getString(R.string.profile_glass), Icons.Default.Layers),
                                ProfileRoute.THEME
                            )
                        },
                        onBack = ::closePage,
                        onRequestResetConfirm = { resetPage = AppearanceResetPage.THEME }
                    )
                    ProfileRoute.FLOW -> key(routeVisitNonce) {
                        FlowSettingsPage(
                            systemBarsTop, subPageBottom, appearance, onUpdateAppearance, ::closePage,
                            onRequestResetConfirm = { resetPage = AppearanceResetPage.PLAYBACK_BACKGROUND }
                        )
                    }
                    ProfileRoute.ISLAND -> key(routeVisitNonce) {
                        MusicIslandSettingsPage(
                            top = systemBarsTop,
                            bottom = subPageBottom,
                            materialMode = appearance.glassMaterialMode,
                            onBack = ::closePage,
                            drawerBottom = systemBarsBottom,
                            onDrawerVisibilityChanged = onIslandDrawerVisibilityChanged,
                            onDrawerHostChanged = onIslandDrawerHostChanged
                        )
                    }
                    ProfileRoute.MATERIAL -> MaterialSettingsPage(
                        systemBarsTop, subPageBottom, materialListState, appearance, onUpdateAppearance,
                        onTuningRowPositioned = { rowBoundsInWindow[ProfileRoute.MATERIAL_TUNING] = it },
                        onOpenTuning = {
                            navigateTo(
                                ProfileEntry(ProfileRoute.MATERIAL_TUNING, "UI材质调节", Icons.Default.Tune),
                                ProfileRoute.MATERIAL
                            )
                        },
                        onNavTuningRowPositioned = { rowBoundsInWindow[ProfileRoute.NAV_MATERIAL_TUNING] = it },
                        onOpenNavTuning = {
                            navigateTo(
                                ProfileEntry(
                                    ProfileRoute.NAV_MATERIAL_TUNING,
                                    context.getString(R.string.profile_navigation_ui_material_tuning),
                                    Icons.Default.Tune
                                ),
                                ProfileRoute.MATERIAL
                            )
                        },
                        onBack = ::closePage,
                        onRequestResetConfirm = { resetPage = AppearanceResetPage.MATERIAL }
                    )
                    ProfileRoute.MATERIAL_TUNING -> MaterialTuningPage(
                        top = systemBarsTop,
                        bottom = subPageBottom,
                        currentMaterialMode = appearance.glassMaterialMode,
                        onSelectMaterialMode = { onUpdateAppearance(appearance.copy(glassMaterialMode = it)) },
                        onBack = ::closePage,
                        listState = tuningListState
                    )
                    ProfileRoute.NAV_MATERIAL_TUNING -> NavMaterialTuningPage(
                        top = systemBarsTop,
                        bottom = subPageBottom,
                        currentDockMaterialMode = appearance.dockUiMaterialMode,
                        onSelectDockMaterialMode = { onUpdateAppearance(appearance.copy(dockUiMaterialMode = it)) },
                        playerState = playerState,
                        defaultCoverVariant = defaultCoverVariant,
                        coverRotation = coverRotation,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onBack = ::closePage,
                        listState = navTuningListState
                    )
                    ProfileRoute.DISCLAIMER -> key(routeVisitNonce) {
                        DisclaimerPage(systemBarsTop, subPageBottom, ::closePage)
                    }
                    ProfileRoute.ABOUT -> AboutPage(
                        top = systemBarsTop,
                        bottom = subPageBottom,
                        cacheSize = cacheSize,
                        listState = aboutListState,
                        appIconStyle = appearance.appIconStyle,
                        onOpenSource = {
                            navigateTo(
                                ProfileEntry(ProfileRoute.OPEN_SOURCE, "开源项目与许可", Icons.Default.Security),
                                ProfileRoute.ABOUT
                            )
                        },
                        onDisclaimer = {
                            navigateTo(
                                ProfileEntry(ProfileRoute.DISCLAIMER, context.getString(R.string.profile_disclaimer), Icons.Default.Gavel),
                                ProfileRoute.ABOUT
                            )
                        },
                        onClearCache = {
                            scope.launch(Dispatchers.IO) {
                                clearCache(context)
                                val size = cacheDirSize(context)
                                withContext(Dispatchers.Main) {
                                    cacheSize = size
                                    toast(context, context.getString(R.string.profile_cache_cleared))
                                }
                            }
                        },
                        onBack = ::closePage,
                        onOpenSourceRowPositioned = { rowBoundsInWindow[ProfileRoute.OPEN_SOURCE] = it },
                        onDisclaimerRowPositioned = { rowBoundsInWindow[ProfileRoute.DISCLAIMER] = it },
                        menuMaterialMode = appearance.glassMaterialMode
                    )
                    ProfileRoute.OPEN_SOURCE -> key(routeVisitNonce) {
                        OpenSourceLicensesPage(
                            top = systemBarsTop,
                            bottom = subPageBottom,
                            onBack = ::closePage
                        )
                    }
                    ProfileRoute.FEEDBACK -> FeedbackSettingsPage(
                        top = systemBarsTop,
                        bottom = subPageBottom,
                        listState = feedbackListState,
                        onBack = ::closePage
                    )
                    ProfileRoute.FONT -> key(routeVisitNonce) {
                        FontFamilySelectionPage(
                            systemBarsTop, subPageBottom, appearance.fontFamily,
                            onSelect = { onUpdateAppearance(appearance.copy(fontFamily = it)) },
                            onBack = ::closePage
                        )
                    }
                    ProfileRoute.HOME -> Unit
                }
            }

            // ── FlClash OpenContainer（lib/ui/open_container.dart）容器形变展开/收起动画 ──
            // 进场：从被点击卡片 Bounds 展开至全屏，曲线上用 FastOutSlowIn（= Flutter
            // Curves.fastOutSlowIn），前 20% 保持卡片形态，20%~40% 二级页面淡入。
            // 退场：曲线上用同样的 fastOutSlowIn 反向（= Curves.fastOutSlowIn.flipped），
            // 60%~80% 二级页淡出、容器收缩回被点击卡片位置。
            // 光圈本身是直角矩形、没有圆角：ListItem.open 不传 closedShape，形状插值为 null，
            // 原版走的是 clipRect（open_container.dart 的 ShapeBorder.lerp(null, null, t)）。
            val source = sourceBounds ?: routeSourceBounds[route] ?: Rect(
                left = 20f,
                top = 300f,
                right = 20f + 360f * density.density,
                bottom = 300f + 56f * density.density
            )
            val animating = transitioning && sourceBounds != null
            val sourceHeight = with(density) { source.height.toDp() }
            val rowWidthDp = with(density) { source.width.toDp() }
            val fullWidthPx = with(density) { fullWidth.toPx() }
            val fullHeightPx = with(density) { maxHeight.toPx() }
            // 2026-10-30（第五十二轮）**逐行回退到 2026-10-28 原版**
            // （`PocketTune_20261028_133739` 的 `:656-750`）：
            //   容器填充 = lerp(卡片色, 页面色, fade)，圆角 = 该行轮廓 × (1 - progress)，
            //   被点行与页面内容共用同一条 fade（open 0.2→0.4 / close 0.6→0.4）。
            val sourceCardColor = profileCardColor(MaterialTheme.colorScheme)
            val pageColor = profilePageColor(MaterialTheme.colorScheme)
            // 手机屏幕自己那四个 R 角（用户 2026-10-30：这段检测要一直留着、只用一份）。
            // `rememberScreenCornerRadiusDp()` 走 `ScreenCorners`：首启从 WindowInsets 读一次、
            // 写进 prefs 永久缓存，之后每次读缓存，读不到就用 20dp 估值（不写缓存）。
            val screenCornerDp = rememberScreenCornerRadiusDp()
            val cornerStopPx = with(density) { screenCornerDp.coerceIn(0.dp, ScreenCorners.MaxStop).toPx() }
            val headerLiftPx = with(density) { (systemBarsTop + 2.dp).toPx() }
            val isClosing = !opening
            val closingNow = isClosing && !interruptedOpening

            val reusableClipPath = remember { Path() }
            val maxBandHeightPx = with(density) { 50.dp.toPx() }
            val useSettingsTransition = when (route) {
                ProfileRoute.DISPLAY,
                ProfileRoute.THEME,
                ProfileRoute.MATERIAL,
                ProfileRoute.FLOW,
                ProfileRoute.ISLAND,
                ProfileRoute.FEEDBACK,
                ProfileRoute.MATERIAL_TUNING,
                ProfileRoute.NAV_MATERIAL_TUNING -> true
                else -> false
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Keep one offscreen layer throughout the transition. The fade band
                        // still uses its original timing and mask, but the render target no
                        // longer changes strategy in the middle of each open/close animation.
                        compositingStrategy = if (animating && useSettingsTransition) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .drawWithContent {
                        if (!animating) {
                            drawContent()
                            return@drawWithContent
                        }
                        val raw = clock.value.coerceIn(0f, 1f)
                        if (opening && raw >= 0.99f) {
                            drawContent()
                            return@drawWithContent
                        }
                        val progress = FastOutSlowInEasing.transform(raw)
                        val start = 0.2f
                        val fade = ((raw - start) / 0.2f).coerceIn(0f, 1f)

                        val currentLeft = lerpFloat(source.left, 0f, progress)
                        val currentTop = lerpFloat(source.top, 0f, progress)
                        val currentRight = lerpFloat(source.right, fullWidthPx, progress)
                        val currentBottom = lerpFloat(source.bottom, fullHeightPx, progress)
                        val rect = Rect(currentLeft, currentTop, currentRight, currentBottom)

                        val targetContainerColor = if (flowActive && route != ProfileRoute.ABOUT) {
                            sourceCardColor.copy(alpha = 0f)
                        } else {
                            pageColor
                        }
                        val containerColor = lerpColor(sourceCardColor, targetContainerColor, fade)
                        val cornerRadii = sourceRowCornerRadii(sourceRoute)
                        val grow = (raw / 0.40f).coerceIn(0f, 1f)
                        val tlPx = if (progress >= 0.99f) 0f else lerpFloat(cornerRadii[0].toPx(), cornerStopPx, grow)
                        val trPx = if (progress >= 0.99f) 0f else lerpFloat(cornerRadii[1].toPx(), cornerStopPx, grow)
                        val brPx = if (progress >= 0.99f) 0f else lerpFloat(cornerRadii[2].toPx(), cornerStopPx, grow)
                        val blPx = if (progress >= 0.99f) 0f else lerpFloat(cornerRadii[3].toPx(), cornerStopPx, grow)
                        val maxRadius = maxOf(tlPx, trPx, brPx, blPx)
                        val canvas = drawContext.canvas

                        if (maxRadius > 0.5f) {
                            reusableClipPath.rewind()
                            reusableClipPath.addRoundRect(
                                RoundRect(
                                    rect,
                                    CornerRadius(tlPx, tlPx),
                                    CornerRadius(trPx, trPx),
                                    CornerRadius(brPx, brPx),
                                    CornerRadius(blPx, blPx)
                                )
                            )
                            drawPath(reusableClipPath, containerColor)
                            canvas.save()
                            try {
                                canvas.clipPath(reusableClipPath)
                                drawContent()
                            } finally {
                                canvas.restore()
                            }
                        } else {
                            drawRect(
                                color = containerColor,
                                topLeft = Offset(rect.left, rect.top),
                                size = Size(rect.width, rect.height)
                            )
                            canvas.save()
                            try {
                                canvas.clipRect(rect)
                                drawContent()
                            } finally {
                                canvas.restore()
                            }
                        }

                        // ── 底部展开淡化带（50dp）──
                        // 用户 2026-11-01：仅对 5 个二级页面（显示语言/主题/UI材质/播放背景/UI材质调节）
                        // 在展开（opening）过程中生效：
                        //  · 60ms 开始出现（高度从 0dp 在 20ms 内展开到 50dp，淡入 0→1）
                        //  · 80ms~220ms 稳定保持 50dp，顶端 100% 透明度、最底端 0% 透明度（归零）
                        //  · 彻底展开前 80ms（即 220ms~300ms）淡化带逐渐消失（淡出 1→0），300ms 彻底展开时刚好消失
                        if (animating && useSettingsTransition) {
                            val tMs = raw * PageTransitionMillis
                            if (tMs in 60f..300f) {
                                val (bandAlpha, bandHeight) = when {
                                    tMs < 80f -> {
                                        val p = ((tMs - 60f) / 20f).coerceIn(0f, 1f)
                                        p to (maxBandHeightPx * p)
                                    }
                                    tMs < 220f -> 1f to maxBandHeightPx
                                    else -> {
                                        val p = ((tMs - 220f) / 80f).coerceIn(0f, 1f)
                                        val factor = 1f - p
                                        factor to (maxBandHeightPx * factor)
                                    }
                                }
                                if (bandAlpha > 0f && bandHeight > 0.5f) {
                                    val bandTop = currentBottom - bandHeight
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to Color.Black,
                                            1f to Color.Black.copy(alpha = 1f - bandAlpha),
                                            startY = bandTop,
                                            endY = currentBottom
                                        ),
                                        topLeft = Offset(0f, bandTop),
                                        size = Size(size.width, bandHeight),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                            }
                        }
                    }
            ) {
                // 容器底色与关于页完全统一，白色随 fade 平滑消融，与二级页面内容自然交融

                // 1. 被点击卡片行内容（FlClash OpenContainer _closed 槽位，等比缩放并随卡片移动）
                // 用户 2026-10-30：这里**不再自带白底**。容器填充每一帧都把同一种 sourceCardColor
                // 画在这块区域下面（fade=0 时不透明、之后同步消融），行复制体再叠一层白底就是
                // 「白上叠白」——消融中段行区域白度 = 1-(fade)²，永远比四周更白，看起来就是
                // 主题/显示与语言/UI材质/播放背景/UI材质调节展开时那枚迟迟不散的白色文字胶囊。
                // 关于页的填充目标是实色页面底色（永不透明），胶囊融进整片白里所以从没人察觉。
                // 去掉这层后白色只剩容器填充一份：字、图标跟白色同步一起消失，与关于页一致。
                Box(
                    Modifier
                        .size(rowWidthDp, sourceHeight)
                        .graphicsLayer {
                            val raw = clock.value.coerceIn(0f, 1f)
                            val progress = FastOutSlowInEasing.transform(raw)
                            // 2026-10-30（第五十二轮，回退到 2026-10-28 原版）：
                            // 老代码里这块小白卡和二级页内容吃的是**同一条 fade**（open 0.2→0.4，
                            // 约 60~120ms；close 0.6→0.4）。中间几轮我给它单独拆过一条更快的曲线，
                            // 反而让"白卡"和"页面"错峰出现、看着像两块白。现在照原版合并回 fade：
                            // 被点行随页面淡入一起淡出（1 → 0），关闭时反过来淡淡现身。
                            val start = 0.2f
                            val fade = ((raw - start) / 0.2f).coerceIn(0f, 1f)

                            val currentLeft = lerpFloat(source.left, 0f, progress)
                            val currentRight = lerpFloat(source.right, fullWidthPx, progress)
                            val rowScale = if (source.width > 0f) {
                                (currentRight - currentLeft).coerceAtLeast(0f) / source.width
                            } else 1f
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = if (animating) rowScale else 1f
                            scaleY = if (animating) rowScale else 1f
                            translationX = if (animating) currentLeft else 0f
                            translationY = if (animating) lerpFloat(source.top, 0f, progress) else 0f
                            alpha = if (animating) (1f - fade) else 0f
                        }
                ) {
                    MorphSourceRow(sourceRoute, Modifier.fillMaxSize(), appearance.fontFamily)
                }

                // 2. 二级页面内容（FlClash OpenContainer _open 槽位，由淡入与顶部平移锚定）
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (animating) {
                                val raw = clock.value.coerceIn(0f, 1f)
                                val progress = FastOutSlowInEasing.transform(raw)
                                val start = 0.2f
                                val fade = ((raw - start) / 0.2f).coerceIn(0f, 1f)

                                alpha = fade
                                translationX = if (route == ProfileRoute.ABOUT) lerpFloat(source.left, 0f, progress) else 0f
                                translationY = lerpFloat(source.top - headerLiftPx, 0f, progress)
                            } else {
                                alpha = 1f
                                translationX = 0f
                                translationY = 0f
                            }
                        }
                ) {
                    detailPage()
                }
            }
        }
        if (transitioning) {
            Box(Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ))
        }
    }

    // 2026-11-07（丙5 任务6a）：重置弹窗必须是当时最高层级 —— 包一层 zIndex(1000f)，
    // 同容器的任何后组合兄弟（菜单 overlay 宿主、登录选择器等）都不可能再压到它上面。
    resetPage?.let { page ->
        Box(Modifier.zIndex(1000f)) {
            FlClashCommonDialogOverlay(
                title = stringResource(R.string.dialog_tip_title),
                content = stringResource(R.string.dialog_reset_page_message, stringResource(page.title)),
                confirmText = stringResource(R.string.action_reset),
                cancelText = stringResource(R.string.action_cancel),
                onConfirm = { onUpdateAppearance(page.restore(appearance)) },
                onDismiss = { resetPage = null },
                // 全应用弹窗材质固定为「模糊玻璃」，不随全局 UI 材质切换。
                uiMaterialMode = 1,
                backdrop = menuBackdrop
            )
        }
    }

    // 玻璃菜单与页面处在同一窗口、同一绘制树，取样坐标与 FlClash 的 Overlay 一致。
    menuOverlayEntry.value?.content?.invoke()

    // Host the modal above the root dock while retaining the profile backdrop as its sample.
    // Keep the picker and its backdrop capture alive behind the full-screen login page.
    // Returning therefore restores the already-rendered glass pane in the same frame.
    DisposableEffect(showLoginPicker, menuBackdrop) {
        if (showLoginPicker) {
            onLoginPickerHostChanged(PlatformPickerHost(
                materialMode = 1,
                backdrop = menuBackdrop,
                onDismiss = {
                    showLoginPicker = false
                    menuCaptureActive.value = false
                },
                onPick = { platform ->
                    setLoginTarget(platform)
                }
            ))
        }
        onDispose { onLoginPickerHostChanged(null) }
    }

    val signedInAccount = accountProfile
    if (showAccountMenu && signedInAccount != null) {
        AccountMenuDialog(
            profile = signedInAccount,
            uiMaterialMode = 1,
            backdrop = menuBackdrop,
            onDismiss = {
                showAccountMenu = false
                menuCaptureActive.value = false
            },
            onViewAccounts = {
                menuCaptureActive.value = true
                showAccounts = true
            },
            onSignOut = {
                activeAccount?.let { authManager?.logout(it.key) }
                menuCaptureActive.value = false
                showAccountMenu = false
            }
        )
    }

    DisposableEffect(showAccounts, accounts, activeAccountKey, menuBackdrop) {
        if (showAccounts) {
            onAccountsHostChanged {
                SignedInAccountsDialog(
                    accounts = accounts.values.toList(),
                    activeAccountKey = activeAccountKey,
                    uiMaterialMode = 1,
                    backdrop = menuBackdrop,
                    onClose = {
                        showAccounts = false
                        menuCaptureActive.value = false
                    },
                    onAddAccount = {
                        showAccounts = false
                        menuCaptureActive.value = true
                        showLoginPicker = true
                    },
                    onSwitchAccount = { authManager?.setActiveAccount(it) },
                    onSignOut = { authManager?.logout(it) }
                )
            }
        }
        onDispose { onAccountsHostChanged(null) }
    }

    // 扫码登录页：状态全部由 AuthManager 的真实轮询驱动。
    // 提升至宿主 MainActivity 的独立顶层 zIndex 130f 进行托管，
    // 彻底解耦 ProfileHubScreen 的 5f 层级，确保手动退出未登录时，
    // 平台选择弹窗（zIndex 110f）常驻在场，首帧绝不消失闪现！
    val currentPlatform = loginPlatform
    DisposableEffect(currentPlatform) {
        if (currentPlatform != null) {
            onLoginScreenHostChanged {
                if (currentPlatform == LoginPlatform.DOUYIN || currentPlatform == LoginPlatform.KUAISHOU) {
                    OfficialQrLoginScreen(
                        platform = currentPlatform.toMusicPlatform(),
                        systemBarsTop = systemBarsTop,
                        systemBarsBottom = systemBarsBottom,
                        onClose = { setLoginTarget(null) },
                        onPreparingSuccess = {
                            showLoginPicker = false
                            menuCaptureActive.value = false
                        },
                        onImported = { account ->
                            authManager?.acceptWebCollectionAccount(account)
                            authManager?.cancelLogin()
                            showLoginPicker = false
                            setLoginTarget(null)
                        }
                    )
                } else {
                    val liveAuthStatus by (authManager?.authStatus ?: idleStatus).collectAsStateWithLifecycle()
                    LoginScreen(
                        platform = currentPlatform,
                        systemBarsTop = systemBarsTop,
                        systemBarsBottom = systemBarsBottom,
                        authStatus = liveAuthStatus,
                        onClose = {
                            authManager?.cancelLogin()
                            setLoginTarget(null)
                        },
                        onStart = { authManager?.startLogin(currentPlatform.toMusicPlatform(), currentPlatform.kugouFlavor) },
                        onStartQqChannel = { channel ->
                            authManager?.startLogin(MusicPlatform.QQ_MUSIC, qqChannel = channel)
                        },
                        onPreparingSuccess = {
                            showLoginPicker = false
                            menuCaptureActive.value = false
                        },
                        phoneLoginSupported = currentPlatform in setOf(
                            LoginPlatform.KUGOU, LoginPlatform.KUGOU_MUSIC, LoginPlatform.NETEASE
                        ),
                        onRequestPhoneCode = { mobile, callback ->
                            when (currentPlatform) {
                                LoginPlatform.KUGOU, LoginPlatform.KUGOU_MUSIC ->
                                    authManager?.requestKugouSms(mobile, callback)
                                LoginPlatform.NETEASE ->
                                    authManager?.requestNeteaseCaptcha(mobile, callback)
                                LoginPlatform.QQ, LoginPlatform.QISHUI, LoginPlatform.DOUYIN, LoginPlatform.KUAISHOU ->
                                    callback(Result.failure(IllegalStateException("该平台暂不支持手机号登录")))
                            }
                        },
                        onLoginByPhone = { mobile, code ->
                            when (currentPlatform) {
                                LoginPlatform.KUGOU, LoginPlatform.KUGOU_MUSIC ->
                                    authManager?.loginKugouBySms(mobile, code, currentPlatform.kugouFlavor)
                                LoginPlatform.NETEASE ->
                                    authManager?.loginNeteaseByCaptcha(mobile, code)
                                LoginPlatform.QQ, LoginPlatform.QISHUI, LoginPlatform.DOUYIN, LoginPlatform.KUAISHOU -> {}
                            }
                        },
                        onSignedIn = {
                            // 账号已由 AuthManager 写入并持久化，这里只负责关掉登录页。
                            authManager?.cancelLogin()
                            showLoginPicker = false
                            setLoginTarget(null)
                        }
                    )
                }
            }
        } else {
            onLoginScreenHostChanged(null)
        }
        onDispose {
            onLoginScreenHostChanged(null)
        }
    }
    }
    }
}

@Composable
private fun HomeSettingsPage(
    systemBarsTop: Dp, systemBarsBottom: Dp,
    listState: LazyListState = rememberLazyListState(),
    onOpen: (ProfileEntry) -> Unit,
    onRowPositioned: (ProfileRoute, Rect) -> Unit,
    account: AccountProfile? = null,
    onLoginClick: () -> Unit = {},
    onAccountClick: () -> Unit = {}
) {
    Column(Modifier.fillMaxSize().background(profileFlowPageColor(MaterialTheme.colorScheme))) {
        // 顶部大标题区：头像贴左上角（用户 2026-10-25：稍稍缩小到 100dp），
        // 三段标题（用户名 / 英文 / 副标）改回靠左、贴在头像右侧 —— 2026-10-24 那版
        // 整体靠右的镜像排版按用户要求反了回来；上下间距原样保留。
        Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp)
                .padding(top = systemBarsTop + 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // 左上角头像区（用户 2026-10-24：从右上角挪到左上角；原先的 6dp 右移对称改为 6dp 左移）
            androidx.compose.animation.Crossfade(
                targetState = account,
                animationSpec = tween(360, easing = FastOutSlowInEasing),
                modifier = Modifier.offset(x = (-6).dp).size(100.dp),
                label = "profileAccountAvatar"
            ) { displayedAccount ->
                if (displayedAccount != null) {
                    AccountAvatar(profile = displayedAccount, size = 100.dp, onClick = onAccountClick)
                } else {
                    Box(
                        modifier = Modifier.size(100.dp).clip(CircleShape)
                            .background(profileCardColor(MaterialTheme.colorScheme))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onLoginClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.profile_login), color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = aospCjkFontFamily(), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                // 昵称可用宽度：屏宽 − 左右各 20dp 页边距 − 头像 100dp − 头像左移 6dp
                // − 列间距 14dp。「我的」两字已随登录态隐藏，名字可以放宽占满整列。
                val nameMaxWidth = (LocalConfiguration.current.screenWidthDp.dp - 160.dp)
                    .coerceAtLeast(56.dp)
                // ① 英文副标：高度 16dp，12sp 等宽拉丁字体，靠左（2026-10-25 用户改回）
                // 用户 2026-10-25：英文标题与下面的副标行平行左移 6dp（与头像的 -6dp 对齐），
                // 用户名位置不动 —— 左移只作用在这一行和副标行上。
                BoxWithConstraints(
                    Modifier.offset(x = (-6).dp).fillMaxWidth().height(16.dp)
                ) {
                    val label = "MY SPACE · PERSONALIZATION"
                    val measurer = rememberTextMeasurer()
                    val density = LocalDensity.current
                    val labelStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp, fontFamily = AndroidAospLatinFontFamily
                    )
                    val width = measurer.measure(AnnotatedString(label), style = labelStyle, maxLines = 1).size.width
                    val available = with(density) { maxWidth.toPx() }
                    val scale = if (width > 0) (available / width).coerceIn(0.3f, 1f) else 1f
                    Text(
                        text = label,
                        textAlign = TextAlign.Start,
                        style = labelStyle.copy(fontSize = 12.sp * scale),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // 间距：英文底边到主标题顶边 = 4.dp
                Spacer(Modifier.height(4.dp))

                // ② 主标题槽位（2026-10-25 用户定稿，照首页「随听」的几何）：
                // 固定 44dp 高的盒子 —— 用户名放正中间，和首页「随听」、原先「我的」
                // 完全同一竖直位置（字号 26sp —— 随听 32sp 再小一两圈，用户 2026-10-25 定）。行高恒定，下面的副标
                // 永远落回 68dp 老位置，不再随用户名行高浮动。
                // 未登录：左「我的」（左移 6dp 对齐 M 与 个）、右登录胶囊。
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val headerName = account?.nickname ?: stringResource(R.string.profile_mine)
                    androidx.compose.animation.Crossfade(
                        targetState = headerName,
                        animationSpec = tween(360, easing = FastOutSlowInEasing),
                        label = "profileAccountName"
                    ) { name ->
                        MarqueeName(text = name, maxWidth = nameMaxWidth, animate = true,
                            modifier = Modifier.padding(end = 10.dp), fontSize = 26.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }

                // 间距：主标题底边到中文副标顶边 = 4.dp
                Spacer(Modifier.height(4.dp))

                // ③ 中文副标 + 账号徽章：整组靠左（2026-10-25 用户改回），徽章紧贴副标右侧
                // 用户 2026-10-25：随上面的英文标题一起平行左移 6dp，用户名不动。
                Row(
                    modifier = Modifier
                        .offset(x = (-6).dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "个性定制 · 让音乐更有质感",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(500)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = aospCjkFontFamily(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (account != null) {
                        AccountBadges(profile = account, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = systemBarsBottom + 148.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item { SectionCaption(stringResource(R.string.profile_settings)) }
            item {
                GroupCard {
                    val displayEntry = ProfileEntry(ProfileRoute.DISPLAY, stringResource(R.string.profile_display), Icons.Default.Translate)
                    SettingRow(
                        title = displayEntry.title,
                        icon = displayEntry.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(displayEntry.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(displayEntry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(displayEntry) }
                    )
                    GroupDivider()
                    val themeEntry = ProfileEntry(ProfileRoute.THEME, stringResource(R.string.profile_theme), Icons.Default.Palette)
                    SettingRow(
                        title = themeEntry.title,
                        icon = themeEntry.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(themeEntry.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(themeEntry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(themeEntry) }
                    )
                    GroupDivider()
                    val materialEntry = ProfileEntry(ProfileRoute.MATERIAL, stringResource(R.string.profile_glass), Icons.Default.Layers)
                    SettingRow(
                        title = materialEntry.title,
                        icon = materialEntry.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(materialEntry.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(materialEntry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(materialEntry) }
                    )
                    GroupDivider()
                    val flowEntry = ProfileEntry(ProfileRoute.FLOW, stringResource(R.string.flow_title), Icons.Default.Wallpaper)
                    SettingRow(
                        title = flowEntry.title,
                        icon = flowEntry.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(flowEntry.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(flowEntry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(flowEntry) }
                    )
                    GroupDivider()
                    val islandEntry = ProfileEntry(ProfileRoute.ISLAND, stringResource(R.string.music_island_title), musicIslandSettingsIcon)
                    SettingRow(
                        title = islandEntry.title,
                        icon = islandEntry.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(islandEntry.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(islandEntry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(islandEntry) }
                    )
                }
            }
            item { SectionCaption(stringResource(R.string.profile_other)) }
            item {
                GroupCard {
                    val about = ProfileEntry(ProfileRoute.ABOUT, stringResource(R.string.profile_about), Icons.Default.Info)
                    SettingRow(
                        title = about.title,
                        icon = about.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(about.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(about) }
                    )
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                GroupCard {
                    val feedback = ProfileEntry(ProfileRoute.FEEDBACK, stringResource(R.string.profile_feedback), Icons.Default.Feedback)
                    SettingRow(
                        title = feedback.title,
                        icon = feedback.icon,
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.hideTransitionSource(feedback.route).onGloballyPositioned {
                            val pos = it.positionInWindow()
                            onRowPositioned(feedback.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                        }.noRippleClickable { onOpen(feedback) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageSettingRow(selected: String?, menuMaterialMode: Int, onSelect: (String?) -> Unit) {
    val options = listOf(
        "" to stringResource(R.string.language_system),
        "en" to "English", "es" to "Español", "fr" to "Français",
        "ja" to "日本語", "ko" to "한국어", "ru" to "Русский",
        "zh-CN" to "中文简体"
    )
    SourceOptionsRow(
        title = stringResource(R.string.profile_language),
        // 用户 2026-10-29：地球图标只留在上面的分组标题上，这一行不再重复放。
        selectedValue = selected.orEmpty(),
        selectedLabel = languageLabel(selected),
        options = options,
        menuMaterialMode = menuMaterialMode,
        onSelect = { onSelect(it.ifEmpty { null }) }
    )
}

/**
 * 字体行：点一下直接在原行下方展开 FlClash 流体菜单（沿用 SourceOptionsRow 那一整套
 * 开窗弹簧 / 水滴形变 / 玻璃采样），不再跳转独立的「字体」二级页。
 * 用户 2026-10-30：行首不再显示「Aa」预览，与语言行一致直接显示标题「字体」。
 */
@Composable
private fun FontFamilySettingRow(selected: Int, menuMaterialMode: Int, onSelect: (Int) -> Unit) {
    // 用户 2026-10-30：菜单顺序调换 —— 思源黑体排第一，圆构黑体排第二。
    val options = listOf(
        0 to stringResource(R.string.font_source_han),
        1 to stringResource(R.string.font_geource),
        2 to stringResource(R.string.font_misans)
    )
    SourceOptionsRow(
        title = stringResource(R.string.profile_font_family),
        selectedValue = selected.toString(),
        selectedLabel = fontFamilyLabel(selected),
        options = options.map { it.first.toString() to it.second },
        menuMaterialMode = menuMaterialMode,
        onSelect = { onSelect(it.toInt()) }
    )
}

/**
 * 照搬 FlClash v0.9.2 官方 ListItem.options 与 CommonPopupMenu / CommonPopupRoute：
 * 
 * 1. 物理弹簧（FlClash popup.dart 原版物理参数）：
 *    - 开窗弹簧：mass = 1, stiffness = 400, damping = 0.754（Q 弹微过冲 1.03x 后回弹稳定）
 *    - 倒角弹簧：mass = 1, stiffness = 324, damping = 0.75，延后 70ms 展开（圆角从药丸形 capsule 平滑方化至 20dp）
 *    - 退场弹簧：dropletSpring 阻尼 0.8 / stiffness 165，平滑收束回锚点
 *
 * 2. 菜单材质（用户 2026-10-25 起无独立设置）：真正跟随全局「UI 材质」五档 ——
 *    调用点传 menuMaterialMode = value.glassMaterialMode（0~4），SourceOptionsMenu
 *    按 GlassMaterialMode.fromValue 取各档自己的材质参数；标准卡片档 = 纯白实卡，
 *    四档玻璃从页面图层实时采样折射。
 *
 * 3. 各种尺寸菜单完美自适应：
 *    - 根据每个菜单选项的文本长度动态计算宽度（160dp ~ 280dp）
 *    - 根据选项条数精确计算高度（2项、3项、4项、8项自动滚动）
 *    - 每一款菜单均从锚点出发做 Q 弹流体扩张，松手或点击后平滑收束
 */
@Composable
internal fun SourceOptionsRow(
    title: String,
    selectedValue: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    icon: ImageVector? = null,
    optionLeading: (@Composable (String) -> Unit)? = null,
    menuMaterialMode: Int = 0,
    titleContent: (@Composable () -> Unit)? = null,
    maxSelectedWidth: Dp = Dp.Unspecified,
    // 用户 2026-10-30（第九轮）：compact = 只画那枚值胶囊本身、不画设置行
    //（关于页顶栏右上角「OS 3」用）。菜单机器完全共用。
    compact: Boolean = false,
    marqueeSelectedLabel: Boolean = false
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val menuBackdrop = LocalProfileMenuBackdrop.current
    val menuOverlayHost = LocalProfileMenuOverlayHost.current
    val overlayOwner = remember { Any() }
    val sourceSnapshot = rememberGraphicsLayer()
    val menuCaptureActive = LocalProfileMenuCaptureActive.current
    val useGlassMenu = menuOverlayHost != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var popupVisible by remember { mutableStateOf(false) }
    // 2026-10-25 ZCode 修「点开菜单瞬间文字闪没闪现」源头 A：文字不再在 popupVisible
    // 翻 true 的那一刻隐藏（弹盘要再过 1~2 帧才画出来，中间就是肉眼可见的空窗），
    // 改为等弹盘确认画出首帧后（overlayPainted）再交棒隐藏。弹盘首帧就是锚点快照、
    // 精确盖在原字上，短暂同帧双画完全不可见。
    var overlayPainted by remember { mutableStateOf(false) }
    var openingPopup by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    val clock = remember { Animatable(0f) }
    val dismissal = remember { Animatable(0f) }
    var closingClock by remember { mutableFloatStateOf(1f) }
    var currentAnchorBounds by remember { mutableStateOf(IntRect.Zero) }
    var closingAnchorBounds by remember { mutableStateOf<IntRect?>(null) }
    var popupOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var popupOpensDown by remember { mutableStateOf(true) }

    // The effect must follow this row's lifetime, not popupVisible. A visibility-keyed
    // effect is disposed on false -> true; its closure then reads the new true state and
    // immediately clears the overlay we just installed, leaving only a hidden anchor.
    DisposableEffect(menuCaptureActive, menuOverlayHost) {
        onDispose {
            if (menuOverlayHost?.entry?.value?.owner === overlayOwner) menuOverlayHost.entry.value = null
            if (menuOverlayHost?.entry?.value == null) menuCaptureActive?.value = false
        }
    }

    val menuBottomClearanceProvider = LocalProfileMenuBottomClearance.current
    val popupPositionProvider = remember(density, menuBottomClearanceProvider, menuOverlayHost) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val stableAnchor = closingAnchorBounds ?: anchorBounds
                if (closingAnchorBounds == null) currentAnchorBounds = stableAnchor
                val marginPx = with(density) { 16.dp.roundToPx() }
                val bottomClearancePx = with(density) { menuBottomClearanceProvider().roundToPx() }
                val fullRootHeight = menuOverlayHost?.size?.value?.height ?: 0
                val allowedBottom = if (fullRootHeight > 0) {
                    minOf(windowSize.height - marginPx, fullRootHeight - bottomClearancePx)
                } else {
                    windowSize.height - bottomClearancePx
                }
                val overlapPx = with(density) { 8.dp.roundToPx() }
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val maxY = (allowedBottom - popupContentSize.height).coerceAtLeast(marginPx)
                val x = (stableAnchor.right - popupContentSize.width).coerceIn(marginPx, maxX)

                val downY = stableAnchor.top - overlapPx
                val y = downY.coerceIn(marginPx, maxY)
                val origin = IntOffset(x, y)
                popupOrigin = origin
                popupOpensDown = y <= stableAnchor.top
                return origin
            }
        }
    }

    LaunchedEffect(popupVisible, closing) {
        if (popupVisible && !closing) {
            clock.snapTo(0f)
            dismissal.snapTo(0f)
            clock.animateTo(1f, tween(FlClashPopupMotion.OPEN_DURATION_MS, easing = LinearEasing))
        }
    }

    lateinit var closePopup: (String?) -> Unit
    val openPopup: () -> Unit = {
        if (!popupVisible && !closing && !openingPopup) {
            openingPopup = true
            scope.launch {
                try {
                    clock.snapTo(0f)
                    dismissal.snapTo(0f)
                    if (useGlassMenu) {
                        menuCaptureActive?.value = true
                        // The menu samples this recorded page in the same drawing tree.
                        repeat(2) { withFrameNanos { } }
                    }
                    popupVisible = true
                    if (useGlassMenu && menuOverlayHost != null) {
                        menuOverlayHost.entry.value = ProfileMenuOverlayEntry(overlayOwner) {
                            ProfileSameWindowMenu(
                                host = menuOverlayHost,
                                options = options,
                                selectedValue = selectedValue,
                                sourceLabel = selectedLabel,
                                closing = closing,
                                menuMaterialMode = menuMaterialMode,
                                optionLeading = optionLeading,
                                sourceSnapshot = sourceSnapshot,
                                clock = if (closing) closingClock else clock.value,
                                dismissal = dismissal.value,
                                anchorBounds = closingAnchorBounds ?: currentAnchorBounds,
                                compactPill = compact,
                                onDismiss = { closePopup(null) },
                                onPick = { closePopup(it) }
                            )
                        }
                    }
                    // 2026-10-25 ZCode（源头 A）：弹盘内容已挂载（玻璃=同窗覆盖层 / 实色=Popup
                    // 窗口），再等两帧确保首帧真正上屏，才置 overlayPainted 放行文字隐藏 ——
                    // 弹盘首帧就是锚点快照、恰好整盖原字，交棒前短暂同帧双画不可见。
                    withFrameNanos { }
                    withFrameNanos { }
                    overlayPainted = true
                } finally {
                    openingPopup = false
                    if (!popupVisible) menuCaptureActive?.value = false
                }
            }
        }
    }

    closePopup = { picked ->
        if (popupVisible && !closing) {
            closingClock = clock.value
            closing = true
            closingAnchorBounds = currentAnchorBounds
            scope.launch {
                try {
                    clock.stop()
                    dismissal.snapTo(0f)
                    dismissal.animateTo(1f, tween(FlClashPopupMotion.DISMISS_DURATION_MS, easing = LinearEasing))
                } finally {
                    try {
                        if (picked != null) onSelect(picked)
                    } finally {
                        popupVisible = false
                        // 2026-10-25 ZCode（源头 A 配套）：收场复位交棒标志，
                        // 弹盘卸载的同帧文字即回来，内容与快照一致、无跳变。
                        overlayPainted = false
                        closing = false
                        closingAnchorBounds = null
                        if (menuOverlayHost?.entry?.value?.owner === overlayOwner) menuOverlayHost.entry.value = null
                        if (menuOverlayHost?.entry?.value == null) menuCaptureActive?.value = false
                    }
                }
            }
        }
    }

    BackHandler(enabled = popupVisible && useGlassMenu) { closePopup(null) }

    // 值文字淡出淡入：旧标签先完整淡出，再在零透明度处换字并淡入新标签，
    // 换字瞬间的宽度跳变被藏在不透明度 0 处。换字必须留在动画序列中间，
    // 不能提前到淡出之前，否则看不到旧值消失的过程。
    var displayedLabel by remember { mutableStateOf(selectedLabel) }
    val labelAlpha = remember { Animatable(1f) }
    LaunchedEffect(selectedLabel) {
        if (selectedLabel == displayedLabel) return@LaunchedEffect
        labelAlpha.animateTo(0f, tween(150, easing = LinearEasing))
        displayedLabel = selectedLabel
        labelAlpha.animateTo(1f, tween(200, easing = LinearEasing))
    }

    // 触发控件：设置行的值胶囊，或（compact）关于页顶栏那枚小胶囊。两者共用同一份
    // 锚点快照 / 展开收起动画 / 菜单覆盖层，保证行为一模一样。
    // compact（关于页顶栏那枚 OS 胶囊）的底色层：从 Row 的 alpha 层里搬出来单独画。
    // 用户 2026-10-30（第十六轮第三轮）：「点开还有退出来的一瞬间，它那个材质怎么变成透明了，
    // 然后又迅速恢复正常」—— 根因是底色原先和文字共用一个 alpha（labelAlpha 选值后 0→1），
    // 于是每次换值整枚胶囊都会化成空气再凝回来。现在底色只吃"菜单展开"这一个开关，
    // labelAlpha 只作用在文字上。
    val isCompactDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val compactTint = if (isCompactDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }

    val labelStyle = if (compact) {
        MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    } else {
        MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    }
    val labelMeasurer = rememberTextMeasurer()
    val labelWidthPx = remember(displayedLabel, labelStyle) {
        labelMeasurer.measure(
            text = AnnotatedString(displayedLabel),
            style = labelStyle,
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
    }
    val triggerStartPad = if (marqueeSelectedLabel && !compact) 12.dp else if (compact) 14.dp else 8.dp
    val triggerEndPad = if (compact) 14.dp else 8.dp
    val maxLabelPx = if (maxSelectedWidth != Dp.Unspecified) {
        with(density) {
            (maxSelectedWidth - triggerStartPad - triggerEndPad - if (compact) 0.dp else 24.dp)
                .coerceAtLeast(0.dp).toPx()
        }
    } else Float.POSITIVE_INFINITY
    val useLabelMarquee = marqueeSelectedLabel && !compact && labelWidthPx > maxLabelPx + 1f

    val trigger: @Composable () -> Unit = {
        Box(
                Modifier
                    .wrapContentWidth()
                    // 用户 2026-10-30（第九轮）：compact = 关于页顶栏那枚小胶囊
                    //（32dp 高、16dp 圆角、卡片色底、只显示「OS 3」三个字）。
                    .height(if (compact) 32.dp else 40.dp)
                    .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
                    .noRippleClickable(openPopup)
                    .onGloballyPositioned { coordinates ->
                        val position = coordinates.positionInWindow()
                        val left = position.x.toInt()
                        val top = position.y.toInt()
                        if (closingAnchorBounds == null) {
                            currentAnchorBounds = IntRect(
                                left, top,
                                left + coordinates.size.width,
                                top + coordinates.size.height
                            )
                        }
                    }
                    // 底色自己一层：只有"菜单正在顶上展开"时才跟着淡出，
                    // 选值造成的文字淡出淡入不再连累它（见上面的注释）。
                    //
                    // 2026-10-30 第五十一轮：再加 `&& !closing` —— 菜单缩回去的过程中（closing = true，
                    // dismissal 0→1）面板是一块半透明玻璃、边缘自带描边；如果这时底色还是 alpha 0，
                    // 缩小后的面板就会盖在一块"透明胶囊"上，用户看到的就是
                    // 「缩回去的时候中间突然变成透明 + 边缘一条描边」。收起一开始就把底色放回来，
                    // 面板缩到哪，底下都是实心的胶囊色，最后面板卸掉时无缝交接。
                    .then(
                        if (compact) {
                            Modifier
                                .graphicsLayer {
                                    val menuMounted = !useGlassMenu ||
                                        menuOverlayHost?.entry?.value?.owner === overlayOwner
                                    // 2026-10-30（第五十三轮）：用户原话「那个没有字、没动、
                                    // 待在原位的直接给我删掉……把那个透明的底色加上颜色缩回去
                                    // 的时候那不就正好了吗」。所以收起期间（closing）这层外壳
                                    // 也一起藏掉 —— 收藏起后在场的那一份是菜单缩回的水滴胶囊
                                    //（带字、带胶囊色、无 rim），原地不留空壳。
                                    val hideForMenu = popupVisible && overlayPainted && menuMounted
                                    alpha = if (hideForMenu) 0f else 1f
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .wrapContentWidth()
                        .then(if (maxSelectedWidth != Dp.Unspecified) Modifier.widthIn(max = maxSelectedWidth) else Modifier)
                        .height(if (compact) 32.dp else 40.dp)
                        .graphicsLayer {
                            // The source image is already captured before the overlay appears.
                            // Keep one copy of the glyph, then hand it back on the final frame.
                            // 2026-10-25 ZCode（源头 A）：overlayPainted 未置位前不隐藏 ——
                            // 弹盘首帧（锚点快照）上屏后才交棒，杜绝「字先闪没、盘再来」。
                            // 淡入淡出 alpha 必须叠在本层（快照 drawContent() 只录本层以内的内容）：
                            // 若放到 Text 自己的图层上，选定新值后的淡出淡入期间行仍在重绘，
                            // 快照会被重录成半透明甚至全透明的字，紧接着打开菜单时水滴字形就是空的
                            //（2026-10-25 用户反馈的玻璃菜单「纯透明/字突然消失又出现」修复）。
                            //
                            // 2026-10-30（第五十二轮，回退到 2026-10-28 原版行为）：
                            // 这一层必须把「菜单展开时原地那枚字」藏掉。上一轮我把它简化成只剩
                            // labelAlpha，结果原地的字一直画着，而菜单那边又画了一份快照
                            //（sourceSnapshot / 水滴字形）→ 用户看到「原地还有一个跟随系统」
                            // 「OS3 缩回去时那个位置还有一份」。原版就是下面这个三态表达式。
                            val menuMounted = !useGlassMenu ||
                                menuOverlayHost?.entry?.value?.owner === overlayOwner
                            alpha = if (popupVisible && overlayPainted && menuMounted) 0f else labelAlpha.value
                        }
                        .drawWithContent {
                            // 用户 2026-10-30：底色（compactTint）从外层 Box 移到这里、
                            // 放在 drawWithContent 之后 —— 锚点快照（sourceSnapshot）录制时
                            // 会把底色一起录进去，OS 胶囊展开/缩回的水滴才有胶囊色，不会透明。
                            sourceSnapshot.record { this@drawWithContent.drawContent() }
                            drawLayer(sourceSnapshot)
                        }
                        .background(if (compact) compactTint else Color.Transparent)
                        .padding(start = triggerStartPad, end = triggerEndPad)
                ) {
                    if (useLabelMarquee) {
                        Box(Modifier.weight(1f)) {
                            RadioSongTitle(
                                text = displayedLabel,
                                style = labelStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                                holdMs = 2_000L,
                                marqueeGutter = 12.dp,
                                softVerticalEdges = false
                            )
                        }
                    } else {
                        Text(
                            displayedLabel,
                            modifier = Modifier.weight(1f, fill = false),
                            // 用户 2026-10-30：选项名一律单行、绝不换行（以前英文名太长被挤成两行）。
                            // 中文名（原有背景 / 苹果流光 / 绚丽歌词）本来就短，压不下才省略。
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            color = if (compact) {
                                if (isCompactDark) Color.White.copy(alpha = 0.92f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = labelStyle
                        )
                    }
                    if (!compact) {
                        Icon(
                            Icons.Default.UnfoldMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp).size(20.dp)
                        )
                    }
                }
                if (popupVisible && !useGlassMenu) {
                    Popup(
                        popupPositionProvider = popupPositionProvider,
                        onDismissRequest = { closePopup(null) },
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        SourceOptionsMenu(
                            options = options,
                            selectedValue = selectedValue,
                            sourceLabel = selectedLabel,
                            closing = closing,
                            menuMaterialMode = menuMaterialMode,
                            menuBackdrop = menuBackdrop,
                            optionLeading = optionLeading,
                            sourceSnapshot = sourceSnapshot,
                            clock = if (closing) closingClock else clock.value,
                            dismissal = dismissal.value,
                            anchorBounds = currentAnchorBounds,
                            popupOrigin = popupOrigin,
                            popupOpensDown = popupOpensDown,
                            compactPill = compact,
                            onPick = { closePopup(it) }
                        )
                    }
                }
            }
        }

    if (compact) {
        trigger()
    } else {
        SettingRow(
            title = title,
            icon = icon,
            modifier = Modifier.noRippleClickable(openPopup),
            titleContent = titleContent,
            trailing = { trigger() }
        )
    }
}

@Composable
private fun ProfileSameWindowMenu(
    host: ProfileMenuOverlayHost,
    options: List<Pair<String, String>>,
    selectedValue: String,
    sourceLabel: String,
    closing: Boolean,
    menuMaterialMode: Int,
    optionLeading: (@Composable (String) -> Unit)?,
    sourceSnapshot: GraphicsLayer,
    clock: Float,
    dismissal: Float,
    anchorBounds: IntRect,
    // 用户 2026-10-30（第五十三轮）：源头是那枚「值胶囊」（关于页右上角的 OS3）。
    // 收起时它要变成「带胶囊色的水滴」缩回原位，而不是留下一枚没字的空壳。
    compactPill: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val density = LocalDensity.current
    // 用户 2026-10-30：菜单项字重 400 → 550（可变字体真实插值的中间档）。
    val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val textMeasurer = rememberTextMeasurer()
    val rowHeightPx = with(density) { (if (optionLeading == null) 44.dp else 52.dp).roundToPx() }
    val widthPx = remember(options, selectedValue, density, textStyle, optionLeading != null) {
        val contentWidth = options.maxOfOrNull { (value, label) ->
            val textWidth = textMeasurer.measure(AnnotatedString(label), style = textStyle).size.width
            val rowChrome = with(density) { if (value == selectedValue) 44.dp.roundToPx() else 24.dp.roundToPx() }
            textWidth + rowChrome + if (optionLeading != null) with(density) { 58.dp.roundToPx() } else 0
        } ?: 0
        (contentWidth + with(density) { 16.dp.roundToPx() })
            .coerceIn(with(density) { 160.dp.roundToPx() }, with(density) { 280.dp.roundToPx() })
    }
    val heightPx = (options.size * rowHeightPx + with(density) { 16.dp.roundToPx() })
        .coerceAtMost(with(density) { 330.dp.roundToPx() })
    val rootOrigin = host.originInWindow.value
    val rootSize = host.size.value
    val anchor = IntRect(
        anchorBounds.left - rootOrigin.x.roundToInt(),
        anchorBounds.top - rootOrigin.y.roundToInt(),
        anchorBounds.right - rootOrigin.x.roundToInt(),
        anchorBounds.bottom - rootOrigin.y.roundToInt()
    )
    val margin = with(density) { 16.dp.roundToPx() }
    val bottomClearanceProvider = LocalProfileMenuBottomClearance.current
    val bottomClearance = remember(bottomClearanceProvider) {
        with(density) { bottomClearanceProvider().roundToPx() }
    }
    val overlap = with(density) { 8.dp.roundToPx() }
    val maxX = (rootSize.width - widthPx - margin).coerceAtLeast(margin)
    val x = (anchor.right - widthPx).coerceIn(margin, maxX)
    val y = (anchor.top - overlap)
        .coerceIn(margin, (rootSize.height - heightPx - bottomClearance).coerceAtLeast(margin))
    val opensDown = y <= anchor.top
    val origin = IntOffset(x, y)

    // 点击层常驻、closing 只在 lambda 内判断：收盘瞬间不再增删修饰符节点 ——
    // 修饰符链一变子树节点重建，正好砸在水滴起飞的第一帧上（2026-10-25 收盘闪烁修复）。
    // 收盘期间外层照旧吞掉点击，顺带杜绝收盘 500ms 内点穿到页面。
    Box(Modifier.fillMaxSize().noRippleClickable { if (!closing) onDismiss() }) {
        Box(Modifier.offset { origin }.noRippleClickable { }) {
            SourceOptionsMenu(
                options = options,
                selectedValue = selectedValue,
                sourceLabel = sourceLabel,
                closing = closing,
                menuMaterialMode = menuMaterialMode,
                menuBackdrop = host.backdrop,
                optionLeading = optionLeading,
                sourceSnapshot = sourceSnapshot,
                clock = clock,
                dismissal = dismissal,
                anchorBounds = anchor,
                popupOrigin = origin,
                popupOpensDown = opensDown,
                measuredWidth = with(density) { widthPx.toDp() },
                compactPill = compactPill,
                onPick = onPick
            )
        }
    }
}

@Composable
private fun SourceOptionsMenu(
    options: List<Pair<String, String>>,
    selectedValue: String,
    sourceLabel: String,
    closing: Boolean = false,
    menuMaterialMode: Int,
    menuBackdrop: Backdrop?,
    optionLeading: (@Composable (String) -> Unit)?,
    sourceSnapshot: GraphicsLayer,
    clock: Float,
    dismissal: Float,
    anchorBounds: IntRect,
    popupOrigin: IntOffset,
    popupOpensDown: Boolean,
    measuredWidth: Dp? = null,
    // 用户 2026-10-30（第五十三轮）：收起时让水滴自带胶囊底色、不带玻璃与 rim，
    // 这样「缩回去的那一份」就是收尾后留在原地的那枚胶囊，不需要空壳替身。
    compactPill: Boolean = false,
    onPick: (String) -> Unit
) {
    val density = LocalDensity.current
    val selectedIndex = options.indexOfFirst { it.first == selectedValue }.coerceAtLeast(0)
    val optionRowHeight = if (optionLeading == null) 44.dp else 52.dp
    val rowHeightPx = with(density) { optionRowHeight.roundToPx() }
    val viewportHeightPx = with(density) { 330.dp.roundToPx() }
    val totalContentHeightPx = options.size * rowHeightPx + with(density) { 16.dp.roundToPx() }
    val cardHeightPx = totalContentHeightPx.coerceAtMost(viewportHeightPx).toFloat()
    val maxScrollPx = (options.size * rowHeightPx - viewportHeightPx).coerceAtLeast(0)
    val initialOffset = ((selectedIndex - 3).coerceAtLeast(0) * rowHeightPx).coerceAtMost(maxScrollPx)
    val scrollState = rememberScrollState(initial = initialOffset)

    // 用户 2026-10-30：菜单项字重 400 → 550（可变字体真实插值的中间档），与玻璃菜单一致。
    val menuTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val menuWidth = measuredWidth ?: run {
        val textMeasurer = rememberTextMeasurer()
        remember(options, selectedValue, density, menuTextStyle, optionLeading != null) {
            val contentWidthPx = options.maxOfOrNull { (value, label) ->
                val textWidth = textMeasurer.measure(AnnotatedString(label), style = menuTextStyle).size.width
                val rowChrome = with(density) { if (value == selectedValue) 44.dp.roundToPx() else 24.dp.roundToPx() }
                textWidth + rowChrome + if (optionLeading != null) with(density) { 58.dp.roundToPx() } else 0
            } ?: 0
            with(density) { (contentWidthPx + 16.dp.roundToPx()).toDp() }.coerceIn(160.dp, 280.dp)
        }
    }

    val cardWidthPx = with(density) { menuWidth.toPx() }
    val cardSize = Size(cardWidthPx, cardHeightPx)

    val hasMeasuredAnchor = anchorBounds.width > 0 && anchorBounds.height > 0
    val localAnchorRect = if (hasMeasuredAnchor) {
        val anchorLeft = (anchorBounds.left - popupOrigin.x).toFloat()
        val anchorTop = (anchorBounds.top - popupOrigin.y).toFloat()
        Rect(
            anchorLeft,
            anchorTop,
            anchorLeft + anchorBounds.width.toFloat(),
            anchorTop + anchorBounds.height.toFloat()
        )
    } else {
        val defaultWidth = with(density) { 100.dp.toPx() }
        val defaultHeight = with(density) { 40.dp.toPx() }
        val anchorRight = cardWidthPx
        val anchorTop = if (popupOpensDown) with(density) { 8.dp.toPx() } else cardHeightPx - with(density) { 48.dp.toPx() }
        Rect(anchorRight - defaultWidth, anchorTop, anchorRight, anchorTop + defaultHeight)
    }

    val isClosing = closing || dismissal > 0.0001f
    val frame = if (isClosing) {
        val timeSec = dismissal * (FlClashPopupMotion.DISMISS_DURATION_MS / 1000f)
        FlClashPopupMotion.returnFrame(
            timeSec = timeSec,
            cardSize = cardSize,
            localAnchorRect = localAnchorRect,
            density = density.density,
            fromOpeningFrame = FlClashPopupMotion.openingFrame(
                timeSec = clock * (FlClashPopupMotion.OPEN_DURATION_MS / 1000f),
                cardSize = cardSize,
                localAnchorRect = localAnchorRect,
                density = density.density
            )
        )
    } else {
        val timeSec = clock * 0.45f
        FlClashPopupMotion.openingFrame(
            timeSec = timeSec,
            cardSize = cardSize,
            localAnchorRect = localAnchorRect,
            density = density.density
        )
    }

    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val useGlass = menuMaterialMode != 4 && menuBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val platterFillColor = if (isDark) colors.surfaceContainerHigh else colors.surfaceBright

    val rimFade = if (isClosing) ((.75f - dismissal) / .25f).coerceIn(0f, 1f) else 1f
    // 用户 2026-10-30（第五十三轮）：源头是「值胶囊」（关于页右上 OS3）时，收起过程
    // 只保留一份东西 —— 就是那枚缩回去的水滴。所以：
    //   · 玻璃面板（带 rim 高光的托盘）在收起时完全不画（它才是"透明+边缘高光"那份）；
    //   · 水滴自带胶囊底色（与原地那枚胶囊同色），带字、无 rim，
    //     一路缩回锚点，收尾时原地胶囊直接接管，中间不出现"空壳"替身。
    val compactReturn = closing && compactPill
    val platterBorderColor = colors.onSurface.copy(alpha = 0.08f * frame.progress * rimFade)

    // FlClash menuShadows: alpha .118 (dark x1.5), blurRadius 29, offset 8.
    // The detached shadow is removed as soon as closing starts.
    val shadowVisibility = if (isClosing) 0f else 1f
    val shadowAlpha = 0.118f * (if (isDark) 1.5f else 1f) * frame.progress * shadowVisibility
    val shadowBlurPx = (29f * 0.57735f + 0.5f) * density.density
    // Animate shadow opacity/offset only. A changing mask radius allocated a native filter per frame.
    val shadowPaint = remember(shadowBlurPx) {
        FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(shadowBlurPx, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val fillPaint = remember { FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG) }
    val shadowDyPx = with(density) { 8.dp.toPx() } * frame.progress

    val platterRect = frame.platterRect
    val platterRadius = frame.platterRadius.coerceIn(0f, minOf(platterRect.width, platterRect.height).coerceAtLeast(0f) / 2f)

    val combinedPath = remember(platterRect, platterRadius, frame.dropletRect, frame.gooBlendPx, menuMaterialMode) {
        val drop = frame.dropletRect
        if (drop != null) {
            FlClashGooOutline.pair(
                platterRect, platterRadius, drop, frame.gooBlendPx,
                coarse = menuMaterialMode == 2,
                density = density.density
            )
        } else Path().apply { addRoundRect(RoundRect(platterRect, CornerRadius(platterRadius))) }
    }
    val glassShape = remember(combinedPath) { GenericShape { _, _ -> addPath(combinedPath) } }
    // Use the same animated recipe as the rest of the UI. The menu needs a surface wash
    // for legible text, but its blur and refraction must remain those of the selected material.
    val modeMaterial = LocalGlassMaterial.current
    val bodyFade = if (isClosing) ((.75f - dismissal) / .25f).coerceIn(0f, 1f) else 1f
    val glassMaterial = modeMaterial.copy(
        blurRadius = (modeMaterial.blurRadius.value * (1f - frame.absorbed)).dp,
        opacity = modeMaterial.opacity * bodyFade
    )
    val baseGlassTint = com.pocket.tune.ui.components.menuSurfaceTint(
        modeMaterial, colors.surface,
        // 用户 2026-10-30：玻璃菜单「像蒙了层雾」——原版 wash 0.36~0.62 把底下折射
        // 几乎盖死。降为 0.25 倍，让材质自带的 blur/折射透出来；文字可读性由
        // 材质模糊 + 深色文字保证，不再靠一层厚底色。
        wash = 0.25f
    )
    val glassTint = baseGlassTint.copy(alpha = baseGlassTint.alpha * bodyFade)
    // ColorMatrix tint keeps the source alpha; seed transparent or not-yet-recorded
    // backdrop pixels with the page surface before applying the real material effects.
    val fallbackBackdrop = rememberCanvasBackdrop { drawRect(colors.surface) }
    val sampledBackdrop = if (menuBackdrop != null)
        rememberCombinedBackdrop(fallbackBackdrop, menuBackdrop) else fallbackBackdrop

    Box(
        Modifier
            .width(menuWidth)
            .height(with(density) { cardHeightPx.toDp() })
            .drawBehind {
                drawIntoCanvas { canvas ->
                    val nativeCanvas = canvas.nativeCanvas

                    // 1. 绘制 FlClash menuShadow 真实高斯阴影
                    // 严格使用 ClipOp.Difference 剔除托盘内部，保证阴影仅在菜单外围柔和弥散，绝不穿透半透明卡片内部
                    if (shadowAlpha > 0.001f && frame.progress > 0.01f && shadowBlurPx > 0.5f) {
                        canvas.save()
                        canvas.clipPath(combinedPath, ClipOp.Difference)

                        shadowPaint.color = Color.Black.copy(alpha = shadowAlpha).toArgb()
                        nativeCanvas.drawRoundRect(
                            platterRect.left,
                            platterRect.top + shadowDyPx,
                            platterRect.right,
                            platterRect.bottom + shadowDyPx,
                            platterRadius,
                            platterRadius,
                            shadowPaint
                        )
                        canvas.restore()
                    }

                    // Only the no-material/fallback tier paints an opaque card here.
                    // Glass tiers sample the actual page through ProfileWindowBackdrop below.
                    if (!useGlass) {
                        val currentFillColor = platterFillColor.copy(alpha = frame.progress.coerceIn(0f, 1f))
                        fillPaint.color = currentFillColor.toArgb()
                        nativeCanvas.drawPath(combinedPath.asAndroidPath(), fillPaint)
                    }

                    // 3. 绘制精致边缘描边
                    if (!useGlass && frame.progress > 0.01f) {
                        val strokePaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
                            color = platterBorderColor.toArgb()
                            style = FrameworkPaint.Style.STROKE
                            strokeWidth = 1.dp.toPx()
                        }
                        nativeCanvas.drawPath(combinedPath.asAndroidPath(), strokePaint)
                    }
                }
            }
    ) {
        // Keep the glass behind the menu content. Liquify clips its own layout to the animated
        // outline; applying it to this entire Box also clipped the rows and returning label.
        if (useGlass && !compactReturn) {
            if (closing && bodyFade > .001f) {
                Box(Modifier.fillMaxSize().clip(glassShape).liquify(
                    shape = glassShape, material = glassMaterial, backdrop = sampledBackdrop,
                    highlight = null, shadow = null, dragging = false,
                    stretching = false, interactiveHighlight = false,
                    onDrawSurface = { drawRect(glassTint) }
                ))
            } else if (!closing && platterRect.width > 0f && platterRect.height > 0f) {
                val roundedShape = RoundedCornerShape(with(density) { platterRadius.toDp() })
                Box(Modifier.offset {
                    IntOffset(platterRect.left.roundToInt(), platterRect.top.roundToInt())
                }.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(
                    width = with(density) { platterRect.width.toDp() },
                    height = with(density) { platterRect.height.toDp() }
                ).graphicsLayer { alpha = (clock * 9f).coerceIn(0f, 1f) }.clip(roundedShape).liquify(
                    shape = roundedShape, material = glassMaterial, backdrop = sampledBackdrop,
                    highlight = Highlight.Default.copy(alpha = rimFade), shadow = null, dragging = false,
                    stretching = false, interactiveHighlight = false,
                    onDrawSurface = { drawRect(glassTint) }
                ))
            }
        }
        if (isClosing && frame.dropletRect != null) {
            val drop = frame.dropletRect
            val outlineAlpha = ((dismissal - .6f) / .15f).coerceIn(0f, 1f) *
                ((1f - dismissal) / .3f).coerceIn(0f, 1f)
            Box(Modifier.fillMaxSize().drawBehind {
                if (compactReturn) {
                    // 用户 2026-10-30（第五十三轮）：「把那个透明的底色加上颜色，缩回去的
                    // 时候那不就正好了吗」。所以收起时水滴自带一枚实心胶囊色，
                    // 与原地那枚胶囊同色同圆角（半高圆角），不带任何描边。
                    drawRoundRect(
                        color = baseGlassTint,
                        topLeft = drop.topLeft, size = drop.size,
                        cornerRadius = CornerRadius(drop.height / 2f)
                    )
                } else {
                    drawRoundRect(
                        color = Color.White.copy(alpha = .65f * outlineAlpha),
                        topLeft = drop.topLeft, size = drop.size,
                        cornerRadius = CornerRadius(drop.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                    )
                }
            })
        }
        val platterShape = remember(platterRect, platterRadius) {
            GenericShape { _, _ ->
                addRoundRect(RoundRect(platterRect, CornerRadius(platterRadius)))
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .clip(platterShape)
        ) {
            val contentScale = frame.scale
            val platterCenterX = (frame.platterRect.left + frame.platterRect.right) / 2f
            val platterCenterY = (frame.platterRect.top + frame.platterRect.bottom) / 2f
            val cardCenterX = cardWidthPx / 2f
            val cardCenterY = cardHeightPx / 2f

            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 330.dp)
                    .graphicsLayer {
                        scaleX = contentScale
                        scaleY = contentScale
                        translationX = platterCenterX - cardCenterX
                        translationY = platterCenterY - cardCenterY
                        alpha = frame.contentAlpha
                        // blur 修饰符按 0.05dp 阈值插拔：开窗末端越过阈值那一刻列表节点
                        // 重建、选项文字闪一帧。改为同一图层上的 RenderEffect 切换，
                        // 节点结构全程稳定（2026-10-25 菜单文字闪烁修复）。
                        renderEffect = if (frame.contentBlurDp > 0.05f)
                            BlurEffect(frame.contentBlurDp.dp.toPx(), frame.contentBlurDp.dp.toPx())
                        else null
                    }
                    .verticalScroll(scrollState)
                    .padding(8.dp)
            ) {
                options.forEach { (value, label) ->
                    val selected = value == selectedValue
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(optionRowHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = frame.progress >= 0.35f && dismissal <= 0.001f,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onPick(value) }
                            .padding(start = 12.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (optionLeading != null) {
                            optionLeading(value)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            label,
                            Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = menuTextStyle,
                            color = colors.onSurface
                        )
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Default.Check, null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 绘制 Droplet 锚点胶囊（矢量级缩放与弹性冲腾，杜绝省略号，杜绝跳动）
        val drop = frame.dropletRect
        if (drop != null && frame.dropletAlpha > 0.01f) {
            val displayLabel = sourceLabel
            val baseWidthPx = maxOf(localAnchorRect.width, 1f)
            val baseHeightPx = maxOf(localAnchorRect.height, 1f)
            val dropCenterX = (drop.left + drop.right) / 2f
            val dropCenterY = (drop.top + drop.bottom) / 2f
            val scaleXVal = (drop.width / baseWidthPx).coerceIn(0.01f, 3f)
            val scaleYVal = (drop.height / baseHeightPx).coerceIn(0.01f, 3f)

            Box(
                Modifier
                    .offset(
                        x = with(density) { (dropCenterX - baseWidthPx / 2f).toDp() },
                        y = with(density) { (dropCenterY - baseHeightPx / 2f).toDp() }
                    )
                    .size(
                        width = with(density) { baseWidthPx.toDp() },
                        height = with(density) { baseHeightPx.toDp() }
                    )
                    .graphicsLayer {
                        scaleX = scaleXVal
                        scaleY = scaleYVal
                        alpha = frame.dropletAlpha
                        // 开盘时字形带柔化入场；此前用 Modifier.blur 按条件插拔，收盘瞬间
                        // isClosing 翻真会把 blur 节点整个拆掉 —— 修饰符链结构变化、
                        // 节点重建，字形在起飞第一帧闪没。改为同一图层上的 RenderEffect
                        // 切换，节点结构全程稳定（2026-10-25 收盘闪烁修复）。
                        val blurDp = FlClashPopupMotion.OPEN_CONTENT_BLUR_DP * (1f - frame.dropletAlpha)
                        renderEffect = if (!isClosing && blurDp > 0.01f)
                            BlurEffect(blurDp.dp.toPx(), blurDp.dp.toPx())
                        else null
                    }
                    // 用户 2026-10-30：水滴快照现在自带胶囊底色（矩形），不给它裁圆角的话，
                    // 点开/缩回的一瞬间会露出 4 个直角。圆角跟随 compactPill（16dp / 20dp）。
                    .clip(RoundedCornerShape(if (compactPill) 16.dp else 20.dp))
                    .drawWithContent {
                        if (sourceSnapshot.size.width > 0 && sourceSnapshot.size.height > 0) {
                            drawLayer(sourceSnapshot)
                        } else {
                            drawContent()
                        }
                    },
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = displayLabel,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Visible,
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        Icons.Default.UnfoldMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp).size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSettingsPage(
    top: Dp, bottom: Dp, listState: LazyListState, value: AppAppearanceSettings,
    onChange: (AppAppearanceSettings) -> Unit,
    onMaterialRowPositioned: (Rect) -> Unit, onOpenMaterial: () -> Unit,
    onBack: () -> Unit,
    onRequestResetConfirm: () -> Unit
) {
    val context = LocalContext.current
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val systemAccent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        Color(context.getColor(android.R.color.system_accent1_500))
    } else Color(0xFF4C609B)
    val colorStyleAccents = remember(value.themeColorIndex, value.customThemeColors, systemAccent) {
        (0..3).associateWith { style ->
            pocketTuneAccentColor(value.themeColorIndex, style, value.customThemeColors, systemAccent)
        }
    }
    var showColorPicker by remember { mutableStateOf(false) }
    RegisterProfileBackdropAnimation(active = showColorPicker)

    // 用户 2026-10-29：顶部"淡化带"原来是 FloatingHeader 的 0.95 实色渐变，
    // 浅色主题下就是一片白雾（"偏白色的，并不是模糊的"）。照搬关于页同款渐进模糊：
    // 列表滚进顶栏区域被渐次模糊 + 一层极淡的竖向柔化（0.32 封顶）。
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容，
        // 不录玻璃按钮自身（参考首页液态玻璃控件的分离图层做法，避免自指卡死）。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeading(
                    icon = Icons.Default.ColorLens,
                    title = stringResource(R.string.profile_theme_color)
                )
                Spacer(Modifier.height(10.dp))
                // FlClash keeps the palette and the colour style in one section,
                // as two stacked platters 8dp apart.
                val swatches = remember(systemAccent, value.customThemeColors) {
                    listOf(ThemeSwatch(-1, systemAccent)) + themeSwatches +
                        value.customThemeColors.mapIndexed { index, color -> ThemeSwatch(index + 10, Color(color)) }
                }
                GroupCard {
                    ThemeColorSwatches(
                        swatches = swatches,
                        selectedIndex = value.themeColorIndex,
                        onSelect = { onChange(value.copy(themeColorIndex = it)) },
                        onAdd = { showColorPicker = true }
                    )
                }
                Spacer(Modifier.height(8.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_color_style),
                        selectedValue = value.colorStyle.toString(),
                        selectedLabel = colorStyleLabel(value.colorStyle),
                        options = listOf(
                            "1" to stringResource(R.string.color_style_atmosphere),
                            "0" to stringResource(R.string.color_style_vivid),
                            "2" to stringResource(R.string.color_style_soft),
                            "3" to stringResource(R.string.color_style_monochrome)
                        ),
                        optionLeading = { key ->
                            ColorStyleThumbnail(style = key.toInt(), accent = colorStyleAccents[key.toInt()] ?: systemAccent)
                        },
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(colorStyle = it.toInt())) }
                    )
                }
            }
            item {
                SectionHeading(
                    icon = Icons.Default.WbSunny,
                    title = null
                )
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_theme_mode),
                        selectedValue = value.themeMode.toString(),
                        selectedLabel = stringResource(when (value.themeMode) {
                            1 -> R.string.theme_light
                            2 -> R.string.theme_dark
                            else -> R.string.theme_system
                        }),
                        options = listOf(
                            "0" to stringResource(R.string.theme_system),
                            "1" to stringResource(R.string.theme_light),
                            "2" to stringResource(R.string.theme_dark)
                        ),
                        optionLeading = { key ->
                            val mode = key.toInt()
                            ThemeModeThumbnail(dark = mode == 2 || (mode == 0 && systemDark), automatic = mode == 0)
                        },
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(themeMode = it.toInt())) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.Contrast, null); Spacer(Modifier.height(10.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.theme_black_mode),
                        selectedValue = value.pureBlack.toString(),
                        selectedLabel = stringResource(if (value.pureBlack) R.string.theme_pure_black else R.string.theme_black_standard),
                        options = listOf(
                            "false" to stringResource(R.string.theme_black_standard),
                            "true" to stringResource(R.string.theme_pure_black)
                        ),
                        optionLeading = { key -> ThemeModeThumbnail(dark = true, automatic = false, pureBlack = key.toBoolean()) },
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(pureBlack = it.toBoolean())) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.Slideshow, null); Spacer(Modifier.height(10.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_tab_animation),
                        selectedValue = value.tabAnimation.toString(),
                        selectedLabel = stringResource(
                            when (value.tabAnimation) {
                                1 -> R.string.animation_fade
                                2 -> R.string.animation_smooth
                                else -> R.string.animation_slide
                            }
                        ),
                        options = listOf(
                            "0" to stringResource(R.string.animation_slide),
                            "1" to stringResource(R.string.animation_fade),
                            "2" to stringResource(R.string.animation_smooth)
                        ),
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(tabAnimation = it.toInt())) }
                    )
                }
            }
            // 用户 2026-10-29：应用图标切换（照搬 Halcyon activity-alias 方案），
            // 放在「选项卡动画」正下方；黑色/白色两档，切换桌面启动器图标 + 关于页图标。
            // 补一句：这一段原来漏了分组标题行，图标被塞进了行内左侧，
            // 跟上面「UI 材质 / 底部导航栏 / 选项卡动画」三组的排法对不上 —— 现在补齐。
            item {
                // 用户 2026-10-30：分组标题图标重新设计（AppIconSwitchIcon）——
                // 原来借用的 Palette 调色板与「主题色」的 ColorLens 在 24dp 下几乎重合。
                SectionHeading(AppIconSwitchIcon, null); Spacer(Modifier.height(10.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_icon_switch),
                        selectedValue = value.appIconStyle,
                        selectedLabel = stringResource(
                            if (value.appIconStyle == com.pocket.tune.data.AppIconManager.ICON_STYLE_LIGHT) {
                                R.string.icon_style_light
                            } else {
                                R.string.icon_style_dark
                            }
                        ),
                        options = listOf(
                            com.pocket.tune.data.AppIconManager.ICON_STYLE_DARK to stringResource(R.string.icon_style_dark),
                            com.pocket.tune.data.AppIconManager.ICON_STYLE_LIGHT to stringResource(R.string.icon_style_light)
                        ),
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(appIconStyle = it)) }
                    )
                }
            }
        }
        // 顶部只留一层极淡的竖向柔化（0.32 封顶），真正的"淡化"交给上面 LazyColumn
        // 的 edgeBlur 渐进模糊 —— 与关于页同配方。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader(stringResource(R.string.profile_theme), top, onBack,
            contentBackdrop = contentBackdrop, onReset = onRequestResetConfirm)
        if (showColorPicker) {
            ThemeColorPickerSheet(
                initialColor = themeSwatches.firstOrNull { it.index == value.themeColorIndex }?.color
                    ?: value.customThemeColors.getOrNull(value.themeColorIndex - 10)?.let(::Color)
                    ?: systemAccent,
                statusBar = top,
                navigationBar = bottom,
                onDismiss = { showColorPicker = false },
                onConfirm = { color ->
                    val existing = value.customThemeColors.indexOf(color)
                    val nextColors = if (existing >= 0) value.customThemeColors else value.customThemeColors + color
                    val selectedIndex = if (existing >= 0) existing else value.customThemeColors.size
                    onChange(value.copy(customThemeColors = nextColors, themeColorIndex = 10 + selectedIndex))
                }
            )
        }
    }
}

@Composable
private fun DisplaySettingsPage(
    top: Dp, bottom: Dp, listState: LazyListState, value: AppAppearanceSettings,
    onChange: (AppAppearanceSettings) -> Unit,
    onBack: () -> Unit,
    onRequestResetConfirm: () -> Unit
) {
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().layerBackdrop(contentBackdrop).edgeBlur(
                horizontal = false, extent = top + 84.dp, topExtent = top + 150.dp,
                topStrength = { scrollProgress }, bottomStrength = { 0f }
            ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // 用户 2026-10-30：显示与语言页三个分组标题只留图标、删掉右侧文字 ——
                // 行内标题（语言/字体）与值胶囊已经说明一切。
                SectionHeading(Icons.Default.Language, null); Spacer(Modifier.height(10.dp))
                GroupCard {
                    LanguageSettingRow(
                        selected = value.languageTag,
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(languageTag = it)) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.FontDownload, null); Spacer(Modifier.height(10.dp))
                GroupCard {
                    FontFamilySettingRow(
                        selected = value.fontFamily,
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(fontFamily = it)) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.FormatSize, null); Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextScaleModeChoice(
                        custom = value.customTextScaleEnabled,
                        onSelect = { onChange(value.copy(customTextScaleEnabled = it)) }
                    )
                    TextScaleCard(value = value, onChange = onChange)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(top + 56.dp).background(
            Brush.verticalGradient(listOf(
                pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                Color.Transparent
            ))
        ))
        PageHeader(stringResource(R.string.profile_display), top, onBack,
            contentBackdrop = contentBackdrop, onReset = onRequestResetConfirm)
    }
}

@Composable
private fun FlowSettingsPage(top: Dp, bottom: Dp, value: AppAppearanceSettings,
    onChange: (AppAppearanceSettings) -> Unit, onBack: () -> Unit,
    onRequestResetConfirm: () -> Unit) {
    // 用户 2026-10-30：顶部淡化带照搬主题页 —— 列表滚进顶栏区域被渐次模糊，
    // 不再是一道生硬的分割线。
    val listState = rememberLazyListState()
    RegisterProfileScrollTarget(listState)
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    val originalLabel = stringResource(R.string.flow_original)
    val appleLabel = stringResource(R.string.flow_apple)
    val beautifulLabel = stringResource(R.string.flow_beautiful)
    val solidLabel = stringResource(R.string.flow_solid)
    // 用户 2026-10-30 定的顺序（顺序不要动）：
    //   首页与我的：① 原版纯色 ② 静止背景 ③ 苹果流光 ④ 绚丽歌词
    //   播放器页面：① 静止背景 ② 苹果流光 ③ 绚丽歌词（播放器没有纯色）
    val playerOptions = listOf("0" to originalLabel, "1" to appleLabel, "2" to beautifulLabel)
    val homeOptions = listOf(
        "0" to solidLabel,
        "1" to originalLabel,
        "2" to appleLabel,
        "3" to beautifulLabel
    )
    fun label(options: List<Pair<String, String>>, style: Int) =
        options.firstOrNull { it.first == style.toString() }?.second ?: originalLabel
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val homeKind = homeFlowKind(value.flowHomeStyle)
    val playerKind = playerFlowKind(value.flowPlayerStyle)
    val homeApple = homeKind == 1
    val homeBeautiful = homeKind == 2
    val playerApple = playerKind == 1
    val playerBeautiful = playerKind == 2
    // 与主题页完全对齐：使用 Box 让 LazyColumn 满屏铺底延伸至顶栏下方，
    // 消除 Column 垂直拼接在 PageHeader 下缘造成的生硬裁切分割线，滚动内容顺滑滑入顶栏渐进模糊淡化带。
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键与右上角重置键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 用户 2026-10-30：两组各自独立成卡（不再连在一张卡里），选择卡下面紧跟
            // 各自调节卡，中间不插小节标题；暂停开关独立放最底。
            item {
                GroupCard {
                    SourceOptionsRow(title = stringResource(R.string.flow_home_style),
                        selectedValue = value.flowHomeStyle.toString(), selectedLabel = label(homeOptions, value.flowHomeStyle),
                        options = homeOptions, maxSelectedWidth = 155.dp,
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(flowHomeStyle = it.toInt())) })
                }
            }
            // 用户 2026-10-30：调节项按页面拆成两组 —— 「首页与我的」一套、「播放器页面」一套，
            // 各自只响应自己选的背景类型（苹果流光→速度；绚丽歌词→速度/模糊/亮度）。
            // 选「绚丽歌词」后滑杆要带高度展开动画（expandVertically/shrinkVertically），
            // 否则高度瞬间撑开、内容才淡入，看着像直接冒出来。
            val sliderEnter = fadeIn(tween(240)) +
                expandVertically(expandFrom = Alignment.Top, animationSpec = tween(240, easing = FastOutSlowInEasing))
            val sliderExit = fadeOut(tween(200)) +
                shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(200, easing = FastOutSlowInEasing))
            // 首页与我的调节卡：只响应首页选的背景类型。
            item {
                AnimatedVisibility(visible = homeApple || homeBeautiful, enter = sliderEnter, exit = sliderExit) {
                    GroupCard {
                        AnimatedVisibility(visible = homeApple, enter = sliderEnter, exit = sliderExit) {
                            // 2026-11-07（丙5 任务5）：「首页与我的」滑杆只写首页自己的速度字段，
                            // 与播放器页面的那组彻底独立（旧版两组写同一对字段，动一处两处一起动）。
                            FlowSlider(stringResource(R.string.flow_apple_speed), value.flowHomeAppleSpeed, 5..60,
                                enabled = true,
                                display = { String.format(java.util.Locale.US, "%.1f×", it / 10f) },
                                onChange = { onChange(value.copy(flowHomeAppleSpeed = it)) })
                        }
                        AnimatedVisibility(visible = homeBeautiful, enter = sliderEnter, exit = sliderExit) {
                            Column {
                                if (homeApple) GroupDivider()
                                FlowSlider(stringResource(R.string.flow_beautiful_speed), value.flowHomeBeautifulSpeed, 5..60,
                                    enabled = true,
                                    display = { String.format(java.util.Locale.US, "%.1f×", it / 10f) },
                                    onChange = { onChange(value.copy(flowHomeBeautifulSpeed = it)) })
                                GroupDivider()
                                FlowSlider(stringResource(R.string.flow_blur), value.flowBeautifulBlur, 0..80,
                                    display = { "${it}px" }, onChange = { onChange(value.copy(flowBeautifulBlur = it)) })
                                GroupDivider()
                                FlowSlider(stringResource(R.string.flow_brightness), value.flowBeautifulBrightness, 30..120,
                                    display = { "${it}%" }, onChange = { onChange(value.copy(flowBeautifulBrightness = it)) })
                            }
                        }
                    }
                }
            }
            // 播放器页面选择卡（独立一张卡），下面紧跟播放器页面的调节卡。
            item {
                GroupCard {
                    SourceOptionsRow(title = stringResource(R.string.flow_player_style),
                        selectedValue = value.flowPlayerStyle.toString(), selectedLabel = label(playerOptions, value.flowPlayerStyle),
                        options = playerOptions, maxSelectedWidth = 155.dp,
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(flowPlayerStyle = it.toInt())) })
                }
            }
            item {
                AnimatedVisibility(visible = playerApple || playerBeautiful, enter = sliderEnter, exit = sliderExit) {
                    GroupCard {
                        AnimatedVisibility(visible = playerApple, enter = sliderEnter, exit = sliderExit) {
                            // 2026-11-07（丙5 任务5）：「播放器页面」滑杆只写播放器自己的速度字段。
                            FlowSlider(stringResource(R.string.flow_apple_speed), value.flowPlayerAppleSpeed, 5..60,
                                enabled = true,
                                display = { String.format(java.util.Locale.US, "%.1f×", it / 10f) },
                                onChange = { onChange(value.copy(flowPlayerAppleSpeed = it)) })
                        }
                        AnimatedVisibility(visible = playerBeautiful, enter = sliderEnter, exit = sliderExit) {
                            Column {
                                if (playerApple) GroupDivider()
                                FlowSlider(stringResource(R.string.flow_beautiful_speed), value.flowPlayerBeautifulSpeed, 5..60,
                                    enabled = true,
                                    display = { String.format(java.util.Locale.US, "%.1f×", it / 10f) },
                                    onChange = { onChange(value.copy(flowPlayerBeautifulSpeed = it)) })
                                GroupDivider()
                                FlowSlider(stringResource(R.string.flow_blur), value.flowBeautifulBlur, 0..80,
                                    display = { "${it}px" }, onChange = { onChange(value.copy(flowBeautifulBlur = it)) })
                                GroupDivider()
                                FlowSlider(stringResource(R.string.flow_brightness), value.flowBeautifulBrightness, 30..120,
                                    display = { "${it}%" }, onChange = { onChange(value.copy(flowBeautifulBrightness = it)) })
                            }
                        }
                    }
                }
            }
            // 用户 2026-10-30：暂停流光开关放到整页最底部。
            item {
                GroupCard {
                    SettingRow(stringResource(R.string.flow_pause), null, trailing = {
                        SettingsLiquidToggle(value.flowPauseWithMusic) { onChange(value.copy(flowPauseWithMusic = it)) }
                    })
                }
            }
        }
        // 顶部只留一层极淡的竖向柔化（0.32 封顶），真正的渐进模糊淡化交给上面 LazyColumn 的 edgeBlur —— 与主题页完全同配方。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader(stringResource(R.string.flow_title), top, onBack,
            contentBackdrop = contentBackdrop, onReset = onRequestResetConfirm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlowSlider(title: String, value: Int, range: IntRange, enabled: Boolean = true,
    display: (Int) -> String, onChange: (Int) -> Unit) {
    // 用户 2026-10-30：进度条行样式照 UI材质调节页的 SliderRow ——
    // 右侧数值 labelLarge SemiBold + primary 主题色，标题 bodyLarge 16sp，行高 8dp。
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                // 用户 2026-10-31（本轮）：标题字重对齐 UI材质调节页 SliderRow 的同名标签 ——
                // 那边是 bodyLarge 16sp + FontWeight.SemiBold，这边此前漏了 SemiBold，
                // 思源黑体下「苹果流光速度/绚丽歌词速度/模糊度/亮度」看起来比「模糊半径」
                // 们细一档。同一套 bodyLarge，字体家族本来就一致，只补字重。
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = display(value),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        SettingsLiquidSlider(
            value = value.toFloat(), range = range.first.toFloat()..range.last.toFloat(),
            enabled = enabled, onValueChange = { onChange(it.toInt()) }
        )
    }
}

@Composable
private fun MaterialSettingsPage(
    top: Dp,
    bottom: Dp,
    listState: LazyListState,
    value: AppAppearanceSettings,
    onChange: (AppAppearanceSettings) -> Unit,
    onTuningRowPositioned: (Rect) -> Unit,
    onOpenTuning: () -> Unit,
    onNavTuningRowPositioned: (Rect) -> Unit,
    onOpenNavTuning: () -> Unit,
    onBack: () -> Unit,
    onRequestResetConfirm: () -> Unit
) {
    val glassLabels = listOf(
        R.string.glass_clear, R.string.glass_regular, R.string.glass_thick,
        R.string.glass_system, R.string.glass_flclash_card
    )
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    // 与主题页完全同配方：Box 叠加 + LazyColumn 铺满至顶部 + edgeBlur 渐进模糊淡化带 + 轻柔竖向柔化 + 悬浮 PageHeader
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                MaterialSectionHeading(null)
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_glass),
                        selectedValue = value.glassMaterialMode.toString(),
                        selectedLabel = stringResource(glassLabels.getOrElse(value.glassMaterialMode) { R.string.glass_regular }),
                        options = glassLabels.mapIndexed { index, label -> index.toString() to stringResource(label) },
                        // 用户 2026-10-25：菜单不再有独立材质设置 —— 跟全局 UI 材质走：
                        // 标准卡片（4）= 实色菜单；其余四档玻璃 = 玻璃菜单（原默认档配方）。
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(glassMaterialMode = it.toInt())) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.Tune, null)
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    MaterialTuningEntryRow(
                        modifier = Modifier
                            .hideTransitionSource(ProfileRoute.MATERIAL_TUNING)
                            .fillMaxWidth()
                            .height(56.dp)
                            .onGloballyPositioned { coordinates ->
                                val point = coordinates.positionInWindow()
                                onTuningRowPositioned(Rect(
                                    point.x, point.y,
                                    point.x + coordinates.size.width,
                                    point.y + coordinates.size.height
                                ))
                            }
                            .noRippleClickable(onOpenTuning)
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.Dock, null)
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_navigation_ui_material),
                        selectedValue = value.dockUiMaterialMode.toString(),
                        selectedLabel = stringResource(glassLabels.getOrElse(value.dockUiMaterialMode) { R.string.glass_regular }),
                        options = glassLabels.mapIndexed { index, label -> index.toString() to stringResource(label) },
                        menuMaterialMode = value.glassMaterialMode,
                        onSelect = { onChange(value.copy(dockUiMaterialMode = it.toInt())) }
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.Tune, null)
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    NavMaterialTuningEntryRow(
                        modifier = Modifier
                            .hideTransitionSource(ProfileRoute.NAV_MATERIAL_TUNING)
                            .fillMaxWidth()
                            .height(56.dp)
                            .onGloballyPositioned { coordinates ->
                                val point = coordinates.positionInWindow()
                                onNavTuningRowPositioned(Rect(
                                    point.x, point.y,
                                    point.x + coordinates.size.width,
                                    point.y + coordinates.size.height
                                ))
                            }
                            .noRippleClickable(onOpenNavTuning)
                    )
                }
            }
            item {
                SectionHeading(Icons.Default.UnfoldLess, null)
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    SettingRow(
                        title = stringResource(R.string.profile_navigation_auto_collapse),
                        icon = null,
                        modifier = Modifier.noRippleClickable {
                            onChange(value.copy(dockAutoCollapse = !value.dockAutoCollapse))
                        },
                        trailing = {
                            SettingsLiquidToggle(value.dockAutoCollapse) {
                                onChange(value.copy(dockAutoCollapse = it))
                            }
                        }
                    )
                }
            }
            // 用户 2026-10-25：独立的「菜单材质」设置行已删除 —— 弹出菜单跟随全局
            // 「UI 材质」五档联动（标准卡片 = 实色菜单，四档玻璃 = 玻璃菜单），
            // 由各 SourceOptionsRow 调用点的推导表达式统一供给，动画（FlClash 弹盘）不变。
            // No row of its own for the alert: it follows the global UI material the same way.
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader(stringResource(R.string.profile_glass), top, onBack,
            contentBackdrop = contentBackdrop, onReset = onRequestResetConfirm)
    }
}

@Composable
private fun FontFamilySelectionPage(
    top: Dp,
    bottom: Dp,
    selected: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit
) {
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val listState = rememberLazyListState()
    RegisterProfileScrollTarget(listState)
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 8.dp, bottom = bottom + 20.dp)
        ) {
            item {
                GroupCard {
                    val fonts = listOf(
                        0 to R.string.font_system,
                        1 to R.string.font_round,
                        2 to R.string.font_serif
                    )
                    fonts.forEachIndexed { index, (font, label) ->
                        Row(
                            Modifier.fillMaxWidth().height(56.dp)
                                .noRippleClickable { onSelect(font) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val previewFamily = when (font) {
                                1 -> aospCjkFontFamily()
                                2 -> FontFamily.Serif
                                else -> FontFamily.Default
                            }
                            Text(
                                stringResource(label),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontFamily = previewFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (selected == font) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (index != fonts.lastIndex) GroupDivider()
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader(stringResource(R.string.profile_font_family), top, onBack, contentBackdrop = contentBackdrop)
    }
}

@Composable
private fun PocketTuneThemePreview() {
    val accent = MaterialTheme.colorScheme.primary
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.width(230.dp).clip(RoundedCornerShape(32.dp)).background(MaterialTheme.colorScheme.background).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("PocketTune", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f), MaterialTheme.colorScheme.tertiary))),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MusicNote, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text("正在播放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("随心而听", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("PocketTune Radio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = CircleShape, color = accent, modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(RoundedPlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        }
                    }
                }
                listOf("晨间电台" to "轻松 · 28 首", "城市漫游" to "流行 · 16 首", "纯音乐" to "器乐 · 42 首").forEachIndexed { i, item ->
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(listOf(accent, Color(0xFFAF4AD8), Color(0xFF35C65B))[i]))
                            Column(Modifier.weight(1f).padding(start = 9.dp)) {
                                Text(item.first, style = MaterialTheme.typography.labelMedium)
                                Text(item.second, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        repeat(4) { i ->
                            Box(Modifier.size(if (i == 0) 29.dp else 22.dp).clip(CircleShape)
                                .background(if (i == 0) accent.copy(alpha = 0.16f) else Color.Transparent), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(8.dp).clip(CircleShape)
                                    .background(if (i == 0) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeThumbnail(dark: Boolean, automatic: Boolean, pureBlack: Boolean = false) {
    val backdrop = when {
        pureBlack -> Color.Black
        dark -> Color(0xFF17191D)
        else -> Color(0xFFF0EFF3)
    }
    Box(Modifier.size(50.dp, 34.dp).clip(RoundedCornerShape(10.dp))
        .background(backdrop).padding(5.dp)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(
            if (automatic) Brush.horizontalGradient(listOf(Color(0xFFF2F1F5), Color(0xFF25272B)))
            else Brush.horizontalGradient(listOf(
                if (pureBlack) Color(0xFF090A0C) else if (dark) Color(0xFF34373D) else Color.White,
                if (pureBlack) Color.Black else if (dark) Color(0xFF34373D) else Color.White
            ))
        ))
        Box(Modifier.align(Alignment.CenterStart).padding(start = 5.dp).width(19.dp).height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun ColorStyleThumbnail(style: Int, accent: Color) {
    val neutral = when (style) {
        1 -> lerpColor(Color.White, accent, 0.12f)
        2 -> Color(0xFFE5E6EA)
        3 -> Color(0xFFE0E0E0)
        else -> Color.White
    }
    Box(
        Modifier.size(50.dp, 34.dp).clip(RoundedCornerShape(10.dp))
            .background(neutral).padding(5.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.fillMaxWidth(0.58f).height(4.dp).clip(CircleShape).background(accent))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) { index ->
                    Box(
                        Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(4.dp))
                            .background(if (index == 0) accent.copy(alpha = 0.72f) else neutral.copy(alpha = 0.72f))
                    )
                }
            }
        }
    }
}

/**
 * FlClash's `_ColorSwatches` (lib/views/theme.dart) re-created with Compose
 * primitives: cells are 44dp with a 32dp dot, columns are packed so that the
 * gaps between them are equal, and the container is inset by half the ring's
 * slack so the *dots* — not their selection rings — line up with the row text.
 */
@Composable
private fun ThemeColorSwatches(
    swatches: List<ThemeSwatch>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .padding(horizontal = ColorSwatchInset, vertical = ColorSwatchRowInset)
    ) {
        val cell = ColorSwatchSize
        val gap = ColorSwatchMinGap
        val columns = ((maxWidth + gap) / (cell + gap)).toInt().coerceAtLeast(1)
        val gaps = if (columns > 1) (maxWidth - cell * columns) / (columns - 1) else 0.dp
        Column(verticalArrangement = Arrangement.spacedBy(gaps)) {
            (swatches.map { it as ThemeSwatch? } + null).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gaps)) {
                    row.forEach { swatch ->
                        if (swatch == null) ColorAddDot(onAdd)
                        else ThemeColorDot(swatch, selectedIndex == swatch.index) { onSelect(swatch.index) }
                    }
                }
            }
        }
    }
}

private val ColorSwatchSize = 44.dp
private val ColorSwatchDot = 32.dp
private val ColorSwatchRing = 2.5.dp
private val ColorSwatchMinGap = 6.dp
private val ColorSwatchInset = 10.dp
private val ColorSwatchRowInset = 12.dp
private const val ColorSwatchMillis = 200

@Composable
private fun ThemeColorDot(swatch: ThemeSwatch, selected: Boolean, onClick: () -> Unit) {
    val checkTint = if (swatch.color.luminance() > 0.5f) Color.Black else Color.White
    val scope = rememberCoroutineScope()
    val currentOnClick by rememberUpdatedState(onClick)
    val selectAnim = remember { Animatable(if (selected) 1f else 0f) }
    val checkTrimAnim = remember { Animatable(if (selected) 1f else 0f) }
    val checkAlphaAnim = remember { Animatable(if (selected) 1f else 0f) }
    val pressAnim = remember { Animatable(0f) }
    var hasInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(selected) {
        if (!hasInitialized) {
            hasInitialized = true
            selectAnim.snapTo(if (selected) 1f else 0f)
            checkTrimAnim.snapTo(if (selected) 1f else 0f)
            checkAlphaAnim.snapTo(if (selected) 1f else 0f)
            return@LaunchedEffect
        }
        if (selected) {
            launch {
                selectAnim.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 360f))
            }
            launch {
                if (checkTrimAnim.value <= 0.01f) {
                    checkTrimAnim.snapTo(0f)
                }
                delay(35)
                checkTrimAnim.animateTo(
                    1f,
                    tween(durationMillis = 230, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            launch {
                delay(25)
                checkAlphaAnim.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
            }
        } else {
            launch {
                selectAnim.animateTo(0f, tween(durationMillis = 190, easing = FastOutSlowInEasing))
            }
            launch {
                checkTrimAnim.animateTo(0f, tween(durationMillis = 130, easing = FastOutSlowInEasing))
            }
            launch {
                checkAlphaAnim.animateTo(0f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
            }
        }
    }

    val fullCheckPath = remember { Path() }
    val drawnCheckPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    var lastCheckSize by remember { mutableStateOf(Size.Unspecified) }

    Canvas(
        Modifier
            .size(ColorSwatchSize)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val pressJob = scope.launch {
                            pressAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 500f))
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressJob.cancel()
                            scope.launch {
                                pressAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 500f))
                            }
                        }
                    },
                    onTap = { currentOnClick() }
                )
            }
    ) {
        val pressScale = 1f - 0.10f * pressAnim.value
        val selectT = selectAnim.value
        val checkAlpha = checkAlphaAnim.value.coerceIn(0f, 1f)
        val checkTrim = checkTrimAnim.value.coerceIn(0f, 1f)

        withTransform({ scale(pressScale, pressScale, center) }) {
            val baseDotR = ColorSwatchDot.toPx() / 2f
            if (selectT > 0.002f) {
                val ringAlpha = selectT.coerceIn(0f, 1f)
                val ringStrokeW = ColorSwatchRing.toPx() * ringAlpha
                val targetRingR = (size.minDimension - ColorSwatchRing.toPx()) / 2f
                val ringR = lerpFloat(baseDotR * 0.92f, targetRingR, selectT)
                if (ringR > 0f && ringStrokeW > 0f) {
                    drawCircle(
                        color = swatch.color.copy(alpha = ringAlpha),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = ringStrokeW)
                    )
                }
            }

            val dotScale = 1f - 0.15f * selectT
            val dotR = (baseDotR * dotScale).coerceAtLeast(0f)
            if (dotR > 0f) {
                drawCircle(
                    color = swatch.color,
                    radius = dotR,
                    center = center
                )
            }

            if (checkAlpha > 0.005f && checkTrim > 0.005f) {
                if (lastCheckSize != size) {
                    lastCheckSize = size
                    val s = 18.dp.toPx()
                    val cx = center.x
                    val cy = center.y
                    fullCheckPath.reset()
                    fullCheckPath.moveTo(cx - s * 0.30f, cy + s * 0.02f)
                    fullCheckPath.lineTo(cx - s * 0.07f, cy + s * 0.24f)
                    fullCheckPath.lineTo(cx + s * 0.31f, cy - s * 0.21f)
                    pathMeasure.setPath(fullCheckPath, false)
                }
                drawnCheckPath.reset()
                pathMeasure.getSegment(0f, pathMeasure.length * checkTrim, drawnCheckPath, true)
                val checkScale = 0.86f + 0.14f * selectT.coerceIn(0f, 1.08f)
                withTransform({ scale(checkScale, checkScale, center) }) {
                    drawPath(
                        path = drawnCheckPath,
                        color = checkTint.copy(alpha = checkAlpha),
                        style = Stroke(
                            width = 2.3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorAddDot(onClick: () -> Unit) {
    Box(
        Modifier.size(ColorSwatchSize).clip(CircleShape).noRippleClickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(ColorSwatchDot).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp))
        }
    }
}

/** Flutter's `Curves.easeOutBack`. */
private val EaseOutBack = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

@Composable
private fun DisclaimerPage(top: Dp, bottom: Dp, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // 用户 2026-10-29：顶部的"白板"是免责声明卡片滚到顶栏下面时露出的生硬上边缘
    // （页底色上一块实色圆角卡，那条边界看起来就是一条难受的分割线）。
    // 照搬关于页同款「渐进模糊淡化带」：内容滚进顶栏区域被渐次模糊 + 一层极淡的
    // 竖向柔化（0.32 封顶），卡片边缘在模糊里溶解，不再有白板和分割线。
    val scrollState = rememberScrollState()
    RegisterProfileScrollTarget(scrollState)
    val density = LocalDensity.current
    val saturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(saturatePx) {
        derivedStateOf { (scrollState.value / saturatePx).coerceIn(0f, 1f) }
    }
    Box(Modifier.fillMaxSize().background(profileFlowPageColor(colors))) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        // 2026-10-22：条款从一句扩写为「定位 / 链接导入 / 数据与隐私 / 版权 / 担保」五段，
        // 单屏放不下，改成整页纵向滚动（滚动条不外露，符合零分割线原则）。
        Column(
            Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .verticalScroll(scrollState)
                .edgeBlur(
                    horizontal = false,
                    extent = top + 84.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { 0f }
                )
                .padding(start = 18.dp, end = 18.dp, top = top + 70.dp, bottom = bottom + 22.dp)
        ) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(profileCardColor(colors)).padding(22.dp)) {
                Text(stringResource(R.string.profile_disclaimer), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.profile_disclaimer_body),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                    color = colors.onSurfaceVariant
                )
            }
        }
        // 顶部只留一层极淡的竖向柔化（0.32 封顶），真正的"淡化"交给上面滚动列的
        // edgeBlur 渐进模糊 —— 与关于页同配方。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.surface.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            colors.surface.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader(stringResource(R.string.profile_disclaimer), top, onBack, contentBackdrop = contentBackdrop)
    }
}

@Composable
private fun AboutPage(
    top: Dp,
    bottom: Dp,
    cacheSize: Long,
    /** 列表状态由 ProfileHubScreen 层持有：进二级页（免责声明）被销毁再回来时，滚动位置不回顶。 */
    listState: LazyListState,
    onOpenSource: () -> Unit = {},
    onDisclaimer: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenSourceRowPositioned: ((Rect) -> Unit)? = null,
    /** 免责声明行的窗口 bounds：转场光圈要从这一行展开/收回（旧版没上报 → sourceBounds 为 null → 无动画）。 */
    onDisclaimerRowPositioned: ((Rect) -> Unit)? = null,
    menuMaterialMode: Int = 0,
    appIconStyle: String = "dark"
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.00" }

    // 持久化流光效果配置：默认 OS3 (1)，支持 OS2 (0) 与 OS1 (2)
    val prefs = remember { context.getSharedPreferences("pocket_tune_settings", Context.MODE_PRIVATE) }
    var bgEffectVersion by remember { mutableIntStateOf(prefs.getInt("bg_effect_version", 1)) }

    // 用户 2026-10-30（第七轮）：右上角那个「OS 3 / OS 2 / OS 1」定制胶囊与面板整套删除，
    // 换成项目里现成的 SourceOptionsRow 菜单（和「跟随系统」「思源黑体」同一个组件、同一套
    // 展开/收起动画）。旧实现自带一层取样层 + 弹簧面板，展开曲线怎么调都跟别处不一致。
    // 现在效果切换是列表里的一行，取样层也就不需要了。
    val logoHeightPx = with(density) { 260.dp.toPx() }
    val scrollProgress by remember(logoHeightPx, listState) {
        derivedStateOf {
            val index = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            if (index > 0) 1f else (offset.toFloat() / logoHeightPx).coerceIn(0f, 1f)
        }
    }

    val isOs1 = bgEffectVersion == 2
    val isOs3 = bgEffectVersion == 1
    RegisterProfileBackdropAnimation(active = !isOs1)

    // 用户 2026-10-29：Hero 块以前是 `top + 80dp`，贴着状态栏往下一点就开始，看着"顶"得慌。
    // 照 Halcyon 的排法（heroTopPadding 148 + 顶部栏高度）换算过来：整块（图标 108 + 18 +
    // 标题 + 4 + 版本号 ≈ 196dp）的中心落在屏幕中线偏上 56dp，也就是"正中间偏上一点点"。
    // 2026-10-29 晚再上移 24dp（偏上 80dp）：图标、英文名、版本号三样是一整块，一起走。
    // 用户 2026-10-30：这块整体再往上挪一点（80dp → 96dp），只挪 Hero 这一整块，
    // 其余内容（列表、顶栏、OS 胶囊）一律不动。
    // 用户 2026-10-30（第十一轮）：三样（图标 / PocketTune / 版本号）再整体上移 16dp
    // （96dp → 112dp），图标与标题、标题与版本号的间隔都收成 0dp —— 整块高度因此从 196dp
    // 瘦到 164dp（108 图标 + 36 标题行 + 20 版本行），公式里的半高同步换成 82dp（= 164/2），
    // 保证"上移"是平移而不是把中心也带偏。底下的面板（列表、卡片、顶栏、右上角胶囊）都不动。
    val screenHeightDp = configuration.screenHeightDp.dp
    val heroTopPadding = (
        top + (screenHeightDp - top) * 0.5f - 112.dp - 164.dp / 2f
        ).coerceAtLeast(top + 24.dp)

    // 用户 2026-10-29：英文标题以前只有一小截带颜色、其余发灰 —— 渐变终点写死在 380px，
    // 而 35sp × 9 个字符的实际宽度早就超过它，超出部分所有像素都取最后一个色标（近灰白）。
    // 现在按文字实测尺寸铺满整条渐变：整个词一起在背景流光里呼吸，不再有"半截灰"。
    var titleSizePx by remember { mutableStateOf(IntSize.Zero) }
    val animTime = rememberFrameTimeSeconds(!isOs1)
    val time = animTime()
    val titleBrush = remember(isDark, isOs1, time, titleSizePx) {
        if (isOs1) {
            null
        } else {
            val shift = (kotlin.math.sin(time * 0.9f) + 1f) / 2f
            val w = titleSizePx.width.toFloat().takeIf { it > 0f } ?: 560f
            val h = titleSizePx.height.toFloat().takeIf { it > 0f } ?: 90f
            // 两端与背景流光的冷暖一致（深色=天蓝/靛/粉，浅色=同色系的深版），
            // 相位随呼吸左右推移，读起来才像"字里透出后面的光"。
            val stops = if (isDark) {
                listOf(0xFF7DD3FC, 0xFFC7D2FE, 0xFFF9A8D4, 0xFFA5B4FC, 0xFF67E8F9)
            } else {
                listOf(0xFF0284C7, 0xFF4338CA, 0xFFBE185D, 0xFF6D28D9, 0xFF0E7490)
            }.map { Color(it) }
            Brush.linearGradient(
                colors = stops,
                start = Offset(-w * 0.25f + w * shift * 0.5f, 0f),
                end = Offset(w * 1.15f + w * shift * 0.5f, h)
            )
        }
    }

    val bgEffectBackdrop = rememberLayerBackdrop()
    BgEffectBackground(
        dynamicBackground = !isOs1,
        modifier = Modifier.fillMaxSize(),
        bgModifier = Modifier.layerBackdrop(bgEffectBackdrop),
        effectBackground = !isOs1,
        isDarkTheme = isDark,
        isOs3 = isOs3,
        alpha = { (1f - scrollProgress).coerceIn(0f, 1f) },
    ) {
        CompositionLocalProvider(LocalProfileFlowBackdrop provides bgEffectBackdrop) {
            Box(Modifier.fillMaxSize()) {
            // 1. Hero 区域：居中大图标、英文名字与版本号，视差上滑并淡出
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = (1f - scrollProgress * 1.35f).coerceIn(0f, 1f)
                        translationY = -with(density) { 96.dp.toPx() } * scrollProgress
                    }
                    .padding(top = heroTopPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AndroidView(
                    factory = { ctx ->
                        android.widget.ImageView(ctx).apply {
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                            setImageResource(com.pocket.tune.data.AppIconManager.selectedIconRes(appIconStyle))
                        }
                    },
                    modifier = Modifier
                        .size(108.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .flClashCardShadow(corner = 26.dp, dark = isDark)
                )
                // 用户 2026-10-30（第十一轮）：「图标跟 PocketTune 的距离感觉有点远，要跟
                // PocketTune 到版本号的距离一样」。
                // 这里两个间隔**都取 0dp**，让它俩的视觉间距由字体自身的行内留白决定：
                // 标题 35sp 落在 36sp 的行框里（思源/Noto 的 ascent 1160‰、descent 288‰），
                // 基线在 33.3sp，大写字母顶边离行框顶 ≈ 8.1dp；版本号 14sp/20sp 行高，
                // 顶边离行框顶 ≈ 6.0dp，加上标题行框底部那 2.7dp 空白 → 两段都是 ≈ 8dp。
                // 只要间隔一个数，换任何字体两段都还相等（残差 < 1dp），所以不用再猜 dp。
                Spacer(Modifier.height(0.dp))
                Text(
                    text = "PocketTune",
                    // 实测字宽交给上面的渐变用，整词铺满流光（不再有一截发灰）。
                    modifier = Modifier.onSizeChanged { titleSizePx = it },
                    style = if (titleBrush != null) {
                        MaterialTheme.typography.headlineMedium.copy(
                            brush = titleBrush,
                            fontWeight = FontWeight.Bold,
                            fontSize = 35.sp,
                            letterSpacing = 0.5.sp
                        )
                    } else {
                        MaterialTheme.typography.headlineMedium.copy(
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 35.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                )
                // 用户 2026-10-30（第十一轮）：与上面图标那一个同一规矩 —— 0dp，
                // 视觉间距交给两份字体各自的行内留白，两段因此天然相等。
                Spacer(Modifier.height(0.dp))
                Text(
                    text = "v$version",
                    // 用户 2026-10-30：Medium(500) 在旧映射下实际按 400 画 —— 深度扫描统一成 550。
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(550)),
                    color = colors.onSurfaceVariant
                )
            }

            // 2. 列表内容：首屏直接露出「开源项目许可 / Apache-2.0 协议」整行。
            val screenHeight = configuration.screenHeightDp.dp
            // 用户 2026-10-30：进页面就要看到「开源项目许可」，且「Apache-2.0 协议」摘要
            // 底边距屏幕底边 ≈ 1.5 个大写 A 的高度（bodySmall 12sp 帽高 ≈ 8.5dp × 1.5 ≈ 13dp）。
            // 从卡片顶往下数：仓库/更新/许可三行，每行 = 24(titleMedium) + 16(bodySmall) +
            // 32(上下内边距) = 72dp，许可摘要底边在卡片顶下 200dp，加 13dp 间隙
            // → 首屏卡片可见高度 = 213dp。卡片顶 = 占位 Spacer + 「项目」标题块
            // （42dp 上内边距 + 22dp 行高 + 4dp 间隙 = 68dp）。代回旧公式
            // （screenHeight - top - X）解出 X = 281 - top，top 上下抵消 → spacer = screenHeight - 281，
            // 可见高度与状态栏高度无关。真机实测（同日第二轮）285 时摘要贴着屏幕底边，
            // 再提 4dp 余量 → 281。想微调只改这一个数字：调大露得更多，调小露得更少。
            val spacerHeight = (screenHeight - 309.dp).coerceAtLeast(280.dp)

            // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
            // 关于页返回键在列表内部（第一个 item），滚动时会有极轻微的自身残影，
            // 但不会像采样整页那样形成常驻动画循环卡死。
            val contentBackdrop = rememberLayerBackdrop()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop)
                    // 用户 2026-10-29：顶部那条"淡化带"以前是 `surface` 0.94 的实色方块，
                    // 浅色主题下就是糊了一层白雾。改成和首页同款的真渐进模糊：列表滚到顶部栏
                    // 下方时被渐次模糊（edgeBlur 的竖向版本），强度跟着 scrollProgress 长。
                    .edgeBlur(
                        horizontal = false,
                        extent = top + 84.dp,
                        topExtent = top + 150.dp,
                        topStrength = { scrollProgress },
                        bottomStrength = { 0f }
                    ),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = bottom + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 顶部占位 Spacer：将卡片推到首屏底部刚刚好露出前两行
                item(key = "heroSpacer") {
                    Spacer(Modifier.height(spacerHeight))
                }

                // 项目与软件卡片：将「项目」标题紧贴在卡片上方，整体向下平移
                item {
                    Column {
                        SectionCaption("项目", emphasize = true)
                        Spacer(Modifier.height(4.dp))
                        GroupCard {
                        // 仓库
                        ActionSetting(
                            icon = Icons.Default.Settings,
                            title = "项目仓库",
                            summary = "个人开源项目 · 暂未公开发布",
                            onClick = {
                                toast(context, "项目代码暂未推送到公开仓库")
                            }
                        )
                        // 软件更新
                        ActionSetting(
                            icon = Icons.Default.Info,
                            title = "软件更新",
                            summary = "当前版本 v$version · 已是最新",
                            onClick = {
                                toast(context, "当前已是最新版本 v$version")
                            }
                        )
                        // 开源项目许可
                        ActionSetting(
                            icon = Icons.Default.Security,
                            title = "开源项目许可",
                            summary = "Apache-2.0 协议",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.apache.org/licenses/LICENSE-2.0"))
                                    context.startActivity(intent)
                                }
                            }
                        )
                        // 免责声明 (从首页融合进关于页)
                        ActionSetting(
                            icon = Icons.Default.Gavel,
                            title = stringResource(R.string.profile_disclaimer),
                            summary = stringResource(R.string.profile_disclaimer_short),
                            onClick = onDisclaimer,
                            // 上报这一行的窗口 bounds：进免责声明页的转场光圈从这行展开
                            //（与首页各设置行、主题页 UI 材质行同一套机制）。
                            modifier = Modifier.hideTransitionSource(ProfileRoute.DISCLAIMER).onGloballyPositioned { coordinates ->
                                val point = coordinates.positionInWindow()
                                onDisclaimerRowPositioned?.invoke(
                                    Rect(
                                        point.x, point.y,
                                        point.x + coordinates.size.width,
                                        point.y + coordinates.size.height
                                    )
                                )
                            }
                        )
                        // 临时缓存清理
                        ActionSetting(
                            icon = Icons.Default.CleaningServices,
                            title = stringResource(R.string.profile_cache),
                            summary = stringResource(R.string.profile_cache_summary, formatBytes(cacheSize)),
                            onClick = onClearCache
                        )
                    }
                    }
                }

                // 用户 2026-10-30（第九轮）：「我让你给它加在那个右上角，你干嘛在这又给我弄了
                // 一个椭圆形的放在这儿？把这个『外观效果』『背景效果』还有右边那个胶囊删掉，
                // 弄在右上角一个小小的、点开就可以展开菜单的胶囊，选的是 OS 3 就显示 OS 3。」
                // 所以列表里这一块整体删掉 —— 选择入口搬到顶部顶栏右侧（PageHeader 的
                // trailing 槽位），复用同一个 SourceOptionsRow 的菜单机器（compact 模式：
                // 不画设置行，只画那枚小胶囊）。

                // 开源项目列表标题
                item {
                    SectionCaption("使用的开源项目与组件")
                }

                // 开源项目列表卡片
                item {
                    GroupCard {
                        // 用户 2026-10-29：同步去掉行间那条 1dp 灰线（Halcyon 风格：纯 padding 分行）。
                        openSourceItems.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                            context.startActivity(intent)
                                        }
                                    }
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${item.author} · ${item.name}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = colors.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.desc,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(550)),
                                    color = colors.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }

            // 3. 顶部淡化带与 TopBar：左侧返回键、中间"关于"文字（滚动才淡入）、右侧 OS3 液态玻璃胶囊
            val topBarHeight = top + 56.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarHeight + 16.dp)
                    .zIndex(40f)
            ) {
                // 顶部只留一层极淡的竖向柔化（0.32 封顶），真正的"淡化"交给上面 LazyColumn
                // 的 edgeBlur 渐进模糊 —— 旧版 0.94 的实色块就是那层白雾的来源。
                val aboutPageColor = profilePageColor(colors)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topBarHeight)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    aboutPageColor.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                                    aboutPageColor.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // 顶部操作栏内容（只有返回键与居中标题；OS 胶囊见下方独立浮层）
                PageHeader(
                    title = stringResource(R.string.profile_about),
                    top = top,
                    onBack = onBack,
                    titleAlpha = scrollProgress, // 刚进入为 0（不显示），往下翻才淡入
                    // 用户 2026-10-29：Halcyon 的关于页标题是居中的（centeredTitle = true），
                    // 旧版跟着其它二级页贴在左下角，往下翻时"关于"两个字挤在左上。
                    centerTitle = true,
                    contentBackdrop = contentBackdrop,
                    bgBackdrop = bgEffectBackdrop,
                    // 用户 2026-10-30（第九轮）：背景效果（OS 3 / OS 2 / OS 1）的入口搬到顶栏
                    // 右上角 —— 一枚小胶囊，当前选的是 OS 3 就只显示「OS 3」，点开就是那套
                    // 现成的 ProfileSameWindowMenu（compact 模式复用 SourceOptionsRow 的整套机器）。
                    trailing = {
                        SourceOptionsRow(
                            title = "",
                            selectedValue = bgEffectVersion.toString(),
                            selectedLabel = when (bgEffectVersion) {
                                0 -> "OS 2"
                                2 -> "OS 1"
                                else -> "OS 3"
                            },
                            options = listOf(
                                "1" to "流光呼吸 · OS 3",
                                "0" to "柔和光晕 · OS 2",
                                "2" to "纯净静态 · OS 1"
                            ),
                            onSelect = { picked ->
                                bgEffectVersion = picked.toInt()
                                prefs.edit().putInt("bg_effect_version", picked.toInt()).apply()
                            },
                            menuMaterialMode = menuMaterialMode,
                            compact = true
                        )
                    }
                )
            }

        }
        }
    }
}

private data class OpenSourceItem(
    val name: String,
    val author: String,
    val url: String,
    val desc: String
)

private val openSourceItems = listOf(
    OpenSourceItem("KA Music (kgka_Music_hl)", "umr-xiaomai", "https://github.com/umr-xiaomai/kgka_Music_hl", "酷狗歌单与播放直链中转服务器对接（music.api.hoilai.cn；README 标注 MIT + 勿商用声明，限非商用学习用途）"),
    OpenSourceItem("Halcyon", "Kifranei", "https://github.com/Kifranei/Halcyon", "Apache-2.0；播放页与设置页流光背景渲染代码来源（含改动）"),
    OpenSourceItem("Liquify", "3bdul7akim", "https://github.com/3bdul7akim/liquify", "液态玻璃折射与高光引擎，用于导航栏与玻璃组件"),
    OpenSourceItem("AndroidLiquidGlass", "Kyant（kyant0）", "https://github.com/Kyant0/AndroidLiquidGlass", "液态玻璃底层原作，核心折射与高光算法来源"),
    OpenSourceItem("kyant-shapes", "kyant0", "https://github.com/kyant0/shapes", "胶囊与平滑圆角形状库，用于液态玻璃形状裁剪"),
    OpenSourceItem("FlClash", "chen08209", "https://github.com/chen08209/FlClash", "UI与动效设计参考，播放器与弹窗代码移植来源"),
    OpenSourceItem("AndroidX Media3", "Google", "https://github.com/androidx/media", "Android 原生媒体库与音频播放核心引擎"),
    OpenSourceItem("Font Awesome Free", "Fonticons, Inc.", "https://fontawesome.com", "开源矢量图标库，用于导航栏与功能图标"),
    OpenSourceItem("Lucide", "Lucide Contributors", "https://lucide.dev", "精美开源图标库，用于播放控制等矢量图标"),
    OpenSourceItem("Heroicons", "Tailwind Labs", "https://heroicons.com", "现代扁平矢量图标，用于播放状态与界面图标"),
    OpenSourceItem("Morphicons", "Morphicons", "https://morphicons.com", "图标形变动画参数参考，用于播放暂停平滑切换"),
    OpenSourceItem("Geource Sans", "howlingFounts", "https://github.com/howlingFounts/GeourceSans", "免费商用中文字体，用于界面中文文字排版")
)

@Composable
private fun OpenSourceLicensesPage(top: Dp, bottom: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val listState = rememberLazyListState()
    RegisterProfileScrollTarget(listState)
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // 用户 2026-10-30：返回键实时折射滚动内容 —— 独立录制层只录列表内容。
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GroupCard {
                    openSourceItems.forEachIndexed { index, item ->
                        if (index > 0) GroupDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(item.url)
                                        )
                                        context.startActivity(intent)
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "${item.author} · ${item.name}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(550)),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.desc,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(550)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(top + 56.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            pageBackground.copy(alpha = (scrollProgress * 0.32f).coerceIn(0f, 0.32f)),
                            pageBackground.copy(alpha = (scrollProgress * 0.10f).coerceIn(0f, 0.10f)),
                            Color.Transparent
                        )
                    )
                )
        )
        PageHeader("开源项目与许可", top, onBack, contentBackdrop = contentBackdrop)
    }
}

private data class FeedbackChannelItem(val label: String, val value: String)
private data class FeedbackChannelGroup(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val items: List<FeedbackChannelItem>
)

@Composable
private fun FeedbackSettingsPage(
    top: Dp,
    bottom: Dp,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val toolbarHeight = 70.dp
    val density = LocalDensity.current
    val headerSaturatePx = with(density) { (top + 150.dp).toPx() }
    val scrollProgress by remember(headerSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / headerSaturatePx).coerceIn(0f, 1f)
        }
    }
    var copiedValue by remember { mutableStateOf<String?>(null) }
    var copiedResetJob by remember { mutableStateOf<Job?>(null) }

    fun copyContact(label: String, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        copiedValue = value
        copiedResetJob?.cancel()
        copiedResetJob = scope.launch {
            delay(1_600L)
            if (copiedValue == value) copiedValue = null
        }
        toast(context, context.getString(R.string.feedback_copied_toast, value))
    }

    val channels = listOf(
        FeedbackChannelGroup(
            key = "email",
            title = stringResource(R.string.feedback_channel_email),
            icon = Icons.Default.Email,
            items = listOf(
                FeedbackChannelItem(stringResource(R.string.feedback_item_gmail), "chenzhezhe35@gmail.com"),
                FeedbackChannelItem(stringResource(R.string.feedback_item_qq_mail), "2771212169@qq.com")
            )
        ),
        FeedbackChannelGroup(
            key = "wechat",
            title = stringResource(R.string.feedback_channel_wechat),
            icon = Icons.Default.Forum,
            items = listOf(
                FeedbackChannelItem(stringResource(R.string.feedback_item_wechat), "czz540212")
            )
        ),
        FeedbackChannelGroup(
            key = "qq",
            title = stringResource(R.string.feedback_channel_qq),
            icon = Icons.AutoMirrored.Filled.Chat,
            items = listOf(
                FeedbackChannelItem(stringResource(R.string.feedback_item_qq), "2771212169")
            )
        ),
        FeedbackChannelGroup(
            key = "douyin",
            title = stringResource(R.string.feedback_channel_douyin),
            icon = Icons.Default.MusicNote,
            items = listOf(
                FeedbackChannelItem(stringResource(R.string.feedback_item_douyin_primary), "39859843627"),
                FeedbackChannelItem(stringResource(R.string.feedback_item_douyin_secondary), "96826555708")
            )
        ),
        FeedbackChannelGroup(
            key = "kuaishou",
            title = stringResource(R.string.feedback_channel_kuaishou),
            icon = Icons.Default.SmartDisplay,
            items = listOf(
                FeedbackChannelItem(stringResource(R.string.feedback_item_kuaishou), "czz10212")
            )
        )
    )

    Box(Modifier.fillMaxSize().background(pageBackground)) {
        val contentBackdrop = rememberLayerBackdrop()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .edgeBlur(
                    horizontal = false,
                    extent = 96.dp,
                    topExtent = top + 150.dp,
                    topStrength = { scrollProgress },
                    bottomStrength = { if (listState.canScrollForward) 1f else 0f }
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + toolbarHeight + 4.dp, bottom = bottom + 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            channels.forEach { group ->
                item(key = group.key) {
                    SectionHeading(icon = group.icon, title = group.title)
                    Spacer(Modifier.height(10.dp))
                    GroupCard {
                        group.items.forEachIndexed { index, contact ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                )
                            }
                            FeedbackContactRow(
                                label = contact.label,
                                value = contact.value,
                                copied = copiedValue == contact.value,
                                onCopy = { copyContact(contact.label, contact.value) }
                            )
                        }
                    }
                }
            }
        }
        PageHeader(
            title = stringResource(R.string.profile_feedback),
            top = top,
            onBack = onBack,
            contentBackdrop = contentBackdrop
        )
    }
}

@Composable
private fun FeedbackContactRow(
    label: String,
    value: String,
    copied: Boolean,
    onCopy: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val buttonBg by animateColorAsState(
        targetValue = if (copied) colors.primary else colors.primary.copy(alpha = 0.12f),
        animationSpec = tween(200),
        label = "feedbackCopyBg"
    )
    val buttonInk by animateColorAsState(
        targetValue = if (copied) colors.onPrimary else colors.primary,
        animationSpec = tween(200),
        label = "feedbackCopyInk"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            RadioSongTitle(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight(550)
                ),
                color = colors.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                holdMs = 2_000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                alwaysActive = true
            )
        }
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(buttonBg)
                .noRippleClickable(onCopy)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = null,
                tint = buttonInk,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = stringResource(if (copied) R.string.feedback_copied else R.string.feedback_copy),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = buttonInk,
                maxLines = 1
            )
        }
    }
}

/**
 * FlClash's FloatingHeader translated directly from `lib/ui/sheet_header.dart` and `lib/ui/scaffold.dart`:
 * Fades the surface behind [child] toward its foot so content reads through,
 * easing out over [overhang] (16dp) past the foot so the fade shows no edge.
 */
@Composable
internal fun FloatingHeader(
    backgroundColor: Color,
    topInset: Dp,
    toolbarHeight: Dp = 70.dp,
    overhang: Dp = 16.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val totalHeight = topInset + toolbarHeight + overhang
    val fadeStartFraction = if (totalHeight > 0.dp) {
        (topInset / (topInset + toolbarHeight)).coerceIn(0f, 1f)
    } else 0.5f

    val scrimBrush = remember(backgroundColor, totalHeight, overhang, fadeStartFraction) {
        val start = ((totalHeight - overhang) * fadeStartFraction / totalHeight).coerceIn(0f, 1f)
        val alphaBase = 0.95f
        val fadeSteps = 8
        val colorStops = mutableListOf<Pair<Float, Color>>()
        colorStops.add(0f to backgroundColor.copy(alpha = alphaBase))
        for (i in 0..fadeSteps) {
            val t = i / fadeSteps.toFloat()
            val stop = start + (1f - start) * t
            val curvedT = (Math.sin((t.toDouble() - 0.5) * Math.PI) / 2.0 + 0.5).toFloat()
            val alpha = alphaBase * (1f - curvedT)
            colorStops.add(stop to backgroundColor.copy(alpha = alpha))
        }
        Brush.verticalGradient(colorStops = colorStops.toTypedArray())
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .background(scrimBrush)
        )
        content()
    }
}

@Composable
internal fun PageHeader(
    title: String,
    top: Dp,
    onBack: () -> Unit,
    titleAlpha: Float = 1f,
    /** 标题是否居中（Halcyon 的关于页是 centeredTitle，右侧还挂着 OS 胶囊）。 */
    centerTitle: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    trailingWidth: Dp = 0.dp,
    /**
     * 页面滚动内容的独立录制层（由各二级页自己挂在自己的滚动容器上，只录内容、
     * 不录返回键玻璃自身）。并进取样源后，滚动内容经过返回键下方时玻璃实时折射。
     * 用户 2026-10-30：不能直接采样宿主整页 layerBackdrop（含玻璃自身 + 流光常驻
     * 动画），那会形成每帧自指重绘循环卡死二级页 —— 参考首页液态玻璃控件的做法，
     * 只采样分离的内容图层。
     */
    contentBackdrop: com.hakim.liquify.Backdrop? = null,
    bgBackdrop: com.hakim.liquify.Backdrop? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onReset: (() -> Unit)? = null
) {
    val materialMode = LocalUIMaterialMode.current
    val glassPresence = LocalUIGlassPresence.current.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f

    // 玻璃 ↔ 标准卡片切换期间维持 liquify 挂载直至 380ms 渐变完成（模糊/折射/高光平滑归零、实色底平滑补满），
    // 消除旧版「玻璃切标准卡片瞬间硬跳、反向才有动画」的不对称缺陷。
    val isGlass = (materialMode in 0..3) || glassPresence > 0.005f
    // ⚠️ 2026-10-22：材质必须取全 App 那一份（ProvideGlassMaterial，切换带 380ms 过渡）。
    // 旧版在这里按 materialMode 手搓了四套 GlassMaterial —— 和设置页里其它玻璃控件不是
    // 同一个来源，切到「液态玻璃」后这枚返回键的折射/模糊参数仍停在旧配方上，
    // 看上去就像"没跟着变"。
    val glassMaterial = LocalGlassMaterial.current
    val backLabel = stringResource(R.string.action_back)

    // ⚠️ 2026-10-22 修「标题压在液态玻璃上面」：
    // 返回键的玻璃原本只采样一块纯色（rememberCanvasBackdrop 里一个 drawRect），
    // 背后没有任何可折射的内容 —— 纯色上叠一层清晰玻璃等于看不见，只有压到标题上才
    // 露出破绽：标题是 Row 里后画的兄弟，永远盖在玻璃上。
    //
    // 现在把「标题 + 背景」一起录进一个图层作为取样源，返回键放到图层之外、
    // 用 zIndex 压在标题上方：拖动它盖住标题时，字是从玻璃透镜里折射出来的，
    // 而不是浮在玻璃表面。所有二级页（主题/显示与语言/UI材质/调整/播放背景/免责声明/
    // 关于/开源许可/字体）共用这一个 PageHeader，改一处全部生效。
    //
    // ⚠️ 2026-10-30（第六轮，用户："这个控件有问题，我怀疑它的材质是透明的"）：
    // 取样源里那块纯色底换成了「容器里真正在显示的那份背景层」（LocalProfileFlowBackdrop，
    // 流光/静止封面/纯色都在里面，且是和首页同一个 SharedFlowClock，所以玻璃里的光在动）。
    // 没有背景层时（关于页 / 纯文字说明页 / 没在放歌）退回不透明页面底色 —— 以前这里用的是
    // `profileFlowPageColor`，流行为激活时是全透明，等于给玻璃垫了一块"什么都没有"。
    val titleBackdrop = rememberLayerBackdrop()
    val flowBackdrop = bgBackdrop ?: LocalProfileFlowBackdrop.current
    val staticBackdrop = rememberCanvasBackdrop { drawRect(profilePageColor(colors)) }
    val baseBackdrop = flowBackdrop ?: staticBackdrop
    val buttonBackdrop = when {
        contentBackdrop != null ->
            rememberCombinedBackdrop(baseBackdrop, titleBackdrop, contentBackdrop)
        else -> rememberCombinedBackdrop(baseBackdrop, titleBackdrop)
    }
    val interaction = rememberInteractiveHighlight()

    Box(
        Modifier
            .fillMaxWidth()
            // Keep the header above scrolling siblings; the back lens is above
            // the captured title and all other content inside the header.
            .zIndex(100f)
            .padding(start = 18.dp, end = 20.dp, top = top + 8.dp, bottom = 18.dp)
    ) {
        // 标题层 = 玻璃的取样源；按钮在它上面单独画。
        Row(
            Modifier.fillMaxWidth().layerBackdrop(titleBackdrop),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.size(44.dp))
            Box(Modifier.weight(1f)) {
                Text(
                    title,
                    Modifier
                        .fillMaxWidth()
                        .padding(start = if (centerTitle) 0.dp else 16.dp)
                        .graphicsLayer { alpha = titleAlpha.coerceIn(0f, 1f) },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // 居中标题要给右边留同样的 44dp 空档，中心点才落在屏幕正中（右侧胶囊是叠加层，不占位）。
            if (centerTitle) Spacer(Modifier.size(44.dp))
            val endWidth = if (onReset != null) 44.dp else trailingWidth
            if (endWidth > 0.dp) Spacer(Modifier.width(endWidth))
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                // 用户 2026-10-30：这枚键要压在页面所有文字之上（按住往右拖时能看到它在标题/正文上面）。
                .zIndex(200f)
                .size(44.dp)
                .semantics { contentDescription = backLabel }
                .then(
                    if (isGlass) {
                        // 照搬 Liquify 官方的 LiquidButton（catalog/ui/components/LiquidButton.kt）：
                        //   .liquify(shape, backdrop, tint, stretching, interaction).clickable(indication = null)
                        // —— 拖动/回弹全交给 InteractiveHighlight（tanh 限位的跟手位移 + spring 归位），
                        //    点击交给 clickable；按下泛白那层（interactiveHighlight / 白色 tint）按用户
                        //    要求彻底去掉，只留边缘高光。
                        Modifier
                            .liquify(
                                shape = CircleShape,
                                material = glassMaterial,
                                backdrop = buttonBackdrop,
                                highlight = Highlight.Default.copy(alpha = glassPresence),
                                shadow = Shadow(
                                    radius = 12.dp,
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, 4.dp),
                                    color = Color.Black.copy(alpha = (if (isDark) 0.20f else 0.08f) * glassPresence)
                                ),
                                interaction = interaction,
                                dragging = true,
                                stretching = false,
                                interactiveHighlight = false,
                                layerBlock = {
                                    // 按压放大：这层 graphicsLayer 包住整枚玻璃**连带里面的箭头**，
                                    // 所以玻璃和图标一起放大（0 → 1.12 倍，spring 由 interaction 带）。
                                    val pressScale = 1f + 0.12f * interaction.pressProgress
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                            )
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                onClick = onBack
                            )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(profileCardColor(colors))
                            .elasticPress(
                                enabled = true,
                                pullPastEdges = false,
                                maxGrowth = 14f,
                                maxPull = with(density) { 24.dp.toPx() },
                                onClick = onBack
                            )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // 用户 2026-10-30：箭头改成 Liquify 官方那枚 ChevronLeft —— 一个向左的 V，没有中间那一横
            // （Glyphs.kt:97-104 的路径，stroke 宽度 size * 0.085，圆头圆角）。
            Canvas(Modifier.size(22.dp)) {
                val side = size.minDimension
                val strokeWidth = side * 0.085f
                val path = Path().apply {
                    moveTo(side * 0.62f, side * 0.22f)
                    lineTo(side * 0.35f, side * 0.5f)
                    lineTo(side * 0.62f, side * 0.78f)
                }
                drawPath(
                    path = path,
                    color = if (isGlass) contentColor else colors.onSurface,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        if (trailing != null || onReset != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .zIndex(10f)
            ) {
                if (onReset != null) {
                    PageResetButton(onClick = onReset, backdrop = buttonBackdrop)
                } else {
                    trailing?.invoke()
                }
            }
        }
    }
}

/**
 * 我的页面入口卡：照主题页分节标题的样式 —— 无框图标在左上角，标题文字在右侧，
 * 最右是 ChevronRight。用户 2026-10-30：不要给图标加方框轮廓。
 */
@Composable
private fun HomeEntryCard(
    entry: ProfileEntry,
    onOpen: (ProfileEntry) -> Unit,
    onRowPositioned: (ProfileRoute, Rect) -> Unit
) {
    Column {
        SectionHeading(icon = entry.icon, title = null)
        Spacer(Modifier.height(10.dp))
        GroupCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .hideTransitionSource(entry.route)
                    .onGloballyPositioned {
                        val pos = it.positionInWindow()
                        onRowPositioned(entry.route, Rect(pos.x, pos.y, pos.x + it.size.width, pos.y + it.size.height))
                    }
                    .noRippleClickable { onOpen(entry) }
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(entry.title, Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun SettingRow(
    title: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    titleContent: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (titleContent != null) {
            Box(Modifier.weight(1f)) { titleContent() }
        } else {
            if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
            }
            // 用户 2026-10-29：设置页这几行（显示与语言 / 主题 / 关于）原来 Normal 太细，
            // 统一成首页「为你推荐 / 私人专属好歌」那种 SemiBold。
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

@Composable
internal fun SectionCaption(title: String, emphasize: Boolean = false, balancedSpacing: Boolean = false) {
    val bottomPadding = if (emphasize) 0.dp else 8.dp
    Text(
        title,
        Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                // 关于页的「项目」再下移 4dp，底部不留额外空白，只靠列表自身 14dp 间隙贴近卡片。
                top = if (balancedSpacing) bottomPadding else if (emphasize) 42.dp else 24.dp,
                bottom = bottomPadding
            ),
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = if (emphasize) 16.sp else 13.sp,
            lineHeight = if (emphasize) 22.sp else 18.sp,
            // 用户 2026-10-30：非强调分组小标题 400 → 550（强调档保持 SemiBold 不变）。
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight(550)
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun MorphSourceRow(route: ProfileRoute, modifier: Modifier = Modifier, fontFamilyMode: Int = 0) {
    val entry = when (route) {
        ProfileRoute.DISPLAY -> ProfileEntry(route, stringResource(R.string.profile_display), Icons.Default.Translate)
        ProfileRoute.THEME -> ProfileEntry(route, stringResource(R.string.profile_theme), Icons.Default.Palette)
        ProfileRoute.DISCLAIMER -> ProfileEntry(route, stringResource(R.string.profile_disclaimer), Icons.Default.Gavel)
        ProfileRoute.ABOUT -> ProfileEntry(route, stringResource(R.string.profile_about), Icons.Default.Info)
        ProfileRoute.FEEDBACK -> ProfileEntry(route, stringResource(R.string.profile_feedback), Icons.Default.Feedback)
        ProfileRoute.FONT -> ProfileEntry(route, stringResource(R.string.profile_font_family), Icons.Default.FontDownload)
        ProfileRoute.MATERIAL -> ProfileEntry(route, stringResource(R.string.profile_glass), Icons.Default.Layers)
        ProfileRoute.MATERIAL_TUNING -> ProfileEntry(route, "UI材质调节", Icons.Default.Tune)
        ProfileRoute.NAV_MATERIAL_TUNING -> ProfileEntry(route, stringResource(R.string.profile_navigation_ui_material_tuning), Icons.Default.Tune)
        ProfileRoute.FLOW -> ProfileEntry(route, stringResource(R.string.flow_title), Icons.Default.Wallpaper)
        ProfileRoute.ISLAND -> ProfileEntry(route, stringResource(R.string.music_island_title), musicIslandSettingsIcon)
        ProfileRoute.OPEN_SOURCE -> ProfileEntry(route, stringResource(R.string.profile_open_source), Icons.Default.Security)
        else -> ProfileEntry(ProfileRoute.THEME, stringResource(R.string.profile_theme), Icons.Default.Palette)
    }
    if (route == ProfileRoute.MATERIAL_TUNING) {
        MaterialTuningEntryRow(modifier)
    } else if (route == ProfileRoute.NAV_MATERIAL_TUNING) {
        NavMaterialTuningEntryRow(modifier)
    } else if (route == ProfileRoute.FONT) {
        Row(modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Aa", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold))
            Text(
                fontFamilyLabel(fontFamilyMode),
                Modifier.weight(1f).padding(start = 12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.End,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    } else if (route == ProfileRoute.OPEN_SOURCE) {
        ActionSetting(
            icon = Icons.Default.Security,
            title = stringResource(R.string.profile_open_source),
            summary = stringResource(R.string.profile_open_source_summary),
            onClick = {},
            modifier = modifier
        )
    } else if (route == ProfileRoute.DISCLAIMER) {
        // 用户 2026-10-30：转场源行必须与关于页真实行**逐像素一致**（细标题 +
        // 「技术学习与交流声明」摘要 + 图标）。旧版落到 SettingRow 兜底分支：
        // 只有加粗标题、没有摘要 —— 点开一瞬间摘要凭空消失、标题跳成粗体，
        // 缩回时同样瞬跳。现在首帧就是真实行的样子：摘要随转场整体淡出淡入
        // （不再凭空消失），细标题一路滑向左上角，与 PageHeader 的细标题交接，
        // 全程不出现白面板里那个粗标题的字形。
        ActionSetting(
            icon = Icons.Default.Gavel,
            title = stringResource(R.string.profile_disclaimer),
            summary = stringResource(R.string.profile_disclaimer_short),
            onClick = {},
            modifier = modifier
        )
    } else {
        SettingRow(
            title = entry.title,
            icon = entry.icon,
            modifier = modifier,
            trailing = {
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        )
    }
}

/**
 * 形变起始圆角 = **被点击那一行自身的圆角**（`GroupCard` 用的是 24.dp，见文件末尾）。
 */
private val SourceRowCornerRadius = 24.dp

/**
 * 照搬 `PocketTune_20261028_133739` 的 `sourceRowShape(route)`：
 * 列表里每一行在 `GroupCard`（24dp 圆角）中的位置不同，所以被点那一行的形状不同 ——
 * 第一行（DISPLAY）只有上两角（24dp），下两角直角（0dp）；
 * 中间行（THEME / MATERIAL）四角皆为直角（0dp）；
 * 最后一行（FLOW）只有下两角（24dp），上两角直角（0dp）；
 * 独立一整张卡的（ABOUT / MATERIAL_TUNING）四角皆为 24dp。
 * 展开中四角平滑涨到手机屏幕自己的 R 角；彻底展开收为 0。
 */
private fun sourceRowShape(route: ProfileRoute): RoundedCornerShape = when (route) {
    ProfileRoute.DISPLAY -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 0.dp, bottomStart = 0.dp)
    ProfileRoute.THEME, ProfileRoute.MATERIAL -> RoundedCornerShape(0.dp)
    ProfileRoute.FLOW -> RoundedCornerShape(0.dp)
    ProfileRoute.ISLAND -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 24.dp, bottomStart = 24.dp)
    ProfileRoute.DISCLAIMER, ProfileRoute.OPEN_SOURCE -> RoundedCornerShape(0.dp)
    else -> RoundedCornerShape(24.dp)
}

/**
 * 用户 2026-10-31（夜间）：起始圆角**统一 24dp**。
 * 原来按行在卡片里的位置分档：中排行（主题/UI材质）四角 0dp 直角起步、
 * 贴边行（显示与语言/播放背景）半 24 半 0 —— 用户点名"0 的全改成 24，原本 24 的别管"。
 * 关于页本来就是 24dp 四角起步，现在五个入口的起手观感与关于页一致。
 * 首帧不会跳变：容器圆角底下垫的是同一张白卡（白上无痕），圆角剪出的缺口露出的是同色白。
 */
private fun sourceRowCornerRadii(route: ProfileRoute): List<Dp> = when (route) {
    ProfileRoute.DISPLAY -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
    ProfileRoute.THEME, ProfileRoute.MATERIAL -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
    ProfileRoute.FLOW, ProfileRoute.ISLAND -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
    ProfileRoute.DISCLAIMER, ProfileRoute.OPEN_SOURCE -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
    else -> listOf(24.dp, 24.dp, 24.dp, 24.dp)
}

private val SourceRowRadiusFrames = listOf(
    0 to 35.dp,
    30 to 25.dp,
    60 to 25.dp,
    90 to 25.dp,
    120 to 20.dp,
    150 to 18.dp,
    180 to 18.dp,
    210 to 15.dp,
    240 to 10.dp,
    300 to 0.dp
)

/** 已停用：圆角改回 2026-10-28 原版的 `(1 - progress)` 收回方式（见转场 `drawWithContent`）。 */
@Suppress("unused")
private fun sourceRowRadiusAt(ms: Float): Dp {
    val t = ms.coerceIn(0f, PageTransitionMillis.toFloat())
    val frames = SourceRowRadiusFrames
    for (i in 0 until frames.size - 1) {
        val (t0, r0) = frames[i]
        val (t1, r1) = frames[i + 1]
        if (t <= t1) {
            val span = (t1 - t0).toFloat()
            val k = if (span <= 0f) 1f else ((t - t0) / span).coerceIn(0f, 1f)
            return (r0 + (r1 - r0) * k).coerceAtMost(SourceRowCornerRadius)
        }
    }
    return frames.last().second.coerceAtMost(SourceRowCornerRadius)
}

@Composable
internal fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    // 用户 2026-10-25：白卡片加上 FlClash 同款三层下坠阴影（DashboardShadows.e1 逐参数搬运，
    // 见 ui/components/FlClashShadow.kt）——设置页与其余 GroupCard 白卡统一生效。
    Surface(
        Modifier
            .fillMaxWidth()
            .flClashCardShadow(corner = 24.dp, dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f),
        shape = RoundedCornerShape(24.dp),
        color = profileCardColor(MaterialTheme.colorScheme),
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

// FlClash's SurfaceLevel.page/card (lib/ui/surface.dart). Its light page is
// surfaceContainer and its light cards are surfaceBright; using background and
// surface here made the same blue + atmosphere palette look almost all white.
fun profilePageColor(colors: ColorScheme): Color =
    if (colors.surface.luminance() < 0.5f) colors.surface else colors.surfaceContainer

internal fun profileCardColor(colors: ColorScheme): Color =
    if (colors.surface.luminance() < 0.5f) colors.surfaceContainer else colors.surfaceBright

@Composable
internal fun GroupDivider() {
    HorizontalDivider(Modifier.padding(start = 62.dp, end = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
}

@Composable
private fun ResetGlyphIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Canvas(modifier) {
        // Glyph.strokeWidth is 1.8 on the 24-unit grid (FlClash lib/ui/icons/glyph.dart:15),
        // with round caps and joins.
        val stroke = Stroke(
            width = size.minDimension * (1.8f / 24f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val scale = size.minDimension / 24f
        val cx = 12f * scale
        val cy = 13.77f * scale
        val r = 7.07f * scale
        drawArc(
            color = tint,
            startAngle = 1.15f * 180f,
            sweepAngle = -1.65f * 180f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = stroke
        )
        val path = Path().apply {
            moveTo(12f * scale, 6.7f * scale)
            lineTo(9.9f * scale, 6.7f * scale)
            moveTo(13.7f * scale, 10.5f * scale)
            lineTo(9.9f * scale, 6.7f * scale)
            lineTo(13.7f * scale, 2.9f * scale)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

private fun rubberBand(overshoot: Float, limit: Float): Float {
    if (limit <= 0f) return 0f
    val absVal = overshoot.absoluteValue
    val pull = 1f - 1f / (absVal * 0.55f / limit + 1f)
    return limit * pull * overshoot.sign
}

@Composable
private fun Modifier.elasticPress(
    enabled: Boolean = true,
    pullPastEdges: Boolean = false,
    maxGrowth: Float = 16f,
    maxPull: Float? = null,
    onClick: (() -> Unit)? = null
): Modifier {
    if (!enabled) return this

    val lift = remember { Animatable(0f) }
    val pullX = remember { Animatable(0f) }
    val pullY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val pressSpring = remember {
        spring<Float>(
            dampingRatio = 0.593f,
            stiffness = 311f
        )
    }
    val trackSpring = remember {
        spring<Float>(
            dampingRatio = 0.7f,
            stiffness = 800f
        )
    }

    return this
        .onSizeChanged { boxSize = it }
        .pointerInput(enabled, pullPastEdges, maxGrowth, maxPull, onClick) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val origin = down.position
                val pointerId = down.id

                val liftJob = coroutineScope.launch {
                    lift.animateTo(1f, pressSpring)
                }

                val width = boxSize.width.toFloat().coerceAtLeast(1f)
                val height = boxSize.height.toFloat().coerceAtLeast(1f)
                val shortestSide = minOf(width, height)
                val limit = maxPull ?: (shortestSide * (7f / 32f))

                var pointerUp = false

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId }
                    if (change == null) break

                    if (change.changedToUp()) {
                        pointerUp = true
                        break
                    }

                    val currentPos = change.position
                    val rawPullX = if (pullPastEdges) {
                        val clampedX = currentPos.x.coerceIn(0f, width)
                        currentPos.x - clampedX
                    } else {
                        currentPos.x - origin.x
                    }
                    val rawPullY = if (pullPastEdges) {
                        val clampedY = currentPos.y.coerceIn(0f, height)
                        currentPos.y - clampedY
                    } else {
                        currentPos.y - origin.y
                    }

                    val rubberX = rubberBand(rawPullX, limit)
                    val rubberY = rubberBand(rawPullY, limit)

                    coroutineScope.launch {
                        pullX.animateTo(rubberX, trackSpring)
                    }
                    coroutineScope.launch {
                        pullY.animateTo(rubberY, trackSpring)
                    }
                }

                coroutineScope.launch {
                    pullX.animateTo(0f, pressSpring)
                }
                coroutineScope.launch {
                    pullY.animateTo(0f, pressSpring)
                }
                // A tap lets go before the swell has risen; FlClash still takes the swell all the
                // way up first and only then settles, as UIKit lifts the tab bar's lens on a tap
                // (navigation_dock.dart:570-576, _liftSnap). Joining the rise reproduces that.
                coroutineScope.launch {
                    liftJob.join()
                    lift.animateTo(0f, pressSpring)
                }

                if (pointerUp && onClick != null) {
                    val distanceX = pullX.value.absoluteValue
                    val distanceY = pullY.value.absoluteValue
                    if (distanceX < limit * 0.95f && distanceY < limit * 0.95f) {
                        onClick()
                    }
                }
            }
        }
        .graphicsLayer {
            val width = boxSize.width.toFloat().coerceAtLeast(1f)
            val height = boxSize.height.toFloat().coerceAtLeast(1f)
            val longestSide = maxOf(width, height)

            val maxGrowFactor = minOf(0.25f, maxGrowth / longestSide)
            val swell = 1f + lift.value * maxGrowFactor

            val scaleXVal = swell * (1f + pullX.value.absoluteValue / width * 0.5f)
            val scaleYVal = swell * (1f + pullY.value.absoluteValue / height * 0.5f)

            scaleX = scaleXVal
            scaleY = scaleYVal
            translationX = pullX.value
            translationY = pullY.value
        }
}

@Composable
private fun PageResetButton(onClick: () -> Unit, backdrop: Backdrop) {
    val glassMaterial = LocalGlassMaterial.current
    val glassPresence = LocalUIGlassPresence.current.coerceIn(0f, 1f)
    val interaction = rememberInteractiveHighlight()
    val resetLabel = stringResource(R.string.action_reset)
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = resetLabel }
            .liquify(
                shape = CircleShape,
                material = glassMaterial,
                backdrop = backdrop,
                highlight = Highlight.Default.copy(alpha = glassPresence),
                interaction = interaction,
                dragging = true,
                stretching = false,
                interactiveHighlight = false,
                shadow = null,
                layerBlock = {
                    val pressScale = 1f + 0.15f * interaction.pressProgress
                    scaleX = pressScale
                    scaleY = pressScale
                }
            )
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        ResetGlyphIcon(
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FlClashAlertActionButton(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    textStyle: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The action is only a tap target now: the pane itself is the one liquid surface that leans
    // towards the finger, so a press that starts on a button drags the whole alert instead of
    // sliding that button out of the card on its own.
    Box(
        modifier = modifier
            .height(48.dp)
            .noRippleClickable(onClick)
            // AppShape.full is a RoundedSuperellipseBorder at radius 1000, which clamps to half
            // the shortest side — a capsule, never a circle (:89-91, :51-53).
            .clip(AlertActionShape)
            .background(backgroundColor)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = textStyle,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * FlClash's `_AlertActions` (lib/ui/dialog.dart:668-812): the two actions share the row only while
 * both labels fit in `(width - 8) / 2` at their max intrinsic width; otherwise they stack full
 * width, with the second action (the destructive one) on top.
 *
 * FlClash asks each button for `getMaxIntrinsicWidth(double.infinity)`, which includes the button's
 * own horizontal padding. Compose has no intrinsic query outside a layout pass, so the labels are
 * measured through subcomposition and the 16dp padding on each side is added back by hand.
 */
@Composable
private fun FlClashAlertActions(
    cancelText: String,
    confirmText: String,
    cancelTextColor: Color,
    confirmTextColor: Color,
    // 用户 2026-11-03：两个按钮底色拆开（原来共用一个 fill 实色）—— 取消=半透明浅灰、
    // 重置=半透明浅红，见调用处 cancelFill/confirmFill 一带的注释。
    cancelFill: Color,
    confirmFill: Color,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val gap = 8.dp
    // AppTextStyle.body at weight 500 (lib/ui/dialog.dart:636-640): 17 / 22. Neither action is the
    // default one here — the confirm button is the destructive one, and destructive wins over
    // "last action is the default".
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium
    )

    SubcomposeLayout(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) { constraints ->
        val paneWidth = constraints.maxWidth
        val gapPx = gap.roundToPx()
        // 16dp of padding on either side of the label, as in the AlertDialog's own style above.
        val labelInsetPx = 32.dp.roundToPx()
        val halfShare = (paneWidth - gapPx) / 2

        fun intrinsicWidthOf(id: String, label: String): Int {
            val measurable = subcompose("intrinsic-$id") {
                Text(
                    text = label,
                    style = textStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }.first()
            return measurable.maxIntrinsicWidth(constraints.maxHeight) + labelInsetPx
        }

        val sideBySide = intrinsicWidthOf("cancel", cancelText) <= halfShare &&
            intrinsicWidthOf("confirm", confirmText) <= halfShare

        val body = subcompose("body") {
            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlClashAlertActionButton(
                        text = cancelText,
                        textColor = cancelTextColor,
                        backgroundColor = cancelFill,
                        textStyle = textStyle,
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    )
                    FlClashAlertActionButton(
                        text = confirmText,
                        textColor = confirmTextColor,
                        backgroundColor = confirmFill,
                        textStyle = textStyle,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    FlClashAlertActionButton(
                        text = confirmText,
                        textColor = confirmTextColor,
                        backgroundColor = confirmFill,
                        textStyle = textStyle,
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlClashAlertActionButton(
                        text = cancelText,
                        textColor = cancelTextColor,
                        backgroundColor = cancelFill,
                        textStyle = textStyle,
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        val placeable = body.first().measure(
            Constraints(
                minWidth = paneWidth,
                maxWidth = paneWidth,
                minHeight = 0,
                maxHeight = Constraints.Infinity
            )
        )
        layout(paneWidth, placeable.height) {
            placeable.place(0, 0)
        }
    }
}

@Composable
internal fun FlClashCommonDialogOverlay(
    title: String,
    content: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    uiMaterialMode: Int,
    backdrop: Backdrop? = null
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val scope = rememberCoroutineScope()

    // UIKit's alert: one critically damped spring driving both the 1.2 -> 1.0 scale and the
    // fade, over 404 ms (lib/ui/dialog.dart:31-38). Flutter's
    // SpringDescription.withDurationAndBounce(duration: 275ms, bounce: 0) is a mass-1 spring with
    // dampingRatio 1 and stiffness (2*pi / 0.275s)^2 ~= 522, and the 404 ms route window lets it
    // settle. Closing only fades: the scale is held at whatever it reached
    // (_AlertTransition._handleStatus, lib/ui/dialog.dart:191).
    val alertProgress = remember { Animatable(0f) }
    var heldScale by remember { mutableStateOf<Float?>(null) }
    var isClosing by remember { mutableStateOf(false) }

    val alertSpec = spring<Float>(dampingRatio = 1f, stiffness = 522f)

    fun currentScale(): Float = 1.2f + (1f - 1.2f) * alertProgress.value

    fun dismissSmoothly() {
        if (isClosing) return
        isClosing = true
        heldScale = currentScale()
        scope.launch {
            alertProgress.animateTo(0f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        alertProgress.animateTo(1f, alertSpec)
    }

    BackHandler {
        dismissSmoothly()
    }

    // AppCorner.alert = 34 and AppShape.all() is a RoundedSuperellipseBorder, i.e. FlClash draws
    // every alert corner with continuous curvature rather than a circular arc
    // (lib/ui/shape.dart:16, :95-96, and the dialogTheme in :256). kyant-shapes' RoundedRectangle
    // with RoundedCornerStyle.Continuous is the same squircle the glass pane is drawn with.
    val shape: Shape = RoundedRectangle(34.dp, RoundedCornerStyle.Continuous)

    // 全应用弹窗统一固定为「模糊玻璃」（GlassMaterial.Regular），不随全局 UI 材质切换而改变。
    val useGlass = backdrop != null
    val glassMaterial = GlassMaterial.Regular
    val glassTint = if (isDark) Color.White.copy(alpha = 0.12f)
        else Color.White.copy(alpha = 0.45f)

    // 用户 2026-11-03：拖动恢复。2026-10-25 移除跟手的两个理由都不再成立 —— FlClash
    // 原版有没有拖动用户已明确不在乎；「离屏层矩形切边」的根因是当年拖动位移发生在
    // 缩放/淡入那层离屏缓冲的**内侧**，面板探出层界被裁成直线。现在缩放/淡入/离屏
    // 全部挪进 liquify 的 layerBlock，与拖动位移同层（见下方 pane 修饰符链注释）。
    // 面板材质与内容仍同层绘制。

    // SurfaceLevel.floatingOf(colorScheme) is the alert's own level (lib/ui/surface.dart:12) and
    // the action buttons sit on its raise (:15-29). Dark: floating = block -> inset; light:
    // floating = card -> block.
    val solidBg = if (isDark) colors.surfaceContainerHigh else colors.surfaceBright
    // 用户 2026-11-03：取消/重置底色拆开并改半透明 —— 取消 = 有点透明的浅灰但不要太浅
    // （iOS 中性灰 767680，浅色 28% / 深色 32%），重置 = 类似透明度的浅红也不要太浅
    // （destructive 红，浅色 24% / 深色 30%）。2026-10-25 的旧口径（FlClash 同款实色胶囊）
    // 由本次要求取代。沿用 2026-10-23 的教训：半透明色直接整块铺底、不另加描边，
    // 避免alpha 叠出边缘灰线。
    val cancelFill = Color(0xFF767680).copy(alpha = if (isDark) 0.32f else 0.28f)
    val confirmFill = (if (isDark) Color(0xFFFF4245) else Color(0xFFFF383C))
        .copy(alpha = if (isDark) 0.30f else 0.24f)
    // colorScheme.destructive (lib/ui/color.dart).
    val destructiveColor = if (isDark) Color(0xFFFF4245) else Color(0xFFFF383C)

    val scrimAlpha = if (isDark) 0.48f else 0.2f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha * alertProgress.value))
            .noRippleClickable { dismissSmoothly() },
        contentAlignment = Alignment.Center
    ) {
        // 用户 2026-11-03：两种材质档共取一枚 interaction —— 玻璃档交给 liquify 的
        // dragging 引擎，标准卡片档手动套 applyDragTransform + gestureModifier。
        // 跟手位移由 InteractiveHighlight 提供：tanh 限位（面板最多倾向自身短边的
        // 距离，永远拖不飞）+ spring 回弹，与主题左上角返回键同一套引擎、同一手感。
        val dialogDrag = rememberInteractiveHighlight()
        Box(
            modifier = Modifier
                // AlertDialog's own insetPadding — EdgeInsets.symmetric(horizontal: 40,
                // vertical: 24) — still applies around FlClash's 348-wide pane
                // (lib/ui/dialog.dart:20, _alertWidth). Keeping the same 40dp inset means a phone
                // narrower than 428dp clamps the pane exactly where FlClash clamps it. The padding
                // sits outside widthIn so the pane itself can still reach 348, and the scale is
                // applied inside it so the spring grows from the pane's own centre.
                .padding(horizontal = 40.dp)
                .widthIn(max = 348.dp)
                .fillMaxWidth()
                .noRippleClickable { /* consume clicks */ }
                .then(
                    if (useGlass) {
                        Modifier
                            .liquify(
                                shape = shape,
                                material = glassMaterial,
                                backdrop = backdrop,
                                tint = glassTint,
                                // 用户 2026-10-25：恢复沿边高光（Highlight.Default，材质自带
                                // 的高光边）——此前被显式置 null，弹窗边缘的光边消失了。
                                // 禁的从来是裁切硬边/隐形分割线，不是这种高光 rim。
                                highlight = Highlight.Default,
                                shadow = null,
                                // 用户 2026-11-03：跟手拖动恢复（用户要求：带阻尼、不能无限拖）。
                                // 2026-10-25 移除时撞的「外层离屏合成层矩形边界」不再存在：
                                // 当年缩放/淡入的离屏 graphicsLayer 套在 liquify 外面，拖动
                                // 位移发生在离屏缓冲内侧，面板探出层界即被裁成直线。现在
                                // 缩放/淡入/离屏全部挪进下面的 layerBlock，与拖动位移同层
                                // ——位移成了对整块离屏缓冲的层变换，切边源头消失。
                                // InteractiveHighlight.applyDragTransform 的 KDoc 也要求
                                // 拖动变换必须写在 layerBlock 里（折射保持屏幕锚定）。
                                dragging = true,
                                stretching = false,
                                interactiveHighlight = false,
                                scaleOnPress = false,
                                interaction = dialogDrag,
                                layerBlock = {
                                    // 开场弹簧（1.2 -> 1.0）与淡入仍在层块里读值 = 只驱动
                                    // 绘制相位；关场时定格在当前 scale（heldScale）。
                                    val scale = heldScale ?: currentScale()
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = alertProgress.value
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                            )
                    } else {
                        Modifier
                            .graphicsLayer {
                                // 标准卡片档没有 liquify 引擎，拖动/缩放/淡入/离屏手动合到
                                // 同一层 —— 与玻璃档同构，位移同样不穿离屏缓冲。
                                with(dialogDrag) { applyDragTransform() }
                                val scale = heldScale ?: currentScale()
                                scaleX = scale
                                scaleY = scale
                                alpha = alertProgress.value
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .then(dialogDrag.gestureModifier)
                            .clip(shape)
                            .background(solidBg)
                            // 用户 2026-10-25：标准卡片档加浅灰色细描边（用户点名要求）。
                            // 跟主题走的浅灰（深色主题下是微亮线），1dp hairline。
                            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape)
                    }
                )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    // CommonDialog passes AppTextStyle.headline (lib/ui/dialog.dart:359) for a
                    // field-less alert, i.e. 17 / 22 at weight 600 (lib/ui/typography.dart:19).
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.onSurface,
                    modifier = Modifier.padding(start = 30.dp, top = 21.dp, end = 30.dp, bottom = 0.dp)
                )

                Text(
                    text = content,
                    // AppTextStyle.subheadline: 15 / 20 at weight 400 (lib/ui/typography.dart:23).
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = colors.onSurfaceVariant.copy(alpha = if (isDark) 1f else 0.85f),
                    modifier = Modifier.padding(start = 30.dp, top = 6.dp, end = 30.dp, bottom = 20.dp)
                )

                // FlClash's _AlertActions (lib/ui/dialog.dart:668-812): the two actions sit side by
                // side only while both labels fit inside (width - gap) / 2; otherwise they stack,
                // and the *last* action (the destructive one) goes on top.
                FlClashAlertActions(
                    cancelText = cancelText,
                    confirmText = confirmText,
                    cancelTextColor = colors.onSurface,
                    confirmTextColor = destructiveColor,
                    cancelFill = cancelFill,
                    confirmFill = confirmFill,
                    onCancel = { dismissSmoothly() },
                    onConfirm = {
                        if (!isClosing) {
                            onConfirm()
                            dismissSmoothly()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(icon: ImageVector?, title: String?) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        } else {
            // 没有图标时留出同样的 24dp 空档，标题文字与其它分组标题保持同一 x。
            Spacer(Modifier.width(24.dp))
        }
        if (!title.isNullOrBlank()) {
            Text(title, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Three overlapping soft panels replace the old droplet in the UI material section. */
@Composable
private fun MaterialSurfaceIcon(modifier: Modifier = Modifier.size(24.dp)) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val highlight = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    Canvas(modifier) {
        val unit = size.minDimension
        val corner = CornerRadius(unit * 0.13f)
        drawRoundRect(
            color = color.copy(alpha = 0.32f),
            topLeft = Offset(unit * 0.27f, unit * 0.06f),
            size = Size(unit * 0.61f, unit * 0.60f),
            cornerRadius = corner
        )
        drawRoundRect(
            color = color.copy(alpha = 0.56f),
            topLeft = Offset(unit * 0.09f, unit * 0.21f),
            size = Size(unit * 0.61f, unit * 0.60f),
            cornerRadius = corner
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(unit * 0.25f, unit * 0.35f),
            size = Size(unit * 0.61f, unit * 0.60f),
            cornerRadius = corner
        )
        drawRoundRect(
            color = highlight,
            topLeft = Offset(unit * 0.36f, unit * 0.46f),
            size = Size(unit * 0.32f, unit * 0.07f),
            cornerRadius = CornerRadius(unit * 0.035f)
        )
    }
}

@Composable
private fun MaterialSectionHeading(title: String?) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        MaterialSurfaceIcon()
        if (!title.isNullOrBlank()) {
            Text(
                title,
                Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MaterialEntryRow(modifier: Modifier = Modifier) {
    // 2026-10-22 用户要求：去掉行首那枚"叠放卡片"图标，标题左沿与页面里其它行（16dp）对齐，
    // 垂直方向仍然由 Row 的 CenterVertically 居中。假行和真行调用的是同一个 composable，
    // 所以收起落位时两边的文字位置依然逐像素重合。
    Row(modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.profile_glass),
            Modifier.weight(1f),
            // 用户 2026-10-30：与「纯黑模式」等行标题统一成 SemiBold（思源黑体下粗细差最明显）。
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun MaterialTuningEntryRow(modifier: Modifier = Modifier) {
    // No leading glyph: the tinted `Icons.Default.Tune` that used to sit here made the row the
    // only one in the material page with a coloured icon, and pushed the label 40dp to the right
    // of every other row's. The 16dp inset is what SourceOptionsRow's titles use, so the label now
    // lines up with the rows above and below it.
    Row(modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "UI材质调节",
            Modifier.weight(1f),
            // 用户 2026-10-30：与上方「UI材质」行标题统一成 SemiBold。
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun NavMaterialTuningEntryRow(modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.profile_navigation_ui_material_tuning),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/**
 * FlClash's `SegmentedControl<bool>` (lib/ui/segmented_control.dart): the pill
 * that marks the selection is one AnimatedAlign-ed slab that slides on
 * [easeOutCubicMillis] while the labels re-colour over [labelMillis].
 */
@Composable
private fun TextScaleModeChoice(custom: Boolean, onSelect: (Boolean) -> Unit) {
    SettingsSegmentedControl(
        labels = listOf(R.string.text_scale_follow_system, R.string.text_scale_custom),
        selectedIndex = if (custom) 1 else 0,
        onSelect = { onSelect(it == 1) }
    )
}

@Composable
internal fun SettingsSegmentedControl(
    labels: List<Int>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    val slide = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(SegmentedSlideMillis, easing = SegmentedEasing),
        label = "segment-slide"
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
            .background(containerColor).padding(4.dp)
    ) {
        val slabWidth = maxWidth / labels.size
        Box(
            Modifier.offset { IntOffset((slabWidth.toPx() * slide.value).roundToInt(), 0) }
                .width(slabWidth).fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Row(Modifier.fillMaxSize().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                val active = index == selectedIndex
                val color by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(SegmentLabelMillis),
                    label = "segment-label"
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { if (!active) onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(label),
                        color = color,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private const val SegmentedSlideMillis = 250
private const val SegmentLabelMillis = 200
private val SegmentedEasing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)

/**
 * The font-size card of the display page, split out from its list item on purpose.
 *
 * The draft value lives here rather than in the item's scope, so dragging the slider re-reads only
 * this card. When the same `draftScale` sat in the item lambda, every pointer move recomposed the
 * whole item — section heading, segmented control and the settings GroupCard — even though none of
 * them changed. That shows up as the slider stuttering while the rest of the page is idle.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun TextScaleCard(value: AppAppearanceSettings, onChange: (AppAppearanceSettings) -> Unit) {
    val systemScale = LocalConfiguration.current.fontScale.coerceIn(0.8f, 1.3f)
    val displayedScale = if (value.customTextScaleEnabled) value.textScale else systemScale
    var draftScale by remember { mutableStateOf<Float?>(null) }
    val shownScale = draftScale ?: displayedScale
    GroupCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Aa", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold))
                    Text(stringResource(R.string.profile_text_scale_summary), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(550)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${(shownScale * 100).toInt()}%",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // 用户 2026-10-30：400 → 550，字号保持 bodyLarge 不变。
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(550)),
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("A", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(550)))
                SettingsLiquidSlider(
                    value = shownScale, range = 0.8f..1.3f, enabled = value.customTextScaleEnabled,
                    updateWhileDragging = false,
                    onValueChange = { next -> draftScale = null; onChange(value.copy(textScale = next)) },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text("A", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Each lens samples a separate plain surface layer, never the control itself. */
@Composable
internal fun SettingsLiquidSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    updateWhileDragging: Boolean = true,
    compactThumb: Boolean = false,
    trackBrush: Brush? = null,
    surfaceColor: Color = profileCardColor(MaterialTheme.colorScheme)
) {
    val backdrop = rememberLayerBackdrop()
    Box(
        modifier.height(if (compactThumb) 36.dp else 42.dp).graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(surfaceColor))
        LiquidSlider(
            value = { value }, onValueChange = onValueChange, valueRange = range,
            thumbWidth = if (compactThumb) 18.dp else 31.dp,
            thumbHeight = if (compactThumb) 14.dp else 19.dp,
            pressedScale = if (compactThumb) 1.15f else 1.5f,
            visibilityThreshold = if (compactThumb) .001f else .01f,
            backdrop = backdrop, enabled = enabled, updateWhileDragging = updateWhileDragging,
            trackBrush = trackBrush, modifier = Modifier.fillMaxWidth().height(36.dp)
        )
    }
}

@Composable
internal fun SettingsLiquidToggle(
    checked: Boolean,
    enabled: Boolean = true,
    onDisabledClick: (() -> Unit)? = null,
    onChange: (Boolean) -> Unit
) {
    val backdrop = rememberLayerBackdrop()
    val cardColor = profileCardColor(MaterialTheme.colorScheme)
    Box(
        Modifier
            .size(width = 72.dp, height = 40.dp)
            .then(if (!enabled && onDisabledClick != null) Modifier.noRippleClickable(onDisabledClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(cardColor))
        LiquidToggle(selected = { checked }, onSelect = onChange, backdrop = backdrop, enabled = enabled)
    }
}

@Composable
internal fun Modifier.noRippleClickable(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

@Composable
private fun ChoiceCardRow(title: String, selected: Boolean, summary: String? = null, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().noRippleClickable(onClick).padding(horizontal = 18.dp, vertical = if (summary == null) 12.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { leading(); Spacer(Modifier.width(18.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun ToggleCardRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun ActionSetting(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .noRippleClickable(onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 用户 2026-10-29：图标位置保持不动（24dp，居中于「标题 + 摘要」两行整体）。
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(start = 18.dp)
                // 用户 2026-10-29 改回：不再把整块文字下移 7dp 去对「标题行」，
                // 而是让「标题 + 摘要」两行作为一整块与左侧 24dp 图标上下居中 ——
                // 两行之间的那条缝正好落在图标中心线上，和 Halcyon 的 BasicComponent 一致。
        ) {
            // 用户 2026-10-30：标题/摘要 400 → 550（关于页项目仓库等行，深度扫描统一）。
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(550)), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun colorStyleLabel(style: Int): String = stringResource(when (style) {
    1 -> R.string.color_style_atmosphere
    2 -> R.string.color_style_soft
    3 -> R.string.color_style_monochrome
    else -> R.string.color_style_vivid
})

@Composable
private fun fontFamilyLabel(font: Int): String = stringResource(when (font) {
    1 -> R.string.font_geource
    2 -> R.string.font_misans
    else -> R.string.font_source_han
})

private fun languageLabel(tag: String?): String = when (tag) {
    null -> "跟随系统"
    "zh-CN" -> "中文简体"
    "en" -> "English"
    "es" -> "Español"
    "fr" -> "Français"
    "ja" -> "日本語"
    "ko" -> "한국어"
    "ru" -> "Русский"
    else -> tag
}

private fun cacheDirSize(context: Context): Long = runCatching {
    context.cacheDir.walkTopDown().filter(File::isFile).sumOf { it.length() }
}.getOrDefault(0L)

private fun clearCache(context: Context) { runCatching { context.cacheDir.deleteRecursively(); context.cacheDir.mkdirs() } }

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024 -> String.format("%.1f KB", bytes / 1024f)
    else -> bytes.toString() + " B"
}

private fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

// ── SharedXPageTransition 曲线（lib/ui/page_transition.dart，2026-10-24 移植）──
// 原计划放 FlClashMotion.kt，但该文件正被并行动画重构占用，为避免互相覆盖，
// 与页面转场强相关的这两条曲线就近定义在本文件。
/** Flutter `Curves.easeInOutCubicEmphasized` —— 页面滑动曲线（`_slideCurve`）。 */
private val FlClashSharedXSlide = CubicBezierEasing(0.6f, 0.0f, 0.0f, 1.0f)

/** Flutter `Curves.easeOutCubic` —— 淡入区间（`_fadeInCurve`）的内层曲线。 */
private val FlClashSharedXFadeInCubic = CubicBezierEasing(0.33f, 1.0f, 0.68f, 1.0f)

/** `Interval(0.15, 0.55, Curves.easeOutCubic)`：进场内容淡入 / 揭开下页淡入（`_fadeIn`）。 */
private fun flClashSharedxFadeIn(t: Float): Float =
    FlClashSharedXFadeInCubic.transform(((t - 0.15f) / 0.4f).coerceIn(0f, 1f))

