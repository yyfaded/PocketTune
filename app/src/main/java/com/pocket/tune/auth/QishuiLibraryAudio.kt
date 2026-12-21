package com.pocket.tune.auth

import org.json.JSONArray
import org.json.JSONObject

/** Plain playback supplied for this exact signed-in account. No playback URL is written to disk. */
internal data class QishuiLibraryAudio(
    val urls: List<String> = emptyList(),
    val manifest: String? = null,
    val unavailable: Boolean = false,
    val previewOnly: Boolean = false
) {
    val isEmpty get() = !unavailable && !previewOnly && urls.isEmpty() && manifest == null

    fun merge(other: QishuiLibraryAudio): QishuiLibraryAudio {
        if (unavailable || other.unavailable) return QishuiLibraryAudio(unavailable = true)
        val combined = (urls + other.urls).distinct()
        val full = manifest ?: other.manifest
        return QishuiLibraryAudio(
            combined, full, previewOnly = combined.isEmpty() && full == null && (previewOnly || other.previewOnly)
        )
    }

    fun select(failed: String?, loadManifest: (String) -> List<String>): String? {
        if (unavailable) throw AudioSourceException("汽水音乐：当前账号无法播放这首歌", stopFallback = true)
        if (previewOnly) throw AudioSourceException("汽水音乐仅提供这首歌的试听片段", stopFallback = true)
        return urls.firstOrNull { it != failed } ?: manifest?.let { loadManifest(it).firstOrNull { url -> url != failed } }
    }
}

internal class QishuiLibraryAudioCache(private val now: () -> Long = System::currentTimeMillis) {
    private data class Key(val owner: MusicAccountKey, val login: Long, val songId: String)
    private data class Value(val created: Long, val audio: QishuiLibraryAudio)
    private val cache = object : LinkedHashMap<Key, Value>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Value>?) = size > 2000
    }

    @Synchronized
    fun record(account: MusicAccount, sources: Map<String, QishuiLibraryAudio>) {
        val time = now()
        for ((id, audio) in sources) {
            val key = Key(account.key, account.loginTimeMs, id)
            if (audio.isEmpty) cache.remove(key) else cache[key] = Value(time, audio)
        }
    }

    @Synchronized
    fun read(account: MusicAccount, id: String, refresh: Boolean): QishuiLibraryAudio? {
        val key = Key(account.key, account.loginTimeMs, id)
        val entry = cache[key] ?: return null
        val ttl = if (entry.audio.unavailable || entry.audio.previewOnly) 30_000L else 180_000L
        if (!refresh && now() - entry.created in 0L until ttl) return entry.audio
        cache.remove(key)
        return null
    }
}

private fun JSONObject.forbidsPlayback() =
    qsFlag("can_play") == false || qsFlag("playable") == false || qsFlag("is_playable") == false ||
        qsFlag("unavailable") == true || qsFlag("is_unavailable") == true || qsFlag("forbid_play") == true

private fun JSONObject.isPreview() =
    qsFlag("preview_only") == true || qsFlag("is_preview") == true ||
        qsFlag("trial_only") == true || qsFlag("is_trial") == true

private fun JSONObject.protectedAudio(): Boolean {
    val encryption = optJSONObject("encrypt_info")
    return has("PlayAuth") && !isNull("PlayAuth") || !qsText("EncryptionMethod").isNullOrEmpty() ||
        qsText("spade_a") != null || encryption?.qsText("spade_a") != null ||
        listOf(qsText("Encrypt"), qsText("encrypt"), encryption?.qsText("encrypt")).any {
            it != null && it != "0" && it != "false"
        } || qsFlag("Encrypt") == true || qsFlag("encrypt") == true || encryption?.qsFlag("encrypt") == true
}

private fun JSONObject.plain() = !forbidsPlayback() && !isPreview() && !protectedAudio()

private fun JSONObject.obj(key: String): JSONObject? = optJSONObject(key)
    ?: qsText(key)?.takeIf { it.startsWith("{") }?.let { runCatching { JSONObject(it) }.getOrNull() }

internal fun qishuiPlainUrls(raw: Any?, trusted: (String?) -> String?): List<String> {
    val rows = when (raw) {
        is JSONArray -> (0 until raw.length()).mapNotNull(raw::optJSONObject)
        is JSONObject -> raw.keys().asSequence().mapNotNull(raw::optJSONObject).toList()
        else -> emptyList()
    }
    return rows.filter { it.plain() }.sortedByDescending {
        it.optInt("bitrate", it.optInt("Bitrate", it.optJSONObject("video_meta")?.optInt("bitrate") ?: 0))
    }.flatMap { row ->
        listOf("main_url", "MainPlayUrl", "backup_url", "BackupPlayUrl", "backup_url_1")
            .mapNotNull { trusted(row.qsText(it)) }
    }.distinct()
}

internal fun QishuiMedia.authorizedAudio(trusted: (String?) -> String?): QishuiLibraryAudio {
    val player = layers.firstNotNullOfOrNull { it.obj("player_info") }
    val checks = layers + listOfNotNull(player)
    if (checks.any { it.forbidsPlayback() }) return QishuiLibraryAudio(unavailable = true)
    if (checks.any { it.isPreview() }) return QishuiLibraryAudio(previewOnly = true)
    if (checks.any { it.protectedAudio() }) return QishuiLibraryAudio()
    val full = player?.obj("full")
    if (full == null && player?.obj("preview") != null) return QishuiLibraryAudio(previewOnly = true)
    val info = full?.obj("video_model_info") ?: full
    val model = info?.obj("video_model")
    val fullLayers = listOfNotNull(full, info, model).distinct()
    if (fullLayers.any { it.forbidsPlayback() }) return QishuiLibraryAudio(unavailable = true)
    if (fullLayers.any { it.isPreview() }) return QishuiLibraryAudio(previewOnly = true)
    if (fullLayers.any { it.protectedAudio() }) return QishuiLibraryAudio()
    val urls = linkedSetOf<String>()
    urls.addAll(qishuiPlainUrls(model?.opt("video_list") ?: info?.opt("video_list"), trusted))
    for (source in (fullLayers + layers).distinct()) {
        for (key in listOf("audio_url", "play_url", "main_url", "backup_url")) {
            trusted(source.qsText(key))?.let(urls::add)
        }
        val address = source.optJSONObject("play_addr")
            ?: source.optJSONObject("video_info")?.takeIf { it.plain() }?.optJSONObject("play_addr")
        if (address != null && address.plain()) {
            val list = address.optJSONArray("url_list") ?: address.optJSONArray("urls") ?: continue
            for (index in 0 until list.length()) trusted(list.optString(index, ""))?.let(urls::add)
        }
    }
    return QishuiLibraryAudio(urls.toList(), trusted(info?.qsText("url_player_info")))
}
