package com.pocket.tune.ui.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.player.MusicPlayer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SongEditViewModel(
    private val repo: MusicRepository,
    private val player: MusicPlayer,
    songId: Long
) : ViewModel() {

    val song: StateFlow<Song?> = repo.observeSong(songId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _saving = kotlinx.coroutines.flow.MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving

    fun save(title: String, artist: String, note: String, onDone: (Boolean) -> Unit) {
        val current = song.value ?: run { onDone(false); return }
        if (title.isBlank()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            _saving.value = true
            repo.updateSong(
                current.copy(
                    title = title.trim(),
                    artist = artist.trim(),
                    note = note.trim()
                )
            )
            player.refreshMetadata(current.id)
            _saving.value = false
            onDone(true)
        }
    }

    fun changeArtwork(uri: Uri, onDone: (Boolean) -> Unit) {
        val current = song.value ?: run { onDone(false); return }
        viewModelScope.launch {
            val updated = repo.changeArtwork(current, uri)
            if (updated != null) player.refreshMetadata(updated.id)
            onDone(updated != null)
        }
    }

    companion object {
        fun factory(songId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[AndroidViewModelFactory.APPLICATION_KEY] as PocketTuneApp
                SongEditViewModel(app.repository, app.musicPlayer, songId)
            }
        }
    }
}
