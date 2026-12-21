package com.pocket.tune.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.pocket.tune.PocketTuneApp
import kotlinx.coroutines.flow.StateFlow

/**
 * 供 Compose UI 页面直接调用的扫码登录、账号状态与云端数据提取 ViewModel
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as? PocketTuneApp
    val authManager: AuthManager = app?.authManager ?: AuthManager(application)
    val cloudSyncRepository: CloudSyncRepository? = app?.cloudSyncRepository

    /** 当前扫码登录过程的状态流（等待中、已扫码、成功、失败、过期等） */
    val authStatus: StateFlow<AuthStatus> = authManager.authStatus

    /** 按平台和用户 ID 保存的登录账号 */
    val loggedInAccounts: StateFlow<Map<MusicAccountKey, MusicAccount>> = authManager.loggedInAccounts

    /**
     * 发起酷狗音乐扫码登录
     */
    fun startKugouLogin() {
        authManager.startLogin(MusicPlatform.KUGOU)
    }

    /**
     * 发起 QQ 音乐扫码登录
     */
    fun startQQMusicLogin() {
        authManager.startLogin(MusicPlatform.QQ_MUSIC)
    }

    /**
     * 发起网易云音乐扫码登录
     */
    fun startNeteaseLogin() {
        authManager.startLogin(MusicPlatform.NETEASE)
    }

    /**
     * 发起指定平台的扫码登录
     */
    fun startLogin(platform: MusicPlatform) {
        authManager.startLogin(platform)
    }

    /**
     * 取消/关闭当前登录弹窗与轮询
     */
    fun cancelLogin() {
        authManager.cancelLogin()
    }

    /**
     * 退出指定账号
     */
    fun logout(key: MusicAccountKey) {
        authManager.logout(key)
    }

    // ---------- 云端数据提取与同步 ----------

    /**
     * 获取指定账号下的个人歌单（我喜欢、自建、收藏）
     */
    suspend fun fetchAccountPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> {
        return cloudSyncRepository?.fetchAccountPlaylists(account)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }

    /**
     * 获取歌单内的全部歌曲
     */
    suspend fun fetchPlaylistSongs(platform: MusicPlatform, playlistId: String, account: MusicAccount? = null): Result<List<RemoteSong>> {
        return cloudSyncRepository?.fetchPlaylistSongs(platform, playlistId, account)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }

    /**
     * 获取每日推荐 30 首歌曲
     */
    suspend fun fetchDailyRecommend(account: MusicAccount): Result<List<RemoteSong>> {
        return cloudSyncRepository?.fetchDailyRecommend(account)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }

    /**
     * 获取官方排行榜单（酷狗 TOP500、QQ 巅峰榜、网易云热歌榜）
     */
    suspend fun fetchRankSongs(platform: MusicPlatform, rankId: String? = null): Result<List<RemoteSong>> {
        return cloudSyncRepository?.fetchRankSongs(platform, rankId)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }

    /**
     * 将远端歌单与歌曲批量同步持久化到本地 Room 数据库
     */
    suspend fun syncCloudPlaylistToLocal(playlist: RemotePlaylist, songs: List<RemoteSong>): Long? {
        return cloudSyncRepository?.syncCloudPlaylistToLocal(playlist, songs)
    }

    /**
     * 换取歌曲真实音频流播放 URL
     */
    suspend fun resolveAudioUrl(song: RemoteSong, account: MusicAccount? = null): Result<String> {
        return cloudSyncRepository?.resolveAudioUrl(song, account)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }

    /**
     * 获取歌曲双语与逐字动效歌词
     */
    suspend fun fetchLyrics(song: RemoteSong): Result<ParsedLyrics> {
        return cloudSyncRepository?.fetchLyrics(song)
            ?: Result.failure(IllegalStateException("CloudSyncRepository 未初始化"))
    }
}
