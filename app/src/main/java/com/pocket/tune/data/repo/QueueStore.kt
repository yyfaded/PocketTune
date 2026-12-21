package com.pocket.tune.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.queueDataStore by preferencesDataStore(name = "queue_store")

data class QueueSnapshot(
    val songIds: List<Long>,
    val index: Int,
    val positionMs: Long,
    val mode: Int,
    val playlistId: Long? = null
)

/** 播放队列快照持久化，用于进程被杀后的状态恢复。 */
class QueueStore(private val context: Context) {

    private val keyJson = stringPreferencesKey("queue_json")

    val snapshot = context.queueDataStore.data.map { prefs ->
        withContext(Dispatchers.IO) { parse(prefs[keyJson]) }
    }

    suspend fun current(): QueueSnapshot = withContext(Dispatchers.IO) {
        parse(context.queueDataStore.data.first()[keyJson])
    }

    suspend fun save(snapshot: QueueSnapshot) {
        withContext(Dispatchers.IO) {
            val json = JSONObject()
                .put("ids", JSONArray().apply { snapshot.songIds.forEach { put(it) } })
                .put("index", snapshot.index)
                .put("positionMs", snapshot.positionMs)
                .put("mode", snapshot.mode)
                .put("playlistId", snapshot.playlistId)
                .toString()
            context.queueDataStore.edit { it[keyJson] = json }
            // 同步写一份「上次有没有队列」的轻量标记：队列恢复是异步的（要等 MediaController
            // 连上），首页拿不到它，就没法判断"这一瞬间没歌"到底是还没恢复、还是真的空库。
            // 用户 2026-10-23：空库时要第一眼就看到「在右上角添加音乐呦~」，
            // 有歌时又不能闪一下空态 —— 靠这个同步标记区分。
            context.getSharedPreferences("pocket_tune_state", Context.MODE_PRIVATE)
                .edit()
                .putInt("queue_size", snapshot.songIds.size)
                .apply()
        }
    }

    private fun parse(raw: String?): QueueSnapshot {
        if (raw.isNullOrBlank()) return QueueSnapshot(emptyList(), 0, 0L, 0)
        return runCatching {
            val obj = JSONObject(raw)
            val ids = mutableListOf<Long>()
            val arr = obj.optJSONArray("ids") ?: JSONArray()
            for (i in 0 until arr.length()) ids.add(arr.getLong(i))
            QueueSnapshot(
                ids,
                obj.optInt("index"),
                obj.optLong("positionMs"),
                obj.optInt("mode"),
                obj.optLong("playlistId").takeIf { it > 0L }
            )
        }.getOrDefault(QueueSnapshot(emptyList(), 0, 0L, 0))
    }
}
