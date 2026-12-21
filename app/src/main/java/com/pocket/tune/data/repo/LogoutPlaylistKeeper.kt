package com.pocket.tune.data.repo

import android.content.Context
import android.util.AtomicFile
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.data.db.Song
import com.pocket.tune.extract.SongSourceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 用户 2026-12-03：退出登录时「下载到手的歌」不能跟着账号一起消失。
 *
 * - 云端歌单里通过粘贴链接下载保存进去的歌（抖音/快手等，落在本机文件）→ 转存为同名本地歌单，
 *   歌单里其余云端歌不带走；一首本机歌都没有的云端歌单照常随账号消失。
 * - 串流入库的云端歌（灵动岛收藏/加歌单时写进 Room 的 http/cloud:// 条目）随账号清除，
 *   没有本机下载歌的歌单一并移除；本机下载的歌一首不动。
 * - 重新登录同一账号、云端歌单回来后，转存的本地歌单自动并回原云端歌单（不出现两个同名歌单）。
 */
object LogoutPlaylistKeeper {
    private const val IMPORTED = "cloud_playlist_local_songs"
    private const val CUSTOM = "home_cloud_playlist_customizations"
    private const val ORDER = "home_playlist_order"
    private const val KEPT = "logout_kept_playlists"

    private val mutex = Mutex()
    private val liveNames = ConcurrentHashMap<String, String>()
    private val _version = MutableStateFlow(0)
    /** 首页据此重读排序/置顶偏好与歌单自定义（封面等）。 */
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun esc(part: String) = part.replace("%", "%25").replace(":", "%3A")
    private fun homeKeyPrefix(key: MusicAccountKey) = "cloud:${key.platform.name}:${esc(key.userId)}:"
    private fun rawKeyPrefix(key: MusicAccountKey) = "cloud:${key.platform.name}:${key.userId}:"

    fun rememberPlaylists(playlists: List<RemotePlaylist>) {
        for (p in playlists) {
            if (p.name.isBlank()) continue
            liveNames[p.homeKey] = p.name
            val rawUser = p.accountKey?.userId.orEmpty()
            liveNames["cloud:${p.platform.name}:$rawUser:${p.playlistId}"] = p.name
        }
    }

    suspend fun onLogout(
        context: Context,
        repo: MusicRepository,
        key: MusicAccountKey,
        remaining: Collection<MusicAccountKey>
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { keepCloudPlaylists(context, repo, key) }
            runCatching { deleteAccountUiCache(context, key) }
            runCatching {
                val allGone = remaining.isEmpty()
                val samePlatformStillIn = remaining.any { it.platform == key.platform }
                if (allGone || !samePlatformStillIn) {
                    repo.purgeStreamedSongs(removeEmptyPlaylists = allGone) { song ->
                        allGone || song.belongsTo(context, key.platform)
                    }
                }
            }
            runCatching { com.pocket.tune.island.snapshotIslandPlaylistOptions(context, repo) }
            _version.value++
        }
    }

    private fun Song.belongsTo(context: Context, platform: MusicPlatform): Boolean {
        val src = SongSourceStore.of(context, id)?.lowercase()
        return src == platform.id.lowercase() ||
            src == platform.name.lowercase() ||
            (platform == MusicPlatform.QQ_MUSIC && src == "qq_music") ||
            note.startsWith("${platform.name} - ")
    }

    private suspend fun keepCloudPlaylists(context: Context, repo: MusicRepository, key: MusicAccountKey) {
        val imported = context.getSharedPreferences(IMPORTED, Context.MODE_PRIVATE)
        val custom = context.getSharedPreferences(CUSTOM, Context.MODE_PRIVATE)
        val kept = context.getSharedPreferences(KEPT, Context.MODE_PRIVATE)
        val prefix = homeKeyPrefix(key)
        val rawPrefix = rawKeyPrefix(key)
        val keys = imported.all.keys.filter { it.startsWith(prefix) || it.startsWith(rawPrefix) }
        if (keys.isEmpty()) return
        val names = cachedPlaylistNames(context, key)
        for (homeKey in keys) {
            if (custom.getBoolean("hidden:$homeKey", false)) {
                imported.edit().remove(homeKey).apply()
                continue
            }
            val ids = imported.getStringSet(homeKey, emptySet()).orEmpty()
                .mapNotNull { it.toLongOrNull() }
            val name = custom.getString("name:$homeKey", null)
                ?: liveNames[homeKey]
                ?: names[homeKey]
                ?: "已保存的歌单"
            val cover = custom.getString("cover:$homeKey", null)?.takeIf { path ->
                path.startsWith(context.filesDir.absolutePath) && File(path).isFile
            }
            repo.keepDownloadedSongsAsPlaylist(name, cover, ids) { newId ->
                val localKey = "local:$newId"
                renameOrderKey(context, homeKey, localKey)
                kept.edit().putString(localKey, homeKey).commit()
                if (cover != null) custom.edit().remove("cover:$homeKey").commit()
            }
            imported.edit().remove(homeKey).apply()
        }
    }

    /** 云端歌单回来了 → 把转存的本地歌单并回去（歌、封面、排序位置原样交还）。 */
    suspend fun restoreOnLogin(context: Context, repo: MusicRepository, remoteHomeKeys: Set<String>) =
        withContext(Dispatchers.IO) {
            if (remoteHomeKeys.isEmpty()) return@withContext
            mutex.withLock {
                val kept = context.getSharedPreferences(KEPT, Context.MODE_PRIVATE)
                val pending = kept.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                    .filter { (_, homeKey) -> homeKey in remoteHomeKeys }
                if (pending.isEmpty()) return@withLock
                val imported = context.getSharedPreferences(IMPORTED, Context.MODE_PRIVATE)
                val custom = context.getSharedPreferences(CUSTOM, Context.MODE_PRIVATE)
                for ((localKey, homeKey) in pending) {
                    runCatching {
                        val id = localKey.removePrefix("local:").toLongOrNull()
                        val playlist = id?.let { repo.getPlaylist(it) }
                        if (id != null && playlist != null) {
                            val songs = repo.dissolvePlaylistKeepingCover(id).orEmpty()
                            val merged = imported.getStringSet(homeKey, emptySet()).orEmpty() +
                                songs.map { it.id.toString() }
                            imported.edit().putStringSet(homeKey, merged).apply()
                            val cover = playlist.coverPath
                            if (cover != null) {
                                if (custom.getString("cover:$homeKey", null) == null) {
                                    custom.edit().putString("cover:$homeKey", cover).apply()
                                } else {
                                    repo.fileStore.deleteQuiet(cover)
                                }
                            }
                            renameOrderKey(context, localKey, homeKey)
                        }
                    }
                    kept.edit().remove(localKey).apply()
                }
                _version.value++
            }
        }

    private fun renameOrderKey(context: Context, from: String, to: String) {
        val order = context.getSharedPreferences(ORDER, Context.MODE_PRIVATE)
        val edit = order.edit()
        runCatching {
            val arr = JSONArray(order.getString("keys", "[]"))
            val list = List(arr.length()) { arr.getString(it) }
            if (from in list) {
                val renamed = list.filter { it != to }.map { if (it == from) to else it }
                edit.putString("keys", JSONArray(renamed).toString())
            }
        }
        listOf("pinned", "excluded_playlists").forEach { setKey ->
            val set = order.getStringSet(setKey, null)
            if (set != null && from in set) edit.putStringSet(setKey, set - from + to)
        }
        edit.commit()
    }

    private fun accountCacheSlug(key: MusicAccountKey): String {
        val user = key.userId
        val isSafe = user.length in 1..120 && user.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        return if (isSafe) user else "sha256-" + java.security.MessageDigest.getInstance("SHA-256")
            .digest(user.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun deleteAccountUiCache(context: Context, key: MusicAccountKey) {
        val dir = File(context.filesDir, "cloud_ui_cache")
        if (!dir.isDirectory) return
        val suffix = "_${key.platform.name.lowercase()}_${accountCacheSlug(key)}.json"
        dir.listFiles { _, name -> name.endsWith(suffix) }?.forEach { runCatching { it.delete() } }
    }

    /** 读首页云端歌单磁盘快照（CloudHome 写的 cloud_ui_cache），只取名字。 */
    private fun cachedPlaylistNames(context: Context, key: MusicAccountKey): Map<String, String> = runCatching {
        val name = accountCacheSlug(key)
        val file = File(File(context.filesDir, "cloud_ui_cache"), "playlists_${key.platform.name.lowercase()}_$name.json")
        if (!file.exists()) return emptyMap()
        val arr = JSONArray(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        val prefix = homeKeyPrefix(key)
        val rawPrefix = rawKeyPrefix(key)
        buildMap {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                val title = o.optString("name")
                if (id.isNotEmpty() && title.isNotBlank()) {
                    put(prefix + esc(id), title)
                    put(rawPrefix + id, title)
                }
            }
        }
    }.getOrDefault(emptyMap())
}
