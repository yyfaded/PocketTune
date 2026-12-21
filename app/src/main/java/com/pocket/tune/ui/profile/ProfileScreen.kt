package com.pocket.tune.ui.profile

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Update
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.components.LiquidButton
import com.hakim.liquify.catalog.ui.components.LiquidToggle
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.material.material
import com.hakim.liquify.shadow.Shadow
import com.kyant.shapes.Capsule
import com.pocket.tune.R
import com.pocket.tune.UserIcon
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.ui.components.GlassTouchLayerManager
import com.pocket.tune.ui.components.trackGlassTouch
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.AndroidAospLatinFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * 壁纸模式枚举
 */
enum class WallpaperMode(val value: Int, val title: String) {
    DEFAULT(0, "默认画卷"),
    WHITE(1, "极简皓白"),
    BLACK(2, "纯黑夜空"),
    CUSTOM(3, "相册自选");

    companion object {
        fun fromValue(value: Int): WallpaperMode = entries.find { it.value == value } ?: DEFAULT
    }
}

/**
 * 玻璃材质模式枚举
 */
enum class GlassMaterialMode(
    val value: Int,
    val title: String,
    val subtitle: String,
    val material: GlassMaterial,
    val isRecommendedForLegacy: Boolean = false
) {
    CLEAR(0, "液态玻璃", "清晰折射，不加模糊", GlassMaterial.Clear),
    REGULAR(1, "模糊玻璃", "轻度模糊与自然折射", GlassMaterial.Regular),
    THICK(2, "磨砂玻璃", "浓郁模糊与高饱和质感", GlassMaterial.Thick),
    SYSTEM(3, "原生模糊", "平面模糊，不使用透镜折射", GlassMaterial.System, isRecommendedForLegacy = true),
    FLCLASH_CARD(
        4,
        "标准卡片",
        "纯色卡片表面，不模糊、不折射",
        GlassMaterial(
            blurRadius = 0.dp,
            refractionHeight = 0.dp,
            refractionAmount = 0.dp,
            saturation = 1f,
            tint = Color.White,
            depthEffect = false,
            chromaticAberration = false,
            gradientBlur = false
        )
    );

    companion object {
        fun fromValue(value: Int): GlassMaterialMode = entries.find { it.value == value } ?: REGULAR
    }
}

/**
 * 「我的」个人中心与个性化设置页面：
 * - 纯正 Liquify 液态玻璃设计语言，折射底层动态壁纸；
 * - 悬浮式 ↔ 经典贴底式 导航栏切换（点击卡片或开关均可顺畅双向切换）；
 * - 动态壁纸自定义（默认图、纯黑、极简白、相册自选持久化并支持右上角「✖」手动删除）；
 * - 参考 Viel0320/Popupselector 与 AndroidPoet/Dropdown 的液态玻璃材质展开式选择器，
 *   在上方直接提供 3 种真实毛玻璃材质的实时渲染微缩预览卡片；
 * - 统一配色：图标、选中边框、对勾等视觉强调色全部由蓝色改为沉稳纯黑，仅保留左上角英文标签原版蓝；
 * - 手指拖拽液态玻璃卡片时，完全支持自由上下滚动页面，并实时折射周围下层画面；
 * - 完整支持全局 First-Touch 触控最高层级调度器（含 480ms 回弹沉降保持，绝不穿模）。
 */
@Composable
fun ProfileScreen(
    backdrop: Backdrop,
    glassTouchManager: GlassTouchLayerManager,
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    systemBarsLeft: Dp,
    systemBarsRight: Dp,
    playlists: List<PlaylistWithCount>,
    wallpaperMode: WallpaperMode,
    customWallpaperPath: String?,
    onSelectWallpaper: (WallpaperMode, String?) -> Unit,
    onDeleteCustomWallpaper: () -> Unit,
    glassMaterialMode: GlassMaterialMode,
    onSelectGlassMaterial: (GlassMaterialMode) -> Unit,
    isClassicDock: Boolean,
    onToggleDockStyle: (Boolean) -> Unit,
    themeMode: Int = 0,
    onSelectThemeMode: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val scrollState = rememberProfileScrollState()

    // 顶部标题层采样 backdrop，支持毛玻璃卡片拖过时折射上方文字
    val headerBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(backdrop, headerBackdrop)

    // 材质选择器展开收起状态（默认收起，保持卡片轻盈低矮）
    var isMaterialMenuExpanded by remember { mutableStateOf(false) }
    var showOpenSourceSheet by remember { mutableStateOf(false) }
    var showDisclaimerDialog by remember { mutableStateOf(false) }
    var showSettingsPanel by remember { mutableStateOf(false) }

    val settingsAnimProgress by animateFloatAsState(
        targetValue = if (showSettingsPanel) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 220f,
            visibilityThreshold = 0.0001f
        ),
        label = "settingsMorph"
    )
    // The spring can briefly overshoot; keep panel geometry and its glass merge inside the
    // collapsed/expanded endpoints so the last frame cannot resize or hand off its shader.
    val settingsProgress = settingsAnimProgress.coerceIn(0f, 1f)

    // 黄金对称与共轴平行：右上角 50dp 设置按钮与主标题"我的"中心 Y 轴完全锁定在 56dp
    // 间距适度缩短紧凑，英文底边到主标题 4dp，主标题到底边 4dp，中心 Y 保持严密对齐
    val controlsTopFromStatusBar = 31.dp

    // 缓存大小统计
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            cacheSizeBytes = getCacheDirSize(context)
        }
    }

    // 相册选择图片启动器
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val file = File(context.filesDir, "custom_wallpaper.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                    withContext(Dispatchers.Main) {
                        onSelectWallpaper(WallpaperMode.CUSTOM, file.absolutePath)
                        Toast.makeText(context, "壁纸更换成功", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "读取壁纸失败: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val totalSongs = remember(playlists) { playlists.sumOf { it.songCount } }

    val scrollY = scrollState.value
    val maxScrollThreshold = with(density) { 56.dp.toPx() }
    val headerScrollFraction = (scrollY / maxScrollThreshold).coerceIn(0f, 1f)
    val englishAlpha = (1f - headerScrollFraction * 1.6f).coerceIn(0f, 1f)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val safeWidth = (maxWidth - systemBarsLeft - systemBarsRight).coerceAtLeast(0.dp)
        // 1. 顶部大标题收缩吸顶区（层级设为最底 0f，作为毛玻璃采样源，绝不悬浮盖在玻璃上）
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(
                    start = systemBarsLeft + 20.dp,
                    end = systemBarsRight + 20.dp,
                    top = systemBarsTop + 14.dp
                )
                .zIndex(0f)
                .layerBackdrop(headerBackdrop)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val englishAlpha = (1f - headerScrollFraction * 2.2f).coerceIn(0f, 1f)
                // 英文副标：高度 16dp
                Text(
                    text = "MY SPACE · PERSONALIZATION",
                    modifier = Modifier
                        .height(16.dp)
                        .graphicsLayer {
                            alpha = englishAlpha
                            translationY = -headerScrollFraction * 14.dp.toPx()
                        },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = AndroidAospLatinFontFamily
                )

                // 间距适度缩短：英文底边到主标题顶边 = 4.dp
                Spacer(Modifier.height(4.dp))

                // 主标题 44dp 高度容器：与右上角 50dp 设置按钮严格平行共轴（几何中心 Y = systemBarsTop + 56.dp）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val titleScale = lerp(1f, 0.65f, headerScrollFraction)
                    // 吸顶紧凑上移：向上滚动彻底贴紧状态栏下沿
                    val titleTranslationY = with(density) { lerp(0.dp, (-22).dp, headerScrollFraction).toPx() }
                    Text(
                        text = "我的",
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = titleScale
                                scaleY = titleScale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                translationY = titleTranslationY
                            },
                        style = MaterialTheme.typography.headlineLarge,
                        fontFamily = aospCjkFontFamily(),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // 间距适度缩短：主标题底边到中文副标顶边 = 4.dp
                Spacer(Modifier.height(4.dp))

                // 中文副标：滚动时向右避让并平滑上移至与缩小后的主标题水平并列
                val subProgX = (headerScrollFraction * 1.6f).coerceIn(0f, 1f)
                val subProgY = ((headerScrollFraction - 0.2f) / 0.8f).coerceIn(0f, 1f)
                val subTranslationX = with(density) { lerp(0.dp, 56.dp, subProgX).toPx() }
                val subTranslationY = with(density) { lerp(0.dp, (-48).dp, subProgY).toPx() }
                val subScale = lerp(1f, 0.9f, headerScrollFraction)
                Text(
                    text = "个性定制 · 让音乐更有质感",
                    modifier = Modifier.graphicsLayer {
                        translationX = subTranslationX
                        translationY = subTranslationY
                        scaleX = subScale
                        scaleY = subScale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1
                )
            }
        }

        val baseSettingsTop = systemBarsTop + controlsTopFromStatusBar
        // The old scroll fade started at ~57% opacity even before scrolling and composited the
        // entire merged surface into a rectangular layer. Keep the glass fully rendered while
        // placing it with the scroll offset; it naturally leaves the screen with the header.

        // 背景无色全屏触控层：展开时点击外部任意区域顺滑缩回收起（严禁黑色半透明遮罩）
        if (showSettingsPanel) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(55f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showSettingsPanel = false }
                    )
            )
        }

        // 右上角设置液态融合组：50dp 悬浮按钮 + 顺滑液态分裂卡片共处同一 LiquidGlassGroup
        // Keep the members in the same glass shader at both endpoints. The blend peaks only
        // while the panel is separating from the button, so coincident collapsed shapes stay small.
        val settingsSplitT = ((settingsProgress - 0.001f) / (0.999f - 0.001f))
            .coerceIn(0f, 1f)
        val settingsMergeFloor = 0.002f
        val settingsMergeAmount = settingsMergeFloor + (0.32f - settingsMergeFloor) *
            kotlin.math.sin(settingsSplitT * Math.PI.toFloat())
        val settingsGlassEffects = remember {
            val e: BackdropEffectScope.() -> Unit = { material(GlassMaterial.Regular) }
            e
        }
        val safePanelWidth = (safeWidth - 40.dp).coerceIn(50.dp, 360.dp)
        val safePanelHeight = (maxHeight - systemBarsTop - controlsTopFromStatusBar - 58.dp - systemBarsBottom - 40.dp).coerceIn(280.dp, 480.dp)
        val currentPanelWidth = lerp(50.dp, safePanelWidth, settingsProgress)
        val currentPanelHeight = lerp(50.dp, safePanelHeight, settingsProgress)
        val currentCorner = lerp(25.dp, 24.dp, settingsProgress)
        val currentTravelY = lerp(0.dp, 58.dp, settingsProgress)

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    end = systemBarsRight + 20.dp,
                    top = baseSettingsTop
                )
                .offset { IntOffset(0, -scrollY.roundToInt()) }
                .zIndex(62f)
        ) {
            LiquidGlassGroup(
                // Use the download button's Regular material while sampling only the wallpaper.
                // Including headerBackdrop brings its rectangular capture bounds into this panel.
                backdrop = backdrop,
                effects = settingsGlassEffects,
                merge = settingsMergeAmount,
                // Match the home glass controls: Liquify's default soft shadow and rim highlight
                // keep the Regular surface visible over a white wallpaper.
                shadow = { Shadow.Default },
                contentAlignment = Alignment.TopEnd
            ) {
                // ① 设置内容面板：展开时向下方液态拉伸分裂；折叠态完全不注册，杜绝未展开时在设置按钮底下暗藏控件导致按压双层轮廓
                if (settingsProgress > 0.001f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset {
                                IntOffset(
                                    0,
                                    currentTravelY.toPx().roundToInt()
                                )
                            }
                            .size(currentPanelWidth, currentPanelHeight)
                            .liquify(
                                shape = RoundedCornerShape(currentCorner),
                                material = GlassMaterial.Regular,
                                backdrop = backdrop,
                                shadow = null,
                                dragging = false,
                                stretching = false,
                                scaleOnPress = false,
                                interactiveHighlight = false
                            )
                            .clickable(
                                enabled = showSettingsPanel,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {} // 拦截内部点击
                            )
                            .padding(18.dp)
                    ) {
                        if (settingsProgress > 0.35f) {
                            val contentAlpha = ((settingsProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            Box(Modifier.fillMaxSize().alpha(contentAlpha)) {
                                SettingsPanelContent(
                                    cacheSizeBytes = cacheSizeBytes,
                                    onClearCache = {
                                        scope.launch(Dispatchers.IO) {
                                            clearCacheDir(context)
                                            cacheSizeBytes = getCacheDirSize(context)
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "缓存已清空", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenSourceClick = { showOpenSourceSheet = true },
                                    onDisclaimerClick = { showDisclaimerDialog = true },
                                    onClose = { showSettingsPanel = false },
                                    backdrop = backdrop
                                )
                            }
                        }
                    }
                }

                // ② 右上角 50dp 设置圆钮：严格锚定在原地（绝不瞬移跳跃！），原地旋转 90°，始终保持设置图标
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(50.dp)
                        .liquify(
                            shape = CircleShape,
                            material = GlassMaterial.Regular,
                            backdrop = backdrop,
                            shadow = null,
                            dragging = true,
                            stretching = false,
                            scaleOnPress = false,
                            interactiveHighlight = false,
                            consumesDrag = false
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showSettingsPanel = !showSettingsPanel }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = Color(0xFF1E1E22),
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                rotationZ = 90f * settingsProgress
                            }
                    )
                }
            }
        }

        // 2. 「我的」页面可滚动主体（由 scrollState 统筹滑动）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = systemBarsLeft + 20.dp,
                    end = systemBarsRight + 20.dp
                )
                .profileVerticalScroll(scrollState)
                .padding(
                    bottom = systemBarsBottom + 96.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶端占位：让出展开态标题的高度空间 (14 + 16 + 4 + 44 + 4 + 16 = 98dp)
            Spacer(Modifier.height(systemBarsTop + 98.dp))


            // ---------- 3. 外观主题模式卡片（跟随系统 / 浅色模式 / 深色模式） ----------
            ProfileGlassCard(
                cardKey = "profile_theme_card",
                glassTouchManager = glassTouchManager,
                backdrop = combinedBackdrop
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.Brightness4,
                        title = "外观主题模式",
                        subtitle = "跟随系统 · 浅色模式 · 深色模式"
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeModePill(
                            title = "跟随系统",
                            isSelected = themeMode == 0,
                            backdrop = combinedBackdrop,
                            onClick = { onSelectThemeMode(0) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModePill(
                            title = "浅色模式",
                            isSelected = themeMode == 1,
                            backdrop = combinedBackdrop,
                            onClick = { onSelectThemeMode(1) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModePill(
                            title = "深色模式",
                            isSelected = themeMode == 2,
                            backdrop = combinedBackdrop,
                            onClick = { onSelectThemeMode(2) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ---------- 3. 全局液态玻璃材质选择卡片（轻量紧凑行 + 右侧独立分裂液态玻璃胶囊按钮） ----------
            val splitProgress by animateFloatAsState(
                targetValue = if (isMaterialMenuExpanded) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 260f),
                label = "mat_split"
            )
            val chevronRotation by animateFloatAsState(
                targetValue = if (isMaterialMenuExpanded) 180f else 0f,
                animationSpec = tween(280, easing = FastOutSlowInEasing),
                label = "mat_chevron"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isMaterialMenuExpanded) 50f else glassTouchManager.getZIndex("profile_material_card", 1f))
            ) {
                // 卡片主体：固定紧凑高度，完全不随展开而向下伸展！
                ProfileGlassCard(
                    cardKey = "profile_material_card",
                    glassTouchManager = glassTouchManager,
                    backdrop = combinedBackdrop
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 左侧圆形图标
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF202024).copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = Color(0xFF1E1E22),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            // 中间标题与模式副标（平滑交叉淡化）
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "液态玻璃材质",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    fontFamily = aospCjkFontFamily(),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                AnimatedContent(
                                    targetState = glassMaterialMode.subtitle,
                                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) },
                                    label = "mat_sub_fade"
                                ) { sub ->
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontFamily = aospCjkFontFamily()
                                    )
                                }
                            }

                            // 右侧主材质胶囊按钮：常驻显示当前材质名称 + 向下箭头
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .zIndex(60f)
                                    .liquify(
                                        shape = Capsule(),
                                        material = glassMaterialMode.material,
                                        backdrop = combinedBackdrop,
                                        shadow = null,
                                        dragging = true,
                                        stretching = false,
                                        scaleOnPress = true,
                                        interactiveHighlight = false,
                                        consumesDrag = false
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { isMaterialMenuExpanded = !isMaterialMenuExpanded }
                                    )
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AnimatedContent(
                                        targetState = glassMaterialMode.title,
                                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) },
                                        label = "mat_title_fade"
                                    ) { title ->
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = Color(0xFF1E1E22),
                                            fontFamily = aospCjkFontFamily()
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "选择材质",
                                        tint = Color(0xFF1E1E22),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(chevronRotation)
                                    )
                                }
                            }
                        }

                        // 下方分裂展开的 3 个独立材质胶囊（顺次向下弹簧分裂延伸，位于右侧主按钮正下方）
                        if (splitProgress > 0.001f) {
                            val otherModes = remember(glassMaterialMode) {
                                GlassMaterialMode.entries.filter { it != glassMaterialMode }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 18.dp, top = 21.dp)
                                    .zIndex(70f)
                            ) {
                                otherModes.forEachIndexed { index, mode ->
                                    val itemProg = ((splitProgress - index * 0.10f) / (1f - index * 0.10f)).coerceIn(0f, 1f)
                                    val yOffset = with(density) { (40 * (index + 1)).dp.toPx() } * itemProg
                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(0, yOffset.roundToInt()) }
                                            .graphicsLayer {
                                                alpha = itemProg
                                                scaleX = lerp(0.7f, 1f, itemProg)
                                                scaleY = lerp(0.7f, 1f, itemProg)
                                            }
                                            .height(34.dp)
                                            .liquify(
                                                shape = Capsule(),
                                                material = mode.material,
                                                backdrop = combinedBackdrop,
                                                shadow = null,
                                                dragging = true,
                                                stretching = false,
                                                scaleOnPress = true,
                                                interactiveHighlight = false,
                                                consumesDrag = false
                                            )
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    onSelectGlassMaterial(mode)
                                                    isMaterialMenuExpanded = false
                                                }
                                            )
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            color = Color(0xFF1E1E22),
                                            fontFamily = aospCjkFontFamily()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- 4. 底部导航栏样式切换卡片（仅允许点击右侧开关切换） ----------
            ProfileGlassCard(
                cardKey = "profile_dock_card",
                glassTouchManager = glassTouchManager,
                backdrop = combinedBackdrop
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF202024).copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dock,
                            contentDescription = null,
                            tint = Color(0xFF1E1E22),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "经典贴底式导航栏",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            fontFamily = aospCjkFontFamily(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isClassicDock) "已开启：贴底展开收纳" else "已关闭：现代灵动悬浮岛",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = aospCjkFontFamily()
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    // 官方 Liquify 专属毛玻璃开关组件（已消除抖动锁死）
                    LiquidToggle(
                        selected = { isClassicDock },
                        onSelect = { onToggleDockStyle(it) },
                        backdrop = combinedBackdrop
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }

        // 开源名单 BottomSheet
        if (showOpenSourceSheet) {
            OpenSourceListSheet(onDismiss = { showOpenSourceSheet = false })
        }

        // 免责声明弹窗
        if (showDisclaimerDialog) {
            AlertDialog(
                onDismissRequest = { showDisclaimerDialog = false },
                title = {
                    Text(
                        text = "免责声明",
                        fontFamily = aospCjkFontFamily(),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "PocketTune 随听仅供技术学习、交互设计研究与交流使用。所有网络解析与媒体提取功能均在用户本机独立执行，不提供任何中心化内容存储或分发服务。请尊重原创音频创作者的合法版权。",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        fontFamily = aospCjkFontFamily()
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showDisclaimerDialog = false }) {
                        Text("知道了", fontFamily = aospCjkFontFamily())
                    }
                }
            )
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF1E1E22),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                fontFamily = aospCjkFontFamily(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily()
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ThemeModePill(
    title: String,
    isSelected: Boolean,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF1E1E22) else Color.Transparent,
        label = "theme_pill_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF1E1E22) else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "theme_pill_text"
    )
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .liquify(
                shape = RoundedCornerShape(12.dp),
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                shadow = null,
                dragging = false,
                stretching = false,
                scaleOnPress = true,
                interactiveHighlight = false
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            fontFamily = aospCjkFontFamily()
        )
    }
}

@Composable
private fun SettingsPanelContent(
    cacheSizeBytes: Long,
    onClearCache: () -> Unit,
    onOpenSourceClick: () -> Unit,
    onDisclaimerClick: () -> Unit,
    onClose: () -> Unit,
    backdrop: Backdrop
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .profileVerticalScroll(rememberProfileScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶部标题栏：设置 + 关闭按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = Color(0xFF1E1E22),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "设置与关于",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                fontFamily = aospCjkFontFamily(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF202024).copy(alpha = 0.08f))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = Color(0xFF1E1E22),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 临时缓存管理
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CleaningServices,
                contentDescription = null,
                tint = Color(0xFF1E1E22),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "临时缓存管理",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    fontFamily = aospCjkFontFamily(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "占用空间: ${formatFileSize(cacheSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily()
                )
            }
            LiquidButton(
                onClick = onClearCache,
                backdrop = backdrop,
                height = 34.dp,
                contentPadding = 12.dp
            ) {
                Text(
                    text = "清理",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = Color(0xFF1E1E22),
                    fontFamily = aospCjkFontFamily()
                )
            }
        }

        // 已采用开源项目名单
        AboutActionRow(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            title = "已采用开源项目名单",
            subtitle = "Liquify / AndroidLiquidGlass / kyant-shapes 等",
            onClick = onOpenSourceClick
        )

        // 检查更新
        AboutActionRow(
            icon = Icons.Default.Update,
            title = "检查更新",
            subtitle = "当前版本 (v1.00)",
            onClick = {
                Toast.makeText(context, "当前版本 v1.00", Toast.LENGTH_SHORT).show()
            }
        )

        // 免责声明
        AboutActionRow(
            icon = Icons.Default.Security,
            title = "免责声明",
            subtitle = "开源概念版技术交流与学习声明",
            onClick = onDisclaimerClick
        )

        // 关于随听说明卡片
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFF1E1E22),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "关于 PocketTune 随听 · v1.00",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    fontFamily = aospCjkFontFamily(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "基于 Liquify 物理折射与多层液态玻璃材质架构打造，赋予音乐界面流体般的通透与灵动生命力。",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceListSheet(
    onDismiss: () -> Unit
) {
    val openSourceProjects = remember {
        listOf(
            "Liquify v1.1.0（液态玻璃引擎）" to "作者：3bdul7akim · 协议：Apache License 2.0\n用途：底部悬浮/经典式导航栏、液态玻璃卡片与分裂组件\nhttps://github.com/3bdul7akim/liquify",
            "Kyant0/AndroidLiquidGlass（原作）" to "作者：Kyant (kyant0) · 协议：Apache License 2.0\n用途：Liquify 物理折射、高光、Backdrop 与液态融合底层原作\nhttps://github.com/Kyant0/AndroidLiquidGlass",
            "kyant-shapes（形状库）" to "作者：kyant0 · 协议：Apache License 2.0\n用途：液态玻璃胶囊与平滑超椭圆形状库\nhttps://github.com/kyant0/shapes",
            "Font Awesome Free 7.3.1" to "协议：CC BY 4.0 / SIL OFL 1.1 / MIT\n用途：导航栏耳机/用户图标、下载与歌单切换图标",
            "Lucide & Heroicons" to "协议：ISC License / MIT License\n用途：播放/暂停控制图标与高质感界面线条",
            "Morphicons" to "用途：播放↔暂停切换的物理弹簧形变动画参数",
            "Geource Sans 圆构黑体" to "用途：开屏页艺术标题字体（免费商用）",
            "Roboto & Noto Sans SC" to "协议：Apache 2.0 (Google)\n用途：全场景英数及中文文本渲染"
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "已采用开源项目名单",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "致敬每一位优秀的开源开发者与原创作者",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(openSourceProjects) { (title, desc) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * 通用液态玻璃卡片容器：
 * 设置 consumesDrag = false 与 tracksConsumedDrags = true，
 * 使得卡片在享受 liquid gel 弹簧拉伸/形变/拖拽反馈的同时，绝不截断外层页面的上下滑动！
 */
@Composable
private fun ProfileGlassCard(
    cardKey: String,
    glassTouchManager: GlassTouchLayerManager,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(glassTouchManager.getZIndex(cardKey, 1f))
            .trackGlassTouch(cardKey, glassTouchManager)
            .liquify(
                shape = RoundedCornerShape(20.dp),
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                shadow = null,
                dragging = true,
                stretching = true,
                scaleOnPress = true,
                interactiveHighlight = false,
                consumesDrag = false
            )
    ) {
        content()
    }
}

/**
 * 区域小标题（图标与背景全部采用优雅深炭黑）
 */
@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFF202024).copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF1E1E22),
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                fontFamily = aospCjkFontFamily(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily()
            )
        }
    }
}

/**
 * 统计胶囊
 */
@Composable
private fun StatPill(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = aospCjkFontFamily()
            )
        }
    }
}

/**
 * 壁纸预览小块（选中框与对勾全黑，右上角支持删除「✖」）
 */
@Composable
private fun WallpaperTile(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    previewContent: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF1E1E22) else Color.Transparent,
        label = "tile_border"
    )

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, borderColor, RoundedCornerShape(14.dp))
        ) {
            previewContent()

            // 选中对勾小标（全黑）
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(if (onDelete != null) Alignment.BottomEnd else Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E1E22)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            // 自定义壁纸右上角手动删除按钮「✖」
            if (onDelete != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDelete
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "删除自选壁纸",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isSelected) Color(0xFF1E1E22) else MaterialTheme.colorScheme.onSurface,
            fontFamily = aospCjkFontFamily(),
            maxLines = 1
        )
    }
}

@Composable
private fun CustomPickerPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.AddPhotoAlternate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * 展开下拉列表里的材质选项：使用各自真实的液态玻璃材质（Liquify）直接渲染，
 * 绝不使用人工假色色块，用户直接透视看到真实模糊与折射厚度。
 */
@Composable
private fun MaterialDropdownItem(
    mode: GlassMaterialMode,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .liquify(
                shape = RoundedCornerShape(12.dp),
                material = mode.material,
                backdrop = backdrop,
                shadow = null,
                dragging = false,
                stretching = false,
                scaleOnPress = true,
                interactiveHighlight = false
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = mode.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color(0xFF1E1E22),
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp
                ),
                color = Color(0xFF1E1E22).copy(alpha = 0.65f),
                fontFamily = aospCjkFontFamily(),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (mode.isRecommendedForLegacy && Build.VERSION.SDK_INT < 31) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .background(Color(0xFF1E1E22), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = "系统推荐",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF1E1E22).copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * 缓存文件大小辅助方法
 */
private fun getCacheDirSize(context: Context): Long {
    var size = 0L
    try {
        context.cacheDir.walkTopDown().forEach {
            if (it.isFile) size += it.length()
        }
    } catch (_: Exception) {}
    return size
}

private fun clearCacheDir(context: Context) {
    try {
        context.cacheDir.deleteRecursively()
        context.cacheDir.mkdirs()
    } catch (_: Exception) {}
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024f * 1024f))
        bytes >= 1024 -> String.format("%.1f KB", bytes / 1024f)
        else -> "$bytes B"
    }
}

/**
 * 无视口裁切的垂直滚动控制器
 */
@Composable
private fun rememberProfileScrollState(): ProfileScrollState = remember { ProfileScrollState() }

@Stable
private class ProfileScrollState {
    var value by mutableFloatStateOf(0f)
    var maxValue by mutableFloatStateOf(0f)

    val scrollableState = ScrollableState { delta ->
        val old = value
        val target = (value - delta).coerceIn(0f, maxValue)
        value = target
        -(target - old)
    }
}

private fun Modifier.profileVerticalScroll(state: ProfileScrollState): Modifier = this
    .scrollable(
        state = state.scrollableState,
        orientation = Orientation.Vertical,
        reverseDirection = false
    )
    .layout { measurable, constraints ->
        val childConstraints = constraints.copy(maxHeight = Constraints.Infinity)
        val placeable = measurable.measure(childConstraints)
        val containerHeight = placeable.height.coerceAtMost(constraints.maxHeight)
        state.maxValue = (placeable.height - containerHeight).coerceAtLeast(0).toFloat()
        layout(placeable.width, containerHeight) {
            val scroll = state.value.roundToInt().coerceIn(0, state.maxValue.roundToInt())
            placeable.placeRelativeWithLayer(0, -scroll) {
                clip = false
            }
        }
    }
