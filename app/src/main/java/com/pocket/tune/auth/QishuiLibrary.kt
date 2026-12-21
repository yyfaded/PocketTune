package com.pocket.tune.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject

/** Partial responses are for display only. Never replace a complete disk snapshot with one. */
internal class QishuiPartialLibrary(
    private val owner: MusicAccountKey,
    private val fresh: List<RemotePlaylist>,
    private val incompleteTypes: Set<Int>,
    cause: Exception
) : Exception("部分汽水歌单同步失败", cause) {
    fun withCache(cached: List<RemotePlaylist>): List<RemotePlaylist> =
        (fresh + cached.filter { it.accountKey == owner && it.type?.let(incompleteTypes::contains) == true })
            .distinctBy { it.homeKey }
}

internal class QishuiPartialSongs(
    private val owner: MusicAccountKey,
    private val fresh: List<RemoteSong>,
    cause: Exception
) : Exception("汽水歌单未完整同步", cause) {
    fun withCache(cached: List<RemoteSong>): List<RemoteSong> =
        (fresh + cached.filter { it.accountKey == owner }).distinctBy { it.songId }
}

internal inline fun <T> qishuiResult(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

internal fun JSONObject.qsText(key: String): String? = when (val value = opt(key)) {
    is Number, is String -> value.toString().trim().takeUnless { it.isBlank() || it == "null" }
    else -> null
}

internal fun JSONObject.qsFlag(key: String): Boolean? = when (opt(key)?.toString()?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

internal fun qishuiPlaylistExtras(mediaType: String?): Map<String, String> = mapOf(
    "qishui_library" to "1", "media_type" to (mediaType?.takeIf { it in qishuiMediaTypes } ?: "track")
)

private val qishuiMediaTypes = setOf("track", "ugc_video", "video", "mv")

internal data class QishuiPageRows(val rows: List<JSONObject>, val failure: Exception? = null)

private fun JSONObject.pageContainers(): List<JSONObject> = listOfNotNull(
    this, optJSONObject("playlist_detail"), optJSONObject("detail"), optJSONObject("playlist"),
    optJSONObject("playlist_detail")?.optJSONObject("playlist")
)

/** Cursor values are opaque (including long integers). Never synthesize an offset. */
internal suspend fun readQishuiPages(
    start: String,
    arrays: List<String>,
    singles: List<String> = emptyList(),
    read: suspend (String) -> JSONObject
): QishuiPageRows {
    val rows = mutableListOf<JSONObject>()
    val seen = hashSetOf<String>()
    var cursor = start
    var malformed = false
    try {
        repeat(500) {
            currentCoroutineContext().ensureActive()
            check(seen.add(cursor)) { "汽水歌单分页游标重复" }
            val containers = read(cursor).pageContainers()
            currentCoroutineContext().ensureActive()
            val pages = containers.flatMap { data ->
                listOfNotNull(data, data.optJSONObject("page_info"), data.optJSONObject("pagination"), data.optJSONObject("paging"))
            }
            var recognized = false
            var largestPage = 0
            for (data in containers) {
                singles.forEach { key -> data.optJSONObject(key)?.let { rows.add(it); recognized = true } }
                for (key in arrays) {
                    val list = data.optJSONArray(key) ?: continue
                    recognized = true
                    largestPage = maxOf(largestPage, list.length())
                    for (i in 0 until list.length()) {
                        val item = list.opt(i)
                        when {
                            item is JSONObject -> rows.add(item)
                            (item is String || item is Number) && (key == "tracks" || key == "track_ids") ->
                                rows.add(JSONObject().put("track_id", item))
                            else -> malformed = true
                        }
                    }
                }
            }
            check(recognized || pages.any { it.optInt("total", -1) == 0 }) { "汽水没有返回可识别的列表" }
            val more = pages.firstNotNullOfOrNull { it.qsFlag("has_more") ?: it.qsFlag("hasMore") }
            val next = pages.firstNotNullOfOrNull { it.qsText("next_cursor") ?: it.qsText("nextCursor") }
            val echoed = pages.firstNotNullOfOrNull { it.qsText("cursor") }
            val freshCursor = next ?: echoed?.takeIf { more == true || largestPage >= 100 }
            if (more == false || (more == null && (freshCursor == null || freshCursor == "0" || freshCursor in seen))) {
                check(!malformed) { "汽水列表存在未识别的条目" }
                return QishuiPageRows(rows)
            }
            cursor = checkNotNull(freshCursor) { "缺少后续汽水歌单分页游标" }
        }
        error("汽水歌单分页超出限制")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return QishuiPageRows(rows, e)
    }
}

internal val qishuiMediaArrays = listOf(
    "media_entities", "media_list", "media_resources", "tracks", "track_list", "items", "track_ids"
)

internal fun qishuiMediaRows(data: JSONObject): List<JSONObject> = buildList {
    for (container in data.pageContainers()) for (key in qishuiMediaArrays) {
        val rows = container.optJSONArray(key) ?: continue
        for (i in 0 until rows.length()) rows.optJSONObject(i)?.let(::add)
    }
}

/** Do not use a collection entry ID as a recording ID, or the backing track of a video. */
internal data class QishuiMedia(
    val id: String,
    val type: String,
    val entity: JSONObject,
    val layers: List<JSONObject>
) {
    // Track IDs stay stable across upgrades. Other namespaces can contain the same numeric ID.
    val key: String get() = if (type == "track") id else "$type:$id"
    fun asRequest() = JSONObject().put("id", id).put("type", type)
}

internal fun qishuiMedia(row: JSONObject): QishuiMedia? {
    val entity = row.optJSONObject("entity")
    val media = entity?.optJSONObject("media") ?: row.optJSONObject("media")
        ?: entity?.optJSONObject("media_entity") ?: row.optJSONObject("media_entity")
        ?: row.optJSONObject("media_resource")
    val layers = listOfNotNull(media, entity, row)
    val declared = layers.firstNotNullOfOrNull {
        (it.qsText("media_type") ?: it.qsText("type"))?.lowercase()?.takeIf(qishuiMediaTypes::contains)
    }
    // Respect an explicit namespace. A video can carry a separate backing track.
    val order = if (declared != null) listOf(declared) else listOf("ugc_video", "mv", "video", "track")
    val typed = order.firstNotNullOfOrNull { type ->
        layers.firstNotNullOfOrNull { container ->
            val child = container.optJSONObject(type + "_entity")
                ?: container.optJSONObject(type + "_wrapper")?.optJSONObject(type)
                ?: container.optJSONObject(type)
            child?.let { type to it }
        }
    }
    val type = typed?.first ?: declared ?: "track"
    val target = typed?.second ?: layers.first()
    val base = target.optJSONObject("base_info") ?: target
    fun JSONObject.identifier(key: String) = qsText(key)?.takeIf { it != "0" && it != "-1" }
    val id = base.identifier(type + "_id") ?: base.identifier("media_id")
        ?: target.identifier(type + "_id") ?: target.identifier("media_id")
        ?: base.identifier("id")?.takeIf { typed != null || base !== row }
        ?: layers.firstNotNullOfOrNull { it.identifier(type + "_id") ?: it.identifier("media_id") }
        ?: target.identifier("id")
        ?: return null
    return QishuiMedia(id, type, target, (listOf(base, target) + layers).distinct())
}
