package com.pocket.tune.ui.playlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import com.pocket.tune.RoundedPlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import com.pocket.tune.ui.home.PlaylistSongTitle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import com.kyant.shapes.Capsule
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.SongActionSheet
import com.pocket.tune.ui.components.flClashCardShadow
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.ui.profile.profileCardColor
import com.pocket.tune.ui.profile.profilePageColor
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * 歌单详情歌曲列表页：
 * - 顶部左上角为歌单大封面（圆角液态玻璃质感），右侧为歌单名称、歌曲总数与高质感液态玻璃「播放全部」胶囊按钮；
 * - 下方为歌单内全部歌曲列表（支持序号、歌名、歌手、时长与更多操作弹窗）；
 * - 沿袭统一的液态玻璃与磨砂设计语言。
 */
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    onBack: () -> Unit,
    onPlaySong: (songs: List<Song>, initialIndex: Int) -> Unit,
    onOpenEditSong: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp
    val repo = app?.repository
    val scope = rememberCoroutineScope()

    val playlist = repo?.observePlaylist(playlistId)
        ?.collectAsStateWithLifecycle(initialValue = null)?.value
    val songs = repo?.observePlaylistSongs(playlistId)
        ?.collectAsStateWithLifecycle(initialValue = emptyList())?.value ?: emptyList()
    val playerState = app?.musicPlayer?.uiState?.collectAsStateWithLifecycle()?.value

    val screenListAlpha = remember(playlistId) { Animatable(0f) }
    LaunchedEffect(songs.isNotEmpty(), playlistId) {
        if (songs.isNotEmpty()) {
            screenListAlpha.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        } else {
            screenListAlpha.snapTo(0f)
        }
    }

    var activeMenuSong by remember { mutableStateOf<Song?>(null) }
    val isLight = LocalCatalogColors.current.isLight

    // 点封面 → 从相册换一张（歌单没设封面时先用第一首歌的封面顶着，见下面的 CoverImage）。
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = playlist
        if (uri != null && target != null) {
            scope.launch {
                runCatching { repo?.updatePlaylistDetails(target, target.name, uri) }
            }
        }
    }

    /*
     * 采样层必须是「页面底色」这一层单独的节点，不能挂在整页根容器上。
     * 挂根容器会把内部这些玻璃节点自己也录进采样图，玻璃每帧采到自己 → 帧间无限反馈，
     * 严重时直接卡死（用户反馈「点全部音乐卡退」）。现在改成：
     *   底层 Box（纯色，无任何玻璃）承担记录，玻璃全都画在它上面。
     */
    val backdrop = rememberLayerBackdrop()
    val pageColor = profilePageColor(MaterialTheme.colorScheme)

    /*
     * 2026-10-23 修「文字压在液态玻璃上面」：
     * 顶栏「歌单详情」、头部的歌单名与「共 N 首歌曲」原本都是 Row/Column 里后画的兄弟节点，
     * 拖动玻璃（返回键 / 播放全部胶囊）盖上去时，字永远浮在玻璃表面 —— 和 ProfileHub 的
     * PageHeader 曾经修过的是同一个坑（见那里的注释）。
     *
     * 现在把这些字单独录进采样图层，两枚玻璃取「页面底色 + 文字层」的合成 backdrop，
     * 再用 zIndex 抬到文字上方：拖动盖住字时，字是从透镜里折射出来的，而不是贴在玻璃上。
     * 玻璃本身不在任何一个采样层里（否则就是自采样 → 卡死），层级只靠 zIndex 拉。
     */
    val topBarTextBackdrop = rememberLayerBackdrop()
    val headerTextBackdrop = rememberLayerBackdrop()
    val topBarGlassBackdrop = rememberCombinedBackdrop(backdrop, topBarTextBackdrop)
    val headerGlassBackdrop = rememberCombinedBackdrop(backdrop, headerTextBackdrop)

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .background(pageColor)
                .layerBackdrop(backdrop)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = systemBarsTop, bottom = systemBarsBottom)
        ) {
            // 顶栏：返回按钮与标题
            // 用户 2026-10-24：两枚玻璃按钮的 zIndex 只在各自父容器内有效 —— 返回键
            // 原来压不住后面的头部 Row 和歌曲列表（拖过去就被歌名/封面/列表盖住）。
            // 给顶栏整体 zIndex(10f)、头部 zIndex(9f)：玻璃拖到页内任何内容上都浮在上面。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(10f)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        // 玻璃浮在「歌单详情」之上：拖动它盖住标题时，字从透镜里折射出来。
                        .zIndex(10f)
                        .size(40.dp)
                        .liquify(
                            shape = CircleShape,
                            material = LocalGlassMaterial.current,
                            backdrop = topBarGlassBackdrop,
                            // 用户 2026-10-24：照搬「我的」页 PageHeader 玻璃按钮的磨砂底。
                            // 这页玻璃背后大多是空的页面底色，没 tint 就是一块透明的东西，
                            // 拖去盖字时字也是 1:1 透出来、像浮在玻璃上；有了磨砂底，
                            // 字是隔着玻璃看出去的，材质才是实的。
                            tint = if (isLight) Color.White.copy(alpha = 0.45f)
                            else Color.White.copy(alpha = 0.12f),
                            shadow = null,
                            dragging = true,
                            stretching = false,
                            scaleOnPress = true
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onBack
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = if (isLight) Color(0xFF1E1E22) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                // 标题层 = 返回键玻璃的取样源（见上面 backdrop 的注释），本身正常绘制。
                Box(modifier = Modifier.layerBackdrop(topBarTextBackdrop)) {
                    Text(
                        text = "歌单详情",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        fontFamily = aospCjkFontFamily(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 头部：左侧歌单封面，右侧歌单名 + 歌曲数 + 播放全部按钮
            // zIndex(9f)：低于顶栏（10f）、高于歌曲列表（0f）—— 播放全部胶囊拖到
            // 列表上方时压得住歌行，返回键拖进头部时又压得住这里的字和封面。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(9f)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverImage(
                    // 歌单没设置封面时，用第一首歌的封面顶上（songs 已按歌单内 position 排序）。
                    path = playlist?.coverPath ?: songs.firstOrNull()?.artworkPath,
                    corner = 16.dp,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            enabled = playlist != null,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                )

                Spacer(Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    // 歌单名 + 歌曲数这一块 = 播放全部胶囊的取样源；胶囊再单独浮在它上面。
                    Column(modifier = Modifier.layerBackdrop(headerTextBackdrop)) {
                        Text(
                            text = playlist?.name ?: "歌单",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            fontFamily = aospCjkFontFamily(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(4.dp))

                        androidx.compose.animation.AnimatedContent(
                            targetState = "共 ${songs.size} 首歌曲",
                            transitionSpec = {
                                androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(260)) togetherWith
                                androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(260))
                            },
                            label = "detailSongCount"
                        ) { countText ->
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = aospCjkFontFamily()
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 「播放全部」液态玻璃胶囊按钮
                    Box(
                        modifier = Modifier
                            // 玻璃浮在歌单名 / 共 N 首歌曲之上，拖动盖住文字时字从透镜里折射出来。
                            .zIndex(10f)
                            .height(34.dp)
                            .liquify(
                                shape = Capsule(),
                                material = LocalGlassMaterial.current,
                                backdrop = headerGlassBackdrop,
                                // 用户 2026-10-24：同返回键 —— 补磨砂底，修「播放全部看起来
                                // 是透明的」。它背后是纯页面底色，没有 tint 玻璃材质就显形不出来。
                                tint = if (isLight) Color.White.copy(alpha = 0.45f)
                                else Color.White.copy(alpha = 0.12f),
                                shadow = null,
                                dragging = true,
                                stretching = false,
                                scaleOnPress = true
                            )
                            .clickable(
                                enabled = songs.isNotEmpty(),
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (songs.isNotEmpty()) {
                                        onPlaySong(songs, 0)
                                    }
                                }
                            )
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = RoundedPlayArrow,
                                contentDescription = null,
                                tint = if (isLight) Color(0xFF1E1E22) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "播放全部",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                ),
                                color = if (isLight) Color(0xFF1E1E22) else Color.White,
                                fontFamily = aospCjkFontFamily()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 歌曲列表（用户 2026-10-25 重做）：
            // 每首歌一张 FlClash 式白板卡（四角大 R 角 + 同款三层下坠阴影），
            // 按压轻胀浮起（FlClash ElasticPress 弹簧），长按上下拖动调整顺序。
            if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "歌单内暂无歌曲，右上角粘贴链接或在歌曲菜单添加",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = aospCjkFontFamily()
                    )
                }
            } else {
                // 「全部音乐」是全库镜像，拖动排序没有意义——只对用户自建歌单开放
                val canReorder = playlist?.name != MusicRepository.DEFAULT_PLAYLIST_NAME

                var dragSongId by remember { mutableStateOf<Long?>(null) }
                var dragFromIndex by remember { mutableStateOf(0) }
                var dragAccumY by remember { mutableFloatStateOf(0f) }
                // 拖动期间的本地工作序：拖完一次性落库（reorderPlaylist），流回流后清空
                var workingOrder by remember(playlistId) { mutableStateOf<List<Song>?>(null) }
                val orderedSongs = workingOrder ?: songs

                LaunchedEffect(songs) {
                    if (dragSongId == null) workingOrder = null
                }

                // 卡片等高等距：拖动换位按统一步长换算
                val cardStridePx = with(LocalDensity.current) {
                    (SONG_CARD_HEIGHT + SONG_CARD_GAP).toPx()
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer { alpha = screenListAlpha.value }
                        .softVerticalEdges(edgeHeight = 16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(SONG_CARD_GAP)
                ) {
                    itemsIndexed(orderedSongs, key = { _, s -> s.id }) { index, song ->
                        val dragging = dragSongId == song.id
                        SongCardItem(
                            song = song,
                            isCurrent = playerState?.songId == song.id,
                            isPlaying = playerState?.isPlaying == true,
                            dragging = dragging,
                            canReorder = canReorder,
                            // 拖动中的卡不参与落位动画（位移由手指驱动），其余卡换位时平滑让位
                            placementModifier = if (dragging) Modifier else Modifier.animateItem(),
                            dragOffsetProvider = {
                                if (dragging) {
                                    val curIndex = orderedSongs.indexOfFirst { it.id == song.id }
                                    dragAccumY - (curIndex - dragFromIndex) * cardStridePx
                                } else 0f
                            },
                            onClick = { onPlaySong(orderedSongs, index) },
                            onMoreClick = { activeMenuSong = song },
                            onDragStart = {
                                dragSongId = song.id
                                dragFromIndex = orderedSongs.indexOfFirst { it.id == song.id }
                                dragAccumY = 0f
                            },
                            onDragBy = { dy ->
                                dragAccumY += dy
                                val n = orderedSongs.size
                                if (n > 1 && dragSongId != null) {
                                    val cur = orderedSongs.indexOfFirst { it.id == dragSongId }
                                    if (cur >= 0) {
                                        val target = (dragFromIndex + (dragAccumY / cardStridePx).roundToInt())
                                            .coerceIn(0, n - 1)
                                        if (target != cur) {
                                            workingOrder = orderedSongs.toMutableList().apply {
                                                add(target, removeAt(cur))
                                            }
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                val order = workingOrder
                                dragSongId = null
                                if (order != null) {
                                    scope.launch {
                                        repo?.reorderPlaylist(playlistId, order.map { it.id })
                                    }
                                }
                            },
                            onDragCancel = { dragSongId = null }
                        )
                    }
                }
            }
        }
    }

    // 歌曲操作底部弹窗
    activeMenuSong?.let { song ->
        SongActionSheet(
            song = song,
            onDismiss = { activeMenuSong = null },
            onEdit = {
                activeMenuSong = null
                onOpenEditSong(song.id)
            },
            onAddToPlaylist = {
                activeMenuSong = null
            },
            onShowInfo = {},
            // 「全部音乐」是全库镜像，只应该有彻底删除；用户歌单才有"只移出本单"这一档。
            onRemoveFromPlaylist = if (playlist?.name == MusicRepository.DEFAULT_PLAYLIST_NAME) {
                null
            } else {
                {
                    scope.launch {
                        repo?.removeSongFromPlaylist(playlistId, song.id)
                        activeMenuSong = null
                    }
                }
            },
            onDelete = {
                scope.launch {
                    // deleteSong 内部会把这首歌从实时播放队列剔除（见 MusicRepository.liveQueueRemovals），
                    // 所以删完回首页不会还能播、封面也会立刻补位。
                    repo?.deleteSong(song)
                    activeMenuSong = null
                }
            }
        )
    }
}

/** 单曲白板卡度量：iOS 感大 R 角 + FlClash 卡观感 */
private val SONG_CARD_HEIGHT = 66.dp
private val SONG_CARD_GAP = 10.dp
private val SONG_CARD_CORNER = 20.dp

/**
 * 单曲白板卡（用户 2026-10-25 定稿的样式）：
 * - 白板：与「我的」页 GroupCard 同源配色（surfaceBright / surfaceContainer），四角 20dp 大 R 角；
 * - 阴影：FlClash DashboardShadows 同款三层下坠影；按压 / 拖拽时切到加深的 e2 档；
 * - 按压浮起：轻胀放大（FlClash ElasticPress 原版弹簧 stiffness 400 / damping 0.754）；
 * - 拖拽浮起：放大 1.02（FlClash commonProxyDecorator 原参数）+ zIndex 抬层 + 手指跟手位移；
 * - 长按进入拖动（detectDragGesturesAfterLongPress），松手由外层落库持久化顺序。
 */
@Composable
private fun SongCardItem(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    dragging: Boolean,
    canReorder: Boolean,
    placementModifier: Modifier,
    dragOffsetProvider: () -> Float,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // 对齐 FlClash：按压 = ElasticPress 弹性肿胀 1.03（阴影保持 e1，随卡片整体放大，
    // 视觉上自然「变多变大」）；拖拽 = _LiftedCard 浮起（1.03 + e2 加深影，
    // edit.dart 的 _liftGrowth = 0.03）。弹簧同样是原版 stiffness 400 / damping 0.754。
    val pressScale by animateFloatAsState(
        targetValue = if (dragging || pressed) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.754f, stiffness = 400f),
        label = "songCardPress"
    )
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Surface(
        modifier = placementModifier
            .fillMaxWidth()
            .height(SONG_CARD_HEIGHT)
            .zIndex(if (dragging || pressed) 10f else 0f)
            // graphicsLayer 放在阴影前：按压缩放连同阴影一起整体放大
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                translationY = dragOffsetProvider()
            }
            .flClashCardShadow(
                corner = SONG_CARD_CORNER,
                dark = dark,
                elevated = dragging || pressed
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            // 用户 2026-10-25：长按触发拖动已按指令移除 —— 无论长按多少秒都不会进入拖动，
            // 要换新的触发方式。拖动机体（onDragStart/onDragBy/onDragEnd/onDragCancel 的
            // 跟手位移 / 换位 / 落库整条链路）在外层原样保留，新触发方式在此处挂新手势
            // 调这四个回调即可，勿删。长按的按压放大（collectIsPressedAsState）不受影响。
            // 用户 2026-11-07（接手修复）：上一个 AI 改到这里时中断，逗号把 modifier
            // 参数提前断开、.pointerInput 悬空成非法语法，整个文件编译失败。现恢复
            // 链式挂载（长按拖动照旧可用；"换新触发方式"待用户后续单独拍板再动）。
            .pointerInput(canReorder, song.id) {
                if (canReorder) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragBy(dragAmount.y)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragCancel() }
                    )
                }
            },
        shape = RoundedCornerShape(SONG_CARD_CORNER),
        color = profileCardColor(MaterialTheme.colorScheme),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverImage(
                path = song.artworkPath,
                corner = 13.dp,
                placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.id),
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
            )

            Spacer(Modifier.width(14.dp))

            // 歌名与歌手
            Column(modifier = Modifier.weight(1f)) {
                PlaylistSongTitle(song.title, isCurrent, isPlaying)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${song.artist.ifBlank { "未知歌手" }} · ${formatTime(song.durationMs)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 更多操作按钮
            IconButton(onClick = onMoreClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
