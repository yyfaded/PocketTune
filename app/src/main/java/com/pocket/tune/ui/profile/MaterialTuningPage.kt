package com.pocket.tune.ui.profile

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.material.material
import com.hakim.liquify.shadow.Shadow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCanvasBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.Glyph
import com.hakim.liquify.catalog.ui.drawGlyph
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.pocket.tune.R
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.SettingsSliderThumb
import com.pocket.tune.ui.components.SettingsSliderTrackHeight
import com.pocket.tune.ui.components.decodeCoverBitmap
import com.pocket.tune.ui.home.LocalProfileBackdropCoordinator
import com.pocket.tune.ui.home.RegisterProfileBackdropAnimation
import com.pocket.tune.ui.navigation.suppressDockScrollCollapse
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.AndroidAospLatinFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PREFS_NAME = "pocket_tune_playground"
private const val KEY_BG_MODE = "bg_mode"
private const val KEY_BG_URI = "bg_uri"
private const val KEY_BG_SCALE = "bg_scale"
private const val KEY_BG_OFFSET_X = "bg_offset_x_frac"
private const val KEY_BG_OFFSET_Y = "bg_offset_y_frac"
private const val KEY_DEF_BG_SCALE = "def_bg_scale"
private const val KEY_DEF_BG_OFFSET_X = "def_bg_offset_x_frac"
private const val KEY_DEF_BG_OFFSET_Y = "def_bg_offset_y_frac"

internal object PlaygroundDefaultBitmapCache {
    @Volatile
    private var cached: ImageBitmap? = null

    fun getOrLoad(context: Context): ImageBitmap? {
        cached?.let { return it }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.playground_default_bg)
                ?.asImageBitmap()
        }.getOrNull()?.also { cached = it }
    }
}

/**
 * UI材质调节实验室 (Playground)
 * - 实时同步当前选中的「UI材质」档位，并按材质类别呈现专属预览与调节面板：
 *   1. 液态玻璃 / 模糊玻璃 / 磨砂玻璃：完整 7 项光学参数滑杆 + 5 项视觉效果开关；
 *   2. 原生模糊：专属平面磨砂参数（模糊半径 / 磨砂白雾浓度 / 色彩饱和度 / 不透明度 / 圆角）+ 边缘光效与拉伸弹性；
 *   3. 标准卡片：真实纯色卡片预览（支持上下左右弹性拖动）+ 专属圆角半径与阴影强度调节。
 * - 顶部预览卡固定，默认壁纸与相册自选壁纸均支持在预览区内直接单指上下左右拖动及双指缩放。
 */
@Composable
fun MaterialTuningPage(
    top: Dp,
    bottom: Dp,
    currentMaterialMode: Int = LocalUIMaterialMode.current,
    onSelectMaterialMode: (Int) -> Unit = {},
    onBack: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    // 背景选择状态（默认壁纸与相册自定义壁纸均独立持久化缩放与平移）
    var bgMode by remember { mutableStateOf(prefs.getString(KEY_BG_MODE, "default") ?: "default") }
    var bgUriString by remember { mutableStateOf(prefs.getString(KEY_BG_URI, null)) }
    var bgScale by remember { mutableFloatStateOf(prefs.getFloat(KEY_BG_SCALE, 1f).coerceIn(1f, 5f)) }
    var bgOffsetXFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_BG_OFFSET_X, 0f)) }
    var bgOffsetYFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_BG_OFFSET_Y, 0f)) }
    var defBgScale by remember { mutableFloatStateOf(prefs.getFloat(KEY_DEF_BG_SCALE, 1f).coerceIn(1f, 5f)) }
    var defBgOffsetXFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_DEF_BG_OFFSET_X, 0f)) }
    var defBgOffsetYFrac by remember { mutableFloatStateOf(prefs.getFloat(KEY_DEF_BG_OFFSET_Y, 0f)) }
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
                .putFloat(KEY_BG_SCALE, bgScale.coerceIn(1f, 5f))
                .putFloat(KEY_BG_OFFSET_X, bgOffsetXFrac)
                .putFloat(KEY_BG_OFFSET_Y, bgOffsetYFrac)
                .apply()
        } else {
            prefs.edit()
                .putFloat(KEY_DEF_BG_SCALE, defBgScale.coerceIn(1f, 5f))
                .putFloat(KEY_DEF_BG_OFFSET_X, defBgOffsetXFrac)
                .putFloat(KEY_DEF_BG_OFFSET_Y, defBgOffsetYFrac)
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
            .putString(KEY_BG_MODE, mode)
            .putString(KEY_BG_URI, uri)
            .putFloat(KEY_BG_SCALE, bgScale)
            .putFloat(KEY_BG_OFFSET_X, bgOffsetXFrac)
            .putFloat(KEY_BG_OFFSET_Y, bgOffsetYFrac)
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

    val requestedMode = GlassMaterialMode.fromValue(currentMaterialMode)
    val transition = remember { TuningTransition(requestedMode) }
    val activeMode = transition.mode
    val isSystemBlur = activeMode == GlassMaterialMode.SYSTEM
    val isSolidCard = activeMode == GlassMaterialMode.FLCLASH_CARD
    val isOpticalGlass = !isSystemBlur && !isSolidCard
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    // 材质微调状态（自动与当前「UI材质」档位同步初始化与切换）
    var blurRadius by remember { mutableFloatStateOf(activeMode.material.blurRadius.value) }
    var refractionHeight by remember { mutableFloatStateOf(activeMode.material.refractionHeight.value) }
    var refractionAmount by remember { mutableFloatStateOf(activeMode.material.refractionAmount.value) }
    var saturation by remember { mutableFloatStateOf(activeMode.material.saturation) }
    var colorOpacity by remember { mutableFloatStateOf(activeMode.material.opacity) }
    var cornerRadius by remember { mutableFloatStateOf(28f) }
    var tintAlpha by remember { mutableFloatStateOf(0f) }
    var frostMistAlpha by remember { mutableFloatStateOf(0.18f) }
    var cardElevation by remember { mutableFloatStateOf(if (isDark) 12f else 8f) }

    // 视觉开关状态
    var gradientBlur by remember { mutableStateOf(activeMode.material.gradientBlur) }
    var depthEffect by remember { mutableStateOf(activeMode.material.depthEffect) }
    var chromaticAberration by remember { mutableStateOf(activeMode.material.chromaticAberration) }
    var ambientHighlight by remember { mutableStateOf(!isSolidCard) }
    var stretching by remember { mutableStateOf(false) }

    fun resetToModeDefaults(mode: GlassMaterialMode = activeMode) {
        val m = mode.material
        blurRadius = m.blurRadius.value
        refractionHeight = m.refractionHeight.value
        refractionAmount = m.refractionAmount.value
        saturation = m.saturation
        colorOpacity = m.opacity
        cornerRadius = 28f
        tintAlpha = 0f
        frostMistAlpha = if (mode == GlassMaterialMode.SYSTEM) 0.18f else 0f
        cardElevation = if (isDark) 12f else 8f
        gradientBlur = m.gradientBlur
        depthEffect = m.depthEffect
        chromaticAberration = m.chromaticAberration
        ambientHighlight = mode != GlassMaterialMode.FLCLASH_CARD
        stretching = false
    }

    LaunchedEffect(requestedMode) {
        transition.changeTo(requestedMode, listState) { resetToModeDefaults(it) }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val solidCardColor = if (!isDark) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val liveMaterial = remember(
        activeMode, isSystemBlur, blurRadius, refractionHeight, refractionAmount, saturation,
        colorOpacity, depthEffect, chromaticAberration, gradientBlur
    ) {
        if (isSystemBlur) {
            GlassMaterial(
                blurRadius = blurRadius.dp,
                refractionHeight = 0.dp,
                refractionAmount = 0.dp,
                saturation = saturation,
                opacity = colorOpacity,
                depthEffect = false,
                chromaticAberration = false,
                gradientBlur = false
            )
        } else {
            GlassMaterial(
                blurRadius = blurRadius.dp,
                refractionHeight = refractionHeight.dp,
                refractionAmount = refractionAmount.dp,
                saturation = saturation,
                opacity = colorOpacity,
                depthEffect = depthEffect,
                chromaticAberration = chromaticAberration,
                gradientBlur = gradientBlur
            )
        }
    }
    val livePreviewTint = when {
        isSystemBlur -> if (frostMistAlpha > 0.001f) Color.White.copy(alpha = frostMistAlpha) else Color.Unspecified
        tintAlpha > 0.001f -> primaryColor.copy(alpha = tintAlpha)
        activeMode == GlassMaterialMode.THICK -> Color.White.copy(alpha = 0.01f)
        else -> Color.Unspecified
    }

    val pageBackdrop = rememberLayerBackdrop()
    val pageBackground = profileFlowPageColor(MaterialTheme.colorScheme)
    val cardBackground = profileCardColor(MaterialTheme.colorScheme)
    val density = LocalDensity.current
    val fadeSaturatePx = with(density) { 10.dp.toPx() }
    val scrollProgress by remember(fadeSaturatePx, listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / fadeSaturatePx).coerceIn(0f, 1f)
        }
    }

    // 菜单展开状态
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

            // ① 顶部固定预览大卡片（高度提升至 244dp 并下移测试卡，与右上角相册按钮零重合；默认/自选壁纸均支持单指拖移与双指缩放）
            val wallpaperInteractive = activeBgBitmap != null && !menuExpanded
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(244.dp)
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
                val containerWidth = maxWidth

                // 背景渲染层（经由 layerBackdrop 捕获，供液态玻璃实施实时折射与磨砂）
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

                // 预览测试板（相对顶缘多留出空间，彻底避免与右上角 42dp 相册圆钮重合；玻璃与标准卡片均支持四向弹性拖动）
                val previewBoxShape = RoundedCornerShape(cornerRadius.dp)
                val previewMaterial = transition.preview(liveMaterial.copy(tint = livePreviewTint))
                val solidCardDrag = rememberInteractiveHighlight()
                SideEffect {
                    solidCardDrag.consumesDrag = true
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 34.dp)
                        .graphicsLayer { alpha = transition.previewAlpha }
                        .size(
                            width = (containerWidth - 52.dp).coerceAtMost(300.dp),
                            height = 122.dp
                        )
                        .then(
                            if (isSolidCard) {
                                Modifier
                                    .graphicsLayer {
                                        val drag = solidCardDrag.dragTranslation(size)
                                        translationX = drag.x
                                        translationY = drag.y
                                        val s = 1f + 0.04f * solidCardDrag.pressProgress
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .then(solidCardDrag.gestureModifier)
                                    .shadow(
                                        elevation = cardElevation.dp,
                                        shape = previewBoxShape,
                                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f),
                                        spotColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f)
                                    )
                                    .clip(previewBoxShape)
                                    .background(solidCardColor)
                            } else {
                                Modifier.liquify(
                                    shape = previewBoxShape,
                                    material = previewMaterial,
                                    backdrop = pageBackdrop,
                                    tint = previewMaterial.tint,
                                    gradientBlur = if (isSystemBlur) false else gradientBlur,
                                    highlight = if (ambientHighlight) Highlight.Ambient else null,
                                    dragging = true,
                                    stretching = stretching,
                                    interactiveHighlight = true
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val previewTitleColor = if (isSolidCard) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.95f)
                    val previewSubColor = if (isSolidCard) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.82f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp).graphicsLayer {
                            alpha = if (transition.fadingCard) 1f else transition.opacity.value
                        }
                    ) {
                        Text(
                            text = when {
                                isSolidCard -> "STANDARD CARD"
                                isSystemBlur -> "NATIVE BLUR LAB"
                                else -> "LIQUID GLASS LAB"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = previewTitleColor,
                            fontFamily = AndroidAospLatinFontFamily
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                isSolidCard -> "按住可上下左右拖动测试"
                                isSystemBlur -> "纯平面高斯模糊 · 无透镜折射"
                                else -> "当前：${activeMode.title} · 按住可拖动测试"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = previewSubColor,
                            fontFamily = aospCjkFontFamily()
                        )
                    }
                }

                // 右上角壁纸切换按钮与展开面板（标准卡片模式下自动转为纯色标准卡片样式）
                PreviewWallpaperPicker(
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                    useSolidCardStyle = isSolidCard,
                    solidCardColor = solidCardColor,
                    isDark = isDark,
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
                        .padding(12.dp)
                )
            }

            // 下方可独立滚动的参数微调与视觉效果开关区（顶部带渐进模糊羽化淡化带，无生硬裁切线）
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
            // ① 快速切换全局 UI 材质白色胶囊（调参时可直接切换 5 档材质实时预览）
            item(key = "materialModeSwitcher") {
                val glassLabels = listOf(
                    R.string.glass_clear,
                    R.string.glass_regular,
                    R.string.glass_thick,
                    R.string.glass_system,
                    R.string.glass_flclash_card
                )
                GroupCard {
                    SourceOptionsRow(
                        title = stringResource(R.string.profile_glass),
                        selectedValue = currentMaterialMode.toString(),
                        selectedLabel = stringResource(glassLabels.getOrElse(currentMaterialMode) { R.string.glass_regular }),
                        options = glassLabels.mapIndexed { index, label -> index.toString() to stringResource(label) },
                        menuMaterialMode = currentMaterialMode,
                        onSelect = { onSelectMaterialMode(it.toInt()) }
                    )
                }
            }
            // ② 参数微调区（按当前所选 UI 材质分类呈现专属可调参数）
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

            // ③ 视觉效果开关（液态/模糊/磨砂显示完整 5 项；原生模糊显示专属 2 项；标准卡片不显示）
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

        PageHeader("UI材质调节", top, onBack, contentBackdrop = contentBackdrop)
        if (showResetConfirm) {
            val baseBackdrop = LocalProfileFlowBackdrop.current
                ?: rememberCanvasBackdrop { drawRect(pageBackground) }
            Box(Modifier.zIndex(1000f)) {
                FlClashCommonDialogOverlay(
                    title = stringResource(R.string.dialog_tip_title),
                    content = stringResource(R.string.dialog_reset_message),
                    confirmText = stringResource(R.string.action_reset),
                    cancelText = stringResource(R.string.action_cancel),
                    onConfirm = { resetToModeDefaults(activeMode) },
                    onDismiss = { showResetConfirm = false },
                    uiMaterialMode = 1,
                    backdrop = rememberCombinedBackdrop(baseBackdrop, contentBackdrop)
                )
            }
        }
    }
}

/**
 * 预览卡右上角「选择测试壁纸」圆钮与展开面板：
 * - 玻璃材质档位下使用磨砂液态融合菜单（LiquidGlassGroup）；
 * - 标准卡片档位下自动转为不透明纯色标准卡片样式（含圆角、投影、深浅主题文字与柔和按压反馈）。
 */
@Composable
internal fun PreviewWallpaperPicker(
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    useSolidCardStyle: Boolean,
    solidCardColor: Color,
    isDark: Boolean,
    pageBackdrop: com.hakim.liquify.Backdrop,
    bgMode: String,
    bgUriString: String?,
    customBitmap: ImageBitmap?,
    onSelectDefault: () -> Unit,
    onSelectCustom: () -> Unit,
    onClearCustom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val menuProgress by animateFloatAsState(
        targetValue = if (menuExpanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 1f,
            stiffness = 180f,
            visibilityThreshold = 0.002f
        ),
        label = "previewWallpaperMenuMorph"
    )
    val menuGeometryProgress = menuProgress.coerceIn(0f, 1f)
    val menuContentAlpha = ((menuGeometryProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val wallpaperOptionHeight = 48.dp

    val menuSplitT = ((menuGeometryProgress - 0.001f) / (0.999f - 0.001f)).coerceIn(0f, 1f)
    val menuMergeFloor = 0.002f
    val menuTransitionMergeAmount = menuMergeFloor + (0.48f - menuMergeFloor) *
        kotlin.math.sin(menuSplitT * Math.PI.toFloat())

    val menuPanelInteraction = rememberInteractiveHighlight()
    val menuBtnInteraction = rememberInteractiveHighlight()
    val menuHorizontalPullPx = maxOf(
        menuPanelInteraction.offset.x.coerceAtLeast(0f),
        (-menuBtnInteraction.offset.x).coerceAtLeast(0f)
    )
    val density = LocalDensity.current
    val menuPullStartPx = with(density) { 4.dp.toPx() }
    val menuPullFullPx = with(density) { 40.dp.toPx() }
    val menuPullProgress = ((menuHorizontalPullPx - menuPullStartPx) / (menuPullFullPx - menuPullStartPx)).coerceIn(0f, 1f)
    val menuEasedPull = menuPullProgress * menuPullProgress * (3f - 2f * menuPullProgress)
    val menuDragMergeAmount = 0.62f * menuEasedPull
    val menuMergeAmount = maxOf(menuTransitionMergeAmount, menuDragMergeAmount)

    val menuBtnSize = 42.dp
    val menuPanelWidth = 200.dp
    val menuPanelHeight = 152.dp

    val menuCurWidth = lerp(menuBtnSize, menuPanelWidth, menuGeometryProgress)
    val menuCurHeight = lerp(menuBtnSize, menuPanelHeight, menuGeometryProgress)
    val menuCurRadius = lerp(menuBtnSize / 2f, 20.dp, menuGeometryProgress)

    val menuGap = 12.dp
    val menuTargetTravelX = menuBtnSize + menuGap
    val menuTravelX = lerp(0.dp, menuTargetTravelX, menuGeometryProgress)

    val titleInk = if (useSolidCardStyle) MaterialTheme.colorScheme.onSurface else Color.White
    val subInk = if (useSolidCardStyle) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.65f)
    val closeInk = if (useSolidCardStyle) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.8f)
    val selectedRowBg = if (useSolidCardStyle) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f)
    } else {
        Color.White.copy(alpha = 0.22f)
    }
    val thumbPlaceholderBg = if (useSolidCardStyle) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }
    val checkInk = if (useSolidCardStyle) MaterialTheme.colorScheme.primary else Color.White

    @Composable
    fun MenuContent() {
        Column(
            // Measure text at final width even while the outer glass expands.
            modifier = Modifier
                .wrapContentSize(Alignment.TopEnd, unbounded = true)
                .size(menuPanelWidth, menuPanelHeight)
                .graphicsLayer { alpha = menuContentAlpha }
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "选择测试壁纸",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = titleInk
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "收起",
                    tint = closeInk,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onMenuExpandedChange(false) }
                )
            }

            // 选项 1：默认壁纸
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wallpaperOptionHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (bgMode == "default") selectedRowBg else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelectDefault
                    )
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.playground_default_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "默认壁纸",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "原版少女写真",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = subInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bgMode == "default") {
                    Icon(
                        Icons.Default.Check,
                        null,
                        tint = checkInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 选项 2：相册自定义壁纸
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wallpaperOptionHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (bgMode == "custom") selectedRowBg else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelectCustom
                    )
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(thumbPlaceholderBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (customBitmap != null) {
                        Image(
                            bitmap = customBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            null,
                            tint = titleInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (bgUriString != null) "相册自定义" else "从相册选取",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when {
                            bgUriString == null -> "选取手机壁纸"
                            bgMode == "custom" -> "点击更换"
                            else -> "点击切换自定义壁纸"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = subInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (bgUriString != null) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Red.copy(alpha = 0.78f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClearCustom
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "清除自定义壁纸",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    Icon(
                        Icons.Default.Add,
                        null,
                        tint = subInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    if (useSolidCardStyle) {
        val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        Box(
            modifier = modifier,
            contentAlignment = Alignment.TopEnd
        ) {
            if (menuProgress > 0.001f) {
                val panelShape = RoundedCornerShape(menuCurRadius)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset((-menuTravelX.toPx()).roundToInt(), 0) }
                        .size(menuCurWidth, menuCurHeight)
                        .shadow(
                            elevation = if (isDark) 10.dp else 6.dp,
                            shape = panelShape,
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.07f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.12f)
                        )
                        .clip(panelShape)
                        .background(solidCardColor)
                        .border(1.dp, hairline, panelShape),
                    contentAlignment = Alignment.TopStart
                ) {
                    if (menuGeometryProgress > 0.35f) {
                        MenuContent()
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(menuBtnSize)
                    .shadow(
                        elevation = if (isDark) 10.dp else 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.07f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.12f)
                    )
                    .clip(CircleShape)
                    .background(solidCardColor)
                    .border(1.dp, hairline, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onMenuExpandedChange(!menuExpanded) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = if (menuExpanded) "收起" else "切换壁纸",
                    tint = titleInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        val menuGlassMaterial = GlassMaterial.Thick
        val menuGlassEffects = remember {
            val e: BackdropEffectScope.() -> Unit = {
                material(GlassMaterial.Thick)
            }
            e
        }

        LiquidGlassGroup(
            modifier = modifier,
            backdrop = pageBackdrop,
            effects = menuGlassEffects,
            merge = menuMergeAmount,
            shadow = null,
            contentAlignment = Alignment.TopEnd
        ) {
            if (menuProgress > 0.001f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            IntOffset((-menuTravelX.toPx()).roundToInt(), 0)
                        }
                        .size(menuCurWidth, menuCurHeight)
                        .liquify(
                            shape = RoundedCornerShape(menuCurRadius),
                            material = menuGlassMaterial,
                            dragging = true,
                            stretching = false,
                            scaleOnPress = false,
                            interactiveHighlight = false,
                            highlightInGroup = false,
                            shadow = null,
                            interaction = menuPanelInteraction
                        )
                        .clip(RoundedCornerShape(menuCurRadius)),
                    contentAlignment = Alignment.TopStart
                ) {
                    if (menuGeometryProgress > 0.35f) {
                        MenuContent()
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(menuBtnSize)
                    .liquify(
                        shape = CircleShape,
                        material = menuGlassMaterial,
                        dragging = true,
                        stretching = false,
                        scaleOnPress = false,
                        interactiveHighlight = false,
                        highlightInGroup = false,
                        shadow = null,
                        interaction = menuBtnInteraction
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onMenuExpandedChange(!menuExpanded) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = if (menuExpanded) "收起" else "切换壁纸",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * 固定预览下方可滚动参数列表的顶部模糊淡化带：
 * - API 33+ 使用渐进高斯模糊 + 边缘透明度羽化（edgeBlur + edgeFeather），无论纯色还是流光背景均无生硬裁切线；
 * - API < 33 自动回退为平滑 DstIn 透明羽化带。
 */
@Composable
internal fun Modifier.tuningTopBlurFade(
    strength: () -> Float,
    topExtent: Dp = 52.dp,
    edgeFeather: Dp = 26.dp
): Modifier {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return this.edgeBlur(
            horizontal = false,
            extent = topExtent,
            topExtent = topExtent,
            topStrength = strength,
            bottomStrength = { 0f },
            edgeFeather = edgeFeather
        )
    }
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val s = strength().coerceIn(0f, 1f)
            if (s > 0.001f && size.height > 1f) {
                val featherPx = edgeFeather.toPx().coerceAtMost(size.height * 0.5f)
                val endFrac = (featherPx / size.height).coerceIn(0.01f, 0.5f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 1f - s),
                        endFrac to Color.Black,
                        1f to Color.Black
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
        }
}

/**
 * 计算并约束预览自定义壁纸的缩放倍率（1x~5x）与水平/垂直偏移（相对容器宽高比例），
 * 确保任意拖动与双指缩放都不会露出黑边或白边，同时保留未裁剪的全图视野供上下左右自由移动。
 */
internal fun clampWallpaperTransform(
    bitmapWidth: Int,
    bitmapHeight: Int,
    containerWidth: Float,
    containerHeight: Float,
    scale: Float,
    offsetXFrac: Float,
    offsetYFrac: Float
): Triple<Float, Float, Float> {
    val clampedScale = scale.coerceIn(1f, 5f)
    if (containerWidth <= 1f || containerHeight <= 1f || bitmapWidth <= 0 || bitmapHeight <= 0) {
        return Triple(clampedScale, 0f, 0f)
    }
    val baseScale = maxOf(
        containerWidth / bitmapWidth.toFloat(),
        containerHeight / bitmapHeight.toFloat()
    )
    val drawW = bitmapWidth * baseScale * clampedScale
    val drawH = bitmapHeight * baseScale * clampedScale
    val maxOxFrac = ((drawW - containerWidth) * 0.5f / containerWidth).coerceAtLeast(0f)
    val maxOyFrac = ((drawH - containerHeight) * 0.5f / containerHeight).coerceAtLeast(0f)
    return Triple(
        clampedScale,
        offsetXFrac.coerceIn(-maxOxFrac, maxOxFrac),
        offsetYFrac.coerceIn(-maxOyFrac, maxOyFrac)
    )
}

/**
 * 直接绘制未预裁切的自定义预览壁纸，支持亚像素级上下左右平移与双指焦点缩放。
 */
@Composable
internal fun InteractiveCustomWallpaperCanvas(
    bitmap: ImageBitmap,
    scale: Float,
    offsetXFrac: Float,
    offsetYFrac: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        if (bw > 0f && bh > 0f && size.width > 0f && size.height > 0f) {
            val (clampedScale, clampedOxFrac, clampedOyFrac) = clampWallpaperTransform(
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                containerWidth = size.width,
                containerHeight = size.height,
                scale = scale,
                offsetXFrac = offsetXFrac,
                offsetYFrac = offsetYFrac
            )
            val baseScale = maxOf(size.width / bw, size.height / bh)
            val totalScale = baseScale * clampedScale
            val drawW = bw * totalScale
            val drawH = bh * totalScale
            val left = (size.width - drawW) * 0.5f + clampedOxFrac * size.width
            val topPx = (size.height - drawH) * 0.5f + clampedOyFrac * size.height
            withTransform({
                translate(left = left, top = topPx)
                scale(scaleX = totalScale, scaleY = totalScale, pivot = Offset.Zero)
            }) {
                drawImage(image = bitmap, filterQuality = FilterQuality.High)
            }
        }
    }
}

/**
 * 预览容器级双指缩放 + 平移手势：
 * - 单指落在前景控件（玻璃测试块 / 导航栏 / 音乐胶囊 / 定位钮 / 菜单）时不拦截；
 * - 双指落在预览卡任意位置时于 Initial 阶段接管，围绕双指中心平滑缩放并同步上下左右拖动壁纸。
 */
internal fun Modifier.wallpaperPinchZoom(
    enabled: Boolean,
    bitmapProvider: () -> ImageBitmap?,
    scaleProvider: () -> Float,
    offsetXFracProvider: () -> Float,
    offsetYFracProvider: () -> Float,
    onTransformChange: (scale: Float, offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onTransformEnd: () -> Unit
): Modifier = composed {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentBitmap by rememberUpdatedState(bitmapProvider)
    val currentScale by rememberUpdatedState(scaleProvider)
    val currentOx by rememberUpdatedState(offsetXFracProvider)
    val currentOy by rememberUpdatedState(offsetYFracProvider)
    val currentOnChange by rememberUpdatedState(onTransformChange)
    val currentOnEnd by rememberUpdatedState(onTransformEnd)

    this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinchEngaged = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount == 0) break

                    if (!currentEnabled) continue
                    val bmp = currentBitmap() ?: continue

                    if (pressedCount >= 2) {
                        pinchEngaged = true
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w > 1f && h > 1f && centroid != Offset.Unspecified) {
                            val oldScale = currentScale().coerceIn(1f, 5f)
                            val newScale = (oldScale * zoomChange).coerceIn(1f, 5f)
                            val scaleRatio = newScale / oldScale
                            val oldOx = currentOx() * w
                            val oldOy = currentOy() * h
                            val cx = w * 0.5f
                            val cy = h * 0.5f
                            val newOx = (oldOx + cx - centroid.x) * scaleRatio - cx + centroid.x + panChange.x
                            val newOy = (oldOy + cy - centroid.y) * scaleRatio - cy + centroid.y + panChange.y
                            val (s, oxF, oyF) = clampWallpaperTransform(
                                bitmapWidth = bmp.width,
                                bitmapHeight = bmp.height,
                                containerWidth = w,
                                containerHeight = h,
                                scale = newScale,
                                offsetXFrac = newOx / w,
                                offsetYFrac = newOy / h
                            )
                            currentOnChange(s, oxF, oyF)
                        }
                        event.changes.forEach { it.consume() }
                    } else if (pinchEngaged) {
                        val panChange = event.calculatePan()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w > 1f && h > 1f && panChange != Offset.Zero) {
                            val (s, oxF, oyF) = clampWallpaperTransform(
                                bitmapWidth = bmp.width,
                                bitmapHeight = bmp.height,
                                containerWidth = w,
                                containerHeight = h,
                                scale = currentScale(),
                                offsetXFrac = currentOx() + panChange.x / w,
                                offsetYFrac = currentOy() + panChange.y / h
                            )
                            currentOnChange(s, oxF, oyF)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            } finally {
                if (pinchEngaged) {
                    currentOnEnd()
                }
            }
        }
    }
}

/**
 * 预览背景层单指上下左右拖动手势（挂在前景玻璃/导航栏下方的背景层上，不影响前景控件点击与拖拽）。
 */
internal fun Modifier.wallpaperSingleFingerPan(
    enabled: Boolean,
    bitmapProvider: () -> ImageBitmap?,
    scaleProvider: () -> Float,
    offsetXFracProvider: () -> Float,
    offsetYFracProvider: () -> Float,
    onTransformChange: (scale: Float, offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onTransformEnd: () -> Unit
): Modifier = composed {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentBitmap by rememberUpdatedState(bitmapProvider)
    val currentScale by rememberUpdatedState(scaleProvider)
    val currentOx by rememberUpdatedState(offsetXFracProvider)
    val currentOy by rememberUpdatedState(offsetYFracProvider)
    val currentOnChange by rememberUpdatedState(onTransformChange)
    val currentOnEnd by rememberUpdatedState(onTransformEnd)

    this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            if (!currentEnabled) return@awaitEachGesture
            val downId = down.id
            var dragged = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) break
                    val change = event.changes.firstOrNull { it.id == downId } ?: break
                    if (!change.pressed || change.isConsumed) break
                    val delta = change.position - change.previousPosition
                    if (delta != Offset.Zero) {
                        val bmp = currentBitmap() ?: break
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w > 1f && h > 1f) {
                            val (s, oxF, oyF) = clampWallpaperTransform(
                                bitmapWidth = bmp.width,
                                bitmapHeight = bmp.height,
                                containerWidth = w,
                                containerHeight = h,
                                scale = currentScale(),
                                offsetXFrac = currentOx() + delta.x / w,
                                offsetYFrac = currentOy() + delta.y / h
                            )
                            currentOnChange(s, oxF, oyF)
                            dragged = true
                            change.consume()
                        }
                    }
                }
            } finally {
                if (dragged) {
                    currentOnEnd()
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        SettingsLiquidSlider(value = value, range = range, onValueChange = onValueChange)
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .noRippleClickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        SettingsLiquidToggle(checked = checked, onChange = onCheckedChange)
    }
}


// Keep just one live preview. Swap the parameters and the preview together at zero
// opacity, so the outgoing dock never competes for gestures or playback callbacks.
internal class TuningTransition(initial: GlassMaterialMode) {
    var mode by mutableStateOf(initial)
        private set
    val opacity = androidx.compose.animation.core.Animatable(1f)

    var fadingCard by mutableStateOf(false)
        private set
    val previewAlpha get() = if (fadingCard) opacity.value else 1f
    private var displayed: GlassMaterial? = null

    /** Match the live dock transition without adding latency to slider gestures. */
    @Composable
    fun preview(target: GlassMaterial): GlassMaterial {
        val start = remember(mode) { displayed }
        val t = remember(mode) {
            androidx.compose.animation.core.Animatable(if (start == null || fadingCard) 1f else 0f)
        }
        LaunchedEffect(mode) {
            if (t.value < 1f) t.animateTo(1f, tween(380))
        }
        val f = t.value
        val result = if (start == null || f >= 1f) target else {
            val from = if (start.tint.isSpecified) start.tint else Color.Transparent
            val to = if (target.tint.isSpecified) target.tint else Color.Transparent
            target.copy(
                blurRadius = androidx.compose.ui.unit.lerp(start.blurRadius, target.blurRadius, f),
                refractionHeight = androidx.compose.ui.unit.lerp(start.refractionHeight, target.refractionHeight, f),
                refractionAmount = androidx.compose.ui.unit.lerp(start.refractionAmount, target.refractionAmount, f),
                saturation = start.saturation + (target.saturation - start.saturation) * f,
                opacity = start.opacity + (target.opacity - start.opacity) * f,
                tint = androidx.compose.ui.graphics.lerp(from, to, f)
            )
        }
        SideEffect { displayed = result }
        return result
    }

    suspend fun changeTo(
        target: GlassMaterialMode,
        list: androidx.compose.foundation.lazy.LazyListState,
        reset: (GlassMaterialMode) -> Unit
    ) {
        if (target != mode) {
            fadingCard = mode == GlassMaterialMode.FLCLASH_CARD || target == GlassMaterialMode.FLCLASH_CARD
            opacity.animateTo(0f, tween(145))
            reset(target)
            mode = target
        }
        if (target == GlassMaterialMode.FLCLASH_CARD) list.scrollToItem(0)
        if (opacity.value < 1f) opacity.animateTo(1f, tween(235))
        fadingCard = false
    }
}

private data class WallpaperFrame(
    val bitmap: ImageBitmap?, val scale: Float, val x: Float, val y: Float
)

@Composable
internal fun TuningWallpaper(bitmap: ImageBitmap?, scale: Float, x: Float, y: Float) {
    // Save the outgoing crop with its image. Panning and pinching never start a fade.
    val frame = WallpaperFrame(bitmap, scale, x, y)
    var displayed by remember { mutableStateOf(frame) }
    var previous by remember { mutableStateOf<WallpaperFrame?>(null) }
    val blend = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(bitmap) {
        if (displayed.bitmap !== bitmap) {
            previous = displayed
            displayed = frame
            blend.snapTo(0f)
            blend.animateTo(1f, tween(320))
            previous = null
        }
    }
    SideEffect { if (displayed.bitmap === bitmap) displayed = frame }
    @Composable fun drawFrame(value: WallpaperFrame, modifier: Modifier) {
        if (value.bitmap != null) {
            InteractiveCustomWallpaperCanvas(value.bitmap, value.scale, value.x, value.y, modifier)
        } else {
            Image(painterResource(R.drawable.playground_default_bg), "默认预览背景",
                modifier = modifier, contentScale = ContentScale.Crop)
        }
    }
    previous?.let { drawFrame(it, Modifier.fillMaxSize()) }
    drawFrame(if (displayed.bitmap === bitmap) frame else displayed,
        Modifier.fillMaxSize().graphicsLayer { alpha = blend.value })
}
