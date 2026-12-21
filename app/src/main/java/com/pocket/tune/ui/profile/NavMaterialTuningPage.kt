package com.pocket.tune.ui.profile

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCanvasBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.material
import com.hakim.liquify.shadow.Shadow
import com.pocket.tune.R
import com.pocket.tune.player.CoverRotationState
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.decodeCoverBitmap
import com.pocket.tune.ui.home.LocalProfileBackdropCoordinator
import com.pocket.tune.ui.home.RegisterProfileBackdropAnimation
import com.pocket.tune.ui.navigation.FloatingDockAndMusicCapsule
import com.pocket.tune.ui.navigation.rememberFloatingDockScrollMotion
import com.pocket.tune.ui.navigation.suppressDockScrollCollapse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val NAV_PREFS_NAME = "pocket_tune_playground"
private const val KEY_NAV_BG_MODE = "nav_bg_mode"
private const val KEY_NAV_BG_URI = "nav_bg_uri"
private const val KEY_NAV_BG_SCALE = "nav_bg_scale"
private const val KEY_NAV_BG_OFFSET_X = "nav_bg_offset_x_frac"
private const val KEY_NAV_BG_OFFSET_Y = "nav_bg_offset_y_frac"
private const val KEY_NAV_DEF_BG_SCALE = "nav_def_bg_scale"
private const val KEY_NAV_DEF_BG_OFFSET_X = "nav_def_bg_offset_x_frac"
private const val KEY_NAV_DEF_BG_OFFSET_Y = "nav_def_bg_offset_y_frac"

/**
 * 导航栏 UI 材质调节实验室：
 * - 自动同步当前「导航栏UI材质」5 档设置，按材质类型动态切换专属预览与参数面板；
 * - 顶部固定紧凑预览卡（204dp），默认壁纸与相册自选壁纸均支持在预览区直接拖移与双指缩放，且实时采样底部壁纸亮度驱动自适应图标灰度；
 * - 预览主体为悬浮导航栏（可真实长按放大、左右拖动与收起态四向拖动）+ 定位圆钮 + 真音乐胶囊（真实暂停与切歌）。
 */
@Composable
fun NavMaterialTuningPage(
    top: Dp,
    bottom: Dp,
    currentDockMaterialMode: Int = 1,
    onSelectDockMaterialMode: (Int) -> Unit = {},
    playerState: PlayerUiState,
    defaultCoverVariant: Int,
    coverRotation: CoverRotationState?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(NAV_PREFS_NAME, Context.MODE_PRIVATE) }

    var bgMode by remember { mutableStateOf(prefs.getString(KEY_NAV_BG_MODE, "default") ?: "default") }
    var bgUriString by remember { mutableStateOf(prefs.getString(KEY_NAV_BG_URI, null)) }
    var bgScale by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_BG_SCALE, 1f).coerceIn(1f, 5f)) }
    var bgOffsetXFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_BG_OFFSET_X, 0f)) }
    var bgOffsetYFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_BG_OFFSET_Y, 0f)) }
    var defBgScale by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_DEF_BG_SCALE, 1f).coerceIn(1f, 5f)) }
    var defBgOffsetXFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_DEF_BG_OFFSET_X, 0f)) }
    var defBgOffsetYFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_NAV_DEF_BG_OFFSET_Y, 0f)) }
    var customBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var defaultBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(Unit) {
        defaultBitmap = withContext(Dispatchers.IO) {
            PlaygroundDefaultBitmapCache.getOrLoad(context)
        }
        Unit
    }

    LaunchedEffect(bgUriString) {
        val uriStr = bgUriString
        if (!uriStr.isNullOrBlank()) {
            val cached = CoverBitmapCache.get(uriStr)
            if (cached != null) {
                customBitmap = cached
            } else {
                val loaded = withContext(Dispatchers.IO) {
                    decodeCoverBitmap(context, uriStr)
                }
                if (loaded != null) {
                    CoverBitmapCache.put(uriStr, loaded)
                    customBitmap = loaded
                }
            }
        } else {
            customBitmap = null
        }
        Unit
    }

    val usingCustomBg = bgMode == "custom" && customBitmap != null
    val activeBgBitmap = if (usingCustomBg) customBitmap else defaultBitmap
    val activeBgScale = if (usingCustomBg) bgScale else defBgScale
    val activeBgOffsetX = if (usingCustomBg) bgOffsetXFrac else defBgOffsetXFrac
    val activeBgOffsetY = if (usingCustomBg) bgOffsetYFrac else defBgOffsetYFrac

    fun persistActiveBgTransform() {
        if (usingCustomBg) {
            prefs.edit()
                .putFloat(KEY_NAV_BG_SCALE, bgScale.coerceIn(1f, 5f))
                .putFloat(KEY_NAV_BG_OFFSET_X, bgOffsetXFrac)
                .putFloat(KEY_NAV_BG_OFFSET_Y, bgOffsetYFrac)
                .apply()
        } else {
            prefs.edit()
                .putFloat(KEY_NAV_DEF_BG_SCALE, defBgScale.coerceIn(1f, 5f))
                .putFloat(KEY_NAV_DEF_BG_OFFSET_X, defBgOffsetXFrac)
                .putFloat(KEY_NAV_DEF_BG_OFFSET_Y, defBgOffsetYFrac)
                .apply()
        }
    }

    fun updateActiveBgTransform(scale: Float, ox: Float, oy: Float) {
        if (usingCustomBg) {
            bgScale = scale
            bgOffsetXFrac = ox
            bgOffsetYFrac = oy
        } else {
            defBgScale = scale
            defBgOffsetXFrac = ox
            defBgOffsetYFrac = oy
        }
    }

    fun saveBgMode(
        mode: String,
        uri: String?,
        scale: Float = bgScale,
        offsetX: Float = bgOffsetXFrac,
        offsetY: Float = bgOffsetYFrac
    ) {
        bgMode = mode
        bgUriString = uri
        bgScale = scale.coerceIn(1f, 5f)
        bgOffsetXFrac = offsetX
        bgOffsetYFrac = offsetY
        prefs.edit()
            .putString(KEY_NAV_BG_MODE, mode)
            .putString(KEY_NAV_BG_URI, uri)
            .putFloat(KEY_NAV_BG_SCALE, bgScale)
            .putFloat(KEY_NAV_BG_OFFSET_X, bgOffsetXFrac)
            .putFloat(KEY_NAV_BG_OFFSET_Y, bgOffsetYFrac)
            .apply()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            scope.launch {
                val loaded = CoverBitmapCache.get(uriStr) ?: withContext(Dispatchers.IO) {
                    decodeCoverBitmap(context, uriStr)?.also { CoverBitmapCache.put(uriStr, it) }
                }
                if (loaded != null) {
                    customBitmap = loaded
                    saveBgMode("custom", uriStr, scale = 1f, offsetX = 0f, offsetY = 0f)
                }
                Unit
            }
        }
    }

    val requestedMode = GlassMaterialMode.fromValue(currentDockMaterialMode)
    val transition = remember { TuningTransition(requestedMode) }
    val activeMode = transition.mode
    val isSystemBlur = activeMode == GlassMaterialMode.SYSTEM
    val isSolidCard = activeMode == GlassMaterialMode.FLCLASH_CARD
    val isOpticalGlass = !isSystemBlur && !isSolidCard
    val catalogColors = LocalCatalogColors.current

    // 参数微调状态（自动与当前「导航栏UI材质」档位同步初始化与切换）
    var blurRadius by remember { mutableFloatStateOf(activeMode.material.blurRadius.value) }
    var refractionHeight by remember { mutableFloatStateOf(activeMode.material.refractionHeight.value) }
    var refractionAmount by remember { mutableFloatStateOf(activeMode.material.refractionAmount.value) }
    var saturation by remember { mutableFloatStateOf(activeMode.material.saturation) }
    var colorOpacity by remember { mutableFloatStateOf(activeMode.material.opacity) }
    var cornerRadius by remember { mutableFloatStateOf(30f) }
    var tintAlpha by remember { mutableFloatStateOf(0f) }
    var frostMistAlpha by remember { mutableFloatStateOf(0.18f) }
    var cardElevation by remember { mutableFloatStateOf(if (catalogColors.isLight) 8f else 12f) }

    // 视觉开关状态
    var gradientBlur by remember { mutableStateOf(activeMode.material.gradientBlur) }
    var depthEffect by remember { mutableStateOf(activeMode.material.depthEffect) }
    var chromaticAberration by remember { mutableStateOf(activeMode.material.chromaticAberration) }
    var ambientHighlight by remember { mutableStateOf(!isSolidCard) }
    var stretching by remember { mutableStateOf(false) }

    fun resetToDefault(mode: GlassMaterialMode = activeMode) {
        val m = mode.material
        blurRadius = m.blurRadius.value
        refractionHeight = m.refractionHeight.value
        refractionAmount = m.refractionAmount.value
        saturation = m.saturation
        colorOpacity = m.opacity
        cornerRadius = 30f
        tintAlpha = 0f
        frostMistAlpha = if (mode == GlassMaterialMode.SYSTEM) 0.18f else 0f
        cardElevation = if (catalogColors.isLight) 8f else 12f
        gradientBlur = m.gradientBlur
        depthEffect = m.depthEffect
        chromaticAberration = m.chromaticAberration
        ambientHighlight = mode != GlassMaterialMode.FLCLASH_CARD
        stretching = false
    }

    LaunchedEffect(requestedMode) {
        transition.changeTo(requestedMode, listState) { resetToDefault(it) }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val liveMaterial = remember(
        activeMode, isSystemBlur, blurRadius, refractionHeight, refractionAmount, saturation,
        colorOpacity, tintAlpha, frostMistAlpha, primaryColor, depthEffect, chromaticAberration, gradientBlur
    ) {
        if (isSystemBlur) {
            GlassMaterial(
                blurRadius = blurRadius.dp,
                refractionHeight = 0.dp,
                refractionAmount = 0.dp,
                saturation = saturation,
                tint = if (frostMistAlpha > 0.001f) Color.White.copy(alpha = frostMistAlpha) else Color.Unspecified,
                opacity = colorOpacity,
                depthEffect = false,
                chromaticAberration = false,
                gradientBlur = false
            )
        } else {
            val resolvedTint = when {
                tintAlpha > 0.001f -> primaryColor.copy(alpha = tintAlpha)
                activeMode == GlassMaterialMode.THICK -> Color.White.copy(alpha = 0.01f)
                else -> Color.Unspecified
            }
            GlassMaterial(
                blurRadius = blurRadius.dp,
                refractionHeight = refractionHeight.dp,
                refractionAmount = refractionAmount.dp,
                saturation = saturation,
                tint = resolvedTint,
                opacity = colorOpacity,
                depthEffect = depthEffect,
                chromaticAberration = chromaticAberration,
                gradientBlur = gradientBlur
            )
        }
    }

    // 预览内独立导航栏页签与收展控制器（不影响真实主页面）
    var previewDockTab by remember { mutableIntStateOf(0) }
    val previewScrollMotion = rememberFloatingDockScrollMotion(
        resetKey = Unit,
        atTop = { true },
        lockedExpanded = false,
        autoCollapseEnabled = false
    )

    val pageBackdrop = rememberLayerBackdrop()
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val cardBackground = profileCardColor(MaterialTheme.colorScheme)
    val previewContainerColor = if (catalogColors.isLight) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val previewSolidIndicatorColor = if (catalogColors.isLight) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var previewBackdropLuma by remember { mutableFloatStateOf(if (catalogColors.isLight) 0.55f else 0.18f) }
    LaunchedEffect(activeBgBitmap, activeBgScale, activeBgOffsetX, activeBgOffsetY, previewBoxSize) {
        val targetBitmap = activeBgBitmap
        val computed = withContext(Dispatchers.Default) {
            if (targetBitmap != null) {
                val bmp = targetBitmap.asAndroidBitmap()
                val cw = previewBoxSize.width.toFloat().coerceAtLeast(1f)
                val ch = previewBoxSize.height.toFloat().coerceAtLeast(1f)
                val bw = bmp.width.toFloat().coerceAtLeast(1f)
                val bh = bmp.height.toFloat().coerceAtLeast(1f)
                val (s, oxF, oyF) = clampWallpaperTransform(bmp.width, bmp.height, cw, ch, activeBgScale, activeBgOffsetX, activeBgOffsetY)
                val totalScale = maxOf(cw / bw, ch / bh) * s
                val drawW = bw * totalScale
                val drawH = bh * totalScale
                val left = (cw - drawW) * 0.5f + oxF * cw
                val topPx = (ch - drawH) * 0.5f + oyF * ch
                val u0 = ((0f - left) / drawW).coerceIn(0f, 1f)
                val u1 = ((cw - left) / drawW).coerceIn(u0, 1f)
                val v0 = ((ch * 0.35f - topPx) / drawH).coerceIn(0f, 1f)
                val v1 = ((ch - topPx) / drawH).coerceIn(v0, 1f)
                com.pocket.tune.ui.player.flow.sampleBitmapRegionLuma(bmp, u0, u1, v0, v1)
            } else {
                0.55f
            }
        }
        previewBackdropLuma = computed
        Unit
    }

    val density = LocalDensity.current
    val fadeSaturatePx = with(density) { 10.dp.toPx() }
    val scrollProgress by remember(fadeSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / fadeSaturatePx).coerceIn(0f, 1f)
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    val backdropCoordinator = LocalProfileBackdropCoordinator.current
    RegisterProfileBackdropAnimation(active = menuExpanded || showResetConfirm)
    LaunchedEffect(
        activeMode,
        bgMode,
        bgScale,
        bgOffsetXFrac,
        bgOffsetYFrac,
        defBgScale,
        defBgOffsetXFrac,
        defBgOffsetYFrac,
        customBitmap,
        defaultBitmap,
        blurRadius,
        refractionHeight,
        refractionAmount,
        saturation,
        colorOpacity,
        tintAlpha,
        frostMistAlpha,
        cardElevation,
        cornerRadius,
        depthEffect,
        chromaticAberration,
        ambientHighlight,
        stretching,
        gradientBlur,
        previewDockTab,
        backdropCoordinator
    ) {
        backdropCoordinator?.bump(600L)
        Unit
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        val contentBackdrop = rememberLayerBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop, reuseRecordedLayer = true)
        ) {
            Spacer(Modifier.height(top + 68.dp))

            // ① 顶部固定紧凑预览大卡片（高度收紧至 204dp；默认壁纸与自定义壁纸均支持直接单指拖移与双指缩放）
            val wallpaperInteractive = activeBgBitmap != null && !menuExpanded
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(204.dp)
                    .onSizeChanged { previewBoxSize = it }
                    .clip(RoundedCornerShape(28.dp))
                    .shadow(6.dp, RoundedCornerShape(28.dp))
                    .suppressDockScrollCollapse()
                    .wallpaperPinchZoom(
                        enabled = wallpaperInteractive,
                        bitmapProvider = { activeBgBitmap },
                        scaleProvider = { activeBgScale },
                        offsetXFracProvider = { activeBgOffsetX },
                        offsetYFracProvider = { activeBgOffsetY },
                        onTransformChange = { s, ox, oy -> updateActiveBgTransform(s, ox, oy) },
                        onTransformEnd = { persistActiveBgTransform() }
                    )
            ) {
                // 背景渲染层（经由 layerBackdrop 捕获，供预览导航栏/音乐胶囊/定位钮实时折射）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(pageBackdrop, reuseRecordedLayer = true)
                        .wallpaperSingleFingerPan(
                            enabled = wallpaperInteractive,
                            bitmapProvider = { activeBgBitmap },
                            scaleProvider = { activeBgScale },
                            offsetXFracProvider = { activeBgOffsetX },
                            offsetYFracProvider = { activeBgOffsetY },
                            onTransformChange = { s, ox, oy -> updateActiveBgTransform(s, ox, oy) },
                            onTransformEnd = { persistActiveBgTransform() }
                        )
                ) {
                    TuningWallpaper(activeBgBitmap, activeBgScale, activeBgOffsetX, activeBgOffsetY)
                }

                // 底部预览组件：假导航栏（可长按/左右拖动） + 假定位钮（可按压拖动） + 真音乐胶囊（真实暂停/切歌）
                FloatingDockAndMusicCapsule(
                    activeDockTab = previewDockTab,
                    onSelectDockTab = { previewDockTab = it },
                    onScrollTop = {},
                    onLocatePlaying = {},
                    hasMusicCapsule = true,
                    playerState = playerState,
                    defaultCoverVariant = defaultCoverVariant,
                    coverRotation = coverRotation,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onOpenPlayer = {},
                    onBottomBadgeBoundsChanged = {},
                    activeSourceSpec = null,
                    transitionProgress = 0f,
                    isPlayerActive = false,
                    backdrop = pageBackdrop,
                    containerColor = previewContainerColor,
                    indicatorColor = if (!isSolidCard) catalogColors.tabIndicator else previewSolidIndicatorColor,
                    glassEnabled = !isSolidCard,
                    dockProgress = 0f,
                    bottomInset = 14.dp,
                    bottomCornerRadius = 32.dp,
                    scrollMotion = previewScrollMotion,
                    onGlassEngagedChange = {},
                    dockGlassMaterial = transition.preview(liveMaterial),
                    dockHighlight = if (ambientHighlight) Highlight.Ambient else null,
                    dockCornerRadiusOverride = cornerRadius.dp,
                    dockStretching = stretching,
                    solidShadowElevationOverride = cardElevation.dp,
                    backdropLuma = previewBackdropLuma,
                    horizontalMargin = 10.dp,
                    openPlayerOnTap = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(5f)
                        .graphicsLayer { alpha = transition.previewAlpha }
                )

                // 右上角壁纸切换按钮与展开面板（跟随全局 UI 材质或导航栏标准卡片模式自动转为纯色标准卡片样式）
                val useSolidPicker = isSolidCard || LocalUIMaterialMode.current == GlassMaterialMode.FLCLASH_CARD.value
                PreviewWallpaperPicker(
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                    useSolidCardStyle = useSolidPicker,
                    solidCardColor = previewContainerColor,
                    isDark = !catalogColors.isLight,
                    pageBackdrop = pageBackdrop,
                    bgMode = bgMode,
                    bgUriString = bgUriString,
                    customBitmap = customBitmap,
                    onSelectDefault = {
                        saveBgMode("default", bgUriString)
                        menuExpanded = false
                    },
                    onSelectCustom = {
                        if (bgUriString != null && bgMode != "custom") {
                            saveBgMode("custom", bgUriString)
                        } else {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        menuExpanded = false
                    },
                    onClearCustom = {
                        saveBgMode("default", null, scale = 1f, offsetX = 0f, offsetY = 0f)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .zIndex(20f)
                        .padding(10.dp)
                )
            }

            // 下方可独立滚动的「材质参数微调 + 视觉效果开关」区（顶部带渐进模糊羽化淡化带）
            LazyColumn(
                state = listState,
                userScrollEnabled = !isSolidCard,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .tuningTopBlurFade(strength = { scrollProgress }),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (isSolidCard) 0.dp else bottom + 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ① 快速切换导航栏 UI 材质白色胶囊（调参时可直接切换 5 档材质实时预览）
                item(key = "dockMaterialModeSwitcher") {
                    val glassLabels = listOf(
                        R.string.glass_clear,
                        R.string.glass_regular,
                        R.string.glass_thick,
                        R.string.glass_system,
                        R.string.glass_flclash_card
                    )
                    GroupCard {
                        SourceOptionsRow(
                            title = stringResource(R.string.profile_navigation_ui_material),
                            selectedValue = currentDockMaterialMode.toString(),
                            selectedLabel = stringResource(glassLabels.getOrElse(currentDockMaterialMode) { R.string.glass_regular }),
                            options = glassLabels.mapIndexed { index, label -> index.toString() to stringResource(label) },
                            menuMaterialMode = LocalUIMaterialMode.current,
                            onSelect = { onSelectDockMaterialMode(it.toInt()) }
                        )
                    }
                }
                // ② 参数微调区（按当前所选导航栏 UI 材质分类呈现专属可调参数）
                item {
                    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = transition.opacity.value }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 4.dp, top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when {
                                        isSolidCard -> "标准卡片外观"
                                        isSystemBlur -> "原生模糊参数"
                                        else -> "材质参数微调"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = activeMode.title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = cardBackground,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .noRippleClickable { showResetConfirm = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.RestartAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "恢复默认",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        when {
                            isOpticalGlass -> {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = cardBackground,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(vertical = 12.dp)) {
                                        SliderRow(
                                            title = "模糊半径",
                                            valueText = "%.1f dp".format(blurRadius),
                                            value = blurRadius,
                                            range = 0f..30f,
                                            onValueChange = { blurRadius = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "镜头折射高度",
                                            valueText = "%.1f dp".format(refractionHeight),
                                            value = refractionHeight,
                                            range = 0f..40f,
                                            onValueChange = { refractionHeight = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "镜头折射量",
                                            valueText = "%.1f dp".format(refractionAmount),
                                            value = refractionAmount,
                                            range = 0f..60f,
                                            onValueChange = { refractionAmount = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "活力程度",
                                            valueText = "%.2f x".format(saturation),
                                            value = saturation,
                                            range = 0.5f..2.5f,
                                            onValueChange = { saturation = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "色彩不透明度",
                                            valueText = "${(colorOpacity * 100).toInt()} %",
                                            value = colorOpacity,
                                            range = 0f..1f,
                                            onValueChange = { colorOpacity = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "圆角半径",
                                            valueText = "%.1f dp".format(cornerRadius),
                                            value = cornerRadius,
                                            range = 0f..48f,
                                            onValueChange = { cornerRadius = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "色彩混合浓度",
                                            valueText = "${(tintAlpha * 100).toInt()} %",
                                            value = tintAlpha,
                                            range = 0f..1f,
                                            onValueChange = { tintAlpha = it }
                                        )
                                    }
                                }
                            }

                            isSystemBlur -> {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = cardBackground,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(vertical = 12.dp)) {
                                        SliderRow(
                                            title = "模糊半径",
                                            valueText = "%.1f dp".format(blurRadius),
                                            value = blurRadius,
                                            range = 0f..36f,
                                            onValueChange = { blurRadius = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "磨砂白雾浓度",
                                            valueText = "${(frostMistAlpha * 100).toInt()} %",
                                            value = frostMistAlpha,
                                            range = 0f..0.6f,
                                            onValueChange = { frostMistAlpha = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "色彩饱和度",
                                            valueText = "%.2f x".format(saturation),
                                            value = saturation,
                                            range = 0.5f..2.0f,
                                            onValueChange = { saturation = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "色彩不透明度",
                                            valueText = "${(colorOpacity * 100).toInt()} %",
                                            value = colorOpacity,
                                            range = 0f..1f,
                                            onValueChange = { colorOpacity = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "圆角半径",
                                            valueText = "%.1f dp".format(cornerRadius),
                                            value = cornerRadius,
                                            range = 0f..48f,
                                            onValueChange = { cornerRadius = it }
                                        )
                                    }
                                }
                            }

                            else -> {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = cardBackground,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(vertical = 12.dp)) {
                                        SliderRow(
                                            title = "圆角半径",
                                            valueText = "%.1f dp".format(cornerRadius),
                                            value = cornerRadius,
                                            range = 0f..48f,
                                            onValueChange = { cornerRadius = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SliderRow(
                                            title = "卡片阴影强度",
                                            valueText = "%.1f dp".format(cardElevation),
                                            value = cardElevation,
                                            range = 0f..24f,
                                            onValueChange = { cardElevation = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ③ 视觉效果开关（液态/模糊/磨砂 5 项；原生模糊 2 项；标准卡片隐藏）
                if (!isSolidCard) {
                    item {
                        Column(Modifier.fillMaxWidth().graphicsLayer { alpha = transition.opacity.value }) {
                            Text(
                                text = if (isSystemBlur) "磨砂视觉开关" else "视觉效果开关",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                            )
                            Spacer(Modifier.height(8.dp))

                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cardBackground,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(vertical = 8.dp)) {
                                    if (isOpticalGlass) {
                                        SwitchRow(
                                            title = "渐变模糊",
                                            summary = "从边缘向内柔和过渡，中心磨砂边缘清晰",
                                            checked = gradientBlur,
                                            onCheckedChange = { gradientBlur = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SwitchRow(
                                            title = "深度效果",
                                            summary = "呈现凸透镜球面弯曲折射",
                                            checked = depthEffect,
                                            onCheckedChange = { depthEffect = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        SwitchRow(
                                            title = "色差",
                                            summary = "红绿蓝多波段微边缘色散分光",
                                            checked = chromaticAberration,
                                            onCheckedChange = { chromaticAberration = it }
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    }

                                    SwitchRow(
                                        title = if (isSystemBlur) "边缘微光边框" else "环境光晕",
                                        summary = if (isSystemBlur) "为磨砂轮廓叠加柔和玻璃高光细边" else "受环境光源照射时的边缘高光反射",
                                        checked = ambientHighlight,
                                        onCheckedChange = { ambientHighlight = it }
                                    )
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                    SwitchRow(
                                        title = "拉伸弹性",
                                        summary = "拖拽交互时产生液态张力形变",
                                        checked = stretching,
                                        onCheckedChange = { stretching = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        PageHeader(
            stringResource(R.string.profile_navigation_ui_material_tuning),
            top,
            onBack,
            contentBackdrop = contentBackdrop
        )
        if (showResetConfirm) {
            val baseBackdrop = LocalProfileFlowBackdrop.current
                ?: rememberCanvasBackdrop { drawRect(pageBackground) }
            Box(Modifier.zIndex(1000f)) {
                FlClashCommonDialogOverlay(
                    title = stringResource(R.string.dialog_tip_title),
                    content = stringResource(R.string.dialog_reset_message),
                    confirmText = stringResource(R.string.action_reset),
                    cancelText = stringResource(R.string.action_cancel),
                    onConfirm = { resetToDefault(activeMode) },
                    onDismiss = { showResetConfirm = false },
                    uiMaterialMode = 1,
                    backdrop = rememberCombinedBackdrop(baseBackdrop, contentBackdrop)
                )
            }
        }
    }
}
