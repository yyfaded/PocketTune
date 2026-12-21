package com.pocket.tune.ui.home

import androidx.compose.runtime.mutableStateMapOf
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.SongSearchProgress
import com.pocket.tune.auth.recordingKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class HomeSearchSource(val query: String, val accountKey: MusicAccountKey?) {
    fun remoteItemKey(song: RemoteSong) = "search-remote:${song.recordingKey()}"
}

internal data class HomeSearchResults(
    val songs: List<RemoteSong> = emptyList(),
    val loading: Boolean = true,
    val incomplete: Boolean = false
)

/** Keeps one progressive request per provider and query, including while results are offscreen. */
internal class HomeSearchState(
    private val scope: CoroutineScope,
    private val fetch: suspend (String, MusicAccount?, suspend (List<RemoteSong>) -> Unit) -> SongSearchProgress
) {
    private val results = mutableStateMapOf<HomeSearchSource, HomeSearchResults>()
    private val requests = mutableMapOf<HomeSearchSource, Job>()
    private val recentQueries = linkedSetOf<String>()

    fun resultsFor(source: HomeSearchSource): HomeSearchResults? = results[source]

    fun preload(query: String, accounts: List<MusicAccount>, retryUnavailable: Boolean = false) {
        touchQuery(query)
        if (retryUnavailable) {
            results.keys.filter { source ->
                source.query == query && results[source]?.let {
                    !it.loading && it.incomplete && it.songs.isEmpty()
                } == true
            }.forEach(::remove)
        }
        if (accounts.isEmpty()) start(HomeSearchSource(query, null), null)
        else accounts.forEach { start(HomeSearchSource(query, it.key), it) }
    }

    fun restore(source: HomeSearchSource, queue: List<RemoteSong>) {
        touchQuery(source.query)
        val current = results[source]
        if (queue.isNotEmpty() && current == null) {
            results[source] = HomeSearchResults(songs = queue, loading = false)
        }
    }

    fun removeSignedOutAccounts(accountKeys: Set<MusicAccountKey>) {
        results.keys.filter { it.accountKey != null && it.accountKey !in accountKeys }.forEach(::remove)
    }

    private fun start(source: HomeSearchSource, account: MusicAccount?) {
        if (results.containsKey(source)) return
        results[source] = HomeSearchResults()
        val request = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val progress = fetch(source.query, account) { partial ->
                    withContext(scope.coroutineContext.minusKey(Job)) {
                        results[source] = HomeSearchResults(songs = partial)
                    }
                }
                results[source] = HomeSearchResults(progress.songs, loading = false, incomplete = !progress.complete)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                val partial = results[source]?.songs.orEmpty()
                results[source] = HomeSearchResults(partial, loading = false, incomplete = true)
            } finally {
                if (requests[source] == coroutineContext[Job]) requests.remove(source)
            }
        }
        requests[source] = request
        request.start()
    }

    private fun touchQuery(query: String) {
        recentQueries.remove(query)
        recentQueries.add(query)
        if (recentQueries.size > 6) {
            val oldest = recentQueries.first()
            recentQueries.remove(oldest)
            results.keys.filter { it.query == oldest }.forEach(::remove)
        }
    }

    private fun remove(source: HomeSearchSource) {
        requests.remove(source)?.cancel()
        results.remove(source)
    }
}
