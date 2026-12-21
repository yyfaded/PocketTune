package com.pocket.tune.ui.player

import com.pocket.tune.ui.player.styles.referenceSeekGestures

import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlin.math.atanh
import kotlin.math.roundToInt
import kotlin.math.tanh
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.VideoSize
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import com.kyant.shapes.Capsule
import com.pocket.tune.R
import com.pocket.tune.SequentialIcon
import com.pocket.tune.ShuffleIcon
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayMode
import com.pocket.tune.player.PlaybackOrderBus
import com.pocket.tune.player.PlayerState
import com.pocket.tune.player.QueueCover
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.components.rememberCoverAccentColor
import com.pocket.tune.ui.player.styles.StylePageBackground
import com.pocket.tune.ui.theme.aospCjkFontFamily

/**
 * 竖屏视频播放器样式（2026-10-22 新增，第二种播放器样式）。
 *
 * 布局（自上而下）：顶栏（收起 / 三点菜单）→ 视频窗口（中间偏上，无视频时显示封面）
 * → 歌名+作者（窗口左下角叠字）→ 进度条 → 暂停键（左侧模式键）。
 *
 * 手势：**上下滑动切歌**（拖动超过 [VideoSwipeSwitchPx] 才触发，避免误触）。
 * 控制项按用户要求只留三样：暂停、循环（点它弹出播放列表）、进度条。
 */
private fun resolveCoverAspect(artworkPath: String?): Float? {
    if (artworkPath.isNullOrBlank()) return null
    return runCatching {
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(artworkPath, options)
        if (options.outWidth > 0 && options.outHeight > 0) {
            options.outWidth.toFloat() / options.outHeight.toFloat()
        } else null
    }.getOrNull()
}

/**
 * 2026-11-07（丙2 任务2）：从本地视频文件量「显示方向」的宽高比 —— 与 LinkImporter
 * 落盘时的算法一致（竖拍手机视频常带 90/270 旋转元数据，比例必须按显示方向换算）。
 * 用于给没有 VideoAspectStore 记录的旧导入条目补量；拿不到（纯音频/异常）返回 null。
 */
private fun readLocalVideoDisplayAspect(path: String): Float? = runCatching {
    val retriever = android.media.MediaMetadataRetriever()
    try {
        retriever.setDataSource(path)
        val w = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: return@runCatching null
        val h = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: return@runCatching null
        if (w <= 0 || h <= 0) return@runCatching null
        val rotation = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        val (dw, dh) = if (rotation == 90 || rotation == 270) h to w else w to h
        if (dw <= 0 || dh <= 0) null else dw.toFloat() / dh.toFloat()
    } finally {
        runCatching { retriever.release() }
    }
}.getOrNull()

@Composable
internal fun VideoPlayerScreen(
    backgroundBackdrop: com.hakim.liquify.backdrops.LayerBackdrop,
    state: PlayerState,
    videoSize: VideoSize?,
    appearance: AppAppearanceSettings,
    defaultCoverVariant: Int,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onCycleMode: () -> Unit,
    // 播放列表点歌（用户主动点播 → 照常播放）。
    onPlaySong: (Long) -> Unit,
    // 2026-11-07：上下滑动落位切歌（切歌手势）。与 [onPlaySong] 的区别：暂停状态下
    // 只换歌、绝不自动起播，保持用户原本的播放/暂停状态。
    onSwitchToSong: (Long) -> Unit,
    onAttachVideo: (TextureView?) -> Unit,
    // 用户 2026-10-31（本轮）：进「播放器样式」页时的内容淡出度（1 = 正常，0 = 全隐藏）。
    // 只作用于每页的控件内容；每页自己的渐变底色（背景）不参与淡出，样式页透出的是它。
    contentAlpha: Float = 1f,
    // 2026-11-05：顶栏中间那枚「当前模块」胶囊要的数据（与经典页同一套文案规则）。
    playlistName: String? = null,
    queueTitle: String? = null,
    // 2026-11-05 四改：进出播放页的淡入淡出完全照搬经典页 —— 用的是 MainActivity
    // 统一时间线驱动的 entranceProgress（0 → 1，420ms），而不是恒为 1f 的 transitionProgress。
    // 之前接错了变量，所以视频样式进出一直是「啪」地一下出现 / 消失（用户反复反馈）。
    entranceProgress: Float = 1f,
    backgroundProgress: Float = 1f,
    isClosing: Boolean = false,
    swipeOffsetFraction: Float = 0f,
    previewOnly: Boolean = false,
    backgroundPaused: Boolean = false,
    songSwitchFailure: kotlinx.coroutines.flow.StateFlow<com.pocket.tune.player.MusicPlayer.SongSwitchFailure?>? = null
) {
    val colors = MaterialTheme.colorScheme

    var showPlaylist by remember { mutableStateOf(false) }
    // 2026-11-05：背景从纯白渐变换成流光四档（与竖屏样式页同一套 StylePageBackground，
    // 跟随「外观」里播放器背景的选择：静止/精致 0 · 苹果流光 1 · 绚丽流光 2）。
    // 底色不再是主题浅底而是封面暗调 —— 控件墨色改用竖屏样式页同一套判断
    // （标准卡片材质 + 浅目录 = 深墨，其余 = 白），之前那套"主题浅底深墨"的规则作废。
    val controlContentColor = com.pocket.tune.ui.player.styles.stylePageContentColor()

    // 列表按当前播放模式重排（顺序/倒序/随机都以播放器里的真实顺序为准，
    // 数据来自 MusicService.rebuildOrder 之后 publishPlaybackSequence 的那一份）。
    val orderedQueue = rememberOrderedQueue(state.queueCovers, state.mode)


    val queue = orderedQueue
    val currentId = state.songId
    // 当前页跟着播放器走；手指上下滑时只动 pager，落位之后才真正切歌。
    // -1 = 当前这首还没进队列（切歌瞬间、队列还没回写）。这种情况绝不能当成第 0 页：
    // 否则 pager 会先跳到 0，落位后又反过来点播 queue[0]（"打开视频页莫名其妙换歌"）。
    val currentIndexInQueue = queue.indexOfFirst { it.songId == currentId }
    val currentIndex = currentIndexInQueue.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = currentIndex) {
        queue.size.coerceAtLeast(1)
    }

    // 播过的歌记住画面比例：下一页还在屏幕下面的时候，窗口就已经按它的真实比例摆好。
    val aspectCache = remember { mutableStateMapOf<Long, Float>() }
    // 2026-11-07（丙3 任务3）：「滑走滑回接着放」方案（定格帧 + videoSeen 封面抑制 +
    // 服务端按歌记位置）整体作废 —— 滑回来该曲从头开始，窗口回到初始封面，
    // 不存在「先归零又跳回原进度」的中间态。相关机制全部撤除。
    LaunchedEffect(currentId, videoSize) {
        val size = videoSize ?: return@LaunchedEffect
        if (currentId != null && size.width > 0 && size.height > 0) {
            aspectCache[currentId] = size.width.toFloat() / size.height.toFloat()
        }
    }
    // 2026-11-07 用户（视频窗口比例预解析）：链接导入阶段已把抖音/快手等外链视频的
    // 真实宽高比落盘（VideoAspectStore），队列就绪时整批读入。
    // 2026-11-07（任务1 彻修）：预解析原来挂在 LaunchedEffect(queue) 里，比第一帧组合
    // 晚一拍；而且下面 knownAspect 的封面比例兜底还会抢先往 aspectCache 写封面比例，
    // 把「缓存还没有」的判断挡掉，预解析被永久跳过 —— 窗口于是先按封面比例摆、落位
    // 拿到 videoSize 才「啪」地跳成真实比例。改成 remember(queue) 同步读入：首帧组合
    // 之前就绪；查询时也排在 aspectCache 之前，封面兜底毒化不了它。
    val aspectPrefillContext = androidx.compose.ui.platform.LocalContext.current
    val storedAspects = remember(queue, previewOnly, if (previewOnly) currentId else null) {
        val m = HashMap<Long, Float>()
        val items = if (previewOnly) queue.filter { it.songId == currentId } else queue
        for (item in items) {
            com.pocket.tune.extract.VideoAspectStore.aspectOf(aspectPrefillContext, item.songId)
                ?.takeIf { it.isFinite() && it > 0f }
                ?.let { m[item.songId] = it }
        }
        m
    }
    // 2026-11-07（丙2 任务2 · 进场比例根除）：「进场先错后跳」的真正根因 —— 旧版链接
    // 导入的歌在 VideoAspectStore 里没有记录（预解析 2026-11-07 才上线），首帧只能按
    // 封面比例摆，等 videoSize 回报才跳成真实比例。而视频文件导入时就已落盘
    // （Song.audioPath），这里在队列就绪后对缺记录的条目用 MediaMetadataRetriever 从
    // 本地文件补量真实显示宽高比：写回 VideoAspectStore 永久生效（之后每次进场首帧
    // 即正确），并即时写进 aspectCache 让本次进场窗口在 videoSize 到达前就归位。
    // 每首歌每次会话只探一次（纯音频量不出视频轨，避免反复白读文件）。
    val aspectProbeAttempted = remember { mutableSetOf<Long>() }
    LaunchedEffect(queue) {
        if (previewOnly) return@LaunchedEffect
        val app = aspectPrefillContext.applicationContext as? com.pocket.tune.PocketTuneApp
            ?: return@LaunchedEffect
        val missing = queue.map { it.songId }.distinct()
            .filter { storedAspects[it] == null && aspectProbeAttempted.add(it) }
        if (missing.isEmpty()) return@LaunchedEffect
        val repo = app.repository
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            for (songId in missing) {
                val song = repo.getSong(songId) ?: continue
                val path = song.audioPath
                if (path.isNullOrBlank() || !path.startsWith("/")) continue
                val aspect = readLocalVideoDisplayAspect(path) ?: continue
                com.pocket.tune.extract.VideoAspectStore.save(aspectPrefillContext, songId, aspect)
                aspectCache[songId] = aspect
            }
        }
    }

    // 2026-11-07（切歌控件 0.5 秒停顿根因之一）：落位页发出切歌命令到播放器回写
    // songId 之间有一个短暂窗口，此时 currentIndex 还停在旧歌 —— 旧版下面的
    // 「外部换歌对齐」效应会在这个窗口里把 pager 拉回旧页，等 songId 到达又跳回新页，
    // 表现就是滑到下一首后约 0.5 秒的回弹停顿。这里记下「用户刚切到哪首」，
    // 对齐效应见到 pending 命中当前落位页就直接跳过。
    var pendingSwitchSongId by remember { mutableStateOf<Long?>(null) }
    var pendingFailureSeq by remember { mutableLongStateOf(0L) }
    val liveQueue = rememberUpdatedState(queue)
    val liveSongId = rememberUpdatedState(currentId)
    val liveCurrentInQueue = rememberUpdatedState(currentIndexInQueue >= 0)
    val livePendingSwitch = rememberUpdatedState(pendingSwitchSongId)

    LaunchedEffect(currentId) {
        if (pendingSwitchSongId != null && currentId == pendingSwitchSongId) {
            pendingSwitchSongId = null
        }
    }
    // 远端切歌失败（如酷狗未授权）或 4 秒超时未切成功：自动平滑翻回正在播放的页面。
    LaunchedEffect(pendingSwitchSongId, songSwitchFailure) {
        val pending = pendingSwitchSongId ?: return@LaunchedEffect
        val seqBefore = pendingFailureSeq
        kotlinx.coroutines.withTimeoutOrNull(4000) {
            if (songSwitchFailure != null) {
                songSwitchFailure.first { it != null && it.seq > seqBefore && it.songId == pending }
            } else {
                kotlinx.coroutines.delay(4000)
            }
        }
        if (pendingSwitchSongId == pending && liveSongId.value != pending) {
            pendingSwitchSongId = null
            val targetPage = liveQueue.value.indexOfFirst { it.songId == liveSongId.value }
            if (targetPage >= 0 && !pagerState.isScrollInProgress && pagerState.currentPage != targetPage) {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    // 外部换歌（自动下一首 / 播放列表点歌 / 随机重排）：pager 悄悄跟过去，不打断正在滑的手势。
    LaunchedEffect(currentIndex, currentIndexInQueue, pendingSwitchSongId) {
        val pending = pendingSwitchSongId
        if (currentIndexInQueue >= 0 &&
            !pagerState.isScrollInProgress &&
            pagerState.currentPage != currentIndex &&
            // 命令在途：落位页就是用户要切的那首，不要拉回旧页。
            queue.getOrNull(pagerState.currentPage)?.songId != pending
        ) {
            pagerState.scrollToPage(currentIndex)
        }
    }

    // 整页落位才切歌：拖动过程中不会一首一首地跳。
    // 用 rememberUpdatedState 读当前歌：effect 只启动一次，直接闭包捕获会拿到开页时那首。
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (!liveCurrentInQueue.value) return@collect
            liveQueue.value.getOrNull(page)?.let { item ->
                if (item.songId != liveSongId.value && item.songId != livePendingSwitch.value) {
                    pendingFailureSeq = songSwitchFailure?.value?.seq ?: 0L
                    pendingSwitchSongId = item.songId
                    onSwitchToSong(item.songId)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { onAttachVideo(null) }
    }

    Box(Modifier.fillMaxSize()) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = if (previewOnly) 0 else 1
        ) { page ->
            val item = queue.getOrNull(page)
            // 队列为空（还没开始播）时也留一页，直接显示当前播放器状态。
            // 预览只允许当前索引拥有 surface；重复 songId 不能让相邻页同时接管视频。
            val active = if (previewOnly) page == currentIndex else item == null || item.songId == currentId
            // 用户 2026-10-23：「切到视频播放直接卡退」。
            // 三页同时把 TextureView 绑到同一个 ExoPlayer 上时，Media3 会在播放线程
            // 里换 surface，异常接不住，表现就是无提示卡退。这里加一道闸：
            // 手指还在滑、或者页面还没落位时，先只显示封面，落位后再挂视频。
            val videoAttachAllowed = active && (!previewOnly || LocalStylePreviewActive.current)
            val prevItem = queue.getOrNull(page - 1)
            val nextItem = queue.getOrNull(page + 1)
            VideoPage(
                backgroundBackdrop = backgroundBackdrop,
                // 2026-11-07（丙3 任务4）：滑动进度改为 lambda 延迟读 —— 旧版在组合期读
                // currentPageOffsetFraction，拖动期间每帧整屏重组，是上下滑掉帧的主源。
                // 影子页的接缝过渡带改成 graphicsLayer 里读（只重绘不重组），视觉完全一致。
                swipeOffsetFraction = { pagerState.currentPageOffsetFraction },
                title = if (active) state.title else item?.title.orEmpty(),
                artist = if (active) state.artist else item?.artist.orEmpty(),
                artworkPath = if (active) state.artworkPath else item?.artworkPath,
                prevArtworkPath = prevItem?.artworkPath,
                nextArtworkPath = nextItem?.artworkPath,
                isPlaying = active && state.isPlaying,
                positionMs = if (active) LocalStylePreviewPlayback.current?.sample?.value ?: state.positionMs else 0L,
                durationMs = if (active) state.durationMs else item?.durationMs ?: 0L,
                mode = state.mode,
                active = active,
                // 只有当前页配玻璃和采样层，其余页是"滑动时露出来的静态画面"。
                decorated = active,
                attachVideo = videoAttachAllowed,
                videoSize = if (active) videoSize else null,
                // 比例兜底：邻页没播过（缓存没有它的比例）时沿用当前视频的比例，
                // 而不是回退 3:4 —— 否则上下滑时窗口会先按 3:4 摆、落位后再变一次（用户反馈的
                // "切换的时候窗口才开始变大小"）。落位拿到真实比例后由 VideoWindow 直接 snap。
                // 2026-11-07（任务1）：导入期落盘的真实比例（storedAspects）排在最前 ——
                // 它才是「真实画面比例」；aspectCache 里混着封面比例兜底的写入，没播过的
                // 抖音视频绝不能让它抢先，否则第一眼是封面比例、落位再跳一次。
                knownAspect = item?.let { storedAspects[it.songId] ?: aspectCache[it.songId] }
                    ?: item?.artworkPath?.let { resolveCoverAspect(it)?.also { r -> aspectCache[item.songId] = r } }
                    ?: currentId?.let { aspectCache[it] }
                    ?: state.artworkPath?.let { resolveCoverAspect(it) },
                liveIsPlaying = state.isPlaying,
                // 2026-11-07（丙3 任务2）：切歌时进度条平滑归零的键。
                songKey = item?.songId ?: currentId ?: Long.MIN_VALUE,
                // 2026-11-07（丙2 任务6b）：来源区分两行文字顺序 —— 抖音/快手解析条目 =
                // 作者在上标题在下；酷狗等音乐条目 = 歌名在上作者在下。
                videoEntry = item?.songId
                    ?.let { com.pocket.tune.extract.SongSourceStore.of(aspectPrefillContext, it) }
                    ?.let { it == com.pocket.tune.extract.SongSourceStore.DOUYIN ||
                        it == com.pocket.tune.extract.SongSourceStore.KUAISHOU } == true,
                appearance = appearance,
                defaultCoverVariant = defaultCoverVariant,
                controlContentColor = controlContentColor,
                onClose = onClose,
                onToggle = onToggle,
                onSeek = onSeek,
                onScrubStart = onScrubStart,
                onScrubEnd = onScrubEnd,
                onAttachVideo = onAttachVideo,
                onOpenPlaylist = { showPlaylist = true },
                onCycleMode = onCycleMode,
                contentAlpha = contentAlpha,
                playlistName = playlistName,
                queueTitle = queueTitle,
                entranceProgress = entranceProgress,
                isClosing = isClosing,
                backgroundProgress = backgroundProgress,
                backgroundPaused = backgroundPaused
            )
        }
    }


    if (showPlaylist) {
        PlaylistSheet(
            queue = orderedQueue,
            currentSongId = state.songId ?: -1L,
            mode = state.mode,
            onCycleMode = onCycleMode,
            onPick = { songId ->
                showPlaylist = false
                onPlaySong(songId)
            },
            onDismiss = { showPlaylist = false }
        )
    }
}

/** 视频窗口：有视频轨就出画面，没有就放这首歌的封面（用户明确要求）。 */
@Composable
private fun VideoWindow(
    videoSize: VideoSize?,
    knownAspect: Float? = null,
    artworkPath: String?,
    active: Boolean,
    onAttachVideo: (TextureView?) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasVideo = (videoSize?.width ?: 0) > 0 && (videoSize?.height ?: 0) > 0
    // ⚠️ 2026-10-22 闪退根因：VerticalPager 开了 beyondViewportPageCount = 1，
    //    同时有 3 个 VideoPage 在组合。旧写法让**每一页**都在 update 里把自己的
    //    TextureView 交给 ExoPlayer（setVideoTextureView），滑动时三块 surface
    //    互相抢同一个播放器 —— Media3 在播放线程里切 surface 时抛的异常
    //    runCatching 根本接不住，App 直接闪退。
    //    现在只有"当前页"才允许绑定画面，其余页只画封面。
    // 2026-11-07（丙3 任务3）：showVideo 回到原始判定 —— 滑回来该曲从头开始，
    // videoSize 回报前的空窗就按用户要求显示初始封面，不再做任何抑制。
    val showVideo = active && hasVideo

    // ⚠️ 2026-11-05 修复「下载的视频在窗口里不播画面」：旧写法把 TextureView 的创建
    //    也押在 showVideo 上 —— 而 showVideo 需要 videoSize 已知；一旦播放器在
    //    「还没有 surface」的阶段不回报视频尺寸（部分 ROM/版本如此），就死锁了：
    //    没画面 → 不挂 surface → 永远没画面，窗口只好一直放封面。
    //    现在只要本页激活就把 surface 交出去（纯音频时播放器只是没画面可画，无副作用），
    //    视频轨一就绪画面立即出现，窗口比例也会随 onVideoSizeChanged 展开。
    // Lifecycle managed at VideoPlayerScreen level to avoid clearing surface on swipe

    Box(modifier, contentAlignment = Alignment.Center) {
        // 窗口比例跟着真实视频画面走（上下滑换视频时实时变），不再写死 3:4；
        // 纯音频 / 还没拿到画面信息时才回到 3:4。夹一层上下限，避免极端比例把控制条挤出屏幕。
        BoxWithConstraints {
            val rawAspect = videoSize
                ?.takeIf { it.width > 0 && it.height > 0 }
                ?.let { it.width.toFloat() / it.height.toFloat() }
                ?: knownAspect?.takeIf { it.isFinite() && it > 0f }
                ?: VideoWindowAspect
            val targetAspect = if (rawAspect.isFinite() && rawAspect > 0f) {
                rawAspect.coerceIn(MinVideoWindowAspect, MaxVideoWindowAspect)
            } else {
                VideoWindowAspect
            }
            // 2026-11-05：进入视频页的一瞬间，videoSize 从「未知（3:4）」变成真实比例，
            // 旧写法会把这 260ms 的变化做成一整段补间 —— 窗口跟着上下涨缩，看起来就是
            // 「刚进来抖一下」。第一次拿到真实比例直接 snap，后面换视频才走动画。
            val aspectAnim = remember { Animatable(targetAspect) }
            var aspectInited by remember { mutableStateOf(false) }
            // 2026-11-06：上下滑落位后的那一两帧里，surface 挂上、videoSize 才到达 ——
            // 这一下比例修正也直接 snap，不做 260ms 补间（用户反馈"切换的时候窗口
            // 才开始变大变小"）。滑动中邻页已经按缓存比例摆好，落位瞬间归位。
            var lastAttach by remember { mutableStateOf(active) }
            var attachedAtMs by remember { mutableLongStateOf(0L) }
            LaunchedEffect(active) {
                if (active && !lastAttach) attachedAtMs = android.os.SystemClock.elapsedRealtime()
                lastAttach = active
            }
            LaunchedEffect(targetAspect) {
                aspectAnim.snapTo(targetAspect)
                aspectInited = true
            }
            val animatedAspect = aspectAnim.value
            // 兜底：比例一旦是 NaN/0，下面 size() 会直接崩，窗口宁可退回 3:4。
            val windowAspect = animatedAspect
                .takeIf { it.isFinite() && it >= MinVideoWindowAspect }
                ?: VideoWindowAspect
            val windowWidth = (maxHeight * windowAspect).coerceAtMost(maxWidth)
            val windowHeight = windowWidth / windowAspect
            Box(
                modifier = Modifier
                    .size(windowWidth, windowHeight)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black)
            ) {
                // 视频层：本页激活即挂 surface（见上方 2026-11-05 注释）；
                // 已知画面比例时按比例 letterbox 防拉伸，未知时先铺满兜底（没有画面也看不见）。
                if (active) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val frameRatio = videoSize
                            ?.takeIf { it.width > 0 && it.height > 0 }
                            ?.let { it.width.toFloat() / it.height.toFloat() }
                        if (frameRatio != null && frameRatio.isFinite() && frameRatio > 0f) {
                            var frameWidth = maxWidth
                            var frameHeight = maxWidth / frameRatio
                            if (frameHeight > maxHeight) {
                                frameHeight = maxHeight
                                frameWidth = maxHeight * frameRatio
                            }
                            AndroidView(
                                // 只在创建时绑定一次：update 里反复 onAttachVideo 会让 Media3
                                // 每帧重设 surface，滑动时和别的页抢画面（见上方注释）。
                                factory = { context ->
                                    TextureView(context).also { view -> onAttachVideo(view) }
                                },
                                update = { },
                                modifier = Modifier
                                    .size(frameWidth, frameHeight)
                                    .align(Alignment.Center)
                            )
                        } else {
                            AndroidView(
                                factory = { context ->
                                    TextureView(context).also { view -> onAttachVideo(view) }
                                },
                                update = { },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                // 封面兜底画在视频层之上：纯音频 / 画面尺寸未就绪时显示（用户 2026-10-22 明确要求）。
                if (!showVideo) {
                    com.pocket.tune.ui.components.RemoteCover(
                        path = artworkPath,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        corner = 0.dp
                    )
                }
                // 2026-11-06：歌名/作者叠字移出窗口 —— 用户要求放到进度条左上角
                // （VideoTrackLabel，见 VideoPage 底部控制条上方）。
            }
        }
    }
}

/**
 * 视频样式里的「一页」：顶栏 + 窗口 + 控制条，一首歌一整页。
 *
 * 上下滑时整页跟手走，所以下一页还在屏幕外时就已经按它自己的比例摆好了窗口
 * （播过的歌直接从比例缓存里取），不会出现"滑上来之后窗口再变形"。
 */
@Composable
private fun VideoPage(
    backgroundBackdrop: com.hakim.liquify.backdrops.LayerBackdrop,
    title: String,
    artist: String,
    artworkPath: String?,
    prevArtworkPath: String? = null,
    nextArtworkPath: String? = null,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    mode: PlayMode,
    active: Boolean,
    decorated: Boolean = active,
    attachVideo: Boolean = active,
    videoSize: VideoSize?,
    knownAspect: Float?,
    // 2026-11-07（任务3）：影子控制条的按钮按「落位后真按钮」的播放态画。旧版影子页
    // 恒画播放小三角（RoundedPlayArrow，在 22dp 视口里只占一小半），落定换成真按钮的
    // FlClash 字形（1.44 倍放大几乎占满）—— 图标宽度近 2.4 倍跳变，就是「先小后大」。
    liveIsPlaying: Boolean = false,
    // 2026-11-07（丙3 任务2）：切歌时进度条平滑归零的键（state.songId 对应项）。
    songKey: Long = Long.MIN_VALUE,
    // 2026-11-07（丙2 任务6b）：抖音/快手视频条目 = 作者在上；酷狗等音乐条目 = 歌名在上。
    videoEntry: Boolean = false,
    appearance: AppAppearanceSettings,
    defaultCoverVariant: Int,
    controlContentColor: Color,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onAttachVideo: (TextureView?) -> Unit,
    onOpenPlaylist: () -> Unit,
    onCycleMode: () -> Unit,
    contentAlpha: Float = 1f,
    playlistName: String? = null,
    queueTitle: String? = null,
    entranceProgress: Float = 1f,
    backgroundProgress: Float = 1f,
    isClosing: Boolean = false,
    backgroundPaused: Boolean = false,
    // 2026-11-07（丙3 任务4）：滑动进度 lambda 延迟读 —— 组合期不再订阅 pager 的
    // 逐帧变化，接缝过渡带在 graphicsLayer 里读（只重绘不重组，视觉不变）。
    swipeOffsetFraction: () -> Float = { 0f }
) {
    val colors = MaterialTheme.colorScheme
    val entryAlpha = if (isClosing) {
        ((entranceProgress - 0.28f) / 0.72f).coerceIn(0f, 1f)
    } else {
        entranceProgress.coerceIn(0f, 1f)
    }
    // 每一页自己一层采样：玻璃控件折射的是自己脚下这张背景，翻页时不会串。
    val pageBackdrop = backgroundBackdrop
    val total = durationMs.coerceAtLeast(1L).toFloat()
    val progress = (positionMs.toFloat() / total).coerceIn(0f, 1f)
    // 2026-11-07（丙3 任务2）：切歌时进度条从原位置平滑滑回 0（260ms），期间忽略新歌
    // 的位置回报，归零后恢复跟随 —— 不再有「瞬间跳回最左」。
    val displayedProgress = com.pocket.tune.ui.player.styles.rememberSongSwitchProgress(songKey, progress)

    // 用户 2026-10-23：「切到视频样式直接卡退，重进 App 后点播放器还是卡退」。
    // 根因不是视频解码，而是 VerticalPager 的 beyondViewportPageCount = 1：
    // 一进视频页就同时组合 3 个 VideoPage，每一页都带一层全屏 layerBackdrop 采样
    // + 一组液态玻璃（遮罩/模糊纹理），三份叠起来直接把中低端机的图形内存吃穿，
    // 进程被系统杀掉 —— 这种死法没有 Java 栈，所以既没崩溃卡片、也"根本没看到视频样式"。
    // 修法：只有当前页才画重资源（玻璃、采样层、控制条）；左右两页只留"滑动时露出来的
    // 那张静态画面"，不建采样层、不做玻璃。翻页落位后它变成 active 再升级成完整控件。
    if (!decorated) {
        val currentAccent = rememberCoverAccentColor(artworkPath, colors.surfaceVariant)
        val prevAccent = rememberCoverAccentColor(prevArtworkPath, currentAccent)
        val nextAccent = rememberCoverAccentColor(nextArtworkPath, currentAccent)
        // 翻页途中露出的邻页（2026-11-06 按用户反馈重做，解决三件事）：
        //  ① 旧版只铺一块不透明暗色 0xFF141316 —— 上下滑时半屏纯黑，落位才"啪"地变流光。
        //    现在邻页也画与落位后同源的 StylePageBackground（低成本流光档；仍然不建采样层、
        //    不做玻璃 —— 三页同开重资源的教训见下方 2026-10-23 注释），翻页全程有背景。
        //  ② 两页背景交界处：背景层内上下各压一条向暗色渐变的过渡带（画在玻璃层外，
        //    邻页本来就没有玻璃，不影响任何采样），两个流光背景的切换是渐变不是硬切。
        //  ③ 旧版邻页没有顶栏/控制条/进度条，翻页时"控件全消失" —— 现在按落位后同一
        //    布局画一套纯绘制的影子控件（无玻璃、无采样，位置尺寸与真控件完全一致），
        //    落位升级成玻璃控件时不会跳位。
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()

            ) {
                StylePageBackground(
                    artworkPath = artworkPath,
                    hasQueue = true,
                    defaultCoverVariant = defaultCoverVariant,
                    appearance = appearance,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    backgroundAlpha = backgroundProgress.coerceIn(0f, 1f),
                    lowCostFlow = true,
                    paused = backgroundPaused,
                    modifier = Modifier.fillMaxSize()
                )
                // 2026-11-07（丙3 任务4）：接缝过渡带改为恒定画笔 + graphicsLayer 缩放 ——
                // 数学上与旧版完全等效（accent×0.45 × (seam/0.45) = accent×seam），但拖动
                // 期间只重绘不重组（旧版每帧整页重组，是上下滑掉帧的主源）。
                if (prevArtworkPath != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                alpha = (kotlin.math.abs(swipeOffsetFraction()) * 1.5f).coerceIn(0f, 0.45f) / 0.45f
                            }
                            .background(
                                Brush.verticalGradient(
                                    0f to prevAccent.copy(alpha = 0.45f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                }
                if (nextArtworkPath != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                alpha = (kotlin.math.abs(swipeOffsetFraction()) * 1.5f).coerceIn(0f, 0.45f) / 0.45f
                            }
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to nextAccent.copy(alpha = 0.45f)
                                )
                            )
                    )
                }
            }
            if (contentAlpha * entryAlpha > 0.001f) Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha * entryAlpha }
                    .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBars))
                    .windowInsetsPadding(previewScaledInsets(WindowInsets.navigationBars))
                    .padding(horizontal = VideoSidePadding)
            ) {
                // ---------- 顶栏（滑动时保持液态玻璃材质） ----------
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val collapseInteraction = rememberInteractiveHighlight()
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquify(
                                shape = CircleShape,
                                backdrop = pageBackdrop,
                                interaction = collapseInteraction,
                                dragging = true,
                                stretching = false,
                                interactiveHighlight = false,
                                shadow = null
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClose
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = "收起播放页",
                            tint = controlContentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    BoxWithConstraints(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        val maxCapsuleWidth = (maxWidth - 24.dp).coerceAtLeast(60.dp).coerceAtMost(208.dp)
                        com.pocket.tune.ui.player.styles.PlayerTopCaptionCapsule(
                            caption = com.pocket.tune.ui.player.styles.queueCaption(
                                playlistName,
                                queueTitle
                            ),
                            isPlaying = false,
                            backdrop = pageBackdrop,
                            contentColor = controlContentColor,
                            maxCapsuleWidth = maxCapsuleWidth,
                            interactive = false
                        )
                    }
                    PlayerMoreMenuButton(pageBackdrop, controlContentColor, interactive = false)
                }

                Spacer(Modifier.height(10.dp))

                VideoWindow(
                    videoSize = null,
                    knownAspect = knownAspect,
                    artworkPath = artworkPath,
                    active = false,
                    onAttachVideo = onAttachVideo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 30.dp)
                )

                // 2026-11-07（丙2 任务6a）：两行文字整体上移 —— 上方间距 8→4、下方 6→10。
                Spacer(Modifier.height(4.dp))

                VideoTrackLabel(
                    artist = artist,
                    title = title,
                    color = controlContentColor,
                    videoEntry = videoEntry,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )

                Spacer(Modifier.height(10.dp))

                // ---------- 影子控制条（与落位后的真控制条同布局，纯绘制） ----------
                // 2026-11-07（丙2 任务6c/6d）：进度条独占一行拉长占满；下方一排三钮
                // （左播放列表 / 中暂停 / 右播放模式），落位升级成真控件时位置不跳。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .padding(horizontal = 18.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(controlContentColor.copy(alpha = 0.19f))
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_playlist),
                                contentDescription = null,
                                tint = controlContentColor.copy(alpha = 0.9f),
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            // 2026-11-07（任务3）：与落位后的真按钮同一套 FlClash 字形。
                            // RoundedPlayArrow 三角在 22dp 视口里只占约 35% 宽，真按钮字形
                            // 经 1.44 倍 ContentScale 几乎占满 —— 落定换真按钮瞬间图标从
                            // ~8dp 跳成 ~18dp，就是「先小后大」。字形 + 播放态一致后零跳变。
                            FlClashPlayPauseGlyph(
                                isPlaying = liveIsPlaying,
                                color = controlContentColor.copy(alpha = 0.9f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayModeGlyph(mode, controlContentColor)
                        }
                    }
                }
            }
        }
        return
    }

    // 只有当前页负责把画面交出去；翻页时不 detach，
    // 否则旧页销毁时会把新页刚挂上的 surface 又置空（表现就是"切完黑屏"）。
    // Surface attachment managed at top-level; no teardown on swipe

    Box(Modifier.fillMaxSize()) {
        // 纯背景采样层：只承载背景，独享 layerBackdrop。
        // ⚠️ 红线级：绝不把玻璃控件放进这个 Box 里，避免同帧自采样导致底层 Skia 驱动闪退。
        // 2026-11-05：纯白渐变换成竖屏样式页同款 StylePageBackground —— 跟随外观里的
        // 播放器背景四档（静止/精致 = 封面高斯模糊；苹果流光 / 绚丽流光 = FlowBackdrop），
        // 玻璃胶囊与按钮折射的就是这份流光底（与经典页「玻璃折射封面底」同一观感）。
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(
                    pageBackdrop,
                    captureEnabled = { !backgroundPaused },
                    reuseRecordedLayer = true
                )
        ) {
            StylePageBackground(
                artworkPath = artworkPath,
                hasQueue = true,
                defaultCoverVariant = defaultCoverVariant,
                appearance = appearance,
                isPlaying = isPlaying,
                positionMs = positionMs,
                // 背景与内容两条时间线（与经典页一致）：背景先起，内容后淡入。
                backgroundAlpha = backgroundProgress.coerceIn(0f, 1f),
                paused = backgroundPaused,
                modifier = Modifier.fillMaxSize()
            )
            val currentAccent = rememberCoverAccentColor(artworkPath, colors.surfaceVariant)
            val prevAccent = rememberCoverAccentColor(prevArtworkPath, currentAccent)
            val nextAccent = rememberCoverAccentColor(nextArtworkPath, currentAccent)
            // 2026-11-07（丙3 任务4）：接缝过渡带改为恒定画笔 + graphicsLayer 缩放（与
            // 影子页同一套；拖动期间只重绘不重组，视觉与旧版完全一致）。
            if (prevArtworkPath != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            alpha = (kotlin.math.abs(swipeOffsetFraction()) * 1.5f).coerceIn(0f, 0.45f) / 0.45f
                        }
                        .background(
                            Brush.verticalGradient(
                                0f to prevAccent.copy(alpha = 0.45f),
                                1f to Color.Transparent
                            )
                        )
                )
            }
            if (nextArtworkPath != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            alpha = (kotlin.math.abs(swipeOffsetFraction()) * 1.5f).coerceIn(0f, 0.45f) / 0.45f
                        }
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to nextAccent.copy(alpha = 0.45f)
                            )
                        )
                )
            }
        }

        if (contentAlpha * entryAlpha > 0.001f) Column(
            Modifier
                .fillMaxSize()
                // 进出播放页：只做 alpha，不做位移（经典页 2026-10-30 那轮用户明确
                // 「只要淡淡的淡入淡出，不要位移」，视频页照搬同一套；位移会让控件看着「抖」）。
                .graphicsLayer { alpha = contentAlpha * entryAlpha }
                .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBars))
                .windowInsetsPadding(previewScaledInsets(WindowInsets.navigationBars))
                .padding(horizontal = VideoSidePadding)
        ) {
            // ---------- 顶栏（与经典播放页同一套液态玻璃控件） ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val collapseInteraction = rememberInteractiveHighlight()
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .liquify(
                            shape = CircleShape,
                            backdrop = pageBackdrop,
                            interaction = collapseInteraction,
                            dragging = true,
                            stretching = false,
                            interactiveHighlight = false,
                            shadow = null,
                            layerBlock = {
                                val pressScale = 1f + 0.15f * collapseInteraction.pressProgress
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowLeft,
                        contentDescription = "收起播放页",
                        tint = controlContentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val maxCapsuleWidth = (maxWidth - 24.dp).coerceAtLeast(60.dp).coerceAtMost(208.dp)
                    com.pocket.tune.ui.player.styles.PlayerTopCaptionCapsule(
                        caption = com.pocket.tune.ui.player.styles.queueCaption(
                            playlistName,
                            queueTitle
                        ),
                        isPlaying = isPlaying,
                        backdrop = pageBackdrop,
                        contentColor = controlContentColor,
                        maxCapsuleWidth = maxCapsuleWidth
                    )
                }
                PlayerMoreMenuButton(pageBackdrop, controlContentColor)
            }

            Spacer(Modifier.height(10.dp))

            // ---------- 视频窗口（占满中间，按真实画面比例取最大可用尺寸） ----------
            // 用户 2026-11-05：窗口略偏正中间，整体往上抬一点（底部留白 30dp = 中心上移 15dp）。
            VideoWindow(
                videoSize = videoSize,
                knownAspect = knownAspect,
                artworkPath = artworkPath,
                active = attachVideo,
                onAttachVideo = onAttachVideo,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 30.dp)
            )

            // 2026-11-07（丙2 任务6a）：两行文字整体上移 —— 上方间距 8→4、下方 6→10。
            Spacer(Modifier.height(4.dp))

            // ---------- 作者 / 标题（2026-11-06 用户要求：移出视频窗口，放进度条左上角） ----------
            VideoTrackLabel(
                artist = artist,
                title = title,
                color = controlContentColor,
                videoEntry = videoEntry,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            Spacer(Modifier.height(10.dp))

            // ---------- 底部控制条（2026-11-05 重做）----------
            // 用户要求三件事：① 经典播放器同款的「液态玻璃空间」搬过来 —— 整条控制条
            //   装进一枚液态玻璃胶囊（LocalGlassMaterial + Capsule，shadow = null，
            //   折射的是脚下这份流光底，配方与竖屏样式页顶栏胶囊一致）；
            // ② 进度条换成 HALCYON 播放器那样的发光条（GlowGlowProgressBar HIGH_END
            //   + referenceSeekGestures，按住暂停、松手回位，与 PlayerProgressRow 同配方）;
            // ③ 播放/暂停钮 = HALCYON 同款（GlassPlayButton 的 FlClash 弹性形变档）。
            // 纵向滑动仍留给"上下一划切歌"，发光条手势只吃横向拖动。
            val glowAccent = rememberCoverAccentColor(artworkPath, MaterialTheme.colorScheme.primaryContainer)
            val videoDensity = LocalDensity.current
            var glowDragging by remember { mutableStateOf<Float?>(null) }
            val glowTrackHeight by animateDpAsState(
                targetValue = if (glowDragging != null) 9.5.dp else 4.5.dp,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
                label = "videoGlowSeekHeight"
            )
            // ---------- 底部控制区（2026-11-07 丙2 任务6 重排）----------
            // 进度条独占一行、拉长占满整宽（6c）；下方一排三钮：左 = 播放列表抽屉（6d 新增，
            // 图标取自 HALCYON 播放器）、中 = 暂停钮（原样）、右 = 播放模式钮（6c 任务3 修好
            // 的三态切换）。时间文案按 6c「只保留进度条」撤掉。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    // 2026-11-05 用户：这一整条外面裹着的液态玻璃太大、太抢，
                    // 去掉它，像经典样式那样让进度条和按钮直接铺在背景上。
                    .padding(horizontal = 18.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .then(
                            if (durationMs > 0L) Modifier.referenceSeekGestures(
                                onStart = { if (active) onScrubStart() },
                                onUpdate = { glowDragging = it },
                                onFinish = { value ->
                                    if (active && value != null) onSeek((value * total).toLong())
                                    glowDragging = null
                                    if (active) onScrubEnd()
                                }
                            ) else Modifier
                        )
                ) {
                    if (LocalStylePreviewScale.current != null) {
                        com.pocket.tune.ui.player.styles.PreviewSeekTrackCanvas(
                            progress = glowDragging ?: displayedProgress,
                            trackHeight = glowTrackHeight,
                            trackColor = controlContentColor.copy(alpha = 0.19f),
                            fillColor = controlContentColor.copy(alpha = 0.88f),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                com.pocket.tune.ui.player.styles.GlowGlowProgressBar(ctx).apply {
                                    shaderMode = com.pocket.tune.ui.player.styles.GlowGlowProgressBar.ShaderMode.HIGH_END
                                    trackHorizontalPaddingPx = 0f
                                    headGlowAlpha = 1f
                                }
                            },
                            update = { view ->
                                view.progressFraction = glowDragging ?: displayedProgress
                                view.glowColor = controlContentColor.toArgb()
                                view.trackColor = controlContentColor.copy(alpha = 0.19f).toArgb()
                                view.fallbackProgressColor = glowAccent.toArgb()
                                view.trackHeightPx = with(videoDensity) { glowTrackHeight.toPx() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 左：播放列表抽屉钮（图标 = HALCYON 播放器同款 ic_playlist；
                    // 44×44 视口内容只占中间 18 格，44dp 渲染时视觉约 18dp，与两侧钮一致）
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        FlClashElasticPress(
                            modifier = Modifier.fillMaxSize(),
                            onClick = { if (active) onOpenPlaylist() }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_playlist),
                                contentDescription = "播放列表",
                                tint = controlContentColor,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    // 中：暂停钮（2026-11-05：照搬 HALCYON 同款 FlClash 弹性按压 + 形变）
                    GlassPlayButton(
                        isPlaying = isPlaying,
                        onClick = { if (active) onToggle() },
                        backdrop = pageBackdrop,
                        showBackground = false,
                        modifier = Modifier.size(40.dp),
                        contentColor = controlContentColor,
                        useFlClashGlyph = true
                    )
                    // 右：播放模式钮（2026-11-07 丙2 任务3：改回真正的播放模式切换 ——
                    // 顺序 / 单曲循环 / 随机 三态循环；点开播放列表的旧行为移除，
                    // 由左侧抽屉钮负责）
                    GlassModeButton(
                        mode = mode,
                        onClick = { if (active) onCycleMode() },
                        backdrop = pageBackdrop,
                        showBackground = false,
                        modifier = Modifier.size(40.dp),
                        contentColor = controlContentColor
                    )
                }
            }
        }
    }
}

/**
 * 进度条左上角的两行信息（2026-11-06 用户要求移出视频窗口放这里；落位页与影子页
 * 共用同一份，保证翻页落位升级时文字位置不跳）。
 *
 * 2026-11-07（丙2 任务6b）：行序按条目来源区分 ——
 *  · 抖音/快手视频条目：第一行作者名、第二行视频标题（原布局不变）；
 *  · 酷狗等音乐条目：第一行歌名、第二行作者名。
 * 字重跟内容角色走：歌名/视频标题恒为 16sp SemiBold，作者名恒为 13sp 弱化。
 */
@Composable
private fun VideoTrackLabel(
    artist: String,
    title: String,
    color: Color,
    videoEntry: Boolean,
    modifier: Modifier = Modifier
) {
    // 2026-11-07（丙3 任务1）：切歌时两行文字「淡出 → 换内容 → 淡入」（与样式页共用
    // 同一套助手；字号/位置/行序规则零变化，alpha 只叠加在 Column 上）。
    com.pocket.tune.ui.player.styles.FadeThroughSongMeta(key = "$artist\n$title", title = title, artist = artist) { alphaModifier, shownTitle, shownArtist ->
        Column(modifier.then(alphaModifier)) {
            if (videoEntry) {
                if (shownArtist.isNotBlank()) {
                    Text(
                        text = shownArtist,
                        color = color.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = shownTitle.ifBlank { "未在播放" },
                    color = color,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = shownTitle.ifBlank { "未在播放" },
                    color = color,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (shownArtist.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = shownArtist,
                        color = color.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 播放列表每一行的高度。面板高度按「行高 × 行数」算，所以这里必须钉死。 */
internal val PlaylistRowHeight = 64.dp

/**
 * 播放列表面板（2026-11-05 第三次重做，按用户当天第三轮实机反馈）。
 *
 * 这一版解决的四件事：
 *  1. **点空白关闭时闪烁**（缩到一半又弹回来再消失）：旧版交给 `AnimatedVisibility` +
 *     `MutableTransitionState`，面板高度在退场途中一变（header 复测 / grow 回弹），
 *     滑动目标就跟着变，动画被打断重来。现在整块进出场只由一个 `openProgress`
 *     驱动（0 = 全在屏幕下方，1 = 到位），没有第二套状态，不存在打断重来。
 *  2. **入场那一下底下露出背景**：不再靠「屏幕外多画一截」去兜。弹簧过冲时
 *     `openProgress > 1`，多出来的部分改成**继续长高**（顶边上移、底边永远钉在屏幕底），
 *     所以底边永远不会离开屏幕，底部模糊带也永远贴在屏幕最下面。
 *  3. **松手没有回弹**：上拉后松手用 damping 0.52 的弹簧收官，`growPx` 会短暂变成
 *     负值 —— 面板先往下沉一点（约 12~18dp）再弹回，这就是用户要的「回弹」。
 *  4. **拖动卡顿**：`growPx` / `downPx` 只在 layout 阶段读，拖动过程中**不重组**，
 *     只重测这一块面板（行高固定，重测很轻）。旧版每帧整块重组，掉帧就出在这。
 */
@Composable
internal fun PlaylistSheet(
    queue: List<QueueCover>,
    currentSongId: Long,
    // 保留这两个参数（各调用方仍在传入）；随机模式的「非当前行模糊」还在用 mode。
    mode: PlayMode,
    onCycleMode: () -> Unit,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val contentHeight = if (queue.isEmpty()) 96.dp else PlaylistRowHeight * queue.size
    PlayerBottomDrawer("播放列表", contentHeight, onDismiss) { close ->
        if (queue.isEmpty()) {
            item {
                Text(
                    text = "队列里还没有歌曲",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp)
                )
            }
        } else {
            items(items = queue, key = { it.songId }) { cover ->
                PlaylistRow(
                    cover = cover,
                    isCurrent = cover.songId == currentSongId,
                    blurred = mode == PlayMode.SHUFFLE && cover.songId != currentSongId,
                    onClick = { close(); onPick(cover.songId) }
                )
            }
        }
    }
}

@Composable
internal fun PlayerBottomDrawer(
    title: String,
    contentHeight: Dp,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    contentHorizontalPadding: Dp = 0.dp,
    contentSpacing: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    onBackInside: (() -> Unit)? = null,
    content: LazyListScope.(close: () -> Unit) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val navInset = previewScaledInsets(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    // 标题区（手柄 + 标题行）实测高度；首帧先按 54dp 兜底，量到真值后自然校正。
    var headerPx by remember(density) { mutableFloatStateOf(with(density) { 54.dp.toPx() }) }
    // growPx > 0：面板往上长高；growPx < 0：松手回弹时往下沉一点
    var growPx by remember { mutableFloatStateOf(0f) }
    // downPx > 0：整块往下位移（下拉关闭用）
    var downPx by remember { mutableFloatStateOf(0f) }
    // 进出场总进度：0 = 完全在屏幕下方，1 = 到位。弹簧会短暂 > 1（过冲）。
    val openProgress = remember { Animatable(0f) }
    val scrim = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val rawGrow = remember { floatArrayOf(0f) }
    val rawDown = remember { floatArrayOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val requestedListPx = with(density) { (contentHeight + navInset + 16.dp).toPx() }
    // 静止时列表最高到屏高 56%，其余空间可通过拖动手柄展开。
    val maxListPx = with(density) { (screenHeight * 0.56f).toPx() }
    val baseListPx = requestedListPx.coerceAtMost(maxListPx)
    // 面板顶到「离屏幕顶 78dp」为止，标题不会顶进状态栏。
    val maxPanelPx = with(density) { (screenHeight - 78.dp).toPx() }
    val headroomPx = (maxPanelPx - headerPx - baseListPx).coerceAtLeast(0f)
    // 还能往上长多少：既不能顶穿屏幕，也不能超过「下面还藏着多少首歌」——
    // 否则队列很短时往上拖只会把面板拉高、在最后一首歌下面拖出一片空白。
    val hiddenPx = (requestedListPx - maxListPx).coerceAtLeast(0f)
    val stretchMaxPx = headroomPx
        .coerceAtMost(hiddenPx.coerceAtLeast(with(density) { 26.dp.toPx() }))
        .coerceAtMost(with(density) { 190.dp.toPx() })
    // 回弹往下沉的上限（只是视觉上的「荡一下」，不能让面板掉出屏幕）。
    val dipMaxPx = with(density) { 30.dp.toPx() }

    fun requestClose() {
        if (closing) return
        closing = true
        settleJob?.cancel()
        settleJob = null
        scope.launch {
            launch { scrim.animateTo(0f, tween(160)) }
            launch {
                val from = downPx
                animate(from, 0f, animationSpec = tween(200, easing = FastOutLinearInEasing)) { v, _ ->
                    downPx = v
                }
            }
            openProgress.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        launch { scrim.animateTo(1f, tween(200)) }
        // 0.62 阻尼 ≈ 一次明显的过冲（用户要的「先往上冲 10~15dp 再落回」）。
        // 2026-11-07（丙2 任务7）：弹簧默认 visibilityThreshold = 0.01 —— 收敛到差 1%
        // 时动画直接结束，剩下的 ≤1%（面板高约 2dp）瞬间归位，这就是「冲高→回落→
        // 瞬跳回最终位置」的最后一段。阈值收紧到 0.0001 后尾巴平滑走完，冲高/回落的
        // 弹性节奏（弹簧参数）原样保留。
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.62f,
                stiffness = 300f,
                visibilityThreshold = 0.0001f
            )
        )
    }
    BackHandler(enabled = true) { onBackInside?.invoke() ?: requestClose() }

    /** 手指上拉的原始距离 → 面板实际长高的距离：tanh 阻尼，越拉越沉。 */
    fun growOf(raw: Float): Float =
        if (stretchMaxPx <= 1f) 0f else stretchMaxPx * tanh(0.9f * raw / stretchMaxPx)

    /** 反解：从当前长高量倒推出「等效手指位移」，中途接管时不会跳一下。 */
    fun rawOfGrow(grow: Float): Float {
        if (grow <= 0.01f || stretchMaxPx <= 1f) return 0f
        val t = (grow / stretchMaxPx).coerceIn(0f, 0.9995f)
        return atanh(t) * stretchMaxPx / 0.9f
    }

    val dragState = rememberDraggableState { delta ->
        if (delta < 0f) {
            var up = -delta
            // 先把手先前拉下来的那截 1:1 收回去，收完才轮到「长高」
            if (rawDown[0] > 0f) {
                val give = up.coerceAtMost(rawDown[0])
                rawDown[0] -= give
                up -= give
                downPx = rawDown[0]
            }
            if (up > 0f) {
                rawGrow[0] += up
                growPx = growOf(rawGrow[0])
            }
        } else if (delta > 0f) {
            var down = delta
            if (rawGrow[0] > 0f) {
                val give = down.coerceAtMost(rawGrow[0])
                rawGrow[0] -= give
                down -= give
                growPx = growOf(rawGrow[0])
            }
            if (down > 0f) {
                rawDown[0] += down
                downPx = rawDown[0]
            }
        }
    }

    Box(modifier.fillMaxSize().zIndex(20f)) {
        // 面板以外的空白：点一下关闭（没有水波纹）。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value }
                .background(Color.Black.copy(alpha = 0.30f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { requestClose() }
        )

        val headerDp = with(density) { headerPx.toDp() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // 高度 / 位移全部在布局阶段算：拖动时只重测这一块，不重组。
                //
                // · 进去/出来：整块沿 y 平移 (1-p)*可见高度；p 到 1 之后弹簧还会继续
                //   冲到 1.0x，多出来的那点不再平移（再往上移底边就露背景了），
                //   而是直接加在高度上 —— 顶边继续上移、底边死死钉在屏幕底。
                // · 手指下拉：downPx 1:1 跟着走。
                .layout { measurable, c ->
                    val visibleBase = (headerPx + baseListPx + growPx)
                        .coerceAtLeast(1f)
                    val progress = openProgress.value
                    val overshoot = ((progress - 1f) * visibleBase).coerceAtLeast(0f)
                    val visible = (visibleBase + overshoot).roundToInt().coerceAtLeast(1)
                    val shift = ((1f - progress.coerceAtMost(1f)) * visible +
                        downPx).roundToInt()
                    val placeable = measurable.measure(
                        Constraints.fixed(c.maxWidth.coerceAtLeast(1), visible)
                    )
                    layout(placeable.width, visible) { placeable.place(0, shift) }
                }
        ) {
          // ⚠️ 圆角裁剪 / 底色必须放在**内层**：外层那个 layout 只上报「可见高度」，
          //    滑入时子内容是按 shift 画到自身边界之外的 —— 裁在外层会把整块面板裁没。
          Box(
              Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                  .background(colors.surfaceContainerLow)
                  // 面板本体吃掉落在空白处的点击：否则点到标题 / 手柄两侧会
                  // 漏到后面那层「点空白关闭」上，抽屉自己关掉。
                  .pointerInput(Unit) { detectTapGestures(onTap = { }) }
          ) {
            // 列表铺满整块面板：顶部靠 contentPadding 让出标题区，滚动 / 拉伸时
            // 封面从标题底下划过，被 edgeBlur 的顶边模糊带化开。
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .edgeBlur(horizontal = false, extent = 26.dp, topExtent = headerDp + 12.dp),
                contentPadding = PaddingValues(
                    start = contentHorizontalPadding,
                    top = headerDp + 4.dp,
                    end = contentHorizontalPadding,
                    bottom = navInset + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(contentSpacing)
            ) { content(::requestClose) }

            // 标题下沿的柔和压边：让封面「化」进标题区，而不是硬切一条线。
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(headerDp + 12.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to colors.surfaceContainerLow.copy(alpha = 0.96f),
                            0.72f to colors.surfaceContainerLow.copy(alpha = 0.55f),
                            1f to Color.Transparent
                        )
                    )
            )

            // 拖动手柄 + 标题：纯绘制，按压不出水波纹、长按不弹提示。
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerPx = it.height.toFloat() }
                    // 手柄 + 标题整条都能拖：旧版只有手柄那 20dp 的细条可拖，
                    // 手指很容易落在标题上，于是「怎么拖都不动」。
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStarted = {
                            settleJob?.cancel()
                            settleJob = null
                            rawGrow[0] = rawOfGrow(growPx)
                            rawDown[0] = downPx
                        },
                        onDragStopped = { velocity ->
                            val h = headerPx + baseListPx + growPx
                            // 松手判定：快速下甩 → 关；手指明确往上带 → 留；
                            // 其余看往下位移是否超过面板高度 1/3。
                            val close = when {
                                h <= 1f -> false
                                velocity > 1150f -> true
                                velocity < -350f -> false
                                else -> downPx > h / 3f
                            }
                            if (close) {
                                requestClose()
                            } else {
                                rawGrow[0] = 0f
                                rawDown[0] = 0f
                                val fromGrow = growPx
                                val fromDown = downPx
                                settleJob = scope.launch {
                                    // 0.52 阻尼：明显回弹。f 会冲过 1 约 15%，
                                    // growPx 因此变成负值 —— 面板先往下沉一点再弹回原位。
                                    animate(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = 0.52f,
                                            stiffness = 260f
                                        )
                                    ) { f, _ ->
                                        growPx = (fromGrow * (1f - f))
                                            .coerceAtLeast(-dipMaxPx)
                                        downPx = (fromDown * (1f - f)).coerceAtLeast(0f)
                                    }
                                    growPx = 0f
                                    downPx = 0f
                                }
                            }
                        }
                    )
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(width = 38.dp, height = 4.5.dp)
                            .background(
                                colors.onSurfaceVariant.copy(alpha = 0.35f),
                                RoundedCornerShape(50)
                            )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
          }
        }
    }
}

@Composable
internal fun PlaylistRow(
    cover: QueueCover,
    isCurrent: Boolean,
    blurred: Boolean,
    onClick: () -> Unit
) {
    // 面板回到浅色玻璃（surfaceContainerLow），行内文字重新跟主题走。
    val accent = MaterialTheme.colorScheme.primary
    val rowModifier = Modifier
        .fillMaxWidth()
        // 行高固定：面板整体高度是「行高 × 行数」算出来的，行高一变就会算错、露出空档。
        .height(PlaylistRowHeight)
        .padding(horizontal = 12.dp, vertical = 2.dp)
        .clip(RoundedCornerShape(14.dp))
        .then(
            if (isCurrent) Modifier.background(accent.copy(alpha = 0.18f))
            else Modifier
        )
        .clickable(onClick = onClick)
        // Blur the entire row in one pass, with space for the edges to feather.
        .then(if (blurred) Modifier.blur(6.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier)
        .padding(horizontal = 8.dp, vertical = 8.dp)

    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverImage(
                path = cover.artworkPath,
                placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(cover.songId),
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                contentDescription = null,
                corner = 10.dp,
                animateSwitch = false
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                // 用户 2026-11-05：歌名粗细对齐首页「私人专属好歌」那一栏（bodyMedium / Normal），
                // 当前播放不再用 SemiBold 加粗（之前看起来比首页歌名粗一档），改用主题色区分。
                Text(
                    text = cover.title,
                    color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cover.artist.ifBlank { "未知作者" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = formatTime(cover.durationMs),
            color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/** 面板右上角的模式胶囊：显示当前模式，点一下按 顺序→倒序→单曲→随机 循环。 */
@Composable
internal fun ModeChip(mode: PlayMode, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = modeIcon(mode),
            contentDescription = mode.label,
            tint = colors.primary,
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer { if (mode == PlayMode.REVERSE) scaleX = -1f }
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = mode.label,
            color = colors.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}


/** Local queues use the service sequence. Cloud queues share the full prefetch plan. */
@Composable
internal fun rememberOrderedQueue(queue: List<QueueCover>, mode: PlayMode): List<QueueCover> {
    val sequence by PlaybackOrderBus.sequence.collectAsStateWithLifecycle()
    val remote by PlaybackOrderBus.remotePlan.collectAsStateWithLifecycle()
    return remember(queue, mode, sequence, remote) {
        com.pocket.tune.player.orderedCovers(queue, mode, sequence, remote)
    }
}

/** 模式图标：倒序沿用「顺序」图标的水平镜像（与经典播放页保持一致）。 */
internal fun modeIcon(mode: PlayMode) = when (mode) {
    PlayMode.SHUFFLE -> ShuffleIcon
    else -> SequentialIcon
}

/** 视频窗口兜底宽高比：没有画面信息（纯音频）时用竖屏 3:4。 */
internal const val VideoWindowAspect = 3f / 4f

/** 真实画面比例可用范围：太窄/太宽的视频仍按这个范围夹住，保证控制条永远在屏幕内。 */
private const val MinVideoWindowAspect = 0.5f
private const val MaxVideoWindowAspect = 2.1f

private val VideoSidePadding = 20.dp

/** 翻页途中邻页的兜底底色（背景层压在最下面，交界过渡带也压回这个颜色）。 */
private val VideoUndecoratedBase = Color(0xFF141316)

/** 上下滑动多少 dp 才算一次切歌（防误触）。 */
private const val VideoSwipeSwitchPx = 64f
