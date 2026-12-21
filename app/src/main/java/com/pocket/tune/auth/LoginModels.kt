package com.pocket.tune.auth

import android.graphics.Bitmap

data class MusicAccountKey(val platform: MusicPlatform, val userId: String)

/**
 * 扫码登录成功后提取到的音乐账号核心资产与凭据模型
 */
data class MusicAccount(
    /** 账号所属音乐平台 */
    val platform: MusicPlatform,
    /** 平台用户唯一标识（酷狗 UserID / QQ UIN / 网易云 UID） */
    val userId: String,
    /** 用户昵称 */
    val nickname: String,
    /** 用户头像高清图片地址 */
    val avatarUrl: String,
    /** VIP 类型代码（0=普通用户，1=豪华VIP/绿钻，2=概念版/超级VIP等） */
    val vipType: Int = 0,
    /** VIP 等级或特权文本描述（例如 "豪华VIP"、"绿钻豪华版"、"普通用户"） */
    val vipDesc: String = "普通用户",
    /** VIP 到期时间戳（毫秒，0 表示未开通或未知） */
    val vipExpireTimeMs: Long = 0L,
    /** 听歌资产统计：累计听歌总首数 */
    val listenSongsCount: Int = 0,
    /** 听歌资产统计：累计听歌时长（小时） */
    val listenDurationHours: Int = 0,
    /** 用户等级（如网易云 Lv.8、QQ 绿钻 Lv.5、酷狗 Lv.12） */
    val level: Int = 0,
    /** 鉴权 Token 或 Session 凭据（酷狗 Token / QQ skey / 网易云 Cookie） */
    val token: String,
    /** 附加凭证（如 Cookies、qrsig、pskey 等底层请求所需的字段集合） */
    val extra: Map<String, String> = emptyMap(),
    /** 登录完成时间戳 */
    val loginTimeMs: Long = System.currentTimeMillis()
) {
    val key: MusicAccountKey
        get() = MusicAccountKey(
            platform, if (platform == MusicPlatform.QQ_MUSIC) userId.trimStart('0').ifEmpty { userId } else userId
        )
    val isVip: Boolean get() = vipType > 0
}

internal fun MusicAccount?.canReadCloudItem(platform: MusicPlatform, owner: MusicAccountKey?): Boolean =
    (this == null || this.platform == platform) && (owner == null || this?.key == owner)

/**
 * 远端歌曲元数据模型（适配各大音乐平台，可直接转换为 PocketTune 本地 Song）
 */
data class RemoteSong(
    val platform: MusicPlatform,
    val songId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val coverUrl: String? = null,
    val audioUrl: String? = null,
    val hash: String = "",
    val albumAudioId: Long = 0L,
    val extra: Map<String, String> = emptyMap(),
    val accountKey: MusicAccountKey? = null
)

/**
 * 远端歌单数据模型（包括我喜欢、自建歌单、第三方收藏歌单、精选广场歌单）
 */
data class RemotePlaylist(
    val platform: MusicPlatform,
    val playlistId: String,
    /**
     * 平台侧的「全局歌单 id」（酷狗为 collection_3_<uid>_<listid>_0）。
     * 拉歌单歌曲必须用它，`playlistId` 只用于本地展示/选中判重。
     */
    val collectionId: String? = null,
    val name: String,
    val coverUrl: String? = null,
    val songCount: Int = 0,
    val playCount: Long = 0L,
    val description: String = "",
    val creatorNickname: String = "",
    val isFavoriteList: Boolean = false,
    /** 酷狗 cloudlist 的条目类型（0 自建 / 1 收藏歌单；-1 未知）——分区用。 */
    val type: Int? = null,
    /** 酷狗收藏来源 gid（收藏歌单才带）——分区用。 */
    val sourceGid: String? = null,
    val songs: List<RemoteSong> = emptyList(),
    val accountKey: MusicAccountKey? = null,
    val remoteOwnerId: String? = null
) {
    // Keep existing saved order, cover overrides, and hidden flags for upgraded accounts.
    val homeKey: String
        get() = "cloud:${platform.name}:${accountKey?.userId.orEmpty().asPlaylistKeyPart()}:${playlistId.asPlaylistKeyPart()}"

    private fun String.asPlaylistKeyPart(): String = replace("%", "%25").replace(":", "%3A")
}

/**
 * 首页运营 Banner / 海报大图模型
 */
data class BannerItem(
    val id: String,
    val picUrl: String,
    val title: String,
    val subTitle: String = "",
    val targetUrl: String = ""
)

/**
 * 权威排行榜信息模型
 */
data class RankInfo(
    val platform: MusicPlatform,
    val rankId: String,
    val rankName: String,
    val coverUrl: String? = null,
    val updateFrequency: String = "每日更新",
    val topSongs: List<RemoteSong> = emptyList()
)

/**
 * 逐字动效歌词字级时间轴
 */
data class LyricWord(
    val text: String,
    val startTimeMs: Long,
    val durationMs: Long
)

/**
 * 单行歌词（支持整行、双语翻译、逐字动效）
 */
data class LyricLine(
    val startTimeMs: Long,
    val durationMs: Long = 0L,
    val text: String,
    val translationText: String? = null,
    val words: List<LyricWord> = emptyList()
) {
    val hasWordTiming: Boolean get() = words.isNotEmpty()
}

/**
 * 完整解析后的歌词文档
 */
data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isWordByWord: Boolean = false,
    val hasTranslation: Boolean = false
)

/**
 * 扫码登录全流程状态密封类，供 Compose UI 界面直接监听渲染
 */
sealed interface AuthStatus {
    /** 初始空闲状态（未发起登录） */
    data object Idle : AuthStatus

    /** 正在向平台官方服务器请求二维码 */
    data class GeneratingQr(val platform: MusicPlatform) : AuthStatus

    /**
     * 等待扫码中
     * @param platform 目标平台
     * @param qrBitmap 生成的高清黑白二维码位图（可直接在 Image 或 Canvas 中显示）
     * @param qrUrl 原始扫码授权链接（供复制或浏览器/外部 App 唤起）
     * @param expireTimeSeconds 二维码有效剩余秒数
     */
    data class WaitingScan(
        val platform: MusicPlatform,
        val qrBitmap: Bitmap,
        val qrUrl: String,
        val expireTimeSeconds: Int = 180
    ) : AuthStatus

    /** 手机已成功扫描二维码，等待用户在手机端点击「确认授权」 */
    data class ScannedWaitingConfirm(val platform: MusicPlatform) : AuthStatus

    /** 登录成功并已提取完整账号信息 */
    data class Success(val account: MusicAccount) : AuthStatus

    /** 二维码已失效/过期（提示用户点击重新获取） */
    data class Expired(val platform: MusicPlatform) : AuthStatus

    /** 登录失败或网络发生异常 */
    data class Failed(val platform: MusicPlatform, val reason: String) : AuthStatus
}
