package com.pocket.tune.ui.home

import androidx.compose.foundation.gestures.stopScroll

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import com.pocket.tune.ui.home.DiscoverPullRefreshHeader
import com.pocket.tune.ui.home.rememberDiscoverPullRefreshConnection
import com.pocket.tune.ui.home.rememberDiscoverPullRefreshState
import com.pocket.tune.ui.player.ScrollingNameLine
import kotlin.math.absoluteValue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.lazy.LazyListScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import com.pocket.tune.ui.components.PlaylistFlClashMenu
import com.pocket.tune.ui.components.SongFlClashMenu
import com.pocket.tune.ui.components.edgeBlur
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.VectorConverter
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.PlayArrow
import com.pocket.tune.RoundedPlayArrow
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.liquify
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import com.hakim.liquify.shadow.Shadow
import com.hakim.liquify.highlight.Highlight
import com.pocket.tune.R
import com.pocket.tune.extract.SongSourceStore
import com.pocket.tune.PocketTuneApp
import androidx.compose.runtime.produceState
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.recordingKey
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.RemotePlayStore
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.pocket.tune.ui.components.flClashCardShadow
import com.pocket.tune.ui.components.isDarkCardTheme
import com.pocket.tune.ui.profile.toAccountProfile
import com.pocket.tune.ui.components.CoverImage
import androidx.compose.ui.text.font.FontFamily
import com.pocket.tune.ui.theme.aospCjkFontFamily
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.pocket.tune.auth.KugouDataService
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.ui.components.RemoteCover

/**
 * 首页下半区的两页横滑：为你推荐 / 我的歌单（2026-10-28 换序，排行榜本版不做）。
 *
 * 设计约束（用户 2026-10-22 明确）：
 * - 指示点紧挨着标题文字右侧，不贴屏幕右边；平时不可见，只在滑动时淡入，
 *   停下后延时淡出；
 * - 所有玻璃面板都用全 App 那一份材质（[LocalGlassMaterial]），换 UI 材质时一起变；
 * - 选歌单（链接导入）模式下锁在第 1 页、隐藏指示点、标题变「选择歌单」；
 * - 卡片选中态只有 scale + zIndex + 勾，不加任何主题色描边/浅色底（项目红线）。
 * - 横滑的手势区 = 顶部电台玻璃卡的底边以下整片区域（标题行也在里面）；
 * - 顶部电台卡与封面轨道跟着列表一起上移（1:1），并在标题下方的淡化带里融掉，
 *   不再被列表视口硬切出一条"隐形分割线"。
 */
private sealed class MixedSongItem {
    abstract val key: String
    abstract val songId: Long
    abstract val title: String
    data class Local(val song: Song) : MixedSongItem() {
        override val key: String get() = "lsong:${song.id}"
        override val songId: Long get() = song.id
        override val title: String get() = song.title
    }
    data class Cloud(val song: RemoteSong) : MixedSongItem() {
        override val key: String get() = "csong:${song.songId}"
        override val songId: Long get() = song.transientId()
        override val title: String get() = song.title
    }
}

private fun discoveryRailSongs(
    cloud: CloudHomeState,
    key: String,
    owner: MusicAccountKey? = cloud.discoveryAccount.key
): List<RemoteSong>? = when (key) {
    "discover:personal" -> cloud.discoverPersonal
    "discover:trend" -> cloud.discoverTrend
    "discover:new" -> cloud.discoverNewSongs
    "discover:vip" -> cloud.discoverVip
    "discover:taste" -> cloud.discoverTaste
    "discover:free" -> cloud.discoverFree
    "discover:story" -> cloud.discoverStories.map { it.song }
    else -> cloud.cachedDiscoverySections(owner).firstOrNull { it.key == key }?.songs
}

@Composable
internal fun HomePagerSection(
    uiMaterialMode: Int = 1,
    appIconStyle: String = "dark",
    // 用户 2026-11-01：封面点击 —— 当前歌暂停/继续，别的歌播放。
    currentSongId: Long? = null,
    /**
     * 当前播放队列归属的本地歌单 id（本地 playQueue 时由播放器写入；云端队列为 null）。
     * 回跳定位的兜底用它把本地歌锚到所属歌单卡上（用户 2026-11-05）。
     */
    playingQueuePlaylistId: Long? = null,
    scrollNavigation: HomeScrollNavigation,
    isPlaying: Boolean = false,
    onToggleCurrentPlayback: () -> Unit = {},
    /** 用户 2026-11-01：歌单详情打开时，三大标题 + 毛玻璃卡 + 封面轨整体淡出（退出淡回）。 */
    onDetailChromeChanged: (Boolean) -> Unit = {},
    playlists: List<PlaylistWithCount>,
    /**
     * 本地歌单库是否已经读到第一份数据。false 时「我的歌单」页什么都不画：
     * Room 的第一份数据比首帧晚几百毫秒，之前用空列表占位会先闪一张
     * 「还没有歌单」的空卡，用户明确反馈过。
     */
    libraryLoaded: Boolean = true,
    /**
     * 搜索关键字（只在「为你推荐」页生效；空串 = 正常内容）。
     * 用户在右上角搜索圆钮里提交后，整页内容切到匹配结果。
     */
    searchSource: HomeSearchSource? = null,
    searchResults: List<RemoteSong> = emptyList(),
    /** 搜索请求进行中：给结果区一个「正在搜索…」占位。 */
    searchLoading: Boolean = false,
    /** 网络中断或服务端分页异常时保留已收到的结果，并明确标记未完整。 */
    searchIncomplete: Boolean = false,
    searchAccounts: List<MusicAccount> = emptyList(),
    searchState: HomeSearchState,
    onRestoreSearch: (HomeSearchSource, List<RemoteSong>) -> Unit,
    onSearchDialogHostChanged: ((@Composable () -> Unit)?) -> Unit,
    onSearchPlatform: (MusicPlatform) -> Unit = {},
    searchResultsAlpha: () -> Float = { 1f },
    songs: List<Song>,
    rowBackdrop: Backdrop?,
    menuBaseBackdrop: Backdrop? = null,
    titleBackdrop: LayerBackdrop,
    listBackdrop: LayerBackdrop,
    captureListBackdrop: () -> Boolean = { true },
    contentStart: Dp,
    contentEnd: Dp,
    topInset: Dp = 0.dp,
    bottomInset: Dp,
    dockBottomFadeStrength: () -> Float = { 1f },
    onDetailPlayTopChanged: (Float) -> Unit = {},
    inImportSelectMode: Boolean,
    selectedIds: List<Long>,
    selectedCloudKeys: List<String>,
    onToggleCloudSelect: (String) -> Unit,
    /** 用户 2026-10-31：0..1 的摇晃相位时钟（各卡片自行换算角度/浮动，相位彼此错开）。 */
    wobblePhase: () -> Float,
    wobbleAmplitude: Float,
    songWobbleAmplitude: Float = wobbleAmplitude,
    onToggleSelect: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    isRadioSwitchMode: Boolean = false,
    onSelectPlaylistFromSwitch: (Long) -> Unit = {},
    onPlaySongs: (List<Song>, Int) -> Unit,
    /**
     * 已登录时的云端数据（每日推荐 / 榜单 / 歌单同步）。未登录传 null，
     * 三页会完全退回本地内容 —— 没账号也要能正常用。
     */
    cloud: CloudHomeState? = null,
    /** 当前登录平台名（「酷狗音乐」等），只用于文案。 */
    platformName: String = "",
    /**
     * 当前页列表的「吸顶收缩进度」0..1（0 = 完全展开，1 = 完全收缩）。
     * 首页大标题的收缩曲线由它驱动 —— 三页各有一份 LazyColumn，只有正在看的那一页
     * 说了算；切页时按 pager 的连续偏移在两页之间插值，标题不会"啪"地跳一下。
     */
    onCollapseChange: (Float) -> Unit = {},
    /** 用户 2026-10-25：「我的歌单」页排序模式的开关信号（宿主据此驱动摇晃）。 */
    onReorderModeChanged: (Boolean) -> Unit = {},
    /**
     * 用户 2026-10-31：排序模式的单一事实源（宿主持有）。电台区封面等控件在排序
     * 模式下会自己消费点击，宿主根节点的 Initial 拦截层要能直接关掉模式 ——
     * 所以状态提升到宿主，这里参数接收、回调写回。
     */
    reorderMode: Boolean = false,
    /**
     * 用户 2026-11-06：歌曲「音乐顺序」排序模式（歌曲菜单进入，点空白退出）。
     * 单一事实源同样在宿主 —— 摇晃时钟与根拦截层都在宿主层。
     */
    songReorderMode: Boolean = false,
    onSongReorderModeChanged: (Boolean) -> Unit = {},
    /** 用户 2026-11-06：歌曲菜单「编辑音乐」→ 宿主打开歌曲编辑页（editingSongId）。 */
    onOpenEditSong: (Long) -> Unit = {},
    /** 用户 2026-11-07（任务6）：任一弹出菜单展开/收起时上报宿主（加号控件让层用）。 */
    onMenuOpenChanged: (Boolean) -> Unit = {},
    onScrollActiveChanged: (Boolean) -> Unit = {},
    /**
     * 用户 2026-10-31（第二轮）：歌单卡在 Initial 阶段向宿主根拦截层打标
     * 「当前手势始于歌单卡」。根层抬起时为真就放行（长按拖动/无动作点击），
     * 为假才吞掉点击并退出排序。
     */
    onReorderCardGesture: (Boolean) -> Unit = {},
    onImportSelectCardGesture: (Boolean) -> Unit = {},
    /**
     * 顶部电台区（玻璃卡 + 封面轨道）的高度。列表第一项会留出等高的空位，
     * 电台区本身作为浮层按滚动量 1:1 上移 —— 于是它看起来就是列表的头一项。
     */
    headerHeight: Dp = 0.dp,
    /**
     * 电台区顶部留白。pager 现在从中文副标下沿（systemBarsTop + 98dp）就开始，
     * 而电台卡仍在 δ+118 —— 差的这 20dp 就靠它补上；这样淡化带能紧贴副标，
     * 内容一滑进标题下方就融掉，而不是等到 118dp 才消失。
     */
    headerTopInset: Dp = 0.dp,
    /**
     * 首页大标题层（「随听」+ 英文副标 + 中文副标）。
     *
     * 用户 2026-10-23：这一层以前是画在条目区外面（MainActivity 的根 Box）的，结果只有两种下场 ——
     * zIndex 写 0f 就被本文件的淡化带吞掉，写 2f 就盖到毛玻璃卡上面变成贴纸；
     * 因为淡化带（0.9f）和玻璃卡（2f）都是这一个 pager Box 的子节点，外面那层的 zIndex
     * 再怎么写都插不进它俩中间。所以改成槽位传进来，挂在 0.95f：
     * 淡化带之上、页标题（1f）与玻璃卡（2f）之下 —— 玻璃卡滑过时文字被盖住，
     * 再靠 homeTextBackdrop 被折射出来，而不是浮在玻璃上面。
     */
    headerSlot: @Composable () -> Unit = {},
    /** 「我的歌单」标题条的高度（标题会从电台区下方一直上移到这条贴住顶部）。 */
    sectionTitleHeight: Dp = SectionTitleHeight,
    /** 淡化带的底色：必须是页面背景色，否则融不掉。 */
    scrimColor: Color = Color.Unspecified,
    /** 顶部电台区被推上去的像素数（0..headerHeight），供外部按钮跟随。 */
    onHeaderExit: (Float) -> Unit = {},
    /** 电台卡 + 封面轨道。单实例，由调用方提供（内部会整体上移 + 淡出）。 */
    headerContent: @Composable () -> Unit = {},
    /**
     * pager 与三页列表状态。由调用方 hoist 到 Tab 切换之外，
     * 这样从「我的」回到首页时列表还停在原处，不会重建后先跳一下再回顶。
     */
    pagerState: PagerState = rememberPagerState(pageCount = { PageCount }),
    listStates: List<LazyListState> = remember {
        List(PageCount) { LazyListState() }
    },
    /**
     * 进/出二级页的整页透明度。用户 2026-10-24 把它 hoist 到 MainActivity：
     * 动画由 DiscoverPage 的 openDetail/closeDetail 驱动，MainActivity 的右上下载控件、
     * 导入状态与搜索圆钮读同一份值 —— 标题、玻璃卡、封面、列表、按钮全走同一个节拍，
     * 只有底栏不参与（用户定稿：进二级页时除导航栏外整页淡出，再连二级页一起淡入）。
     */
    /** 首页坍缩上移距离：与宿主 Column 的 offset 行程一致，用于补齐短列表底部可滚出导航栏遮挡的余量。 */
    collapseShift: Dp = 58.dp,
    pageAlpha: Animatable<Float, AnimationVector1D>,
    modifier: Modifier = Modifier
) {
    val collapseReporter = rememberUpdatedState(onCollapseChange)
    val exitReporter = rememberUpdatedState(onHeaderExit)
    val density = LocalDensity.current
    val maxCollapsePx = with(density) { CollapseDistance.toPx() }
    // 电台区 + 顶部留白 + 标题上间距一起走完，标题条正好到 pager 顶边；再多走
    // SectionTitlePinLift：越过顶边继续上收，最终贴住「随听」折叠态正下方、淡化带上沿
    // （用户 2026-10-24：页标题不能停在淡化带里）。
    val headerTravelPx = with(density) {
        (headerTopInset + headerHeight + SectionTitleTopGap + SectionTitlePinLift).toPx()
    }
    // 标题条紧跟在电台区下面：电台区占了 0..headerHeight，标题条就占
    // headerHeight..headerHeight+sectionTitleHeight，列表内容再从它下面开始。
    // （旧写法把标题条又往下推了一个自身高度，导致「我的歌单」压在 hero 卡片上。）
    // 2026-10-22：标题条整体上移 6dp，让「为你推荐 / 我的歌单」和右侧
    // 那三个点跟右上角加号圆钮**同一条中心线**；卡片再单独下移 8dp，
    // 使「全部音乐」到加号的上下间距都是 14dp（上：封面底→圆顶，下：圆底→卡片顶）。
    val titleTopPx = with(density) { (headerTopInset + headerHeight + SectionTitleTopGap).toPx() }
    // 列表首项的占位高度 = 电台区（含顶部留白）+ 标题条 + 标题条到卡片的那 14dp。
    val listTopSpacer = headerTopInset + headerHeight + SectionTitleTopGap + sectionTitleHeight + SectionContentTopGap
    // The logged-out playlist header can be 12dp (no sources) or 30dp (icons).
    // Share its measured height so the discovery card aligns in both cases.
    var loggedOutSourceHeaderHeight by remember { mutableStateOf(30.dp) }
    // 电台区实际上移了多少像素：只在 graphicsLayer / offset 里读，滚动时零重组。
    val headerExit = remember { mutableFloatStateOf(0f) }

    // 进/出二级页的整页透明度 pageAlpha 由 MainActivity hoist 传入（见参数注释）：
    // 标题层、页标题、毛玻璃卡、列表与右上角按钮全用这一份，保证「除底栏外
    // 一起淡出、一起淡入」是同一个节拍（用户 2026-10-24 定稿的转场）。

    /*
     * 收缩进度只有一个出口，且必须同时满足两件事：
     * ① 列表自身滚动时逐帧跟手 —— 绝不能加 tween，否则手指已经在动、标题慢半拍发飘；
     * ② 左右翻页时不跳变 —— 用 pager 的连续页码在两页各自的进度之间插值，
     *    标题跟着手指一起过渡，松手停稳那一刻就已经落在新页的进度上。
     *    （早先的写法是"停稳后再补间 220ms"，会被滚动量首次发出的当前值当场打断，
     *     等于白做，还会在换页瞬间硬切一次。）
     */
    // 用户 2026-11-01：详情打开时三大标题 + 毛玻璃卡 + 封面轨的整体淡出淡入
    // （时长与详情内容自身的 130ms 出 / 160ms 入完全同拍）。
    var detailChromeHidden by remember { mutableStateOf(false) }
    val detailChromeAlpha = remember { Animatable(1f) }
    val resolverContext = androidx.compose.ui.platform.LocalContext.current

    val latestSearchSource by rememberUpdatedState(searchSource)
    val searchQuery = searchSource?.query.orEmpty()
    androidx.compose.runtime.SideEffect {
        cloud?.attachedScrollNavigation = scrollNavigation
        scrollNavigation.mountedHome = cloud
        scrollNavigation.mountedSearch = searchSource != null
        scrollNavigation.locationResolver = resolver@{ songId ->
            // 优先判定：若当前正在播放本地歌单队列（playingQueuePlaylistId != null），
            // 归属明确为「我的歌单」页（page = 1）对应歌单，决不可掉入发现页兜底被拐到首页（page = 0）！
            val qPlId = playingQueuePlaylistId
            if (qPlId != null) {
                val sIdx = songs.indexOfFirst { it.id == songId }
                return@resolver SongLocation(
                    songId = songId, page = 1, itemKey = "lsong:$songId",
                    itemIndex = listStates[1].layoutInfo.visibleItemsInfo.firstOrNull { it.key == "lsong:$songId" }?.index ?: ((if (sIdx >= 0) sIdx else 0) + 3),
                    scrollIndex = listStates[1].firstVisibleItemIndex,
                    scrollOffset = listStates[1].firstVisibleItemScrollOffset,
                    closedAnchorKey = "local:$qPlId",
                    isSourceOpen = { scrollNavigation.isLocalPlaylistOpen?.invoke(qPlId) == true },
                    restoreSource = {
                        scrollNavigation.openLocalPlaylistById?.invoke(qPlId)
                    }
                )
            }
            val c = cloud
            if (c != null) {
                val playing = c.playingHome ?: c
                val playSongs = playing.playingCollectionSongs
                val songIdx = playSongs.indexOfFirst { it.transientId() == songId }
                val targetPlaylist = playing.playingCloudPlaylist?.takeIf { c.playlistAccount(it) != null }
                val isCloudPlaylist = playing.playingCollectionKind == "playlist"
                if (isCloudPlaylist && targetPlaylist != null && songIdx < 0) {
                    val importedIds = resolverContext.getSharedPreferences(
                        "cloud_playlist_local_songs",
                        android.content.Context.MODE_PRIVATE
                    ).getStringSet(targetPlaylist.homeKey, emptySet<String>()).orEmpty()
                    if (songId.toString() in importedIds || songs.any { it.id == songId }) {
                        val importedKey = "imported_lsong:$songId"
                        return@resolver SongLocation(
                            songId = songId, page = 1, itemKey = importedKey,
                            itemIndex = listStates[1].layoutInfo.visibleItemsInfo.firstOrNull { it.key == importedKey }?.index ?: 3,
                            scrollIndex = listStates[1].firstVisibleItemIndex,
                            scrollOffset = listStates[1].firstVisibleItemScrollOffset,
                            closedAnchorKey = targetPlaylist.homeKey,
                            isSourceOpen = {
                                c.openedCollectionKind == "playlist" && c.openedPlaylistKey == targetPlaylist.homeKey
                            },
                            restoreSource = {
                                if (c.openedCollectionKind != "playlist" || c.openedPlaylistKey != targetPlaylist.homeKey) {
                                    c.restoreCloudPlaylistDetail(targetPlaylist, playSongs)
                                }
                            }
                        )
                    }
                }
                if (songIdx >= 0) {
                    val playingSong = playSongs[songIdx]
                    val origin = playing.playingOrigin
                    if (origin is SearchPlayingSource) {
                        val source = origin.source
                        val key = source.remoteItemKey(playingSong)
                        val currentItemIndex = {
                            val results = searchState.resultsFor(source)?.songs
                            val i = (results ?: playSongs).indexOfFirst { source.remoteItemKey(it) == key }
                            if (i >= 0) SearchSongsFirstItemIndex + i else -1
                        }
                        val anchor = origin.viewportAnchor?.takeIf { it.itemKey == key }
                        val state = listStates[0]
                        return@resolver SongLocation(
                            songId = songId, page = 0, itemKey = key,
                            itemIndex = currentItemIndex().takeIf { it >= 0 } ?: (SearchSongsFirstItemIndex + songIdx),
                            scrollIndex = state.firstVisibleItemIndex, scrollOffset = state.firstVisibleItemScrollOffset,
                            isSearchResult = true,
                            searchViewportAnchor = anchor,
                            searchResultIndex = currentItemIndex,
                            isSourceOpen = {
                                latestSearchSource == source && c.openedCollectionTitle == null && !c.showChannelDirectory
                            },
                            restoreSource = {
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionTitle != null) c.closeCollection()
                                onRestoreSearch(source, playSongs)
                            }
                        )
                    }
                    val sourcePlatform = playingSong.platform
                    val sourceSections = c.cachedDiscoverySections(playingSong.accountKey).filter { it.hasContent }
                    val sourceRailIndex = sourceSections.indexOfFirst { section ->
                        section.title == playing.playingCollectionTitle &&
                            section.songs.any { it.transientId() == songId }
                    }
                    val platformRail = sourceSections.getOrNull(sourceRailIndex)
                    val playingTitle = playing.playingCollectionTitle
                    if (isCloudPlaylist && targetPlaylist == null) return@resolver null
                    // 1) 直接在 QQ 顶部 5 张推荐卡（猜你喜欢 / 每日30首 / 百万收藏 / 歌手漫游 / 新歌推荐）上点击播放：
                    //    精准回到对应顶部卡片并执行单卡放大回弹，绝不误跳进三行歌曲二级页。
                    if (!isCloudPlaylist && origin is PlayingSourceOrigin.QQHeroCard) {
                        val qqHeroCard = origin.card
                        return@resolver SongLocation(
                            songId = songId,
                            page = 0,
                            itemKey = "qq:hero:${qqHeroCard.name}",
                            itemIndex = 0,
                            scrollIndex = 0,
                            scrollOffset = 0,
                            headerAnchorPx = headerTravelPx.roundToInt(),
                            isSourceOpen = {
                                c.discoveryAccount.platform == MusicPlatform.QQ_MUSIC &&
                                    (c.openedCollectionTitle == null || c.openedCollectionKind == "playlist") &&
                                    !c.showChannelDirectory
                            },
                            restoreSource = {
                                c.selectDiscoveryPlatform(MusicPlatform.QQ_MUSIC)
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionKind != "playlist" && c.openedCollectionTitle != null) {
                                    c.closeCollection()
                                }
                            }
                        )
                    }
                    // 2) 直接在 QQ「专属乐流」双列瀑布流卡片（单曲卡右下角三角 / 歌单卡右下角三角 / 方块三行卡曲目）上点击播放：
                    //    精准回到该瀑布流卡片所在滚动位置并执行单卡放大回弹；卡片已在屏内时点击无反应。
                    if (!isCloudPlaylist && origin is PlayingSourceOrigin.QQWaterfall) {
                        val qqFeed = c.qqRecommendFeed
                        val resolvedCardId = if (origin.cardId.startsWith("song:")) {
                            val cand = "song:${playingSong.songId}"
                            if (qqFeed?.waterfallItems?.any { it.id == cand } == true) cand else origin.cardId
                        } else {
                            origin.cardId
                        }
                        val gridKey = "qq:waterfall:grid"
                        val fallbackGridIdx = (qqFeed?.modules?.size ?: 0) * 2 + 2
                        val gridItem = listStates[0].layoutInfo.visibleItemsInfo.firstOrNull { it.key == gridKey }
                        val gridIdx = gridItem?.index ?: fallbackGridIdx
                        val comfortTopPx = with(density) { 156.dp.roundToPx() }
                        val savedBounds = scrollNavigation.waterfallCardBounds[resolvedCardId]
                        val targetOff = savedBounds?.let { (cardTop, _) -> (cardTop - comfortTopPx).coerceAtLeast(0) } ?: 0
                        return@resolver SongLocation(
                            songId = songId,
                            page = 0,
                            itemKey = gridKey,
                            itemIndex = gridIdx,
                            scrollIndex = origin.scrollIndex?.takeIf { resolvedCardId == origin.cardId } ?: gridIdx,
                            scrollOffset = if (resolvedCardId == origin.cardId && origin.scrollIndex != null)
                                origin.scrollOffset else targetOff,
                            discoveryAccount = playing.account.key,
                            tapTopPx = origin.cardTopPx?.takeIf { resolvedCardId == origin.cardId },
                            highlightCardId = resolvedCardId,
                            minVisibleTopPx = 0,
                            dynamicRowBounds = { scrollNavigation.waterfallCardBounds[resolvedCardId] },
                            isSourceOpen = {
                                c.discoveryAccount.platform == MusicPlatform.QQ_MUSIC &&
                                    (c.openedCollectionTitle == null || c.openedCollectionKind == "playlist") &&
                                    !c.showChannelDirectory
                            },
                            restoreSource = {
                                c.selectDiscoveryPlatform(MusicPlatform.QQ_MUSIC)
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionKind != "playlist" && c.openedCollectionTitle != null) {
                                    c.closeCollection()
                                }
                            }
                        )
                    }
                    // 3) 在三行式歌曲二级详情页（discover:detail）内点击曲目或「全部播放」：
                    //    无论是否已退出二级页，定位均精准回到该三行歌曲二级页对应列并放大高亮该曲。
                    if (!isCloudPlaylist && origin is PlayingSourceOrigin.DiscoveryDetail) {
                        val detailTitle = origin.title
                        val detailSongs = origin.songs.ifEmpty { playSongs }
                        val detailIdx = detailSongs.indexOfFirst { it.transientId() == songId }.takeIf { it >= 0 } ?: songIdx
                        val col = detailIdx / 3
                        val row = detailIdx % 3
                        val rOffset = with(density) { (64.dp * row).roundToPx() }
                        val rHeight = with(density) { 64.dp.roundToPx() }
                        val heroDetailTitles = setOf("每日30首", "百万收藏", "歌手漫游", "新歌推荐")
                        return@resolver SongLocation(
                            songId = songId,
                            page = 0,
                            itemKey = "discover:detail",
                            itemIndex = listStates[0].layoutInfo.visibleItemsInfo.firstOrNull { it.key == "discover:detail" }?.index ?: 1,
                            scrollIndex = 0,
                            scrollOffset = 0,
                            rowOffset = rOffset,
                            rowHeight = rHeight,
                            horizontalIndex = col,
                            horizontalItemIndex = col,
                            isSourceOpen = {
                                c.discoveryAccount.platform == sourcePlatform &&
                                    c.openedCollectionKind != "playlist" &&
                                    c.openedCollectionTitle == detailTitle &&
                                    !c.showChannelDirectory
                            },
                            restoreSource = {
                                if (sourcePlatform in c.discoveryPlatforms) {
                                    c.selectDiscoveryPlatform(sourcePlatform)
                                }
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionKind == "playlist" || c.openedCollectionTitle != detailTitle) {
                                    c.openRemoteSongs(
                                        detailTitle.ifBlank { "专区" },
                                        detailSongs,
                                        fromHeroCard = detailTitle in heroDetailTitles
                                    )
                                }
                            }
                        )
                    }
                    val isDetail = c.discoveryAccount.platform == sourcePlatform &&
                        c.openedCollectionTitle != null &&
                        c.openedCollectionKind != "playlist" &&
                        c.openedCollectionTitle == playingTitle &&
                        !c.showChannelDirectory
                    val useDiscoveryDetail = playing.playingCollectionKind == "discovery" &&
                        playingTitle != "全部音乐" &&
                        sourcePlatform != MusicPlatform.KUGOU &&
                        sourcePlatform != MusicPlatform.QQ_MUSIC &&
                        sourcePlatform in c.discoveryPlatforms &&
                        platformRail == null
                    if (isDetail || useDiscoveryDetail) {
                        val col = songIdx / 3
                        val row = songIdx % 3
                        val rOffset = with(density) { (64.dp * row).roundToPx() }
                        val rHeight = with(density) { 64.dp.roundToPx() }
                        return@resolver SongLocation(
                            songId = songId, page = 0, itemKey = "discover:detail",
                            itemIndex = listStates[0].layoutInfo.visibleItemsInfo.firstOrNull { it.key == "discover:detail" }?.index ?: 1,
                            scrollIndex = listStates[0].firstVisibleItemIndex,
                            scrollOffset = listStates[0].firstVisibleItemScrollOffset,
                            rowOffset = rOffset,
                            rowHeight = rHeight,
                            horizontalIndex = col,
                            horizontalItemIndex = col,
                            isSourceOpen = {
                                c.discoveryAccount.platform == sourcePlatform &&
                                    c.openedCollectionKind != "playlist" &&
                                    c.openedCollectionTitle != null &&
                                    c.openedCollectionTitle == playingTitle &&
                                    !c.showChannelDirectory
                            },
                            restoreSource = {
                                if (sourcePlatform in c.discoveryPlatforms) {
                                    c.selectDiscoveryPlatform(sourcePlatform)
                                }
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionKind == "playlist" || c.openedCollectionTitle != playingTitle) {
                                    c.openRemoteSongs(playingTitle ?: "专区", playSongs)
                                }
                            }
                        )
                    } else if (isCloudPlaylist) {
                        val rowSong = playSongs[songIdx]
                        val rowKey = "csong:${rowSong.songId}:$songIdx"
                        val anchorPl = targetPlaylist
                        return@resolver SongLocation(
                            songId = songId, page = 1, itemKey = rowKey,
                            itemIndex = listStates[1].layoutInfo.visibleItemsInfo.firstOrNull { it.key == rowKey }?.index
                                ?: (4 + songIdx),
                            scrollIndex = listStates[1].firstVisibleItemIndex,
                            scrollOffset = listStates[1].firstVisibleItemScrollOffset,
                            closedAnchorKey = anchorPl?.homeKey,
                            isSourceOpen = {
                                c.openedCollectionKind == "playlist" &&
                                    (anchorPl == null || c.openedPlaylistKey == anchorPl.homeKey)
                            },
                            restoreSource = {
                                val pl = anchorPl
                                if (pl != null &&
                                    (c.openedCollectionKind != "playlist" || c.openedPlaylistKey != pl.homeKey)
                                ) {
                                    c.restoreCloudPlaylistDetail(pl, playSongs)
                                }
                            }
                        )
                    } else if (!isCloudPlaylist) {
                        val allMusicPl = playlists.firstOrNull { it.playlist.name == "全部音乐" }?.playlist
                        if (playing.playingCollectionTitle == "全部音乐" && allMusicPl != null) {
                            val matchCloud = playing.playingCollectionSongs.firstOrNull { it.transientId() == songId }
                            val cloudKey = matchCloud?.let { "csong:${it.songId}" } ?: "lsong:$songId"
                            return@resolver SongLocation(
                                songId = songId, page = 1, itemKey = cloudKey,
                                itemIndex = listStates[1].layoutInfo.visibleItemsInfo.firstOrNull { it.key == cloudKey }?.index ?: 3,
                                scrollIndex = listStates[1].firstVisibleItemIndex,
                                scrollOffset = listStates[1].firstVisibleItemScrollOffset,
                                closedAnchorKey = "local:${allMusicPl.id}",
                                isSourceOpen = { scrollNavigation.isLocalPlaylistOpen?.invoke(allMusicPl.id) == true },
                                restoreSource = { scrollNavigation.openLocalPlaylistById?.invoke(allMusicPl.id) }
                            )
                        }
                        val radioTitle = playing.playingCollectionTitle
                        if (radioTitle != null && RadioMode.entries.any { it.title == radioTitle }) {
                            return@resolver SongLocation(
                                songId = songId, page = 0, itemKey = "radio:header",
                                itemIndex = 0, scrollIndex = 0, scrollOffset = 0,
                                headerAnchorPx = headerTravelPx.roundToInt(),
                                isSourceOpen = { true },
                                restoreSource = {}
                            )
                        }
                        val qqHeroCard = when {
                            radioTitle == null -> null
                            radioTitle.startsWith("For You") -> QQHeroCardType.FOR_YOU
                            radioTitle == "每日30首" -> QQHeroCardType.DAILY_30
                            radioTitle == "百万收藏" -> QQHeroCardType.TOP_FAV
                            radioTitle == "歌手漫游" -> QQHeroCardType.STAR_MIX
                            radioTitle == "新歌推荐" -> QQHeroCardType.NEW_SONGS
                            else -> null
                        }
                        if (qqHeroCard != null) {
                            return@resolver SongLocation(
                                songId = songId, page = 0, itemKey = "qq:hero:${qqHeroCard.name}",
                                itemIndex = 0, scrollIndex = 0, scrollOffset = 0,
                                headerAnchorPx = headerTravelPx.roundToInt(),
                                isSourceOpen = { c.openedCollectionTitle == null && !c.showChannelDirectory },
                                restoreSource = {
                                    if (c.showChannelDirectory) c.closeChannelDirectory()
                                    if (c.openedCollectionTitle != null) c.closeCollection()
                                }
                            )
                        }
                        val title = playing.playingCollectionTitle.orEmpty()
                        val slot0Kind = c.threeRowSlots.getOrElse(0) { DiscoverThreeRowKind.PERSONAL }
                        fun kindToKeyTriple(kind: DiscoverThreeRowKind, defaultIdx: Int): Triple<String, Boolean, Int> = when (kind) {
                            DiscoverThreeRowKind.PERSONAL -> Triple("discover:personal", true, defaultIdx)
                            DiscoverThreeRowKind.TREND -> Triple("discover:trend", true, defaultIdx)
                            DiscoverThreeRowKind.CONCEPT_NEW -> Triple("discover:new", true, defaultIdx)
                        }

                        val inPersonal = c.discoverPersonal.any { it.transientId() == songId }
                        val inTrend = c.discoverTrend.any { it.transientId() == songId }
                        val inNew = c.discoverNewSongs.any { it.transientId() == songId }
                        val inVip = c.discoverVip.any { it.transientId() == songId }
                        val inTaste = c.discoverTaste.any { it.transientId() == songId }
                        val inFree = c.discoverFree.any { it.transientId() == songId }
                        val inStory = c.discoverStories.any { it.song.transientId() == songId }

                        val firstPlatformRailIndex = 2
                        val keyTriple = when {
                            platformRail != null -> Triple(
                                platformRail.key,
                                platformRail.key != "qq:waterfall",
                                firstPlatformRailIndex + sourceRailIndex * 2
                            )
                            inNew || title.contains("概念er新推") || (c.discoverNewTitle.isNotBlank() && title == c.discoverNewTitle) -> Triple("discover:new", true, 9)
                            inTrend || title.contains("潮流尝鲜") -> Triple("discover:trend", true, 6)
                            inPersonal || title.contains("私人专属好歌") -> Triple("discover:personal", true, 2)
                            inVip || title.contains("VIP专属") -> Triple("discover:vip", false, 4)
                            inTaste || title.contains("喜欢这首歌") -> Triple("discover:taste", true, 8)
                            inFree || title.contains("免费听") -> Triple("discover:free", true, 11)
                            inStory || title.contains("小众宝藏佳作") -> Triple("discover:story", false, 7)
                            title == c.discoverFirstTitle -> kindToKeyTriple(slot0Kind, 2)
                            else -> Triple("discover:new", true, 9)
                        }
                        val (key, threeRows, defaultIdx) = keyTriple
                        val knownRail = platformRail != null || inNew || inTrend || inPersonal || inVip || inTaste || inFree || inStory ||
                            title.contains("概念er新推") || title.contains("潮流尝鲜") ||
                            title.contains("私人专属好歌") || title.contains("VIP专属") ||
                            title.contains("喜欢这首歌") || title.contains("免费听") || title.contains("小众宝藏佳作")
                        val railSongs = discoveryRailSongs(c, key, playingSong.accountKey)
                        if (knownRail && railSongs != null && railSongs.none { it.transientId() == songId }) {
                            return@resolver SongLocation(
                                songId = songId, page = 0, itemKey = "radio:header",
                                itemIndex = 0, scrollIndex = 0, scrollOffset = 0,
                                headerAnchorPx = headerTravelPx.roundToInt(),
                                isSourceOpen = { c.openedCollectionTitle == null && !c.showChannelDirectory },
                                restoreSource = {
                                    if (c.showChannelDirectory) c.closeChannelDirectory()
                                    if (c.openedCollectionTitle != null) c.closeCollection()
                                }
                            )
                        }
                        val liveIndex = railSongs?.indexOfFirst { it.transientId() == songId }?.takeIf { it >= 0 } ?: songIdx
                        val col = if (threeRows) liveIndex / 3 else liveIndex
                        val row = if (threeRows) liveIndex % 3 else 0
                        val rOffset = if (threeRows) with(density) { (64.dp * row).roundToPx() } else 0
                        val rHeight = if (threeRows) with(density) { 64.dp.roundToPx() } else 0
                        val item = listStates[0].layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
                        return@resolver SongLocation(
                            songId = songId, page = 0, itemKey = key,
                            itemIndex = item?.index ?: defaultIdx,
                            scrollIndex = if (item != null) listStates[0].firstVisibleItemIndex else (item?.index ?: defaultIdx),
                            scrollOffset = if (item != null) listStates[0].firstVisibleItemScrollOffset else 0,
                            rowOffset = rOffset,
                            rowHeight = rHeight,
                            horizontalIndex = col,
                            horizontalItemIndex = col,
                            isSourceOpen = {
                                c.discoveryAccount.platform == sourcePlatform &&
                                c.openedCollectionTitle == null &&
                                c.openedCollectionKind != "playlist" &&
                                !c.showChannelDirectory
                            },
                            restoreSource = {
                                c.selectDiscoveryPlatform(sourcePlatform)
                                if (c.showChannelDirectory) c.closeChannelDirectory()
                                if (c.openedCollectionKind == "playlist" || c.openedCollectionTitle != null) {
                                    c.closeCollection()
                                }
                            }
                        )
                    }
                }
            }
            val sIdx = songs.indexOfFirst { it.id == songId }
            if (sIdx >= 0) {
                val fallbackPlId = playlists.firstOrNull { it.playlist.name == "全部音乐" }?.playlist?.id
                    ?: playlists.firstOrNull()?.playlist?.id
                return@resolver SongLocation(
                    songId = songId, page = 1, itemKey = "lsong:$songId",
                    itemIndex = listStates[1].layoutInfo.visibleItemsInfo.firstOrNull { it.key == "lsong:$songId" }?.index ?: (sIdx + 3),
                    scrollIndex = listStates[1].firstVisibleItemIndex,
                    scrollOffset = listStates[1].firstVisibleItemScrollOffset,
                    closedAnchorKey = fallbackPlId?.let { "local:$it" },
                    isSourceOpen = { fallbackPlId != null && scrollNavigation.isLocalPlaylistOpen?.invoke(fallbackPlId) == true },
                    restoreSource = {
                        if (fallbackPlId != null) {
                            scrollNavigation.openLocalPlaylistById?.invoke(fallbackPlId)
                        }
                    }
                )
            }
            null
        }
    }
    LaunchedEffect(detailChromeHidden) {
        detailChromeAlpha.animateTo(
            if (detailChromeHidden) 0f else 1f,
            tween(if (detailChromeHidden) 130 else 160, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(
        pagerState, listStates, scrollNavigation, headerHeight, headerTopInset, headerTravelPx,
        pageAlpha, maxCollapsePx, collapseShift, topInset
    ) {
        val headerHeightPx = with(density) { headerHeight.toPx() }
        val headerTopInsetPx = with(density) { headerTopInset.toPx() }
        val topInsetPx = with(density) { topInset.toPx() }
        val spacerTopPx = with(density) { 98.dp.toPx() }
        val extensionPx = with(density) { 84.dp.toPx() }
        val collapseShiftPx = with(density) { collapseShift.toPx() }
        snapshotFlow {
            // One snapshot for title, controls and locate geometry. Previously a second collector
            // wrote headerExit back into this flow, mixing two scroll positions on quick reversals.
            val collapse = collapseOf(pagerState, listStates, maxCollapsePx)
            val exit = headerExitOf(pagerState, listStates, headerTravelPx)
            // 以物理屏幕上下边缘（而非顶部/底部淡化带）计算真实露出比例
            val pagerScreenTop = topInsetPx + spacerTopPx - collapse * collapseShiftPx
            val lazyScreenOrigin = pagerScreenTop - extensionPx
            val screenTopClear = (-lazyScreenOrigin).roundToInt().coerceAtLeast(0)
            val screenBottomHidden = ((1f - collapse) * collapseShiftPx).roundToInt().coerceAtLeast(0)

            val available = headerHeight > 0.dp && !detailChromeHidden
            val heroScreenTop = pagerScreenTop + headerTopInsetPx - exit
            val heroScreenBottom = heroScreenTop + headerHeightPx
            val visibleHeroH = (heroScreenBottom - maxOf(0f, heroScreenTop)).coerceIn(0f, headerHeightPx)
            val visible = headerHeight > 0.dp &&
                visibleHeroH * 2f > headerHeightPx &&
                homeHeaderCoverAlpha(exit, headerTravelPx) *
                    detailChromeAlpha.value * pageAlpha.value > 0.02f
            HomeHeaderFrame(collapse, exit, available, visible, screenTopClear, screenBottomHidden)
        }.collect { frame ->
            collapseReporter.value(frame.collapse)
            headerExit.floatValue = frame.exitPx
            exitReporter.value(frame.exitPx)
            scrollNavigation.sharedHeaderAvailable = frame.available
            scrollNavigation.sharedHeaderVisible = frame.visible
            scrollNavigation.listTopClearPx = frame.topClear
            scrollNavigation.listBottomHiddenPx = frame.bottomHidden
        }
        Unit
    }
    val scrollActiveReporter = rememberUpdatedState(onScrollActiveChanged)
    LaunchedEffect(pagerState, listStates) {
        snapshotFlow { pagerState.isScrollInProgress || listStates.any { it.isScrollInProgress } }
            .distinctUntilChanged()
            .collectLatest { moving ->
                // This callback only pauses animated wallpaper. Do not restart its renderer
                // between short drags, fling hand-offs and the next pull back to the top.
                if (!moving) delay(160L)
                scrollActiveReporter.value(moving)
            }
    }

    // 选歌单模式只允许停在「我的歌单」页（第 2 页，索引 1）。
    // 2026-11-05：这里的自动翻页已撤 —— 落位改由 MainActivity 的「原位淡出→落位→淡入」
    // 统一处理（用户反馈横滑太快太生硬）。若保留这一层，它会在淡出开始前就抢先把
    // pager 滑过去，淡入淡出直接失效，两处只能留一处。

    LaunchedEffect(pagerState.pageCount) {
        if (pagerState.currentPage >= pagerState.pageCount) {
            pagerState.scrollToPage(0)
        }
    }

    val selectTitleAlpha by animateFloatAsState(
        targetValue = if (inImportSelectMode) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "pagerSelectTitle"
    )

    // 指示点：刚进应用时先显示 3 秒提示可左右滑动，之后淡出；此后仅多页滑动时淡入、松手停稳后再延时淡出。
    var initialDotsHintPending by remember { mutableStateOf(true) }
    val dotsAlpha = remember {
        Animatable(if (!inImportSelectMode && pagerState.pageCount > 1) 1f else 0f)
    }
    LaunchedEffect(pagerState.isScrollInProgress, inImportSelectMode, pagerState.pageCount) {
        if (inImportSelectMode || pagerState.pageCount <= 1) {
            initialDotsHintPending = false
            dotsAlpha.animateTo(0f, tween(140))
        } else if (pagerState.isScrollInProgress) {
            initialDotsHintPending = false
            dotsAlpha.animateTo(1f, tween(110, easing = LinearOutSlowInEasing))
        } else if (initialDotsHintPending) {
            initialDotsHintPending = false
            dotsAlpha.snapTo(1f)
            delay(3000L)
            dotsAlpha.animateTo(0f, tween(430, easing = LinearOutSlowInEasing))
        } else {
            delay(340)
            dotsAlpha.animateTo(0f, tween(430, easing = LinearOutSlowInEasing))
        }
        Unit
    }

    // 用户 2026-10-24（真机 0.1x 慢放复现后定稿）：整页淡出淡入不再压在一个祖先
    // alpha 上。原因有二：① 液态玻璃材质在「外层容器压 alpha」下会出毛边 —— 转场时
    // 出现过一条把页标题拦腰切断的硬边；② 「随听」大标题层画在本层边界之外（-84dp），
    // 祖先 alpha 对它的继承不可靠（点进二级页时瞬间消失、回来时迟到蹦出）。
    // 现在把同一份 pageAlpha 显式发给每个子层（pager / 顶部淡化带 / 大标题层 /
    // 页标题 / 玻璃卡），数学上等价（乘法分配），但每层都确定生效、同一节拍。
    // 用户 2026-10-31：排序模式状态提升到宿主（单一事实源），这里派生只读值。
    val reorderActive = reorderMode
    var hoistedMenuOverlay by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    var searchMenuOverlay by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    // The hero and titles are siblings, not part of the pager's blur layer. Its first
    // list item is an empty spacer. Even the refresh indicator starts only 56dp above
    // that spacer's bottom. Keep 20dp extra for sampling/shadows before enabling the band.
    val listTopBand = 180.dp
    val clearTravelPx = with(density) { (listTopSpacer + 84.dp - listTopBand - 56.dp - 20.dp).toPx() }
    val rampPx = with(density) { FadeBandRamp.toPx() }
    val hasSearch = searchSource != null
    val listTopStrength by remember(pagerState, clearTravelPx, rampPx, hasSearch) {
        derivedStateOf {
            val exit = headerExit.floatValue
            if (!hasSearch && !detailChromeHidden && pagerState.currentPage == 0 &&
                !pagerState.isScrollInProgress && exit < clearTravelPx
            ) 0f else (exit / rampPx).coerceIn(0f, 1f)
        }
    }
    Box(modifier.fillMaxSize()) {
        // 列表铺满整片区域（标题行、电台区都是画在它上面的浮层）：
        // 这样标题那一条空白也能接住横滑手势，不再只有下半截能翻页。
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                // 用户 2026-10-31（修）：列表层 1.1f 会盖住页标题（1f）、大标题（0.95f）
                // 和淡化带（0.9f）—— 往下翻时封面/图标行/玻璃控件全压在三个标题上面。
                // 降到 0.85f：列表在淡化带之下（滑动时内容照常融进背景）、三大标题
                // 之上，毛玻璃卡+右侧两封面（2f）依旧最高。
                .zIndex(0.85f)
                // Extend the list behind the title while keeping its normal resting position.
                .layout { measurable, constraints ->
                    val extension = 84.dp.roundToPx()
                    val child = measurable.measure(constraints.copy(
                        minHeight = constraints.minHeight + extension,
                        maxHeight = constraints.maxHeight + extension
                    ))
                    layout(child.width, constraints.maxHeight) { child.place(0, -extension) }
                }
                .graphicsLayer { alpha = pageAlpha.value * scrollNavigation.listAlpha.value }
                .clipToBounds()
                .edgeBlur(horizontal = false, extent = 96.dp, topExtent = listTopBand,
                    topStrength = { listTopStrength },
                    bottomStrength = dockBottomFadeStrength,
                    // 2026-12-10：整页淡化带按带分区，中间内容不再每帧走全屏着色器。
                    bandOptimized = true)
                .layerBackdrop(
                    listBackdrop,
                    captureEnabled = {
                        // Pager and lazy-list placement can update their own RenderNodes
                        // without rerunning this parent's recorder. Keep all dock surfaces
                        // on the same actual viewport, including the first and final frames.
                        pagerState.currentPageOffsetFraction
                        val page = pagerState.currentPage
                        val viewport = listStates[page.coerceIn(listStates.indices)]
                        viewport.firstVisibleItemIndex
                        viewport.firstVisibleItemScrollOffset
                        captureListBackdrop()
                    },
                    reuseRecordedLayer = true
                ),
            // 「为你推荐」与「我的歌单」已改为通过底部导航栏专属页签切换，禁用手势横滑翻页。
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            pageSpacing = 0.dp
        ) { page ->
            // 第 1 页「为你推荐」、第 2 页「我的歌单」。
            // listStates 由调用方按【页面身份】持有（[0] 为你推荐 / [1] 我的歌单）。
            if (page == 0) {
                DiscoverPage(
                    pagerState = pagerState,
                    uiMaterialMode = uiMaterialMode,
                    scrollNavigation = scrollNavigation,
                    pageAlpha = pageAlpha,
                    listState = listStates[0],
                    searchSource = searchSource,
                    searchResults = searchResults,
                    searchLoading = searchLoading,
                    searchIncomplete = searchIncomplete,
                    searchAccounts = searchAccounts,
                    onSearchPlatform = onSearchPlatform,
                    onRestoreSearch = onRestoreSearch,
                    isSearchSourceOpen = { latestSearchSource == it },
                    searchResultsAlpha = searchResultsAlpha,
                    searchPlaylists = playlists,
                    appIconStyle = appIconStyle,
                    onSearchOverlayChanged = { searchMenuOverlay = it },
                    onSearchDialogHostChanged = onSearchDialogHostChanged,
                    songs = songs,
                    backdrop = rowBackdrop,
                    contentStart = contentStart,
                    contentEnd = contentEnd,
                    bottomInset = bottomInset,
                    collapseShift = collapseShift,
                    topSpacer = listTopSpacer + 84.dp,
                    loggedOutSourceHeaderHeight = loggedOutSourceHeaderHeight,
                    headerAnchorPx = headerTravelPx.roundToInt(),
                    onDetailPlayTopChanged = onDetailPlayTopChanged,
                    cloud = cloud,
                    platformName = platformName,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    onToggleCurrentPlayback = onToggleCurrentPlayback,
                    onPlaySongs = onPlaySongs
                )
            } else {
                PlaylistsPage(
                    pagerState = pagerState,
                    uiMaterialMode = uiMaterialMode,
                    scrollNavigation = scrollNavigation,
                    appIconStyle = appIconStyle,
                    onDetailChromeChanged = { detailChromeHidden = it },
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    onToggleCurrentPlayback = onToggleCurrentPlayback,
                    listState = listStates[1],
                    playlists = playlists,
                    libraryLoaded = libraryLoaded,
                    songs = songs,
                    backdrop = rowBackdrop,
                    menuBaseBackdrop = menuBaseBackdrop,
                    contentStart = contentStart,
                    contentEnd = contentEnd,
                    bottomInset = bottomInset,
                    collapseShift = collapseShift,
                    topSpacer = listTopSpacer + 84.dp,
                    onLoggedOutSourceHeaderHeight = { loggedOutSourceHeaderHeight = it },
                    inImportSelectMode = inImportSelectMode,
                    selectedIds = selectedIds,
                    selectedCloudKeys = selectedCloudKeys,
                    onToggleCloudSelect = onToggleCloudSelect,
                    wobblePhase = wobblePhase,
                    wobbleAmplitude = wobbleAmplitude,
                    songWobbleAmplitude = songWobbleAmplitude,
                    cloud = cloud,
                    platformName = platformName,
                    onToggleSelect = onToggleSelect,
                    onOpenPlaylist = onOpenPlaylist,
                    isRadioSwitchMode = isRadioSwitchMode,
                    onSelectPlaylistFromSwitch = onSelectPlaylistFromSwitch,
                    onPlaySongs = onPlaySongs,
                    reorderMode = reorderActive,
                    onReorderModeChanged = onReorderModeChanged,
                    onReorderCardGesture = onReorderCardGesture,
                    onImportSelectCardGesture = onImportSelectCardGesture,
                    scrimColor = scrimColor,
                    songReorderMode = songReorderMode,
                    onSongReorderModeChanged = onSongReorderModeChanged,
                    onOpenEditSong = onOpenEditSong,
                    onMenuOpenChanged = onMenuOpenChanged,
                    onMenuOverlayChanged = { hoistedMenuOverlay = it },
                    pageAlpha = pageAlpha
                )
            }
        }

        // 顶部淡化带（用户 2026-10-23：这条带子之前被误删了，恢复）。
        // 列表内容滑进「页标题」区域时，用一条背景色渐变把它融掉；不做的话
        // 内容会从标题下沿"硬切一刀"，看起来像分割线。
        // 只有开始上滑后才淡入，静止时完全透明，不会糊住毛玻璃卡。
        if (scrimColor.isSpecified && android.os.Build.VERSION.SDK_INT < 33) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(FadeBandHeight)
                    .graphicsLayer {
                        alpha = (headerExit.floatValue / FadeBandRamp.toPx()).coerceIn(0f, 1f) *
                            pageAlpha.value
                    }
                    .drawBehind {
                        // 用户 2026-10-25（用户拍板的方案）：带子顶边跟随毛玻璃卡的溶解进度切换。
                        // 卡片还在带下穿行时（溶解进度 < 1）顶边保持透明软起 —— 卡面上不出现
                        // 实色分割线；卡片一触发溶解（progress ≥ 0.8，与卡片层的淡出同一窗口），
                        // 顶边随溶解同步线性回到实色 —— 卡片化完的那一刻，标题正下方正好是
                        // 完整的白底。两段渐变同帧交叉过渡，无跳变；进度只在绘制期读取，零重组。
                        val cardFade = ((headerExit.floatValue / headerTravelPx) - 0.8f)
                            .coerceIn(0f, 1f) / 0.2f
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to scrimColor.copy(alpha = cardFade),
                                0.22f to scrimColor,
                                FadeBandSolidFraction + 0.22f to scrimColor,
                                1f to Color.Transparent
                            )
                        )
                    }
                    .zIndex(0.9f)
            )
        }

        // 用户 2026-10-24：点开专区 / 频道广场时，发现页要像"倒放"一样退回顶部 ——
        // 吸顶标题回落、毛玻璃卡与它右边两张音乐封面从淡化带底下重新降下来；
        // 倒放跑完之后目标内容才淡入（先盖上去就看不见倒放了），退出时再把滚动位置原样还原。
        var savedScroll by remember { mutableStateOf<IntArray?>(null) }
        // 用户 2026-11-04：频道广场已并入发现页列表、改走 openDetail 编排，不再走这套
        // reveal 浮层链路（旧行为：整屏白底浮层 + 倒放回顶）。这里只留 discoverFocus。
        val overlayOpen = cloud?.discoverFocus != null
        val reveal = remember { Animatable(0f) }
        // 转场退回去的是「为你推荐」那一页（第 1 页）；未登录时只有 1 页，这时没有专区入口。
        val discoverList = listStates.getOrNull(0)
        LaunchedEffect(overlayOpen, discoverList) {
            val list = discoverList ?: return@LaunchedEffect
            if (overlayOpen) {
                if (savedScroll == null) {
                    savedScroll = intArrayOf(
                        list.firstVisibleItemIndex,
                        list.firstVisibleItemScrollOffset
                    )
                }
                // 在顶部附近才做"倒放动画"（能看清标题回落、玻璃卡降下）；
                // 已经滚得很深时直接落位，否则要一屏一屏滚回去，用户会以为卡死。
                if (list.firstVisibleItemIndex <= 3) {
                    list.animateScrollToItem(0)
                } else {
                    list.scrollToItem(0)
                }
                reveal.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            } else {
                reveal.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                savedScroll?.let { saved ->
                    // 淡出之后再瞬移回原位，避免看到内容"闪一下"。
                    delay(60)
                    list.scrollToItem(saved[0], saved[1])
                }
                savedScroll = null
            }
        }

        // 专区转场（用户 2026-10-24）：盖在发现页上面，退出时原地还原滚动位置。
        if (cloud != null) {
            val focus = cloud.discoverFocus
            var lastFocus by remember { mutableStateOf<CloudHomeState.DiscoverFocus?>(null) }
            if (focus != null) lastFocus = focus
            val shown = lastFocus
            if (shown != null && reveal.value > 0.01f) {
                DiscoverFocusPanel(
                    focus = shown,
                    alpha = reveal.value,
                    onClose = { cloud.closeDiscoverFocus() },
                    onPlay = { list, index -> cloud.play(list, index, title = shown.title) },
                    onOpenTag = { tag -> cloud.openTag(tag) }
                )
            }
        }

        // 首页大标题层（「随听」+ 副标）：zIndex 0.95f —— 夹在淡化带（0.9f）和
        // 页标题（1f）/毛玻璃卡（2f）之间。玻璃卡滑过它时文字在下面、又被采样层折出来，
        // 既不会被淡化带吃掉，也不会浮在玻璃上面（用户 2026-10-23 反复强调的那条）。
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = detailChromeAlpha.value }
                .zIndex(1.05f)
                // 用户 2026-10-24：大标题层的转场透明度改为直接乘在「随听 / 英文副标 / 中文副标」
                // 三个 Text 各自的 graphicsLayer 上（见 MainActivity 的 homeHeaderSlot）。
                // 包裹盒乘 alpha 对画出本层边界外（-84dp）的内容实测不可靠（点进二级页瞬间
                // 消失、回来迟到），且会与文字层自己的 alpha 叠成平方、淡出淡入节奏不同步。
        ) {
            headerSlot()
        }

        // 搜索切换进度：标题层与遮罩都要用，提到 Box 外面声明。
    var searchShiftForMask by remember { mutableFloatStateOf(0f) }
    // 换页滑动的连续页码小数部分（0..1）：标题条左右淡化带跟手用。
    // 只在绘制期读取，滑动时零重组（用户 2026-10-24：淡化带统一收归标题条容器层）。
    val pagerSlideForMask = remember(pagerState) {
        derivedStateOf {
            val pf = pagerState.currentPage + pagerState.currentPageOffsetFraction
            abs(pf - pf.roundToInt()).coerceIn(0f, 1f)
        }
    }
    // 页标题：跟着电台区一起上移，越过 pager 顶边再上收 SectionTitlePinLift，
        // 贴住「随听」折叠态正下方、淡化带上沿之上固定住（这就是"吸顶"）。
        // 用户 2026-11-01：zIndex 改为 0.8f，位于列表层（0.85f）与顶部毛玻璃卡片（2f）之下。
        val pinnedTabTopPx = with(density) { (-SectionTitlePinLift).toPx().roundToInt() }
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(sectionTitleHeight)
                .offset {
                    IntOffset(
                        0,
                        (titleTopPx - headerExit.floatValue).roundToInt().coerceAtLeast(pinnedTabTopPx)
                    )
                }
                .padding(start = contentStart, end = contentEnd)
                .clipToBounds()
                // 用户 2026-10-23：标题/搜索词划出划进时两端没有淡化带，字是「啪」地
                // 被切在边上的。这里补一条只在她俩移动时出现的左右渐变（DstIn），
                // 静止时完全不出力，所以不会把第一个字「我/听」压淡。
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    // 用户 2026-10-24：二级页转场的整页淡出淡入也作用在这条标题上，
                    // 与 pager、玻璃卡、大标题层同一个节拍（pageAlpha 显式逐层下发）。
                    alpha = pageAlpha.value * detailChromeAlpha.value *
                        (if (scrollNavigation.contentOnlyJump) scrollNavigation.listAlpha.value else 1f)
                }
                .drawWithContent {
                    drawContent()
                    // 用户 2026-10-24：左右淡化带统一收归这一层（原来 PagerTitleStack 的
                    // 窗口里还有一份，只盖住窗口自身 —— 标题滑出窗口就回到全亮，再被容器
                    // 裁出一条生硬的分割线；搜索词落位后左带还一直压着「搜」字的一半）。
                    // 现在带子锚定在真正的裁切边缘（contentStart/contentEnd），盖满整条
                    // 标题条，只在内容真的穿越左右边界时出力：
                    // ① 换页滑动：pagerSlide 跟手出力，静止归零，第一个字不吃带子；
                    // ② 搜索切换：三角波（1-|2s-1|）—— 中段出力、两头归零，标题从左边
                    //    带子里划出划进，搜索词落位后「搜」字完整显示。
                    val pageSlide = pagerSlideForMask.value
                    val search = searchShiftForMask
                    val pagerBand = if (pageSlide > 0.02f) 0.35f + 0.65f * pageSlide else 0f
                    val searchBand = if (search > 0.01f && search < 0.99f)
                        1f - abs(2f * search - 1f) else 0f
                    val strength = max(pagerBand, searchBand)
                    if (strength > 0.01f) {
                        val f = (16.dp.toPx() * strength / size.width).coerceIn(0.01f, 0.22f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                f to Color.Black,
                                (1f - f) to Color.Black,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
                // 2026-11-05 用户：往下翻时各模块的封面 / 频道卡 / 曲风盲盒封面都压在
                // 「为你推荐」四个字上面。层级改为 0.87f —— 高于分页列表（0.85f），
                // 低于顶部淡化带（0.9f）与大标题（1.05f）：封面滑到这一行会从字下面
                // 走、并继续融进上面的淡化带里。
                .zIndex(0.87f)
                // 用户 2026-10-23：页标题（为你推荐 / 我的歌单）以前压根没进任何
                // 采样层（titleBackdrop 参数声明了却没用上），毛玻璃卡从它上面滑过时
                // 只会把它盖掉、折不出字。这里补上 layerBackdrop，卡片就能折射到它。
                .layerBackdrop(titleBackdrop, reuseRecordedLayer = true),
            contentAlignment = Alignment.CenterStart
        ) {
            // 搜索态：分页标题整条往左划出（从左边这条淡化带消失），
            // 搜索词从右边同一条带子滑进来 —— 用户 2026-10-23 指定的「左边出、右边进」。
            val searchActive = searchQuery.isNotBlank()
            val searchShift by animateFloatAsState(
                targetValue = if (searchActive) 1f else 0f,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                label = "titleSearchShift"
            )
            searchShiftForMask = searchShift
            val fadePx = 16.dp
            var titleRowWidth by remember { mutableIntStateOf(0) }
            var queryWidth by remember { mutableIntStateOf(0) }
            Row(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (-(searchShift) * (titleRowWidth + fadePx.toPx())).roundToInt(),
                            0
                        )
                    }
                    .onSizeChanged { titleRowWidth = it.width }
                    .graphicsLayer { alpha = 1f - searchShift },
                verticalAlignment = Alignment.CenterVertically
            ) {
                PagerTitleStack(
                    pagerState = pagerState,
                    selectAlpha = selectTitleAlpha
                )
                if (pagerState.pageCount > 1) {
                    PageDots(
                        pagerState = pagerState,
                        alpha = { dotsAlpha.value * (1f - selectTitleAlpha) * (1f - searchShift) },
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
            if (searchShift > 0.001f) {
                Text(
                    text = "搜索「$searchQuery」",
                    modifier = Modifier
                        .onSizeChanged { queryWidth = it.width }
                        .offset {
                            // 用户 2026-10-23：从右侧那条淡化带里出来，而不是从屏幕最右边
                            // 横穿整屏；距离跟着文字实际宽度走（歌词名长了就多滑一点）。
                            IntOffset(
                                ((1f - searchShift) * (queryWidth + fadePx.toPx())).roundToInt(),
                                0
                            )
                        }
                        .graphicsLayer { alpha = searchShift * searchResultsAlpha() }
                        .padding(end = 10.dp),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 顶部电台区（毛玻璃卡片 + 封面轨）：跟列表 1:1 上移。
        // zIndex = 2f：确保上下拖动毛玻璃卡片时，卡片始终浮在标题「为你推荐/我的歌单」
        // 以及右侧三个点之上（标题和点在卡片下面），彻底解决层级倒置；
        // 且移除人工淡化带遮罩，让毛玻璃卡片上下拖动时晶莹通透，不被灰雾带遮盖。
        // 用户 2026-10-29：这里曾经挂过 edgeBlur 顶部淡化（后删）——它会把整个电台区
        // （含玻璃卡）每帧重录进一层带 RenderEffect 的私有层，玻璃卡按压形变时自身
        // 每帧重绘，两层效果嵌套逐帧重建，真机实测玻璃直接变透明、白黑闪烁。
        // 凡是包住 liquify 玻璃的容器一律不得再挂 edgeBlur / 录制类修饰符。
        if (headerHeight > 0.dp) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = detailChromeAlpha.value }.zIndex(2f)
                .layout { measurable, constraints ->
                    val extension = 84.dp.roundToPx()
                    val child = measurable.measure(constraints.copy(
                        minHeight = constraints.minHeight + extension,
                        maxHeight = constraints.maxHeight + extension
                    ))
                    layout(child.width, constraints.maxHeight) { child.place(0, -extension) }
                }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(headerHeight + headerTopInset)
                    .offset(y = 84.dp)
                    .zIndex(2f)
                    .graphicsLayer {
                        translationY = -headerExit.floatValue
                        // 兜底离开视口时自然收起。
                        // 用户 2026-10-24 定稿：二级页转场时玻璃卡和右边两张封面跟标题、
                        // 列表一起淡出淡入 —— pageAlpha 逐层显式下发（不再有祖先 Box 统一
                        // 压 alpha），这一层自己乘上同一份值。
                        alpha = homeHeaderCoverAlpha(headerExit.floatValue, headerTravelPx) * pageAlpha.value
                    }
            ) {
                Box(Modifier.fillMaxSize().padding(top = headerTopInset)) {
                    headerContent()
                    // 用户 2026-10-24：往下翻时淡化带对毛玻璃卡和右边两张封面不生效了。
                    // 卡片层在 2f、淡化带在 0.9f 之下，所以带子永远压不到它 —— 这里在
                    // 卡片层内部再铺一条同款渐变，滚动退出时把它一起融进背景。
                    if (scrimColor.isSpecified && android.os.Build.VERSION.SDK_INT < 33) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(FadeBandHeight)
                                .align(Alignment.TopCenter)
                                .graphicsLayer {
                                    alpha = (headerExit.floatValue / FadeBandRamp.toPx())
                                        .coerceIn(0f, 1f)
                                }
                                .drawBehind {
                                    // 用户 2026-10-25（用户拍板的方案）：与 pager 层淡化带同拍 ——
                                    // 卡片滑行期顶边软起（卡面无分割线）；卡片触发溶解
                                    // （progress ≥ 0.8）的一瞬间起顶边随溶解线性回到实色，
                                    // 卡片化完时这条带正好把卡顶融进完整的白底。
                                    val cardFade = ((headerExit.floatValue / headerTravelPx) - 0.8f)
                                        .coerceIn(0f, 1f) / 0.2f
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to scrimColor.copy(alpha = cardFade),
                                            0.22f to scrimColor,
                                            FadeBandSolidFraction + 0.22f to scrimColor,
                                            1f to Color.Transparent
                                        )
                                    )
                                }
                        )
                    }
                }
            }
            }
        }

        // 歌单/歌曲长按弹出菜单（含「包含歌单」长子菜单）提升到 HomePagerSection 顶层 zIndex(25f)，
        // 严格压在顶部五张推荐大卡（zIndex 2f）与页标题之上，展开时不穿透、不被上方卡片遮挡。
        (searchMenuOverlay ?: hoistedMenuOverlay)?.let { menuOverlay ->
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(25f)
                    .layout { measurable, constraints ->
                        val extension = 84.dp.roundToPx()
                        val child = measurable.measure(
                            constraints.copy(
                                minHeight = constraints.minHeight + extension,
                                maxHeight = constraints.maxHeight + extension
                            )
                        )
                        layout(child.width, constraints.maxHeight) { child.place(0, -extension) }
                    }
            ) {
                menuOverlay()
            }
        }

    }
}

private data class HomeHeaderFrame(
    val collapse: Float,
    val exitPx: Float,
    val available: Boolean,
    val visible: Boolean,
    val topClear: Int,
    val bottomHidden: Int
)

private const val PageCount = 2

/** 标题吸顶收缩的行程：列表向上滑过 56dp，标题从展开态收到底。 */
private val CollapseDistance = 78.dp

@Composable
private fun rememberCollapseCompensatedBottomPadding(
    listState: LazyListState,
    baseBottom: Dp,
    collapseShift: Dp,
    collapseDisabled: Boolean = false
): Dp {
    val density = LocalDensity.current
    val collapseDistancePx = with(density) { CollapseDistance.toPx() }
    val collapseShiftPx = with(density) { collapseShift.toPx() }
    val baseBottomPx = with(density) { baseBottom.toPx() }
    val extraPx by remember(listState, collapseDistancePx, collapseShiftPx, baseBottomPx, collapseDisabled) {
        derivedStateOf {
            if (collapseShiftPx <= 0f) return@derivedStateOf 0f
            if (collapseDisabled) return@derivedStateOf collapseShiftPx
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty() || info.totalItemsCount <= 0) return@derivedStateOf 0f
            val first = visible.first()
            val last = visible.last()
            if (first.index > 0 || last.index < info.totalItemsCount - 1) return@derivedStateOf 0f
            val contentHeightPx = (last.offset + last.size - first.offset).toFloat()
            val visibleViewportPx = (info.viewportSize.height - collapseShiftPx).coerceAtLeast(1f)
            val overflowPx = contentHeightPx + baseBottomPx - visibleViewportPx
            if (overflowPx <= 0f) return@derivedStateOf 0f
            val fullCollapseOverflowPx = collapseDistancePx + collapseShiftPx
            if (overflowPx >= fullCollapseOverflowPx) return@derivedStateOf 0f
            collapseShiftPx * (1f - overflowPx / fullCollapseOverflowPx)
        }
    }
    return baseBottom + with(density) { extraPx.toDp() }
}

/** 「我的歌单」标题条高度（标题文字上下留白都算进来，标题吸顶时贴住它）。 */
private val SectionTitleHeight = 50.dp

/**
 * 电台区底边到标题条顶边的距离：让 50dp 标题条的中心正好落在加号/放大镜圆钮的中心线上。
 * 用户 2026-10-29：10 → 6.5 → 6.6。目标是「为你推荐」文字行盒顶边到卡底 = 20.0dp
 * （行盒 23.17 在 50dp 条里居中，条顶 6.6 + 13.42 = 20.02）。
 */
private val SectionTitleTopGap = 6.6.dp

/** 页标题条吸顶后越过 pager 顶边继续上收的距离：贴住「随听」折叠态正下方、淡化带上沿（用户 2026-10-24）。 */
private val SectionTitlePinLift = 22.dp

/**
 * 标题条底边到第一张卡片（「全部音乐」）顶边的距离。
 * 用户 2026-10-29：10 → 4.6。把「私人专属好歌」及其下所有区块整体上提 5.4dp，
 * 使其文字行盒顶边到「为你推荐」行盒底边正好 20.0dp（原来 25.4）。
 */
private val SectionContentTopGap = 4.6.dp
private val SearchResultsTopReduction = 12.dp
private const val SearchSongsFirstItemIndex = 2 // Top spacer and result count.

/** 淡化带高度：覆盖标题条再多一点，让卡片在标题下沿就完全融掉。 */
private val FadeBandHeight = 64.dp

/** 淡化带里「完全不透明」这一段占的比例，剩下的才是渐变。 */
private const val FadeBandSolidFraction = 0.20f

/** 淡化带显形所需的滚动行程：太快会在滚动起点「啪」地压暗一条，太慢又跟不上内容。 */
private val FadeBandRamp = 8.dp

/**
 * 顶部电台区（玻璃卡 + 封面轨道）被推上去多少像素。
 *
 * 判据是列表第一项（那一块等高占位）跑到了视口上方多少 —— 它和电台区一起走，
 * 所以电台区的位移与列表内容严格 1:1，看起来就是列表的头一项，不会出现"内容走了、
 * 头图还杵在原地"的割裂感。第一项已经滚出屏幕时按满行程算。
 */
private fun headerExitOf(
    pagerState: PagerState,
    states: List<LazyListState>,
    travelPx: Float
): Float {
    if (travelPx <= 0f) return 0f
    val page = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val lastPage = pagerState.pageCount - 1
    val base = floor(page).toInt().coerceIn(0, lastPage)
    val next = (base + 1).coerceAtMost(lastPage)
    val blend = (page - base).coerceIn(0f, 1f)
    val from = headerExitPxOf(states[base], travelPx)
    if (base == next || blend <= 0f) return from
    val to = headerExitPxOf(states[next], travelPx)
    return from + (to - from) * blend
}

private fun headerExitPxOf(state: LazyListState, travelPx: Float): Float {
    val items = state.layoutInfo.visibleItemsInfo
    if (items.isEmpty()) return 0f
    val anchor = items.firstOrNull { it.index == 0 } ?: return travelPx
    return (-anchor.offset).toFloat().coerceIn(0f, travelPx)
}

/**
 * 把「pager 的连续页码」和「两页各自的列表滚动量」合成一个 0..1 的吸顶收缩进度。
 *
 * 只在 snapshotFlow 里求值（读取的都是 snapshot state），滚动和翻页时逐帧计算，
 * 不经过重组，也就不会给逐帧动画额外加负担。
 */
private fun collapseOf(
    pagerState: PagerState,
    states: List<LazyListState>,
    maxPx: Float
): Float {
    // currentPageOffsetFraction ∈ [-0.5, 0.5]：往回拖是负的，所以要用 floor 取左页，
    // 不能直接拿 currentPage 当基准（否则回拖到一半会算出越界值再被裁掉，标题卡住不动）。
    val page = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val lastPage = pagerState.pageCount - 1
    val base = floor(page).toInt().coerceIn(0, lastPage)
    val next = (base + 1).coerceAtMost(lastPage)
    val blend = (page - base).coerceIn(0f, 1f)
    val from = collapseFractionOf(states[base], maxPx)
    if (base == next || blend <= 0f) return from
    val to = collapseFractionOf(states[next], maxPx)
    return from + (to - from) * blend
}

/**
 * 当前列表的吸顶收缩进度 0..1。
 *
 * 第一项（hero / 今日推荐大卡）都远高于 56dp，所以：
 * - 还在第一项：第一项被推上去多少，就收多少（跟手，线性）；
 * - 已经滑到第二项：必然超过 56dp，直接取满 —— 不去猜各项的真实高度，
 *   也就不会因为卡片高度不同而算出跳变。
 */
private fun collapseFractionOf(state: LazyListState, maxPx: Float): Float {
    if (maxPx <= 0f) return 0f
    if (state.firstVisibleItemIndex > 0) return 1f
    return (state.firstVisibleItemScrollOffset / maxPx).coerceIn(0f, 1f)
}

/**
 * 三个标题叠在一起，随 pager 的连续偏移横向滑动：
 * 旧标题往左划出裁剪窗、在两侧「分割线」处淡掉，新标题从右侧划进来；标题窗宽固定
 * 为最长标题的宽度，所以滑动时右侧指示点不会跟着跳。
 *
 * 注意：连续页码只在 [androidx.compose.ui.layout.layout] / [graphicsLayer] 里读。
 * 一旦在组合阶段直接读，滑动时每一帧都会重组这三个 Text，低端机上直接掉帧。
 */
@Composable
private fun PagerTitleStack(
    pagerState: PagerState,
    selectAlpha: Float
) {
    val offsetState = remember(pagerState) {
        derivedStateOf { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }
    // 首页两页固定为：「为你推荐」第一页、「我的歌单」第二页。
    val titles = remember {
        listOf(
            R.string.home_page_discover,
            R.string.home_playlist_section
        )
    }
    val labels = titles.map { stringResource(it) }
    val selectLabel = stringResource(R.string.home_select_playlist)
    val titleStyle = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = aospCjkFontFamily()
    )
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // 标题窗宽度 = 最长标题；滑动行程再乘 1.35，让文字是"划出去"而不是原地闪掉。
    val slotWidthPx = remember(labels, selectLabel, titleStyle, density) {
        (labels + selectLabel).maxOf { measurer.measure(it, titleStyle, maxLines = 1).size.width }
    }
    val slotWidth = with(density) { slotWidthPx.toDp() }
    val travelPx = slotWidthPx * 1.35f

    Box(
        Modifier
            .width(slotWidth + 24.dp)
            // 左右各留 6dp 给淡化带，所以整条标题窗要左移 6dp，
            // 静止时首字才刚好落在页边距 20dp 上，和「随听」同一竖线。
            .offset(x = (-6).dp)
            // 用户 2026-10-25：右邻页标题（我的歌单）静止时停在标题条可视区
            // 内（1.35 / 2.7 倍行程处），2026-10-24 删掉窗口蒙版后它们直接裸露在
            // 「我的歌单」右边。窗口恢复裁剪让它们出不了窗，并补一条【常亮】的右侧
            // 软化带：贴着窗口右缘把内容渐隐到透明，裁切线永远不可见（禁硬边红线）。
            // 左侧不补：静止时左侧没有内容，滑出由外层标题条那条跟手左带在同一边缘出力。
            .padding(horizontal = 6.dp)
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val w = size.width
                val band = 16.dp.toPx()
                if (w > band) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            (w - band) / w to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    ) {
        labels.forEachIndexed { index, label ->
            Text(
                text = label,
                modifier = Modifier
                    .offset {
                        // 修正滑动方向：向左滑动手指（offsetState.value 增加），当前页标题往左滑出，下一页标题从右向左滑入
                        val delta = -(offsetState.value - index)
                        IntOffset((delta * travelPx).roundToInt(), 0)
                    }
                    .graphicsLayer {
                        // 用户 2026-10-22：滑动时三个分页标题被这条 alpha 同时压到 ~0.4，
                        // 看起来"字突然变得非常非常淡"。标题现在是横向抽换（旧标题向左划出、
                        // 新标题从右边划入，靠窗口裁切 + 两端淡化带收边），不该再整字变淡。
                        alpha = 1f - selectAlpha
                    },
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = aospCjkFontFamily(),
                maxLines = 1
            )
        }
        // 多选态标题：和一个固定页标题交叉淡化，位置完全重合，不硬切。
        Text(
            text = selectLabel,
            modifier = Modifier.graphicsLayer { alpha = selectAlpha },
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = aospCjkFontFamily(),
            maxLines = 1
        )
    }
}

/** 紧挨标题的三个指示点：当前页 5dp 实心，其余收小到 4dp 并减淡。 */
@Composable
private fun PageDots(
    pagerState: PagerState,
    alpha: () -> Float,
    modifier: Modifier = Modifier
) {
    if (pagerState.pageCount <= 1) return
    val offsetState = remember(pagerState) {
        derivedStateOf { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }
    val dotColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier.graphicsLayer { this.alpha = alpha() },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pagerState.pageCount) { index ->
            Box(
                Modifier
                    .size(5.dp)
                    // 4dp ↔ 5dp 用缩放实现：改 size 会触发整行重新测量摆放，
                    // 而缩放只在绘制阶段生效，滑动时零布局开销。
                    .graphicsLayer {
                        val nearness = (1f - abs(offsetState.value - index)).coerceIn(0f, 1f)
                        val s = 0.8f + 0.2f * nearness
                        scaleX = s
                        scaleY = s
                        this.alpha = 0.35f + 0.55f * nearness
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 第 1 页：我的歌单
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlaylistsPage(
    pagerState: PagerState,
    uiMaterialMode: Int,
    scrollNavigation: HomeScrollNavigation,
    appIconStyle: String,
    /** 用户 2026-11-01：详情开关上报（宿主让三大标题+毛玻璃卡一起淡出淡入）。 */
    onDetailChromeChanged: (Boolean) -> Unit = {},
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    onToggleCurrentPlayback: () -> Unit = {},
    listState: LazyListState,
    playlists: List<PlaylistWithCount>,
    libraryLoaded: Boolean,
    songs: List<Song> = emptyList(),
    backdrop: Backdrop?,
    menuBaseBackdrop: Backdrop? = null,
    contentStart: Dp,
    contentEnd: Dp,
    topInset: Dp = 0.dp,
    bottomInset: Dp,
    collapseShift: Dp = 58.dp,
    topSpacer: Dp,
    onLoggedOutSourceHeaderHeight: (Dp) -> Unit,
    inImportSelectMode: Boolean,
    selectedIds: List<Long>,
    selectedCloudKeys: List<String>,
    onToggleCloudSelect: (String) -> Unit,
    wobblePhase: () -> Float,
    wobbleAmplitude: Float,
    songWobbleAmplitude: Float = wobbleAmplitude,
    cloud: CloudHomeState?,
    platformName: String,
    pageAlpha: Animatable<Float, AnimationVector1D>,
    onToggleSelect: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    isRadioSwitchMode: Boolean = false,
    onSelectPlaylistFromSwitch: (Long) -> Unit = {},
    onPlaySongs: (List<Song>, Int) -> Unit = { _, _ -> },
    /** 用户 2026-10-25：歌单排序模式开关（菜单「歌单顺序」进入，点空白退出），宿主据此驱动摇晃。 */
    onReorderModeChanged: (Boolean) -> Unit = {},
    /** 用户 2026-10-31：排序模式单一事实源在宿主，这里参数接收、回调写回。 */
    reorderMode: Boolean = false,
    /** 用户 2026-10-31（第二轮）：歌单卡 Initial 打标回调（透传给每张卡）。 */
    onReorderCardGesture: (Boolean) -> Unit = {},
    onImportSelectCardGesture: (Boolean) -> Unit = {},
    scrimColor: Color = Color.Unspecified,
    /** 用户 2026-11-06：歌曲「音乐顺序」排序模式（歌曲菜单进入，点空白退出）。 */
    songReorderMode: Boolean = false,
    onSongReorderModeChanged: (Boolean) -> Unit = {},
    /** 用户 2026-11-06：歌曲菜单「编辑音乐」→ 宿主打开歌曲编辑页。 */
    onOpenEditSong: (Long) -> Unit = {},
    /** 用户 2026-11-07（任务6）：任一弹出菜单展开/收起时上报宿主（加号控件让层用）。 */
    onMenuOpenChanged: (Boolean) -> Unit = {},
    /** 弹出菜单提升回调：托管到 HomePagerSection 顶层，压过顶部五张推荐大卡。 */
    onMenuOverlayChanged: ((@Composable () -> Unit)?) -> Unit = {}
) {
    // 用户 2026-10-25：云端歌单二级页转场 —— 进场复用整页 pageAlpha 幕布（与发现页专区
    // 同一拍：淡出 → 换内容回顶 → 静置两帧 → 淡入）；退场只淡详情自己，歌单列表不动。
    val context = LocalContext.current
    val density = LocalDensity.current
    val app = remember { context.applicationContext as? PocketTuneApp }
    val repo = app?.repository

    val playlistDetailScope = rememberCoroutineScope()
    val playlistDetailAlpha = remember { Animatable(1f) }
    var openedLocalPlaylist by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var openedCloudSource by remember { mutableStateOf<RemotePlaylist?>(null) }
    var savedListScrollIndex by remember { mutableIntStateOf(0) }
    var savedListScrollOffset by remember { mutableIntStateOf(0) }
    var lastOpenedPlaylistKey by remember { mutableStateOf<String?>(null) }
    var returnPulseKey by remember { mutableStateOf<String?>(null) }
    val returnPulseScale = remember { Animatable(1f) }
    var returnPulseJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    androidx.compose.runtime.DisposableEffect(openedLocalPlaylist?.playlist?.id) {
        scrollNavigation.isLocalPlaylistOpen = { id -> openedLocalPlaylist?.playlist?.id == id }
        onDispose { scrollNavigation.isLocalPlaylistOpen = null }
    }

    val cachedPlaylistSongs = remember { mutableMapOf<Long, List<Song>>() }
    val localPlId = openedLocalPlaylist?.playlist?.id
    val isOpeningAllMusic = openedLocalPlaylist?.playlist?.name == "全部音乐"
    val localPlaylistSongs by androidx.compose.runtime.key(localPlId) {
        produceState(
            initialValue = cachedPlaylistSongs[localPlId] ?: if (isOpeningAllMusic) songs else emptyList(),
            localPlId, songs
        ) {
            if (localPlId != null && repo != null) {
                repo.observePlaylistSongs(localPlId).collect {
                    cachedPlaylistSongs[localPlId] = it
                    value = it
                }
            } else {
                value = emptyList()
            }
        }
    }
    val allPlaylistSongLinks by produceState(
        initialValue = emptyList<com.pocket.tune.data.db.PlaylistSong>(),
        repo
    ) {
        if (repo != null) {
            repo.observeAllPlaylistSongs().collect { value = it }
        }
    }

    // 用户 2026-11-01（修）：云端并集改为读 CloudHomeState 的预加载结果（启动后台拉一次、
    // 一次性赋值）—— 不再在详情里逐歌单拉边拉边刷（数量变变变 + 进详情卡）。
    val currentCloudSource = openedCloudSource
    val cloudSourceStillAvailable = currentCloudSource == null || cloud?.playlistAccount(currentCloudSource) != null
    LaunchedEffect(cloudSourceStillAvailable) {
        if (!cloudSourceStillAvailable) openedCloudSource = null
    }
    val allCloudSongs = cloud?.mergedCloudSongs.orEmpty()

            val cloudKey = cloud?.openedPlaylistKey
            var cloudImportedPrefsTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            var allCloudImportedPrefsTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            androidx.compose.runtime.DisposableEffect(cloudKey) {
                val prefs = context.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
                    allCloudImportedPrefsTick++
                    if (changedKey == cloudKey || changedKey == null) cloudImportedPrefsTick++
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val favoriteMembershipVersion by com.pocket.tune.data.repo.CloudFavoriteStore.version.let { flow ->
                androidx.compose.runtime.produceState(initialValue = flow.value, flow) {
                    flow.collect { value = it }
                }
            }
            val importedCloudSongs by produceState(initialValue = emptyList<Song>(), cloudKey, cloudImportedPrefsTick) {
                val key = cloudKey
                if (key != null && repo != null) {
                    val ids = context.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
                        .getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
                    repo.observeAllSongs().collect { songs -> value = songs.filter { it.id in ids } }
                }
            }
    val isPageAtTop: () -> Boolean = {
        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 1
    }
    fun capturePlaylistReturnAnchor(entryKey: String) {
        savedListScrollIndex = listState.firstVisibleItemIndex
        savedListScrollOffset = listState.firstVisibleItemScrollOffset
        lastOpenedPlaylistKey = entryKey
        returnPulseJob?.cancel()
        returnPulseKey = null
    }
    val openCloudPlaylistDetail: (RemotePlaylist, String) -> Unit = { playlist, entryKey ->
        capturePlaylistReturnAnchor(entryKey)
        openedCloudSource = playlist
        playlistDetailScope.launch {
            if (isPageAtTop()) {
                playlistDetailAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                openedLocalPlaylist = null
                cloud?.openCloudPlaylistDetail(playlist)
                playlistDetailAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            } else {
                pageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                openedLocalPlaylist = null
                cloud?.openCloudPlaylistDetail(playlist)
                listState.scrollToItem(0)
                withFrameNanos { }
                withFrameNanos { }
                pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            }
            Unit
        }
    }
    val openLocalPlaylistDetail: (PlaylistWithCount, String) -> Unit = { playlist, entryKey ->
        capturePlaylistReturnAnchor(entryKey)
        playlistDetailScope.launch {
            // Seed the detail from the actual playlist order before its first visible frame.
            val initialSongs = runCatching { repo?.getPlaylistSongs(playlist.playlist.id) }.getOrNull()
            if (initialSongs != null) cachedPlaylistSongs[playlist.playlist.id] = initialSongs
            if (isPageAtTop()) {
                playlistDetailAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                cloud?.closeCollection()
                openedLocalPlaylist = playlist
                withFrameNanos { }
                playlistDetailAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            } else {
                pageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                cloud?.closeCollection()
                openedLocalPlaylist = playlist
                listState.scrollToItem(0)
                withFrameNanos { }
                withFrameNanos { }
                pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            }
            Unit
        }
    }
    val closeAnyPlaylistDetail: () -> Unit = {
        playlistDetailScope.launch {
            val restoreIdx = savedListScrollIndex
            val restoreOff = savedListScrollOffset
            val pulseKey = lastOpenedPlaylistKey
            listState.stopScroll()
            val restoreNeedsScroll = restoreIdx > 0 || restoreOff > 1
            if (isPageAtTop() && !restoreNeedsScroll) {
                playlistDetailAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                openedLocalPlaylist = null
                cloud?.closeCollection()
                withFrameNanos { }
                playlistDetailAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            } else {
                pageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                openedLocalPlaylist = null
                cloud?.closeCollection()
                // Apply the saved anchor in the first measurement of the library. Never
                // measure the new screen at a song index left over from the detail list.
                listState.requestScrollToItem(restoreIdx.coerceAtLeast(0), restoreOff.coerceAtLeast(0))
                withFrameNanos { }
                withFrameNanos { }
                pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            }
            if (pulseKey != null) {
                returnPulseJob?.cancel()
                returnPulseJob = playlistDetailScope.launch {
                    returnPulseKey = pulseKey
                    returnPulseScale.snapTo(1f)
                    try {
                        returnPulseScale.animateTo(
                            targetValue = 1.048f,
                            animationSpec = spring(
                                dampingRatio = 0.68f,
                                stiffness = 600f,
                                visibilityThreshold = 0.0005f
                            )
                        )
                        delay(30L)
                        returnPulseScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = 490f,
                                visibilityThreshold = 0.0005f
                            )
                        )
                    } finally {
                        returnPulseScale.snapTo(1f)
                        if (returnPulseKey == pulseKey) returnPulseKey = null
                    }
                    Unit
                }
            }
            Unit
        }
    }
    LaunchedEffect(inImportSelectMode) {
        if (inImportSelectMode && (openedLocalPlaylist != null || cloud?.openedCollectionKind == "playlist")) {
            openedLocalPlaylist = null
            cloud?.closeCollection()
            listState.scrollToItem(0)
        }
        Unit
    }
    LaunchedEffect(cloud?.openedCollectionKind) {
        if (cloud?.openedCollectionKind == "playlist") {
            openedLocalPlaylist = null
        }
    }
    LaunchedEffect(playlists, libraryLoaded) {
        val opened = openedLocalPlaylist
        if (libraryLoaded && opened != null && playlists.none { it.playlist.id == opened.playlist.id }) {
            openedLocalPlaylist = null
        }
    }
    androidx.compose.runtime.DisposableEffect(scrollNavigation, playlists) {
        scrollNavigation.openLocalPlaylistById = { plId ->
            val target = playlists.firstOrNull { it.playlist.id == plId }
            if (target != null) {
                cloud?.closeCollection()
                openedCloudSource = null
                openedLocalPlaylist = target
            }
        }
        onDispose {
            if (scrollNavigation.openLocalPlaylistById != null) {
                scrollNavigation.openLocalPlaylistById = null
            }
        }
    }
    BackHandler(enabled = openedLocalPlaylist != null ||
        (cloud?.openedCollectionKind == "playlist" && cloud?.openedCollectionTitle != null)) {
        closeAnyPlaylistDetail()
    }

    var menuLocalTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var menuCloudName by remember { mutableStateOf<String?>(null) }
    // 用户 2026-11-04：锚点 State 直通 —— 菜单展开期间，歌单卡菜单按钮的
    // onGloballyPositioned 逐帧回传最新位置（列表上下滚动 / 横滑换页时它一直在
    // 动），菜单钉在卡片上跟走。本组件不读 .value，逐帧重组只发生在菜单内部，
    // 不会把整个 HomePagerSection 拖进逐帧重组。
    val menuAnchorState = remember { mutableStateOf(Rect.Zero) }
    val menuAnchorRevision = remember { intArrayOf(0) }
    var menuTargetKey by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuAnchorReady by remember { mutableStateOf(false) }
    // 用户 2026-11-04：外部收尾计数 —— 锚点卡片滚出列表 / 横滑落定到「为你推荐」
    // 时 +1，菜单本体收到后走自己的收起动画。
    var menuDismissTick by remember { mutableStateOf(0) }
    // 用户 2026-10-31：状态提升 —— 单一事实源在宿主（MainActivity 首页状态区），
    // 这里只读；原写入点全部改为 onReorderModeChanged 回写。
    val playlistReorderMode = reorderMode
    var pendingCoverTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var pendingCloudCoverKey by remember { mutableStateOf<String?>(null) }
    // 用户 2026-11-06：歌曲行菜单（右侧小箭头）状态 —— 与歌单菜单同一套
    // 锚点直通 / 就绪等待 / 外部收尾计数。
    var songMenuTarget by remember { mutableStateOf<Song?>(null) }
    var songMenuRemoteTarget by remember { mutableStateOf<RemoteSong?>(null) }
    val songMenuAnchorState = remember { mutableStateOf(Rect.Zero) }
    val songMenuAnchorRevision = remember { intArrayOf(0) }
    var songMenuOpen by remember { mutableStateOf(false) }
    var songMenuItemKey by remember { mutableStateOf<String?>(null) }
    var menuDismissPending by remember { mutableStateOf(false) }
    var songMenuDismissPending by remember { mutableStateOf(false) }
    var menuGestureActive by remember { mutableStateOf(false) }
    var songMenuAnchorReady by remember { mutableStateOf(false) }
    var songMenuDismissTick by remember { mutableStateOf(0) }
    // 用户 2026-11-04：菜单开着横滑回「为你推荐」—— 菜单已跟随歌单卡滑出屏幕，
    // pager 落定在别的页后把菜单收掉；滑到一半又滑回来（没落定）则不打扰。
    // beyondViewportPageCount=1 时歌单页切走也不销毁，所以这条落定信号必须单独看。
    LaunchedEffect(pagerState) {
        // 用户 2026-11-07（任务5）：换页落定后，展开中的两类菜单（歌单卡菜单 +
        // 歌曲行菜单）都要带着各自的收起动画收掉，绝不能开着跨到另一页去。
        snapshotFlow { Triple(pagerState.isScrollInProgress, pagerState.currentPage, Pair(menuOpen, songMenuOpen)) }
            .collect { (scrolling, page, menus) ->
                if (!scrolling && page != 1) {
                    val (active, songActive) = menus
                    if (active) menuDismissTick++
                    if (songActive) songMenuDismissTick++
                }
            }
    }
    // 用户 2026-11-07（任务6）：菜单展开状态上报宿主 —— 加号控件在菜单展开期间
    // 让层到歌单页之下，「包含歌单」长子面板跟随卡片经过右上区域时不再被盖住。
    LaunchedEffect(menuOpen, songMenuOpen) {
        onMenuOpenChanged(menuOpen || songMenuOpen)
    }
    val songReorder = songReorderMode
    val songReorderCornerProgress by animateFloatAsState(
        targetValue = if (songReorder) 1f else 0f,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "songReorderCornerProgress"
    )
    // 用户 2026-11-06：置顶/删除的「淡出 → 提交 → 淡入」刷新透明度。只乘在列表内容
    // （歌单卡 / 歌曲行 / 来源图标行）上 —— 左上角标题、右上下载控件、毛玻璃卡、
    // 右侧封面轨都在列表外的浮层里，分区标题（我创建的/我收藏的歌单）是独立 item，
    // 全都不参与淡出淡入；滚动位置原样保留（LazyColumn 按 key 锚定）。
    val pinRefreshAlpha = remember { Animatable(1f) }
    val deletingSongAlpha = remember { Animatable(1f) }
    var deletingSongId by remember { mutableStateOf<Long?>(null) }
    // 正在置顶/取消置顶移动中的歌单 key（仅用于位移期间临时提层，确保上移歌单从上方滑过）。
    var pinActingKey by remember { mutableStateOf<String?>(null) }
    val playlistPinLock = remember { Mutex() }
    var songPinActingKey by remember { mutableStateOf<String?>(null) }
    val orderPrefs = remember(context) {
        context.getSharedPreferences("home_playlist_order", android.content.Context.MODE_PRIVATE)
    }
    var allMusicMixedOrderKeys by remember {
        mutableStateOf(runCatching {
            val array = org.json.JSONArray(orderPrefs.getString("all_music_mixed_order", "[]"))
            List(array.length()) { array.getString(it) }
        }.getOrDefault(emptyList<String>()))
    }
    val isOpenedDefaultAllMusic = openedLocalPlaylist?.playlist?.name == "全部音乐"
    val openedDisplayCloudSongs = if (isOpenedDefaultAllMusic) allCloudSongs else emptyList()
    // 用户 2026-11-07：本地歌单拖拽落位的乐观显示序 —— 松手提交时先把新顺序写进
    // 这里（与 dragKey 清空同一帧生效），再异步落库；数据库流回流顺序一致后由下面
    // 的 effect 自动撤掉覆盖。没有它，"新槽位 + 旧位移" 会错位一帧（歌单卡同款闪烁）。
    var localSongOrderOverride by remember(openedLocalPlaylist?.playlist?.id) { mutableStateOf<List<Song>?>(null) }
    LaunchedEffect(localPlaylistSongs, localSongOrderOverride) {
        val override = localSongOrderOverride
        if (override != null && override.map { it.id } == localPlaylistSongs.map { it.id }) {
            localSongOrderOverride = null
        }
    }
    val displayLocalSongs = localSongOrderOverride ?: localPlaylistSongs
    val songOwner = localPlId ?: cloud?.openedPlaylistKey
    val latestSongOwner by rememberUpdatedState(songOwner)
    val songStridePx = with(LocalDensity.current) { (52.dp.roundToPx() + 2 * 7.dp.roundToPx()).toFloat() }
    val songDrag = rememberListReorderState(listState, songStridePx, owner = songOwner)
    val latestLocalSongs by rememberUpdatedState(localPlaylistSongs)
    val latestOpenedPlaylistId by rememberUpdatedState(localPlId)
    val onSongMenuAnchorChanged: (Rect) -> Unit = { rect ->
        if (listState.layoutInfo.visibleItemsInfo.any { it.key == songMenuItemKey }) {
            songMenuAnchorState.value = rect
            songMenuAnchorRevision[0]++
        }
    }
    val cloudPlaylistPrefs = remember(context) {
        context.getSharedPreferences("home_cloud_playlist_customizations", android.content.Context.MODE_PRIVATE)
    }
    var cloudCustomizationVersion by remember { mutableIntStateOf(0) }
    var pendingPlaylistRename by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val menuListBackdrop = com.hakim.liquify.backdrops.rememberLayerBackdrop()
    val menuBackdropBase = menuBaseBackdrop ?: backdrop
    val menuBackdrop = if (menuBackdropBase != null)
        com.hakim.liquify.backdrops.rememberCombinedBackdrop(menuBackdropBase, menuListBackdrop)
    else menuListBackdrop
    val detailOverscroll = rememberOverscrollEffect()
    val menuOverscroll = remember(detailOverscroll) { detailOverscroll?.withoutVisualEffect() }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onReorderModeChanged(false)
            onSongReorderModeChanged(false)
        }
    }
    BackHandler(playlistReorderMode && !menuOpen) { onReorderModeChanged(false) }
    // 用户 2026-11-06：音乐顺序模式的返回键退出（只在歌单详情打开时有意义）。
    BackHandler(songReorder && !songMenuOpen && (openedLocalPlaylist != null || cloud?.openedCollectionKind == "playlist")) { onSongReorderModeChanged(false) }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = pendingCoverTarget
        val cloudKey = pendingCloudCoverKey
        pendingCoverTarget = null
        pendingCloudCoverKey = null
        if (uri != null && cloudKey != null) playlistDetailScope.launch {
            runCatching {
                val repository = requireNotNull(repo)
                val newPath = repository.saveCloudPlaylistCover(uri)
                val oldPath = cloudPlaylistPrefs.getString("cover:$cloudKey", null)
                cloudPlaylistPrefs.edit().putString("cover:$cloudKey", newPath).apply()
                cloudCustomizationVersion++
                if (oldPath != newPath) repository.fileStore.deleteQuiet(oldPath)
            }.onFailure { com.pocket.tune.ui.components.PocketToast.makeText(context, context.getString(R.string.playlist_cover_save_failed), 0).show() }
        }
        if (uri != null && target != null) playlistDetailScope.launch {
            pendingPlaylistRename?.join()
            runCatching {
                repo?.getPlaylist(target.playlist.id)?.let { current ->
                    repo.updatePlaylistDetails(current, current.name, uri)
                }
            }
                .onFailure { com.pocket.tune.ui.components.PocketToast.makeText(context, context.getString(R.string.playlist_cover_save_failed), 0).show() }
        }
    }
    var savedOrder by remember {
        mutableStateOf(runCatching {
            val array = org.json.JSONArray(orderPrefs.getString("keys", "[]"))
            List(array.length()) { array.getString(it) }
        }.getOrDefault(emptyList<String>()))
    }
    val fetchedCloudCounts = cloud?.cloudFetchedCounts.orEmpty()
    val firstCloudSongCovers = cloud?.cloudFirstSongCovers.orEmpty()
    val remotePlaylists = cloud?.playlists.orEmpty()
    // 用户 2026-12-03：退出登录时转存的「下载到手」本地歌单 —— 重新登录、云端歌单回来后并回原歌单。
    val logoutKeeperVersion by com.pocket.tune.data.repo.LogoutPlaylistKeeper.version.collectAsState()
    LaunchedEffect(remotePlaylists, repo) {
        if (remotePlaylists.isNotEmpty()) {
            com.pocket.tune.data.repo.LogoutPlaylistKeeper.rememberPlaylists(remotePlaylists)
            val repository = repo ?: return@LaunchedEffect
            com.pocket.tune.data.repo.LogoutPlaylistKeeper.restoreOnLogin(
                context, repository, remotePlaylists.map { it.homeKey }.toSet()
            )
        }
    }
    val availableEntries = remember(
        playlists, remotePlaylists, songs, allCloudSongs, inImportSelectMode,
        cloudCustomizationVersion, allCloudImportedPrefsTick, firstCloudSongCovers, logoutKeeperVersion
    ) {
        val importedPrefs = context.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
        val songById = songs.associateBy { it.id }
        // No catalog scan when none of the imported rows needs cover fallback.
        val mergedKeys by lazy(LazyThreadSafetyMode.NONE) {
            allCloudSongs.mapTo(HashSet()) {
                com.pocket.tune.data.repo.CloudFavoriteStore.songKey(it.title, it.artist)
            }
        }
        val remote = remotePlaylists.mapNotNull {
            val key = it.homeKey
            if (cloudPlaylistPrefs.getBoolean("hidden:$key", false)) null else {
                val name = cloudPlaylistPrefs.getString("name:$key", null) ?: it.name
                val customCover = cloudPlaylistPrefs.getString("cover:$key", null)
                val importedSongsForKey = importedPrefs.getStringSet(key, emptySet()).orEmpty()
                    .mapNotNull { idStr -> idStr.toLongOrNull()?.let { songById[it] } }
                val extraImportedCover = importedSongsForKey.firstOrNull { song ->
                    !song.artworkPath.isNullOrBlank() &&
                        com.pocket.tune.data.repo.CloudFavoriteStore.songKey(song.title, song.artist) !in mergedKeys
                }?.artworkPath
                val anyImportedCover = importedSongsForKey.firstOrNull { !it.artworkPath.isNullOrBlank() }?.artworkPath
                val cover = customCover ?: extraImportedCover ?: firstCloudSongCovers[key] ?: anyImportedCover ?: it.coverUrl
                HomePlaylistEntry(key, remote = it.copy(name = name, coverUrl = cover))
            }
        }
        remote + playlists.map { HomePlaylistEntry("local:${it.playlist.id}", local = it) }
    }
    var pinnedKeys by remember { mutableStateOf(orderPrefs.getStringSet("pinned", emptySet())?.toSet().orEmpty()) }
    var pinnedSongKeys by remember { mutableStateOf(orderPrefs.getStringSet("pinned_songs", emptySet())?.toSet().orEmpty()) }
    // 用户 2026-11-07（任务4）：歌曲置顶淡出淡入的逐行豁免 —— 其余「已置顶」歌曲
    // 在刷新期间保持 1f 不闪；当事人与未置顶区域照常（rowPinnedKey 为该行的
    // 置顶键 "local:{id}" / "remote:{songId}"，不参与置顶概念的行传 null）。
    fun songRowRefreshAlpha(rowPinnedKey: String?): Float {
        val base = pinRefreshAlpha.value
        if (base >= 1f) return 1f
        if (rowPinnedKey != null && rowPinnedKey != songPinActingKey && rowPinnedKey in pinnedSongKeys) return 1f
        return base
    }
    // 用户 2026-10-31：分区收缩状态（我创建的歌单 / 我收藏的歌单，默认展开）。
    // 用户 2026-11-01：歌单从转圈圈加载完成到歌曲列表呈现，带有柔和丝滑的淡入效果（360ms）
    val cloudSongsReady = cloud?.openedCollectionSongs?.isNotEmpty() == true
    val cloudSongListAlpha = remember(cloud?.openedPlaylistKey) { Animatable(0f) }
    LaunchedEffect(cloudSongsReady, cloud?.openedPlaylistKey) {
        if (cloudSongsReady) {
            cloudSongListAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        } else {
            cloudSongListAlpha.snapTo(0f)
        }
    }

    var allMusicSourcesReady by remember(localPlId, cloud) {
        mutableStateOf(!isOpenedDefaultAllMusic || cloud == null ||
            (!cloud.playlistsLoading && !cloud.mergedCloudLoading &&
                (cloud.playlists.isEmpty() || cloud.mergedCloudSongs.isNotEmpty())))
    }
    LaunchedEffect(localPlId, cloud) {
        if (!isOpenedDefaultAllMusic || cloud == null) {
            allMusicSourcesReady = true
        } else {
            if (cloud.playlistsLoading) snapshotFlow { !cloud.playlistsLoading }.first { it }
            if (cloud.mergedCloudLoading) {
                snapshotFlow { !cloud.mergedCloudLoading }.first { it }
            } else if (cloud.mergedCloudSongs.isEmpty() && cloud.playlists.isNotEmpty()) {
                runCatching { cloud.loadMergedCloudSongs() }
            }
            allMusicSourcesReady = true
        }
        Unit
    }

    var createdZoneExpanded by remember { mutableStateOf(true) }
    var collectedZoneExpanded by remember { mutableStateOf(true) }
    var createdZoneAnimating by remember { mutableStateOf(false) }
    var collectedZoneAnimating by remember { mutableStateOf(false) }
    // A shared timeline runs in reverse during collapse.
    val createdZoneProgress = remember { Animatable(1f) }
    val collectedZoneProgress = remember { Animatable(1f) }
    var excludedPlaylistKeys by remember {
        mutableStateOf(orderPrefs.getStringSet("excluded_playlists", emptySet())?.toSet().orEmpty())
    }
    // 用户 2026-12-03：退出/重新登录时歌单在云端与本地之间转存，排序键随之改名 —— 这里重读偏好，
    // 转存后的歌单留在原来的排序/置顶位置，不跳位。
    LaunchedEffect(logoutKeeperVersion) {
        savedOrder = runCatching {
            val array = org.json.JSONArray(orderPrefs.getString("keys", "[]"))
            List(array.length()) { array.getString(it) }
        }.getOrDefault(savedOrder)
        pinnedKeys = orderPrefs.getStringSet("pinned", emptySet())?.toSet().orEmpty()
        excludedPlaylistKeys = orderPrefs.getStringSet("excluded_playlists", emptySet())?.toSet().orEmpty()
    }
    fun isDefault(entry: HomePlaylistEntry) = entry.local?.playlist?.name == "全部音乐"
    // 用户 2026-10-31：「全部音乐」默认自动置顶此前从未真正生效 —— 置顶集合为空时它
    // 排在列表最后（用户截图里它挂在底部）。一次性迁移：把它的 key 补进置顶集合并
    // 落盘；此后用户手动取消置顶照旧持久生效，不会再被顶回来。
    LaunchedEffect(availableEntries) {
        if (orderPrefs.getBoolean("all_music_default_pin_v1", false)) return@LaunchedEffect
        val def = availableEntries.firstOrNull { isDefault(it) } ?: return@LaunchedEffect
        if (def.key !in pinnedKeys) {
            pinnedKeys = pinnedKeys + def.key
            orderPrefs.edit().putStringSet("pinned", pinnedKeys).apply()
        }
        orderPrefs.edit().putBoolean("all_music_default_pin_v1", true).apply()
    }
    fun zoneOfEntry(entry: HomePlaylistEntry): Int = when {
        isDefault(entry) -> 0
        entry.remote?.isFavoriteList == true || entry.remote?.type == 3 ||
            entry.local?.playlist?.name.let { it == "我喜欢" || it == "我喜欢的音乐" } -> 1
        entry.remote?.type == 1 || entry.remote?.type == 2 -> 3
        else -> 2
    }
    val orderedCloudAccounts = cloud?.orderedAccounts.orEmpty()
    val accountOrderRanks = remember(orderedCloudAccounts) {
        orderedCloudAccounts.withIndex().associate { (i, acc) -> acc.key to i }
    }
    fun entryAccountRank(entry: HomePlaylistEntry): Int =
        entry.remote?.let { accountOrderRanks[it.accountKey] ?: orderedCloudAccounts.size }
            ?: (orderedCloudAccounts.size + 1)

    val accountOrderSig = remember(orderedCloudAccounts) {
        orderedCloudAccounts.joinToString("|") { "${it.platform.id}:${it.userId}" }
    }
    var appliedAccountOrderSig by remember {
        mutableStateOf(orderPrefs.getString("account_order_sig", "") ?: "")
    }
    LaunchedEffect(accountOrderSig, availableEntries, cloud?.playlistsLoading, pinnedKeys) {
        if (accountOrderSig.isEmpty() || accountOrderSig == appliedAccountOrderSig) return@LaunchedEffect
        val allAccountsPresent = orderedCloudAccounts.all { acc ->
            remotePlaylists.any { it.accountKey == acc.key }
        }
        if (cloud?.playlistsLoading == true && !allAccountsPresent) return@LaunchedEffect
        val existingRanks = savedOrder.withIndex().associate { it.value to it.index }
        val fallbackIndex = availableEntries.withIndex().associate { (i, e) -> e.key to i }
        val reordered = availableEntries.sortedWith(
            compareBy(
                { e: HomePlaylistEntry -> if (zoneOfEntry(e) <= 1) 0 else zoneOfEntry(e) },
                { e: HomePlaylistEntry -> if (e.key in pinnedKeys) -1 else 0 },
                { e: HomePlaylistEntry -> if (e.key in pinnedKeys) 0 else zoneOfEntry(e) },
                { e: HomePlaylistEntry -> if (e.key in pinnedKeys) 0 else entryAccountRank(e) },
                { e: HomePlaylistEntry -> existingRanks[e.key] ?: (1_000_000 + (fallbackIndex[e.key] ?: Int.MAX_VALUE)) }
            )
        )
        val visibleKeys = reordered.map { it.key }
        val visibleSet = visibleKeys.toSet()
        val nextSaved = visibleKeys + savedOrder.filterNot { it in visibleSet }
        savedOrder = nextSaved
        appliedAccountOrderSig = accountOrderSig
        orderPrefs.edit()
            .putString("keys", org.json.JSONArray(nextSaved).toString())
            .putString("account_order_sig", accountOrderSig)
            .apply()
    }

    // 统一排序器：按模块（顶部全部音乐/我喜欢、我创建的歌单、我收藏的歌单）与是否置顶分区，
    // 同区内部按 savedOrder 顺序排列（新出现的歌单按「模块子区 → 账号顺序 → 原顺序」兜底）；
    // 切换账号时由上方 effect 按新账号顺序统一重排未置顶歌单并落盘，
    // 取消置顶时不会再被账号顺序强行弹回历史原位。
    fun playlistEntryOrder(pinned: Set<String>, ranks: Map<String, Int>): Comparator<HomePlaylistEntry> {
        val rawIndex = availableEntries.withIndex().associate { (i, e) -> e.key to i }
        val fallback = availableEntries
            .sortedWith(
                compareBy<HomePlaylistEntry>(
                    { zoneOfEntry(it) },
                    { entryAccountRank(it) },
                    { rawIndex[it.key] ?: Int.MAX_VALUE }
                )
            )
            .withIndex()
            .associate { (i, e) -> e.key to (1_000_000 + i) }
        return compareBy(
            { e: HomePlaylistEntry -> if (zoneOfEntry(e) <= 1) 0 else zoneOfEntry(e) },
            { e: HomePlaylistEntry -> if (e.key in pinned) -1 else 0 },
            { e: HomePlaylistEntry -> ranks[e.key] ?: fallback[e.key] ?: Int.MAX_VALUE }
        )
    }
    val entries = remember(availableEntries, savedOrder, pinnedKeys, accountOrderRanks) {
        val ranks = savedOrder.withIndex().associate { it.value to it.index }
        availableEntries.sortedWith(playlistEntryOrder(pinnedKeys, ranks))
    }
    val latestEntries by rememberUpdatedState(entries)

    val defaultAllMusicPlaylistId = remember(playlists) {
        playlists.firstOrNull { it.playlist.name == "全部音乐" }?.playlist?.id
    }
    val localPlaylistSongsById = remember(allPlaylistSongLinks, songs, playlists) {
        val songById = songs.associateBy { it.id }
        val validPlaylistIds = playlists.mapTo(HashSet()) { it.playlist.id }
        val grouped = HashMap<Long, MutableList<Song>>()
        for (link in allPlaylistSongLinks) {
            if (link.playlistId !in validPlaylistIds) continue
            val s = songById[link.songId] ?: continue
            grouped.getOrPut(link.playlistId) { ArrayList() }.add(s)
        }
        grouped
    }
    val cloudImportedSongsByKey = remember(songs, remotePlaylists, allCloudImportedPrefsTick) {
        val importedPrefs = context.getSharedPreferences("cloud_playlist_local_songs", android.content.Context.MODE_PRIVATE)
        val songById = songs.associateBy { it.id }
        buildMap<String, List<Song>> {
            for (pl in remotePlaylists) {
                val list = importedPrefs.getStringSet(pl.homeKey, emptySet()).orEmpty()
                    .mapNotNull { idStr -> idStr.toLongOrNull()?.let { songById[it] } }
                if (list.isNotEmpty()) put(pl.homeKey, list)
            }
        }
    }
    // The off-screen page stays mounted for navigation callbacks, but do not
    // rebuild every mixed row during cold-start account sync on the recommendation tab.
    // Once visited, retain the original behavior and the playlist's scroll/drag state.
    var playlistSeen by remember(pagerState) { mutableStateOf(false) }
    val needCatalog = playlistSeen || isOpenedDefaultAllMusic || inImportSelectMode ||
        pagerState.currentPage == 1 || pagerState.targetPage == 1
    if (needCatalog && !playlistSeen) SideEffect { playlistSeen = true }
    if (needCatalog) SideEffect { cloud?.requestLibrarySongs() }
    val perCloudPlaylistSongs = if (needCatalog) cloud?.cloudPlaylistSongs.orEmpty() else emptyMap()
    val computedAllMusicItems: List<MixedSongItem> = remember(
        needCatalog, songs,
        playlists,
        defaultAllMusicPlaylistId,
        allPlaylistSongLinks,
        cloudImportedSongsByKey,
        entries,
        excludedPlaylistKeys,
        orderedCloudAccounts,
        perCloudPlaylistSongs,
        allCloudSongs,
        favoriteMembershipVersion,
        pinnedSongKeys
    ) {
        if (!needCatalog) return@remember emptyList<MixedSongItem>()
        val validNonDefaultLocalIds = playlists.mapNotNull { p ->
            p.playlist.id.takeIf { it != defaultAllMusicPlaylistId }
        }.toHashSet()
        val confirmedLocalSongIds = HashSet<Long>()
        val nonDefaultMemberships = HashMap<Long, MutableSet<String>>()
        for (link in allPlaylistSongLinks) {
            confirmedLocalSongIds.add(link.songId)
            if (link.playlistId in validNonDefaultLocalIds) {
                nonDefaultMemberships.getOrPut(link.songId) { HashSet() }.add("local:${link.playlistId}")
            }
        }
        for ((cKey, impSongs) in cloudImportedSongsByKey) {
            for (s in impSongs) {
                confirmedLocalSongIds.add(s.id)
                nonDefaultMemberships.getOrPut(s.id) { HashSet() }.add(cKey)
            }
        }
        val allowUnlinkedFallback = allPlaylistSongLinks.isEmpty() && playlists.isEmpty()
        fun isLocalSongIncluded(song: Song): Boolean {
            if (!allowUnlinkedFallback && song.id !in confirmedLocalSongIds) return false
            val memberKeys = nonDefaultMemberships[song.id]
            return memberKeys.isNullOrEmpty() || memberKeys.any { it !in excludedPlaylistKeys }
        }

        // 1. 最顶层模块：用户通过粘贴链接下载与相册视频提取（及本地导入）的歌曲，新添加排最顶上
        val includedTier0Locals = songs
            .filter { s -> (repo?.isDownloadedAudio(s.audioPath) != false) && isLocalSongIncluded(s) }
            .sortedWith(compareByDescending<Song> { it.createdAt }.thenByDescending { it.id })

        val seenTitleArtistKeys = includedTier0Locals.mapTo(HashSet()) { s ->
            com.pocket.tune.data.repo.CloudFavoriteStore.songKey(s.title, s.artist)
        }
        val seenRecordingKeys = HashSet<String>()
        val orderedClouds = ArrayList<RemoteSong>()

        // 2. 各登录云端账号模块：严格按「切换账号」顺序（当前账号第一、第二账号其次…），
        //    每个账号内部严格按「我的歌单」当前排列（我喜欢 → 我创建的歌单 → 我收藏的歌单），且仅计入「包含歌单」已勾选项
        for (acc in orderedCloudAccounts) {
            val accEntries = entries.filter { e ->
                e.remote?.accountKey == acc.key && e.key !in excludedPlaylistKeys
            }
            if (accEntries.isEmpty()) continue
            val hasPerPlaylistData = accEntries.any { it.key in perCloudPlaylistSongs }
            if (hasPerPlaylistData) {
                for (entry in accEntries) {
                    val rawPlSongs = perCloudPlaylistSongs[entry.key] ?: continue
                    val visiblePlSongs = if (entry.remote?.isFavoriteList == true) {
                        com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(context, rawPlSongs)
                    } else {
                        rawPlSongs
                    }
                    for (rs in visiblePlSongs) {
                        val recKey = rs.recordingKey()
                        val taKey = com.pocket.tune.data.repo.CloudFavoriteStore.songKey(rs.title, rs.artist)
                        if (seenRecordingKeys.add(recKey) && taKey !in seenTitleArtistKeys) {
                            orderedClouds.add(rs)
                        }
                    }
                }
            } else {
                for (rs in cloud?.accountMergedSongs(acc.key).orEmpty()) {
                    val recKey = rs.recordingKey()
                    val taKey = com.pocket.tune.data.repo.CloudFavoriteStore.songKey(rs.title, rs.artist)
                    if (seenRecordingKeys.add(recKey) && taKey !in seenTitleArtistKeys) {
                        orderedClouds.add(rs)
                    }
                }
            }
        }

        // 兜底：未落盘串流记录（如退出账号或仅本地歌单留存的云端记录）若未被上方覆盖也不丢失
        val cloudTitleArtistKeys = orderedClouds.mapTo(HashSet()) { rs ->
            com.pocket.tune.data.repo.CloudFavoriteStore.songKey(rs.title, rs.artist)
        }
        val extraStreamedLocals = songs.filter { s ->
            repo?.isDownloadedAudio(s.audioPath) == false &&
                isLocalSongIncluded(s) &&
                com.pocket.tune.data.repo.CloudFavoriteStore.songKey(s.title, s.artist).let { k ->
                    k !in seenTitleArtistKeys && k !in cloudTitleArtistKeys
                }
        }

        val combined: List<MixedSongItem> =
            includedTier0Locals.map { MixedSongItem.Local(it) } +
                orderedClouds.map { MixedSongItem.Cloud(it) } +
                extraStreamedLocals.map { MixedSongItem.Local(it) }

        if (pinnedSongKeys.isEmpty()) {
            combined
        } else {
            val pinRank = pinnedSongKeys.withIndex().associate { it.value to it.index }
            fun rowPinKey(item: MixedSongItem): String = when (item) {
                is MixedSongItem.Local -> "local:${item.song.id}"
                is MixedSongItem.Cloud -> "remote:${item.song.songId}"
            }
            val (pinnedItems, unpinnedItems) = combined.partition { rowPinKey(it) in pinRank }
            pinnedItems.sortedBy { pinRank[rowPinKey(it)] ?: Int.MAX_VALUE } + unpinnedItems
        }
    }
    var allMusicDragOverride by remember(
        songs,
        excludedPlaylistKeys,
        orderedCloudAccounts,
        entries,
        pinnedSongKeys
    ) {
        mutableStateOf<List<MixedSongItem>?>(null)
    }
    val allMusicDisplayItems = allMusicDragOverride ?: computedAllMusicItems
    val allDisplayItems: List<MixedSongItem> = remember(
        isOpenedDefaultAllMusic,
        displayLocalSongs,
        allMusicDisplayItems
    ) {
        if (isOpenedDefaultAllMusic) {
            allMusicDisplayItems
        } else {
            displayLocalSongs.map { MixedSongItem.Local(it) }
        }
    }
    val latestMixedSongs by rememberUpdatedState(allDisplayItems)
    val localSongsReady = allMusicSourcesReady && allDisplayItems.isNotEmpty()
    val localSongListAlpha = remember(openedLocalPlaylist?.playlist?.id) { Animatable(0f) }
    LaunchedEffect(localSongsReady, openedLocalPlaylist?.playlist?.id) {
        if (localSongsReady) {
            localSongListAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        } else {
            localSongListAlpha.snapTo(0f)
        }
        Unit
    }
    fun applySongDrop(dragKey: String, from: Int, to: Int) {
        if (latestSongOwner != songOwner) return
        val plId = latestOpenedPlaylistId
        if (plId != null) {
            val moved = latestMixedSongs.toMutableList()
            if (moved.getOrNull(from)?.key != dragKey || to !in moved.indices) return
            moved.add(to, moved.removeAt(from))
            if (isOpenedDefaultAllMusic) {
                allMusicDragOverride = moved
            } else {
                val locals = moved.mapNotNull { (it as? MixedSongItem.Local)?.song }
                if (locals.isNotEmpty()) {
                    localSongOrderOverride = locals
                    playlistDetailScope.launch {
                        runCatching { repo?.reorderPlaylist(plId, locals.map { it.id }) }.onFailure {
                            if (latestSongOwner == songOwner && localSongOrderOverride == locals) {
                                localSongOrderOverride = null
                            }
                        }
                    }
                }
            }
        } else if (cloud?.openedCollectionKind == "playlist") {
            val moved = cloud.openedCollectionSongs.toMutableList()
            val currentSong = moved.getOrNull(from) ?: return
            if (to !in moved.indices || (dragKey != "csong:${currentSong.songId}" &&
                        dragKey != "csong:${currentSong.songId}:$from")) return
            moved.add(to, moved.removeAt(from))
            cloud.openedCollectionSongs = moved
        }
    }
    // 拖拽目标允许的索引范围：与 onDragBy 的分区钳制同源。顶部模块（zone 0/1）
    // 整体可互换（原样保留）；其余分区（用户 2026-11-07 任务2）内部再分
    // 「已置顶子区 / 未置顶子区」，只能在各自子区内拖动换位 —— 边界手感与分区
    // 边界完全一致（越界阻尼、拖不过去、松手回弹），置顶/取消置顶后子区归属
    // 随 pinnedKeys 立即更新。已置顶卡按排序规则连续排在分区块顶部，子区必连续。
    fun dragIndexRange(key: String?): IntRange {
        val dragged = latestEntries.firstOrNull { it.key == key } ?: return IntRange(0, latestEntries.lastIndex)
        val z = zoneOfEntry(dragged)
        val zg = if (z <= 1) 0 else z
        val draggedPinned = dragged.key in pinnedKeys
        val idxs = latestEntries.indices.filter {
            val e = latestEntries[it]
            val ez = zoneOfEntry(e)
            val ezg = if (ez <= 1) 0 else ez
            ezg == zg && (e.key in pinnedKeys) == draggedPinned
        }
        return IntRange(idxs.minOrNull() ?: 0, idxs.maxOrNull() ?: latestEntries.lastIndex)
    }
    val stridePx = with(LocalDensity.current) { (64.dp.roundToPx() + 10.dp.roundToPx()).toFloat() }
    val playlistDrag = rememberListReorderState(
        listState, stridePx, rubberBand = with(LocalDensity.current) { 36.dp.toPx() }
    )
    fun applyPlaylistDrop(key: String, from: Int, to: Int) {
        val current = latestEntries.toMutableList()
        if (current.getOrNull(from)?.key != key || to !in dragIndexRange(key)) return
        current.add(to, current.removeAt(from))
        // Keep keys for signed-out accounts and temporarily missing cloud lists.
        val orderedKeys = current.map { it.key }
        val visibleKeys = orderedKeys.toSet()
        savedOrder = orderedKeys + savedOrder.filterNot { it in visibleKeys }
        orderPrefs.edit().putString("keys", org.json.JSONArray(savedOrder).toString()).apply()
    }

    /**
     * 用户 2026-11-06（改版）：置顶歌单不再做「飞到顶上」的位移动画 —— 旧实现程序化
     * 走拖拽管线，分区模式下「写 pinnedKeys 触发整表重组」与「settle 位移动画」互相
     * 抢帧：卡片先被画到分区首位再叠满程位移，飞到分区标题上面、首位空出一帧才恢复
     * （用户反馈的严重 bug）。现在改为「列表内容淡出 → 提交置顶 → 淡入」：
     * LazyColumn 按 key 锚定滚动位置，停留在原地；淡入后唯一的变化就是刚置顶的那张
     * 卡已经不在当前位置（它去了分区首位）。标题/下载控件/毛玻璃卡/封面轨/分区标题
     * 全都不参与。
     * 用户 2026-11-07：淡出淡入按【模块分区】执行 —— 只有被置顶歌单所在的模块
     * （顶部「全部音乐/我喜欢」、我创建的歌单、我收藏的歌单）内部的歌单卡参与
     * 淡出淡入，其余模块完全静止（用户明确要求，严禁全体模块同时淡出淡入）。
     * 顶部模块的「置顶」改为显式提到模块首位：该模块排序只看排名（见
     * playlistEntryOrder，否则全部音乐的默认自动置顶会永久压住我喜欢）。
     * 用户 2026-11-07（任务1）：先投影「这次置顶/取消之后的视觉顺序」—— 与当前
     * 完全一致（例如该歌单本来就排在它分组第 1 位）就只落盘、不播任何动画，
     * 列表纹丝不动；位置确实会变的置顶保持原淡出淡入手感，不受影响。
     */
    var pinActingGeneration by remember { mutableIntStateOf(0) }

    /**
     * 歌单置顶 / 取消置顶：
     * - 置顶：提到所属模块最顶位，仅位置变动的卡片平滑位移；
     * - 取消置顶：若原本就是该模块最后一个置顶歌单则原地不动，否则移到剩余最后一个置顶歌单正下方，
     *   不再弹回置顶前的历史原位；图钉图标原地淡入/淡出。
     */
    fun pinPlaylistToTop(key: String) {
        if (playlistDrag.key != null) return
        playlistDetailScope.launch {
            var shouldHighlightMove = false
            var myGen = 0
            playlistPinLock.lock()
            try {
                val current = latestEntries
                val from = current.indexOfFirst { it.key == key }
                if (from < 0 || playlistDrag.key != null) return@launch
                val nowPinned = key !in pinnedKeys
                val entryZone = zoneOfEntry(current[from])
                val targetZoneGroup = if (entryZone <= 1) 0 else entryZone
                val newPinned = if (nowPinned) pinnedKeys + key else pinnedKeys - key
                val projected = current.toMutableList()
                val movedEntry = projected.removeAt(from)
                if (nowPinned) {
                    val moduleFirstIdx = projected.indexOfFirst {
                        val z = zoneOfEntry(it)
                        (if (z <= 1) 0 else z) == targetZoneGroup
                    }
                    val insertAt = if (moduleFirstIdx >= 0) moduleFirstIdx else from.coerceIn(0, projected.size)
                    projected.add(insertAt, movedEntry)
                } else {
                    val lastRemainingPinnedIdx = projected.indexOfLast {
                        val z = zoneOfEntry(it)
                        (if (z <= 1) 0 else z) == targetZoneGroup && it.key in newPinned
                    }
                    val insertAt = if (lastRemainingPinnedIdx >= 0) {
                        lastRemainingPinnedIdx + 1
                    } else {
                        val moduleFirstIdx = projected.indexOfFirst {
                            val z = zoneOfEntry(it)
                            (if (z <= 1) 0 else z) == targetZoneGroup
                        }
                        if (moduleFirstIdx >= 0) moduleFirstIdx else from.coerceIn(0, projected.size)
                    }
                    projected.add(insertAt, movedEntry)
                }
                shouldHighlightMove = projected.map { it.key } != current.map { it.key }
                if (shouldHighlightMove) {
                    myGen = ++pinActingGeneration
                    pinActingKey = key
                }
                val newOrder = projected.map { it.key } + savedOrder.filter { k -> projected.none { it.key == k } }
                pinnedKeys = newPinned
                savedOrder = newOrder
                orderPrefs.edit()
                    .putStringSet("pinned", newPinned)
                    .putString("keys", org.json.JSONArray(newOrder).toString())
                    .apply()
            } finally {
                playlistPinLock.unlock()
            }
            if (shouldHighlightMove) {
                delay(420L)
                if (pinActingGeneration == myGen) {
                    pinActingKey = null
                }
            }
        }
    }

    /** 用户 2026-11-06：歌曲置顶 = 淡出 → reorderPlaylist 把它挪到歌单第 0 位 → 淡入。
     *  用户 2026-11-07：重排基于乐观显示序（localSongOrderOverride，拖完立即置顶也
     *  不会跟滞后的数据库流竞态），置顶结果同步写回显示序，淡入时顺序已经是新的。 */
    fun pinSongToTop(song: Song) {
        val plId = latestOpenedPlaylistId ?: return
        val display = localSongOrderOverride ?: latestLocalSongs
        val from = display.indexOfFirst { it.id == song.id }
        if (from <= 0 && !isOpenedDefaultAllMusic) return
        playlistDetailScope.launch {
            // 任务4：当事人标记 —— 其余已置顶行在本次刷新中豁免淡出淡入。
            songPinActingKey = "local:${song.id}"
            try {
                pinRefreshAlpha.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                if (!isOpenedDefaultAllMusic) {
                    runCatching {
                        val current = display.toMutableList()
                        if (from > 0) {
                            current.removeAt(from)
                            current.add(0, song)
                            localSongOrderOverride = current
                            repo?.reorderPlaylist(plId, current.map { it.id })
                        }
                    }.onFailure {
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            context, it.message ?: context.getString(R.string.playlist_name_save_failed), 0
                        ).show()
                    }
                    // 等列表流把新顺序发回来、新首行已经组合，再淡入（避免淡入后顺序还是旧的）。
                    snapshotFlow { latestLocalSongs.firstOrNull()?.id }.first { it == song.id }
                }
                withFrameNanos { }
                withFrameNanos { }
                pinRefreshAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            } finally {
                songPinActingKey = null
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // 排序模式下，点歌单卡片以外的任何空白处退出（卡片自己消费点击，
                // 不会被这层拦走 —— 事件沿命中路径先到卡片，卡片不消费才轮到这里）。
                detectTapGestures {
                    when {
                        playlistReorderMode -> onReorderModeChanged(false)
                        songReorder -> onSongReorderModeChanged(false)
                    }
                }
            }
    ) {
    var sourceHeaderHeightPx by remember { mutableIntStateOf(with(density) { 30.dp.roundToPx() }) }
    val selectScrollStrength by remember(listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / with(density) { 10.dp.toPx() }).coerceIn(0f, 1f)
        }
    }
    val confirmedLocalSongIdsForIcons = remember(allPlaylistSongLinks, cloudImportedSongsByKey) {
        buildSet<Long> {
            allPlaylistSongLinks.forEach { add(it.songId) }
            cloudImportedSongsByKey.values.forEach { list -> list.forEach { add(it.id) } }
        }
    }
    val allLocalSourceTags = remember(songs, confirmedLocalSongIdsForIcons, allPlaylistSongLinks, playlists, repo) {
        val allowUnlinkedFallback = allPlaylistSongLinks.isEmpty() && playlists.isEmpty()
        val eligibleSongs = if (allowUnlinkedFallback) songs else songs.filter { it.id in confirmedLocalSongIdsForIcons }
        orderedLocalSourceTags(context, eligibleSongs, repo)
    }
    val renderSourceIcons: @Composable (Modifier) -> Unit = { extraMod ->
        val detailIsAllMusic = openedLocalPlaylist?.playlist?.name == "全部音乐"
        val accountIcons = remember(orderedCloudAccounts) {
            orderedCloudAccounts.mapNotNull(::accountSourceIcon).distinct()
        }
        val kugouFlavor = remember(openedCloudSource, orderedCloudAccounts, cloud) {
            (openedCloudSource?.let { cloud?.playlistAccount(it) }
                ?: orderedCloudAccounts.firstOrNull { it.platform == MusicPlatform.KUGOU }
                ?: cloud?.account)
                ?.extra?.get("kugou_app_flavor")
        }
        val detailCloudOwnerIcon = remember(
            cloud?.openedCollectionKind, cloud?.openedCollectionTitle, openedCloudSource, orderedCloudAccounts, kugouFlavor
        ) {
            if (cloud?.openedCollectionKind == "playlist" && cloud.openedCollectionTitle != null) {
                val ownerAcc = openedCloudSource?.let { cloud.playlistAccount(it) }
                ownerAcc?.let(::accountSourceIcon)
                    ?: openedCloudSource?.platform?.let { platformSourceIcon(it, kugouFlavor) }
                    ?: orderedCloudAccounts.firstOrNull()?.let(::accountSourceIcon)
            } else null
        }
        val detailLocalSourceTags = remember(localPlaylistSongs, repo) {
            orderedLocalSourceTags(context, localPlaylistSongs, repo)
        }
        val detailCloudImportedTags = remember(importedCloudSongs, repo) {
            orderedLocalSourceTags(context, importedCloudSongs, repo)
        }
        SourceIconSummary(
            accountIcons = accountIcons,
            kugouFlavor = kugouFlavor,
            appIconStyle = appIconStyle,
            allLocalTags = allLocalSourceTags,
            detailLocalTags = detailLocalSourceTags,
            detailIsLocal = openedLocalPlaylist != null,
            detailIsAllMusic = detailIsAllMusic,
            detailCloudOwnerIcon = if (detailIsAllMusic) null else detailCloudOwnerIcon,
            detailCloudImportedTags = if (detailIsAllMusic) emptyList() else detailCloudImportedTags,
            modifier = extraMod
                .fillMaxWidth()
                // Use the final header height from the first frame, even while
                // source tags are still loading, so the discovery card cannot jump.
                .then(if (cloud == null && openedLocalPlaylist == null && openedCloudSource == null)
                    Modifier.height(30.dp) else Modifier)
                .onSizeChanged { size ->
                    if (size.height > 0) sourceHeaderHeightPx = size.height
                    if (cloud == null && openedLocalPlaylist == null && openedCloudSource == null) {
                        onLoggedOutSourceHeaderHeight(with(density) { size.height.toDp() })
                    }
                }
                .padding(top = 2.dp, bottom = 10.dp)
                // Move only the icon, preserving the original row/card layout.
                .offset(y = if (cloud == null && openedLocalPlaylist == null && openedCloudSource == null) (-5).dp else 0.dp)
        )
    }
    Box(Modifier.fillMaxSize().overscroll(detailOverscroll)) {
    val compensatedBottomPadding = rememberCollapseCompensatedBottomPadding(
        listState = listState,
        baseBottom = bottomInset + 148.dp,
        collapseShift = collapseShift
    )
    // Dispose the previous screen's lazy item layers before showing the next one.
    // The outer state still owns the scroll position and the return anchor.
    androidx.compose.runtime.key(openedLocalPlaylist?.playlist?.id, cloud?.openedPlaylistKey) {
    LazyColumn(
        state = listState,
        overscrollEffect = detailOverscroll?.withoutVisualEffect(),
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                songDrag.viewport = it
                playlistDrag.viewport = it
            }
            .layerBackdrop(menuListBackdrop, captureEnabled = { menuOpen || songMenuOpen }),
        contentPadding = PaddingValues(
            start = contentStart,
            end = contentEnd,
            top = 0.dp,
            bottom = compensatedBottomPadding
        )
    ) {
        // 首项空位：正好容下「电台区 + 标题条」。滚动时它和上面的浮层同步上移，
        // 所以电台区看起来就是列表的头一项（而不是钉在原地的另一块）。
        item { Spacer(Modifier.height(topSpacer)) }

        item {
            renderSourceIcons(Modifier)
        }

        // 用户 2026-10-25 要求：歌单点进去全部统一样式 —— 无论是「我喜欢/默认收藏」还是「全部音乐/本地歌单」，
        // 全部采用统一的轻量级二级页版式（36dp 圆钮返回 + 歌单名/曲目数/来源 + 全部播放胶囊键 + 竖排歌曲整卡）。
        if (openedLocalPlaylist != null) {
            val localPl = openedLocalPlaylist!!
            val isDefaultAllMusic = localPl.playlist.name == "全部音乐"
            val effectiveLocalSongs = allDisplayItems.mapNotNull { (it as? MixedSongItem.Local)?.song }
            val displayCloudSongs = allDisplayItems.mapNotNull { (it as? MixedSongItem.Cloud)?.song }
            fun rememberSongLocation(songId: Long, itemKey: String, index: Int) {
                scrollNavigation.location = SongLocation(
                    songId = songId, page = 1, itemKey = itemKey,
                    itemIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }?.index ?: index,
                    scrollIndex = listState.firstVisibleItemIndex,
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                    // 详情退回列表后，歌的封面就在歌单卡右侧 —— 卡可见就不出回跳钮（用户 2026-11-05）。
                    closedAnchorKey = "local:${localPl.playlist.id}",
                    isSourceOpen = { openedLocalPlaylist?.playlist?.id == localPl.playlist.id },
                    restoreSource = {
                        if (openedLocalPlaylist?.playlist?.id != localPl.playlist.id) {
                            cloud?.closeCollection()
                            openedLocalPlaylist = localPl
                        }
                    }
                )
            }
            item(key = "playlist-detail-header") {
                Row(
                    Modifier
                        .zIndex(10f)
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp)
                        .graphicsLayer { alpha = playlistDetailAlpha.value },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = localPl.playlist.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        AnimatedContent(
                            targetState = "${allDisplayItems.size} 首歌曲",
                            transitionSpec = {
                                fadeIn(animationSpec = tween(260)) togetherWith fadeOut(animationSpec = tween(260))
                            },
                            label = "localSongCount"
                        ) { countText ->
                            Text(
                                text = countText,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (allMusicSourcesReady && allDisplayItems.isNotEmpty()) {
                        val interaction = rememberInteractiveHighlight()
                        Row(
                            Modifier.liquify(
                                shape = RoundedCornerShape(50),
                                material = LocalGlassMaterial.current,
                                backdrop = backdrop,
                                interaction = interaction,
                                dragging = true,
                                stretching = false,
                                scaleOnPress = true,
                                interactiveHighlight = false,
                                shadow = null
                            ).clickable(interactionSource = null, indication = null) {
                                val firstItem = allDisplayItems.first()
                                rememberSongLocation(firstItem.songId, firstItem.key, 3)
                                when (firstItem) {
                                    is MixedSongItem.Local -> {
                                        if (cloud != null && displayCloudSongs.isNotEmpty()) {
                                            val localIdx = effectiveLocalSongs.indexOfFirst { it.id == firstItem.song.id }.coerceAtLeast(0)
                                            cloud.playMixedLocal(effectiveLocalSongs, displayCloudSongs, localIdx, localPl.playlist.id)
                                        } else {
                                            app?.musicPlayer?.playQueue(effectiveLocalSongs, 0, localPl.playlist.id)
                                        }
                                    }
                                    is MixedSongItem.Cloud -> {
                                        val cloudIdx = displayCloudSongs.indexOfFirst { it.songId == firstItem.song.songId }.coerceAtLeast(0)
                                        cloud?.play(displayCloudSongs, cloudIdx, title = localPl.playlist.name, extraLocal = effectiveLocalSongs)
                                    }
                                }
                            }.padding(horizontal = 13.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("全部播放", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            if (allDisplayItems.isEmpty() || !allMusicSourcesReady) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        if (!allMusicSourcesReady || (isDefaultAllMusic && cloud?.mergedCloudLoading == true)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "正在同步云端歌曲...",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = "歌单内暂无本地歌曲",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val localItemPlatforms = allDisplayItems.map { item ->
                    when (item) {
                        is MixedSongItem.Local -> normalizePlatformTag(resolveSongSource(context, item.song))
                        is MixedSongItem.Cloud -> normalizePlatformTag(item.song.platform.name)
                    }
                }
                allDisplayItems.forEachIndexed { playIndex, rowItem ->
                    val rowIndex = playIndex
                    val itemKey = rowItem.key
                    val currPlatform = localItemPlatforms[rowIndex]
                    val prevPlatform = if (rowIndex > 0) localItemPlatforms[rowIndex - 1] else null
                    val nextPlatform = if (rowIndex < allDisplayItems.lastIndex) localItemPlatforms[rowIndex + 1] else null
                    val (computedShape, hasPlatformGap) = platformGroupShapeAndGap(
                        prevPlatform, currPlatform, nextPlatform, songReorderCornerProgress
                    )
                    item(key = itemKey) {
                        val dragging = songDrag.key == itemKey
                        val reorderEnabled = songReorder && allDisplayItems.size > 1
                        val rowOffset = songDrag.rowOffset(itemKey, playIndex)
                        val dragHandle = if (reorderEnabled) {
                            songDrag.handle(itemKey, playIndex, allDisplayItems.indices, ::applySongDrop)
                        } else Modifier
                        // 用户 2026-11-07（任务4）：本行的置顶键 —— 已置顶的其它行在
                        // 置顶刷新期间豁免淡出淡入。
                        val rowPinnedKey = when (rowItem) {
                            is MixedSongItem.Local -> "local:${rowItem.song.id}"
                            is MixedSongItem.Cloud -> "remote:${rowItem.song.songId}"
                        }
                        Column(
                            Modifier
                                .then(
                                    if (!songReorder && songDrag.key == null) Modifier.animateItem(
                                        fadeInSpec = tween(280, easing = FastOutSlowInEasing),
                                        fadeOutSpec = null,
                                        placementSpec = spring(dampingRatio = 0.754f, stiffness = 400f)
                                    ) else Modifier
                                )
                                .zIndex(if (dragging) 500f else 0f)
                        ) {
                        val rowSongId = when (rowItem) {
                            is MixedSongItem.Local -> rowItem.song.id
                            is MixedSongItem.Cloud -> rowItem.song.transientId()
                        }
                        Box(
                            Modifier
                                .songReturnHighlight(
                                    scrollNavigation = scrollNavigation,
                                    matches = !scrollNavigation.highlightIsHeader &&
                                        scrollNavigation.highlightSongId == rowSongId,
                                    peakScale = 1.055f
                                )
                                .graphicsLayer {
                                    alpha = playlistDetailAlpha.value * localSongListAlpha.value *
                                        songRowRefreshAlpha(rowPinnedKey) *
                                        (if (rowItem is MixedSongItem.Local && rowItem.song.id == deletingSongId) deletingSongAlpha.value else 1f)
                                }
                        ) {
                            when (rowItem) {
                                is MixedSongItem.Local -> {
                                    val rowSong = rowItem.song
                                    LocalSongRow(
                                        index = playIndex,
                                        song = rowSong,
                                        rowShape = computedShape,
                                        context = context,
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        onToggleCurrent = {
                                            rememberSongLocation(rowSong.id, itemKey, 3 + rowIndex)
                                            onToggleCurrentPlayback()
                                        },
                                        onPlay = {
                                            rememberSongLocation(rowSong.id, itemKey, 3 + rowIndex)
                                            val ui = app?.musicPlayer?.uiState?.value
                                            val localIdx = effectiveLocalSongs.indexOfFirst { it.id == rowSong.id }.coerceAtLeast(0)
                                            if (!isDefaultAllMusic && ui != null && ui.queuePlaylistId == localPl.playlist.id &&
                                                ui.queueCovers.any { it.songId == rowSong.id }
                                            ) {
                                                app.musicPlayer.playFromQueue(rowSong.id)
                                            } else if (cloud != null && displayCloudSongs.isNotEmpty()) {
                                                cloud.playMixedLocal(effectiveLocalSongs, displayCloudSongs, localIdx, localPl.playlist.id)
                                            } else {
                                                app?.musicPlayer?.playQueue(effectiveLocalSongs, localIdx, localPl.playlist.id)
                                            }
                                        },
                                        onMenu = if (songReorder || inImportSelectMode) null else ({ anchor ->
                                            songMenuRemoteTarget = null
                                            songMenuTarget = rowSong
                                            songMenuAnchorState.value = anchor
                                            songMenuItemKey = itemKey
                                            songMenuDismissPending = false
                                            songMenuAnchorReady = false
                                            songMenuDismissTick = 0
                                            songMenuOpen = true
                                            onMenuOpenChanged(true)
                                        }),
                                        menuShowing = songMenuOpen && songMenuAnchorReady && songMenuTarget?.id == rowSong.id,
                                        onMenuAnchorChanged = onSongMenuAnchorChanged,
                                        onMenuAnchorDisposed = {
                                            if (songMenuOpen && songMenuTarget?.id == rowSong.id) songMenuDismissTick++
                                        },
                                        kugouMusicIcon = cloud?.account?.extra?.get("kugou_app_flavor") == "music",
                                        appIconStyle = appIconStyle,
                                        isPinned = rowPinnedKey in pinnedSongKeys,
                                        dragEnabled = reorderEnabled,
                                        dragging = dragging,
                                        dragHandle = dragHandle,
                                        dragOffsetProvider = rowOffset,
                                        wobblePhase = wobblePhase,
                                        wobbleAmplitude = songWobbleAmplitude,
                                        onReorderCardGesture = onReorderCardGesture.takeIf { songReorder || playlistReorderMode },
                                        backdrop = backdrop
                                    )
                                }
                                is MixedSongItem.Cloud -> {
                                    val rowSong = rowItem.song
                                    RemoteSongRow(
                                        index = playIndex,
                                        song = rowSong,
                                        rowShape = computedShape,
                                        showSource = true,
                                        kugouMusicIcon = cloud?.account?.extra?.get("kugou_app_flavor") == "music",
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        onToggleCurrent = {
                                            rememberSongLocation(rowSong.transientId(), itemKey, 3 + rowIndex)
                                            onToggleCurrentPlayback()
                                        },
                                        onPlay = {
                                            rememberSongLocation(rowSong.transientId(), itemKey, 3 + rowIndex)
                                            val cloudIdx = displayCloudSongs.indexOfFirst { it.songId == rowSong.songId }.coerceAtLeast(0)
                                            cloud?.play(displayCloudSongs, cloudIdx, title = localPl.playlist.name, extraLocal = effectiveLocalSongs)
                                        },
                                        onMenu = if (songReorder || inImportSelectMode) null else ({ anchor ->
                                            songMenuTarget = null
                                            songMenuRemoteTarget = rowSong
                                            songMenuAnchorState.value = anchor
                                            songMenuItemKey = itemKey
                                            songMenuDismissPending = false
                                            songMenuAnchorReady = false
                                            songMenuDismissTick = 0
                                            songMenuOpen = true
                                            onMenuOpenChanged(true)
                                        }),
                                        menuShowing = songMenuOpen && songMenuAnchorReady && songMenuRemoteTarget?.songId == rowSong.songId,
                                        onMenuAnchorChanged = onSongMenuAnchorChanged,
                                        onMenuAnchorDisposed = {
                                            if (songMenuOpen && songMenuRemoteTarget?.songId == rowSong.songId) songMenuDismissTick++
                                        },
                                        isPinned = rowPinnedKey in pinnedSongKeys,
                                        dragEnabled = reorderEnabled,
                                        dragging = dragging,
                                        dragHandle = dragHandle,
                                        dragOffsetProvider = rowOffset,
                                        wobblePhase = wobblePhase,
                                        wobbleAmplitude = songWobbleAmplitude,
                                        onReorderCardGesture = onReorderCardGesture.takeIf { songReorder || playlistReorderMode },
                                        backdrop = backdrop
                                    )
                                }
                            }
                        }
                        if (hasPlatformGap) {
                            Spacer(Modifier.height(10.dp))
                        }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // 云端歌单二级页：返回 + 歌单名/数量 + 全部播放 + RemoteSongCard
        if (cloud != null && cloud.openedCollectionKind == "playlist" &&
            cloud.openedCollectionTitle != null
        ) {
            val sourcePlaylist = openedCloudSource
                ?: cloud.playlists.firstOrNull { it.homeKey == cloud.openedPlaylistKey }
            @Suppress("UNUSED_VARIABLE")
            val favSyncRevision = favoriteMembershipVersion
            val sourceSongs = if (sourcePlaylist?.isFavoriteList == true) {
                com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(context, cloud.openedCollectionSongs)
            } else {
                cloud.openedCollectionSongs
            }
            val visibleImportedSongs = run {
                val remoteKeys = sourceSongs.map {
                    com.pocket.tune.data.repo.CloudFavoriteStore.songKey(it.title, it.artist)
                }.toHashSet()
                importedCloudSongs.filterNot {
                    com.pocket.tune.data.repo.CloudFavoriteStore.songKey(it.title, it.artist) in remoteKeys
                }
            }
            // 用户 2026-11-07：稳定 item 键 —— 首次出现的 songId 用 "csong:{id}"
            // （拖拽换位时组合按 key 移动而不是销毁重建，杜绝被拖行消失一帧）；
            // 同一歌曲在歌单里重复出现时退回带序号键（极罕见，仅损失其复用）。
            // （LazyListScope 内不能挂 remember，这里直接随内容构建重算，O(n) 可忽略。）
            val cloudSongFirstIndex = run {
                val m = HashMap<String, Int>()
                sourceSongs.forEachIndexed { i, s -> m.putIfAbsent(s.songId, i) }
                m
            }
            fun cloudSongItemKey(songId: String, index: Int): String =
                if (cloudSongFirstIndex[songId] == index) "csong:$songId" else "csong:$songId:$index"
            fun rememberCloudLocation(song: RemoteSong, index: Int) {
                val playlist = sourcePlaylist ?: return
                val key = cloudSongItemKey(song.songId, index)
                scrollNavigation.location = SongLocation(
                    songId = song.transientId(), page = 1, itemKey = key,
                    itemIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
                        ?: (3 + index),
                    scrollIndex = listState.firstVisibleItemIndex,
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                    closedAnchorKey = playlist.homeKey,
                    isSourceOpen = { openedLocalPlaylist == null && cloud.openedCollectionTitle != null &&
                        cloud.openedCollectionKind == "playlist" && cloud.openedPlaylistKey == playlist.homeKey },
                    restoreSource = {
                        if (cloud.openedCollectionKind != "playlist" || cloud.openedPlaylistKey != playlist.homeKey ||
                            cloud.openedCollectionTitle == null || openedLocalPlaylist != null) {
                            openedLocalPlaylist = null
                            openedCloudSource = playlist
                            cloud.restoreCloudPlaylistDetail(playlist, sourceSongs)
                        }
                    }
                )
            }
            fun rememberImportedCloudLocation(song: Song, key: String, index: Int) {
                val playlist = sourcePlaylist ?: return
                scrollNavigation.location = SongLocation(
                    songId = song.id, page = 1, itemKey = key,
                    itemIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
                        ?: (3 + index),
                    scrollIndex = listState.firstVisibleItemIndex,
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                    closedAnchorKey = playlist.homeKey,
                    isSourceOpen = { openedLocalPlaylist == null && cloud.openedCollectionTitle != null &&
                        cloud.openedCollectionKind == "playlist" && cloud.openedPlaylistKey == playlist.homeKey },
                    restoreSource = {
                        if (cloud.openedCollectionKind != "playlist" || cloud.openedPlaylistKey != playlist.homeKey ||
                            cloud.openedCollectionTitle == null || openedLocalPlaylist != null) {
                            openedLocalPlaylist = null
                            openedCloudSource = playlist
                            cloud.restoreCloudPlaylistDetail(playlist, sourceSongs)
                        }
                    }
                )
            }
            val mainCloudPlatform = normalizePlatformTag((sourcePlaylist?.platform ?: cloud.account.platform).name)
            val (matchingImportedSongs, otherImportedSongs) = visibleImportedSongs.partition {
                normalizePlatformTag(resolveSongSource(context, it)) == mainCloudPlatform
            }
            val orderedImportedSongs = otherImportedSongs.sortedBy {
                normalizePlatformTag(resolveSongSource(context, it))
            } + matchingImportedSongs
            val cloudDetailItems: List<MixedSongItem> =
                orderedImportedSongs.map { MixedSongItem.Local(it) } +
                    sourceSongs.map { MixedSongItem.Cloud(it) }
            val cloudItemPlatforms = cloudDetailItems.map { item ->
                when (item) {
                    is MixedSongItem.Local -> normalizePlatformTag(resolveSongSource(context, item.song))
                    is MixedSongItem.Cloud -> normalizePlatformTag(item.song.platform.name)
                }
            }
            item(key = "playlist-detail-header") {
                Row(
                    Modifier
                        // 用户 2026-11-07（甲5·任务1 根因修复）：云端详情头部此前漏了
                        // zIndex —— 本地详情头部有 zIndex(10f) 而这里没有，同级 z=0 时
                        // LazyColumn 按声明顺序绘制，歌曲行在头部之后就把被拖动的
                        // 「全部播放」玻璃钮（含玻璃采样与文字）整个盖住。补齐 10f 与
                        // 本地详情同规格：玻璃钮拖到列表任何位置都在行底色与文字之上，
                        // 玻璃采样与拖拽手感不受该层级修饰符影响。
                        .zIndex(10f)
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp)
                        .graphicsLayer { alpha = playlistDetailAlpha.value },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = cloud.openedCollectionTitle.orEmpty(),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        AnimatedContent(
                            targetState = if (cloud.openedCollectionLoading && cloud.openedCollectionSongs.isEmpty()) "正在获取曲目..."
                                           else "${sourceSongs.size + visibleImportedSongs.size} 首歌曲",
                            transitionSpec = {
                                fadeIn(animationSpec = tween(260)) togetherWith fadeOut(animationSpec = tween(260))
                            },
                            label = "cloudSongCount"
                        ) { countText ->
                            Text(
                                text = countText,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (cloudDetailItems.isNotEmpty()) {
                        val interaction = rememberInteractiveHighlight()
                        Row(Modifier.liquify(shape = RoundedCornerShape(50), material = LocalGlassMaterial.current,
                            backdrop = backdrop, interaction = interaction, dragging = true, stretching = false,
                            scaleOnPress = true, interactiveHighlight = false, shadow = null)
                            .clickable(interactionSource = null, indication = null) {
                                if (orderedImportedSongs.isNotEmpty()) {
                                    rememberImportedCloudLocation(orderedImportedSongs.first(), "imported_lsong:${orderedImportedSongs.first().id}", 0)
                                    cloud.playMixedLocal(orderedImportedSongs, sourceSongs, 0)
                                } else if (sourceSongs.isNotEmpty()) {
                                    rememberCloudLocation(sourceSongs.first(), 0)
                                    cloud.play(sourceSongs, 0, extraLocal = orderedImportedSongs)
                                }
                            }
                            .padding(horizontal = 13.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("全部播放", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            if (orderedImportedSongs.isEmpty() && cloud.openedCollectionLoading && cloud.openedCollectionSongs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            } else if (cloudDetailItems.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "暂时没有拿到曲目",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                cloudDetailItems.forEachIndexed { mixedIndex, rowItem ->
                    val currPlatform = cloudItemPlatforms[mixedIndex]
                    val prevPlatform = if (mixedIndex > 0) cloudItemPlatforms[mixedIndex - 1] else null
                    val nextPlatform = if (mixedIndex < cloudDetailItems.lastIndex) cloudItemPlatforms[mixedIndex + 1] else null
                    val (computedShape, hasPlatformGap) = platformGroupShapeAndGap(
                        prevPlatform, currPlatform, nextPlatform, songReorderCornerProgress
                    )
                    when (rowItem) {
                        is MixedSongItem.Local -> {
                            val song = rowItem.song
                            val itemKey = "imported_lsong:${song.id}"
                            item(key = itemKey) {
                                Column(
                                    Modifier.then(
                                        if (!songReorder && songDrag.key == null) Modifier.animateItem(
                                            fadeInSpec = tween(280, easing = FastOutSlowInEasing),
                                            fadeOutSpec = null,
                                            placementSpec = spring(dampingRatio = 0.754f, stiffness = 400f)
                                        ) else Modifier
                                    )
                                ) {
                                    Box(
                                        Modifier
                                            .songReturnHighlight(
                                                scrollNavigation = scrollNavigation,
                                                matches = !scrollNavigation.highlightIsHeader &&
                                                    scrollNavigation.highlightSongId == song.id,
                                                peakScale = 1.055f
                                            )
                                            .graphicsLayer {
                                                alpha = playlistDetailAlpha.value * cloudSongListAlpha.value *
                                                    songRowRefreshAlpha("local:${song.id}")
                                            }
                                    ) {
                                        LocalSongRow(
                                            index = mixedIndex,
                                            song = song,
                                            rowShape = computedShape,
                                            context = context,
                                            currentSongId = currentSongId,
                                            isPlaying = isPlaying,
                                            onToggleCurrent = {
                                                rememberImportedCloudLocation(song, itemKey, mixedIndex)
                                                onToggleCurrentPlayback()
                                            },
                                            onPlay = {
                                                rememberImportedCloudLocation(song, itemKey, mixedIndex)
                                                cloud.playMixedLocal(orderedImportedSongs, sourceSongs, mixedIndex)
                                            },
                                            onMenu = if (songReorder || inImportSelectMode) null else ({ anchor ->
                                                songMenuTarget = song
                                                songMenuRemoteTarget = null
                                                songMenuAnchorState.value = anchor
                                                songMenuItemKey = itemKey
                                                songMenuDismissPending = false
                                                songMenuAnchorReady = false
                                                songMenuDismissTick = 0
                                                songMenuOpen = true
                                                onMenuOpenChanged(true)
                                            }),
                                            menuShowing = songMenuOpen && songMenuAnchorReady && songMenuTarget?.id == song.id,
                                            onMenuAnchorChanged = onSongMenuAnchorChanged,
                                            onMenuAnchorDisposed = {
                                                if (songMenuOpen && songMenuTarget?.id == song.id) songMenuDismissTick++
                                            },
                                            kugouMusicIcon = cloud.account.extra["kugou_app_flavor"] == "music",
                                            appIconStyle = appIconStyle,
                                            isPinned = "local:${song.id}" in pinnedSongKeys
                                        )
                                    }
                                    if (hasPlatformGap) {
                                        Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                        is MixedSongItem.Cloud -> {
                            val rowSong = rowItem.song
                            val playIndex = mixedIndex - orderedImportedSongs.size
                            val itemKey = cloudSongItemKey(rowSong.songId, playIndex)
                            item(key = itemKey) {
                                val dragging = songDrag.key == itemKey
                                val reorderEnabled = songReorder && sourceSongs.size > 1
                                Column(
                                    Modifier
                                        .then(
                                            if (!songReorder && songDrag.key == null) Modifier.animateItem(
                                                fadeInSpec = tween(280, easing = FastOutSlowInEasing),
                                                fadeOutSpec = null,
                                                placementSpec = spring(dampingRatio = 0.754f, stiffness = 400f)
                                            ) else Modifier
                                        )
                                        .zIndex(if (dragging) 500f else 0f)
                                ) {
                                    Box(
                                        Modifier
                                            .songReturnHighlight(
                                                scrollNavigation = scrollNavigation,
                                                matches = !scrollNavigation.highlightIsHeader &&
                                                    scrollNavigation.highlightSongId == rowSong.transientId(),
                                                peakScale = 1.055f
                                            )
                                            .graphicsLayer {
                                                alpha = playlistDetailAlpha.value * cloudSongListAlpha.value *
                                                    songRowRefreshAlpha("remote:${rowSong.songId}")
                                            }
                                    ) {
                                        RemoteSongRow(
                                            index = playIndex,
                                            song = rowSong,
                                            rowShape = computedShape,
                                            showSource = true,
                                            kugouMusicIcon = cloud.account.extra["kugou_app_flavor"] == "music",
                                            currentSongId = currentSongId,
                                            isPlaying = isPlaying,
                                            onToggleCurrent = { rememberCloudLocation(rowSong, playIndex); onToggleCurrentPlayback() },
                                            onPlay = {
                                                rememberCloudLocation(rowSong, playIndex)
                                                cloud.play(sourceSongs, playIndex, extraLocal = orderedImportedSongs)
                                            },
                                            onMenu = if (songReorder || inImportSelectMode) null else ({ anchor ->
                                                songMenuTarget = null
                                                songMenuRemoteTarget = rowSong
                                                songMenuAnchorState.value = anchor
                                                songMenuItemKey = itemKey
                                                songMenuDismissPending = false
                                                songMenuAnchorReady = false
                                                songMenuDismissTick = 0
                                                songMenuOpen = true
                                            }),
                                            menuShowing = songMenuOpen && songMenuAnchorReady && songMenuRemoteTarget?.songId == rowSong.songId,
                                            onMenuAnchorChanged = onSongMenuAnchorChanged,
                                            onMenuAnchorDisposed = {
                                                if (songMenuOpen && songMenuRemoteTarget?.songId == rowSong.songId) songMenuDismissTick++
                                            },
                                            isPinned = "remote:${rowSong.songId}" in pinnedSongKeys,
                                            dragEnabled = reorderEnabled,
                                            dragging = dragging,
                                            dragHandle = if (reorderEnabled) {
                                                songDrag.handle(itemKey, playIndex, sourceSongs.indices, ::applySongDrop)
                                            } else Modifier,
                                            dragOffsetProvider = songDrag.rowOffset(itemKey, playIndex),
                                            wobblePhase = wobblePhase,
                                            wobbleAmplitude = songWobbleAmplitude,
                                            onReorderCardGesture = onReorderCardGesture.takeIf { songReorder || playlistReorderMode },
                                            backdrop = backdrop
                                        )
                                    }
                                    if (hasPlatformGap) {
                                        Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // One stable-key list for cloud and local playlists, including All Music.
        // 用户 2026-10-31：卡片内容抽成可复用 lambda —— 分区渲染与排序扁平模式共用。
        // Zone visibility follows one reversible, staggered timeline.
        val playlistRow: @Composable (Int, HomePlaylistEntry, (() -> Float)?) -> Unit = { index, entry, zoneVisibility ->
            val dragging = playlistDrag.key == entry.key
            val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
            val menuTargetActive = menuOpen && menuTargetKey == entry.key
            androidx.compose.runtime.DisposableEffect(dragging, menuTargetActive, pinnable) {
                val pinned = if (dragging || menuTargetActive) pinnable?.pin() else null
                onDispose { pinned?.release() }
            }
            val reorderEnabled = playlistReorderMode && entries.size > 1 &&
                !createdZoneAnimating && !collectedZoneAnimating
            val ownerProfile = entry.remote?.let { cloud?.playlistAccount(it) }?.toAccountProfile()
            val rowKugouMusicIcon = (entry.remote?.let { cloud?.playlistAccount(it) } ?: cloud?.account)
                ?.extra?.get("kugou_app_flavor") == "music"
            val subtitleIcons: List<PlaylistSubtitleIcon> = when {
                entry.remote != null -> {
                    val importedInCloud = cloudImportedSongsByKey[entry.key].orEmpty()
                    buildList {
                        ownerProfile?.platform?.brandIconRes?.let { add(PlaylistSubtitleIcon.Res(it)) }
                        importedInCloud.forEach { impSong ->
                            add(subtitleIconForSourceTag(resolveSongSource(context, impSong), rowKugouMusicIcon))
                        }
                    }.distinct()
                }
                !isDefault(entry) && entry.local != null -> {
                    val plSongs = localPlaylistSongsById[entry.local.playlist.id].orEmpty()
                    if (plSongs.isEmpty()) {
                        listOf(PlaylistSubtitleIcon.CurrentApp)
                    } else {
                        val distinctIcons = plSongs
                            .map { s -> subtitleIconForSourceTag(resolveSongSource(context, s), rowKugouMusicIcon) }
                            .distinct()
                        val (appIcons, externalIcons) = distinctIcons.partition { it === PlaylistSubtitleIcon.CurrentApp }
                        appIcons + externalIcons
                    }
                }
                else -> emptyList()
            }
            Column(
                Modifier.zIndex(if (dragging) 100f else 0f)
            ) {
                CloudPlaylistGlassCard(
                    playlist = entry.remote?.let { remote ->
                        // 用户 2026-11-01（修）：云端歌单显示「实际拉到的歌曲数」——
                        // 平台声明的 songCount 经常虚高（2000+ 实际 285）；同时计入导入到该歌单的本地/外站歌曲数。
                        val baseCount = fetchedCloudCounts[remote.homeKey] ?: remote.songCount
                        val importedInCloud = cloudImportedSongsByKey[remote.homeKey].orEmpty()
                        val extraImportedCount = if (importedInCloud.isEmpty()) {
                            0
                        } else {
                            val remoteKeys = perCloudPlaylistSongs[remote.homeKey]?.mapTo(HashSet()) { rs ->
                                com.pocket.tune.data.repo.CloudFavoriteStore.songKey(rs.title, rs.artist)
                            }
                            if (remoteKeys != null) {
                                importedInCloud.count { imp ->
                                    com.pocket.tune.data.repo.CloudFavoriteStore.songKey(imp.title, imp.artist) !in remoteKeys
                                }
                            } else {
                                importedInCloud.size
                            }
                        }
                        remote.copy(songCount = baseCount + extraImportedCount)
                    } ?: entry.local!!.let {
                        val mergedCount = if (isDefault(entry)) {
                            allMusicDisplayItems.size
                        } else {
                            it.songCount
                        }
                        val localCover = it.displayCover ?: if (isDefault(entry)) {
                            allMusicDisplayItems.firstNotNullOfOrNull { item ->
                                when (item) {
                                    is MixedSongItem.Local -> item.song.artworkPath?.takeIf(String::isNotBlank)
                                    is MixedSongItem.Cloud -> item.song.coverUrl?.takeIf(String::isNotBlank)
                                }
                            }
                        } else null
                        RemotePlaylist(MusicPlatform.KUGOU, entry.key, name = it.playlist.name,
                            coverUrl = localCover, songCount = mergedCount)
                    },
                    owner = ownerProfile,
                    subtitleIcons = subtitleIcons,
                    appIconStyle = appIconStyle,
                    isPinned = entry.key in pinnedKeys,
                    backdrop = backdrop,
                    dragging = dragging,
                    // 用户 2026-11-07（任务2）：排序模式下所有歌单都可拖 —— 置顶歌单在
                    // 「已置顶子区」内互换、未置顶在「未置顶子区」内互换，顶部模块
                    // （全部音乐/我喜欢）保持整体自由互换；越界一律被 onDragBy 的
                    // dragIndexRange 钳制（橡皮筋回弹），拖不过子区/分区边界。
                    dragEnabled = reorderEnabled,
                    modifier = if (reorderEnabled) {
                        playlistDrag.handle(entry.key, index, dragIndexRange(entry.key), ::applyPlaylistDrop)
                    } else Modifier,
                    onReorderCardGesture = if (playlistReorderMode) onReorderCardGesture
                        else if (inImportSelectMode) onImportSelectCardGesture
                        else null,
                    selected = entry.local?.playlist?.id in selectedIds || entry.key in selectedCloudKeys,
                    selectMode = inImportSelectMode,
                    dragOffsetProvider = playlistDrag.rowOffset(entry.key, index),
                    wobblePhase = wobblePhase,
                    wobbleAmplitude = wobbleAmplitude,
                    menuShowing = menuTargetActive && menuAnchorReady,
                    onMenuAnchorChanged = { rect ->
                        // 用户 2026-11-07（任务6）：只回写锚点；「完整出屏才收」改由菜单
                        // 组件按自身画出的下边缘判定（旧版锚点出屏即收会提前收掉）。
                        if (listState.layoutInfo.visibleItemsInfo.any { it.key == entry.key }) {
                            menuAnchorState.value = rect
                            menuAnchorRevision[0]++
                        }
                    },
                    onMenuAnchorDisposed = {
                        if (menuOpen && menuTargetKey == entry.key) menuDismissTick++
                    },
                    onLongPressMenu = if (playlistReorderMode || inImportSelectMode || isRadioSwitchMode) null else ({ anchor ->
                        menuTargetKey = entry.key
                        menuLocalTarget = entry.local
                        menuCloudName = entry.remote?.name
                        menuAnchorState.value = anchor
                        menuDismissPending = false
                        menuAnchorReady = false
                        menuDismissTick = 0
                        menuOpen = true
                        onMenuOpenChanged(true)
                    }),
                    onClick = {
                        if (!playlistReorderMode) {
                            val local = entry.local
                            when {
                                entry.remote != null && inImportSelectMode -> onToggleCloudSelect(entry.key)
                                local != null && inImportSelectMode -> onToggleSelect(local.playlist.id)
                                isRadioSwitchMode -> Unit
                                local != null -> openLocalPlaylistDetail(local, entry.key)
                                entry.remote != null -> openCloudPlaylistDetail(entry.remote, entry.key)
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        // 分区渲染：全部音乐 → 我的收藏 → 我创建的歌单(可收缩) → 我收藏的歌单(可收缩)。
        // 歌单顺序（排序/晃动）模式下保持分区标题（我创建的/我收藏的歌单）常驻可见并允许展开收起。
        fun zoneOfEntry(entry: HomePlaylistEntry): Int = when {
                isDefault(entry) -> 0
                entry.remote?.isFavoriteList == true || entry.remote?.type == 3 ||
                    entry.local?.playlist?.name.let { it == "我喜欢" || it == "我喜欢的音乐" } -> 1
                entry.remote?.type == 1 || entry.remote?.type == 2 -> 3
                else -> 2
            }
            val entryIndexMap = entries.withIndex().associate { (i, e) -> e.key to i }
            val zoneTop = entries.filter { zoneOfEntry(it) <= 1 }
            val zone2 = entries.filter { zoneOfEntry(it) == 2 }
            val zone3 = entries.filter { zoneOfEntry(it) == 3 }
            // 用户 2026-11-07：顶部模块 = 「全部音乐 + 我喜欢」合并渲染（旧版强制
            // zone0 全部排前、zone1 排后，两者互换后视觉不变）。渲染顺序跟随合并
            // 排序（playlistEntryOrder），拖拽互换立即可见；仍不得越过下方
            // 「我创建的歌单」分区界限。拖拽中的卡片整层提到最高（z-index 500），
            // 不会被相邻歌单卡或分区标题盖住。
            val zoneHeaderGestureMark: ((Boolean) -> Unit)? = if (playlistReorderMode) onReorderCardGesture
                else if (inImportSelectMode) onImportSelectCardGesture
                else null
            zoneTop.forEach { entry ->
                item(key = entry.key, contentType = "playlist_card") {
                    val dragging = playlistDrag.key == entry.key
                    Box(Modifier
                        // 置顶/取消置顶引发的槽位变化直接平滑位移，不触发淡出淡入；
                        // 拖拽期间卸载，由拖拽管线直接管理位移与落位。
                        .then(if (!playlistReorderMode && playlistDrag.key == null) Modifier.animateItem(
                            fadeInSpec = null, fadeOutSpec = tween(190, easing = FastOutSlowInEasing),
                            placementSpec = spring(dampingRatio = 1f, stiffness = 360f)
                        ) else Modifier)
                        .zIndex(
                            if (dragging) 500f
                            else if (entry.key == returnPulseKey) 160f
                            else if (entry.key == pinActingKey) 150f
                            else 0f
                        )
                        .graphicsLayer {
                            val a = playlistDetailAlpha.value
                            compositingStrategy = if (a < 0.999f) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
                            alpha = a
                            if (entry.key == returnPulseKey) {
                                val s = returnPulseScale.value
                                scaleX = s
                                scaleY = s
                            }
                        }
                    ) {
                        playlistRow(entryIndexMap[entry.key] ?: 0, entry, null)
                    }
                }
            }
            if (zone2.isNotEmpty()) {
                item(key = "header_created") {
                    Box(Modifier
                        .zIndex(200f)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = playlistDetailAlpha.value
                        }
                    ) {
                        ZoneHeader("我创建的歌单", createdZoneExpanded, onGestureMark = zoneHeaderGestureMark) {
                            if (collectedZoneAnimating || playlistDrag.key != null) return@ZoneHeader
                            val opening = !createdZoneExpanded
                            createdZoneExpanded = opening
                            createdZoneAnimating = true
                            playlistDetailScope.launch {
                                createdZoneProgress.animateTo(
                                    targetValue = if (opening) 1f else 0f,
                                    animationSpec = tween(if (opening) (zoneAnimationDuration(zone2.size) * 1.45f).roundToInt() else zoneAnimationDuration(zone2.size), easing = ZoneAnimationEasing)
                                )
                                createdZoneAnimating = false
                            }
                        }
                    }
                }
                if (createdZoneExpanded || createdZoneAnimating) zone2.forEachIndexed { zi, entry ->
                    item(key = entry.key, contentType = "playlist_card") {
                        val dragging = playlistDrag.key == entry.key
                        val visibility = if (createdZoneAnimating) {
                            { zoneItemVisibility(createdZoneProgress.value, zi, zone2.size) }
                        } else null
                        // 分区内层级在 (10, 110] 递减，保证上层卡片压在下层卡片上方且恒低于分区标题（200f）；
                        // 正在置顶位移的卡片提到 150f（压过同模块兄弟卡片、仍低于分区标题），拖拽时提到 500f。
                        val itemZIndex = 10f + ((zone2.size - zi).toFloat() / zone2.size.coerceAtLeast(1)) * 100f
                        Box(Modifier
                            .then(if (!playlistReorderMode && playlistDrag.key == null) Modifier.animateItem(
                                fadeInSpec = null, fadeOutSpec = tween(190, easing = FastOutSlowInEasing),
                                placementSpec = spring(dampingRatio = 1f, stiffness = 360f)
                            ) else Modifier)
                            .zIndex(
                                if (dragging) 500f
                                else if (entry.key == returnPulseKey) 160f
                                else if (entry.key == pinActingKey) 150f
                                else itemZIndex
                            )
                            .then(
                                if (visibility != null) Modifier.layout { measurable, constraints ->
                                    val v = visibility()
                                    val placeable = measurable.measure(constraints)
                                    val height = (placeable.height * v).roundToInt()
                                    val offsetY = (-(1f - v) * 16.dp.toPx()).roundToInt()
                                    layout(placeable.width, height) {
                                        placeable.placeWithLayer(0, offsetY)
                                    }
                                } else Modifier
                            )
                            .graphicsLayer {
                                val v = visibility?.invoke() ?: 1f
                                // 淡淡出现、淡淡消失（淡化带效果）
                                val a = playlistDetailAlpha.value * (v * v * v).coerceIn(0f, 1f)
                                compositingStrategy = if (a < 0.999f) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
                                alpha = a
                                if (entry.key == returnPulseKey) {
                                    val s = returnPulseScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                        ) { playlistRow(entryIndexMap[entry.key] ?: 0, entry, visibility) }
                    }
                }
            }
            if (zone3.isNotEmpty()) {
                item(key = "header_collected") {
                    Box(Modifier
                        .zIndex(200f)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = playlistDetailAlpha.value
                        }
                    ) {
                        ZoneHeader("我收藏的歌单", collectedZoneExpanded, onGestureMark = zoneHeaderGestureMark) {
                            if (collectedZoneAnimating || createdZoneAnimating || playlistDrag.key != null) return@ZoneHeader
                            playlistDetailScope.launch {
                                collectedZoneAnimating = true
                                val opening = !collectedZoneExpanded
                                collectedZoneExpanded = opening
                                collectedZoneProgress.animateTo(
                                    targetValue = if (opening) 1f else 0f,
                                    animationSpec = tween((zoneAnimationDuration(zone3.size) * 0.85f).roundToInt(), easing = ZoneAnimationEasing)
                                )
                                collectedZoneAnimating = false
                            }
                        }
                    }
                }
                if (collectedZoneExpanded || collectedZoneAnimating) zone3.forEachIndexed { zi, entry ->
                    item(key = entry.key, contentType = "playlist_card") {
                        val dragging = playlistDrag.key == entry.key
                        val visibility = if (collectedZoneAnimating) {
                            { zoneItemVisibility(collectedZoneProgress.value, zi, zone3.size) }
                        } else null
                        val itemZIndex = 10f + ((zone3.size - zi).toFloat() / zone3.size.coerceAtLeast(1)) * 100f
                        Box(Modifier
                            .then(if (!playlistReorderMode && playlistDrag.key == null) Modifier.animateItem(
                                fadeInSpec = null, fadeOutSpec = tween(190, easing = FastOutSlowInEasing),
                                placementSpec = spring(dampingRatio = 1f, stiffness = 360f)
                            ) else Modifier)
                            .zIndex(
                                if (dragging) 500f
                                else if (entry.key == returnPulseKey) 160f
                                else if (entry.key == pinActingKey) 150f
                                else itemZIndex
                            )
                            .then(
                                if (visibility != null) Modifier.layout { measurable, constraints ->
                                    val v = visibility()
                                    val placeable = measurable.measure(constraints)
                                    val height = (placeable.height * v).roundToInt()
                                    val offsetY = (-(1f - v) * 16.dp.toPx()).roundToInt()
                                    layout(placeable.width, height) {
                                        placeable.placeWithLayer(0, offsetY)
                                    }
                                } else Modifier
                            )
                            .graphicsLayer {
                                val v = visibility?.invoke() ?: 1f
                                val a = playlistDetailAlpha.value * (v * v * v).coerceIn(0f, 1f)
                                compositingStrategy = if (a < 0.999f) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
                                alpha = a
                                if (entry.key == returnPulseKey) {
                                    val s = returnPulseScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                        ) { playlistRow(entryIndexMap[entry.key] ?: 0, entry, visibility) }
                    }
                }
            }
        if (openedLocalPlaylist == null && cloud?.openedCollectionKind != "playlist") {
            cloud?.failedPlaylistAccounts.orEmpty().forEach { owner ->
                item(key = "cloud-error:${owner.platform.id}:${owner.userId}") {
                    val profile = owner.toAccountProfile()
                    androidx.compose.material3.TextButton(
                        onClick = { cloud?.retryPlaylistAccount(owner) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                R.string.cloud_account_sync_retry, profile.nickname, stringResource(profile.platform.labelRes)
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (entries.isEmpty() && libraryLoaded && cloud?.playlistsLoading != true) {
            item { EmptyCard(backdrop, stringResource(R.string.home_empty_library_title),
                stringResource(R.string.home_empty_library_hint)) }
        }
    }

    } // playlist screen key

    // The glass must be outside the recorded list: it samples the live title and rows
    // without the recorded layer ever drawing the same glass back into itself.
    if (openedLocalPlaylist != null || cloud?.openedCollectionKind == "playlist") {
        PlaylistBackOverlay(listState, "playlist-detail-header", contentStart, playlistDetailAlpha,
            uiMaterialMode, menuBackdrop, closeAnyPlaylistDetail)
    }
    }

    // Apply each consumed list delta once, including during the native list fling.
    val scrollWithMenuFollow: (Float, (Float) -> Float) -> Float = remember(listState) {
        { delta, scroll ->
            val playlistBefore = menuAnchorState.value
            val playlistRevision = menuAnchorRevision[0]
            val songBefore = songMenuAnchorState.value
            val songRevision = songMenuAnchorRevision[0]
            val consumed = scroll(delta)
            if (consumed != 0f) {
                // 用户 2026-11-07（菜单任务·任务2）：滚动即收起 —— 垂直滚动一产生实际
                // 消费，展开中的菜单立即走自身既有收起动画（dismissTick → 菜单内部
                // dismiss → 动画播完后经 onDismiss 置 menuDismissPending，卸载等当前
                // 手势结束，动画绝不会被中途砍断）。列表滚动本身不中断。
                if (menuOpen) {
                    menuDismissTick++
                }
                if (songMenuOpen) {
                    songMenuDismissTick++
                }
                if (menuOpen && playlistBefore != Rect.Zero && playlistRevision == menuAnchorRevision[0]) {
                    menuAnchorState.value = playlistBefore.copy(
                        top = playlistBefore.top - consumed, bottom = playlistBefore.bottom - consumed)
                }
                if (songMenuOpen && songBefore != Rect.Zero && songRevision == songMenuAnchorRevision[0]) {
                    songMenuAnchorState.value = songBefore.copy(
                        top = songBefore.top - consumed, bottom = songBefore.bottom - consumed)
                }
            }
            consumed
        }
    }
    val forwardMenuScroll: (Float) -> Float = remember(listState) {
        { dy -> -scrollWithMenuFollow(-dy, listState::dispatchRawDelta) }
    }
    // Share LazyColumn's own scroll mutex and state so drags, flings and interruption match.
    val menuScrollState = remember(listState) {
        com.pocket.tune.ui.components.MenuTrackingScrollState(listState, scrollWithMenuFollow)
    }
    val onMenuGestureActive: (Boolean) -> Unit = remember { { active -> menuGestureActive = active } }
    LaunchedEffect(menuDismissPending, songMenuDismissPending, menuScrollState.isScrollInProgress, menuGestureActive) {
        if (!menuScrollState.isScrollInProgress && !menuGestureActive) {
            // Let the drag-to-fling handoff finish before removing the gesture owner.
            withFrameNanos { }
            if (menuScrollState.isScrollInProgress || menuGestureActive) return@LaunchedEffect
            if (menuDismissPending) {
                menuDismissPending = false
                menuOpen = false
                menuLocalTarget = null
                menuCloudName = null
            }
            if (songMenuDismissPending) {
                songMenuDismissPending = false
                songMenuOpen = false
                songMenuTarget = null
                songMenuRemoteTarget = null
                songMenuItemKey = null
            }
        }
    }
    // Keep callbacks stable so an unrelated recomposition cannot restart an active drag.
    val forwardMenuHorizontal: (Float) -> Unit = remember(pagerState) {
        { dx ->
            // 横滑已禁用翻页，仅收起当前展开的弹出菜单。
            //（dismissTick 走既有收起动画，卸载等手势结束）。
            if (dx != 0f) {
                if (menuOpen) {
                    menuDismissTick++
                }
                if (songMenuOpen) {
                    songMenuDismissTick++
                }
            }
            Unit
        }
    }
    val settlePagerAfterMenuDrag: () -> Unit = remember(pagerState, playlistDetailScope) {
        {
            playlistDetailScope.launch {
                runCatching { pagerState.animateScrollToPage(pagerState.currentPage) }
            }
            Unit
        }
    }
    val dockOccupiedHeightProvider = com.pocket.tune.ui.navigation.LocalDockOccupiedHeight.current
    // 用户 2026-10-25：长按歌单卡呼出的菜单（FlClash CommonPopupMenu 移植）。
    // 提升至 HomePagerSection 顶层 zIndex(25f) 渲染，确保「包含歌单」长子菜单严格位于顶部五张推荐大卡上方。
    val latestMenuOverlay = rememberUpdatedState<@Composable () -> Unit> {
    if (menuOpen) {
        val dynamicDockHeight = remember(menuOpen, dockOccupiedHeightProvider, bottomInset) {
            dockOccupiedHeightProvider().takeIf { it > 0.dp } ?: (bottomInset + 140.dp)
        }
        PlaylistFlClashMenu(
            uiMaterialMode = uiMaterialMode,
            bottomDockHeight = dynamicDockHeight,
            onScroll = forwardMenuScroll,
            scrollState = menuScrollState,
            overscrollEffect = menuOverscroll,
            onGestureActive = onMenuGestureActive,
            onHorizontalScroll = forwardMenuHorizontal,
            onDragEnded = settlePagerAfterMenuDrag,
            anchorState = menuAnchorState,
            playlistName = menuLocalTarget?.playlist?.name ?: menuCloudName.orEmpty(),
            showEdit = true,
            canInclude = run { val t = menuLocalTarget; t != null && t.playlist.name == "全部音乐" },
            includeOptions = entries
                .filter { it.key != menuTargetKey }
                .map { it.key to (it.remote?.name ?: it.local?.playlist?.name ?: "") },
            excludedKeys = excludedPlaylistKeys,
            onToggleInclude = { key ->
                excludedPlaylistKeys = if (key in excludedPlaylistKeys) {
                    excludedPlaylistKeys - key
                } else {
                    excludedPlaylistKeys + key
                }
                orderPrefs.edit().putStringSet("excluded_playlists", excludedPlaylistKeys).apply()
            },
            showDelete = !(menuLocalTarget?.playlist?.name == "全部音乐" || menuTargetKey == "all-music"),
            isCloud = menuLocalTarget == null && menuTargetKey?.startsWith("cloud:") == true,
            isPinned = menuTargetKey in pinnedKeys,
            // 用户 2026-10-31（修）：全部音乐也是可取消置顶的（默认自动置顶）。
            canPin = true,
            hasCustomCover = run {
                val cloudKey = menuTargetKey?.takeIf { it.startsWith("cloud:") }
                if (cloudKey != null) {
                    !cloudPlaylistPrefs.getString("cover:$cloudKey", null).isNullOrBlank()
                } else {
                    val liveLocal = menuLocalTarget?.let { t -> playlists.firstOrNull { it.playlist.id == t.playlist.id } ?: t }
                    !liveLocal?.playlist?.coverPath.isNullOrBlank()
                }
            },
            onClearCover = {
                val cloudKey = menuTargetKey?.takeIf { it.startsWith("cloud:") }
                if (cloudKey != null) {
                    val oldCover = cloudPlaylistPrefs.getString("cover:$cloudKey", null)
                    cloudPlaylistPrefs.edit().remove("cover:$cloudKey").apply()
                    repo?.fileStore?.deleteQuiet(oldCover)
                    cloudCustomizationVersion++
                } else {
                    val target = menuLocalTarget
                    if (target != null) playlistDetailScope.launch {
                        pendingPlaylistRename?.join()
                        runCatching { repo?.clearPlaylistCover(target.playlist) }
                    }
                }
            },
            onTogglePin = {
                // dismiss(onTogglePin) 走的是 after 回调（onDismiss 不会再被调），这里自行收尾。
                val key = menuTargetKey
                menuOpen = false
                menuLocalTarget = null
                menuCloudName = null
                if (key != null) pinPlaylistToTop(key)
            },
            backdrop = menuBackdrop,
            onAnchorReady = { menuAnchorReady = true },
            dismissTick = menuDismissTick,
            onDismiss = { menuDismissPending = true },
            onPickCover = {
                pendingCoverTarget = menuLocalTarget
                pendingCloudCoverKey = menuTargetKey?.takeIf { it.startsWith("cloud:") }
                menuOpen = false
                coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRename = { name ->
                val cloudKey = menuTargetKey?.takeIf { it.startsWith("cloud:") }
                if (cloudKey != null) {
                    cloudPlaylistPrefs.edit().putString("name:$cloudKey", name).apply()
                    menuCloudName = name
                    cloudCustomizationVersion++
                }
                menuLocalTarget?.let { target ->
                    val previousRename = pendingPlaylistRename
                    pendingPlaylistRename = playlistDetailScope.launch {
                        previousRename?.join()
                        runCatching { repo?.renamePlaylist(target.playlist, name) }
                            .onFailure { com.pocket.tune.ui.components.PocketToast.makeText(context, context.getString(R.string.playlist_name_save_failed), 0).show() }
                    }
                }
            },
            onEnterReorder = {
                menuOpen = false
                menuLocalTarget = null
                menuCloudName = null
                onReorderModeChanged(true)
            },
            onDelete = {
                val target = menuLocalTarget
                val cloudKey = menuTargetKey?.takeIf { it.startsWith("cloud:") }
                menuOpen = false
                menuLocalTarget = null
                if (cloudKey != null) {
                    val oldCover = cloudPlaylistPrefs.getString("cover:$cloudKey", null)
                    cloudPlaylistPrefs.edit().putBoolean("hidden:$cloudKey", true)
                        .remove("name:$cloudKey").remove("cover:$cloudKey").apply()
                    repo?.fileStore?.deleteQuiet(oldCover)
                    cloudCustomizationVersion++
                }
                if (target != null) playlistDetailScope.launch {
                    pendingPlaylistRename?.join()
                    runCatching { repo?.deletePlaylist(target.playlist) }
                        .onFailure { com.pocket.tune.ui.components.PocketToast.makeText(context, context.getString(R.string.playlist_delete_failed), 0).show() }
                }
            }
        )
    }

    // 用户 2026-11-06：歌曲行菜单（行尾小箭头弹出，FlClash 同款动效/材质/锚点跟随）。
    if (songMenuOpen) {
        val dynamicSongDockHeight = remember(songMenuOpen, dockOccupiedHeightProvider, bottomInset) {
            dockOccupiedHeightProvider().takeIf { it > 0.dp } ?: (bottomInset + 140.dp)
        }
        val isRemote = songMenuRemoteTarget != null
        val targetSong = songMenuTarget
        val remoteSong = songMenuRemoteTarget
        val isSongPinned = if (targetSong != null) ("local:${targetSong.id}" in pinnedSongKeys)
            else if (remoteSong != null) ("remote:${remoteSong.songId}" in pinnedSongKeys) else false
        SongFlClashMenu(
            uiMaterialMode = uiMaterialMode,
            anchorState = songMenuAnchorState,
            backdrop = menuBackdrop,
            showEdit = !isRemote,
            showPin = true,
            isPinned = isSongPinned,
            showReorder = true,
            showDelete = !isRemote,
            bottomDockHeight = dynamicSongDockHeight,
            onScroll = forwardMenuScroll,
            scrollState = menuScrollState,
            overscrollEffect = menuOverscroll,
            onGestureActive = onMenuGestureActive,
            onHorizontalScroll = forwardMenuHorizontal,
            onDragEnded = settlePagerAfterMenuDrag,
            onAnchorReady = { songMenuAnchorReady = true },
            dismissTick = songMenuDismissTick,
            onDismiss = { songMenuDismissPending = true },
            onEdit = {
                val id = songMenuTarget?.id
                songMenuOpen = false
                songMenuTarget = null
                songMenuRemoteTarget = null
                if (id != null) onOpenEditSong(id)
            },
            onTogglePin = {
                val target = songMenuTarget
                val remoteTarget = songMenuRemoteTarget
                songMenuOpen = false
                songMenuTarget = null
                songMenuRemoteTarget = null
                if (target != null) {
                    val key = "local:${target.id}"
                    if (key in pinnedSongKeys) {
                        pinnedSongKeys = pinnedSongKeys - key
                        orderPrefs.edit().putStringSet("pinned_songs", pinnedSongKeys).apply()
                    } else {
                        pinnedSongKeys = linkedSetOf(key) + pinnedSongKeys
                        orderPrefs.edit().putStringSet("pinned_songs", pinnedSongKeys).apply()
                        pinSongToTop(target)
                    }
                } else if (remoteTarget != null && cloud != null) {
                    val key = "remote:${remoteTarget.songId}"
                    if (key in pinnedSongKeys) {
                        pinnedSongKeys = pinnedSongKeys - key
                        orderPrefs.edit().putStringSet("pinned_songs", pinnedSongKeys).apply()
                    } else {
                        pinnedSongKeys = linkedSetOf(key) + pinnedSongKeys
                        orderPrefs.edit().putStringSet("pinned_songs", pinnedSongKeys).apply()
                        playlistDetailScope.launch {
                            // 任务4：当事人标记 —— 其余已置顶行在本次刷新中豁免淡出淡入。
                            songPinActingKey = "remote:${remoteTarget.songId}"
                            try {
                                pinRefreshAlpha.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                                if (!isOpenedDefaultAllMusic) {
                                    val currentSongs = cloud.openedCollectionSongs
                                    val idx = currentSongs.indexOfFirst { it.songId == remoteTarget.songId }
                                    if (idx > 0) {
                                        val updated = currentSongs.toMutableList()
                                        val item = updated.removeAt(idx)
                                        updated.add(0, item)
                                        cloud.openedCollectionSongs = updated
                                    }
                                }
                                withFrameNanos { }
                                pinRefreshAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                            } finally {
                                songPinActingKey = null
                            }
                        }
                    }
                }
            },
            onEnterReorder = {
                songMenuOpen = false
                songMenuTarget = null
                songMenuRemoteTarget = null
                onSongReorderModeChanged(true)
            },
            onDelete = {
                val target = songMenuTarget
                val remoteTarget = songMenuRemoteTarget
                songMenuOpen = false
                songMenuTarget = null
                songMenuRemoteTarget = null
                if (target != null) playlistDetailScope.launch {
                    // 淡出 → 彻底删除（数据库 + 音频/封面文件 + 实时队列剔除）→ 淡入。
                    deletingSongId = target.id
                    deletingSongAlpha.snapTo(1f)
                    deletingSongAlpha.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                    val deleted = runCatching { repo?.deleteSong(target) }
                        .onFailure {
                            com.pocket.tune.ui.components.PocketToast.makeText(
                                context, it.message ?: context.getString(R.string.song_menu_delete), 0
                            ).show()
                        }
                    // 等列表流确认这首歌已移除、行已经消失，再淡入。
                    if (deleted.isSuccess) {
                        snapshotFlow { latestLocalSongs.any { it.id == target.id } }.first { !it }
                        withFrameNanos { }
                        kotlinx.coroutines.delay(450)
                    } else deletingSongAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    deletingSongId = null
                    deletingSongAlpha.snapTo(1f)
                } else if (remoteTarget != null && cloud != null) {
                    playlistDetailScope.launch {
                        pinRefreshAlpha.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                        cloud.openedCollectionSongs = cloud.openedCollectionSongs.filter { it.songId != remoteTarget.songId }
                        cloud.mergedCloudSongs = cloud.mergedCloudSongs.filter { it.songId != remoteTarget.songId }
                        withFrameNanos { }
                        pinRefreshAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
            }
        )
    }
    }
    val anyMenuOpen = menuOpen || songMenuOpen
    androidx.compose.runtime.DisposableEffect(anyMenuOpen) {
        if (anyMenuOpen) {
            onMenuOverlayChanged { latestMenuOverlay.value() }
        } else {
            onMenuOverlayChanged(null)
        }
        onDispose { onMenuOverlayChanged(null) }
    }
    }
}

/**
 * 方块歌单卡：玻璃边框里嵌一张 1:1 封面，名字与曲目数在图片下方。
 * 这是第二种卡片样式（第一种是上面的通栏 hero）。
 */
@Composable
private fun PlaylistCoverTile(
    item: PlaylistWithCount,
    backdrop: Backdrop?,
    selected: Boolean,
    selectMode: Boolean,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: () -> Unit
) {
    GlassPanel(
        backdrop = backdrop,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
        interactionSource = interactionSource,
        onClick = onClick
    ) {
        Column(Modifier.padding(7.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                CoverImage(
                    item.displayCover,
                    Modifier.fillMaxSize(),
                    corner = 14.dp
                )
                if (selectMode) {
                    SelectionCheck(
                        visible = selected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.playlist.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = aospCjkFontFamily(),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.home_song_count, item.songCount),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.dp)
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 第 2 页：为你推荐（本地生成，接口接入后由平台数据替换）
// ─────────────────────────────────────────────────────────────────────────────

// 用户 2026-11-01：展开与收回收放对称镜像、丝滑无卡顿（统一 360ms FastOutSlowInEasing）。
// 消除生硬分割线与突兀感，第一个歌单淡化淡入大半时第二个歌单轻柔起步。
// 用户 2026-11-01：展开与收缩调优为舒适平滑的 520ms 缓动（CubicBezier 0.2, 0.0, 0.2, 1.0），
// 配合 0.40f 阶梯式延迟，像丝绸扇面一样缓缓舒展，极大提升展开手感与舒适度。
internal val ZoneAnimationEasing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.0f, 0.2f, 1.0f)
internal fun zoneAnimationDuration(count: Int): Int = 520

internal fun zoneItemVisibility(progress: Float, index: Int, count: Int): Float {
    if (count <= 1) return progress.coerceIn(0f, 1f)
    val maxDelay = 0.40f
    val delayPerItem = maxDelay / (count - 1)
    val start = delayPerItem * index
    val span = 1f - maxDelay
    return ((progress - start) / span).coerceIn(0f, 1f)
}

@Composable
private fun DiscoverPage(
    pagerState: androidx.compose.foundation.pager.PagerState? = null,
    uiMaterialMode: Int,
    scrollNavigation: HomeScrollNavigation,
    pageAlpha: Animatable<Float, AnimationVector1D>,
    listState: LazyListState,
    songs: List<Song>,
    backdrop: Backdrop?,
    contentStart: Dp,
    contentEnd: Dp,
    topInset: Dp = 0.dp,
    bottomInset: Dp,
    collapseShift: Dp = 58.dp,
    topSpacer: Dp,
    loggedOutSourceHeaderHeight: Dp,
    headerAnchorPx: Int,
    onDetailPlayTopChanged: (Float) -> Unit,
    cloud: CloudHomeState?,
    platformName: String,
    searchSource: HomeSearchSource?,
    searchResults: List<RemoteSong> = emptyList(),
    searchLoading: Boolean = false,
    searchIncomplete: Boolean = false,
    searchAccounts: List<MusicAccount>,
    onSearchPlatform: (MusicPlatform) -> Unit,
    onRestoreSearch: (HomeSearchSource, List<RemoteSong>) -> Unit,
    isSearchSourceOpen: (HomeSearchSource) -> Boolean,
    searchResultsAlpha: () -> Float,
    searchPlaylists: List<PlaylistWithCount>,
    appIconStyle: String,
    onSearchOverlayChanged: ((@Composable () -> Unit)?) -> Unit,
    onSearchDialogHostChanged: ((@Composable () -> Unit)?) -> Unit,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    onToggleCurrentPlayback: () -> Unit = {},
    onPlaySongs: (List<Song>, Int) -> Unit
) {
    val navigationDensity = LocalDensity.current
    fun rememberDiscoverLocation(song: RemoteSong, rowIndex: Int, key: String, threeRows: Boolean = true,
        horizontalIndex: Int? = null, horizontalOffset: Int = 0) {
        val source = cloud ?: return
        val title = source.openedCollectionTitle.takeIf { source.openedCollectionKind != "playlist" }
        val sourceSongs = if (title != null) source.openedCollectionSongs.toList() else emptyList()
        val sourcePlatform = source.discoveryAccount.platform
        val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
        val rowTop = if (threeRows) with(navigationDensity) { (64.dp * (rowIndex % 3)).roundToPx() } else 0
        scrollNavigation.location = SongLocation(
            songId = song.transientId(), page = 0, itemKey = key,
            discoveryAccount = source.account.key,
            tapTopPx = visible?.offset?.plus(rowTop),
            itemIndex = visible?.index ?: listState.firstVisibleItemIndex,
            scrollIndex = listState.firstVisibleItemIndex,
            scrollOffset = listState.firstVisibleItemScrollOffset,
            rowOffset = rowTop,
            rowHeight = if (threeRows) with(navigationDensity) { 64.dp.roundToPx() } else 0,
            horizontalIndex = horizontalIndex,
            horizontalOffset = horizontalOffset,
            horizontalItemIndex = if (horizontalIndex != null) (if (threeRows) rowIndex / 3 else rowIndex) else null,
            currentSourceIndex = if (title == null && discoveryRailSongs(source, key, song.accountKey) != null) {
                { discoveryRailSongs(source, key, song.accountKey)?.indexOfFirst { it.transientId() == song.transientId() } ?: -1 }
            } else null,
            fallbackWhenMissing = if (title == null && discoveryRailSongs(source, key, song.accountKey) != null) {
                {
                    SongLocation(
                        songId = song.transientId(), page = 0, itemKey = "radio:header",
                        itemIndex = 0, scrollIndex = 0, scrollOffset = 0,
                        headerAnchorPx = headerAnchorPx,
                        isSourceOpen = {
                            source.discoveryAccount.platform == sourcePlatform &&
                                source.openedCollectionTitle == null && !source.showChannelDirectory
                        },
                        restoreSource = {
                            source.selectDiscoveryPlatform(sourcePlatform)
                            if (source.showChannelDirectory) source.closeChannelDirectory()
                            if (source.openedCollectionTitle != null) source.closeCollection()
                        }
                    )
                }
            } else null,
            isSourceOpen = {
                source.discoveryAccount.platform == sourcePlatform && !source.showChannelDirectory &&
                    if (title == null) source.openedCollectionTitle == null || source.openedCollectionKind == "playlist"
                    else source.openedCollectionKind != "playlist" && source.openedCollectionTitle == title
            },
            restoreSource = {
                source.selectDiscoveryPlatform(sourcePlatform)
                if (source.showChannelDirectory) source.closeChannelDirectory()
                if (title == null) {
                    if (source.openedCollectionKind != "playlist" && source.openedCollectionTitle != null) source.closeCollection()
                } else if (source.openedCollectionKind == "playlist" || source.openedCollectionTitle != title) {
                    source.closeCollection()
                    source.openRemoteSongs(title, sourceSongs)
                }
            }
        )
    }
    // 2026-10-23 用户要求：曲风盲盒加刷新按钮（样式照搬主题设置的
    // FlClashResetButton），点击后 3 个封面 + 文字整体淡出、换新、淡入，
    // 不能直接硬切。tagFade 驱动 StyleTagRail 的透明度，tagScope 跑刷新协程。
    val tagFade = remember { Animatable(1f) }
    val tagScope = rememberCoroutineScope()
    // 云端场景/每日推荐点进去是一层二级页面：系统返回键必须退回上一级，
    // 而不是把整个 App 退到桌面（用户 2026-10-22 反馈）。实际处理放在 closeDetail 里。
    val renderedQuery = searchSource?.query.orEmpty()
    val searchPlatform = searchSource?.accountKey?.platform
    val listAlpha = remember { Animatable(1f) }
    val discoveryDetailBackdrop = com.hakim.liquify.backdrops.rememberLayerBackdrop()
    val discoveryBackBackdrop = if (backdrop != null)
        com.hakim.liquify.backdrops.rememberCombinedBackdrop(backdrop, discoveryDetailBackdrop)
    else discoveryDetailBackdrop
    val discoveryOverscroll = rememberOverscrollEffect()
    val discoveryDetailOpen = cloud?.openedCollectionTitle != null && cloud.openedCollectionKind != "playlist"
    // 用户 2026-11-04：频道广场（旧整屏白底浮层 → 并入本列表的二级页分支），
    // 与 discoveryDetail 互斥、共用同一份列表采样层。
    val channelDirectoryOpen = cloud?.showChannelDirectory == true
    var openedFromChannelDirectory by remember { mutableStateOf(false) }
    var channelDirectoryScrollIndex by remember { mutableIntStateOf(0) }
    var channelDirectoryScrollOffset by remember { mutableIntStateOf(0) }
    // 2026-11-07 用户（乙2 任务3）：从「频道推荐」箭头进频道广场那一刻的**首页发现流**
    // 滚动位置。进广场时 openDetail 会把列表滚到 0 渲染广场分支，退出时用它精确还原
    // ——「频道推荐」原来在屏幕哪里，退出后它还在哪里。
    var homeScrollBeforeDirectoryIndex by remember { mutableIntStateOf(0) }
    var homeScrollBeforeDirectoryOffset by remember { mutableIntStateOf(0) }
    // 进入歌单/专区二级页前记录发现流滚动位置，退出时精准恢复到原位（不再强制置顶）。
    var homeScrollBeforeDetailIndex by remember { mutableIntStateOf(0) }
    var homeScrollBeforeDetailOffset by remember { mutableIntStateOf(0) }
    // 广场的搜索词与过滤结果（旧版是浮层内部局部状态，这里随列表分支走）。
    var plazaQuery by remember { mutableStateOf("") }
    var renderedPlazaQuery by remember { mutableStateOf("") }
    val plazaResultAlpha = remember { Animatable(1f) }
    LaunchedEffect(plazaQuery) {
        if (plazaQuery == renderedPlazaQuery) return@LaunchedEffect
        val savedIdx = listState.firstVisibleItemIndex
        val savedOff = listState.firstVisibleItemScrollOffset
        plazaResultAlpha.animateTo(0f, tween(110, easing = FastOutLinearInEasing))
        renderedPlazaQuery = plazaQuery
        withFrameNanos { }
        if ((savedIdx > 0 || savedOff > 0) &&
            (listState.firstVisibleItemIndex != savedIdx || listState.firstVisibleItemScrollOffset != savedOff)
        ) {
            listState.scrollToItem(savedIdx, savedOff)
        }
        plazaResultAlpha.animateTo(1f, tween(180, easing = LinearOutSlowInEasing))
    }
    // 2026-11-07 用户（切 tab 绝不能改变阅读位置 + 内容要有淡出淡入）：切 tab 时
    // CloudHome 会先清空 channelDirectoryItems 再拉新数据 —— 旧写法渲染列表跟着清空，
    // 几十行网格瞬间塌缩，LazyColumn 的滚动位置被钳回列表头部，等新数据到了也停在
    // 顶部（翻得越深越明显，刚进来没滚动时看不出问题），而且换 tab 是硬切没有过渡。
    // 现在改为「旧内容原地保留 + 交叉淡化」：tab 切换后继续显示上一个 tab 的内容、
    // 滚动位置分毫不动；新 tab 数据装载完成后，旧内容 110ms 淡出 → 原地换内容 →
    // 180ms 淡入（曲线与搜索框同一套）。结果真的为空的 tab 也会经同一拍淡入成空。
    // mineTabSelected 跟 renderedDirectoryTabId 走，避免换 tab 瞬间旧频道被套进
    // 「我的」行样式闪一下。
    // remember 以「是否开着广场」为 key：乙3 任务1 重进广场时（CloudHome 已把 tab 重置
    // 回「推荐」、内容清空），渲染态跟着一起重置 —— 立即显示加载圈并淡入默认 tab 内容，
    // 不会先闪一下上次停留的「周榜」旧内容。开着期间 key 恒定，tab 间切换的旧内容保留
    // 逻辑不受影响。
    var renderedDirectoryTabId by remember(cloud?.showChannelDirectory) { mutableStateOf(cloud?.channelDirectoryTabId.orEmpty()) }
    var renderedDirectoryItems by remember(cloud?.showChannelDirectory) { mutableStateOf(cloud?.channelDirectoryItems.orEmpty()) }
    LaunchedEffect(
        cloud?.channelDirectoryTabId,
        cloud?.channelDirectoryItems,
        cloud?.channelDirectoryLoading
    ) {
        val live = cloud ?: return@LaunchedEffect
        if (live.channelDirectoryLoading) return@LaunchedEffect
        val sameTab = renderedDirectoryTabId == live.channelDirectoryTabId
        if (sameTab && live.channelDirectoryItems.isEmpty()) return@LaunchedEffect
        if (sameTab) {
            // 同一个 tab 的内容增长（loadMore 续页 / 首次装载）：直接采纳，不做淡化
            // —— 追加行时整段淡出淡入反而会闪。
            renderedDirectoryItems = live.channelDirectoryItems
            return@LaunchedEffect
        }
        val savedIdx = listState.firstVisibleItemIndex
        val savedOff = listState.firstVisibleItemScrollOffset
        plazaResultAlpha.animateTo(0f, tween(110, easing = FastOutLinearInEasing))
        renderedDirectoryItems = live.channelDirectoryItems
        renderedDirectoryTabId = live.channelDirectoryTabId
        withFrameNanos { }
        if ((savedIdx > 0 || savedOff > 0) &&
            (listState.firstVisibleItemIndex != savedIdx || listState.firstVisibleItemScrollOffset != savedOff)
        ) {
            listState.scrollToItem(savedIdx, savedOff)
        }
        plazaResultAlpha.animateTo(1f, tween(180, easing = LinearOutSlowInEasing))
    }
    val plazaChannels = remember(renderedDirectoryItems, renderedPlazaQuery) {
        if (renderedPlazaQuery.isBlank()) renderedDirectoryItems
        else renderedDirectoryItems.filter {
            it.name.contains(renderedPlazaQuery, true) || it.desc.contains(renderedPlazaQuery, true)
        }
    }
    val plazaRows = remember(plazaChannels) { plazaChannels.chunked(3) }
    // 2026-11-06 用户：「我的」tab 的 UI 样式跟别的 tab 完全不一样（原版截图：
    // 竖排频道行 —— 左封面、右标题/订阅·投稿/描述胶囊），单独渲染。
    val mineTabSelected = cloud?.channelTabs
        ?.firstOrNull { it.key == renderedDirectoryTabId }?.dataType == "mine"
    // 用户 2026-10-24 定稿（推倒前面几版重写）：
    // 进：pageAlpha 1→0（180ms，除底栏外整页淡出，含标题/玻璃卡/封面/右上按钮）→
    //     全黑那一下换内容并把列表瞬移回顶部 → pageAlpha 0→1（240ms），
    //     二级页和顶栏所有控件同一拍淡淡出现。回顶放在隐身期做，肉眼零跳动。
    // 退：pageAlpha 全程保持 1 —— 「随听」标题、三个标题、玻璃卡、封面、放大镜、
    //     下载钮一律不动；只让二级页自己（返回/全部播放/标题/三行歌曲）随 listAlpha
    //     淡出，隐身瞬间还原发现页并回顶，再随 listAlpha 淡入 —— 私人专属好歌、
    //     VIP 专属那些就是这时候一起淡回来的。
    val openScope = rememberCoroutineScope()
    val openDetail: (() -> Unit) -> Unit = { action ->
        openScope.launch {
            if (!discoveryDetailOpen && !channelDirectoryOpen) {
                homeScrollBeforeDetailIndex = listState.firstVisibleItemIndex
                homeScrollBeforeDetailOffset = listState.firstVisibleItemScrollOffset
            }
            pageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            action()
            listState.scrollToItem(0)
            // 用户 2026-10-24：回顶后 homeCollapse / homeHeaderExit 靠 snapshotFlow 异步上报，
            // 立刻开始淡入的话，标题层的收缩→展开变换会在淡入半途才落地 —— 三个标题
            // 「迟到蹦出」就是它。在全黑窗口里静置两帧，等滚动上报先落地，再整页淡入。
            withFrameNanos { }
            withFrameNanos { }
            pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
        }
    }
    val closeDetail: () -> Unit = {
        openScope.launch {
            val fromChannelDir = openedFromChannelDirectory
            val fromHero = cloud?.openedFromHeroCard == true
            val restoreIdx = when {
                fromChannelDir -> channelDirectoryScrollIndex
                fromHero -> 0
                else -> homeScrollBeforeDetailIndex
            }
            val restoreOff = when {
                fromChannelDir -> channelDirectoryScrollOffset
                fromHero -> 0
                else -> homeScrollBeforeDetailOffset
            }
            homeScrollBeforeDetailIndex = 0
            homeScrollBeforeDetailOffset = 0
            val needsPageFade = !fromChannelDir && !fromHero && (restoreIdx > 0 || restoreOff > 0)
            if (needsPageFade) {
                // 单层 pageAlpha 驱动（避免与 listAlpha 叠乘形成 alpha² 导致退场真空期变长）
                pageAlpha.animateTo(0f, tween(165, easing = FastOutSlowInEasing))
            } else {
                listAlpha.animateTo(0f, tween(165, easing = FastOutSlowInEasing))
            }
            openedFromChannelDirectory = false
            cloud?.closeCollection()
            if (fromChannelDir) {
                cloud?.openChannelDirectory()
            }
            listState.scrollToItem(restoreIdx, restoreOff)
            withFrameNanos { }
            if (needsPageFade) {
                pageAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            } else {
                listAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            }
        }
    }
    BackHandler(enabled = cloud?.openedCollectionTitle != null &&
        cloud?.openedCollectionKind != "playlist") {
        closeDetail()
    }
    // 用户 2026-11-04：频道广场退场与 closeDetail 完全同款 —— listAlpha 淡出 →
    // 关广场并回顶 → listAlpha 淡入；系统返回键与毛玻璃返回键同一行为。
    // 2026-11-07 用户（乙2 任务2 / 任务3）改两件事：
    //  ① pageAlpha（= homePageAlpha）与 listAlpha 同一节拍淡出淡入 —— 电台玻璃卡、
    //     它右侧两张封面、左上角三个标签、右上角下载按钮这些浮层都乘 pageAlpha，
    //     旧版退出只动 listAlpha，浮层全部「直接变」。未吸顶（浮层可见）时它们必须
    //     参与转场；吸顶时浮层早已被 collapse 淡到不可见，多乘一份 alpha 无感，
    //     「吸顶不参与」的现状规则天然保留。
    //  ② 退出不再写死回顶 —— 精确回到进广场前记录的首页位置（见
    //     homeScrollBeforeDirectory*，记录点在「频道推荐」右侧箭头的入口处）。
    val closePlaza: () -> Unit = {
        openScope.launch {
            openedFromChannelDirectory = false
            val fadeOutList = launch { listAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
            val fadeOutPage = launch { pageAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
            // 换内容必须等两路淡出都落底：列表还半透明时就换页会看见内容「直接变」。
            fadeOutList.join()
            fadeOutPage.join()
            cloud?.closeChannelDirectory()
            listState.scrollToItem(homeScrollBeforeDirectoryIndex, homeScrollBeforeDirectoryOffset)
            withFrameNanos { }
            launch { listAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
            launch { pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
        }
    }
    BackHandler(enabled = cloud?.showChannelDirectory == true) { closePlaza() }
    val cloudDaily = cloud?.daily.orEmpty()
    val matchedLocal = remember(songs, renderedQuery, searchPlatform) {
        if (renderedQuery.isEmpty() || searchPlatform != null) emptyList() else songs.filter {
            it.title.contains(renderedQuery, ignoreCase = true) ||
                it.artist.contains(renderedQuery, ignoreCase = true)
        }
    }

    val latestMatchedLocal by rememberUpdatedState(matchedLocal)
    val latestSearchResultCount by rememberUpdatedState(searchResults.size)

    // 注：以前这里有一个"整页从左上下往右下扫"的对角揭示。
    // 它挂在 LazyColumn 上、每次 initialLoading 变化都重放一遍，用户看到的是
    // "整个页面先整块消失、再扫出来"；列表本身还要多开一层离屏合成。
    // 2026-10-28 撤掉：换内容交给每张封面自己的对角揭示（CoverImage），页面本体不整体重绘。
    val pullRefreshState = rememberDiscoverPullRefreshState {
        cloud?.refreshRecommendations(manualRefresh = true)
    }
    val pullRefreshConnection = rememberDiscoverPullRefreshConnection(
        state = pullRefreshState,
    ) {
        cloud?.discoveryAccount?.platform?.hasHomeRecommendations == true && !listState.canScrollBackward &&
            !discoveryDetailOpen && !channelDirectoryOpen && renderedQuery.isEmpty()
    }
    val searchContext = LocalContext.current
    val searchMenu = remember { mutableStateOf<SearchSongTarget?>(null) }
    val searchMenuAnchor = remember { mutableStateOf(Rect.Zero) }
    var searchMenuArrowHidden by remember { mutableStateOf(false) }
    var searchMenuDismissTick by remember { mutableIntStateOf(0) }
    var searchDialog by remember { mutableStateOf<SearchSongDialogRequest?>(null) }
    val dockHeight = com.pocket.tune.ui.navigation.LocalDockOccupiedHeight.current
    val searchMenuOpen = searchMenu.value != null
    val searchHasOverlay = searchMenuOpen || searchDialog != null
    val searchOverlay = rememberUpdatedState<@Composable () -> Unit> {
        searchMenu.value?.let { target ->
            fun closeMenu() {
                searchMenu.value = null
                searchMenuArrowHidden = false
            }
            SongFlClashMenu(
                uiMaterialMode = uiMaterialMode,
                anchorState = searchMenuAnchor,
                backdrop = discoveryBackBackdrop,
                bottomDockHeight = dockHeight().takeIf { it > 0.dp } ?: (bottomInset + 100.dp),
                showEdit = false, showPin = false, showReorder = false, showDelete = false,
                scrollState = listState,
                overscrollEffect = discoveryOverscroll,
                onAnchorReady = { searchMenuArrowHidden = true },
                dismissTick = searchMenuDismissTick,
                onDismiss = ::closeMenu,
                onAddToPlaylist = {
                    closeMenu()
                    searchDialog = SearchSongDialogRequest(target, addToPlaylist = true)
                },
                onShowInfo = {
                    closeMenu()
                    searchDialog = SearchSongDialogRequest(target, addToPlaylist = false)
                }
            )
        }
    }
    androidx.compose.runtime.DisposableEffect(searchMenuOpen) {
        if (searchMenuOpen) onSearchOverlayChanged { searchOverlay.value() }
        onDispose { if (searchMenuOpen) onSearchOverlayChanged(null) }
    }
    val searchDialogContent = rememberUpdatedState<@Composable (SearchSongDialogRequest) -> Unit> { request ->
        SearchSongDialog(
            request, searchPlaylists, cloud?.playlists.orEmpty(), uiMaterialMode,
            discoveryBackBackdrop, onDismiss = { searchDialog = null }
        )
    }
    val dialogRequest = searchDialog
    androidx.compose.runtime.DisposableEffect(dialogRequest) {
        if (dialogRequest != null) onSearchDialogHostChanged { searchDialogContent.value(dialogRequest) }
        onDispose { if (dialogRequest != null) onSearchDialogHostChanged(null) }
    }
    LaunchedEffect(renderedQuery, searchPlatform, pagerState?.currentPage) {
        searchMenu.value = null
        searchDialog = null
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { moving ->
            if (moving && searchMenu.value != null) searchMenuDismissTick++
        }
    }
    // 2026-11-05 用户：刷新收尾的整页「淡化淡入」已移除 —— 数据在转圈阶段就换完了，
    // 收尾那一下把整页 alpha 压到 0.4 再淡回，肉眼看是内容突然消失又出现（闪烁 bug）。
    // 数据替换本身发生在指示器背后，肉眼不可见，无需任何补场动画。

    Box(
        Modifier
            .fillMaxSize()
            .overscroll(discoveryOverscroll)
            .nestedScroll(pullRefreshConnection)
    ) {
        // 用户 2026-11-05：刷新指示器改到**列表上层**（zIndex 2f），并且落在页标题那一行
        // 的空白里 —— 松手后列表弹回原位，动画继续在它上方运转，不会再被内容盖住。
        DiscoverPullRefreshHeader(
            state = pullRefreshState,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = (topSpacer - 56.dp).coerceAtLeast(0.dp))
                // 刷新期间用户继续滑页面时，指示器跟着内容一起走，
                // 不再「钉死在背景上」（用户 2026-11-05）。
                .offset { IntOffset(0, pullRefreshState.contentShift.roundToInt()) }
                .graphicsLayer {
                    if (pagerState != null) {
                        val pagerFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        translationX = pagerFraction * size.width
                    }
                }
                .zIndex(2f)
        )
    val compensatedBottomPadding = rememberCollapseCompensatedBottomPadding(
        listState = listState,
        baseBottom = bottomInset + 148.dp,
        collapseShift = collapseShift
    )
    LazyColumn(
        state = listState,
        overscrollEffect = discoveryOverscroll?.withoutVisualEffect(),
        // 用户 2026-10-24：二级页打开期间发现页列表必须完全隐身（只留背景），
        // 否则会从二级页的卡片缝里透出来，看着像两层叠在一起。
        modifier = Modifier
            .fillMaxSize()
            .then(if (discoveryDetailOpen || channelDirectoryOpen || searchHasOverlay)
                Modifier.layerBackdrop(discoveryDetailBackdrop) else Modifier)
            .graphicsLayer {
                alpha = listAlpha.value * searchResultsAlpha()
                translationY = pullRefreshState.pullDistance
            },
        contentPadding = PaddingValues(
            start = contentStart,
            end = contentEnd,
            top = 0.dp,
            // 用户 2026-10-23：二级页面（三行卡片墙）本来就正好一屏高，
            // 底部多留 96dp 会造成"还能往下滑一点点"、一滑就吸顶。
            // 进入详情时只留 12dp 收尾留白，滑不动也就不会触发吸顶。
            bottom = compensatedBottomPadding
        )
    ) {
        val searchVisible = searchSource != null
        item {
            val height = if (searchVisible) topSpacer - SearchResultsTopReduction else topSpacer
            Spacer(Modifier.height(height))
        }

        // 搜索态：整页只留匹配结果（云端 + 本地），不再渲染推荐的各个 rail。
        if (searchSource != null) {
            SearchResults(
                source = searchSource,
                cloudMatches = searchResults,
                localMatches = matchedLocal,
                loading = searchLoading,
                incomplete = searchIncomplete,
                accounts = searchAccounts,
                selectedPlatform = searchPlatform,
                onSelectPlatform = onSearchPlatform,
                scrollNavigation = scrollNavigation,
                appIconStyle = appIconStyle,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onToggleCurrent = onToggleCurrentPlayback,
                menuTarget = searchMenu.value.takeIf { searchMenuArrowHidden },
                onMenu = { target, anchor ->
                    if (anchor != Rect.Zero) {
                        searchMenuAnchor.value = anchor
                        searchMenuArrowHidden = false
                        searchMenuDismissTick = 0
                        searchMenu.value = target
                    }
                },
                onMenuAnchorChanged = { target, anchor ->
                    if (target == searchMenu.value) searchMenuAnchor.value = anchor
                },
                onMenuAnchorDisposed = { target ->
                    if (target == searchMenu.value) searchMenuDismissTick++
                },
                onPlayCloud = { list, index ->
                    if (cloud != null) cloud.play(
                        list, index,
                        title = searchContext.getString(R.string.search_results_title),
                        origin = SearchPlayingSource(
                            searchSource,
                            list.getOrNull(index)?.let { listState.captureSearchViewport(searchSource.remoteItemKey(it)) }
                        )
                    )
                    else com.pocket.tune.ui.components.PocketToast.makeText(
                        searchContext, searchContext.getString(R.string.search_play_sign_in), 0
                    ).show()
                },
                onPlayLocal = { list, index ->
                    list.getOrNull(index)?.let { song ->
                        val key = "search-local:" + song.id
                        val anchor = listState.captureSearchViewport(key)
                        if (anchor != null) {
                            scrollNavigation.location = SongLocation(
                                songId = song.id, page = 0, itemKey = key, itemIndex = anchor.itemIndex,
                                scrollIndex = anchor.firstVisibleIndex, scrollOffset = anchor.firstVisibleOffset,
                                isSearchResult = true, searchViewportAnchor = anchor,
                                searchResultIndex = {
                                    val i = latestMatchedLocal.indexOfFirst { it.id == song.id }
                                    if (i >= 0) SearchSongsFirstItemIndex + latestSearchResultCount + i else -1
                                },
                                isSourceOpen = { isSearchSourceOpen(searchSource) },
                                restoreSource = {
                                    if (cloud?.showChannelDirectory == true) cloud.closeChannelDirectory()
                                    if (cloud?.openedCollectionTitle != null) cloud.closeCollection()
                                    onRestoreSearch(searchSource, emptyList())
                                }
                            )
                        }
                    }
                    onPlaySongs(list, index)
                }
            )
            return@LazyColumn
        }

        // 首屏「还在装」：注意这里**不再**整页换成另一套骨架。
        // 用户 2026-10-28 的要求很明确 —— 骨架必须就是真 UI 的线框版，
        // 所以下面每个区块都常驻：标题是静态文案，第一帧就画出来；
        // 歌曲行/卡片先用同几何的灰块占位，数据到了在原位换内容。
        // 这样既没有"假 UI → 真 UI"的整页替换，也没有插入、位移和重排。
        // 只等「发现流」这一趟，不等歌单/每日推荐/榜单 —— 那几趟跟本页区块无关。
        val discoverPending = cloud != null &&
            cloud.discoveryAccount.platform == MusicPlatform.KUGOU &&
            !cloud.discoverSettled

        // 用户 2026-10-31：未登录（无云端）时，这一页**只画提示大卡** —— 顶边与「我的歌单」
        // 第一张卡对齐。连接头必须与歌单页未登录时的空连接头同高：那边是 2dp + 10dp 的
        // 12dp 空行（kugouFlavor 为 null 不画图标行），旧版 height(18) 让大卡顶边低了 6dp
        //（用户 2026-11-05 实测「为你推荐的大卡顶边比第一张歌单卡低」）。两页 topSpacer
        // 完全一致，连接头同高即顶边严格平行。
        if (cloud == null) {
            item { Spacer(Modifier.height(loggedOutSourceHeaderHeight)) }
            item {
                EmptyCard(
                    backdrop = backdrop,
                    title = stringResource(R.string.home_empty_discover_title),
                    subtitle = stringResource(R.string.home_empty_discover_hint)
                )
            }
            return@LazyColumn
        }
        if (cloud.discoveryAccount.platform == MusicPlatform.KUGOU &&
            !discoverPending && !cloud.dailyLoading && songs.isEmpty() && cloudDaily.isEmpty() &&
            !cloud.hasDiscoveryContent && !discoveryDetailOpen && !channelDirectoryOpen
        ) {
            item {
                EmptyCard(
                    backdrop = backdrop,
                    title = stringResource(R.string.home_empty_discover_title),
                    subtitle = stringResource(R.string.home_empty_discover_hint)
                )
            }
            return@LazyColumn
        }

        if (cloud != null && cloud.openedCollectionTitle != null &&
            cloud.openedCollectionKind != "playlist") {
            // 用户 2026-10-24：二级页改回三行式歌单横滑轨（和免费听/潮流尝鲜/私人专属好歌同款），
            // 顶部吸顶、三个标题、下载圆钮、搜索圆钮、为你推荐字、毛玻璃卡与音乐封面随 pageAlpha
            // 一起淡淡消失、一起淡淡出现，点返回箭头或系统返回退回发现页。
            item(key = "discovery-detail-header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        com.pocket.tune.RadioSongTitle(
                            text = cloud.openedCollectionTitle.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = aospCjkFontFamily()
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            holdMs = 2000L,
                            marqueeGutter = 8.dp,
                            softVerticalEdges = false,
                            alwaysActive = true
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (cloud.openedCollectionLoading) "正在获取曲目..."
                                   else if (cloud.failedDiscoveryPlaylist != null) stringResource(R.string.cloud_sync_failed)
                                   else "${cloud.openedCollectionSongs.size} 首歌曲",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    // Reserve and measure the play button even while songs are loading.
                    // This supplies the search button's final position before the page fades in.
                    val hasSongs = cloud.openedCollectionSongs.isNotEmpty()
                    val interaction = rememberInteractiveHighlight()
                    val playModifier = if (hasSongs) {
                        Modifier.liquify(
                                shape = RoundedCornerShape(50),
                                material = LocalGlassMaterial.current,
                                backdrop = backdrop,
                                interaction = interaction,
                                dragging = true,
                                stretching = false,
                                scaleOnPress = true,
                                interactiveHighlight = false,
                                shadow = null
                            ).clickable(interactionSource = null, indication = null) {
                                val detailTitle = cloud.openedCollectionTitle.orEmpty()
                                val detailSongs = cloud.openedCollectionSongs
                                detailSongs.firstOrNull()?.let { firstSong ->
                                    rememberDiscoverLocation(firstSong, 0, "discover:detail", horizontalIndex = 0, horizontalOffset = 0)
                                }
                                cloud.play(
                                    detailSongs,
                                    0,
                                    origin = PlayingSourceOrigin.DiscoveryDetail(detailTitle, detailSongs)
                                )
                            }
                    } else Modifier.clearAndSetSemantics { }
                    Row(
                        Modifier.onGloballyPositioned { onDetailPlayTopChanged(it.positionInRoot().y) }
                            .then(playModifier)
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("全部播放", fontSize = 12.sp,
                            color = if (hasSongs) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                    }
                }
            }
            if (cloud.openedCollectionLoading && cloud.openedCollectionSongs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            } else if (cloud.openedCollectionSongs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        val failed = cloud.failedDiscoveryPlaylist
                        Text(
                            text = if (failed != null) stringResource(R.string.cloud_retry) else "暂时没有拿到曲目",
                            modifier = if (failed == null) Modifier else Modifier
                                .clickable { cloud.openDiscoveryPlaylist(failed) }.padding(12.dp),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // 用户 2026-10-24 定稿：二级页从三列式歌曲墙改成「三行式歌单横滑轨」——
                // 直接复用私人专属好歌 / 概念er新推 / 免费听同款 RemoteSongRail：
                // 一列三首、横向 snap 滑动、两端淡化带贴屏幕左右边缘、点哪首播哪首。
                item(key = "discover:detail") {
                    RemoteSongRail(
                        songs = cloud.openedCollectionSongs,
                        backdrop = backdrop,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onToggleCurrent = onToggleCurrentPlayback,
                        startInset = contentStart,
                        endInset = contentEnd,
                        thumbnailCovers = true,
                        onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:detail", horizontalIndex = col, horizontalOffset = offset) },
                        scrollNavigation = scrollNavigation, navigationKey = "discover:detail",
                        onPlay = { list, index ->
                            cloud.play(
                                list,
                                index,
                                origin = PlayingSourceOrigin.DiscoveryDetail(cloud.openedCollectionTitle.orEmpty(), list)
                            )
                        }
                    )
                }
            }
            return@LazyColumn
        }

        // 频道广场（用户 2026-11-04 重做）：从「频道推荐」右侧箭头进来。旧版是盖在
        // 页面上的整屏浮层 + 不透明白底（colorScheme.background），流光壁纸被整个盖死，
        // 返回键也是普通圆钮。现在与云端每日推荐/纯音乐专区完全同一套二级页编排：
        // 壁纸直接透出、openDetail 的 pageAlpha 整页淡出淡入（含三个标题）、
        // listAlpha 淡出退场、毛玻璃返回键（见下方 PlaylistBackOverlay）。
        if (cloud != null && cloud.showChannelDirectory) {
            item(key = "channel-directory-header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 左侧 44dp 空位：浮在最上面的毛玻璃返回键画在这里。
                    Spacer(Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "频道",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = aospCjkFontFamily(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // 2026-11-06 用户：照原版频道页布局 —— tab 行在搜索框**上面**（原版截图：
            // 我的/推荐/周榜… 一排 → 搜索框 → 内容），老实现搜索框压在 tab 上面。
            if (cloud.channelTabs.isNotEmpty()) {
                item(key = "channel-directory-tabs") {
                    ChannelDirectoryTabsRow(
                        tabs = cloud.channelTabs,
                        selectedId = cloud.channelDirectoryTabId,
                        onSelect = { cloud.selectChannelTab(it) },
                        // 2026-11-07：淡化带贴紧屏幕物理边缘（超宽铺满，见函数内注释）。
                        startInset = contentStart,
                        endInset = contentEnd
                    )
                }
            }
            item(key = "channel-directory-search") {
                // 2026-11-07 用户（乙3 任务2）：键盘收起的那一刻必须释放搜索胶囊的焦点
                // —— 光标停止闪烁并消失，长按光标弹出的系统「粘贴/自动填充」悬浮条随之
                // 消失（旧版焦点不释放，光标和悬浮条一直赖着）。只在这里生效：
                // 键盘开着时输入不受任何影响，查询文本与过滤逻辑也不动。
                val plazaFocusManager = LocalFocusManager.current
                var plazaSearchFocused by remember { mutableStateOf(false) }
                val plazaImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                LaunchedEffect(plazaImeVisible) {
                    if (!plazaImeVisible && plazaSearchFocused) {
                        plazaFocusManager.clearFocus()
                    }
                }
                val searchGlassModifier = if (backdrop != null) {
                    // 2026-11-07 用户：搜索胶囊手势对齐右上角「粘贴链接下载」按钮 ——
                    // ① dragging = true：手指按住拖动时胶囊带阻尼跟手（Liquify 弹簧物理，
                    //    松手自动回弹，拖不远 = 不可无限拖拽）；列表滚动一消费手势它就让位；
                    // ② interaction.pressProgress：长按/按压期间整枚胶囊微放大（8%，比下载钮
                    //    的 20% 收敛 —— 胶囊是 44dp 高的宽条，放大太多会顶到上下内容）。
                    val searchInteraction = rememberInteractiveHighlight()
                    Modifier.liquify(
                        shape = RoundedCornerShape(50),
                        material = LocalGlassMaterial.current,
                        backdrop = backdrop,
                        shadow = null,
                        interaction = searchInteraction,
                        dragging = true,
                        stretching = false,
                        interactiveHighlight = false,
                        layerBlock = {
                            val pressScale = 1f + 0.08f * searchInteraction.pressProgress
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                    )
                } else {
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                }
                Row(
                    Modifier
                        // 2026-11-07 用户（胶囊垂直居中微调）：让胶囊中心线精准落在
                        // 「分类字底边 → 下方第一列封面顶边」这段垂直间距的正中间。
                        // tab 字底边到搜索项顶部 = 6.5(spacer) + 4(行内边距) + 12(行底距)
                        // = 22.5dp；网格首行封面顶边无额外顶距。胶囊高 44dp：
                        // 上 0 + 下 22.5 → 间距 89dp 的几何中心 44.5dp == 胶囊中心，
                        // 比旧版（上 4 / 下 12，中心在 48.5dp）整体上移 4dp。
                        .padding(top = 0.dp, bottom = 22.5.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .then(searchGlassModifier)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "搜索",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (plazaQuery.isEmpty()) {
                            Text(
                                text = "搜索你感兴趣的主题",
                                fontSize = 13.sp,
                                fontWeight = FontWeight(500),
                                fontFamily = aospCjkFontFamily(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        BasicTextField(
                            value = plazaQuery,
                            onValueChange = { plazaQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight(500),
                                fontFamily = aospCjkFontFamily(),
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            // 2026-11-07（乙3 任务2）：上报本胶囊的焦点态，供上方
                            // 「键盘收起 → clearFocus」监听判定，别把别的输入框误清。
                            modifier = Modifier
                                .onFocusChanged { plazaSearchFocused = it.isFocused }
                                .fillMaxWidth()
                        )
                    }
                    if (plazaQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { plazaQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "清除",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (cloud.channelDirectoryLoading && plazaChannels.isEmpty()) {
                item(key = "channel-directory-loading") {
                    Box(
                        Modifier
                            .graphicsLayer { alpha = plazaResultAlpha.value }
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
            } else if (mineTabSelected) {
                // 2026-11-06 用户：「我的」tab 单独样式（原版截图）：竖排频道行 ——
                // 左封面、右标题 / 订阅·投稿 / 描述胶囊。
                // 2026-11-07 用户：搜索胶囊与频道行之间那枚「全部」标题整个删掉，
                // 其余不动 —— 频道行自带 vertical 9dp 行距，删掉标题后上间距仍然自然。
                plazaChannels.forEachIndexed { index, channel ->
                    item(key = "channel-mine-row:$index:${channel.channelId.ifBlank { channel.name }}") {
                        // 2026-11-07：搜索词变化时的整段交叉淡化（淡出→换内容→淡入，
                        // 广场搜索专用的 plazaResultAlpha；tab 行/搜索胶囊本身不参与）。
                        MineChannelRow(
                            channel = channel,
                            onClick = {
                                openedFromChannelDirectory = true
                                channelDirectoryScrollIndex = listState.firstVisibleItemIndex
                                channelDirectoryScrollOffset = listState.firstVisibleItemScrollOffset
                                openDetail {
                                    cloud.closeChannelDirectory()
                                    cloud.openChannel(channel)
                                }
                            },
                            modifier = Modifier.graphicsLayer { alpha = plazaResultAlpha.value }
                        )
                        if (index == plazaChannels.lastIndex) {
                            // 竖排行到底续页（与网格分支同一套 loadMore 防抖）。
                            // LaunchedEffect 必须在 item 的 @Composable 内容里 —— LazyListScope
                            // 与 forEachIndexed 的 lambda 都不是 Composable 上下文。
                            LaunchedEffect(plazaChannels.size) { cloud.loadMoreChannelDirectory() }
                        }
                    }
                }
            } else {
                plazaRows.forEachIndexed { rowIndex, row ->
                    item(key = "channel-directory-row:$rowIndex:${row.first().channelId.ifBlank { row.first().name }}") {
                        // 2026-11-07：与「我的」tab 行同一拍 —— 搜索词变化时交叉淡化。
                        Row(
                            Modifier
                                .graphicsLayer { alpha = plazaResultAlpha.value }
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { channel ->
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clickable {
                                            openedFromChannelDirectory = true
                                            channelDirectoryScrollIndex = listState.firstVisibleItemIndex
                                            channelDirectoryScrollOffset = listState.firstVisibleItemScrollOffset
                                            // 进频道详情与每日推荐同一拍：整页淡出→换内容→淡入。
                                            openDetail {
                                                cloud.closeChannelDirectory()
                                                cloud.openChannel(channel)
                                            }
                                        }
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.78f)
                                            .clip(RoundedCornerShape(16.dp))
                                    ) {
                                        RemoteCover(
                                            path = channel.cover,
                                            fadeWhenReady = true,
                                            modifier = Modifier.fillMaxSize(),
                                            corner = 16.dp,
                                            contentDescription = channel.name
                                        )
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                                    )
                                                )
                                        )
                                        Text(
                                            text = channel.name,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(8.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = channel.name,
                                        modifier = Modifier.padding(top = 6.dp),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight(500),
                                        fontFamily = aospCjkFontFamily(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (channel.subscribers.isNotBlank()) {
                                        Text(
                                            text = channel.subscribers,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight(500),
                                            fontFamily = aospCjkFontFamily(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            // 不足 3 张的尾行补空位，卡片宽度始终一致。
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        // 滑到底行续页（loadMoreChannelDirectory 自带 loading 防抖）。
                        if (rowIndex == plazaRows.lastIndex) {
                            LaunchedEffect(rowIndex, plazaRows.size) { cloud.loadMoreChannelDirectory() }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        if (cloud.discoveryAccount.platform == MusicPlatform.QQ_MUSIC) {
            val qqFeed = cloud.qqRecommendFeed
            val qqLoading = cloud.qqRecommendLoading
            val userNickname = cloud.discoveryAccount.nickname.trim().ifBlank { "我" }
            val waterfallTitle = "「$userNickname」的专属乐流"

            if (qqFeed == null || (!qqFeed.hasContent && qqLoading)) {
                item(key = "qq:skeleton:square:title") {
                    QQSectionTitle(
                        prefix = "你的歌单宝藏库",
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                    )
                }
                item(key = "qq:skeleton:square:rail") {
                    QQSquarePlaylistRail(
                        cards = emptyList(),
                        startInset = contentStart,
                        endInset = contentEnd,
                        loading = true,
                        onOpenPlaylist = {}
                    )
                }
                item(key = "qq:skeleton:three:title") {
                    QQSectionTitle(
                        prefix = "大家都在听",
                        modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
                    )
                }
                item(key = "qq:skeleton:three:rail") {
                    RemoteSongRail(
                        songs = emptyList(),
                        backdrop = backdrop,
                        startInset = contentStart,
                        endInset = contentEnd,
                        loading = true,
                        onPlay = { _, _ -> }
                    )
                }
                item(key = "qq:skeleton:wf:title") {
                    QQSectionTitle(
                        prefix = "",
                        bracketed = userNickname,
                        suffix = "的专属乐流",
                        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp)
                    )
                }
                item(key = "qq:skeleton:wf:grid") {
                    QQStaggeredWaterfallSkeleton()
                }
                item { Spacer(Modifier.height(18.dp)) }
                return@LazyColumn
            }

            if (!qqFeed.hasContent) {
                item(key = "qq:discover:empty") {
                    EmptyCard(
                        backdrop = backdrop,
                        title = "暂无可显示的内容",
                        subtitle = "下拉刷新获取 QQ 音乐推荐"
                    )
                }
                item { Spacer(Modifier.height(18.dp)) }
                return@LazyColumn
            }

            qqFeed.modules.forEachIndexed { modIndex, module ->
                val topPad = if (modIndex == 0) 2.dp else 24.dp
                when (module) {
                    is QQRecommendModule.SquarePlaylists -> {
                        item(key = "${module.key}:title") {
                            QQSectionTitle(
                                prefix = module.title,
                                modifier = Modifier.padding(top = topPad, bottom = 10.dp)
                            )
                        }
                        item(key = module.key) {
                            QQSquarePlaylistRail(
                                cards = module.cards,
                                startInset = contentStart,
                                endInset = contentEnd,
                                loading = false,
                                onOpenPlaylist = { playlist ->
                                    openDetail { cloud.openDiscoveryPlaylist(playlist) }
                                }
                            )
                        }
                    }
                    is QQRecommendModule.ThreeRowSongs -> {
                        item(key = "${module.key}:title") {
                            QQSectionTitle(
                                prefix = module.prefix,
                                bracketed = module.bracketed,
                                suffix = module.suffix,
                                heartEmoji = module.heartEmoji,
                                modifier = Modifier.padding(top = topPad, bottom = 10.dp)
                            )
                        }
                        item(key = module.key) {
                            RemoteSongRail(
                                songs = module.songs,
                                backdrop = backdrop,
                                currentSongId = currentSongId,
                                isPlaying = isPlaying,
                                onToggleCurrent = onToggleCurrentPlayback,
                                startInset = contentStart,
                                endInset = contentEnd,
                                loading = false,
                                // QQ 三行小图与预加载共用 192px 缓存。
                                thumbnailCovers = true,
                                onSongSelected = { song, index, col, offset ->
                                    rememberDiscoverLocation(
                                        song,
                                        index,
                                        module.key,
                                        horizontalIndex = col,
                                        horizontalOffset = offset
                                    )
                                },
                                scrollNavigation = scrollNavigation,
                                navigationKey = module.key,
                                onPlay = { list, index ->
                                    cloud.play(
                                        list,
                                        index,
                                        title = module.fullTitle,
                                        origin = PlayingSourceOrigin.HomeRail(module.key, threeRows = true)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (qqFeed.waterfallItems.isNotEmpty()) {
                item(key = "qq:waterfall:title") {
                    QQSectionTitle(
                        prefix = "",
                        bracketed = userNickname,
                        suffix = "的专属乐流",
                        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp)
                    )
                }
                // 整组瀑布流置于单个双列错落布局中（恒定 key = qq:waterfall:grid 以便定位回跳精准匹配）
                item(key = "qq:waterfall:grid") {
                    LaunchedEffect(cloud, qqFeed.refreshRevision, qqFeed.waterfallItems.size) {
                        cloud.requestQQWaterfallQuotes(qqFeed.refreshRevision, qqFeed.waterfallItems.size)
                    }
                    val wfSongsMemo = remember(qqFeed.waterfallItems) {
                        qqFeed.waterfallItems.filterIsInstance<QQWaterfallCard.Song>().map { it.song }
                    }
                    val wfDetailPoolMemo = remember(qqFeed) {
                        (wfSongsMemo + qqFeed.modules
                            .filterIsInstance<QQRecommendModule.ThreeRowSongs>()
                            .flatMap { it.songs })
                            .distinctBy { it.songId }
                    }
                    fun waterfallTap(cardId: String): PlayingSourceOrigin.QQWaterfall {
                        val grid = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "qq:waterfall:grid" }
                        val cardTop = scrollNavigation.waterfallCardBounds[cardId]?.first
                        return PlayingSourceOrigin.QQWaterfall(
                            cardId = cardId,
                            scrollIndex = listState.firstVisibleItemIndex,
                            scrollOffset = listState.firstVisibleItemScrollOffset,
                            cardTopPx = if (grid != null && cardTop != null) grid.offset + cardTop else null
                        )
                    }
                    QQStaggeredWaterfallBlock(
                        items = qqFeed.waterfallItems,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        listState = listState,
                        gridItemKey = "qq:waterfall:grid",
                        scrollNavigation = scrollNavigation,
                        isPlaylistPlaying = { playlistId ->
                            isPlaying && cloud.isDiscoveryPlaylistActive(playlistId, currentSongId)
                        },
                        onOpenPlaylist = { playlist ->
                            openDetail { cloud.openDiscoveryPlaylist(playlist) }
                        },
                        onPlayPlaylist = { cardId, playlist ->
                            if (cloud.isDiscoveryPlaylistActive(playlist.playlistId, currentSongId)) {
                                onToggleCurrentPlayback()
                            } else {
                                cloud.playDiscoveryPlaylist(
                                    playlist,
                                    origin = waterfallTap(cardId)
                                )
                            }
                        },
                        onOpenSong = { song ->
                            val detailSongs = (listOf(song) + wfDetailPoolMemo.filter { it.songId != song.songId }).take(30)
                            openDetail { cloud.openRemoteSongs(song.title, detailSongs) }
                        },
                        onPlaySong = { cardId, song ->
                            if (song.transientId() == currentSongId) {
                                onToggleCurrentPlayback()
                            } else {
                                val idx = wfSongsMemo.indexOfFirst { it.songId == song.songId }.coerceAtLeast(0)
                                val playList = wfSongsMemo.ifEmpty { listOf(song) }
                                cloud.play(
                                    playList,
                                    idx,
                                    title = waterfallTitle,
                                    origin = waterfallTap(cardId)
                                )
                            }
                        },
                        onOpenSongGroup = { groupTitle, groupSongs ->
                            openDetail { cloud.openRemoteSongs(groupTitle, groupSongs) }
                        },
                        onPlaySongGroup = { cardId, groupTitle, groupSongs, idx ->
                            val picked = groupSongs.getOrNull(idx)
                            if (picked != null && picked.transientId() == currentSongId) {
                                onToggleCurrentPlayback()
                            } else if (picked != null) {
                                cloud.play(
                                    groupSongs,
                                    idx,
                                    title = groupTitle,
                                    origin = waterfallTap(cardId)
                                )
                            }
                        }
                    )
                }
                if (qqFeed.waterfallHasMore) {
                    item(key = "qq:waterfall:sentinel:${qqFeed.refreshRevision}:${qqFeed.waterfallItems.size}") {
                        Spacer(Modifier.height(1.dp))
                        LaunchedEffect(qqFeed.refreshRevision, qqFeed.waterfallItems.size) {
                            cloud.loadMoreQQWaterfall()
                            Unit
                        }
                    }
                }
                if (cloud.qqWaterfallLoadingMore) {
                    item(key = "qq:waterfall:loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(18.dp)) }
            return@LazyColumn
        }

        // The other account types use the common playlist page, never a substitute feed.
        if (cloud.discoveryAccount.platform != MusicPlatform.KUGOU) return@LazyColumn

        if (cloud != null) {
            // ── 云端发现（用户 2026-10-23 要求大整改）──
            // 原来这里只有 6 个一模一样的渐变方块，点进去都是列表，太丑。
            // 现在按酷狗「发现」页的信息层级重排：私人专属好歌（大卡）→ 频道推荐（带频道图）
            // → 曲风盲盒（标签封面）→ 概念er新推（三行歌单），最后才是云端电台入口。
            val kugouAccount = cloud.discoveryAccount.platform == MusicPlatform.KUGOU

            fun renderRail(key: String, empty: Boolean, content: @Composable () -> Unit) {
                item(key = key) {
                    if (empty && !discoverPending) {
                        Text(
                            text = "暂无推荐",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )
                    } else {
                        content()
                    }
                }
            }

            // 辅助函数：根据 DiscoverThreeRowKind 渲染三行歌曲流（支持私人专属好歌 / 潮流尝鲜 / 概念er新推）
            fun renderThreeRowModule(kind: DiscoverThreeRowKind, isTop: Boolean) {
                when (kind) {
                    DiscoverThreeRowKind.PERSONAL -> {
                        val personal = if (kugouAccount) cloud.discoverPersonal else emptyList()
                        if (discoverPending || personal.isNotEmpty() || (isTop && kugouAccount)) {
                            val title = "私人专属好歌"
                            val trailing = "专属雷达"
                            item {
                                MiniSectionTitle(
                                    text = title,
                                    trailing = trailing,
                                    modifier = Modifier.padding(top = if (isTop) 2.dp else 24.dp, bottom = 10.dp)
                                )
                            }
                            renderRail("discover:personal", personal.isEmpty()) {
                                RemoteSongRail(
                                    songs = personal,
                                    backdrop = backdrop,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    onToggleCurrent = onToggleCurrentPlayback,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:personal", horizontalIndex = col, horizontalOffset = offset) },
                                    scrollNavigation = scrollNavigation, navigationKey = "discover:personal",
                                    onPlay = { list, index -> cloud.play(list, index, title = title) }
                                )
                            }
                        }
                    }
                    DiscoverThreeRowKind.TREND -> {
                        val trendSongs = if (kugouAccount) cloud.discoverTrend else emptyList()
                        if (discoverPending || trendSongs.isNotEmpty() || (isTop && kugouAccount)) {
                            val title = "潮流尝鲜"
                            val trailing = "新歌首发"
                            item {
                                MiniSectionTitle(
                                    text = title,
                                    trailing = trailing,
                                    modifier = Modifier.padding(top = if (isTop) 2.dp else 24.dp, bottom = 10.dp)
                                )
                            }
                            renderRail("discover:trend", trendSongs.isEmpty()) {
                                RemoteSongRail(
                                    songs = trendSongs,
                                    backdrop = backdrop,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    onToggleCurrent = onToggleCurrentPlayback,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:trend", horizontalIndex = col, horizontalOffset = offset) },
                                    scrollNavigation = scrollNavigation, navigationKey = "discover:trend",
                                    onPlay = { list, index -> cloud.play(list, index, title = title) }
                                )
                            }
                        }
                    }
                    DiscoverThreeRowKind.CONCEPT_NEW -> {
                        val newSongs = if (kugouAccount) cloud.discoverNewSongs else emptyList()
                        if (discoverPending || newSongs.isNotEmpty() || (isTop && kugouAccount)) {
                            val title = cloud.discoverNewTitle.ifBlank { "概念er新推" }
                            val trailing = ""
                            item {
                                MiniSectionTitle(
                                    text = title,
                                    trailing = trailing.ifBlank { null },
                                    modifier = Modifier.padding(top = if (isTop) 2.dp else 24.dp, bottom = 8.dp)
                                )
                            }
                            renderRail("discover:new", newSongs.isEmpty()) {
                                RemoteSongRail(
                                    songs = newSongs,
                                    backdrop = backdrop,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    onToggleCurrent = onToggleCurrentPlayback,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:new", horizontalIndex = col, horizontalOffset = offset) },
                                    scrollNavigation = scrollNavigation, navigationKey = "discover:new",
                                    onPlay = { list, index -> cloud.play(list, index, title = title) }
                                )
                            }
                        }
                    }
                }
            }

            // 辅助函数：根据 DiscoverMiddleKind 渲染中间三个模块（VIP专属推荐 / 频道推荐 / 小众宝藏佳作）
            fun renderMiddleModule(kind: DiscoverMiddleKind, keepSlot: Boolean) {
                when (kind) {
                    DiscoverMiddleKind.VIP -> {
                        val vipSongs = if (kugouAccount) cloud.discoverVip else emptyList()
                        if (discoverPending || vipSongs.isNotEmpty() || keepSlot) {
                            item {
                                MiniSectionTitle(
                                    text = "VIP专属推荐",
                                    trailing = "会员专享",
                                    modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
                                )
                            }
                            renderRail("discover:vip", vipSongs.isEmpty()) {
                                VipRecommendRail(
                                    songs = vipSongs,
                                    backdrop = backdrop,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    onToggleCurrent = onToggleCurrentPlayback,
                                    onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:vip", false, col, offset) },
                                    scrollNavigation = scrollNavigation,
                                    onPlay = { list, index -> cloud.play(list, index, title = "VIP专属推荐") }
                                )
                            }
                        }
                    }
                    DiscoverMiddleKind.CHANNEL -> {
                        val channels = if (kugouAccount) cloud.discoverChannels else emptyList()
                        if (discoverPending || channels.isNotEmpty() || keepSlot) {
                            item {
                                MiniSectionTitle(
                                    text = "频道推荐",
                                    trailing = "订阅收听",
                                    modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
                                    onMore = {
                                        // 2026-11-07 用户（乙2 任务3）：进广场前先记下首页发现流的
                                        // 滚动位置 —— 退出广场时精确回到这里（见 closePlaza）。
                                        homeScrollBeforeDirectoryIndex = listState.firstVisibleItemIndex
                                        homeScrollBeforeDirectoryOffset = listState.firstVisibleItemScrollOffset
                                        openDetail { openedFromChannelDirectory = false; plazaQuery = ""; cloud.openChannelDirectory() }
                                    }
                                )
                            }
                            renderRail("discover:channels", channels.isEmpty()) {
                                ChannelRail(
                                    channels = channels,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    onOpen = { channel -> openDetail { openedFromChannelDirectory = false; cloud.openChannel(channel) } }
                                )
                            }
                        }
                    }
                    DiscoverMiddleKind.STORY -> {
                        val stories = if (kugouAccount) cloud.discoverStories else emptyList()
                        if (discoverPending || stories.isNotEmpty() || keepSlot) {
                            item {
                                Text(
                                    text = "小众宝藏佳作",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = aospCjkFontFamily(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 26.dp, bottom = 12.dp)
                                )
                            }
                            renderRail("discover:story", stories.isEmpty()) {
                                StoryRail(
                                    stories = stories,
                                    backdrop = backdrop,
                                    startInset = contentStart,
                                    endInset = contentEnd,
                                    loading = discoverPending,
                                    scrollNavigation = scrollNavigation,
                                    onPlay = { list, index, col, offset ->
                                        rememberDiscoverLocation(list[index].song, index, "discover:story", false, col, offset)
                                        cloud.play(list.map { it.song }, index, title = "小众宝藏佳作")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ─── 曲风盲盒 与 云端电台 之间的两格（用户 2026-11-05）───
            // 「免费听」和「喜欢这首歌的TA也喜欢」固定占这两格，但谁上谁下每次刷新随机
            // （顺序由 cloud.tailSlots 决定，见 DiscoverTailKind）。抽成独立渲染函数，
            // 由下面的 forEach 按槽位顺序调用，避免各自写死位置。
            fun renderTasteModule() {
                val tasteSongs = if (kugouAccount) cloud.discoverTaste else emptyList()
                if (tasteSongs.isEmpty()) return
                item {
                    MiniSectionTitle(
                        text = "喜欢这首歌的TA也喜欢",
                        trailing = "同好推荐",
                        modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
                    )
                }
                item(key = "discover:taste") {
                    RemoteSongRail(
                        songs = tasteSongs,
                        backdrop = backdrop,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onToggleCurrent = onToggleCurrentPlayback,
                        startInset = contentStart,
                        endInset = contentEnd,
                        onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:taste", horizontalIndex = col, horizontalOffset = offset) },
                        scrollNavigation = scrollNavigation, navigationKey = "discover:taste",
                        onPlay = { list, index -> cloud.play(list, index, title = "喜欢这首歌的TA也喜欢") }
                    )
                }
            }

            fun renderFreeModule() {
                val freeSongs = if (kugouAccount) cloud.discoverFree else emptyList()
                if (freeSongs.isEmpty()) return
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "免费听",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1
                        )
                        // 用户 2026-11-03：标题右边那个圆形白底播放钮已按要求删除。
                        // 用户 2026-11-04：右侧「>」小箭头也删掉，免费听区块只留标题一行。
                    }
                }
                item(key = "discover:free") {
                    RemoteSongRail(
                        songs = freeSongs,
                        backdrop = backdrop,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onToggleCurrent = onToggleCurrentPlayback,
                        startInset = contentStart,
                        endInset = contentEnd,
                        onSongSelected = { song, index, col, offset -> rememberDiscoverLocation(song, index, "discover:free", horizontalIndex = col, horizontalOffset = offset) },
                        scrollNavigation = scrollNavigation, navigationKey = "discover:free",
                        onPlay = { list, index -> cloud.play(list, index, title = "免费听") }
                    )
                }
            }

            // 用户 2026-11-05：两组独立随机洗牌插槽
            // 槽位 1（顶层三行歌曲流，在 为你推荐 下方）：
            val slot0 = cloud.threeRowSlots.getOrElse(0) { DiscoverThreeRowKind.PERSONAL }
            renderThreeRowModule(slot0, isTop = true)

            // 中间三个随机轮换模块（VIP专属推荐 / 频道推荐 / 小众宝藏佳作）：
            cloud.middleSlots.forEachIndexed { index, middleKind ->
                renderMiddleModule(middleKind, keepSlot = kugouAccount && index == 0)
            }

            // 「喜欢这首歌的TA也喜欢」已移到曲风盲盒下面（见 renderTasteModule）。

            // 槽位 2（中下三行歌曲流）：
            val slot1 = cloud.threeRowSlots.getOrElse(1) { DiscoverThreeRowKind.CONCEPT_NEW }
            renderThreeRowModule(slot1, isTop = false)

            // 槽位 3（底层三行歌曲流，在 曲风盲盒 上方）：
            val slot2 = cloud.threeRowSlots.getOrElse(2) { DiscoverThreeRowKind.TREND }
            renderThreeRowModule(slot2, isTop = false)

            val tags = if (kugouAccount) cloud.discoverTags else emptyList()
            if (tags.isNotEmpty()) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "曲风盲盒 · 随机心动",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = aospCjkFontFamily(),
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "按心情挑",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    // 用户 2026-11-03：刷新时两侧模糊淡化带消失、变成生硬分割线 —— 原因是
                    // tagFade 的 alpha 层包在整条轨外面，轨内的 edgeBlur 被一起关进 alpha
                    // 中间层，动画期间 RenderEffect 模糊失效。修法照抄 RadioCoverCarousel
                    // railAlpha 的成熟排布（见那边 2026-10-30 注释）：edgeBlur 在外侧、
                    // alpha 在内侧 —— alpha 改从 contentAlpha 参数传进轨内，套在
                    // railEdgeFade 之后的 LazyRow 上，模糊取样到的已是淡化后的内容。
                    StyleTagRail(
                        tags = tags,
                        startInset = contentStart,
                        endInset = contentEnd,
                        contentAlpha = { tagFade.value },
                        onOpen = { tag -> openDetail { cloud.openTag(tag) } }
                    )
                }
            }

            // 用户 2026-11-05：曲风盲盒 与 云端电台 之间固定这两格 —— 「免费听」和
            // 「喜欢这首歌的TA也喜欢」，谁上谁下每次刷新随机（cloud.tailSlots）。
            cloud.tailSlots.forEach { tailKind ->
                when (tailKind) {
                    DiscoverTailKind.TASTE -> renderTasteModule()
                    DiscoverTailKind.FREE -> renderFreeModule()
                }
            }

            item {
                MiniSectionTitle(
                    text = "云端电台",
                    trailing = platformName.ifBlank { "酷狗音乐" },
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)
                )
            }
            item {
                CloudStationRow(
                    // 用户 2026-10-23：这里必须同时排掉 niche 和 private_fm —— 前者已由上面的
                    // 「小众宝藏佳作」承担，后者就是最上面那条「私人专属好歌」，留着会出现两个
                    // 同名入口，点进去还是同一批歌。
                    // 用户 2026-10-25：去掉纯音乐专区右侧重复的「潮流尝鲜」与「免费畅听」方块，只保留云端每日推荐与纯音乐专区
                    items = DefaultRecommendCollections.filter {
                        it.id == "daily" || it.id == "pure"
                    },
                    startInset = contentStart,
                    endInset = contentEnd,
                    onClick = { item ->
                        // 用户 2026-10-24：先前的「原地转场面板」把三列式详情页改没了，
                        // 明确要求改回原来的三列式详情页，这里全部回到 openCollection。
                        openDetail { cloud.openCollection(item.id, item.title) }
                    }
                )
            }
            item { Spacer(Modifier.height(18.dp)) }
        }

        // 用户 2026-10-31：本地四件套（今日推荐大卡 / 最近常听 / 收藏精选 / 新歌速递）整块删除 ——
        // 未登录时这一页只保留「右上角支持快手、抖音链接下载」提示大卡（见上方 cloud == null 分支）。

    }

    if (discoveryDetailOpen) {
        PlaylistBackOverlay(listState, "discovery-detail-header", contentStart, listAlpha,
            uiMaterialMode, discoveryBackBackdrop, closeDetail)
    }
    // 用户 2026-11-04：频道广场的毛玻璃返回键 —— 与云端每日推荐完全同款
    // （同一个 PlaylistDetailGlassBackButton、同一份壁纸+列表合成采样、同一拍淡入淡出）。
    if (channelDirectoryOpen) {
        PlaylistBackOverlay(listState, "channel-directory-header", contentStart, listAlpha,
            uiMaterialMode, discoveryBackBackdrop, closePlaza)
    }

    // 二级页（三列式）：覆盖在发现页之上。进来时整层跟着 pageAlpha 一起淡入（同时出现），

    }

}

/** 私人专属好歌：左侧大封面 + 右侧三行歌名，点哪行播哪首（酷狗发现页同款结构）。 */
@Composable
private fun PersonalPickCard(
    songs: List<RemoteSong>,
    backdrop: Backdrop?,
    onPlay: (List<RemoteSong>, Int) -> Unit,
    onOpen: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.onSurface.copy(alpha = 0.05f))
            .border(1.dp, colors.onSurface.copy(alpha = 0.07f), RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteCover(
            path = songs.firstOrNull()?.coverUrl,
            compact = true,
            fadeWhenReady = true,
            modifier = Modifier.size(96.dp),
            corner = 16.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            songs.forEachIndexed { index, song ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPlay(songs, index) }
                        .padding(vertical = 5.dp)
                ) {
                    Text(
                        text = song.title,
                        fontFamily = FontFamily.Default,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (song.artist.isNotBlank()) {
                        Text(
                            text = song.artist,
                            fontFamily = FontFamily.Default,
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * 横滑轨道的左右「淡化带」。
 *
 * 用户 2026-10-23：概念er新推 / 曲风盲盒 / 频道推荐 左右滑动时两端是硬切的，
 * 要像「云端每日推荐」「私人专属好歌」那样有一截渐隐。做法与封面轨一致：
 * 整条轨道先离屏合成，再用 `DstIn` 的横向渐变把最外侧抹成透明。
 *
 * 注意别给它加 alpha —— `DstIn` 会拿蒙版的透明度去乘内容，加一层 alpha 会把
 * 中间的字一起压淡（这个坑在标题的淡化带上踩过，见 `PagerTitleStack`）。
 */

private fun Modifier.railEdgeFade(fadeWidth: Dp = 26.dp): Modifier = this
    .edgeBlur(horizontal = true, extent = fadeWidth + 12.dp)
    .then(
        if (android.os.Build.VERSION.SDK_INT < 33) {
            Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadePx = fadeWidth.toPx()
                    val w = size.width
                    if (w <= fadePx * 2f) return@drawWithContent
                    val fraction = fadePx / w
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            fraction to Color.Black,
                            (1f - fraction) to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        } else Modifier
    )

/**
 * 频道 tab 行专用的「视口固定淡化带」（用户 2026-11-05 三令五申的那条）。
 *
 * 老实现把 [railEdgeFade] 挂在 horizontalScroll **同一层**，带子跟着内容一起滚 ——
 * 左右滑动时淡化带贴着第一个字一起消失，用户点名的严重 bug。这里把淡化挂在
 * 滚动层**外面**：带子钉死在视口两端，字从带子底下滚过，带子纹丝不动。
 *
 * 同时左右强度按滚动距离连续渐变（0→1），杜绝用户反复踩过的两类历史 bug：
 * - 静止在起点时左带强度 = 0，第一个字一像素都不糊、绝不被盖住半边；
 * - 滚到尽头时右带强度 = 0，最后一个字同样完整；
 * - 强度无级变化，字旁边永远不会突然亮出一条生硬的分割线。
 *
 * Android 13+ 走 [edgeBlur] 高斯糊淡化（与其它横滑轨同一质感）；13 以下
 * edgeBlur 本身不生效，退回 DstIn 渐变蒙版（蒙版 alpha = 1 - 强度，强度 0
 * 时该侧完全不蒙，与 railEdgeFade 的写法不同 —— 那份没有强度概念）。
 */
private fun Modifier.scrollEdgeFade(
    scrollValue: () -> Int,
    scrollMax: () -> Int,
    fadeWidth: Dp = 28.dp
): Modifier = composed {
    // 带宽换算成 px 只在组合期做一次；滚动值/上限是快照状态，绘制期直读，
    // 滚动只触发重绘不触发重组。
    val fadePx = with(LocalDensity.current) { fadeWidth.toPx() }
    edgeBlur(
        horizontal = true,
        extent = fadeWidth + 12.dp,
        leftStrength = { (scrollValue() / fadePx).coerceIn(0f, 1f) },
        rightStrength = { ((scrollMax() - scrollValue()).coerceAtLeast(0) / fadePx).coerceIn(0f, 1f) }
    ).then(
        if (android.os.Build.VERSION.SDK_INT < 33) {
            Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = fadeWidth.toPx()
                    val w = size.width
                    if (w <= fade * 2f) return@drawWithContent
                    val fraction = fade / w
                    val left = (scrollValue() / fade).coerceIn(0f, 1f)
                    val right = ((scrollMax() - scrollValue()).coerceAtLeast(0) / fade).coerceIn(0f, 1f)
                    if (left <= 0f && right <= 0f) return@drawWithContent
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = 1f - left),
                            fraction to Color.Black,
                            (1f - fraction) to Color.Black,
                            1f to Color.Black.copy(alpha = 1f - right)
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        } else Modifier
    )
}

/**
 * 单行文字自己的边缘渐变蒙版（[scrollEdgeFade] 的行内精简版）。
 *
 * 用户 2026-10-23：「概念er新推」的长歌名/作者名、「曲风盲盒」的说明文字滚到边缘时
 * 是硬消失/硬出现的 —— 因为 [railEdgeFade] 只遮住了整条轨的外边缘，文字是在容器
 * **内部**滚动的，中间区域照样硬切。这里给单行文字自己套一层 12dp 渐变，方案和
 * railEdgeFade 一致（Offscreen + DstIn 渐变蒙版），只是宽度更窄、只作用于这一行字。
 */
private fun Modifier.marqueeEdgeFade(fadeWidth: Dp = 12.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fadePx = fadeWidth.toPx()
        val w = size.width
        if (w <= fadePx * 2f) return@drawWithContent
        val fraction = fadePx / w
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                fraction to Color.Black,
                (1f - fraction) to Color.Black,
                1f to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * 单行「真溢出才滚」的文字。
 *
 * 用户 2026-10-23：「概念er新推」的歌名/作者名、「曲风盲盒」的说明，短文字不该有
 * 左右淡化边 —— 只有真的装不下、必须跑马灯的时候，才加 12dp 渐变和滚动。
 * 这里先用 [rememberTextMeasurer] 量出文字的自然宽度，再和实际可用宽度比：
 * 溢出才套 [marqueeEdgeFade] + [basicMarquee]；不溢出就是一条干净的静态文字。
 */
@Composable
private fun MarqueeLine(
    text: String,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    initialDelayMillis: Int = 900,
    velocity: Dp = 26.dp,
    fontFamily: FontFamily = FontFamily.Default
) {
    val measurer = rememberTextMeasurer()
    var availableWidth by remember { mutableIntStateOf(0) }
    val overflowing = remember(text, availableWidth, fontSize, fontWeight, fontFamily) {
        availableWidth > 0 && measurer.measure(
            text = AnnotatedString(text),
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = fontFamily
            ),
            maxLines = 1,
            softWrap = false
        ).size.width > availableWidth
    }
    Text(
        text = text,
        modifier = modifier
            .onSizeChanged { availableWidth = it.width }
            .then(
                if (overflowing) {
                    Modifier
                        .marqueeEdgeFade()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = initialDelayMillis,
                            velocity = velocity
                        )
                } else {
                    Modifier
                }
            ),
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        fontFamily = fontFamily,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun ChannelDirectoryTabsRow(
    tabs: List<KugouDataService.ChannelTab>,
    selectedId: String,
    onSelect: (KugouDataService.ChannelTab) -> Unit,
    // 2026-11-07 用户：频道 tab 行的左右淡化带要「贴紧屏幕边缘」（与潮流尝鲜等三行
    // 歌曲轨同款）。LazyColumn 的 contentPadding 把本行整体内缩了 contentStart/End，
    // 淡化带原来只能钉在内容区两端 —— 这里照 RemoteSongRail 的做法超宽铺满全屏：
    // 视口 = maxWidth + 两侧 inset，向左平移 startInset，淡化带自然贴住屏幕物理边缘。
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp
) {
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    // key = tab 复合键（id|dataType|name）：服务器会把「私藏」「国风」都发成 tab_id=5，
    // 这里必须用 key 定位边界与选中态，否则下划线/高亮会撞车（用户实测 bug）。
    val tabBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() } // key -> (leftPx, widthPx)
    // 2026-11-07 用户（下划线偏左修复）：滚动视口 Box 的坐标快照 —— tab 位置改用
    // 「tab 根坐标 − Box 根坐标」计算，不再依赖 positionInParent。中间任何一层
    // （Row 的 padding、内边距修饰链）变化都不会让这套坐标失真，下划线永远
    // 居中悬在选中字的正下方。
    val tabRowBoxCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }

    val currentBounds = tabBounds[selectedId]
    val underlineWidthPx = with(density) { 20.dp.toPx() }
    val targetStart = currentBounds?.let { it.first + (it.second - underlineWidthPx) / 2f } ?: 0f
    val targetEnd = currentBounds?.let { targetStart + underlineWidthPx } ?: 0f

    var lastTargetStart by remember { mutableFloatStateOf(targetStart) }
    val isMovingRight = targetStart >= lastTargetStart
    SideEffect {
        lastTargetStart = targetStart
    }

    val indicatorStart by animateFloatAsState(
        targetValue = targetStart,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = if (isMovingRight) Spring.StiffnessLow else Spring.StiffnessMediumLow
        ),
        label = "caterpillarIndicatorStart"
    )
    val indicatorEnd by animateFloatAsState(
        targetValue = targetEnd,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = if (isMovingRight) Spring.StiffnessMediumLow else Spring.StiffnessLow
        ),
        label = "caterpillarIndicatorEnd"
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                // 超宽视口默认会被父容器居中（RemoteSongRail 同款三件套）：
                // Start 对齐 + requiredWidth 撑满全屏 + 左移 startInset；内容区首尾的
                // inset 由内层 Row 自己的 padding 承担，tab 与标题/搜索框左缘对齐。
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .padding(bottom = 12.dp)
                // 2026-11-05 用户：频道 tab 行的淡化带必须钉死在视口两端 —— 老写法把
                // railEdgeFade 挂在 horizontalScroll 同层，带子跟着字一起滚（严重 bug）。
                // scrollEdgeFade 挂在滚动层外面，且左带静止时强度为 0，绝不盖住第一个字。
                .scrollEdgeFade(scrollValue = { scrollState.value }, scrollMax = { scrollState.maxValue })
                .onGloballyPositioned { tabRowBoxCoords.value = it }
                .horizontalScroll(scrollState)
        ) {
            Row(
                // 2026-11-07 用户（tab 行整体偏右修复）：行首/行尾的两侧留白改用 Row 自己的
                // padding 承担。旧写法用 Spacer 占位，而 Spacer 会吃一份 18dp 的 spacedBy
                // 间隙 —— 行首 = startInset + 18dp，比「私人专属好歌」「VIP专属」等栏目的
                // 左缘基准（= contentStart）整整偏右 18dp，行尾同理。padding 不参与
                // spacedBy，行首回到基准；tab 之间的 18dp 间隙保持不变。
                // 下划线指示器的 tabBounds 用「tab 根坐标 − Box 根坐标」测量，
                // 与这里怎么加 padding 无关；淡化带仍钉在滚动层外的视口两端（屏幕物理边缘）。
                modifier = Modifier.padding(start = startInset, end = endInset),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.key == selectedId
                    val textColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        animationSpec = tween(200),
                        label = "tabTextColor"
                    )
                    Column(
                        Modifier
                            .onGloballyPositioned { coords ->
                                // 2026-11-07（乙2 任务1）：tab 位置必须是**内容坐标** ——
                                // 「tab 根坐标 − Box 根坐标 + scrollState.value」。根坐标差
                                // 含滚动位移（= 内容坐标 − scrollValue），不补回 scrollValue
                                // 的话，横滑浏览 tab 行时每个 tab 的 x 都在变，弹簧目标跟着
                                // 乱飞，没点 tab 小横条也会自己跑。补回后横滑时值恒定，
                                // 小横条钉死在选中 tab 下面；只有点选才触发移动动画。
                                // 值不变就不写 map（mutableStateMapOf 的 put 无条件触发重组），
                                // 横滑期间零重组。首帧 Box 坐标未就绪时先不上报，下一帧补齐。
                                val box = tabRowBoxCoords.value ?: return@onGloballyPositioned
                                val contentX = coords.positionInRoot().x - box.positionInRoot().x +
                                    scrollState.value
                                val prev = tabBounds[tab.key]
                                if (prev == null ||
                                    (prev.first - contentX).absoluteValue > 0.5f ||
                                    (prev.second - coords.size.width).absoluteValue > 0.5f
                                ) {
                                    tabBounds[tab.key] = Pair(contentX, coords.size.width.toFloat())
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(tab) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tab.name,
                            // 2026-11-07 用户：tab 字整体缩小一点（17.5 → 15.5sp）。
                            fontSize = 15.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight(500),
                            color = textColor,
                            fontFamily = aospCjkFontFamily()
                        )
                        Spacer(Modifier.height(6.5.dp))
                    }
                }
            }
            if (indicatorEnd > indicatorStart && currentBounds != null) {
                Box(
                    Modifier
                        // 字缩小到 15.5sp 后字底边抬高约 2dp，横条 y 跟着上移（29 → 27dp），
                        // 与选中字的间隙保持原样。
                        // 2026-11-07 用户（乙2 任务1 附加）：小横条离上方 tab 字太近
                        // —— 往下移一点（27 → 29dp），保持间隙但别太远。
                        .offset { IntOffset(indicatorStart.roundToInt(), with(density) { 29.dp.roundToPx() }) }
                        .width(with(density) { (indicatorEnd - indicatorStart).coerceAtLeast(16f).toDp() })
                        .height(2.8.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                )
            }
        }
    }
}

/**
 * 「我的」tab 的竖排频道行（2026-11-06 用户原版截图样式，与网格 tab 完全不同）：
 * 左侧竖长方封面（原版截图量得宽高比 ≈ 0.75）；右侧三行 —— 频道名（粗体）、
 * 订阅/投稿统计行、描述胶囊（浅底圆角）。
 *
 * 2026-11-07 用户：封面不再是正方形 —— 高度严格等于右侧文字块的高度（第一行字的
 * 顶边 → 第三行字的底边），宽度按 0.75 比例推出。用 [Layout] 两段式测量：先松约束
 * 量出文字块自然高度，再按固定宽高约束量封面（CoverImage 内部 ContentScale.Crop
 * 裁切填充）。没有描述/没有统计的行文字块更矮，封面同样跟着变矮，规则恒成立。
 */
private const val MineCoverAspect = 0.75f
private val MineCoverTextGap = 14.dp

@Composable
private fun MineChannelRow(
    channel: KugouDataService.KugouChannel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            // 2026-11-07 用户：整行上下太高 —— 行距收一点（vertical 9 → 6dp）。
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Layout(
            content = {
                RemoteCover(
                    path = channel.cover,
                    thumbnail = true,
                    fadeWhenReady = true,
                    corner = 10.dp,
                    contentDescription = channel.name
                )
                // 文字块：这里量出的自然高度 = 封面高度（用户给定的对齐规则）。
                Column {
                    Text(
                        text = channel.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = aospCjkFontFamily(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (channel.subscribers.isNotBlank()) {
                            Text(
                                text = channel.subscribers,
                                // 2026-11-07 用户：订阅/投稿字太大 —— 12.5 → 11.5sp。
                                fontSize = 11.5.sp,
                                fontFamily = aospCjkFontFamily(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (channel.subscribers.isNotBlank() && channel.submissions.isNotBlank()) {
                            Spacer(Modifier.width(12.dp))
                        }
                        if (channel.submissions.isNotBlank()) {
                            Text(
                                text = channel.submissions,
                                fontSize = 11.5.sp,
                                fontFamily = aospCjkFontFamily(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (channel.desc.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = channel.desc,
                            fontSize = 12.sp,
                            fontFamily = aospCjkFontFamily(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            measurePolicy = { measurables, constraints ->
                val cover = measurables[0]
                val text = measurables[1]
                val gapPx = MineCoverTextGap.roundToPx()
                val textWidth = (constraints.maxWidth - gapPx).coerceAtLeast(0)
                // 1) 文字块松约束量自然高度（宽度钉死为剩余宽，长名照旧省略号）。
                val textPlaceable = text.measure(Constraints(minWidth = textWidth, maxWidth = textWidth))
                // 2) 封面高度 = 文字块高度，宽度按 0.75 比例推出，固定约束裁切填充。
                val coverHeight = textPlaceable.height
                val coverWidth = (coverHeight * MineCoverAspect).roundToInt().coerceAtLeast(1)
                val coverPlaceable = cover.measure(Constraints.fixed(coverWidth, coverHeight))
                layout(constraints.maxWidth, textPlaceable.height) {
                    coverPlaceable.place(0, 0)
                    textPlaceable.place(coverWidth + gapPx, 0)
                }
            }
        )
    }
}

/** 频道推荐：带频道实拍图的横滑卡片（对应截图里的 CHANNEL-K 那一排）。 */
@Composable
private fun ChannelRail(
    channels: List<KugouDataService.KugouChannel>,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    /** 数据在路上：按真频道卡尺寸铺占位。 */
    loading: Boolean = false,
    onOpen: (KugouDataService.KugouChannel) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = LocalTextStyle.current
    val titleStyle = textStyle.copy(fontSize = 15.2.sp, fontWeight = FontWeight.Bold)
    val subscriberStyle = textStyle.copy(fontSize = 10.45.sp)
    val descriptionStyle = subscriberStyle.copy(lineHeight = 14.25.sp)
    val reveal = rememberRecommendationReveal(loading && channels.isEmpty())
    val placeholder = reveal.showingPlaceholder
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = 152.dp
        val coverHeight = 190.dp
        val channelState = rememberLazyListState()
        val channelFling = rememberSnapFlingBehavior(lazyListState = channelState, snapPosition = SnapPosition.Start)
        LazyRow(
            state = channelState,
            flingBehavior = channelFling,
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .railEdgeFade(28.dp),
            horizontalArrangement = Arrangement.spacedBy(19.dp),
            contentPadding = PaddingValues(start = startInset, end = (maxWidth + endInset - cardWidth).coerceAtLeast(0.dp))
        ) {
            items(maxOf(channels.size, if (placeholder) 3 else 0)) { index ->
                val channel = channels.getOrNull(index)
                Column(
                    Modifier.width(cardWidth)
                        .then(if (channel != null) {
                            Modifier.clickable(
                                enabled = !placeholder,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onOpen(channel) }
                        } else Modifier)
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(coverHeight)
                            .clip(RoundedCornerShape(17.1.dp))
                            .drawBehind {
                                val opacity = if (channel == null) 1f - reveal.alpha else 1f
                                drawRect(colors.onSurface.copy(alpha = 0.06f * opacity))
                            }
                    ) {
                        if (channel != null) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = reveal.alpha }) {
                                RemoteCover(
                                    path = channel.cover.ifBlank { null },
                                    compact = true,
                                    fadeWhenReady = true,
                                    modifier = Modifier.fillMaxSize(),
                                    corner = 17.1.dp
                                )
                                Box(
                                    Modifier.fillMaxSize().background(Brush.verticalGradient(
                                        0.45f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = 0.66f)
                                    ))
                                )
                                Text(
                                    text = "CHANNEL-K",
                                    modifier = Modifier.align(Alignment.TopStart)
                                        .padding(start = 11.4.dp, top = 9.5.dp),
                                    fontSize = 12.35.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    letterSpacing = 0.57.sp
                                )
                            }
                        }
                        Column(Modifier.align(Alignment.BottomStart).padding(11.4.dp)) {
                            RecommendationText(
                                channel?.name, titleStyle, Color.White, reveal,
                                colors.onSurface.copy(alpha = 0.085f), 0.68f, 11.dp
                            )
                            if (channel == null || channel.subscribers.isNotBlank()) {
                                RecommendationText(
                                    channel?.subscribers, subscriberStyle, Color.White.copy(alpha = 0.82f), reveal,
                                    colors.onSurface.copy(alpha = 0.05f), 0.40f, 8.dp,
                                    Modifier.padding(top = 1.9.dp)
                                )
                            }
                        }
                    }
                    RecommendationText(
                        channel?.desc, descriptionStyle, colors.onSurfaceVariant, reveal,
                        colors.onSurface.copy(alpha = 0.05f), 0.72f, 8.dp,
                        Modifier.fillMaxWidth().padding(top = 5.7.dp).height(28.5.dp)
                    )
                }
            }
        }
    }
}

/** 曲风盲盒：标签封面 + 名字（对应截图里的「曲风盲盒·随机心动」）。 */
@Composable
private fun StyleTagRail(
    tags: List<KugouDataService.KugouStyleTag>,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    /** 刷新淡入淡出（tagFade）。必须套在 railEdgeFade 内侧，见调用处 2026-11-03 注释。 */
    contentAlpha: () -> Float = { 1f },
    onOpen: (KugouDataService.KugouStyleTag) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val railState = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = railState, snapPosition = SnapPosition.Start)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 用户 2026-10-24：卡片要「很长、左右基本占满屏幕」，只在右边留一截下一张的耳朵。
        val cardWidth = ((maxWidth - startInset - endInset) * 0.92f).coerceAtLeast(280.dp)
        LazyRow(
            state = railState,
            flingBehavior = fling,
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                // 用户 2026-11-03：alpha 必须挂在 railEdgeFade **之后**（外侧 blur、内侧
                // alpha）—— 排布同 RadioCoverCarousel 的 railAlpha。反过来的话，刷新动画
                // 一跑 edgeBlur 就失效，两端模糊淡化带变成生硬分割线。
                .railEdgeFade(28.dp)
                .graphicsLayer { alpha = contentAlpha() },
            // 用户 2026-10-29：三张盲盒卡之间太挤，间距 12 → 17dp。首卡位置由
            // contentPadding start 决定、保持不动，第二、三张顺次往后挪。
            horizontalArrangement = Arrangement.spacedBy(17.dp),
            // 用户 2026-10-29：末尾原来是 0 → 最后一张卡滑不到左边（SnapPosition.Start 到末尾
            // 没有可吸的位置，第三张卡被"卡住")。补「轨道宽 − 一张卡宽」的尾留白即可。
            contentPadding = PaddingValues(
                start = startInset,
                end = (maxWidth + endInset - cardWidth).coerceAtLeast(0.dp)
            )
        ) {
            itemsIndexed(tags.take(3)) { _, tag ->
                // 用户 2026-10-24：卡身和底部两块底色都要按封面取色，不是写死的灰。
                // 微调取色逻辑：上部不再过浅（由 0.16f 提升至 0.22f），下部不再过深（由 0.30f 调降至 0.26f），消除割裂感，色调更平衡自然。
                val accent = com.pocket.tune.ui.components.rememberCoverAccentColor(
                    artworkPath = tag.cover.ifBlank { null },
                    fallbackColor = colors.primary
                )
                val bodyColor = accent.copy(alpha = 0.22f)
                val footColor = accent.copy(alpha = 0.26f)
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .clip(RoundedCornerShape(22.dp))
                        .background(bodyColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpen(tag) }
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 13.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(108.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface.copy(alpha = 0.45f))
                        ) {
                            RemoteCover(
                                path = tag.cover.ifBlank { null },
                                compact = true,
                                fadeWhenReady = true,
                                modifier = Modifier.fillMaxSize(),
                                corner = 14.dp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = tag.name,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            val preview = tag.songs.take(3)
                            if (preview.isEmpty()) {
                                Text(
                                    text = tag.desc.ifBlank { "点开听听这个曲风" },
                                    fontSize = 12.sp,
                                    color = colors.onSurface.copy(alpha = 0.82f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                preview.forEach { song ->
                                    Text(
                                        text = song.title + " - " + song.artist,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 12.5.sp,
                                        color = colors.onSurface.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    // 第二块底色：比卡身深一档（用户：最下面那一行字颜色偏深）。
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(footColor)
                            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tag.desc.ifBlank { "随机心动，撞见新耳朵" },
                            fontSize = 12.sp,
                            color = colors.onSurface.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // 用户 2026-11-03：脚注行右端那个圆形白底播放钮已按要求删除，
                        // 进曲风详情走卡片本体点击，功能不受影响。
                    }
                }
            }
        }
    }
}

/**
 * VIP 专属推荐：浅色圆角卡，歌名/歌手在上、竖版封面（3:4）在下，
 * 卡外再跟两行推荐语 + 推荐人；卡片底色按封面取色。
 * 用户 2026-10-24：封面原来被压成横图很丑，改成竖版 4:3（宽:高 = 3:4）；
 * 卡片略收窄 + 列间距 12→8dp，让一屏从刚好 2 张变成约 2.2 张。
 */
@Composable
private fun VipRecommendRail(
    songs: List<RemoteSong>,
    backdrop: Backdrop?,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    /** 数据在路上：按真卡几何（卡宽 / 封面 4:3）铺占位，不做另一套假版式。 */
    loading: Boolean = false,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    onToggleCurrent: () -> Unit = {},
    onSongSelected: (RemoteSong, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    scrollNavigation: HomeScrollNavigation? = null,
    onPlay: (List<RemoteSong>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = LocalTextStyle.current
    val titleStyle = textStyle.copy(fontFamily = FontFamily.Default, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val artistStyle = textStyle.copy(fontFamily = FontFamily.Default, fontSize = 11.5.sp)
    val quoteStyle = textStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
    val authorStyle = textStyle.copy(fontSize = 11.sp)
    val reveal = rememberRecommendationReveal(loading && songs.isEmpty())
    val placeholder = reveal.showingPlaceholder
    val railState = rememberLazyListState()
    TrackScrollRail(scrollNavigation, "discover:vip", railState)
    val fling = rememberSnapFlingBehavior(lazyListState = railState, snapPosition = SnapPosition.Start)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = ((maxWidth - startInset - endInset) * 0.42f).coerceAtLeast(140.dp)
        val coverHeight = (cardWidth - 24.dp) * (4f / 3f)
        LazyRow(
            state = railState,
            flingBehavior = fling,
            horizontalArrangement = Arrangement.spacedBy(25.dp),
            // Keep the last two cards visible at the end of the rail.
            contentPadding = PaddingValues(
                start = startInset,
                end = (maxWidth + endInset - cardWidth * 2 - 25.dp).coerceAtLeast(0.dp)
            ),
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .railEdgeFade(28.dp)
        ) {
            items(maxOf(songs.size, if (placeholder) 3 else 0)) { index ->
                val song = songs.getOrNull(index)
                val accent = if (song == null) colors.primary else com.pocket.tune.ui.components.rememberCoverAccentColor(
                    artworkPath = song.coverUrl,
                    fallbackColor = colors.primary
                )
                Column(
                    Modifier.width(cardWidth)
                        .songReturnHighlight(
                            scrollNavigation = scrollNavigation,
                            matches = song != null && scrollNavigation?.highlightIsHeader == false &&
                                song.transientId() == scrollNavigation.highlightSongId,
                            peakScale = 1.06f
                        )
                        .then(if (song != null) {
                            Modifier.clickable(
                                enabled = !placeholder,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onSongSelected(song, index, railState.firstVisibleItemIndex, railState.firstVisibleItemScrollOffset)
                                onPlay(songs, index)
                            }
                        } else Modifier)
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .drawBehind {
                                drawRect(androidx.compose.ui.graphics.lerp(
                                    colors.onSurface.copy(alpha = 0.035f),
                                    accent.copy(alpha = if (song == null) 0f else 0.16f),
                                    reveal.alpha
                                ))
                            }
                            .padding(12.dp)
                    ) {
                        RecommendationText(
                            song?.title, titleStyle, colors.onSurface, reveal,
                            colors.onSurface.copy(alpha = 0.085f), 0.66f, 13.dp
                        )
                        Spacer(Modifier.height(3.dp))
                        RecommendationText(
                            song?.artist?.ifBlank { "未知歌手" }, artistStyle,
                            colors.onSurfaceVariant.copy(alpha = 0.8f), reveal,
                            colors.onSurface.copy(alpha = 0.055f), 0.4f, 9.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().height(coverHeight).clip(RoundedCornerShape(14.dp))
                                .drawBehind {
                                    val progress = reveal.alpha
                                    drawRect(colors.surface.copy(alpha = 0.45f * progress))
                                    drawRect(colors.onSurface.copy(alpha = 0.06f * (1f - progress)))
                                }
                                .then(if (song != null) {
                                    Modifier.clickable(
                                        enabled = !placeholder,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onSongSelected(song, index, railState.firstVisibleItemIndex, railState.firstVisibleItemScrollOffset)
                                        if (song.transientId() == currentSongId) onToggleCurrent()
                                        else onPlay(songs, index)
                                    }
                                } else Modifier)
                        ) {
                            if (song != null) {
                                com.pocket.tune.ui.components.RecommendationCover(
                                    path = song.coverUrl,
                                    compact = true,
                                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.alpha },
                                    corner = 14.dp,
                                    placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.transientId())
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    RecommendationText(
                        song?.let { it.extra["recComment"].orEmpty().ifBlank { " " } },
                        quoteStyle, colors.onSurface, reveal,
                        colors.onSurface.copy(alpha = 0.065f), 0.82f, 10.dp
                    )
                    Spacer(Modifier.height(3.dp))
                    RecommendationText(
                        song?.let { it.extra["recUser"].orEmpty().let { user -> if (user.isNotBlank()) user + " 推荐" else " " } },
                        authorStyle, colors.onSurfaceVariant, reveal,
                        colors.onSurface.copy(alpha = 0.05f), 0.34f, 9.dp
                    )
                }
            }
        }
    }
}

/**
 * 宝藏音乐故事 / 小众宝藏佳作：一张「大竖版封面 + 右侧文案」的故事卡（用户 2026-10-23 截图 1）。
 *
 * 一屏约 4/5 宽，右侧露出下一张卡的一小截，滑动带吸附；左右两端各 22dp 淡化带。
 * 点卡片进详情歌单；标题右侧的播放键直接播这一排。
 */
@Composable
private fun StoryRail(
    stories: List<KugouDataService.KugouStory>,
    backdrop: Backdrop?,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    loading: Boolean = false,
    scrollNavigation: HomeScrollNavigation? = null,
    onPlay: (List<KugouDataService.KugouStory>, Int, Int, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = LocalTextStyle.current
    val storyStyle = textStyle.copy(fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val titleStyle = textStyle.copy(fontFamily = FontFamily.Default, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val artistStyle = textStyle.copy(fontFamily = FontFamily.Default, fontSize = 12.sp)
    val quoteStyle = textStyle.copy(fontSize = 11.5.sp, lineHeight = 17.sp)
    val reveal = rememberRecommendationReveal(loading && stories.isEmpty())
    val placeholder = reveal.showingPlaceholder
    val railState = rememberLazyListState()
    TrackScrollRail(scrollNavigation, "discover:story", railState)
    val fling = rememberSnapFlingBehavior(lazyListState = railState, snapPosition = SnapPosition.Start)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = ((maxWidth - startInset - endInset) * 0.80f).coerceAtLeast(240.dp)
        LazyRow(
            state = railState,
            flingBehavior = fling,
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .railEdgeFade(28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                start = startInset,
                end = (maxWidth + endInset - cardWidth).coerceAtLeast(0.dp)
            )
        ) {
            items(maxOf(stories.size, if (placeholder) 3 else 0)) { index ->
                val story = stories.getOrNull(index)
                val song = story?.song
                Row(
                    Modifier.width(cardWidth).height(214.dp)
                        .songReturnHighlight(
                            scrollNavigation = scrollNavigation,
                            matches = song != null && scrollNavigation?.highlightIsHeader == false &&
                                song.transientId() == scrollNavigation.highlightSongId,
                            peakScale = 1.05f
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .then(if (story != null) {
                            Modifier.clickable(
                                enabled = !placeholder,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onPlay(stories, index, railState.firstVisibleItemIndex, railState.firstVisibleItemScrollOffset) }
                        } else Modifier)
                        .padding(top = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(150.dp).height(194.dp).clip(RoundedCornerShape(16.dp))
                            .drawBehind { drawRect(colors.onSurface.copy(alpha = 0.06f * (1f - reveal.alpha))) }
                    ) {
                        if (song != null) {
                            RemoteCover(
                                path = song.coverUrl,
                                compact = true,
                                fadeWhenReady = true,
                                placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.transientId()),
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.alpha },
                                corner = 16.dp
                            )
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        RecommendationText(
                            story?.storyTitle?.ifBlank { "MUSIC STORY" }, storyStyle, Color(0xFF5C5CE0), reveal,
                            colors.onSurface.copy(alpha = 0.07f), 0.72f, 12.dp, maxLines = 2
                        )
                        Spacer(Modifier.height(10.dp))
                        RecommendationText(
                            song?.title, titleStyle, colors.onSurface, reveal,
                            colors.onSurface.copy(alpha = 0.085f), 0.80f, 12.dp, maxLines = 2
                        )
                        Spacer(Modifier.height(3.dp))
                        RecommendationText(
                            song?.artist, artistStyle, colors.onSurfaceVariant, reveal,
                            colors.onSurface.copy(alpha = 0.055f), 0.5f, 9.dp
                        )
                        if (story == null || story.quote.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            RecommendationText(
                                story?.quote, quoteStyle, colors.onSurfaceVariant, reveal,
                                colors.onSurface.copy(alpha = 0.05f), 0.9f, 8.dp, maxLines = 3
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (story != null) {
                            Row(
                                Modifier.graphicsLayer { alpha = reveal.alpha },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (story.recommenderAvatar.isNotBlank()) {
                                    RemoteCover(
                                        path = story.recommenderAvatar,
                                        thumbnail = true,
                                        fadeWhenReady = true,
                                        modifier = Modifier.size(20.dp).clip(CircleShape),
                                        corner = 10.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = if (story.recommender.isBlank()) "为你推荐" else story.recommender + " 推荐",
                                    fontSize = 10.5.sp,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clip(RoundedCornerShape(50))
                                        .background(colors.onSurface.copy(alpha = 0.06f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            RecommendationText(
                                null, artistStyle, colors.onSurfaceVariant, reveal,
                                colors.onSurface.copy(alpha = 0.05f), 0.42f, 8.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 概念er新推：横向卡片轨（封面 + 歌名 + 歌手）。
 *
 * 用户 2026-10-23：原来是竖着 4 行、不能横滑，而且只有 4 首；要求改成和
 * 「云端每日推荐 / 私人专属好歌」一样的横滑样式，两端带淡化带。
 */
@Composable
private fun ConceptNewRows(
    songs: List<RemoteSong>,
    backdrop: Backdrop?,
    onPlay: (List<RemoteSong>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        modifier = Modifier.fillMaxWidth().railEdgeFade(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(end = 8.dp)
    ) {
        itemsIndexed(songs) { index, song ->
            Column(
                modifier = Modifier
                    .width(108.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onPlay(songs, index) }
            ) {
                RemoteCover(
                    path = song.coverUrl,
                    compact = true,
                    fadeWhenReady = true,
                    modifier = Modifier.size(108.dp),
                    corner = 16.dp
                )
                // 用户 2026-10-23：长歌名/长作者名以前被 108dp 的宽度硬裁成省略号，
                // 而且 Column 上的 clip 会在首尾切出「隐形直角」。现在只裁封面，
                // 文字改成「露在屏幕上才滚」的跑马灯（basicMarquee 只在构图时运行、
                // 且只在文字溢出时才动），两端用自带的淡化边。
                MarqueeLine(
                    text = song.title,
                    fontFamily = FontFamily.Default,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 1.dp, end = 1.dp),
                    initialDelayMillis = 900,
                    velocity = 26.dp
                )
                if (song.artist.isNotBlank()) {
                    MarqueeLine(
                        text = song.artist,
                        fontFamily = FontFamily.Default,
                        fontSize = 10.5.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 1.dp, end = 1.dp),
                        initialDelayMillis = 1200,
                        velocity = 22.dp
                    )
                }
            }
        }
    }
}

/** 云端电台入口：横滑小卡（替代原来 2 列 × 3 行的六个大正方形）。 */
@Composable
private fun CloudStationRow(
    items: List<RecommendCollectionItem>,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    onClick: (RecommendCollectionItem) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .railEdgeFade(28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = startInset, end = 0.dp)
        ) {
            itemsIndexed(items) { _, item ->
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(94.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(item.gradient.map { it.copy(alpha = 0.42f) }))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onClick(item) }
                        .padding(12.dp)
                ) {
                    Text(
                        text = item.emoji,
                        modifier = Modifier.align(Alignment.TopEnd),
                        fontSize = 18.sp
                    )
                    Column(Modifier.align(Alignment.BottomStart)) {
                        Text(
                            text = item.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** 今日推荐大卡：左侧文案 + 右侧 2×2 封面拼贴，整卡可点播放。 */
@Composable
private fun DailyMixCard(
    songs: List<Song>,
    backdrop: Backdrop?,
    onPlay: () -> Unit
) {
    val covers = songs.take(4).map { it.artworkPath }
    GlassPanel(
        backdrop = backdrop,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier.fillMaxWidth().height(150.dp),
        onClick = onPlay
    ) {
        Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp, end = 10.dp)) {
                Text(
                    text = stringResource(R.string.home_section_daily),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 26.sp),
                    fontWeight = FontWeight.Bold,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.home_daily_hint, songs.size.coerceAtMost(30)),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                PlayPill(text = stringResource(R.string.home_play_all), onClick = onPlay)
            }
            MosaicCover(covers = covers, size = 104.dp)
        }
    }
}

@Composable
private fun MosaicCover(covers: List<String?>, size: Dp) {
    val cell = (size - 4.dp) / 2
    Box(Modifier.size(size)) {
        covers.take(4).forEachIndexed { index, path ->
            val column = index % 2
            val rowIndex = index / 2
            CoverImage(
                path = path,
                modifier = Modifier
                    .size(cell)
                    .offset(x = (cell + 4.dp) * column, y = (cell + 4.dp) * rowIndex),
                corner = 14.dp
            )
        }
        if (covers.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.MusicNote,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/** 第三种样式：方形歌曲卡，无玻璃，封面 + 歌名 + 歌手。 */
@Composable
private fun SongCoverTile(
    song: Song,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val unknownArtist = stringResource(R.string.home_unknown_artist)
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        CoverImage(
            song.artworkPath,
            Modifier.fillMaxWidth().aspectRatio(1f),
            corner = 16.dp,
            placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.id)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontFamily = aospCjkFontFamily()
        )
        Spacer(Modifier.height(2.dp))
        Text(
            song.artist.ifBlank { unknownArtist },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 横向封面试听轨：最近常听 / 收藏精选共用。 */
@Composable
private fun SongRail(
    songs: List<Song>,
    onPlaySongs: (List<Song>, Int) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(songs) { index, song ->
            Box(Modifier.width(112.dp)) {
                SongCoverTile(
                    song = song,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPlaySongs(songs, index) }
                )
            }
        }
    }
}

private fun LazyListScope.SearchResults(
    source: HomeSearchSource,
    cloudMatches: List<RemoteSong>,
    localMatches: List<Song>,
    loading: Boolean,
    incomplete: Boolean,
    accounts: List<MusicAccount>,
    selectedPlatform: MusicPlatform?,
    onSelectPlatform: (MusicPlatform) -> Unit,
    scrollNavigation: HomeScrollNavigation,
    appIconStyle: String,
    currentSongId: Long?,
    isPlaying: Boolean,
    onToggleCurrent: () -> Unit,
    menuTarget: SearchSongTarget?,
    onMenu: (SearchSongTarget, Rect) -> Unit,
    onMenuAnchorChanged: (SearchSongTarget, Rect) -> Unit,
    onMenuAnchorDisposed: (SearchSongTarget) -> Unit,
    onPlayCloud: (List<RemoteSong>, Int) -> Unit,
    onPlayLocal: (List<Song>, Int) -> Unit
) {
    val total = cloudMatches.size + localMatches.size
    val kugouMusicIcon = accounts.any {
        it.platform == MusicPlatform.KUGOU && it.extra["kugou_app_flavor"] == "music"
    }
    item(key = "search-count") {
        Row(
            Modifier.padding(bottom = 10.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = aospCjkFontFamily()
            )
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            AnimatedVisibility(
                visible = loading,
                enter = fadeIn(tween(170)) + expandHorizontally(tween(210), expandFrom = Alignment.Start),
                exit = fadeOut(tween(140)) + shrinkHorizontally(tween(230), shrinkTowards = Alignment.Start)
            ) {
                Text(stringResource(R.string.search_results_loading), Modifier.padding(end = 8.dp),
                    style = style, color = color)
            }
            AnimatedContent(
                targetState = total,
                transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(130)) },
                label = "searchResultCount"
            ) { count ->
                Text(stringResource(R.string.search_results_count, count), style = style, color = color)
            }
            if (accounts.size > 1) {
                Spacer(Modifier.width(5.dp))
                accounts.forEach { account ->
                    val icon = accountSourceIcon(account) as? PlaylistSubtitleIcon.Res
                    if (icon != null) {
                        val selected = account.platform == selectedPlatform
                        val outline by animateColorAsState(
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "searchPlatformOutline"
                        )
                        Box(
                            Modifier.size(width = 34.dp, height = 40.dp)
                                .selectable(
                                    selected = selected,
                                    interactionSource = null,
                                    indication = null,
                                    onClick = { onSelectPlatform(account.platform) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.size(23.dp).border(1.5.dp, outline, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center) {
                                Image(painterResource(icon.resId), stringResource(account.toAccountProfile().platform.labelRes),
                                    Modifier.size(16.dp).clip(RoundedCornerShape(3.dp)))
                            }
                        }
                    }
                }
            }
        }
    }

    fun rowShape(index: Int): RoundedCornerShape {
        val top = if (index == 0) 18.dp else 0.dp
        val bottom = if (index == total - 1) 18.dp else 0.dp
        return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    }

    itemsIndexed(cloudMatches, key = { _, song -> source.remoteItemKey(song) }) { index, song ->
        val target = SearchSongTarget.Remote(song)
        val matchesHighlight = scrollNavigation.highlightSongId == song.transientId()
        // The list fades as a whole. Keeping removed rows for an exit animation
        // would paint the previous provider beneath the new translucent rows.
        Box(Modifier.animateItem(placementSpec = null, fadeOutSpec = null)
            .zIndex(if (matchesHighlight) 1f else 0f)
            .songReturnHighlight(scrollNavigation, matchesHighlight, peakScale = 1.035f)) {
            RemoteSongRow(
                index = index, song = song, rowShape = rowShape(index), showSource = true,
                kugouMusicIcon = kugouMusicIcon, currentSongId = currentSongId, isPlaying = isPlaying,
                onToggleCurrent = onToggleCurrent,
                onPlay = { onPlayCloud(cloudMatches, index) },
                onMenu = { onMenu(target, it) },
                menuShowing = menuTarget == target,
                onMenuAnchorChanged = { onMenuAnchorChanged(target, it) },
                onMenuAnchorDisposed = { onMenuAnchorDisposed(target) }
            )
        }
    }
    itemsIndexed(localMatches, key = { _, song -> "search-local:${song.id}" }) { index, song ->
        val target = SearchSongTarget.Local(song)
        val matchesHighlight = scrollNavigation.highlightSongId == song.id
        Box(Modifier.animateItem(placementSpec = null, fadeOutSpec = null)
            .zIndex(if (matchesHighlight) 1f else 0f)
            .songReturnHighlight(scrollNavigation, matchesHighlight, peakScale = 1.035f)) {
            LocalSongRow(
                index = index, song = song, rowShape = rowShape(cloudMatches.size + index),
                context = LocalContext.current, currentSongId = currentSongId, isPlaying = isPlaying,
                onToggleCurrent = onToggleCurrent, onPlay = { onPlayLocal(localMatches, index) },
                onMenu = { onMenu(target, it) }, menuShowing = menuTarget == target,
                onMenuAnchorChanged = { onMenuAnchorChanged(target, it) },
                onMenuAnchorDisposed = { onMenuAnchorDisposed(target) },
                appIconStyle = appIconStyle
            )
        }
    }
    if (total == 0 && !loading) {
        item(key = "search-empty") {
            Text(
                stringResource(if (incomplete) R.string.search_results_unavailable else R.string.search_results_empty),
                style = MaterialTheme.typography.bodyMedium, fontFamily = aospCjkFontFamily(),
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp)
            )
        }
    }
}


@Composable
private fun ChartRow(index: Int, song: Song, onClick: () -> Unit, showRank: Boolean = true) {
    val top = index < 3
    val unknownArtist = stringResource(R.string.home_unknown_artist)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showRank) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                modifier = Modifier.width(26.dp),
                color = if (top) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = if (top) FontWeight.SemiBold else FontWeight.Normal
            )
        }
        CoverImage(song.artworkPath, Modifier.size(38.dp), corner = 11.dp,
            placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.id))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                song.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = aospCjkFontFamily()
            )
            Text(
                song.artist.ifBlank { unknownArtist },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = stringResource(R.string.home_play_count, song.playCount),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 共用件
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 本地歌单的歌曲卡片集合：与云端 RemoteSongCard 样式 100% 统一
 * （22dp 圆角浅底背景、两位数字序号 01/02、42dp 专辑封面、歌曲名/歌手、右侧圆角播放小箭头）。
 */
/**
 * 用户 2026-10-31：歌单详情的返回键 —— 照搬「我的」页二级页 PageHeader 左上角那枚玻璃
 * 返回键（同 44dp 圆形、同 liquify 参数、同 ChevronLeft 圆头箭头），替换原来的 36dp 灰圆。
 */
@Composable
private fun PlaylistBackOverlay(
    listState: LazyListState,
    headerKey: String,
    contentStart: Dp,
    alpha: Animatable<Float, AnimationVector1D>,
    uiMaterialMode: Int,
    backdrop: Backdrop,
    onBack: () -> Unit
) {
    // The header is at least 44dp tall. Read its current lazy-layout position in the
    // placement phase so the glass moves in the same frame as the row it follows.
    val headerVisible = listState.layoutInfo.visibleItemsInfo.any { it.key == headerKey }
    if (headerVisible) {
        val density = LocalDensity.current
        Box(Modifier
            .offset {
                val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == headerKey }
                with(density) {
                    IntOffset(contentStart.roundToPx(), (item?.offset ?: 0) + 8.dp.roundToPx())
                }
            }
            .zIndex(50f)
            .graphicsLayer { this.alpha = alpha.value }) {
            PlaylistDetailGlassBackButton(uiMaterialMode, backdrop, onBack)
        }
    }
}

@Composable
private fun PlaylistDetailGlassBackButton(
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val glassPresence = com.pocket.tune.ui.profile.LocalUIGlassPresence.current.coerceIn(0f, 1f)
    val useGlass = ((uiMaterialMode in 0..3) || glassPresence > 0.005f) && backdrop != null
    val interaction = rememberInteractiveHighlight()
    Box(
        Modifier
            .zIndex(20f)
            .size(44.dp)
            .then(
                if (useGlass) Modifier
                    .liquify(
                        shape = CircleShape,
                        material = LocalGlassMaterial.current,
                        backdrop = backdrop,
                        highlight = Highlight.Default.copy(alpha = glassPresence),
                        shadow = Shadow(
                            radius = 12.dp,
                            offset = DpOffset(0.dp, 4.dp),
                            color = Color.Black.copy(alpha = (if (isDark) 0.20f else 0.08f) * glassPresence)
                        ),
                        interaction = interaction,
                        dragging = true,
                        stretching = false,
                        interactiveHighlight = false,
                        layerBlock = {
                            // 按压放大连图标一起（0 → 1.12 倍，spring 由 interaction 带）——
                            // 与 PageHeader 的返回键逐参数一致。
                            val pressScale = 1f + 0.12f * interaction.pressProgress
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                    )
                    .clickable(interactionSource = null, indication = null, onClick = onBack)
                else Modifier
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.75f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBack
                    )
            ),
        contentAlignment = Alignment.Center
    ) {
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
                color = colors.onSurface,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * 识别歌曲的来源平台（抖音 / 快手 / 酷狗 / 网易云 / QQ音乐 / 汽水音乐）。
 * 优先读取 SongSourceStore 缓存，若未打标则根据 audioPath / note / artworkPath 启发式推断并写回。
 */
internal fun resolveSongSource(context: android.content.Context, song: Song): String? {
    val fromStore = SongSourceStore.of(context, song.id)
    if (!fromStore.isNullOrBlank()) return fromStore.lowercase()
    val path = song.audioPath.lowercase()
    val note = song.note.lowercase()
    val art = song.artworkPath?.lowercase().orEmpty()
    val tag = when {
        path.contains("kugou") || note.contains("kugou") || song.note.contains("酷狗") || art.contains("kugou") || art.contains("kgimg") -> SongSourceStore.KUGOU
        path.contains("douyin") || note.contains("douyin") || song.note.contains("抖音") -> SongSourceStore.DOUYIN
        path.contains("kuaishou") || note.contains("kuaishou") || song.note.contains("快手") -> SongSourceStore.KUAISHOU
        path.contains("netease") || note.contains("netease") || song.note.contains("网易") -> "netease"
        path.contains("qq") || note.contains("qq") || song.note.contains("qq", ignoreCase = true) -> "qq_music"
        path.contains("qishui") || note.contains("qishui") || song.note.contains("汽水") -> "qishui"
        else -> null
    }
    if (tag != null) {
        SongSourceStore.mark(context, song.id, tag)
    }
    return tag
}

internal fun normalizePlatformTag(raw: String?): String = when (raw?.lowercase()) {
    "kugou", "kugou_music", "kugou_concept" -> SongSourceStore.KUGOU
    "qq_music", "qq", "qqmusic" -> "qq_music"
    null, "" -> "local"
    else -> raw.lowercase()
}

private fun platformGroupShapeAndGap(
    prevPlatform: String?,
    currPlatform: String,
    nextPlatform: String?,
    reorderCornerProgress: Float
): Pair<androidx.compose.ui.graphics.Shape, Boolean> {
    val defaultTop = if (prevPlatform != currPlatform) 22.dp else 0.dp
    val defaultBottom = if (nextPlatform != currPlatform) 22.dp else 0.dp
    val topRadius = androidx.compose.ui.unit.lerp(defaultTop, 18.dp, reorderCornerProgress)
    val bottomRadius = androidx.compose.ui.unit.lerp(defaultBottom, 18.dp, reorderCornerProgress)
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )
    val hasGap = nextPlatform != null && nextPlatform != currPlatform
    return shape to hasGap
}

private const val SOURCE_TAG_LOCAL_APP = "local_app"

private fun platformSourceIcon(platform: MusicPlatform, kugouFlavor: String?): PlaylistSubtitleIcon? = when (platform) {
    MusicPlatform.KUGOU -> PlaylistSubtitleIcon.Res(
        if (kugouFlavor == "music") R.drawable.ic_brand_kugou_music else R.drawable.ic_brand_kugou_concept
    )
    MusicPlatform.QQ_MUSIC -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qq)
    MusicPlatform.NETEASE -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_netease)
    MusicPlatform.QISHUI -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qishui)
    MusicPlatform.DOUYIN -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_douyin)
    MusicPlatform.KUAISHOU -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_kuaishou)
}

private fun accountSourceIcon(account: com.pocket.tune.auth.MusicAccount): PlaylistSubtitleIcon? =
    platformSourceIcon(account.platform, account.extra["kugou_app_flavor"])

private fun sourceTagToIcon(source: String?, kugouFlavor: String?): PlaylistSubtitleIcon? = when (source?.lowercase()) {
    SOURCE_TAG_LOCAL_APP -> PlaylistSubtitleIcon.CurrentApp
    SongSourceStore.DOUYIN, "douyin" -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_douyin)
    SongSourceStore.KUAISHOU, "kuaishou" -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_kuaishou)
    SongSourceStore.KUGOU, "kugou" -> PlaylistSubtitleIcon.Res(
        if (kugouFlavor == "music") R.drawable.ic_brand_kugou_music else R.drawable.ic_brand_kugou_concept
    )
    "netease" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_netease)
    "qq_music", "qq", "qqmusic" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qq)
    "qishui" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qishui)
    else -> null
}

/**
 * 统计本地歌曲来源（视频提取应用图标 / 抖音 / 快手 / 其他链接来源），
 * 按各来源最近一次提取或导入的时间倒序排列（最新提取的来源排在前面）；
 * 同时间戳时按「应用图标 → 抖音 → 快手 → 其他」稳定兜底。
 */
private fun orderedLocalSourceTags(
    context: android.content.Context,
    songs: List<Song>,
    repo: com.pocket.tune.data.repo.MusicRepository?
): List<String> {
    if (songs.isEmpty()) return emptyList()
    val latestByTag = HashMap<String, Pair<Long, Long>>()
    for (song in songs) {
        val resolved = resolveSongSource(context, song)?.lowercase()
        val tag = when {
            !resolved.isNullOrBlank() -> resolved
            repo?.isDownloadedAudio(song.audioPath) != false -> SOURCE_TAG_LOCAL_APP
            else -> null
        } ?: continue
        val prev = latestByTag[tag]
        if (prev == null || song.createdAt > prev.first || (song.createdAt == prev.first && song.id > prev.second)) {
            latestByTag[tag] = song.createdAt to song.id
        }
    }
    fun tieBreakRank(tag: String): Int = when (tag) {
        SOURCE_TAG_LOCAL_APP -> 0
        SongSourceStore.DOUYIN -> 1
        SongSourceStore.KUAISHOU -> 2
        else -> 3
    }
    return latestByTag.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Pair<Long, Long>>> { it.value.first }
                .thenByDescending { it.value.second }
                .thenBy { tieBreakRank(it.key) }
                .thenBy { it.key }
        )
        .map { it.key }
}

/**
 * 「我的歌单」页顶部的来源图标行：
 * - 去掉图标间的加号，改用适当间距（6dp）分隔；
 * - 已登录账号图标严格按「切换账号」弹窗顺序排列（当前账号在最前）；
 * - 视频提取（应用图标）、抖音、快手等本地导入来源按最近提取时间倒序排在账号图标之后并自动去重。
 */
@Composable
private fun SourceIconSummary(
    accountIcons: List<PlaylistSubtitleIcon>,
    kugouFlavor: String?,
    appIconStyle: String,
    allLocalTags: List<String>,
    detailLocalTags: List<String>,
    detailIsLocal: Boolean,
    detailIsAllMusic: Boolean,
    detailCloudOwnerIcon: PlaylistSubtitleIcon?,
    detailCloudImportedTags: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    val icons = remember(
        accountIcons, kugouFlavor, allLocalTags, detailLocalTags,
        detailIsLocal, detailIsAllMusic, detailCloudOwnerIcon, detailCloudImportedTags
    ) {
        when {
            detailIsLocal && detailIsAllMusic -> {
                // 「全部音乐」= 全库，来源图标顺序与「我的歌单」列表页保持完全一致，进出不抖动。
                buildList {
                    addAll(accountIcons)
                    allLocalTags.mapNotNullTo(this) { sourceTagToIcon(it, kugouFlavor) }
                }.distinct()
            }
            detailIsLocal -> {
                detailLocalTags.mapNotNull { sourceTagToIcon(it, kugouFlavor) }.distinct()
            }
            detailCloudOwnerIcon != null -> {
                buildList {
                    add(detailCloudOwnerIcon)
                    detailCloudImportedTags.mapNotNullTo(this) { sourceTagToIcon(it, kugouFlavor) }
                }.distinct()
            }
            else -> {
                buildList {
                    addAll(accountIcons)
                    allLocalTags.mapNotNullTo(this) { sourceTagToIcon(it, kugouFlavor) }
                }.distinct()
            }
        }
    }
    AnimatedContent(
        targetState = icons,
        transitionSpec = {
            (fadeIn(tween(220)) + androidx.compose.animation.scaleIn(
                initialScale = 0.72f,
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            )) togetherWith (fadeOut(tween(180)) + androidx.compose.animation.scaleOut(
                targetScale = 0.72f,
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            ))
        },
        label = "sourceIconRow"
    ) { resolvedIcons ->
        Row(
            modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            resolvedIcons.forEach { icon ->
                val iconMod = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                when (icon) {
                    is PlaylistSubtitleIcon.Res -> Image(
                        painter = painterResource(icon.resId),
                        contentDescription = null,
                        modifier = iconMod
                    )
                    PlaylistSubtitleIcon.CurrentApp -> PocketTuneAppBadge(
                        appIconStyle = appIconStyle,
                        modifier = iconMod
                    )
                }
            }
        }
    }
}

/**
 * 用户 2026-11-01：歌单详情的**单行**渲染（供外层 LazyColumn 逐行 item 使用）。
 * 大歌单（300+ 首）以前整块塞在一个 item 里，进详情一次性组合全部行 —— 必卡。
 * 共享背景按首/尾行出圆角，视觉上仍是同一个圆角容器（融合要求不变）。
 *
 * 用户 2026-11-06 改动：
 *  ① 行尾的播放三角换成与歌单卡同款的小箭头（ChevronRight），点击丝滑弹出歌曲菜单
 *     （编辑音乐 / 歌曲置顶 / 音乐顺序 / 彻底删除音乐）；行体与封面的点按仍是播放/暂停。
 *  ② 「音乐顺序」模式：整行轻微晃动（晃动代码照搬歌单卡 —— 每行按 song.id 派生
 *     独立相位/速度/幅度；封面、左侧图标、歌名、作者在同一个 graphicsLayer 里**同步**
 *     晃动，不会各行摇各的），长按约 0.5s 抓行拖拽换位，松手提交 reorderPlaylist。
 */
@Composable
private fun LocalSongRow(
    index: Int,
    song: Song,
    rowShape: androidx.compose.ui.graphics.Shape,
    context: android.content.Context,
    currentSongId: Long?,
    isPlaying: Boolean,
    onToggleCurrent: () -> Unit,
    onPlay: () -> Unit,
    // —— 歌曲菜单（右侧小箭头）——
    onMenu: ((Rect) -> Unit)? = null,
    menuShowing: Boolean = false,
    onMenuAnchorChanged: ((Rect) -> Unit)? = null,
    onMenuAnchorDisposed: (() -> Unit)? = null,
    kugouMusicIcon: Boolean = false,
    appIconStyle: String = com.pocket.tune.data.AppIconManager.ICON_STYLE_DARK,
    // —— 音乐顺序模式（拖拽 + 摇晃）——
    isPinned: Boolean = false,
    dragEnabled: Boolean = false,
    dragHandle: Modifier = Modifier,
    dragging: Boolean = false,
    dragOffsetProvider: () -> Float = { 0f },
    wobblePhase: (() -> Float)? = null,
    wobbleAmplitude: Float = 0f,
    /** 排序模式向宿主根拦截层打标（手势始于歌曲行），复用歌单卡的同一个标记位。 */
    onReorderCardGesture: ((Boolean) -> Unit)? = null,
    backdrop: Backdrop? = null
) {
    val colors = MaterialTheme.colorScheme
    val sourceTag = remember(song.id) { resolveSongSource(context, song) }
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val elevated = dragging || pressed
    val elevationProgress by animateFloatAsState(
        targetValue = if (elevated && dragEnabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.754f, stiffness = 400f),
        label = "songRowElevation"
    )
    val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
    androidx.compose.runtime.DisposableEffect(dragging, menuShowing, pinnable) {
        val pinned = if (dragging || menuShowing) pinnable?.pin() else null
        onDispose { pinned?.release() }
    }
    // 行随列表滚出视口被回收时，若它的菜单还开着，通知宿主收尾（与歌单卡同一套）。
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onMenuAnchorDisposed?.invoke() }
    }
    val menuButtonBounds = remember { BoundsRef() }
    // 排序模式 Initial 打标：手势始于歌曲行时根拦截层放行（与歌单卡同一机制）。
    val gestureMarker = if (onReorderCardGesture != null) {
        Modifier.pointerInput(dragEnabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onReorderCardGesture?.invoke(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onReorderCardGesture?.invoke(false)
                }
            }
        }
    } else {
        Modifier
    }
    // 摇晃随机化：照搬 CloudPlaylistGlassCard 的种子派生（雪崩混合 song.id，逐行独立相位）。
    val wobbleSeed = remember(song.id) {
        var h = song.id.hashCode()
        h *= -1640531527
        h = h xor (h ushr 16)
        h *= -2048144781
        h = h xor (h ushr 13)
        ((h ushr 8) and 0xFFFF) / 65535f
    }
    val wobbleSpeed = 0.86f + 0.28f * ((wobbleSeed * 97.13f) % 1f)
    val wobbleStrength = 0.85f + 0.3f * ((wobbleSeed * 57.31f) % 1f)
    // 行体点击/封面点按在排序模式下必须失效（点行不播歌，拖拽才干活）。
    val interactionEnabled = !dragEnabled
    Box(
        Modifier
            .fillMaxWidth()
            .zIndex(if (elevated) 100f else 0f)
            .then(gestureMarker)
            .then(dragHandle)
            .graphicsLayer {
                // 拖拽位移 + 排序模式的整行同步晃动（旋转 ±1.2° + 1dp 上下浮动，
                // 相位差 1/4 周期 —— 封面/图标/歌名/作者同属一个图层，一起晃）。
                translationY = dragOffsetProvider()
                val s = 1f + 0.03f * elevationProgress
                scaleX = s
                scaleY = s
                if (wobbleAmplitude > 0.001f && wobblePhase != null && !elevated) {
                    val t = wobblePhase!!() * wobbleSpeed + wobbleSeed
                    rotationZ = sin(t * 2f * PI.toFloat()) * 1.2f * wobbleAmplitude * wobbleStrength
                    translationY += sin((t + 0.25f) * 2f * PI.toFloat()) *
                        1.dp.toPx() * wobbleAmplitude * wobbleStrength
                }
            }
            .then(
                if (elevationProgress > 0.001f) {
                    Modifier.flClashCardShadow(
                        corner = 14.dp,
                        dark = isDarkCardTheme(MaterialTheme.colorScheme.surface),
                        elevationProgress = elevationProgress
                    )
                } else Modifier
            )
            .clip(rowShape)
            // 用户 2026-11-07（任务5a/5b）：材质切换改为随抬升进度交叉过渡 ——
            // 长按玻璃淡入、松手玻璃淡出，不再瞬间跳变；完全抬起的最终观感与
            // 原版一致（玻璃满强度、底色归零）。过渡节奏取自原抬升弹簧，略微不夸张。
            .then(
                if (elevationProgress > 0.001f && backdrop != null) {
                    Modifier
                        .background(colors.onSurface.copy(alpha = 0.045f * (1f - elevationProgress.coerceIn(0f, 1f))))
                        .graphicsLayer { alpha = elevationProgress.coerceIn(0f, 1f) }
                        .liquify(
                            shape = rowShape,
                            material = LocalGlassMaterial.current,
                            backdrop = backdrop,
                            shadow = null,
                            interaction = rememberInteractiveHighlight(),
                            dragging = true,
                            stretching = false,
                            scaleOnPress = false,
                            interactiveHighlight = false,
                            consumesDrag = false,
                            tracksConsumedDrags = false
                        )
                } else if (elevationProgress > 0.001f) {
                    Modifier.background(
                        androidx.compose.ui.graphics.lerp(
                            colors.onSurface.copy(alpha = 0.045f), colors.surface,
                            elevationProgress.coerceIn(0f, 1f))
                    )
                } else {
                    Modifier.background(colors.onSurface.copy(alpha = 0.045f))
                }
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = pressSource,
                    indication = null,
                    enabled = interactionEnabled,
                    onClick = { if (song.id == currentSongId) onToggleCurrent() else onPlay() }
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 用户 2026-11-01：统一左侧来源图标（无序号）；2026-11-06 增加酷狗来源分支
            // （酷狗概念版链接导入的歌画酷狗 App 图标，不再画成本应用图标）。
            Box(
                Modifier.width(24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val iconMod = Modifier.size(18.dp).clip(RoundedCornerShape(3.dp))
                val sourceRes = when (sourceTag?.lowercase()) {
                    SongSourceStore.DOUYIN, "douyin" -> R.drawable.ic_source_douyin
                    SongSourceStore.KUAISHOU, "kuaishou" -> R.drawable.ic_source_kuaishou
                    SongSourceStore.KUGOU, "kugou" ->
                        if (kugouMusicIcon) R.drawable.ic_brand_kugou_music
                        else R.drawable.ic_brand_kugou_concept
                    "netease" -> R.drawable.ic_brand_netease
                    "qq_music", "qq", "qqmusic" -> R.drawable.ic_brand_qq
                    "qishui" -> R.drawable.ic_brand_qishui
                    else -> null
                }
                if (sourceRes != null) {
                    Image(
                        painter = painterResource(sourceRes),
                        contentDescription = null,
                        modifier = iconMod
                    )
                } else {
                    PocketTuneAppBadge(
                        appIconStyle = appIconStyle,
                        modifier = iconMod
                    )
                }
            }
            Box(
                Modifier
                    .size(52.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = interactionEnabled
                    ) {
                        if (song.id == currentSongId) onToggleCurrent() else onPlay()
                    }
            ) {
                CoverImage(
                    path = song.artworkPath,
                    // 用户 2026-11-07（甲4·任务2c 修正）：封面与「三行式歌曲」卡（潮流尝鲜、
                    // 私人专属好歌等）同大小 —— 52dp、圆角 10dp。
                    modifier = Modifier.size(52.dp),
                    corner = 10.dp,
                    placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.id),
                    thumbnail = true
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                // 用户 2026-11-07（甲4·任务2a/2b）：字体改走应用内字体管线（aospCjkFontFamily，
                // 随应用内字体设置），字号/粗细/颜色原样照搬「私人专属好歌」歌曲卡两行字规格。
                PlaylistSongTitle(song.title, song.id == currentSongId, isPlaying)
                Spacer(Modifier.height(2.dp))
                PlaylistRowSubtitle(song.artist.ifBlank { "未知歌手" }, isPinned)
            }
            // 右侧：与歌单卡同款的小箭头（点击弹出歌曲菜单）；菜单展开时真箭头淡出，
            // 由菜单里的水滴箭头接管交接。
            Box(
                Modifier
                    .size(30.dp)
                    .onGloballyPositioned {
                        menuButtonBounds.coordinates = it
                        if (menuShowing) onMenuAnchorChanged?.invoke(menuButtonBounds.resolve())
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = onMenu != null
                    ) {
                        onMenu?.invoke(menuButtonBounds.resolve())
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurface.copy(alpha = 0.34f),
                    modifier = Modifier.size(20.dp).graphicsLayer { alpha = if (menuShowing) 0f else 1f }
                )
            }
        }
    }
}

@Composable
internal fun PlaylistSongTitle(title: String, current: Boolean, playing: Boolean) {
    val style = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = aospCjkFontFamily()
    )
    val color = MaterialTheme.colorScheme.onSurface
    var overflow by remember(title) { mutableStateOf(false) }
    val showMarquee = current && overflow
    val staticAlpha by animateFloatAsState(
        if (showMarquee) 0f else 1f, tween(210), label = "playlistSongEllipsis"
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Text(
            title,
            Modifier.graphicsLayer { alpha = staticAlpha },
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { overflow = it.didOverflowWidth || (it.lineCount > 0 && it.isLineEllipsized(0)) }
        )
        AnimatedVisibility(
            visible = showMarquee,
            enter = fadeIn(tween(210)),
            exit = fadeOut(tween(210)),
            modifier = Modifier.clearAndSetSemantics {}
        ) {
            com.pocket.tune.RadioSongTitle(
                text = title,
                style = style,
                color = color,
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                alwaysActive = true,
                scrolling = current && playing,
                finishCycleOnPause = true
            )
        }
    }
}

/** 云端歌单详情的**单行**渲染（逐行 item 用，含来源图标 + 歌曲菜单箭头 + 封面点按）。 */
@Composable
private fun RemoteSongRow(
    index: Int,
    song: RemoteSong,
    rowShape: androidx.compose.ui.graphics.Shape,
    showSource: Boolean,
    kugouMusicIcon: Boolean,
    currentSongId: Long?,
    isPlaying: Boolean,
    onToggleCurrent: () -> Unit,
    onPlay: () -> Unit,
    // —— 歌曲菜单（右侧小箭头）——
    onMenu: ((Rect) -> Unit)? = null,
    menuShowing: Boolean = false,
    onMenuAnchorChanged: ((Rect) -> Unit)? = null,
    onMenuAnchorDisposed: (() -> Unit)? = null,
    // —— 音乐顺序模式（拖拽 + 摇晃）——
    isPinned: Boolean = false,
    dragEnabled: Boolean = false,
    dragHandle: Modifier = Modifier,
    dragging: Boolean = false,
    dragOffsetProvider: () -> Float = { 0f },
    wobblePhase: (() -> Float)? = null,
    wobbleAmplitude: Float = 0f,
    onReorderCardGesture: ((Boolean) -> Unit)? = null,
    backdrop: Backdrop? = null
) {
    val colors = MaterialTheme.colorScheme
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val elevated = dragging || pressed
    val elevationProgress by animateFloatAsState(
        targetValue = if (elevated && dragEnabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.754f, stiffness = 400f),
        label = "remoteSongRowElevation"
    )
    val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
    androidx.compose.runtime.DisposableEffect(dragging, menuShowing, pinnable) {
        val pinned = if (dragging || menuShowing) pinnable?.pin() else null
        onDispose { pinned?.release() }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onMenuAnchorDisposed?.invoke() }
    }
    val menuButtonBounds = remember { BoundsRef() }
    val gestureMarker = if (onReorderCardGesture != null) {
        Modifier.pointerInput(dragEnabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onReorderCardGesture?.invoke(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onReorderCardGesture?.invoke(false)
                }
            }
        }
    } else {
        Modifier
    }
    val wobbleSeed = remember(song.songId) {
        var h = song.songId.hashCode()
        h *= -1640531527
        h = h xor (h ushr 16)
        h *= -2048144781
        h = h xor (h ushr 13)
        ((h ushr 8) and 0xFFFF) / 65535f
    }
    val wobbleSpeed = 0.86f + 0.28f * ((wobbleSeed * 97.13f) % 1f)
    val wobbleStrength = 0.85f + 0.3f * ((wobbleSeed * 57.31f) % 1f)
    val interactionEnabled = !dragEnabled
    Box(
        Modifier
            .fillMaxWidth()
            .zIndex(if (elevated) 100f else 0f)
            .then(gestureMarker)
            .then(dragHandle)
            .graphicsLayer {
                translationY = dragOffsetProvider()
                val s = 1f + 0.03f * elevationProgress
                scaleX = s
                scaleY = s
                if (wobbleAmplitude > 0.001f && wobblePhase != null && !elevated) {
                    val t = wobblePhase() * wobbleSpeed + wobbleSeed
                    rotationZ = kotlin.math.sin(t * 2f * kotlin.math.PI.toFloat()) * 1.2f * wobbleAmplitude * wobbleStrength
                    translationY += kotlin.math.sin((t + 0.25f) * 2f * kotlin.math.PI.toFloat()) *
                        1.dp.toPx() * wobbleAmplitude * wobbleStrength
                }
            }
            .then(
                if (elevationProgress > 0.001f) {
                    Modifier.flClashCardShadow(
                        corner = 14.dp,
                        dark = isDarkCardTheme(MaterialTheme.colorScheme.surface),
                        elevationProgress = elevationProgress
                    )
                } else Modifier
            )
            .clip(rowShape)
            // 用户 2026-11-07（任务5a/5b）：材质切换改为随抬升进度交叉过渡 ——
            // 长按玻璃淡入、松手玻璃淡出，不再瞬间跳变；完全抬起的最终观感与
            // 原版一致（玻璃满强度、底色归零）。过渡节奏取自原抬升弹簧，略微不夸张。
            .then(
                if (elevationProgress > 0.001f && backdrop != null) {
                    Modifier
                        .background(colors.onSurface.copy(alpha = 0.045f * (1f - elevationProgress.coerceIn(0f, 1f))))
                        .graphicsLayer { alpha = elevationProgress.coerceIn(0f, 1f) }
                        .liquify(
                            shape = rowShape,
                            material = LocalGlassMaterial.current,
                            backdrop = backdrop,
                            shadow = null,
                            interaction = rememberInteractiveHighlight(),
                            dragging = true,
                            stretching = false,
                            scaleOnPress = false,
                            interactiveHighlight = false,
                            consumesDrag = false,
                            tracksConsumedDrags = false
                        )
                } else if (elevationProgress > 0.001f) {
                    Modifier.background(
                        androidx.compose.ui.graphics.lerp(
                            colors.onSurface.copy(alpha = 0.045f), colors.surface,
                            elevationProgress.coerceIn(0f, 1f))
                    )
                } else {
                    Modifier.background(colors.onSurface.copy(alpha = 0.045f))
                }
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = pressSource,
                    indication = null,
                    enabled = interactionEnabled,
                    onClick = { if (song.transientId() == currentSongId) onToggleCurrent() else onPlay() }
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 用户 2026-11-01：统一左侧来源品牌图标（无序号）
            Box(
                Modifier.width(24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val iconRes = when (song.platform) {
                    MusicPlatform.DOUYIN -> R.drawable.ic_source_douyin
                    MusicPlatform.KUAISHOU -> R.drawable.ic_source_kuaishou
                    MusicPlatform.QQ_MUSIC -> R.drawable.ic_brand_qq
                    MusicPlatform.NETEASE -> R.drawable.ic_brand_netease
                    MusicPlatform.QISHUI -> R.drawable.ic_brand_qishui
                    else -> if (kugouMusicIcon) R.drawable.ic_brand_kugou_music else R.drawable.ic_brand_kugou_concept
                }
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    // 用户 2026-11-07（甲4·任务2d）：来源小图标 16→18dp（与「我的歌单」页
                    // 来源图标行同尺寸）。
                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(3.dp))
                )
            }
            Box(
                Modifier
                    .size(52.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (song.transientId() == currentSongId) onToggleCurrent() else onPlay()
                    }
            ) {
                RemoteCover(
                    path = song.coverUrl,
                    // 用户 2026-11-07（甲4·任务2c 修正）：与「三行式歌曲」卡同大小 ——
                    // 52dp、圆角 10dp。
                    modifier = Modifier.size(52.dp),
                    corner = 10.dp,
                    placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.transientId()),
                    thumbnail = true
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                PlaylistSongTitle(song.title, song.transientId() == currentSongId, isPlaying)
                Spacer(Modifier.height(2.dp))
                PlaylistRowSubtitle(if (song.artist.isBlank()) song.album else song.artist, isPinned)
            }
            // 右侧：与本地歌曲行同款的小箭头（点击弹出歌曲菜单）；菜单展开时真箭头淡出
            Box(
                Modifier
                    .size(30.dp)
                    .onGloballyPositioned {
                        menuButtonBounds.coordinates = it
                        if (menuShowing) onMenuAnchorChanged?.invoke(menuButtonBounds.resolve())
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = onMenu != null
                    ) {
                        onMenu?.invoke(menuButtonBounds.resolve())
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurface.copy(alpha = 0.34f),
                    modifier = Modifier.size(20.dp).graphicsLayer { alpha = if (menuShowing) 0f else 1f }
                )
            }
        }
    }
}

@Composable
private fun LocalSongCard(
    songs: List<Song>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    onToggleCurrent: () -> Unit = {},
    onPlay: (List<Song>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    // 用户 2026-10-31：embedded = 融合进外层统一容器（不再自带圆角底色）。
    val outer = if (embedded) modifier
    else modifier
        .clip(RoundedCornerShape(22.dp))
        .background(colors.onSurface.copy(alpha = 0.045f))
    Box(outer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            songs.forEachIndexed { index, song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onPlay(songs, index) }
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sourceTag = remember(song.id) { resolveSongSource(context, song) }
                    // 左侧：来源图标
                    Box(
                        Modifier.width(24.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Image(
                            painter = painterResource(
                                when (sourceTag?.lowercase()) {
                                    SongSourceStore.DOUYIN, "douyin" -> R.drawable.ic_source_douyin
                                    SongSourceStore.KUAISHOU, "kuaishou" -> R.drawable.ic_source_kuaishou
                                    SongSourceStore.KUGOU, "kugou" -> R.drawable.ic_brand_kugou_concept
                                    "netease" -> R.drawable.ic_brand_netease
                                    "qq_music", "qq", "qqmusic" -> R.drawable.ic_brand_qq
                                    "qishui" -> R.drawable.ic_brand_qishui
                                    else -> R.drawable.ic_app_pockettune
                                }
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    // 封面
                    Box(
                        Modifier
                            .size(42.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (song.id == currentSongId) onToggleCurrent()
                                else onPlay(songs, index)
                            }
                    ) {
                        CoverImage(
                            path = song.artworkPath,
                            modifier = Modifier.size(42.dp),
                            corner = 11.dp,
                            placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.id)
                        )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                        Text(
                            text = song.title,
                            fontFamily = FontFamily.Default,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song.artist.ifBlank { "未知歌手" },
                            fontFamily = FontFamily.Default,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // 右侧：播放按钮
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onPlay(songs, index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            RoundedPlayArrow,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                }
            }
        }
    }
}

@Composable
private fun PlaylistRowSubtitle(label: String, isPinned: Boolean) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val textSize = 11.sp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f, fill = false),
            fontFamily = aospCjkFontFamily(),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = textSize),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AnimatedVisibility(
            visible = isPinned,
            enter = fadeIn(tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(240, easing = FastOutSlowInEasing))
        ) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = "已置顶",
                tint = color,
                modifier = Modifier.padding(start = 3.dp).size(with(LocalDensity.current) { textSize.toDp() })
            )
        }
    }
}

private sealed interface PlaylistSubtitleIcon {
    data class Res(@androidx.annotation.DrawableRes val resId: Int) : PlaylistSubtitleIcon
    data object CurrentApp : PlaylistSubtitleIcon
}

private fun subtitleIconForSourceTag(tag: String?, kugouMusicIcon: Boolean): PlaylistSubtitleIcon =
    when (tag?.lowercase()) {
        SongSourceStore.DOUYIN, "douyin" -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_douyin)
        SongSourceStore.KUAISHOU, "kuaishou" -> PlaylistSubtitleIcon.Res(R.drawable.ic_source_kuaishou)
        SongSourceStore.KUGOU, "kugou" -> PlaylistSubtitleIcon.Res(
            if (kugouMusicIcon) R.drawable.ic_brand_kugou_music else R.drawable.ic_brand_kugou_concept
        )
        "netease" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_netease)
        "qq_music", "qq", "qqmusic" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qq)
        "qishui" -> PlaylistSubtitleIcon.Res(R.drawable.ic_brand_qishui)
        else -> PlaylistSubtitleIcon.CurrentApp
    }

@Composable
private fun PocketTuneAppBadge(
    appIconStyle: String,
    modifier: Modifier = Modifier
) {
    if (com.pocket.tune.data.AppIconManager.normalize(appIconStyle) ==
        com.pocket.tune.data.AppIconManager.ICON_STYLE_LIGHT
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_pockettune),
            contentDescription = null,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .background(Color(0xFF100F14))
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.5f
                        scaleY = 1.5f
                    }
            )
        }
    }
}

@Composable
private fun PlaylistCardSubtitle(
    owner: com.pocket.tune.ui.profile.AccountProfile?,
    songCount: String,
    isPinned: Boolean,
    icons: List<PlaylistSubtitleIcon> = emptyList(),
    appIconStyle: String = com.pocket.tune.data.AppIconManager.ICON_STYLE_DARK
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontFamily = aospCjkFontFamily())
    val density = LocalDensity.current
    val label = if (owner != null) {
        stringResource(R.string.cloud_playlist_owner_count, owner.nickname, songCount)
    } else {
        songCount
    }
    // Keep the song count readable even when a long nickname needs to scroll.
    val countSuffix = if (owner != null) {
        stringResource(R.string.cloud_playlist_owner_count, "", songCount)
    } else {
        songCount
    }
    val measurer = rememberTextMeasurer()
    val labelWidth = remember(measurer, label, style) {
        measurer.measure(AnnotatedString(label), style, softWrap = false, maxLines = 1).size.width
    }
    val countWidth = remember(measurer, countSuffix, style) {
        measurer.measure(AnnotatedString(countSuffix), style, softWrap = false, maxLines = 1).size.width
    }
    val effectiveIcons = if (icons.isNotEmpty()) {
        icons
    } else {
        listOfNotNull(owner?.platform?.brandIconRes?.let { PlaylistSubtitleIcon.Res(it) })
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (effectiveIcons.isNotEmpty()) {
            effectiveIcons.forEachIndexed { idx, icon ->
                if (idx > 0) Spacer(Modifier.width(3.dp))
                val iconMod = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp))
                when (icon) {
                    is PlaylistSubtitleIcon.Res -> Image(
                        painter = painterResource(icon.resId),
                        contentDescription = null,
                        modifier = iconMod
                    )
                    PlaylistSubtitleIcon.CurrentApp -> PocketTuneAppBadge(
                        appIconStyle = appIconStyle,
                        modifier = iconMod
                    )
                }
            }
            Spacer(Modifier.width(5.dp))
        }
        if (owner == null) {
            AnimatedContent(
                targetState = songCount,
                modifier = Modifier.weight(1f, fill = false),
                transitionSpec = {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                },
                label = "playlistCardSongCount"
            ) { animatedCount ->
                Text(animatedCount, style = style, color = color, maxLines = 1, softWrap = false)
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                val available = constraints.maxWidth
                val nicknameWidth = available - countWidth
                if (labelWidth <= available) {
                    AnimatedContent(
                        targetState = label,
                        transitionSpec = {
                            fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(180, easing = FastOutSlowInEasing))
                        },
                        label = "cloudPlaylistOwnerCount"
                    ) { animatedLabel ->
                        Text(animatedLabel, style = style, color = color, maxLines = 1, softWrap = false)
                    }
                } else if (nicknameWidth >= with(density) { 32.dp.roundToPx() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScrollingNameLine(
                            text = owner.nickname, style = style, color = color,
                            viewport = with(density) { nicknameWidth.toDp() },
                            contentAlignment = Alignment.CenterStart, textAlign = TextAlign.Start,
                            keepFadesInside = true
                        )
                        AnimatedContent(
                            targetState = countSuffix,
                            transitionSpec = {
                                fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(180, easing = FastOutSlowInEasing))
                            },
                            label = "cloudPlaylistCountSuffix"
                        ) { animatedSuffix ->
                            Text(animatedSuffix, style = style, color = color, maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    ScrollingNameLine(
                        text = label, style = style, color = color, viewport = maxWidth,
                        contentAlignment = Alignment.CenterStart, textAlign = TextAlign.Start,
                        keepFadesInside = true
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = isPinned,
            enter = fadeIn(tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(240, easing = FastOutSlowInEasing))
        ) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = "已置顶",
                tint = color,
                modifier = Modifier.padding(start = 3.dp).size(with(density) { 10.sp.toDp() })
            )
        }
    }
}

private val PlaylistCardShape = RoundedCornerShape(22.dp)

private class BoundsRef(
    var coordinates: androidx.compose.ui.layout.LayoutCoordinates? = null,
    var lastRect: Rect = Rect.Zero
) {
    fun resolve(): Rect {
        val c = coordinates
        if (c != null && c.isAttached) {
            lastRect = Rect(
                c.positionInRoot(),
                androidx.compose.ui.geometry.Size(c.size.width.toFloat(), c.size.height.toFloat())
            )
        }
        return lastRect
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CloudPlaylistGlassCard(
    playlist: RemotePlaylist?,
    owner: com.pocket.tune.ui.profile.AccountProfile? = null,
    subtitleIcons: List<PlaylistSubtitleIcon> = emptyList(),
    appIconStyle: String = com.pocket.tune.data.AppIconManager.ICON_STYLE_DARK,
    /** 用户 2026-10-31：是否处于置顶态（数量文字后显示小图钉）。 */
    isPinned: Boolean = false,
    backdrop: Backdrop?,
    dragging: Boolean = false,
    selected: Boolean = false,
    selectMode: Boolean = false,
    dragOffsetProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    /** 用户 2026-10-25：拖动排序只在「歌单顺序」模式开启；平时长按呼出菜单。 */
    dragEnabled: Boolean = false,
    /** 用户 2026-10-31（第二轮）：Initial 打标回调 —— 根拦截层据此放行歌单卡上的手势。 */
    onReorderCardGesture: ((Boolean) -> Unit)? = null,
    onLongPressMenu: ((Rect) -> Unit)? = null,
    menuShowing: Boolean = false,
    /** 用户 2026-11-04：菜单展开期间按钮位置逐帧回传宿主（列表滚动/横滑换页时菜单跟走）。 */
    onMenuAnchorChanged: ((Rect) -> Unit)? = null,
    /** 用户 2026-11-04：卡片被列表回收（滚出视口/分区收起）时通知宿主，宿主据此收起菜单。 */
    onMenuAnchorDisposed: (() -> Unit)? = null,
    /** 用户 2026-10-31：0..1 的摇晃相位时钟（各卡片按种子错开相位）。 */
    wobblePhase: (() -> Float)? = null,
    wobbleAmplitude: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val elevated = dragging || pressed || selected
    val elevationProgress by animateFloatAsState(
        targetValue = if (elevated && onClick != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.754f, stiffness = 400f),
        label = "cloudCardElevation"
    )
    val menuButtonBounds = remember { BoundsRef() }
    // 用户 2026-11-04：卡片随列表滚出视口被 LazyColumn 回收时，若它的菜单还开着，
    // 通知宿主收起 —— 菜单本体此时已跟随卡片滑出屏幕，这里只补收尾信号。
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onMenuAnchorDisposed?.invoke() }
    }
    val approxCardWidthDp = (LocalConfiguration.current.screenWidthDp.dp - 40.dp).coerceAtLeast(240.dp)
    // 用户 2026-10-31（第二轮）：摇晃随机化。上一版直接拿 playlistId 的 hashCode 取模，
    // 但 local:1 / local:2 / cloud:...:N 这种连续 id 的 hashCode 只差 1 —— 相位是「连号」
    // 的，看上去仍然整齐划一（用户实测反馈）。现在做一轮雪崩混合（乘大质数 + 位移反馈），
    // 相邻 id 的相位彻底散开；再由同一种子派生逐卡速度 0.86..1.14 与幅度 0.85..1.15，
    // 每张卡在自己的节奏上独立摇摆、渐渐错开又合上，不再有任何两张同拍。
    val wobbleSeed = remember(playlist?.playlistId) {
        var h = (playlist?.playlistId ?: "").hashCode()
        h *= -1640531527 // 0x9E3779B9（黄金比例常数）的有符号形式
        h = h xor (h ushr 16)
        h *= -2048144781 // 0x85EBCA6B 的有符号形式
        h = h xor (h ushr 13)
        ((h ushr 8) and 0xFFFF) / 65535f
    }
    val wobbleSpeed = 0.86f + 0.28f * ((wobbleSeed * 97.13f) % 1f)
    val wobbleStrength = 0.85f + 0.3f * ((wobbleSeed * 57.31f) % 1f)
    // 用户 2026-10-31（第二轮）：排序模式下，卡片在 Initial 阶段向宿主根拦截层打标
    // 「当前手势始于歌单卡」—— 根层抬起时标记为真就完全放行（长按拖动 / 无动作点击），
    // 为假才吞掉点击退出排序。Initial 派发父先子后：根层做抬起判定时标记必已置位，
    // 清除发生在根层判定之后的同一帧，无竞态；本观察器不消费任何事件，零干扰。
    // 打标只依赖回调是否在场（电台切换模式 dragEnabled=false 但也要打标豁免）。
    val cardGestureMarker = if (onReorderCardGesture != null) {
        Modifier.pointerInput(dragEnabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onReorderCardGesture?.invoke(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    onReorderCardGesture?.invoke(false)
                }
            }
        }
    } else {
        Modifier
    }
    // 外层 Box 专职负责触控手势锚定（其物理坐标绝不随 translationY 平移，杜绝向下拖拽时坐标系相反位移抵消问题）
    Box(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            // This Box is the LazyColumn item's root. Raising only its inner child leaves
            // the whole item behind later list items while it is dragged across them.
            .zIndex(if (elevated) 100f else 0f)
            .then(cardGestureMarker)
    ) {
        // 内层 Box 专职负责平移动画、阴影与升层视觉呈现
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f + 0.03f * elevationProgress
                    scaleX = s
                    scaleY = s
                    translationY = dragOffsetProvider()
                    // 用户 2026-10-25：排序模式下的轻微摇晃。
                    // 用户 2026-10-31：相位按卡片种子错开（不再同步）；倾斜之外叠加 1dp
                    // 的极轻微上下浮动，与旋转错开四分之一周期，观感是「漂浮」而不是
                    // 「平移抖动」。振幅仍乘全局 wobbleAmplitude，随模式开关平滑淡入淡出。
                    if (wobbleAmplitude > 0.001f && wobblePhase != null) {
                        val t = wobblePhase!!() * wobbleSpeed + wobbleSeed
                        rotationZ = sin(t * 2f * PI.toFloat()) * 1.2f * wobbleAmplitude * wobbleStrength
                        translationY += sin((t + 0.25f) * 2f * PI.toFloat()) *
                            1.dp.toPx() * wobbleAmplitude * wobbleStrength
                    }
                }
                .then(
                    if (elevationProgress > 0.001f) {
                        Modifier.flClashCardShadow(
                            corner = 22.dp,
                            dark = isDarkCardTheme(MaterialTheme.colorScheme.surface),
                            elevationProgress = elevationProgress
                        )
                    } else Modifier
                )
        ) {
        GlassPanel(
            backdrop = backdrop,
            shape = PlaylistCardShape,
            modifier = Modifier.fillMaxSize(),
            interactionSource = pressSource,
            onClick = onClick
        ) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (playlist != null) {
                    // 用户 2026-10-31：封面统一一套代码 —— 无图走与本地歌单同款占位。
                    if (playlist.coverUrl.isNullOrBlank()) {
                        CoverImage(
                            path = null,
                            modifier = Modifier.size(48.dp),
                            corner = 14.dp,
                            placeholderVariant = 0,
                            thumbnail = true
                        )
                    } else {
                        RemoteCover(
                            path = playlist.coverUrl,
                            modifier = Modifier.size(48.dp),
                            corner = 14.dp,
                            thumbnail = true
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        val titleEndPadding = if (!selectMode && onLongPressMenu != null) {
                            (approxCardWidthDp * 0.28f - 20.dp).coerceAtLeast(0.dp)
                        } else 0.dp
                        Text(
                            text = playlist.name,
                            modifier = Modifier.padding(end = titleEndPadding + 4.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = aospCjkFontFamily()
                        )
                        Spacer(Modifier.height(2.dp))
                        PlaylistCardSubtitle(
                            owner = owner,
                            songCount = stringResource(R.string.home_song_count, playlist.songCount),
                            isPinned = isPinned,
                            icons = subtitleIcons,
                            appIconStyle = appIconStyle
                        )
                    }
                    if (selectMode) SelectionCheck(visible = selected) else if (onLongPressMenu != null) {
                        Spacer(Modifier.width(20.dp))
                    } else Icon(Icons.Default.ChevronRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f), modifier = Modifier.size(20.dp))
                } else {
                    CoverImage(
                        path = null,
                        modifier = Modifier.size(48.dp),
                        corner = 14.dp,
                        placeholderVariant = 0
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            text = " ",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = " ",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            maxLines = 1
                        )
                    }
                }
            }
            if (playlist != null && !selectMode && onLongPressMenu != null) {
                // Overlay the menu's touch target so only the visible chevron uses row width.
                Box(
                    Modifier.align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .fillMaxWidth(0.28f)
                        .fillMaxHeight()
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onLongPressMenu(menuButtonBounds.resolve()) },
                            onLongClick = { onLongPressMenu(menuButtonBounds.resolve()) }
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        Modifier.width(64.dp).height(40.dp).onGloballyPositioned {
                            menuButtonBounds.coordinates = it
                            if (menuShowing) onMenuAnchorChanged?.invoke(menuButtonBounds.resolve())
                        },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(
                            Icons.Default.ChevronRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f),
                            modifier = Modifier.size(20.dp).graphicsLayer { alpha = if (menuShowing) 0f else 1f }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun GlassPanel(
    backdrop: Backdrop?,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    allowDrag: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val clickModifier = if (onClick != null && onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }
    val press = rememberInteractiveHighlight()
    Box(
        modifier
            .liquify(
                shape = shape,
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                shadow = null,
                // 按压回弹必须有 interaction 才有了 touch 对象（liquify 只在
                // dragging/interactiveHighlight 为真时才创建它）。用户 2026-10-23 要求
                // 「按压 + 拖动」都要回来，所以 dragging 重新打开；consumesDrag = false
                // 保证它只做凝胶形变，不抢列表的纵向滚动。
                interaction = press,
                dragging = allowDrag,
                stretching = false,
                scaleOnPress = true,
                // 用户 2026-10-23：列表里的玻璃卡（全部音乐…）按压时
                // 出现「泛光」，他明确说这套效果从没要求过。interactiveHighlight
                // 关掉只停掉指尖下的光斑绘制，手势仍由 gestureModifier 提供，
                // 所以按压回弹和凝胶拖动都还在。
                interactiveHighlight = false,
                consumesDrag = allowDrag,
                tracksConsumedDrags = false
            )
            .then(clickModifier),
        content = content
    )
}

@Composable
private fun SelectionCheck(visible: Boolean, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(170),
        label = "selectionCheck"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.7f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "selectionCheckScale"
    )
    Box(
        modifier
            .size(24.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            // 中性深色底，只为了在浅色封面上让勾看得见（不用主题色、不用浅色底）。
            .background(Color.Black.copy(alpha = 0.42f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp)
        )
    }
}

/** 小号"播放全部"胶囊，材质随主题，不用玻璃节点，避免卡内再套一层折射。 */
@Composable
private fun PlayPill(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            RoundedPlayArrow,
            null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            fontFamily = aospCjkFontFamily(),
            maxLines = 1
        )
    }
}

@Composable
private fun MiniSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    /** 用户 2026-10-24：标题右边那颗「>」，频道推荐用它打开频道广场。 */
    onMore: (() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.SemiBold,
            fontFamily = aospCjkFontFamily(),
            maxLines = 1
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
        if (onMore != null) {
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onMore() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "更多",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 歌单同步状态：加载中转小圈，失败显示「同步失败」并在 2.5 秒后自己淡出。
 * 用户 2026-10-23：这句提示不能独占一个列表项，否则下面的「全部音乐」会被顶下去。
 */
@Composable
private fun PlaylistSyncHint(loading: Boolean, errorTick: Long) {
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(errorTick) {
        if (errorTick == 0L) return@LaunchedEffect
        failed = true
        delay(2500)
        failed = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (loading || failed) 1f else 0f,
        animationSpec = tween(180),
        label = "playlistSyncHintAlpha"
    )
    if (alpha > 0.01f) {
        Row(
            Modifier.graphicsLayer { this.alpha = alpha },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    strokeWidth = 1.4.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.cloud_sync_failed),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptyCard(backdrop: Backdrop?, title: String, subtitle: String) {
    GlassPanel(
        backdrop = backdrop,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        allowDrag = true,
        onClick = null
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Outlined.MusicNote,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                fontWeight = FontWeight.Medium,
                fontFamily = aospCjkFontFamily(),
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = aospCjkFontFamily(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 本地推荐排序（接口接入后由平台推荐替换）
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 没有网络数据时的本地"今日推荐"：按播放次数、收藏、最近播放打分，再按当天日期
 * 做一次稳定轮换 —— 同一天顺序不变，第二天换一批，但不会每帧重排。
 */
private fun buildDailyMix(songs: List<Song>): List<Song> {
    if (songs.isEmpty()) return emptyList()
    val daySeed = (System.currentTimeMillis() / 86_400_000L).toInt()
    val scored = songs.sortedByDescending { song ->
        song.playCount * 3f +
            (if (song.favorite) 4f else 0f) +
            ((song.lastPlayedAt ?: 0L) / 86_400_000L).toFloat().coerceAtMost(12f)
    }
    // 打分决定"优先入池"，再按日期种子打散：同一天顺序稳定，隔天换一批。
    return scored.take(30).shuffled(Random(daySeed))
}


private val DefaultRecommendCollections = listOf(
    RecommendCollectionItem("daily", "云端每日推荐", "每日 6:00 准时更新", "今日专属", listOf(Color(0xFF6B26FF), Color(0xFF4300B5)), "✨"),
    RecommendCollectionItem("private_fm", "私人专属好歌", "深度雷达 · 猜你喜欢", "心动推荐", listOf(Color(0xFFFF3366), Color(0xFFFF6536)), "❤️"),
    RecommendCollectionItem("niche", "小众宝藏佳作", "独立音乐与冷门宝藏", "独家挖掘", listOf(Color(0xFF00B09B), Color(0xFF96C93D)), "🪐"),
    RecommendCollectionItem("pure", "纯音乐专区", "沉浸专注 · 晚安疗愈", "治愈纯音", listOf(Color(0xFF136A8A), Color(0xFF267871)), "🎵"),
    RecommendCollectionItem("trend", "潮流尝鲜", "全网热播爆款首发", "新歌飙升", listOf(Color(0xFFFF512F), Color(0xFFDD2476)), "🔥"),
    RecommendCollectionItem("free", "免费畅听", "精选高分好评曲目", "随心畅听", listOf(Color(0xFF4776E6), Color(0xFF8E54E9)), "🎧")
)

private data class RecommendCollectionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val gradient: List<Color>,
    val emoji: String
)

@Composable
private fun RecommendSquareCard(
    item: RecommendCollectionItem,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = item.gradient.map { it.copy(alpha = 0.36f) }
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(14.dp)
    ) {
        // 顶部行：Tag + Emoji
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.tag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    fontFamily = aospCjkFontFamily()
                )
            }
            Text(
                text = item.emoji,
                fontSize = 20.sp
            )
        }

        // 底部：标题与副标题
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = aospCjkFontFamily()
            )
        }
    }
}

/**
 * 专区转场面板（用户 2026-10-24）：点「云端每日推荐 / 纯音乐专区 / 曲风盲盒」时，
 * 页面整体淡出，这块从淡化带方向滑下来、淡入；退出时反向淡出，发现页的滚动位置不变。
 */

/**
 * 二级页「三列式歌曲墙」：云端每日推荐 / 纯音乐专区 / 频道 / 曲风 / 歌单共用。
 *
 * 用户 2026-10-24 定稿：进来时这一层跟发现页的 pageAlpha 同一拍淡入；退出时只淡出这一层，
 * 下面的发现页、标题、毛玻璃卡、封面都不动，滚动位置也留在原处（不再 scrollToItem(0)）。
 */
@Composable
private fun CollectionPane(
    title: String,
    subtitle: String,
    loading: Boolean,
    songs: List<RemoteSong>,
    alpha: Float,
    topInset: Dp,
    startInset: Dp,
    endInset: Dp,
    backdrop: Backdrop?,
    onBack: () -> Unit,
    onPlay: (List<RemoteSong>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = startInset, end = endInset, top = topInset, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.75f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (songs.isNotEmpty()) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPlay(songs, 0) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        RoundedPlayArrow,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "全部播放",
                        fontSize = 12.sp,
                        color = colors.primary,
                        fontFamily = aospCjkFontFamily()
                    )
                }
            }
        }
        if (loading && songs.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else if (songs.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "暂时没有拿到曲目",
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    fontFamily = aospCjkFontFamily()
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = startInset,
                    end = endInset,
                    top = 8.dp,
                    bottom = 120.dp
                )
            ) {
                val rows = songs.chunked(3)
                itemsIndexed(rows) { _, row ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEachIndexed { columnIndex, song ->
                            val globalIndex = (songs.indexOf(song)).coerceAtLeast(0)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onPlay(songs, globalIndex) }
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surface.copy(alpha = 0.45f))
                                ) {
                                    RemoteCover(
                                        path = song.coverUrl,
                                        fadeWhenReady = true,
                                        modifier = Modifier.fillMaxSize(),
                                        corner = 14.dp
                                    )
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 12.5.sp,
                                    color = colors.onSurface,
                                    fontFamily = FontFamily.Default,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist.ifBlank { "未知歌手" },
                                    fontSize = 10.5.sp,
                                    color = colors.onSurfaceVariant,
                                    fontFamily = FontFamily.Default,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverFocusPanel(
    focus: CloudHomeState.DiscoverFocus,
    alpha: Float,
    onClose: () -> Unit,
    onPlay: (List<RemoteSong>, Int) -> Unit,
    onOpenTag: (KugouDataService.KugouStyleTag) -> Unit
) {
    val density = LocalDensity.current
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(6f)
            .graphicsLayer {
                this.alpha = alpha
                translationY = (1f - alpha) * with(density) { (-28).dp.toPx() }
            }
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.ArrowBack,
                        contentDescription = "返回",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = focus.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = aospCjkFontFamily()
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(34.dp))
            }

            when {
                focus.loading -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 80.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }

                focus.kind == "tags" -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    items(focus.tags, key = { it.id }) { tag ->
                        Column(
                            Modifier.clickable { onOpenTag(tag) }
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.6f)
                                    .clip(RoundedCornerShape(16.dp))
                            ) {
                                RemoteCover(
                                    path = tag.cover.ifBlank { null },
                                    fadeWhenReady = true,
                                    modifier = Modifier.fillMaxSize(),
                                    corner = 16.dp,
                                    contentDescription = tag.name
                                )
                            }
                            Text(
                                text = tag.name,
                                modifier = Modifier.padding(top = 6.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = aospCjkFontFamily()
                            )
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(focus.songs) { index, song ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPlay(focus.songs, index) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteCover(
                                path = song.coverUrl,
                                fadeWhenReady = true,
                                modifier = Modifier.size(52.dp),
                                corner = 12.dp,
                                contentDescription = song.title
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Default,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Default,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class HomePlaylistEntry(
    val key: String,
    val local: PlaylistWithCount? = null,
    val remote: RemotePlaylist? = null
)


/**
 * 分区表头（用户 2026-10-31）：标题 + 横向箭头；点一下箭头转成朝下、展开分区列表。
 * 参照 KA Music「我的页面」的可收缩歌单分组。
 */
@Composable
private fun ZoneHeader(
    title: String,
    expanded: Boolean,
    onGestureMark: ((Boolean) -> Unit)? = null,
    onToggle: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(zoneAnimationDuration(0), easing = ZoneAnimationEasing),
        label = "zoneChevron"
    )
    val latestGestureMark by rememberUpdatedState(onGestureMark)
    val gestureMarker = if (onGestureMark != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                latestGestureMark?.invoke(true)
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    latestGestureMark?.invoke(false)
                }
            }
        }
    } else {
        Modifier
    }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .wrapContentWidth()
                .clip(RoundedCornerShape(12.dp))
                .then(gestureMarker)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle
                )
                .padding(start = 4.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = aospCjkFontFamily()
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        rotationZ = chevronRotation
                    }
            )
        }
    }
}
