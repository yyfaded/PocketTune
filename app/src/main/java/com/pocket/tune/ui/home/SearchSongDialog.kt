package com.pocket.tune.ui.home

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.R
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.RemotePlayStore
import com.pocket.tune.extract.SongSourceStore
import com.pocket.tune.ui.components.PocketToast
import com.pocket.tune.ui.player.PlayerActionDialog
import com.pocket.tune.ui.player.PlayerAddToPlaylistsDialog
import com.pocket.tune.ui.player.PlayerDialogActions
import com.pocket.tune.ui.player.playerDialogTextStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface SearchSongTarget {
    data class Local(val song: Song) : SearchSongTarget
    data class Remote(val song: RemoteSong) : SearchSongTarget
}

internal data class SearchSongDialogRequest(val target: SearchSongTarget, val addToPlaylist: Boolean)

@Composable
internal fun SearchSongDialog(
    request: SearchSongDialogRequest,
    playlists: List<PlaylistWithCount>,
    cloudPlaylists: List<RemotePlaylist>,
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp ?: return
    val progress = remember(request) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val target = request.target
    if (!request.addToPlaylist) {
        val local = (target as? SearchSongTarget.Local)?.song
        val remote = (target as? SearchSongTarget.Remote)?.song
        var remotePlays by remember(target) { mutableStateOf<Int?>(null) }
        if (remote != null) {
            LaunchedEffect(remote, RemotePlayStore.version) {
                remotePlays = withContext(Dispatchers.IO) {
                    RemotePlayStore.entries(context).firstOrNull {
                        it.song.platform == remote.platform && it.song.songId == remote.songId
                    }?.count ?: 0
                }
            }
        }
        val duration = (local?.durationMs ?: remote?.durationMs ?: 0L) / 1000L
        val clock = "${duration / 60}:${(duration % 60).toString().padStart(2, '0')}"
        val title = local?.title ?: remote?.title.orEmpty()
        val artist = (local?.artist ?: remote?.artist.orEmpty())
            .ifBlank { stringResource(R.string.home_unknown_artist) }
        val details = listOf(
            stringResource(R.string.search_info_title, title),
            stringResource(R.string.search_info_artist, artist),
            stringResource(R.string.search_info_duration, clock),
            stringResource(R.string.search_info_plays, local?.playCount ?: remotePlays ?: 0)
        ) + listOfNotNull(remote?.album?.takeIf { it.isNotBlank() }?.let {
            stringResource(R.string.search_info_album, it)
        })
        PlayerActionDialog(stringResource(R.string.search_song_info), uiMaterialMode, backdrop, onDismiss, progress) { close ->
            Text(
                details.joinToString("\n"),
                Modifier.padding(start = 30.dp, top = 6.dp, end = 30.dp, bottom = 20.dp),
                style = playerDialogTextStyle(MaterialTheme.typography.bodyMedium).copy(fontSize = 15.sp, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PlayerDialogActions(close, close, confirmText = stringResource(R.string.search_info_done))
        }
        return
    }

    var defaultId by remember { mutableStateOf<Long?>(null) }
    var busy by remember(request) { mutableStateOf(false) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    LaunchedEffect(app) { defaultId = app.repository.defaultPlaylistId() }
    PlayerAddToPlaylistsDialog(
        playlists = playlists,
        cloudPlaylists = cloudPlaylists,
        defaultPlaylistId = defaultId,
        uiMaterialMode = uiMaterialMode,
        backdrop = backdrop,
        progress = progress,
        busy = busy,
        canAdd = defaultId != null,
        error = error,
        allowDefaultOnly = true,
        onDismiss = onDismiss,
        onAdd = { localIds, cloudKeys, onDone ->
            busy = true
            error = null
            scope.launch {
                try {
                    val id = when (target) {
                        is SearchSongTarget.Local -> target.song.id.also {
                            app.repository.addSongToPlaylists(localIds, it)
                        }
                        is SearchSongTarget.Remote -> {
                            val remote = target.song
                            val accounts = app.authManager.loggedInAccounts.value
                            val owner = remote.accountKey?.let(accounts::get)
                            val stream = app.cloudSyncRepository.resolveAudioUrl(remote, owner, accounts).getOrThrow()
                            app.repository.addSearchSongToPlaylists(localIds, remote, stream).also {
                                SongSourceStore.mark(context, it, remote.platform.id)
                            }
                        }
                    }
                    if (cloudKeys.isNotEmpty()) {
                        val prefs = context.getSharedPreferences("cloud_playlist_local_songs", Context.MODE_PRIVATE)
                        val edit = prefs.edit()
                        cloudKeys.forEach { key ->
                            edit.putStringSet(key, prefs.getStringSet(key, emptySet()).orEmpty() + id.toString())
                        }
                        edit.apply()
                    }
                    val addedCount = (localIds.size + cloudKeys.size).coerceAtLeast(1)
                    PocketToast.makeText(context, context.getString(R.string.search_song_added, addedCount), 0).show()
                    onDone()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    error = failure.message ?: context.getString(R.string.search_song_add_failed)
                } finally {
                    busy = false
                }
            }
        }
    )
}
