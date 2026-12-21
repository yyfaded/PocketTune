package com.pocket.tune.data.repo

import android.content.Context
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.recordingKey
import org.json.JSONObject

/** Keeps the recording identity so a saved search result can renew its streaming URL. */
internal object SavedRemoteSongStore {
    private fun preferences(context: Context) =
        context.getSharedPreferences("saved_remote_songs", Context.MODE_PRIVATE)

    private fun recordingPreference(song: RemoteSong): String =
        "${song.accountKey?.userId.orEmpty()}:${song.recordingKey()}"

    fun savedId(context: Context, song: RemoteSong): Long? =
        preferences(context).getLong(recordingPreference(song), 0L).takeIf { it > 0L }

    fun save(context: Context, id: Long, song: RemoteSong) {
        val json = JSONObject()
            .put("platform", song.platform.name)
            .put("songId", song.songId)
            .put("owner", song.accountKey?.userId.orEmpty())
            .put("title", song.title)
            .put("artist", song.artist)
            .put("album", song.album)
            .put("duration", song.durationMs)
            .put("cover", song.coverUrl)
            .put("hash", song.hash)
            .put("audioId", song.albumAudioId)
            .put("extra", JSONObject(song.extra))
        preferences(context).edit()
            .putString(id.toString(), json.toString())
            .putLong(recordingPreference(song), id)
            .apply()
    }

    fun find(context: Context, id: Long): RemoteSong? = runCatching {
        val text = preferences(context).getString(id.toString(), null) ?: return null
        val json = JSONObject(text)
        val platform = MusicPlatform.valueOf(json.getString("platform"))
        val extra = json.getJSONObject("extra")
        RemoteSong(
            platform = platform,
            songId = json.getString("songId"),
            title = json.getString("title"),
            artist = json.getString("artist"),
            album = json.optString("album"),
            durationMs = json.optLong("duration"),
            coverUrl = json.optString("cover").takeIf { it.isNotBlank() },
            hash = json.optString("hash"),
            albumAudioId = json.optLong("audioId"),
            extra = extra.keys().asSequence().associateWith { extra.getString(it) },
            accountKey = json.optString("owner").takeIf { it.isNotBlank() }?.let { MusicAccountKey(platform, it) }
        )
    }.getOrNull()
}
