package com.pocket.tune

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.pocket.tune.ui.navigation.FloatingDockAndMusicCapsule
import com.pocket.tune.ui.navigation.ScrollTopHint
import com.pocket.tune.ui.navigation.rememberFloatingDockScrollMotion
import com.pocket.tune.ui.playlist.PlaylistDetailScreen
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.zIndex
import android.content.Context
import android.view.ContextThemeWrapper
import android.content.res.Configuration
import kotlin.math.roundToInt
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.CatalogTheme
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.catalog.ui.components.LiquidBottomTab
import com.hakim.liquify.catalog.ui.components.LiquidBottomTabs
import com.hakim.liquify.effects.blur
import com.hakim.liquify.effects.lens
import com.hakim.liquify.effects.tint
import com.hakim.liquify.effects.vibrancy
import com.hakim.liquify.group.LiquidGlassGroup
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.material.ProvideGlassMaterial
import com.hakim.liquify.shadow.Shadow
import com.pocket.tune.extract.LinkImporter
import com.pocket.tune.ui.profile.PlatformPickerDialog
import com.pocket.tune.ui.profile.PlatformPickerHost
import com.pocket.tune.ui.profile.ProfileHubScreen
import com.pocket.tune.ui.profile.profilePageColor
import com.pocket.tune.ui.profile.GlassMaterialMode
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.brandCoverGradient
import com.pocket.tune.ui.components.coverPlaceholderVariant
import com.pocket.tune.ui.home.HomePagerSection
import com.pocket.tune.ui.navigation.LocalDockOccupiedHeight
import com.pocket.tune.ui.navigation.LocalDockScrollMotion
import com.pocket.tune.ui.home.HomeHeaderControls
import com.pocket.tune.ui.home.HomeScrollNavigation
import com.pocket.tune.ui.home.HomeSearchSource
import com.pocket.tune.ui.home.HomeSearchState
import com.pocket.tune.ui.home.SongLocation
import com.pocket.tune.ui.home.atTapPosition
import com.pocket.tune.ui.home.discoverySourceFor
import com.pocket.tune.ui.home.positionDiscovery
import com.pocket.tune.ui.home.sameHomeLogin
import com.pocket.tune.ui.home.LocalProfileBackdropCoordinator
import com.pocket.tune.ui.home.LocalProfileScrollController
import com.pocket.tune.ui.home.ProfileBackdropCoordinator
import com.pocket.tune.ui.home.ProfileScrollTopController
import com.pocket.tune.ui.home.QQForYouHeroSection
import com.pocket.tune.ui.home.computeQQHeroCardHeight
import com.pocket.tune.ui.home.isHomeListAtTop
import com.pocket.tune.ui.home.keepHeaderForPlayingJump
import com.pocket.tune.ui.home.RadioMode
import com.pocket.tune.ui.home.rememberCloudHomeState
import com.pocket.tune.ui.home.rememberQQForYouState
import com.pocket.tune.ui.home.songReturnHighlight
import androidx.compose.ui.platform.LocalConfiguration
import com.pocket.tune.ui.profile.toAccountProfile
import com.pocket.tune.ui.home.homePageFor
import com.pocket.tune.ui.home.rememberRadioCardPreview
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.SongSearchProgress
import com.pocket.tune.ui.components.rememberScreenCornerRadiusDp
import com.pocket.tune.ui.components.rememberGlassTouchLayerManager
import com.pocket.tune.ui.components.trackGlassTouch
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.AndroidAospLatinFontFamily
import com.pocket.tune.ui.theme.pocketTuneAccentColor
import com.pocket.tune.ui.theme.PocketTuneTheme
import com.pocket.tune.ui.edit.SongEditScreen
import com.pocket.tune.ui.player.PlayerScreen
import com.pocket.tune.ui.player.PlayerAmbientBackdrop
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.homeFlowKind
import com.pocket.tune.data.AppIconManager
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.db.Song
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    /**
     * 屏幕/配置变化版本号。
     *
     * MainActivity 声明了 configChanges（旋转不重建 Activity），副作用是：
     * 下面 LocalConfiguration provides displayContext.resources.configuration 里的
     * configuration 是 remember 缓存的一份快照，不重建就永远是旧的 —— 旋转后
     * config.orientation 不会变，播放页判不出已经横屏。
     *
     * 所以把 configuration 的 remember key 挂上这个版本号：
     * onConfigurationChanged 一来自增，Compose 就重取一份新的 configuration。
     */
    private val configVersion = mutableIntStateOf(0)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configVersion.intValue++
        refreshIslandFrontCamera()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshIslandFrontCamera()
    }

    private fun refreshIslandFrontCamera() {
        val store = (application as? PocketTuneApp)?.musicIslandStore ?: return
        val detected = com.pocket.tune.island.MusicIslandCameraDetector.detect(
            this, window?.decorView, window?.decorView?.rootWindowInsets
        ) ?: return
        store.applyDetectedCamera(detected)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshIslandFrontCamera()
        window?.decorView?.post { refreshIslandFrontCamera() }
        val showLaunch = savedInstanceState == null && intent.getBooleanExtra(EXTRA_HOME_LAUNCH, false)
        val suppliedBars = if (intent.hasExtra(EXTRA_SYSTEM_BAR_TOP_DP)) {
            SystemBarInsetsDp(
                top = intent.getFloatExtra(EXTRA_SYSTEM_BAR_TOP_DP, 0f).dp,
                bottom = intent.getFloatExtra(EXTRA_SYSTEM_BAR_BOTTOM_DP, 0f).dp,
                left = intent.getFloatExtra(EXTRA_SYSTEM_BAR_LEFT_DP, 0f).dp,
                right = intent.getFloatExtra(EXTRA_SYSTEM_BAR_RIGHT_DP, 0f).dp
            )
        } else null
        setContent {
            // 用户 2026-10-31：崩溃报告优先门 —— 上一次闪退的堆栈还没读走时，**只渲染报告卡、
            // 完全不组合首页**。这样即使是组合期（启动即崩）的错误，也能稳定把堆栈带出来：
            // 卡片里一键复制发给开发者，「关闭」后才进正常界面。
            val gateCrashText = remember { readLastCrash(this) }
            var showCrashGate by remember { mutableStateOf(gateCrashText != null) }
            if (showCrashGate && gateCrashText != null) {
                PocketTuneTheme {
                    CrashReportDialog(
                        text = gateCrashText,
                        onDismiss = { clearLastCrash(this); showCrashGate = false }
                    )
                }
                return@setContent
            }
            HomeLaunchHost(
                showSplash = showLaunch && gateCrashText == null,
                suppliedBars = suppliedBars,
                onExit = { finish() }
            ) { bars -> MainContent(bars) }
        }
    }

    @Composable
    private fun MainContent(launchSystemBars: SystemBarInsetsDp?) {
            // 用 rememberSaveable（2026-10-18 修）：点横屏播放会 requestedOrientation 切横屏。
            // Manifest 现在声明了 configChanges，正常不会重建；但进程被回收、分屏、
            // 深色模式切换等仍可能重建 Activity —— 用 remember 的话 playerOpen 归 false，
            // 用户会掉回横屏首页。存起来，重建后直接回到播放页。
            var playerOpen by rememberSaveable { mutableStateOf(false) }
            // 用户 2026-10-30（本轮）：首页封面轨"正中那张默认封面"的款号。
            // 提到 Activity 这一层，是因为三处都要用它：首页封面轨（自己报上来的）、
            // 底部导航圆盘（跟着轨道换款）、播放页（封面墙正中 + 氛围背景取色）。
            var selectedDefaultCover by remember { mutableIntStateOf(0) }
            // 用户 2026-10-30（第十四轮）：进出播放页只允许"淡淡的淡入淡出"，不许有任何位移，
            // 也不许控件整块"啪"一下冒出来。照搬「云端每日推荐」那套（HomePagerSection 的
            // DiscoverFocusPanel：进 260ms / 出 180ms、曲线 FastOutSlowIn、动作只有 alpha）。
            // 这里拆成三条互相独立的时间线，谁都不干活的时候就是 0 或 1：
            //   homeUiAlpha      —— 首页那层 UI（背景除外）。进播放页：立刻淡淡消失。
            //   playerBgAlpha    —— 播放页自己的背景层。只在"两处档位不同"时才看得出交叉淡入；
            //                       同档时它和首页根层那张像素重合，淡入淡出等于没动。
            //   playerTransition —— 播放页 UI（封面、控件）。等首页消失后才开始淡淡出现；
            //                       退场时它先淡淡消失，然后首页 UI 再出现。
            val playerTransition = remember { Animatable(if (playerOpen) 1f else 0f) }
            val homeUiAlpha = remember { Animatable(if (playerOpen) 0f else 1f) }
            val playerBgAlpha = remember { Animatable(if (playerOpen) 1f else 0f) }
            val scope = rememberCoroutineScope()
            var activeSourceSpec by remember { mutableStateOf<ContainerSourceSpec?>(null) }
            var bottomBadgeBounds by remember { mutableStateOf<Rect?>(null) }
            var editingSongId by remember { mutableStateOf<Long?>(null) }
            var activeEditSongId by remember { mutableStateOf<Long?>(null) }
            val editSongAlpha = remember { Animatable(0f) }
            LaunchedEffect(editingSongId) {
                if (editingSongId != null) {
                    activeEditSongId = editingSongId
                    editSongAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                }
            }
            val closeEditSongAction: () -> Unit = {
                scope.launch {
                    editSongAlpha.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    editingSongId = null
                    activeEditSongId = null
                }
            }
            var selectedPlaylistDetailId by remember { mutableStateOf<Long?>(null) }
            var isPlayerClosing by remember { mutableStateOf(false) }
            // Mount the expensive player only after the still-rotating home has faded.
            // Composing it on the tap frame used to block the home animation thread.
            var playerContentMounted by remember { mutableStateOf(playerOpen) }

            // 获取仓库，用于歌单列表观察
            val context = LocalContext.current
            val app = context.applicationContext as? PocketTuneApp
            // 首页背景的采样层与它需要的播放状态提到这一层：背景必须画在
            // "首页 UI 淡出"图层之外（见下面 HomeFlowBackground 的注释），而首页玻璃
            // 仍然采样这同一个 contentBackdrop，折射效果不变。
            val homeContentBackdrop = rememberLayerBackdrop()
            val rootHomePlayerState = app?.musicPlayer?.uiState
                ?.collectAsStateWithLifecycle()?.value ?: PlayerUiState()
            val repo = app?.repository
            // 首帧不能用 emptyList() 占位：Room 的第一份数据还在路上，首页会先画一张
            // 「还没有歌单」的空卡，等数据到了再换成真列表 —— 用户看到的就是"闪一下"。
            // 这里用 null 表示"还没读到"，列表区在读到之前什么都不画。
            // 用户 2026-10-23：只"不画"还是能看出来没加载好，所以仓库在 Application 启动时
            // 就预取了一份快照（闪屏那 1.4 秒里已经查完），首帧直接拿它当初始值。
            // Keep Room collectors attached through player and UI updates. The repository
            // constructs mapped flows, so calling observe* on every recomposition restarts them.
            val playlistsFlow = remember(repo) { repo?.observeAllPlaylists() }
            val playlistsOrNull: List<PlaylistWithCount>? = playlistsFlow
                ?.collectAsStateWithLifecycle(initialValue = repo?.cachedPlaylists())?.value
            val playlists: List<PlaylistWithCount> = playlistsOrNull.orEmpty()
            val libraryLoaded = playlistsOrNull != null
            // 首页「为你推荐」用的本地曲库快照。Room 的流只在入库/删除时发新值，
            // 滚动期间不会重建这张列表。
            val songsFlow = remember(repo) { repo?.observeAllSongs() }
            val allSongs: List<Song> = songsFlow
                ?.collectAsStateWithLifecycle(initialValue = emptyList())?.value
                ?: emptyList()
            val hasPlayableMusic by androidx.compose.runtime.rememberUpdatedState(
                rootHomePlayerState.hasQueue && (
                    (rootHomePlayerState.songId != null &&
                        rootHomePlayerState.songId != 0L &&
                        rootHomePlayerState.songId != -1L) ||
                        rootHomePlayerState.queueCovers.isNotEmpty()
                )
            )

            val openPlayerAction: (ContainerSourceSpec) -> Unit = remember {
                { spec ->
                    // 默认封面且当前没有加载任何音乐（空队列）时，禁止从首页毛玻璃卡片、右侧封面或底栏圆盘进入播放页；
                    // 只要当前有音乐（即使该歌曲没有真实封面、展示的是默认封面），均正常允许进入。
                    if (!hasPlayableMusic &&
                        (spec.sourceId == "glass_card" || spec.sourceId == "cover_1" || spec.sourceId == "bottom_badge")
                    ) {
                        return@remember
                    }
                    if (!playerOpen) {
                        activeSourceSpec = spec
                        playerOpen = true
                        isPlayerClosing = false
                        scope.launch {
                            // 1. 首页 UI 46ms 爽快淡出（与退出时播放页 UI 46ms 消失完全一致）：
                            launch {
                                homeUiAlpha.animateTo(0f, tween(46, easing = FastOutSlowInEasing))
                                withFrameNanos { }
                                playerContentMounted = true
                            }
                            playerBgAlpha.snapTo(0f)
                            playerTransition.snapTo(0f)
                            // 2. 真空期：154ms 纯苹果流光背景（46ms ~ 200ms）
                            delay(200)
                            // 3. 进入播放页 UI 与背景同时同频启动（100% 完整镜像版，完全对齐退出动画）：
                            //    - 首页苹果 -> 绚丽：660ms 交叉淡入淡出
                            //    - 播放页 UI（5张唱片/控件）：420ms 从 0.00% 极轻柔浮现
                            //    620ms (200+420ms) 唱片封面到达 100% 的一瞬间，绚丽流光刚好到达 90.22%，底层苹果流光还剩 9.78%
                            //    860ms (200+660ms) 绚丽流光彻底到达 100%
                            launch { playerBgAlpha.animateTo(1f, tween(660, easing = FastOutSlowInEasing)) }
                            launch { playerTransition.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                        }
                    }
                }
            }

            val closePlayerAction: () -> Unit = remember {
                {
                    isPlayerClosing = true
                    scope.launch {
                        // ① 播放页 UI（封面/控件）100ms 淡出；背景此刻**还停在绚丽**。
                        //    （旧的 120/400/260/520 三段时间线已被下面的定稿替换。）
                        launch { playerTransition.animateTo(0f, tween(100, easing = FastOutSlowInEasing)) }
                        // 用户 2026-10-30（第五十一轮定稿）：退场必须是「绚丽 → 苹果」的交叉淡入淡出，
                        // 而且**卡住一个点**：首页那两个音乐封面走到 100% 的那一刻，苹果流光刚好到 90%。
                        //
                        // 时间线（根层两层背景：下面 HomeFlowBackground 恒为苹果，上面 PlayerFlowBackground
                        // 的 alpha = playerBgAlpha）：
                        //   0 → 200ms    只有绚丽（播放页 UI 已在 100ms 内消失，苹果被不透明绚丽完全盖住）
                        //   200ms 起     绚丽 1 → 0 淡出（tween(660)），底下的苹果等比例显出来
                        //   200 → 620ms  首页 UI 淡入（tween(420)）：620ms 时封面 100%
                        //   620ms 那一刻  绚丽还剩 9.8% → 苹果已显出 90.2%（正好卡在用户要的那个点）
                        //   860ms        绚丽彻底淡走、苹果 100%
                        //   860ms 之后   卸载播放页（那时 playerBgAlpha 已是 0，不会有跳变）
                        //
                        // 660 这个数是反解出来的：封面 100% 在 (620-200)=420ms 处，要求那时
                        // FastOutSlowIn 的进度为 0.90 → 需要完整时长 420/0.6331 ≈ 663ms，取 660。
                        delay(200)
                        launch { playerBgAlpha.animateTo(0f, tween(660, easing = FastOutSlowInEasing)) }
                        launch { homeUiAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                        delay(660)
                        playerOpen = false
                        playerContentMounted = false
                        activeSourceSpec = null
                    }
                }
            }

            val prefs = remember { context.getSharedPreferences("pocket_tune", Context.MODE_PRIVATE) }
            var appearance by remember { mutableStateOf(AppAppearanceSettings.load(prefs)) }
            val updateAppearance: (AppAppearanceSettings) -> Unit = { updated ->
                val previous = appearance
                appearance = updated
                updated.save(prefs)
                app?.let { application ->
                    scope.launch {
                        if (previous.themeMode != updated.themeMode) application.settingsStore.setThemeMode(updated.themeMode)
                        if (previous.glassMaterialMode != updated.glassMaterialMode) application.settingsStore.setGlassMaterialMode(updated.glassMaterialMode)
                        if (previous.dockStyle != updated.dockStyle) application.settingsStore.setDockStyle(updated.dockStyle)
                        if (previous.appIconStyle != updated.appIconStyle) AppIconManager.apply(application, updated.appIconStyle)
                    }
                }
            }
            val isSystemDark = isSystemInDarkTheme()
            val isDark = when (appearance.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemDark
            }
            // key 里带上 configVersion：旋转/配置变化后重新取一份 configuration，
            // 否则 LocalConfiguration 会一直是创建时那份快照（config.orientation 不更新）。
            val configTick = configVersion.intValue
            val displayContext = remember(context, appearance.languageTag, configTick) {
                localizedContext(context, appearance.languageTag)
            }
            val baseDensity = LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                LocalContext provides displayContext,
                LocalConfiguration provides displayContext.resources.configuration,
                LocalDensity provides Density(
                    baseDensity.density,
                    baseDensity.fontScale * if (appearance.customTextScaleEnabled) appearance.textScale else 1f
                ),
            ) {
            PocketTuneTheme(
                darkTheme = isDark,
                themeColorIndex = appearance.themeColorIndex,
                customThemeColors = appearance.customThemeColors,
                colorStyle = appearance.colorStyle,
                pureBlack = appearance.pureBlack,
                fontFamilyMode = appearance.fontFamily
            ) {
                CatalogTheme(dark = isDark, materialScheme = MaterialTheme.colorScheme) {
                    val currentGlassMaterialMode = GlassMaterialMode.fromValue(appearance.glassMaterialMode)
                    val solidCardSurfaceTint = if (LocalCatalogColors.current.isLight) {
                        MaterialTheme.colorScheme.surfaceBright
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val targetMaterial = if (currentGlassMaterialMode == GlassMaterialMode.FLCLASH_CARD) {
                        currentGlassMaterialMode.material.copy(tint = solidCardSurfaceTint)
                    } else {
                        currentGlassMaterialMode.material
                    }
                    val uiGlassPresence by animateFloatAsState(
                        targetValue = if (currentGlassMaterialMode != GlassMaterialMode.FLCLASH_CARD) 1f else 0f,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "ui_glass_presence"
                    )
                    val animBlurRadius by animateDpAsState(
                        targetValue = targetMaterial.blurRadius,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "glass_blur"
                    )
                    val animRefractionHeight by animateDpAsState(
                        targetValue = targetMaterial.refractionHeight,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "glass_refract_h"
                    )
                    val animRefractionAmount by animateDpAsState(
                        targetValue = targetMaterial.refractionAmount,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "glass_refract_a"
                    )
                    val animSaturation by animateFloatAsState(
                        targetValue = targetMaterial.saturation,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "glass_saturation"
                    )
                    val animTint by animateColorAsState(
                        targetValue = if (targetMaterial.tint.isSpecified) targetMaterial.tint else solidCardSurfaceTint.copy(alpha = 0f),
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        label = "glass_tint"
                    )

                    val animatedMaterial = remember(targetMaterial, animBlurRadius, animRefractionHeight, animRefractionAmount, animSaturation, animTint) {
                        targetMaterial.copy(
                            blurRadius = animBlurRadius,
                            refractionHeight = animRefractionHeight,
                            refractionAmount = animRefractionAmount,
                            saturation = animSaturation,
                            depthEffect = targetMaterial.depthEffect || animRefractionAmount > 0.25.dp,
                            tint = if (animTint.alpha <= 0.001f && !targetMaterial.tint.isSpecified) Color.Unspecified else animTint
                        )
                    }

                    androidx.compose.runtime.CompositionLocalProvider(
                        com.pocket.tune.ui.profile.LocalUIGlassPresence provides uiGlassPresence
                    ) {
                    ProvideGlassMaterial(animatedMaterial) {
                        var homeScrolling by remember { mutableStateOf(false) }
                        var tabTransitioning by remember { mutableStateOf(false) }
                        var stylePickerOpaque by remember { mutableStateOf(false) }
                        var liveAppleFlowBottomLuma by remember { mutableFloatStateOf(-1f) }
                        val homeUiHidden by remember {
                            derivedStateOf {
                                homeUiAlpha.value <= 0.001f || selectedPlaylistDetailId != null ||
                                    (activeEditSongId != null && editSongAlpha.value >= 0.999f)
                            }
                        }
                        // 首页常驻组合：首次组合时固定系统栏高度，进播放器/退出都不重建、
                        // 不重读高度 → 悬浮导航栏位置永远不变（只有切换经典样式/长按拖动才动）。
                        // 播放器/编辑页/歌单详情页只是全屏盖在首页上面，关闭时原样露出首页。
                        Box(Modifier.fillMaxSize()) {
                            // 首页背景层常驻在最底下、不参与"进入播放页"的淡出：
                            // 用户 2026-10-30 要求「点进播放页的一瞬间所有 UI 都消失，然后播放页
                            // 的 UI 再淡入」，而背景要单独做交叉淡入淡出。所以背景画在这一层，
                            // 淡出只作用在它上面那层（首页 UI）。
                            // 两层背景一起被录进 homeContentBackdrop：首页与播放页的所有玻璃
                            // 都折射这一份（播放页那层搬上来之后，玻璃采样不能少掉它）。
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .layerBackdrop(
                                        homeContentBackdrop,
                                        captureEnabled = { !stylePickerOpaque },
                                        reuseRecordedLayer = true
                                    )
                            ) {
                                androidx.compose.runtime.CompositionLocalProvider(
                                    com.pocket.tune.ui.player.flow.LocalFlowBottomLumaSink provides { luma ->
                                        liveAppleFlowBottomLuma = luma
                                    }
                                ) {
                                    HomeFlowBackground(
                                        appearance = appearance,
                                        state = rootHomePlayerState,
                                        // 用户 2026-10-30：首页流光在没歌时也按当前默认封面款式渲染。
                                        defaultCoverVariant = selectedDefaultCover,
                                        paused = { homeScrolling || tabTransitioning || (playerOpen && !isPlayerClosing) },
                                        appleFrameIntervalMs = 55L,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                // 用户 2026-10-30（第十六轮）：进出播放页的"背景交叉淡入淡出"必须由
                                // **同一个地方**驱动。以前播放页的背景画在播放页自己那层里，退场时
                                // 那层跟着页面一起卸载，就变成"绚丽啪一下消失、直接露出苹果"。
                                // 现在把播放页那档背景也画在根层：alpha 直接读 playerBgAlpha，
                                // 进也它、出也它，和进场用的完全是同一条路径。
                                // 只在播放页存在期间组合：退场动画走完（playerOpen 才置 false）时
                                // playerBgAlpha 已经是 0，所以不会有"图层消失"的跳变；而平时待在首页
                                // 时不必为这层全屏流光（模糊 + 大色斑）白烧帧。
                                if (playerOpen && playerContentMounted) {
                                    PlayerFlowBackground(
                                        appearance = appearance,
                                        state = rootHomePlayerState,
                                        alpha = { playerBgAlpha.value },
                                        // 用户 2026-10-30：没播音乐时根层流光也按默认封面款式渲染。
                                        defaultCoverVariant = selectedDefaultCover,
                                        paused = stylePickerOpaque,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    // Closing keeps the player composed for its background fade. Put
                                    // the reappearing home controls above that fading player so a tap
                                    // on the dock cannot land on an invisible playback control.
                                    .zIndex(if (playerOpen && isPlayerClosing) 1f else 0f)
                                    .graphicsLayer {
                                        // 只有首页 UI 跟着淡出（150ms 走完、纯 alpha）。背景留在底层，
                                        // 等播放页背景升到不透明后才被完全盖住，中间不闪底色。
                                        val editFade = if (activeEditSongId != null) (1f - editSongAlpha.value).coerceIn(0f, 1f) else 1f
                                        alpha = homeUiAlpha.value * editFade
                                    }
                            ) {
                                MainHome(
                                    contentBackdrop = homeContentBackdrop,
                                    // 用户 2026-10-30（本轮）：首页封面轨"正中那张默认封面"的款号
                                    // 提到这一层，播放页进场时要用同一个款号（封面墙正中 + 背景取色）。
                                    defaultCoverVariant = selectedDefaultCover,
                                    // 用户 2026-11-02：播放页开着时，首页封面轨的上报不再采纳。
                                    // 首页常驻组合（只是被播放页盖住），队列到位时它的上报效应会
                                    // 重新发款号 —— 那不该顶掉播放页会话里用户拨出来的款号
                                    // （根层流光背景与底栏徽章跟着一起跳变）。关掉播放页后照常采纳。
                                    onDefaultCoverChanged = { if (!playerOpen) selectedDefaultCover = it },
                                    previewSystemBarsTop = launchSystemBars?.top,
                                    previewSystemBarsBottom = launchSystemBars?.bottom,
                                    previewSystemBarsLeft = launchSystemBars?.left,
                                    previewSystemBarsRight = launchSystemBars?.right,
                                    onOpenPlayer = openPlayerAction,
                                    onBottomBadgeBoundsChanged = { bottomBadgeBounds = it },
                                    isPlayerActive = playerOpen,
                                    isHomeHidden = homeUiHidden,
                                    activeSourceSpec = activeSourceSpec,
                                    transitionProgress = 0f,
                                    playlists = playlists,
                                    libraryLoaded = libraryLoaded,
                                    songs = allSongs,
                                    appearance = appearance,
                                    onUpdateAppearance = updateAppearance,
                                    onOpenPlaylistDetail = { plId ->
                                        selectedPlaylistDetailId = plId
                                    },
                                    onOpenEditSong = { editingSongId = it },
                                    onHomeScrollActiveChanged = { homeScrolling = it },
                                    onTabTransitioningChanged = { tabTransitioning = it },
                                    liveAppleFlowBottomLuma = liveAppleFlowBottomLuma
                                )
                            }
                            when {
                                selectedPlaylistDetailId != null -> Box(
                                    Modifier.fillMaxSize().graphicsLayer {
                                        alpha = if (activeEditSongId != null) (1f - editSongAlpha.value).coerceIn(0f, 1f) else 1f
                                    }
                                ) {
                                    PlaylistDetailScreen(
                                        playlistId = requireNotNull(selectedPlaylistDetailId),
                                        systemBarsTop = launchSystemBars?.top ?: 24.dp,
                                        systemBarsBottom = launchSystemBars?.bottom ?: 24.dp,
                                        onBack = { selectedPlaylistDetailId = null },
                                        onPlaySong = { songs, initialIndex ->
                                            app?.musicPlayer?.playQueue(songs, initialIndex, requireNotNull(selectedPlaylistDetailId))
                                            openPlayerAction(ContainerSourceSpec.fallback(1080f, 2400f, 2.75f))
                                            selectedPlaylistDetailId = null
                                        },
                                        onOpenEditSong = { editingSongId = it }
                                    )
                                }
                                playerOpen && playerContentMounted -> Box(
                                    Modifier.fillMaxSize().pointerInput(isPlayerClosing) {
                                        if (isPlayerClosing) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    PlayerScreen(
                                        appearance = appearance,
                                        onClose = closePlayerAction,
                                        onOpenEdit = { editingSongId = it },
                                        transitionProgress = 1f,
                                        entranceProgress = playerTransition.value,
                                        backgroundProgress = playerBgAlpha.value,
                                        // 用户 2026-10-30（本轮）：把首页封面轨"正中那张默认封面"的款号
                                        // 带进播放页 —— 空库时播放页封面墙正中间、氛围背景取色都用它，
                                        // 否则首页拨到蜜桃、进播放页还是蓝青那张（用户："这里也应该是
                                        // 纯蓝色的那一个 / 背景没有取色"）。
                                        defaultCoverVariant = selectedDefaultCover,
                                        onDefaultCoverChanged = { selectedDefaultCover = it },
                                        sourceSpec = activeSourceSpec,
                                        bottomBadgeBounds = bottomBadgeBounds,
                                        isClosing = isPlayerClosing,
                                        homeContentBackdrop = homeContentBackdrop,
                                        onStylePickerOpaqueChanged = { stylePickerOpaque = it }
                                    )
                                }
                            }
                            }
                            // 2026-11-08 用户：弹窗消失修复。PocketToast.Host() 此前从未被挂载，
                            // 所有 makeText().show() 只发进无消费者的 SharedFlow，全站
                            // （含为你推荐点歌的「正在加载播放…/音频失败」）一律不见。
                            // 这里挂到根层，首页/播放页/我的页全部能收到。
                            com.pocket.tune.ui.components.PocketToast.Host()
                            if (activeEditSongId != null) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .zIndex(500f)
                                        .graphicsLayer { alpha = editSongAlpha.value }
                                ) {
                                    SongEditScreen(
                                        songId = requireNotNull(activeEditSongId),
                                        contentBackdrop = homeContentBackdrop,
                                        onBack = closeEditSongAction
                                    )
                                }
                            }
                        }
                    }
                    } // 结束 CompositionLocalProvider(LocalUIGlassPresence)
                }
            }
        }
}

private fun localizedContext(context: Context, languageTag: String?): Context {
    if (languageTag.isNullOrBlank()) return context
    val locale = runCatching { Locale.forLanguageTag(languageTag) }.getOrNull() ?: return context
    val configuration = runCatching {
        Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }.getOrNull() ?: return context

    // 2026-10-22：切到非中文语言后回首页闪退。根因是这里原先返回
    // `createConfigurationContext(...)` —— 那是一个 ContextImpl，不是 Activity。
    // 它一旦被 CompositionLocalProvider 顶替成 LocalContext，整个首页拿到的都是它：
    // 任何一次 startActivity（没有 NEW_TASK 就直接抛 AndroidRuntimeException）、
    // 主题属性读取、以及对 Activity 的隐式查找都会走错分支。
    // ContextThemeWrapper 的 base 仍是原 Activity，只是换了一套 resources，
    // 行为与 Activity 一致，不会再有这类崩溃。
    // 万一某厂商 ROM 在 applyOverrideConfiguration 上抛异常，再退回旧实现，绝不阻断启动。
    return runCatching {
        ContextThemeWrapper(context, context.applicationInfo.theme).apply {
            applyOverrideConfiguration(configuration)
        }
    }.getOrNull()
        ?: runCatching { context.createConfigurationContext(configuration) }.getOrNull()
        ?: context
}

// 首页大标题吸顶收到底时的缩放比例（副标避让距离也按这个比例算标题的收缩宽度）。
private const val CollapsedTitleScale = 0.65f

/** 首页左上角电台区（152dp 玻璃卡 + 封面轨道）的高度，列表首项按它留位。 */
private val HomeHeaderHeight = 152.dp

/**
 * 首页 / 我的页共享的背景层：页面底色 + FlClash 风格流光（苹果流光 / 绚丽歌词 / 原有背景）。
 *
 * 用户 2026-10-30 的要求：点进音乐播放页时「所有 UI 一瞬间消失，然后播放页的 UI 再淡入」，
 * 背景要单独做淡入淡出。所以这层必须画在 MainActivity 根上、在"首页 UI 淡出"图层之外：
 *   ① 首页 UI 淡出（0→35%）
 *   ② 播放页背景从 0 升到 1，盖住留在底下的首页背景（15%→50%）
 *   ③ 播放页 UI 淡入（50%→100%）
 * 退出时按 ③②① 倒放，全程不会露出页面底色。
 *
 * 它同时被捕获进 [contentBackdrop]，首页所有液态玻璃（卡片、导航栏、列表行…）都折射它。
 */
@Composable
private fun HomeFlowBackground(
    appearance: AppAppearanceSettings,
    state: PlayerUiState,
    defaultCoverVariant: Int = -1,
    // Read scroll start/stop only in the animated background, not in the app root.
    paused: () -> Boolean = { false },
    appleFrameIntervalMs: Long = 32L,
    modifier: Modifier = Modifier
) {
    // 用户 2026-10-30 定的四档顺序（存档编号 → 画面）：
    //   0 原版纯色   = 只有主题页面底色，什么都不画
    //   1 静止背景   = 和播放器页面同一张「封面高斯模糊铺满」
    //   2 苹果流光 / 3 绚丽歌词 = Halcyon 流光
    // 播放器页面只有 1/2/3 那三档（没有纯色）；两页种类相同时像素完全重合，
    // 进出播放页看不出背景在动，不同时才做交叉淡入淡出。
    // 用户 2026-10-30：默认音乐封面下首页与我的页面背景依旧保持默认纯色，
    // 只有放音乐时才会根据选中的背景样式（静止背景/苹果流光/绚丽歌词）改变背景。
    // 只要有真实音乐在队列中且有封面（无论播放中还是暂停中），背景均保持所选样式（静止/流光/歌词），
    // 只有在空库/默认占位封面时才使用原版纯色背景；暂停时绝不跳回纯色。
    val hasRealMusic = state.hasQueue && state.songId != null && state.songId != 0L && state.songId != -1L && state.queueCovers.isNotEmpty()
    val homeKind = if (hasRealMusic) homeFlowKind(appearance.flowHomeStyle) else HomeFlowKindSolid
    var currentKind by remember { mutableStateOf(homeKind) }
    var previousKind by remember { mutableStateOf<Int?>(null) }
    var previousState by remember { mutableStateOf(state) }
    var lastMusicState by remember { mutableStateOf(state) }
    if (hasRealMusic) lastMusicState = state
    val swapFade = remember { Animatable(1f) }
    val backgroundContext = LocalContext.current.applicationContext
    fun isFlow(kind: Int) = kind == 1 || kind == 2

    LaunchedEffect(homeKind) {
        if (homeKind == currentKind) return@LaunchedEffect
        val wasFlow = isFlow(currentKind)
        val isNowFlow = isFlow(homeKind)
        if (wasFlow && isNowFlow) {
            // 苹果流光 (1) 与 绚丽歌词 (2) 共用同一个 FlowBackdrop 底层，
            // 内部已自带 700ms 丝滑 crossfade，直接更新样式参数即可，
            // 绝不销毁节点，杜绝流光互切瞬间闪白！
            currentKind = homeKind
            return@LaunchedEffect
        }
        // Keep the existing background visible until the static blurred artwork is ready.
        if (homeKind == HomeFlowKindStatic) {
            state.artworkPath?.takeIf { it.isNotBlank() }?.let {
                com.pocket.tune.ui.player.BackdropBlurCache.loadBlurred(backgroundContext, it)
            }
        }
        previousState = if (isFlow(currentKind) || currentKind == HomeFlowKindStatic) lastMusicState else state
        previousKind = currentKind
        currentKind = homeKind
        swapFade.snapTo(0f)
        swapFade.animateTo(1f, tween(FlowSwapMillis, easing = FastOutSlowInEasing))
        previousKind = null
    }

    // 播放音乐时垫底色绝不使用亮白，改用暗黑底色 Color(0xFF141316)，彻底封死任何帧级闪白漏洞
    val fallbackBaseColor = if (hasRealMusic) Color(0xFF141316) else profilePageColor(MaterialTheme.colorScheme)
    Box(
        modifier = modifier.background(fallbackBaseColor)
    ) {
        // Keep the keyed flow node alive as it moves into the outgoing layer, so its
        // already-rendered frame remains visible while the new background fades in.
        val currentState = if (!hasRealMusic && currentKind != HomeFlowKindSolid) lastMusicState else state
        val layers = previousKind?.let { listOf(it to previousState, currentKind to currentState) }
            ?: listOf(currentKind to currentState)
        layers.forEachIndexed { index, (kind, layerState) ->
            androidx.compose.runtime.key(if (isFlow(kind)) "flow_layer" else kind) {
                FlowBackgroundLayer(
                    kind, appearance, layerState, defaultCoverVariant,
                    alpha = if (previousKind != null && index == layers.lastIndex) {
                        { swapFade.value }
                    } else {
                        { 1f }
                    },
                    paused = isFlow(kind) && paused(),
                    appleFrameIntervalMs = appleFrameIntervalMs
                )
            }
        }
    }
}

/** 用户 2026-10-30 定的四档编号（与 `homeFlowKind` 返回值一致）。 */
private const val HomeFlowKindStatic = 0
private const val HomeFlowKindSolid = 3

/**
 * 播放器页面那一档背景，画在根层（首页背景之上、首页 UI 之下）。
 *
 * 用户 2026-10-30（第十六轮）：「退出来的时候，我能看到首页所有组件，此时还是那个绚丽，
 * 然后大概跟进场一样的时间，再变成苹果」。
 *
 * 以前这层画在 `PlayerScreen` 内部：退场时播放页一卸载它就没了，于是"绚丽"直接消失、
 * 露出根层的苹果 —— 用户看到的就是硬切。搬到根层之后，进出播放页都只是这层 alpha 的
 * 0 ↔ 1，两端完全对称，也不可能再"跟着页面一起消失"。
 *
 * alpha 走 `() -> Float`：在绘制阶段读 `playerBgAlpha`，每帧只失效这一层的图层，
 * 不引起重组（也不依赖父级是否重组，这条路才是可靠的）。
 */
@Composable
private fun PlayerFlowBackground(
    appearance: AppAppearanceSettings,
    state: PlayerUiState,
    alpha: () -> Float,
    defaultCoverVariant: Int = -1,
    paused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasRealMusic = state.hasQueue && state.songId != null && state.songId != 0L && state.songId != -1L && state.queueCovers.isNotEmpty()
    if (!hasRealMusic) return
    val kind = com.pocket.tune.data.repo.playerFlowKind(appearance.flowPlayerStyle)
    // 「静止背景」档不在这里画：播放页自己那层 PlayerAmbientBackdrop 已经在画同一张
    // 模糊封面，再叠一层等于双重模糊、还多一倍开销。
    if (kind == 0) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha().coerceIn(0f, 1f) }
    ) {
        com.pocket.tune.ui.player.flow.FlowBackdrop(
            path = state.artworkPath.takeIf { state.hasQueue },
            settings = appearance,
            style = kind,
            isPlaying = state.isPlaying,
            light = MaterialTheme.colorScheme.surface.luminance() >= 0.5f,
            defaultCoverVariant = defaultCoverVariant,
            // 2026-11-07（丙5 任务5）：这层是「播放器页面」那套背景，用播放器自己的速度。
            appleSpeed = appearance.flowPlayerAppleSpeed,
            beautifulSpeed = appearance.flowPlayerBeautifulSpeed,
            paused = paused,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** 背景换档的交叉淡出时长：比 [FlowBackdrop] 内部那 700ms 稍长，保证旧层撤得比新层晚。 */
private const val FlowSwapMillis = 720

/**
 * 首页 / 我的页背景的一层。四档里只有「纯色」是实色矩形，其余都交给现成的组件画，
 * alpha 走 `() -> Float` 是为了让它在绘制阶段读动画值 —— 换档那 720ms 不会引起重组。
 */
@Composable
private fun FlowBackgroundLayer(
    kind: Int,
    appearance: AppAppearanceSettings,
    state: PlayerUiState,
    defaultCoverVariant: Int = -1,
    alpha: () -> Float,
    paused: Boolean = false,
    appleFrameIntervalMs: Long = 32L,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha().coerceIn(0f, 1f) }
    ) {
        when (kind) {
            0 -> PlayerAmbientBackdrop(
                artworkPath = state.artworkPath?.takeIf { state.hasQueue && it.isNotBlank() },
                fallbackBase = Color(0xFF1C1B1F),
                // 与播放器同一套参数：空队列走默认封面的品牌渐变，不黑底。
                emptyGradient = com.pocket.tune.ui.components.defaultCoverGradient(defaultCoverVariant),
                blurSupported = true,
                preblurForSampling = true,
                modifier = Modifier.fillMaxSize()
            )
            1, 2 -> com.pocket.tune.ui.player.flow.FlowBackdrop(
                path = state.artworkPath.takeIf { state.hasQueue },
                settings = appearance,
                style = kind,
                isPlaying = state.isPlaying,
                light = MaterialTheme.colorScheme.surface.luminance() >= 0.5f,
                defaultCoverVariant = defaultCoverVariant,
                lowCostBlur = true,
                // 2026-11-07（丙5 任务5）：这是「首页与我的」那套背景，用首页自己的速度。
                appleSpeed = appearance.flowHomeAppleSpeed,
                beautifulSpeed = appearance.flowHomeBeautifulSpeed,
                paused = paused,
                appleFrameIntervalMs = appleFrameIntervalMs,
                modifier = Modifier.fillMaxSize()
            )
            // 3（原版纯色）：一层不透明的页面底色，靠 alpha 从 0 升到 1 把下面的流光盖掉。
            else -> Box(Modifier.fillMaxSize().background(profilePageColor(MaterialTheme.colorScheme)))
        }
    }
}

// 主界面：背景图 + 底部液态玻璃导航栏（悬浮 ↔ 固定 双模式切换）
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainHome(
    contentBackdrop: LayerBackdrop = rememberLayerBackdrop(),
    /** 首页封面轨"正中那张默认封面"的款号（由封面轨报上来，Activity 层持有）。 */
    defaultCoverVariant: Int = 0,
    onDefaultCoverChanged: (Int) -> Unit = {},
    previewSystemBarsTop: Dp? = null,
    previewSystemBarsBottom: Dp? = null,
    previewSystemBarsLeft: Dp? = null,
    previewSystemBarsRight: Dp? = null,
    onOpenPlayer: (ContainerSourceSpec) -> Unit = {},
    onBottomBadgeBoundsChanged: (Rect) -> Unit = {},
    isPlayerActive: Boolean = false,
    isHomeHidden: Boolean = false,
    activeSourceSpec: ContainerSourceSpec? = null,
    transitionProgress: Float = 0f,
    playlists: List<PlaylistWithCount> = emptyList(),
    libraryLoaded: Boolean = true,
    songs: List<Song> = emptyList(),
    appearance: AppAppearanceSettings = AppAppearanceSettings(),
    onUpdateAppearance: (AppAppearanceSettings) -> Unit = {},
    onOpenPlaylistDetail: (Long) -> Unit = {},
    /** 用户 2026-11-06：歌曲菜单「编辑音乐」→ 外壳打开歌曲编辑页（editingSongId 在外壳层）。 */
    onOpenEditSong: (Long) -> Unit = {},
    onHomeScrollActiveChanged: (Boolean) -> Unit = {},
    onTabTransitioningChanged: (Boolean) -> Unit = {},
    liveAppleFlowBottomLuma: Float = -1f
) {
    // contentBackdrop 由调用方（MainActivity 根）传入：首页背景层现在画在根上，
    // 这样进播放页时"首页 UI 淡出"不会把背景一起淡掉。
    val homeTextBackdrop = rememberLayerBackdrop()
    val homeCarouselBackdrop = rememberLayerBackdrop()
    val playlistTextBackdrop = rememberLayerBackdrop()
    val playlistListBackdrop = rememberLayerBackdrop()
    val profileContentBackdrop = rememberLayerBackdrop()
    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp
    val scope = rememberCoroutineScope()
    val currentGlassMaterialMode = GlassMaterialMode.fromValue(appearance.glassMaterialMode)
    val isClassicDock = false

    // The message glass samples the wallpaper, title, and the rendered cover/card layer beneath it.
    val messageBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        homeCarouselBackdrop
    )
    // The top-left glass card must refract the header, playlist label and wallpaper.
    // (Never include homeCarouselBackdrop, as RadioCard is inside homeCarouselBackdrop;
    // self-sampling causes a fatal cyclic rendering crash in RenderNode).
    val radioCardBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        playlistTextBackdrop
    )
    // 歌单列表行玻璃背景：取样壁纸、标题与歌单文字（绝不能包含 playlistListBackdrop，
    // 否则歌单行作为 LazyColumn 的子项若取样自身所在图层，会导致 RenderNode 循环递归自绘制瞬间闪退）。
    val playlistRowBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        playlistTextBackdrop
    )
    // 交叉点加号按钮：位于"我的歌单"文字行 × 下载按钮中心垂线的交点，下方会经过
    // 背景图、标题、封面轨道与歌单文字，全部纳入折射采样。
    val addButtonBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        homeCarouselBackdrop,
        playlistTextBackdrop
    )
    val pinnedAddBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        homeCarouselBackdrop,
        playlistTextBackdrop,
        playlistListBackdrop
    )
    // 底部导航栏与左右悬浮控件取样壁纸、主标题、封面轨道、歌单列表及「我的」页全栈内容，
    // 实现真实物理折射滑过其下方的首页与全部用户设置 1/2/3/4 级页面。
    var selectedTab by remember { mutableIntStateOf(0) }
    val dockHomeTopBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        profileContentBackdrop,
        homeTextBackdrop,
        homeCarouselBackdrop,
        playlistListBackdrop
    )
    val dockProfileTopBackdrop = rememberCombinedBackdrop(
        contentBackdrop,
        homeTextBackdrop,
        homeCarouselBackdrop,
        playlistListBackdrop,
        profileContentBackdrop
    )
    val dockCombinedBackdrop = if (selectedTab == 1) dockProfileTopBackdrop else dockHomeTopBackdrop
    var hideBottomDockForProfilePage by remember { mutableStateOf(false) }
    var islandDrawerOpen by remember { mutableStateOf(false) }
    var showQQSceneModeDrawer by remember { mutableStateOf(false) }
    var wasOnProfileTab by remember { mutableStateOf(false) }
    var pendingProfileReset by remember { mutableStateOf(false) }
    var dismissLoginPickerRequest by remember { mutableIntStateOf(0) }
    var profileNavigationResetRequest by remember { mutableIntStateOf(0) }
    // 「我的」页的登录平台选择弹窗是否展开：展开时要在导航栏上层补遮罩。
    var loginPickerOpen by remember { mutableStateOf(false) }
    var loginPickerHost by remember { mutableStateOf<PlatformPickerHost?>(null) }
    var accountsHost by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    var searchSongDialogHost by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    var islandDrawerHost by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val loginPickerProgress = remember { Animatable(0f) }
    // 全屏扫码登录页（与上面的选择弹窗分开：扫码页要藏底栏，弹窗只压暗 —— 用户 2026-10-31）
    var qrLoginOpen by remember { mutableStateOf(false) }
    var loginScreenHost by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val tabAnimatedProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedTab) {
        tabAnimatedProgress.animateTo(
            targetValue = selectedTab.toFloat(),
            animationSpec = if (appearance.tabAnimation == 2) {
                tween(400, easing = SmoothTabEasing)
            } else {
                tween(380, easing = FastOutSlowInEasing)
            }
        )
        Unit
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab != 1) {
            hideBottomDockForProfilePage = false
            islandDrawerOpen = false
            islandDrawerHost = null
            dismissLoginPickerRequest++
            if (wasOnProfileTab) {
                wasOnProfileTab = false
                pendingProfileReset = true
                // 等「我的」二级页随 Tab 切换淡出完成后再静默复位回「我的」根页，切换时不闪屏；再切回「我的」即展示根页
                androidx.compose.runtime.snapshotFlow { tabAnimatedProgress.value <= 0.01f }.first { it }
                if (selectedTab != 1 && pendingProfileReset) {
                    pendingProfileReset = false
                    profileNavigationResetRequest++
                }
            }
        } else {
            wasOnProfileTab = true
            showQQSceneModeDrawer = false
            if (pendingProfileReset) {
                pendingProfileReset = false
                profileNavigationResetRequest++
            }
        }
        Unit
    }
    // 首页采样层（导航栏玻璃的折射源）必须跟着首页一起淡：
    // 录进采样层的位图不含外层 alpha / 位移，若不压这里，页面淡出后导航栏玻璃里
    // 还卡着满不透明的半截首页，直到整棵树销毁的瞬间硬切消失。
    // 曲线与首页视图自己的 alpha 严格一致，两边同一拍淡出淡入。
    val homePageAlpha = remember { Animatable(1f) }
    var daily30DetailOpening by remember { mutableStateOf(false) }
    val profilePageAlpha = remember { Animatable(1f) }
    val profileScrollController = remember { ProfileScrollTopController() }
    val profileBackdropCoordinator = remember { ProfileBackdropCoordinator() }
    val scrollNavigation = remember { HomeScrollNavigation() }
    val tabAnimMode = appearance.tabAnimation
    // 首页三个采样层（标题 / 封面轨 / 歌单列表）的折射副本跟随首页一起淡出淡入。
    // 底栏折射 playlistListBackdrop 等：没有这一步，切到「我的」页后底栏玻璃里
    // 渲染的还是冻结的最后一帧首页（2026-10-30 用户报告）。
    val homeViewFade: () -> Float = remember(tabAnimMode) {
        {
            val p = tabAnimatedProgress.value
            val hiddenAt = if (tabAnimMode == 0) HOME_HIDDEN_PROGRESS else 0.999f
            // 首页在隐藏阈值之后就不画了，采样层也必须同一刻归零 ——
            // 否则导航栏玻璃里会冻结一层残影，等树销毁才消失。
            when {
                p >= hiddenAt -> 0f
                tabAnimMode == 0 -> (1f - FastOutSlowInEasing.transform(p)).coerceIn(0f, 1f)
                tabAnimMode == 2 -> smoothTabStep(1f - p)
                else -> (1f - p).coerceIn(0f, 1f)
            }
        }
    }
    SideEffect {
        val dockHomeOpacity = {
            if (isHomeHidden || qrLoginOpen) 0f else homeViewFade()
        }
        homeTextBackdrop.contentAlpha = dockHomeOpacity
        homeCarouselBackdrop.contentAlpha = { dockHomeOpacity() * homePageAlpha.value }
        // 导航栏采样的是 playlistListBackdrop（playlistTextBackdrop 只供首页内部玻璃，不压）。
        playlistListBackdrop.contentAlpha = {
            dockHomeOpacity() * homePageAlpha.value * scrollNavigation.listAlpha.value
        }
        profileContentBackdrop.contentAlpha = {
            if ((selectedTab == 1 || tabAnimatedProgress.value > 0.001f) && !isHomeHidden && !qrLoginOpen) 1f else 0f
        }
    }

    // 默认悬浮式导航栏：dockAnimation 由 isClassicDock 初始化（0f 悬浮，1f 经典贴底）
    val dockAnimation = remember { Animatable(if (isClassicDock) 1f else 0f) }
    LaunchedEffect(isClassicDock) {
        dockAnimation.animateTo(if (isClassicDock) 1f else 0f, tween(380, easing = FastOutSlowInEasing))
    }
    // 未选中图标：亮色=深灰（偏黑）、暗色=浅灰（偏白），跟随系统亮暗；选中态由指示器折射成黑/白（反转）
    val tabIconColor = if (LocalCatalogColors.current.isLight) Color(0xFF6E6E6E) else Color(0xFFC4C4C4)
    // 经典固定态（没有指示器）的选中色：亮色=黑、暗色=白（反转），点哪个哪个变这个色
    val selectedIconColor = if (LocalCatalogColors.current.isLight) Color.Black else Color.White
    val catalogColors = LocalCatalogColors.current
    // FlClash's pill tint, and PocketTune's original 40%-opaque glass tint.
    val standardNavigationSurface = if (catalogColors.isLight) {
        Color(0x93F4F4F4)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.48f)
    }
    val extremeNavigationSurface = if (catalogColors.isLight) {
        Color(0x66FAFAFA)
    } else {
        Color(0x66121212)
    }
    val noneNavigationSurface = if (catalogColors.isLight) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val noneIndicatorSurface = if (catalogColors.isLight) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    // 底部导航栏、音乐胶囊与定位按钮由独立「导航栏UI材质」5 档驱动：
    // 玻璃 ↔ 标准卡片双向均保持 380ms 完整渐进过渡（模糊/折射/高光/实色底/指示器/投影同步插值），
    // 待过渡彻底落定后再卸下 liquify 以保持标准卡片静止零着色器开销。
    val currentDockGlassMaterialMode = GlassMaterialMode.fromValue(appearance.dockUiMaterialMode)
    val navigationGlassEnabled = currentDockGlassMaterialMode != GlassMaterialMode.FLCLASH_CARD
    val dockGlassPresence by animateFloatAsState(
        targetValue = if (navigationGlassEnabled) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_presence"
    )
    val dockGlassMounted = navigationGlassEnabled || dockGlassPresence > 0.005f
    val targetDockMaterial = if (currentDockGlassMaterialMode == GlassMaterialMode.FLCLASH_CARD) {
        currentDockGlassMaterialMode.material.copy(tint = noneNavigationSurface)
    } else {
        currentDockGlassMaterialMode.material
    }
    val animDockBlurRadius by animateDpAsState(
        targetValue = targetDockMaterial.blurRadius,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_blur"
    )
    val animDockRefractionHeight by animateDpAsState(
        targetValue = targetDockMaterial.refractionHeight,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_refract_h"
    )
    val animDockRefractionAmount by animateDpAsState(
        targetValue = targetDockMaterial.refractionAmount,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_refract_a"
    )
    val animDockSaturation by animateFloatAsState(
        targetValue = targetDockMaterial.saturation,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_saturation"
    )
    val animDockTint by animateColorAsState(
        targetValue = if (targetDockMaterial.tint.isSpecified) targetDockMaterial.tint else noneNavigationSurface.copy(alpha = 0f),
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_glass_tint"
    )
    val animDockIndicatorColor by animateColorAsState(
        targetValue = if (navigationGlassEnabled) catalogColors.tabIndicator else noneIndicatorSurface,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "dock_indicator_color"
    )
    val animatedDockGlassMaterial = remember(
        targetDockMaterial,
        animDockBlurRadius,
        animDockRefractionHeight,
        animDockRefractionAmount,
        animDockSaturation,
        animDockTint
    ) {
        targetDockMaterial.copy(
            blurRadius = animDockBlurRadius,
            refractionHeight = animDockRefractionHeight,
            refractionAmount = animDockRefractionAmount,
            saturation = animDockSaturation,
            depthEffect = targetDockMaterial.depthEffect || animDockRefractionAmount > 0.25.dp,
            tint = if (animDockTint.alpha <= 0.001f && !targetDockMaterial.tint.isSpecified) Color.Unspecified else animDockTint
        )
    }
    val containerColor = noneNavigationSurface
    // 底部导航栏图标：耳机(左) + 人形(右)，代码版矢量图，外观与下载的 SVG 一致
    val selectedTabIndex = remember { { selectedTab } }
    val onTabSelected = remember { { index: Int -> selectedTab = index } }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    // 款号状态已提到 Activity 根（进播放页要用同一个款号），这里只读参数。
    val homePlayerState = app?.musicPlayer?.uiState?.collectAsStateWithLifecycle()?.value
        ?: PlayerUiState()
    // 共享旋转钟（旧版 ShiYin 同款，2026-10-16 恢复）：首页封面条的"当前封面"和
    // 底部导航圆盘共用同一个角度；帧循环在下面导航圆盘处推进（首页常驻组合，播放器
    // 盖上来时也在跑），暂停即冻结。
    val coverRotation = app?.musicPlayer?.coverRotation
    // 用户 2026-10-23：「播放时封面有时候不转」。
    // 原来的帧循环挂在底部导航圆盘的内容 lambda 里，圆盘重组合/换 tab/被隐藏时
    // effect 会跟着重建，旋转就断断续续。这里把推进器提到 MainHome 根上，
    // 只要在播放就稳定推进；首页封面条、底部圆盘、播放页共用同一个角度。
    val hiddenRotationSinceNanos = remember { LongArray(1) }
    LaunchedEffect(coverRotation, homePlayerState.isPlaying, isHomeHidden) {
        val rotation = coverRotation ?: return@LaunchedEffect
        if (!homePlayerState.isPlaying) {
            hiddenRotationSinceNanos[0] = 0L
            return@LaunchedEffect
        }
        if (isHomeHidden) {
            // 首页被播放页/编辑页完整遮盖期间暂停逐帧状态更新（杜绝后台 120fps 重绘首页玻璃与封面层）；
            // 关闭遮罩露出首页的第一帧按真实流逝时长一次性补齐角度，视觉相位完全连续。
            if (hiddenRotationSinceNanos[0] == 0L) {
                hiddenRotationSinceNanos[0] = System.nanoTime()
            }
            return@LaunchedEffect
        }
        val pausedSince = hiddenRotationSinceNanos[0]
        if (pausedSince != 0L) {
            hiddenRotationSinceNanos[0] = 0L
            val elapsedSec = ((System.nanoTime() - pausedSince).coerceAtLeast(0L)) / 1_000_000_000f
            rotation.skipForward(elapsedSec)
        }
        // Keep the shared clock running while Home is visible.
        var lastFrame = 0L
        while (true) {
            withFrameNanos { frame ->
                if (lastFrame != 0L) {
                    rotation.advance((frame - lastFrame) / 1_000_000_000f)
                }
                lastFrame = frame
            }
        }
    }
    // 链接导入状态（右上角输入组下载键触发）：解析/下载进度与结果，显示为输入区下方的胶囊。
    val linkImportStatus: LinkImporter.Status = app?.linkImporter?.status
        ?.collectAsStateWithLifecycle(initialValue = LinkImporter.Status.Idle)?.value
        ?: LinkImporter.Status.Idle

    // 导入下载完成后「多选加入歌单」的模式状态。提升到 MainHome 顶层：
    // 底部导航栏与加号按钮都要跟着它一起变灰，而它们不在首页 Tab 的子树里。
    var pendingImportSongId by remember { mutableStateOf<Long?>(null) }
    val selectedPlaylistIds = remember { mutableStateListOf<Long>() }
    val selectedCloudPlaylistKeys = remember { mutableStateListOf<String>() }
    val inImportSelectMode = pendingImportSongId != null
    // 用户 2026-11-05：链接导入完成后的「原位淡出 → 落位 → 淡入」透明度（1 = 正常显示）。
    // 声明在首页根 Box 之前 —— 根 Box 的 graphicsLayer 在绘制阶段读它（见下方首页根节点）。
    val importSwapFade = remember { androidx.compose.animation.core.Animatable(1f) }
    var importFadeAll by remember { mutableStateOf(false) }
    val addButtonPinProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    var isRadioSwitchMode by remember { mutableStateOf(false) }
    // 用户 2026-10-31：「歌单顺序」排序模式的单一事实源。提升到 MainHome 顶层 ——
    // 根容器（BoxWithConstraints）上的总拦截层（点歌单卡以外的任何地方停止摇晃）
    // 要在修饰符里直接读写它；声明在这里是因为底栏也在这个层级底下，旧声明位置
    // （首页状态区）在根容器之后，修饰符里够不着。
    var playlistReorderMode by remember { mutableStateOf(false) }
    // 用户 2026-11-07（任务6）：任一弹出菜单展开中 —— 加号控件让层到歌单页之下，
    // 「包含歌单」长子面板跟随卡片经过右上区域时不再被加号盖住。
    var homeMenuOpen by remember { mutableStateOf(false) }
    // 用户 2026-11-06：歌曲「音乐顺序」排序模式（歌曲菜单进入，点空白/返回键退出）。
    // 与歌单排序同一套事实源位置：根拦截层和摇晃时钟都要直接读写它。
    var songReorderMode by remember { mutableStateOf(false) }
    // 用户 2026-10-31（第二轮）：「当前手势是否始于歌单卡」标记。歌单卡在 Initial
    // 阶段打标（见 CloudPlaylistGlassCard），根拦截层抬起时读取 —— 为真就放行
    // （长按拖动 / 卡片自身的无动作点击），为假才吞掉点击并退出排序。
    val reorderCardGesture = remember { mutableStateOf(false) }
    // 电台切换模式：手势是否始于 8 宫格面板（根层总拦截豁免用，用户 2026-10-31）。
    val radioPanelGesture = remember { mutableStateOf(false) }
    val messageControlGesture = remember { mutableStateOf(false) }
    var isMessageInputExpanded by remember { mutableStateOf(false) }
    var isAddMenuExpanded by remember { mutableStateOf(false) }
    val addMenuControlGesture = remember { mutableStateOf(false) }
    val importSelectCardGesture = remember { mutableStateOf(false) }
    val importSelectConfirmGesture = remember { mutableStateOf(false) }
    // 点屏幕空白处：收起展开的输入组（自增触发）+ 关掉结果大框。
    var collapseSignal by remember { mutableIntStateOf(0) }
    val linkedAccounts = app?.authManager?.loggedInAccounts?.collectAsStateWithLifecycle()?.value.orEmpty()
    val activeAccountKey = app?.authManager?.activeAccountKey?.collectAsStateWithLifecycle()?.value
    val linkedAccount = remember(linkedAccounts, activeAccountKey) {
        activeAccountKey?.let { linkedAccounts[it] }
            ?: linkedAccounts.values.minByOrNull { it.loginTimeMs }
    }
    val cloudHome = rememberCloudHomeState(linkedAccount, linkedAccounts)
    var homeCoverBottomPx by remember { mutableFloatStateOf(Float.NaN) }
    var detailPlayTopPx by remember { mutableFloatStateOf(Float.NaN) }
    // 2026-11-07 用户（乙4v2 任务2）：这里旧版在每次换详情时把 detailPlayTopPx 重置回
    // NaN，导致放大镜必须等二级页重新布局回报才能落位 —— 表现为「其它组件都就位了，
    // 放大镜慢半拍才冒出来」。实际上所有三行式二级页共用同一套详情头部布局
    // （标题/副题都是单行定高，「全部播放」行的 y 跨页面完全一致），缓存值跨页面直接
    // 可用：不重置，进入二级页的瞬间黄金位即刻就绪，放大镜与其它组件同一拍出现、
    // 零延迟零跳变。首次冷启动（值为 NaN）仍由 detailSearchTargetReady 门控兜底。
    val kugouHome = linkedAccount?.platform == MusicPlatform.KUGOU
    val qqAccount = linkedAccount?.takeIf { it.platform == MusicPlatform.QQ_MUSIC }
    val qqForYouState = rememberQQForYouState(qqAccount, homePlayerState, cloudHome)

    // Only the visible Kugou card follows this visit. QQ keeps its own hero, and neither
    // switching nor opening a new launcher task mutates the actual playing collection.
    val cardRadioMode = if (kugouHome) {
        app?.radioPreviews?.cardMode(linkedAccount?.key) ?: RadioMode.RED_HEART
    } else null
    val activeQQHeroState = if (linkedAccount?.platform == MusicPlatform.QQ_MUSIC) qqForYouState else null
    LaunchedEffect(activeQQHeroState) {
        if (activeQQHeroState == null) showQQSceneModeDrawer = false
        Unit
    }
    val showQQHero = activeQQHeroState != null
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val qqHeroCardHeight = remember(screenWidthDp) { computeQQHeroCardHeight(screenWidthDp) }
    val activeHeaderHeight = if (showQQHero) qqHeroCardHeight else HomeHeaderHeight
    val headerExtraDp = (activeHeaderHeight - HomeHeaderHeight).coerceAtLeast(0.dp)
    val activeRadioMode = cardRadioMode.takeUnless {
        homePlayerState.queuePlaylistId != null ||
            (cloudHome?.isPlaybackOwner == true && cloudHome.activeRadioMode == null)
    }
    // 只对"新完成的一次导入"进入选择模式：取消后状态仍是 Done(同一个 songId)，
    // 若不加这层记忆，任何一次重组/回到前台都可能把选择模式又拉回来。
    var handledImportSongId by remember { mutableStateOf(0L) }
    LaunchedEffect(linkImportStatus) {
        if (linkImportStatus is LinkImporter.Status.Done) {
            val sId = linkImportStatus.songId
            if (sId > 0L && sId != handledImportSongId) {
                handledImportSongId = sId
                pendingImportSongId = sId
                selectedPlaylistIds.clear()
                selectedCloudPlaylistKeys.clear()
            }
        }
    }
    // 退出「多选加入歌单」＝这次导入作废。
    // 解析完成时歌曲**只入库、没进任何歌单也没进队列**（见 MusicRepository.registerImportedSong），
    // 所以这里要把它连文件一起删掉，绝不留下一首看不见却能被播放的歌。
    val cancelImportSelection: () -> Unit = {
        val orphanSongId = pendingImportSongId
        pendingImportSongId = null
        selectedPlaylistIds.clear()
        selectedCloudPlaylistKeys.clear()
        app?.linkImporter?.dismiss()
        if (orphanSongId != null && orphanSongId > 0L) {
            scope.launch { app?.repository?.deleteSongById(orphanSongId) }
            Toast.makeText(context, "已取消导入歌单", Toast.LENGTH_SHORT).show()
        }
    }
    val view = LocalView.current
    // 手机屏幕真实 R 角。检测逻辑已抽到 ui/components/ScreenCorners.kt，导航栏与二级页转场共用：
    // 第一次真正读到就写进偏好长期保存，之后不再检测；首帧读不到时先给 20dp 估值、几帧后重读，
    // 绝不让"猜的值"被永久钉死。
    val screenCornerRadiusDp = rememberScreenCornerRadiusDp()
    // Read stable system-bar geometry on the first frame. Visible insets can start at zero
    // while the activity enters, then shift the floating dock when the real height arrives.
    val stableSystemBars = WindowInsets.systemBarsIgnoringVisibility
    val systemBarsTop = previewSystemBarsTop
        ?: with(density) { stableSystemBars.getTop(density).toDp() }
    val systemBarsBottom = previewSystemBarsBottom
        ?: with(density) { stableSystemBars.getBottom(density).toDp() }
    val systemBarsLeft = previewSystemBarsLeft
        ?: with(density) { stableSystemBars.getLeft(density, layoutDirection).toDp() }
    val systemBarsRight = previewSystemBarsRight
        ?: with(density) { stableSystemBars.getRight(density, layoutDirection).toDp() }
    val floatingBottom = systemBarsBottom + 14.dp
    // 双模式由一个连续进度驱动：0=悬浮，1=固定。
    val progress = dockAnimation.value.coerceIn(0f, 1f)
    // Position, size and both corner pairs follow the same phase from the first frame.
    // This is a direct shape transition; there are no delayed edge-merge targets.
    val bottomInset = floatingBottom * (1f - progress)
    val dockHostHeight = floatingBottom + 144.dp
    // 底部两角：从 32dp 缩到"手机屏幕 R 角"（检测缓存值）就停住，一直保持到动画结束；
    // 动画接近 1（≥0.99，肉眼分不出）就直接归 0（直角），配合开关动画终点 snapTo 双保险。
    val bottomCornerRadius = if (progress >= 0.99f) {
        0.dp
    } else {
        // cornerStop 就是手机屏幕真实 R 角（ScreenCorners 统一检测 + 缓存；二级页转场用同一份）。
        val cornerStop = screenCornerRadiusDp.coerceIn(0.dp, com.pocket.tune.ui.components.ScreenCorners.MaxStop)
        cornerStop.coerceAtLeast(32.dp * (1f - progress))
    }
    val indicatorInset = 5.5.dp
    val shadowSettle = smoothStep(progress)
    val navGlassEffects = remember(containerColor, progress, appearance.dockMaterialMode, catalogColors.isLight) {
        val effects: BackdropEffectScope.() -> Unit = {
            when (appearance.dockMaterialMode) {
                0 -> {
                    // PocketTune's original recipe from the October 13 source.
                    vibrancy()
                    tint(containerColor)
                    blur(4.dp.toPx())
                    lens(24.dp.toPx() * (1f - progress), 24.dp.toPx() * (1f - progress))
                }
                2 -> {
                    // FlClash LiquidGlassStyle.pill in its standard quality tier.
                    vibrancy(if (catalogColors.isLight) 2.1f else 1.925f)
                    tint(containerColor)
                    blur(15.6f.dp.toPx())
                    // 2026-10-22 用户反馈：折射出来的那条导航栏比真实的偏小。位移量越大，
                    // 边缘向内采样跳得越远，副本压得越小 —— 60 → 54，只收一点点。
                    lens(
                        20.dp.toPx() * (1f - progress),
                        54.dp.toPx() * (1f - progress)
                    )
                }
                // The solid dock has no backdrop effects.
                else -> Unit
            }
        }
        effects
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()
        .clipToBounds()
        // 用户 2026-10-31（第二轮）：排序模式「点歌单卡片以外的任何地方都停止摇晃」
        // 总拦截层，挂在根容器上 —— 标题条右侧空白、右上加号/下载液态玻璃控件、电台区
        // 封面轨、根层级的底部导航栏全部在它的命中路径里。旧版挂在首页 Box 上：底栏
        // 根本不在那棵树里，玻璃控件又各自消费点击，所以那些地方点了不停。
        // 「这个手势是否始于歌单卡」不再由这里按坐标猜（旧版用列表条目范围换算 84dp
        // 偏移判定，脆且漏），而是歌单卡自己在 Initial 阶段打标（见
        // CloudPlaylistGlassCard 的 onReorderCardGesture）：Initial 派发父先子后，
        // 抬起事件先到本层、标记此刻必已置位，判定无竞态。
        //   · 抬起时标记为真（手势始于歌单卡）→ 完全不插手（长按拖动 / 无动作点击）；
        //   · 标记为假且手指没移出触碰滑差（是「点」不是「滑」）→ 抢先消费抬起并退出
        //     排序 —— 子控件这一次点击被吞掉，摇晃停止（底栏页签也不切换，同选歌单
        //     模式「点底栏等同点空白」的既有语义）；
        //   · 移动超出滑差（列表滚动、封面轨横扫、拖动）→ 放行且不退出排序。
        .pointerInput(playlistReorderMode, songReorderMode) {
            // 用户 2026-11-06：音乐顺序（歌曲排序）模式也走同一套「点空白退出」拦截。
            if (!playlistReorderMode && !songReorderMode) {
                return@pointerInput
            }
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false,
                    pass = PointerEventPass.Initial)
                val downId = down.id
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primary = event.changes.firstOrNull { it.id == downId }
                    if (primary != null) {
                        if (primary.changedToUp()) {
                            if (!moved && !reorderCardGesture.value && !importSelectConfirmGesture.value) {
                                // Initial 阶段抢先消费抬起：子控件的点击不再触发。
                                primary.consume()
                                if (playlistReorderMode) playlistReorderMode = false
                                else songReorderMode = false
                            }
                            return@awaitEachGesture
                        }
                        if ((primary.position - down.position).getDistance() > slop) {
                            moved = true
                        }
                    }
                    if (event.changes.none { it.pressed }) {
                        // 主手指没等到抬起就全部离屏（被系统取消等）：结束本手势。
                        return@awaitEachGesture
                    }
                }
            }
        }
        // 用户 2026-10-31（第三轮）：电台切换模式「点 8 宫格面板与歌单卡以外的任何地方
        // 都收面板 + 停止摇晃」总拦截层 —— 与上面排序模式同款 Initial 抢先机制。
        // 旧版收口挂在首页 Box 的空白点击层，只能收到"没被子控件消费"的点击：
        // 私人专属好歌的封面、标题右侧空白等各自消费掉点击，面板就永远收不起来。
        // 豁免两类（打标制，判定无竞态）：手势始于 8 宫格面板（radioPanelGesture，
        // 选台/点面板照常）、始于歌单卡（reorderCardGesture，点卡=把这张歌单设给电台）。
        .pointerInput(isRadioSwitchMode) {
            if (!isRadioSwitchMode) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false,
                    pass = PointerEventPass.Initial)
                val downId = down.id
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primary = event.changes.firstOrNull { it.id == downId }
                    if (primary != null) {
                        if (primary.changedToUp()) {
                            if (!moved && !reorderCardGesture.value && !radioPanelGesture.value) {
                                // Initial 阶段抢先消费抬起：子控件的点击不再触发，
                                // 面板收起、摇晃停止 —— 封面/玻璃控件这一次点击被吞掉。
                                primary.consume()
                                isRadioSwitchMode = false
                            }
                            return@awaitEachGesture
                        }
                        if ((primary.position - down.position).getDistance() > slop) {
                            moved = true
                        }
                    }
                    if (event.changes.none { it.pressed }) {
                        return@awaitEachGesture
                    }
                }
            }
        }
        .pointerInput(selectedTab, isMessageInputExpanded, isAddMenuExpanded) {
            if (selectedTab != 0 || (!isMessageInputExpanded && !isAddMenuExpanded)) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val downId = down.id
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primary = event.changes.firstOrNull { it.id == downId }
                    if (primary != null) {
                        if (primary.changedToUp()) {
                            if (!moved && !messageControlGesture.value && !addMenuControlGesture.value) {
                                primary.consume()
                                collapseSignal++
                            }
                            return@awaitEachGesture
                        }
                        if ((primary.position - down.position).getDistance() > slop) {
                            moved = true
                        }
                    }
                    if (event.changes.none { it.pressed }) return@awaitEachGesture
                }
            }
        }
        .pointerInput(inImportSelectMode) {
            if (!inImportSelectMode) {
                importSelectCardGesture.value = false
                importSelectConfirmGesture.value = false
                return@pointerInput
            }
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val downId = down.id
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primary = event.changes.firstOrNull { it.id == downId }
                    if (primary != null) {
                        if (primary.changedToUp()) {
                            if (!moved && !importSelectCardGesture.value && !importSelectConfirmGesture.value) {
                                primary.consume()
                                cancelImportSelection()
                            }
                            return@awaitEachGesture
                        }
                        if ((primary.position - down.position).getDistance() > slop) {
                            moved = true
                        }
                    }
                    if (event.changes.none { it.pressed }) return@awaitEachGesture
                }
            }
        }
        .graphicsLayer { alpha = if (importFadeAll) importSwapFade.value else 1f }
    ) {
            // ⚠️ 绝对不要在组合阶段读 tabAnimatedProgress.value。
            // 这一读会把整个 BoxWithConstraints 内容（首页 1500 行 + 我的 3700 行 + 全部玻璃层）
            // 在 380ms 转场里逐帧全量重组 —— 真机上就是"点回首页直接卡过去、中间只出两三帧"的元凶。
            // 现在：连续进度只在两个 graphicsLayer 的绘制阶段读（只重绘、零重组）；
            // 组合阶段只订阅下面这两个布尔，而且它们只用在【绘制门控】上，
            // 不再决定谁进树 —— 树的进出会带来一次长任务，而那正是卡顿源。
            val homeTabDrawn by remember(tabAnimMode) {
                derivedStateOf {
                    val hiddenAt = if (tabAnimMode == 0) HOME_HIDDEN_PROGRESS else 0.999f
                    selectedTab == 0 || tabAnimatedProgress.value < hiddenAt
                }
            }
            val profileTabVisible by remember {
                derivedStateOf { selectedTab == 1 || tabAnimatedProgress.value > 0.001f }
            }
            val latestTabTransitioningChanged by rememberUpdatedState(onTabTransitioningChanged)
            LaunchedEffect(Unit) {
                snapshotFlow {
                    kotlin.math.abs(tabAnimatedProgress.value - selectedTab.toFloat()) > 0.001f
                }.distinctUntilChanged().collect { latestTabTransitioningChanged(it) }
            }
            LaunchedEffect(profileTabVisible, isHomeHidden, qrLoginOpen, profileBackdropCoordinator, profileScrollController) {
                if (!profileTabVisible || isHomeHidden || qrLoginOpen) return@LaunchedEffect
                snapshotFlow {
                    profileBackdropCoordinator.hasActiveWork() ||
                        kotlin.math.abs(tabAnimatedProgress.value - selectedTab.toFloat()) > 0.001f ||
                        profilePageAlpha.value < 0.999f ||
                        profileScrollController.isScrolling()
                }.distinctUntilChanged().collectLatest { active ->
                    if (!active) {
                        profileBackdropCoordinator.onFrame()
                        return@collectLatest
                    }
                    while (isActive) {
                        withFrameNanos {
                            profileBackdropCoordinator.onFrame()
                        }
                    }
                }
                Unit
            }
            LaunchedEffect(profileTabVisible, profileScrollController) {
                if (!profileTabVisible) return@LaunchedEffect
                snapshotFlow { profileScrollController.scrollSignature() }
                    .distinctUntilChanged()
                    .collect {
                        profileBackdropCoordinator.bump(180L)
                    }
                Unit
            }
            LaunchedEffect(appearance) {
                if (profileTabVisible) {
                    profileBackdropCoordinator.bump(700L)
                }
                Unit
            }

            // 全局动态层级调度器（先按为主 / First-Touch Dominance）：
            // 无论单手还是双手多指，最先按下的毛玻璃组件享有最高优先级（100f），后按的保持在其下
            val glassTouchManager = rememberGlassTouchLayerManager()
            // Keep the floating bar proportional on phones and cap its width on tablets.
            // 中间有封面圆，导航栏加宽一点，图标与圆之间才不挤。
            val safeWidth = (maxWidth - systemBarsLeft - systemBarsRight).coerceAtLeast(0.dp)
            // 黄金对称与共轴平行：右上角 50dp 控件与主标题"随听"中心 Y 轴完全锁定在 56dp
            // 间距适度缩短紧凑，英文底边到主标题 4dp，主标题到底边 4dp，中心 Y 保持严密对齐
            val controlsTopFromStatusBar = 31.dp
            val floatingNavWidth = if (safeWidth >= 600.dp) {
                (safeWidth * 0.62f).coerceAtMost(640.dp)
            } else {
                safeWidth * 0.66f
            }
            val sideInset = ((safeWidth - floatingNavWidth) / 2f) * (1f - progress)
            // 中间封面圆随导航栏宽度缩放（小屏缩小，保证指示器保持椭圆；上限 48dp）
            val centerBadgeSize = (floatingNavWidth * 0.21f).coerceIn(34.dp, 48.dp)
            val barHeight = lerp(64.dp, 70.dp, progress)

            // 背景层已上移到 MainActivity 根（HomeFlowBackground），这里不再画 ——
            // 否则它会跟着"首页 UI 淡出"一起消失，进播放页时闪一下页面底色。

            // 首页的滚动状态 / 云端数据提到 Tab 切换之外：从「我的」回来时
            // 列表位置、pager 页码、标题收缩进度都还停在原处，不会被重建后先跳一下再回顶。
            // 搜索关键字：只在「为你推荐」页生效；回到「我的歌单」时清空，
            // 免得用户回来以后发现推荐页还卡在上一轮结果里。
            var homeSearchQuery by remember { mutableStateOf("") }
            val searchAccounts = remember(linkedAccounts, activeAccountKey) {
                linkedAccounts.values
                    .filter { it.platform == MusicPlatform.KUGOU || it.platform == MusicPlatform.QQ_MUSIC }
                    .sortedWith(compareBy({ it.key != activeAccountKey }, { it.loginTimeMs }))
                    .distinctBy { it.platform }
            }
            var requestedSearchAccount by remember { mutableStateOf<MusicAccountKey?>(null) }
            val searchAccount = requestedSearchAccount?.let(linkedAccounts::get) ?: searchAccounts.firstOrNull()
            val wantedSearch = homeSearchQuery.trim().takeIf { it.isNotEmpty() }?.let {
                HomeSearchSource(it, searchAccount?.key)
            }
            val searchResultsAlpha = remember { Animatable(1f) }
            var displayedSearch by remember { mutableStateOf<HomeSearchSource?>(null) }
            val searchScope = rememberCoroutineScope()
            val searchState = remember(searchScope, app) {
                HomeSearchState(searchScope) { query, account, onPage ->
                    app?.cloudSyncRepository?.searchAllSongs(query, account) { songs, _ -> onPage(songs) }
                        ?: SongSearchProgress(emptyList(), null, false)
                }
            }
            val activeSearchResults = displayedSearch?.let(searchState::resultsFor)
            LaunchedEffect(homeSearchQuery, searchAccounts) {
                val query = homeSearchQuery.trim()
                if (query.isNotEmpty() && app != null) {
                    searchState.preload(query, searchAccounts)
                }
            }
            LaunchedEffect(linkedAccounts.keys) { searchState.removeSignedOutAccounts(linkedAccounts.keys) }
            fun clearHomeSearch() {
                requestedSearchAccount = null
                homeSearchQuery = ""
            }
            // 首页大标题的吸顶收缩进度（0 = 展开，1 = 收到底）。由 HomePagerSection 里
            // 当前页那份 LazyColumn 的滚动量驱动 —— 三页各自滚动，只有正在看的一页说了算。
            // 这个值只在 graphicsLayer / offset 这类绘制、摆放阶段读取，滚动时不会重组整页。
            val homeCollapse = remember { mutableFloatStateOf(0f) }
            // 顶部电台区（玻璃卡 + 封面轨道）被列表推上去的像素数：由同一份滚动量算出，
            // 右上角控件与加号按钮跟着它一起走 —— 用户 2026-10-22 要求"往下翻时都往上移"。
            val homeHeaderExit = remember { mutableFloatStateOf(0f) }
            // 进/出二级页（云端每日推荐 / 纯音乐专区 / 曲风盲盒 / 频道）的整页透明度。
            // hoist 在这里、由 HomePagerSection 驱动动画：右上角下载控件、导入状态、
            // 搜索圆钮读同一份值，跟标题、玻璃卡、列表同一个节拍淡出淡入，
            // 只有底栏不参与（用户 2026-10-24 定稿）。只在绘制阶段读取，零重组。
            val headerFadePx = with(density) { 92.dp.toPx() }
            /** 滚过头就把按钮从组合里摘掉：淡到 0 的玻璃若还留着，会变成一块看不见的可点区域。 */
            val headerControlsHidden by remember(headerFadePx) {
                derivedStateOf { homeHeaderExit.floatValue > headerFadePx * 0.92f }
            }

            // 2026-10-28 用户定稿：首页第 1 页「为你推荐」、第 2 页「我的歌单」，
            // 排行榜本版先不做（页面与全部相关组件已删除）。
            // 首页固定 2 页：第 1 页「为你推荐」、第 2 页「我的歌单」。
            val initialHomePage = linkedAccount?.platform.homePageFor(0)
            val homePagerState = rememberPagerState(initialPage = initialHomePage, pageCount = { 2 })
            LaunchedEffect(linkedAccount?.key) {
                if (initialHomePage == 1 && homePagerState.currentPage == 0) homePagerState.scrollToPage(1)
                Unit
            }
            // 列表滚动状态按【页面身份】持有：[0] 为你推荐、[1] 我的歌单。
            val homeListStates = remember {
                List(2) { LazyListState() }
            }
            val pagerListStates = homeListStates
            val homeScope = rememberCoroutineScope()
            val recommendations = homeListStates[0]
            var recommendationsBeforeSearch by remember { mutableStateOf<Pair<Int, Int>?>(null) }
            fun rememberRecommendationsPosition() {
                if (displayedSearch == null && recommendationsBeforeSearch == null) {
                    recommendationsBeforeSearch =
                        recommendations.firstVisibleItemIndex to recommendations.firstVisibleItemScrollOffset
                }
            }
            val restoreSearchSource: (HomeSearchSource, List<RemoteSong>) -> Unit = { source, queue ->
                rememberRecommendationsPosition()
                requestedSearchAccount = source.accountKey
                homeSearchQuery = source.query
                searchState.restore(source, queue)
                displayedSearch = source
            }
            // Overlays and detail pages below retain their own Back handling.
            androidx.activity.compose.BackHandler(
                enabled = selectedTab == 0 && !isHomeHidden && !qrLoginOpen &&
                    homePagerState.currentPage == 0 && (wantedSearch != null || displayedSearch != null)
            ) { clearHomeSearch() }
            LaunchedEffect(wantedSearch) {
                if (wantedSearch != displayedSearch) {
                    searchResultsAlpha.animateTo(0f, tween(130, easing = FastOutSlowInEasing))
                    if (wantedSearch != null) rememberRecommendationsPosition()
                    displayedSearch = wantedSearch
                    if (wantedSearch != null) {
                        recommendations.requestScrollToItem(0)
                    } else {
                        val (index, offset) = recommendationsBeforeSearch ?: (0 to 0)
                        recommendationsBeforeSearch = null
                        recommendations.requestScrollToItem(index, offset)
                    }
                    androidx.compose.runtime.withFrameNanos { }
                    searchResultsAlpha.animateTo(1f, tween(210, easing = FastOutSlowInEasing))
                } else {
                    searchResultsAlpha.snapTo(1f)
                }
            }
            val startRadioMode: (RadioMode) -> Unit = remember(cloudHome, kugouHome) {
                { mode ->
                    if (kugouHome && cloudHome != null) {
                        isRadioSwitchMode = false
                        cloudHome.playRadio(mode, refresh = true)
                    }
                }
            }
            val linkedPlatformName = linkedAccount?.toAccountProfile()?.platform
                ?.let { stringResource(it.labelRes) }
                .orEmpty()

            val hasMusicCapsule = homePlayerState.hasQueue && (
                (homePlayerState.songId != null &&
                    homePlayerState.songId != 0L &&
                    homePlayerState.songId != -1L) ||
                    homePlayerState.queueCovers.isNotEmpty()
            )
            var homeTargetPage by remember { mutableIntStateOf(initialHomePage) }
            LaunchedEffect(homePagerState) {
                snapshotFlow { homePagerState.settledPage }
                    .collect { page ->
                        if (!homePagerState.isScrollInProgress) {
                            homeTargetPage = page.coerceIn(0, 1)
                        }
                    }
                Unit
            }
            val activeDockTab = if (selectedTab == 1) 2 else homeTargetPage.coerceIn(0, 1)
            val handleSelectDockTab: (Int) -> Unit = { requestedIndex ->
                val dockIndex = linkedAccount?.platform.homePageFor(requestedIndex)
                when (dockIndex) {
                    0, 1 -> {
                        homeTargetPage = dockIndex
                        if (selectedTab != 0) {
                            selectedTab = 0
                            homeScope.launch {
                                if (homePagerState.currentPage != dockIndex) {
                                    homePagerState.scrollToPage(dockIndex)
                                }
                            }
                        } else if (homePagerState.currentPage != dockIndex) {
                            homeScope.launch {
                                homePagerState.animateScrollToPage(
                                    page = dockIndex,
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    }
                    2 -> {
                        selectedTab = 1
                    }
                }
            }

            // 双弹簧滚动收展控制器：首页与「我的」两页共享；无音乐胶囊时锁定展开态不塌缩；
            // 「UI材质 → 导航栏自动收缩」关闭时禁止页面滚动自动收起。
            val dockRouteKey = Triple(selectedTab, homePagerState.settledPage, hideBottomDockForProfilePage)
            val scrollTopHint = remember(context) { ScrollTopHint(context) }
            LaunchedEffect(dockRouteKey, scrollTopHint) {
                scrollTopHint.reset()
            }
            val dockScrollMotion = rememberFloatingDockScrollMotion(
                resetKey = dockRouteKey,
                atTop = {
                    if (selectedTab == 0) {
                        val list = homeListStates[homePagerState.currentPage.coerceIn(homeListStates.indices)]
                        list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= 12
                    } else {
                        !profileScrollController.canScrollUp()
                    }
                },
                // The radio picker is an in-place overlay, not a reason to reveal a compact dock.
                lockedExpanded = !hasMusicCapsule || isClassicDock || inImportSelectMode || playlistReorderMode || songReorderMode,
                autoCollapseEnabled = appearance.dockAutoCollapse,
                onVerticalUserScroll = { delta, now ->
                    if (scrollTopHint.hasRemainingHints && !isHomeHidden && !qrLoginOpen && !showQQSceneModeDrawer) {
                        val canContinueTowardTop = if (selectedTab == 0) {
                            val list = homeListStates[homePagerState.currentPage.coerceIn(homeListStates.indices)]
                            list.firstVisibleItemIndex >= 2 ||
                                list.firstVisibleItemScrollOffset > with(density) { 120.dp.roundToPx() }
                        } else {
                            profileScrollController.canScrollUp()
                        }
                        scrollTopHint.onScroll(delta, now, canContinueTowardTop)
                    }
                }
            )

            val dockOccupiedHeightProvider: () -> Dp = remember(systemBarsBottom, hasMusicCapsule, dockScrollMotion) {
                {
                    val v = dockScrollMotion.verticalProgress().coerceIn(0f, 1f)
                    val effectiveCompact = if (dockScrollMotion.isCompactTarget) {
                        maxOf(v, 0.95f).coerceAtMost(1f)
                    } else {
                        v
                    }
                    val dockVisualHeight = if (hasMusicCapsule) {
                        androidx.compose.ui.unit.lerp(130.dp, 54.dp, effectiveCompact)
                    } else {
                        60.dp
                    }
                    systemBarsBottom + 14.dp + dockVisualHeight
                }
            }

            // 通用播放/暂停切换：首页封面卡与悬浮音乐胶囊共用，冷启动无队列时也能自动恢复会话或装入「全部音乐」开播。
            val toggleCurrentPlayback: () -> Unit = {
                val tuneApp = app
                val player = tuneApp?.musicPlayer
                if (tuneApp != null && player != null) {
                    if (homePlayerState.hasQueue &&
                        (activeRadioMode == null || homePlayerState.queueCovers.isNotEmpty())
                    ) {
                        player.togglePlayPause()
                    } else if (kugouHome && activeRadioMode != null) {
                        cloudHome?.playRadio(activeRadioMode)
                    } else if (homePlayerState.hasQueue) {
                        player.togglePlayPause()
                    } else {
                        homeScope.launch {
                            val snapshot = tuneApp.queueStore.current()
                            if (snapshot.songIds.isNotEmpty()) {
                                player.togglePlayPause()
                            } else {
                                val playlistId = tuneApp.repository.defaultPlaylistId()
                                val queueSongs = tuneApp.repository.getPlaylistSongs(playlistId)
                                if (queueSongs.isNotEmpty()) player.playQueue(queueSongs, 0, playlistId)
                            }
                        }
                    }
                }
            }

            // Tab 0: 首页视图（视差平移 + 微缩放 + 深度淡化，零模糊 120 FPS 丝滑切换）
            //
            // 2026-10-28：首页树改成【永远在组合里】，不再随 Tab 进出树。
            // 之前是 if (selectedTab == 0 || 进度 < 0.999)：点回首页的那一帧要现场把
            // 整棵树（三页横滑 + 封面轨 + 十几个玻璃层）组合+测量+布局出来，这一帧就是
            // 一个 100ms 级长任务 —— 主线程被占满的那段时间里，380ms 的转场动画和
            // 导航栏那条 spring 指示器都推不动帧，等线程空出来时补间已经算到终点，
            // 于是"点一下卡 0.1 秒、页面才开始切、底栏指示器直接瞬移"。
            // 现在构建成本只发生在冷启动那一次，之后切换只剩纯动画。
            // 完全不可见时用 drawWithContent 门控跳过绘制（采样层也不录），
            // 不会白烧 GPU；节点与滚动位置全都活着，回来时原样还在。
            // 这里用 run 只是为了留住原来那一层缩进：块本身不产生任何布局节点，
            // 首页 Box 仍然是 BoxWithConstraints 的直接子级（zIndex 的兄弟关系不变）。
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDockScrollMotion provides dockScrollMotion,
                LocalDockOccupiedHeight provides dockOccupiedHeightProvider
            ) {
            run {
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(dockScrollMotion.nestedScrollConnection)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                placeable.place(0, 0, zIndex = if (selectedTab == 0) 5f else 0f)
                            }
                        }
                        // 绘制门控：完全切到「我的」页之后，整棵首页子树连着它那十几个
                        // 液态玻璃采样层一起不画 —— 组合/测量/滚动状态全都留着，
                        // 但既不占 GPU，也不会让采样层在背后空转。
                        .drawWithContent {
                            if (homeTabDrawn) drawContent()
                        }
                        // 指针门控：首页常驻之后，它在「我的」页底下仍然活着，
                        // 「我的」页没消费掉的点击会穿到首页，触发「点空白收起搜索」之类的逻辑。
                        // 这个节点挂在首页根上，Initial 阶段先于所有子节点拿到事件，
                        // 只在完全不可见时把它们吃掉 —— 可见时一个字节都不碰。
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    // 这里刻意不用 homeTabDrawn（derivedStateOf）：指针协程
                                    // 不在组合/绘制作用域里，直接读两个原始 state 更确定。
                                    val hiddenAt = if (tabAnimMode == 0) HOME_HIDDEN_PROGRESS else 0.999f
                                    val visible = selectedTab == 0 ||
                                        tabAnimatedProgress.value < hiddenAt
                                    if (!visible) event.changes.forEach { it.consume() }
                                }
                            }
                        }
                        .graphicsLayer {
                            val p = tabAnimatedProgress.value
                            val mode = appearance.tabAnimation
                            translationX = when (mode) {
                                0 -> -p * size.width * 0.28f
                                2 -> -p * size.width * 0.12f
                                else -> 0f
                            }
                            // 淡出铺满整段转场（与转场动画同族的缓动）：原来的 1-1.5p 在进度
                            // 2/3 处就淡到 0 —— 动画还剩 1/3 时长，页面却已经没了，真机上
                            // 看着就是"渲染一半直接消失"。现在 0→1 全程均匀收尾，终点才是 0。
                            val tabAlpha = when (mode) {
                                0 -> (1f - FastOutSlowInEasing.transform(p)).coerceIn(0f, 1f)
                                2 -> smoothTabStep(1f - p)
                                else -> (1f - p).coerceIn(0f, 1f)
                            }
                            // 2026-11-05：链接导入完成的原位「淡出→落位→淡入」也走这一层 ——
                            // 首页全部内容一起弹出弹入，导航栏与背景不在此层，不受影响。
                            alpha = (tabAlpha * importSwapFade.value).coerceIn(0f, 1f)
                            val s = if (mode == 0) 1f - p * 0.04f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        // 空白点击：挂在首页**根节点**上（祖先），而不是做成同级的一层。
                        // 用户 2026-10-23：8 宫格面板展开后，点标题右侧、歌单下方的大片空白
                        // 都没反应 —— 因为同级图层在 LazyColumn 底下根本收不到点击。
                        // 祖先节点一定在命中链里：控件自己消费掉就轮不到这里，
                        // 所以「点歌单/点面板」不会误关，其余任何空白处都会关。
                        .pointerInput(inImportSelectMode, isRadioSwitchMode) {
                            detectTapGestures {
                                if (isRadioSwitchMode) {
                                    isRadioSwitchMode = false
                                } else if (inImportSelectMode) {
                                    cancelImportSelection()
                                } else {
                                    collapseSignal++
                                    app?.linkImporter?.dismiss()
                                }
                            }
                        }
                        // 用户 2026-10-31（第二轮）：排序模式的「点任何地方停止摇晃」总拦截
                        // 已上移到根容器 BoxWithConstraints（见文件顶部那层）—— 这里不再
                        // 重复挂：首页 Box 盖不到根层级的底栏，玻璃控件又各自消费点击，
                        // 在这一层拦总是慢一步。
                ) {

        // 用户 2026-10-23：面板展开时点底部导航、或左右滑页，也应该收起面板。
        // 用户 2026-10-31：切到「我的」页再回来不该还在摇晃 —— 排序模式一并退出。
        LaunchedEffect(selectedTab) {
            if (selectedTab != 0) collapseSignal++
            isRadioSwitchMode = false
            playlistReorderMode = false
            songReorderMode = false
        }
        LaunchedEffect(homePagerState.currentPage, linkedAccount?.key) { isRadioSwitchMode = false }
        androidx.activity.compose.BackHandler(
            enabled = isRadioSwitchMode && selectedTab == 0 && !isHomeHidden && !qrLoginOpen
        ) { isRadioSwitchMode = false }

        // 摇晃振幅：一旦选中任意歌单就平滑收 0（不是突然定住）。
        // 用户 2026-10-21：选了一个歌单后，"还没点够"的其余歌单也应该停止左右晃。
        // 用户 2026-10-25：歌单排序模式（菜单「歌单顺序」进入）也驱动摇晃
        // （playlistReorderMode 的声明在上方首页状态区，根 Box 拦截层也要用它）。
        val playlistWobbleAmplitude = remember { Animatable(0f) }
        val songWobbleAmplitude = remember { Animatable(0f) }
        val playlistWobbleTarget = (inImportSelectMode && selectedPlaylistIds.isEmpty() && selectedCloudPlaylistKeys.isEmpty()) ||
            playlistReorderMode
        val songWobbleTarget = songReorderMode
        LaunchedEffect(playlistWobbleTarget) {
            playlistWobbleAmplitude.animateTo(
                targetValue = if (playlistWobbleTarget) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (playlistWobbleTarget) 240 else 340,
                    easing = FastOutSlowInEasing
                )
            )
            Unit
        }
        LaunchedEffect(songWobbleTarget) {
            songWobbleAmplitude.animateTo(
                targetValue = if (songWobbleTarget) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (songWobbleTarget) 240 else 340,
                    easing = FastOutSlowInEasing
                )
            )
            Unit
        }
        val wobblePhaseState = remember { mutableFloatStateOf(0f) }
        val anyWobbleTarget = playlistWobbleTarget || songWobbleTarget
        LaunchedEffect(anyWobbleTarget) {
            if (!anyWobbleTarget &&
                playlistWobbleAmplitude.value <= 0.001f &&
                songWobbleAmplitude.value <= 0.001f
            ) {
                return@LaunchedEffect
            }
            var prevNanos = -1L
            while (anyWobbleTarget ||
                playlistWobbleAmplitude.value > 0.001f ||
                songWobbleAmplitude.value > 0.001f
            ) {
                withFrameNanos { frameNanos ->
                    if (prevNanos >= 0L) {
                        val dtMs = ((frameNanos - prevNanos) / 1_000_000f).coerceIn(0f, 64f)
                        wobblePhaseState.floatValue += dtMs / 400f
                    }
                    prevNanos = frameNanos
                }
            }
            Unit
        }

        // 1. 首页大标题收缩吸顶区（层级设为最底 0f，作为毛玻璃采样源，绝不悬浮盖在玻璃上）
        // 主标题的排版样式：渲染和测量必须用同一份，否则算出来的避让距离会对不上。
        val homeTitleStyle = MaterialTheme.typography.headlineLarge.copy(
            fontFamily = aospCjkFontFamily(),
            fontWeight = FontWeight.Bold
        )
        val homeTitleText = stringResource(R.string.app_title)
        val taglineText = stringResource(R.string.home_tagline)
        val taglineStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(500), fontFamily = aospCjkFontFamily())

        // 副标吸顶动画：滑到「随听」右侧、与标题基线对齐，间距固定 12dp。
        // 用 TextMeasurer 取两段文字的 baseline，动画里只做 px 插值 ——
        // 换语言或换字体都不会对不齐，也不需要在滚动时重组。
        val measurer = rememberTextMeasurer()
        val titleLayout = remember(homeTitleText, homeTitleStyle) {
            measurer.measure(AnnotatedString(homeTitleText), homeTitleStyle, maxLines = 1)
        }
        val taglineLayout = remember(taglineText, taglineStyle) {
            measurer.measure(AnnotatedString(taglineText), taglineStyle, maxLines = 1)
        }
        // 用户 2026-10-25：吸顶整体上提 4dp（38→42）——「随听」收缩态更贴状态栏。
        val titleMaxUpPx = with(density) { 42.dp.toPx() }
        val pinDx = with(density) {
            titleLayout.size.width * CollapsedTitleScale + 12.dp.toPx()
        }
        // 副标自然位置（整屏坐标）：英文 16 + 4 + 标题 44 + 4 = 68dp，再加顶部 14dp。
        val taglineNaturalTop = systemBarsTop + 82.dp
        val pinDy = with(density) {
            val boxH = 44.dp.toPx()
            val titleBaseline =
                (boxH - titleLayout.size.height) / 2f + titleLayout.getLineBaseline(0)
            // 标题绕容器中心缩到 0.65 并上移 32dp 贴住状态栏下沿之后，它的基线落在这里。
            val pinnedBaseline =
                boxH / 2f + (titleBaseline - boxH / 2f) * CollapsedTitleScale - titleMaxUpPx
            // 目标：把副标搬到标题右侧、与标题基线对齐（绝对坐标），再折算成位移。
            val targetTopAbs = systemBarsTop.toPx() + 14.dp.toPx() + 20.dp.toPx() +
                pinnedBaseline - taglineLayout.getLineBaseline(0)
            targetTopAbs - taglineNaturalTop.toPx()
        }

        // 首页大标题层（「随听」+ 英文 + 中文副标）。
        // 用户 2026-10-23：这一层不能留在条目区外面 ——
        //   zIndex 0f 会被淡化带吞掉；2f 会盖到毛玻璃卡上面；
        //   而淡化带（0.9f）和玻璃卡（2f）都在 HomePagerSection 的 pager Box 里，
        //   外面这一层无论写多少都插不进它俩中间。
        // 所以整层改成槽位传给 HomePagerSection，由它挂在 0.95f：淡化带之上、
        // 页标题（1f）与玻璃卡（2f）之下。玻璃卡滑过时文字被盖住，
        // 再靠采样层 homeTextBackdrop 折射出来，而不是浮在玻璃上。
        val homeHeaderSlot: @Composable () -> Unit = {
            Box(
                Modifier
                    .fillMaxWidth()
                    // 绝对位置钉死在 δ+14，不随主体上移；pager 顶在 δ+98-58*collapse，
                    // 这里反向补 -84dp + 58dp*collapse，任何收缩进度下都和原来一帧不差。
                    // （58 与 contentCollapseShift 同步：用户 2026-10-25 吸顶整体上提 4dp）
                    .offset {
                        IntOffset(
                            0,
                            (-84.dp + 58.dp * homeCollapse.floatValue).roundToPx()
                        )
                    }
                    .padding(start = systemBarsLeft + 20.dp, end = systemBarsRight + 20.dp)
                    // 高度盖住副标（16 + 4 + 44 + 4 + 16 = 84dp），
                    // 否则副标会画到 layer 边界外，采样层里被裁掉。
                    .height(84.dp)
                    .layerBackdrop(homeTextBackdrop, reuseRecordedLayer = true)
            ) {
            Column(Modifier.fillMaxWidth()) {

                // 英文副标：高度 16dp（平滑渐隐随手渐进，绝不在第一帧突兀消失）
                Text(
                    "YOUR PRIVATE COLLECTION",
                    modifier = Modifier
                        .height(16.dp)
                        .graphicsLayer {
                            val c = homeCollapse.floatValue
                            val fadeProgress = (c / 0.85f).coerceIn(0f, 1f)
                            alpha = (1f - FastOutSlowInEasing.transform(fadeProgress)) * homePageAlpha.value
                            translationY = -fadeProgress * 16.dp.toPx()
                        },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = AndroidAospLatinFontFamily
                )

                // 间距适度缩短：英文底边到主标题顶边 = 4.dp
                Spacer(Modifier.height(4.dp))

                // 主标题 44dp 高度容器：与右上角 50dp 控件严格平行共轴（几何中心 Y = systemBarsTop + 56.dp）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        homeTitleText,
                        modifier = Modifier
                            // 2026-10-29 用户：左上角「随听」两个大字整体再上移 1dp（累计 -2dp）。
                            .offset(y = (-2).dp)
                            .graphicsLayer {
                            val c = homeCollapse.floatValue
                            // 全程跟手柔和上推收缩，绝不半路断层瞬移
                            val titlePhase = (c / 0.85f).coerceIn(0f, 1f)
                            val titleProgress = FastOutSlowInEasing.transform(titlePhase)
                            val titleScale = lerp(1f, CollapsedTitleScale, titleProgress)
                            scaleX = titleScale
                            scaleY = titleScale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            translationY = -titleMaxUpPx * titleProgress
                            alpha = homePageAlpha.value
                        },
                        style = homeTitleStyle,
                        maxLines = 1
                    )
                }

            }

            // 副标：跟标题同一个采样层（homeTextBackdrop），位置在 δ+68dp
            TuningTagline(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 68.dp)
                    .graphicsLayer {
                        val c = homeCollapse.floatValue
                        val slideProgress = FastOutSlowInEasing.transform((c / 0.85f).coerceIn(0f, 1f))
                        val riseProgress = EaseInOut.transform(c)
                        translationX = pinDx * slideProgress
                        translationY = pinDy * riseProgress
                        alpha = homePageAlpha.value
                    },
                style = taglineStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }

        // 2. 首页主体：顶部电台玻璃卡 + 下半区两页横滑（为你推荐 / 我的歌单）。
        //    纵向滚动交给每一页自己的 LazyColumn —— 外层再叠一层纵向滚动容器，两套手势会
        //    互相抢焦，表现就是"滑一半跳页"。
        val playPlaylistById: (Long) -> Unit = remember {
            { playlistId ->
                scope.launch {
                    val queue = app?.repository?.getPlaylistSongs(playlistId).orEmpty()
                    if (queue.isNotEmpty()) {
                        app?.musicPlayer?.playQueue(queue, 0, playlistId)
                    }
                }
            }
        }
        val selectPlaylistFromRadioSwitch: (Long) -> Unit = remember {
            { playlistId ->
                isRadioSwitchMode = false
                homeScope.launch {
                    val tuneApp = app ?: return@launch
                    val queue = tuneApp.repository.getPlaylistSongs(playlistId)
                    if (queue.isEmpty()) {
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context,
                            "这个歌单没有歌曲，继续播放当前内容",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                        return@launch
                    }
                    tuneApp.musicPlayer.playQueue(queue, 0, playlistId)
                }
            }
        }

        // 用户 2026-10-25：吸顶整体上提 4dp（54→58）—— 收缩态 pager（含淡化带与
        // 页标题吸顶位）整体更高一点；静止页面（collapse=0）位置不变。
        val contentCollapseShift = with(density) { 58.dp.toPx() }
        Column(
            Modifier
                .fillMaxSize()
                .zIndex(if (homeMenuOpen) 15f else 0f)
                // 标题收缩上移时，整片主体内容协同上移 54dp，使页标题（为你推荐）能够稳稳吸在「随听」正下方
                .offset {
                    IntOffset(0, -(homeCollapse.floatValue * contentCollapseShift).roundToInt())
                }
        ) {
            // 顶端占位：标题区实际高度 = 14(上边距) + 16(英文) + 4 + 44(主标题) + 4 + 16(中文副标)
            // = 98dp。pager 就从副标下沿开始，淡化带才能紧贴「随听」下方；电台卡仍在
            // δ+118，差出来的 20dp 由 headerTopInset 补。
            Spacer(Modifier.height(systemBarsTop + 98.dp))

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Reserve the full collapse distance up front. Changing the pager's measured
                    // height on every scroll pixel remeasures its lazy lists while the header is
                    // collapsing. The extra area starts below the screen and moves into view.
                    .layout { measurable, constraints ->
                        val extra = contentCollapseShift.roundToInt().coerceAtLeast(0)
                        val child = measurable.measure(constraints.copy(
                            minHeight = constraints.minHeight + extra,
                            maxHeight = constraints.maxHeight + extra
                        ))
                        layout(child.width, constraints.maxHeight) { child.place(0, 0) }
                    }
                    .zIndex(
                        maxOf(
                            glassTouchManager.getZIndex("radio", 1f),
                            glassTouchManager.getZIndex("playlist", 1f)
                        )
                    )
            ) {
                val homePageColor = profilePageColor(MaterialTheme.colorScheme)
                HomePagerSection(
                    uiMaterialMode = appearance.glassMaterialMode,
                    appIconStyle = appearance.appIconStyle,
                    // 用户 2026-11-01：封面点击 —— 当前歌暂停/继续，别的歌播放。
                    currentSongId = homePlayerState.songId,
                    playingQueuePlaylistId = homePlayerState.queuePlaylistId,
                    scrollNavigation = scrollNavigation,
                    isPlaying = homePlayerState.isPlaying,
                    onToggleCurrentPlayback = { app?.musicPlayer?.togglePlayPause() },
                    playlists = playlists,
                    libraryLoaded = libraryLoaded,
                    songs = songs,
                    rowBackdrop = playlistRowBackdrop,
                    menuBaseBackdrop = addButtonBackdrop,
                    titleBackdrop = playlistTextBackdrop,
                    listBackdrop = playlistListBackdrop,
                    captureListBackdrop = {
                        !isHomeHidden && homeTabDrawn &&
                            (dockGlassMounted ||
                                inImportSelectMode || playlistReorderMode || songReorderMode ||
                                addButtonPinProgress.value > 0.001f)
                    },
                    contentStart = systemBarsLeft + 20.dp,
                    contentEnd = systemBarsRight + 20.dp,
                    topInset = systemBarsTop,
                    bottomInset = systemBarsBottom,
                    dockBottomFadeStrength = { 1f - dockAnimation.value.coerceIn(0f, 1f) },
                    onDetailPlayTopChanged = { detailPlayTopPx = it },
                    inImportSelectMode = inImportSelectMode,
                    selectedIds = selectedPlaylistIds,
                    selectedCloudKeys = selectedCloudPlaylistKeys,
                    onToggleCloudSelect = { key -> if (key in selectedCloudPlaylistKeys) selectedCloudPlaylistKeys.remove(key) else selectedCloudPlaylistKeys.add(key) },
                    wobblePhase = { wobblePhaseState.floatValue },
                    wobbleAmplitude = playlistWobbleAmplitude.value,
                    songWobbleAmplitude = songWobbleAmplitude.value,
                    isRadioSwitchMode = isRadioSwitchMode,
                    onSelectPlaylistFromSwitch = selectPlaylistFromRadioSwitch,
                    onToggleSelect = { id ->
                        if (selectedPlaylistIds.contains(id)) selectedPlaylistIds.remove(id)
                        else selectedPlaylistIds.add(id)
                    },
                    onOpenPlaylist = onOpenPlaylistDetail,
                    onPlayPlaylist = playPlaylistById,
                    onPlaySongs = { queue, index -> app?.musicPlayer?.playQueue(queue, index) },
                    cloud = cloudHome,
                    platformName = linkedPlatformName,
                    onCollapseChange = { homeCollapse.floatValue = it },
                    // 用户 2026-10-25：歌单排序模式开关 → 摇晃振幅跟随。
                    // 用户 2026-10-31：状态提升后这里就是单一事实源，宿主拦截层直接读写它。
                    reorderMode = playlistReorderMode,
                    onReorderModeChanged = { playlistReorderMode = it },
                    // 用户 2026-11-06：歌曲「音乐顺序」排序模式 + 歌曲编辑入口。
                    songReorderMode = songReorderMode,
                    onSongReorderModeChanged = { songReorderMode = it },
                    onOpenEditSong = onOpenEditSong,
                    // 用户 2026-11-07（任务6）：菜单展开状态上报（加号让层用）。
                    onMenuOpenChanged = { homeMenuOpen = it },
                    onScrollActiveChanged = onHomeScrollActiveChanged,
                    // 用户 2026-10-31（第二轮）：歌单卡 Initial 打标回调 → 根拦截层抬起判定用。
                    onReorderCardGesture = { reorderCardGesture.value = it },
                    onImportSelectCardGesture = { importSelectCardGesture.value = it },
                    headerHeight = activeHeaderHeight,
                    headerSlot = homeHeaderSlot,
                    // 用户 2026-10-29：电台区整体上提过 10dp，又按要求改回 20dp。
                    // 副标行盒在 δ+82..98、卡顶 δ+118 —— 副标字墨底（δ+96.7）到卡顶 = 21.3dp。
                    // 副标本身不动：headerSlot 的 -84dp 定位与 headerTopInset 无关。
                    headerTopInset = 20.dp,
                    scrimColor = homePageColor,
                    onHeaderExit = { homeHeaderExit.floatValue = it },
                    pagerState = homePagerState,
                    listStates = pagerListStates,
                    collapseShift = 58.dp,
                    pageAlpha = homePageAlpha,
                    searchSource = displayedSearch,
                    searchResults = activeSearchResults?.songs.orEmpty(),
                    searchLoading = displayedSearch != null && activeSearchResults?.loading != false,
                    searchIncomplete = activeSearchResults?.incomplete == true,
                    searchAccounts = searchAccounts,
                    searchState = searchState,
                    onRestoreSearch = restoreSearchSource,
                    onSearchDialogHostChanged = { searchSongDialogHost = it },
                    onSearchPlatform = { platform ->
                        requestedSearchAccount = searchAccounts.firstOrNull { it.platform == platform }?.key
                    },
                    searchResultsAlpha = { searchResultsAlpha.value },
                    headerContent = {
                        // 左上角电台玻璃卡 + 右侧封面轨道 / QQ 音乐 V21 横滑大卡区：
                        // 作为列表的头一项参与滚动，下滑时整块被推上去（下方留位由列表首项占位负责，1:1 对齐）。
                        // Observe the threshold, not every pixel: otherwise the capture node
                        // redraws (and records) the entire radio/QQ carousel on each shallow drag.
                        val headerInView by remember { derivedStateOf { homeCollapse.floatValue < 0.995f } }
                        val headerVisible = !isHomeHidden && homeTabDrawn && headerInView &&
                            (homePagerState.settledPage == 0 || homePagerState.currentPage == 0)
                        androidx.compose.runtime.CompositionLocalProvider(LocalHomeHeaderActive provides headerVisible) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .zIndex(glassTouchManager.getZIndex("radio", 1f))
                                .layerBackdrop(
                                    homeCarouselBackdrop,
                                    reuseRecordedLayer = true,
                                    captureEnabled = { !isHomeHidden && homeTabDrawn && headerInView }
                                )
                        ) {
                            if (activeQQHeroState != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            homeCoverBottomPx = pos.y + coords.size.height.toFloat()
                                        }
                                ) {
                                    QQForYouHeroSection(
                                        state = activeQQHeroState,
                                        cloudHome = cloudHome,
                                        playerState = homePlayerState,
                                        startPadding = systemBarsLeft + 20.dp,
                                        endPadding = systemBarsRight + 20.dp,
                                        onOpenCardDetail = { cardTitle, cardSongs ->
                                            // 「每日30首 / 百万收藏 / 歌手漫游 / 新歌推荐」三行式歌曲列表详情页：
                                            // 顶部 5 卡与放大镜保持可见，下方内容先 180ms 淡淡消失 → 切入对应歌曲页并回顶 → 再 260ms 淡淡淡入。
                                            if (!daily30DetailOpening) {
                                                daily30DetailOpening = true
                                                homeScope.launch {
                                                    try {
                                                        scrollNavigation.listAlpha.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                                                        cloudHome?.openRemoteSongs(cardTitle, cardSongs, fromHeroCard = true)
                                                        if (homePagerState.currentPage != 0) {
                                                            homePagerState.scrollToPage(0)
                                                        }
                                                        homeListStates[0].scrollToItem(0)
                                                        withFrameNanos { }
                                                        scrollNavigation.listAlpha.animateTo(1f, tween(230, easing = FastOutSlowInEasing))
                                                    } finally {
                                                        scrollNavigation.listAlpha.snapTo(1f)
                                                        daily30DetailOpening = false
                                                    }
                                                }
                                            }
                                        },
                                        onOpenMoreModes = { showQQSceneModeDrawer = true },
                                        onOpenPlayer = {
                                            onOpenPlayer(
                                                ContainerSourceSpec.fallback(
                                                    view.width.toFloat().coerceAtLeast(1080f),
                                                    view.height.toFloat().coerceAtLeast(2400f),
                                                    density.density
                                                )
                                            )
                                        },
                                        scrollNavigation = scrollNavigation,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(start = systemBarsLeft + 20.dp)
                                    .songReturnHighlight(
                                        scrollNavigation = scrollNavigation,
                                        matches = scrollNavigation.highlightIsHeader && scrollNavigation.highlightQQCard == null,
                                        peakScale = 1.05f
                                    )
                                    .trackGlassTouch("radio", glassTouchManager)
                            ) {
                            val currentPlaylistName = remember(
                                playlists,
                                homePlayerState.queuePlaylistId,
                                appearance.languageTag,
                                activeRadioMode
                            ) {
                                if (activeRadioMode != null) {
                                    activeRadioMode?.title.orEmpty()
                                } else {
                                    playlists.find { it.playlist.id == homePlayerState.queuePlaylistId }?.playlist?.name
                                        ?: context.getString(R.string.home_all_music)
                                }
                            }
                            val preview = rememberRadioCardPreview(
                                app?.radioPreviews, cloudHome, activeRadioMode, homePlayerState
                            )
                            androidx.compose.runtime.key(linkedAccount?.key) {
                            RadioCoverCarousel(
                                state = preview?.state ?: homePlayerState,
                                preview = preview,
                                confirmedSongId = homePlayerState.songId,
                                onDefaultCoverChanged = onDefaultCoverChanged,
                                onCoverBottomChanged = { homeCoverBottomPx = it },
                                backdrop = radioCardBackdrop,
                                playlistName = currentPlaylistName,
                                onSelectSong = { songId -> app?.musicPlayer?.playFromQueue(songId) },
                                // 2026-11-07：拖动封面轨切歌 = 切歌手势，暂停时保持暂停不自动起播。
                                onSelectSongFromDrag = { songId ->
                                    app?.musicPlayer?.playFromQueue(songId, preservePause = true)
                                },
                                playbackRevision = { app?.musicPlayer?.playbackRequestRevision ?: 0L },
                                onRestartCurrent = {
                                    if (preview != null) preview.play() else app?.musicPlayer?.restartTrack()
                                },
                                onOpenPlayer = { source ->
                                    if (preview != null) preview.play() else onOpenPlayer(source)
                                },
                                onTogglePlayPause = { if (preview != null) preview.play() else toggleCurrentPlayback() },
                                activeSourceId = activeSourceSpec?.sourceId,
                                transitionProgress = transitionProgress,
                                coverRotation = if (preview == null) coverRotation else null,
                                isSwitchMode = isRadioSwitchMode,
                        onPanelGesture = { radioPanelGesture.value = it },
                                onToggleSwitchMode = { isRadioSwitchMode = !isRadioSwitchMode },
                                onCloseSwitchMode = { isRadioSwitchMode = false },
                                activeRadioMode = cardRadioMode,
                                // 冷启动正在装电台（红心等）时，卡片不能闪「添加音乐」空态。
                                radioLoading = cloudHome?.radioLoading == true,
                                onSelectRadioMode = startRadioMode,
                                // 用户 2026-10-23：8 个场景面板是酷狗账号专属的。
                                // 没登录时点切换按钮只让下面的歌单晃一晃（isRadioSwitchMode
                                // 本来就是摇晃开关），不弹面板、也不会真的去播歌。
                                switchPanelEnabled = kugouHome,
                                // 上次退出时队列非空 → 恢复是异步的，这一瞬间还没歌。
                                // 先别画空态，等恢复完；真·空库才立刻显示「添加音乐呦~」。
                                expectQueueRestore = remember {
                                    val prefs = app?.getSharedPreferences(
                                        "pocket_tune_state",
                                        Context.MODE_PRIVATE
                                    )
                                    (prefs?.getInt("queue_size", 0) ?: 0) > 0
                                },
                                modifier = Modifier.matchParentSize()
                            )
                            }
                            }
                            }
                        }
                        }
                    }
                )
            }
        }

        val baseControlsTop = systemBarsTop + controlsTopFromStatusBar

        // 首页右上角：下载按钮 → 点击往左分裂出 消息框+粘贴圆+下载按钮（再点一下回归）
        // 恢复原始稳定容器：无离屏硬件层切线断层，无图层坐标脱节，确保液态毛玻璃质感纯正通透。
        // 下滑时跟着顶部电台区一起上移、淡出（用户 2026-10-22：这些控件都应该往上移）。
        if (!headerControlsHidden) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = systemBarsRight + 20.dp, top = baseControlsTop)
                    .fillMaxWidth()
                    .height(50.dp)
                    // 用户 2026-10-23：副标 zIndex=2，这里的粘贴链接在它下面一层，
                    // 副标收起到右上角时会压住输入框。控件抬到 3 层，永远在副标之上。
                    .zIndex(3f)
                    .graphicsLayer {
                        // 跟电台区 1:1 上移（之前只跟 0.35，看着像"掉队"）；
                        // 淡出节奏与英文标题完全一致，且不再留一层玻璃阴影。
                        // 用户 2026-10-24：再乘二级页转场的整页透明度 —— 进二级页时
                        // 这排控件跟标题、玻璃卡一个节拍淡出，回来时一起淡入。
                        translationY = -homeHeaderExit.floatValue
                        alpha = (1f - homeCollapse.floatValue * 2.2f).coerceIn(0f, 1f) *
                            homePageAlpha.value
                    }
            ) {
                GlassMessageInput(
                    backdrop = messageBackdrop,
                    modifier = Modifier.fillMaxSize(),
                    importWorking = linkImportStatus is LinkImporter.Status.Working,
                    collapseSignal = collapseSignal,
                    onExpandedChange = { isMessageInputExpanded = it },
                    onControlGesture = { messageControlGesture.value = it },
                    onSubmit = { text ->
                        // 传宿主 Activity：抖音直连失败时用 WebView 真浏览器兜底解析。
                        app?.linkImporter?.submit(text, context as? Activity)
                    }
                )
            }

            // 链接导入状态玻璃：从右上角下载按钮向左下方分裂出玻璃圆球 → 展开成 50dp 高紧凑胶囊，
            // 纯净展示解析/下载/成功/失败状态，支持拖动+按压+点击立即收起。
            GlassImportStatus(
                status = linkImportStatus,
                backdrop = messageBackdrop,
                onDismiss = { app?.linkImporter?.dismiss() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        end = systemBarsRight + 20.dp,
                        top = baseControlsTop
                    )
                    .graphicsLayer {
                        translationY = -homeHeaderExit.floatValue
                        alpha = (1f - homeCollapse.floatValue * 2.2f).coerceIn(0f, 1f) *
                            homePageAlpha.value
                    }
            )
        }

        // 多选确认：把这首歌写进所有被选中的歌单。
        // 确认入口是"我的歌单"右侧那个加号原地变成的勾（见下方 GlassAddButton），
        // 这样用户的手指不需要在屏幕上找第二个按钮。
        val confirmImportSelection: () -> Unit = {
            val sId = pendingImportSongId
            if (sId != null && (selectedPlaylistIds.isNotEmpty() || selectedCloudPlaylistKeys.isNotEmpty())) {
                val picked = selectedPlaylistIds.toList()
                val cloudPicked = selectedCloudPlaylistKeys.toList()
                scope.launch {
                    picked.forEach { plId ->
                        app?.repository?.addSongToPlaylist(plId, sId)
                    }
                    if (cloudPicked.isNotEmpty()) {
                        val repository = app?.repository
                        if (repository != null) repository.addSongToPlaylist(repository.defaultPlaylistId(), sId)
                        val prefs = context.getSharedPreferences("cloud_playlist_local_songs", Context.MODE_PRIVATE)
                        val edit = prefs.edit()
                        cloudPicked.forEach { key -> edit.putStringSet(key, prefs.getStringSet(key, emptySet()).orEmpty() + sId.toString()) }
                        edit.apply()
                    }
                    Toast.makeText(context, "已加入 ${picked.size + cloudPicked.size} 个歌单", Toast.LENGTH_SHORT).show()
                    pendingImportSongId = null
                    selectedPlaylistIds.clear()
                    selectedCloudPlaylistKeys.clear()
                    app?.linkImporter?.dismiss()
                }
            }
        }

        // 加号圆钮（50dp）与封面条下方那条 50dp 的页标题带**完全同高同轴**：
        // 电台区 δ+118..+270（封面圆 136dp 居中，底边 δ+262）→ 标题带 δ+276..+326
        // → 「全部音乐」卡片 δ+340。于是封面底→圆顶 = 14dp，圆底→卡片顶 = 14dp，
        // 而圆钮中心 δ+301 也正好是「为你推荐 / 我的歌单」和右侧三点的中心线。
        // 搜索入口：离开「我的歌单」后，加号在原地交叉淡化成搜索圆钮 ——
        // 用户 2026-10-22：滑到「为你推荐」时，右边那个加号要变成搜索按钮。
        // 搜索入口：只有停在「我的歌单」页时才是加号；在「为你推荐」页原地交叉淡化成搜索圆钮。
        // 歌单页的索引固定为第 2 页（索引 1），第 1 页为「为你推荐」（索引 0）。
        val playlistPageIndex = 1
        // 用户 2026-11-05：链接解析完成**不再自动横滑**（横滑又快又生硬，用户明确不要了）。
        // 改成「原位淡出 → 无动画落位到「我的歌单」→ 淡入」的交叉过渡（importSwapFade
        // 的声明在首页状态区，首页根 Box 的 graphicsLayer 在绘制阶段读它）：
        //   · 淡出淡入罩住首页整块内容（大标题/电台卡/封面轨/pager/页标题带/右上控件组），
        //     底部导航栏与背景层不在这个 Box 里，保持原样（用户点名的保留项）；
        //   · 落位是无动画的 scrollToPage，页面切换完全藏在全透明的谷底里，
        //     「为你推荐」几个字跟着内容一起淡出、再以「我的歌单」淡入；
        //   · 落位后晃动多选、右上角加号变勾的流程与原来完全一致。
        LaunchedEffect(pendingImportSongId) {
            if (pendingImportSongId == null) return@LaunchedEffect
            if (selectedTab != 0 || tabAnimatedProgress.value > 0.001f) {
                // 用户 2026-11-06：解析还没完成时用户切去了「我的」页（或其二级页：显示语言 /
                // 主题 / UI 材质 …）。完成后不能把人晾在那边 —— 除背景外整体淡出（首页、
                // 「我的」页、底栏一起，底栏指示器从「我的」跳回首页的瞬切也藏在谷底里），
                // 谷底里无动画切回首页 Tab +「我的歌单」页（切 Tab 会顺带把「我的」二级页
                // 复位回根页），再整体淡入；落位后歌单晃动多选、加号变勾的流程不变。
                importFadeAll = true
                try {
                    importSwapFade.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                    selectedTab = 0
                    tabAnimatedProgress.snapTo(0f)
                    profileNavigationResetRequest++
                    hideBottomDockForProfilePage = false
                    homePagerState.scrollToPage(playlistPageIndex)
                    androidx.compose.runtime.withFrameNanos { }
                    androidx.compose.runtime.withFrameNanos { }
                    importSwapFade.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                } finally {
                    importSwapFade.snapTo(1f)
                    importFadeAll = false
                }
            } else if (homePagerState.currentPage != playlistPageIndex) {
                importSwapFade.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                homePagerState.scrollToPage(playlistPageIndex)
                importSwapFade.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            }
        }
        // Follow the continuous pager position, including cancelled drags, instead of
        // switching at currentPage's halfway boundary and starting a second animation.
        val reorderActive = playlistReorderMode || songReorderMode
        val reorderOrImportPinned = inImportSelectMode || reorderActive
        val searchEntryProgress = if (reorderOrImportPinned || addButtonPinProgress.value > 0.001f) 0f else
            (1f - (homePagerState.currentPage + homePagerState.currentPageOffsetFraction))
                .coerceIn(0f, 1f)
        LaunchedEffect(homePagerState.settledPage, playlistPageIndex) {
            if (homePagerState.settledPage == playlistPageIndex) clearHomeSearch()
        }
        val addButtonSize = 50.dp
        val addMenuHeight = 280.dp
        val addMenuWidth = 176.dp
        // 圆心对齐上方封面底边与第一行歌曲封面顶边之间的中点。
        // 用户 2026-11-05：未登录改为对齐「电台封面底边(δ+262) ↔ 提示大卡顶边(δ+343.2，
        // 已与「我的歌单」第一张歌单卡顶边平行)」的中点 = δ+302.6，加号/放大镜整体上移
        // 12dp；已登录保持 δ+314.6 原位一模不动。
        val buttonCenterY = (if (cloudHome == null) systemBarsTop + 302.6.dp else systemBarsTop + 314.6.dp) + headerExtraDp
        val buttonTopY = buttonCenterY - addButtonSize / 2f
        // Only read continuous header motion in offset/graphicsLayer, never in the home
        // composition. When changing QQ/Kugou layouts the fade threshold must change too.
        val addButtonFadeStartPx = with(density) { (185.dp + headerExtraDp).toPx() }
        val addButtonFadeLengthPx = with(density) { 70.dp.toPx() }
        val buttonMotion = remember(contentCollapseShift, addButtonFadeStartPx, addButtonFadeLengthPx) {
            HomeHeaderControls(homeHeaderExit, homeCollapse, contentCollapseShift, addButtonFadeStartPx, addButtonFadeLengthPx)
        }
        val pinnedButtonYPx = with(density) { (systemBarsTop + 44.dp).toPx() }
        val detailSearchOpen = homePagerState.currentPage == 0 &&
            cloudHome?.openedCollectionTitle != null && cloudHome.openedCollectionKind != "playlist"
        val detailSearchTargetReady by remember(detailSearchOpen) {
            derivedStateOf { !detailSearchOpen || (homeCoverBottomPx.isFinite() && detailPlayTopPx.isFinite()) }
        }
        val detailSearchTarget by remember(detailSearchOpen, buttonMotion, density, buttonCenterY) {
            derivedStateOf {
                if (!detailSearchOpen) return@derivedStateOf 0.dp
                if (!detailSearchTargetReady) return@derivedStateOf (-12).dp
                val currentCenter = with(density) { buttonCenterY.toPx() } - buttonMotion.shiftPx
                with(density) { ((homeCoverBottomPx + detailPlayTopPx) * 0.5f - currentCenter).toDp() }
                    .coerceIn((-80).dp, 0.dp)
            }
        }
        val detailSearchShift = remember { Animatable(if (detailSearchOpen) detailSearchTarget.value else 0f) }
        // 2026-11-07 用户（乙4 任务1）：进二级页的第一帧必须就在黄金比例位，全程零跳变。
        // 旧链路的毛病：打开瞬间 detailPlayTopPx 还是 NaN，目标先落 -12dp 兜底位并 snapTo；
        // 等二级页「全部播放」行布局回报真值后再 snapTo 一次 —— 兜底位比真位偏上，
        // 用户看到的就是「先偏高、突然向下一跳」。修法：真值未就绪期间把放大镜 alpha
        // 压到 0（此刻整页还在黑窗/淡入最早期，看不见），就绪后直接从正确位置淡入；
        // 500ms 兜底放行，防个别页面永远量不到导致放大镜消失。
        var detailSearchGrace by remember { mutableStateOf(false) }
        LaunchedEffect(detailSearchOpen) {
            if (detailSearchOpen) {
                detailSearchGrace = false
                delay(500)
                detailSearchGrace = true
            } else {
                detailSearchGrace = false
            }
        }
        // Both pages share one glass body during a swipe. Its small excursion returns to
        // the same rest height at either end; detail pages keep their measured offset.
        val magnifierRestShift = if (detailSearchOpen) detailSearchTarget else 0.dp
        val searchMorphLiftPx = 0f
        LaunchedEffect(magnifierRestShift, detailSearchOpen) {
            // 放大镜上移/下移一律走顺滑位移动画，绝不瞬间跳位：
            // ① 进二级页（如「解读你的今日歌单」或发现页二级页）：若整页处于淡出黑窗则等淡入起拍再动，
            //    且首次冷启动等待 detailPlayTopPx 测量就绪，一次性从原位顺滑上移至对齐位；
            // ② 二级页开着时在「为你推荐」↔「我的歌单」来回滑动：加号与放大镜变形伴随顺滑下移/上移。
            if (detailSearchOpen && homePageAlpha.value < 0.99f) {
                androidx.compose.runtime.snapshotFlow { homePageAlpha.value }.first { it > 0.02f }
            }
            if (detailSearchOpen && !detailPlayTopPx.isFinite()) {
                kotlinx.coroutines.withTimeoutOrNull(140) {
                    androidx.compose.runtime.snapshotFlow { detailPlayTopPx.isFinite() }.first { it }
                }
            }
            detailSearchShift.animateTo(
                magnifierRestShift.value,
                tween(if (detailSearchOpen) 300 else 260, easing = FastOutSlowInEasing)
            )
            Unit
        }
        // 乙4v2 任务4：控件淡出必须比毛玻璃卡片+两张封面**慢**。卡片层在 headerExit 走满
        // headerTravelPx（20+152+6.6+22 = 200.6dp，progress 0.8→1.0 即最后 40dp）时消失完；
        // 旧窗口 [170, 220]dp 会在吸顶收缩段（totalHeaderShift = headerExit + collapse*58）
        // 提前归零 —— 卡片还没消失完控件先没了。新窗口 [185, 255]dp：起点比卡片的淡出起点
        // （160.5dp）晚，终点 255dp 在卡片完成点（200.6dp）之后、且仍在上限 258.6dp（满吸顶）
        // 之内 —— 卡片先消失完，控件随后才消失完。加号与放大镜共用这份窗口。
        val addButtonHidden = buttonMotion.hidden
        var pinInPlaceFade by remember { mutableStateOf(false) }
        var reorderCheckSticky by remember { mutableStateOf(false) }
        var selectDismissSticky by remember { mutableStateOf(false) }
        var selectHadSelectionSticky by remember { mutableStateOf(false) }
        if (reorderActive) {
            reorderCheckSticky = true
            selectDismissSticky = false
            selectHadSelectionSticky = false
        } else if (inImportSelectMode) {
            reorderCheckSticky = false
            selectDismissSticky = true
            selectHadSelectionSticky = selectedPlaylistIds.isNotEmpty() || selectedCloudPlaylistKeys.isNotEmpty()
        }
        LaunchedEffect(reorderOrImportPinned) {
            val curNormalAlpha = buttonMotion.alpha
            if (reorderOrImportPinned) {
                pinInPlaceFade = curNormalAlpha <= 0.05f
                addButtonPinProgress.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            } else {
                val fadeInPlace = curNormalAlpha <= 0.05f
                pinInPlaceFade = fadeInPlace
                addButtonPinProgress.animateTo(
                    0f,
                    tween(if (fadeInPlace) 240 else 340, easing = FastOutSlowInEasing)
                )
                pinInPlaceFade = false
                reorderCheckSticky = false
                selectDismissSticky = false
                selectHadSelectionSticky = false
            }
            Unit
        }

        // 实时空间检测：卡片垂直中心与加号中心对齐，在上方空间受限时平滑贴紧顶部安全区，杜绝从加号底下突兀伸出
        val targetPanelTop = maxOf(
            systemBarsTop + 56.dp,
            buttonCenterY - addMenuHeight / 2f
        )

        // 核心修复：加号圆钮容器严格稳定在原地 buttonTopY（绝不因展开点击而产生任何位移跳跃），
        // 加号圆钮在原地顺滑逆时针旋转 45° 变叉叉；淡化区展开严格继承消融比例，杜绝诈尸高亮与层级暴增！
        val pinP = addButtonPinProgress.value
        val isPinAnimatingOrActive = reorderOrImportPinned || pinP > 0.001f
        val fadeInPlaceActive = !reorderOrImportPinned && isPinAnimatingOrActive &&
            (pinInPlaceFade || buttonMotion.alpha <= 0.05f)
        if ((!addButtonHidden || isPinAnimatingOrActive) && searchEntryProgress < 1f) {
            val pinnedInPlace = (pinInPlaceFade && isPinAnimatingOrActive) || fadeInPlaceActive
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = systemBarsRight + 20.dp)
                    .offset {
                        val effectiveShift = if (pinnedInPlace) 0f else buttonMotion.shiftPx * (1f - pinP)
                        IntOffset(
                            0,
                            ((buttonTopY.toPx() - effectiveShift + detailSearchShift.value.dp.toPx())
                                .coerceAtLeast(pinnedButtonYPx) - searchMorphLiftPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        clip = false
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        val normalAlpha = buttonMotion.alpha
                        val effectiveAlpha = if (pinnedInPlace) pinP else normalAlpha + (1f - normalAlpha) * pinP
                        alpha = effectiveAlpha * homePageAlpha.value *
                            (if (scrollNavigation.contentOnlyJump) scrollNavigation.listAlpha.value else 1f)
                    }
                    .zIndex(
                        // 用户 2026-11-07（任务6）：弹出菜单展开期间加号让层到歌单页之下
                        // —— 菜单（含「包含歌单」长子面板）跟随卡片上移经过右上区域时
                        // 不再被加号盖住。列表行在该区域本就被顶部淡化带/边缘模糊大幅
                        // 淡出，不会出现生硬遮挡；多选/排序/还原态固定在最高层 120f 之上。
                        if (isPinAnimatingOrActive) 120f
                        else if (homeMenuOpen) -1f
                        else 12f
                    )
            ) {
                GlassAddButton(
                    backdrop = if (isPinAnimatingOrActive) pinnedAddBackdrop else addButtonBackdrop,
                    collapseSignal = collapseSignal,
                    panelTopOffset = targetPanelTop - buttonTopY,
                    enabled = searchEntryProgress == 0f,
                    searchGlyphProgress = searchEntryProgress,
                    onExpandedChange = { expanded ->
                        isAddMenuExpanded = expanded
                    },
                    // 链接/相册导入后的多选模式：加号原地旋转变叉叉，选歌单后向左分身出确认勾；
                    // 向下滚动淡出消失时保留当前图标组合淡出，回到顶部时恢复为加号。
                    selectMode = inImportSelectMode || (fadeInPlaceActive && selectDismissSticky),
                    selectionCount = if (inImportSelectMode) {
                        selectedPlaylistIds.size + selectedCloudPlaylistKeys.size
                    } else if (fadeInPlaceActive && selectDismissSticky && selectHadSelectionSticky) {
                        1
                    } else {
                        0
                    },
                    onConfirmSelection = confirmImportSelection,
                    onCancelSelection = cancelImportSelection,
                    // 歌单/音乐顺序模式：加号原地淡出淡入变成勾并固定在最顶层，点勾退出排序。
                    reorderMode = reorderActive || (fadeInPlaceActive && reorderCheckSticky),
                    onConfirmReorder = {
                        playlistReorderMode = false
                        songReorderMode = false
                    },
                    onConfirmControlGesture = { importSelectConfirmGesture.value = it },
                    onMenuControlGesture = { addMenuControlGesture.value = it },
                    onImportVideo = { uri ->
                        scope.launch {
                            val repository = app?.repository ?: return@launch
                            try {
                                val newSongId = repository.importLocalVideo(uri)
                                pendingImportSongId = newSongId
                                selectedPlaylistIds.clear()
                                selectedCloudPlaylistKeys.clear()
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    e.message ?: "视频读取失败",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )
            }
        }

        // 搜索圆钮：与加号完全同一个锚点和跟随规则，只是换成搜索图标；
        // 点一下往左长出 150dp 胶囊输入框（几何照搬右上角的「粘贴链接」）。
        if (searchEntryProgress >= 1f && !addButtonHidden) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = systemBarsRight + 20.dp)
                    .offset {
                        IntOffset(
                            0,
                            ((buttonTopY.toPx() - buttonMotion.shiftPx + detailSearchShift.value.dp.toPx())
                                .coerceAtLeast(pinnedButtonYPx) - searchMorphLiftPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        clip = false
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        // 与加号完全同一套淡出：滑过淡化带就一起让位，不留看不见的可点区域。
                        // 用户 2026-10-24：再乘二级页转场的整页透明度，进二级页时跟着一起淡。
                        alpha = searchEntryProgress * buttonMotion.alpha * homePageAlpha.value *
                            (if (scrollNavigation.contentOnlyJump) scrollNavigation.listAlpha.value else 1f) *
                            // 乙4 任务1：二级页黄金位真值未就绪（500ms 兜底未到）时先隐形，
                            // 就绪后从正确位置淡入 —— 淡入第一帧就在对齐位，零跳变。
                            (if (!detailSearchTargetReady && !detailSearchGrace && homePageAlpha.value < 0.5f) 0f else 1f)
                        // 用户 2026-10-23：搜索按钮之前是"从右边滑出来"，要求原地淡入淡出。
                        // 这里只做一点点缩放呼吸，位置一动不动。
                        val entry = 0.92f + 0.08f * searchEntryProgress
                        scaleX = entry
                        scaleY = entry
                    }
                    .zIndex(12f)
            ) {
                GlassSearchInput(
                    backdrop = addButtonBackdrop,
                    placeholder = "搜索歌曲",
                    onSubmit = {
                        requestedSearchAccount = null
                        homeSearchQuery = it.trim()
                        if (homeSearchQuery.isNotEmpty() && app != null) {
                            searchState.preload(homeSearchQuery, searchAccounts, retryUnavailable = true)
                        }
                    },
                    searchActive = homeSearchQuery.isNotBlank(),
                    onClear = ::clearHomeSearch
                )
            }
        }
            }
        } // 结束 Tab 0: 首页视图

        // 平台选择弹窗，常驻在 zIndex 110f（高于底栏 100f）
        loginPickerHost?.let { picker ->
            Box(Modifier.fillMaxSize().zIndex(110f)) {
                PlatformPickerDialog(
                    uiMaterialMode = picker.materialMode,
                    backdrop = picker.backdrop,
                    progress = loginPickerProgress,
                    onDismiss = picker.onDismiss,
                    onPick = picker.onPick
                )
            }
        }
        accountsHost?.let { dialog ->
            Box(Modifier.fillMaxSize().zIndex(110f)) { dialog() }
        }
        // Song dialogs share the root modal layer, outside the dock's nested-scroll parent.
        searchSongDialogHost?.let { dialog ->
            Box(Modifier.fillMaxSize().zIndex(110f)) { dialog() }
        }
        // 音乐灵动岛设置抽屉：提升至根层级 zIndex 115f 直接覆盖在悬浮导航栏（100f）之上，
        // 展开/关闭抽屉时导航栏既不自动展开也不淡出淡入。
        islandDrawerHost?.let { drawer ->
            Box(Modifier.fillMaxSize().zIndex(115f)) { drawer() }
        }

        // 全屏扫码/登录页：提升至独立顶层 zIndex 130f（高于平台选择弹窗 110f 与底栏 100f）
        // 这样「我的」页无需在退出瞬间在 120f 与 5f 之间来回切换 zIndex，
        // 从扫码页退出时，「我的」页始终在 5f，弹窗始终在 110f，首帧绝不消失闪现！
        loginScreenHost?.let { screen ->
            Box(Modifier.fillMaxSize().zIndex(130f)) {
                screen()
            }
        }

            // Tab 1: 我的视图（视差平移 + 微缩放 + 深度淡化，零模糊 120 FPS 丝滑切换）
            // Compose both tabs before the navigation bar accepts its first interaction.
            run {
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(dockScrollMotion.nestedScrollConnection)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                placeable.place(0, 0, zIndex = if (selectedTab == 1) 5f else 0f)
                            }
                        }
                        .drawWithContent {
                            if (profileTabVisible) drawContent()
                        }
                        .layerBackdrop(
                            profileContentBackdrop,
                            captureEnabled = {
                                profileBackdropCoordinator.drawTick
                                profileTabVisible && !isHomeHidden && !qrLoginOpen
                            },
                            reuseRecordedLayer = true
                        )
                        .graphicsLayer {
                            val p = tabAnimatedProgress.value
                            val mode = appearance.tabAnimation
                            translationX = when (mode) {
                                0 -> (1f - p) * size.width * 0.28f
                                2 -> (1f - p) * size.width * 0.12f
                                else -> 0f
                            }
                            alpha = (when (mode) {
                                0 -> ((p - 0.2f) * 1.25f).coerceIn(0f, 1f)
                                2 -> smoothTabStep(p)
                                else -> p.coerceIn(0f, 1f)
                            }) * profilePageAlpha.value
                            val s = if (mode == 0) 0.96f + p * 0.04f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (selectedTab != 1) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalProfileScrollController provides profileScrollController,
                        LocalProfileBackdropCoordinator provides profileBackdropCoordinator
                    ) {
                        ProfileHubScreen(
                            systemBarsTop = systemBarsTop,
                            systemBarsBottom = systemBarsBottom,
                            appearance = appearance,
                            playerState = homePlayerState,
                            defaultCoverVariant = defaultCoverVariant,
                            coverRotation = coverRotation,
                            onTogglePlayPause = toggleCurrentPlayback,
                            onPrevious = { app?.musicPlayer?.previous() },
                            onNext = { app?.musicPlayer?.next() },
                            onUpdateAppearance = onUpdateAppearance,
                            onDetailVisibilityChanged = { hideBottomDockForProfilePage = it },
                            onIslandDrawerVisibilityChanged = { islandDrawerOpen = it },
                            onIslandDrawerHostChanged = { islandDrawerHost = it },
                            navigationResetRequest = profileNavigationResetRequest,
                            onLoginPickerVisibilityChanged = { loginPickerOpen = it },
                            onLoginPickerHostChanged = { loginPickerHost = it },
                            onAccountsHostChanged = { accountsHost = it },
                            dismissLoginPickerRequest = dismissLoginPickerRequest,
                            loginPickerProgress = loginPickerProgress,
                            onQrLoginVisibilityChanged = { qrLoginOpen = it },
                            onLoginScreenHostChanged = { loginScreenHost = it },
                            // 用户 2026-10-30（第六十一轮）：二级页转场的容器里要**从一开始就是这一页
                            // 自己的背景**。宿主根层那条背景（首页/我的那一档）已经被录进
                            // homeContentBackdrop，这里把同一个录制层传下去，让容器直接把它画进来 ——
                            // 像素和页面落定后完全一致，也不用再起第二份流光渲染。
                            flowBackdrop = contentBackdrop
                        )
                    }
                }
            }

        // 选歌单模式下拦住底栏的点击（它是根层级，空白点击层盖不到）：
        // 点底栏等同点空白 —— 退出选择，歌曲保留在「全部音乐」。
        // 注意：这一层**不着色**，用户明确要求选歌单时整屏（含底栏）不要再发灰。
        if (inImportSelectMode) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = systemBarsLeft, end = systemBarsRight)
                    .height(floatingBottom + if (hasMusicCapsule) 144.dp else 72.dp)
                    .zIndex(105f)
                    .pointerInput(Unit) {
                        detectTapGestures { cancelImportSelection() }
                    }
            )
        }

        // 上次闪退过的话，启动时把堆栈摆出来（没崩过就完全不可见）。
        // 这个项目不接 adb，闪退原因只能靠它带出来（见 CrashReport.kt）。
        var crashText by remember { mutableStateOf(readLastCrash(context)) }
        val report = crashText
        if (report != null) {
            CrashReportDialog(
                text = report,
                onDismiss = {
                    clearLastCrash(context)
                    crashText = null
                }
            )
        }

        // The platform picker owns one full-window scrim above both profile and dock.
        // Never raise the profile's opaque page background over the dock to show a dialog.

        // A single pane supplies the full glass silhouette at every slider position.
        // 采样 dockCombinedBackdrop，实时物理折射从下方滑过的歌单、标题与封面！
        // 用户 2026-11-05：玻璃态接通（按住指示器变液态玻璃 / 点击切换指示器滑行中）时，
        // 底栏层级提到左右两颗悬浮跳转钮（zIndex 101f）之上；静止/吸底维持 100f 原状
        //（按钮在底栏之上不变）。102f 仍低于选歌单拦截层与登录遮罩的 105f，模态覆盖不变。
        val activeList = homeListStates[homePagerState.currentPage.coerceIn(homeListStates.indices)]
        val showScrollTop by remember(activeList) {
            derivedStateOf { activeList.firstVisibleItemIndex > 0 || activeList.firstVisibleItemScrollOffset > 8 }
        }
        val songDirection by remember(scrollNavigation, homePagerState, homePlayerState.songId, cloudHome) {
            derivedStateOf {
                val page = homePagerState.currentPage.coerceIn(homeListStates.indices)
                val owner = cloudHome?.playingHome
                if (owner != null && owner !== cloudHome && owner.playingCollectionKind != "playlist") 1
                else scrollNavigation.direction(page, homePlayerState.songId, homeListStates[page])
            }
        }
        var scrollJumpRunning by remember { mutableStateOf(false) }
        fun jumpWithFade(
            keepHeader: Boolean = false,
            fadeSectionTitle: Boolean = true,
            fromProfile: Boolean = false,
            onArrived: (() -> Unit)? = null,
            action: suspend () -> Unit
        ) {
            if (scrollJumpRunning) return
            scrollJumpRunning = true
            homeScope.launch {
                scrollNavigation.contentOnlyJump = keepHeader && fadeSectionTitle
                try {
                    if (fromProfile) {
                        profilePageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                        homePageAlpha.snapTo(0f)
                        tabAnimatedProgress.snapTo(0f)
                        selectedTab = 0
                        hideBottomDockForProfilePage = false
                    } else if (keepHeader) {
                        scrollNavigation.listAlpha.animateTo(0f, tween(165, easing = FastOutSlowInEasing))
                    } else {
                        homePageAlpha.animateTo(0f, tween(165, easing = FastOutSlowInEasing))
                    }
                    action()
                    androidx.compose.runtime.withFrameNanos { }
                    if (keepHeader) {
                        scrollNavigation.listAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                    } else {
                        homePageAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                    }
                    onArrived?.invoke()
                } finally {
                    withContext(kotlinx.coroutines.NonCancellable) {
                        if (fromProfile) profilePageAlpha.snapTo(1f)
                        homePageAlpha.snapTo(1f)
                        scrollNavigation.listAlpha.snapTo(1f)
                        scrollNavigation.contentOnlyJump = false
                        scrollJumpRunning = false
                    }
                }
            }
        }

        val handleScrollTop: () -> Unit = {
            if (selectedTab == 0) {
                if (showScrollTop) {
                    jumpWithFade { activeList.scrollToItem(0) }
                }
            } else if (profileScrollController.canScrollUp() && !scrollJumpRunning) {
                scrollJumpRunning = true
                homeScope.launch {
                    try {
                        profilePageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                        profileScrollController.scrollToTop?.invoke()
                        androidx.compose.runtime.withFrameNanos { }
                        androidx.compose.runtime.withFrameNanos { }
                        profilePageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    } finally {
                        profilePageAlpha.snapTo(1f)
                        scrollJumpRunning = false
                    }
                }
            }
        }

        suspend fun positionSearchResult(target: SongLocation, destination: LazyListState) {
            withFrameNanos { }
            withFrameNanos { }
            val index = kotlinx.coroutines.withTimeoutOrNull(1500) {
                snapshotFlow {
                    val i = target.searchResultIndex?.invoke() ?: target.itemIndex
                    i.takeIf { target.isSourceOpen() && it >= 0 && destination.layoutInfo.totalItemsCount > it }
                }.first { it != null }
            } ?: return
            val anchor = target.searchViewportAnchor
            if (anchor != null) {
                // The starting row and its pixel offset also restore the original collapsing header.
                destination.scrollToItem(anchor.restoredFirstVisibleIndex(index), anchor.firstVisibleOffset)
                val actualRow = destination.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target.itemKey }
                if (actualRow == null || !anchor.matchesRow(actualRow.offset)) {
                    // Progressive results can change the heights or ordering above the selected row.
                    destination.scrollToItem(index, -anchor.rowTopPx)
                }
            } else {
                // Tracks advanced from the queue have no tap position; keep the old fallback.
                val viewport = destination.layoutInfo.viewportSize.height
                val top = (scrollNavigation.listTopClearPx + with(density) { 115.dp.roundToPx() })
                    .coerceAtMost(viewport / 2)
                destination.scrollToItem(index, -top)
            }
        }

        val handleLocatePlaying: () -> Unit = locate@{
            if (scrollJumpRunning) return@locate
            val songId = homePlayerState.songId
            val source = cloudHome?.discoverySourceFor(songId, homePlayerState.queuePlaylistId)
            if (source != null && songId != null && app != null) {
                val key = source.account.key
                fun stillPlaying(): Boolean =
                    app.musicPlayer.uiState.value.songId == songId && source.isPlaybackOwner &&
                        source.account.sameHomeLogin(app.authManager.loggedInAccounts.value[key])
                if (!stillPlaying()) return@locate
                fun highlight(arrived: SongLocation) {
                    scrollNavigation.triggerHighlight(
                        songId, isHeader = arrived.headerAnchorPx > 0,
                        qqCard = scrollNavigation.parseQQHeroCard(arrived.itemKey),
                        cardId = arrived.highlightCardId
                    )
                }
                val sameHome = cloudHome === source && displayedSearch == null && wantedSearch == null
                val visible = if (sameHome && selectedTab == 0 && homePagerState.currentPage == 0 && songDirection == 0)
                    scrollNavigation.resolveLocation(songId) else null
                if (visible != null && visible.isSourceOpen() && visible.atTapPosition(activeList, scrollNavigation)) {
                    highlight(visible)
                    return@locate
                }
                var arrived: SongLocation? = null
                jumpWithFade(
                    fromProfile = selectedTab != 0,
                    onArrived = { if (stillPlaying() && app.authManager.activeAccountKey.value == key)
                        arrived?.let { highlight(it) } }
                ) {
                    if (!stillPlaying()) return@jumpWithFade
                    // Change the actual signed-in account, not just a platform flag in the old UI.
                    if (app.authManager.activeAccountKey.value != key) app.authManager.setActiveAccount(key)
                    if (app.authManager.activeAccountKey.value != key) return@jumpWithFade
                    clearHomeSearch()
                    displayedSearch = null
                    recommendationsBeforeSearch = null
                    scrollNavigation.horizontalRestore = null
                    homeTargetPage = 0
                    homePagerState.scrollToPage(0)
                    arrived = scrollNavigation.positionDiscovery(source, songId, homeListStates[0]) {
                        stillPlaying() && app.authManager.activeAccountKey.value == key &&
                            selectedTab == 0 && homePagerState.currentPage == 0
                    }
                }
                return@locate
            }
            val target = scrollNavigation.resolveLocation(homePlayerState.songId)
            if (target != null && target.songId == homePlayerState.songId) {
                val qqCard = scrollNavigation.parseQQHeroCard(target.itemKey)
                val atSearchTapPosition = target.searchViewportAnchor?.let { anchor ->
                    activeList.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target.itemKey }
                        ?.let { anchor.matchesRow(it.offset) } == true
                } ?: true
                if (selectedTab == 0 && songDirection == 0 && atSearchTapPosition) {
                    if (!scrollJumpRunning) {
                        scrollNavigation.triggerHighlight(
                            songId = target.songId,
                            isHeader = target.headerAnchorPx > 0,
                            qqCard = qqCard,
                            cardId = target.highlightCardId
                        )
                    }
                } else {
                    val page = scrollNavigation.destinationPage(target, homePagerState.currentPage)
                    val destination = homeListStates[page]
                    if (selectedTab != 0) {
                        if (!scrollJumpRunning) {
                            scrollJumpRunning = true
                            homeScope.launch {
                                try {
                                    profilePageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                                    homePageAlpha.snapTo(0f)
                                    scrollNavigation.listAlpha.snapTo(0f)
                                    tabAnimatedProgress.snapTo(0f)
                                    selectedTab = 0
                                    hideBottomDockForProfilePage = false
                                    androidx.compose.runtime.withFrameNanos { }
                                    target.horizontalIndex?.let {
                                        scrollNavigation.horizontalRestore = Triple(target.itemKey, it, target.horizontalOffset)
                                    }
                                    if (page == target.page) target.restoreSource()
                                    homePagerState.scrollToPage(page)
                                    androidx.compose.runtime.withFrameNanos { }
                                    androidx.compose.runtime.withFrameNanos { }
                                    if (target.isSearchResult) {
                                        positionSearchResult(target, destination)
                                    } else {
                                        kotlinx.coroutines.withTimeoutOrNull(5000) {
                                            androidx.compose.runtime.snapshotFlow { destination.layoutInfo.totalItemsCount }
                                                .first { it > target.itemIndex }
                                        }
                                        val last = (destination.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                        if (target.highlightCardId != null) {
                                            destination.scrollToItem(target.itemIndex.coerceIn(0, last), 0)
                                            androidx.compose.runtime.withFrameNanos { }
                                            val cardTop = target.dynamicRowBounds?.invoke()?.first ?: 0
                                            val comfortTopPx = with(density) { 156.dp.roundToPx() }
                                            destination.dispatchRawDelta((cardTop - comfortTopPx).toFloat())
                                        } else {
                                            destination.scrollToItem(target.scrollIndex.coerceIn(0, last), target.scrollOffset)
                                        }
                                    }
                                    if (qqCard != null) {
                                        androidx.compose.runtime.withFrameNanos { }
                                        scrollNavigation.scrollQQHeroToCard?.invoke(qqCard)
                                    }
                                    androidx.compose.runtime.withFrameNanos { }
                                    scrollNavigation.listAlpha.snapTo(1f)
                                    homePageAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                                    scrollNavigation.triggerHighlight(
                                        songId = target.songId,
                                        isHeader = target.headerAnchorPx > 0,
                                        qqCard = qqCard,
                                        cardId = target.highlightCardId
                                    )
                                } finally {
                                    profilePageAlpha.snapTo(1f)
                                    homePageAlpha.snapTo(1f)
                                    scrollNavigation.listAlpha.snapTo(1f)
                                    scrollNavigation.contentOnlyJump = false
                                    scrollJumpRunning = false
                                }
                            }
                        }
                    } else {
                        val sourceAtTop = isHomeListAtTop(activeList.firstVisibleItemIndex, activeList.firstVisibleItemScrollOffset)
                        val heroAlreadyInPlace = qqCard != null && sourceAtTop &&
                            (scrollNavigation.isQQHeroCardVisible?.invoke(qqCard) == true)
                        val keepHeader = !target.isSearchResult && (qqCard == null || heroAlreadyInPlace) && keepHeaderForPlayingJump(
                            sourceAtTop = sourceAtTop,
                            destinationAtTop = scrollNavigation.canRestoreAtTop(target, destination)
                        )
                        val sourceTopOffset = activeList.firstVisibleItemScrollOffset.coerceIn(0, 8)
                        jumpWithFade(
                            keepHeader = keepHeader,
                            fadeSectionTitle = homePagerState.currentPage != page,
                            onArrived = {
                                scrollNavigation.triggerHighlight(
                                    songId = target.songId,
                                    isHeader = target.headerAnchorPx > 0,
                                    qqCard = qqCard,
                                    cardId = target.highlightCardId
                                )
                            }
                        ) {
                            target.horizontalIndex?.let {
                                scrollNavigation.horizontalRestore = Triple(target.itemKey, it, target.horizontalOffset)
                            }
                            if (page == target.page) target.restoreSource()
                            if (target.isSearchResult) {
                                homePagerState.scrollToPage(page)
                                positionSearchResult(target, destination)
                            } else if (keepHeader) {
                                androidx.compose.runtime.withFrameNanos { }
                                destination.scrollToItem(0, sourceTopOffset)
                                androidx.compose.runtime.withFrameNanos { }
                                homePagerState.scrollToPage(page)
                            } else {
                                homePagerState.scrollToPage(page)
                                androidx.compose.runtime.withFrameNanos { }
                                kotlinx.coroutines.withTimeoutOrNull(5000) {
                                    androidx.compose.runtime.snapshotFlow { destination.layoutInfo.totalItemsCount }
                                        .first { it > target.itemIndex }
                                }
                                val last = (destination.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                if (target.highlightCardId != null) {
                                    destination.scrollToItem(target.itemIndex.coerceIn(0, last), 0)
                                    androidx.compose.runtime.withFrameNanos { }
                                    val cardTop = target.dynamicRowBounds?.invoke()?.first ?: 0
                                    val comfortTopPx = with(density) { 156.dp.roundToPx() }
                                    destination.dispatchRawDelta((cardTop - comfortTopPx).toFloat())
                                } else {
                                    destination.scrollToItem(target.scrollIndex.coerceIn(0, last), target.scrollOffset)
                                }
                            }
                            if (qqCard != null) {
                                androidx.compose.runtime.withFrameNanos { }
                                scrollNavigation.scrollQQHeroToCard?.invoke(qqCard)
                            }
                        }
                    }
                }
            }
        }

        // 计算底栏背后当前实际背景的感知亮度（0f=纯黑, 1f=纯白），供导航栏/音乐胶囊/定位圆钮自适应加深灰色图标：
        // - 苹果流光：优先读取渲染器实测的底部 24% 像素实时亮度，并在首帧未出前以封面估算兜底；
        // - 静止背景：采样封面底部区域亮度；
        // - 绚丽歌词：根据封面色板与亮度滑杆估算底部亮度；
        // - 原版纯色或无音乐：直接使用当前页面底色亮度。
        val homeBgHasRealMusic = homePlayerState.hasQueue &&
            homePlayerState.songId != null &&
            homePlayerState.songId != 0L &&
            homePlayerState.songId != -1L &&
            homePlayerState.queueCovers.isNotEmpty()
        val activeHomeFlowKind = if (homeBgHasRealMusic) {
            com.pocket.tune.data.repo.homeFlowKind(appearance.flowHomeStyle)
        } else {
            HomeFlowKindSolid
        }
        val solidPageLuma = run {
            val c = profilePageColor(MaterialTheme.colorScheme)
            (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue).coerceIn(0f, 1f)
        }
        var estimatedCoverBottomLuma by remember { mutableFloatStateOf(solidPageLuma) }
        val isLightThemeNow = catalogColors.isLight
        LaunchedEffect(
            activeHomeFlowKind,
            homePlayerState.artworkPath,
            isLightThemeNow,
            appearance.flowBeautifulBrightness,
            solidPageLuma
        ) {
            if (activeHomeFlowKind == HomeFlowKindSolid) {
                estimatedCoverBottomLuma = solidPageLuma
                return@LaunchedEffect
            }
            val artPath = homePlayerState.artworkPath?.takeIf { it.isNotBlank() }
            if (artPath == null) {
                estimatedCoverBottomLuma = solidPageLuma
                return@LaunchedEffect
            }
            val computed = withContext(Dispatchers.Default) {
                val bmp = com.pocket.tune.ui.components.CoverBitmapCache.load(context.applicationContext, artPath)
                    ?.asAndroidBitmap()
                if (bmp == null) {
                    solidPageLuma
                } else {
                    when (activeHomeFlowKind) {
                        HomeFlowKindStatic -> {
                            com.pocket.tune.ui.player.flow.sampleBitmapRegionLuma(bmp, startYFrac = 0.72f, endYFrac = 1f)
                        }
                        1 -> {
                            val coverLuma = com.pocket.tune.ui.player.flow.sampleBitmapRegionLuma(bmp, startYFrac = 0f, endYFrac = 1f)
                            val washed = if (isLightThemeNow) {
                                val afterPrimary = coverLuma * 0.74f + 0.85f * 0.26f
                                afterPrimary * 0.86f + 0.14f
                            } else {
                                val afterPrimary = coverLuma * 0.66f + 0.15f * 0.34f
                                afterPrimary * 0.82f
                            }
                            (washed * (1f - if (isLightThemeNow) 0.25f else 0.55f)).coerceIn(0f, 1f)
                        }
                        else -> {
                            val palette = com.pocket.tune.ui.player.flow.PlayerPalette.from(bmp, light = isLightThemeNow)
                            val bColor = palette.bottom
                            val raw = 0.299f * bColor.red + 0.587f * bColor.green + 0.114f * bColor.blue
                            val brightnessScale = (appearance.flowBeautifulBrightness / 100f).coerceIn(0.3f, 1.2f)
                            (raw * brightnessScale).coerceIn(0f, 1f)
                        }
                    }
                }
            }
            estimatedCoverBottomLuma = computed
            Unit
        }
        val dockBackdropLuma = when (activeHomeFlowKind) {
            HomeFlowKindSolid -> solidPageLuma
            1 -> if (liveAppleFlowBottomLuma >= 0f) liveAppleFlowBottomLuma else estimatedCoverBottomLuma
            else -> estimatedCoverBottomLuma
        }

        // 新版双层液态玻璃悬浮导航栏（左侧 [首页|歌单|用户] + 右侧独立圆形返回定位 + 上方音乐胶囊），
        // 无音乐时自动隐藏上方音乐胶囊；音乐灵动岛抽屉覆盖在 zIndex 115f 上方，展开抽屉时不隐藏/淡出导航栏。
        val navGlassEngaged = remember { mutableStateOf(false) }
        val dockVisible = !qrLoginOpen && !showQQSceneModeDrawer
        AnimatedVisibility(
            visible = dockVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = systemBarsLeft, end = systemBarsRight)
                .height(dockHostHeight)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.place(0, 0, zIndex = if (navGlassEngaged.value) 102f else 100f)
                    }
                },
            enter = fadeIn(tween(260, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(220, easing = FastOutSlowInEasing))
        ) {
            FloatingDockAndMusicCapsule(
                activeDockTab = activeDockTab,
                onSelectDockTab = handleSelectDockTab,
                onScrollTop = handleScrollTop,
                onLocatePlaying = handleLocatePlaying,
                hasMusicCapsule = hasMusicCapsule,
                playerState = homePlayerState,
                defaultCoverVariant = defaultCoverVariant,
                coverRotation = coverRotation,
                onTogglePlayPause = toggleCurrentPlayback,
                onPrevious = { app?.musicPlayer?.previous() },
                onNext = { app?.musicPlayer?.next() },
                onOpenPlayer = onOpenPlayer,
                onBottomBadgeBoundsChanged = onBottomBadgeBoundsChanged,
                activeSourceSpec = activeSourceSpec,
                transitionProgress = transitionProgress,
                isPlayerActive = isPlayerActive,
                backdrop = dockCombinedBackdrop,
                containerColor = containerColor,
                indicatorColor = animDockIndicatorColor,
                glassEnabled = dockGlassMounted,
                dockGlassMaterial = animatedDockGlassMaterial,
                dockHighlight = Highlight.Default.copy(alpha = dockGlassPresence.coerceIn(0f, 1f)),
                dockSolidShadowProgress = (1f - dockGlassPresence).coerceIn(0f, 1f),
                backdropLuma = dockBackdropLuma,
                dockProgress = progress,
                bottomInset = bottomInset,
                bottomCornerRadius = bottomCornerRadius,
                scrollMotion = dockScrollMotion,
                onGlassEngagedChange = { navGlassEngaged.value = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showQQSceneModeDrawer && activeQQHeroState != null) {
            com.pocket.tune.ui.home.QQSceneModeDrawerOverlay(
                allModes = activeQQHeroState.allModes,
                selectedMode = activeQQHeroState.selectedMode,
                statusBar = systemBarsTop,
                navigationBar = systemBarsBottom,
                onDismiss = { showQQSceneModeDrawer = false },
                onSelectMode = { mode -> activeQQHeroState.selectSceneMode(mode, cloudHome) }
            )
        }

            } // 结束 CompositionLocalProvider(LocalDockScrollMotion)

    }
}

/**
 * 首页从"我的"页底下退场到多少进度时，就可以彻底不画、也不收指针事件了。
 *
 * 0.72 的时候 alpha 只剩 ~0.07（曲线是 FastOutSlowInEasing），肉眼基本看不见。
 * 提前停画不是洁癖：这段时间正好撞上「我的」页第一次组合（3700 行、几十个玻璃层），
 * 把 GPU 和绘制线程让出去，转场后半段才不会和它抢。
 */
private const val HOME_HIDDEN_PROGRESS = 0.72f
private val SmoothTabEasing = CubicBezierEasing(0.28f, 0.90f, 0.32f, 1.0f)
private fun smoothTabStep(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

private fun smoothStep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * 首页大标题的吸顶收缩现在由每一页自己的 LazyColumn 驱动（见 HomePagerSection 的
 * onCollapseChange），外层不再需要独立的整页滚动容器 —— 两套纵向手势会互相抢焦，
 * 表现就是"滑一半跳页"。
 */


// 预览（只留普通手机一个，避免渲染多个机型导致卡顿）
@Preview(name = "手机竖屏", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun MainHomePreview() {
    PocketTuneTheme {
        CatalogTheme {
            MainHome(
                previewSystemBarsTop = 24.dp,
                previewSystemBarsBottom = 24.dp
            )
        }
    }
}
