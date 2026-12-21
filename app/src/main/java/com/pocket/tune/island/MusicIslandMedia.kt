package com.pocket.tune.island

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSongRegistry
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.CloudFavoriteStore
import com.pocket.tune.extract.SongSourceStore
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.components.RemoteCoverStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal val PlayerState.islandSongId: Long?
    get() = songId?.takeIf { hasQueue && isPlaybackSessionConnected && it != 0L && it != -1L }

internal data class IslandTrack(
    val key: String,
    val packageName: String,
    val title: String,
    val artist: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val sampledAt: Long,
    val speed: Float,
    val path: String? = null,
    val bitmap: Bitmap? = null,
    val canSkipBack: Boolean = true,
    val canSkipForward: Boolean = true,
    val canSeek: Boolean = true,
    val songId: Long? = null,
    val idle: Boolean = false
) {
    fun position(now: Long): Long {
        val elapsed = if (playing && sampledAt > 0L) ((now - sampledAt).coerceAtLeast(0L) * speed).toLong() else 0L
        val current = (positionMs + elapsed).coerceAtLeast(0L)
        return if (durationMs > 0L) current.coerceAtMost(durationMs) else current
    }

    companion object {
        fun local(state: PlayerState, packageName: String, sampledAt: Long): IslandTrack? {
            val song = state.islandSongId ?: return null
            return IslandTrack(
                key = "$packageName/$song",
                packageName = packageName,
                title = state.title.ifBlank { "未知歌曲" },
                artist = state.artist,
                playing = state.isPlaying,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                sampledAt = sampledAt,
                speed = if (state.isActuallyPlaying) 1f else 0f,
                path = state.artworkPath,
                songId = song
            )
        }
    }
}

internal data class IslandExternalTrack(val track: IslandTrack, val controller: MediaController)

internal object MusicIslandMedia {
    val external = MutableStateFlow<List<IslandExternalTrack>>(emptyList())

    // Read from Media3's PCM thread. Leave the analyzer asleep when the overlay cannot draw it.
    @Volatile var needsSpectrum: Boolean = false
}

internal class MusicIslandNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(MediaSessionManager::class.java) }
    private val component by lazy { ComponentName(this, javaClass) }
    private val callbacks = mutableMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var settingsJob: Job? = null
    private var watching = false

    private val activeSessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        if (watching) updateControllers(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        settingsJob?.cancel()
        settingsJob = scope.launch {
            (application as PocketTuneApp).musicIslandStore.state
                .map { it[IslandToggle.ENABLED] && it[IslandToggle.EXTERNAL_MEDIA] }
                .distinctUntilChanged()
                .collectLatest { enabled -> if (enabled) startWatching() else stopWatching() }
        }
    }

    private fun startWatching() {
        if (watching) return
        val service = manager ?: return
        watching = runCatching {
            service.addOnActiveSessionsChangedListener(activeSessionsChanged, component, handler)
        }.isSuccess
        if (watching) {
            updateControllers(runCatching { service.getActiveSessions(component) }.getOrDefault(emptyList()))
        }
    }

    private fun stopWatching() {
        if (watching) runCatching { manager?.removeOnActiveSessionsChangedListener(activeSessionsChanged) }
        watching = false
        callbacks.values.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        callbacks.clear()
        MusicIslandMedia.external.value = emptyList()
    }

    private fun updateControllers(controllers: List<MediaController>) {
        val wanted = controllers.filter { it.packageName != packageName }.associateBy { it.sessionToken }
        val old = callbacks.toMap()
        callbacks.clear()
        wanted.forEach { (token, controller) ->
            val existing = old[token]
            if (existing != null) {
                callbacks[token] = existing
            } else {
                val callback = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
                    override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
                    override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) = publish()
                    override fun onSessionDestroyed() {
                        callbacks.remove(token)?.let { (registered, listener) -> registered.unregisterCallback(listener) }
                        publish()
                    }
                }
                controller.registerCallback(callback, handler)
                callbacks[token] = controller to callback
            }
        }
        old.filterKeys { it !in wanted }.values.forEach { (controller, callback) ->
            controller.unregisterCallback(callback)
        }
        publish()
    }

    private fun publish() {
        if (!watching) return
        MusicIslandMedia.external.value = callbacks.values.mapNotNull { (controller, _) ->
            runCatching { controller.musicTrack() }.getOrNull()
        }
    }

    private fun MediaController.musicTrack(): IslandExternalTrack? {
        val metadata = metadata ?: return null
        val state = playbackState ?: return null
        val title = metadata.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString()
            ?.takeIf(String::isNotBlank) ?: return null
        val artist = (metadata.getText(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))?.toString().orEmpty()
        val type = playbackInfo.audioAttributes.contentType
        val hasAlbum = !metadata.getText(MediaMetadata.METADATA_KEY_ALBUM).isNullOrBlank()
        val music = type == AudioAttributes.CONTENT_TYPE_MUSIC ||
            (type == AudioAttributes.CONTENT_TYPE_UNKNOWN && (artist.isNotBlank() || hasAlbum))
        if (!music || state.state !in activeStates) return null
        val artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val mediaId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
        return IslandExternalTrack(
            IslandTrack(
                key = "$packageName/$mediaId/$title/$artist",
                packageName = packageName,
                title = title,
                artist = artist,
                playing = state.state == PlaybackState.STATE_PLAYING,
                positionMs = state.position.coerceAtLeast(0L),
                durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
                sampledAt = state.lastPositionUpdateTime,
                speed = state.playbackSpeed,
                bitmap = artwork,
                canSkipBack = state.actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                canSkipForward = state.actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
                canSeek = state.actions and PlaybackState.ACTION_SEEK_TO != 0L
            ), this
        )
    }

    override fun onListenerDisconnected() {
        settingsJob?.cancel()
        stopWatching()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        stopWatching()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        val activeStates = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_PAUSED,
            PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_NEXT)
    }
}

/**
 * Ensures [track] has a persisted [Song] row in Room so favorites and playlist additions
 * behave identically across the real Dynamic Island and settings previews.
 */
internal suspend fun ensureIslandTrackSongInLibrary(
    context: Context,
    app: PocketTuneApp,
    track: IslandTrack
): Pair<Song, MusicPlatform?>? {
    if (track.packageName != context.packageName) return null
    val state = app.musicPlayer.state.value
    val candidateId = track.songId ?: state.songId
    val title = track.title.ifBlank { state.title }.trim()
    val artist = track.artist.ifBlank { state.artist }.trim()
    val remote = RemoteSongRegistry.forTransientId(candidateId)
        ?: title.takeIf { it.isNotBlank() }?.let { RemoteSongRegistry.forName(it, artist) }
    val directId = candidateId?.takeIf { it > 0 }
    if (directId != null) {
        app.repository.getSong(directId)?.let { return it to remote?.platform }
    }
    val audioPath = remote?.audioUrl?.takeIf { it.isNotBlank() }
        ?: app.musicPlayer.currentAudioPath?.takeIf { it.isNotBlank() }
        ?: remote?.let {
            val owner = it.accountKey?.let { key -> app.authManager.loggedInAccounts.value[key] }
            runCatching { app.cloudSyncRepository.resolveAudioUrl(it, owner).getOrNull() }.getOrNull()
                ?.takeIf { url -> url.isNotBlank() }
        }
        ?: remote?.let { "cloud://${it.platform.name}/${it.songId}" }
        ?: "cloud://track/${candidateId ?: 0L}"
    val artworkPath = remote?.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
        RemoteCoverStore.cached(context, url) ?: url
    } ?: state.artworkPath ?: track.path
    val durationMs = track.durationMs.takeIf { it > 0L } ?: remote?.durationMs ?: state.durationMs
    val note = remote?.let { "${it.platform.name} - ${it.album}" }.orEmpty()
    val song = app.repository.ensureSongInLibrary(
        title = title,
        artist = artist,
        artworkPath = artworkPath,
        audioPath = audioPath,
        durationMs = durationMs,
        note = note,
        preferredId = directId
    )
    if (remote != null) {
        SongSourceStore.mark(context, song.id, remote.platform.id)
    }
    return song to remote?.platform
}

/** Toggles favorite state and syncs "我喜欢" / cloud favorite playlists for [track]. */
internal fun toggleIslandTrackFavorite(
    context: Context,
    app: PocketTuneApp,
    scope: CoroutineScope,
    track: IslandTrack
) {
    if (track.packageName != context.packageName) return
    val appContext = context.applicationContext
    scope.launch(Dispatchers.IO) {
        val (song, platform) = ensureIslandTrackSongInLibrary(appContext, app, track) ?: return@launch
        val currentlyFav = app.repository.isSongFavorited(song) ||
            CloudFavoriteStore.isRemoteFavorite(appContext, song.title, song.artist)
        val targetFav = !currentlyFav
        CloudFavoriteStore.setRemoved(
            appContext,
            song.title,
            song.artist,
            removed = !targetFav
        )
        val targetCloudFavs = loadFavoriteCloudPlaylistKeys(appContext, platform)
        val allCloudFavs = loadFavoriteCloudPlaylistKeys(appContext, null)
        app.repository.setFavoriteWithPlaylists(song, targetFav, targetCloudFavs, allCloudFavs)
    }
}
