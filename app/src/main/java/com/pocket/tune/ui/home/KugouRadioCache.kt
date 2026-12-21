package com.pocket.tune.ui.home

import android.content.Context
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.ui.components.CoverBitmapCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// A small app-private last-good batch. No account tokens, stream URLs or raw response extras.
internal fun encodeRadioPreview(login: Long, preview: KugouRadioPreview): String = JSONObject().apply {
    put("owner", preview.owner.userId)
    put("login", login)
    put("mode", preview.mode.name)
    put("songs", JSONArray().apply {
        preview.songs.take(12).forEach { song ->
            put(JSONObject().apply {
                put("id", song.songId)
                put("title", song.title)
                put("artist", song.artist)
                put("album", song.album)
                put("duration", song.durationMs)
                put("cover", song.coverUrl.orEmpty())
                put("hash", song.hash)
                put("albumAudio", song.albumAudioId)
                put("albumId", song.extra["albumId"].orEmpty())
            })
        }
    })
}.toString()

internal fun decodeRadioPreview(account: MusicAccount, mode: RadioMode, value: String?): List<RemoteSong> {
    if (value.isNullOrBlank() || account.platform != MusicPlatform.KUGOU) return emptyList()
    val data = runCatching { JSONObject(value) }.getOrNull() ?: return emptyList()
    if (data.optString("owner") != account.key.userId) return emptyList()
    if (data.optLong("login") != account.loginTimeMs || data.optString("mode") != mode.name) return emptyList()
    val rows = data.optJSONArray("songs") ?: return emptyList()
    return (0 until minOf(12, rows.length())).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val id = row.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
        RemoteSong(
            platform = account.platform, accountKey = account.key, songId = id,
            title = row.optString("title"), artist = row.optString("artist"), album = row.optString("album"),
            durationMs = row.optLong("duration"), hash = row.optString("hash"),
            coverUrl = row.optString("cover").takeIf { it.startsWith("https://") || it.startsWith("http://") },
            albumAudioId = row.optLong("albumAudio"),
            extra = mapOf("albumId" to row.optString("albumId"))
        )
    }
}

private fun Context.radioCache() = getSharedPreferences("kugou_radio_preview", Context.MODE_PRIVATE)

internal fun PocketTuneApp.createRadioPreviews(scope: CoroutineScope) = KugouRadioPreviews(
    scope = scope,
    fetch = { session, mode ->
        withContext(Dispatchers.IO) {
            cloudSyncRepository.kugouService.fetchRadioSongs(mode, session).getOrNull().orEmpty()
        }
    },
    warmCover = { path -> CoverBitmapCache.load(this, path) },
    restore = { session, mode ->
        withContext(Dispatchers.IO) {
            decodeRadioPreview(session, mode, radioCache().getString(session.key.userId, null))
        }
    },
    save = { session, preview ->
        val payload = withContext(Dispatchers.Default) { encodeRadioPreview(session.loginTimeMs, preview) }
        currentCoroutineContext().ensureActive()
        if (authManager.loggedInAccounts.value[session.key] == session) {
            radioCache().edit().putString(session.key.userId, payload).apply()
        }
    }
)

internal fun PocketTuneApp.forgetRadioPreview(key: MusicAccountKey) {
    if (key.platform != MusicPlatform.KUGOU) return
    radioPreviews.forget(key)
    cloudSyncRepository.kugouService.radioFeed.forget(key)
    radioCache().edit().remove(key.userId).apply()
}
