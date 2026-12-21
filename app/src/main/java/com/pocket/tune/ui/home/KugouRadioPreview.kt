package com.pocket.tune.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.withoutRepeatedRecordings
import com.pocket.tune.player.PlayerUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal val MusicPlatform.hasHomeRecommendations: Boolean
    get() = this == MusicPlatform.QQ_MUSIC || this == MusicPlatform.KUGOU

// Keep the two pager indices stable for song location. Accounts without a feed open My Playlists.
internal fun MusicPlatform?.homePageFor(requested: Int): Int =
    if (requested == 0 && this != null && !hasHomeRecommendations) 1 else requested

internal class KugouRadioPreview(
    val owner: MusicAccountKey,
    val mode: RadioMode,
    val songs: List<RemoteSong>
) {
    private val covers by lazy { songs.map { it.toQueueCover() } }

    // A card-only snapshot. Never hand this state to the capsule, player or queue store.
    fun cardState(selectedId: Long?): PlayerUiState {
        val first = covers.firstOrNull { it.songId == selectedId } ?: covers.firstOrNull()
            ?: return PlayerUiState()
        return PlayerUiState(
            hasQueue = true, songId = first.songId, title = first.title, artist = first.artist,
            artworkPath = first.artworkPath, queueCovers = covers
        )
    }
}

internal fun radioTracks(owner: MusicAccountKey, songs: List<RemoteSong>): List<RemoteSong> {
    if (owner.platform != MusicPlatform.KUGOU) return emptyList()
    val valid = songs.asSequence()
        .filter { it.platform == owner.platform && (it.accountKey == null || it.accountKey == owner) }
        .filter { it.songId.isNotBlank() }
        .distinctBy { it.songId }
        .map { it.copy(accountKey = owner) }
        .toList()
    // The feed is shuffled by the provider. Keep all tracks but prefer real artwork in the two visible slots.
    val front = valid.filterNot { it.coverUrl.isNullOrBlank() }.take(2)
    return if (front.isEmpty() || front == valid.take(front.size)) valid else front + valid.filterNot { it in front }
}

/**
 * Main-thread confined. A switch or logout cancels the previous request. No media URL is
 * resolved, player callback installed or existing queue modified during a preview fetch.
 */
internal class KugouRadioPreviews(
    private val scope: CoroutineScope,
    private val fetch: suspend (MusicAccount, RadioMode) -> List<RemoteSong>,
    private val warmCover: suspend (String) -> Unit,
    private val restore: suspend (MusicAccount, RadioMode) -> List<RemoteSong> = { _, _ -> emptyList() },
    private val save: suspend (MusicAccount, KugouRadioPreview) -> Unit = { _, _ -> }
) {
    private var active by mutableStateOf<MusicAccount?>(null)
    private var station by mutableStateOf<RadioMode?>(null)

    // A card choice belongs to one foreground visit, never to the persisted player queue.
    // A former owner may still be supplying songs when the user switches away and back.
    var visit: Long = 0L
        private set

    fun beginVisit(session: MusicAccount?) {
        visit++
        activate(session, RadioMode.RED_HEART)
    }

    fun cardMode(owner: MusicAccountKey?): RadioMode =
        station?.takeIf { owner != null && active?.key == owner } ?: RadioMode.RED_HEART

    private var request: Deferred<Unit>? = null
    private var artwork: List<Job> = emptyList()
    private var firstBatch: CompletableDeferred<Unit>? = null

    // The foreground splash may stop waiting without cancelling preview data or image loads.
    // A restored batch can finish before the network, so do not join the refresh request.
    internal suspend fun awaitLaunchArtwork() {
        val ready = firstBatch ?: return
        ready.await()
        while (ready === firstBatch) {
            val visible = artwork
            visible.joinAll()
            if (visible === artwork) return
        }
    }
    private var preview by mutableStateOf<KugouRadioPreview?>(null)
    private var last: KugouRadioPreview? = null
    private var lastLogin: Long? = null

    fun visible(owner: MusicAccountKey, mode: RadioMode): KugouRadioPreview? =
        preview?.takeIf { it.owner == owner && it.mode == mode }

    fun activate(account: MusicAccount?, mode: RadioMode) {
        val session = account?.takeIf { it.platform == MusicPlatform.KUGOU }
        if (session == active && station == mode && (request?.isActive == true || preview != null)) return
        request?.cancel()
        artwork.forEach { it.cancel() }
        firstBatch?.complete(Unit)
        firstBatch = null
        artwork = emptyList()
        active = session
        station = mode
        preview = last?.takeIf { session != null && session.key == it.owner && lastLogin == session.loginTimeMs && it.mode == mode }
        if (session == null) return
        val ready = CompletableDeferred<Unit>()
        firstBatch = ready
        preview?.let { warmVisible(it.songs) }
        request = scope.async {
            try {
                val fresh = async { safeTracks { fetch(session, mode) } }
                if (preview == null) publish(session, mode, safeTracks { restore(session, mode) })
                val tracks = fresh.await()
                currentCoroutineContext().ensureActive()
                publishAndSave(session, mode, tracks)
            } finally {
                ready.complete(Unit) // Empty/offline result must not strand the splash.
            }
        }
    }

    /** Picking a station (even the selected one) is a request, never a cache lookup. */
    suspend fun refresh(
        session: MusicAccount,
        mode: RadioMode,
        playingId: Long?
    ): List<RemoteSong> {
        if (!session.sameHomeLogin(active)) return emptyList()
        val prior = visible(session.key, mode)?.songs.orEmpty()
        val tracks = radioTracks(session.key, safeTracks { fetch(session, mode) })
        currentCoroutineContext().ensureActive()
        if (!session.sameHomeLogin(active) || tracks.isEmpty()) return emptyList()
        val oldFirst = prior.firstOrNull()?.transientId()
        val next = withoutRepeatedRecordings(tracks, prior).firstOrNull { it.transientId() != playingId }
            ?: tracks.firstOrNull { it.transientId() != playingId && it.transientId() != oldFirst }
            ?: tracks.firstOrNull { playingId != null && it.transientId() != playingId }
            ?: return emptyList()
        return listOf(next) + tracks.filterNot { it.songId == next.songId }
    }

    /** Commit after resolving the chosen stream, not merely after a successful list request. */
    fun accept(session: MusicAccount, mode: RadioMode, songs: List<RemoteSong>) {
        if (!session.sameHomeLogin(active) || songs.isEmpty()) return
        // First play consumes the exact visible batch. Do not re-map every track, restart
        // the two artwork jobs or rewrite the same cache on the tap frame.
        if (station == mode && preview?.songs === songs) {
            if (request?.isActive == true) request?.cancel()
            return
        }
        request?.cancel()
        active = session
        station = mode
        request = scope.async { publishAndSave(session, mode, songs) }
    }

    private suspend fun publishAndSave(session: MusicAccount, mode: RadioMode, songs: List<RemoteSong>) {
        val updated = publish(session, mode, songs) ?: return
        // The single per-account disk slot is for the next launch. Scene changes
        // are in-memory only and must not evict the red-heart offline preview.
        if (mode != RadioMode.RED_HEART) return
        try {
            save(session, updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A full cache must not prevent playback.
        }
    }

    fun forget(key: MusicAccountKey) {
        if (key == active?.key) {
            request?.cancel()
            artwork.forEach { it.cancel() }
            firstBatch?.complete(Unit)
            firstBatch = null
            active = null
            preview = null
        }
        if (key == last?.owner) last = null
    }

    /** Play pressed while still loading: share the pending batch rather than asking for another mix. */
    suspend fun pending(session: MusicAccount, mode: RadioMode): KugouRadioPreview? {
        if (session != active || mode != station) return null
        if (preview == null) request?.await()
        return visible(session.key, mode)
    }

    private suspend fun publish(session: MusicAccount, mode: RadioMode, songs: List<RemoteSong>): KugouRadioPreview? {
        currentCoroutineContext().ensureActive()
        if (active != session || station != mode) return null
        val tracks = radioTracks(session.key, songs)
        if (tracks.isEmpty()) return null
        val result = KugouRadioPreview(session.key, mode, tracks)
        last = result
        lastLogin = session.loginTimeMs
        preview = result
        warmVisible(tracks)
        return result
    }

    private fun warmVisible(tracks: List<RemoteSong>) {
        artwork.forEach { it.cancel() }
        artwork = tracks.take(2).mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }.distinct().map { path ->
            // Cover loading proceeds separately: pressing play never waits for artwork.
            scope.launch {
                try {
                    warmCover(path)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The normal cover loader can retry.
                }
            }
        }
        firstBatch?.complete(Unit)
    }

    private suspend fun safeTracks(load: suspend () -> List<RemoteSong>): List<RemoteSong> =
        try {
            load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
}
