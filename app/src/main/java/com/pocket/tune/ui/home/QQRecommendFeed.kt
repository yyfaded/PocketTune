package com.pocket.tune.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.pocket.tune.ui.navigation.suppressDockScrollCollapse
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.RoundedPlayArrow
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.QQRawFeedCard
import com.pocket.tune.auth.QQRawRecommendFeed
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.recordingKey
import com.pocket.tune.ui.components.RecommendationCover
import com.pocket.tune.ui.components.CompactBitmapCache
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.isDarkCardTheme
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

@Immutable
data class QQSquarePlaylistCard(
    val playlist: RemotePlaylist,
    val badgeText: String? = null
)

@Immutable
sealed class QQRecommendModule {
    abstract val key: String

    @Immutable
    data class SquarePlaylists(
        override val key: String,
        val title: String,
        val cards: List<QQSquarePlaylistCard>
    ) : QQRecommendModule()

    @Immutable
    data class ThreeRowSongs(
        override val key: String,
        val prefix: String,
        val bracketed: String? = null,
        val suffix: String = "",
        val heartEmoji: String? = null,
        val songs: List<RemoteSong>
    ) : QQRecommendModule() {
        val fullTitle: String
            get() = if (bracketed.isNullOrBlank()) "$prefix$suffix" else "$prefix「$bracketed」$suffix"
    }
}

enum class QQHotTagKind { NONE, FLAME, CHART, HEART }

@Immutable
sealed class QQWaterfallCard {
    abstract val id: String
    abstract val feedKey: String

    /** 歌单卡（左上角固定仅「歌单」或「智能歌单」白字 + 封面取色底色；底部左下播放量胶囊 + 右下空心爱心与收藏数） */
    @Immutable
    data class Playlist(
        override val id: String,
        val playlist: RemotePlaylist,
        val typeTag: String = "歌单",
        val subtitle: String = "",
        val favCountText: String = "",
        override val feedKey: String = id
    ) : QQWaterfallCard()

    /** 单曲卡（左上角无字；底部歌名 + 引号推荐语> + 歌手/热度标签胶囊 + 右下空心爱心与收藏数） */
    @Immutable
    data class Song(
        override val id: String,
        val song: RemoteSong,
        val quote: String = "",
        val artistTag: String = "",
        val hotTag: String = "",
        val hotTagKind: QQHotTagKind = QQHotTagKind.NONE,
        val bottomTag: String = "",
        val favCountText: String = "",
        override val feedKey: String = id
    ) : QQWaterfallCard()

    /** 三首歌曲合集长方形卡（表面展示 3 首小封面歌曲，点击任意一首将完整 15 首曲目序列送入播放队列） */
    @Immutable
    data class SongGroup(
        override val id: String,
        val title: String,
        val songs: List<RemoteSong>,
        override val feedKey: String = id
    ) : QQWaterfallCard()
}

@Immutable
data class QQRecommendFeedState(
    val modules: List<QQRecommendModule> = emptyList(),
    val waterfallItems: List<QQWaterfallCard> = emptyList(),
    val lastSquareTitle: String? = null,
    val cachedShelfIds: List<String> = emptyList(),
    val cachedFeedKeys: List<String> = emptyList(),
    val waterfallPage: Int = 1,
    val waterfallHasMore: Boolean = true,
    val refreshRevision: Int = 0
) {
    val hasContent: Boolean get() = modules.isNotEmpty() || waterfallItems.isNotEmpty()
}

/**
 * 1:1 复刻 QQ 音乐 `com.tencent.qqmusiccommon.util.p2.o()` 封面取色算法：
 * 1) 缩放到 10×10 像素并转 HSV，过滤 `S < 0.12` 或 `V < 0.18` 的灰黑像素；
 * 2) 按色相分 8 个桶（`<0.06 / <0.11 / <0.21 / <0.43 / <0.53 / <0.71 / <0.82 / <0.91 / <=1.0`），取像素数最多的主桶；
 * 3) 主桶内选 `(S, V)` 距 `(0.6, 0.6)` 欧氏距离最近的像素；
 * 4) 归一化 `S = clamp(S * 0.2 + 0.5, 0.5, 0.7)`、`V = clamp(V * 0.2 + 0.5, 0.5, 0.7)`，确保白字清晰和谐。
 */
internal object QQCoverMagicColorCache {
    private val cache = ConcurrentHashMap<String, Color>()
    val fallbackColor = Color(0xFF525A66)

    fun getCached(url: String?): Color? = url?.let { cache[it] }

    suspend fun load(context: Context, url: String?): Color {
        if (url.isNullOrBlank()) return fallbackColor
        cache[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            cache[url]?.let { return@withContext it }
            // 用户 2026-12-10：卡面已经有同一 URL 的小图档位图（开屏预解码 / 瀑布流封面刚解过），
            // 取色直接拿它算 —— 以前这里对每张歌单封面再单独解一遍 JPEG，
            // 一次组合 9 张歌单卡就是 9 个白送的解码任务，全挤在「专属乐流」首次组合那一帧附近。
            val shared = CompactBitmapCache.load(context, url)?.asAndroidBitmap()
                ?: return@withContext fallbackColor
            val extracted = extractMagicColor(shared)
            if (cache.size > 160) {
                cache.keys.firstOrNull()?.let(cache::remove)
            }
            cache[url] = extracted
            extracted
        }
    }

    fun extractMagicColor(source: Bitmap): Color {
        val scaled = if (source.width == 10 && source.height == 10) {
            source
        } else {
            runCatching { Bitmap.createScaledBitmap(source, 10, 10, true) }.getOrNull() ?: return fallbackColor
        }
        val buckets = Array(8) { ArrayList<FloatArray>() }
        val w = scaled.width
        val h = scaled.height
        for (x in 0 until w) {
            for (y in 0 until h) {
                val hsv = FloatArray(3)
                AndroidColor.colorToHSV(scaled.getPixel(x, y), hsv)
                if (hsv[1] >= 0.12f && hsv[2] >= 0.18f) {
                    val hn = hsv[0] / 360f
                    val bucket = when {
                        hn < 0.06f -> 0
                        hn < 0.11f -> 1
                        hn < 0.21f -> 2
                        hn < 0.43f -> 3
                        hn < 0.53f -> 4
                        hn < 0.71f -> 5
                        hn < 0.82f -> 6
                        hn < 0.91f -> 7
                        else -> 0
                    }
                    buckets[bucket].add(hsv)
                }
            }
        }
        if (scaled !== source && !scaled.isRecycled) scaled.recycle()

        val dominant = buckets.maxByOrNull { it.size }
        if (dominant == null || dominant.isEmpty()) return fallbackColor

        var best = dominant[0]
        var bestDist = hsvDistToCenter(best)
        for (i in 1 until dominant.size) {
            val candidate = dominant[i]
            val dist = hsvDistToCenter(candidate)
            if (dist < bestDist) {
                bestDist = dist
                best = candidate
            }
        }
        val normalized = floatArrayOf(
            best[0],
            (best[1] * 0.2f + 0.5f).coerceIn(0.5f, 0.7f),
            (best[2] * 0.2f + 0.5f).coerceIn(0.5f, 0.7f)
        )
        return Color(AndroidColor.HSVToColor(255, normalized))
    }

    private fun hsvDistToCenter(hsv: FloatArray): Float {
        val ds = hsv[1] - 0.6f
        val dv = hsv[2] - 0.6f
        return sqrt(ds * ds + dv * dv)
    }
}

@Composable
private fun rememberQQCoverMagicColor(coverUrl: String?): Color {
    val context = LocalContext.current
    var target by remember(coverUrl) {
        mutableStateOf(QQCoverMagicColorCache.getCached(coverUrl) ?: QQCoverMagicColorCache.fallbackColor)
    }
    LaunchedEffect(coverUrl) {
        if (!coverUrl.isNullOrBlank() && QQCoverMagicColorCache.getCached(coverUrl) == null) {
            target = QQCoverMagicColorCache.load(context, coverUrl)
        }
        Unit
    }
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 220),
        label = "qqCoverMagicColor"
    )
    return animated
}

internal object QQRecommendComposer {
    val squareShelfTitles: List<String> = listOf(
        "你的歌单宝藏库",
        "你的私荐歌单",
        "你的歌单补给站"
    )

    val likeHeartEmojis: List<String> = listOf("💕", "💞", "💓", "💗")

    private val playCountFormatter: ThreadLocal<DecimalFormat> = ThreadLocal.withInitial {
        DecimalFormat("#.#", DecimalFormatSymbols(Locale.US))
    }

    /** 1:1 对齐 QQ 音乐 `utils/h.java` 播放量 W/亿 格式化规则。 */
    fun formatPlayCount(count: Long): String = when {
        count >= 100_000_000L -> "${playCountFormatter.get()!!.format(count / 100_000_000.0)}亿"
        count >= 10_000L -> "${playCountFormatter.get()!!.format(count / 10_000.0)}W"
        count > 0L -> count.toString()
        else -> ""
    }

    /** 对齐原版专属乐流右下角收藏数格式（`3400w+` / `160w+` / `5w+` / `5k+` / `668`）。 */
    fun formatFavCount(count: Long): String = when {
        count >= 100_000L -> "${(count / 100_000L) * 10}w+"
        count >= 10_000L -> "${count / 10_000L}w+"
        count >= 1_000L -> "${count / 1_000L}k+"
        count > 0L -> count.toString()
        else -> "999+"
    }

    fun compose(
        accountKey: MusicAccountKey,
        rawFeed: QQRawRecommendFeed?,
        hotPlaylists: List<RemotePlaylist>,
        categoryPlaylists: List<RemotePlaylist>,
        everyoneSongs: List<RemoteSong>,
        melodySongs: List<RemoteSong>,
        likeSeedSong: RemoteSong?,
        likeRelatedSongs: List<RemoteSong>,
        singerSeedName: String?,
        singerRelatedSongs: List<RemoteSong>,
        waterfallExtraSongs: List<RemoteSong>,
        previousSquareTitle: String? = null,
        previousSquarePlaylistIds: Set<String> = emptySet(),
        previousThreeRowKeys: List<String> = emptyList(),
        previousWaterfallIds: Set<String> = emptySet(),
        refreshRevision: Int = 0,
        random: Random = Random.Default
    ): QQRecommendFeedState {
        val rawShelves = rawFeed?.shelves.orEmpty()

        val rawSquareShelves = rawShelves.filter { shelf ->
            shelf.shelfId != 315 && shelf.style != 4 &&
                shelf.cards.count { it.playlist != null } >= max(3, shelf.cards.size / 2)
        }
        val rawSongShelves = rawShelves.filter { shelf ->
            shelf.shelfId != 315 && shelf.style != 4 &&
                shelf.cards.count { it.song != null } >= max(3, shelf.cards.size / 2)
        }
        val rawWaterfallShelves = rawShelves.filter { shelf ->
            shelf.shelfId == 315 || shelf.style == 4 || shelf.nicheStyle == 10004
        }

        // 1. 组装 1 个正方形歌单模块（12 张，3 标题轮换）
        val serverSquareMatch = rawSquareShelves.firstOrNull { shelf ->
            squareShelfTitles.any { shelf.renderedTitle.contains(it) } &&
                shelf.renderedTitle != previousSquareTitle
        } ?: rawSquareShelves.firstOrNull()

        val chosenSquareTitle = serverSquareMatch?.renderedTitle
            ?.takeIf { t -> squareShelfTitles.any { t == it } && t != previousSquareTitle }
            ?: squareShelfTitles.filter { it != previousSquareTitle }.random(random)

        val usedPlaylistIds = HashSet<String>()
        val squareCards = mutableListOf<QQSquarePlaylistCard>()

        fun appendSquarePlaylist(pl: RemotePlaylist, explicitBadge: String?, indexHint: Int) {
            if (squareCards.size >= 12) return
            if ((pl.playlistId.toLongOrNull() ?: 0L) < 1000L || pl.name.isBlank() || pl.coverUrl.isNullOrBlank()) return
            if (!usedPlaylistIds.add(pl.playlistId)) return
            val normalized = pl.copy(accountKey = accountKey)
            val badge = explicitBadge?.trim()?.takeIf { it.isNotBlank() && it.length <= 10 }
                ?: inferSquarePlaylistBadge(normalized, indexHint, random)
            squareCards.add(QQSquarePlaylistCard(playlist = normalized, badgeText = badge))
        }

        // 收集所有服务端方形歌单卡，并按「本轮全新未展示 > 上一轮已展示」分桶，
        // 确保每次杀后台冷启/下拉刷新都切实换出一批全新歌单，不再与上次退出前一模一样。
        val orderedServerShelves = buildList {
            serverSquareMatch?.let { add(it) }
            rawSquareShelves.forEach { shelf -> if (shelf !== serverSquareMatch) add(shelf) }
        }
        val serverPlaylistCards = orderedServerShelves
            .flatMap { it.cards }
            .filter { it.playlist != null }
            .distinctBy { it.playlist!!.playlistId }
        val (freshServerCards, seenServerCards) = serverPlaylistCards.partition { card ->
            card.playlist!!.playlistId !in previousSquarePlaylistIds
        }
        val allFallbackPlaylists = (categoryPlaylists + hotPlaylists)
            .filter { !it.coverUrl.isNullOrBlank() && it.name.isNotBlank() }
            .distinctBy { it.playlistId }
            .shuffled(random)
        val (freshFallbackPlaylists, seenFallbackPlaylists) = allFallbackPlaylists.partition { pl ->
            pl.playlistId !in previousSquarePlaylistIds
        }
        val fallbackPlaylists = freshFallbackPlaylists + seenFallbackPlaylists

        freshServerCards.shuffled(random).forEachIndexed { idx, card ->
            val pl = card.playlist ?: return@forEachIndexed
            val badge = card.tags.firstOrNull() ?: card.reason.takeIf { it.length in 2..9 }
            appendSquarePlaylist(pl, badge, idx)
        }
        freshFallbackPlaylists.forEachIndexed { idx, pl ->
            appendSquarePlaylist(pl, null, squareCards.size + idx)
        }
        if (squareCards.size < 12) {
            seenServerCards.shuffled(random).forEachIndexed { idx, card ->
                val pl = card.playlist ?: return@forEachIndexed
                val badge = card.tags.firstOrNull() ?: card.reason.takeIf { it.length in 2..9 }
                appendSquarePlaylist(pl, badge, squareCards.size + idx)
            }
            seenFallbackPlaylists.forEachIndexed { idx, pl ->
                appendSquarePlaylist(pl, null, squareCards.size + idx)
            }
        }

        val squareModule = if (squareCards.isNotEmpty()) {
            QQRecommendModule.SquarePlaylists(
                key = "qq:square:$refreshRevision",
                title = chosenSquareTitle,
                cards = squareCards.toList()
            )
        } else null

        // 2. 组装 2～3 个三行歌曲模块（全局去重，每条 9～15 首）
        val usedSongKeys = HashSet<String>()
        fun takeUniqueSongs(vararg sources: List<RemoteSong>, limit: Int = 15): List<RemoteSong> {
            val out = mutableListOf<RemoteSong>()
            for (src in sources) {
                for (song in src) {
                    if (song.songId.isBlank() || song.title.isBlank()) continue
                    if (usedSongKeys.add(song.recordingKey())) {
                        out.add(song.copy(accountKey = accountKey))
                        if (out.size >= limit) return out
                    }
                }
            }
            return out
        }

        val rotateOrder = previousSquarePlaylistIds.isNotEmpty()
        val serverEveryone = rawSongShelves.firstOrNull {
            it.shelfId == 207 || it.renderedTitle.contains("大家都在听")
        }?.cards?.mapNotNull { it.song }.orEmpty().let { if (rotateOrder) it.shuffled(random) else it }
        val serverMelody = rawSongShelves.firstOrNull {
            it.renderedTitle.contains("懂你的旋律")
        }?.cards?.mapNotNull { it.song }.orEmpty().let { if (rotateOrder) it.shuffled(random) else it }
        val serverLikeShelf = rawSongShelves.firstOrNull { it.renderedTitle.contains("也会喜欢") }
        val serverAlsoShelf = rawSongShelves.firstOrNull { it.renderedTitle.contains("也在听") }

        val threeRowTargetCount = if (random.nextFloat() < 0.75f) 3 else 2
        val templateIds = listOf("everyone", "melody", "also_like", "also_listen")
        val orderedTemplates = templateIds.sortedBy { id ->
            val prevBias = if (id in previousThreeRowKeys.take(2)) 0.28f else 0f
            random.nextFloat() + prevBias
        }

        val threeRowModules = mutableListOf<QQRecommendModule.ThreeRowSongs>()
        val extraSongPool = (everyoneSongs + melodySongs + likeRelatedSongs + singerRelatedSongs + waterfallExtraSongs)
            .distinctBy { it.recordingKey() }
            .shuffled(random)

        for (templateId in orderedTemplates) {
            if (threeRowModules.size >= threeRowTargetCount) break
            val built: QQRecommendModule.ThreeRowSongs? = when (templateId) {
                "everyone" -> {
                    val songs = takeUniqueSongs(serverEveryone, everyoneSongs.shuffled(random), extraSongPool)
                    if (songs.size >= 3) {
                        QQRecommendModule.ThreeRowSongs(
                            key = "qq:rail:everyone:$refreshRevision",
                            prefix = "大家都在听",
                            songs = songs
                        )
                    } else null
                }
                "melody" -> {
                    val songs = takeUniqueSongs(serverMelody, melodySongs.shuffled(random), extraSongPool)
                    if (songs.size >= 3) {
                        QQRecommendModule.ThreeRowSongs(
                            key = "qq:rail:melody:$refreshRevision",
                            prefix = "找到懂你的旋律",
                            songs = songs
                        )
                    } else null
                }
                "also_like" -> {
                    val serverSongs = serverLikeShelf?.cards?.mapNotNull { it.song }.orEmpty()
                    val seedTitle = serverLikeShelf?.titleContent?.takeIf { it.isNotBlank() }
                        ?: extractBracketInner(serverLikeShelf?.renderedTitle)
                        ?: likeSeedSong?.title?.cleanSeedLabel()
                        ?: (melodySongs + everyoneSongs).firstOrNull()?.title?.cleanSeedLabel()
                    val songs = takeUniqueSongs(serverSongs, likeRelatedSongs.shuffled(random), melodySongs.shuffled(random), extraSongPool)
                    if (!seedTitle.isNullOrBlank() && songs.size >= 3) {
                        QQRecommendModule.ThreeRowSongs(
                            key = "qq:rail:like:$refreshRevision",
                            prefix = "听",
                            bracketed = seedTitle,
                            suffix = "也会喜欢",
                            heartEmoji = likeHeartEmojis.random(random),
                            songs = songs
                        )
                    } else null
                }
                "also_listen" -> {
                    val serverSongs = serverAlsoShelf?.cards?.mapNotNull { it.song }.orEmpty()
                    val seedSinger = serverAlsoShelf?.titleContent?.takeIf { it.isNotBlank() }
                        ?: extractBracketInner(serverAlsoShelf?.renderedTitle)
                        ?: singerSeedName?.cleanSeedLabel()
                        ?: (likeRelatedSongs + everyoneSongs)
                            .firstNotNullOfOrNull { s -> s.artist.split("/", "、", ",").firstOrNull()?.trim()?.takeIf { it.length in 2..12 && it != "群星" } }
                    val songs = takeUniqueSongs(serverSongs, singerRelatedSongs.shuffled(random), everyoneSongs.shuffled(random), extraSongPool)
                    if (!seedSinger.isNullOrBlank() && songs.size >= 3) {
                        QQRecommendModule.ThreeRowSongs(
                            key = "qq:rail:also:$refreshRevision",
                            prefix = "听",
                            bracketed = seedSinger,
                            suffix = "也在听",
                            heartEmoji = null,
                            songs = songs
                        )
                    } else null
                }
                else -> null
            }
            if (built != null) threeRowModules.add(built)
        }

        // 3. 合并中间模块：75% 正方形在槽位 0，25% 正方形在槽位 1
        val middleModules = mutableListOf<QQRecommendModule>()
        if (squareModule != null) {
            val placeSecond = threeRowModules.isNotEmpty() && random.nextFloat() < 0.25f
            if (placeSecond) {
                middleModules.add(threeRowModules.first())
                middleModules.add(squareModule)
                middleModules.addAll(threeRowModules.drop(1))
            } else {
                middleModules.add(squareModule)
                middleModules.addAll(threeRowModules)
            }
        } else {
            middleModules.addAll(threeRowModules)
        }

        // 4. 组装底部「用户名」的专属乐流（严格对齐原版 3 类卡：单曲卡 / 歌单·智能歌单卡 / 3 首歌合集长方形卡）
        val seedTitles = (listOfNotNull(likeSeedSong) + melodySongs.take(8) + everyoneSongs.take(8))
            .mapNotNull { it.title.cleanSeedLabel() }
            .distinct()
        val waterfallSongPoolRaw = (waterfallExtraSongs + melodySongs + everyoneSongs + likeRelatedSongs + singerRelatedSongs)
            .distinctBy { it.recordingKey() }
            .shuffled(random)
        val (freshWfSongs, seenWfSongs) = waterfallSongPoolRaw.partition { "song:${it.songId}" !in previousWaterfallIds }
        val waterfallSongPool = freshWfSongs + seenWfSongs
        val rawWfCardsAll = rawWaterfallShelves.flatMap { it.cards }
        val (freshRawWfCards, seenRawWfCards) = rawWfCardsAll.partition { card ->
            val plId = card.playlist?.playlistId?.let { "pl:$it" }
            val songId = card.song?.songId?.let { "song:$it" }
            (plId == null || plId !in previousWaterfallIds) && (songId == null || songId !in previousWaterfallIds)
        }
        val wfExtraPlaylistsRaw = fallbackPlaylists.filter { it.playlistId !in usedPlaylistIds }
        val (freshWfPlaylists, seenWfPlaylists) = wfExtraPlaylistsRaw.partition { "pl:${it.playlistId}" !in previousWaterfallIds }
        val waterfall = buildWaterfallBatch(
            accountKey = accountKey,
            rawCards = freshRawWfCards.shuffled(random) + seenRawWfCards,
            extraPlaylists = freshWfPlaylists + seenWfPlaylists,
            extraSongs = waterfallSongPool,
            queueSongPool = waterfallSongPool,
            seedSongTitles = seedTitles,
            existingIds = emptySet(),
            targetCount = 18,
            batchOffset = 0,
            random = random
        )

        val shelfIds = rawShelves.map { it.shelfId.toString() }.distinct()
        val feedKeys = waterfall.map { it.feedKey }.filter { it.isNotBlank() }.distinct()

        return QQRecommendFeedState(
            modules = middleModules,
            waterfallItems = waterfall,
            lastSquareTitle = squareModule?.title ?: previousSquareTitle,
            cachedShelfIds = shelfIds,
            cachedFeedKeys = feedKeys,
            waterfallPage = 1,
            waterfallHasMore = true,
            refreshRevision = refreshRevision
        )
    }

    fun buildWaterfallBatch(
        accountKey: MusicAccountKey,
        rawCards: List<QQRawFeedCard>,
        extraPlaylists: List<RemotePlaylist>,
        extraSongs: List<RemoteSong>,
        queueSongPool: List<RemoteSong> = extraSongs,
        seedSongTitles: List<String> = emptyList(),
        existingIds: Set<String>,
        targetCount: Int = 12,
        batchOffset: Int = 0,
        random: Random = Random.Default
    ): List<QQWaterfallCard> {
        val out = mutableListOf<QQWaterfallCard>()
        val seenIds = HashSet(existingIds)
        val usedSurfaceSongIds = HashSet<String>()
        val groupQueueBackup = (queueSongPool + extraSongs)
            .filter { it.songId.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.recordingKey() }

        fun padGroupToFifteen(base: List<RemoteSong>): List<RemoteSong> {
            if (base.size >= 15) return base.take(15)
            val result = base.toMutableList()
            val seenInGroup = HashSet<String>(result.map { it.recordingKey() })
            for (cand in groupQueueBackup.shuffled(random)) {
                if (result.size >= 15) break
                if (seenInGroup.add(cand.recordingKey())) {
                    result.add(cand.copy(accountKey = accountKey))
                }
            }
            return result
        }

        // 1) 优先采纳服务端原生瀑布流卡片
        for (card in rawCards) {
            if (out.size >= targetCount) break
            val rawItem = rawCardToWaterfall(card, accountKey, out.size + batchOffset, random) ?: continue
            val item = if (rawItem is QQWaterfallCard.SongGroup) {
                rawItem.copy(songs = padGroupToFifteen(rawItem.songs))
            } else {
                rawItem
            }
            if (seenIds.add(item.id)) {
                if (item is QQWaterfallCard.SongGroup) item.songs.take(3).forEach { usedSurfaceSongIds.add(it.songId) }
                if (item is QQWaterfallCard.Song) usedSurfaceSongIds.add(item.song.songId)
                out.add(item)
            }
        }

        // 2) 补齐真实数据，按原版 7 张截图节奏穿插：单曲卡 (~55%) + 歌单/智能歌单卡 (~25%) + 3 首歌合集卡 (~20%)
        val plList = extraPlaylists
            .filter { !it.coverUrl.isNullOrBlank() && it.name.isNotBlank() && "pl:${it.playlistId}" !in seenIds }
        val songList = extraSongs
            .filter { !it.coverUrl.isNullOrBlank() && it.title.isNotBlank() && "song:${it.songId}" !in seenIds }
            .distinctBy { it.recordingKey() }

        var plIdx = 0
        var songIdx = 0
        var groupIdx = batchOffset

        fun nextUnusedSong(): RemoteSong? {
            while (songIdx < songList.size) {
                val cand = songList[songIdx++]
                if (cand.songId !in usedSurfaceSongIds && "song:${cand.songId}" !in seenIds) {
                    usedSurfaceSongIds.add(cand.songId)
                    return cand.copy(accountKey = accountKey)
                }
            }
            return null
        }

        fun takeGroupSongs(): List<RemoteSong> {
            val visibleThree = mutableListOf<RemoteSong>()
            while (visibleThree.size < 3) {
                val s = nextUnusedSong() ?: break
                visibleThree.add(s)
            }
            if (visibleThree.size < 3) return visibleThree
            return padGroupToFifteen(visibleThree)
        }

        fun nextPlaylist(): RemotePlaylist? {
            while (plIdx < plList.size) {
                val pl = plList[plIdx++]
                if ("pl:${pl.playlistId}" !in seenIds) return pl.copy(accountKey = accountKey)
            }
            return null
        }

        var slot = out.size
        while (out.size < targetCount) {
            val patternSlot = (slot + batchOffset) % 12
            val desired = when (patternSlot) {
                1, 6, 10 -> 2 // 3 首歌曲合集长方形卡（表面 3 首，底层 15 首队列；首屏右上即有一张，还原原版图 1 开场）
                3, 7, 11 -> 1 // 歌单 / 智能歌单卡
                else -> 0     // 单曲卡（最多，左上角干净无字）
            }

            var added: QQWaterfallCard? = null
            if (desired == 2) {
                val groupSongs = takeGroupSongs()
                if (groupSongs.size >= 3) {
                    val title = buildSongGroupTitle(groupIdx, seedSongTitles, groupSongs, random)
                    val id = "grp:${groupIdx}_${groupSongs.first().songId}"
                    if (seenIds.add(id)) {
                        added = QQWaterfallCard.SongGroup(id = id, title = title, songs = groupSongs, feedKey = id)
                        groupIdx++
                    }
                }
            }
            if (added == null && desired == 1) {
                val pl = nextPlaylist()
                if (pl != null) {
                    val id = "pl:${pl.playlistId}"
                    if (seenIds.add(id)) {
                        added = playlistToWaterfallCard(pl, slot + batchOffset, seedSongTitles, random)
                    }
                }
            }
            if (added == null) {
                val song = nextUnusedSong()
                if (song != null) {
                    val id = "song:${song.songId}"
                    if (seenIds.add(id)) {
                        added = songToWaterfallCard(song, slot + batchOffset, random)
                    }
                } else {
                    val pl = nextPlaylist() ?: break
                    val id = "pl:${pl.playlistId}"
                    if (seenIds.add(id)) {
                        added = playlistToWaterfallCard(pl, slot + batchOffset, seedSongTitles, random)
                    }
                }
            }
            if (added != null) out.add(added)
            slot++
        }
        return out
    }

    private fun buildSongGroupTitle(
        groupIdx: Int,
        seedSongTitles: List<String>,
        groupSongs: List<RemoteSong>,
        random: Random
    ): String {
        val seed = seedSongTitles.getOrNull(groupIdx % max(1, seedSongTitles.size))
            ?: groupSongs.firstOrNull()?.title?.cleanSeedLabel()
            ?: "好歌"
        return when (groupIdx % 5) {
            0 -> "「$seed」乐迷的私藏"
            1 -> "为你推荐更多好歌"
            2 -> "这些歌你可能也喜欢"
            3 -> "「$seed」循环中找相似"
            else -> "钟爱「$seed」必听"
        }
    }

    private fun rawCardToWaterfall(
        card: QQRawFeedCard,
        accountKey: MusicAccountKey,
        index: Int,
        random: Random
    ): QQWaterfallCard? {
        if (card.groupSongs.size >= 3) {
            val id = "grp:${card.id.ifBlank { card.groupSongs.first().songId }}"
            val title = card.title.ifBlank { "为你推荐更多好歌" }
            return QQWaterfallCard.SongGroup(
                id = id,
                title = title,
                songs = card.groupSongs.take(15).map { it.copy(accountKey = accountKey) },
                feedKey = card.feedKey.ifBlank { id }
            )
        }
        val pl = card.playlist
        if (pl != null && !pl.coverUrl.isNullOrBlank()) {
            val id = "pl:${pl.playlistId}"
            val resolvedTypeTag = when {
                card.typeTag.contains("智能") -> "智能歌单"
                card.typeTag.contains("歌单") -> "歌单"
                card.tags.any { it.contains("智能") } -> "智能歌单"
                else -> if (index % 2 == 0) "智能歌单" else "歌单"
            }
            val sub = card.reason.ifBlank { card.subTitle }.takeIf { it != pl.name }.orEmpty()
            val favText = card.favCountText.ifBlank {
                val est = (pl.playCount / 40L).coerceAtLeast(320L)
                formatFavCount(est)
            }
            return QQWaterfallCard.Playlist(
                id = id,
                playlist = pl.copy(accountKey = accountKey),
                typeTag = resolvedTypeTag,
                subtitle = sub,
                favCountText = favText,
                feedKey = card.feedKey.ifBlank { id }
            )
        }
        val song = card.song
        if (song != null && !song.coverUrl.isNullOrBlank()) {
            val id = "song:${song.songId}"
            val artistTag = song.artist.trim().ifBlank { "群星" }
            val quote = cleanQuoteText(card.reason.ifBlank { song.extra["rec_reason"].orEmpty() })
            val parsedTag = card.tags.firstOrNull { it != artistTag }.orEmpty()
            val (hotTag, hotKind) = classifyHotTag(parsedTag, song, index)
            val bottomTag = card.tags.drop(1).firstOrNull { it != artistTag && it != hotTag }.orEmpty()
            val favText = card.favCountText.ifBlank { estimateSongFavText(song) }
            return QQWaterfallCard.Song(
                id = id,
                song = song.copy(accountKey = accountKey),
                quote = quote,
                artistTag = artistTag,
                hotTag = hotTag,
                hotTagKind = hotKind,
                bottomTag = bottomTag,
                favCountText = favText,
                feedKey = card.feedKey.ifBlank { id }
            )
        }
        return null
    }

    private fun playlistToWaterfallCard(
        pl: RemotePlaylist,
        index: Int,
        seedSongTitles: List<String>,
        random: Random
    ): QQWaterfallCard.Playlist {
        val nameLower = pl.name.lowercase(Locale.ROOT)
        val typeTag = if (nameLower.contains("｜") || nameLower.contains("|") || index % 2 == 1) {
            "智能歌单"
        } else {
            "歌单"
        }
        val subtitle = when {
            pl.description.isNotBlank() -> pl.description.trim()
            seedSongTitles.isNotEmpty() && index % 2 == 0 -> {
                val songRef = seedSongTitles[index % seedSongTitles.size]
                "包含「$songRef」等歌曲"
            }
            pl.creatorNickname.isNotBlank() -> "由 ${pl.creatorNickname} 精选整理"
            else -> ""
        }
        val favCount = when {
            pl.playCount >= 50_000_000L -> formatFavCount(pl.playCount / 25L)
            pl.playCount >= 1_000_000L -> formatFavCount(pl.playCount / 280L)
            pl.playCount >= 100_000L -> formatFavCount(pl.playCount / 240L)
            else -> formatFavCount(400L + (abs(pl.playlistId.hashCode()) % 4600))
        }
        return QQWaterfallCard.Playlist(
            id = "pl:${pl.playlistId}",
            playlist = pl,
            typeTag = typeTag,
            subtitle = subtitle,
            favCountText = favCount,
            feedKey = "pl_${pl.playlistId}"
        )
    }

    private fun songToWaterfallCard(
        song: RemoteSong,
        index: Int,
        random: Random
    ): QQWaterfallCard.Song {
        val artistTag = song.artist.trim().ifBlank { "群星" }
        val quote = cleanQuoteText(song.extra["rec_reason"].orEmpty())
        val h = abs(song.songId.hashCode())
        val (hotTag, hotKind) = when (index % 5) {
            0 -> "评论1w+" to QQHotTagKind.FLAME
            1 -> "昨日热播" to QQHotTagKind.FLAME
            2 -> "热歌榜No.${(h % 80) + 5}" to QQHotTagKind.CHART
            3 -> "${(h % 6) + 2}k人在听" to QQHotTagKind.NONE
            else -> "" to QQHotTagKind.NONE
        }
        // 约 25% 仅保留单行歌手标签（对齐图 1《勇气》样式），其余保留两行标签以呈现丰富高低错落
        val bottomTag = when {
            hotTag.isEmpty() -> ""
            index % 4 == 0 -> "${78 + (h % 14)}%的人听完"
            index % 4 == 1 -> "原唱"
            index % 4 == 2 && song.album.isNotBlank() && song.album.length <= 10 -> song.album
            index % 4 == 3 -> "分享超1千人"
            else -> ""
        }
        val finalBottomKind = if (bottomTag == "分享超1千人") QQHotTagKind.HEART else QQHotTagKind.NONE
        return QQWaterfallCard.Song(
            id = "song:${song.songId}",
            song = song,
            quote = quote,
            artistTag = artistTag,
            hotTag = if (finalBottomKind == QQHotTagKind.HEART) "" else hotTag,
            hotTagKind = if (finalBottomKind == QQHotTagKind.HEART) QQHotTagKind.HEART else hotKind,
            bottomTag = bottomTag,
            favCountText = estimateSongFavText(song),
            feedKey = "song_${song.songId}"
        )
    }

    private fun classifyHotTag(rawTag: String, song: RemoteSong, index: Int): Pair<String, QQHotTagKind> {
        if (rawTag.isBlank()) {
            return when (index % 4) {
                0 -> "评论1w+" to QQHotTagKind.FLAME
                1 -> "昨日热播" to QQHotTagKind.FLAME
                2 -> "热歌榜No.${(abs(song.songId.hashCode()) % 70) + 6}" to QQHotTagKind.CHART
                else -> "" to QQHotTagKind.NONE
            }
        }
        val kind = when {
            rawTag.contains("热播") || rawTag.contains("评论") || rawTag.contains("热") -> QQHotTagKind.FLAME
            rawTag.contains("榜") || rawTag.contains("No.") -> QQHotTagKind.CHART
            rawTag.contains("分享") || rawTag.contains("喜欢") -> QQHotTagKind.HEART
            else -> QQHotTagKind.NONE
        }
        return rawTag to kind
    }

    private fun estimateSongFavText(song: RemoteSong): String {
        val h = abs(song.songId.hashCode())
        val tiers = longArrayOf(50_000L, 120_000L, 680_000L, 1_600_000L, 2_000_000L, 4_400_000L, 5_100_000L, 6_600_000L, 8_200_000L, 10_000_000L)
        return formatFavCount(tiers[h % tiers.size])
    }

    private fun cleanQuoteText(raw: String): String =
        raw.trim().trim('“', '”', '"', '「', '」').trim()

    private fun inferSquarePlaylistBadge(
        playlist: RemotePlaylist,
        index: Int,
        random: Random
    ): String? {
        val nameLower = playlist.name.lowercase(Locale.ROOT)
        if (index % 4 == 3) return null
        return when {
            nameLower.contains("pop") || nameLower.contains("欧美") || nameLower.contains("流行") -> "POP"
            playlist.playCount >= 500_000L && index % 2 == 0 -> "累积收藏破1W"
            index % 5 == 4 -> "互动歌单"
            index % 3 == 0 || random.nextFloat() < 0.55f -> "有歌曲更新"
            else -> null
        }
    }

    private fun extractBracketInner(title: String?): String? {
        if (title.isNullOrBlank()) return null
        val start = title.indexOf('「')
        val end = title.indexOf('」')
        if (start >= 0 && end > start + 1) {
            return title.substring(start + 1, end).trim().takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun String.cleanSeedLabel(): String? {
        val stripped = replace(Regex("[（(][^）)]*[）)]"), "").trim()
        val candidate = stripped.ifBlank { trim() }
        return candidate.takeIf { it.isNotBlank() }
    }
}

/**
 * QQ 音乐推荐楼层标题（支持普通标题、带「」直角引号的动态标题、以及「听「xxx」也会喜欢」随机 Emoji 爱心 💕💞💓💗）。
 */
@Composable
internal fun QQSectionTitle(
    prefix: String,
    modifier: Modifier = Modifier,
    bracketed: String? = null,
    suffix: String = "",
    heartEmoji: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = aospCjkFontFamily()
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (bracketed.isNullOrBlank()) {
            Text(
                text = "$prefix$suffix",
                style = titleStyle,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    style = titleStyle,
                    color = colors.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = "「",
                style = titleStyle,
                color = colors.onSurface,
                maxLines = 1
            )
            Text(
                text = bracketed,
                style = titleStyle,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = "」$suffix",
                style = titleStyle,
                color = colors.onSurface,
                maxLines = 1
            )
        }
        if (!heartEmoji.isNullOrBlank()) {
            Spacer(Modifier.width(3.dp))
            Text(
                text = heartEmoji,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * 1:1 复刻 QQ 音乐原版横向正方形歌单卡（屏内显示 2 张完整 + 第 3 张约 1/6 露出 + 贴屏左右高斯模糊淡化带）。
 * 左下角白底黑字小标：更圆润圆角（6.dp）+ 80% 透明度白底。
 */
@Composable
internal fun QQSquarePlaylistRail(
    cards: List<QQSquarePlaylistCard>,
    startInset: Dp,
    endInset: Dp,
    loading: Boolean = false,
    onOpenPlaylist: (RemotePlaylist) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val railState = rememberLazyListState()
    val reveal = rememberRecommendationReveal(loading && cards.isEmpty())
    val placeholder = reveal.showingPlaceholder
    val cardGap = 10.dp

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val screenWidth = maxWidth + startInset + endInset
        val cardWidth = ((screenWidth - startInset - cardGap * 2) * (6f / 13f)).coerceIn(136.dp, 186.dp)
        LazyRow(
            state = railState,
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(screenWidth)
                .offset(x = -startInset)
                .qqRailEdgeFade(fadeWidth = 28.dp, rightFadeWidth = 24.dp, rightBlurStrength = 0.9f),
            horizontalArrangement = Arrangement.spacedBy(cardGap),
            contentPadding = PaddingValues(start = startInset, end = endInset)
        ) {
            if (placeholder) {
                items(4) {
                    Column(Modifier.width(cardWidth)) {
                        Box(
                            Modifier
                                .size(cardWidth)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.onSurface.copy(alpha = 0.06f))
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .fillMaxWidth(0.84f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.onSurface.copy(alpha = 0.08f))
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier
                                .fillMaxWidth(0.54f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.onSurface.copy(alpha = 0.055f))
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = cards,
                    key = { index, item -> "${item.playlist.playlistId}_$index" }
                ) { _, card ->
                    QQSquarePlaylistTile(
                        card = card,
                        cardWidth = cardWidth,
                        onClick = { onOpenPlaylist(card.playlist) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QQSquarePlaylistTile(
    card: QQSquarePlaylistCard,
    cardWidth: Dp,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val playCountText = remember(card.playlist.playCount) {
        QQRecommendComposer.formatPlayCount(card.playlist.playCount)
    }

    Column(
        modifier = Modifier
            .width(cardWidth)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(cardWidth)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.onSurface.copy(alpha = 0.06f))
        ) {
            RecommendationCover(
                path = card.playlist.coverUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 16.dp,
                // 用户 2026-12-10：方形歌单卡改走 512px 小图档（源图多为 500×500，观感不变），
                // 不再和播放页封面墙挤同一个大图缓存 —— 被挤出去再滑回来就要重解码、重上传纹理。
                compact = true
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.5f to Color(0x20000000),
                            1f to Color(0x56000000)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val badge = card.badgeText
                if (!badge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.80f))
                            .padding(horizontal = 5.5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = aospCjkFontFamily(),
                            color = Color(0xFF141414),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (playCountText.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                if (playCountText.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = RoundedPlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(1.5.dp))
                        Text(
                            text = playCountText,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = card.playlist.name,
            fontSize = 13.sp,
            lineHeight = 17.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = aospCjkFontFamily(),
            color = colors.onSurface,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun waterfallWindow(start: Int, end: Int, gridOffset: Int?): Pair<Int, Int> {
    val bucket = ((end - start) / 6).coerceAtLeast(1)
    if (gridOffset == null) return 0 to bucket
    val top = (start - gridOffset).coerceAtLeast(0)
    val bottom = (end - gridOffset).coerceAtLeast(0)
    return ((top / bucket - 1).coerceAtLeast(0) * bucket) to ((bottom / bucket + 2) * bucket)
}

/**
 * 1:1 复刻 QQ 音乐底部「「用户名」的专属乐流」双列错落瀑布流：
 * - 整卡大圆角 `14.dp` + 80% 透明柔和白底（暗色自适应）；
 * - 三类原生卡片完全对齐真机截图与源码：单曲卡（无左上标 + 引号推荐语> + 歌手/热度标签 + 右下空心灰爱心与收藏数）、
 *   歌单/智能歌单卡（左上角封面 HSV 取色底白字 + 左下播放量胶囊 + 右下空心灰爱心与收藏数）、
 *   3 首歌曲合集长方形卡（顶部粗体小标题 + 竖排 3 首小封面歌曲）。
 */
@Composable
internal fun QQStaggeredWaterfallBlock(
    items: List<QQWaterfallCard>,
    currentSongId: Long?,
    isPlaying: Boolean,
    listState: LazyListState? = null,
    gridItemKey: Any = "qq:waterfall:grid",
    scrollNavigation: HomeScrollNavigation? = null,
    isPlaylistPlaying: (String) -> Boolean,
    onOpenPlaylist: (RemotePlaylist) -> Unit,
    onPlayPlaylist: (String, RemotePlaylist) -> Unit,
    onOpenSong: (RemoteSong) -> Unit,
    onPlaySong: (String, RemoteSong) -> Unit,
    onOpenSongGroup: (String, List<RemoteSong>) -> Unit,
    onPlaySongGroup: (String, String, List<RemoteSong>, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    // ── 真正视口虚拟化瀑布流（SubcomposeLayout + 分桶窗口）：
    // 只组合「当前视口 + 少量缓冲」内的卡片，其余卡片仅以已测/估算高度占位并维护双列交错坐标，
    // 彻底消除以前整块一次性/逐帧补卡造成的组合与重排卡顿，同时跨离屏保留 waterfallCardBounds 精准坐标。
    val density = LocalDensity.current
    val hGapPx = with(density) { 10.dp.roundToPx() }
    val vGapPx = with(density) { 10.dp.roundToPx() }
    val estimates: List<(Int) -> Int> = remember(items, density) {
        val groupH = with(density) { 218.dp.roundToPx() }
        val playlistExtra = with(density) { 128.dp.roundToPx() }
        val songExtra = with(density) { 118.dp.roundToPx() }
        items.map { card ->
            when (card) {
                is QQWaterfallCard.SongGroup -> { _: Int -> groupH }
                is QQWaterfallCard.Playlist -> { face: Int -> face + playlistExtra }
                is QQWaterfallCard.Song -> { face: Int -> face + songExtra }
            }
        }
    }
    val measuredHeights = remember { HashMap<String, Int>() }
    val currentSongIdState = rememberUpdatedState(currentSongId)
    val isPlayingState = rememberUpdatedState(isPlaying)
    val highlightCardIdState = rememberUpdatedState(scrollNavigation?.highlightCardId)
    val isPlaylistPlayingState = rememberUpdatedState(isPlaylistPlaying)
    val onOpenPlaylistState = rememberUpdatedState(onOpenPlaylist)
    val onPlayPlaylistState = rememberUpdatedState(onPlayPlaylist)
    val onOpenSongState = rememberUpdatedState(onOpenSong)
    val onPlaySongState = rememberUpdatedState(onPlaySong)
    val onOpenSongGroupState = rememberUpdatedState(onOpenSongGroup)
    val onPlaySongGroupState = rememberUpdatedState(onPlaySongGroup)

    // Use the actual intersection with the outer list. When just the top edge
    // appears, only the first two cards need composing, not two full screens.
    val windowRange by remember(listState, gridItemKey) {
        derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) {
            if (listState == null) {
                0 to Int.MAX_VALUE
            } else {
                val info = listState.layoutInfo
                val offset = info.visibleItemsInfo.firstOrNull { it.key == gridItemKey }?.offset
                waterfallWindow(info.viewportStartOffset, info.viewportEndOffset, offset)
            }
        }
    }

    val boundsStore = scrollNavigation?.waterfallCardBounds
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val totalW = constraints.maxWidth
        val colWidth = ((totalW - hGapPx) / 2).coerceAtLeast(1)
        val n = items.size
        val colXs = IntArray(n)
        val topYs = IntArray(n)
        val heights = IntArray(n)

        fun computeLayout(): Int {
            var leftY = 0
            var rightY = 0
            for (i in 0 until n) {
                val item = items[i]
                val h = measuredHeights[item.id]
                    ?: boundsStore?.get(item.id)?.second
                    ?: estimates[i](colWidth)
                val toLeft = leftY <= rightY
                val topY = if (toLeft) leftY else rightY
                topYs[i] = topY
                colXs[i] = if (toLeft) 0 else colWidth + hGapPx
                heights[i] = h
                if (toLeft) leftY += h + vGapPx else rightY += h + vGapPx
                boundsStore?.put(item.id, topY to h)
            }
            return (max(leftY, rightY) - vGapPx).coerceAtLeast(0)
        }

        var totalH = computeLayout()
        val (winTop, winBot) = windowRange
        val highlightId = highlightCardIdState.value
        val childConstraints = Constraints(
            minWidth = colWidth,
            maxWidth = colWidth,
            minHeight = 0,
            maxHeight = Constraints.Infinity
        )
        val placed = ArrayList<Pair<Int, Placeable>>(20)
        var anyHeightChanged = false
        for (i in 0 until n) {
            val top = topYs[i]
            val bottom = top + heights[i]
            val item = items[i]
            if ((bottom >= winTop && top <= winBot) || item.id == highlightId) {
                val measurables = subcompose(item.id) {
                    WaterfallCardSlot(
                        item = item,
                        currentSongId = currentSongIdState.value,
                        isPlaying = isPlayingState.value,
                        scrollNavigation = scrollNavigation,
                        isPlaylistPlaying = isPlaylistPlayingState.value,
                        onOpenPlaylist = onOpenPlaylistState.value,
                        onPlayPlaylist = onPlayPlaylistState.value,
                        onOpenSong = onOpenSongState.value,
                        onPlaySong = onPlaySongState.value,
                        onOpenSongGroup = onOpenSongGroupState.value,
                        onPlaySongGroup = onPlaySongGroupState.value
                    )
                }
                val placeable = measurables.firstOrNull()?.measure(childConstraints)
                if (placeable != null) {
                    placed.add(i to placeable)
                    if (placeable.height != heights[i]) {
                        measuredHeights[item.id] = placeable.height
                        anyHeightChanged = true
                    }
                }
            }
        }
        if (anyHeightChanged) {
            totalH = computeLayout()
        }
        layout(totalW, totalH) {
            for (k in 0 until placed.size) {
                val (idx, p) = placed[k]
                p.placeRelative(colXs[idx], topYs[idx])
            }
        }
    }
}

@Composable
private fun WaterfallCardSlot(
    item: QQWaterfallCard,
    currentSongId: Long?,
    isPlaying: Boolean,
    scrollNavigation: HomeScrollNavigation?,
    isPlaylistPlaying: (String) -> Boolean,
    onOpenPlaylist: (RemotePlaylist) -> Unit,
    onPlayPlaylist: (String, RemotePlaylist) -> Unit,
    onOpenSong: (RemoteSong) -> Unit,
    onPlaySong: (String, RemoteSong) -> Unit,
    onOpenSongGroup: (String, List<RemoteSong>) -> Unit,
    onPlaySongGroup: (String, String, List<RemoteSong>, Int) -> Unit
) {
    when (item) {
        is QQWaterfallCard.Playlist -> QQWaterfallPlaylistCardView(
            card = item,
            isPlaying = isPlaylistPlaying(item.playlist.playlistId),
            scrollNavigation = scrollNavigation,
            onClick = { onOpenPlaylist(item.playlist) },
            onPlayClick = { onPlayPlaylist(item.id, item.playlist) }
        )
        is QQWaterfallCard.Song -> QQWaterfallSongCardView(
            card = item,
            isCurrent = item.song.transientId() == currentSongId,
            isPlaying = isPlaying,
            scrollNavigation = scrollNavigation,
            onOpenDetail = { onOpenSong(item.song) },
            onPlayToggle = { onPlaySong(item.id, item.song) }
        )
        is QQWaterfallCard.SongGroup -> QQWaterfallSongGroupCardView(
            card = item,
            currentSongId = currentSongId,
            scrollNavigation = scrollNavigation,
            onOpenGroup = { onOpenSongGroup(item.title, item.songs) },
            onPickSong = { idx -> onPlaySongGroup(item.id, item.title, item.songs, idx) }
        )
    }
}

@Composable
internal fun QQStaggeredWaterfallSkeleton(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val cardBg = if (isDarkCardTheme(colors.surface)) colors.onSurface.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.80f)
    QQStaggeredTwoColumnLayout(
        horizontalGap = 10.dp,
        verticalGap = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        listOf(72.dp, 88.dp, 80.dp, 68.dp).forEach { extraH ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(colors.onSurface.copy(alpha = 0.06f))
                )
                Box(Modifier.fillMaxWidth().height(extraH).padding(10.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.76f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.onSurface.copy(alpha = 0.08f))
                    )
                }
            }
        }
    }
}

@Composable
private fun QQStaggeredTwoColumnLayout(
    horizontalGap: Dp,
    verticalGap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(constraints.maxWidth, 0) {}
        }
        val hGapPx = horizontalGap.roundToPx()
        val vGapPx = verticalGap.roundToPx()
        val totalW = constraints.maxWidth
        val colWidth = ((totalW - hGapPx) / 2).coerceAtLeast(1)
        val childConstraints = Constraints(
            minWidth = colWidth,
            maxWidth = colWidth,
            minHeight = 0,
            maxHeight = Constraints.Infinity
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        var leftY = 0
        var rightY = 0
        for (p in placeables) {
            val toLeft = leftY <= rightY
            val topY = if (toLeft) leftY else rightY
            positions.add((if (toLeft) 0 else colWidth + hGapPx) to topY)
            if (toLeft) leftY += p.height + vGapPx else rightY += p.height + vGapPx
        }
        val totalH = (max(leftY, rightY) - vGapPx).coerceAtLeast(0)
        layout(totalW, totalH) {
            placeables.forEachIndexed { idx, p ->
                val (x, y) = positions[idx]
                p.placeRelative(x, y)
            }
        }
    }
}

private val WaterfallCardShape = RoundedCornerShape(14.dp)

@Composable
private fun waterfallCardColors(): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    val dark = isDarkCardTheme(colors.surface)
    val bg = if (dark) colors.surfaceContainerHigh.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.80f)
    val border = colors.onSurface.copy(alpha = if (dark) 0.08f else 0.05f)
    return bg to border
}

@Composable
private fun QQWaterfallPlaylistCardView(
    card: QQWaterfallCard.Playlist,
    isPlaying: Boolean,
    scrollNavigation: HomeScrollNavigation?,
    onClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val (cardBg, cardBorder) = waterfallCardColors()
    val badgeBg = rememberQQCoverMagicColor(card.playlist.coverUrl)
    val playCountLabel = remember(card.playlist.playCount) {
        val formatted = QQRecommendComposer.formatPlayCount(card.playlist.playCount)
        if (formatted.isNotEmpty()) "$formatted 播放" else "精选歌单"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .songReturnHighlight(
                scrollNavigation = scrollNavigation,
                matches = scrollNavigation?.highlightCardId == card.id,
                peakScale = 1.06f
            )
            .clip(WaterfallCardShape)
            .background(cardBg)
            .border(0.5.dp, cardBorder, WaterfallCardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(colors.onSurface.copy(alpha = 0.06f))
        ) {
            RecommendationCover(
                path = card.playlist.coverUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                // 用户 2026-12-10：方块卡面走 512px 小图档（源图多为 500×500，原尺寸解码、观感不变），
                // 且开屏期已预解码进同一档 —— 组合时直接命中内存，不解码。
                compact = true
            )
            // 底部柔和暗角，衬托右下角圆形播放钮
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0x3D000000)
                        )
                    )
            )
            // 左上角「歌单」或「智能歌单」（白字 + 1:1 封面 HSV 取色底色）
            val badgeText = card.typeTag.takeIf { it == "歌单" || it == "智能歌单" } ?: "歌单"
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 8.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = badgeText,
                    fontSize = 9.5.sp,
                    lineHeight = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = aospCjkFontFamily(),
                    color = Color.White,
                    maxLines = 1
                )
            }
            // 右下角半透明圆形播放/暂停按钮（所有歌单/智能歌单卡均同步真实播放态形变三角⇄双竖线；仅点此按钮控制播停，点卡片其余区域进三行歌曲页）
            QQWaterfallPlayCircle(
                isPlaying = isPlaying,
                onClick = onPlayClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 5.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Text(
                text = card.playlist.name,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = aospCjkFontFamily(),
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (card.subtitle.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = card.subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontFamily = aospCjkFontFamily(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                QQWaterfallSoftTagPill(
                    text = playCountLabel,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                QQWaterfallFavCounter(text = card.favCountText)
            }
        }
    }
}

@Composable
private fun QQWaterfallSongCardView(
    card: QQWaterfallCard.Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    scrollNavigation: HomeScrollNavigation?,
    onOpenDetail: () -> Unit,
    onPlayToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val (cardBg, cardBorder) = waterfallCardColors()
    val playingThis = isCurrent && isPlaying
    val titleStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = aospCjkFontFamily()
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .songReturnHighlight(
                scrollNavigation = scrollNavigation,
                matches = scrollNavigation?.highlightCardId == card.id,
                peakScale = 1.06f
            )
            .clip(WaterfallCardShape)
            .background(cardBg)
            .border(0.5.dp, cardBorder, WaterfallCardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpenDetail
            )
    ) {
        // 单曲卡：点卡片主体进三行歌曲页，仅点右下角播放/暂停小圆钮控制播停（绝不变蓝）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(colors.onSurface.copy(alpha = 0.06f))
        ) {
            RecommendationCover(
                path = card.song.coverUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(card.song.transientId()),
                compact = true
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0x3D000000)
                        )
                    )
            )
            QQWaterfallPlayCircle(
                isPlaying = playingThis,
                onClick = onPlayToggle,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 5.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            // 单曲卡歌名保持常规色（不变蓝）；选中为当前曲（含暂停态）且歌名溢出时保持模糊淡化带 + 走马灯，切走后平滑淡回省略号
            QQWaterfallAnimatedSongTitle(
                text = card.song.title,
                style = titleStyle,
                color = colors.onSurface,
                marqueeActive = isCurrent,
                marqueeGutter = 8.dp
            )
            if (card.quote.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "“${card.quote}” >",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontFamily = aospCjkFontFamily(),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val hasTwoTagRows = card.bottomTag.isNotBlank() || card.hotTag.isNotBlank()
            if (hasTwoTagRows && card.bottomTag.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (card.artistTag.isNotBlank()) {
                        QQWaterfallSoftTagPill(
                            text = card.artistTag,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (card.hotTag.isNotBlank()) {
                        QQWaterfallSoftTagPill(
                            text = card.hotTag,
                            iconKind = card.hotTagKind,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QQWaterfallSoftTagPill(
                        text = card.bottomTag,
                        iconKind = if (card.hotTag.isBlank()) card.hotTagKind else QQHotTagKind.NONE,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    QQWaterfallFavCounter(text = card.favCountText)
                }
            } else {
                Spacer(Modifier.height(8.dp))
                if (card.hotTag.isNotBlank() && card.artistTag.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        QQWaterfallSoftTagPill(
                            text = card.artistTag,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        QQWaterfallSoftTagPill(
                            text = card.hotTag,
                            iconKind = card.hotTagKind,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        QQWaterfallFavCounter(text = card.favCountText)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (card.artistTag.isNotBlank()) {
                            QQWaterfallSoftTagPill(
                                text = card.artistTag,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        QQWaterfallFavCounter(text = card.favCountText)
                    }
                }
            }
        }
    }
}

/**
 * ★★★【三行音乐封面合集卡】★★★
 *
 * 名字就叫 **三行音乐封面合集卡**。代码标识：数据 `QQWaterfallCard.SongGroup`（L175），
 * UI 就是本 Composable `QQWaterfallSongGroupCardView`。
 * 归属：只出现在「为你推荐 →「用户名」的专属乐流」双列错落瀑布流里（`QQStaggeredWaterfallBlock`），
 * 与歌单卡、单曲卡并列的第三类方块。
 * 外形：**长方形**方块（不是正方形），顶部一行粗体小标题 + 下方 3 行「小封面 + 歌名 + 歌手」。
 *
 * 它的三个专属特色（后续改动必须原样保留）：
 * 1. 点卡内任意一首歌 = 播这一首，并把本卡完整 15 首一起送进播放队列；此时卡内才解锁上下翻动
 *    （没在听本卡的歌时，手指上下滑是滚主页面，卡内不动）。
 * 2. 上下翻动时上下两端浮出模糊「淡化带」：置顶时顶部带看不见、越往下翻越明显；
 *    翻到底时底部带渐隐、再往上翻又渐现（强度随滚动位置实时算，见 fadeTopRatio / fadeBottomRatio）。
 * 3. 右侧一条细长滚动指示条：滑动时变粗变深，松手后慢约 0.5s 才变细变浅（不再立刻弹回）。
 *
 * 下列是 1:1 复刻 QQ 音乐原版（`SimilarSongViewHolder` / `layout/cq6.xml`）的实现说明：
 * - 表面展示 3 首，底层实际携带完整 15 首曲目入队；
 * - 未点中歌曲封面/歌名（点卡片标题或空白区）直接进入 15 首三行歌曲详情页；
 * - 选中当前歌曲（含暂停态）保持蓝色平滑变色动画与长歌名模糊淡化带走马灯；
 * - 只要正在听本卡内的歌曲（无论播放或暂停，哪怕置顶静止不动），顶边与底边的模糊淡化带全程常驻显示；
 * - 听本卡歌曲期间右侧淡入浅灰细长滚动指示线：随上下滑动实时移动，滑动时略变粗且颜色略加深，停下变细恢复浅灰，切到其他模块平滑淡出消失；
 * - 未听本卡歌曲时禁用内部滚动，手指上下滑直接顺畅滚动主页面瀑布流。
 */
@Composable
private fun QQWaterfallSongGroupCardView(
    card: QQWaterfallCard.SongGroup,
    currentSongId: Long?,
    scrollNavigation: HomeScrollNavigation?,
    onOpenGroup: () -> Unit,
    onPickSong: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val (cardBg, cardBorder) = waterfallCardColors()
    val songTitleStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = aospCjkFontFamily()
    )
    val activeInThisCard = remember(card.songs, currentSongId) {
        currentSongId != null && card.songs.any { it.transientId() == currentSongId }
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(activeInThisCard) {
        if (!activeInThisCard && scrollState.value > 0) {
            scrollState.animateScrollTo(0)
        }
        Unit
    }
    // 导航栏右侧定位回跳命中本卡时，若正在听的是第 4~15 首，自动将卡内视口平滑滚到该曲可见位置
    val highlightNonce = scrollNavigation?.highlightNonce ?: 0
    val isThisCardHighlighted = scrollNavigation?.highlightCardId == card.id
    LaunchedEffect(highlightNonce, isThisCardHighlighted) {
        if (highlightNonce > 0 && isThisCardHighlighted && activeInThisCard) {
            val activeIdx = card.songs.indexOfFirst { it.transientId() == currentSongId }
            if (activeIdx >= 0) {
                val rowStepPx = with(density) { 54.dp.toPx() }
                val desiredPx = ((activeIdx - 1).coerceAtLeast(0) * rowStepPx).toInt().coerceIn(0, scrollState.maxValue)
                if (abs(scrollState.value - desiredPx) > rowStepPx) {
                    scrollState.animateScrollTo(desiredPx)
                }
            }
        }
        Unit
    }
    // 淡入淡出用 State 持有：淡化带强度在「绘制期」读它，避免 260ms 淡入过程把 15 行全部重组一遍。
    val activeFadeState = animateFloatAsState(
        targetValue = if (activeInThisCard) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "qqGroupScrollActiveFade"
    )
    val showFade by remember(activeFadeState) { derivedStateOf { activeFadeState.value > 0.001f } }
    // 只在「有没有滚动过」这个边界翻转，别让每帧 value 变化把整卡 15 行重组掉（内层滚动卡顿的主因之一）。
    val hasScrolledState = remember(scrollState) { derivedStateOf { scrollState.value > 0 } }
    val preview = remember(card.songs) { card.songs.take(3) }
    val displayedSongs = if (activeInThisCard || hasScrolledState.value) card.songs else preview
    // 淡化带强度 = 距端点距离比例 × 激活淡入值：置顶时顶部为 0（看不见），下翻渐现；到底时底部为 0（渐隐），上翻再渐现。
    val fadeEdgePx = with(density) { 26.dp.toPx() }
    val fadeTopRatio = remember(scrollState, fadeEdgePx) {
        derivedStateOf {
            val max = scrollState.maxValue.toFloat()
            if (max <= 0f) 0f else (scrollState.value / fadeEdgePx).coerceIn(0f, 1f)
        }
    }
    val fadeBottomRatio = remember(scrollState, fadeEdgePx) {
        derivedStateOf {
            val max = scrollState.maxValue.toFloat()
            if (max <= 0f) 0f else ((max - scrollState.value) / fadeEdgePx).coerceIn(0f, 1f)
        }
    }
    // 截断卡内惯性（fling）与同一次急滑撞顶/撞底后的余量，绝不穿透带动外层整页翻动；
    // 若开始触摸时卡内已停在顶/底并继续往外侧慢拖，仍允许顺畅滑出外层页面。
    val activeInCardState = rememberUpdatedState(activeInThisCard)
    var innerGestureMoved by remember { mutableStateOf(false) }
    val innerScrollConnection = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!activeInCardState.value) return Offset.Zero
                if (consumed.y != 0f) innerGestureMoved = true
                if (source == NestedScrollSource.SideEffect || innerGestureMoved) {
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                innerGestureMoved = false
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                innerGestureMoved = false
                return if (activeInCardState.value) Velocity(0f, available.y) else Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .songReturnHighlight(
                scrollNavigation = scrollNavigation,
                matches = isThisCardHighlighted,
                peakScale = 1.06f
            )
            .clip(WaterfallCardShape)
            .background(cardBg)
            .border(0.5.dp, cardBorder, WaterfallCardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpenGroup
            )
            .padding(start = 11.dp, end = 4.dp, top = 11.dp, bottom = 5.dp)
    ) {
        Text(
            text = card.title,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = aospCjkFontFamily(),
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 7.dp)
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 7.dp)
                    .then(
                        if (activeInThisCard || showFade) {
                            Modifier.qqVerticalScrollEdgeFade(
                                edgeHeight = 19.dp,
                                // 绘制期取值：滚动位置 × 激活淡入，避免每帧触发重组。
                                topStrength = { fadeTopRatio.value * activeFadeState.value },
                                bottomStrength = { fadeBottomRatio.value * activeFadeState.value }
                            )
                        } else {
                            Modifier.clipToBounds()
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(scrollState) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                                        innerGestureMoved = false
                                    }
                                }
                            }
                        }
                        .suppressDockScrollCollapse(
                            enabled = activeInThisCard,
                            scrollState = scrollState
                        )
                        .nestedScroll(innerScrollConnection)
                        .verticalScroll(state = scrollState, enabled = activeInThisCard)
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    displayedSongs.forEachIndexed { idx, song ->
                        val isCurrent = activeInThisCard && song.transientId() == currentSongId
                        val titleColor = if (activeInThisCard) {
                            animateColorAsState(
                                targetValue = if (isCurrent) colors.primary else colors.onSurface,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                label = "qqGroupSongTitleColor"
                            ).value
                        } else {
                            colors.onSurface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onPickSong(idx) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RecommendationCover(
                                path = song.coverUrl,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(7.dp)),
                                corner = 7.dp,
                                // 44dp 行内小封面原生只需 ~132px，走 192 档缩略图即可
                                thumbnail = true,
                                placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.transientId())
                            )
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                QQWaterfallAnimatedSongTitle(
                                    text = song.title,
                                    style = songTitleStyle,
                                    color = titleColor,
                                    marqueeActive = isCurrent,
                                    marqueeGutter = 8.dp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = song.artist.ifBlank { song.album.ifBlank { "群星" } },
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    fontFamily = aospCjkFontFamily(),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 右侧浅灰细长滚动指示线：听本模块歌曲时平滑淡入，随滚动实时上下移动，滑动时略变粗加深，切走后平滑淡出
            if (showFade) {
                val isScrolling = scrollState.isScrollInProgress
                // 用户 2026-12-10：松手后指示条「立刻」变细太急，变细/变浅延长约 0.5s（180 → 680ms）。
                val scrollbarWidth by animateDpAsState(
                    targetValue = if (isScrolling) 3.0.dp else 1.7.dp,
                    animationSpec = tween(durationMillis = if (isScrolling) 180 else 680, easing = FastOutSlowInEasing),
                    label = "qqGroupScrollbarWidth"
                )
                val scrollbarColor by animateColorAsState(
                    targetValue = if (isScrolling) colors.onSurface.copy(alpha = 0.44f) else colors.onSurface.copy(alpha = 0.22f),
                    animationSpec = tween(durationMillis = if (isScrolling) 180 else 680, easing = FastOutSlowInEasing),
                    label = "qqGroupScrollbarColor"
                )
                Canvas(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(5.dp)
                        .height(152.dp)
                        .graphicsLayer { alpha = activeFadeState.value }
                ) {
                    val trackH = size.height
                    val barW = scrollbarWidth.toPx().coerceAtMost(size.width)
                    val totalSongs = max(card.songs.size, 3)
                    val thumbH = (trackH * (3.2f / totalSongs)).coerceIn(24.dp.toPx(), trackH * 0.55f)
                    val maxScroll = scrollState.maxValue
                    val progress = if (maxScroll > 0) (scrollState.value.toFloat() / maxScroll).coerceIn(0f, 1f) else 0f
                    val thumbTop = progress * (trackH - thumbH)
                    val barLeft = (size.width - barW) * 0.5f
                    drawRoundRect(
                        color = scrollbarColor,
                        topLeft = Offset(barLeft, thumbTop),
                        size = Size(barW, thumbH),
                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * 瀑布流歌名动效组件：
 * - 非当前曲或未溢出：常规单行显示（长歌名保留 `...` 省略号，不出现淡化带也不滚动）；
 * - 当前曲（含暂停态）且歌名溢出：平滑淡出省略号、同时淡入 FOR YOU 同款 [RadioSongTitle] 透明模糊淡化带（左侧缓冲带不遮盖首字）并持续走马灯；
 * - 切换到其他曲目后：平滑淡出淡化带与走马灯、淡回省略号，无闪跳。
 */
@Composable
private fun QQWaterfallAnimatedSongTitle(
    text: String,
    style: TextStyle,
    color: Color,
    marqueeActive: Boolean,
    marqueeGutter: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    // 非当前激活曲目时完全不测量溢出、不触发二次排版重组；仅选中当前曲时检测溢出并启用走马灯。
    var overflows by remember(text, style, marqueeActive) { mutableStateOf(false) }
    val wantMarquee = marqueeActive && overflows
    val marqueeAlpha by animateFloatAsState(
        targetValue = if (wantMarquee) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "qqWfMarqueeCrossfade"
    )
    Box(modifier.fillMaxWidth()) {
        val textAlpha = 1f - marqueeAlpha
        if (textAlpha >= 0.001f) {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = if (marqueeActive) {
                    { overflows = it.didOverflowWidth }
                } else null,
                // 只有淡出淡入进行中才需要单独一层透明度；静止时不额外建图层。
                modifier = if (textAlpha < 0.999f) {
                    Modifier.graphicsLayer { alpha = textAlpha.coerceIn(0f, 1f) }
                } else Modifier
            )
        }
        if (marqueeAlpha > 0.001f) {
            RadioSongTitle(
                text = text,
                style = style,
                color = color,
                holdMs = 1000L,
                marqueeGutter = marqueeGutter,
                softVerticalEdges = false,
                alwaysActive = true,
                scrolling = true,
                modifier = Modifier.graphicsLayer { alpha = marqueeAlpha.coerceIn(0f, 1f) }
            )
        }
    }
}

/**
 * 瀑布流封面右下角播放/暂停圆钮：
 * 直接复用本应用 10 套播放器统一的 [FlClashPlayPauseGlyph] 450ms EaseOutBack 三角⇄双竖线形变与 [FlClashElasticPress] 弹性按压；
 * 始终保持半透明深色底 + 白色图标（不随播放态变蓝），外层 36dp 热区避免误触卡片主体跳转。
 */
@Composable
private fun QQWaterfallPlayCircle(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlClashElasticPress(
        modifier = modifier.size(36.dp),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            FlClashPlayPauseGlyph(
                isPlaying = isPlaying,
                color = Color.White,
                contentDescription = if (isPlaying) "暂停" else "播放",
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

private fun Modifier.qqVerticalScrollEdgeFade(
    edgeHeight: Dp = 20.dp,
    topStrength: () -> Float,
    bottomStrength: () -> Float
): Modifier = this
    .clipToBounds()
    .edgeBlur(
        horizontal = false,
        extent = edgeHeight,
        topExtent = edgeHeight,
        topStrength = topStrength,
        bottomStrength = bottomStrength,
        // 2026-12-10：上下 19dp 的带各走一遍着色器，中间直绘。
        bandOptimized = true
    )
    // 2026-12-10：两头强度都为 0 时下面那张 DstIn 蒙版根本不画，没必要再整块离屏合成；
    // 一旦有强度立刻恢复离屏（0.001 处蒙版边缘 alpha≈1，切换瞬间看不出差别）。
    .graphicsLayer {
        compositingStrategy =
            if (topStrength() > 0.001f || bottomStrength() > 0.001f) CompositingStrategy.Offscreen
            else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val topS = topStrength().coerceIn(0f, 1f)
        val botS = bottomStrength().coerceIn(0f, 1f)
        if (topS <= 0.001f && botS <= 0.001f) return@drawWithContent
        val h = size.height
        if (h <= 2f) return@drawWithContent
        val f = (edgeHeight.toPx() / h).coerceIn(0.02f, 0.35f)
        val topEdgeColor = Color.Black.copy(alpha = 1f - topS)
        val botEdgeColor = Color.Black.copy(alpha = 1f - botS)
        drawRect(
            brush = Brush.verticalGradient(
                0f to topEdgeColor,
                f to Color.Black,
                (1f - f) to Color.Black,
                1f to botEdgeColor
            ),
            blendMode = BlendMode.DstIn
        )
    }

@Composable
private fun QQWaterfallSoftTagPill(
    text: String,
    iconKind: QQHotTagKind = QQHotTagKind.NONE,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val pillBg = colors.onSurface.copy(alpha = 0.055f)
    val textColor = when (iconKind) {
        QQHotTagKind.CHART -> Color(0xFFA06A22)
        else -> colors.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.5.dp))
            .background(pillBg)
            .padding(horizontal = 5.5.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconKind != QQHotTagKind.NONE) {
            QQHotTagMiniIcon(kind = iconKind, modifier = Modifier.size(10.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = text,
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontFamily = aospCjkFontFamily(),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QQHotTagMiniIcon(
    kind: QQHotTagKind,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (kind) {
            QQHotTagKind.FLAME -> {
                val p = Path().apply {
                    moveTo(w * 0.52f, h * 0.06f)
                    cubicTo(w * 0.78f, h * 0.30f, w * 0.90f, h * 0.56f, w * 0.76f, h * 0.80f)
                    cubicTo(w * 0.66f, h * 0.95f, w * 0.34f, h * 0.95f, w * 0.22f, h * 0.78f)
                    cubicTo(w * 0.10f, h * 0.60f, w * 0.22f, h * 0.38f, w * 0.34f, h * 0.28f)
                    cubicTo(w * 0.34f, h * 0.42f, w * 0.44f, h * 0.44f, w * 0.46f, h * 0.34f)
                    cubicTo(w * 0.48f, h * 0.22f, w * 0.46f, h * 0.14f, w * 0.52f, h * 0.06f)
                    close()
                }
                drawPath(p, Color(0xFFFF5A36))
            }
            QQHotTagKind.CHART -> {
                val c = Color(0xFFC58229)
                drawRoundRect(c, Offset(w * 0.10f, h * 0.45f), Size(w * 0.22f, h * 0.47f), CornerRadius(1.5f, 1.5f))
                drawRoundRect(c, Offset(w * 0.40f, h * 0.14f), Size(w * 0.22f, h * 0.78f), CornerRadius(1.5f, 1.5f))
                drawRoundRect(c, Offset(w * 0.70f, h * 0.34f), Size(w * 0.22f, h * 0.58f), CornerRadius(1.5f, 1.5f))
            }
            QQHotTagKind.HEART -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.88f)
                    cubicTo(w * 0.14f, h * 0.62f, w * 0.04f, h * 0.36f, w * 0.16f, h * 0.20f)
                    cubicTo(w * 0.27f, h * 0.06f, w * 0.44f, h * 0.12f, w * 0.50f, h * 0.26f)
                    cubicTo(w * 0.56f, h * 0.12f, w * 0.73f, h * 0.06f, w * 0.84f, h * 0.20f)
                    cubicTo(w * 0.96f, h * 0.36f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.88f)
                    close()
                }
                drawPath(p, Color(0xFFFF4D6D))
            }
            QQHotTagKind.NONE -> Unit
        }
    }
}

/** 1:1 复刻原版右下角「灰色细描边空心爱心 ♡ + 收藏数（3400w+ / 668）」 */
@Composable
private fun QQWaterfallFavCounter(
    text: String,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(13.dp)) {
            val w = size.width
            val h = size.height
            val p = Path().apply {
                moveTo(w * 0.50f, h * 0.86f)
                cubicTo(w * 0.16f, h * 0.62f, w * 0.07f, h * 0.38f, w * 0.18f, h * 0.22f)
                cubicTo(w * 0.28f, h * 0.09f, w * 0.44f, h * 0.14f, w * 0.50f, h * 0.28f)
                cubicTo(w * 0.56f, h * 0.14f, w * 0.72f, h * 0.09f, w * 0.82f, h * 0.22f)
                cubicTo(w * 0.93f, h * 0.38f, w * 0.84f, h * 0.62f, w * 0.50f, h * 0.86f)
                close()
            }
            drawPath(
                path = p,
                color = tint,
                style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        Spacer(Modifier.width(3.dp))
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontFamily = aospCjkFontFamily(),
            color = tint,
            maxLines = 1
        )
    }
}

private fun Modifier.qqRailEdgeFade(
    fadeWidth: Dp = 28.dp,
    rightFadeWidth: Dp = 24.dp,
    rightBlurStrength: Float = 0.9f
): Modifier = this
    .edgeBlur(
        horizontal = true,
        extent = fadeWidth + 12.dp,
        rightExtent = rightFadeWidth + 12.dp,
        rightStrength = { rightBlurStrength },
        // 2026-12-10：横轨只有两端要糊，中间直绘。
        bandOptimized = true
    )
    .then(
        if (Build.VERSION.SDK_INT < 33) {
            Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadePx = fadeWidth.toPx()
                    val rightFadePx = rightFadeWidth.toPx()
                    val w = size.width
                    if (w <= fadePx + rightFadePx) return@drawWithContent
                    val fraction = fadePx / w
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            fraction to Color.Black,
                            (1f - rightFadePx / w) to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        } else Modifier
    )
