package com.pocket.tune.auth

import com.pocket.tune.ui.home.RadioMode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Server-provided personal FM continuation or scene exclusion list. Never shared between logins. */
internal data class RadioCursor(
    val mark: String = "",
    val marks: String = "",
    val seenHashes: List<String> = emptyList()
)

internal data class RadioPage(
    val songs: List<RemoteSong>,
    val mark: String = "",
    val marks: String = "",
    val end: Boolean = false
)

/** Bounded, memory-only state. Store no credentials or playable URLs. */
internal class KugouRadioFeed {
    private data class Key(val account: MusicAccountKey, val login: Long, val mode: RadioMode)
    private class Turn(var cursor: RadioCursor = RadioCursor(), var recent: List<String> = emptyList())
    private val turns = linkedMapOf<Key, Turn>()

    fun forget(account: MusicAccountKey) = synchronized(turns) {
        turns.keys.removeAll { it.account == account }
    }

    suspend fun next(
        session: MusicAccount?, mode: RadioMode,
        read: suspend (RadioCursor) -> RadioPage
    ): List<RemoteSong> {
        require(session == null || session.platform == MusicPlatform.KUGOU)
        val key = session?.let { Key(it.key, it.loginTimeMs, mode) }
        val previous = synchronized(turns) {
            if (key == null) return@synchronized Turn()
            val prior = turns.remove(key)
            val ticket = Turn(prior?.cursor ?: RadioCursor(), prior?.recent.orEmpty())
            turns[key] = ticket
            if (turns.size > 32) turns.remove(turns.keys.first())
            ticket
        }
        val personal = mode == RadioMode.RED_HEART || mode == RadioMode.NICHE
        var cursor = previous.cursor
        val songs = linkedMapOf<String, RemoteSong>()
        // One page normally suffices. A completely repeated batch can advance once, never spin.
        for (attempt in 0..1) {
            currentCoroutineContext().ensureActive()
            val page = read(cursor)
            currentCoroutineContext().ensureActive()
            val before = cursor
            val rows = page.songs.filter {
                it.platform == MusicPlatform.KUGOU && (it.accountKey == null || it.accountKey == key?.account)
            }
            rows.forEach { songs.putIfAbsent(it.recordingKey(), it) }
            cursor = when {
                page.end -> RadioCursor()
                personal -> RadioCursor(page.mark, page.marks)
                else -> RadioCursor(seenHashes = (before.seenHashes + rows.mapNotNull {
                    it.hash.takeIf(String::isNotBlank)
                }).distinct().takeLast(80))
            }
            if (rows.isEmpty() || page.end || songs.keys.any { it !in previous.recent } ||
                cursor == before || (personal && cursor.mark.isBlank())) break
        }
        val recent = previous.recent
        // Prefer unseen recordings while preserving the provider's order. If its pool is small,
        // the least recently returned entries precede the first tracks of the last batch.
        val result = songs.values.sortedBy { recent.indexOf(it.recordingKey()) }
        currentCoroutineContext().ensureActive()
        if (key != null) synchronized(turns) {
            if (turns[key] === previous) {
                previous.cursor = cursor
                previous.recent = (recent.filterNot(songs::containsKey) +
                    (result.drop(2) + result.take(2).asReversed()).map { it.recordingKey() }).takeLast(80)
            }
        }
        return result
    }
}
