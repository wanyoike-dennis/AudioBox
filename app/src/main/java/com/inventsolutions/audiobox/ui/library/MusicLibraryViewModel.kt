package com.inventsolutions.audiobox.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inventsolutions.audiobox.data.model.MusicPlaylist
import com.inventsolutions.audiobox.data.model.Song
import com.inventsolutions.audiobox.data.repository.MusicCollectionStore
import com.inventsolutions.audiobox.data.repository.MusicRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MusicLibraryUiState(
    val songs: List<Song> = emptyList(),
    val voiceNotes: List<Song> = emptyList(),
    val ringtones: List<Song> = emptyList(),
    val allAudio: List<Song> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val playlists: List<MusicPlaylist> = emptyList(),
    val recentlyPlayedIds: List<Long> = emptyList(),
    val isLoading: Boolean = false,
    val hasScanned: Boolean = false,
    val error: String? = null
)

class MusicLibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)
    private val collectionStore = MusicCollectionStore(application)
    private val _uiState = MutableStateFlow(
        MusicLibraryUiState(
            favoriteIds = collectionStore.getFavoriteIds(),
            playlists = collectionStore.getPlaylists(),
            recentlyPlayedIds = collectionStore.getRecentlyPlayedIds()
        )
    )
    val uiState: StateFlow<MusicLibraryUiState> = _uiState.asStateFlow()

    fun scanDevice() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching { withContext(Dispatchers.IO) { repository.getDeviceAudio() } }
                .onSuccess { library ->
                    _uiState.value = _uiState.value.copy(
                        songs = library.music,
                        voiceNotes = library.voiceNotes,
                        ringtones = library.ringtones,
                        allAudio = library.allAudio,
                        isLoading = false,
                        hasScanned = true
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        hasScanned = true,
                        error = error.localizedMessage ?: "Couldn't read audio files."
                    )
                }
        }
    }

    fun toggleFavorite(songId: Long) {
        _uiState.value = _uiState.value.copy(favoriteIds = collectionStore.toggleFavorite(songId))
    }

    fun createPlaylist(name: String): Boolean {
        val playlists = collectionStore.createPlaylist(name) ?: return false
        _uiState.value = _uiState.value.copy(playlists = playlists)
        return true
    }

    fun addSongToPlaylist(name: String, songId: Long) {
        _uiState.value = _uiState.value.copy(playlists = collectionStore.addSongToPlaylist(name, songId))
    }

    fun removeSongFromPlaylist(name: String, songId: Long) {
        _uiState.value = _uiState.value.copy(playlists = collectionStore.removeSongFromPlaylist(name, songId))
    }

    fun recordSongPlayed(songId: Long) {
        _uiState.value = _uiState.value.copy(recentlyPlayedIds = collectionStore.recordRecentlyPlayed(songId))
    }
}
